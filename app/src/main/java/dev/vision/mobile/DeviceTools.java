package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;

/**
 * Device operations for testing, each one a command checked by {@link ShellPolicy} before it runs: install from Vision's
 * own copy of an APK (streamed, no file paths), launch, stop, clear, uninstall, screenshots, screen layout, taps and
 * typing, logs and performance. Commands that need approval ask the {@link Approver}; the emergency stop ends the run at
 * the next command. Every command is logged. Android-free.
 */
final class DeviceTools {
 interface Approver{boolean approve(String what)throws InterruptedException;}
 final DeviceShell shell;final ShellPolicy policy;private final Approver approver;private final BooleanSupplier stopped;private final Consumer<String> log;
 private final List<String> history=Collections.synchronizedList(new ArrayList<>());
 DeviceTools(DeviceShell shell,ShellPolicy policy,Approver approver,BooleanSupplier stopped,Consumer<String> log){this.shell=shell;this.policy=policy;this.approver=approver;this.stopped=stopped==null?()->false:stopped;this.log=log==null?x->{}:log;}
 List<String> history(){synchronized(history){return new ArrayList<>(history);}}

 DeviceShell.Result run(String... argv)throws IOException{return run(Arrays.asList(argv),null,true);}
 /** Validates, asks when needed, runs. {@code checkStop=false} only for the cleanup after an emergency stop. */
 DeviceShell.Result run(List<String> argv,InputStream stdin,boolean checkStop)throws IOException{if(checkStop&&stopped.getAsBoolean())throw new InterruptedIOException("Stopped by you");
  ShellPolicy.Verdict v=policy.check(argv);if(v.level==ShellPolicy.Level.CONFIRM){boolean ok;try{ok=approver!=null&&approver.approve(v.reason+"\n\n$ "+String.join(" ",argv));}catch(InterruptedException e){throw new InterruptedIOException("Stopped");}if(!ok)throw new IOException("Not approved: "+v.reason);}
  DeviceShell.Result r=shell.run(argv,stdin,v.timeoutMs);String line="$ "+String.join(" ",argv)+"  → "+(r.timedOut?"timed out after "+v.timeoutMs/1000+" s":"exit "+r.code)+" ("+r.millis+" ms)";history.add(line);log.accept(line);return r;}

 // ---------- device ----------
 String prop(String k)throws IOException{return run("getprop",k).text().trim();}
 String deviceName()throws IOException{return prop("ro.product.manufacturer")+" "+prop("ro.product.model")+" • Android "+prop("ro.build.version.release")+" (API "+prop("ro.build.version.sdk")+")";}
 int density()throws IOException{String t=run("wm","density").text();int d=0;for(String l:t.split("\n")){String x=l.replaceAll("[^0-9]","");if(!x.isEmpty())d=Integer.parseInt(x.length()>4?x.substring(0,4):x);}return d;}
 String identity()throws IOException{return run("id").text().trim();}

 // ---------- apps ----------
 List<String> packages(boolean thirdParty)throws IOException{DeviceShell.Result r=thirdParty?run("pm","list","packages","-3"):run("pm","list","packages");List<String> out=new ArrayList<>();for(String l:r.text().split("\n"))if(l.startsWith("package:"))out.add(l.substring(8).trim());Collections.sort(out);return out;}
 boolean installed(String pkg)throws IOException{DeviceShell.Result r=run("pm","path",pkg);return r.ok()&&r.text().contains("package:");}
 /** Installs (or reinstalls, keeping data) an APK by streaming Vision's copy to the package manager; runtime permissions are granted for testing. */
 String install(File apk)throws IOException{if(!apk.isFile())throw new IOException("APK not found");try(InputStream in=new FileInputStream(apk)){DeviceShell.Result r=run(Arrays.asList("pm","install","-r","-t","-g","-S",String.valueOf(apk.length())),in,true);String t=(r.text()+" "+r.err).trim();if(!t.contains("Success"))throw new IOException("Install failed: "+(t.isEmpty()?"exit "+r.code:t));return t;}}
 void uninstall(String pkg)throws IOException{DeviceShell.Result r=run("pm","uninstall",pkg);if(!r.text().contains("Success"))throw new IOException("Uninstall failed: "+r.brief());}
 void clear(String pkg)throws IOException{run("pm","clear",pkg);}
 void stop(String pkg)throws IOException{run("am","force-stop",pkg);}
 void stopAfterEmergency(String pkg){try{run(Arrays.asList("am","force-stop",pkg),null,false);}catch(IOException ignored){}}
 String launchComponent(String pkg)throws IOException{String c=DeviceDiagnostics.launchComponent(run("cmd","package","resolve-activity","--brief",pkg).text());if(c==null)throw new IOException(pkg+" has no launcher screen");return c;}
 DeviceShell.Result launch(String pkg)throws IOException{return run("am","start","-W","-n",launchComponent(pkg));}
 String pid(String pkg)throws IOException{String t=run("pidof",pkg).text().trim();return t.isEmpty()?"":t.split("\\s+")[0];}
 Map<String,String> packageInfo(String pkg)throws IOException{return DeviceDiagnostics.packageInfo(run("dumpsys","package",pkg).text());}

 // ---------- screen ----------
 /** Current screen layout; retries while the app is busy (UI Automator needs an idle screen). Null if it cannot be read. */
 UiTree screen()throws IOException{String last="";for(int i=0;i<3;i++){DeviceShell.Result d=run("uiautomator","dump",ShellPolicy.TMP+"ui.xml");last=d.brief();if(d.ok()&&!d.text().contains("ERROR")){UiTree t=UiTree.parse(run("cat",ShellPolicy.TMP+"ui.xml").text());if(t!=null)return t;}}lastDumpError=last;return null;}
 String lastDumpError="";
 /** Saves a PNG screenshot; false if the screen could not be captured (e.g. a secure window). */
 boolean screenshot(File png)throws IOException{DeviceShell.Result r=run("screencap","-p");byte[] b=r.out;if(!r.ok()||b.length<8||(b[0]&0xff)!=0x89||b[1]!='P')return false;Files.createDirectories(png.getParentFile().toPath());Files.write(png.toPath(),b);return true;}
 void tap(int x,int y)throws IOException{run("input","tap",String.valueOf(x),String.valueOf(y));}
 void swipe(int x1,int y1,int x2,int y2,int ms)throws IOException{run("input","swipe",String.valueOf(x1),String.valueOf(y1),String.valueOf(x2),String.valueOf(y2),String.valueOf(ms));}
 /** Types text; "input text" treats a space as an argument break, so spaces are sent as %s and unsupported characters dropped. */
 void type(String text)throws IOException{String t=text.replaceAll("[^A-Za-z0-9@._+\\-! ]","").replace(" ","%s");if(!t.isEmpty())run("input","text",t);}
 void key(String code)throws IOException{run("input","keyevent",code);}
 void back()throws IOException{key("KEYCODE_BACK");}

 // ---------- logs and performance ----------
 void clearLogs()throws IOException{run("logcat","-c");}
 String logs()throws IOException{return run("logcat","-v","threadtime","-b","main,system,crash","-t","4000").text();}
 DeviceDiagnostics.Perf perf(String pkg,String pid)throws IOException{DeviceDiagnostics.Perf p=new DeviceDiagnostics.Perf();DeviceDiagnostics.meminfo(run("dumpsys","meminfo",pkg).text(),p);DeviceDiagnostics.gfxinfo(run("dumpsys","gfxinfo",pkg).text(),p);if(!pid.isEmpty())DeviceDiagnostics.top(run("top","-b","-n","1","-p",pid).text(),pid,p);return p;}
 void resetFrames(String pkg)throws IOException{run("dumpsys","gfxinfo",pkg,"reset");}
 String monkey(String pkg,int events,long seed)throws IOException{return run("monkey","-p",pkg,"-s",String.valueOf(seed),"--throttle","150","--pct-syskeys","0","--pct-appswitch","0","-v",String.valueOf(events)).text();}
 static String utf8(byte[] b){return new String(b,StandardCharsets.UTF_8);}
}
