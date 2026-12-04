package dev.vision.mobile;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * The same testing commands without Shizuku, answered by Android APIs and {@link VisionAccessibility}: screen layout,
 * taps, swipes, typing, Back/Home, screenshots (Android 11+), launching apps and reading package information. What
 * needs shell rights — installing, stopping or clearing other apps, reading their logs, process and performance data,
 * random stress tests — is reported as unavailable (non-zero exit), never faked. The engine then detects crashes from
 * Android's crash and "not responding" dialogs instead of logs.
 */
final class AccessibilityShell implements DeviceShell {
 private final Context c;private String lastDump="";
 AccessibilityShell(Context c){this.c=c.getApplicationContext();}
 @Override public String name(){return "Accessibility (limited: no logs, installs or performance data)";}
 @Override public boolean fullAccess(){return false;}
 private static Result ok(String s){return new Result(0,s.getBytes(StandardCharsets.UTF_8),"",false,1);}
 private static Result no(String why){return new Result(1,new byte[0],why+" needs Shizuku",false,1);}

 @Override public Result run(List<String> a,InputStream stdin,long timeoutMs)throws IOException{VisionAccessibility s=VisionAccessibility.get();PackageManager pm=c.getPackageManager();String cmd=a.get(0);
  try{switch(cmd){
   case "getprop":switch(a.size()>1?a.get(1):""){case "ro.product.manufacturer":return ok(Build.MANUFACTURER);case "ro.product.model":return ok(Build.MODEL);case "ro.build.version.release":return ok(Build.VERSION.RELEASE);case "ro.build.version.sdk":return ok(String.valueOf(Build.VERSION.SDK_INT));default:return ok("");}
   case "wm":return ok("Physical density: "+c.getResources().getDisplayMetrics().densityDpi);
   case "id":case "whoami":return ok("Vision accessibility service (no shell)");
   case "pm":switch(a.get(1)){
     case "path":try{ApplicationInfo ai=pm.getApplicationInfo(a.get(2),0);return ok("package:"+ai.sourceDir);}catch(PackageManager.NameNotFoundException e){return new Result(1,new byte[0],"not found",false,1);}
     case "list":{StringBuilder b=new StringBuilder();Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);Set<String> seen=new TreeSet<>();for(android.content.pm.ResolveInfo r:pm.queryIntentActivities(i,0)){String p=r.activityInfo.packageName;boolean system=(r.activityInfo.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0;if(a.contains("-3")&&system)continue;seen.add(p);}for(String p:seen)b.append("package:").append(p).append('\n');return ok(b.toString());}
     default:return no("pm "+a.get(1));}
   case "dumpsys":if(a.size()>2&&a.get(1).equals("package")){PackageInfo pi=pm.getPackageInfo(a.get(2),PackageManager.GET_PERMISSIONS);StringBuilder b=new StringBuilder("    versionCode="+(Build.VERSION.SDK_INT>=28?pi.getLongVersionCode():pi.versionCode)+" targetSdk="+pi.applicationInfo.targetSdkVersion+"\n    versionName="+pi.versionName+"\n    requested permissions:\n");if(pi.requestedPermissions!=null)for(String p:pi.requestedPermissions)b.append("      ").append(p).append('\n');return ok(b.append("    install permissions:\n").toString());}return no("dumpsys "+(a.size()>1?a.get(1):""));
   case "cmd":{Intent i=pm.getLaunchIntentForPackage(a.get(a.size()-1));if(i==null||i.getComponent()==null)return new Result(1,new byte[0],"no launcher activity",false,1);return ok(i.getComponent().flattenToShortString());}
   case "am":if(a.get(1).equals("start")){String comp=a.get(a.indexOf("-n")+1);Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(android.content.ComponentName.unflattenFromString(comp)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);c.startActivity(i);Thread.sleep(1500);return ok("Status: ok");}return no("am "+a.get(1));
   case "uiautomator":if(s==null)return no2();lastDump=s.dumpXml();return lastDump==null?new Result(1,new byte[0],"ERROR: no active window",false,1):ok("dumped");
   case "cat":return ok(lastDump==null?"":lastDump);
   case "screencap":{if(s==null)return no2();byte[] png=s.screenshot();return png==null?new Result(1,new byte[0],"screenshot needs Android 11 or Shizuku",false,1):new Result(0,png,"",false,1);}
   case "input":if(s==null)return no2();switch(a.get(1)){
     case "tap":return s.tap(Integer.parseInt(a.get(2)),Integer.parseInt(a.get(3)))?ok(""):new Result(1,new byte[0],"tap not delivered",false,1);
     case "swipe":return s.swipe(Integer.parseInt(a.get(2)),Integer.parseInt(a.get(3)),Integer.parseInt(a.get(4)),Integer.parseInt(a.get(5)),a.size()>6?Integer.parseInt(a.get(6)):300)?ok(""):new Result(1,new byte[0],"swipe not delivered",false,1);
     case "text":return s.type(a.get(2).replace("%s"," "))?ok(""):new Result(1,new byte[0],"no focused text field",false,1);
     case "keyevent":{String k=a.get(2);int g=k.equals("KEYCODE_BACK")||k.equals("4")||k.equals("111")?AccessibilityService.GLOBAL_ACTION_BACK:k.equals("KEYCODE_HOME")||k.equals("3")?AccessibilityService.GLOBAL_ACTION_HOME:-1;if(g<0)return no("key "+k);return s.global(g)?ok(""):new Result(1,new byte[0],"key not delivered",false,1);}
     default:return no("input "+a.get(1));}
   case "logcat":return a.contains("-c")?ok(""):new Result(0,new byte[0],"other apps' logs need Shizuku",false,1);
   default:return no(cmd);}}
  catch(PackageManager.NameNotFoundException e){return new Result(1,new byte[0],"package not found",false,1);}
  catch(InterruptedException e){throw new InterruptedIOException();}
  catch(RuntimeException e){return new Result(1,new byte[0],String.valueOf(e.getMessage()),false,1);}}
 private static Result no2(){return new Result(1,new byte[0],"Turn on \"Vision app tester\" in Accessibility settings",false,1);}
}
