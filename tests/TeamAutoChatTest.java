package dev.vision.mobile;
import java.nio.file.*;
/** Owner request: chat uses the Team automatically for hard tasks; everyday chat and small requests stay in chat. */
public class TeamAutoChatTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 public static void main(String[] a)throws Exception{
  String[] hard={"Build a complete Android to-do app with login and a database",
   "Create a Python web scraper that handles concurrency and retries, and saves results to SQLite",
   "Write a program for a chess game from scratch in Java",
   "Fix the crash in my Kotlin app when the screen rotates; it throws a NullPointerException in onResume",
   "Make a website for my bakery:\n- home page with photos\n- menu page with prices\n- contact form that sends email\n- dark mode",
   "Refactor this module so the database access goes through one repository class and add tests for it"};
  String[] easy={"hi","What is the capital of France?","Explain how recursion works","Write a poem about the sea and the moon",
   "Write a python function to reverse a string","what is an api","Tell me a joke about programmers","How does a database index work?",
   "Make me a shopping list for a birthday party with games and cake"};
  for(String h:hard)ok(ModelRouter.hardChatTask(h),"Team: "+h.replace('\n',' '));
  for(String e:easy)ok(!ModelRouter.hardChatTask(e),"chat: "+e);
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),"UTF-8");
  ok(ui.contains("if(attached.isEmpty()&&teamChatAuto()&&ModelRouter.hardChatTask(typed)){runTeam(true);return;}"),"chat send checks for hard tasks");
  ok(ui.contains("if(x==null){if(auto){askChatNormally();return;}")&&ui.contains("if(strict&&!local){if(auto){askChatNormally();return;}"),"no usable team: falls back to normal chat");
  ok(ui.contains("if(auto&&allLocal[0]){")&&ui.contains("setTitle(auto?\"Hard task: use the Team?\":\"Run team task?\")")&&ui.contains("(d,w)->{if(auto)askChatNormally();}"),"on-device team starts directly; online team asks first, with Normal chat as the other choice");
  ok(ui.contains("\"Use the Team automatically for hard coding tasks typed in chat\"")&&ui.contains("getBoolean(\"team.chatAuto\",true)"),"setting, on by default");
  if(failed>0){System.out.println("TeamAutoChatTest: "+failed+" failed");System.exit(1);}System.out.println("TeamAutoChatTest passed");
 }
}
