package dev.vision.mobile;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import rikka.shizuku.Shizuku;

/**
 * Shell access through Shizuku, without root or a PC: Vision asks Shizuku (started by the user with Wireless debugging)
 * for permission, then binds {@link ShellService}, which Shizuku runs with the shell's permissions. Commands arrive here
 * already validated by {@link ShellPolicy}; output streams back through pipes.
 */
final class ShizukuShell implements DeviceShell {
 static final String PACKAGE="moe.shizuku.privileged.api";
 static final int REQUEST_CODE=7301;
 static final long MAX_OUTPUT=40_000_000L;

 /** What the dashboard shows: installed, running, version, shell identity and permission. */
 static final class Status{boolean installed,running,granted,preV11,denied;int version=-1,uid=-1;String error="";
  String text(){if(!installed)return "Shizuku is not installed";if(!running)return "Shizuku is installed but not running — open Shizuku and start it (Wireless debugging)";if(preV11)return "This Shizuku version is too old; update Shizuku";
   if(!granted)return denied?"Vision was denied Shizuku access — allow it in Shizuku's app list":"Shizuku is running — Vision needs your permission";return "Ready • Shizuku v"+version+" • "+(uid==0?"root":uid==2000?"shell (ADB)":"uid "+uid);}
  boolean ready(){return installed&&running&&granted&&!preV11;}}
 static Status status(Context c){Status s=new Status();try{c.getPackageManager().getPackageInfo(PACKAGE,0);s.installed=true;}catch(PackageManager.NameNotFoundException e){s.installed=false;}
  try{s.running=Shizuku.pingBinder();if(s.running){s.preV11=Shizuku.isPreV11();if(!s.preV11){s.version=Shizuku.getVersion();s.uid=Shizuku.getUid();s.granted=Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED;s.denied=!s.granted&&Shizuku.shouldShowRequestPermissionRationale();}}}catch(Throwable t){s.error=t.getMessage()==null?t.toString():t.getMessage();}
  if(!s.installed&&s.running)s.installed=true;/* e.g. Sui or a renamed manager */return s;}
 /** Shows Shizuku's own permission prompt; the answer arrives at the listener. */
 static void requestPermission(Shizuku.OnRequestPermissionResultListener listener){Shizuku.OnRequestPermissionResultListener once=new Shizuku.OnRequestPermissionResultListener(){public void onRequestPermissionResult(int code,int result){if(code!=REQUEST_CODE)return;Shizuku.removeRequestPermissionResultListener(this);listener.onRequestPermissionResult(code,result);}};
  Shizuku.addRequestPermissionResultListener(once);Shizuku.requestPermission(REQUEST_CODE);}
 /** Calls {@code changed} when Shizuku's binder arrives (it comes asynchronously after start) or goes away. */
 static Object[] watch(Runnable changed){Shizuku.OnBinderReceivedListener got=changed::run;Shizuku.OnBinderDeadListener dead=changed::run;try{Shizuku.addBinderReceivedListenerSticky(got);Shizuku.addBinderDeadListener(dead);}catch(Throwable ignored){}return new Object[]{got,dead};}
 static void unwatch(Object[] w){if(w==null)return;try{Shizuku.removeBinderReceivedListener((Shizuku.OnBinderReceivedListener)w[0]);Shizuku.removeBinderDeadListener((Shizuku.OnBinderDeadListener)w[1]);}catch(Throwable ignored){}}

 private final Shizuku.UserServiceArgs args;private volatile IBinder binder;private final ServiceConnection conn;private CountDownLatch bound=new CountDownLatch(1);
 ShizukuShell(Context c,int versionCode){args=new Shizuku.UserServiceArgs(new ComponentName(c.getPackageName(),ShellService.class.getName())).daemon(false).processNameSuffix("tester").debuggable(false).version(versionCode).tag("vision-shell");
  conn=new ServiceConnection(){public void onServiceConnected(ComponentName n,IBinder b){if(b!=null&&b.pingBinder()){binder=b;bound.countDown();}}public void onServiceDisconnected(ComponentName n){binder=null;bound=new CountDownLatch(1);}};}
 private IBinder binder()throws IOException{IBinder b=binder;if(b!=null&&b.pingBinder())return b;if(!Shizuku.pingBinder())throw new IOException("Shizuku is not running");if(Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED)throw new IOException("Vision has no Shizuku permission");
  CountDownLatch wait=bound;try{Shizuku.bindUserService(args,conn);}catch(Throwable t){throw new IOException("Could not start the shell service: "+t.getMessage());}
  try{if(!wait.await(20,TimeUnit.SECONDS))throw new IOException("The shell service did not start");}catch(InterruptedException e){throw new InterruptedIOException();}b=binder;if(b==null)throw new IOException("The shell service did not start");return b;}
 void close(){try{Shizuku.unbindUserService(args,conn,true);}catch(Throwable ignored){}binder=null;}
 @Override public String name(){return "Shizuku (shell)";}

 @Override public Result run(List<String> argv,InputStream stdin,long timeoutMs)throws IOException{IBinder b=binder();long start=System.currentTimeMillis();
  ParcelFileDescriptor[] out=ParcelFileDescriptor.createPipe(),err=ParcelFileDescriptor.createPipe(),in=stdin==null?null:ParcelFileDescriptor.createPipe();
  ByteArrayOutputStream ob=new ByteArrayOutputStream(),eb=new ByteArrayOutputStream();ExecutorService ex=Executors.newFixedThreadPool(3);
  Future<?> fo=ex.submit(()->copy(new ParcelFileDescriptor.AutoCloseInputStream(out[0]),ob,MAX_OUTPUT)),fe=ex.submit(()->copy(new ParcelFileDescriptor.AutoCloseInputStream(err[0]),eb,200_000));
  Future<?> fi=in==null?null:ex.submit(()->{try(OutputStream o=new ParcelFileDescriptor.AutoCloseOutputStream(in[1]);InputStream s=stdin){byte[] buf=new byte[65536];int n;while((n=s.read(buf))>0)o.write(buf,0,n);}return null;});
  Parcel data=Parcel.obtain(),reply=Parcel.obtain();int code;boolean timedOut;String failure;
  try{data.writeInterfaceToken(ShellService.DESCRIPTOR);data.writeStringArray(argv.toArray(new String[0]));if(in!=null){data.writeInt(1);data.writeFileDescriptor(in[0].getFileDescriptor());}else data.writeInt(0);
   data.writeFileDescriptor(out[1].getFileDescriptor());data.writeFileDescriptor(err[1].getFileDescriptor());data.writeLong(timeoutMs);
   try{b.transact(ShellService.EXEC,data,reply,0);}catch(Exception e){throw new IOException("Shell service failed: "+e.getMessage());}
   reply.readException();code=reply.readInt();timedOut=reply.readInt()!=0;failure=reply.readString();}
  finally{data.recycle();reply.recycle();closeQuietly(out[1]);closeQuietly(err[1]);if(in!=null)closeQuietly(in[0]);}
  try{fo.get(15,TimeUnit.SECONDS);fe.get(5,TimeUnit.SECONDS);if(fi!=null)fi.get(5,TimeUnit.SECONDS);}catch(Exception e){/* partial output is still returned */}finally{ex.shutdownNow();}
  String errText=eb.toString("UTF-8");if(failure!=null&&!failure.isEmpty())errText=(errText+"\n"+failure).trim();return new Result(code,ob.toByteArray(),errText,timedOut,System.currentTimeMillis()-start);}
 private static Void copy(InputStream in,ByteArrayOutputStream out,long max)throws IOException{try(InputStream s=in){byte[] b=new byte[65536];int n;while((n=s.read(b))>0){if(out.size()+n>max)continue;out.write(b,0,n);}}return null;}
 private static void closeQuietly(ParcelFileDescriptor p){try{p.close();}catch(IOException ignored){}}
}
