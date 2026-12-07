package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * What the worker service tells the app. The service runs in its own process (":cluster", so stopping it frees the native
 * model memory), so the two sides share state through small files in the app's private storage, not memory. Android-free.
 */
final class ClusterStatus {
 static final String STOPPED="stopped",STARTING="starting",RUNNING="running",ERROR="error";
 String state=STOPPED,error="",master="",pending="";int port,pid;boolean engine;long accepted,refused,probes,bytesIn,bytesOut,updated,startedAt;double ramFreeGb,ramTotalGb,bwGbps;String name="";
 final List<String> events=new ArrayList<>();
 private static final int MAX_EVENTS=30;

 static ClusterStatus read(File f){ClusterStatus s=new ClusterStatus();if(!f.isFile()||f.length()>64*1024)return s;Properties p=new Properties();
  try(InputStream in=new FileInputStream(f)){p.load(new InputStreamReader(in,StandardCharsets.UTF_8));}catch(IOException|RuntimeException e){return s;}
  s.state=p.getProperty("state",STOPPED);s.error=p.getProperty("error","");s.master=p.getProperty("master","");s.pending=p.getProperty("pending","");s.name=p.getProperty("name","");
  s.port=i(p,"port");s.pid=i(p,"pid");s.engine="1".equals(p.getProperty("engine"));s.accepted=l(p,"accepted");s.refused=l(p,"refused");s.probes=l(p,"probes");s.bytesIn=l(p,"bytesIn");s.bytesOut=l(p,"bytesOut");s.updated=l(p,"updated");s.startedAt=l(p,"startedAt");
  s.ramFreeGb=d(p,"ramFreeGb");s.ramTotalGb=d(p,"ramTotalGb");s.bwGbps=d(p,"bwGbps");
  String ev=p.getProperty("events","");if(!ev.isEmpty())for(String e:ev.split("\n"))if(!e.isEmpty())s.events.add(e);return s;}
 private static int i(Properties p,String k){try{return Integer.parseInt(p.getProperty(k,"0"));}catch(NumberFormatException e){return 0;}}
 private static long l(Properties p,String k){try{return Long.parseLong(p.getProperty(k,"0"));}catch(NumberFormatException e){return 0;}}
 private static double d(Properties p,String k){try{return Double.parseDouble(p.getProperty(k,"0"));}catch(NumberFormatException e){return 0;}}

 void event(String m){String t=m==null?"":m.replace('\n',' ').replace('\r',' ');if(t.length()>200)t=t.substring(0,200);events.add(t);while(events.size()>MAX_EVENTS)events.remove(0);}

 /** Atomic write (temp file, then rename) so the app never reads a half-written file. */
 void write(File f)throws IOException{updated=System.currentTimeMillis();Properties p=new Properties();p.setProperty("state",state);p.setProperty("error",error);p.setProperty("master",master);p.setProperty("pending",pending);p.setProperty("name",name);
  p.setProperty("port",""+port);p.setProperty("pid",""+pid);p.setProperty("engine",engine?"1":"0");p.setProperty("accepted",""+accepted);p.setProperty("refused",""+refused);p.setProperty("probes",""+probes);p.setProperty("bytesIn",""+bytesIn);p.setProperty("bytesOut",""+bytesOut);p.setProperty("updated",""+updated);p.setProperty("startedAt",""+startedAt);
  p.setProperty("ramFreeGb",String.format(Locale.ROOT,"%.2f",ramFreeGb));p.setProperty("ramTotalGb",String.format(Locale.ROOT,"%.2f",ramTotalGb));p.setProperty("bwGbps",String.format(Locale.ROOT,"%.2f",bwGbps));p.setProperty("events",String.join("\n",events));
  File tmp=new File(f.getPath()+".tmp");try(OutputStream out=new FileOutputStream(tmp)){p.store(new OutputStreamWriter(out,StandardCharsets.UTF_8),null);}
  try{Files.move(tmp.toPath(),f.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp.toPath(),f.toPath(),StandardCopyOption.REPLACE_EXISTING);}}

 /** A status file whose writer died is not "running": the service refreshes it every second. */
 boolean live(long now){return RUNNING.equals(state)||STARTING.equals(state)?now-updated<5000:false;}
 String shown(long now){if(RUNNING.equals(state)||STARTING.equals(state))return live(now)?state:STOPPED;return state;}

 /** Trusted master addresses, one per line; only private addresses are kept. */
 static List<String> readTrusted(File f){List<String> out=new ArrayList<>();if(!f.isFile()||f.length()>16*1024)return out;try{for(String l:Files.readAllLines(f.toPath(),StandardCharsets.UTF_8)){String ip=l.trim();if(LanProvider.privateAddress(ip)&&!out.contains(ip))out.add(ip);}}catch(IOException e){}return out;}
 static void writeTrusted(File f,Collection<String> ips)throws IOException{StringBuilder b=new StringBuilder();for(String ip:new TreeSet<>(ips))if(LanProvider.privateAddress(ip))b.append(ip).append('\n');File tmp=new File(f.getPath()+".tmp");Files.write(tmp.toPath(),b.toString().getBytes(StandardCharsets.UTF_8));Files.move(tmp.toPath(),f.toPath(),StandardCopyOption.REPLACE_EXISTING);}
}
