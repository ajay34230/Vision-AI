package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;
/** Chat sends real conversations, not a wrapped prompt (fix for off-topic local replies). */
public class ChatPromptTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 public static void main(String[] a)throws Exception{
  String[] m=ChatPrompt.messages(ChatPrompt.system(""),List.of(new PremiumCore.Turn("What is the capital of France?","<think>\nhmm\n</think>\n\nParis.")),"And of Germany?");
  ok(Arrays.equals(m,new String[]{"system",ChatPrompt.SYSTEM,"user","What is the capital of France?","assistant","Paris.","user","And of Germany?"}),"system, earlier turns as messages, new message exactly as typed; reasoning not replayed");
  ok(ChatPrompt.messages(null,Collections.emptyList(),"hi").length==2,"no system message when none given");
  ok(ChatPrompt.system("--- skill ---\nUse tabs").contains("Use tabs")&&ChatPrompt.system("  ").equals(ChatPrompt.SYSTEM),"skills go into the instruction only when selected");
  ok(ChatPrompt.messages(null,List.of(new PremiumCore.Turn("q","  ")),"x").length==2,"turns without a reply skipped");
  ok(ChatPrompt.visible("<think>\n\n</think>\n\nHello").equals("Hello"),"empty reasoning removed");
  ok(ChatPrompt.visible("long reasoning\n</think>\nAnswer").equals("Answer"),"template-opened reasoning removed");
  ok(ChatPrompt.visible("<think>still going").isEmpty()&&ChatPrompt.thinking("<think>still going")&&!ChatPrompt.thinking("<think>x</think>y"),"unfinished reasoning hidden");
  ok(ChatPrompt.visible("use <think> tags like this").equals("use <think> tags like this"),"tags inside an answer kept");
  // Engine: chat passes the whole conversation and a sampling temperature to the backend.
  String[][] seen={null};float[] temp={-1};
  EmbeddedEngine e=new EmbeddedEngine(new EmbeddedEngine.Backend(){
   public void load(String p){}public void unload(){}public void prepare(){}public void cancel(){}
   public EmbeddedEngine.Result generate(String p,int c,int o,int t){return new EmbeddedEngine.Result("x",1,1);}
   @Override public EmbeddedEngine.Result chat(String[] msgs,int c,int o,int t,String pre,float tp){seen[0]=msgs;temp[0]=tp;return new EmbeddedEngine.Result("<think>\n</think>\nok",2,1);}});
  File f=File.createTempFile("chat",".gguf");Files.write(f.toPath(),GgufFixture.header("gemma3",0));e.load("Gemma-3-1B-IT-GGUF",f);
  {ok(EmbeddedEngine.forChat(e.chat("Gemma-3-1B-IT-GGUF",m,null)).equals("ok")&&seen[0]==m&&temp[0]==EmbeddedEngine.CHAT_TEMPERATURE&&temp[0]>0,"engine sends the conversation with chat sampling");}
  boolean bad=false;try{e.chat("Gemma-3-1B-IT-GGUF",new String[]{"user"},null);}catch(IOException ex){bad=true;}ok(bad,"odd conversation refused");
  // Wiring
  String act=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")));
  ok(!act.contains("\"Task:\\n\"+user")&&act.contains("ChatPrompt.system(") && act.contains("SkillStore.relevantContext("),"chat no longer wraps the message");
  String cpp=new String(Files.readAllBytes(Paths.get("app/src/main/cpp/vision_llama.cpp")));
  ok(cpp.contains("nChat")&&cpp.contains("llama_sampler_init_penalties")&&cpp.contains("llama_sampler_init_greedy"),"native chat sampling; agents stay greedy");
  if(failed>0)System.exit(1);
 }
}
