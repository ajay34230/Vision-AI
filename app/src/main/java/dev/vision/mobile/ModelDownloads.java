package dev.vision.mobile;
import java.io.*;import java.net.*;import java.nio.file.*;import java.util.*;import java.util.function.BooleanSupplier;import java.util.regex.*;
/** Private, resumable weights-only transfers. One active transfer at a time. No executable installs. */
final class ModelDownloads {
 enum State { READY, DOWNLOADING, PAUSING, PAUSED, VERIFYING, CANCELING, FAILED, INSTALLED }
 static final class Snapshot {
  final State state;final long bytes,total;final String error;
  /** Measured bytes/second and seconds remaining; -1 when not measured. */
  final long rate,eta;final String note;
  Snapshot(State s,long b,long t,String e){this(s,b,t,e,-1,-1,"");}
  Snapshot(State s,long b,long t,String e,long rate,long eta,String note){state=s;bytes=b;total=t;error=e==null?"":e;this.rate=rate;this.eta=eta;this.note=note==null?"":note;}
 }
 interface Opener {HttpURLConnection open(URL u)throws IOException;}
 private final File root;private final BooleanSupplier network;private final Opener opener;
 private ModelCatalog.Entry active;private State phase;private volatile boolean pause,cancel;private volatile long total;private volatile HttpURLConnection connection;private volatile long rate=-1;private volatile String note="";
 private final Map<String,String> errors=new HashMap<>();
 /** 02.02/02.03: persistent ledger shared with imports; one instance per directory per process. */
 private final TransferRepository transfers;private volatile long ledgerAt;private volatile String ledgerError;
 interface IO{void run()throws IOException;}
 ModelDownloads(File root,BooleanSupplier network)throws IOException{this(root,network,u->(HttpURLConnection)u.openConnection());}
 ModelDownloads(File root,BooleanSupplier network,Opener opener)throws IOException{this.root=root.getCanonicalFile();this.network=network;this.opener=opener;new ModelVault(root);transfers=TransferRepository.shared(new File(this.root,".transfers"));transfers.recoverInterrupted();migrate();}
 TransferRepository transfers(){return transfers;}
 String ledgerError(){return ledgerError;}
 static String opId(ModelCatalog.Entry e){return "download-"+e.file;}
 private void ledger(IO step){try{step.run();}catch(IOException|RuntimeException ex){ledgerError=ex.getMessage();}}
 private static TransferRepository.Source source(ModelCatalog.Entry e){return new TransferRepository.Source("https",e.download,Math.max(0,e.bytes),e.bytes>0,e.sha256,"","","wifi-only");}
 /** Returns the download operation for {@code e}, replacing finished or stale-identity records. */
 private TransferRepository.Operation ensureOp(ModelCatalog.Entry e,TransferRepository.State initial)throws IOException{String id=opId(e);TransferRepository.Operation op=transfers.get(id);
  if(op!=null&&(op.state==TransferRepository.State.INSTALLED||!e.sha256.equals(op.source.sha256)||!e.download.equals(op.source.uri))){transfers.remove(id);op=null;}
  if(op==null)op=transfers.create(id,TransferRepository.Kind.MODEL_DOWNLOAD,source(e),new TransferRepository.Destination("models",e.file,partial(e).getName(),""),new TransferRepository.Metadata(e.minRam,e.minAvailable,e.license,e.quant,true),initial);
  return op;}
 /** 02.06: partial files from before the ledger existed (or after a crash) get a resumable PAUSED record with their real size. */
 private void migrate(){for(ModelCatalog.Entry e:ModelCatalog.entries()){if(!remote(e))continue;File part=partial(e);if(!part.isFile()||dest(e).isFile())continue;ledger(()->{TransferRepository.Operation op=ensureOp(e,TransferRepository.State.PAUSED);if(op.state!=TransferRepository.State.INSTALLED)transfers.reconcile(op.id,part.length());});}}
 private File partial(ModelCatalog.Entry e){return new File(root,e.file+".download.part");}
 private File dest(ModelCatalog.Entry e){return new File(root,e.file);}
 static boolean remote(ModelCatalog.Entry e){return e!=null&&e.download!=null&&e.download.startsWith("https://");}
 private void known(ModelCatalog.Entry e)throws IOException{if(!ModelCatalog.entries().contains(e))throw new IOException("Unknown model");}
 synchronized boolean active(ModelCatalog.Entry e){return active==e;}
 synchronized boolean busy(){return active!=null;}
 synchronized Snapshot snapshot(ModelCatalog.Entry e){long n=partial(e).length();if(active==e){long r=rate;long eta=r>0&&total>0?new TransferAdvanced.Metrics(r,1000).etaSeconds(Math.max(0,total-n)):-1;return new Snapshot(phase,n,total,"",r,eta,note);}if(dest(e).isFile())return new Snapshot(State.INSTALLED,dest(e).length(),dest(e).length(),"");String error=errors.get(e.id);if(error==null){TransferRepository.Operation op=transfers.get(opId(e));if(op!=null&&op.state==TransferRepository.State.FAILED)error=op.lastErrorMessage.isEmpty()?"Transfer failed":op.lastErrorMessage;}return new Snapshot(error!=null?State.FAILED:n>0?State.PAUSED:State.READY,n,e.bytes,error==null?"":error,-1,-1,pausedNotes.getOrDefault(e.id,""));}
 synchronized void start(ModelCatalog.Entry e)throws IOException{known(e);if(!remote(e))throw new IOException("Local-only model: import the GGUF file instead of downloading");if(ModelCatalog.researchOnly(e))throw new IOException("Research-only model: review licence and use external source");if(active!=null)throw new IOException("Another model transfer is active");if(dest(e).isFile())throw new IOException("Model already installed");if(new ModelVault(root).importing(e))throw new IOException("This model is being imported; wait for the import to finish");if(!network.getAsBoolean())throw new IOException("Connect to an allowed network first (check download policy)");long reserve=e.bytes>0?Math.max(0,e.bytes-partial(e).length()):1024L*1024*1024;if(root.getUsableSpace()<reserve+512L*1024*1024)throw new IOException("Insufficient internal storage");TransferRepository.Operation op=ensureOp(e,TransferRepository.State.READY);if(op.state!=TransferRepository.State.DOWNLOADING)transfers.start(op.id);transfers.reconcile(op.id,partial(e).length());active=e;phase=State.DOWNLOADING;pause=false;cancel=false;total=e.bytes;errors.remove(e.id);pausedNotes.remove(e.id);if(waitingForNetwork==e)waitingForNetwork=null;ledgerAt=0;new Thread(()->run(e),"vision-model-download").start();}
 synchronized void pause(ModelCatalog.Entry e){if(waitingForNetwork==e&&active!=e){waitingForNetwork=null;pausedNotes.remove(e.id);return;}if(active==e&&phase==State.DOWNLOADING){waitingForNetwork=null;pausedNotes.remove(e.id);pause=true;phase=State.PAUSING;ledger(()->transfers.pause(opId(e)));}}
 synchronized void cancel(ModelCatalog.Entry e)throws IOException{known(e);if(waitingForNetwork==e)waitingForNetwork=null;pausedNotes.remove(e.id);if(active==e){cancel=true;phase=State.CANCELING;}else{Files.deleteIfExists(partial(e).toPath());errors.remove(e.id);TransferRepository.Operation op=transfers.get(opId(e));if(op!=null&&op.state!=TransferRepository.State.READY&&op.state!=TransferRepository.State.INSTALLED)ledger(()->transfers.cancel(op.id));}}
 static boolean trusted(URL u){String h=u.getHost().toLowerCase(Locale.ROOT);return "https".equals(u.getProtocol())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&(h.equals("huggingface.co")||h.endsWith(".huggingface.co")||h.equals("hf.co")||h.endsWith(".hf.co"));}
 private HttpURLConnection connect(URL u,long offset,String validator)throws IOException{for(int i=0;i<8;i++){if(!trusted(u))throw new IOException("Untrusted download host");if(pause||cancel)throw new IOException("Transfer stopped");if(!network.getAsBoolean())throw new PolicyPause();HttpURLConnection c=opener.open(u);connection=c;c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setRequestProperty("Accept-Encoding","identity");if(offset>0){c.setRequestProperty("Range","bytes="+offset+"-");if(validator!=null&&!validator.isEmpty())c.setRequestProperty("If-Range",validator);}int code=c.getResponseCode();if(code==301||code==302||code==303||code==307||code==308){String loc=c.getHeaderField("Location");c.disconnect();if(loc==null)throw new IOException("Missing redirect location");u=new URL(u,loc);continue;}return c;}throw new IOException("Too many redirects");}
 static long rangeTotal(String value,long offset,long max)throws IOException{Matcher m=Pattern.compile("bytes (\\d+)-(\\d+)/(\\d+)").matcher(value==null?"":value);if(!m.matches())throw new IOException("Invalid Content-Range");try{long start=Long.parseLong(m.group(1)),end=Long.parseLong(m.group(2)),all=Long.parseLong(m.group(3));if(start!=offset||end<start||all<=end||all>max)throw new IOException("Unexpected resume range");return all;}catch(NumberFormatException ex){throw new IOException("Invalid range number",ex);}}
 /** 03.09: base/max backoff between automatic retries (tests shorten these). */
 static volatile long retryBaseMs=2000,retryMaxMs=30000;
 /** Thrown for HTTP status failures so retry classification sees the code. */
 /** The remote file changed under a resumable transfer; the partial was discarded and the transfer restarts from 0. */
 /** 03.14: the active network no longer satisfies the download policy; the transfer pauses instead of failing. */
 static final class PolicyPause extends IOException{PolicyPause(){super(TransferSupport.pauseReason(TransferSupport.NetworkChangeReason.POLICY_CHANGED));}}
 /** Model paused automatically because of network policy; resumed by {@link #networkChanged()}. */
 private ModelCatalog.Entry waitingForNetwork;
 /** 03.13: decides whether an automatic resume may proceed (e.g. not on metered data without the user's confirmation). */
 volatile java.util.function.Predicate<ModelCatalog.Entry> resumeGate=e->true;
 private final Map<String,String> pausedNotes=new HashMap<>();
 static final String WAITING_NOTE="Paused: waiting for Wi-Fi or an allowed network (resumes automatically)";
 /** Bytes still to download for {@code e}, or -1 when the size is unknown. */
 synchronized long remaining(ModelCatalog.Entry e){return e.bytes>0?Math.max(0,e.bytes-partial(e).length()):-1;}
 synchronized boolean waitingForNetwork(ModelCatalog.Entry e){return waitingForNetwork==e;}
 /** The model a background transfer is working on (active or waiting for an allowed network), or null. */
 synchronized ModelCatalog.Entry current(){return active!=null?active:waitingForNetwork;}
 /** 03.19: true while a foreground service must keep the process alive for a user-started transfer. */
 synchronized boolean hasWork(){return active!=null||waitingForNetwork!=null;}
 /**
  * Called by the platform on every connectivity change. Pauses the active transfer when the policy is violated and
  * resumes a policy-paused transfer once an allowed network is back. Returns true if it resumed a transfer.
  */
 synchronized boolean networkChanged(){
  boolean ok=network.getAsBoolean();
  if(active!=null&&!ok&&!pause&&!cancel){waitingForNetwork=active;pause=true;phase=State.PAUSING;pausedNotes.put(active.id,WAITING_NOTE);ledger(()->transfers.pause(opId(active)));HttpURLConnection c=connection;if(c!=null)c.disconnect();return false;}
  if(active==null&&ok&&waitingForNetwork!=null&&resumeGate.test(waitingForNetwork)){ModelCatalog.Entry e=waitingForNetwork;waitingForNetwork=null;try{start(e);return true;}catch(IOException ex){errors.put(e.id,ex.getMessage());pausedNotes.remove(e.id);}}
  return false;
 }
 static final class RemoteChanged extends IOException{RemoteChanged(){super("Remote file changed; restarting download from the beginning");}}
 /** Strong ETag usable as an If-Range validator; weak or absent validators return "". */
 static String strongEtag(String v){if(v==null)return "";v=v.trim();if(v.startsWith("W/")||v.length()<2||v.length()>256||!v.startsWith("\"")||!v.endsWith("\"")||!v.matches("[\\x21-\\x7e]+"))return "";return v;}
 private volatile String validator="";
 static final class HttpStatus extends IOException{final int code;HttpStatus(int code){super("Download HTTP "+code);this.code=code;}}

 private void run(ModelCatalog.Entry e){
  File part=partial(e);String failure=null;boolean badHash=false;
  try{
   long max=e.bytes>0?e.bytes+32L*1024*1024:ModelCatalog.MAX_CUSTOM_BYTES;
   if(part.length()>max)throw new IOException("Partial file too large; cancel to reset");
   long expectedTotal=e.bytes>0?e.bytes:0;
   int failures=0,restarts=0;
   TransferRepository.Operation known=transfers.get(opId(e));validator=known==null?"":strongEtag(known.source.etag);
   while(true){
    if(pause||cancel)return;
    long offset=part.length();
    if(expectedTotal>0&&offset>=expectedTotal)break;
    try{
     long got=transferChunk(e,part,offset,max);
     if(got<0){expectedTotal=offset;break;}            // 416: server says the partial is already complete
     expectedTotal=total;
     if(pause||cancel)return;
     if(part.length()<=offset&&part.length()<expectedTotal)throw new IOException("No download progress");
     if(part.length()>offset)failures=0;               // progress resets the consecutive-failure budget
    }catch(RemoteChanged changed){
     restarts++;if(restarts>2)throw new IOException("Remote file keeps changing; try again later");
     note=changed.getMessage();continue;
    }catch(IOException ex){
     if(pause||cancel)return;
     if(ex instanceof PolicyPause||!network.getAsBoolean()){
      synchronized(this){if(!cancel){waitingForNetwork=e;pause=true;phase=State.PAUSING;pausedNotes.put(e.id,WAITING_NOTE);ledger(()->transfers.pause(opId(e)));}}
      return;
     }
     int code=ex instanceof HttpStatus?((HttpStatus)ex).code:0;
     failures++;
     if(!TransferAdvanced.Retry.retryable(code,ex.getMessage())||failures>=TransferAdvanced.Retry.maxAttempts())throw ex;
     long wait=TransferAdvanced.Retry.backoffMs(failures,retryBaseMs,retryMaxMs);
     note="Connection problem; retrying in "+Math.max(1,wait/1000)+" s (attempt "+(failures+1)+"/"+TransferAdvanced.Retry.maxAttempts()+")";
     sleepUnlessStopped(wait);note="";
    }
   }
   synchronized(this){if(pause||cancel)return;if(part.length()!=total)throw new IOException("Incomplete download; retry to resume");phase=State.VERIFYING;rate=-1;long done=part.length();ledger(()->{transfers.updateProgress(opId(e),done,0);transfers.beginVerification(opId(e));});}
   badHash=true;
   if(!ModelCatalog.verify(e,new FileInputStream(part)))throw new IOException("SHA-256 mismatch; retry starts fresh");
   badHash=false;
   synchronized(this){if(cancel)return;if(dest(e).exists())throw new IOException("Model already installed by another operation");Files.move(part.toPath(),dest(e).toPath(),StandardCopyOption.ATOMIC_MOVE);long size=dest(e).length();ledger(()->{transfers.updateProgress(opId(e),size,size);transfers.markInstalled(opId(e),e.file);});}
  }catch(Exception ex){failure=ex.getMessage()==null?"Transfer failed":ex.getMessage().replaceAll("https?://\\S+","[download URL]");}
  finally{
   HttpURLConnection c=connection;if(c!=null)c.disconnect();connection=null;
   synchronized(this){
    if(cancel||badHash){try{Files.deleteIfExists(part.toPath());}catch(IOException ex){failure="Cannot remove partial file";}}
    if(failure!=null&&!pause&&!cancel)errors.put(e.id,failure);String id=opId(e);String why=failure;
    if(cancel)ledger(()->transfers.cancel(id));
    else if(pause)ledger(()->{transfers.reconcile(id,part.length());transfers.completePause(id);});
    else if(why!=null)ledger(()->transfers.markFailed(id,"download",why));
    active=null;phase=null;rate=-1;note="";
   }
  }
 }

 /** One HTTP request from {@code offset}. Returns bytes written, or -1 when the server reports the range complete (416). */
 private long transferChunk(ModelCatalog.Entry e,File part,long offset,long max)throws IOException{
  HttpURLConnection c=connect(new URL(e.download),offset,validator);
  try{
   int code=c.getResponseCode();long chunkBytes;
   String etag=strongEtag(c.getHeaderField("ETag"));
   if(code==206&&!validator.isEmpty()&&!etag.isEmpty()&&!etag.equals(validator)){
    // Server ignored If-Range and sent bytes of a different version: never splice them onto the old partial.
    try(RandomAccessFile out=new RandomAccessFile(part,"rw")){out.setLength(0);}
    remember(e,"");throw new RemoteChanged();
   }
   if(code==200&&offset>0&&!validator.isEmpty()&&!etag.isEmpty()&&!etag.equals(validator))note="Remote file changed; restarted from the beginning";
   if((code==200||code==206)&&!etag.equals(validator))remember(e,etag);
   if(code==206){long all=rangeTotal(c.getHeaderField("Content-Range"),offset,max);total=all;long cl=c.getContentLengthLong();chunkBytes=cl>0?cl:all-offset;if(chunkBytes<=0)throw new IOException("Empty range response");if(offset+chunkBytes>all)throw new IOException("Range response longer than declared total");}
   else if(code==200){offset=0;long all=c.getContentLengthLong();if(all<=0||all>max)throw new IOException("Unexpected download length");total=all;chunkBytes=all;}
   else if(code==416&&offset>0){if(part.length()!=offset)throw new IOException("Resume offset mismatch; cancel to reset");total=offset;return -1;}
   else throw new HttpStatus(code);
   if(c.getContentEncoding()!=null&&!"identity".equalsIgnoreCase(c.getContentEncoding()))throw new IOException("Unexpected content encoding");
   long pos=offset;
   try(InputStream in=c.getInputStream();RandomAccessFile out=new RandomAccessFile(part,"rw")){
    out.setLength(offset);out.seek(offset);byte[] b=new byte[128*1024];long limit=offset+chunkBytes;
    long windowAt=System.currentTimeMillis(),windowBytes=pos;
    while(!pause&&!cancel){
     if(!network.getAsBoolean())throw new PolicyPause();
     int n=in.read(b);if(n<0)break;
     if(pos+n>limit)throw new IOException("Download exceeds declared length");
     out.write(b,0,n);pos+=n;
     long now=System.currentTimeMillis();
     if(now-windowAt>=1000){ // 03.15/03.16: measured from bytes actually written in the last window
      long sample=new TransferAdvanced.Metrics(pos-windowBytes,now-windowAt).rateBytesPerSecond();
      rate=rate<0?sample:(rate*7+sample*3)/10;windowAt=now;windowBytes=pos;
     }
     if(now-ledgerAt>=1000){ledgerAt=now;long done=pos;ledger(()->transfers.updateProgress(opId(e),done,0));}
    }
    out.getFD().sync();
   }
   return pos-offset;
  }finally{c.disconnect();}
 }
 private void remember(ModelCatalog.Entry e,String etag){validator=etag;ledger(()->transfers.updateIdentity(opId(e),etag,""));}
 private void sleepUnlessStopped(long ms)throws IOException{long end=System.currentTimeMillis()+ms;while(!pause&&!cancel&&System.currentTimeMillis()<end){try{Thread.sleep(Math.min(50,Math.max(1,end-System.currentTimeMillis())));}catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IOException("Interrupted");}}}

 /** 03.15–03.17: one status line from measured values only; nothing is estimated without a measurement. */
 static String describe(Snapshot s){
  StringBuilder b=new StringBuilder();
  switch(s.state){case DOWNLOADING:b.append("Downloading");break;case VERIFYING:b.append("Verifying SHA-256");break;case PAUSING:b.append("Pausing");break;case PAUSED:b.append("Paused");break;case CANCELING:b.append("Cancelling");break;case FAILED:b.append("Failed");break;case INSTALLED:b.append("Installed and verified");break;default:b.append("Not downloaded");}
  if(s.state!=State.INSTALLED&&s.bytes>0||s.state==State.DOWNLOADING)b.append(" • ").append(mb(s.bytes)).append(s.total>0?" / "+mb(s.total):"");
  else if(s.state==State.INSTALLED)b.append(" • ").append(mb(s.bytes));
  if(s.state==State.DOWNLOADING&&s.rate>0){b.append(" • ").append(mb(s.rate)).append("/s");if(s.eta>=0)b.append(" • ").append(duration(s.eta)).append(" left");}
  if(!s.note.isEmpty())b.append("\n").append(s.note);
  if(!s.error.isEmpty())b.append("\n").append(s.error);
  return b.toString();
 }
 static String mb(long bytes){return bytes>=1_000_000_000L?String.format(Locale.ROOT,"%.2f GB",bytes/1e9):String.format(Locale.ROOT,"%.1f MB",bytes/1e6);}
 static String duration(long sec){if(sec<60)return sec+" s";if(sec<3600)return (sec/60)+" min "+(sec%60)+" s";return (sec/3600)+" h "+(sec%3600/60)+" min";}

}
