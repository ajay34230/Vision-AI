package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import java.util.regex.*;

/**
 * Autonomous tester for one installed app: launches it, then explores screen by screen — taps every button, switch and
 * checkbox, fills text fields with sensible values, scrolls lists, goes back — while watching for crashes, ANRs,
 * error logs, layout and accessibility problems, broken navigation and controls with no visible response. Optionally adds
 * random-input stress testing (monkey) and records memory, CPU and frame-rendering numbers. Everything goes into a
 * {@link TestReport} with screenshots. Bounded by an action budget, a time limit and the emergency stop. Android-free.
 */
final class AppExplorer {
 static final class Options{String pkg="";int maxActions=150,monkeyEvents=0;long maxMillis=15*60_000L,settleMs=1200;boolean fillForms=true,skipRisky=true,clearData=false;List<String> projectFiles=Collections.emptyList();}
 private static final Pattern RISKY=Pattern.compile("(?i)\\b(buy|purchase|pay|checkout|subscribe|order now|delete (my )?account|close account|uninstall|factory reset|call|send sms|log ?out|sign ?out)\\b");
 private static final Set<String> HELPERS=new HashSet<>(Arrays.asList("com.android.permissioncontroller","com.google.android.permissioncontroller","com.android.packageinstaller","com.google.android.packageinstaller"));
 private final DeviceTools t;private final TestReport r;private final File runDir;private final Options o;private final Consumer<String> progress;private final LongConsumer sleeper;private final BooleanSupplier stopped;
 private final Set<String> tried=new HashSet<>(),crashKeys=new HashSet<>(),pids=new LinkedHashSet<>();private final Map<String,String> screenNames=new LinkedHashMap<>();private String root="";private int shots,density;private long deadline;private UiTree last;
 AppExplorer(DeviceTools t,TestReport r,File runDir,Options o,Consumer<String> progress,LongConsumer sleeper,BooleanSupplier stopped){this.t=t;this.r=r;this.runDir=runDir;this.o=o;this.progress=progress==null?x->{}:progress;this.sleeper=sleeper==null?ms->{try{Thread.sleep(ms);}catch(InterruptedException e){Thread.currentThread().interrupt();}}:sleeper;this.stopped=stopped==null?()->false:stopped;}
 private void say(String s){progress.accept(s);}
 private void save(){try{r.save(runDir);}catch(IOException ignored){}}

 /** Runs the whole test; returns normally also when stopped or out of budget (the reason is in the report). */
 void run()throws IOException{String pkg=o.pkg;r.app=pkg;if(r.started==0)r.started=System.currentTimeMillis();deadline=System.currentTimeMillis()+o.maxMillis;
  try{say("Checking the device");r.device=t.deviceName();density=t.density();if(!t.installed(pkg))throw new IOException(pkg+" is not installed");Map<String,String> info=t.packageInfo(pkg);r.version=info.getOrDefault("versionName","")+(info.containsKey("versionCode")?" ("+info.get("versionCode")+")":"");
   if(info.containsKey("targetSdk"))r.metrics.put("Target SDK",info.get("targetSdk"));if(info.containsKey("permissions"))r.metrics.put("Requested permissions",info.get("permissions"));
   t.stop(pkg);if(o.clearData){t.clear(pkg);r.step("Cleared app data for a fresh start",TestReport.Status.PASS,"",null);}t.clearLogs();try{t.resetFrames(pkg);}catch(IOException ignored){}
   say("Launching "+pkg);DeviceShell.Result l=t.launch(pkg);sleeper.accept(o.settleMs*2);if(checkCrash("launch"))r.step("App launches",TestReport.Status.FAIL,"Crashed on start",null);else if(!t.shell.fullAccess()){UiTree s0=t.screen();boolean up=s0!=null&&s0.foreground().equals(pkg);r.step("App launches",up?TestReport.Status.PASS:TestReport.Status.FAIL,up?"On screen (accessibility mode)":"Not on screen after start",null);if(!up)r.issue("critical","crash","App does not start","After starting, "+pkg+" was not on screen.");}else{String pid=t.pid(pkg);if(pid.isEmpty()){r.step("App launches",TestReport.Status.FAIL,"No process after start: "+l.brief(),null);r.issue("critical","crash","App does not start",l.brief());}else{pids.add(pid);r.step("App launches",TestReport.Status.PASS,timeOf(l.text()),null);}}
   save();explore();if(o.monkeyEvents>0&&!stopped.getAsBoolean()&&!out())stress();
   finish("");}
  catch(InterruptedIOException e){r.stopReason="Stopped by you (emergency stop)";t.stopAfterEmergency(pkg);finish(r.stopReason);}
  catch(IOException e){r.stopReason="Error: "+e.getMessage();r.step("Test run",TestReport.Status.FAIL,e.getMessage(),null);finish(r.stopReason);throw e;}}
 private static String timeOf(String amStart){Matcher m=Pattern.compile("TotalTime:\\s*(\\d+)").matcher(amStart);return m.find()?"Start time "+m.group(1)+" ms":"";}
 private boolean out(){return System.currentTimeMillis()>deadline||r.actions>=o.maxActions;}

 private void explore()throws IOException{int unreadable=0,leftApp=0;while(!out()){
   UiTree tree=t.screen();if(tree==null){unreadable++;r.step("Read screen",TestReport.Status.WARN,"UI Automator could not read the screen: "+t.lastDumpError,null);if(checkCrash("reading the screen"))relaunch();if(unreadable>=3){r.issue("major","unresponsive","Screen could not be read repeatedly","UI Automator needs the app to become idle; the app may be busy on its main thread or animating continuously. Last error: "+t.lastDumpError);break;}continue;}unreadable=0;
   String fg=tree.foreground();
   if(HELPERS.contains(fg)){if(!allowPermission(tree)){t.back();r.actions++;}continue;}
   if(!fg.equals(o.pkg)){leftApp++;if(checkCrash("leaving the app")){relaunch();continue;}if(leftApp>4){r.step("Stay in app",TestReport.Status.FAIL,"Could not return to the app",null);break;}t.back();r.actions++;sleeper.accept(o.settleMs);UiTree again=t.screen();if(again==null||!again.foreground().equals(o.pkg))relaunch();continue;}leftApp=0;
   String sig=tree.signature();if(root.isEmpty())root=sig;boolean fresh=!screenNames.containsKey(sig);if(fresh)newScreen(tree,sig);last=tree;
   UiTree.Node next=null;for(UiTree.Node n:tree.actionable()){String k=UiTree.key(sig,n);if(tried.contains(k))continue;if(n.editable()&&!o.fillForms){tried.add(k);continue;}if(o.skipRisky&&RISKY.matcher(n.label()).find()){tried.add(k);r.step("Skipped risky control: "+n.label(),TestReport.Status.WARN,"Not tapped (purchases, calls, sign-out and account deletion are skipped)",null);continue;}next=n;tried.add(k);break;}
   if(next==null){if(sig.equals(root))break;goBack(sig);continue;}
   act(tree,sig,next);}
  if(out())r.stopReason=r.actions>=o.maxActions?"Action budget used ("+o.maxActions+")":"Time limit reached";}
 private void newScreen(UiTree tree,String sig){String name="S"+(screenNames.size()+1);String text=tree.text(80);screenNames.put(sig,name);r.screens.add(name+": "+(text.isEmpty()?"(no text)":text));String shot=shoot(name);
  r.step("Screen "+name+" opened",TestReport.Status.PASS,tree.actionable().size()+" controls • "+text,shot);say("Screen "+name+" • "+tree.actionable().size()+" controls");
  for(UiTree.Finding f:tree.inspect(density)){TestReport.Issue i=r.issue(f.kind.equals("layout")?"minor":"info",f.kind,f.title,f.detail);if(i.screen.isEmpty()){i.screen=name;i.screenshot=shot==null?"":shot;}}save();}
 private String shoot(String name){if(stopped.getAsBoolean())return null;try{String f=String.format(Locale.ROOT,"%03d-%s.png",++shots,name);return t.screenshot(new File(new File(runDir,"screenshots"),f))?f:null;}catch(IOException e){return null;}}

 private void act(UiTree before,String sig,UiTree.Node n)throws IOException{String screen=screenNames.get(sig),what=n.kind()+" \""+n.label()+"\" on "+screen;say("Testing "+what);r.actions++;
  if(n.editable()){t.tap(n.cx(),n.cy());sleeper.accept(400);String v=sample(n);t.type(v);sleeper.accept(300);t.back();/* hides the keyboard */sleeper.accept(o.settleMs);
   if(!checkCrash("typing into "+what))r.step("Typed into "+what,TestReport.Status.PASS,"\""+v+"\"",null);else relaunch();return;}
  if(n.scrollable){int x=n.cx(),y1=n.b[1]+n.h()*3/4,y2=n.b[1]+n.h()/4;if(n.w()>n.h()*2&&n.h()<400){t.swipe(n.b[0]+n.w()*3/4,n.cy(),n.b[0]+n.w()/4,n.cy(),300);}else t.swipe(x,y1,x,y2,300);sleeper.accept(o.settleMs);
   if(!checkCrash("scrolling "+what))r.step("Scrolled "+what,TestReport.Status.PASS,"",null);else relaunch();return;}
  t.tap(n.cx(),n.cy());sleeper.accept(o.settleMs);
  if(checkCrash("tapping "+what)){relaunch();return;}
  UiTree after=t.screen();if(after==null){r.step("Tapped "+what,TestReport.Status.WARN,"Screen not readable afterwards",null);return;}
  if(!after.foreground().equals(o.pkg)&&!HELPERS.contains(after.foreground())){r.step("Tapped "+what,TestReport.Status.PASS,"Opened "+(after.foreground().isEmpty()?"another app":after.foreground()),null);t.back();sleeper.accept(o.settleMs);return;}
  boolean changed=!after.signature().equals(sig)||!after.text(4000).equals(before.text(4000))||checkedState(after)!=checkedState(before);
  if(changed)r.step("Tapped "+what,TestReport.Status.PASS,after.signature().equals(sig)?"Screen updated":"Opened a new screen",null);
  else{r.step("Tapped "+what,TestReport.Status.WARN,"No visible change on screen",null);TestReport.Issue i=r.issue("minor","unresponsive","No visible response: "+n.label()+" on "+screen,"Tapping the "+n.kind()+" at "+n.where()+" changed nothing on screen (it may show a short message, work in the background, or not be wired up). Check that it does something.");if(i.screen.isEmpty())i.screen=screen;}}
 private static int checkedState(UiTree t){int h=0;for(UiTree.Node n:t.all)if(n.checkable)h=h*31+(n.checked?1:0);return h;}
 private static String sample(UiTree.Node n){String k=(n.resId+" "+n.hint+" "+n.text+" "+n.desc).toLowerCase(Locale.ROOT);if(n.password||k.contains("pass"))return "Test1234!";if(k.contains("mail"))return "tester@example.com";if(k.contains("phone")||k.contains("mobile")||k.contains("tel"))return "5551234567";
  if(k.contains("age")||k.contains("amount")||k.contains("number")||k.contains("qty")||k.contains("quantity")||k.contains("price")||k.contains("count"))return "42";if(k.contains("url")||k.contains("website")||k.contains("link"))return "https://example.com";if(k.contains("name"))return "Test User";if(k.contains("search"))return "test";return "Hello test 123";}
 private void goBack(String sig)throws IOException{String screen=screenNames.get(sig);say("Going back from "+screen);t.back();r.actions++;sleeper.accept(o.settleMs);if(checkCrash("going back from "+screen)){relaunch();return;}
  UiTree after=t.screen();if(after==null)return;if(!after.foreground().equals(o.pkg)){TestReport.Issue i=r.issue("minor","navigation","Back closes the app from "+screen,"Pressing Back on "+screen+" (not the first screen) left the app instead of returning to the previous screen.");if(i.screen.isEmpty())i.screen=screen;r.step("Back from "+screen,TestReport.Status.WARN,"Left the app",null);relaunch();return;}
  if(after.signature().equals(sig)){t.back();r.actions++;sleeper.accept(o.settleMs);UiTree again=t.screen();if(again!=null&&again.foreground().equals(o.pkg)&&again.signature().equals(sig)){TestReport.Issue i=r.issue("major","navigation","Stuck on "+screen,"Back does not leave "+screen+" and every control on it was tried: users cannot get out of this screen.");if(i.screen.isEmpty())i.screen=screen;r.step("Back from "+screen,TestReport.Status.FAIL,"Back did nothing",null);relaunch();}return;}
  r.step("Back from "+screen,TestReport.Status.PASS,"",null);}
 private void relaunch()throws IOException{say("Restarting the app");if(t.shell.fullAccess())t.stop(o.pkg);t.launch(o.pkg);r.actions++;sleeper.accept(o.settleMs*2);String pid=t.pid(o.pkg);if(!pid.isEmpty())pids.add(pid);checkCrash("restart");}
 /** Taps "Allow"-style buttons on Android permission dialogs so testing can continue. */
 private boolean allowPermission(UiTree tree)throws IOException{for(UiTree.Node n:tree.actionable()){String l=n.label().toLowerCase(Locale.ROOT);if(n.resId.endsWith("permission_allow_button")||n.resId.endsWith("permission_allow_foreground_only_button")||l.equals("allow")||l.startsWith("while using")||l.equals("only this time")){t.tap(n.cx(),n.cy());r.actions++;r.step("Allowed a permission request",TestReport.Status.PASS,n.label(),null);sleeper.accept(o.settleMs);return true;}}return false;}

 /** Looks for new crashes and ANRs of the app in the logs; records each once (with screenshot, log and source lines). */
 private boolean checkCrash(String during)throws IOException{if(!t.shell.fullAccess())return checkCrashDialog(during);String log=t.logs();boolean found=false;for(DeviceDiagnostics.Crash c:DeviceDiagnostics.crashes(log,o.pkg)){String key=c.kind+"|"+c.exception+"|"+(c.frames.isEmpty()?c.message:c.frames.get(0));if(!crashKeys.add(key))continue;found=true;
   String shot=shoot("crash");TestReport.Issue i=r.issue("critical",c.kind.equals("anr")?"anr":"crash",c.title(),"Happened while "+during+(last!=null&&screenNames.containsKey(last.signature())?" on "+screenNames.get(last.signature()):"")+".");i.log=PhasedTeam.cut(c.raw.toString(),6000);i.screenshot=shot==null?"":shot;if(last!=null)i.screen=screenNames.getOrDefault(last.signature(),"");
   i.sources.addAll(DeviceDiagnostics.sourceLocations(c,o.pkg,o.projectFiles));if(i.sources.isEmpty())for(String f:c.appFrames(o.pkg)){i.sources.add(f);if(i.sources.size()>=3)break;}
   r.step((c.kind.equals("anr")?"ANR":"Crash")+" while "+during,TestReport.Status.FAIL,c.title(),shot);say("Found: "+c.title());}
  if(found)save();return found;}
 private static final Pattern DIALOG=Pattern.compile("(?i)(keeps stopping|has stopped|stopped unexpectedly|isn.t responding|is not responding)");
 /** Without logs (accessibility mode): Android's crash / not-responding dialog is the evidence. */
 private boolean checkCrashDialog(String during)throws IOException{UiTree tree=t.screen();if(tree==null)return false;String hit=null;for(UiTree.Node n:tree.all){Matcher m=DIALOG.matcher(n.text);if(m.find()){hit=n.text.trim();break;}}if(hit==null)return false;boolean anr=hit.toLowerCase(Locale.ROOT).contains("respond");
  String key="dialog|"+hit;boolean fresh=crashKeys.add(key);String shot=fresh?shoot("crash"):null;if(fresh){TestReport.Issue i=r.issue("critical",anr?"anr":"crash",anr?"App not responding (ANR)":"App crashed: "+hit,"Android showed \""+hit+"\" while "+during+". Logs and the stack trace need Shizuku; with Shizuku the exact exception and source line are reported.");i.screenshot=shot==null?"":shot;if(last!=null)i.screen=screenNames.getOrDefault(last.signature(),"");r.step((anr?"ANR":"Crash")+" while "+during,TestReport.Status.FAIL,hit,shot);say("Found: "+hit);save();}
  for(UiTree.Node n:tree.actionable()){String l=n.label().toLowerCase(Locale.ROOT);if(l.equals("close app")||l.equals("close")||l.equals("ok")){t.tap(n.cx(),n.cy());break;}}return true;}
 private void stress()throws IOException{if(!t.shell.fullAccess()){r.step("Random stress test",TestReport.Status.WARN,"Needs Shizuku (monkey runs with shell rights)",null);return;}say("Random stress test ("+o.monkeyEvents+" events)");String outp=t.monkey(o.pkg,o.monkeyEvents,System.currentTimeMillis()%100000);r.actions+=o.monkeyEvents/10;boolean bad=outp.contains("// CRASH")||outp.contains("// NOT RESPONDING")||outp.contains("Monkey aborted");
  if(!checkCrash("random stress testing")&&!bad)r.step("Random stress test ("+o.monkeyEvents+" events)",TestReport.Status.PASS,"No crash or ANR",null);else if(bad&&!outp.contains("Events injected: "+o.monkeyEvents))r.step("Random stress test",TestReport.Status.FAIL,PhasedTeam.cut(outp.substring(Math.max(0,outp.length()-600)),600),null);}

 private void finish(String reason){String pkg=o.pkg;if(!reason.isEmpty()&&r.stopReason.isEmpty())r.stopReason=reason;
  if(!stopped.getAsBoolean()&&t.shell.fullAccess()){try{String pid=t.pid(pkg);if(!pid.isEmpty())pids.add(pid);DeviceDiagnostics.Perf p=t.perf(pkg,pid);if(p.pssKb>=0)r.metrics.put("Memory (PSS)",(p.pssKb/1024)+" MB"+(p.javaKb>=0?" (Java heap "+p.javaKb/1024+" MB, native "+Math.max(0,p.nativeKb)/1024+" MB)":""));if(p.cpuPct>=0)r.metrics.put("CPU at end",String.format(Locale.ROOT,"%.0f%%",p.cpuPct));
    if(p.frames>=0){r.metrics.put("Frames rendered",p.frames+", janky "+Math.max(0,p.janky)+String.format(Locale.ROOT," (%.1f%%)",Math.max(0,p.jankPct))+(p.p50>=0?", 50th "+p.p50+" ms":"")+(p.p90>=0?", 90th "+p.p90+" ms":"")+(p.p99>=0?", 99th "+p.p99+" ms":""));if(p.frames>=60&&p.jankPct>=20)r.issue("minor","performance","Janky rendering: "+String.format(Locale.ROOT,"%.0f%%",p.jankPct)+" of frames slow",p.janky+" of "+p.frames+" frames missed their deadline (90th percentile "+p.p90+" ms). Look for heavy work on the main thread or overdraw.");}
    if(p.pssKb>=500*1024)r.issue("minor","performance","High memory use: "+(p.pssKb/1024)+" MB","The app used "+(p.pssKb/1024)+" MB (PSS) during the test; check for leaks or large bitmaps.");if(p.cpuPct>=80)r.issue("minor","performance","High CPU at rest: "+String.format(Locale.ROOT,"%.0f%%",p.cpuPct),"CPU use stayed high after testing; something may be busy-looping.");
    String log=t.logs();List<String> errs=DeviceDiagnostics.errors(log,pids,25);if(!errs.isEmpty()){TestReport.Issue i=r.issue("info","error",errs.size()+" kinds of error log lines","The app logged errors while it was tested (not all are bugs):");i.log=String.join("\n",errs);}
    Files.createDirectories(new File(runDir,"logs").toPath());Files.write(new File(runDir,"logs/logcat.txt").toPath(),log.getBytes(StandardCharsets.UTF_8));}catch(IOException ignored){}}
  try{Files.createDirectories(new File(runDir,"logs").toPath());Files.write(new File(runDir,"logs/commands.txt").toPath(),String.join("\n",t.history()).getBytes(StandardCharsets.UTF_8));}catch(IOException ignored){}
  r.step("Explored "+screenNames.size()+" screen"+(screenNames.size()==1?"":"s")+" with "+r.actions+" actions",r.bugs()==0?TestReport.Status.PASS:TestReport.Status.WARN,r.stopReason,null);r.finished=System.currentTimeMillis();save();say("Finished: "+r.verdict());}
}
