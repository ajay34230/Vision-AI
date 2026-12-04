package dev.vision.mobile;

import java.io.IOException;
import java.util.*;
import java.util.regex.*;

/**
 * Precise code edits from a model, in the search/replace format used by professional coding agents:
 * <pre>
 * FILE: app/src/Main.kt
 * &lt;&lt;&lt;&lt;&lt;&lt;&lt; SEARCH
 * exact lines from the current file
 * =======
 * the new lines
 * &gt;&gt;&gt;&gt;&gt;&gt;&gt; REPLACE
 * </pre>
 * An empty SEARCH creates a new file (or appends to an empty one); "DELETE: path" deletes a file. Edits are applied to an
 * in-memory copy first, so a failed match changes nothing; the errors go back to the model. Model text is data, never run.
 * Also produces unified diffs for review. Android-free.
 */
final class CodeEdits {
 static final class Edit{final String path,search,replace;final boolean delete;Edit(String p,String s,String r,boolean d){path=p;search=s;replace=r;delete=d;}}
 private static final Pattern FILE=Pattern.compile("^\\s*(?:\\*\\*|`)?(FILE|DELETE)\\s*:\\s*`?([^`*\\s][^`*]*?)`?(?:\\*\\*)?\\s*$");
 private static final Pattern START=Pattern.compile("^\\s*<{5,9}\\s*SEARCH\\s*$"),MID=Pattern.compile("^\\s*={5,9}\\s*$"),END=Pattern.compile("^\\s*>{5,9}\\s*REPLACE\\s*$");

 /** Reads every FILE/SEARCH/REPLACE and DELETE block (code fences around blocks are ignored). */
 static List<Edit> parse(String text)throws IOException{List<Edit> out=new ArrayList<>();if(text==null)return out;String[] lines=ModelRouter.stripThink(text).replace("\r\n","\n").split("\n",-1);String path=null;
  for(int i=0;i<lines.length;i++){Matcher f=FILE.matcher(lines[i]);if(f.matches()){String p=f.group(2).trim();if(f.group(1).equals("DELETE")){out.add(new Edit(p,"","",true));path=null;}else path=p;continue;}
   if(START.matcher(lines[i]).matches()){if(path==null)throw new IOException("A SEARCH block has no FILE: line before it");StringBuilder s=new StringBuilder(),r=new StringBuilder();int j=i+1;
    for(;j<lines.length&&!MID.matcher(lines[j]).matches();j++){if(START.matcher(lines[j]).matches()||END.matcher(lines[j]).matches())throw new IOException("Malformed edit block for "+path);s.append(lines[j]).append('\n');}
    if(j>=lines.length)throw new IOException("Edit block for "+path+" has no =======");int k=j+1;for(;k<lines.length&&!END.matcher(lines[k]).matches();k++)r.append(lines[k]).append('\n');if(k>=lines.length)throw new IOException("Edit block for "+path+" has no >>>>>>> REPLACE");
    out.add(new Edit(path,s.toString(),r.toString(),false));i=k;}}
  return out;}

 /** Result of applying edits to an in-memory copy: new contents (null = deleted) and any errors. */
 static final class Applied{final Map<String,String> files=new LinkedHashMap<>();final List<String> errors=new ArrayList<>();}
 /**
  * Applies edits on top of {@code current} (path → content, missing = new file). Each SEARCH must match exactly once;
  * if it does not, a match that ignores leading/trailing whitespace per line is tried. Paths are checked by {@code pathOk}.
  */
 static Applied apply(List<Edit> edits,java.util.function.Function<String,String> current,java.util.function.Predicate<String> pathOk){Applied a=new Applied();
  for(Edit e:edits){if(!pathOk.test(e.path)){a.errors.add(e.path+": path not allowed");continue;}
   String now=a.files.containsKey(e.path)?a.files.get(e.path):current.apply(e.path);
   if(e.delete){if(now==null)a.errors.add(e.path+": cannot delete, file does not exist");else a.files.put(e.path,null);continue;}
   if(e.search.isEmpty()){if(now==null||now.isEmpty())a.files.put(e.path,e.replace);else a.errors.add(e.path+": already exists; use a SEARCH block with lines from it");continue;}
   if(now==null){a.errors.add(e.path+": file not found; use an empty SEARCH to create it");continue;}
   int at=now.indexOf(e.search);if(at>=0&&now.indexOf(e.search,at+1)<0){a.files.put(e.path,now.substring(0,at)+e.replace+now.substring(at+e.search.length()));continue;}
   if(at>=0){a.errors.add(e.path+": SEARCH text appears more than once; include more surrounding lines");continue;}
   int[] r=looseFind(now,e.search);if(r==null){a.errors.add(e.path+": SEARCH text not found:\n"+PhasedTeam.cut(e.search.trim(),300));continue;}if(r[0]<0){a.errors.add(e.path+": SEARCH text matches more than once; include more surrounding lines");continue;}
   a.files.put(e.path,now.substring(0,r[0])+reindent(e.replace,now.substring(r[0],r[1]),e.search)+now.substring(r[1]));}
  return a;}
 /** Line-wise match ignoring surrounding whitespace: {start,end} char offsets, null if none, {-1,-1} if ambiguous. */
 static int[] looseFind(String text,String search){List<String> want=new ArrayList<>();for(String l:search.split("\n",-1))want.add(l.trim());while(!want.isEmpty()&&want.get(want.size()-1).isEmpty())want.remove(want.size()-1);while(!want.isEmpty()&&want.get(0).isEmpty())want.remove(0);if(want.isEmpty())return null;
  String[] lines=text.split("\n",-1);int[] starts=new int[lines.length+1];for(int i=0,o=0;i<lines.length;i++){starts[i]=o;o+=lines[i].length()+1;}starts[lines.length]=text.length()+1;int[] found=null;
  for(int i=0;i+want.size()<=lines.length;i++){boolean ok=true;for(int k=0;k<want.size()&&ok;k++)ok=lines[i+k].trim().equals(want.get(k));if(!ok)continue;if(found!=null)return new int[]{-1,-1};int end=Math.min(text.length(),starts[i+want.size()]);found=new int[]{starts[i],end};}
  return found;}
 /** When the model got indentation wrong, shift the replacement by the difference between the file and its SEARCH text. */
 private static String reindent(String replace,String matched,String search){String fileIndent=lead(firstNonBlank(matched)),searchIndent=lead(firstNonBlank(search));if(fileIndent.equals(searchIndent))return endNl(replace,matched);
  StringBuilder b=new StringBuilder();for(String l:replace.split("\n",-1)){if(l.isEmpty()){b.append('\n');continue;}b.append(l.startsWith(searchIndent)?fileIndent+l.substring(searchIndent.length()):l).append('\n');}String s=b.substring(0,b.length()-1);return endNl(s,matched);}
 private static String endNl(String s,String matched){boolean want=matched.endsWith("\n");if(want&&!s.endsWith("\n"))return s+"\n";if(!want&&s.endsWith("\n"))return s.substring(0,s.length()-1);return s;}
 private static String firstNonBlank(String s){for(String l:s.split("\n"))if(!l.trim().isEmpty())return l;return "";}
 private static String lead(String l){int i=0;while(i<l.length()&&(l.charAt(i)==' '||l.charAt(i)=='\t'))i++;return l.substring(0,i);}

 /** Unified diff (3 lines of context) between two versions; null/absent means the file does not exist. */
 static String diff(String path,String before,String after){if(Objects.equals(before,after))return "";String[] a=lines(before),b=lines(after);
  StringBuilder out=new StringBuilder("--- ").append(before==null?"/dev/null":"a/"+path).append("\n+++ ").append(after==null?"/dev/null":"b/"+path).append('\n');
  if((long)a.length*b.length>4_000_000L){out.append("@@ large change: ").append(a.length).append(" → ").append(b.length).append(" lines @@\n");return out.toString();}
  int n=a.length,m=b.length;int[][] l=new int[n+1][m+1];for(int i=n-1;i>=0;i--)for(int j=m-1;j>=0;j--)l[i][j]=a[i].equals(b[j])?l[i+1][j+1]+1:Math.max(l[i+1][j],l[i][j+1]);
  List<String> ops=new ArrayList<>();int i=0,j=0;while(i<n||j<m){if(i<n&&j<m&&a[i].equals(b[j])){ops.add(" "+a[i]);i++;j++;}else if(i<n&&(j>=m||l[i+1][j]>=l[i][j+1])){ops.add("-"+a[i]);i++;}else{ops.add("+"+b[j]);j++;}}
  List<Integer> changes=new ArrayList<>();for(int t=0;t<ops.size();t++)if(ops.get(t).charAt(0)!=' ')changes.add(t);
  int c=0;while(c<changes.size()){int first=changes.get(c),last=first;while(c+1<changes.size()&&changes.get(c+1)-last<=7){c++;last=changes.get(c);}c++;
   int from=Math.max(0,first-3),to=Math.min(ops.size(),last+4);int oldLine=1,newLine=1;for(int t=0;t<from;t++){char x=ops.get(t).charAt(0);if(x!='+')oldLine++;if(x!='-')newLine++;}
   int oldCount=0,newCount=0;StringBuilder h=new StringBuilder();for(int t=from;t<to;t++){String op=ops.get(t);char x=op.charAt(0);if(x!='+')oldCount++;if(x!='-')newCount++;h.append(op).append('\n');}
   out.append(String.format(Locale.ROOT,"@@ -%d,%d +%d,%d @@\n",oldCount==0?oldLine-1:oldLine,oldCount,newCount==0?newLine-1:newLine,newCount)).append(h);}
  return out.toString();}
 private static String[] lines(String s){if(s==null||s.isEmpty())return new String[0];String t=s.endsWith("\n")?s.substring(0,s.length()-1):s;return t.split("\n",-1);}
 /** "+added −removed" line counts of a diff. */
 static int[] stats(String diff){int add=0,del=0;for(String l:diff.split("\n")){if(l.startsWith("+++")||l.startsWith("---"))continue;if(l.startsWith("+"))add++;else if(l.startsWith("-"))del++;}return new int[]{add,del};}
}
