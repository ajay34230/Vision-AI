package dev.vision.mobile;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;

/**
 * 07.10: text/code attachments for a chat message. Only valid UTF-8 text without NUL bytes is accepted; each file and
 * the total are bounded (smaller for on-device models, whose context is small). The composed message embeds each file
 * in a fence longer than any backtick run inside it, so the file can never end the block early. Android-free.
 */
final class ChatAttachments {
 private ChatAttachments(){}
 static final int MAX_FILES=3,MAX_FILE_BYTES=200_000,TOTAL_ONLINE=60_000,TOTAL_LOCAL=8_000;

 static final class File {
  final String name,text;
  File(String name,String text){this.name=name;this.text=text;}
  String label(){return name+" ("+(text.length()>=1000?String.format(Locale.ROOT,"%.1fk",text.length()/1000.0):text.length())+" chars)";}
 }

 /** Strict UTF-8 text check; binary or oversized files are refused with a reason. */
 static File decode(String name,byte[] data)throws IOException{
  String n=cleanName(name);
  if(data==null)throw new IOException(n+": could not be read");
  if(data.length>MAX_FILE_BYTES)throw new IOException(n+" is larger than "+MAX_FILE_BYTES/1000+" KB; attach a smaller text file");
  for(byte b:data)if(b==0)throw new IOException(n+" looks like a binary file; only text and code can be attached");
  String text;
  try{text=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(data)).toString();}
  catch(CharacterCodingException ex){throw new IOException(n+" is not UTF-8 text; only text and code can be attached");}
  if(text.startsWith("\uFEFF"))text=text.substring(1);
  if(text.trim().isEmpty())throw new IOException(n+" is empty");
  return new File(n,text);
 }
 static String cleanName(String name){String n=name==null?"":name.replace('\\','/');n=n.substring(n.lastIndexOf('/')+1).replaceAll("[\\p{Cntrl}`]","").trim();if(n.isEmpty())n="file";return n.length()>80?n.substring(0,80):n;}

 /** Adds a file unless the count or total budget would be exceeded. */
 static void add(List<File> current,File f,boolean local)throws IOException{add(current,f,local,EmbeddedEngine.DEFAULT_CONTEXT);}
 /** On-device budget grows with the context setting (about 2 characters per context token, at least 8,000). */
 static int totalLocal(int context){return Math.max(TOTAL_LOCAL,Math.min(120_000,context*2));}
 static void add(List<File> current,File f,boolean local,int context)throws IOException{
  if(current.size()>=MAX_FILES)throw new IOException("At most "+MAX_FILES+" files per message");
  for(File x:current)if(x.name.equals(f.name)&&x.text.equals(f.text))throw new IOException(f.name+" is already attached");
  int total=f.text.length();for(File x:current)total+=x.text.length();
  int cap=local?totalLocal(context):TOTAL_ONLINE;
  if(total>cap)throw new IOException("Attachments would total "+total+" characters; the limit is "+cap+(local?" for on-device models (small context)":"")+".");
 }

 /** The message as sent and saved: the typed text, then each file in a safe fence with a language from its extension. */
 static String compose(String user,List<File> files){
  StringBuilder b=new StringBuilder(user==null?"":user.trim());
  for(File f:files){
   int longest=0,run=0;for(int i=0;i<f.text.length();i++){if(f.text.charAt(i)=='`'){run++;longest=Math.max(longest,run);}else run=0;}
   String fence="`".repeat(Math.max(3,longest+1));
   if(b.length()>0)b.append("\n\n");
   b.append("Attached file: ").append(f.name).append('\n').append(fence).append(language(f.name)).append('\n').append(f.text);
   if(!f.text.endsWith("\n"))b.append('\n');b.append(fence);
  }
  return b.toString();
 }
 static String language(String name){int dot=name.lastIndexOf('.');if(dot<0)return "";String e=name.substring(dot+1).toLowerCase(Locale.ROOT);return e.matches("[a-z0-9+#]{1,10}")?e:"";}
}
