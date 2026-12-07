package dev.vision.mobile;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;

/**
 * Keeps user-started AI work (team runs, chat replies, batch agents) running while Vision is in the background, with an
 * ongoing notification showing the current step, elapsed time and Stop. Stops itself when {@link WorkStatus} is idle.
 */
public final class WorkService extends Service {
 static final String ACTION_SHOW="dev.vision.mobile.work.SHOW",ACTION_STOP="dev.vision.mobile.work.STOP",ACTION_RELEASE="dev.vision.mobile.work.RELEASE",CHANNEL="vision-work";
 static final int NOTIFICATION_ID=4108;
 private final Handler handler=new Handler(Looper.getMainLooper());private final Runnable tick=this::refresh;private boolean foreground;
 /** Keeps the CPU running while work is in progress with the screen off (a foreground service alone does not stop the CPU sleeping). Released when the work ends; capped at 2 hours per hold. */
 private PowerManager.WakeLock cpu;
 private void holdCpu(){if(cpu==null){cpu=((PowerManager)getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"vision:work");cpu.setReferenceCounted(false);}if(!cpu.isHeld())cpu.acquire(2*60*60*1000L);}
 private void releaseCpu(){if(cpu!=null&&cpu.isHeld())cpu.release();}

 static void show(Context c){Intent i=new Intent(c,WorkService.class).setAction(ACTION_SHOW);try{if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);}catch(RuntimeException notAllowed){/* work continues while the app is visible */}}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent intent,int flags,int id){
  ensureChannel();goForeground(build());holdCpu();
  if(intent!=null&&ACTION_STOP.equals(intent.getAction()))WorkStatus.requestStop();
  if(intent!=null&&ACTION_RELEASE.equals(intent.getAction())&&!WorkStatus.running())try{ModelClient.EMBEDDED.unload();}catch(java.io.IOException|RuntimeException busy){/* a reply is still being written: keep the model */}
  handler.removeCallbacks(tick);handler.post(tick);return START_NOT_STICKY;
 }
 /** A model held in memory keeps this service (and so the app's process priority) alive: a big idle process in the background is what Android closes first. */
 static boolean modelResident(){try{return ModelClient.EMBEDDED.loaded()!=null;}catch(RuntimeException e){return false;}}
 private void refresh(){if(!WorkStatus.running()&&!modelResident()){stop();return;}if(!WorkStatus.running()){releaseCpu();}else holdCpu();((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(NOTIFICATION_ID,build());handler.postDelayed(tick,1000);}
 private Notification build(){
  Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
  if(!WorkStatus.running()){String id=ModelClient.EMBEDDED.loaded();
   b.setSmallIcon(android.R.drawable.ic_popup_sync).setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_SERVICE).setContentTitle("Vision • model ready").setContentText((id==null?"":id+" • ")+"Kept in memory so Android does not close Vision. Tap Release to free memory.")
    .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE))
    .addAction(new Notification.Action.Builder(null,"Release memory",PendingIntent.getService(this,2,new Intent(this,WorkService.class).setAction(ACTION_RELEASE),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build());return b.build();}
  int pct=WorkStatus.percent();
  b.setSmallIcon(android.R.drawable.ic_popup_sync).setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_PROGRESS)
   .setContentTitle(WorkStatus.title().isEmpty()?"Vision is working":WorkStatus.header()).setContentText(WorkStatus.line(System.currentTimeMillis()))
   .setProgress(100,Math.max(0,pct),pct<0)
   .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE))
   .addAction(new Notification.Action.Builder(null,"Stop",PendingIntent.getService(this,1,new Intent(this,WorkService.class).setAction(ACTION_STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build());
  return b.build();
 }
 private void ensureChannel(){if(Build.VERSION.SDK_INT<26)return;NotificationChannel c=new NotificationChannel(CHANNEL,"AI work in progress",NotificationManager.IMPORTANCE_LOW);c.setDescription("Progress of AI tasks you started");c.setShowBadge(false);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);}
 private void goForeground(Notification n){if(Build.VERSION.SDK_INT>=34)startForeground(NOTIFICATION_ID,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);else startForeground(NOTIFICATION_ID,n);foreground=true;}
 private void stop(){handler.removeCallbacks(tick);releaseCpu();if(foreground){stopForeground(STOP_FOREGROUND_REMOVE);foreground=false;}stopSelf();}
 @Override public void onDestroy(){handler.removeCallbacks(tick);releaseCpu();super.onDestroy();}
}
