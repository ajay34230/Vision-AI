package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Properties;

/**
 * A reply that was still being written when Vision stopped (Android closed the app, the phone restarted, the model failed).
 * The text received so far is saved to a small file while the reply streams, so the next start can put it back in the chat
 * with a "continue" hint instead of losing it. Cleared when the reply completes or the person presses Stop. Android-free.
 */
final class Unfinished {
 private Unfinished(){}
 static final int MAX=200_000;
 static final class Saved{final String conversation,user,partial;final long time;Saved(String c,String u,String p,long t){conversation=c;user=u;partial=p;time=t;}}

 static void save(File f,String conversation,String user,String partial){
  try{Properties p=new Properties();p.setProperty("conversation",conversation==null?"":conversation);p.setProperty("user",cap(user));p.setProperty("partial",cap(partial));p.setProperty("time",""+System.currentTimeMillis());
   File tmp=new File(f.getPath()+".tmp");try(OutputStream o=new FileOutputStream(tmp)){p.store(new OutputStreamWriter(o,StandardCharsets.UTF_8),null);}
   try{Files.move(tmp.toPath(),f.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp.toPath(),f.toPath(),StandardCopyOption.REPLACE_EXISTING);}
  }catch(IOException ignored){/* saving progress must never break the reply itself */}}
 private static String cap(String s){return s==null?"":s.length()>MAX?s.substring(0,MAX):s;}

 /** The saved reply, or null when none (or the file is damaged or has no text worth restoring). */
 static Saved load(File f){if(!f.isFile()||f.length()>3L*MAX*2)return null;Properties p=new Properties();
  try(InputStream in=new FileInputStream(f)){p.load(new InputStreamReader(in,StandardCharsets.UTF_8));}catch(IOException|RuntimeException e){return null;}
  String user=p.getProperty("user","");if(user.trim().isEmpty())return null;long t;try{t=Long.parseLong(p.getProperty("time","0"));}catch(NumberFormatException e){t=0;}
  return new Saved(p.getProperty("conversation",""),user,p.getProperty("partial",""),t);}
 static void clear(File f){try{Files.deleteIfExists(f.toPath());}catch(IOException ignored){}}

 /** The text put into the chat on restore: what was written, then a plain statement of what happened and how to go on. */
 static String restored(Saved s){String body=s.partial.trim();
  return (body.isEmpty()?"":body+"\n\n")+"⏸ This reply was interrupted because Vision was closed before it finished"+(body.isEmpty()?" (nothing had been written yet)":"")+". Send \"continue\" and it carries on from here"+(body.isEmpty()?"; or ask again.":".");}
}
