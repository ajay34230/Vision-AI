package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** 07.01–07.03: multiple persistent conversations, migration, search, rename/archive/delete. */
public class ConversationsTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 public static void main(String[] a)throws Exception{
  File base=Files.createTempDirectory("conv").toFile();File dir=new File(base,"chats"),legacy=new File(base,"chat-v1.bin");
  // Legacy single chat is migrated into the first conversation and titled from its first message.
  PremiumCore.Chat old=new PremiumCore.Chat(legacy);old.add("How do I parse JSON in Kotlin?\nwith details","Use kotlinx.serialization.");old.add("And Gson?","Gson works too.");
  Conversations c=new Conversations(dir,legacy);
  ok(!legacy.exists(),"legacy file moved");ok(c.count()==1,"one migrated conversation");
  String first=c.current();ok(Conversations.validId(first),"current is migrated id");
  ok(c.info(first).title.equals("How do I parse JSON in Kotlin?"),"title from first line: "+c.info(first).title);
  ok(c.open(first).all().size()==2,"turns preserved");
  // Empty legacy file is not turned into an empty conversation.
  File base2=Files.createTempDirectory("conv2").toFile();File leg2=new File(base2,"chat-v1.bin");new PremiumCore.Chat(leg2).clear();
  Conversations c2=new Conversations(new File(base2,"chats"),leg2);ok(c2.count()==0&&c2.current().isEmpty()&&!leg2.exists(),"empty legacy dropped");
  // Create, titles, touch.
  Thread.sleep(5);Conversations.Info second=c.create();ok(c.current().equals(second.id)&&second.title.equals(Conversations.DEFAULT_TITLE),"new chat current");
  PremiumCore.Chat ch=c.open(second.id);ch.add("   Write   a haiku about rain   ","Rain taps the window");c.touched(second.id,"   Write   a haiku about rain   ");
  ok(c.info(second.id).title.equals("Write a haiku about rain"),"auto title collapsed");
  c.rename(second.id,"Poems");c.touched(second.id,"other");ok(c.info(second.id).title.equals("Poems"),"rename kept after touch");
  try{c.rename(second.id,"   ");ok(false,"blank title refused");}catch(IOException expected){ok(true,"blank refused");}
  try{c.rename(second.id,"x".repeat(81));ok(false,"long title refused");}catch(IOException expected){ok(true,"long refused");}
  ok(Conversations.titleFrom("x".repeat(200)).length()==Conversations.MAX_TITLE,"title truncated");
  // List newest first; search titles and content.
  List<Conversations.Info> l=c.list(false,"");ok(l.size()==2&&l.get(0).id.equals(second.id),"newest first");
  ok(c.list(false,"gson").size()==1&&c.list(false,"gson").get(0).id.equals(first),"content search");
  ok(c.list(false,"POEMS").size()==1,"title search case-insensitive");ok(c.list(false,"nothing-here").isEmpty(),"no match");
  // Archive moves out of the active list; current falls back; select unarchives.
  c.archive(second.id,true);ok(c.list(false,"").size()==1&&c.list(true,"").size()==1,"archived listed separately");ok(c.current().equals(first),"current falls back to active");
  c.select(second.id);ok(!c.info(second.id).archived&&c.current().equals(second.id),"select unarchives");
  // Persistence across reopen.
  Conversations re=new Conversations(dir,legacy);ok(re.count()==2&&re.current().equals(second.id)&&re.info(second.id).title.equals("Poems"),"index persisted");
  ok(re.open(first).all().get(1).reply.equals("Gson works too."),"messages persisted");
  // Regenerate replaces last turn only.
  PremiumCore.Chat r=re.open(first);r.replaceLast("And Gson?","Gson: new Gson().fromJson(...)");ok(r.size()==2&&r.all().get(1).reply.startsWith("Gson:")&&r.all().get(0).user.startsWith("How"),"replaceLast");
  try{new PremiumCore.Chat(new File(base,"none.bin")).replaceLast("a","b");ok(false,"empty regenerate refused");}catch(IOException expected){ok(true,"empty refused");}
  // Delete removes file + entry; current falls back.
  re.delete(second.id);ok(re.count()==1&&!new File(dir,second.id+".bin").exists()&&re.current().equals(first),"delete");
  try{re.open(second.id);ok(false,"deleted not openable");}catch(IOException expected){ok(true,"deleted gone");}
  // Ids are validated (no path traversal).
  ok(!Conversations.validId("../x")&&!Conversations.validId("c12")&&Conversations.validId(first),"id validation");
  // Corrupt index is reported, not silently discarded.
  Files.write(new File(dir,"index.bin").toPath(),new byte[]{1,2,3,4,5});
  try{new Conversations(dir,null);ok(false,"corrupt index refused");}catch(IOException expected){ok(true,"corrupt refused");}
  // UI wiring: every control reaches the store (source check; device rendering unverified).
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),java.nio.charset.StandardCharsets.UTF_8);
  for(String w:new String[]{"new Conversations(new File(getFilesDir(),\"chats\"),new File(getFilesDir(),\"chat-v1.bin\"))","convos.select(i.id)","convos.create()","convos.rename(i.id,","convos.archive(i.id,!i.archived)","convos.delete(i.id)","convos.list(arch.isChecked(),query)","target.replaceLast(user,reply)","else target.add(user,reply);if(convos!=null)convos.touched(convId,user)","copyText(\"Reply\",StudioUi.withoutImage(ChatActivity.answer(t.reply)))","()->regenerateChat()","final PremiumCore.Chat target=chat;"})
   ok(ui.contains(w),"wired: "+w);
  // 07.12 drafts per conversation; 07.14 measured stats.
  ok(ui.contains("if(!id.equals(openChatId))switchDraft(id);")&&ui.contains("protected void onPause(){foreground=false;saveDraft();")&&ui.contains("edit().remove(\"draft:\"+i.id)"),"drafts saved on switch/pause, removed on delete");
  ok(ui.contains("chatLive.setText(\"Response complete • \"+stats+warning)")&&ui.contains("chatStats(EmbeddedEngine.ENDPOINT.equals(ep),started,reply)"),"generation stats shown");
  ok(!ui.contains("chat.add(user,reply)"),"reply saved to the conversation captured at send time");
  System.out.println("ConversationsTest passed "+checks);
 }
}
