package dev.vision.mobile;
import java.util.*;
/**
 * What a reply did before and while answering (web searches, pages read, reasoning time, writing), shown live while it
 * runs and kept above the saved answer as one marker line, so the chat can show "▸ Searched · read 1 page · thought 6 s"
 * and expand it. The marker line is never sent back to a model and is left out when a reply is copied. Android-free.
 */
final class ChatActivity {
 static final String MARK="⟦did⟧ ",SEP=" ⟡ ";
 private final List<String> steps=new ArrayList<>();private long thinkStart=-1,thinkEnd=-1;
 private final Set<Integer> open=new HashSet<>();private String lastRaw="";
 /** Opens or closes one code step of the live view (see LiveSteps). */
 synchronized void toggle(int step){if(!open.remove(step))open.add(step);}
 synchronized String lastRaw(){return lastRaw;}
 synchronized void add(String step){if(step==null)return;String s=step.replace('\n',' ').replace(SEP.trim(),"·").trim();if(s.isEmpty()||(!steps.isEmpty()&&steps.get(steps.size()-1).equals(s)))return;steps.add(s);}
 synchronized List<String> steps(){return new ArrayList<>(steps);}
 /** Tracks reasoning from streamed text: start when a reasoning block opens, end when it closes. */
 synchronized void sawPartial(String raw,long now){if(raw==null)return;boolean open=ChatPrompt.thinking(raw);if(open&&thinkStart<0)thinkStart=now;if(!open&&thinkStart>=0&&thinkEnd<0)thinkEnd=now;}
 synchronized long thoughtMillis(long now){return thinkStart<0?0:(thinkEnd<0?now:thinkEnd)-thinkStart;}
 /** Live view: finished steps with ✓, the current one with …, then reasoning glimpse or the answer so far. */
 synchronized String live(String raw,long now){StringBuilder b=new StringBuilder();for(int i=0;i<steps.size();i++)b.append(i==steps.size()-1&&raw==null?"⋯ ":"✓ ").append(steps.get(i)).append('\n');
  if(raw!=null){if(ChatPrompt.thinking(raw)){String t=raw.trim().substring("<think>".length()).trim().replaceAll("\\s+"," ");b.append("💭 Thinking… ").append(thoughtMillis(now)/1000).append(" s");if(!t.isEmpty())b.append("\n   “…").append(t.length()>160?t.substring(t.length()-160):t).append("”");}
   else{long th=thoughtMillis(now);if(th>0)b.append("✓ 💭 Thought for ").append(Math.max(1,th/1000)).append(" s\n");lastRaw=raw;String v=LiveSteps.collapse(ChatPrompt.visible(raw),open);if(!v.isEmpty())b.append('\n').append(v);else b.append("✍️ Writing…");}}
  return b.toString().trim();}
 /** The saved reply: one marker line of steps (when there were any), then the answer. */
 synchronized String save(String answer,long now,String written){List<String> all=new ArrayList<>(steps);long th=thoughtMillis(now);if(th>0)all.add("💭 Thought for "+Math.max(1,th/1000)+" s");if(written!=null&&!written.isEmpty())all.add(written);
  return all.isEmpty()?answer:MARK+String.join(SEP,all)+"\n"+answer;}
 /** Steps stored in a saved reply (empty when none). */
 static List<String> stepsOf(String reply){if(reply==null||!reply.startsWith(MARK))return Collections.emptyList();int nl=reply.indexOf('\n');String line=reply.substring(MARK.length(),nl<0?reply.length():nl);return Arrays.asList(line.split(java.util.regex.Pattern.quote(SEP)));}
 /** A saved reply without its steps line. */
 /** The same reply with its answer text replaced; the saved steps line is kept. */
 static String withAnswer(String reply,String answer){if(reply==null||!reply.startsWith(MARK))return answer;int nl=reply.indexOf('\n');return (nl<0?reply:reply.substring(0,nl))+"\n"+answer;}
 static String answer(String reply){if(reply==null||!reply.startsWith(MARK))return reply;int nl=reply.indexOf('\n');return nl<0?"":reply.substring(nl+1);}
 /** One-line summary for the collapsed header, e.g. "Searched the web · read 2 pages · thought 6 s". */
 static String summary(List<String> steps){int searches=0,pages=0;String thought=null;boolean failed=false;for(String s:steps){if(s.startsWith("🔎"))searches++;else if(s.startsWith("📄"))pages++;else if(s.startsWith("💭 Thought for "))thought=s.substring("💭 Thought for ".length());else if(s.startsWith("⚠️"))failed=true;}
  List<String> p=new ArrayList<>();if(searches>0)p.add(searches==1?"Searched the web":"Searched "+searches+" times");if(pages>0)p.add("read "+pages+(pages==1?" page":" pages"));if(failed)p.add("lookup failed");if(thought!=null)p.add("thought "+thought);if(p.isEmpty())p.add(steps.size()+(steps.size()==1?" step":" steps"));
  String s=String.join(" · ",p);return Character.toUpperCase(s.charAt(0))+s.substring(1);}
}
