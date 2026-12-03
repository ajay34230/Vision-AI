package dev.vision.mobile;
import java.io.*;
/** Single process-owned model. All generation is local; no HTTP transport or fallback. */
public final class EmbeddedEngine {
 public static final String ENDPOINT="embedded://llama";
 public interface Backend {void load(String path)throws IOException;void unload();void prepare();Result generate(String prompt,int context,int output,int threads)throws IOException;void cancel();}
 public static final class Result {public final String text;public final int tokens;public final long millis;public Result(String text,int tokens,long millis){this.text=text;this.tokens=tokens;this.millis=millis;}public String stats(){return tokens+" output tokens / "+millis+" ms ("+String.format(java.util.Locale.ROOT,"%.2f",tokens*1000.0/Math.max(1,millis))+" tok/s including prefill)";}}
 private final Backend backend;private String loaded;private boolean running,cancelled;private int context=4096,output=1024,threads=2;private Result last;
 public EmbeddedEngine(Backend backend){this.backend=backend;}
 public synchronized void configure(int context,int output,int threads)throws IOException{idle();if(context<512||context>8192||output<32||output>2048||output>=context||threads<1||threads>8)throw new IOException("Invalid context, output or thread limit");this.context=context;this.output=output;this.threads=threads;}
 private void idle()throws IOException{if(running)throw new IOException("Local generation in progress");}
 public synchronized void load(String id,File file)throws IOException{idle();if(!file.isFile())throw new IOException("Model file missing");ModelCompat.requireSupported(file);loaded=null;last=null;backend.unload();backend.load(file.getAbsolutePath());loaded=id;}
 public synchronized void unload()throws IOException{idle();backend.unload();loaded=null;last=null;}
 public synchronized String loaded(){return loaded;}
 public synchronized Result last(){return last;}
 public synchronized boolean cancel(){if(!running)return false;cancelled=true;backend.cancel();return true;}
 public static void validateRoute(String endpoint,boolean local)throws IOException{if(ENDPOINT.equals(endpoint)){if(!local)throw new IOException("Embedded model requires local-only mode");}else ProviderEndpoint.validate(endpoint,local);}
 public Result complete(String model,String prompt)throws IOException{
  final int c,o,t;synchronized(this){idle();if(loaded==null||!loaded.equals(model))throw new IOException("Load the selected local model first");if(prompt==null||prompt.trim().isEmpty()||prompt.length()>100000||prompt.indexOf(0)>=0)throw new IOException("Invalid prompt");backend.prepare();cancelled=false;running=true;last=null;c=context;o=output;t=threads;}
  try{Result result=backend.generate(prompt,c,o,t);synchronized(this){if(cancelled)throw new IOException("Local generation cancelled");last=result;return result;}}
  finally{synchronized(this){running=false;}}
 }
}
