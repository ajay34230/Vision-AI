package dev.vision.mobile;

import java.util.Locale;

/**
 * Background work progress (team runs, chat replies, batch agents) shared between the UI and {@link WorkService}.
 * One job at a time, matching the app's single "busy" model. Steps are counted from real calls; the total is an
 * upper bound only when known, otherwise progress is shown as indeterminate. Android-free.
 */
final class WorkStatus {
 private WorkStatus(){}
 private static String title="",step="";private static int done,total;private static long started;private static boolean running;private static Runnable stopper;
 static synchronized void start(String t,int totalSteps,Runnable stop){title=t;step="Starting…";done=0;total=Math.max(0,totalSteps);started=System.currentTimeMillis();running=true;stopper=stop;}
 static synchronized void step(String s){if(!running)return;step=s;done++;if(total>0&&done>total)total=done;}
 static synchronized void finish(){running=false;stopper=null;}
 static synchronized boolean running(){return running;}
 static synchronized void requestStop(){if(stopper!=null)stopper.run();step="Stopping after the current step…";}
 static synchronized String title(){return title;}
 /** Percent 0–100, or -1 when the number of steps is unknown. */
 static synchronized int percent(){return total<=0?-1:Math.min(100,(int)(Math.max(0,done-1)*100L/total));}
 static synchronized String line(long now){long s=Math.max(0,(now-started)/1000);return step+String.format(Locale.ROOT," • %d:%02d",s/60,s%60)+(total>0?" • step "+Math.max(1,done)+" of up to "+total:"");}
}
