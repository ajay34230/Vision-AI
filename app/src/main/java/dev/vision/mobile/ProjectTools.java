package dev.vision.mobile;

import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** Explicitly approved, bounded snapshots. No commands or network access. */
public final class ProjectTools {
 public static final int MAX_FILES=100, MAX_FILE=1_000_000, MAX_TOTAL=12_000_000;
 private static final Map<String,String> MIME=new HashMap<>();
 private static final Set<String> EXCLUDED=new HashSet<>(Arrays.asList("build","node_modules","local.properties","gradle.properties","google-services.json","vision_progress.md","credentials.json","secrets.json","id_rsa","id_ed25519"));
 static {String[][] values={{"html","text/html"},{"htm","text/html"},{"css","text/css"},{"js","text/javascript"},{"mjs","text/javascript"},{"json","application/json"},{"png","image/png"},{"jpg","image/jpeg"},{"jpeg","image/jpeg"},{"gif","image/gif"},{"webp","image/webp"},{"ico","image/x-icon"},{"woff","font/woff"},{"woff2","font/woff2"}};for(String[] pair:values)MIME.put(pair[0],pair[1]);}

 public static boolean permitted(String path){
  if(path==null||path.isEmpty()||path.length()>240||path.startsWith("/")||path.contains("\\")||path.matches(".*[\\p{Cntrl}].*")||path.contains(":"))return false;
  for(String s:path.split("/",-1)){String x=s.toLowerCase(Locale.ROOT);if(s.isEmpty()||s.startsWith(".")||EXCLUDED.contains(x)||x.endsWith(".jks")||x.endsWith(".keystore")||x.endsWith(".pem")||x.endsWith(".key")||x.endsWith(".p12"))return false;}
  return true;
 }
 public static String mime(String path){int p=path.lastIndexOf('.');return p<0?null:MIME.get(path.substring(p+1).toLowerCase(Locale.ROOT));}
 public static boolean html(String path){return "text/html".equals(mime(path));}
 public static List<String> scope(Workspace w,String input,boolean webOnly)throws IOException{
  List<String> paths=new ArrayList<>();Set<String> seen=new HashSet<>();
  for(String line:input.split("\\r?\\n")){String p=line.trim();if(p.isEmpty())continue;if(!permitted(p)||!seen.add(p)||!w.exists(p)||(webOnly&&mime(p)==null))throw new IOException("Invalid, missing, duplicate or excluded file: "+p);if(paths.size()>=MAX_FILES)throw new IOException("Maximum "+MAX_FILES+" files");paths.add(p);}
  if(paths.isEmpty())throw new IOException("Select project files first");return paths;
 }
 public static List<String> suggested(Workspace w,boolean webOnly)throws IOException{List<String> result=new ArrayList<>();for(String p:w.list())if(permitted(p)&&(!webOnly||mime(p)!=null)&&result.size()<MAX_FILES)result.add(p);return result;}
 public static final class Snapshot {
  private final Map<String,byte[]> files;
  private Snapshot(Map<String,byte[]> files){this.files=Collections.unmodifiableMap(files);}
  public Set<String> paths(){return files.keySet();}
  public boolean has(String path){return files.containsKey(path);}
  public InputStream open(String path){byte[] b=files.get(path);return b==null?null:new ByteArrayInputStream(b);}
  public String text(String path){byte[] b=files.get(path);return b==null?null:new String(b,StandardCharsets.UTF_8);}
 }
 public static Snapshot capture(Workspace w,String input,boolean webOnly)throws IOException{
  Map<String,byte[]> files=new LinkedHashMap<>();long total=0;
  for(String p:scope(w,input,webOnly)){Path f=w.resolve(p);try(InputStream in=Files.newInputStream(f,LinkOption.NOFOLLOW_LINKS);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){total+=n;if(out.size()+n>MAX_FILE||total>MAX_TOTAL)throw new IOException("Snapshot size limit exceeded: "+p);out.write(b,0,n);}files.put(p,out.toByteArray());}}
  return new Snapshot(files);
 }
 /** Strict virtual-origin routing. URI parsing decodes percent escapes once. */
 public static String route(String raw,String host){try{URI u=new URI(raw);if(!"https".equals(u.getScheme())||!host.equals(u.getHost())||u.getPort()!=-1||u.getRawUserInfo()!=null)return null;String p=u.getPath();if(p==null||!p.startsWith("/"))return null;p=p.substring(1);return permitted(p)&&mime(p)!=null?p:null;}catch(Exception e){return null;}}
 public static String url(String host,String path)throws IOException{if(!permitted(path)||mime(path)==null)throw new IOException("Invalid preview path");try{return new URI("https",host,"/"+path,null).toASCIIString();}catch(Exception e){throw new IOException(e);}}
 // ---- 04.06/04.07: project ZIP import (preview first, then apply)
 static final int IMPORT_MAX_FILES=500,IMPORT_MAX_ENTRIES=5000;
 static final long IMPORT_MAX_TOTAL=24_000_000,IMPORT_MAX_EXPANDED=64_000_000,IMPORT_MAX_RATIO=200;
 /** What an archive would add to the workspace. Nothing is written until {@link #apply}. */
 public static final class ArchivePreview{
  public final Map<String,String> files;public final List<String> skipped;public final long bytes;public final String strippedRoot;
  ArchivePreview(Map<String,String> files,List<String> skipped,long bytes,String strippedRoot){this.files=Collections.unmodifiableMap(files);this.skipped=Collections.unmodifiableList(skipped);this.bytes=bytes;this.strippedRoot=strippedRoot;}
  public List<String> overwrites(Workspace w){List<String> out=new ArrayList<>();for(String p:files.keySet()){try{if(w.exists(p))out.add(p);}catch(IOException ignored){}}return out;}
  public String summary(Workspace w){int over=overwrites(w).size();return files.size()+" text files ("+(bytes+999)/1000+" KB) will be written to the project"+(over>0?"; "+over+" existing files will be replaced":"; no existing files are replaced")+(strippedRoot.isEmpty()?"":"; top folder \""+strippedRoot+"\" removed")+(skipped.isEmpty()?".":". Skipped "+skipped.size()+": "+String.join(", ",skipped.subList(0,Math.min(5,skipped.size())))+(skipped.size()>5?", …":""));}
 }
 /**
  * Reads a ZIP without extracting anything: rejects traversal/absolute/hidden/secret paths ({@link #permitted}),
  * duplicates, too many entries, oversize files, total expansion and suspicious compression ratios (archive bombs).
  * Binary or non-UTF-8 files are skipped and listed. Symbolic-link entries can only become ordinary text files.
  */
 public static ArchivePreview readArchive(InputStream input)throws IOException{
  Map<String,byte[]> raw=new LinkedHashMap<>();List<String> skipped=new ArrayList<>();long expanded=0;int entries=0;
  try(ZipInputStream zip=new ZipInputStream(input)){
   ZipEntry e;byte[] buf=new byte[8192];
   while((e=zip.getNextEntry())!=null){
    if(++entries>IMPORT_MAX_ENTRIES)throw new IOException("Archive has too many entries");
    String name=e.getName();
    ByteArrayOutputStream out=new ByteArrayOutputStream();long size=0;int n;boolean tooBig=false;
    while((n=zip.read(buf))!=-1){expanded+=n;size+=n;if(expanded>IMPORT_MAX_EXPANDED)throw new IOException("Archive expands beyond "+IMPORT_MAX_EXPANDED/1_000_000+" MB; import refused");if(size>MAX_FILE)tooBig=true;else out.write(buf,0,n);}
    long packed=e.getCompressedSize();
    if(packed>0&&size/packed>IMPORT_MAX_RATIO&&size>8_000_000)throw new IOException("Suspicious compression ratio in "+name+"; import refused");
    if(e.isDirectory())continue;
    if(tooBig){skipped.add(name+" (over 1 MB)");continue;}
    if(raw.containsKey(name))throw new IOException("Duplicate archive entry: "+name);
    raw.put(name,out.toByteArray());
   }
  }
  // GitHub-style archives wrap everything in one folder ("repo-main/"); remove it when all entries share it.
  String root="";
  if(!raw.isEmpty()){String first=raw.keySet().iterator().next();int slash=first.indexOf('/');
   if(slash>0){String prefix=first.substring(0,slash+1);boolean all=true;for(String k:raw.keySet())if(!k.startsWith(prefix)||k.length()==prefix.length()){all=false;break;}if(all)root=prefix.substring(0,prefix.length()-1);}}
  Map<String,String> files=new TreeMap<>();long total=0;
  java.nio.charset.CharsetDecoder utf8=StandardCharsets.UTF_8.newDecoder();
  for(Map.Entry<String,byte[]> en:raw.entrySet()){
   String path=root.isEmpty()?en.getKey():en.getKey().substring(root.length()+1);
   if(!permitted(path)){skipped.add(en.getKey()+" (unsafe or excluded path)");continue;}
   String text;try{text=utf8.decode(java.nio.ByteBuffer.wrap(en.getValue())).toString();}catch(java.nio.charset.CharacterCodingException x){skipped.add(path+" (binary)");continue;}
   if(text.indexOf('\0')>=0){skipped.add(path+" (binary)");continue;}
   if(files.size()>=IMPORT_MAX_FILES)throw new IOException("Archive has more than "+IMPORT_MAX_FILES+" files");
   total+=en.getValue().length;if(total>IMPORT_MAX_TOTAL)throw new IOException("Archive text exceeds "+IMPORT_MAX_TOTAL/1_000_000+" MB");
   files.put(path,text);
  }
  if(files.isEmpty())throw new IOException("No importable text files in this archive"+(skipped.isEmpty()?"":" ("+skipped.size()+" skipped)"));
  return new ArchivePreview(new TreeMap<>(files),skipped,total,root);
 }
 /** Writes each previewed file atomically through {@link Workspace#write}; stops at the first error and reports how far it got. */
 public static int apply(Workspace w,ArchivePreview p)throws IOException{
  int done=0;
  for(Map.Entry<String,String> f:p.files.entrySet()){
   try{w.write(f.getKey(),f.getValue());done++;}
   catch(IOException ex){throw new IOException("Imported "+done+" of "+p.files.size()+" files; stopped at "+f.getKey()+": "+ex.getMessage(),ex);}
  }
  return done;
 }
 public static void export(Snapshot s,OutputStream destination)throws IOException{try(ZipOutputStream zip=new ZipOutputStream(destination)){for(String p:s.paths()){zip.putNextEntry(new ZipEntry(p));try(InputStream in=s.open(p)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)zip.write(b,0,n);}zip.closeEntry();}}}
 private static final Pattern ATTR=Pattern.compile("(?is)\\b(?:src|href)\\s*=\\s*(['\"])(.*?)\\1");
 private static final Pattern CSS=Pattern.compile("(?is)url\\(\\s*(['\"]?)([^)'\"]+)\\1\\s*\\)");
 public static List<String> validate(Snapshot s,String entry){List<String> findings=new ArrayList<>();if(!html(entry)||!s.has(entry))findings.add("ERROR: Selected HTML entry is absent: "+entry);
  for(String p:s.paths()){String type=mime(p);if(!"text/html".equals(type)&&!"text/css".equals(type))continue;String text=s.text(p);if(text.trim().isEmpty())findings.add("WARNING: Empty file: "+p);
   if(html(p)&&!text.toLowerCase(Locale.ROOT).contains("<html"))findings.add("WARNING: No explicit html element: "+p);
   Matcher m=(html(p)?ATTR:CSS).matcher(text);while(m.find()&&findings.size()<100){String ref=m.group(2).trim();if(ref.length()>500){findings.add("WARNING: Oversized reference in "+p);continue;}if(ref.isEmpty()||ref.startsWith("#")||ref.startsWith("data:"))continue;try{URI u=new URI(ref);if(u.isAbsolute()||u.getRawAuthority()!=null){findings.add("WARNING: External or unsupported reference (preview blocks it): "+p+" -> "+ref);continue;}URI base=new URI("https","preview.invalid","/"+p,null);String resolved=route(base.resolve(u).normalize().toString(),"preview.invalid");if(resolved==null||!s.has(resolved))findings.add("WARNING: Missing or unsupported reference: "+p+" -> "+ref);}catch(Exception e){findings.add("WARNING: Invalid reference: "+p+" -> "+ref);}}
   if(findings.size()>=100)break;
  }return findings;
 }
 public static String report(Snapshot s,String entry){List<String> f=validate(s,entry);return "Static reference scan (heuristic; not compilation or runtime tests)\nFiles: "+s.paths().size()+"\nEntry: "+entry+"\n"+(f.isEmpty()?"No issues detected by this limited scan.":String.join("\n",f));}
 /** Recognizes a conventional Android Gradle project, never evaluates build scripts. */
 public static String androidReport(Snapshot s){List<String> findings=new ArrayList<>();
  if(!s.has("settings.gradle")&&!s.has("settings.gradle.kts"))findings.add("Missing root settings.gradle(.kts)");
  if(!s.has("build.gradle")&&!s.has("build.gradle.kts"))findings.add("No root build.gradle(.kts) (may be valid in some layouts)");
  List<String> modules=new ArrayList<>();for(String p:s.paths())if(p.endsWith("/src/main/AndroidManifest.xml")){String module=p.substring(0,p.length()-"/src/main/AndroidManifest.xml".length());modules.add(module);if(!s.has(module+"/build.gradle")&&!s.has(module+"/build.gradle.kts"))findings.add("Missing module build script: "+module);String manifest=s.text(p);if(!manifest.contains("<manifest"))findings.add("Manifest marker not found: "+p);}
  if(modules.isEmpty())findings.add("No conventional Android module manifest found in selected files");
  return "Android project structure scan (not a build or XML parser)\nDetected module directories: "+(modules.isEmpty()?"none":String.join(", ",modules))+"\n"+(findings.isEmpty()?"Conventional files detected.":String.join("\n",findings))+"\nBuild requires a trusted Gradle/SDK environment; generated build scripts must be reviewed before execution.";
 }

}
