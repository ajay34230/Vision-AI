package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Phase 01 regression suite: transactional import, data preservation, storage, progress and catalogue validation. */
public class ModelImportTest {
 static int checks;
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);checks++;}
 interface Body{void run()throws Exception;}
 static void fails(Body b,String why){try{b.run();}catch(Exception|AssertionError e){if(e instanceof AssertionError)throw (AssertionError)e;checks++;return;}throw new AssertionError("expected failure: "+why);}

 static byte[] gguf(int payload,int seed){byte[] b=new byte[8+payload];b[0]='G';b[1]='G';b[2]='U';b[3]='F';b[4]=3;Random r=new Random(seed);for(int i=8;i<b.length;i++)b[i]=(byte)r.nextInt();return b;}
 static String sha(byte[] b)throws IOException{return ModelCatalog.digestGguf(new ByteArrayInputStream(b),Long.MAX_VALUE);}
 static ModelCatalog.Entry custom(String id,byte[] data)throws IOException{String h=sha(data);return new ModelCatalog.Entry(id,"custom-"+h+".gguf","user-provided","user-provided",0L,ModelCatalog.GIB,ModelCatalog.GIB/2,h,"Custom","Unknown");}
 static final class Tracking extends FilterInputStream{boolean closed;Tracking(InputStream in){super(in);}@Override public void close()throws IOException{closed=true;super.close();}}
 /** Header followed by zeros, generated lazily. */
 static final class Big extends InputStream{final long size;long pos;Big(long size){this.size=size;}
  @Override public int read(){if(pos>=size)return -1;int v=pos<8?new byte[]{'G','G','U','F',3,0,0,0}[(int)pos]:0;pos++;return v&255;}
  @Override public int read(byte[] b,int off,int len){if(pos>=size)return -1;int n=(int)Math.min(len,size-pos);for(int i=0;i<n;i++)b[off+i]=(byte)(pos+i<8?new byte[]{'G','G','U','F',3,0,0,0}[(int)(pos+i)]:0);pos+=n;return n;}}

 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("vision-import");
  ModelVault.Space realSpace=ModelVault.space;
  try{
   ModelCatalog.clearCustomEntries();
   File vaultDir=dir.resolve("models").toFile();
   ModelVault vault=new ModelVault(vaultDir);

   // ---- 01.01-01.03 failed replacement preserves the existing verified model
   byte[] good=gguf(4096,1);ModelCatalog.Entry e=custom("keeper",good);ModelCatalog.addCustomEntry(e);
   ModelImport.run(vault,e,false,new ByteArrayInputStream(good),good.length,null,null,null);
   File installed=new File(vaultDir,e.file);
   check(Arrays.equals(Files.readAllBytes(installed.toPath()),good),"initial install");
   byte[] bad=gguf(4096,2);
   fails(()->ModelImport.run(vault,e,false,new ByteArrayInputStream(bad),bad.length,null,null,null),"checksum mismatch");
   check(Arrays.equals(Files.readAllBytes(installed.toPath()),good),"01.02 original survives checksum-mismatch replacement");
   check(ModelCatalog.isCustom(e),"registration survives failed replacement");
   // truncation detected through SAF size
   fails(()->ModelImport.run(vault,e,false,new ByteArrayInputStream(good),good.length+10,null,null,null),"truncated");
   check(Arrays.equals(Files.readAllBytes(installed.toPath()),good),"original survives truncated replacement");
   // not a GGUF
   fails(()->ModelImport.run(vault,e,false,new ByteArrayInputStream("hello world, not gguf".getBytes()),-1,null,null,null),"bad header");
   check(installed.isFile(),"original survives invalid header");
   // cancellation
   fails(()->ModelImport.run(vault,e,false,new Big(2_000_000),-1,null,()->true,null),"cancel");
   check(Arrays.equals(Files.readAllBytes(installed.toPath()),good),"01.07 original survives cancellation");
   check(Objects.requireNonNull(vaultDir.list()).length==1,"01.04 no staging leftovers: "+Arrays.toString(vaultDir.list()));
   // successful identical re-import still works and replaces atomically
   ModelImport.run(vault,e,false,new ByteArrayInputStream(good),-1,null,null,null);
   check(installed.isFile()&&vaultDir.list().length==1,"replacement commit leaves single file");

   // ---- 01.05 exact size: entries with a known size reject any other length before hashing
   ModelCatalog.Entry sized=new ModelCatalog.Entry("sized",e.file.replace("custom-","sized-"),"u","u",good.length,ModelCatalog.GIB,0,"9".repeat(64),"Custom","Unknown");
   ModelCatalog.addCustomEntry(sized);
   fails(()->vault.install(sized,new ByteArrayInputStream(Arrays.copyOf(good,good.length-1))),"shorter than exact size");
   fails(()->vault.install(sized,new ByteArrayInputStream(Arrays.copyOf(good,good.length+1))),"longer than exact size");
   check(ModelVault.maxBytes(sized)==good.length,"max equals exact size");
   ModelCatalog.removeCustomEntry(sized);

   // ---- 01.11 source file never moved or deleted
   File src=dir.resolve("user-source.gguf").toFile();Files.write(src.toPath(),good);
   ModelImport.run(vault,e,false,new FileInputStream(src),src.length(),null,null,null);
   check(src.isFile()&&src.length()==good.length,"source retained after success");
   Files.write(src.toPath(),bad);
   fails(()->ModelImport.run(vault,e,false,new FileInputStream(src),src.length(),null,null,null),"bad source");
   check(src.isFile()&&Arrays.equals(Files.readAllBytes(src.toPath()),bad),"source retained after failure");

   // ---- 01.10 stream closed on early validation failures
   Tracking t1=new Tracking(new ByteArrayInputStream(good));
   ModelCatalog.Entry unknown=custom("not-registered",gguf(10,9));
   fails(()->vault.install(unknown,t1,null,-1,null),"unknown model");check(t1.closed,"stream closed: unknown model");
   Tracking t2=new Tracking(new ByteArrayInputStream(good));
   fails(()->vault.install(e,t2,null,ModelCatalog.MAX_CUSTOM_BYTES+1,null),"oversize");check(t2.closed,"stream closed: oversize");
   Tracking t3=new Tracking(new ByteArrayInputStream(good));
   fails(()->vault.install(e,t3,null,3,null),"tiny");check(t3.closed,"stream closed: tiny");
   Tracking t4=new Tracking(new ByteArrayInputStream(good));
   ModelVault.space=d->1024;
   fails(()->vault.install(e,t4,null,-1,null),"no space");check(t4.closed,"stream closed: no space");
   check(Arrays.equals(Files.readAllBytes(installed.toPath()),good),"original survives no-space");

   // ---- 01.13 small unknown-size file no longer needs a 16 GiB reservation
   ModelVault.space=d->200L*1024*1024; // 200 MB free
   ModelImport.run(vault,e,false,new ByteArrayInputStream(good),-1,null,null,null);checks++;
   // ---- 01.14 incremental storage check aborts unknown-size imports that exhaust storage
   byte[] h=new byte[0];
   AtomicInteger calls=new AtomicInteger();
   ModelVault.space=d->calls.incrementAndGet()==1?200L*1024*1024:1024;
   ModelCatalog.Entry big=new ModelCatalog.Entry("bigone","custom-"+"a".repeat(64)+".gguf","u","u",0L,ModelCatalog.GIB,0,"a".repeat(64),"Custom","Unknown");
   ModelCatalog.addCustomEntry(big);
   fails(()->vault.install(big,new Big(40L*1024*1024),null,-1,null),"storage exhausted mid-copy");
   check(calls.get()>=2,"space rechecked during copy");
   check(!new File(vaultDir,big.file).exists(),"no partial install after exhaustion");
   ModelVault.space=realSpace;

   // ---- 01.15-01.17 progress denominator, indeterminate mode and throttling
   List<long[]> seen=new ArrayList<>();
   fails(()->vault.install(big,new Big(20L*1024*1024),(p,tot)->seen.add(new long[]{p,tot}),-1,null),"checksum (progress probe)");
   check(!seen.isEmpty(),"progress delivered");
   check(seen.stream().allMatch(x->x[1]==-1),"unknown size reports -1 total (indeterminate), not 16 GiB");
   check(seen.get(seen.size()-1)[0]==20L*1024*1024,"final progress equals bytes copied");
   check(seen.size()<=10,"throttled callbacks: "+seen.size());
   seen.clear();
   fails(()->vault.install(big,new Big(5L*1024*1024),(p,tot)->seen.add(new long[]{p,tot}),5L*1024*1024,null),"checksum (known size)");
   check(seen.stream().allMatch(x->x[1]==5L*1024*1024),"known size uses source size as denominator");
   check(ModelImport.progressText("m",50,-1).contains("size unknown"),"indeterminate text");
   check(ModelImport.progressText("m",50_000_000,100_000_000).contains("50%"),"percentage text");

   // ---- 01.09 shared locking across vault instances
   CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);
   InputStream slow=new InputStream(){int pos;byte[] d=good;@Override public int read(){throw new UnsupportedOperationException();}
    @Override public int read(byte[] b,int o,int l){if(pos==8){entered.countDown();try{release.await(5,TimeUnit.SECONDS);}catch(InterruptedException ex){Thread.currentThread().interrupt();}}if(pos>=d.length)return -1;int n=Math.min(l,pos<8?8-pos:d.length-pos);System.arraycopy(d,pos,b,o,n);pos+=n;return n;}};
   FutureTask<File> task=new FutureTask<>(()->vault.install(e,slow,null,good.length,null));new Thread(task).start();
   check(entered.await(5,TimeUnit.SECONDS),"import started");
   ModelVault other=new ModelVault(vaultDir);
   check(other.importing(e),"second instance sees in-flight import");
   fails(()->other.remove(e),"remove refused during import (other instance)");
   fails(()->other.install(e,new ByteArrayInputStream(good)),"parallel import refused");
   check(Arrays.stream(Objects.requireNonNull(vaultDir.list())).anyMatch(n->n.endsWith(".vimport")),"staging file present");
   new ModelVault(vaultDir); // recovery must not delete the active staging file
   check(Arrays.stream(Objects.requireNonNull(vaultDir.list())).anyMatch(n->n.endsWith(".vimport")),"01.08 recovery keeps active staging file");
   release.countDown();task.get(5,TimeUnit.SECONDS);
   check(!other.importing(e),"in-flight marker cleared");

   // ---- 01.08 recovery of orphaned files
   File prev=new File(vaultDir,e.file+".previous");
   Files.move(installed.toPath(),prev.toPath());
   new ModelVault(vaultDir);
   check(installed.isFile()&&!prev.exists(),"interrupted replacement restored from .previous");
   Files.write(prev.toPath(),bad);new ModelVault(vaultDir);
   check(!prev.exists()&&Arrays.equals(Files.readAllBytes(installed.toPath()),good),"stale .previous removed when committed copy exists");
   File orphan=new File(vaultDir,e.file+"."+"0".repeat(32)+".vimport");Files.write(orphan.toPath(),bad);
   File download=new File(vaultDir,e.file+".download.part");Files.write(download.toPath(),bad);
   new ModelVault(vaultDir);check(!orphan.exists(),"orphan staging file removed");
   check(download.isFile(),"resumable download partial never removed by vault recovery");download.delete();
   check("x.gguf".equals(ModelVault.ownerOfPart("x.gguf."+"a".repeat(32)+".vimport")),"staging owner parsing");
   File legacy=new File(vaultDir,"model-123456789.part");Files.write(legacy.toPath(),bad);new ModelVault(vaultDir);
   check(!legacy.exists(),"legacy staging file from old implementation removed");
   check(ModelVault.ownerOfPart("x.gguf.download.part")==null,"download partial is not a staging file");

   // ---- pending custom registration: committed only after verified install
   byte[] fresh=gguf(2048,5);
   ModelCatalog.Entry pend=ModelCatalog.customFromInput("fresh-model",sha(fresh),"2");
   ModelCatalog.addCustomEntry(pend);
   AtomicReference<String> saved=new AtomicReference<>();
   fails(()->ModelImport.run(vault,pend,true,new ByteArrayInputStream(bad),-1,null,null,saved::set),"pending fails");
   check(ModelCatalog.find(pend.id)==null,"failed pending custom registration withdrawn");
   check(saved.get()!=null&&!saved.get().contains("fresh-model"),"withdrawal persisted");
   ModelCatalog.addCustomEntry(pend);
   ModelImport.Result r=ModelImport.run(vault,pend,true,new ByteArrayInputStream(fresh),fresh.length,null,null,saved::set);
   check(r.entry.bytes==fresh.length&&ModelCatalog.find(pend.id)==r.entry,"verified size recorded");
   check(saved.get().contains("\"bytes\":"+fresh.length),"registration persisted");

   // ---- 01.22 deleting weights vs removing registration
   check(vault.remove(r.entry),"weights deleted");
   check(ModelCatalog.find(r.entry.id)==r.entry,"registration kept after weight deletion");
   ModelImport.run(vault,r.entry,false,new ByteArrayInputStream(fresh),-1,null,null,null);
   ModelImport.unregisterCustom(vault,r.entry,saved::set);
   check(ModelCatalog.find(r.entry.id)==null&&!new File(vaultDir,r.entry.file).exists(),"unregister removes weights and registration");
   fails(()->ModelImport.unregisterCustom(vault,ModelCatalog.entries().get(0),null),"built-in cannot be unregistered");

   // ---- 01.23 local-only models have no download path
   ModelCatalog.Entry local=ModelCatalog.customFromInput("local-only",sha(gguf(64,11)),"2");ModelCatalog.addCustomEntry(local);
   check(!ModelDownloads.remote(local)&&ModelDownloads.remote(ModelCatalog.entries().get(0)),"remote classification");
   ModelDownloads dl=new ModelDownloads(dir.resolve("dl").toFile(),()->true,u->{throw new IOException("network must not be used");});
   fails(()->dl.start(local),"download refused for local-only model");
   ModelCatalog.removeCustomEntry(local);
   // ---- 01.20 custom input validation: ID length, RAM overflow, collisions
   fails(()->ModelCatalog.customFromInput("x".repeat(ModelCatalog.MAX_USER_ID+1),sha(fresh),"2"),"id too long");
   check(ModelCatalog.customFromInput("x".repeat(ModelCatalog.MAX_USER_ID),sha(fresh),"2").id.length()<=ModelCatalog.MAX_ID,"max id fits");
   fails(()->ModelCatalog.customFromInput("ok","x",""+"2"),"bad sha");
   fails(()->ModelCatalog.customFromInput("ok",sha(fresh),"9999999999"),"RAM overflow");
   fails(()->ModelCatalog.customFromInput("ok",sha(fresh),"-1"),"negative RAM");
   fails(()->ModelCatalog.customFromInput("ok",sha(fresh),"abc"),"non-numeric RAM");
   fails(()->ModelCatalog.customFromInput("bad|id",sha(fresh),"2"),"delimiter");
   fails(()->ModelCatalog.addCustomEntry(ModelCatalog.customFromInput("dup",e.sha256,"2")),"duplicate sha/file");
   String builtinSha=ModelCatalog.entries().get(0).sha256;
   fails(()->ModelCatalog.addCustomEntry(ModelCatalog.customFromInput("clone",builtinSha,"2")),"built-in sha collision");

   // ---- 01.21 one validator for all deserialization paths
   String json="{\"v\":1,\"custom\":[{\"id\":\"clone-Custom-GGUF\",\"file\":\"custom-"+builtinSha+".gguf\",\"page\":\"u\",\"download\":\"u\",\"bytes\":1,\"minRam\":"+ModelCatalog.GIB+",\"minAvailable\":0,\"sha256\":\""+builtinSha+"\",\"license\":\"Custom\",\"quant\":\"Q\"},"
    +"{\"id\":\"good-Custom-GGUF\",\"file\":\"custom-"+"b".repeat(64)+".gguf\",\"page\":\"u\",\"download\":\"u\",\"bytes\":1,\"minRam\":"+ModelCatalog.GIB+",\"minAvailable\":0,\"sha256\":\""+"b".repeat(64)+"\",\"license\":\"Custom\",\"quant\":\"Q\"},"
    +"{\"id\":\".hidden\",\"file\":\".x.gguf\",\"bytes\":1,\"minRam\":1,\"minAvailable\":0,\"sha256\":\""+"c".repeat(64)+"\"}]}";
   ModelCatalog.deserializeCustom(json);
   check(ModelCatalog.customEntries().size()==1&&ModelCatalog.customEntries().get(0).id.equals("good-Custom-GGUF"),"JSON path uses shared validator");
   ModelCatalog.deserializeCustom("clone|custom-"+builtinSha+".gguf|u|u|1|"+ModelCatalog.GIB+"|0|"+builtinSha+"|Custom\nok|custom-"+"d".repeat(64)+".gguf|u|u|1|"+ModelCatalog.GIB+"|0|"+"d".repeat(64)+"|Custom\nbad|x.bin|u|u|1|"+ModelCatalog.GIB+"|0|"+"e".repeat(64)+"|Custom");
   check(ModelCatalog.customEntries().size()==1&&ModelCatalog.customEntries().get(0).id.equals("ok"),"legacy path uses shared validator");
   ModelCatalog.clearCustomEntries();

   System.out.println("ModelImportTest passed "+checks+" checks");
  }finally{
   ModelVault.space=realSpace;ModelCatalog.clearCustomEntries();
   try(java.util.stream.Stream<Path> all=Files.walk(dir)){all.sorted(Comparator.reverseOrder()).forEach(p->p.toFile().delete());}
  }
 }
}
