package dev.vision.mobile;

import java.util.*;
import java.util.regex.*;

/**
 * Live view of a reply that is still being written (owner request): text is shown as it arrives, but each code block
 * becomes one step line — "● ▸ Step 2 · style.css · CSS · writing… 40 lines" while it is written, "✓ ▸ Step 1 ·
 * index.html · HTML · 58 lines" when it is finished — instead of pages of raw code. Tapping a step line opens it (▾) and
 * shows its last lines; tapping again closes it. The finished reply is saved and shown in full as before.
 * Android-free.
 */
final class LiveSteps {
 private LiveSteps(){}
 static final int SHOW_LINES=30,PROSE_TAIL=4000;
 private static final Pattern FILE=Pattern.compile("([A-Za-z0-9_./-]+\\.(?:html?|css|js|mjs|ts|tsx|jsx|kt|kts|java|py|json|xml|md|gradle|sh|txt|yml|yaml|toml|c|cpp|h|swift|go|rs|sql|php|rb))\\b");
 private static final Pattern STEP=Pattern.compile("^[●✓] [▸▾] Step (\\d+) ·");

 static final class Section{final boolean code;final String lang,name,text;final boolean done;final int lines;
  Section(boolean code,String lang,String name,String text,boolean done){this.code=code;this.lang=lang;this.name=name;this.text=text;this.done=done;int n=0;if(code&&!text.isEmpty()){n=1;for(int i=0;i<text.length();i++)if(text.charAt(i)=='\n')n++;}this.lines=n;}}

 /** Splits visible reply text into prose and fenced code sections; the last code section is unfinished when its fence is not closed yet. */
 static List<Section> split(String visible){List<Section> out=new ArrayList<>();if(visible==null||visible.isEmpty())return out;String[] lines=visible.replace("\r\n","\n").split("\n",-1);
  StringBuilder prose=new StringBuilder(),code=null;String lang="",lastProse="";
  for(String l:lines){String t=l.trim();
   if(code==null){if(t.startsWith("```")){if(prose.length()>0){out.add(new Section(false,"","",trimEnd(prose.toString()),true));lastProse=prose.toString();prose.setLength(0);}lang=t.substring(3).trim().split("\\s+")[0];code=new StringBuilder();}
    else{if(prose.length()>0)prose.append('\n');prose.append(l);}}
   else{if(t.startsWith("```")){out.add(new Section(true,lang,fileName(lastProse,lang),trimEnd(code.toString()),true));code=null;lastProse="";}else{if(code.length()>0)code.append('\n');code.append(l);}}}
  if(code!=null)out.add(new Section(true,lang,fileName(lastProse,lang),trimEnd(code.toString()),false));
  else if(prose.length()>0)out.add(new Section(false,"","",trimEnd(prose.toString()),true));
  return out;}
 private static String trimEnd(String s){int e=s.length();while(e>0&&Character.isWhitespace(s.charAt(e-1)))e--;return s.substring(0,e);}
 /** The file a block is for: the last file name in the text just before it ("**style.css**", "Create index.html:"). */
 static String fileName(String before,String lang){if(before!=null){String tail=before.length()>300?before.substring(before.length()-300):before;Matcher m=FILE.matcher(tail);String last=null;while(m.find())last=m.group(1);if(last!=null)return last;}return "";}
 static String language(String lang){String l=lang==null?"":lang.toLowerCase(Locale.ROOT);
  switch(l){case "html":case "htm":return "HTML";case "css":return "CSS";case "js":case "javascript":return "JavaScript";case "ts":case "typescript":return "TypeScript";case "kotlin":case "kt":return "Kotlin";case "java":return "Java";case "py":case "python":return "Python";case "json":return "JSON";case "xml":return "XML";case "bash":case "sh":case "shell":return "Shell";case "":return "code";default:return l;}}

 /** One step line for a code section (1-based step number). */
 static String stepLine(Section s,int n,boolean open){String what=s.name.isEmpty()?language(s.lang):s.name+" · "+language(s.lang);
  return (s.done?"✓ ":"● ")+(open?"▾ ":"▸ ")+"Step "+n+" · "+what+" · "+(s.done?"":"writing… ")+s.lines+(s.lines==1?" line":" lines");}

 /** The live text: prose as written, each code block as a step line (opened ones followed by their last lines). */
 static String collapse(String visible,Set<Integer> open){List<Section> secs=split(visible);StringBuilder b=new StringBuilder();int n=0;
  for(Section s:secs){if(b.length()>0)b.append('\n');
   if(!s.code){b.append(s.text);continue;}
   n++;boolean o=open!=null&&open.contains(n);b.append(stepLine(s,n,o));
   if(o&&!s.text.isEmpty()){String[] ls=s.text.split("\n",-1);int from=Math.max(0,ls.length-SHOW_LINES);if(from>0)b.append("\n   … ").append(from).append(" earlier lines");for(int i=from;i<ls.length;i++)b.append("\n   ").append(ls[i]);}}
  String out=b.toString();
  /* long prose stays readable: keep the end, which is what is being written */
  if(out.length()>PROSE_TAIL*3){int cut=out.length()-PROSE_TAIL*3;int nl=out.indexOf('\n',cut);out="…\n"+out.substring(nl<0?cut:nl+1);}
  return out;}
 /** Number of code steps so far (for the status line). */
 static int steps(String visible){int n=0;for(Section s:split(visible))if(s.code)n++;return n;}
 /** The step number a live line toggles, or -1 when the line is not a step line. */
 static int stepOf(String line){Matcher m=STEP.matcher(line==null?"":line);return m.find()?Integer.parseInt(m.group(1)):-1;}
}
