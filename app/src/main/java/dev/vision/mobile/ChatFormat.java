package dev.vision.mobile;

import java.util.*;

/**
 * 07.06: splits a model reply into display blocks — reasoning ({@code <think>}), fenced code, and markdown text with
 * inline runs. Android-free so the parser is JVM-tested; MainActivity turns runs into spans. Unclosed fences and
 * {@code <think>} (streaming or truncated replies) are tolerated and flagged as {@code open}. Nothing is executed or linked.
 */
final class ChatFormat {
 private ChatFormat(){}
 enum Kind{TEXT,CODE,THINK}
 static final int BOLD=1,ITALIC=2,CODE=4,HEADING=8;

 static final class Block {
  final Kind kind;final String text,language;final boolean open;
  Block(Kind k,String t,String lang,boolean open){kind=k;text=t;language=lang;this.open=open;}
  @Override public String toString(){return kind+(language.isEmpty()?"":"["+language+"]")+(open?"(open)":"")+":"+text;}
 }
 static final class Run {
  final String text;final int style;
  Run(String t,int s){text=t;style=s;}
  @Override public String toString(){return style+":"+text;}
 }

 static List<Block> parse(String reply){
  List<Block> out=new ArrayList<>();if(reply==null||reply.isEmpty())return out;String s=reply.replace("\r\n","\n");
  String lead=s.stripLeading();
  if(lead.startsWith("<think>")){
   int end=lead.indexOf("</think>");
   if(end<0){out.add(new Block(Kind.THINK,lead.substring(7).trim(),"",true));return out;}
   String t=lead.substring(7,end).trim();if(!t.isEmpty())out.add(new Block(Kind.THINK,t,"",false));
   s=lead.substring(end+8);
  }
  StringBuilder text=new StringBuilder();String[] lines=s.split("\n",-1);
  for(int i=0;i<lines.length;i++){
   String line=lines[i],trim=line.trim();
   if(trim.startsWith("```")){
    int n=0;while(n<trim.length()&&trim.charAt(n)=='`')n++;String fence=trim.substring(0,n);
    flush(out,text);String lang=trim.substring(n).trim();if(!lang.matches("[A-Za-z0-9_+#.-]{0,24}"))lang="";
    StringBuilder code=new StringBuilder();boolean closed=false;int j=i+1;
    for(;j<lines.length;j++){if(lines[j].trim().equals(fence)){closed=true;break;}if(j>i+1)code.append('\n');code.append(lines[j]);}
    out.add(new Block(Kind.CODE,code.toString(),lang,!closed));i=j;continue;
   }
   if(text.length()>0)text.append('\n');text.append(line);
  }
  flush(out,text);return out;
 }
 private static void flush(List<Block> out,StringBuilder text){String t=text.toString();text.setLength(0);if(!t.trim().isEmpty())out.add(new Block(Kind.TEXT,trimBlankLines(t),"",false));}
 private static String trimBlankLines(String t){int a=0,b=t.length();while(a<b&&t.charAt(a)=='\n')a++;while(b>a&&Character.isWhitespace(t.charAt(b-1)))b--;return t.substring(a,b);}

 /** Markdown subset per line: #–###### headings, "-"/"*"/"+" bullets → "•", **bold**, *italic*, `code`. */
 static List<Run> inline(String text){
  List<Run> runs=new ArrayList<>();String[] lines=text.split("\n",-1);
  for(int li=0;li<lines.length;li++){
   if(li>0)add(runs,"\n",0);String line=lines[li];int base=0;
   java.util.regex.Matcher h=java.util.regex.Pattern.compile("^\\s{0,3}#{1,6}\\s+(.*?)\\s*#*\\s*$").matcher(line);
   java.util.regex.Matcher b=java.util.regex.Pattern.compile("^(\\s*)[-*+]\\s+(.*)$").matcher(line);
   if(h.matches()){line=h.group(1);base=HEADING|BOLD;}
   else if(b.matches()&&!line.trim().matches("[-*_]{3,}")){add(runs,b.group(1)+"• ",0);line=b.group(2);}
   else if(line.trim().matches("[-*_]{3,}")){add(runs,"────────",0);continue;}
   spans(runs,line,base);
  }
  return runs;
 }
 private static void spans(List<Run> runs,String s,int base){
  int i=0;StringBuilder plain=new StringBuilder();
  while(i<s.length()){
   char c=s.charAt(i);
   if(c=='`'){int e=s.indexOf('`',i+1);if(e>i+1){add(runs,plain.toString(),base);plain.setLength(0);add(runs,s.substring(i+1,e),base|CODE);i=e+1;continue;}}
   if(c=='*'&&s.startsWith("**",i)){int e=s.indexOf("**",i+2);if(e>i+2){add(runs,plain.toString(),base);plain.setLength(0);spans(runs,s.substring(i+2,e),base|BOLD);i=e+2;continue;}}
   if(c=='*'&&i+1<s.length()&&s.charAt(i+1)!=' '&&s.charAt(i+1)!='*'){int e=s.indexOf('*',i+1);if(e>i+1&&s.charAt(e-1)!=' '){add(runs,plain.toString(),base);plain.setLength(0);spans(runs,s.substring(i+1,e),base|ITALIC);i=e+1;continue;}}
   plain.append(c);i++;
  }
  add(runs,plain.toString(),base);
 }
 private static void add(List<Run> runs,String t,int style){if(t.isEmpty())return;if(!runs.isEmpty()&&runs.get(runs.size()-1).style==style){Run last=runs.remove(runs.size()-1);runs.add(new Run(last.text+t,style));}else runs.add(new Run(t,style));}

 /** Plain text of all runs (what a screen reader and Copy see for text blocks). */
 static String plain(List<Run> runs){StringBuilder b=new StringBuilder();for(Run r:runs)b.append(r.text);return b.toString();}
}
