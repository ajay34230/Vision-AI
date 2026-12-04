package dev.vision.mobile;

import java.util.*;
import java.util.regex.*;

/**
 * Reads what Android reports about an app: Java and native crashes and ANRs from logcat, error lines of its process,
 * memory (dumpsys meminfo), rendering (dumpsys gfxinfo) and CPU (top). Maps crash stack frames to source files of the
 * project when the source is available. Pure text parsing of standard Android tool output. Android-free.
 */
final class DeviceDiagnostics {
 static final class Crash{String kind="java",process="",pid="",exception="",message="";final List<String> frames=new ArrayList<>();final StringBuilder raw=new StringBuilder();
  String title(){return kind.equals("anr")?"App not responding (ANR)"+(message.isEmpty()?"":": "+message):kind.equals("native")?"Native crash: "+exception:exception.substring(exception.lastIndexOf('.')+1)+(message.isEmpty()?"":": "+message);}
  /** Frames of the app itself (not Android, Java or Kotlin runtime). */
  List<String> appFrames(String pkg){List<String> out=new ArrayList<>();for(String f:frames){String c=f.replaceFirst("^at ","");if(c.startsWith("android.")||c.startsWith("java.")||c.startsWith("javax.")||c.startsWith("kotlin.")||c.startsWith("kotlinx.")||c.startsWith("androidx.")||c.startsWith("com.android.")||c.startsWith("dalvik.")||c.startsWith("sun.")||c.startsWith("libcore."))continue;if(pkg==null||pkg.isEmpty()||c.startsWith(pkg.substring(0,pkg.lastIndexOf('.')>0?pkg.lastIndexOf('.'):pkg.length())))out.add(c);}return out;}}
 private static final Pattern THREADTIME=Pattern.compile("^\\d\\d-\\d\\d\\s+[\\d:.]+\\s+(\\d+)\\s+(\\d+)\\s+([VDIWEFA])\\s+([^:]*?)\\s*:\\s?(.*)$"),
  FRAME=Pattern.compile("^\\s*at\\s+([\\w$.<>]+)\\(([^)]*)\\)"),PROC=Pattern.compile("^Process:\\s*([\\w.:]+),\\s*PID:\\s*(\\d+)"),SIGNAL=Pattern.compile("Fatal signal (\\d+) \\((\\w+)\\).*?pid (\\d+) \\(([^)]+)\\)"),
  ANR=Pattern.compile("ANR in ([\\w.:]+)(?:\\s*\\(([^)]*)\\))?");
 static final class Line{final String pid,level,tag,msg;Line(String p,String l,String t,String m){pid=p;level=l;tag=t;msg=m;}}
 /** Lines in "threadtime" format; other lines are ignored. */
 static List<Line> lines(String log){List<Line> out=new ArrayList<>();if(log==null)return out;for(String l:log.split("\n")){Matcher m=THREADTIME.matcher(l.replace("\r",""));if(m.matches())out.add(new Line(m.group(1),m.group(3),m.group(4).trim(),m.group(5)));}return out;}

 /** Java crashes (FATAL EXCEPTION), native crashes (Fatal signal) and ANRs for {@code pkg} (null = any app). */
 static List<Crash> crashes(String log,String pkg){List<Crash> out=new ArrayList<>();List<Line> ls=lines(log);Crash cur=null;
  for(int i=0;i<ls.size();i++){Line l=ls.get(i);
   if(l.tag.equals("AndroidRuntime")&&l.level.equals("E")){if(l.msg.startsWith("FATAL EXCEPTION")){cur=new Crash();cur.raw.append(l.msg).append('\n');out.add(cur);continue;}
    if(cur!=null&&cur.kind.equals("java")){cur.raw.append(l.msg).append('\n');Matcher p=PROC.matcher(l.msg);Matcher f=FRAME.matcher(l.msg);
     if(p.find()){cur.process=p.group(1);cur.pid=p.group(2);}else if(f.find())cur.frames.add("at "+f.group(1)+"("+f.group(2)+")");else if(cur.exception.isEmpty()&&!l.msg.trim().isEmpty()){int c=l.msg.indexOf(':');String head=c>0?l.msg.substring(0,c):l.msg;if(head.matches("[\\w$.]+")){cur.exception=head.trim();cur.message=c>0?l.msg.substring(c+1).trim():"";}}
     else if(l.msg.trim().startsWith("Caused by:"))cur.raw.length();continue;}}
   Matcher s=SIGNAL.matcher(l.msg);if(s.find()){Crash c=new Crash();c.kind="native";c.exception=s.group(2)+" (signal "+s.group(1)+")";c.pid=s.group(3);c.process=s.group(4);c.raw.append(l.msg).append('\n');
    for(int j=i+1;j<ls.size()&&j<i+60;j++){Line d=ls.get(j);if(d.tag.equals("DEBUG")||d.tag.equals("libc")||d.tag.equals("crash_dump64")||d.tag.equals("crash_dump32")){c.raw.append(d.msg).append('\n');String t=d.msg.trim();if(t.matches("#\\d+ pc .*"))c.frames.add(t);}}out.add(c);cur=null;continue;}
   Matcher a=ANR.matcher(l.msg);if((l.tag.equals("ActivityManager")||l.tag.equals("ActivityManagerService"))&&a.find()){Crash c=new Crash();c.kind="anr";c.process=a.group(1);c.exception="ANR";c.raw.append(l.msg).append('\n');
    for(int j=i+1;j<ls.size()&&j<i+15;j++){Line d=ls.get(j);if(!d.tag.equals(l.tag))break;c.raw.append(d.msg).append('\n');if(d.msg.startsWith("Reason:"))c.message=d.msg.substring(7).trim();if(d.msg.startsWith("PID:"))c.pid=d.msg.substring(4).trim();}out.add(c);cur=null;continue;}
   if(cur!=null&&!l.tag.equals("AndroidRuntime"))cur=null;}
  if(pkg!=null){out.removeIf(c->!(c.process.equals(pkg)||c.process.startsWith(pkg+":")));}return out;}
 /** Error lines (level E/F) from the given process ids, de-duplicated, crash lines excluded. */
 static List<String> errors(String log,Set<String> pids,int max){LinkedHashMap<String,Integer> seen=new LinkedHashMap<>();for(Line l:lines(log)){if(!(l.level.equals("E")||l.level.equals("F"))||!pids.contains(l.pid)||l.tag.equals("AndroidRuntime"))continue;String k=l.tag+": "+l.msg.replaceAll("\\d{3,}","#");seen.merge(k.length()>240?k.substring(0,240):k,1,Integer::sum);}
  List<String> out=new ArrayList<>();for(Map.Entry<String,Integer> e:seen.entrySet()){if(out.size()>=max)break;out.add(e.getKey()+(e.getValue()>1?" (×"+e.getValue()+")":""));}return out;}

 /** Source files (and lines) of the project for a crash's app frames: "path:line". */
 static List<String> sourceLocations(Crash c,String pkg,List<String> projectFiles){List<String> out=new ArrayList<>();for(String f:c.appFrames(pkg)){Matcher m=Pattern.compile("^([\\w$.]+)\\.[\\w$<>]+\\((\\w+\\.(?:kt|java)):(\\d+)\\)").matcher(f);if(!m.find())continue;
   String cls=m.group(1).replaceAll("\\$.*$",""),file=m.group(2),line=m.group(3),pkgPath=cls.contains(".")?cls.substring(0,cls.lastIndexOf('.')).replace('.','/'):"";String best=null;
   for(String p:projectFiles){if(!p.endsWith("/"+file)&&!p.equals(file))continue;if(!pkgPath.isEmpty()&&p.endsWith(pkgPath+"/"+file)){best=p;break;}if(best==null)best=p;}
   if(best!=null&&!out.contains(best+":"+line))out.add(best+":"+line);if(out.size()>=5)break;}return out;}

 // ---------- performance ----------
 static final class Perf{long pssKb=-1,javaKb=-1,nativeKb=-1;int frames=-1,janky=-1;double jankPct=-1,cpuPct=-1;int p50=-1,p90=-1,p99=-1;
  String summary(){List<String> s=new ArrayList<>();if(pssKb>=0)s.add("RAM "+(pssKb/1024)+" MB");if(cpuPct>=0)s.add(String.format(Locale.ROOT,"CPU %.0f%%",cpuPct));if(frames>=0)s.add(frames+" frames, "+String.format(Locale.ROOT,"%.1f%%",Math.max(0,jankPct))+" janky"+(p90>=0?", 90th pct "+p90+" ms":""));return s.isEmpty()?"no data":String.join(" • ",s);}}
 static void meminfo(String text,Perf p){if(text==null)return;Matcher m=Pattern.compile("TOTAL PSS:\\s*(\\d+)").matcher(text);if(m.find())p.pssKb=Long.parseLong(m.group(1));else{m=Pattern.compile("(?m)^\\s*TOTAL\\s+(\\d+)").matcher(text);if(m.find())p.pssKb=Long.parseLong(m.group(1));}
  m=Pattern.compile("Java Heap:\\s*(\\d+)").matcher(text);if(m.find())p.javaKb=Long.parseLong(m.group(1));m=Pattern.compile("Native Heap:\\s*(\\d+)").matcher(text);if(m.find())p.nativeKb=Long.parseLong(m.group(1));}
 static void gfxinfo(String text,Perf p){if(text==null)return;Matcher m=Pattern.compile("Total frames rendered:\\s*(\\d+)").matcher(text);if(m.find())p.frames=Integer.parseInt(m.group(1));
  m=Pattern.compile("Janky frames:\\s*(\\d+)\\s*\\(([\\d.]+)%\\)").matcher(text);if(m.find()){p.janky=Integer.parseInt(m.group(1));p.jankPct=Double.parseDouble(m.group(2));}
  for(int pc:new int[]{50,90,99}){m=Pattern.compile(pc+"th percentile:\\s*(\\d+)ms").matcher(text);if(m.find()){int v=Integer.parseInt(m.group(1));if(pc==50)p.p50=v;else if(pc==90)p.p90=v;else p.p99=v;}}}
 /** CPU % of {@code pid} from "top -b -n 1 -p pid" (toybox format, where the header may say "S[%CPU]"). */
 static void top(String text,String pid,Perf p){if(text==null||pid==null)return;String[] lines=text.split("\n");int col=-1;
  for(String l:lines){String[] t=l.trim().split("\\s+");if(col<0){for(int i=0;i<t.length;i++){if(t[i].equals("%CPU")||t[i].equals("[%CPU]")){col=i;break;}if(t[i].endsWith("[%CPU]")){col=i+1;break;}}continue;}
   if(t.length>col&&t[0].equals(pid)){try{p.cpuPct=Double.parseDouble(t[col].replace("%",""));}catch(NumberFormatException ignored){}return;}}}
 /** Package and activity from "cmd package resolve-activity --brief pkg" (last line "pkg/.Activity"). */
 static String launchComponent(String text){if(text==null)return null;String[] l=text.trim().split("\n");String last=l[l.length-1].trim();return last.matches("[\\w.]+/[\\w.$]+")?last:null;}
 /** versionName, versionCode, targetSdk and requested permissions from "dumpsys package pkg". */
 static Map<String,String> packageInfo(String text){Map<String,String> m=new LinkedHashMap<>();if(text==null)return m;for(String k:new String[]{"versionName","versionCode","targetSdk","minSdk"}){Matcher x=Pattern.compile(k+"=([\\w.\\-]+)").matcher(text);if(x.find())m.put(k,x.group(1));}
  int i=text.indexOf("requested permissions:");if(i>=0){List<String> perms=new ArrayList<>();for(String l:text.substring(i).split("\n")){String t=l.trim();if(t.startsWith("android.permission.")||t.matches("[\\w.]+\\.permission\\.[\\w.]+"))perms.add(t.replaceAll(":.*$",""));else if(!perms.isEmpty()&&!t.startsWith("requested"))break;}if(!perms.isEmpty())m.put("permissions",String.join(", ",perms));}return m;}
}
