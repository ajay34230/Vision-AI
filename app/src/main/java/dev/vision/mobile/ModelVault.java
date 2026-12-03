package dev.vision.mobile;
import java.io.*;
import java.nio.file.*;
/** Private, verified model files. Import is transactional and never executes downloaded code. */
public final class ModelVault {
 private final File root;
 public ModelVault(File root)throws IOException{this.root=root.getCanonicalFile();if(!this.root.isDirectory()&&!this.root.mkdirs())throw new IOException("Cannot create model vault");}
 File target(ModelCatalog.Entry e)throws IOException{if(!ModelCatalog.entries().contains(e))throw new IOException("Unknown model");return new File(root,e.file);}
 public boolean installed(ModelCatalog.Entry e)throws IOException{return target(e).isFile();}
 public File verified(ModelCatalog.Entry e)throws IOException{File f=target(e);if(!f.isFile()||!ModelCatalog.verify(e,new FileInputStream(f)))throw new IOException("Model missing or checksum mismatch");return f;}
 public void remove(ModelCatalog.Entry e)throws IOException{Files.deleteIfExists(target(e).toPath());}
 public File install(ModelCatalog.Entry e,InputStream in)throws IOException{try(InputStream src=in){File dest=target(e);if(src==null)throw new IOException("No model data");long bytes=e.bytes>0?e.bytes:8L*1024*1024*1024;long max=bytes+32L*1024*1024;if(root.getUsableSpace()<bytes/4+64L*1024*1024)throw new IOException("Insufficient free storage for verified copy");copyVerified(src,dest,e.sha256,max);return dest;}}
 static void copyVerified(InputStream source,File dest,String expected,long max)throws IOException{
  File tmp=File.createTempFile("model-", ".part",dest.getParentFile());
  try{try(InputStream in=source;FileOutputStream out=new FileOutputStream(tmp)){byte[] b=new byte[128*1024];long total=0;int n;while((n=in.read(b))!=-1){if(n>max-total)throw new IOException("Model too large");out.write(b,0,n);total+=n;}out.getFD().sync();}
   if(!expected.equals(ModelCatalog.digestGguf(new FileInputStream(tmp),max)))throw new IOException("Model checksum mismatch");
   Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
  }finally{Files.deleteIfExists(tmp.toPath());}
 }
}
