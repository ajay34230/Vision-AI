package dev.vision.mobile;
import java.nio.file.*;import java.util.*;
/** Chat shows what a reply did (search, read, think, write) live and keeps it above the saved answer. */
public class ChatActivityTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 public static void main(String[] a)throws Exception{
  ChatActivity act=new ChatActivity();act.add("🔎 Searched the web for “kestrel cup”");act.add("📄 Read https://news.example.org/a");act.add("📄 Read https://news.example.org/a");
  ok(act.steps().size()==2,"repeated step kept once");
  ok(act.live(null,0).equals("✓ 🔎 Searched the web for “kestrel cup”\n⋯ 📄 Read https://news.example.org/a"),"live: finished steps ticked, current one pending");
  act.sawPartial("<think>\nThe page says Aurora won",1000);String thinking=act.live("<think>\nThe page says Aurora won",4000);
  ok(thinking.contains("💭 Thinking… 3 s")&&thinking.contains("The page says Aurora won")&&!thinking.contains("<think>"),"live reasoning shown as a thinking step: "+thinking);
  act.sawPartial("<think>x</think>\nTeam Aurora won",6000);String writing=act.live("<think>x</think>\nTeam Aurora won",6500);
  ok(writing.contains("✓ 💭 Thought for 5 s")&&writing.endsWith("Team Aurora won")&&!writing.contains("</think>"),"after reasoning: thought time, then the answer streams: "+writing);
  ok(new ChatActivity().live("Hello",0).equals("Hello"),"plain streamed answer unchanged");
  String saved=act.save("Team Aurora won.",9000,"✍️ Wrote 12 tokens in 2.0 s");
  ok(saved.startsWith(ChatActivity.MARK)&&ChatActivity.answer(saved).equals("Team Aurora won.")&&ChatActivity.stepsOf(saved).size()==4,"saved: one steps line, answer intact");
  ok(ChatActivity.summary(ChatActivity.stepsOf(saved)).equals("Searched the web · read 1 page · thought 5 s"),"summary: "+ChatActivity.summary(ChatActivity.stepsOf(saved)));
  ok(new ChatActivity().save("Hi!",0,null).equals("Hi!")&&ChatActivity.answer("Hi!").equals("Hi!")&&ChatActivity.stepsOf("Hi!").isEmpty(),"no steps: reply unchanged");
  ok(ChatActivity.summary(List.of("✍️ Wrote 5 tokens in 1.0 s")).equals("1 step"),"other steps counted");
  // Never sent back to a model
  String[] msgs=ChatPrompt.messages(null,List.of(new PremiumCore.Turn("q",saved)),"next");ok(msgs[3].equals("Team Aurora won."),"history sends the answer without its steps");
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")));
  ok(ui.contains("activity.add(msg)")&&ui.contains("activity.sawPartial(part,now)")&&ui.contains("String reply=activity.save(r0,")&&ui.contains("ans.addView(activityHeader(did))"),"chat wired: live steps, saved steps, header");
  ok(ui.contains("getBoolean(\"streamChat\",true)"),"streaming on by default");
  if(failed>0)System.exit(1);
 }
}
