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
 private static String role="",skills="";
 static synchronized void start(String t,int totalSteps,Runnable stop){title=t;step="Starting…";done=0;total=Math.max(0,totalSteps);started=System.currentTimeMillis();running=true;stopper=stop;role="";skills="";}
 static synchronized void step(String s){if(!running)return;step=s;done++;if(total>0&&done>total)total=done;int i=s==null?-1:s.indexOf(" working on ");if(i>0)role=s.substring(0,i);}
 /** Names of the skills (instruction packs) applied to this job, shown in the activity line; empty when none. */
 static synchronized void skills(String names){skills=names==null?"":names;}
 /** What the person sees while work runs: the job, which team member is active and what it is doing, and the skills in use. */
 static synchronized String header(){StringBuilder b=new StringBuilder(title.isEmpty()?"Working":title);if(!role.isEmpty())b.append(" • ").append(role).append(' ').append(verb(role));if(!skills.isEmpty())b.append(" • Skills: ").append(skills);return b.toString();}
 /** "a, b, c +2" for a long list; paths shortened to the last segment, ".md" dropped. */
 static String names(java.util.Collection<String> all){StringBuilder b=new StringBuilder();int n=0;for(String x:all){if(x==null||x.trim().isEmpty())continue;if(n<3){String t=x.trim();int i=Math.max(t.lastIndexOf('/'),t.lastIndexOf('\\'));t=i>=0?t.substring(i+1):t;if(t.endsWith(".md"))t=t.substring(0,t.length()-3);b.append(n==0?"":", ").append(t);}n++;}if(n>3)b.append(" +").append(n-3);return b.toString();}
 static String verb(String r){switch(r){case "Planner":return "is planning the work";case "Designer":return "is designing the interface";case "Coder":return "is writing the code";case "Expert coder":return "is solving the hard parts";case "Reviewer":return "is reviewing the result";default:return "is working";}}
 static synchronized void finish(){running=false;stopper=null;}
 static synchronized boolean running(){return running;}
 static synchronized void requestStop(){if(stopper!=null)stopper.run();step="Stopping after the current step…";}
 static synchronized String title(){return title;}
 /** Percent 0–100, or -1 when the number of steps is unknown. */
 static synchronized int percent(){return total<=0?-1:Math.min(100,(int)(Math.max(0,done-1)*100L/total));}
 static synchronized String line(long now){long s=Math.max(0,(now-started)/1000);return step+String.format(Locale.ROOT," • %d:%02d",s/60,s%60)+(total>0?" • step "+Math.max(1,done)+" of up to "+total:"");}
}
