package dev.vision.mobile;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/**
 * APK-only inspection, without running the app: the archive's contents (dex files, native ABIs, size, v1 signature files)
 * plus manifest facts the app reads with PackageManager (package, versions, SDK levels, debuggable, cleartext traffic,
 * backup, permissions, exported components). Turns them into report findings (e.g. no 64-bit library, old target SDK,
 * debuggable build, cleartext allowed, dangerous permissions). Android-free; the manifest fields are filled by the app.
 */
final class ApkInspector {
 static final class Info{String pkg="",versionName="",label="";long versionCode,size;int minSdk,targetSdk,dexFiles,activities,exported;boolean debuggable,cleartext,allowBackup,v1Signed,hasManifest;
  final Set<String> abis=new TreeSet<>();final List<String> permissions=new ArrayList<>();final List<String> exportedNames=new ArrayList<>();}
 private static final Set<String> DANGEROUS=new HashSet<>(Arrays.asList("android.permission.READ_SMS","android.permission.SEND_SMS","android.permission.RECEIVE_SMS","android.permission.READ_CALL_LOG","android.permission.WRITE_CALL_LOG","android.permission.READ_CONTACTS","android.permission.ACCESS_FINE_LOCATION","android.permission.ACCESS_BACKGROUND_LOCATION","android.permission.RECORD_AUDIO","android.permission.CAMERA","android.permission.READ_EXTERNAL_STORAGE","android.permission.WRITE_EXTERNAL_STORAGE","android.permission.MANAGE_EXTERNAL_STORAGE","android.permission.SYSTEM_ALERT_WINDOW","android.permission.REQUEST_INSTALL_PACKAGES","android.permission.QUERY_ALL_PACKAGES","android.permission.READ_PHONE_STATE","android.permission.BODY_SENSORS","android.permission.POST_NOTIFICATIONS","android.permission.READ_MEDIA_IMAGES","android.permission.READ_MEDIA_VIDEO"));

 /** Reads the archive (not the manifest): dex count, native ABIs, v1 signature, size. Throws if it is not an APK. */
 static Info scan(File apk)throws IOException{Info i=new Info();i.size=apk.length();try(ZipFile z=new ZipFile(apk)){Enumeration<? extends ZipEntry> e=z.entries();
   while(e.hasMoreElements()){String n=e.nextElement().getName();if(n.equals("AndroidManifest.xml"))i.hasManifest=true;else if(n.matches("classes\\d*\\.dex"))i.dexFiles++;else if(n.startsWith("lib/")&&n.endsWith(".so")){String[] p=n.split("/");if(p.length>=3)i.abis.add(p[1]);}else if(n.matches("META-INF/[^/]+\\.(RSA|DSA|EC)"))i.v1Signed=true;}}
  catch(ZipException ex){throw new IOException("Not an APK (not a zip archive)");}if(!i.hasManifest)throw new IOException("Not an APK (no AndroidManifest.xml)");return i;}

 /** Findings for the report: {severity, kind, title, detail}. */
 static List<String[]> findings(Info i){List<String[]> f=new ArrayList<>();
  if(!i.abis.isEmpty()&&!i.abis.contains("arm64-v8a")&&!i.abis.contains("x86_64"))f.add(new String[]{"major","static","No 64-bit native library","Native code is only for "+i.abis+"; 64-bit-only phones cannot install it and Google Play requires 64-bit."});
  if(i.targetSdk>0&&i.targetSdk<34)f.add(new String[]{"minor","static","Old target SDK ("+i.targetSdk+")","The app targets API "+i.targetSdk+"; Android 14 is API 34. Newer behaviour (permissions, background limits) is not applied, and Google Play requires a recent target."});
  if(i.debuggable)f.add(new String[]{"minor","static","Debuggable build","android:debuggable is true. Fine for testing; a release build should not be debuggable."});
  if(i.cleartext)f.add(new String[]{"minor","static","Cleartext (http) traffic allowed","The app may send unencrypted network traffic. Use https or restrict cleartext in the network security config."});
  if(i.allowBackup)f.add(new String[]{"info","static","App data can be backed up","android:allowBackup is true; app data may be copied to backups. Exclude sensitive files if any."});
  List<String> d=new ArrayList<>();for(String p:i.permissions)if(DANGEROUS.contains(p))d.add(p.substring(p.lastIndexOf('.')+1));if(!d.isEmpty())f.add(new String[]{"info","static","Sensitive permissions requested ("+d.size()+")",String.join(", ",d)+". Check each is needed and explained to users."});
  if(i.exported>0)f.add(new String[]{"info","static",i.exported+" exported component"+(i.exported==1?"":"s"),"Other apps can start: "+String.join(", ",i.exportedNames.subList(0,Math.min(10,i.exportedNames.size())))+(i.exportedNames.size()>10?" …":"")+". Make sure each checks its input."});
  if(i.size>150_000_000L)f.add(new String[]{"minor","static","Large APK ("+(i.size/1_000_000)+" MB)","Consider App Bundles, resource shrinking or splitting native libraries."});
  return f;}
 static Map<String,String> facts(Info i){Map<String,String> m=new LinkedHashMap<>();m.put("Package",i.pkg);m.put("Version",i.versionName+" ("+i.versionCode+")");m.put("SDK","min "+i.minSdk+" • target "+i.targetSdk);m.put("Size",String.format(Locale.ROOT,"%.1f MB",i.size/1e6));m.put("Code",i.dexFiles+" dex file"+(i.dexFiles==1?"":"s")+(i.abis.isEmpty()?", no native code":", native: "+String.join(", ",i.abis)));
  m.put("Components",i.activities+" activities, "+i.exported+" exported");m.put("Permissions",i.permissions.isEmpty()?"none":String.valueOf(i.permissions.size()));return m;}
}
