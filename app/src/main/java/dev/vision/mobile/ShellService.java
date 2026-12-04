package dev.vision.mobile;

import android.os.Binder;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Runs inside the process Shizuku starts for Vision (a "user service", with the shell's ADB permissions, uid 2000).
 * It executes one command per call as an argument list with {@link ProcessBuilder} — no shell — and streams stdin,
 * stdout and stderr through pipes Vision passes in, so large outputs such as screenshots do not hit Binder limits.
 * The command is re-validated here against {@link ShellPolicy}'s known command names as a second line of defence.
 * A timeout kills the process. Shizuku's "destroy" call ends this process.
 */
public class ShellService extends Binder {
 static final String DESCRIPTOR="dev.vision.mobile.ShellService";
 static final int EXEC=FIRST_CALL_TRANSACTION,DESTROY=16777115;
 private static final Set<String> COMMANDS=new HashSet<>(Arrays.asList("pm","cmd","am","monkey","input","screencap","uiautomator","cat","rm","logcat","dumpsys","top","pidof","getprop","wm","id","whoami"));

 public ShellService(){}
 public ShellService(android.content.Context ignored){}

 @Override protected boolean onTransact(int code,Parcel data,Parcel reply,int flags)throws RemoteException{
  if(code==DESTROY){System.exit(0);return true;}
  if(code!=EXEC)return super.onTransact(code,data,reply,flags);
  data.enforceInterface(DESCRIPTOR);String[] argv=data.createStringArray();ParcelFileDescriptor in=data.readInt()!=0?data.readFileDescriptor():null,out=data.readFileDescriptor(),err=data.readFileDescriptor();long timeout=data.readLong();
  int exit=-1;boolean timedOut=false;String failure="";
  try{if(argv==null||argv.length==0||!COMMANDS.contains(argv[0]))throw new IOException("Command not allowed");String[] cmd=argv.clone();File bin=new File("/system/bin/"+cmd[0]);if(bin.exists())cmd[0]=bin.getPath();
   Process p=new ProcessBuilder(cmd).start();Thread o=pump(p.getInputStream(),new ParcelFileDescriptor.AutoCloseOutputStream(out)),e=pump(p.getErrorStream(),new ParcelFileDescriptor.AutoCloseOutputStream(err));out=null;err=null;
   Thread i=null;if(in!=null){i=pump(new ParcelFileDescriptor.AutoCloseInputStream(in),p.getOutputStream());in=null;}else p.getOutputStream().close();
   if(!p.waitFor(Math.max(1000,timeout),TimeUnit.MILLISECONDS)){timedOut=true;p.destroyForcibly();p.waitFor(3,TimeUnit.SECONDS);}exit=timedOut?-1:p.exitValue();o.join(5000);e.join(5000);if(i!=null)i.join(1000);}
  catch(Exception ex){failure=ex.toString();}
  finally{close(in);close(out);close(err);}
  reply.writeNoException();reply.writeInt(exit);reply.writeInt(timedOut?1:0);reply.writeString(failure);return true;}
 private static Thread pump(InputStream from,OutputStream to){Thread t=new Thread(()->{byte[] b=new byte[65536];try(InputStream f=from;OutputStream o=to){int n;while((n=f.read(b))>0)o.write(b,0,n);}catch(IOException ignored){}},"vision-shell-pump");t.setDaemon(true);t.start();return t;}
 private static void close(Closeable c){if(c!=null)try{c.close();}catch(IOException ignored){}}
}
