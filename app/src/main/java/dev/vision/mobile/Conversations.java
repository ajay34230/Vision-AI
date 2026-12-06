package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * 07.01–07.03: multiple private conversations. Each conversation is one bounded {@link PremiumCore.Chat} file in
 * {@code dir}; titles, timestamps and archive flags live in an atomically replaced index. The old single
 * {@code chat-v1.bin} is migrated (moved) into the first conversation so existing history is kept. Android-free.
 */
final class Conversations {
 static final int MAX_CONVERSATIONS=200,MAX_TITLE=80;
 static final String DEFAULT_TITLE="New chat";
 private static final int MAGIC=0x56434958; // "VCIX"

 static final class Info {
  final String id;final long created;String title;long updated;boolean archived;
  Info(String id,String title,long created,long updated,boolean archived){this.id=id;this.title=title;this.created=created;this.updated=updated;this.archived=archived;}
 }

 private final File dir,index;private final Map<String,Info> infos=new LinkedHashMap<>();private String current="";

 Conversations(File dir,File legacy)throws IOException{
  this.dir=dir;index=new File(dir,"index.bin");
  if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create conversation folder");
  if(index.exists())load();
  if(legacy!=null&&legacy.isFile()){
   Info i=newInfo(DEFAULT_TITLE);
   Files.move(legacy.toPath(),file(i.id).toPath(),StandardCopyOption.REPLACE_EXISTING);
   List<PremiumCore.Turn> t=new PremiumCore.Chat(file(i.id)).all();
   if(t.isEmpty()){Files.deleteIfExists(file(i.id).toPath());}
   else{i.title=titleFrom(t.get(0).user);infos.put(i.id,i);current=i.id;save();}
  }
  if(current.isEmpty()||!infos.containsKey(current)||infos.get(current).archived)current=firstActive();
 }

 static boolean validId(String id){return id!=null&&id.matches("c[0-9a-f]{8,24}");}
 private File file(String id){if(!validId(id))throw new IllegalArgumentException("Invalid conversation id");return new File(dir,id+".bin");}

 /** Title from the first user message: first line, whitespace collapsed, at most {@link #MAX_TITLE} chars. */
 static String titleFrom(String text){
  if(text==null)return DEFAULT_TITLE;String t=text.trim();int nl=t.indexOf('\n');if(nl>0)t=t.substring(0,nl);t=t.replaceAll("\\s+"," ").trim();
  if(t.isEmpty())return DEFAULT_TITLE;return t.length()>MAX_TITLE?t.substring(0,MAX_TITLE-1)+"…":t;
 }
 static String cleanTitle(String t)throws IOException{String c=t==null?"":t.replaceAll("[\\p{Cntrl}]"," ").replaceAll("\\s+"," ").trim();if(c.isEmpty()||c.length()>MAX_TITLE)throw new IOException("Title must be 1–"+MAX_TITLE+" characters");return c;}

 private Info newInfo(String title){long now=System.currentTimeMillis();String id;do{id="c"+Long.toHexString(now)+String.format(Locale.ROOT,"%06x",new Random().nextInt(0x1000000));}while(infos.containsKey(id));return new Info(id,title,now,now,false);}

 synchronized Info create()throws IOException{
  if(infos.size()>=MAX_CONVERSATIONS)throw new IOException("Conversation limit reached ("+MAX_CONVERSATIONS+"). Delete old conversations first.");
  Info i=newInfo(DEFAULT_TITLE);infos.put(i.id,i);current=i.id;save();return i;
 }
 synchronized String current(){return current;}
 synchronized Info info(String id){return infos.get(id);}
 synchronized void select(String id)throws IOException{Info i=infos.get(id);if(i==null)throw new IOException("Conversation not found");if(i.archived){i.archived=false;}current=id;save();}
 synchronized PremiumCore.Chat open(String id)throws IOException{if(!infos.containsKey(id))throw new IOException("Conversation not found");return new PremiumCore.Chat(file(id));}

 /** Records a successful turn: bumps the timestamp and names a still-untitled conversation after its first message. */
 synchronized void touched(String id,String firstUser)throws IOException{Info i=infos.get(id);if(i==null)return;i.updated=System.currentTimeMillis();if(DEFAULT_TITLE.equals(i.title))i.title=titleFrom(firstUser);save();}
 synchronized void rename(String id,String title)throws IOException{Info i=infos.get(id);if(i==null)throw new IOException("Conversation not found");i.title=cleanTitle(title);save();}
 synchronized void archive(String id,boolean archived)throws IOException{Info i=infos.get(id);if(i==null)throw new IOException("Conversation not found");i.archived=archived;if(archived&&id.equals(current))current=firstActive();save();}
 synchronized void delete(String id)throws IOException{if(!infos.containsKey(id))throw new IOException("Conversation not found");Files.deleteIfExists(file(id).toPath());Files.deleteIfExists(ChatSummary.fileFor(file(id)).toPath());infos.remove(id);if(id.equals(current))current=firstActive();save();}

 /** Newest first. {@code query} matches the title or any message text, case-insensitively. */
 synchronized List<Info> list(boolean archived,String query){
  String q=query==null?"":query.trim().toLowerCase(Locale.ROOT);List<Info> out=new ArrayList<>();
  for(Info i:infos.values()){if(i.archived!=archived)continue;if(!q.isEmpty()&&!i.title.toLowerCase(Locale.ROOT).contains(q)&&!contentMatches(i.id,q))continue;out.add(i);}
  out.sort((a,b)->Long.compare(b.updated,a.updated));return out;
 }
 private boolean contentMatches(String id,String q){try{for(PremiumCore.Turn t:new PremiumCore.Chat(file(id)).all())if(t.user.toLowerCase(Locale.ROOT).contains(q)||t.reply.toLowerCase(Locale.ROOT).contains(q))return true;}catch(IOException|RuntimeException ignored){}return false;}
 synchronized int count(){return infos.size();}
 private String firstActive(){Info best=null;for(Info i:infos.values())if(!i.archived&&(best==null||i.updated>best.updated))best=i;return best==null?"":best.id;}

 private void load()throws IOException{
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(index)))){
   if(in.readInt()!=MAGIC)throw new IOException("Unknown conversation index");int n=in.readInt();if(n<0||n>MAX_CONVERSATIONS)throw new IOException("Invalid conversation count");
   current=in.readUTF();
   for(int k=0;k<n;k++){String id=in.readUTF(),title=in.readUTF();long c=in.readLong(),u=in.readLong();boolean a=in.readBoolean();if(!validId(id)||title.isEmpty()||title.length()>MAX_TITLE)throw new IOException("Invalid conversation entry");infos.put(id,new Info(id,title,c,u,a));}
  }
 }
 private void save()throws IOException{
  File tmp=File.createTempFile("index-",".tmp",dir);
  try{try(FileOutputStream fos=new FileOutputStream(tmp);DataOutputStream out=new DataOutputStream(new BufferedOutputStream(fos))){
    out.writeInt(MAGIC);out.writeInt(infos.size());out.writeUTF(current);
    for(Info i:infos.values()){out.writeUTF(i.id);out.writeUTF(i.title);out.writeLong(i.created);out.writeLong(i.updated);out.writeBoolean(i.archived);}
    out.flush();fos.getFD().sync();}
   Files.move(tmp.toPath(),index.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
  }finally{Files.deleteIfExists(tmp.toPath());}
 }
}
