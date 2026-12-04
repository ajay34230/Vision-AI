package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Host tests for APK-only inspection: archive scan (dex, ABIs, signature, not-an-APK) and the static findings. */
public final class ApkInspectorTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static File zip(File dir,String name,String... entries)throws IOException{File f=new File(dir,name);try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(f))){for(String e:entries){z.putNextEntry(new ZipEntry(e));z.write(new byte[]{1,2,3});z.closeEntry();}}return f;}
 static boolean has(List<String[]> f,String title){for(String[] x:f)if(x[2].startsWith(title))return true;return false;}
 public static void main(String[] a)throws Exception{File d=Files.createTempDirectory("apkinspect").toFile();
  File apk=zip(d,"a.apk","AndroidManifest.xml","classes.dex","classes2.dex","lib/armeabi-v7a/libx.so","lib/x86/libx.so","META-INF/CERT.RSA","res/a.png");
  ApkInspector.Info i=ApkInspector.scan(apk);ok(i.hasManifest,"manifest");ok(i.dexFiles==2,"two dex files");ok(i.abis.equals(new TreeSet<>(Arrays.asList("armeabi-v7a","x86"))),"abis "+i.abis);ok(i.v1Signed,"v1 signature");ok(i.size==apk.length(),"size");
  i.pkg="com.example";i.targetSdk=30;i.debuggable=true;i.cleartext=true;i.allowBackup=true;i.permissions.addAll(Arrays.asList("android.permission.INTERNET","android.permission.CAMERA","android.permission.READ_SMS"));i.exported=2;i.exportedNames.addAll(Arrays.asList(".Main",".Share"));
  List<String[]> f=ApkInspector.findings(i);ok(has(f,"No 64-bit"),"no 64-bit flagged");ok(has(f,"Old target SDK (30)"),"old target");ok(has(f,"Debuggable"),"debuggable");ok(has(f,"Cleartext"),"cleartext");ok(has(f,"App data can be backed up"),"backup");
  for(String[] x:f)if(x[2].startsWith("Sensitive"))ok(x[3].contains("CAMERA")&&x[3].contains("READ_SMS")&&!x[3].contains("INTERNET"),"only sensitive permissions listed");ok(has(f,"2 exported components"),"exported");
  for(String[] x:f)ok(Arrays.asList("critical","major","minor","info").contains(x[0])&&x[1].equals("static"),"severity/kind");
  ApkInspector.Info clean=ApkInspector.scan(zip(d,"b.apk","AndroidManifest.xml","classes.dex","lib/arm64-v8a/liby.so","lib/armeabi-v7a/liby.so"));clean.targetSdk=35;ok(ApkInspector.findings(clean).isEmpty(),"clean APK has no findings");
  ok(ApkInspector.findings(ApkInspector.scan(zip(d,"c.apk","AndroidManifest.xml","classes.dex"))).isEmpty(),"no native code is fine");
  Map<String,String> facts=ApkInspector.facts(i);ok(facts.get("Package").equals("com.example")&&facts.get("Code").contains("2 dex files")&&facts.get("Permissions").equals("3"),"facts "+facts);
  try{ApkInspector.scan(zip(d,"d.apk","classes.dex"));ok(false,"no manifest must fail");}catch(IOException e){ok(e.getMessage().contains("no AndroidManifest"),"no manifest message");}
  File txt=new File(d,"e.apk");Files.write(txt.toPath(),"not a zip".getBytes());try{ApkInspector.scan(txt);ok(false,"non-zip must fail");}catch(IOException e){ok(e.getMessage().contains("Not an APK"),"non-zip message");}
  System.out.println("ApkInspectorTest passed ("+checks+" checks)");}
}
