package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;

/** 05.20: incomplete local output is reported honestly: chat shows it marked as incomplete, edits/agents refuse it. */
public class TruncationTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 interface Run{void run()throws Exception;}
 static String fails(Run r){try{r.run();}catch(Exception e){checks++;return e.getMessage();}throw new AssertionError("expected failure");}
 public static void main(String[] a)throws Exception{
  EmbeddedEngine.Result done=NativeLlama.parse("12 1\nhello",5);
  ok(!done.truncated&&done.tokens==12&&done.text.equals("hello"),"finished parse");
  EmbeddedEngine.Result cut=NativeLlama.parse("256 0\npartial\nlines",5);
  ok(cut.truncated&&cut.tokens==256&&cut.text.equals("partial\nlines"),"truncated parse keeps text");
  for(String bad:new String[]{"12\nx","12 2\nx","-1 1\nx","x 1\nx","no newline","12 1 9\nx"})fails(()->NativeLlama.parse(bad,0));
  ok(EmbeddedEngine.requireFinished(done).equals("hello"),"finished passes");
  ok(fails(()->EmbeddedEngine.requireFinished(cut)).contains("nothing was applied"),"edit path refuses truncation");
  fails(()->EmbeddedEngine.requireFinished(new EmbeddedEngine.Result("  ",3,1,false)));
  ok(EmbeddedEngine.forChat(done).equals("hello"),"chat unchanged when finished");
  String shown=EmbeddedEngine.forChat(cut);
  ok(shown.startsWith("partial\nlines")&&shown.contains("[Incomplete: stopped at the 256-token output limit"),"chat marks truncation");
  ok(fails(()->EmbeddedEngine.forChat(new EmbeddedEngine.Result("",256,1,true))).contains("whole output limit"),"empty truncated reply explained");
  // Reasoning blocks never reach agents/edits.
  ok(CompletionGuard.answerOnly("<think>\nplan\n</think>\n\ndef f(): pass").equals("def f(): pass"),"leading reasoning removed");
  ok(CompletionGuard.answerOnly("<think>\n\n</think>\n\nx").equals("x"),"empty reasoning removed");
  ok(CompletionGuard.answerOnly("  plain answer ").equals("plain answer"),"plain answer kept");
  ok(CompletionGuard.answerOnly("a <think>b</think> c").equals("a <think>b</think> c"),"only a leading block is treated as reasoning");
  ok(fails(()->CompletionGuard.answerOnly("<think>still thinking")).contains("only reasoning"),"unterminated reasoning refused");
  ok(fails(()->CompletionGuard.answerOnly("<think>x</think>   ")).contains("empty answer"),"reasoning without answer refused");
  String mc=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/ModelClient.java")));
  ok(mc.contains("CompletionGuard.answerOnly(EmbeddedEngine.requireFinished(")&&mc.contains("return CompletionGuard.answerOnly(text);"),"both complete() paths strip reasoning");
  // Engine passes the flag through unchanged.
  EmbeddedEngine engine=new EmbeddedEngine(new EmbeddedEngine.Backend(){
   public void load(String p){}public void unload(){}public void prepare(){}public void cancel(){}
   public EmbeddedEngine.Result generate(String p,int c,int o,int t){return new EmbeddedEngine.Result("abc",o,1,true);}});
  Path dir=Files.createTempDirectory("vision-trunc");File f=dir.resolve("m.gguf").toFile();Files.write(f.toPath(),GgufFixture.header("qwen2",0));
  engine.load("m",f);
  ok(engine.complete("m","hi").truncated,"engine preserves truncated flag");
  // Wiring: agents/edits use requireFinished, chat uses forChat; native no longer discards partial output.
  String client=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/ModelClient.java")));
  ok(client.contains("EmbeddedEngine.requireFinished(EMBEDDED.complete(")&&client.contains("EmbeddedEngine.forChat(EMBEDDED.complete(")&&!client.contains("EMBEDDED.complete(model,prompt).text"),"ModelClient routes");
  String cpp=new String(Files.readAllBytes(Paths.get("app/src/main/cpp/vision_llama.cpp")));
  ok(!cpp.contains("partial output discarded")&&cpp.contains("(finished?\"1\":\"0\")"),"native returns flag");
  System.out.println("TruncationTest passed "+checks);
 }
}
