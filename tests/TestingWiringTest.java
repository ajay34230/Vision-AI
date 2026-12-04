package dev.vision.mobile;

import java.nio.file.*;

/** Source checks that the Testing page's controls reach the real engine and that the approval rule cannot be bypassed. */
public final class TestingWiringTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static String body(String src,String start){int i=src.indexOf(start);if(i<0)throw new AssertionError("missing "+start);int j=src.indexOf("\n private ",i+start.length());return src.substring(i,j<0?src.length():j);}
 public static void main(String[] a)throws Exception{String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")));
  String approve=body(ui,"private boolean approveDeviceCommand(");ok(!approve.contains("agentFlag")&&!approve.contains("agentAutopilot")&&!approve.contains("approveOrAuto")&&approve.contains("l.await(5,java.util.concurrent.TimeUnit.MINUTES)")&&approve.contains("return false;"),"device approvals always wait for the owner, never autopilot");
  ok(ui.contains("root=pages.get(\"Testing\")")&&ui.contains("setupTesting();")&&java.util.Arrays.asList(StudioUi.PAGES).contains("Testing")&&java.util.Arrays.asList(StudioUi.sections("Projects")).contains("Testing"),"Testing page registered");
  ok(ui.contains("testing().run(o,this::approveDeviceCommand")&&ui.contains("new AppExplorer(")==false&&ui.contains("testing().requestStop();WorkStatus.requestStop()"),"Start runs the engine through TestingSession; emergency stop wired");
  ok(ui.contains("testing().inspectionRun(testApk)")&&ui.contains("testing().installWithShell(")&&ui.contains("testing().installWithPrompt(")&&ui.contains("testing().console(line,this::approveDeviceCommand)")&&ui.contains("testing().export(dir,out)"),"inspect, install, console and export call real code");
  ok(ui.contains("t.uninstall(testTarget)")&&body(ui,"private void setupTesting(").contains("setTitle(\"Uninstall \"+testTarget+\"?\")"),"uninstall asks first");
  ok(ui.contains("if(r==IMPORT_APK)")&&ui.contains("if(r==EXPORT_TEST)"),"file picker results handled");
  ok(ui.contains("explainIssue(dir,i)")&&ui.contains("fixIssue(dir,i)")&&ui.contains("runGitCoder(t,o,false,rep->afterFix(rep,repo,issue.title))")&&ui.contains("sync.downloadApk(repo,a.id,testing().apks,GithubSync.HTTPS_STORAGE)"),"AI explanation and fix → build → reinstall → retest wired");
  ok(ui.contains("if(after!=null)after.accept(rep);"),"GitHub coder hands its report to the fix loop");
  ok(body(ui,"private void explainIssue(").contains("localMode.isChecked()&&!local"),"strict local mode refuses an online model for analysis");
  ok(ui.contains("showPage(\"Testing\");startAppTest();return;"),"repository chat command 'test the app'");
  String session=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/TestingSession.java")));ok(session.contains("setPackage(c.getPackageName())")&&session.contains("RECEIVER_NOT_EXPORTED")==false,"installer result intent is explicit");
  ok(ui.contains("registerReceiver(installReceiver,f,Context.RECEIVER_NOT_EXPORTED)"),"Android 14 receiver flag");
  System.out.println("TestingWiringTest passed ("+checks+" checks)");}
}
