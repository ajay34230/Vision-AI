package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Host evidence for the Agent (Tools page plan → edit) with real local models, through the same path the app uses:
 * the embedded branch of ModelClient.complete (agent output budget, requireFinished, answerOnly) → AgentEngine.plan / propose. Task: add a function to
 * an existing Python file without losing the existing one. Prints per model: plan ok, edit format ok, kept old code,
 * added new code, compiles. Usage: HostAgentTest <models-dir> <threads> <id> [id...]
 */
public class HostAgentTest {
 public static void main(String[] a)throws Exception{
  File models=new File(a[0]);int threads=Integer.parseInt(a[1]);
  EmbeddedEngine engine=new EmbeddedEngine(new NativeLlama());engine.configure(4096,1024,threads);
  StringBuilder table=new StringBuilder("| Model | Plan | Edit format | Kept add() | Added is_even() | Compiles | Seconds | Problem |\n|---|---|---|---|---|---|---|---|\n");
  for(int i=2;i<a.length;i++){String id=a[i];ModelCatalog.Entry e=ModelCatalog.find(id);File f=new File(models,e.file);
   if(!f.isFile()){table.append("| ").append(id).append(" | not downloaded |||||||\n");continue;}
   engine.load(id,f);long t0=System.currentTimeMillis();
   Path dir=Files.createTempDirectory("agent");Workspace w=new Workspace(dir.toFile());w.write("math_utils.py","def add(a, b):\n    return a + b\n");
   // same as ModelClient.complete for the embedded endpoint (ModelClient itself needs Android's org.json)
   AgentEngine.Provider p=prompt->CompletionGuard.answerOnly(EmbeddedEngine.requireFinished(engine.complete(id,prompt,EmbeddedEngine.AGENT_OUTPUT)));
   String task="Add a function is_even(n) to math_utils.py that returns True when n is even, otherwise False.";
   String plan="",problem="";boolean planOk=false,fmt=false,kept=false,added=false,compiles=false;
   try{plan=AgentEngine.plan(p,task,"",w.list());planOk=true;}catch(Exception ex){problem="plan: "+ex.getMessage();if(engine.last()!=null)System.out.println("RAW PLAN TAIL: "+engine.last().text.substring(Math.max(0,engine.last().text.length()-700)).replace("\n","⏎"));}
   if(planOk)try{AgentEngine.Edit ed=AgentEngine.propose(p,w,task,plan,"math_utils.py","");fmt=true;
     kept=ed.content.contains("def add(");added=ed.content.contains("def is_even(");
     Path py=dir.resolve("check.py");Files.write(py,ed.content.getBytes("UTF-8"));Process pr=new ProcessBuilder("python3","-c","import ast,sys;ast.parse(open(sys.argv[1]).read())",py.toString()).redirectErrorStream(true).start();compiles=pr.waitFor()==0;
     if(!kept||!added||!compiles)problem="content: "+ed.content.replace("\n","⏎").substring(0,Math.min(160,ed.content.length()));}
    catch(Exception ex){problem="edit: "+ex.getMessage()+(engine.last()!=null?" | raw: "+engine.last().text.replace("\n","⏎").substring(0,Math.min(200,engine.last().text.length())):"");}
   long s=(System.currentTimeMillis()-t0)/1000;
   table.append(String.format("| %s | %s | %s | %s | %s | %s | %d | %s |%n",id,yn(planOk),yn(fmt),yn(kept),yn(added),yn(compiles),s,problem.replace("|","/")));
   System.out.println("=== "+id+" plan:\n"+plan.substring(0,Math.min(400,plan.length()))+"\n--- "+problem);}
  System.out.println("\nHOST AGENT REPORT\n"+table);
 }
 static String yn(boolean b){return b?"yes":"no";}
}
