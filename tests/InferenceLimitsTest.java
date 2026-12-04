package dev.vision.mobile;

import java.nio.file.*;
import java.util.regex.*;

/** 05.16: Java and native code must enforce identical inference limits. */
public class InferenceLimitsTest {
 public static void main(String[] args)throws Exception{
  String cpp=new String(Files.readAllBytes(Paths.get("app/src/main/cpp/vision_llama.cpp")));
  Matcher m=Pattern.compile("if\\(context<(\\d+)\\|\\|context>(\\d+)\\|\\|limit<(\\d+)\\|\\|limit>(\\d+)\\|\\|limit>=context\\|\\|threads<(\\d+)\\|\\|threads>(\\d+)\\)").matcher(cpp);
  if(!m.find())throw new AssertionError("native limit check not found in vision_llama.cpp");
  int[] nat=new int[6];for(int i=0;i<6;i++)nat[i]=Integer.parseInt(m.group(i+1));
  int[] java={EmbeddedEngine.MIN_CONTEXT,EmbeddedEngine.MAX_CONTEXT,EmbeddedEngine.MIN_OUTPUT,EmbeddedEngine.MAX_OUTPUT,EmbeddedEngine.MIN_THREADS,EmbeddedEngine.MAX_THREADS};
  for(int i=0;i<6;i++)if(nat[i]!=java[i])throw new AssertionError("limit "+i+": native "+nat[i]+" != Java "+java[i]);
  int checks=6;
  if(EmbeddedEngine.invalidLimits(EmbeddedEngine.DEFAULT_CONTEXT,EmbeddedEngine.DEFAULT_OUTPUT,EmbeddedEngine.DEFAULT_THREADS)!=null)throw new AssertionError("defaults invalid");checks++;
  if(EmbeddedEngine.invalidLimits(512,512,1)==null)throw new AssertionError("output must be < context");checks++;
  if(EmbeddedEngine.invalidLimits(65537,32,1)==null||EmbeddedEngine.invalidLimits(65536,32,9)==null||EmbeddedEngine.invalidLimits(65536,31,1)==null)throw new AssertionError("bounds");checks++;
  if(EmbeddedEngine.invalidLimits(65536,32768,8)!=null||EmbeddedEngine.invalidLimits(65536,32769,8)==null||EmbeddedEngine.invalidLimits(16384,8192,4)!=null||EmbeddedEngine.invalidLimits(512,32,1)!=null)throw new AssertionError("edges valid");checks++;
  // 64k context: KV cache is 8-bit above 8192 tokens; loading checks only an ordinary chat; long calls are checked when they run.
  ModelCompat.Shape sh=new ModelCompat.Shape("qwen2",28,28672,151936);
  if(ModelCompat.kvBytes(sh,8192)!=28672L*8192||ModelCompat.kvBytes(sh,16384)!=28672L*16384*17/32)throw new AssertionError("kv bytes");checks++;
  if(ModelCompat.loadCheckContext(65536)!=8192||ModelCompat.loadCheckContext(4096)!=4096)throw new AssertionError("load check context");checks++;
  if(EmbeddedEngine.callMemoryRefusal(sh,8000,1)!=null)throw new AssertionError("short calls not checked per call");checks++;
  String why=EmbeddedEngine.callMemoryRefusal(sh,60000,512L*1024*1024);if(why==null||!why.contains("Start a new chat"))throw new AssertionError("long call refused when it would not fit: "+why);checks++;
  if(EmbeddedEngine.callMemoryRefusal(sh,60000,4L*ModelCatalog.GIB)!=null)throw new AssertionError("long call allowed when it fits");checks++;
  if(EmbeddedEngine.historyChars(4096)!=2048||EmbeddedEngine.historyChars(65536)!=32768||EmbeddedEngine.historyChars(512)!=2000)throw new AssertionError("history grows with context");checks++;
  String cpp2=cpp;if(!cpp2.contains("llama_model_n_ctx_train(model)")||!cpp2.contains("params.type_k=GGML_TYPE_Q8_0")||!cpp2.contains("LLAMA_FLASH_ATTN_TYPE_ENABLED")||!cpp2.contains("limit>32768")||!cpp2.contains("if(temperature>0.0f&&count>0&&count+limit>context&&context-count>=256)limit=context-count;"))throw new AssertionError("native clamps to the trained context and uses an 8-bit KV cache for long calls");checks++;
  System.out.println("InferenceLimitsTest passed "+checks+" checks");
 }
}
