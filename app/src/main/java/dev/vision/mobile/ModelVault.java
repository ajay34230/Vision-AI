package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.concurrent.atomic.AtomicBoolean;
/** Private, verified model files. Import is transactional and never executes downloaded code. */
public final class ModelVault {
 public interface Progress { void update(long processed,long total); }
 private final File root;
 public ModelVault(File root)throws IOException{this.root=root.getCanonicalFile();if(!this.root.isDirectory()&&!this.root.mkdirs())throw new IOException("Cannot create model vault");recover();}
 private void recover(){File[] files=root.listFiles((d,n)->n.endsWith(".previous"));if(files==null)return;for(File backup:files){String name=backup.getName();String original=name.substring(0,name.length()-".previous".length());File dest=new File(root,original);if(!dest.exists()){try{java.nio.file.Files.move(backup.toPath(),dest.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);}catch(java.io.IOException ignored){}}else{try{java.nio.file.Files.deleteIfExists(backup.toPath());}catch(java.io.IOException ignored){}}}
 }
 private File safeTarget(ModelCatalog.Entry e)throws IOException{
  if(e==null||!ModelCatalog.entries().contains(e))throw new IOException("Unknown model");
  String name=e.file;
  if(name==null||name.isEmpty()||name.contains("/")||name.contains("\\")||name.contains("..")||name.startsWith("."))throw new IOException("Unsafe model filename");
  File dest=new File(root,name).getCanonicalFile();
  if(!dest.getParentFile().equals(root))throw new IOException("Model path escapes vault");
  return dest;
 }
 File target(ModelCatalog.Entry e)throws IOException{return safeTarget(e);}
 public synchronized boolean installed(ModelCatalog.Entry e)throws IOException{return target(e).isFile();}
 public synchronized File verified(ModelCatalog.Entry e)throws IOException{File f=target(e);if(!f.isFile())throw new IOException("Model missing");long max=e.bytes>0?e.bytes+32L*1024*1024:ModelCatalog.MAX_CUSTOM_BYTES;if(!ModelCatalog.verify(e,new FileInputStream(f)))throw new IOException("Model missing or checksum mismatch");return f;}
 public synchronized void remove(ModelCatalog.Entry e)throws IOException{Files.deleteIfExists(target(e).toPath());}
 public synchronized File install(ModelCatalog.Entry e,InputStream in)throws IOException{return install(e,in,null);}
 public synchronized File install(ModelCatalog.Entry e,InputStream in,Progress progress)throws IOException{
  if(in==null)throw new IOException("No model data");
  File dest=target(e);
  long bytes=e.bytes>0?e.bytes:ModelCatalog.MAX_CUSTOM_BYTES;
  long max=bytes+32L*1024*1024;
  long needed=max+64L*1024*1024;
  long progressTotal=e.bytes>0?e.bytes:0;
  try{
   if(root.getUsableSpace()<needed)throw new IOException("Insufficient free storage for verified copy");
   copyVerified(in,dest,e.sha256,max,progress,progressTotal);
   return dest;
  }finally{try{in.close();}catch(IOException ignored){}}
 }
 static void copyVerified(InputStream source,File dest,String expected,long max)throws IOException{copyVerified(source,dest,expected,max,null,0);}
 static void copyVerified(InputStream source,File dest,String expected,long max,Progress progress)throws IOException{copyVerified(source,dest,expected,max,progress,0);}
 static void copyVerified(InputStream source,File dest,String expected,long max,Progress progress,long progressTotal)throws IOException{
  File tmp=File.createTempFile("model-",".part",dest.getParentFile());
  try{try(InputStream in=source;FileOutputStream out=new FileOutputStream(tmp)){byte[] b=new byte[128*1024];long total=0;int n;while((n=in.read(b))!=-1){if(n==0)continue;if(total+n>max)throw new IOException("Model too large");out.write(b,0,n);total+=n;if(progress!=null)progress.update(total,progressTotal>0?progressTotal:max);}out.getFD().sync();}
   if(!expected.equals(ModelCatalog.digestGguf(new FileInputStream(tmp),max)))throw new IOException("Model checksum mismatch");
   if(dest.exists()){File backup=new File(dest.getParentFile(),dest.getName()+".previous");Files.move(dest.toPath(),backup.toPath(),StandardCopyOption.REPLACE_EXISTING);try{Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);Files.deleteIfExists(backup.toPath());}catch(IOException ex){Files.move(backup.toPath(),dest.toPath(),StandardCopyOption.REPLACE_EXISTING);throw ex;}}
   else{Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);}
  }finally{Files.deleteIfExists(tmp.toPath());}
 }
}