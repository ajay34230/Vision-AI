package dev.vision.mobile;
import java.io.*;import java.net.*;import java.nio.file.*;import java.util.*;import java.util.function.BooleanSupplier;import java.util.regex.*;
/** Private, resumable weights-only transfers. One active transfer at a time. No executable installs. */
final class ModelDownloads {
 enum State { READY, DOWNLOADING, PAUSING, PAUSED, VERIFYING, CANCELING, FAILED, INSTALLED }
 static final class Snapshot {
  final State state;final long bytes,total;final String error;
  Snapshot(State s,long b,long t,String e){state=s;bytes=b;total=t;error=e;}
 }
 interface Opener {HttpURLConnection open(URL u)throws IOException;}
 private final File root;private final BooleanSupplier network;private final Opener opener;
 private ModelCatalog.Entry active;private State phase;private volatile boolean pause,cancel;private volatile long total;private volatile HttpURLConnection connection;
 private final Map<String,String> errors=new HashMap<>();
 ModelDownloads(File root,BooleanSupplier network)throws IOException{this(root,network,u->(HttpURLConnection)u.openConnection());}
 ModelDownloads(File root,BooleanSupplier network,Opener opener)throws IOException{this.root=root.getCanonicalFile();this.network=network;this.opener=opener;new ModelVault(root);}
 private File partial(ModelCatalog.Entry e){return new File(root,e.file+".download.part");}
 private File dest(ModelCatalog.Entry e){return new File(root,e.file);}
 private void known(ModelCatalog.Entry e)throws IOException{if(!ModelCatalog.entries().contains(e))throw new IOException("Unknown model");}
 synchronized boolean active(ModelCatalog.Entry e){return active==e;}
 synchronized boolean busy(){return active!=null;}
 synchronized Snapshot snapshot(ModelCatalog.Entry e){long n=partial(e).length();if(active==e)return new Snapshot(phase,n,total,"");if(dest(e).isFile())return new Snapshot(State.INSTALLED,dest(e).length(),dest(e).length(),"");String error=errors.get(e.id);return new Snapshot(error!=null?State.FAILED:n>0?State.PAUSED:State.READY,n,e.bytes,error==null?"":error);}
 synchronized void start(ModelCatalog.Entry e)throws IOException{known(e);if(ModelCatalog.researchOnly(e))throw new IOException("Research-only model: review licence and use external source");if(active!=null)throw new IOException("Another model transfer is active");if(dest(e).isFile())throw new IOException("Model already installed");if(!network.getAsBoolean())throw new IOException("Connect to an allowed network first (check download policy)");long reserve=e.bytes>0?Math.max(0,e.bytes-partial(e).length()):1024L*1024*1024;if(root.getUsableSpace()<reserve+512L*1024*1024)throw new IOException("Insufficient internal storage");active=e;phase=State.DOWNLOADING;pause=false;cancel=false;total=e.bytes;errors.remove(e.id);new Thread(()->run(e),"vision-model-download").start();}
 synchronized void pause(ModelCatalog.Entry e){if(active==e&&phase==State.DOWNLOADING){pause=true;phase=State.PAUSING;}}
 synchronized void cancel(ModelCatalog.Entry e)throws IOException{known(e);if(active==e){cancel=true;phase=State.CANCELING;}else{Files.deleteIfExists(partial(e).toPath());errors.remove(e.id);}}
 static boolean trusted(URL u){String h=u.getHost().toLowerCase(Locale.ROOT);return "https".equals(u.getProtocol())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&(h.equals("huggingface.co")||h.endsWith(".huggingface.co")||h.equals("hf.co")||h.endsWith(".hf.co"));}
 private HttpURLConnection connect(URL u,long offset)throws IOException{for(int i=0;i<8;i++){if(!trusted(u))throw new IOException("Untrusted download host");if(pause||cancel||!network.getAsBoolean())throw new IOException("Transfer stopped or allowed network unavailable");HttpURLConnection c=opener.open(u);connection=c;c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setRequestProperty("Accept-Encoding","identity");if(offset>0)c.setRequestProperty("Range","bytes="+offset+"-");int code=c.getResponseCode();if(code==301||code==302||code==303||code==307||code==308){String loc=c.getHeaderField("Location");c.disconnect();if(loc==null)throw new IOException("Missing redirect location");u=new URL(u,loc);continue;}return c;}throw new IOException("Too many redirects");}
 static long rangeTotal(String value,long offset,long max)throws IOException{Matcher m=Pattern.compile("bytes (\\d+)-(\\d+)/(\\d+)").matcher(value==null?"":value);if(!m.matches())throw new IOException("Invalid Content-Range");try{long start=Long.parseLong(m.group(1)),end=Long.parseLong(m.group(2)),all=Long.parseLong(m.group(3));if(start!=offset||end<start||end!=all-1||all>max)throw new IOException("Unexpected resume range");return all;}catch(NumberFormatException ex){throw new IOException("Invalid range number",ex);}}
 private void run(ModelCatalog.Entry e){File part=partial(e);String failure=null;boolean badHash=false;try{long offset=part.length(),max=e.bytes+32L*1024*1024;if(offset>max)throw new IOException("Partial file too large; cancel to reset");HttpURLConnection c=connect(new URL(e.download),offset);int code=c.getResponseCode();long expected;
  if(code==206){expected=rangeTotal(c.getHeaderField("Content-Range"),offset,max);}else if(code==200){offset=0;expected=c.getContentLengthLong();if(expected<=0||expected>max)throw new IOException("Unexpected download length");}else if(code==416&&offset>0){if(partial(e).length()!=offset)throw new IOException("Resume offset mismatch; cancel to reset");expected=offset;c.disconnect();c=null;}else throw new IOException("Download HTTP "+code);
  total=expected;
  if(c!=null){if(c.getContentEncoding()!=null&&!"identity".equalsIgnoreCase(c.getContentEncoding()))throw new IOException("Unexpected content encoding");try(InputStream in=c.getInputStream();RandomAccessFile out=new RandomAccessFile(part,"rw")){out.setLength(offset);out.seek(offset);byte[] b=new byte[128*1024];long pos=offset;while(!pause&&!cancel){if(!network.getAsBoolean())throw new IOException("Allowed network disconnected; retry to resume");int n=in.read(b);if(n<0)break;if(n>expected-pos)throw new IOException("Download exceeds declared length");out.write(b,0,n);pos+=n;}out.getFD().sync();}finally{c.disconnect();}}
  synchronized(this){if(pause||cancel)return;if(part.length()!=expected)throw new IOException("Incomplete download; retry to resume");phase=State.VERIFYING;}
  badHash=true;if(!ModelCatalog.verify(e,new FileInputStream(part)))throw new IOException("SHA-256 mismatch; retry starts fresh");badHash=false;
  synchronized(this){if(cancel)return;if(dest(e).exists())throw new IOException("Model already installed by another operation");Files.move(part.toPath(),dest(e).toPath(),StandardCopyOption.ATOMIC_MOVE);}
 }catch(Exception ex){failure=ex.getMessage()==null?"Transfer failed":ex.getMessage().replaceAll("https?://\\S+","[download URL]");}finally{HttpURLConnection c=connection;if(c!=null)c.disconnect();connection=null;synchronized(this){if(cancel||badHash){try{Files.deleteIfExists(part.toPath());}catch(IOException ex){failure="Cannot remove partial file";}}if(failure!=null&&!pause&&!cancel)errors.put(e.id,failure);active=null;phase=null;}}}
}
