package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

/**
 * 09.02: several private projects. The existing {@code files/workspace} + {@code files/history} stay in place as the
 * first project ("My project"), so nothing is moved; new projects live in {@code files/projects/<id>/{workspace,history}}.
 * Names are unique (case-insensitive). Duplicating copies regular files only (no symlinks), bounded in count and size;
 * the last project cannot be deleted. Android-free.
 */
final class Projects {
 static final String LEGACY="p0default";
 static final int MAX_PROJECTS=50,MAX_NAME=60,MAX_COPY_FILES=5000;static final long MAX_COPY_BYTES=200L*1024*1024;
 private static final int MAGIC=0x56505258; // "VPRX"

 static final class Info {
  final String id;String name;final long created;long updated;
  Info(String id,String name,long created,long updated){this.id=id;this.name=name;this.created=created;this.updated=updated;}
 }

 private final File base,index;private final Map<String,Info> infos=new LinkedHashMap<>();private String current=LEGACY;

 Projects(File filesDir)throws IOException{
  base=filesDir;index=new File(filesDir,"projects/index.bin");
  Files.createDirectories(index.getParentFile().toPath());
  if(index.exists())load();
  if(!infos.containsKey(LEGACY)&&infos.isEmpty()){long now=System.currentTimeMillis();infos.put(LEGACY,new Info(LEGACY,"My project",now,now));save();}
  if(!infos.containsKey(current))current=infos.keySet().iterator().next();
 }
 static boolean validId(String id){return LEGACY.equals(id)||id!=null&&id.matches("p[0-9a-f]{8,24}");}
 File workspaceDir(String id){check(id);return LEGACY.equals(id)?new File(base,"workspace"):new File(base,"projects/"+id+"/workspace");}
 File historyDir(String id){check(id);return LEGACY.equals(id)?new File(base,"history"):new File(base,"projects/"+id+"/history");}
 private static void check(String id){if(!validId(id))throw new IllegalArgumentException("Invalid project id");}

 synchronized String current(){return current;}
 synchronized Info info(String id){return infos.get(id);}
 synchronized int count(){return infos.size();}
 /** Most recently used first; {@code query} filters by name. */
 synchronized List<Info> list(String query){String q=query==null?"":query.trim().toLowerCase(Locale.ROOT);List<Info> out=new ArrayList<>();for(Info i:infos.values())if(q.isEmpty()||i.name.toLowerCase(Locale.ROOT).contains(q))out.add(i);out.sort((a,b)->Long.compare(b.updated,a.updated));return out;}

 synchronized String cleanName(String name,String exceptId)throws IOException{
  String n=name==null?"":name.replaceAll("\\p{Cntrl}"," ").replaceAll("\\s+"," ").trim();
  if(n.isEmpty()||n.length()>MAX_NAME)throw new IOException("Project name must be 1–"+MAX_NAME+" characters");
  for(Info i:infos.values())if(!i.id.equals(exceptId)&&i.name.equalsIgnoreCase(n))throw new IOException("A project named \""+i.name+"\" already exists");
  return n;
 }
 private String newId(){String id;Random r=new Random();do{id="p"+Long.toHexString(System.currentTimeMillis())+String.format(Locale.ROOT,"%06x",r.nextInt(0x1000000));}while(infos.containsKey(id));return id;}

 synchronized Info create(String name)throws IOException{
  if(infos.size()>=MAX_PROJECTS)throw new IOException("Project limit reached ("+MAX_PROJECTS+")");
  String n=cleanName(name,null);String id=newId();Files.createDirectories(workspaceDir(id).toPath());Files.createDirectories(historyDir(id).toPath());
  long now=System.currentTimeMillis();Info i=new Info(id,n,now,now);infos.put(id,i);current=id;save();return i;
 }
 synchronized void select(String id)throws IOException{Info i=infos.get(id);if(i==null)throw new IOException("Project not found");i.updated=System.currentTimeMillis();current=id;save();}
 synchronized void rename(String id,String name)throws IOException{Info i=infos.get(id);if(i==null)throw new IOException("Project not found");i.name=cleanName(name,id);save();}

 /** Copies the project's files (not its history) into a new project; refuses symlinks and oversized trees. */
 synchronized Info duplicate(String id,String name)throws IOException{
  if(!infos.containsKey(id))throw new IOException("Project not found");if(infos.size()>=MAX_PROJECTS)throw new IOException("Project limit reached ("+MAX_PROJECTS+")");
  String n=cleanName(name,null);Path src=workspaceDir(id).toPath();String nid=newId();Path dst=workspaceDir(nid).toPath();
  long[] totals=new long[2];
  try{
   Files.createDirectories(dst);Files.createDirectories(historyDir(nid).toPath());
   if(Files.isDirectory(src))Files.walkFileTree(src,new SimpleFileVisitor<Path>(){
    @Override public FileVisitResult preVisitDirectory(Path d,BasicFileAttributes a)throws IOException{if(a.isSymbolicLink())return FileVisitResult.SKIP_SUBTREE;Files.createDirectories(dst.resolve(src.relativize(d).toString()));return FileVisitResult.CONTINUE;}
    @Override public FileVisitResult visitFile(Path f,BasicFileAttributes a)throws IOException{if(!a.isRegularFile())return FileVisitResult.CONTINUE;if(++totals[0]>MAX_COPY_FILES)throw new IOException("Too many files to duplicate (over "+MAX_COPY_FILES+")");totals[1]+=a.size();if(totals[1]>MAX_COPY_BYTES)throw new IOException("Project too large to duplicate (over 200 MB)");Files.copy(f,dst.resolve(src.relativize(f).toString()),LinkOption.NOFOLLOW_LINKS);return FileVisitResult.CONTINUE;}
   });
  }catch(IOException|RuntimeException ex){deleteTree(new File(base,"projects/"+nid).toPath());throw ex;}
  long now=System.currentTimeMillis();Info i=new Info(nid,n,now,now);infos.put(nid,i);save();return i;
 }

 /** Deletes a project and its history. The last remaining project is kept. */
 synchronized void delete(String id)throws IOException{
  if(!infos.containsKey(id))throw new IOException("Project not found");if(infos.size()<=1)throw new IOException("Keep at least one project");
  deleteTree(workspaceDir(id).toPath());deleteTree(historyDir(id).toPath());if(!LEGACY.equals(id))deleteTree(new File(base,"projects/"+id).toPath());
  infos.remove(id);if(id.equals(current))current=list("").get(0).id;save();
 }
 static void deleteTree(Path p)throws IOException{
  if(!Files.exists(p,LinkOption.NOFOLLOW_LINKS))return;
  if(Files.isSymbolicLink(p)){Files.delete(p);return;}
  Files.walkFileTree(p,new SimpleFileVisitor<Path>(){
   @Override public FileVisitResult preVisitDirectory(Path d,BasicFileAttributes a)throws IOException{if(a.isSymbolicLink()){Files.delete(d);return FileVisitResult.SKIP_SUBTREE;}return FileVisitResult.CONTINUE;}
   @Override public FileVisitResult visitFile(Path f,BasicFileAttributes a)throws IOException{Files.delete(f);return FileVisitResult.CONTINUE;}
   @Override public FileVisitResult postVisitDirectory(Path d,IOException e)throws IOException{if(e!=null)throw e;Files.delete(d);return FileVisitResult.CONTINUE;}
  });
 }

 private void load()throws IOException{
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(index)))){
   if(in.readInt()!=MAGIC)throw new IOException("Unknown project index");int n=in.readInt();if(n<1||n>MAX_PROJECTS)throw new IOException("Invalid project count");current=in.readUTF();
   for(int k=0;k<n;k++){String id=in.readUTF(),name=in.readUTF();long c=in.readLong(),u=in.readLong();if(!validId(id)||name.isEmpty()||name.length()>MAX_NAME)throw new IOException("Invalid project entry");infos.put(id,new Info(id,name,c,u));}
  }
 }
 private void save()throws IOException{
  File dir=index.getParentFile();File tmp=File.createTempFile("index-",".tmp",dir);
  try{try(FileOutputStream fos=new FileOutputStream(tmp);DataOutputStream out=new DataOutputStream(new BufferedOutputStream(fos))){
    out.writeInt(MAGIC);out.writeInt(infos.size());out.writeUTF(current);
    for(Info i:infos.values()){out.writeUTF(i.id);out.writeUTF(i.name);out.writeLong(i.created);out.writeLong(i.updated);}
    out.flush();fos.getFD().sync();}
   Files.move(tmp.toPath(),index.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
  }finally{Files.deleteIfExists(tmp.toPath());}
 }
}
