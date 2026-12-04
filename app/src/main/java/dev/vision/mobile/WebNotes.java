package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * What the AI learned from the internet, kept as small text notes on this phone (not model training): after an answer that
 * used web results, the question, the answer and its sources are saved; later questions on the same topic get the closest
 * notes as reference, so the knowledge is reused even offline. Bounded in count and size; the owner can view and clear them.
 * Note text came from websites through a model, so it is always given to models as untrusted reference. Android-free.
 */
final class WebNotes {
 static final int MAX_NOTES=300,MAX_BODY=2500;
 static final class Note{final String file,topic,saved,body;final List<String> sources;Note(String file,String topic,String saved,List<String> sources,String body){this.file=file;this.topic=topic;this.saved=saved;this.sources=sources;this.body=body;}}
 private final File dir;
 WebNotes(File dir){this.dir=dir;}

 synchronized void save(String topic,String body,List<String> sources)throws IOException{String t=oneLine(topic,160),b=ModelRouter.stripThink(body==null?"":body).trim();if(t.isEmpty()||b.isEmpty())return;if(b.length()>MAX_BODY)b=b.substring(0,MAX_BODY)+"…";
  Files.createDirectories(dir.toPath());String stamp=new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date());String name=stamp+"-"+GitCoder.slug(t)+".md";
  StringBuilder s=new StringBuilder("# ").append(t).append("\nsaved: ").append(new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date())).append("\nsources:\n");for(String x:sources)s.append("- ").append(oneLine(x,300)).append('\n');s.append('\n').append(b).append('\n');
  Path tmp=dir.toPath().resolve(name+".tmp");Files.write(tmp,s.toString().getBytes(StandardCharsets.UTF_8));Files.move(tmp,dir.toPath().resolve(name),StandardCopyOption.REPLACE_EXISTING);
  List<String> names=names();for(int i=0;i+MAX_NOTES<names.size();i++)Files.deleteIfExists(dir.toPath().resolve(names.get(i)));}
 private List<String> names(){String[] n=dir.list((d,x)->x.endsWith(".md"));List<String> l=n==null?new ArrayList<>():new ArrayList<>(Arrays.asList(n));Collections.sort(l);return l;}
 /** Newest first. */
 synchronized List<Note> all(){List<Note> out=new ArrayList<>();List<String> n=names();Collections.reverse(n);for(String f:n){Note x=read(f);if(x!=null)out.add(x);}return out;}
 private Note read(String f){try{List<String> lines=Files.readAllLines(dir.toPath().resolve(f),StandardCharsets.UTF_8);if(lines.isEmpty()||!lines.get(0).startsWith("# "))return null;String topic=lines.get(0).substring(2),saved="";List<String> src=new ArrayList<>();int i=1;
   for(;i<lines.size();i++){String l=lines.get(i);if(l.startsWith("saved: "))saved=l.substring(7);else if(l.startsWith("- "))src.add(l.substring(2));else if(l.isEmpty()){i++;break;}}
   return new Note(f,topic,saved,src,String.join("\n",lines.subList(Math.min(i,lines.size()),lines.size())).trim());}catch(IOException e){return null;}}
 int count(){return names().size();}
 synchronized void clear()throws IOException{for(String n:names())Files.deleteIfExists(dir.toPath().resolve(n));}
 synchronized void delete(String file)throws IOException{if(file.contains("/")||file.contains("\\")||!file.endsWith(".md"))throw new IOException("Invalid note");Files.deleteIfExists(dir.toPath().resolve(file));}

 private static Set<String> words(String s){Set<String> w=new HashSet<>();for(String x:s.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}_]+"))if(x.length()>=4&&!STOP.contains(x))w.add(x);return w;}
 private static final Set<String> STOP=new HashSet<>(Arrays.asList("what","which","when","where","about","there","their","this","that","with","from","have","does","into","your","would","could","should","please","tell","show","explain","make","using","best","more","most","some","than","then","them","they","were","will","what's","how's"));
 /** The closest notes to a question (topic words count triple), formatted as reference text within {@code max} characters; "" if none fit. */
 synchronized String relevant(String query,int max){Set<String> q=words(query);if(q.isEmpty()||max<200)return "";List<Object[]> scored=new ArrayList<>();
  for(Note n:all()){int s=0;Set<String> t=words(n.topic),b=words(n.body);for(String w:q){if(t.contains(w))s+=3;else if(b.contains(w))s+=1;}if(s>=Math.min(4,q.size()+1))scored.add(new Object[]{s,n});}
  scored.sort((a,b)->(Integer)b[0]-(Integer)a[0]);StringBuilder out=new StringBuilder();for(int i=0;i<Math.min(3,scored.size());i++){Note n=(Note)scored.get(i)[1];String block="- "+n.topic+" (saved "+n.saved+(n.sources.isEmpty()?"":", from "+n.sources.get(0))+"):\n"+n.body+"\n";
   if(out.length()+block.length()>max){if(out.length()==0)out.append(block,0,Math.max(0,max-1));break;}out.append(block);}
  return out.toString().trim();}
 private static String oneLine(String s,int n){String t=s==null?"":s.replaceAll("\\s+"," ").trim();return t.length()>n?t.substring(0,n):t;}
}
