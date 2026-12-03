package dev.vision.mobile;
import java.io.*;import java.nio.charset.StandardCharsets;import java.nio.file.*;import java.util.*;
public final class Workspace {
 private final Path root;
 public Workspace(File dir)throws IOException{Files.createDirectories(dir.toPath());root=dir.toPath().toRealPath();}
 public Path resolve(String name)throws IOException{if(name==null||name.trim().isEmpty()||name.contains("\\")||name.startsWith("/"))throw new IOException("Invalid relative path");Path p=root.resolve(name).normalize();if(!p.startsWith(root)||p.equals(root))throw new IOException("Outside workspace");for(Path q=p;!q.equals(root);q=q.getParent())if(Files.isSymbolicLink(q))throw new IOException("Symbolic link rejected");return p;}
 public boolean exists(String name)throws IOException{return Files.isRegularFile(resolve(name),LinkOption.NOFOLLOW_LINKS);}
 public void write(String name,String value)throws IOException{byte[] data=value.getBytes(StandardCharsets.UTF_8);if(data.length>1000000)throw new IOException("File too large");Path p=resolve(name);Files.createDirectories(p.getParent());Path temp=Files.createTempFile(p.getParent(),"vision-",".tmp");try{Files.write(temp,data);Files.move(temp,p,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}}
 public String read(String name)throws IOException{Path p=resolve(name);if(Files.size(p)>1000000)throw new IOException("File too large");return new String(Files.readAllBytes(p),StandardCharsets.UTF_8);}
 public List<String> list()throws IOException{List<String> result=new ArrayList<>();try(java.util.stream.Stream<Path> s=Files.walk(root)){s.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).limit(1000).forEach(p->result.add(root.relativize(p).toString()));}Collections.sort(result);return result;}
}
