package dev.vision.mobile;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.net.wifi.WifiManager;
import android.os.*;

import java.io.File;
import java.io.IOException;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Mode 4: this phone as a PrivateLM-compatible cluster worker. Runs in its own process (":cluster", see the manifest) so
 * the model memory the master loads here is returned to Android the moment the worker stops: stopping ends the process,
 * because the ggml-rpc engine has no in-place stop. Off by default; the user starts it from the Cluster page.
 *
 * What it does: a foreground service with a wake lock and a Wi-Fi lock; one {@link ClusterWorker} bound to the phone's
 * Wi-Fi address (never 0.0.0.0, never mobile data); a `_privatelm._tcp.` NSD advertisement with ram, bw, model, v=rpc7 and
 * id; a new master is shown as a notification with Approve / Deny and refused if nobody answers in 60 s; a status file the
 * app reads; a memory watchdog; stop on Wi-Fi loss. The RPC protocol has no authentication, see {@link RpcGate}.
 */
public final class ClusterWorkerService extends Service {
 static final String ACTION_START="dev.vision.mobile.cluster.START",ACTION_STOP="dev.vision.mobile.cluster.STOP",ACTION_ANSWER="dev.vision.mobile.cluster.ANSWER";
 static final String EXTRA_PORT="port",EXTRA_THREADS="threads",EXTRA_LIMIT_PCT="limitPct",EXTRA_IP="ip",EXTRA_APPROVE="approve",EXTRA_NAME="name";
 static final String CHANNEL="vision-cluster",SERVICE_TYPE="_privatelm._tcp.";
 static final int NOTIFICATION_ID=4120,ASK_ID=4121;
 static final String STATUS_FILE="cluster-status.properties",TRUSTED_FILE="cluster-trusted.txt";

 private final Handler handler=new Handler(Looper.getMainLooper());private final ClusterStatus status=new ClusterStatus();
 private ClusterWorker worker;private PowerManager.WakeLock cpu;private WifiManager.WifiLock wifi;private NsdManager nsd;private NsdManager.RegistrationListener nsdListener;
 private String bindIp="";private int limitPct=80;private boolean stopping;private long totalRamBytes;
 private final ConcurrentHashMap<String,CompletableFuture<Boolean>> asks=new ConcurrentHashMap<>();
 private final ExecutorService io=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"vision-cluster-start");t.setDaemon(true);return t;});

 static File statusFile(Context c){return new File(c.getFilesDir(),STATUS_FILE);}
 static File trustedFile(Context c){return new File(c.getFilesDir(),TRUSTED_FILE);}

 // ---- control from the app (any process)
 static void start(Context c,int port,int threads,int limitPct,String name){Intent i=new Intent(c,ClusterWorkerService.class).setAction(ACTION_START).putExtra(EXTRA_PORT,port).putExtra(EXTRA_THREADS,threads).putExtra(EXTRA_LIMIT_PCT,limitPct).putExtra(EXTRA_NAME,name);c.startForegroundService(i);}
 static void stop(Context c){c.startService(new Intent(c,ClusterWorkerService.class).setAction(ACTION_STOP));}
 static void answer(Context c,String ip,boolean approve){c.startService(new Intent(c,ClusterWorkerService.class).setAction(ACTION_ANSWER).putExtra(EXTRA_IP,ip).putExtra(EXTRA_APPROVE,approve));}

 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent intent,int flags,int id){
  String act=intent==null?null:intent.getAction();
  if(ACTION_ANSWER.equals(act)){String ip=intent.getStringExtra(EXTRA_IP);CompletableFuture<Boolean> f=ip==null?null:asks.get(ip);if(f!=null)f.complete(intent.getBooleanExtra(EXTRA_APPROVE,false));return START_NOT_STICKY;}
  if(ACTION_STOP.equals(act)){shutdown("Stopped by you");return START_NOT_STICKY;}
  if(!ACTION_START.equals(act)){/* restarted by the system without a request: the worker is opt-in, never revived */stopSelf();return START_NOT_STICKY;}
  if(worker!=null||status.state.equals(ClusterStatus.STARTING)){goForeground();return START_NOT_STICKY;}
  ensureChannel();goForeground();
  int port=intent.getIntExtra(EXTRA_PORT,ClusterWorker.DEFAULT_PORT),threads=Math.max(1,Math.min(Runtime.getRuntime().availableProcessors(),intent.getIntExtra(EXTRA_THREADS,Math.max(1,Runtime.getRuntime().availableProcessors()/2))));
  limitPct=Math.max(20,Math.min(95,intent.getIntExtra(EXTRA_LIMIT_PCT,80)));String name=intent.getStringExtra(EXTRA_NAME);if(name==null||name.trim().isEmpty())name=Build.MODEL;
  status.name=name;status.state=ClusterStatus.STARTING;status.pid=android.os.Process.myPid();status.error="";status.port=port;status.startedAt=System.currentTimeMillis();status.event("Starting");flush();
  final int fp=port,ft=threads;final String fn=name;
  io.execute(()->begin(fp,ft,fn));handler.post(tick);return START_NOT_STICKY;}

 private void begin(int port,int threads,String name){
  try{
   if(!NativeRpc.available())throw new IOException("This build has no native engine");
   bindIp=wifiAddress();if(bindIp.isEmpty())throw new IOException("Connect to Wi-Fi first. The worker only listens on your Wi-Fi.");
   ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE);ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();am.getMemoryInfo(mi);totalRamBytes=mi.totalMem;status.ramTotalGb=mi.totalMem/1e9;status.ramFreeGb=mi.availMem/1e9;
   status.bwGbps=memoryBandwidthGbps();
   holdLocks();
   List<String> trusted=ClusterStatus.readTrusted(trustedFile(this));
   worker=new ClusterWorker(bindIp,port,0,Math.max(1,Math.min(Runtime.getRuntime().availableProcessors(),threadsHint())),trusted,this::decide,m->post(()->{status.event(m);}));
   int bound=worker.start();status.port=bound;status.engine=true;status.state=ClusterStatus.RUNNING;status.event("Listening on "+bindIp+":"+bound+" (RPC protocol "+NativeRpc.protocol()/10000+")");
   registerNsd(bound,name);post(this::flush);
  }catch(IOException|RuntimeException e){post(()->{status.state=ClusterStatus.ERROR;status.error=e.getMessage()==null?e.toString():e.getMessage();status.event("Could not start: "+status.error);flush();shutdownLater(2500);});}}
 private int threadsHint(){return Math.max(1,Runtime.getRuntime().availableProcessors()/2);}
 private void post(Runnable r){handler.post(r);}

 // ---- master approval (called from a gate thread; blocks until the person answers or the gate times out)
 private boolean decide(String ip){CompletableFuture<Boolean> f=new CompletableFuture<>();asks.put(ip,f);
  post(()->{status.pending=ip;status.event("Master "+ip+" asks to connect");flush();askNotification(ip);});
  try{return f.get(70,TimeUnit.SECONDS);}catch(Exception e){return false;}finally{asks.remove(ip);post(()->{status.pending="";flush();((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(ASK_ID);});}}
 private void askNotification(String ip){
  PendingIntent yes=PendingIntent.getService(this,10,new Intent(this,ClusterWorkerService.class).setAction(ACTION_ANSWER).putExtra(EXTRA_IP,ip).putExtra(EXTRA_APPROVE,true),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent no=PendingIntent.getService(this,11,new Intent(this,ClusterWorkerService.class).setAction(ACTION_ANSWER).putExtra(EXTRA_IP,ip).putExtra(EXTRA_APPROVE,false),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Allow "+ip+" to use this phone?").setContentText("A device on your Wi-Fi wants to run part of an AI model here. Only approve a master you started.")
   .setPriority(Notification.PRIORITY_HIGH).setCategory(Notification.CATEGORY_CALL).setTimeoutAfter(65_000).addAction(new Notification.Action.Builder(null,"Approve",yes).build()).addAction(new Notification.Action.Builder(null,"Deny",no).build())
   .setContentIntent(PendingIntent.getActivity(this,12,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)).build();
  ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(ASK_ID,n);}

 // ---- ticker: status file, notification text, memory watchdog, Wi-Fi watch
 private final Runnable tick=new Runnable(){@Override public void run(){if(stopping)return;
  if(worker!=null){RpcGate g=worker.gate();status.accepted=g.accepted.get();status.refused=g.refused.get();status.probes=g.probes.get();status.bytesIn=g.bytesIn.get();status.bytesOut=g.bytesOut.get();status.master=g.activeMaster();status.engine=worker.engineRunning();
   if(!worker.error().isEmpty()){status.state=ClusterStatus.ERROR;status.error=worker.error();status.event("Engine stopped: "+status.error);flush();shutdownLater(1500);return;}
   String now=wifiAddress();if(now.isEmpty()||!now.equals(bindIp)){status.event("Wi-Fi changed or lost: worker stopped");shutdown("Wi-Fi changed or lost");return;}
   long used=usedBytes();ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mi);status.ramFreeGb=mi.availMem/1e9;
   if(totalRamBytes>0&&used>totalRamBytes/100*limitPct){status.event("Memory limit "+limitPct+"% reached: worker stopped to keep the phone usable");shutdown("Memory limit reached");return;}
   if(mi.lowMemory){status.event("Android is low on memory: worker stopped");shutdown("Android low on memory");return;}}
  flush();updateNotification();handler.postDelayed(this,1000);}};
 private long usedBytes(){android.os.Debug.MemoryInfo m=new android.os.Debug.MemoryInfo();android.os.Debug.getMemoryInfo(m);return m.getTotalPss()*1024L;}
 private void flush(){try{status.write(statusFile(this));}catch(IOException ignored){}}
 private void updateNotification(){((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(NOTIFICATION_ID,build());}
 private Notification build(){String text=status.state.equals(ClusterStatus.RUNNING)?(status.master.isEmpty()?"Waiting for a master on "+bindIp+":"+status.port:"Working for "+status.master+" • "+fmt(status.bytesIn+status.bytesOut)):status.state.equals(ClusterStatus.ERROR)?"Error: "+status.error:"Starting…";
  return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_upload).setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_SERVICE).setContentTitle("Vision cluster worker").setContentText(text)
   .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE))
   .addAction(new Notification.Action.Builder(null,"Stop",PendingIntent.getService(this,1,new Intent(this,ClusterWorkerService.class).setAction(ACTION_STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build()).build();}
 static String fmt(long b){return b<1<<20?(b>>10)+" KB":String.format(Locale.ROOT,"%.1f MB",b/1048576.0);}

 // ---- stop: end the process so the engine's memory is returned
 private void shutdown(String why){if(stopping)return;stopping=true;status.state=ClusterStatus.STOPPED;status.master="";status.pending="";status.engine=false;status.event(why);flush();
  try{if(worker!=null)worker.close();}catch(RuntimeException ignored){}unregisterNsd();releaseLocks();
  NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);nm.cancel(ASK_ID);stopForeground(STOP_FOREGROUND_REMOVE);nm.cancel(NOTIFICATION_ID);stopSelf();
  handler.postDelayed(()->android.os.Process.killProcess(android.os.Process.myPid()),400);}
 private void shutdownLater(long ms){handler.postDelayed(()->shutdown(status.error.isEmpty()?"Stopped":"Stopped after an error"),ms);}
 @Override public void onTaskRemoved(Intent root){/* the worker is a foreground service: it survives swiping the app away; only Stop ends it */}
 @Override public void onTrimMemory(int level){if(level>=TRIM_MEMORY_COMPLETE&&worker!=null){status.event("Android asked this app to free memory (level "+level+")");}}
 @Override public void onDestroy(){if(!stopping&&worker!=null){try{worker.close();}catch(RuntimeException ignored){}unregisterNsd();releaseLocks();status.state=ClusterStatus.STOPPED;status.event("Service destroyed");flush();}io.shutdownNow();super.onDestroy();if(worker!=null)android.os.Process.killProcess(android.os.Process.myPid());}

 // ---- setup helpers
 private void goForeground(){Notification n=build();if(Build.VERSION.SDK_INT>=34)startForeground(NOTIFICATION_ID,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);else startForeground(NOTIFICATION_ID,n);}
 private void ensureChannel(){NotificationChannel c=new NotificationChannel(CHANNEL,"Cluster worker",NotificationManager.IMPORTANCE_DEFAULT);c.setDescription("Shows while this phone works for another device, and asks before a new device may connect");c.setShowBadge(false);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);}
 private void holdLocks(){PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);cpu=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"vision:cluster");cpu.setReferenceCounted(false);cpu.acquire(6*60*60*1000L);
  WifiManager wm=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);wifi=wm.createWifiLock(Build.VERSION.SDK_INT>=29?WifiManager.WIFI_MODE_FULL_LOW_LATENCY:WifiManager.WIFI_MODE_FULL_HIGH_PERF,"vision:cluster");wifi.setReferenceCounted(false);wifi.acquire();}
 private void releaseLocks(){try{if(cpu!=null&&cpu.isHeld())cpu.release();}catch(RuntimeException ignored){}try{if(wifi!=null&&wifi.isHeld())wifi.release();}catch(RuntimeException ignored){}}

 /** The phone's private Wi-Fi IPv4 address ("" when not on Wi-Fi). Only wlan interfaces count: mobile data is never used. */
 static String wifiAddress(){try{for(NetworkInterface n:Collections.list(NetworkInterface.getNetworkInterfaces())){if(!n.isUp()||n.isLoopback()||!n.getName().startsWith("wlan"))continue;for(InetAddress a:Collections.list(n.getInetAddresses()))if(a instanceof Inet4Address&&LanProvider.privateAddress(a.getHostAddress()))return a.getHostAddress();}}catch(SocketException ignored){}return "";}
 /** Real measurement: GB/s of copying a 48 MB array a few times. Reported to the master as "bw" (PrivateLM uses native code for the same). */
 static double memoryBandwidthGbps(){try{byte[] a=new byte[48<<20],b=new byte[48<<20];Arrays.fill(a,(byte)1);System.arraycopy(a,0,b,0,a.length);long best=Long.MAX_VALUE;for(int i=0;i<4;i++){long t=System.nanoTime();System.arraycopy(a,0,b,0,a.length);best=Math.min(best,System.nanoTime()-t);}return (a.length*2.0)/best;}catch(OutOfMemoryError e){return 0;}}

 // ---- discovery
 private void registerNsd(int port,String name){
  nsd=(NsdManager)getSystemService(NSD_SERVICE);NsdServiceInfo si=new NsdServiceInfo();si.setServiceName("Vision-"+name.replaceAll("[^A-Za-z0-9 _-]","").trim());si.setServiceType(SERVICE_TYPE);si.setPort(port);
  si.setAttribute("ram",String.format(Locale.ROOT,"%.2f",status.ramTotalGb));si.setAttribute("bw",String.format(Locale.ROOT,"%.2f",status.bwGbps));si.setAttribute("model","");si.setAttribute("v","rpc7");si.setAttribute("id",deviceId());
  nsdListener=new NsdManager.RegistrationListener(){
   @Override public void onServiceRegistered(NsdServiceInfo s){post(()->{status.event("Visible on Wi-Fi as "+s.getServiceName());flush();});}
   @Override public void onRegistrationFailed(NsdServiceInfo s,int code){post(()->{status.event("Wi-Fi discovery failed ("+code+"): add this phone by its address or QR code");flush();});}
   @Override public void onServiceUnregistered(NsdServiceInfo s){}
   @Override public void onUnregistrationFailed(NsdServiceInfo s,int code){}};
  try{nsd.registerService(si,NsdManager.PROTOCOL_DNS_SD,nsdListener);}catch(RuntimeException e){nsdListener=null;status.event("Wi-Fi discovery unavailable: "+e.getMessage());}}
 private void unregisterNsd(){try{if(nsd!=null&&nsdListener!=null)nsd.unregisterService(nsdListener);}catch(RuntimeException ignored){}nsdListener=null;}
 /** A stable random id for this install (shown in the QR code so a master can recognise the device). */
 private String deviceId(){SharedPreferences p=getSharedPreferences("cluster",MODE_PRIVATE);String id=p.getString("id","");if(id.isEmpty()){id=UUID.randomUUID().toString();p.edit().putString("id",id).apply();}return id;}
}
