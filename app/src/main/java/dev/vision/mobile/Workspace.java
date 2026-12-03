package dev.vision.mobile;
import java.io.*;import java.nio.charset.StandardCharsets;import java.nio.file.*;import java.nio.file.attribute.BasicFileAttributes;import java.util.*;
public final class Workspace {
 private final Path root;
 public Workspace(File dir)throws IOException{Files.createDirectories(dir.toPath());root=dir.toPath().toRealPath();}
 public Path resolve(String name)throws IOException{if(name==null||name.trim().isEmpty()||name.contains("\\")||name.startsWith("/"))throw new IOException("Invalid relative path");Path p=root.resolve(name).normalize();if(!p.startsWith(root)||p.equals(root))throw new IOException("Outside workspace");for(Path q=p;!q.equals(root);q=q.getParent())if(Files.isSymbolicLink(q))throw new IOException("Symbolic link rejected");return p;}
 public boolean exists(String name)throws IOException{return Files.isRegularFile(resolve(name),LinkOption.NOFOLLOW_LINKS);}
 public void write(String name,String value)throws IOException{byte[] data=value.getBytes(StandardCharsets.UTF_8);if(data.length>1000000)throw new IOException("File too large");Path p=resolve(name);Files.createDirectories(p.getParent());Path temp=Files.createTempFile(p.getParent(),"vision-",".tmp");try{Files.write(temp,data);Files.move(temp,p,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}}
 public String read(String name)throws IOException{Path p=resolve(name);if(Files.size(p)>1000000)throw new IOException("File too large");return new String(Files.readAllBytes(p),StandardCharsets.UTF_8);}
 public List<String> list()throws IOException{List<String> result=new ArrayList<>();Files.walkFileTree(root,new SimpleFileVisitor<Path>(){public FileVisitResult visitFile(Path file,BasicFileAttributes attrs){if(attrs.isRegularFile())result.add(root.relativize(file).toString());return result.size()>=1000?FileVisitResult.TERMINATE:FileVisitResult.CONTINUE;}public FileVisitResult visitFileFailed(Path file,IOException exc){return FileVisitResult.CONTINUE;}public FileVisitResult preVisitDirectory(Path dir,BasicFileAttributes attrs){return result.size()>=1000?FileVisitResult.TERMINATE:FileVisitResult.CONTINUE;}public FileVisitResult postVisitDirectory(Path dir,IOException exc){return FileVisitResult.CONTINUE;}});Collections.sort(result);return result;}
 /** 09.04: delete a file or a folder (recursively). Links are removed, never followed. */
 public void delete(String name)throws IOException{Path p=resolve(name);if(!Files.exists(p,LinkOption.NOFOLLOW_LINKS))throw new IOException("Not found: "+name);Projects.deleteTree(p);}
 /** 09.04: rename or move a file/folder inside the workspace; never replaces an existing target. */
 public void rename(String from,String to)throws IOException{Path a=resolve(from),b=resolve(to);if(!Files.exists(a,LinkOption.NOFOLLOW_LINKS))throw new IOException("Not found: "+from);if(Files.exists(b,LinkOption.NOFOLLOW_LINKS))throw new IOException("Already exists: "+to);if(b.startsWith(a))throw new IOException("Cannot move a folder into itself");Files.createDirectories(b.getParent());try{Files.move(a,b,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(a,b);}}
 public boolean isFolder(String name)throws IOException{return Files.isDirectory(resolve(name),LinkOption.NOFOLLOW_LINKS);}
 /** 09.03: case-insensitive content search over text files (≤1 MB, valid UTF-8); "path:line: text", at most {@code max} hits. */
 public List<String> search(String query,int max)throws IOException{List<String> hits=new ArrayList<>();if(query==null||query.trim().isEmpty())return hits;String q=query.toLowerCase(Locale.ROOT);
  for(String f:list()){if(hits.size()>=max)break;Path p=resolve(f);if(Files.size(p)>1000000)continue;String text;try{text=StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(Files.readAllBytes(p))).toString();}catch(java.nio.charset.CharacterCodingException ex){continue;}
   String[] lines=text.split("\n",-1);for(int i=0;i<lines.length&&hits.size()<max;i++)if(lines[i].toLowerCase(Locale.ROOT).contains(q)){String l=lines[i].trim();hits.add(f+":"+(i+1)+": "+(l.length()>120?l.substring(0,120)+"…":l));}}
  return hits;}
}
