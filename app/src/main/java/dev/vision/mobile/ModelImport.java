package dev.vision.mobile;

import java.io.*;

/**
 * Orchestrates a local GGUF import into the {@link ModelVault} for both catalogue and custom entries.
 * Android-free so the exact runtime path used by the UI is covered by JVM tests.
 *
 * Guarantees:
 *  - a failed, truncated, mismatched or cancelled import never deletes an already installed verified model;
 *  - the user's source file is only read;
 *  - a pending custom registration is committed (with its verified size) only after installation succeeds,
 *    and is withdrawn on failure only if it was never installed.
 */
public final class ModelImport {
 private ModelImport(){}

 /** Persists the custom catalogue (e.g. to SharedPreferences). */
 public interface Persist { void save(String serializedCustom); }

 public static final class Result {
  public final ModelCatalog.Entry entry;public final File file;public final long bytes;
  Result(ModelCatalog.Entry entry,File file){this.entry=entry;this.file=file;this.bytes=file.length();}
 }

 /**
  * @param entry       catalogue entry, or a pending custom entry already registered via {@link ModelCatalog#addCustomEntry}
  * @param pendingCustom true when {@code entry} is a new custom registration awaiting its first verified file
  * @param sourceSize  size reported by the source, or -1 when unknown
  */
 public static Result run(ModelVault vault,ModelCatalog.Entry entry,boolean pendingCustom,InputStream source,long sourceSize,
                          ModelVault.Progress progress,ModelVault.Cancel cancel,Persist persist)throws IOException{
  return run(vault,entry,pendingCustom,source,sourceSize,progress,cancel,persist,null,null);
 }

 /**
  * Same as above, recording the import as a MODEL_IMPORT operation in {@code transfers} (02.04/02.07):
  * DOWNLOADING (copying) → VERIFYING → INSTALLED only after verification and catalogue commit; FAILED otherwise;
  * READY when cancelled. Ledger write failures never change the import outcome.
  */
 public static Result run(ModelVault vault,ModelCatalog.Entry entry,boolean pendingCustom,InputStream source,long sourceSize,
                          ModelVault.Progress progress,ModelVault.Cancel cancel,Persist persist,
                          TransferRepository transfers,String sourceLabel)throws IOException{
  Ledger ledger=new Ledger(transfers,entry,sourceSize,sourceLabel);
  ModelVault.Progress tracked=new ModelVault.Progress(){
   @Override public void update(long processed,long total){ledger.progress(processed);if(progress!=null)progress.update(processed,total);}
   @Override public void verifying(){ledger.verifying();if(progress!=null)progress.verifying();}
  };
  boolean committed=false;Throwable failure=null;
  try{
   File file=vault.install(entry,source,tracked,sourceSize,cancel);
   ModelCatalog.Entry finalEntry=entry;
   if(pendingCustom){
    finalEntry=new ModelCatalog.Entry(entry.id,entry.file,entry.page,entry.download,file.length(),entry.minRam,entry.minAvailable,entry.sha256,entry.license,entry.quant);
    ModelCatalog.replaceCustomEntry(entry,finalEntry);
    if(persist!=null)persist.save(ModelCatalog.serializeCustom());
   }
   committed=true;
   ledger.installed(file);
   return new Result(finalEntry,file);
  }catch(IOException|RuntimeException ex){failure=ex;throw ex;
  }finally{
   if(!committed)ledger.failed(failure);
   // Never touch vault contents here: an existing verified copy must survive a failed replacement.
   if(!committed&&pendingCustom&&!safeInstalled(vault,entry)){
    ModelCatalog.removeCustomEntry(entry);
    if(persist!=null)persist.save(ModelCatalog.serializeCustom());
   }
  }
 }

 /**
  * Removes a custom model completely: weights first, then its registration. Built-in entries are refused
  * (use {@link ModelVault#remove} to delete their weights only).
  */
 public static void unregisterCustom(ModelVault vault,ModelCatalog.Entry entry,Persist persist)throws IOException{
  if(!ModelCatalog.isCustom(entry))throw new IOException("Only custom models can be unregistered");
  vault.remove(entry);
  ModelCatalog.removeCustomEntry(entry);
  if(persist!=null)persist.save(ModelCatalog.serializeCustom());
 }

 /** Mirrors one import into the transfer repository; all methods are no-ops without a repository. */
 static final class Ledger {
  private final TransferRepository repo;private String id;private long lastWrite;
  Ledger(TransferRepository repo,ModelCatalog.Entry e,long size,String label){
   this.repo=repo;if(repo==null)return;
   try{
    String opId="import-"+e.file+"-"+System.currentTimeMillis()+"-"+Integer.toHexString(new java.util.Random().nextInt(0x1000000));
    TransferRepository.Source src=new TransferRepository.Source("local-file",label==null||label.isEmpty()?"local-file":label,Math.max(0,size),size>0,e.sha256,"","","wifi-only");
    repo.create(opId,TransferRepository.Kind.MODEL_IMPORT,src,new TransferRepository.Destination("models",e.file,e.file+".vimport",""),new TransferRepository.Metadata(e.minRam,e.minAvailable,e.license,e.quant,true));
    repo.start(opId);id=opId;
   }catch(IOException|RuntimeException ignored){id=null;}
  }
  String id(){return id;}
  void progress(long done){if(id==null)return;long now=System.currentTimeMillis();if(now-lastWrite<1000)return;lastWrite=now;quiet(()->repo.updateProgress(id,done,0));}
  void verifying(){if(id!=null)quiet(()->repo.beginVerification(id));}
  void installed(File f){if(id!=null)quiet(()->{if(repo.get(id).state!=TransferRepository.State.VERIFYING)repo.beginVerification(id);repo.updateProgress(id,f.length(),f.length());repo.markInstalled(id,f.getName());});}
  void failed(Throwable why){if(id==null)return;
   if(why instanceof InterruptedIOException)quiet(()->repo.cancel(id));
   else quiet(()->repo.markFailed(id,"import",why==null||why.getMessage()==null?"Import failed":why.getMessage()));}
  private static void quiet(ModelDownloads.IO step){try{step.run();}catch(IOException|RuntimeException ignored){}}
 }

 private static boolean safeInstalled(ModelVault vault,ModelCatalog.Entry e){try{return vault.installed(e);}catch(IOException ex){return false;}}

 /**
  * 04.01–04.04: observable state of one import for the import screen. Thread-safe; the UI renders snapshots of it.
  * Phases follow the real work: COPYING (bytes copied into private staging) → VERIFYING (size + SHA-256 of the staged
  * copy) → INSTALLED, or FAILED / CANCELLED with the previous verified copy untouched.
  */
 public static final class Session{
  public enum Phase{COPYING,VERIFYING,INSTALLED,FAILED,CANCELLED}
  public final String modelId,expectedSha,sourceName;public final long expectedBytes,sourceSize;
  /** 04.05: the same screen shows an export (installed copy → user-chosen file). */
  public final boolean export;
  private Phase phase=Phase.COPYING;private long processed,total=-1,started=-1,updated,installedBytes;private String error="";
  public Session(ModelCatalog.Entry e,String sourceName,long sourceSize){this(e,sourceName,sourceSize,false);}
  public Session(ModelCatalog.Entry e,String sourceName,long sourceSize,boolean export){this.export=export;modelId=e.id;expectedSha=e.sha256;expectedBytes=e.bytes;this.sourceName=sourceName==null||sourceName.isEmpty()?"selected file":sourceName;this.sourceSize=sourceSize;total=sourceSize>=0?sourceSize:(e.bytes>0?e.bytes:-1);}
  public synchronized void progress(long done,long total,long nowMs){if(phase!=Phase.COPYING)return;if(started<0)started=nowMs;processed=done;this.total=total;updated=nowMs;}
  public synchronized void verifying(){if(phase==Phase.COPYING)phase=Phase.VERIFYING;}
  public synchronized void installed(long bytes){phase=Phase.INSTALLED;installedBytes=bytes;processed=bytes;total=bytes;}
  public synchronized void failed(Throwable t){if(phase==Phase.INSTALLED)return;phase=t instanceof InterruptedIOException?Phase.CANCELLED:Phase.FAILED;error=t==null||t.getMessage()==null?"Import failed":t.getMessage();}
  public synchronized Phase phase(){return phase;}
  public synchronized boolean canCancel(){return phase==Phase.COPYING||phase==Phase.VERIFYING;}
  public synchronized boolean canRetry(){return phase==Phase.FAILED||phase==Phase.CANCELLED;}
  /** 0–100, or -1 while the size is unknown (indeterminate progress) or during verification. */
  public synchronized int percent(){if(phase==Phase.INSTALLED)return 100;if(phase!=Phase.COPYING||total<=0)return -1;return (int)Math.min(100,processed*100/total);}
  /** Measured bytes per second since the first progress update; 0 until measurable. */
  public synchronized long rate(){long ms=updated-started;return started<0||ms<500?0:processed*1000/ms;}
  public synchronized String headline(){
   switch(phase){
    case COPYING:return export?"Exporting a copy":"Copying into private storage";
    case VERIFYING:return export?"Checking SHA-256 of the exported bytes":"Verifying size and SHA-256";
    case INSTALLED:return export?"Exported and verified":"Installed and verified";
    case CANCELLED:return export?"Export cancelled":"Import cancelled";
    default:return export?"Export failed":"Import failed";
   }
  }
  public synchronized String detail(){
   StringBuilder b=new StringBuilder();
   b.append("Model: ").append(modelId).append('\n');
   b.append(export?"Destination: ":"Source: ").append(sourceName).append(sourceSize>=0?" ("+mbText(sourceSize)+")":" (size not reported)").append('\n');
   b.append("Expected: ").append(expectedBytes>0?mbText(expectedBytes):"any size up to the custom limit").append(" • SHA-256 ").append(shortSha(expectedSha)).append('\n');
   switch(phase){
    case COPYING:{long r=rate();b.append(total>0?mbText(processed)+" of "+mbText(total)+" ("+percent()+"%)":mbText(processed)+" copied");
     if(r>0){b.append(" • ").append(mbText(r)).append("/s");if(total>processed)b.append(" • ~").append(Math.max(1,(total-processed)/r)).append(" s left");}break;}
    case VERIFYING:b.append(export?"All bytes written; comparing their SHA-256 with the catalogue.":"All bytes copied; reading the private copy to check its SHA-256.");break;
    case INSTALLED:b.append(export?"Wrote ":"Verified ").append(mbText(installedBytes)).append(" • SHA-256 ").append(shortSha(expectedSha)).append(" matches.").append(export?" The installed model is unchanged.":" Your original file was not changed.");break;
    case CANCELLED:b.append(export?error+"\nThe installed model is unchanged.":"Nothing was installed. Any previously installed copy is unchanged.");break;
    default:b.append(error).append(export?"\nThe installed model is unchanged.":"\nAny previously installed copy is unchanged.");
   }
   return b.toString();
  }
  static String shortSha(String sha){return sha==null||sha.length()<16?String.valueOf(sha):sha.substring(0,8)+"…"+sha.substring(sha.length()-8);}
  static String mbText(long b){return b>=1_000_000_000?String.format(java.util.Locale.ROOT,"%.2f GB",b/1e9):String.format(java.util.Locale.ROOT,"%.1f MB",b/1e6);}
 }

}
