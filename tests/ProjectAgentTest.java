package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;import java.util.concurrent.atomic.*;
/** Owner request: autonomous workspace agent with checkpoints, context resets, error recovery, pause/resume/cancel and safeguards. */
public class ProjectAgentTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 /** Replays scripted replies; progress-note requests get a fixed answer. Records every prompt. */
 static final class Script implements ProjectAgent.Model{final Deque<String> replies=new ArrayDeque<>();final List<String> prompts=new ArrayList<>();int notes;
  Script(String... r){replies.addAll(Arrays.asList(r));}
  public String reply(String system,String prompt)throws Exception{if(system.startsWith("You plan the next step")){notes++;return "next: finish the task";}prompts.add(prompt);if(replies.isEmpty())return "ACTION: DONE nothing left";String r=replies.poll();if(r.equals("!fail"))throw new IOException("model crashed");return r;}}
 static File tmp(String n)throws IOException{return Files.createTempDirectory(n).toFile();}
 static ProjectFiles.Local busFleet()throws IOException{File d=tmp("BusFleet");Files.createDirectories(new File(d,"src").toPath());
  Files.write(new File(d,"src/Bus.kt").toPath(),"class Bus(val id: Int) {\n    fun seats() = 40\n}\n".getBytes());
  Files.write(new File(d,"README.md").toPath(),"# BusFleet\nTracks buses.\n".getBytes());
  Files.createDirectories(new File(d,".git").toPath());Files.write(new File(d,".git/config").toPath(),"secret".getBytes());
  Files.write(new File(d,"release.jks").toPath(),new byte[]{1,2,3});
  return new ProjectFiles.Local(d,"BusFleet");}
 public static void main(String[] a)throws Exception{
  // parsing
  ok(ProjectAgent.parse("THOUGHT: look\nACTION: READ src/Bus.kt").line().equals("READ src/Bus.kt"),"parses ACTION line");
  ok(ProjectAgent.parse("<think>x</think>**ACTION:** LIST .").kind.equals("LIST"),"tolerates bold and reasoning");
  ok(ProjectAgent.parse("1. read `src/a.kt`")==null||ProjectAgent.parse("I will read it")==null,"plain prose is not an action");
  ok(ProjectAgent.parse("ACTION: DONE")==null&&ProjectAgent.parse("ACTION: DONE .")==null,"DONE needs a summary");
  ok(ProjectAgent.parse("ACTION: DONE Added it   (only when the whole task is finished; say what you changed)").arg.equals("Added it"),"copied example explanations are dropped");
  ok(ProjectAgent.parse("ACTION: INSERT a/F.kt 12 then the new lines in a ``` block:\n```\nx\n```").arg.equals("a/F.kt 12"),"INSERT with copied instructions still parses");

  ProjectFiles.Local fs=busFleet();File state=tmp("agent");List<String> log=new ArrayList<>();AtomicInteger asked=new AtomicInteger();
  Script m=new Script(
   "THOUGHT: see files\nACTION: LIST .",
   "ACTION: READ src/Bus.kt",
   "ACTION: SEARCH seats",
   "ACTION: EDIT src/Bus.kt\n<<<<<<< SEARCH\n    fun seats() = 40\n=======\n    fun seats() = 52\n>>>>>>> REPLACE",
   "ACTION: WRITE src/Depot.kt\n```kotlin\nclass Depot(val buses: List<Bus>)\n```",
   "ACTION: MKDIR docs",
   "ACTION: RENAME README.md -> docs/README.md",
   "ACTION: DELETE src/Depot.kt",
   "ACTION: READ ../secret.txt",
   "ACTION: READ .git/config",
   "ACTION: WRITE release.jks\n```\nx\n```",
   "ACTION: NOTE seats changed to 52",
   "ACTION: DONE Seats raised to 52 and README moved");
  ProjectAgent ag=new ProjectAgent(fs,state,m,q->{asked.incrementAndGet();return true;},log::add,40,30,100);
  ag.start("Raise the bus seats to 52 and move the README into docs");
  ProjectAgent.Status st=ag.run(null);
  ok(st==ProjectAgent.Status.DONE,"runs to DONE");
  ok(m.prompts.get(0).contains("Task: Raise the bus seats")&&m.prompts.get(0).contains("src/Bus.kt")&&!m.prompts.get(0).contains(".git"),"first prompt: task and overview without hidden files");
  ok(m.prompts.get(2).contains("2|     fun seats() = 40"),"READ shows numbered lines");
  ok(m.prompts.get(3).contains("src/Bus.kt:2: fun seats() = 40"),"SEARCH finds content");
  ok(fs.read("src/Bus.kt").contains("seats() = 52"),"EDIT changed the file");
  ok(!fs.exists("src/Depot.kt")&&asked.get()==1,"DELETE asked for approval and deleted");
  ok(fs.exists("docs/README.md")&&!fs.exists("README.md"),"RENAME moved the file");
  ok(m.prompts.get(9).contains("ERROR: Invalid path"),"'..' refused");
  ok(m.prompts.get(10).contains("Hidden files"),".git refused");
  ok(m.prompts.get(11).contains("Key and secret files"),"keystore refused");
  ok(ag.notes.contains("seats changed to 52"),"NOTE saved");
  for(String p:m.prompts)ok(p.length()<6000,"prompt stays small ("+p.length()+" chars)");
  ok(new File(state,"PROGRESS.md").isFile()&&ag.progress().contains("Seats raised"),"progress report written");
  // undo restores everything
  ag.undoAll();
  ok(fs.read("src/Bus.kt").contains("seats() = 40")&&fs.exists("README.md")&&!fs.exists("docs/README.md")&&!fs.exists("docs")&&!fs.exists("src/Depot.kt"),"Undo restores the workspace");

  // deletion refused by the user
  ProjectFiles.Local fs2=busFleet();Script m2=new Script("ACTION: DELETE src/Bus.kt","ACTION: DONE kept");ProjectAgent ag2=new ProjectAgent(fs2,tmp("a2"),m2,q->false,null);ag2.start("Delete Bus");ag2.run(null);
  ok(fs2.exists("src/Bus.kt")&&m2.prompts.get(1).contains("did not allow"),"refused delete keeps the file");
  ProjectAgent ag2b=new ProjectAgent(fs2,tmp("a2b"),new Script("ACTION: DELETE src/Bus.kt"),null,null);ag2b.start("x");ag2b.run(null);ok(fs2.exists("src/Bus.kt"),"no approver: never deletes");

  // format errors: retry then pause
  Script m3=new Script("I think we should read","Sure!","ok","fine","hmm","yes");ProjectAgent ag3=new ProjectAgent(busFleet(),tmp("a3"),m3,null,null);ag3.start("x");
  ok(ag3.run(null)==ProjectAgent.Status.PAUSED&&m3.prompts.get(2).contains("no ACTION line"),"bad format: reminder, then pause after 3");
  Script m3b=new Script("THOUGHT: I should read Fleet.kt first.","ACTION: READ src/Fleet.kt","ACTION: DONE read it");ProjectFiles.Local fs3=busFleet();fs3.write("app/src/main/Fleet.kt","class Fleet\n");ProjectAgent ag3b=new ProjectAgent(fs3,tmp("a3b"),m3b,null,null);ag3b.start("x");
  ok(ag3b.run(null)==ProjectAgent.Status.DONE&&m3b.prompts.get(1).contains("You answered:\nTHOUGHT: I should read Fleet.kt first.")&&ag3b.recent.get(0).result.startsWith("app/src/main/Fleet.kt (1 lines)"),"a thought without an action is re-asked once; a near-miss path resolves to the unique file");
  // owner host run: a 2B model answered "ACTION: WRITE file" and stopped; the agent asks once for the content
  Script m3c=new Script("ACTION: WRITE docs/Plan.md","# Plan\n\nBuy two buses.\n","ACTION: DONE written");ProjectFiles.Local fs3c=busFleet();ProjectAgent ag3c=new ProjectAgent(fs3c,tmp("a3c"),m3c,null,null);ag3c.start("Write the plan");
  ok(ag3c.run(null)==ProjectAgent.Status.DONE&&fs3c.exists("docs/Plan.md")&&fs3c.read("docs/Plan.md").contains("Buy two buses")&&m3c.prompts.get(1).contains("needs its content"),"WRITE without content: the agent asks for it once and writes the file");
  // repeated action loop
  Script m4=new Script("ACTION: LIST .","ACTION: LIST .","ACTION: LIST .","ACTION: LIST .","ACTION: LIST .","ACTION: LIST .");ProjectAgent ag4=new ProjectAgent(busFleet(),tmp("a4"),m4,null,null);ag4.start("x");
  ok(ag4.run(null)==ProjectAgent.Status.PAUSED&&ag4.lastError.contains("repeating"),"loops detected and paused");
  // model failures: reset, then FAILED, then resume works
  File s5=tmp("a5");Script m5=new Script("!fail","!fail","!fail","!fail","ACTION: DONE recovered");ProjectAgent ag5=new ProjectAgent(busFleet(),s5,m5,null,null);ag5.start("x");
  ok(ag5.run(null)==ProjectAgent.Status.FAILED,"repeated model failures stop the run");
  ok(ag5.run(null)==ProjectAgent.Status.DONE,"resume after failure continues");

  // pause, checkpoint, app restart, resume
  File s6=tmp("a6");ProjectFiles.Local fs6=busFleet();Script m6=new Script("ACTION: LIST .","ACTION: READ README.md","ACTION: WRITE notes.txt\n```\nhello\n```","ACTION: DONE wrote notes");
  ProjectAgent ag6=new ProjectAgent(fs6,s6,m6,null,null);ag6.start("Write notes");AtomicInteger calls=new AtomicInteger();
  ok(ag6.run(()->calls.incrementAndGet()>2)==ProjectAgent.Status.PAUSED&&ag6.step==2,"pause after the current step");
  ProjectAgent again=new ProjectAgent(fs6,s6,m6,null,null);
  ok(again.status==ProjectAgent.Status.PAUSED&&again.step==2&&again.recent.size()==2&&again.task.equals("Write notes"),"checkpoint survives an app restart");
  ok(again.run(null)==ProjectAgent.Status.DONE&&fs6.read("notes.txt").equals("hello\n"),"resume finishes from the checkpoint");
  ok(m6.prompts.get(2).contains("[2] READ README.md"),"resumed prompt keeps the last steps");
  // a crash while RUNNING comes back as PAUSED
  File s7=tmp("a7");ProjectAgent crash=new ProjectAgent(busFleet(),s7,new Script(),null,null);crash.start("x");crash.status=ProjectAgent.Status.RUNNING;crash.save();
  ok(new ProjectAgent(busFleet(),s7,new Script(),null,null).status==ProjectAgent.Status.PAUSED,"interrupted run resumes as paused");
  ok(throwsOnStart(crash),"cannot start a new task over an unfinished one");

  // cancel
  Script m8=new Script("ACTION: LIST .","ACTION: LIST src");ProjectAgent[] ref=new ProjectAgent[1];ProjectAgent.Model canceller=(s,p)->{String r=m8.reply(s,p);ref[0].cancel();return r;};
  ref[0]=new ProjectAgent(busFleet(),tmp("a8"),canceller,null,null);ref[0].start("x");ok(ref[0].run(null)==ProjectAgent.Status.CANCELLED&&ref[0].step==1,"cancel stops after the current step");

  // context reset every N steps
  Script m9=new Script();for(int i=0;i<7;i++)m9.replies.add("ACTION: READ src/Bus.kt "+(i%3+1)+"-"+(i%3+1));m9.replies.add("ACTION: DONE ok");
  ProjectAgent ag9=new ProjectAgent(busFleet(),tmp("a9"),m9,null,null,40,30,3);ag9.start("Read a lot");ag9.run(null);
  ok(m9.notes>=2&&ag9.notes.contains("next: finish the task"),"context reset writes progress notes");
  ok(m9.prompts.get(3).contains("Progress notes:")&&!m9.prompts.get(3).contains("[1] READ"),"after a reset the old steps are dropped");

  // step and write limits
  Script m10=new Script();for(int i=0;i<5;i++)m10.replies.add("ACTION: WRITE f"+i+".txt\n```\nx\n```");ProjectAgent ag10=new ProjectAgent(busFleet(),tmp("a10"),m10,null,null,4,2,100);ag10.start("x");
  ok(ag10.run(null)==ProjectAgent.Status.PAUSED&&m10.prompts.get(3).contains("Write limit"),"write and step limits pause the run");

  // large file: READ windows
  ProjectFiles.Local fs11=busFleet();StringBuilder big=new StringBuilder();for(int i=1;i<=500;i++)big.append("line ").append(i).append('\n');fs11.write("big.txt",big.toString());
  Script m11=new Script("ACTION: READ big.txt","ACTION: READ big.txt 300-320");ProjectAgent ag11=new ProjectAgent(fs11,tmp("a11"),m11,null,null);ag11.start("x");ag11.run(null);
  ok(m11.prompts.get(1).contains("80| line 80")&&!m11.prompts.get(1).contains("81| line 81")&&m11.prompts.get(1).contains("READ big.txt 81-160"),"READ shows 80 lines and how to continue");
  ok(m11.prompts.get(2).contains("300| line 300")&&m11.prompts.get(2).contains("320| line 320")&&!m11.prompts.get(2).contains("321|"),"READ a range");

  // line-number edits for small models
  ProjectFiles.Local fs12=busFleet();Script m12=new Script("ACTION: INSERT src/Bus.kt 2\n```kotlin\n    fun doors() = 2\n```","ACTION: REPLACE Bus.kt 2-2\n```\n    fun seats() = 60\n```","ACTION: INSERT src/Bus.kt 99\n```\nx\n```","ACTION: DONE ok");
  ProjectAgent ag12=new ProjectAgent(fs12,tmp("a12"),m12,null,null);ag12.start("x");ag12.run(null);
  ok(fs12.read("src/Bus.kt").equals("class Bus(val id: Int) {\n    fun seats() = 60\n    fun doors() = 2\n}\n"),"INSERT after a line and REPLACE a line range");
  ok(m12.prompts.get(1).contains("Now lines 1-4:\n1| class Bus(val id: Int) {\n2|     fun seats() = 40\n3|     fun doors() = 2\n4| }"),"after INSERT the model sees the lines around it");
  ProjectFiles.Local fs15=busFleet();Script m15=new Script("ACTION: INSERT src/Bus.kt 3\n```\n    fun doors() = 2\n```");ProjectAgent ag15=new ProjectAgent(fs15,tmp("a15"),m15,null,null);ag15.start("x");ag15.run(null);
  ok(m15.prompts.get(1).contains("Warning: the new indented lines are after line 3 '}'"),"code put after a closing brace is flagged");
  ok(m12.prompts.get(3).contains("has 4 lines; INSERT after 0-4"),"out-of-range INSERT explains the valid range");
  Script m14=new Script("ACTION: DONE all good","ACTION: DONE Nothing needed: seats are already 40");ProjectAgent ag14=new ProjectAgent(busFleet(),tmp("a14"),m14,null,null);ag14.start("x");
  ok(ag14.run(null)==ProjectAgent.Status.DONE&&m14.prompts.get(1).contains("No file has been changed yet")&&ag14.summary.startsWith("Nothing needed"),"DONE without changes is questioned once");
  ProjectFiles.Local fs16=busFleet();Script m16=new Script("ACTION: INSERT src/Bus.kt 2\n```\n    fun doors(): Int {\n```","ACTION: DONE added doors","ACTION: REPLACE src/Bus.kt 3-3\n```\n    fun doors() = 2\n```","ACTION: DONE added doors");ProjectAgent ag16=new ProjectAgent(fs16,tmp("a16"),m16,null,null);ag16.start("x");
  ok(ag16.run(null)==ProjectAgent.Status.DONE&&m16.prompts.get(2).contains("has 2 '{' but 1 '}'")&&fs16.read("src/Bus.kt").contains("fun doors() = 2"),"unbalanced braces are caught before DONE");
  ok(ag12.notes.isEmpty()||!ag12.notes.contains("Done"),"no invented notes");
  ProjectAgent fn=new ProjectAgent(busFleet(),tmp("a13"),new Script(),null,null);fn.recent.add(new ProjectAgent.Step("READ Fleet.kt","app/Fleet.kt (7 lines), lines 1-7:\n1| x"));fn.recent.add(new ProjectAgent.Step("EDIT Fleet.kt","ERROR: SEARCH text not found"));
  String notes=fn.factualNotes("- Insert totalSeats after line 4");ok(notes.contains("- Read app/Fleet.kt (7 lines), lines 1-7")&&notes.contains("- Failed: EDIT Fleet.kt")&&notes.endsWith("- Next: Insert totalSeats after line 4"),"progress notes are built from real steps");
  // long tasks: checkpoints continue automatically, FINISH ends; manual mode waits for "continue"
  ProjectFiles.Local fs17=busFleet();fs17.write("START_HERE.txt","Do B00-01 then B00-02.\n");
  Script m17=new Script("ACTION: READ START_HERE.txt","ACTION: WRITE progress/PROGRESS.md\n```\nB00-01 done\n```","ACTION: DONE B00-01 tools checked","ACTION: WRITE progress/TASK.md\n```\nB00-02\n```","ACTION: DONE B00-02 task file","ACTION: FINISH both done");
  ProjectAgent ag17=new ProjectAgent(fs17,tmp("a17"),m17,null,null);ag17.continuous=true;ag17.start("Read START_HERE.txt and do the tasks");
  ok(ag17.run(null)==ProjectAgent.Status.DONE&&ag17.completed.size()==2&&ag17.completed.get(0).startsWith("B00-01")&&fs17.read("progress/TASK.md").equals("B00-02\n"),"checkpoints continue automatically until FINISH");
  ok(m17.prompts.get(0).contains("Instructions from the files named in the task (follow them step by step):\n=== START_HERE.txt ===\nDo B00-01 then B00-02.")&&m17.prompts.get(5).contains("=== START_HERE.txt ===")&&m17.prompts.get(1).contains("You already have START_HERE.txt")&&m17.prompts.get(1).contains("Files you have read: START_HERE.txt"),"files named in the task are opened first; re-reading is redirected");
  ok(m17.prompts.get(3).contains("Completed so far:\n- B00-01 tools checked")&&m17.prompts.get(3).contains("Files named in the task: START_HERE.txt"),"after a checkpoint the model sees what is completed");
  ok(ProjectAgent.SYSTEM.length()<3000&&ag17.system().contains("Never claim that tests passed"),"long-task rules: one task at a time, no invented test results");
  File s19=tmp("a19");Script m19=new Script("ACTION: WRITE a.txt\n```\na\n```","ACTION: DONE B00-01 read rules","ACTION: WRITE b.txt\n```\nb\n```","ACTION: DONE B00-02 next");ProjectAgent ag19=new ProjectAgent(busFleet(),s19,m19,null,null);ag19.continuous=true;ag19.autoContinue=false;ag19.start("pack");
  ok(ag19.run(null)==ProjectAgent.Status.PAUSED&&ag19.lastError.contains("say continue"),"manual mode waits after each checkpoint");
  ProjectAgent back=new ProjectAgent(busFleet(),s19,m19,null,null);ok(back.continuous&&!back.autoContinue&&back.completed.size()==1,"checkpoint mode and completed list survive a restart");
  ok(back.run(null)==ProjectAgent.Status.PAUSED&&back.completed.size()==2,"continue runs the next small task");
  ProjectFiles.Local fs20=busFleet();Script m20=new Script("ACTION: READ docs/TOOLS.md","ACTION: INSERT docs/TOOLS.md 12\n```\n- read files\n```","ACTION: DONE tools listed");ProjectAgent ag20=new ProjectAgent(fs20,tmp("a20"),m20,null,null);ag20.start("Write docs/TOOLS.md");ag20.run(null);
  ok(m20.prompts.get(1).contains("ACTION: WRITE docs/TOOLS.md")&&fs20.read("docs/TOOLS.md").equals("- read files\n"),"missing file: READ explains how to create it, INSERT creates it");
  ProjectFiles.Local fs21=busFleet();fs21.write("progress/PROGRESS.md","# Progress\n");Script m21=new Script("ACTION: WRITE docs/TOOLS.md\n```\n- read\n```","ACTION: DONE B00-01 tools listed","ACTION: DONE B00-01 tools listed","ACTION: FINISH ok");
  ProjectAgent ag21=new ProjectAgent(fs21,tmp("a21"),m21,null,null);ag21.continuous=true;ag21.start("pack");ag21.run(null);
  ok(ag21.completed.size()==1&&m21.prompts.get(3).contains("Not a checkpoint")&&fs21.read("progress/PROGRESS.md").matches("(?s)# Progress\n- \\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d B00-01 tools listed \\(checkpoint 1\\)\n"),"each checkpoint is logged in the project's PROGRESS.md; empty or repeated checkpoints are refused");
  ag21.status=ProjectAgent.Status.PAUSED;ag21.undoAll();ok(fs21.read("progress/PROGRESS.md").equals("# Progress\n"),"undo also restores the progress file");
  ok(ProjectAgent.block("\n```md\n# Tools\n- read\n").equals("# Tools\n- read\n")&&ProjectAgent.block("```\nx\n```\nthanks").equals("x\n")&&ProjectAgent.block("\nplain text\n").equals("plain text\n"),"content blocks: closed, cut-off and plain");
  ProjectFiles.Local fs22=busFleet();Script m22=new Script("ACTION: WRITE n.md\n```\nhi\n```","ACTION: READ n.md","ACTION: READ n.md","ACTION: FINISH ok");ProjectAgent ag22=new ProjectAgent(fs22,tmp("a22"),m22,null,null);ag22.continuous=true;ag22.start("x");ag22.run(null);
  ok(m22.prompts.get(3).contains("You already read this part of n.md and it has not changed"),"re-reading an unchanged file is redirected");
  ProjectFiles.Local fs23=busFleet();fs23.write("START_HERE.txt","Open blueprint/B00.md and do its tasks.\n");fs23.write("blueprint/B00.md","B00-01: write a.txt\nB00-02: write b.txt\n");
  Script m23=new Script("ACTION: READ blueprint/B00.md","ACTION: WRITE a.txt\n```\na\n```","ACTION: DONE B00-01 a.txt","ACTION: READ blueprint/B00.md","ACTION: FINISH ok");ProjectAgent ag23=new ProjectAgent(fs23,tmp("a23"),m23,null,null);ag23.continuous=true;ag23.start("Read START_HERE.txt");ag23.run(null);
  ok(m23.prompts.get(3).contains("=== blueprint/B00.md ===\nB00-01: write a.txt")&&m23.prompts.get(4).contains("You already have blueprint/B00.md"),"the phase file the instructions point to stays in view after a context reset");
  ok(m23.prompts.get(1).contains("Current small task: B00-01 write a.txt")&&m23.prompts.get(3).contains("Current small task: B00-02 write b.txt"),"the next unfinished micro-task is named from the instruction files");
  System.out.println(failed==0?"ProjectAgentTest: all passed":"ProjectAgentTest: "+failed+" FAILED");ok("B00-01 Listed tools".equals(ProjectAgent.parse("ACTION: DONE B00-01 <Listed tools>").arg),"copied <angle brackets> are removed from checkpoint summaries");
  if(failed>0)System.exit(1);}
 static boolean throwsOnStart(ProjectAgent a){try{a.start("other");return false;}catch(IOException e){return true;}}
}
