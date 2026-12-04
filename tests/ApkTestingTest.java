package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Host tests for the APK testing engine against a simulated device (a small state machine standing in for a real app). */
public final class ApkTestingTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static boolean refused(ShellPolicy p,String line){try{p.check(ShellPolicy.split(line));return false;}catch(IOException e){return true;}}
 static ShellPolicy.Level level(ShellPolicy p,String line)throws IOException{return p.check(ShellPolicy.split(line)).level;}

 /** Simulated phone with one test app: home (Settings, Form, Crash, Do nothing, two overlapping buttons, unlabeled icon), settings (switch), form (email + Submit). */
 static final class FakeDevice implements DeviceShell{
  final String pkg="com.example.demo";boolean installed,running,dark,submitted;String screen="home",email="",ui="";int pid=1000,starts;final List<String> log=new ArrayList<>();final List<String> cmds=new ArrayList<>();long installedBytes;
  String node(String cls,String id,String text,String desc,boolean click,String bounds,String extra){return "<node index=\"0\" text=\""+text+"\" resource-id=\""+(id.isEmpty()?"":pkg+":id/"+id)+"\" class=\""+cls+"\" package=\""+pkg+"\" content-desc=\""+desc+"\" checkable=\""+extra.contains("checkable")+"\" checked=\""+extra.contains("checked=true")+"\" clickable=\""+click+"\" enabled=\"true\" focusable=\""+click+"\" focused=\"false\" scrollable=\""+extra.contains("scroll")+"\" long-clickable=\"false\" password=\"false\" selected=\"false\" bounds=\""+bounds+"\" />";}
  String xml(){if(!running)return "<?xml version='1.0' ?><hierarchy rotation=\"0\"><node index=\"0\" text=\"\" resource-id=\"\" class=\"android.widget.FrameLayout\" package=\"com.android.launcher3\" content-desc=\"\" clickable=\"false\" enabled=\"true\" bounds=\"[0,0][1080,2400]\"><node index=\"0\" text=\"Demo\" class=\"android.widget.TextView\" package=\"com.android.launcher3\" clickable=\"true\" enabled=\"true\" bounds=\"[100,100][300,300]\" /></node></hierarchy>";
   StringBuilder b=new StringBuilder("<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><hierarchy rotation=\"0\"><node index=\"0\" text=\"\" resource-id=\"\" class=\"android.widget.FrameLayout\" package=\""+pkg+"\" content-desc=\"\" checkable=\"false\" checked=\"false\" clickable=\"false\" enabled=\"true\" focusable=\"false\" focused=\"false\" scrollable=\"false\" long-clickable=\"false\" password=\"false\" selected=\"false\" bounds=\"[0,0][1080,2400]\">");
   switch(screen){
    case "home":b.append(node("android.widget.TextView","title","Demo home","",false,"[0,100][1080,200]","")).append(node("android.widget.Button","settings","Settings","",true,"[100,300][980,450]","")).append(node("android.widget.Button","form","Form","",true,"[100,500][980,650]",""))
     .append(node("android.widget.Button","crash","Crash me","",true,"[100,700][980,850]","")).append(node("android.widget.Button","noop","Do nothing","",true,"[100,900][980,1050]",""))
     .append(node("android.widget.Button","a","Left","",true,"[100,1100][600,1250]","")).append(node("android.widget.Button","b","Right","",true,"[400,1100][980,1250]",""))
     .append(node("android.widget.ImageButton","fab","","",true,"[900,2200][960,2260]",""));break;
    case "settings":b.append(node("android.widget.TextView","","Settings screen","",false,"[0,100][1080,200]","")).append(node("android.widget.Switch","dark","Dark mode","",true,"[100,300][980,450]","checkable"+(dark?" checked=true":"")));break;
    case "form":b.append(node("android.widget.EditText","email",email,"",true,"[100,300][980,450]","")).append(node("android.widget.Button","submit","Submit","",true,"[100,500][980,650]","")).append(submitted?node("android.widget.TextView","","Thanks "+email,"",false,"[100,700][980,800]",""):"");break;
    default:}
   return b.append("</node></hierarchy>").toString();}
  void crash(){log.add("12-04 10:00:00.100  "+pid+"  "+pid+" E AndroidRuntime: FATAL EXCEPTION: main");log.add("12-04 10:00:00.100  "+pid+"  "+pid+" E AndroidRuntime: Process: "+pkg+", PID: "+pid);
   log.add("12-04 10:00:00.100  "+pid+"  "+pid+" E AndroidRuntime: java.lang.IllegalStateException: Demo crash button");log.add("12-04 10:00:00.100  "+pid+"  "+pid+" E AndroidRuntime: \tat com.example.demo.MainActivity.onCrash(MainActivity.kt:42)");
   log.add("12-04 10:00:00.100  "+pid+"  "+pid+" E AndroidRuntime: \tat android.view.View.performClick(View.java:7448)");running=false;}
  boolean in(int x,int y,int l,int t,int r,int bo){return x>=l&&x<=r&&y>=t&&y<=bo;}
  public Result run(List<String> a,InputStream in,long timeout)throws IOException{cmds.add(String.join(" ",a));String c=a.get(0);String out="";int code=0;byte[] bytes=null;
   switch(c){
    case "getprop":out=Map.of("ro.product.manufacturer","Acme","ro.product.model","Phone 1","ro.build.version.release","14","ro.build.version.sdk","34").getOrDefault(a.get(1),"");break;
    case "wm":out="Physical density: 420";break;case "id":out="uid=2000(shell) gid=2000(shell)";break;
    case "pm":switch(a.get(1)){case "path":out=installed?"package:/data/app/~~x/"+pkg+"/base.apk":"";code=installed?0:1;break;case "list":out=installed?"package:"+pkg+"\npackage:com.other.app":"package:com.other.app";break;
      case "install":{byte[] d=in.readAllBytes();installedBytes=d.length;long want=Long.parseLong(a.get(a.indexOf("-S")+1));if(d.length==want&&d.length>4&&d[0]=='P'&&d[1]=='K'){installed=true;out="Success";}else{out="Failure [INSTALL_PARSE_FAILED_NOT_APK]";code=1;}break;}
      case "uninstall":installed=false;running=false;out="Success";break;case "clear":out="Success";break;default:}break;
    case "dumpsys":switch(a.get(1)){case "package":out="Packages:\n  Package ["+pkg+"]\n    versionCode=7 minSdk=26 targetSdk=34\n    versionName=1.2.0\n    requested permissions:\n      android.permission.INTERNET\n      android.permission.CAMERA\n    install permissions:";break;
      case "meminfo":out="** MEMINFO in pid "+pid+" ["+pkg+"] **\n App Summary\n       Java Heap:    12000\n     Native Heap:     8000\n           TOTAL PSS:    61440            TOTAL RSS:   99000";break;
      case "gfxinfo":out=a.contains("reset")?"":"Total frames rendered: 200\nJanky frames: 50 (25.00%)\n50th percentile: 9ms\n90th percentile: 22ms\n99th percentile: 48ms";break;default:}break;
    case "top":out="Tasks: 1 total\n  PID USER         PR  NI VIRT  RES  SHR S[%CPU] %MEM     TIME+ ARGS\n "+pid+" u0_a123      10 -10  14G 140M  90M S  3.3   2.0   0:02.10 "+pkg;break;
    case "am":if(a.get(1).equals("force-stop")){running=false;}else if(a.get(1).equals("start")){running=true;pid=1000+(++starts);screen="home";out="Status: ok\nLaunchState: COLD\nTotalTime: 412";}break;
    case "cmd":out="priority=0 preferredOrder=0\n"+pkg+"/.MainActivity";break;
    case "pidof":out=running?String.valueOf(pid):"";code=running?0:1;break;
    case "logcat":if(a.contains("-c"))log.clear();else out=String.join("\n",log);break;
    case "uiautomator":ui=xml();out="UI hierchary dumped to: /data/local/tmp/vision_ui.xml";break;
    case "cat":out=ui;break;
    case "screencap":bytes=new byte[]{(byte)0x89,'P','N','G',13,10,26,10,0,0,0,0};break;
    case "monkey":out="Events injected: "+a.get(a.size()-1);break;
    case "input":if(!running)break;switch(a.get(1)){
      case "keyevent":if(a.get(2).equals("KEYCODE_BACK")){if(screen.equals("home"))running=false;else screen="home";}break;
      case "text":email=a.get(2).replace("%s"," ");break;
      case "tap":{int x=Integer.parseInt(a.get(2)),y=Integer.parseInt(a.get(3));
       if(screen.equals("home")){if(in(x,y,100,300,980,450))screen="settings";else if(in(x,y,100,500,980,650))screen="form";else if(in(x,y,100,700,980,850))crash();}
       else if(screen.equals("settings")){if(in(x,y,100,300,980,450))dark=!dark;}else if(screen.equals("form")){if(in(x,y,100,500,980,650))submitted=true;}break;}
      default:}break;
    default:throw new IOException("fake device: unexpected "+a);}
   return new Result(code,bytes!=null?bytes:out.getBytes(StandardCharsets.UTF_8),"",false,5);}
  public String name(){return "fake device";}}

 public static void main(String[] args)throws Exception{
  // ---- command policy
  ShellPolicy p=new ShellPolicy();p.allow("com.example.demo");
  for(String bad:new String[]{"rm -rf /sdcard","reboot","sh -c id","su","settings put global x 1","pm uninstall dev.vision.mobile","pm clear moe.shizuku.privileged.api","am force-stop com.android.systemui","pm install /sdcard/x.apk","logcat","screencap /sdcard/x.png","cat /data/data/com.x/db","uiautomator dump /sdcard/x.xml","input keyevent KEYCODE_POWER","monkey -p com.other.app 100","setprop a b","dumpsys","pm uninstall --user 0 com.android.chrome"})ok(refused(p,bad),"refused: "+bad);
  for(String syn:new String[]{"pm list packages; reboot","logcat -d | grep x","echo $(id)","input text a>b","pm list packages && rm x","input text `id`"})ok(refused(p,syn),"shell syntax refused: "+syn);
  ok(level(p,"pm list packages -3")==ShellPolicy.Level.SAFE&&level(p,"input tap 10 20")==ShellPolicy.Level.SAFE&&level(p,"logcat -d -v threadtime")==ShellPolicy.Level.SAFE&&level(p,"dumpsys meminfo com.example.demo")==ShellPolicy.Level.SAFE,"safe commands");
  ok(level(p,"pm uninstall com.example.demo")==ShellPolicy.Level.TARGET&&level(p,"am force-stop com.example.demo")==ShellPolicy.Level.TARGET&&level(p,"monkey -p com.example.demo -v 100")==ShellPolicy.Level.TARGET,"target changes allowed");
  ok(level(p,"pm uninstall com.other.app")==ShellPolicy.Level.CONFIRM&&level(p,"pm clear com.other.app")==ShellPolicy.Level.CONFIRM&&level(p,"am start -n com.other.app/.Main")==ShellPolicy.Level.CONFIRM,"other apps need approval");
  ok(ShellPolicy.split("input text 'hello world'").equals(List.of("input","text","hello world")),"quoted word");
  boolean threw=false;try{p.allow("dev.vision.mobile");}catch(IOException e){threw=true;}ok(threw,"Vision cannot be a target");
  ok(p.check(List.of("pm","install","-r","-t","-g","-S","123")).timeoutMs>=60_000,"install has a longer timeout");

  // ---- layout parsing and checks
  FakeDevice dev=new FakeDevice();dev.running=true;UiTree home=UiTree.parse(dev.xml());
  ok(home!=null&&home.foreground().equals("com.example.demo")&&home.actionable().size()==7,"parse: "+(home==null?"null":home.actionable().size()));
  List<UiTree.Finding> f=home.inspect(420);StringBuilder ft=new StringBuilder();for(UiTree.Finding x:f)ft.append(x.title).append('\n');
  ok(ft.toString().contains("Overlapping controls: Left and Right")&&ft.toString().contains("Button without a label")&&ft.toString().contains("Small touch target: fab"),"layout findings:\n"+ft);
  dev.screen="settings";UiTree st=UiTree.parse(dev.xml());ok(!st.signature().equals(home.signature())&&st.actionable().get(0).kind().equals("switch"),"signature and kinds");
  dev.dark=true;ok(UiTree.parse(dev.xml()).signature().equals(st.signature()),"signature ignores state and text");

  // ---- diagnostics
  dev.pid=4242;dev.crash();List<DeviceDiagnostics.Crash> cr=DeviceDiagnostics.crashes(String.join("\n",dev.log),"com.example.demo");
  ok(cr.size()==1&&cr.get(0).exception.equals("java.lang.IllegalStateException")&&cr.get(0).message.equals("Demo crash button")&&cr.get(0).frames.size()==2&&cr.get(0).pid.equals("4242"),"java crash parsed");
  ok(DeviceDiagnostics.sourceLocations(cr.get(0),"com.example.demo",List.of("README.md","app/src/main/java/com/example/demo/MainActivity.kt","other/MainActivity.kt")).equals(List.of("app/src/main/java/com/example/demo/MainActivity.kt:42")),"crash mapped to source");
  String anr="12-04 10:00:01.000  1500  1600 E ActivityManager: ANR in com.example.demo (com.example.demo/.MainActivity)\n12-04 10:00:01.000  1500  1600 E ActivityManager: PID: 4242\n12-04 10:00:01.000  1500  1600 E ActivityManager: Reason: Input dispatching timed out\n"
   +"12-04 10:00:02.000  4300  4300 F libc    : Fatal signal 11 (SIGSEGV), code 1, fault addr 0x0 in tid 4300 (RenderThread), pid 4300 (com.example.demo)\n12-04 10:00:02.100  4400  4400 F DEBUG   : #00 pc 0001234  /data/app/lib/arm64/libdemo.so (crashy+12)";
  List<DeviceDiagnostics.Crash> more=DeviceDiagnostics.crashes(anr,"com.example.demo");ok(more.size()==2&&more.get(0).kind.equals("anr")&&more.get(0).message.equals("Input dispatching timed out")&&more.get(1).kind.equals("native")&&more.get(1).frames.size()==1,"ANR and native crash parsed");
  DeviceDiagnostics.Perf perf=new DeviceDiagnostics.Perf();dev.pid=7;DeviceDiagnostics.meminfo(dev.run(List.of("dumpsys","meminfo","x"),null,1).text(),perf);DeviceDiagnostics.gfxinfo(dev.run(List.of("dumpsys","gfxinfo","x"),null,1).text(),perf);DeviceDiagnostics.top(dev.run(List.of("top"),null,1).text(),"7",perf);
  ok(perf.pssKb==61440&&perf.javaKb==12000&&perf.frames==200&&perf.jankPct==25.0&&perf.p90==22&&perf.cpuPct==3.3,"perf "+perf.summary());

  // ---- full run on the simulated device: install, launch, explore, crash, report
  FakeDevice d=new FakeDevice();File runDir=Files.createTempDirectory("run").toFile();List<String> prog=new ArrayList<>();
  DeviceTools tools=new DeviceTools(d,p,null,null,null);File apk=new File(runDir,"demo.apk");Files.write(apk.toPath(),new byte[]{'P','K',3,4,1,2,3});
  ok(tools.install(apk).contains("Success")&&d.installed&&d.installedBytes==7,"installed by streaming the APK");
  TestReport rep=new TestReport();rep.mode="Source + APK";AppExplorer.Options o=new AppExplorer.Options();o.pkg="com.example.demo";o.monkeyEvents=50;o.projectFiles=List.of("app/src/main/java/com/example/demo/MainActivity.kt");
  new AppExplorer(tools,rep,runDir,o,prog::add,ms->{},null).run();
  ok(rep.screens.size()==3&&rep.version.equals("1.2.0 (7)")&&rep.device.contains("Android 14"),"explored screens "+rep.screens+" "+rep.version);
  Map<String,TestReport.Issue> byKind=new HashMap<>();for(TestReport.Issue i:rep.issues)byKind.putIfAbsent(i.kind,i);
  TestReport.Issue crash=byKind.get("crash");ok(crash!=null&&crash.severity.equals("critical")&&crash.title.contains("IllegalStateException")&&crash.sources.contains("app/src/main/java/com/example/demo/MainActivity.kt:42")&&crash.log.contains("FATAL EXCEPTION")&&crash.detail.contains("Crash me"),"crash issue "+(crash==null?"none":crash.title+" "+crash.sources));
  ok(byKind.containsKey("layout")&&byKind.containsKey("accessibility")&&byKind.get("unresponsive")!=null&&byKind.get("unresponsive").title.contains("Do nothing"),"layout/accessibility/unresponsive "+byKind.keySet());
  ok(byKind.get("performance")!=null&&byKind.get("performance").title.contains("Janky")&&rep.metrics.get("Memory (PSS)").startsWith("60 MB")&&rep.metrics.get("CPU at end").equals("3%"),"performance "+rep.metrics);
  String steps=rep.markdown();ok(steps.contains("Typed into field")&&steps.contains("tester@example.com")&&steps.contains("Tapped switch \"Dark mode\"")&&steps.contains("Random stress test (50 events) | No crash"),"steps:\n"+steps);
  ok(!d.cmds.contains("pm uninstall com.example.demo")&&d.cmds.stream().noneMatch(x->x.startsWith("rm")),"no destructive commands during a test");
  ok(rep.verdict().startsWith("FAILED")&&rep.count(TestReport.Status.FAIL)>=1&&rep.count(TestReport.Status.PASS)>=5,"verdict "+rep.verdict());
  TestReport back=TestReport.load(runDir);ok(back.issues.size()==rep.issues.size()&&back.steps.size()==rep.steps.size()&&back.issues.get(0).sources.equals(rep.issues.get(0).sources),"report saved and reloaded");
  ByteArrayOutputStream z=new ByteArrayOutputStream();rep.zip(runDir,z);Set<String> names=new HashSet<>();try(ZipInputStream zi=new ZipInputStream(new ByteArrayInputStream(z.toByteArray()))){for(ZipEntry e;(e=zi.getNextEntry())!=null;)names.add(e.getName());}
  ok(names.contains("report.html")&&names.contains("report.md")&&names.contains("logs/logcat.txt")&&names.contains("logs/commands.txt")&&names.stream().anyMatch(n->n.startsWith("screenshots/")&&n.endsWith(".png")),"zip "+names);
  ok(rep.html().contains("<img src=\"screenshots/")&&!rep.html().contains("<script"),"html report");
  // ---- emergency stop: ends the run at the next command and stops the app
  FakeDevice d2=new FakeDevice();d2.installed=true;int[] n={0};DeviceTools t2=new DeviceTools(d2,p,null,()->++n[0]>25,null);TestReport r2=new TestReport();File run2=Files.createTempDirectory("run2").toFile();
  new AppExplorer(t2,r2,run2,o,null,ms->{},()->n[0]>25).run();ok(r2.stopReason.contains("emergency stop")&&!d2.running&&d2.cmds.get(d2.cmds.size()-1).equals("am force-stop com.example.demo"),"emergency stop "+r2.stopReason);
  // ---- approval for other apps
  List<String> asked=new ArrayList<>();DeviceTools t3=new DeviceTools(d,p,w->{asked.add(w);return false;},null,null);threw=false;try{t3.uninstall("com.other.app");}catch(IOException e){threw=e.getMessage().startsWith("Not approved");}ok(threw&&asked.size()==1&&asked.get(0).contains("uninstall com.other.app"),"other app needs approval");
  System.out.println("ApkTestingTest passed "+checks);
 }
}
