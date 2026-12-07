package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The worker phones this phone may use as a master: added by "host:port" or by a PrivateLM worker link, kept in a small
 * text file in private storage (one tab-separated line each). Only private Wi-Fi addresses are accepted. Android-free.
 */
final class ClusterWorkers {
 private ClusterWorkers(){}
 static final int MAX=8;
 static final String FILE_NAME="cluster-workers.tsv";

 /** A worker. {@code ramGb} is the RAM the worker reported when paired (total, not free); {@code bwGbps} is 0 when unknown. */
 static final class Worker{final String hostPort,name,id;final double ramGb,bwGbps;
  Worker(String hostPort,String name,String id,double ramGb,double bwGbps){this.hostPort=hostPort;this.name=name==null?"":name;this.id=id==null?"":id;this.ramGb=Math.max(0,ramGb);this.bwGbps=Math.max(0,bwGbps);}
  String line(){return hostPort+"\t"+name.replace('\t',' ').replace('\n',' ')+"\t"+id.replace('\t',' ')+"\t"+ramGb+"\t"+bwGbps;}}

 /** A worker typed by the person: "192.168.1.30:50052" or a privatelm://worker link from the worker's QR. */
 static Worker fromInput(String text)throws IOException{
  String t=text==null?"":text.trim();
  if(t.startsWith("privatelm:")){ClusterPairing.Worker p=ClusterPairing.parse(t);return new Worker(p.hostPort(),p.name,p.id,p.ramGb,p.bwGbps);}
  int c=t.lastIndexOf(':');if(c<1)throw new IOException("Enter the worker as IP:port (for example 192.168.1.30:50052) or paste its privatelm:// link");
  String hp=LanProvider.hostPort(t.substring(0,c),parsePort(t.substring(c+1)));
  return new Worker(hp,"","",0,0);}
 private static int parsePort(String s)throws IOException{try{return Integer.parseInt(s.trim());}catch(NumberFormatException e){throw new IOException("The port must be a number");}}

 /** Adds a worker; a duplicate address replaces the old entry. Refuses past {@link #MAX}. */
 static List<Worker> add(List<Worker> list,Worker w)throws IOException{
  List<Worker> out=new ArrayList<>();boolean seen=false;for(Worker o:list){if(o.hostPort.equals(w.hostPort)){out.add(w);seen=true;}else out.add(o);}
  if(!seen){if(out.size()>=MAX)throw new IOException("At most "+MAX+" workers");out.add(w);}
  return out;}
 static List<Worker> remove(List<Worker> list,String hostPort){List<Worker> out=new ArrayList<>();for(Worker o:list)if(!o.hostPort.equals(hostPort))out.add(o);return out;}

 static List<Worker> read(File f){List<Worker> out=new ArrayList<>();if(!f.isFile()||f.length()>16*1024)return out;
  try{for(String l:Files.readAllLines(f.toPath(),StandardCharsets.UTF_8)){String[] p=l.split("\t",-1);if(p.length!=5)continue;
   if(!LanProvider.allowsWorker(p[0]))continue;try{out=add(out,new Worker(p[0],p[1],p[2],Double.parseDouble(p[3]),Double.parseDouble(p[4])));}catch(IOException|NumberFormatException ignored){}}}
  catch(IOException ignored){}
  return out;}
 static void write(File f,List<Worker> list)throws IOException{StringBuilder b=new StringBuilder();for(Worker w:list)b.append(w.line()).append('\n');
  File tmp=new File(f.getPath()+".tmp");Files.write(tmp.toPath(),b.toString().getBytes(StandardCharsets.UTF_8));Files.move(tmp.toPath(),f.toPath(),StandardCopyOption.REPLACE_EXISTING);}
}
