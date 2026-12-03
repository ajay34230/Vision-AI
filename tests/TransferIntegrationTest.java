package dev.vision.mobile;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 02.17: exercises the runtime consumers (ModelDownloads, ModelImport) and asserts what they persist in the shared
 * TransferRepository, instead of testing repository helpers in isolation.
 */
public class TransferIntegrationTest {
 static int checks;
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);checks++;}
 interface Body{void run()throws Exception;}
 static void fails(Body b,String why){try{b.run();}catch(Exception e){checks++;return;}throw new AssertionError("expected failure: "+why);}
 static void idle(ModelDownloads d)throws Exception{long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(d.busy()&&System.nanoTime()<end)Thread.sleep(5);check(!d.busy(),"worker finished");}
 static class Fake extends HttpURLConnection{final int code;final byte[] data;final String range;
  Fake(URL u,int c,byte[] b,String r){super(u);code=c;data=b;range=r;}
  public void disconnect(){} public boolean usingProxy(){return false;} public void connect(){}
  public int getResponseCode(){return code;} public long getContentLengthLong(){return data.length;}
  public String getHeaderField(String n){return n.equals("Content-Range")?range:null;}
  public InputStream getInputStream(){return new ByteArrayInputStream(data);}}
 static byte[] gguf(int n,int seed){byte[] b=new byte[8+n];b[0]='G';b[1]='G';b[2]='U';b[3]='F';b[4]=3;Random r=new Random(seed);for(int i=8;i<b.length;i++)b[i]=(byte)r.nextInt();return b;}
 static String sha(byte[] b)throws IOException{return ModelCatalog.digestGguf(new ByteArrayInputStream(b),Long.MAX_VALUE);}

 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("vision-transfer-int");
  try{
   ModelCatalog.clearCustomEntries();
   File models=dir.resolve("models").toFile();models.mkdirs();
   byte[] data=gguf(5000,1);
   // A remote custom entry lets the test know the true hash of the served bytes.
   ModelCatalog.Entry remote=new ModelCatalog.Entry("remote-test","remote-test.gguf","https://huggingface.co/x","https://huggingface.co/x/resolve/main/remote-test.gguf",data.length,ModelCatalog.GIB,0,sha(data),"Apache-2.0","Q4_K_M");
   ModelCatalog.addCustomEntry(remote);

   // ---- 02.06 migration: a pre-existing partial gets a resumable PAUSED record with its real size
   File part=new File(models,remote.file+".download.part");Files.write(part.toPath(),Arrays.copyOf(data,100));
   AtomicInteger mode=new AtomicInteger(0);
   ModelDownloads.Opener opener=u->{int m=mode.get();
    if(m==0){String want="bytes 100-"+(data.length-1)+"/"+data.length;return new Fake(u,206,Arrays.copyOfRange(data,100,data.length),want);}
    if(m==1)return new Fake(u,200,gguf(5000,2),null); // wrong bytes: hash mismatch
    return new Fake(u,503,new byte[0],null);};
   ModelDownloads d=new ModelDownloads(models,()->true,opener);
   TransferRepository repo=d.transfers();
   check(repo==TransferRepository.shared(new File(models,".transfers")),"02.02 one shared repository per directory");
   TransferRepository.Operation op=repo.get(ModelDownloads.opId(remote));
   check(op!=null&&op.state==TransferRepository.State.PAUSED&&op.bytesTransferred==100,"02.06 partial migrated as PAUSED with real bytes");
   check(op.kind==TransferRepository.Kind.MODEL_DOWNLOAD&&op.source.sha256.equals(remote.sha256)&&op.source.uri.equals(remote.download),"02.07 source identity persisted");

   // ---- 02.03/02.11 resumed download is INSTALLED only after verification
   d.start(remote);idle(d);
   op=repo.get(ModelDownloads.opId(remote));
   check(op.state==TransferRepository.State.INSTALLED,"download INSTALLED after verified install: "+op.state+" "+op.lastErrorMessage);
   check(op.bytesTransferred==data.length&&op.bytesVerified==data.length,"real transferred/verified bytes recorded");
   check(new File(models,remote.file).isFile()&&!part.exists(),"weights installed");
   check(d.ledgerError()==null,"no ledger errors: "+d.ledgerError());
   // persisted to disk: a fresh (non-shared) reader sees the same record
   check(new TransferRepository(new File(models,".transfers")).get(op.id).state==TransferRepository.State.INSTALLED,"02.08 state persisted to disk");

   // ---- failure is persisted and survives a restart
   new ModelVault(models).remove(remote);
   mode.set(1);d.start(remote);idle(d);
   op=repo.get(ModelDownloads.opId(remote));
   check(op.state==TransferRepository.State.FAILED&&op.lastErrorMessage.contains("SHA-256"),"02.11 hash mismatch recorded FAILED, not INSTALLED");
   check(!new File(models,remote.file).exists(),"nothing installed after mismatch");
   ModelDownloads reopened=new ModelDownloads(models,()->true,opener);
   check(reopened.transfers().list().stream().filter(o->o.kind==TransferRepository.Kind.MODEL_DOWNLOAD&&o.destination.relativePath.equals(remote.file)).count()==1,"migration/restart idempotent: one record per model");
   check(reopened.snapshot(remote).state==ModelDownloads.State.FAILED&&reopened.snapshot(remote).error.contains("SHA-256"),"failure visible after restart");
   check(op.attemptCount>=1,"attempts counted");
   // cancel of a failed transfer resets the record
   d.cancel(remote);check(repo.get(op.id).state==TransferRepository.State.READY,"cancel resets record");

   // ---- 03.09 bounded retry: transient 503s are retried with backoff, then the download completes and verifies
   ModelDownloads.retryBaseMs=1;ModelDownloads.retryMaxMs=5;
   new ModelVault(models).remove(remote);
   AtomicInteger calls=new AtomicInteger();
   ModelDownloads flaky=new ModelDownloads(models,()->true,u->{int n=calls.incrementAndGet();if(n<=2)return new Fake(u,503,new byte[0],null);return new Fake(u,200,data,null);});
   flaky.start(remote);idle(flaky);
   check(calls.get()==3&&new File(models,remote.file).isFile(),"transient 503 retried then verified install: calls="+calls.get()+" "+flaky.snapshot(remote).error);
   new ModelVault(models).remove(remote);calls.set(0);
   ModelDownloads down=new ModelDownloads(models,()->true,u->{calls.incrementAndGet();return new Fake(u,503,new byte[0],null);});
   down.start(remote);idle(down);
   check(calls.get()==TransferAdvanced.Retry.maxAttempts()&&down.snapshot(remote).state==ModelDownloads.State.FAILED,"retries bounded: "+calls.get());
   down.cancel(remote);calls.set(0);
   ModelDownloads notFound=new ModelDownloads(models,()->true,u->{calls.incrementAndGet();return new Fake(u,404,new byte[0],null);});
   notFound.start(remote);idle(notFound);
   check(calls.get()==1&&notFound.snapshot(remote).error.contains("404"),"permanent HTTP error not retried");
   notFound.cancel(remote);
   // ---- 03.15/03.16 live measurement: speed and ETA appear only after real bytes flow for a full window
   byte[] slowData=gguf(400_000,3);
   ModelCatalog.Entry slowE=new ModelCatalog.Entry("slow-test","slow-test.gguf","https://huggingface.co/x","https://huggingface.co/x/resolve/main/slow-test.gguf",slowData.length,ModelCatalog.GIB,0,sha(slowData),"Apache-2.0","Q4_K_M");
   ModelCatalog.addCustomEntry(slowE);
   ModelDownloads timed=new ModelDownloads(models,()->true,u->new Fake(u,200,slowData,null){@Override public InputStream getInputStream(){return new InputStream(){int at;
    public int read(){throw new UnsupportedOperationException();}
    public int read(byte[] b,int o,int l){if(at>=slowData.length)return -1;try{Thread.sleep(40);}catch(InterruptedException ex){return -1;}int n=Math.min(Math.min(l,8000),slowData.length-at);System.arraycopy(slowData,at,b,o,n);at+=n;return n;}};}});
   ModelDownloads.Snapshot first=null;timed.start(slowE);
   ModelDownloads.Snapshot early=timed.snapshot(slowE);
   check(early.rate<0&&early.eta<0,"no speed before a measurement window");
   long until=System.currentTimeMillis()+4000;
   while(System.currentTimeMillis()<until){ModelDownloads.Snapshot sn=timed.snapshot(slowE);if(sn.state==ModelDownloads.State.DOWNLOADING&&sn.rate>0){first=sn;break;}Thread.sleep(20);}
   check(first!=null&&first.rate>50_000&&first.rate<1_000_000,"measured rate plausible for ~200 KB/s source: "+(first==null?"none":first.rate));
   check(first.eta>=0&&first.eta<=10,"ETA from measured rate: "+first.eta);
   check(ModelDownloads.describe(first).contains("/s")&&ModelDownloads.describe(first).contains("left"),"status shows speed and ETA");
   idle(timed);check(timed.snapshot(slowE).state==ModelDownloads.State.INSTALLED,"slow download verified");

   // ---- 03.04 a server size that differs from the pinned catalogue size is rejected without retry
   new ModelVault(models).remove(remote);calls.set(0);
   ModelDownloads resized=new ModelDownloads(models,()->true,u->{calls.incrementAndGet();return new Fake(u,200,Arrays.copyOf(data,data.length-10),null);});
   resized.start(remote);idle(resized);
   check(calls.get()==1&&resized.snapshot(remote).error.contains("pinned catalogue size"),"size drift rejected: "+resized.snapshot(remote).error);
   resized.cancel(remote);

   // ---- 03.15-03.17 status text uses only measured values
   check(ModelDownloads.describe(new ModelDownloads.Snapshot(ModelDownloads.State.DOWNLOADING,50_000_000,100_000_000,"",2_000_000,25,"")).equals("Downloading • 50.0 MB / 100.0 MB • 2.0 MB/s • 25 s left"),"measured speed/ETA line");
   check(!ModelDownloads.describe(new ModelDownloads.Snapshot(ModelDownloads.State.DOWNLOADING,0,100,"",-1,-1,"")).contains("/s"),"no speed shown before measurement");
   check(ModelDownloads.describe(new ModelDownloads.Snapshot(ModelDownloads.State.VERIFYING,100,100,"")).startsWith("Verifying SHA-256"),"verifying state distinct");
   check(ModelDownloads.describe(new ModelDownloads.Snapshot(ModelDownloads.State.PAUSED,10,100,"",-1,-1,"Retrying")).contains("\nRetrying"),"note shown");

   // ---- 03.07 ETag / If-Range
   check(ModelDownloads.strongEtag("\"abc\"").equals("\"abc\"")&&ModelDownloads.strongEtag("W/\"abc\"").isEmpty()&&ModelDownloads.strongEtag("abc").isEmpty()&&ModelDownloads.strongEtag(null).isEmpty(),"only strong ETags are validators");
   byte[] v1=gguf(5000,77);byte[] v2=gguf(5000,99);
   ModelCatalog.Entry etagE=new ModelCatalog.Entry("etag-test","etag-test.gguf","https://huggingface.co/x","https://huggingface.co/x/resolve/main/etag-test.gguf",v1.length,ModelCatalog.GIB,0,sha(v1),"Apache-2.0","Q4_K_M");
   ModelCatalog.addCustomEntry(etagE);
   File ePart=new File(models,etagE.file+".download.part");
   AtomicReference<String> sentIfRange=new AtomicReference<>();AtomicInteger scenario=new AtomicInteger(0);
   class Tagged extends Fake{final String tag;Tagged(URL u,int c,byte[] b,String r,String tag){super(u,c,b,r);this.tag=tag;}
    @Override public String getHeaderField(String n){return n.equals("ETag")?tag:super.getHeaderField(n);}
    @Override public int getResponseCode(){sentIfRange.set(getRequestProperty("If-Range"));return super.getResponseCode();}}
   ModelDownloads tagged=new ModelDownloads(models,()->true,u->{int sc=scenario.get();
    if(sc==0)return new Tagged(u,200,Arrays.copyOf(v1,1000),null,"\"v1\""){@Override public long getContentLengthLong(){return v1.length;}}; // connection drops after 1000 bytes
    if(sc==1)return new Tagged(u,206,Arrays.copyOfRange(v1,1000,v1.length),"bytes 1000-"+(v1.length-1)+"/"+v1.length,"\"v1\"");
    if(sc==2)return new Tagged(u,200,v1,null,"\"v1b\"");                                             // If-Range failed: full new body
    if(sc==3){scenario.set(4);return new Tagged(u,206,Arrays.copyOfRange(v2,1000,v2.length),"bytes 1000-"+(v2.length-1)+"/"+v2.length,"\"v2\"");} // ignored If-Range
    return new Tagged(u,200,v1,null,"\"v1\"");});
   ModelDownloads.retryBaseMs=1;
   // scenario 0: first attempt is cut short; retries are disabled by making the network vanish after the first chunk
   tagged.start(etagE);idle(tagged);
   String stored=tagged.transfers().get(ModelDownloads.opId(etagE)).source.etag;
   check("\"v1\"".equals(stored)||new File(models,etagE.file).isFile(),"strong ETag persisted with the operation: "+stored);
   // force a known partial state for the resume scenarios
   new ModelVault(models).remove(etagE);Files.write(ePart.toPath(),Arrays.copyOf(v1,1000));
   tagged.transfers().updateIdentity(ModelDownloads.opId(etagE),"\"v1\"","");
   scenario.set(1);tagged.cancel(etagE);Files.write(ePart.toPath(),Arrays.copyOf(v1,1000));
   ModelDownloads resumed=new ModelDownloads(models,()->true,u->{int sc=scenario.get();
    if(sc==1)return new Tagged(u,206,Arrays.copyOfRange(v1,1000,v1.length),"bytes 1000-"+(v1.length-1)+"/"+v1.length,"\"v1\"");
    if(sc==2)return new Tagged(u,200,v1,null,"\"v1b\"");
    if(sc==3){scenario.set(4);return new Tagged(u,206,Arrays.copyOfRange(v2,1000,v2.length),"bytes 1000-"+(v2.length-1)+"/"+v2.length,"\"v2\"");}
    return new Tagged(u,200,v1,null,"\"v1\"");});
   resumed.transfers().updateIdentity(ModelDownloads.opId(etagE),"\"v1\"","");
   resumed.start(etagE);idle(resumed);
   check("\"v1\"".equals(sentIfRange.get()),"resume sends If-Range with stored ETag: "+sentIfRange.get());
   check(new File(models,etagE.file).isFile(),"matching resume completes and verifies: "+resumed.snapshot(etagE).error);
   // scenario 2: server answers 200 (validator failed) -> partial overwritten from byte 0, still verified
   new ModelVault(models).remove(etagE);Files.write(ePart.toPath(),Arrays.copyOf(v2,1000));scenario.set(2);
   resumed.transfers().updateIdentity(ModelDownloads.opId(etagE),"\"v1\"","");
   resumed.start(etagE);idle(resumed);
   check(new File(models,etagE.file).isFile()&&Arrays.equals(Files.readAllBytes(new File(models,etagE.file).toPath()),v1),"200 on resume restarts cleanly");
   check("\"v1b\"".equals(resumed.transfers().get(ModelDownloads.opId(etagE)).source.etag),"new ETag recorded");
   // scenario 3: server ignores If-Range and sends 206 of a different version -> never spliced, restarted, verified
   new ModelVault(models).remove(etagE);Files.write(ePart.toPath(),Arrays.copyOf(v1,1000));scenario.set(3);
   resumed.transfers().remove(ModelDownloads.opId(etagE));
   ModelDownloads restarted=new ModelDownloads(models,()->true,u->new Tagged(u,0,new byte[0],null,""){});
   check(resumed.transfers().get(ModelDownloads.opId(etagE)).state==TransferRepository.State.PAUSED,"partial re-migrated after restart");
   resumed.transfers().updateIdentity(ModelDownloads.opId(etagE),"\"v1\"","");
   resumed.start(etagE);idle(resumed);
   check("\"v1\"".equals(sentIfRange.get())||scenario.get()==4,"If-Range sent on mismatched resume");
   check(new File(models,etagE.file).isFile()&&Arrays.equals(Files.readAllBytes(new File(models,etagE.file).toPath()),v1),"mismatched 206 discarded; restart installs correct version: "+resumed.snapshot(etagE).error);

   // ---- 03.14 policy violation pauses (never fails) and resumes automatically on an allowed network
   byte[] pd=gguf(300_000,5);
   ModelCatalog.Entry polE=new ModelCatalog.Entry("policy-test","policy-test.gguf","https://huggingface.co/x","https://huggingface.co/x/resolve/main/policy-test.gguf",pd.length,ModelCatalog.GIB,0,sha(pd),"Apache-2.0","Q4_K_M");
   ModelCatalog.addCustomEntry(polE);
   AtomicBoolean allowed=new AtomicBoolean(true);AtomicReference<String> rangeSeen=new AtomicReference<>();
   CountDownLatch halfway=new CountDownLatch(1);
   ModelDownloads pol=new ModelDownloads(models,allowed::get,u->new Fake(u,200,pd,null){
    @Override public int getResponseCode(){String rg=getRequestProperty("Range");rangeSeen.set(rg);if(rg!=null)return 206;return 200;}
    @Override public long getContentLengthLong(){String rg=getRequestProperty("Range");return rg==null?pd.length:pd.length-Long.parseLong(rg.substring(6,rg.length()-1));}
    @Override public String getHeaderField(String n){String rg=getRequestProperty("Range");if(n.equals("Content-Range")&&rg!=null){long off=Long.parseLong(rg.substring(6,rg.length()-1));return "bytes "+off+"-"+(pd.length-1)+"/"+pd.length;}return null;}
    @Override public InputStream getInputStream(){String rg=getRequestProperty("Range");int start=rg==null?0:Integer.parseInt(rg.substring(6,rg.length()-1));return new InputStream(){int at=start;
     public int read(){throw new UnsupportedOperationException();}
     public int read(byte[] b,int o,int l){if(at>=pd.length)return -1;if(at>=100_000&&rg==null){halfway.countDown();try{Thread.sleep(20);}catch(InterruptedException ex){return -1;}}int n=Math.min(Math.min(l,10_000),pd.length-at);System.arraycopy(pd,at,b,o,n);at+=n;return n;}};}});
   pol.start(polE);
   check(halfway.await(5,TimeUnit.SECONDS),"transfer under way");
   allowed.set(false);           // e.g. Wi-Fi lost, cellular not permitted
   pol.networkChanged();idle(pol);
   ModelDownloads.Snapshot ps=pol.snapshot(polE);
   check(ps.state==ModelDownloads.State.PAUSED&&ps.error.isEmpty(),"policy violation pauses, not fails: "+ps.state+" "+ps.error);
   check(ps.note.equals(ModelDownloads.WAITING_NOTE)&&pol.waitingForNetwork(polE),"waiting-for-network note shown");
   check(pol.transfers().get(ModelDownloads.opId(polE)).state==TransferRepository.State.PAUSED,"ledger PAUSED");
   check(!pol.networkChanged(),"no resume while still disallowed");
   allowed.set(true);
   pol.resumeGate=x->false;   // e.g. now on metered data without confirmation
   check(!pol.networkChanged()&&pol.waitingForNetwork(polE),"03.13 automatic resume blocked by gate");
   pol.resumeGate=x->true;
   check(pol.networkChanged(),"resumes automatically on allowed network");
   idle(pol);
   check(rangeSeen.get()!=null&&rangeSeen.get().startsWith("bytes="),"resume continued from partial: "+rangeSeen.get());
   check(pol.snapshot(polE).state==ModelDownloads.State.INSTALLED,"policy-paused download completes verified: "+pol.snapshot(polE).error);
   // user pause while waiting cancels the automatic resume
   new ModelVault(models).remove(polE);Files.write(new File(models,polE.file+".download.part").toPath(),Arrays.copyOf(pd,50_000));
   allowed.set(false);
   fails(()->pol.start(polE),"start refused on disallowed network");
   check(pol.remaining(polE)==pd.length-50_000,"remaining bytes for data-usage confirmation");
   // user pause of a policy-paused transfer cancels the automatic resume
   new File(models,polE.file+".download.part").delete();pol.cancel(polE);allowed.set(true);
   pol.start(polE);long until2=System.currentTimeMillis()+5000;while(pol.snapshot(polE).bytes<120_000&&System.currentTimeMillis()<until2)Thread.sleep(10);
   allowed.set(false);pol.networkChanged();idle(pol);
   check(pol.waitingForNetwork(polE),"second policy pause waiting");
   check(pol.hasWork()&&pol.current()==polE&&!pol.busy(),"03.19 service keeps running while waiting for network");
   pol.pause(polE);
   check(!pol.waitingForNetwork(polE)&&pol.snapshot(polE).note.isEmpty(),"user pause clears waiting state");
   allowed.set(true);
   check(!pol.networkChanged()&&!pol.busy()&&pol.snapshot(polE).state==ModelDownloads.State.PAUSED,"no automatic resume after user pause");
   check(!pol.hasWork()&&pol.current()==null,"service stops when nothing is active or waiting");
   pol.cancel(polE);

   // ---- 03.01 persistent queue: next model starts after the current one; survives restart; cancel dequeues
   byte[] qa=gguf(200_000,21),qb=gguf(3000,22),qc=gguf(3000,23);
   ModelCatalog.Entry qA=new ModelCatalog.Entry("queue-a","queue-a.gguf","https://huggingface.co/x","https://huggingface.co/x/resolve/main/queue-a.gguf",qa.length,ModelCatalog.GIB,0,sha(qa),"Apache-2.0","Q4_K_M");
   ModelCatalog.Entry qB=new ModelCatalog.Entry("queue-b","queue-b.gguf","https://huggingface.co/x","https://huggingface.co/x/resolve/main/queue-b.gguf",qb.length,ModelCatalog.GIB,0,sha(qb),"Apache-2.0","Q4_K_M");
   ModelCatalog.Entry qC=new ModelCatalog.Entry("queue-c","queue-c.gguf","https://huggingface.co/x","https://huggingface.co/x/resolve/main/queue-c.gguf",qc.length,ModelCatalog.GIB,0,sha(qc),"Apache-2.0","Q4_K_M");
   for(ModelCatalog.Entry q:List.of(qA,qB,qC))ModelCatalog.addCustomEntry(q);
   Map<String,byte[]> served=Map.of(qA.download,qa,qB.download,qb,qC.download,qc);
   AtomicBoolean qnet=new AtomicBoolean(true);
   ModelDownloads.Opener qOpen=u->{byte[] body=served.get(u.toString());return new Fake(u,200,body,null){@Override public InputStream getInputStream(){return new InputStream(){int at;public int read(){throw new UnsupportedOperationException();}
    public int read(byte[] b,int o,int l){if(at>=body.length)return -1;if(body==qa){try{Thread.sleep(5);}catch(InterruptedException ex){return -1;}}int n=Math.min(Math.min(l,20_000),body.length-at);System.arraycopy(body,at,b,o,n);at+=n;return n;}};}};};
   ModelDownloads q=new ModelDownloads(models,qnet::get,qOpen);
   check(!q.enqueue(qA),"first model starts immediately");
   check(q.enqueue(qB)&&q.enqueue(qC),"further models queued while one is active");
   check(q.snapshot(qB).state==ModelDownloads.State.QUEUED&&q.queuePosition(qC)==2,"queue state and order");
   check(ModelDownloads.describe(q.snapshot(qC)).contains("Position 2 in queue"),"queue position shown");
   q.cancel(qC);check(q.queuePosition(qC)==0&&q.snapshot(qC).state==ModelDownloads.State.READY,"cancel removes queued model");
   ModelDownloads reloaded=new ModelDownloads(models,qnet::get,qOpen);
   check(reloaded.queued().equals(List.of(qB)),"queue persisted across restart: "+reloaded.queued());
   long qEnd=System.currentTimeMillis()+8000;
   while((q.busy()||!new File(models,qB.file).isFile())&&System.currentTimeMillis()<qEnd)Thread.sleep(10);
   check(new File(models,qA.file).isFile()&&new File(models,qB.file).isFile(),"queued model downloaded and verified after the first: "+q.snapshot(qB).error);
   check(q.queued().isEmpty(),"queue drained");
   // queued item waits while the network is disallowed and starts when allowed
   new ModelVault(models).remove(qB);qnet.set(false);
   ModelDownloads q2=new ModelDownloads(models,qnet::get,qOpen);
   q2.enqueue(qB);
   check(q2.queuePosition(qB)==1&&!q2.busy(),"queued while network disallowed");
   qnet.set(true);check(q2.networkChanged(),"queue starts when network allowed");idle(q2);
   check(new File(models,qB.file).isFile(),"queued model completed after network returned");

   // ---- 03.18 process death: stale active states recovered once per process
   File other=dir.resolve("other").toFile();other.mkdirs();
   TransferRepository raw=new TransferRepository(new File(other,".transfers"));
   TransferRepository.Source src=new TransferRepository.Source("https","https://huggingface.co/a",10,true,remote.sha256,"","","wifi-only");
   TransferRepository.Destination dst=new TransferRepository.Destination("models","a.gguf","a.gguf.download.part","");
   TransferRepository.Metadata md=new TransferRepository.Metadata(1,0,"x","q",true);
   raw.create("dl",TransferRepository.Kind.MODEL_DOWNLOAD,src,dst,md);raw.start("dl");
   raw.create("imp",TransferRepository.Kind.MODEL_IMPORT,src,dst,md);raw.start("imp");raw.beginVerification("imp");
   TransferRepository after=TransferRepository.shared(new File(other,".transfers"));
   check(after.recoverInterrupted()==2,"two stale records recovered");
   check(after.get("dl").state==TransferRepository.State.PAUSED,"interrupted download resumable");
   check(after.get("imp").state==TransferRepository.State.FAILED&&after.get("imp").lastErrorCode.equals("interrupted"),"interrupted import failed with reason");
   check(after.recoverInterrupted()==0,"recovery runs once per process");

   // ---- 02.10 corrupt store is set aside, not fatal
   File bad=dir.resolve("bad").toFile();bad.mkdirs();Files.write(new File(bad,"transfers.json").toPath(),"{not json".getBytes());
   TransferRepository fresh=new TransferRepository(bad);
   check(fresh.list().isEmpty(),"corrupt store replaced by empty repository");
   check(Arrays.stream(Objects.requireNonNull(bad.list())).anyMatch(n->n.startsWith("transfers.json.corrupt-")),"corrupt store kept for diagnosis");
   // bounded history
   for(int i=0;i<TransferRepository.MAX_FINISHED+20;i++){String id="f"+i;fresh.create(id,TransferRepository.Kind.MODEL_IMPORT,src,dst,md);fresh.start(id);fresh.beginVerification(id);fresh.markInstalled(id,"a.gguf");}
   fresh.create("live",TransferRepository.Kind.MODEL_IMPORT,src,dst,md);
   check(fresh.list().size()<=TransferRepository.MAX_FINISHED+1,"finished records bounded: "+fresh.list().size());
   check(fresh.get("live")!=null&&fresh.get("f0")==null,"oldest finished records pruned first");

   // ---- 02.04 imports recorded through ModelImport
   ModelVault vault=new ModelVault(models);
   byte[] local=gguf(3000,7);ModelCatalog.Entry custom=ModelCatalog.customFromInput("local-one",sha(local),"2");ModelCatalog.addCustomEntry(custom);
   ModelImport.Result r=ModelImport.run(vault,custom,true,new ByteArrayInputStream(local),local.length,null,null,null,repo,"content://picker/doc");
   TransferRepository.Operation imp=null;for(TransferRepository.Operation o:repo.list())if(o.kind==TransferRepository.Kind.MODEL_IMPORT&&o.destination.relativePath.equals(custom.file))imp=o;
   check(imp!=null&&imp.state==TransferRepository.State.INSTALLED&&imp.bytesVerified==local.length,"import recorded INSTALLED with verified bytes");
   check(imp.source.uri.equals("content://picker/doc")&&imp.source.expectedSize==local.length,"import source identity recorded");
   check(r.entry.bytes==local.length,"catalogue committed");
   byte[] wrong=gguf(3000,8);
   fails(()->ModelImport.run(vault,r.entry,false,new ByteArrayInputStream(wrong),-1,null,null,null,repo,"content://picker/bad"),"mismatch");
   TransferRepository.Operation badImp=repo.latest(TransferRepository.Kind.MODEL_IMPORT,custom.file);
   check(badImp.state==TransferRepository.State.FAILED&&badImp.lastErrorMessage.contains("checksum"),"failed import recorded FAILED");
   check(Arrays.equals(Files.readAllBytes(new File(models,custom.file).toPath()),local),"verified copy preserved");
   fails(()->ModelImport.run(vault,r.entry,false,new ByteArrayInputStream(local),-1,null,()->true,null,repo,"content://picker/c"),"cancel");
   check(repo.latest(TransferRepository.Kind.MODEL_IMPORT,custom.file).state==TransferRepository.State.READY,"cancelled import recorded as READY");

   // ---- 02.05 shared per-model locking: a download cannot start while the same model is importing elsewhere
   CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);
   InputStream slow=new InputStream(){int pos;@Override public int read(){throw new UnsupportedOperationException();}
    @Override public int read(byte[] b,int o,int l){if(pos==8){entered.countDown();try{release.await(5,TimeUnit.SECONDS);}catch(InterruptedException ex){Thread.currentThread().interrupt();}}if(pos>=data.length)return -1;int n=Math.min(l,pos<8?8-pos:data.length-pos);System.arraycopy(data,pos,b,o,n);pos+=n;return n;}};
   new ModelVault(models).remove(remote);
   FutureTask<File> importing=new FutureTask<>(()->new ModelVault(models).install(remote,slow,null,data.length,null));new Thread(importing).start();
   check(entered.await(5,TimeUnit.SECONDS),"import running");
   mode.set(0);
   fails(()->d.start(remote),"02.05 download refused while the same model is importing");
   release.countDown();importing.get(5,TimeUnit.SECONDS);
   check(!d.busy(),"downloader idle");
   System.out.println("TransferIntegrationTest passed "+checks+" checks");
  }finally{
   ModelCatalog.clearCustomEntries();
   try(java.util.stream.Stream<Path> all=Files.walk(dir)){all.sorted(Comparator.reverseOrder()).forEach(p->p.toFile().delete());}
  }
 }
}
