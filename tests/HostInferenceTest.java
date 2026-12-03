package dev.vision.mobile;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Real end-to-end evidence on a desktop host (see scripts/host-native-test.sh): pinned download → SHA-256 verified
 * install → native load → generation → cancellation, using only production classes.
 */
public class HostInferenceTest {
 public static void main(String[] args)throws Exception{
  if(!NativeLlama.available())throw new AssertionError("libvision_llama not on java.library.path");
  File models=new File(args[0]).getCanonicalFile();models.mkdirs();
  List<String> ids=args.length>1?Arrays.asList(args).subList(1,args.length):List.of("Qwen2.5-Coder-0.5B-Instruct-GGUF");
  ModelDownloads.retryBaseMs=2000;
  ModelDownloads d=new ModelDownloads(models,()->true);
  EmbeddedEngine engine=new EmbeddedEngine(new NativeLlama());
  int threads=Math.max(1,Math.min(EmbeddedEngine.MAX_THREADS,Runtime.getRuntime().availableProcessors()));
  engine.configure(2048,256,threads);
  StringBuilder report=new StringBuilder("| Model | Arch | Load ms | Output tokens | Complete | Gen ms | tok/s | Reply (first 80 chars) |\n|---|---|---|---|---|---|---|---|\n");
  for(String id:ids){
   ModelCatalog.Entry e=ModelCatalog.find(id);if(e==null)throw new AssertionError("unknown model "+id);
   ModelVault vault=new ModelVault(models);
   if(!vault.installed(e)){
    System.out.println("Downloading "+id+" ("+ModelDownloads.mb(e.bytes)+") from pinned revision…");
    d.start(e);ModelDownloads.Snapshot s;long lastPrint=0;
    while(d.busy()){Thread.sleep(500);s=d.snapshot(e);if(System.currentTimeMillis()-lastPrint>15000){System.out.println("  "+ModelDownloads.describe(s).replace('\n',' '));lastPrint=System.currentTimeMillis();}}
    s=d.snapshot(e);
    if(s.state!=ModelDownloads.State.INSTALLED)throw new AssertionError(id+" download did not install: "+s.state+" "+s.error);
    TransferRepository.Operation op=d.transfers().get(ModelDownloads.opId(e));
    if(op.state!=TransferRepository.State.INSTALLED||op.bytesVerified!=e.bytes)throw new AssertionError("ledger not INSTALLED/verified");
   }
   File f=vault.verified(e); // SHA-256 recomputed from disk
   ModelCompat.Shape shape=ModelCompat.shape(f);
   if(!shape.equals(ModelCompat.catalogShape(e)))throw new AssertionError(id+": catalogue shape "+ModelCompat.catalogShape(e)+" != file "+shape);
   long t0=System.nanoTime();engine.load(id,f);long loadMs=(System.nanoTime()-t0)/1_000_000;
   java.util.List<String> partials=new java.util.concurrent.CopyOnWriteArrayList<>();
   EmbeddedEngine.Result r=engine.complete(id,"Write a Python function that returns the sum of a list of integers. Reply with code only.",partials::add);
   for(int i=1;i<partials.size();i++)if(!partials.get(i).startsWith(partials.get(i-1)))throw new AssertionError(id+": streamed partials are not monotonic");
   if(!partials.isEmpty()&&!r.text.startsWith(partials.get(partials.size()-1)))throw new AssertionError(id+": last partial is not a prefix of the final text");
   System.out.println(id+": streamed "+partials.size()+" partial updates during "+r.millis+" ms");
   if(r.millis>1000&&partials.size()<2)throw new AssertionError(id+": no streaming updates");
   if(r.text.trim().isEmpty()||r.tokens<=0)throw new AssertionError(id+": empty generation");
   long rss=rssBytes(),estimate=ModelCompat.estimateBytes(f.length(),shape,engine.limits()[0]);
   System.out.println(id+String.format(Locale.ROOT,": RSS after generation %.0f MiB (%s), estimate %.0f MiB at context %d",rss/1048576.0,rssSplit(),estimate/1048576.0,engine.limits()[0]));
   double tps=r.millis>0?r.tokens*1000.0/r.millis:0;
   System.out.println(id+": load "+loadMs+" ms, "+r.stats()+(r.truncated?" [TRUNCATED at output limit]":" [complete]"));
   System.out.println("---\n"+r.text.trim()+"\n---");
   report.append("| ").append(id).append(" | ").append(ModelCompat.catalogArchitecture(e)).append(" | ").append(loadMs).append(" | ").append(r.tokens).append(" | ").append(r.truncated?"no (output limit)":"yes").append(" | ").append(r.millis).append(" | ").append(String.format(Locale.ROOT,"%.1f",tps)).append(" | ").append(r.text.trim().replace("\n"," ").replace("|","\\|").substring(0,Math.min(80,r.text.trim().length()))).append(" |\n");
   // cancellation of a running generation
   engine.configure(2048,1024,threads);
   FutureTask<String> long_=new FutureTask<>(()->{try{engine.complete(id,"Count from 1 to 500, one number per line.");return "finished";}catch(IOException ex){return ex.getMessage();}});
   new Thread(long_).start();Thread.sleep(1500);boolean c=engine.cancel();String outcome=long_.get(60,TimeUnit.SECONDS);
   System.out.println("cancel requested="+c+" outcome="+outcome);
   if(c&&!outcome.toLowerCase(Locale.ROOT).contains("cancel"))throw new AssertionError("cancellation not honoured: "+outcome);
   engine.configure(2048,256,threads);
   engine.unload();
  }
  System.out.println("\nHOST INFERENCE REPORT ("+ModelCompat.RUNTIME+", "+threads+" threads, "+System.getProperty("os.arch")+")\n"+report);
 }
 /** Resident set of this JVM process (Linux); includes the JVM itself (~50–100 MiB). */
 static long rssBytes()throws IOException{for(String l:java.nio.file.Files.readAllLines(java.nio.file.Paths.get("/proc/self/status")))if(l.startsWith("VmRSS:"))return Long.parseLong(l.replaceAll("[^0-9]",""))*1024;return -1;}
 static String rssSplit()throws IOException{StringBuilder b=new StringBuilder();for(String l:java.nio.file.Files.readAllLines(java.nio.file.Paths.get("/proc/self/status")))if(l.startsWith("RssAnon:")||l.startsWith("RssFile:"))b.append(b.length()>0?", ":"").append(l.replaceAll("\\s+"," "));return b.toString();}
}
