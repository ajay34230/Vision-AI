package dev.vision.mobile;

import java.io.*;
import java.util.*;
import java.util.regex.*;

/**
 * Decides which device commands the testing engine (and the owner's console) may run with shell privileges.
 * Commands are argument lists, never shell text: a typed line is split into words and shell syntax is refused.
 * Only a fixed set of read-only, input and app-lifecycle commands is known; anything else is refused. Commands that
 * change an app (uninstall, clear data, stop, grant) run without asking only for the allow-listed target packages; for
 * any other package they need the owner's approval, even with autopilot. Vision itself, Shizuku and core system
 * packages can never be uninstalled, cleared or stopped. Android-free.
 */
final class ShellPolicy {
 enum Level{SAFE,TARGET,CONFIRM}
 static final class Verdict{final Level level;final String reason;final long timeoutMs;Verdict(Level l,String r,long t){level=l;reason=r;timeoutMs=t;}}
 static final String TMP="/data/local/tmp/vision_";
 static final Set<String> PROTECTED=new HashSet<>(Arrays.asList("dev.vision.mobile","moe.shizuku.privileged.api","android","com.android.systemui","com.android.settings","com.android.shell","com.android.phone","com.android.vending","com.google.android.gms","com.google.android.gsf","com.android.providers.settings","com.android.packageinstaller","com.google.android.packageinstaller","com.android.permissioncontroller","com.google.android.permissioncontroller"));
 private static final Pattern PKG=Pattern.compile("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+"),COMPONENT=Pattern.compile("([a-zA-Z][a-zA-Z0-9_.]*)/([a-zA-Z0-9_.$]+)"),INT=Pattern.compile("-?\\d{1,9}"),
  PERM=Pattern.compile("[a-zA-Z][a-zA-Z0-9_.]*\\.[A-Z0-9_]+"),KEY=Pattern.compile("(KEYCODE_[A-Z0-9_]+|\\d{1,3})");
 private final Set<String> targets=new LinkedHashSet<>();
 synchronized void allow(String pkg)throws IOException{if(!PKG.matcher(pkg).matches())throw new IOException("Not a package name: "+pkg);if(PROTECTED.contains(pkg))throw new IOException(pkg+" is protected and cannot be a test target");targets.add(pkg);}
 synchronized void clearTargets(){targets.clear();}
 synchronized Set<String> targets(){return new LinkedHashSet<>(targets);}
 synchronized boolean isTarget(String pkg){return targets.contains(pkg);}

 /** Splits a typed command line into words (simple quotes allowed); refuses shell syntax. */
 static List<String> split(String line)throws IOException{if(line==null||line.trim().isEmpty())throw new IOException("Empty command");if(line.length()>4000)throw new IOException("Command too long");
  for(char c:line.toCharArray())if("|;&><`$\\\n\r\0(){}*?".indexOf(c)>=0)throw new IOException("Shell syntax is not allowed ('"+(c=='\n'?"newline":String.valueOf(c))+"'): commands run without a shell");
  List<String> out=new ArrayList<>();StringBuilder w=new StringBuilder();char quote=0;boolean has=false;
  for(char c:line.trim().toCharArray()){if(quote!=0){if(c==quote)quote=0;else w.append(c);continue;}if(c=='"'||c=='\''){quote=c;has=true;continue;}if(Character.isWhitespace(c)){if(has||w.length()>0){out.add(w.toString());w.setLength(0);has=false;}continue;}w.append(c);}
  if(quote!=0)throw new IOException("Unclosed quote");if(has||w.length()>0)out.add(w.toString());return out;}

 /** Validates a command; throws with the reason when it is not allowed. */
 Verdict check(List<String> argv)throws IOException{if(argv==null||argv.isEmpty())throw new IOException("Empty command");if(argv.size()>64)throw new IOException("Too many arguments");
  for(String a:argv)if(a.length()>4096||a.indexOf('\0')>=0||a.indexOf('\n')>=0)throw new IOException("Invalid argument");
  String c=argv.get(0);List<String> a=argv.subList(1,argv.size());
  switch(c){
   case "pm":return pm(a);
   case "cmd":if(a.size()>=2&&a.get(0).equals("package")&&a.get(1).equals("resolve-activity")&&a.size()<=5){pkgArg(a.get(a.size()-1));return safe("resolve the launch screen",20_000);}throw refuse(argv);
   case "am":return am(a);
   case "monkey":{int p=a.indexOf("-p");if(p<0||p+1>=a.size())throw new IOException("monkey must name the target with -p");String pkg=pkgArg(a.get(p+1));need(pkg,"random testing");
    for(String x:a)if(!(x.startsWith("-")||INT.matcher(x).matches()||x.equals(pkg)||x.equals("android.intent.category.LAUNCHER")))throw new IOException("Unsupported monkey option: "+x);if(a.contains("--pkg-blacklist-file")||a.contains("-f"))throw refuse(argv);return new Verdict(Level.TARGET,"random taps in "+pkg,15*60_000);}
   case "input":return input(a);
   case "screencap":if(a.equals(Collections.singletonList("-p")))return safe("screenshot",20_000);throw new IOException("Only 'screencap -p' (to the app) is allowed");
   case "uiautomator":if(a.size()==2&&a.get(0).equals("dump")&&a.get(1).equals(TMP+"ui.xml"))return safe("read the screen layout",30_000);throw new IOException("Only 'uiautomator dump "+TMP+"ui.xml' is allowed");
   case "cat":case "rm":if(a.size()==1&&a.get(0).startsWith(TMP)&&a.get(0).matches("/data/local/tmp/vision_[a-z0-9_]{1,40}\\.(xml|txt|png)"))return safe(c.equals("cat")?"read a Vision temp file":"remove a Vision temp file",15_000);throw new IOException(c+" is limited to Vision's temp files ("+TMP+"…)");
   case "logcat":for(String x:a)if(!(x.matches("-[dcv]|-b|-t|-T|--pid|-s|-e|--format")||x.matches("[a-z,]{1,40}")||INT.matcher(x).matches()||x.matches("threadtime|brief|time|long")||x.matches("[A-Za-z0-9_.*:]{1,80}")))throw new IOException("Unsupported logcat option: "+x);
    if(a.contains("-c"))return new Verdict(Level.SAFE,"clear the log buffers",15_000);if(!a.contains("-d")&&!a.contains("-t"))throw new IOException("logcat must use -d or -t (a dump), not a live stream");return safe("read logs",30_000);
   case "dumpsys":if(a.isEmpty())throw new IOException("Name a dumpsys service");switch(a.get(0)){case "meminfo":case "gfxinfo":case "cpuinfo":case "activity":case "window":case "package":case "battery":case "display":case "input":
     for(String x:a.subList(1,a.size()))if(!(x.matches("[a-zA-Z0-9_.\\-]{1,80}")))throw new IOException("Unsupported dumpsys argument: "+x);if(a.get(0).equals("gfxinfo")&&a.contains("reset"))return new Verdict(Level.SAFE,"reset frame statistics",15_000);return safe("read "+a.get(0),30_000);default:throw new IOException("dumpsys "+a.get(0)+" is not allowed");}
   case "top":for(String x:a)if(!(x.matches("-[bnpqo]|-m|-d")||INT.matcher(x).matches()||x.matches("[A-Z%,]{1,40}")))throw new IOException("Unsupported top option: "+x);return safe("read CPU use",20_000);
   case "pidof":if(a.size()==1){pkgArg(a.get(0));return safe("find a process",10_000);}throw refuse(argv);
   case "getprop":if(a.size()<=1&&(a.isEmpty()||a.get(0).matches("[a-z0-9_.]{1,90}")))return safe("read a system property",10_000);throw refuse(argv);
   case "wm":if(a.size()==1&&(a.get(0).equals("size")||a.get(0).equals("density")))return safe("read the screen size",10_000);throw new IOException("Only 'wm size' and 'wm density' (read) are allowed");
   case "id":case "whoami":if(a.isEmpty())return safe("check the shell identity",5_000);throw refuse(argv);
   default:throw refuse(argv);}}

 private Verdict pm(List<String> a)throws IOException{if(a.isEmpty())throw new IOException("pm needs a subcommand");List<String> r=a.subList(1,a.size());
  switch(a.get(0)){
   case "list":if(r.size()>=1&&r.get(0).equals("packages")){for(String x:r.subList(1,r.size()))if(!x.matches("-[3sfdeU]"))throw new IOException("Unsupported option: "+x);return safe("list installed apps",30_000);}throw new IOException("Only 'pm list packages' is allowed");
   case "path":if(r.size()==1){pkgArg(r.get(0));return safe("find an app's files",10_000);}break;
   case "install":{boolean size=false;for(int i=0;i<r.size();i++){String x=r.get(i);if(x.equals("-S")){if(i+1>=r.size()||!r.get(i+1).matches("\\d{1,12}"))throw new IOException("-S needs the APK size");size=true;i++;}else if(!x.matches("-[rtdg]|--bypass-low-target-sdk-block"))throw new IOException("Unsupported install option: "+x);}
    if(!size)throw new IOException("Install reads the APK from Vision (-S size); file paths are not accepted");return new Verdict(Level.TARGET,"install an APK",180_000);}
   case "uninstall":{List<String> p=new ArrayList<>();for(String x:r)if(x.equals("-k"))continue;else p.add(x);if(p.size()!=1)break;String pkg=pkgArg(p.get(0));return change(pkg,"uninstall "+pkg,60_000);}
   case "clear":if(r.size()==1){String pkg=pkgArg(r.get(0));return change(pkg,"clear all data of "+pkg,60_000);}break;
   case "grant":case "revoke":if(r.size()==2&&PERM.matcher(r.get(1)).matches()){String pkg=pkgArg(r.get(0));return change(pkg,a.get(0)+" "+r.get(1)+" for "+pkg,15_000);}break;
   default:}
  throw new IOException("pm "+a.get(0)+" is not allowed");}
 private Verdict am(List<String> a)throws IOException{if(a.isEmpty())throw new IOException("am needs a subcommand");List<String> r=a.subList(1,a.size());
  switch(a.get(0)){
   case "start":{String comp=null;for(int i=0;i<r.size();i++){String x=r.get(i);if(x.equals("-n")&&i+1<r.size()){comp=r.get(++i);}else if(!x.matches("-[WS]|--activity-clear-task"))throw new IOException("Unsupported am start option: "+x);}
    if(comp==null)throw new IOException("am start needs -n package/activity");Matcher m=COMPONENT.matcher(comp);if(!m.matches())throw new IOException("Not a component: "+comp);String pkg=pkgArg(m.group(1));return isTarget(pkg)?new Verdict(Level.TARGET,"open "+pkg,30_000):new Verdict(Level.CONFIRM,"open "+pkg+" (not a test target)",30_000);}
   case "force-stop":case "kill":if(r.size()==1){String pkg=pkgArg(r.get(0));return change(pkg,"stop "+pkg,15_000);}break;
   case "instrument":{String runner=r.isEmpty()?"":r.get(r.size()-1);Matcher m=COMPONENT.matcher(runner);if(!m.matches())throw new IOException("am instrument needs package/runner last");String pkg=pkgArg(m.group(1));need(pkg,"instrumented tests");
    for(int i=0;i<r.size()-1;i++){String x=r.get(i);if(x.equals("-e")&&i+2<r.size()-1&&r.get(i+1).matches("[a-zA-Z_]{1,40}")&&r.get(i+2).matches("[A-Za-z0-9_.#,$]{1,300}")){i+=2;continue;}if(!x.matches("-[wr]"))throw new IOException("Unsupported instrument option: "+x);}return new Verdict(Level.TARGET,"run instrumented tests of "+pkg,30*60_000);}
   default:}
  throw new IOException("am "+a.get(0)+" is not allowed");}
 private Verdict input(List<String> a)throws IOException{if(a.isEmpty())throw new IOException("input needs an action");List<String> r=a.subList(1,a.size());
  switch(a.get(0)){
   case "tap":if(r.size()==2&&ints(r))return safe("tap",10_000);break;
   case "swipe":if((r.size()==4||r.size()==5)&&ints(r))return safe("swipe",15_000);break;
   case "keyevent":if(!r.isEmpty()&&r.size()<=3){for(String x:r)if(!KEY.matcher(x).matches())throw new IOException("Unknown key: "+x);if(r.contains("KEYCODE_POWER")||r.contains("26")||r.contains("KEYCODE_SLEEP"))throw new IOException("Power and sleep keys are not allowed");return safe("press a key",10_000);}break;
   case "text":if(r.size()==1&&r.get(0).length()<=500)return safe("type text",15_000);break;
   default:}
  throw new IOException("Unsupported input command");}
 private static boolean ints(List<String> r){for(String x:r)if(!INT.matcher(x).matches())return false;return true;}
 private static String pkgArg(String p)throws IOException{if(!PKG.matcher(p).matches())throw new IOException("Not a package name: "+p);return p;}
 private void need(String pkg,String what)throws IOException{if(!isTarget(pkg))throw new IOException(what+" is only allowed on test targets; add "+pkg+" as a target first");}
 /** Changes an app: free for targets, owner approval for others, never for protected packages. */
 private Verdict change(String pkg,String what,long t)throws IOException{if(PROTECTED.contains(pkg))throw new IOException(pkg+" is protected: Vision never does \""+what+"\"");return new Verdict(isTarget(pkg)?Level.TARGET:Level.CONFIRM,what,t);}
 private static Verdict safe(String r,long t){return new Verdict(Level.SAFE,r,t);}
 private static IOException refuse(List<String> argv){return new IOException("Not allowed: "+String.join(" ",argv.subList(0,Math.min(3,argv.size())))+" (only testing commands can run)");}
}
