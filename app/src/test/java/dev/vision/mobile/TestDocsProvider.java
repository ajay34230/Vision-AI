package dev.vision.mobile;

import android.database.Cursor;
import android.database.MatrixCursor;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import android.provider.DocumentsProvider;

import java.io.*;

/** A minimal file-backed DocumentsProvider (like Android's external storage provider) for testing SafFiles. Document id = "root" or "root/rel/path". */
public class TestDocsProvider extends DocumentsProvider {
 static File base;
 static File file(String id)throws FileNotFoundException{if(!id.equals("root")&&!id.startsWith("root/"))throw new FileNotFoundException(id);String rel=id.equals("root")?"":id.substring(5);if(rel.contains(".."))throw new FileNotFoundException(id);return rel.isEmpty()?base:new File(base,rel);}
 static String id(File f){String rel=base.toPath().relativize(f.toPath()).toString().replace('\\','/');return rel.isEmpty()?"root":"root/"+rel;}
 @Override public boolean onCreate(){return true;}
 @Override public Cursor queryRoots(String[] p){MatrixCursor c=new MatrixCursor(new String[]{Root.COLUMN_ROOT_ID,Root.COLUMN_DOCUMENT_ID,Root.COLUMN_TITLE,Root.COLUMN_FLAGS});c.addRow(new Object[]{"r","root","Test",Root.FLAG_SUPPORTS_CREATE|Root.FLAG_SUPPORTS_IS_CHILD});return c;}
 private static final String[] COLS={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE,Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED,Document.COLUMN_FLAGS};
 private static void row(MatrixCursor c,File f){c.addRow(new Object[]{id(f),f.getName(),f.isDirectory()?Document.MIME_TYPE_DIR:"application/octet-stream",f.length(),f.lastModified(),Document.FLAG_SUPPORTS_DELETE|Document.FLAG_SUPPORTS_RENAME|Document.FLAG_SUPPORTS_MOVE|Document.FLAG_SUPPORTS_WRITE|(f.isDirectory()?Document.FLAG_DIR_SUPPORTS_CREATE:0)});}
 @Override public Cursor queryDocument(String id,String[] p)throws FileNotFoundException{MatrixCursor c=new MatrixCursor(COLS);File f=file(id);if(!f.exists())throw new FileNotFoundException(id);row(c,f);return c;}
 @Override public Cursor queryChildDocuments(String parent,String[] p,String sort)throws FileNotFoundException{MatrixCursor c=new MatrixCursor(COLS);File[] kids=file(parent).listFiles();if(kids!=null)for(File k:kids)row(c,k);return c;}
 @Override public ParcelFileDescriptor openDocument(String id,String mode,CancellationSignal s)throws FileNotFoundException{File f=file(id);if(mode.contains("t")&&f.exists())try(FileOutputStream o=new FileOutputStream(f)){}catch(IOException e){throw new FileNotFoundException(e.getMessage());}return ParcelFileDescriptor.open(f,ParcelFileDescriptor.parseMode(mode.replace("t","")));}
 @Override public String createDocument(String parent,String mime,String name)throws FileNotFoundException{File dir=file(parent);File f=new File(dir,name);int n=1;while(f.exists())f=new File(dir,name+" ("+(n++)+")");try{if(Document.MIME_TYPE_DIR.equals(mime)){if(!f.mkdir())throw new IOException("mkdir");}else if(!f.createNewFile())throw new IOException("create");}catch(IOException e){throw new FileNotFoundException(e.getMessage());}return id(f);}
 @Override public void deleteDocument(String id)throws FileNotFoundException{File f=file(id);if(f.equals(base))throw new SecurityException("root");del(f);}
 private static void del(File f){File[] k=f.listFiles();if(k!=null)for(File x:k)del(x);f.delete();}
 @Override public String renameDocument(String id,String name)throws FileNotFoundException{File f=file(id);File t=new File(f.getParentFile(),name);if(t.exists()||!f.renameTo(t))throw new IllegalStateException("rename failed");return id(t);}
 @Override public String moveDocument(String id,String from,String to)throws FileNotFoundException{File f=file(id);File t=new File(file(to),f.getName());if(t.exists()||!f.renameTo(t))throw new IllegalStateException("move failed");return id(t);}
 @Override public boolean isChildDocument(String parent,String doc){return doc.equals(parent)||doc.startsWith(parent.equals("root")?"root/":parent+"/");}
}
