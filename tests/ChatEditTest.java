package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;
/** Owner request: delete selected messages and replies, edit earlier messages and replies. */
public class ChatEditTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 public static void main(String[] a)throws Exception{
  File f=File.createTempFile("chat-edit",".bin");f.delete();PremiumCore.Chat c=new PremiumCore.Chat(f);
  for(int i=0;i<5;i++)c.add("q"+i,"r"+i);
  c.remove(Arrays.asList(1,3));List<PremiumCore.Turn> t=c.all();
  ok(t.size()==3&&t.get(0).user.equals("q0")&&t.get(1).user.equals("q2")&&t.get(2).user.equals("q4"),"selected turns deleted, others kept in order");
  ok(new PremiumCore.Chat(f).size()==3,"deletion saved to disk");
  c.set(1,"q2","");ok(new PremiumCore.Chat(f).all().get(1).reply.isEmpty()&&new PremiumCore.Chat(f).all().get(1).user.equals("q2"),"reply deleted, message kept");
  c.set(0,"q0","fixed answer");ok(new PremiumCore.Chat(f).all().get(0).reply.equals("fixed answer"),"reply edited and saved");
  c.keepFirst(1);ok(new PremiumCore.Chat(f).size()==1,"editing an earlier message drops the later turns");
  boolean threw=false;try{c.remove(Collections.singletonList(5));}catch(IOException e){threw=true;}ok(threw,"bad index refused");
  threw=false;try{c.set(0," ","x");}catch(IOException e){threw=true;}ok(threw,"empty message refused");
  String saved=ChatActivity.MARK+"🔎 Searched ⟡ ✍️ Wrote\nold";String edited=ChatActivity.withAnswer(saved,"new text");
  ok(ChatActivity.answer(edited).equals("new text")&&ChatActivity.stepsOf(edited).equals(ChatActivity.stepsOf(saved)),"edited reply keeps its steps line");
  ok(ChatActivity.withAnswer("plain","x").equals("x"),"plain reply replaced");
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),"UTF-8");
  ok(ChatSummary.plan(Arrays.asList(new PremiumCore.Turn("a",""),new PremiumCore.Turn("b","c")),2,false,24,Collections.emptySet()).history.size()==1,"deleted replies are not sent to the model");
  ok(ui.contains("x.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);selectingTurns=true;selectedTurns.add(index);"),"press and hold selects a message (WhatsApp style)");
  ok(ui.contains("if(selectedTurns.contains(index))selectedTurns.remove(index);else"),"tap adds or removes more messages while selecting");
  ok(ui.contains("R.drawable.ic_copy")&&ui.contains("R.drawable.ic_edit")&&ui.contains("R.drawable.ic_delete")&&ui.contains("R.drawable.ic_select_all")&&ui.contains("R.drawable.ic_close"),"action bar: close, copy, edit, select all, delete");
  ok(ui.contains("setNeutralButton(\"Reply only\"")&&ui.contains("\"Delete both\""),"delete one: reply only or both");
  ok(ui.contains("if(selectingTurns){endSelection();return;}"),"Back leaves selection");
  ok(ui.contains("chat.keepFirst(i);")&&ui.contains("sendChat(text,false,text)"),"edit and resend continues from the edited message");
  ok(ui.contains("deleteTurns(new ArrayList<>(selectedTurns))")&&ui.contains("chat.remove(which)"),"deletes the selected messages");
  f.delete();if(failed>0){System.out.println("ChatEditTest: "+failed+" failed");System.exit(1);}System.out.println("ChatEditTest passed");
 }
}
