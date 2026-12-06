package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * External workspaces: folders on the phone the person granted with the system folder picker (their tree URIs, whose
 * read/write permission Android keeps across restarts once taken as persistable). Also remembers which workspace is
 * active: a Vision project ("project") or one of these folders. Android-free; stored in the app's private files.
 */
final class Folders {
 static final int MAX=30;
 static final class Folder{final String id,name,uri;Folder(String id,String name,String uri){this.id=id;this.name=name;this.uri=uri;}}
 private final File file;private final List<Folder> folders=new ArrayList<>();private String active="";

 Folders(File dir)throws IOException{Files.createDirectories(dir.toPath());file=new File(dir,"folders.properties");if(file.isFile())load();}
 private void load()throws IOException{Properties p=new Properties();try(Reader r=new InputStreamReader(new FileInputStream(file),StandardCharsets.UTF_8)){p.load(r);}
  int n=Integer.parseInt(p.getProperty("count","0"));for(int i=0;i<n&&i<MAX;i++){String id=p.getProperty(i+".id"),name=p.getProperty(i+".name"),uri=p.getProperty(i+".uri");if(id!=null&&id.matches("f[0-9a-f]{12}")&&name!=null&&uri!=null&&uri.startsWith("content://"))folders.add(new Folder(id,name,uri));}
  String a=p.getProperty("active","");active=find(a)!=null?a:"";}
 private void save()throws IOException{Properties p=new Properties();p.setProperty("count",String.valueOf(folders.size()));for(int i=0;i<folders.size();i++){Folder f=folders.get(i);p.setProperty(i+".id",f.id);p.setProperty(i+".name",f.name);p.setProperty(i+".uri",f.uri);}p.setProperty("active",active);
  File tmp=new File(file.getPath()+".tmp");try(Writer w=new OutputStreamWriter(new FileOutputStream(tmp),StandardCharsets.UTF_8)){p.store(w,"Vision external workspaces");}Files.move(tmp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING);}

 synchronized List<Folder> all(){return new ArrayList<>(folders);}
 synchronized Folder find(String id){for(Folder f:folders)if(f.id.equals(id))return f;return null;}
 synchronized Folder byUri(String uri){for(Folder f:folders)if(f.uri.equals(uri))return f;return null;}
 /** Adds (or finds) a folder; the same folder picked twice is one entry. */
 synchronized Folder add(String name,String uri)throws IOException{if(uri==null||!uri.startsWith("content://"))throw new IOException("Not a folder from the system picker");Folder old=byUri(uri);if(old!=null)return old;if(folders.size()>=MAX)throw new IOException("At most "+MAX+" folders; remove one first");
  String n=name==null||name.trim().isEmpty()?"Folder":name.trim().replaceAll("[\\p{Cntrl}]"," ");if(n.length()>60)n=n.substring(0,60);String id;do id="f"+String.format(Locale.ROOT,"%012x",new Random().nextLong()&0xffffffffffffL);while(find(id)!=null);
  Folder f=new Folder(id,n,uri);folders.add(f);save();return f;}
 synchronized void remove(String id)throws IOException{folders.removeIf(f->f.id.equals(id));if(active.equals(id))active="";save();}
 /** "" = the current Vision project; otherwise a folder id. */
 synchronized String active(){return active;}
 synchronized void activate(String id)throws IOException{if(!id.isEmpty()&&find(id)==null)throw new IOException("Folder not found");active=id;save();}
 /** A readable name from a tree URI such as content://…/tree/primary%3ABusFleet → "BusFleet". */
 static String nameFrom(String treeUri){try{String s=java.net.URLDecoder.decode(treeUri.substring(treeUri.lastIndexOf('/')+1),"UTF-8");int c=s.lastIndexOf(':');s=c>=0?s.substring(c+1):s;int sl=s.lastIndexOf('/');s=sl>=0?s.substring(sl+1):s;return s.isEmpty()?"Internal storage":s;}catch(Exception e){return "Folder";}}
}
