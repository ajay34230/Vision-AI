package dev.vision.mobile;

import java.io.*;
import java.util.*;

/**
 * Host evidence for Chat with real local models, through the same path the app uses (ModelClient.chat, embedded endpoint,
 * the prompt MainActivity.sendChat builds, earlier turns as history). Each question has a known answer that is checked
 * in the reply. "old" replays the 0.17.2 chat path (wrapped prompt, flattened history, greedy) for comparison.
 * Usage: HostChatTest <models-dir> <threads> <new|old> <id> [id...]
 */
public class HostChatTest {
 static boolean OLD;
 static final EmbeddedEngine ENGINE=new EmbeddedEngine(new NativeLlama());
 static final String[][] QA={
  {"What is the capital of France? Answer in one sentence.","paris"},
  {"What is 17 + 25?","42"},
  {"Write a Python function named reverse_string that returns its argument reversed.","def reverse_string"},
  {"Name the largest planet in our solar system.","jupiter"},
  {"Explain in three sentences why the sky is blue.","scatter"},
 };
 /** Small talk: the reply must talk to the person, not about a task or reference instructions. */
 static boolean onTopicGreeting(String r){String l=r.toLowerCase(Locale.ROOT);return !l.startsWith("error")&&!l.contains("reference instruction")&&!l.contains("instructions")&&!l.contains("reference")&&(l.contains("hello")||l.contains("hi")||l.contains("help")||l.contains("assist"));}
 /** A reply that repeats the same non-empty line three or more times is a decoding loop. */
 static boolean loops(String r){Map<String,Integer> n=new HashMap<>();for(String line:r.split("\n")){String t=line.trim();if(t.length()<8)continue;if(n.merge(t,1,Integer::sum)>=3)return true;}return false;}
 public static void main(String[] a)throws Exception{
  File models=new File(a[0]);int threads=Integer.parseInt(a[1]);OLD=a[2].equals("old");
  ENGINE.configure(4096,512,threads);
  int pass=0,total=0;StringBuilder table=new StringBuilder("| Model | Correct | Follow-up | Greeting | Seconds |\n|---|---|---|---|---|\n");
  for(int i=3;i<a.length;i++){String id=a[i];ModelCatalog.Entry e=ModelCatalog.find(id);File f=new File(models,e.file);
   if(!f.isFile()){table.append("| ").append(id).append(" | not downloaded | | | |\n");continue;}
   ENGINE.load(id,f);long t0=System.currentTimeMillis();int ok=0;
   for(String[] q:QA){String r=ask(id,q[0],Collections.emptyList());boolean good=r.toLowerCase(Locale.ROOT).contains(q[1])&&!loops(r)&&!r.contains("<think>")&&!r.contains("</think>");if(good)ok++;
    System.out.println("=== "+id+" | "+q[0]+" | "+(good?"OK":"WRONG")+"\n"+r.trim()+"\n");}
   // Follow-up that only makes sense with the earlier turn.
   List<PremiumCore.Turn> h=new ArrayList<>();h.add(new PremiumCore.Turn("What is the capital of France?","The capital of France is Paris."));
   String f2=ask(id,"And of Germany?",h);boolean fu=f2.toLowerCase(Locale.ROOT).contains("berlin");
   System.out.println("=== "+id+" | follow-up | "+(fu?"OK":"WRONG")+"\n"+f2.trim()+"\n");
   String g=ask(id,"hi",Collections.emptyList());boolean gr=onTopicGreeting(g);
   System.out.println("=== "+id+" | greeting | "+(gr?"OK":"WRONG")+"\n"+g.trim()+"\n");
   pass+=ok+(fu?1:0)+(gr?1:0);total+=QA.length+2;
   table.append("| ").append(id).append(" | ").append(ok).append("/").append(QA.length).append(" | ").append(fu?"yes":"no").append(" | ").append(gr?"yes":"no").append(" | ").append((System.currentTimeMillis()-t0)/1000).append(" |\n");
   ENGINE.unload();}
  System.out.println(table);System.out.println("TOTAL "+pass+"/"+total);
 }
 /** The embedded branch of ModelClient.chat for a typed message with no skills selected (ModelClient itself needs org.json). */
 static String ask(String id,String user,List<PremiumCore.Turn> history)throws Exception{
  try{if(!OLD)return EmbeddedEngine.forChat(ENGINE.chat(id,ChatPrompt.messages(ChatPrompt.system(""),history,user),null));
   StringBuilder text=new StringBuilder();for(PremiumCore.Turn t:history)text.append("Previous user: ").append(t.user).append("\nPrevious assistant: ").append(t.reply).append("\n");
   String r=ENGINE.complete(id,text+"Task:\n"+user+"\nReference instructions (review before use):\n",null).text;return r.trim().isEmpty()?"ERROR empty":r;}catch(IOException ex){return "ERROR "+ex.getMessage();}
 }
}
