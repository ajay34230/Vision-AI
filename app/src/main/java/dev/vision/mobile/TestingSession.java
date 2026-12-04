package dev.vision.mobile;

import android.app.PendingIntent;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Consumer;

/**
 * The Android side of the Testing page: picks the driver (Shizuku shell, else the accessibility service), keeps the
 * target allow-list, imports APKs, inspects them with PackageManager, installs them (through Shizuku, or Android's own
 * installer prompt without it), runs {@link AppExplorer} and keeps every run's folder (report, screenshots, logs) under
 * files/testing/runs. Nothing leaves the phone unless the user exports a report.
 */
final class TestingSession {
 final Context c;final ShellPolicy policy=new ShellPolicy();final File home,runs,apks;private ShizukuShell shizuku;
 private volatile boolean stop;private volatile Thread worker;private volatile TestReport current;private volatile File currentDir;
 private final LinkedList<String> log=new LinkedList<>();
 TestingSession(Context c){this.c=c.getApplicationContext();home=new File(this.c.getFilesDir(),"testing");runs=new File(home,"runs");apks=new File(home,"apks");runs.mkdirs();apks.mkdirs();}

 // ---------- driver ----------
 /** The best available driver, or null with no Shizuku access and no accessibility service. */
 synchronized DeviceShell shell(){if(ShizukuShell.status(c).ready()){if(shizuku==null){int v=1;try{v=(int)(Build.VERSION.SDK_INT>=28?c.getPackageManager().getPackageInfo(c.getPackageName(),0).getLongVersionCode():c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionCode);}catch(PackageManager.NameNotFoundException ignored){}shizuku=new ShizukuShell(c,v);}return shizuku;}
  return VisionAccessibility.on()?new AccessibilityShell(c):null;}
 synchronized void close(){if(shizuku!=null)shizuku.close();shizuku=null;}
 String driverText(){ShizukuShell.Status s=ShizukuShell.status(c);if(s.ready())return "Driver: Shizuku shell — full testing (installs, logs, crashes, performance)";
  return VisionAccessibility.on()?"Driver: Accessibility only — taps, screens and crash dialogs; no installs, logs or performance data. Start Shizuku for full testing.":"No driver yet: start Shizuku (recommended) or turn on \"Vision app tester\" in Accessibility settings.";}
 DeviceTools tools(DeviceShell sh,DeviceTools.Approver a){return new DeviceTools(sh,policy,a,()->stop,this::log);}

 // ---------- log ----------
 void log(String s){synchronized(log){log.add(new SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date())+"  "+s);while(log.size()>400)log.removeFirst();}}
 String logTail(int lines){synchronized(log){List<String> l=log.subList(Math.max(0,log.size()-lines),log.size());return String.join("\n",l);}}

 // ---------- APK files ----------
 /** Copies a picked APK into app storage (the installer and inspector need a real file). */
 File importApk(Uri uri,String name)throws IOException{String safe=(name==null||name.trim().isEmpty()?"app.apk":name).replaceAll("[^A-Za-z0-9._-]","_");if(!safe.toLowerCase(Locale.ROOT).endsWith(".apk"))safe+=".apk";File f=new File(apks,safe),tmp=new File(apks,safe+".part");
  try(InputStream in=c.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){if(in==null)throw new IOException("Could not open the file");byte[] b=new byte[65536];int n;long total=0;while((n=in.read(b))>0){total+=n;if(total>2_000_000_000L)throw new IOException("File is too large");out.write(b,0,n);}}
  catch(IOException e){tmp.delete();throw e;}ApkInspector.scan(tmp);if(f.exists()&&!f.delete())throw new IOException("Could not replace "+f.getName());if(!tmp.renameTo(f))throw new IOException("Could not save the APK");return f;}
 /** Archive scan plus the manifest facts PackageManager reads from the file. */
 ApkInspector.Info inspect(File apk)throws IOException{ApkInspector.Info i=ApkInspector.scan(apk);PackageManager pm=c.getPackageManager();int flags=PackageManager.GET_PERMISSIONS|PackageManager.GET_ACTIVITIES|PackageManager.GET_SERVICES|PackageManager.GET_RECEIVERS|PackageManager.GET_PROVIDERS;
  PackageInfo p=pm.getPackageArchiveInfo(apk.getPath(),flags);if(p==null)p=pm.getPackageArchiveInfo(apk.getPath(),PackageManager.GET_PERMISSIONS);if(p==null)throw new IOException("Android could not read this APK's manifest (damaged, or a split APK)");
  ApplicationInfo a=p.applicationInfo;i.pkg=p.packageName;i.versionName=p.versionName==null?"":p.versionName;i.versionCode=Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;
  if(a!=null){a.sourceDir=apk.getPath();a.publicSourceDir=apk.getPath();try{i.label=String.valueOf(a.loadLabel(pm));}catch(RuntimeException ignored){}i.targetSdk=a.targetSdkVersion;if(Build.VERSION.SDK_INT>=24)i.minSdk=a.minSdkVersion;
   i.debuggable=(a.flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0;i.allowBackup=(a.flags&ApplicationInfo.FLAG_ALLOW_BACKUP)!=0;i.cleartext=(a.flags&ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC)!=0;}
  if(p.requestedPermissions!=null)i.permissions.addAll(Arrays.asList(p.requestedPermissions));if(p.activities!=null)i.activities=p.activities.length;
  for(ComponentInfo[] group:new ComponentInfo[][]{p.activities,p.services,p.receivers,p.providers})if(group!=null)for(ComponentInfo ci:group)if(ci.exported&&!ci.name.startsWith("androidx.")){i.exported++;i.exportedNames.add(ci.name.startsWith(p.packageName)?ci.name.substring(p.packageName.length()):ci.name);}
  return i;}
 /** APK-only inspection saved as a run of its own (mode "APK inspection"). */
 File inspectionRun(File apk)throws IOException{ApkInspector.Info i=inspect(apk);TestReport r=new TestReport();r.app=i.pkg;r.label=i.label;r.version=i.versionName+" ("+i.versionCode+")";r.mode="APK inspection (not run)";r.device=Build.MANUFACTURER+" "+Build.MODEL;r.started=System.currentTimeMillis();
  r.metrics.putAll(ApkInspector.facts(i));r.step("Read the APK archive and manifest",TestReport.Status.PASS,apk.getName(),null);for(String[] f:ApkInspector.findings(i)){r.issue(f[0],f[1],f[2],f[3]);r.step(f[2],f[0].equals("info")?TestReport.Status.PASS:TestReport.Status.WARN,f[3],null);}
  r.finished=System.currentTimeMillis();File d=newRunDir(i.pkg);r.save(d);return d;}

 // ---------- install ----------
 /** Installs through Shizuku (silent, -r -t -g) when it is ready. */
 String installWithShell(File apk,DeviceTools.Approver a)throws IOException{DeviceShell sh=shell();if(sh==null||!sh.fullAccess())throw new IOException("Silent install needs Shizuku");String pkg=inspect(apk).pkg;policy.allow(pkg);return tools(sh,a).install(apk);}
 static final String INSTALL_DONE="dev.vision.mobile.TEST_INSTALL_DONE";
 /** Without Shizuku: Android's PackageInstaller session; Android then asks the user to confirm. The result arrives as INSTALL_DONE. */
 void installWithPrompt(File apk)throws IOException{PackageInstaller pi=c.getPackageManager().getPackageInstaller();PackageInstaller.SessionParams sp=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);sp.setSize(apk.length());
  int id=pi.createSession(sp);try(PackageInstaller.Session s=pi.openSession(id)){try(InputStream in=new FileInputStream(apk);OutputStream out=s.openWrite("base.apk",0,apk.length())){byte[] b=new byte[65536];int n;while((n=in.read(b))>0)out.write(b,0,n);s.fsync(out);}
   Intent done=new Intent(INSTALL_DONE).setPackage(c.getPackageName());int f=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);s.commit(PendingIntent.getBroadcast(c,id,done,f).getIntentSender());}
  catch(IOException|RuntimeException e){try{pi.abandonSession(id);}catch(RuntimeException ignored){}throw e instanceof IOException?(IOException)e:new IOException(e.getMessage());}}

 // ---------- runs ----------
 File newRunDir(String pkg){String n=new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date())+"-"+pkg.replaceAll("[^A-Za-z0-9._]","_");File d=new File(runs,n);int k=2;while(d.exists())d=new File(runs,n+"-"+k++);d.mkdirs();return d;}
 List<File> runList(){File[] f=runs.listFiles(x->new File(x,"report.json").isFile());List<File> l=f==null?new ArrayList<>():new ArrayList<>(Arrays.asList(f));l.sort((a,b)->b.getName().compareTo(a.getName()));return l;}
 boolean running(){return worker!=null;}
 TestReport current(){return current;}
 File currentDir(){return currentDir;}
 /** Newest screenshot of the current (or given) run, or null. */
 static File latestShot(File runDir){if(runDir==null)return null;File[] f=new File(runDir,"screenshots").listFiles((d,n)->n.endsWith(".png"));if(f==null||f.length==0)return null;Arrays.sort(f);return f[f.length-1];}
 void requestStop(){stop=true;Thread w=worker;if(w!=null)w.interrupt();log("Emergency stop requested");}
 boolean stopRequested(){return stop;}

 /** Runs a full test on this thread (the caller is a background thread). Returns the run folder. */
 File run(AppExplorer.Options o,DeviceTools.Approver a,Consumer<String> progress)throws IOException{DeviceShell sh=shell();if(sh==null)throw new IOException("No driver: start Shizuku or turn on the accessibility service");policy.allow(o.pkg);
  stop=false;worker=Thread.currentThread();File dir=newRunDir(o.pkg);TestReport r=new TestReport();r.mode=sh.fullAccess()?"Full (Shizuku)":"Accessibility (limited)";r.started=System.currentTimeMillis();current=r;currentDir=dir;
  try{r.label=String.valueOf(c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(o.pkg,0)));}catch(PackageManager.NameNotFoundException ignored){}
  log("Run "+dir.getName()+" • "+sh.name());try{new AppExplorer(tools(sh,a),r,dir,o,s->{log(s);if(progress!=null)progress.accept(s);},null,()->stop).run();}finally{worker=null;Thread.interrupted();}return dir;}

 /** One validated console command; returns its output. */
 String console(String line,DeviceTools.Approver a)throws IOException{DeviceShell sh=shell();if(sh==null)throw new IOException("No driver: start Shizuku first");stop=false;DeviceShell.Result r=tools(sh,a).run(ShellPolicy.split(line),null,true);String t=r.brief();return (r.ok()?"":"exit "+r.code+(r.timedOut?" (timed out)":"")+"\n")+(t.isEmpty()?"(no output)":t);}
 void export(File runDir,OutputStream out)throws IOException{TestReport.load(runDir).zip(runDir,out);}
 static String summary(TestReport r){return r.verdict()+" • "+r.count(TestReport.Status.PASS)+" passed, "+r.count(TestReport.Status.FAIL)+" failed • "+r.issues.size()+" issue"+(r.issues.size()==1?"":"s")+" • "+r.screens.size()+" screens, "+r.actions+" actions";}
 static String readText(File f){try{return new String(java.nio.file.Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8);}catch(IOException e){return "";}}
}
