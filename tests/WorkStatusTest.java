package dev.vision.mobile;

/** Background work status: steps, honest percent, stop handler, manifest/service wiring. */
public class WorkStatusTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 public static void main(String[] a)throws Exception{
  boolean[] stopped={false};
  WorkStatus.start("Team task",4,()->stopped[0]=true);ok(WorkStatus.running()&&WorkStatus.percent()==0,"started");
  WorkStatus.step("Planner working");WorkStatus.step("Coder working");ok(WorkStatus.percent()==25&&WorkStatus.line(System.currentTimeMillis()).startsWith("Coder working • 0:00 • step 2 of up to 4"),"percent from completed steps: "+WorkStatus.line(System.currentTimeMillis()));
  for(int i=0;i<5;i++)WorkStatus.step("x");ok(WorkStatus.percent()<=100&&WorkStatus.percent()>=85,"never over 100");
  WorkStatus.requestStop();ok(stopped[0]&&WorkStatus.line(System.currentTimeMillis()).startsWith("Stopping"),"stop handler");
  WorkStatus.finish();ok(!WorkStatus.running(),"finished");WorkStatus.step("late");ok(!WorkStatus.running(),"no steps after finish");
  WorkStatus.start("Reply",0,null);ok(WorkStatus.percent()==-1&&!WorkStatus.line(0).contains("step"),"unknown total is indeterminate");WorkStatus.requestStop();WorkStatus.finish();
  WorkStatus.start("Team task",0,null);ok(WorkStatus.header().equals("Team task"),"header without role: "+WorkStatus.header());
  WorkStatus.step("Planner working on model-a…");ok(WorkStatus.header().equals("Team task • Planner is planning the work"),WorkStatus.header());
  WorkStatus.skills(WorkStatus.names(java.util.Arrays.asList("skills/react-ui/SKILL.md","tests.md","a","b","c")));WorkStatus.step("Expert coder working on m…");
  ok(WorkStatus.header().equals("Team task • Expert coder is solving the hard parts • Skills: SKILL, tests, a +2"),WorkStatus.header());
  WorkStatus.finish();WorkStatus.start("Reply",0,null);ok(WorkStatus.header().equals("Reply"),"role and skills reset for the next job");WorkStatus.finish();
  String m=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/AndroidManifest.xml")));
  ok(m.contains("FOREGROUND_SERVICE_SPECIAL_USE")&&m.contains(".WorkService")&&m.contains("PROPERTY_SPECIAL_USE_FGS_SUBTYPE"),"service declared");
  String ws=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/dev/vision/mobile/WorkService.java")));
  ok(ws.contains("PARTIAL_WAKE_LOCK")&&ws.contains("releaseCpu()")&&m.contains("android.permission.WAKE_LOCK")&&m.contains("REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"),"owner request: work keeps running when the app is minimised (CPU kept awake while work runs, battery exemption asked once)");
  String ui=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")));
  int starts=ui.split("showWork\\(\\);",-1).length-1,finishes=ui.split("WorkStatus.finish\\(\\)",-1).length-1;
  ok(starts==7&&ui.contains("WorkStatus.start(\"Testing \"+testTarget")&&finishes>=9&&ui.contains("WorkStatus.start(video?\"Creating video\":keyframes>1?\"Creating animation\"")&&ui.contains("NativeImage.cancel();});showWork()")&&ui.contains("private void showWork(){WorkService.show(this);"),"team, GitHub coder, chat, batch and image generation and app testing and speech run in the service ("+starts+"/"+finishes+")");
  ok(ui.contains("teamProgress(msg,false,false)")&&ui.contains("teamProgress(\"\",true,true)")&&ui.contains("areAnimatorsEnabled()")&&ui.contains("animateLastTurn=true;renderChat();"),"progress card and animations wired");
  System.out.println("WorkStatusTest passed "+checks);
 }
}
