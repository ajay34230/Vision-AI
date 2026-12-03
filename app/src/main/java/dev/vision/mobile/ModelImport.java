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

 /** Human-readable progress line; indeterminate when the total is unknown. */
 public static String progressText(String id,long processed,long total){
  if(total>0){int pct=(int)Math.min(100,processed*100L/total);return "Importing "+id+" • "+pct+"% ("+processed/1_000_000+" / "+total/1_000_000+" MB)";}
  return "Importing "+id+" • "+processed/1_000_000+" MB copied (size unknown)";
 }
}
