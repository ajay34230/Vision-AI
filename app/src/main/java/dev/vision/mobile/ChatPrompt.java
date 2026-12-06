package dev.vision.mobile;
import java.util.*;
/**
 * The conversation Chat sends to a model: a short instruction (plus any selected skills), earlier turns as real
 * user/assistant messages, then the new message exactly as typed. Small on-device models answer the question they are
 * given; wrapping it as "Task: … Reference instructions: …" or flattening earlier turns into one message made them
 * reply to the wrapper instead.
 */
final class ChatPrompt {
 private ChatPrompt(){}
 static final String SYSTEM="You are Vision, a helpful assistant running on the user's phone. Answer the user's latest message directly and accurately, in the language they write in. Keep answers focused; give code when asked for code. If you are not sure of a fact, say so instead of guessing. You can only see files whose contents are in the conversation; never claim to have opened or processed a file you were not given, and never invent abilities. What this app (Vision) really does: when the user asks about their files or a folder, the app itself searches that folder and all its sub-folders on the phone and puts the files in the message (the user picks the folder once to give access); + › Attach a project folder lets an agent read, create and edit files there step by step (say continue to resume); + › Attach a file adds text files or a ZIP; Projects › Workspace has a file explorer and can serve a website folder on this phone; GitHub can build an APK with GitHub Actions; asking to create a GitHub repository opens a form and the app creates it; + › Create an image or video makes pictures and short clips on the phone, shown in this chat with Refine and Variation; + › Skills installs skills from GitHub. It cannot run a terminal, Gradle or compilers on the phone. Internet lookups happen only when the user asks or the question is about recent facts.";
 static String system(String skills){return skills==null||skills.trim().isEmpty()?SYSTEM:SYSTEM+"\n\nReference instructions — follow them when they are relevant to the request:\n"+skills.trim();}
 /** Alternating role, content: system, earlier turns (oldest first), the new user message. */
 static String[] messages(String system,List<PremiumCore.Turn> history,String user){
  List<String> m=new ArrayList<>();if(system!=null&&!system.trim().isEmpty()){m.add("system");m.add(system);}
  if(history!=null)for(PremiumCore.Turn t:history){if(t.user==null||t.reply==null||t.user.trim().isEmpty()||ChatActivity.answer(t.reply).trim().isEmpty())continue;m.add("user");m.add(t.user);m.add("assistant");m.add(visible(ChatActivity.answer(t.reply)));}
  m.add("user");m.add(user);return m.toArray(new String[0]);
 }
 /**
  * What the person sees of a reply: the model's reasoning ("&lt;think&gt;…&lt;/think&gt;", or everything before a lone
  * "&lt;/think&gt;" when the template opened the block) is removed. "" while the model is still reasoning.
  */
 static String visible(String text){
  if(text==null)return "";String t=text;int open=t.indexOf("<think>"),close=t.indexOf("</think>");
  if(open>=0&&t.substring(0,open).trim().isEmpty()){if(close<0)return "";return visible(t.substring(close+"</think>".length()));}
  if(close>=0&&(open<0||open>close))return visible(t.substring(close+"</think>".length()));
  return t.trim();
 }
 /** True while the reply so far is an unfinished reasoning block. */
 static boolean thinking(String text){if(text==null)return false;String t=text.trim();return t.startsWith("<think>")&&!t.contains("</think>");}
}
