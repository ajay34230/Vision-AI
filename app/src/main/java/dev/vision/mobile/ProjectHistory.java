package dev.vision.mobile;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Local file checkpoints, not a Git implementation. Restore exactly one reviewed text file. */
public final class ProjectHistory {
 private final Path root;private final Workspace workspace;
 public ProjectHistory(Workspace w,File directory)throws IOException{workspace=w;Files.createDirectories(directory.toPath());root=directory.toPath().toRealPath();}
 private Path file(String name)throws IOException{if(name==null||!name.matches("[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}"))throw new IOException("Invalid checkpoint name");Path p=root.resolve(name+".zip");if(Files.isSymbolicLink(p))throw new IOException("Invalid checkpoint file");return p;}
 public List<String> list()throws IOException{List<String> result=new ArrayList<>();try(DirectoryStream<Path> stream=Files.newDirectoryStream(root,"*.zip")){for(Path p:stream)if(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)){String n=p.getFileName().toString();result.add(n.substring(0,n.length()-4));}}Collections.sort(result);return result;}
 public synchronized void save(String name,String scope)throws IOException{Path target=file(name);if(Files.exists(target,LinkOption.NOFOLLOW_LINKS))throw new IOException("Checkpoint already exists");if(list().size()>=30)throw new IOException("Checkpoint limit reached (30); delete an unneeded checkpoint");ProjectTools.Snapshot snapshot=ProjectTools.capture(workspace,scope,false);Path temp=Files.createTempFile(root,"checkpoint-",".tmp");try{ProjectTools.export(snapshot,Files.newOutputStream(temp));Files.move(temp,target);}finally{Files.deleteIfExists(temp);}}
 public synchronized void delete(String name)throws IOException{Path p=file(name);if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS))throw new IOException("Checkpoint not found");Files.delete(p);}
 public List<String> paths(String name)throws IOException{List<String> result=new ArrayList<>();try(ZipFile z=new ZipFile(file(name).toFile())){Enumeration<? extends ZipEntry> it=z.entries();while(it.hasMoreElements()){ZipEntry e=it.nextElement();if(result.size()>=ProjectTools.MAX_FILES||e.isDirectory()||!ProjectTools.permitted(e.getName())||result.contains(e.getName()))throw new IOException("Invalid checkpoint entry");result.add(e.getName());}}return result;}
 public String text(String name,String path)throws IOException{if(!ProjectTools.permitted(path))throw new IOException("Excluded file");try(ZipFile z=new ZipFile(file(name).toFile())){ZipEntry e=z.getEntry(path);if(e==null||e.isDirectory()||e.getSize()<0||e.getSize()>ProjectTools.MAX_FILE)throw new IOException("File absent or too large");ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=z.getInputStream(e)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>ProjectTools.MAX_FILE)throw new IOException("File too large");out.write(b,0,n);}}return decode(out.toByteArray());}}
 private static String decode(byte[] b)throws IOException{String t=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)).toString();if(t.indexOf('\0')>=0)throw new IOException("Binary restore not supported");return t;}
 public static final class Restore {public final String name,path,before,after;private Restore(String n,String p,String b,String a){name=n;path=p;before=b;after=a;} }
 private String current(String path)throws IOException{Path p=workspace.resolve(path);if(!Files.exists(p,LinkOption.NOFOLLOW_LINKS))return null;if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>ProjectTools.MAX_FILE)throw new IOException("Not a supported text file");return decode(Files.readAllBytes(p));}
 public Restore prepare(String name,String path)throws IOException{return new Restore(name,path,current(path),text(name,path));}
 public synchronized String apply(Restore r)throws IOException{if(!Objects.equals(current(r.path),r.before)||!Objects.equals(text(r.name,r.path),r.after))throw new IOException("File or checkpoint changed; review again");String backup=null;if(r.before!=null){backup="before-"+UUID.randomUUID();save(backup,r.path);}workspace.write(r.path,r.after);return backup;}
}
