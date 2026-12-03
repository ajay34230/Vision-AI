package dev.vision.mobile;
import java.io.*;import java.net.*;import java.nio.file.*;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;
public class ModelDownloadsTest {
 static int checks;static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);checks++;}
 interface Action{void run()throws Exception;}static void rejects(Action a)throws Exception{try{a.run();}catch(IOException e){checks++;return;}throw new AssertionError("expected rejection");}
 static void idle(ModelDownloads d)throws Exception{long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(d.busy()&&System.nanoTime()<end)Thread.sleep(5);check(!d.busy(),"worker finished");}
 static class Fake extends HttpURLConnection{
  int code;byte[] data;String range,location;CountDownLatch gate,entered;
  Fake(URL u,int c,byte[] b,String r){super(u);code=c;data=b;range=r;}
  public void disconnect(){} public boolean usingProxy(){return false;}public void connect(){} public int getResponseCode(){return code;}public long getContentLengthLong(){return data.length;}
  public String getHeaderField(String n){return n.equals("Content-Range")?range:n.equals("Location")?location:null;}
  public InputStream getInputStream(){if(gate==null)return new ByteArrayInputStream(data);return new InputStream(){int at;public int read()throws IOException{byte[] a=new byte[1];int n=read(a,0,1);return n<0?-1:a[0]&255;}public int read(byte[] b,int o,int l)throws IOException{if(at==0){int n=Math.min(8,l);System.arraycopy(data,0,b,o,n);at+=n;return n;}entered.countDown();try{if(!gate.await(3,TimeUnit.SECONDS))throw new IOException("gate timeout");}catch(InterruptedException e){throw new IOException(e);}return -1;}};}
 }
 public static void main(String[] args)throws Exception{
  check(AgentDirectory.ALL.size()==9,"all external agents");for(var a:AgentDirectory.ALL){check(a.link.startsWith("https://")&&!a.requirements.isEmpty(),a.name);}
  check(ModelCatalog.entries().size()==9,"nine model records");var e=ModelCatalog.entries().get(0);var research=ModelCatalog.entries().get(2);var big=ModelCatalog.entries().get(3);check(ModelCatalog.find(big.id)==big,"selection");check(ModelCatalog.find("unknown")==null,"unknown id");check(ModelCatalog.researchOnly(research),"research restriction");check(ModelCatalog.requirements(big).contains("12 GiB"),"RAM label");check(ModelCatalog.recommend(16*ModelCatalog.GIB,10*ModelCatalog.GIB,12*ModelCatalog.GIB,true)==big,"large fit");
  check(ModelDownloads.trusted(new URL("https://cas-bridge.xethub.hf.co/file")),"official CDN");for(String u:List.of("http://huggingface.co/x","https://huggingface.co.evil.com/x","https://evil.com/x","https://user@huggingface.co/x","https://huggingface.co:8080/x"))check(!ModelDownloads.trusted(new URL(u)),u);
  check(ModelDownloads.rangeTotal("bytes 8-19/20",8,20)==20,"valid range");for(String r:List.of("bytes 0-19/20","bytes 8-29/30","bytes 8-7/8","bad"))rejects(()->ModelDownloads.rangeTotal(r,8,20));
  check(ModelDownloads.rangeTotal("bytes 8-18/20",8,20)==20,"partial range");
  ModelDownloads.retryBaseMs=1;ModelDownloads.retryMaxMs=5;
  // Download section: a remote test entry whose exact size (12) matches the served bytes; its SHA-256 deliberately does not.
  var dl=new ModelCatalog.Entry("dl-test","dl-test.gguf","https://huggingface.co/x","https://huggingface.co/x/resolve/0123456789012345678901234567890123456789/dl-test.gguf",12,ModelCatalog.GIB,0,"7".repeat(64),"Apache-2.0","Q4_K_M");ModelCatalog.addCustomEntry(dl);
  File root=Files.createTempDirectory("vision-download-test").toFile();File part=new File(root,dl.file+".download.part");AtomicBoolean wifi=new AtomicBoolean(false);AtomicInteger count=new AtomicInteger();AtomicReference<String> requestedRange=new AtomicReference<>();CountDownLatch gate=new CountDownLatch(1),entered=new CountDownLatch(1);byte[] data={'G','G','U','F',3,0,0,0,1,2,3,4};
  ModelDownloads d=new ModelDownloads(root,wifi::get,u->{int n=count.incrementAndGet();if(n==1){Fake f=new Fake(u,200,data,null);f.gate=gate;f.entered=entered;return f;}if(n==2)return new Fake(u,206,Arrays.copyOfRange(data,8,12),"bytes 8-11/12"){@Override public int getResponseCode(){requestedRange.set(getRequestProperty("Range"));return 206;}};return new Fake(u,503,new byte[0],null);});
  try{check(d.snapshot(dl).state==ModelDownloads.State.READY,"initial");rejects(()->d.start(dl));wifi.set(true);rejects(()->d.start(research));d.start(dl);check(entered.await(3,TimeUnit.SECONDS),"first chunk saved");rejects(()->d.start(big));d.pause(dl);check(d.snapshot(dl).state==ModelDownloads.State.PAUSING,"pause requested");gate.countDown();idle(d);check(d.snapshot(dl).state==ModelDownloads.State.PAUSED&&part.length()==8,"partial preserved");
  ModelDownloads reopened=new ModelDownloads(root,wifi::get);check(reopened.snapshot(dl).state==ModelDownloads.State.PAUSED,"restart finds partial");d.start(dl);idle(d);check("bytes=8-".equals(requestedRange.get()),"range resume");check(d.snapshot(dl).state==ModelDownloads.State.FAILED,"bad checksum failure");check(!part.exists(),"bad checksum cleared");check(!new File(root,dl.file).exists(),"unverified bytes not installed");d.start(dl);idle(d);check(d.snapshot(dl).state==ModelDownloads.State.FAILED,"HTTP retry failure");d.cancel(dl);check(d.snapshot(dl).state==ModelDownloads.State.READY,"cancel clears failed state");Files.write(part.toPath(),data);d.cancel(dl);check(!part.exists(),"cancel deletes partial");
  }finally{gate.countDown();for(File f:root.listFiles())f.delete();root.delete();}System.out.println("ModelDownloadsTest passed "+checks+" checks");
 }
}
