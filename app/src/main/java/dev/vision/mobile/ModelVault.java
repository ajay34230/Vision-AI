package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Private, verified model files. Imports are staged, verified and committed transactionally:
 * a failed or cancelled replacement never removes the previously installed verified copy, and the
 * caller's source stream is only read (never moved or deleted).
 *
 * All instances that point at the same directory share one lock and one set of in-flight targets,
 * so short-lived instances created by the UI cannot race each other.
 */
public final class ModelVault {
 public interface Progress { /** total is -1 when the source size is unknown. */ void update(long processed,long total); /** Copy finished; SHA-256 verification starts. */ default void verifying(){} }
 /** Polled during a copy; returning true aborts it without touching the installed copy. */
 public interface Cancel { boolean cancelled(); }

 static final String PART_SUFFIX=".vimport", PREVIOUS_SUFFIX=".previous";
 /** Only files matching this are vault staging files; other partials (e.g. resumable downloads) are never touched. */
 private static final java.util.regex.Pattern LEGACY_STAGING=java.util.regex.Pattern.compile("model-\\d+\\.part");
 private static final java.util.regex.Pattern STAGING=java.util.regex.Pattern.compile("(.+)\\.[0-9a-f]{32}\\.vimport");
 /** Free space that must remain during and after a copy so the OS and app stay usable. */
 static final long RESERVE_BYTES=64L*1024*1024;
 static final long SPACE_CHECK_INTERVAL=32L*1024*1024;
 static final long PROGRESS_INTERVAL_MS=150; // ~6-7 UI updates per second

 private static final ConcurrentHashMap<String,Object> LOCKS=new ConcurrentHashMap<>();
 private static final Set<String> ACTIVE=ConcurrentHashMap.newKeySet();

 /** Free-space probe; replaceable in tests. */
 interface Space { long usable(File dir); }
 static volatile Space space=File::getUsableSpace;

 private final File root;
 private final Object lock;

 public ModelVault(File root)throws IOException{
  this.root=root.getCanonicalFile();
  if(!this.root.isDirectory()&&!this.root.mkdirs())throw new IOException("Cannot create model vault");
  lock=LOCKS.computeIfAbsent(this.root.getPath(),k->new Object());
  recover();
 }

 /** Restores interrupted replacements and removes abandoned staging files that no running import owns. */
 private void recover(){
  synchronized(lock){
   File[] files=root.listFiles();if(files==null)return;
   for(File f:files){
    String name=f.getName();
    if(name.endsWith(PREVIOUS_SUFFIX)){
     File dest=new File(root,name.substring(0,name.length()-PREVIOUS_SUFFIX.length()));
     if(ACTIVE.contains(dest.getPath()))continue;
     try{
      // dest only ever appears through an atomic move of a verified staging file,
      // so if it exists the replacement committed and the backup is obsolete.
      if(!dest.exists())Files.move(f.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);
      else Files.deleteIfExists(f.toPath());
     }catch(IOException ignored){}
    }else{
     String owner=ownerOfPart(name);
     if(owner==null||!owner.isEmpty()&&ACTIVE.contains(new File(root,owner).getPath()))continue;
     try{Files.deleteIfExists(f.toPath());}catch(IOException ignored){}
    }
   }
  }
 }
 /** Staging files are named "&lt;target&gt;.&lt;32 hex&gt;.vimport"; returns the target name or null. */
 static String ownerOfPart(String name){
  java.util.regex.Matcher m=STAGING.matcher(name);
  if(m.matches())return m.group(1);
  // Staging files of the previous implementation (File.createTempFile("model-",".part")) have no owner.
  return LEGACY_STAGING.matcher(name).matches()?"":null;
 }

 private File safeTarget(ModelCatalog.Entry e)throws IOException{
  if(e==null||!ModelCatalog.entries().contains(e))throw new IOException("Unknown model");
  String name=e.file;
  if(name==null||name.isEmpty()||name.contains("/")||name.contains("\\")||name.contains("..")||name.startsWith(".")||name.endsWith(PART_SUFFIX)||name.endsWith(PREVIOUS_SUFFIX))throw new IOException("Unsafe model filename");
  File dest=new File(root,name).getCanonicalFile();
  if(!dest.getParentFile().equals(root))throw new IOException("Model path escapes vault");
  return dest;
 }
 File target(ModelCatalog.Entry e)throws IOException{return safeTarget(e);}

 public boolean installed(ModelCatalog.Entry e)throws IOException{File f=target(e);synchronized(lock){return f.isFile();}}
 public boolean importing(ModelCatalog.Entry e)throws IOException{return ACTIVE.contains(target(e).getPath());}

 public File verified(ModelCatalog.Entry e)throws IOException{
  File f=target(e);
  synchronized(lock){
   if(!f.isFile())throw new IOException("Model missing");
   if(!ModelCatalog.verify(e,new FileInputStream(f)))throw new IOException("Model missing or checksum mismatch");
   return f;
  }
 }

 /** Deletes only the installed weights; catalogue registration is untouched. Refused while the same model is importing. */
 public boolean remove(ModelCatalog.Entry e)throws IOException{
  File f=target(e);
  synchronized(lock){
   if(ACTIVE.contains(f.getPath()))throw new IOException("This model is busy (import or export in progress)");
   return Files.deleteIfExists(f.toPath());
  }
 }

 /**
  * 04.05: streams the installed copy to {@code out} (the stream is always closed), hashing while copying. The model
  * is marked busy so it cannot be replaced or deleted mid-export. Throws if the installed copy no longer matches its
  * SHA-256; the caller must then discard the destination. Returns the number of bytes written.
  */
 public long export(ModelCatalog.Entry e,OutputStream out,Progress progress,Cancel cancel)throws IOException{
  try(OutputStream o=out){
   if(o==null)throw new IOException("Cannot open export destination");
   File f=target(e);
   if(!ACTIVE.add(f.getPath()))throw new IOException("This model is busy (import or export in progress)");
   try{
    if(!f.isFile())throw new IOException("Model not installed");
    long total=f.length(),done=0;Throttle throttle=new Throttle(progress,total);
    java.security.MessageDigest md;try{md=java.security.MessageDigest.getInstance("SHA-256");}catch(java.security.NoSuchAlgorithmException x){throw new IOException(x);}
    try(InputStream in=new FileInputStream(f)){
     byte[] b=new byte[128*1024];int n;
     while((n=in.read(b))!=-1){if(cancel!=null&&cancel.cancelled())throw new InterruptedIOException("Export cancelled");md.update(b,0,n);o.write(b,0,n);done+=n;throttle.update(done,false);}
    }
    o.flush();throttle.update(done,true);
    if(progress!=null)progress.verifying();
    StringBuilder hex=new StringBuilder();for(byte x:md.digest())hex.append(String.format(Locale.ROOT,"%02x",x&255));
    if(!hex.toString().equals(e.sha256))throw new IOException("The installed copy no longer matches its SHA-256; the export was discarded. Download or import this model again.");
    if(done!=total)throw new IOException("Installed file changed during export");
    return done;
   }finally{ACTIVE.remove(f.getPath());}
  }
 }
 public File install(ModelCatalog.Entry e,InputStream in)throws IOException{return install(e,in,null,-1,null);}
 public File install(ModelCatalog.Entry e,InputStream in,Progress progress)throws IOException{return install(e,in,progress,-1,null);}

 /**
  * Copies {@code in} into a private staging file, verifies GGUF header, size and SHA-256, and only then
  * atomically replaces any existing copy. The stream is always closed. On any failure or cancellation the
  * previously installed file (if any) is left exactly as it was.
  *
  * @param sourceSize size reported by the source (e.g. SAF OpenableColumns.SIZE) or -1 if unknown;
  *                   when known, the copied byte count must match it exactly.
  */
 public File install(ModelCatalog.Entry e,InputStream in,Progress progress,long sourceSize,Cancel cancel)throws IOException{
  try(InputStream source=in){
   if(source==null)throw new IOException("No model data");
   File dest=target(e);
   long max=maxBytes(e);
   if(sourceSize>max)throw new IOException("Model file is larger than allowed for this entry");
   if(sourceSize>=0&&sourceSize<8)throw new IOException("File is too small to be a GGUF model");
   long expected=sourceSize>=0?sourceSize:(e.bytes>0?e.bytes:-1);
   if(!ACTIVE.add(dest.getPath()))throw new IOException("This model is busy (import or export in progress)");
   File tmp=null;
   try{
    long free=space.usable(root);
    long needed=(expected>0?expected:0)+RESERVE_BYTES;
    if(free<needed)throw new IOException("Insufficient free storage: need "+mb(needed)+" MB, have "+mb(free)+" MB");
    tmp=new File(root,dest.getName()+"."+UUID.randomUUID().toString().replace("-","")+PART_SUFFIX);
    long copied=copy(source,tmp,max,progress,expected,cancel);
    if(sourceSize>=0&&copied!=sourceSize)throw new IOException("Copied "+copied+" bytes but source reported "+sourceSize+" (truncated or changed source)");
    if(e.bytes>0&&copied!=e.bytes)throw new IOException("File is "+copied+" bytes; this model must be exactly "+e.bytes+" bytes");
    if(progress!=null)progress.verifying();
    if(!e.sha256.equals(ModelCatalog.digestGguf(cancellable(new FileInputStream(tmp),cancel),max)))throw new IOException("Model checksum mismatch");
    if(cancel!=null&&cancel.cancelled())throw new InterruptedIOException("Import cancelled");
    commit(tmp,dest);
    return dest;
   }finally{
    if(tmp!=null)Files.deleteIfExists(tmp.toPath());
    ACTIVE.remove(dest.getPath());
   }
  }
 }
 /** 04.04: verification of a multi-GB file takes seconds, so it honours Cancel too. */
 static InputStream cancellable(InputStream in,Cancel cancel){
  if(cancel==null)return in;
  return new FilterInputStream(in){
   @Override public int read()throws IOException{check();return super.read();}
   @Override public int read(byte[] b,int off,int len)throws IOException{check();return super.read(b,off,len);}
   private void check()throws IOException{if(cancel.cancelled())throw new InterruptedIOException("Import cancelled");}
  };
 }
 /** Catalogue sizes are exact (audited upstream, or the verified size of a custom import). */
 static long maxBytes(ModelCatalog.Entry e){return e.bytes>0?e.bytes:ModelCatalog.MAX_CUSTOM_BYTES;}
 private static long mb(long b){return b/1_000_000;}

 private long copy(InputStream in,File tmp,long max,Progress progress,long progressTotal,Cancel cancel)throws IOException{
  Throttle throttle=new Throttle(progress,progressTotal);
  long total=0,nextSpaceCheck=SPACE_CHECK_INTERVAL;
  try(FileOutputStream out=new FileOutputStream(tmp)){
   byte[] b=new byte[128*1024];int n;
   while((n=in.read(b))!=-1){
    if(cancel!=null&&cancel.cancelled())throw new InterruptedIOException("Import cancelled");
    if(n==0)continue;
    if(total+n>max)throw new IOException("Model too large");
    out.write(b,0,n);total+=n;
    if(total>=nextSpaceCheck){nextSpaceCheck=total+SPACE_CHECK_INTERVAL;if(space.usable(root)<RESERVE_BYTES)throw new IOException("Storage nearly full; import stopped to protect the device");}
    throttle.update(total,false);
   }
   out.getFD().sync();
  }
  throttle.update(total,true);
  return total;
 }

 /** Atomically swaps a verified staging file into place, restoring the original on failure. */
 private void commit(File tmp,File dest)throws IOException{
  synchronized(lock){
   if(!dest.exists()){Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);return;}
   File backup=new File(root,dest.getName()+PREVIOUS_SUFFIX);
   Files.move(dest.toPath(),backup.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
   try{Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);}
   catch(IOException ex){
    try{Files.move(backup.toPath(),dest.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(IOException restore){ex.addSuppressed(restore);}
    throw ex;
   }
   Files.deleteIfExists(backup.toPath());
  }
 }

 /** Delivers progress at most every {@link #PROGRESS_INTERVAL_MS} plus one final update. */
 static final class Throttle {
  private final Progress p;private final long total;private long last=Long.MIN_VALUE/2;
  Throttle(Progress p,long total){this.p=p;this.total=total;}
  void update(long done,boolean force){
   if(p==null)return;long now=System.nanoTime()/1_000_000;
   if(!force&&now-last<PROGRESS_INTERVAL_MS)return;
   last=now;p.update(done,total);
  }
 }

 /** Verified copy into an arbitrary {@code dest} (used by tests and legacy callers); same staging/commit rules. */
 static void copyVerified(InputStream source,File dest,String expected,long max)throws IOException{
  File d=dest.getCanonicalFile();
  ModelVault v=new ModelVault(d.getParentFile());
  File tmp=new File(v.root,d.getName()+"."+UUID.randomUUID().toString().replace("-","")+PART_SUFFIX);
  try(InputStream in=source){
   if(in==null)throw new IOException("No model data");
   v.copy(in,tmp,max,null,-1,null);
   if(!expected.equals(ModelCatalog.digestGguf(new FileInputStream(tmp),max)))throw new IOException("Model checksum mismatch");
   v.commit(tmp,d);
  }finally{Files.deleteIfExists(tmp.toPath());}
 }
}
