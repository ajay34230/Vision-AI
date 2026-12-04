package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.zip.*;

/**
 * One test run: every step tried (passed, failed, warning), every issue found (crash, ANR, layout, accessibility,
 * navigation, unresponsive control, error log, performance) with screenshot, log excerpt and source locations, plus
 * performance numbers. Saved as JSON in the run folder (so the dashboard survives restarts) and exported as a ZIP with
 * report.html, report.md, screenshots and logs. Thread-safe. Android-free.
 */
final class TestReport {
 enum Status{PASS,FAIL,WARN}
 static final class Step{final String name,detail,screenshot;final Status status;final long at;Step(String n,Status s,String d,String shot,long at){name=n;status=s;detail=d==null?"":d;screenshot=shot==null?"":shot;this.at=at;}}
 static final class Issue{String id="",severity="minor",kind="",title="",detail="",screen="",screenshot="",log="",ai="";final List<String> sources=new ArrayList<>();int count=1;}
 String app="",label="",version="",mode="",device="",stopReason="";long started,finished;final List<Step> steps=new ArrayList<>();final List<Issue> issues=new ArrayList<>();final Map<String,String> metrics=new LinkedHashMap<>();final Set<String> screens=new LinkedHashSet<>();int actions;

 synchronized void step(String name,Status s,String detail,String shot){steps.add(new Step(name,s,detail,shot,System.currentTimeMillis()));}
 /** Adds an issue, or counts it again when the same kind and title was already found. */
 synchronized Issue issue(String severity,String kind,String title,String detail){for(Issue i:issues)if(i.kind.equals(kind)&&i.title.equals(title)){i.count++;return i;}Issue i=new Issue();i.id="B"+(issues.size()+1);i.severity=severity;i.kind=kind;i.title=title;i.detail=detail==null?"":detail;issues.add(i);return i;}
 synchronized int count(Status s){int n=0;for(Step x:steps)if(x.status==s)n++;return n;}
 synchronized int bugs(){int n=0;for(Issue i:issues)if(!i.severity.equals("info"))n++;return n;}
 synchronized List<Issue> issuesCopy(){return new ArrayList<>(issues);}
 synchronized List<Step> stepsCopy(){return new ArrayList<>(steps);}
 private static final List<String> ORDER=Arrays.asList("critical","major","minor","info");
 synchronized List<Issue> sorted(){List<Issue> l=new ArrayList<>(issues);l.sort(Comparator.comparingInt(i->ORDER.indexOf(i.severity)));return l;}
 String verdict(){int crit=0;for(Issue i:issuesCopy())if(i.severity.equals("critical"))crit++;return crit>0?"FAILED — "+crit+" critical issue"+(crit==1?"":"s"):bugs()>0?"PASSED WITH ISSUES — "+bugs()+" to review":"PASSED";}

 // ---------- persistence ----------
 synchronized String json(){List<Object> st=new ArrayList<>();for(Step s:steps)st.add(Json.map("name",s.name,"status",s.status.name(),"detail",s.detail,"shot",s.screenshot,"at",s.at));
  List<Object> is=new ArrayList<>();for(Issue i:issues)is.add(Json.map("id",i.id,"severity",i.severity,"kind",i.kind,"title",i.title,"detail",i.detail,"screen",i.screen,"shot",i.screenshot,"log",i.log,"ai",i.ai,"sources",new ArrayList<>(i.sources),"count",(long)i.count));
  return Json.write(Json.map("app",app,"label",label,"version",version,"mode",mode,"device",device,"stop",stopReason,"started",started,"finished",finished,"actions",(long)actions,"screens",new ArrayList<>(screens),"metrics",new LinkedHashMap<>(metrics),"steps",st,"issues",is));}
 static TestReport fromJson(String text)throws IOException{Map<String,Object> m=Json.object(text);TestReport r=new TestReport();r.app=Json.str(m,"app");r.label=Json.str(m,"label");r.version=Json.str(m,"version");r.mode=Json.str(m,"mode");r.device=Json.str(m,"device");r.stopReason=Json.str(m,"stop");r.started=Json.num(m,"started");r.finished=Json.num(m,"finished");r.actions=(int)Json.num(m,"actions");
  for(Object o:Json.arr(m,"screens"))r.screens.add(String.valueOf(o));Object mt=m.get("metrics");if(mt instanceof Map)for(Map.Entry<?,?> e:((Map<?,?>)mt).entrySet())r.metrics.put(String.valueOf(e.getKey()),String.valueOf(e.getValue()));
  for(Object o:Json.arr(m,"steps"))r.steps.add(new Step(Json.str(o,"name"),Status.valueOf(Json.str(o,"status")),Json.str(o,"detail"),Json.str(o,"shot"),Json.num(o,"at")));
  for(Object o:Json.arr(m,"issues")){Issue i=new Issue();i.id=Json.str(o,"id");i.severity=Json.str(o,"severity");i.kind=Json.str(o,"kind");i.title=Json.str(o,"title");i.detail=Json.str(o,"detail");i.screen=Json.str(o,"screen");i.screenshot=Json.str(o,"shot");i.log=Json.str(o,"log");i.ai=Json.str(o,"ai");i.count=(int)Math.max(1,Json.num(o,"count"));for(Object s:Json.arr(o,"sources"))i.sources.add(String.valueOf(s));r.issues.add(i);}
  return r;}
 void save(File dir)throws IOException{Files.createDirectories(dir.toPath());Path tmp=dir.toPath().resolve("report.json.tmp");Files.write(tmp,json().getBytes(StandardCharsets.UTF_8));Files.move(tmp,dir.toPath().resolve("report.json"),StandardCopyOption.REPLACE_EXISTING);}
 static TestReport load(File dir)throws IOException{return fromJson(new String(Files.readAllBytes(new File(dir,"report.json").toPath()),StandardCharsets.UTF_8));}

 // ---------- rendering ----------
 private static String time(long t){return t<=0?"—":new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).format(new Date(t));}
 private String duration(){long ms=Math.max(0,(finished>0?finished:System.currentTimeMillis())-started);return (ms/60000)+" min "+(ms/1000%60)+" s";}
 synchronized String markdown(){StringBuilder b=new StringBuilder("# Test report: ").append(label.isEmpty()?app:label+" ("+app+")").append("\n\n");
  b.append("**Result:** ").append(verdict()).append("  \n**Version:** ").append(version.isEmpty()?"—":version).append("  \n**Mode:** ").append(mode).append("  \n**Device:** ").append(device).append("  \n**Started:** ").append(time(started)).append(" • **Duration:** ").append(duration()).append("  \n");
  b.append("**Steps:** ").append(count(Status.PASS)).append(" passed, ").append(count(Status.FAIL)).append(" failed, ").append(count(Status.WARN)).append(" warnings • **Screens:** ").append(screens.size()).append(" • **Actions:** ").append(actions).append("  \n");if(!stopReason.isEmpty())b.append("**Stopped:** ").append(stopReason).append("  \n");
  if(!metrics.isEmpty()){b.append("\n## Performance\n\n");for(Map.Entry<String,String> e:metrics.entrySet())b.append("- ").append(e.getKey()).append(": ").append(e.getValue()).append('\n');}
  b.append("\n## Issues (").append(issues.size()).append(")\n\n");if(issues.isEmpty())b.append("None found.\n");
  for(Issue i:sorted()){b.append("### ").append(i.id).append(" [").append(i.severity).append("] ").append(i.title).append(i.count>1?" (×"+i.count+")":"").append("\n\n").append("Type: ").append(i.kind).append(i.screen.isEmpty()?"":" • Screen: "+i.screen).append("\n\n");
   if(!i.detail.isEmpty())b.append(i.detail).append("\n\n");if(!i.sources.isEmpty())b.append("Source: ").append(String.join(", ",i.sources)).append("\n\n");if(!i.screenshot.isEmpty())b.append("Screenshot: screenshots/").append(i.screenshot).append("\n\n");
   if(!i.log.isEmpty())b.append("```\n").append(i.log.trim()).append("\n```\n\n");if(!i.ai.isEmpty())b.append("AI analysis:\n\n").append(i.ai.trim()).append("\n\n");}
  b.append("## Steps\n\n| # | Result | Step | Detail |\n|---|---|---|---|\n");int n=0;for(Step s:steps)b.append("| ").append(++n).append(" | ").append(s.status).append(" | ").append(s.name.replace("|","/")).append(" | ").append(s.detail.replace("|","/").replace("\n"," ")).append(" |\n");
  return b.toString();}
 static String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
 synchronized String html(){StringBuilder b=new StringBuilder("<!DOCTYPE html><html><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>").append(esc("Test report: "+app)).append("</title><style>")
   .append("body{font:15px/1.5 system-ui,sans-serif;margin:0 auto;max-width:960px;padding:16px;color:#142037;background:#f8fafc}h1{font-size:22px}.card{background:#fff;border:1px solid #dbe3ee;border-radius:12px;padding:14px;margin:12px 0}")
   .append(".pass{color:#1f8a4c}.fail{color:#c62828}.warn{color:#a15c00}.critical{border-left:5px solid #c62828}.major{border-left:5px solid #e65100}.minor{border-left:5px solid #f9a825}.info{border-left:5px solid #90a4ae}")
   .append("pre{background:#0f172a;color:#e2e8f0;padding:10px;border-radius:8px;overflow:auto;font-size:12px}img{max-width:260px;border:1px solid #dbe3ee;border-radius:8px}table{border-collapse:collapse;width:100%}td,th{border-bottom:1px solid #e2e8f0;padding:4px 6px;text-align:left;font-size:13px}</style></head><body>");
  String v=verdict();b.append("<h1>").append(esc("Test report: "+(label.isEmpty()?app:label+" ("+app+")"))).append("</h1><div class=\"card\"><b class=\"").append(v.startsWith("FAILED")?"fail":v.startsWith("PASSED WITH")?"warn":"pass").append("\">").append(esc(v)).append("</b><br>")
   .append(esc("Version "+(version.isEmpty()?"—":version)+" • "+mode+" • "+device)).append("<br>").append(esc("Started "+time(started)+" • "+duration()+" • "+screens.size()+" screens • "+actions+" actions")).append("<br>")
   .append("<span class=\"pass\">").append(count(Status.PASS)).append(" passed</span> • <span class=\"fail\">").append(count(Status.FAIL)).append(" failed</span> • <span class=\"warn\">").append(count(Status.WARN)).append(" warnings</span>").append(stopReason.isEmpty()?"":"<br>Stopped: "+esc(stopReason)).append("</div>");
  if(!metrics.isEmpty()){b.append("<div class=\"card\"><b>Performance</b><table>");for(Map.Entry<String,String> e:metrics.entrySet())b.append("<tr><td>").append(esc(e.getKey())).append("</td><td>").append(esc(e.getValue())).append("</td></tr>");b.append("</table></div>");}
  b.append("<h2>Issues (").append(issues.size()).append(")</h2>");if(issues.isEmpty())b.append("<p>None found.</p>");
  for(Issue i:sorted()){b.append("<div class=\"card ").append(esc(i.severity)).append("\"><b>").append(esc(i.id+" ["+i.severity+"] "+i.title+(i.count>1?" (×"+i.count+")":""))).append("</b><br><small>").append(esc(i.kind+(i.screen.isEmpty()?"":" • screen "+i.screen))).append("</small>");
   if(!i.detail.isEmpty())b.append("<p>").append(esc(i.detail).replace("\n","<br>")).append("</p>");if(!i.sources.isEmpty())b.append("<p>Source: <code>").append(esc(String.join(", ",i.sources))).append("</code></p>");
   if(!i.screenshot.isEmpty())b.append("<p><img src=\"screenshots/").append(esc(i.screenshot)).append("\" alt=\"screenshot\"></p>");if(!i.log.isEmpty())b.append("<pre>").append(esc(i.log.trim())).append("</pre>");if(!i.ai.isEmpty())b.append("<p><b>AI analysis</b><br>").append(esc(i.ai.trim()).replace("\n","<br>")).append("</p>");b.append("</div>");}
  b.append("<h2>Steps</h2><table><tr><th>#</th><th>Result</th><th>Step</th><th>Detail</th></tr>");int n=0;for(Step s:steps)b.append("<tr><td>").append(++n).append("</td><td class=\"").append(s.status==Status.PASS?"pass":s.status==Status.FAIL?"fail":"warn").append("\">").append(s.status).append("</td><td>").append(esc(s.name)).append("</td><td>").append(esc(s.detail)).append(s.screenshot.isEmpty()?"":" <a href=\"screenshots/"+esc(s.screenshot)+"\">screenshot</a>").append("</td></tr>");
  return b.append("</table><p><small>Generated by Vision's APK testing engine.</small></p></body></html>").toString();}
 /** Writes the downloadable report: report.html, report.md, report.json, screenshots/ and logs/ from the run folder. */
 void zip(File runDir,OutputStream out)throws IOException{try(ZipOutputStream z=new ZipOutputStream(out)){put(z,"report.html",html().getBytes(StandardCharsets.UTF_8));put(z,"report.md",markdown().getBytes(StandardCharsets.UTF_8));put(z,"report.json",json().getBytes(StandardCharsets.UTF_8));
   for(String sub:new String[]{"screenshots","logs"}){File d=new File(runDir,sub);File[] fs=d.listFiles();if(fs==null)continue;Arrays.sort(fs);for(File f:fs)if(f.isFile()&&f.getName().matches("[\\w.\\-]{1,80}"))put(z,sub+"/"+f.getName(),Files.readAllBytes(f.toPath()));}}}
 private static void put(ZipOutputStream z,String name,byte[] data)throws IOException{z.putNextEntry(new ZipEntry(name));z.write(data);z.closeEntry();}
}
