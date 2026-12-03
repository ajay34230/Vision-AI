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
  boolean committed=false;
  try{
   File file=vault.install(entry,source,progress,sourceSize,cancel);
   ModelCatalog.Entry finalEntry=entry;
   if(pendingCustom){
    finalEntry=new ModelCatalog.Entry(entry.id,entry.file,entry.page,entry.download,file.length(),entry.minRam,entry.minAvailable,entry.sha256,entry.license,entry.quant);
    ModelCatalog.replaceCustomEntry(entry,finalEntry);
    if(persist!=null)persist.save(ModelCatalog.serializeCustom());
   }
   committed=true;
   return new Result(finalEntry,file);
  }finally{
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

 private static boolean safeInstalled(ModelVault vault,ModelCatalog.Entry e){try{return vault.installed(e);}catch(IOException ex){return false;}}

 /** Human-readable progress line; indeterminate when the total is unknown. */
 public static String progressText(String id,long processed,long total){
  if(total>0){int pct=(int)Math.min(100,processed*100L/total);return "Importing "+id+" • "+pct+"% ("+processed/1_000_000+" / "+total/1_000_000+" MB)";}
  return "Importing "+id+" • "+processed/1_000_000+" MB copied (size unknown)";
 }
}
