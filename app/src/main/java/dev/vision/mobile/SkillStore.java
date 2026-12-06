package dev.vision.mobile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
public final class SkillStore {
 static final long MAX_EXPANDED=256L*1024*1024;
 private static final int MAX_MARKDOWN=12_000_000, MAX_ENTRY=262144;
 private static boolean safe(String name){
  if(name.isEmpty()||name.startsWith("/")||name.contains("\\")||name.contains(":")||name.length()>1024||name.matches(".*[\\p{Cntrl}].*"))return false;
  for(String part:name.split("/",-1))if(part.isEmpty()||part.equals(".")||part.equals(".."))return false;return true;
 }
 private static boolean resource(String p){return (p.startsWith("skills/")||p.startsWith("agents/")||p.startsWith("rules/"))&&p.endsWith(".md");}
 public static Map<String,String> read(InputStream input)throws IOException{return read(input,MAX_EXPANDED);}
 static Map<String,String> read(InputStream input,long expandedLimit)throws IOException{
  Map<String,String> result=new TreeMap<>();long total=0,expanded=0;int entries=0;
  try(ZipInputStream zip=new ZipInputStream(input)){ZipEntry e;byte[] buffer=new byte[8192];
   while((e=zip.getNextEntry())!=null){if(++entries>30000)throw new IOException("Too many entries");
    String name=e.getName(),path=name;int slash=name.indexOf('/');if(!resource(name)&&slash>=0)path=name.substring(slash+1);
    boolean keep=!e.isDirectory()&&safe(name)&&safe(path)&&resource(path);
    ByteArrayOutputStream out=keep?new ByteArrayOutputStream():null;int n;
    // Drain even excluded entries through the same expansion budget, not ZipInputStream's implicit unbounded skip.
    while((n=zip.read(buffer))!=-1){expanded+=n;if(expanded>expandedLimit)throw new IOException("Archive expansion limit exceeded");if(keep){total+=n;if(out.size()+n>MAX_ENTRY||total>MAX_MARKDOWN)throw new IOException("Markdown import limit exceeded");out.write(buffer,0,n);}}
    if(keep){if(result.containsKey(path))throw new IOException("Duplicate ECC resource: "+path);result.put(path,out.toString(StandardCharsets.UTF_8.name()));}
   }
  }return result;
 }
 /**
  * For small on-device models: only the selected skills that share a word with the message. A selected image-prompt
  * skill made a 0.5B model answer "can you read my folders?" with an offer to rewrite image prompts.
  */
 public static String relevantContext(Map<String,String> files,Collection<String> selected,int limit,String message){List<String> kw=WebResearch.keywords(message);List<String> keep=new ArrayList<>();
  for(String key:selected){String v=files.get(key);if(v==null)continue;String about=(key+" "+v.substring(0,Math.min(v.length(),400))).toLowerCase(Locale.ROOT);for(String k:kw)if(k.length()>=4&&about.contains(k)){keep.add(key);break;}}
  return context(files,keep,limit);}
 public static String context(Map<String,String> files, Collection<String> selected,int limit){StringBuilder b=new StringBuilder();for(String key:selected){String value=files.get(key);if(value==null)continue;String section="\n--- "+key+" ---\n"+value; if(b.length()+section.length()>limit)continue;b.append(section);}return b.toString();}
}
