package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/**
 * Rolling memory for long chats. When older messages no longer fit the model's history window (or the oldest is about
 * to be dropped from storage), the model writes a short summary of them; the summary is saved next to the chat and sent
 * with every later request, so the model keeps the gist of the whole conversation. Stored only on this phone.
 */
final class ChatSummary {
 static final int MAX_CHARS=2000,TURN_CHARS=1500,MAX_FILE=64*1024,QUOTE_CHARS=240,QUOTES_TOTAL=1500;
 private static final String MAGIC="VCS2";private static final char SEP='\u001f';
 static final ChatSummary EMPTY=new ChatSummary("",Collections.emptyList(),Collections.emptySet());
 /** text: the model's notes; quotes: the user's own older messages, shortened (never invented, so facts survive even when a small model's notes miss them). */
 final String text;final List<String> quotes;final Set<String> covered;
 ChatSummary(String text,List<String> quotes,Set<String> covered){this.text=text==null?"":text;this.quotes=Collections.unmodifiableList(new ArrayList<>(quotes));this.covered=Collections.unmodifiableSet(new LinkedHashSet<>(covered));}
 boolean isEmpty(){return text.isEmpty()&&quotes.isEmpty();}
 /** What the model is given (and what the person sees). */
 String render(){StringBuilder b=new StringBuilder(text);if(!quotes.isEmpty()){if(b.length()>0)b.append("\n\n");b.append("The user said earlier (shortened):");for(String q:quotes)b.append("\n- ").append(q);}return b.toString();}

 /** Stable id of a turn (its message and reply); an edited turn gets a new id. */
 static String id(PremiumCore.Turn t){try{MessageDigest d=MessageDigest.getInstance("SHA-256");byte[] h=d.digest((t.user+"\u0000"+t.reply).getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(int i=0;i<8;i++)b.append(String.format(Locale.ROOT,"%02x",h[i]));return b.toString();}catch(Exception e){throw new IllegalStateException(e);}}

 static File fileFor(File chatFile){return new File(chatFile.getPath()+".summary");}
 static ChatSummary load(File chatFile){File f=fileFor(chatFile);if(!f.isFile()||f.length()>MAX_FILE)return EMPTY;
  try{String all=new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8);String[] p=all.split("\n",4);if(p.length<4||!p[0].equals(MAGIC))return EMPTY;
   Set<String> ids=new LinkedHashSet<>();for(String s:p[1].split(","))if(s.matches("[0-9a-f]{16}"))ids.add(s);List<String> q=new ArrayList<>();for(String s:p[2].split(String.valueOf(SEP)))if(!s.trim().isEmpty())q.add(cut(s,QUOTE_CHARS));
   return new ChatSummary(p[3].length()>MAX_CHARS?p[3].substring(0,MAX_CHARS):p[3],q,ids);}catch(IOException e){return EMPTY;}}
 void save(File chatFile)throws IOException{File f=fileFor(chatFile);if(isEmpty()){Files.deleteIfExists(f.toPath());return;}
  File tmp=new File(f.getPath()+".tmp");Files.write(tmp.toPath(),(MAGIC+"\n"+String.join(",",covered)+"\n"+String.join(String.valueOf(SEP),quotes)+"\n"+text).getBytes(StandardCharsets.UTF_8));Files.move(tmp.toPath(),f.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
 static void forget(File chatFile)throws IOException{Files.deleteIfExists(fileFor(chatFile).toPath());}

 /** What to send this time: turns to fold into the summary first, and the history window (without already summarised turns). */
 static final class Plan{final List<PremiumCore.Turn> due,history;Plan(List<PremiumCore.Turn> d,List<PremiumCore.Turn> h){due=d;history=h;}}
 /**
  * @param all every saved turn, oldest first
  * @param recentCount how many of the newest turns fit the history budget (the chat's {@code recent(budget)} size)
  * @param regenerate the last turn is being answered again: it is the question, not history
  * @param maxTurns the chat's storage limit: at the limit, the oldest turn is dropped after this reply, so it is summarised now
  */
 static Plan plan(List<PremiumCore.Turn> all,int recentCount,boolean regenerate,int maxTurns,Set<String> covered){
  int end=regenerate?Math.max(0,all.size()-1):all.size();int start=Math.max(0,all.size()-Math.max(0,recentCount));if(start>end)start=end;
  if(!regenerate&&all.size()>=maxTurns&&start==0&&end>0)start=1;
  List<PremiumCore.Turn> due=new ArrayList<>(),history=new ArrayList<>();
  for(int i=0;i<start;i++)if(!covered.contains(id(all.get(i))))due.add(all.get(i));
  for(int i=start;i<end;i++){PremiumCore.Turn t=all.get(i);if(!t.reply.isEmpty()&&!covered.contains(id(t)))history.add(t);}
  return new Plan(due,history);}

 /** The request that asks the model to update the summary; each message is cut to keep it within {@code maxChars}. */
 static String prompt(String previous,List<PremiumCore.Turn> turns,int maxChars){StringBuilder b=new StringBuilder();
  b.append("Write memory notes for a conversation between a user and an assistant: at most 8 short bullet points with the important facts. Use only facts that appear in the messages below and add nothing else. Keep what the user said about themselves, numbers, decisions, file and code names, and what is still open. Skip small talk and general explanations. Write only the bullet points.\n\n");
  if(previous!=null&&!previous.isEmpty())b.append("Notes so far (keep them):\n").append(previous).append("\n\n");
  b.append("Messages:\n");int per=Math.max(200,Math.min(TURN_CHARS,(maxChars-b.length())/Math.max(1,turns.size()*2)));
  for(PremiumCore.Turn t:turns){b.append("User: ").append(cut(t.user,per)).append('\n');String r=ChatActivity.answer(t.reply);if(r!=null&&!r.isEmpty())b.append("Assistant: ").append(cut(StudioUi.withoutImage(r),per)).append('\n');}
  return b.toString();}
 private static String cut(String s,int n){s=s==null?"":s.trim();return s.length()<=n?s:s.substring(0,n)+"…";}
 /** The model's answer as a stored summary: no reasoning, no heading, bounded. */
 static final String SYSTEM="You write short, factual memory notes. Never invent facts.";
 static String clean(String out){String s=ChatPrompt.visible(out==null?"":out).trim();int inc=s.indexOf("\n\n[Incomplete:");if(inc>=0)s=s.substring(0,inc).trim();s=s.replaceFirst("(?i)^(\\*\\*)?(updated )?(memory )?summary:?(\\*\\*)?\\s*","").trim();return s.length()>MAX_CHARS?s.substring(0,MAX_CHARS):s;}
 /** Adds turns: new notes (or the old ones if the model could not write any) and the user's own words from those turns. */
 ChatSummary plus(String newText,List<PremiumCore.Turn> turns){Set<String> c=new LinkedHashSet<>(covered);List<String> q=new ArrayList<>(quotes);
  for(PremiumCore.Turn t:turns){c.add(id(t));String u=cut(t.user.replaceAll("\\s+"," "),QUOTE_CHARS);if(u.length()>=12&&!q.contains(u))q.add(u);}
  int total=0;for(String x:q)total+=x.length()+3;while(total>QUOTES_TOTAL&&q.size()>1){total-=q.get(1).length()+3;q.remove(1);} /* keep the first (often an introduction) and the newest */
  return new ChatSummary(newText,q,c);}
 /** The system message with the summary added. */
 static String system(String base,String summary){if(summary==null||summary.isEmpty())return base;return base+"\n\n"+INTRO+"\n"+summary;}
 /** Host-tested wording: a neutral "summary" made Gemma 3 and LFM2.5 1.2B refuse as if it were private data; this made all 5 tested models use it. */
 static final String INTRO="Earlier in this same chat the user told you these things. They are the user's own information, shared with you, so use them and repeat them when asked:";
}
