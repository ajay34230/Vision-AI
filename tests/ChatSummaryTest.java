package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;
/** Owner request: summarise older messages when the chat no longer fits the model's memory. */
public class ChatSummaryTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 static PremiumCore.Turn t(String u,String r){return new PremiumCore.Turn(u,r);}
 public static void main(String[] a)throws Exception{
  List<PremiumCore.Turn> all=new ArrayList<>();for(int i=0;i<10;i++)all.add(t("q"+i,"r"+i));
  ChatSummary.Plan p=ChatSummary.plan(all,4,false,24,Collections.emptySet());
  ok(p.due.size()==6&&p.due.get(0).user.equals("q0")&&p.due.get(5).user.equals("q5"),"turns outside the window are due for the summary");
  ok(p.history.size()==4&&p.history.get(0).user.equals("q6"),"window sent as history");
  Set<String> cov=new HashSet<>();for(PremiumCore.Turn x:p.due)cov.add(ChatSummary.id(x));
  ok(ChatSummary.plan(all,4,false,24,cov).due.isEmpty(),"already summarised turns are not summarised again");
  ok(ChatSummary.plan(all,10,false,24,Collections.emptySet()).due.isEmpty(),"everything fits: no summary");
  ChatSummary.Plan rg=ChatSummary.plan(all,4,true,24,Collections.emptySet());
  ok(rg.history.size()==3&&rg.due.size()==6,"regenerate: last turn is the question, not history");
  List<PremiumCore.Turn> full=new ArrayList<>();for(int i=0;i<24;i++)full.add(t("q"+i,"r"+i));
  ChatSummary.Plan f=ChatSummary.plan(full,24,false,24,Collections.emptySet());
  ok(f.due.size()==1&&f.due.get(0).user.equals("q0")&&f.history.size()==23,"at the 24-message limit the oldest is summarised before it is dropped");
  Set<String> c1=new HashSet<>(Collections.singleton(ChatSummary.id(full.get(5))));
  ok(ChatSummary.plan(full,20,false,24,c1).history.size()==19,"a summarised turn is not repeated in the history");
  List<PremiumCore.Turn> del=new ArrayList<>(all);del.set(7,t("q7",""));ok(ChatSummary.plan(del,4,false,24,Collections.emptySet()).history.size()==3,"deleted replies left out");
  ok(!ChatSummary.id(t("a","b")).equals(ChatSummary.id(t("a","c")))&&ChatSummary.id(t("a","b")).matches("[0-9a-f]{16}"),"edited turn gets a new id");
  String pr=ChatSummary.prompt("User has a dog named Biscuit.",p.due,4000);
  ok(pr.contains("Notes so far (keep them):\nUser has a dog named Biscuit.")&&pr.contains("User: q0")&&pr.contains("Assistant: r5")&&pr.contains("at most 8 short bullet points"),"prompt has the old summary and the new messages");
  String huge=new String(new char[50000]).replace('\0','x');ok(ChatSummary.prompt("",Collections.singletonList(t(huge,huge)),4000).length()<6000,"long messages are cut");
  ok(ChatSummary.clean("<think>hmm</think>\n**Summary:** The user is Ajay's friend.").equals("The user is Ajay's friend."),"reasoning and heading removed");
  ok(ChatSummary.clean("- Dog: Biscuit\n\n[Incomplete: stopped at the 256-token output limit.]").equals("- Dog: Biscuit"),"incomplete note removed");
  ok(ChatSummary.system("Be brief.","Dog: Biscuit").startsWith("Be brief.\n\n"+ChatSummary.INTRO+"\nDog: Biscuit")&&ChatSummary.system("Be brief.","").equals("Be brief."),"summary added to the system message");
  File dir=Files.createTempDirectory("sum").toFile();File chat=new File(dir,"c1.chat");ChatSummary s=ChatSummary.EMPTY.plus("Dog: Biscuit",p.due);s.save(chat);
  ChatSummary back=ChatSummary.load(chat);ok(back.text.equals("Dog: Biscuit")&&back.covered.size()==6&&back.quotes.isEmpty(),"saved and loaded");
  ChatSummary q=ChatSummary.EMPTY.plus("",Arrays.asList(t("Hi! My dog is called Biscuit and I live in Pune.","Nice!"),t("ok","fine")));q.save(chat);ChatSummary qb=ChatSummary.load(chat);
  ok(qb.quotes.equals(Collections.singletonList("Hi! My dog is called Biscuit and I live in Pune."))&&qb.render().contains("The user said earlier (shortened):\n- Hi! My dog is called Biscuit")&&!qb.isEmpty(),"the user's own words are kept even with no model notes; very short ones skipped");
  ChatSummary many=ChatSummary.EMPTY;for(int i=0;i<40;i++)many=many.plus("n",Collections.singletonList(t("message number "+i+" with some words to make it longer than before","r")));ok(many.quotes.get(0).startsWith("message number 0 ")&&many.quotes.get(many.quotes.size()-1).startsWith("message number 39")&&String.join("",many.quotes).length()<=1500,"quotes bounded: first and newest kept");
  Files.write(ChatSummary.fileFor(chat).toPath(),"junk".getBytes());ok(ChatSummary.load(chat).isEmpty(),"bad file ignored");
  s.save(chat);ChatSummary.forget(chat);ok(!ChatSummary.fileFor(chat).exists(),"forget deletes it");
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),"UTF-8");
  ok(ui.contains("sysNow=ChatSummary.system(system,mem.render());")&&ui.contains("ModelClient.chat(ep,k,m,ChatSummary.SYSTEM,")&&ui.contains("ChatSummary.Plan memPlan=chatMemory(local,regenerate);")&&!ui.contains("ModelClient.chat(ep,k,m,system,"),"chat sends the summary with every request");
  ok(ui.contains("forgetSummaryIf(gone)")&&ui.contains("chat.clear();ChatSummary.forget(chat.file());"),"edits, deletes and clear reset the summary");
  ok(ui.contains("\"Conversation memory (summary)\"")&&ui.contains("getBoolean(\"chat.summarise\",true)"),"view/forget in the chat menu; setting on by default");
  String cv=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/Conversations.java")),"UTF-8");ok(cv.contains("ChatSummary.fileFor(file(id))"),"deleting a conversation deletes its summary");
  if(failed>0){System.out.println("ChatSummaryTest: "+failed+" failed");System.exit(1);}System.out.println("ChatSummaryTest passed");
 }
}
