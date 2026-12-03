package dev.vision.mobile;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;

/**
 * 03.19–03.21: keeps a user-started model download alive while the app is in the background.
 * Foreground service of type dataSync with an ongoing notification that shows real progress from
 * {@link ModelDownloads} and offers Pause and Cancel. Stops itself as soon as no transfer is active or waiting.
 */
public final class TransferService extends Service {
 static final String ACTION_SHOW="dev.vision.mobile.transfer.SHOW", ACTION_PAUSE="dev.vision.mobile.transfer.PAUSE", ACTION_CANCEL="dev.vision.mobile.transfer.CANCEL";
 static final int NOTIFICATION_ID=4107;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final Runnable tick=this::refresh;
 private boolean foreground;

 /** Starts (or refreshes) the service after the user started a transfer from the foreground UI. */
 static void show(Context context){
  Intent i=new Intent(context,TransferService.class).setAction(ACTION_SHOW);
  try{if(Build.VERSION.SDK_INT>=26)context.startForegroundService(i);else context.startService(i);}
  catch(RuntimeException notAllowed){/* e.g. ForegroundServiceStartNotAllowedException: transfer continues while the app is visible */}
 }

 @Override public IBinder onBind(Intent intent){return null;}

 @Override public int onStartCommand(Intent intent,int flags,int startId){
  ensureChannel();
  // startForeground must be called promptly after startForegroundService, whatever the action.
  goForeground(build(null));
  String action=intent==null?ACTION_SHOW:intent.getAction();
  try{
   ModelDownloads d=MainActivity.downloader(this);ModelCatalog.Entry e=d.current();
   if(e!=null&&ACTION_PAUSE.equals(action))d.pause(e);
   else if(e!=null&&ACTION_CANCEL.equals(action))d.cancel(e);
  }catch(Exception ignored){}
  handler.removeCallbacks(tick);handler.post(tick);
  return START_NOT_STICKY; // a killed process resumes from the persisted PAUSED record when the user reopens Vision
 }

 private void refresh(){
  try{
   ModelDownloads d=MainActivity.downloader(this);
   if(!d.hasWork()){stop();return;}
   ModelCatalog.Entry e=d.current();
   ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(NOTIFICATION_ID,build(e==null?null:new Object[]{e,d.snapshot(e)}));
  }catch(Exception ex){stop();return;}
  handler.postDelayed(tick,1000);
 }

 private Notification build(Object[] state){
  Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,TransferAdvanced.BackgroundPolicy.notificationChannelId()):new Notification.Builder(this);
  b.setSmallIcon(android.R.drawable.stat_sys_download).setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_PROGRESS);
  b.setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE));
  if(state==null){b.setContentTitle("Vision model transfer").setContentText("Preparing…").setProgress(0,0,true);return b.build();}
  ModelCatalog.Entry e=(ModelCatalog.Entry)state[0];ModelDownloads.Snapshot s=(ModelDownloads.Snapshot)state[1];
  b.setContentTitle(e.id.replace("-Instruct-GGUF","").replace("-GGUF",""));
  b.setContentText(ModelDownloads.describe(s).replace("\n"," · "));
  boolean known=s.total>0&&s.state==ModelDownloads.State.DOWNLOADING;
  b.setProgress(100,known?Math.max(0,PremiumCore.percent(s.bytes,s.total)):0,!known);
  if(s.state==ModelDownloads.State.DOWNLOADING||!s.note.isEmpty())b.addAction(new Notification.Action.Builder(null,"Pause",service(ACTION_PAUSE,1)).build());
  b.addAction(new Notification.Action.Builder(null,"Cancel",service(ACTION_CANCEL,2)).build());
  return b.build();
 }
 private PendingIntent service(String action,int code){return PendingIntent.getService(this,code,new Intent(this,TransferService.class).setAction(action),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}

 private void ensureChannel(){
  if(Build.VERSION.SDK_INT<26)return;
  NotificationChannel c=new NotificationChannel(TransferAdvanced.BackgroundPolicy.notificationChannelId(),TransferAdvanced.BackgroundPolicy.notificationChannelName(),NotificationManager.IMPORTANCE_LOW);
  c.setDescription("Progress of model downloads you started");c.setShowBadge(false);
  ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);
 }
 private void goForeground(Notification n){
  if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFICATION_ID,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);else startForeground(NOTIFICATION_ID,n);
  foreground=true;
 }
 private void stop(){
  handler.removeCallbacks(tick);
  if(foreground){if(Build.VERSION.SDK_INT>=24)stopForeground(STOP_FOREGROUND_REMOVE);else stopForeground(true);foreground=false;}
  stopSelf();
 }
 /** 03.21: Android 15 limits dataSync services; pause cleanly (resumable) instead of being killed mid-write. */
 @Override public void onTimeout(int startId,int fgsType){
  try{ModelDownloads d=MainActivity.downloader(this);ModelCatalog.Entry e=d.current();if(e!=null)d.pause(e);}catch(Exception ignored){}
  stop();
 }
 @Override public void onDestroy(){handler.removeCallbacks(tick);super.onDestroy();}
}
