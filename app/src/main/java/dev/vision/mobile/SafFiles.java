package dev.vision.mobile;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.*;
import java.util.*;

/**
 * A folder the person picked with ACTION_OPEN_DOCUMENT_TREE (for example Internal storage › BusFleet). Every document
 * is reached from the granted tree URI by looking names up level by level, so nothing outside that folder can be
 * named: paths are cleaned by {@link ProjectFiles#clean} ("..", absolute paths refused) and the system document
 * provider itself refuses document ids outside the tree. No storage permission is used.
 */
final class SafFiles implements ProjectFiles {
 private static final String[] COLUMNS={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE,Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED,Document.COLUMN_FLAGS};
 private final ContentResolver cr;private final Uri tree;private final String rootId,title;
 private final Map<String,String> ids=new HashMap<>();

 SafFiles(ContentResolver cr,Uri tree,String title){this.cr=cr;this.tree=tree;this.rootId=DocumentsContract.getTreeDocumentId(tree);this.title=title;}
 public String title(){return title;}
 Uri tree(){return tree;}

 private static final class Row{final String id,name;final boolean folder;final long size,modified;final int flags;Row(String id,String name,boolean folder,long size,long modified,int flags){this.id=id;this.name=name;this.folder=folder;this.size=size;this.modified=modified;this.flags=flags;}}
 private Uri doc(String id){return DocumentsContract.buildDocumentUriUsingTree(tree,id);}
 private List<Row> children(String parentId)throws IOException{List<Row> out=new ArrayList<>();
  try(Cursor c=cr.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree,parentId),COLUMNS,(android.os.Bundle)null,null)){if(c==null)throw new IOException("This folder cannot be read. Choose it again in Workspaces.");
   while(c.moveToNext()){String name=c.getString(1);if(name==null||name.contains("/"))continue;out.add(new Row(c.getString(0),name,Document.MIME_TYPE_DIR.equals(c.getString(2)),c.isNull(3)?0:c.getLong(3),c.isNull(4)?0:c.getLong(4),c.isNull(5)?0:c.getInt(5)));}}
  catch(SecurityException ex){throw new IOException("Vision no longer has access to "+title+". Choose the folder again in Workspaces.");}
  return out;}
 private Row find(String parentId,String name)throws IOException{for(Row r:children(parentId))if(r.name.equals(name))return r;return null;}
 /** Document id of a path, or null if a part is missing. */
 private String id(String path)throws IOException{String p=ProjectFiles.clean(path,true);if(p.isEmpty())return rootId;String known=ids.get(p);if(known!=null)return known;
  String cur=rootId,sofar="";for(String part:p.split("/")){sofar=ProjectFiles.child(sofar,part);String k=ids.get(sofar);if(k!=null){cur=k;continue;}Row r=find(cur,part);if(r==null)return null;if(!r.folder&&!sofar.equals(p))return null;ids.put(sofar,r.id);cur=r.id;}return cur;}
 private void forgetIds(String path){ids.keySet().removeIf(k->k.equals(path)||k.startsWith(path+"/"));}

 public List<Entry> list(String dir)throws IOException{String d=ProjectFiles.clean(dir,true);String id=id(d);if(id==null)throw new IOException("Not found: "+dir);List<Entry> out=new ArrayList<>();
  for(Row r:children(id)){String p=ProjectFiles.child(d,r.name);ids.put(p,r.id);out.add(new Entry(p,r.folder,r.size,r.modified));}ProjectFiles.sort(out);return out;}
 public Entry stat(String path)throws IOException{String p=ProjectFiles.clean(path,true);if(p.isEmpty())return new Entry("",true,0,0);Row r=find(id(ProjectFiles.parent(p)) ,p.substring(p.lastIndexOf('/')+1));
  if(r==null){forgetIds(p);return null;}ids.put(p,r.id);return new Entry(p,r.folder,r.size,r.modified);}
 private Row row(String path)throws IOException{String p=ProjectFiles.clean(path,false);String parent=id(ProjectFiles.parent(p));if(parent==null)return null;return find(parent,p.substring(p.lastIndexOf('/')+1));}
 public byte[] readBytes(String path,int max)throws IOException{Row r=row(path);if(r==null||r.folder)throw new IOException("Not found: "+path);if(r.size>max)throw new IOException("File too large: "+path);
  try(InputStream in=cr.openInputStream(doc(r.id))){if(in==null)throw new IOException("Cannot open "+path);ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>max)throw new IOException("File too large: "+path);}return out.toByteArray();}
  catch(SecurityException ex){throw new IOException("No access to "+path+". Choose the folder again in Workspaces.");}}
 public void writeBytes(String path,byte[] data)throws IOException{String p=ProjectFiles.clean(path,false);Row r=row(p);if(r!=null&&r.folder)throw new IOException("A folder has that name: "+path);String id;
  if(r!=null)id=r.id;else{String parentPath=ProjectFiles.parent(p);mkdirs0(parentPath);String parent=id(parentPath);String name=p.substring(p.lastIndexOf('/')+1);Uri made;
   try{made=DocumentsContract.createDocument(cr,doc(parent),mime(name),name);}catch(SecurityException|IllegalArgumentException ex){throw new IOException("Cannot create "+path+": "+ex.getMessage());}
   if(made==null)throw new IOException("Cannot create "+path);id=DocumentsContract.getDocumentId(made);Row check=find(parent,name);
   if(check==null||!check.id.equals(id)){try{DocumentsContract.deleteDocument(cr,made);}catch(Exception ignored){}throw new IOException("The folder renamed the new file; "+path+" was not created");}ids.put(p,id);}
  try(OutputStream out=cr.openOutputStream(doc(id),"wt")){if(out==null)throw new IOException("Cannot write "+path);out.write(data);}
  catch(SecurityException ex){throw new IOException("No write access to "+path+". Choose the folder again in Workspaces.");}}
 public void mkdirs(String path)throws IOException{mkdirs0(ProjectFiles.clean(path,false));}
 private void mkdirs0(String p)throws IOException{if(p.isEmpty())return;String cur=rootId,sofar="";
  for(String part:p.split("/")){sofar=ProjectFiles.child(sofar,part);Row r=find(cur,part);if(r!=null){if(!r.folder)throw new IOException("A file has that name: "+sofar);cur=r.id;ids.put(sofar,cur);continue;}
   Uri made;try{made=DocumentsContract.createDocument(cr,doc(cur),Document.MIME_TYPE_DIR,part);}catch(SecurityException|IllegalArgumentException ex){throw new IOException("Cannot create folder "+sofar+": "+ex.getMessage());}
   if(made==null)throw new IOException("Cannot create folder "+sofar);cur=DocumentsContract.getDocumentId(made);ids.put(sofar,cur);}}
 public void rename(String from,String to)throws IOException{String a=ProjectFiles.clean(from,false),b=ProjectFiles.clean(to,false);if(b.equals(a)||b.startsWith(a+"/"))throw new IOException("Cannot move a folder into itself");Row r=row(a);if(r==null)throw new IOException("Not found: "+from);if(stat(b)!=null)throw new IOException("Already exists: "+to);
  String newName=b.substring(b.lastIndexOf('/')+1);Uri cur=doc(r.id);
  try{if(!ProjectFiles.parent(a).equals(ProjectFiles.parent(b))){mkdirs0(ProjectFiles.parent(b));Uri moved=DocumentsContract.moveDocument(cr,cur,doc(id(ProjectFiles.parent(a))),doc(id(ProjectFiles.parent(b))));if(moved==null)throw new IOException("This folder does not support moving; rename within the same folder instead");cur=moved;}
   if(!r.name.equals(newName)){Uri renamed=DocumentsContract.renameDocument(cr,cur,newName);if(renamed!=null)cur=renamed;}}
  catch(SecurityException|IllegalArgumentException|UnsupportedOperationException ex){throw new IOException("Cannot rename "+from+": "+ex.getMessage());}
  forgetIds(a);forgetIds(b);if(stat(b)==null)throw new IOException("Rename did not complete: "+to);}
 public void delete(String path)throws IOException{String p=ProjectFiles.clean(path,false);Row r=row(p);if(r==null)throw new IOException("Not found: "+path);
  try{if(!DocumentsContract.deleteDocument(cr,doc(r.id)))throw new IOException("Cannot delete "+path);}catch(SecurityException|IllegalArgumentException|UnsupportedOperationException ex){throw new IOException("Cannot delete "+path+": "+ex.getMessage());}forgetIds(p);}
 /** Always octet-stream: providers keep the exact name for it, while a "known" type can make them add or change the extension. */
 static String mime(String name){return "application/octet-stream";}
}
