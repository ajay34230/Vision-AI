package dev.vision.mobile;

import java.util.*;

/**
 * 09.07/09.08: editor undo/redo and text helpers. Edits are recorded as (start, removed, inserted); consecutive typing
 * or deleting within a second on one line merges into one step. Bounded by step count and total characters so large
 * pastes cannot exhaust memory. Android-free.
 */
final class EditHistory {
 static final int MAX_STEPS=300,MAX_CHARS=2_000_000;
 static final class Edit {
  final int start;final String removed,inserted;final long time;
  Edit(int start,String removed,String inserted,long time){this.start=start;this.removed=removed;this.inserted=inserted;this.time=time;}
  int size(){return removed.length()+inserted.length();}
 }
 private final ArrayDeque<Edit> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();private int chars;

 void record(int start,String removed,String inserted,long now){
  if(removed.equals(inserted))return;redo.clear();
  Edit last=undo.peekLast();
  if(last!=null&&now-last.time<1000){
   boolean typing=removed.isEmpty()&&last.removed.isEmpty()&&inserted.length()==1&&!inserted.equals("\n")&&!last.inserted.endsWith("\n")&&start==last.start+last.inserted.length();
   boolean backspace=inserted.isEmpty()&&last.inserted.isEmpty()&&removed.length()==1&&!removed.equals("\n")&&start+1==last.start;
   if(typing){undo.pollLast();chars-=last.size();push(new Edit(last.start,"",last.inserted+inserted,now));return;}
   if(backspace){undo.pollLast();chars-=last.size();push(new Edit(start,removed+last.removed,"",now));return;}
  }
  push(new Edit(start,removed,inserted,now));
 }
 private void push(Edit e){undo.addLast(e);chars+=e.size();while(!undo.isEmpty()&&(undo.size()>MAX_STEPS||chars>MAX_CHARS)){chars-=undo.pollFirst().size();}}
 boolean canUndo(){return !undo.isEmpty();}
 boolean canRedo(){return !redo.isEmpty();}
 /** The step to revert: replace [start, start+inserted.length) with removed. */
 Edit undo(){Edit e=undo.pollLast();if(e!=null){chars-=e.size();redo.addLast(e);}return e;}
 /** The step to reapply: replace [start, start+removed.length) with inserted. */
 Edit redo(){Edit e=redo.pollLast();if(e!=null){undo.addLast(e);chars+=e.size();}return e;}
 void clear(){undo.clear();redo.clear();chars=0;}
 static String revert(String text,Edit e){return text.substring(0,e.start)+e.removed+text.substring(e.start+e.inserted.length());}
 static String reapply(String text,Edit e){return text.substring(0,e.start)+e.inserted+text.substring(e.start+e.removed.length());}

 /** Indentation for a new line inserted at {@code newline}: the previous line's leading whitespace, plus one level after an opener. */
 static String indentAfter(CharSequence text,int newline){
  int lineStart=newline;while(lineStart>0&&text.charAt(lineStart-1)!='\n')lineStart--;
  int i=lineStart;while(i<newline&&(text.charAt(i)==' '||text.charAt(i)=='\t'))i++;
  String lead=text.subSequence(lineStart,i).toString();
  int k=newline-1;while(k>=i&&(text.charAt(k)==' '||text.charAt(k)=='\t'))k--;
  boolean opener=k>=i&&"{[(:".indexOf(text.charAt(k))>=0;
  return opener?lead+(lead.contains("\t")?"\t":"    "):lead;
 }

 /** Next match at or after {@code from}, wrapping to the start; -1 when absent. */
 static int find(String text,String query,int from,boolean matchCase){
  if(query==null||query.isEmpty()||text==null)return -1;String t=matchCase?text:text.toLowerCase(Locale.ROOT),q=matchCase?query:query.toLowerCase(Locale.ROOT);
  if(t.length()!=text.length()){t=text;q=query;}// locale lowering changed lengths: fall back to exact case
  int start=Math.max(0,Math.min(from,t.length()));int i=t.indexOf(q,start);return i>=0?i:t.indexOf(q);
 }
 static int count(String text,String query,boolean matchCase){if(query==null||query.isEmpty())return 0;int n=0,i=0;String t=matchCase?text:text.toLowerCase(Locale.ROOT),q=matchCase?query:query.toLowerCase(Locale.ROOT);if(t.length()!=text.length()){t=text;q=query;}while((i=t.indexOf(q,i))>=0){n++;i+=q.length();}return n;}
 static String replaceAll(String text,String query,String replacement,boolean matchCase){
  if(query==null||query.isEmpty())return text;StringBuilder b=new StringBuilder();String t=matchCase?text:text.toLowerCase(Locale.ROOT),q=matchCase?query:query.toLowerCase(Locale.ROOT);if(t.length()!=text.length()){t=text;q=query;}
  int i=0,j;while((j=t.indexOf(q,i))>=0){b.append(text,i,j).append(replacement);i=j+q.length();}b.append(text.substring(i));return b.toString();
 }
}
