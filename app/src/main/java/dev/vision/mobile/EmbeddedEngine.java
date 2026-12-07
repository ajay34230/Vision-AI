package dev.vision.mobile;
import java.io.*;
/** Single process-owned model. All generation is local; no HTTP transport or fallback. */
public final class EmbeddedEngine {
 public static final String ENDPOINT="embedded://llama";
 public interface Backend {void load(String path)throws IOException;/** Cluster master load (see {@link ClusterLoad}); engines without RPC refuse. */ default void loadCluster(String path,java.util.List<String> endpoints,float[] split,int layers,boolean keepIoLocal)throws IOException{throw new IOException("This engine build has no cluster support");}/** Streamed (very large) models keep weights file-backed (mmap, no repacked copies) so Android can page them in and out. */default void load(String path,boolean streamed)throws IOException{load(path);}void unload();void prepare();Result generate(String prompt,int context,int output,int threads)throws IOException;/** Same, with text that starts the model's reply (written to the model, not returned). */default Result generate(String prompt,int context,int output,int threads,String prefill)throws IOException{return generate(prompt,context,output,threads);}/** A whole conversation (alternating role, content) with chat sampling at {@code temperature} (0 = greedy). Backends without it answer the last message alone. */default Result chat(String[] messages,int context,int output,int threads,String prefill,float temperature)throws IOException{return generate(messages[messages.length-1],context,output,threads,prefill);}void cancel();/** Text generated so far by the running call (05.17); "" when not supported. */default String partial(){return "";}}
 public static final class Result {public final String text;public final int tokens;public final long millis;/** 05.20: output stopped at the token limit, not at end-of-generation. */public final boolean truncated;public Result(String text,int tokens,long millis){this(text,tokens,millis,false);}public Result(String text,int tokens,long millis,boolean truncated){this.text=text;this.tokens=tokens;this.millis=millis;this.truncated=truncated;}public String stats(){return tokens+" output tokens / "+millis+" ms ("+String.format(java.util.Locale.ROOT,"%.2f",tokens*1000.0/Math.max(1,millis))+" tok/s including prefill)";}}
 private final Backend backend;private String loaded;private boolean running,cancelled;private int context=DEFAULT_CONTEXT,output=DEFAULT_OUTPUT,threads=DEFAULT_THREADS;private Result last;
 public EmbeddedEngine(Backend backend){this.backend=backend;}
 /** 05.16: the single source of inference limits; vision_llama.cpp enforces the same numbers (InferenceLimitsTest). */
 public static final int MIN_CONTEXT=512,MAX_CONTEXT=65536,MIN_OUTPUT=32,MAX_OUTPUT=32768,MIN_THREADS=1,MAX_THREADS=8;
 public static final int DEFAULT_CONTEXT=4096,DEFAULT_OUTPUT=1024,DEFAULT_THREADS=2;
 /** Null when valid, otherwise a user-readable reason. */
 /** Upper bound for one call's text (about 64k tokens at 4–5 characters per token). */
 public static final int MAX_PROMPT_CHARS=300_000;
 /** Characters of earlier chat turns sent to an on-device model: about half the context in tokens, never less than before. */
 public static int historyChars(int context){return Math.max(2000,context/2);}
 public static String invalidLimits(int context,int output,int threads){
  if(context<MIN_CONTEXT||context>MAX_CONTEXT)return "Context must be "+MIN_CONTEXT+"–"+MAX_CONTEXT+" tokens";
  if(output<MIN_OUTPUT||output>MAX_OUTPUT)return "Output must be "+MIN_OUTPUT+"–"+MAX_OUTPUT+" tokens";
  if(output>=context)return "Output must be smaller than the context";
  if(threads<MIN_THREADS||threads>MAX_THREADS)return "Threads must be "+MIN_THREADS+"–"+MAX_THREADS;
  return null;
 }
 /** For code edits and agents: a truncated reply is never usable (same rule as provider finish_reason != stop). */
 public static String requireFinished(Result r)throws IOException{if(r.truncated)throw new IOException("Local model stopped at the output limit ("+r.tokens+" tokens); nothing was applied. Increase maximum output tokens in inference settings.");if(r.text.trim().isEmpty())throw new IOException("Empty model response");return r.text;}
 /** For chat: show what was generated, clearly marked when incomplete. */
 public static String forChat(Result r)throws IOException{String v=ChatPrompt.visible(r.text);if(v.isEmpty())throw new IOException(r.truncated?"Local model used the whole output limit without visible text (e.g. long reasoning); increase maximum output tokens":"Empty model response");return r.truncated?v+"\n\n[Incomplete: stopped at the "+r.tokens+"-token output limit. Raise maximum output tokens (and the context, if the chat is long) in Settings › Chat for a full answer, or ask it to continue.]":v;}
 public synchronized int[] limits(){return new int[]{context,output,threads};}
 public synchronized void configure(int context,int output,int threads)throws IOException{idle();String why=invalidLimits(context,output,threads);if(why!=null)throw new IOException(why);this.context=context;this.output=output;this.threads=threads;}
 private void idle()throws IOException{if(running)throw new IOException("Local generation in progress");}
 public synchronized void load(String id,File file)throws IOException{load(id,file,ModelCompat.STREAMED.contains(id));}
 /** @param streamed keep weights file-backed and read from storage as needed (big models, or a phone short of free memory). */
 public synchronized void load(String id,File file,boolean streamed)throws IOException{idle();if(!file.isFile())throw new IOException("Model file missing");ModelCompat.requireSupported(file);loaded=null;last=null;backend.unload();backend.load(file.getAbsolutePath(),streamed);loaded=id;try{shape=ModelCompat.shape(file);}catch(IOException|RuntimeException e){shape=null;}}
 /** Free memory as Android reports it; null (tests, desktop) skips the per-call check. */
 public interface Memory{long availableBytes();}
 private Memory memory;private ModelCompat.Shape shape;
 public synchronized void memory(Memory m){memory=m;}
 /** Room kept free beyond the K/V cache of a long call. */
 static final long CALL_HEADROOM=256L*1024*1024;
 /**
  * Long calls only (above the size checked at load): refuses when the K/V cache for about {@code tokens} would not fit in
  * free memory, so Android does not kill the app mid-reply. Null when it fits or the model shape is unknown.
  */
 static String callMemoryRefusal(ModelCompat.Shape s,int tokens,long available){if(s==null||tokens<=ModelCompat.QUANT_KV_ABOVE)return null;long need=ModelCompat.kvBytes(s,tokens)+CALL_HEADROOM;if(available>=need)return null;
  return String.format(java.util.Locale.ROOT,"This conversation is long (about %d tokens) and the model needs about %.1f GiB to keep it in mind; Android reports %.1f GiB free. Start a new chat, close other apps or lower the context size in inference settings.",tokens,need/(double)ModelCatalog.GIB,available/(double)ModelCatalog.GIB);}
 /** Loads the model split across the workers of {@code r} (see {@link ClusterLoad#prepare}); this phone keeps output and embedding. */
 public synchronized void loadCluster(String id,File file,ClusterLoad.Request r)throws IOException{idle();if(!file.isFile())throw new IOException("Model file missing");ModelCompat.requireSupported(file);loaded=null;last=null;backend.unload();backend.loadCluster(file.getAbsolutePath(),r.endpoints,r.split,r.layers,r.keepIoLocal);loaded=id;try{shape=ModelCompat.shape(file);}catch(IOException|RuntimeException e){shape=null;}}
 public synchronized void unload()throws IOException{idle();backend.unload();loaded=null;last=null;shape=null;}
 public synchronized String loaded(){return loaded;}
 public synchronized Result last(){return last;}
 public synchronized boolean cancel(){if(!running)return false;cancelled=true;backend.cancel();return true;}
 public static void validateRoute(String endpoint,boolean local)throws IOException{if(ENDPOINT.equals(endpoint)){if(!local)throw new IOException("Embedded model requires local-only mode");}else ProviderEndpoint.validate(endpoint,local);}
 static final long PARTIAL_POLL_MS=150;
 /** Same as {@link #complete(String,String)}, delivering the text generated so far to {@code partial} while it runs (05.17). */
 public Result complete(String model,String prompt,java.util.function.Consumer<String> partial)throws IOException{return withPartial(partial,()->complete(model,prompt));}
 /** Chat sampling temperature (agents and edits stay greedy). */
 public static final float CHAT_TEMPERATURE=0.3f;
 /** A chat turn: the whole conversation (see {@link ChatPrompt#messages}) with chat sampling; {@code partial} may be null. */
 public Result chat(String model,String[] messages,java.util.function.Consumer<String> partial)throws IOException{
  if(messages==null||messages.length<2||messages.length%2!=0)throw new IOException("Invalid conversation");int chars=0;for(String m:messages){if(m==null||m.indexOf(0)>=0)throw new IOException("Invalid prompt");chars+=m.length();}
  if(messages[messages.length-1].trim().isEmpty()||chars>MAX_PROMPT_CHARS)throw new IOException("Invalid prompt");final int size=chars;
  return withPartial(partial,()->run(model,size,0,(c,o,t)->backend.chat(messages,c,o,t,agentPrefill(model),CHAT_TEMPERATURE)));
 }
 private interface Call{Result run()throws IOException;}
 private interface Gen{Result run(int context,int output,int threads)throws IOException;}
 private Result withPartial(java.util.function.Consumer<String> partial,Call call)throws IOException{
  if(partial==null)return call.run();
  java.util.concurrent.atomic.AtomicBoolean done=new java.util.concurrent.atomic.AtomicBoolean();
  Thread poller=new Thread(()->{String last="";while(!done.get()){try{Thread.sleep(PARTIAL_POLL_MS);}catch(InterruptedException e){return;}if(done.get())return;String now=backend.partial();if(now!=null&&!now.isEmpty()&&!now.equals(last)){last=now;try{partial.accept(now);}catch(RuntimeException ignored){}}}},"vision-partial");
  poller.setDaemon(true);poller.start();
  try{return call.run();}finally{done.set(true);poller.interrupt();try{poller.join(1000);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
 }
 public Result complete(String model,String prompt)throws IOException{return complete(model,prompt,0);}
 /** Agent/team steps: replies must be complete, so reasoning models get up to half the context ({@link #AGENT_OUTPUT}). */
 public static final int AGENT_OUTPUT=2048;
 /**
  * Output budget for one call: the user's setting, raised towards {@code minOutput} (at most half the context) only while a
  * conservative prompt estimate (2 characters per token) still fits, so a long prompt never fails because of the raise.
  */
 static int budget(int context,int output,int minOutput,int promptChars){int room=context-promptChars/2-32;return Math.max(output,Math.min(Math.min(Math.min(minOutput,MAX_OUTPUT),context/2),room));}
 /**
  * Qwen3-family models think at length and small ones loop under greedy decoding; for agent steps and chat their reply is started
  * with an empty reasoning block (what their own template does with thinking switched off), so they answer directly.
  */
 static String agentPrefill(String model){String a=ModelCompat.catalogArchitecture(ModelCatalog.find(model));return a!=null&&a.startsWith("qwen3")?"<think>\n\n</think>\n\n":null;}
 public Result complete(String model,String prompt,int minOutput)throws IOException{
  if(prompt==null||prompt.trim().isEmpty()||prompt.length()>MAX_PROMPT_CHARS||prompt.indexOf(0)>=0)throw new IOException("Invalid prompt");
  return run(model,prompt.length(),minOutput,(c,o,t)->backend.generate(prompt,c,o,t,minOutput>0?agentPrefill(model):null));
 }
 private Result run(String model,int promptChars,int minOutput,Gen gen)throws IOException{
  final int c,o,t;synchronized(this){idle();if(loaded==null||!loaded.equals(model))throw new IOException("Load the selected local model first");int oo=budget(context,output,minOutput,promptChars);if(memory!=null){String why=callMemoryRefusal(shape,Math.min(context,promptChars/3+oo),memory.availableBytes());if(why!=null)throw new IOException(why);}backend.prepare();cancelled=false;running=true;last=null;c=context;o=oo;t=threads;}
  try{Result result=gen.run(c,o,t);synchronized(this){if(cancelled)throw new IOException("Local generation cancelled");last=result;return result;}}
  finally{synchronized(this){running=false;}}
 }
}
