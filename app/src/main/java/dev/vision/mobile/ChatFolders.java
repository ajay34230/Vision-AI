package dev.vision.mobile;

import java.io.IOException;
import java.util.*;
import java.util.regex.*;

/**
 * Chat requests about files and folders. Normal chat has no file access by itself, and small models answered "can you
 * read my folder?" with invented abilities. The app now recognises such requests, finds or asks for the folder (Android
 * only lets an app open folders the person picks) and answers from the real files, searched through every sub-folder.
 */
final class ChatFolders {
 private ChatFolders(){}

 private static final Pattern PLACE=Pattern.compile("(?i)\\b(folders?|director(y|ies)|files?|documents?|docs|project|projects|storage|internal|sub-?folders?|workspace|repo|repository)\\b"),
  VERB=Pattern.compile("(?i)\\b(read|open|look (in|at|into|through)|go through|search|find|list|scan|check|show|see|summari[sz]e|analy[sz]e|explain|review|access|browse|what('s| is) in|which files|contents? of|work on|use)\\b"),
  TASK=Pattern.compile("(?i)^\\s*(please\\s+)?(write|create|make|add|fix|edit|change|update|implement|complete|build|refactor|rename|delete|remove|continue|start|do|follow|generate|insert|replace|translate|convert|set up|setup)\\b"),
  NAMED=Pattern.compile("(?i)\\b(?:folder|directory|project)\\s+(?:called|named)\\s+[\"'“]?([\\p{L}\\p{N}_ .-]{1,40}?)[\"'”]?(?=[\\s,.?!]|$)"),
  BEFORE=Pattern.compile("(?i)\\b([\\p{L}\\p{N}_-]{2,40})\\s+(?:folder|directory|project)\\b"),
  QUOTED=Pattern.compile("[\"'“`]([^\"'”`]{1,60})[\"'”`]");
 private static final Set<String> NOT_NAMES=new HashSet<>(Arrays.asList("my","the","a","an","this","that","your","our","internal","whole","entire","project","attached","phone","device","local","each","every","any","all","same","new","which","what","some","main","root","sub","in","of","from","to","read","open","memory"));

 /** True when a chat message asks to read, search or work on files or folders. */
 static boolean asksForFiles(String text){if(text==null)return false;String t=text.trim();if(t.isEmpty()||t.length()>4000)return false;String first=t.split("\n")[0];
  if(!(VERB.matcher(first).find()||TASK.matcher(first).find()||first.matches("(?i).*\\b(can|could|do|are) you\\b.*")))return false;
  return OWNED.matcher(first).find()||folderHint(first)!=null&&Pattern.compile("(?i)\\b(folder|directory|project)\\b").matcher(first).find();}
 /** "my files", "the folder", "files in", "internal storage": the person means their own files, not files in general. */
 private static final Pattern OWNED=Pattern.compile("(?i)\\b(my|the|this|these|that|those|our|internal|phone'?s?|local|attached|all|every)\\s+(\\w+\\s+)?(folders?|director(y|ies)|files?|documents?|docs|project|projects|storage|sub-?folders?|workspace|repo|repository)\\b|\\b(folders?|files?|director(y|ies))\\s+(in|inside|from|of|on)\\b");
 private static final Pattern HOST=Pattern.compile("(?i)^\\s*(please\\s+)?(can you\\s+)?(host|serve|run|preview|open|start|launch)\\b.{0,60}\\b(site|website|web ?app|web page|webpage|locally|local ?host|on (this|my) phone)\\b");
 /** "host the website locally", "preview my site": the app serves the folder at 127.0.0.1 itself. */
 static boolean asksToHost(String text){return text!=null&&text.length()<300&&HOST.matcher(text.trim()).find();}
 /** True when the request asks for changes, so the folder agent should do it rather than a one-time answer. */
 static boolean isTask(String text){if(text==null)return false;if(TASK.matcher(text).find())return true;
  return Pattern.compile("(?i)(\\b(and|then)|[,.;:\\n])\\s*(please\\s+)?(write|create|make|add|fix|edit|change|update|implement|complete|build|refactor|rename|delete|remove|continue|start|do|follow|generate)\\b").matcher(text).find();}
 /** The folder the message names ("the bus folder", "folder called Bus", "'BusFleet'"), or null. */
 static String folderHint(String text){if(text==null)return null;Matcher m=NAMED.matcher(text);if(m.find())return m.group(1).trim();
  m=QUOTED.matcher(text);if(m.find())return m.group(1).trim();m=BEFORE.matcher(text);while(m.find()){String w=m.group(1);if(!NOT_NAMES.contains(w.toLowerCase(Locale.ROOT)))return w;}return null;}
 /** Index of the choice ({key,name}) whose name matches the hint: exact, then prefix, then contained either way; -1 if none. */
 static int match(List<String[]> choices,String hint){if(hint==null||hint.trim().isEmpty())return -1;String h=norm(hint);if(h.isEmpty())return -1;
  for(int pass=0;pass<3;pass++)for(int i=0;i<choices.size();i++){String n=norm(choices.get(i)[1].replaceFirst("^Vision project: ","").replace(" (access lost)",""));if(n.isEmpty())continue;
   if(pass==0&&n.equals(h)||pass==1&&n.startsWith(h)||pass==2&&(n.contains(h)||h.contains(n)))return i;}return -1;}
 private static String norm(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}

 private static final Pattern GUIDE=Pattern.compile("(?i)^(readme|start_here|start-here|quick_rules|rules|instructions|todo|tasks?|progress|notes|index|main|package\\.json|build\\.gradle(\\.kts)?|settings\\.gradle(\\.kts)?|androidmanifest\\.xml)(\\.[a-z]+)?$");
 /**
  * What the model gets for a question about a folder: the file tree (all sub-folders), lines matching the question's
  * keywords, then the contents of the most relevant text files (named in the question, matching its words, guide files
  * such as README, then the smallest) within {@code maxChars}. Hidden, key and build folders are skipped.
  */
 static String snapshot(ProjectFiles fs,String name,String question,int maxChars)throws IOException{List<ProjectFiles.Entry> all=fs.walk("",ProjectFiles.MAX_WALK);List<ProjectFiles.Entry> files=new ArrayList<>();
  for(ProjectFiles.Entry e:all)if(!secret(e.path))files.add(e);
  StringBuilder head=new StringBuilder("Folder "+name+" on this phone ("+files.size()+" file"+(files.size()==1?"":"s")+(all.size()>=ProjectFiles.MAX_WALK?", listing stopped at "+ProjectFiles.MAX_WALK:"")+", every sub-folder searched). Files:");
  int listed=0;for(ProjectFiles.Entry e:files){if(head.length()>maxChars/4){head.append("\n… ").append(files.size()-listed).append(" more");break;}head.append("\n- ").append(e.path).append(" (").append(size(e.size)).append(")");listed++;}
  if(files.isEmpty())return head.append("\n(no files)").toString();
  List<String> kw=WebResearch.keywords(question);kw.removeIf(k->PLACE.matcher(k).matches()||k.equals("folder")||k.equals("files"));
  StringBuilder hits=new StringBuilder();for(String k:kw){if(k.length()<4||hits.length()>maxChars/6)continue;for(String h:fs.search(k,6)){if(secret(h.substring(0,Math.max(0,h.indexOf(':')))))continue;if(hits.length()>maxChars/6)break;hits.append("\n").append(h);}}
  String ql=question==null?"":question.toLowerCase(Locale.ROOT);List<ProjectFiles.Entry> text=new ArrayList<>();for(ProjectFiles.Entry e:files)if(ProjectFiles.textName(e.name)&&e.size<=ProjectFiles.MAX_TEXT)text.add(e);
  Map<ProjectFiles.Entry,Integer> score=new HashMap<>();for(ProjectFiles.Entry e:text){String p=e.path.toLowerCase(Locale.ROOT);int s=0;if(ql.contains(e.name.toLowerCase(Locale.ROOT)))s+=100;for(String k:kw)if(p.contains(k))s+=10;if(GUIDE.matcher(e.name).matches())s+=5;if(hits.indexOf("\n"+e.path+":")>=0)s+=8;score.put(e,s);}
  text.sort((x,y)->score.get(y)!=score.get(x).intValue()?score.get(y)-score.get(x):Long.compare(x.size,y.size));
  StringBuilder body=new StringBuilder();int shown=0;String hitText=hits.length()==0?"":"\n\nLines matching your words:"+hits;
  for(ProjectFiles.Entry e:text){int room=maxChars-head.length()-hitText.length()-body.length()-160;if(room<300)break;String c;try{c=fs.read(e.path);}catch(IOException ex){continue;}
   if(c.length()>room){if(shown>0&&score.get(e)<10)continue;c=c.substring(0,room)+"\n… (cut: file continues)";}body.append("\n\n--- ").append(e.path).append(" ---\n").append(c);shown++;}
  String tail=shown<text.size()?"\n\n("+(text.size()-shown)+" more text file"+(text.size()-shown==1?" is":"s are")+" not included here. Ask about a file by name, or attach the folder (+ › Attach a project folder) so the agent can read and change everything.)":"";
  return head+hitText+(shown==0?"":"\n\nContents of "+shown+" file"+(shown==1?"":"s")+":")+body+tail;}
 private static boolean secret(String path){String n=path.substring(path.lastIndexOf('/')+1).toLowerCase(Locale.ROOT);return n.startsWith(".env")||n.endsWith(".jks")||n.endsWith(".keystore")||n.endsWith(".pem")||n.endsWith(".key")||n.equals("local.properties")||n.contains("secret")||n.contains("password")||n.contains("credential");}
 private static String size(long b){return b<1024?b+" B":b<1024*1024?(b/1024)+" KB":String.format(Locale.ROOT,"%.1f MB",b/1048576.0);}
}
