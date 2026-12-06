package dev.vision.mobile;

import java.io.*;
import java.nio.charset.*;
import java.util.*;

/**
 * One file API for every kind of workspace: Vision's private projects ({@link Local}) and folders the person picked on
 * the phone through the Storage Access Framework ({@code SafFiles}). Paths are always relative to the workspace root
 * ("src/Main.kt"); "" is the root. {@link #clean} refuses anything that could leave the workspace (absolute paths,
 * "..", backslashes, control characters), so every implementation stays inside the folder it was given.
 */
interface ProjectFiles {
 int MAX_TEXT=1_000_000,MAX_WALK=5000;

 final class Entry {
  final String path,name;final boolean folder;final long size,modified;
  Entry(String path,boolean folder,long size,long modified){this.path=path;this.name=path.substring(path.lastIndexOf('/')+1);this.folder=folder;this.size=size;this.modified=modified;}
  @Override public String toString(){return path+(folder?"/":"");}
 }

 /** Shown in the workspace switcher. */
 String title();
 /** Children of a folder ("" = root), folders first, then by name. */
 List<Entry> list(String dir)throws IOException;
 /** Null when missing. */
 Entry stat(String path)throws IOException;
 byte[] readBytes(String path,int max)throws IOException;
 void writeBytes(String path,byte[] data)throws IOException;
 void mkdirs(String path)throws IOException;
 /** Rename or move; never replaces an existing target. */
 void rename(String from,String to)throws IOException;
 /** Deletes a file or a folder with its contents. */
 void delete(String path)throws IOException;

 default boolean exists(String path)throws IOException{return stat(path)!=null;}
 default boolean isFolder(String path)throws IOException{Entry e=stat(path);return e!=null&&e.folder;}
 default String read(String path)throws IOException{return decode(readBytes(path,MAX_TEXT),path);}
 default void write(String path,String text)throws IOException{byte[] b=text.getBytes(StandardCharsets.UTF_8);if(b.length>MAX_TEXT)throw new IOException("File too large: "+path);writeBytes(path,b);}

 /** Every file below {@code dir} (breadth-first, at most {@code max}); hidden and build folders are skipped. */
 default List<Entry> walk(String dir,int max)throws IOException{List<Entry> out=new ArrayList<>();Deque<String> todo=new ArrayDeque<>();todo.add(clean(dir,true));
  while(!todo.isEmpty()&&out.size()<max){for(Entry e:list(todo.poll())){if(e.folder){if(!skipped(e.name))todo.add(e.path);}else{out.add(e);if(out.size()>=max)break;}}}return out;}
 /** Case-insensitive search in text files: "path:line: text". */
 default List<String> search(String query,int max)throws IOException{List<String> hits=new ArrayList<>();if(query==null||query.trim().isEmpty())return hits;String q=query.toLowerCase(Locale.ROOT);
  for(Entry f:walk("",MAX_WALK)){if(hits.size()>=max)break;if(f.size>MAX_TEXT||!textName(f.name))continue;String text;try{text=read(f.path);}catch(IOException ex){continue;}
   String[] lines=text.split("\n",-1);for(int i=0;i<lines.length&&hits.size()<max;i++)if(lines[i].toLowerCase(Locale.ROOT).contains(q)){String l=lines[i].trim();hits.add(f.path+":"+(i+1)+": "+(l.length()>120?l.substring(0,120)+"…":l));}}
  return hits;}

 /** Normalised relative path, or an exception if it could leave the workspace. */
 static String clean(String path,boolean rootAllowed)throws IOException{
  if(path==null)throw new IOException("Path required");String p=path.trim();while(p.startsWith("./"))p=p.substring(2);while(p.endsWith("/")&&p.length()>0)p=p.substring(0,p.length()-1);
  if(p.isEmpty()||p.equals(".")){if(rootAllowed)return "";throw new IOException("A file or folder name is required");}
  if(p.startsWith("/")||p.contains("\\")||p.length()>400||p.matches("(?s).*[\\p{Cntrl}].*")||p.contains(":"))throw new IOException("Invalid path (use a path inside the workspace, like src/Main.kt): "+path);
  for(String s:p.split("/",-1))if(s.isEmpty()||s.equals(".")||s.equals("..")||s.length()>255)throw new IOException("Invalid path (no '..' or empty parts): "+path);
  return p;}
 static String parent(String path){int i=path.lastIndexOf('/');return i<0?"":path.substring(0,i);}
 static String child(String dir,String name){return dir.isEmpty()?name:dir+"/"+name;}
 static boolean skipped(String folder){String f=folder.toLowerCase(Locale.ROOT);return f.startsWith(".")||f.equals("build")||f.equals("node_modules")||f.equals("__pycache__")||f.equals("dist")||f.equals("target");}
 static boolean textName(String name){String n=name.toLowerCase(Locale.ROOT);int d=n.lastIndexOf('.');String ext=d<0?"":n.substring(d+1);
  return !Arrays.asList("png","jpg","jpeg","gif","webp","ico","pdf","zip","jar","apk","aab","so","class","dex","keystore","jks","mp3","mp4","wav","ttf","otf","woff","woff2","bin","gguf","db","sqlite").contains(ext);}
 /** UTF-8 text only (a binary file is refused instead of being shown as garbage). */
 static String decode(byte[] b,String path)throws IOException{try{return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(b)).toString();}catch(CharacterCodingException ex){throw new IOException(path+" is not a text file");}}

 /** Vision's own project folders (and any plain directory, used by host tests). */
 final class Local implements ProjectFiles {
  private final java.nio.file.Path root;private final String title;
  Local(File dir,String title)throws IOException{java.nio.file.Files.createDirectories(dir.toPath());root=dir.toPath().toRealPath();this.title=title;}
  private java.nio.file.Path at(String path,boolean rootAllowed)throws IOException{String c=clean(path,rootAllowed);java.nio.file.Path p=c.isEmpty()?root:root.resolve(c).normalize();if(!p.startsWith(root))throw new IOException("Outside workspace");
   for(java.nio.file.Path q=p;!q.equals(root);q=q.getParent())if(java.nio.file.Files.isSymbolicLink(q))throw new IOException("Symbolic link rejected");return p;}
  public String title(){return title;}
  public List<Entry> list(String dir)throws IOException{java.nio.file.Path d=at(dir,true);if(!java.nio.file.Files.isDirectory(d,java.nio.file.LinkOption.NOFOLLOW_LINKS))throw new IOException("Not a folder: "+dir);String base=clean(dir,true);List<Entry> out=new ArrayList<>();
   try(java.nio.file.DirectoryStream<java.nio.file.Path> s=java.nio.file.Files.newDirectoryStream(d)){for(java.nio.file.Path p:s){if(java.nio.file.Files.isSymbolicLink(p))continue;boolean f=java.nio.file.Files.isDirectory(p,java.nio.file.LinkOption.NOFOLLOW_LINKS);out.add(new Entry(child(base,p.getFileName().toString()),f,f?0:java.nio.file.Files.size(p),java.nio.file.Files.getLastModifiedTime(p,java.nio.file.LinkOption.NOFOLLOW_LINKS).toMillis()));}}
   sort(out);return out;}
  public Entry stat(String path)throws IOException{java.nio.file.Path p=at(path,true);if(!java.nio.file.Files.exists(p,java.nio.file.LinkOption.NOFOLLOW_LINKS))return null;boolean f=java.nio.file.Files.isDirectory(p,java.nio.file.LinkOption.NOFOLLOW_LINKS);String c=clean(path,true);return new Entry(c,f,f?0:java.nio.file.Files.size(p),java.nio.file.Files.getLastModifiedTime(p,java.nio.file.LinkOption.NOFOLLOW_LINKS).toMillis());}
  public byte[] readBytes(String path,int max)throws IOException{java.nio.file.Path p=at(path,false);if(!java.nio.file.Files.isRegularFile(p,java.nio.file.LinkOption.NOFOLLOW_LINKS))throw new IOException("Not found: "+path);if(java.nio.file.Files.size(p)>max)throw new IOException("File too large: "+path);return java.nio.file.Files.readAllBytes(p);}
  public void writeBytes(String path,byte[] data)throws IOException{java.nio.file.Path p=at(path,false);if(java.nio.file.Files.isDirectory(p))throw new IOException("A folder has that name: "+path);java.nio.file.Files.createDirectories(p.getParent());java.nio.file.Path tmp=java.nio.file.Files.createTempFile(p.getParent(),"vision-",".tmp");
   try{java.nio.file.Files.write(tmp,data);java.nio.file.Files.move(tmp,p,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}finally{java.nio.file.Files.deleteIfExists(tmp);}}
  public void mkdirs(String path)throws IOException{java.nio.file.Files.createDirectories(at(path,false));}
  public void rename(String from,String to)throws IOException{java.nio.file.Path a=at(from,false),b=at(to,false);if(!java.nio.file.Files.exists(a,java.nio.file.LinkOption.NOFOLLOW_LINKS))throw new IOException("Not found: "+from);if(java.nio.file.Files.exists(b,java.nio.file.LinkOption.NOFOLLOW_LINKS))throw new IOException("Already exists: "+to);if(b.startsWith(a))throw new IOException("Cannot move a folder into itself");
   java.nio.file.Files.createDirectories(b.getParent());java.nio.file.Files.move(a,b);}
  public void delete(String path)throws IOException{java.nio.file.Path p=at(path,false);if(!java.nio.file.Files.exists(p,java.nio.file.LinkOption.NOFOLLOW_LINKS))throw new IOException("Not found: "+path);Projects.deleteTree(p);}
 }
 static void sort(List<Entry> out){out.sort((a,b)->a.folder!=b.folder?(a.folder?-1:1):a.name.compareToIgnoreCase(b.name));}
}
