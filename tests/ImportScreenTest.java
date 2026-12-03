package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Phase 04.01–04.04: import screen state, cancel during copy and verification, retry, wiring. */
public class ImportScreenTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static byte[] gguf(int payload,int seed){byte[] b=new byte[8+payload];b[0]='G';b[1]='G';b[2]='U';b[3]='F';b[4]=3;Random r=new Random(seed);for(int i=8;i<b.length;i++)b[i]=(byte)r.nextInt();return b;}
 static ModelCatalog.Entry custom(String id,byte[] data)throws IOException{String h=ModelCatalog.digestGguf(new ByteArrayInputStream(data),Long.MAX_VALUE);return new ModelCatalog.Entry(id+ModelCatalog.CUSTOM_SUFFIX,"custom-"+h+".gguf","user-provided","user-provided",0L,ModelCatalog.GIB,ModelCatalog.GIB/2,h,"Custom","Unknown");}
 static ModelVault.Progress wire(ModelImport.Session s,Runnable onVerify){return new ModelVault.Progress(){
  @Override public void update(long p,long t){s.progress(p,t,System.currentTimeMillis());}
  @Override public void verifying(){s.verifying();if(onVerify!=null)onVerify.run();}};}

 public static void main(String[] a)throws Exception{
  ModelCatalog.clearCustomEntries();
  byte[] data=gguf(3_000_000,1);
  ModelCatalog.Entry e=custom("screen",data);ModelCatalog.addCustomEntry(e);

  // State machine
  ModelImport.Session s=new ModelImport.Session(e,"phone-download.gguf",data.length);
  ok(s.phase()==ModelImport.Session.Phase.COPYING&&s.canCancel()&&!s.canRetry()&&s.percent()==0,"starts copying");
  s.progress(0,1000,1000);s.progress(500,1000,2000);
  ok(s.percent()==50&&s.rate()==500,"percent and measured rate (500 B in 1 s)");
  ok(s.detail().contains("50%")&&s.detail().contains("phone-download.gguf")&&s.detail().contains("s left"),"detail: "+s.detail());
  ok(s.detail().contains(ModelImport.Session.shortSha(e.sha256))&&ModelImport.Session.shortSha(e.sha256).contains("…"),"expected checksum shown");
  ModelImport.Session unknown=new ModelImport.Session(e,null,-1);unknown.progress(10,-1,1);
  ok(unknown.percent()==-1&&unknown.detail().contains("size not reported")&&unknown.detail().contains("selected file"),"unknown size is indeterminate");
  s.verifying();ok(s.phase()==ModelImport.Session.Phase.VERIFYING&&s.percent()==-1&&s.canCancel(),"verifying is cancellable, indeterminate");
  s.progress(900,1000,3000);ok(s.phase()==ModelImport.Session.Phase.VERIFYING,"late copy updates ignored");
  s.installed(1000);ok(s.percent()==100&&!s.canCancel()&&!s.canRetry()&&s.detail().contains("matches"),"installed");
  s.failed(new IOException("late"));ok(s.phase()==ModelImport.Session.Phase.INSTALLED,"installed is terminal");
  ModelImport.Session c=new ModelImport.Session(e,"x",1);c.failed(new InterruptedIOException("Import cancelled"));
  ok(c.phase()==ModelImport.Session.Phase.CANCELLED&&c.canRetry()&&c.detail().contains("Nothing was installed"),"cancel → retry offered");
  ModelImport.Session f=new ModelImport.Session(e,"x",1);f.failed(new IOException("Model checksum mismatch"));
  ok(f.phase()==ModelImport.Session.Phase.FAILED&&f.canRetry()&&f.detail().contains("checksum mismatch")&&f.detail().contains("unchanged"),"failure explains");

  Path dir=Files.createTempDirectory("vision-import-screen");
  ModelVault vault=new ModelVault(dir.toFile());
  // Real import through ModelImport.run drives the session to INSTALLED.
  ModelImport.Session real=new ModelImport.Session(e,"a.gguf",data.length);
  ModelImport.Result r=ModelImport.run(vault,e,false,new ByteArrayInputStream(data),data.length,wire(real,null),()->false,null);
  real.installed(r.bytes);
  ok(r.file.isFile()&&real.phase()==ModelImport.Session.Phase.INSTALLED,"real import installed");

  // Cancel during SHA-256 verification (04.04): nothing replaced, staging removed.
  byte[] other=gguf(3_000_000,2);ModelCatalog.Entry e2=custom("screen2",other);ModelCatalog.addCustomEntry(e2);
  boolean[] cancel={false};
  ModelImport.Session cv=new ModelImport.Session(e2,"b.gguf",other.length);
  try{ModelImport.run(vault,e2,false,new ByteArrayInputStream(other),other.length,wire(cv,()->cancel[0]=true),()->cancel[0],null);ok(false,"should cancel");}
  catch(InterruptedIOException ex){cv.failed(ex);}
  ok(cv.phase()==ModelImport.Session.Phase.CANCELLED,"cancelled while verifying");
  ok(!vault.installed(e2),"nothing installed after cancel during verification");
  try(var files=Files.list(dir)){ok(files.noneMatch(p->p.getFileName().toString().endsWith(".vimport")),"staging removed");}
  // Retry after cancel succeeds with a fresh stream.
  ModelImport.Session again=new ModelImport.Session(e2,"b.gguf",other.length);
  ModelImport.run(vault,e2,false,new ByteArrayInputStream(other),other.length,wire(again,null),()->false,null);
  ok(vault.installed(e2),"retry installs");
  // Cancelled replacement of an installed model keeps the old verified file byte-for-byte.
  byte[] before=Files.readAllBytes(vault.target(e).toPath());boolean[] stop={false};
  try{ModelImport.run(vault,e,false,new ByteArrayInputStream(data),data.length,wire(new ModelImport.Session(e,"a",data.length),()->stop[0]=true),()->stop[0],null);ok(false,"cancel");}catch(InterruptedIOException ex){ok(true,"");}
  ok(Arrays.equals(before,Files.readAllBytes(vault.target(e).toPath())),"previous copy unchanged");

  // 04.05 export: exact bytes, SHA-256 checked while copying, busy while exporting, cancel, corruption detected.
  ByteArrayOutputStream exported=new ByteArrayOutputStream();boolean[] closed={false},verified={false};
  ModelImport.Session ex=new ModelImport.Session(e,"Download/screen.gguf",data.length,true);
  long written=vault.export(e,new FilterOutputStream(exported){@Override public void close()throws IOException{closed[0]=true;super.close();}},wire(ex,()->verified[0]=true),()->false);
  ex.installed(written);
  ok(written==data.length&&Arrays.equals(exported.toByteArray(),data)&&closed[0]&&verified[0],"export writes identical bytes and closes the stream");
  ok(ex.headline().equals("Exported and verified")&&ex.detail().startsWith("Model: ")&&ex.detail().contains("Destination: Download/screen.gguf"),"export texts");
  String[] removeDuring={null};
  vault.export(e,new OutputStream(){boolean tried;@Override public void write(int b){}@Override public void write(byte[] b,int o,int n){if(!tried){tried=true;try{vault.remove(e);}catch(IOException x){removeDuring[0]=x.getMessage();}}}},null,()->false);
  ok(removeDuring[0]!=null&&removeDuring[0].contains("busy")&&vault.installed(e),"delete refused during export");
  try{vault.export(e,new ByteArrayOutputStream(),null,()->true);ok(false,"cancel");}catch(InterruptedIOException x){ok(x.getMessage().contains("Export cancelled"),"export cancel");}
  ModelImport.Session exc=new ModelImport.Session(e,"d",data.length,true);exc.failed(new InterruptedIOException("Export cancelled. The partial file was removed."));
  ok(exc.headline().equals("Export cancelled")&&exc.detail().contains("partial file was removed")&&exc.detail().contains("installed model is unchanged"),"export cancel text");
  byte[] corrupt=Files.readAllBytes(vault.target(e2).toPath());corrupt[corrupt.length-1]^=1;Files.write(vault.target(e2).toPath(),corrupt);
  try{vault.export(e2,new ByteArrayOutputStream(),null,()->false);ok(false,"corruption");}catch(IOException x){ok(x.getMessage().contains("no longer matches"),"corrupted installed copy detected: "+x.getMessage());}
  ModelCatalog.Entry e3=custom("absent",gguf(10,3));ModelCatalog.addCustomEntry(e3);
  try{vault.export(e3,new ByteArrayOutputStream(),null,null);ok(false,"absent");}catch(IOException x){ok(x.getMessage().contains("not installed"),"export of missing model refused");}
  try{vault.export(e,null,null,null);ok(false,"null out");}catch(IOException x){ok(true,"");}

  // Wiring in the app.
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")));
  ok(ui.contains("new ImportDialog(this,this::paint,()->importCancelled=true,()->retryImport(entry,uri,isPending))"),"dialog: cancel and retry wired");
  ok(ui.contains("session.progress(processed,total,System.currentTimeMillis())")&&ui.contains("session.verifying()")&&ui.contains("session.installed(result.bytes)")&&ui.contains("session.failed(e)"),"session follows real work");
  ok(ui.contains("ModelCatalog.addCustomEntry(entry);pendingCustom=entry;"),"retry re-registers withdrawn custom entry");
  ok(ui.contains("vault().export(entry,getContentResolver().openOutputStream(uri,\"w\"),prog,()->exportCancelled)")&&ui.contains("DocumentsContract.deleteDocument(getContentResolver(),uri)"),"export wired; partial document deleted on failure");
  ok(ui.contains("startActivityForResult(i,EXPORT_MODEL)")&&ui.contains("if(r==EXPORT_MODEL)")&&ui.contains("out.putString(\"export-target\",exportEntry.id)"),"export picker survives process death");
  String dlg=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/ImportDialog.java")));
  ok(dlg.contains("setCancelable(false)")&&dlg.contains("s.canRetry()")&&dlg.contains("bar.setIndeterminate(pct<0&&s.canCancel())"),"dialog renders state");
  String vaultSrc=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/ModelVault.java")));
  ok(vaultSrc.contains("digestGguf(cancellable(new FileInputStream(tmp),cancel),max)"),"verification polls cancel");
  ModelCatalog.clearCustomEntries();
  System.out.println("ImportScreenTest passed "+checks);
 }
}
