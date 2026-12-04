package dev.vision.mobile;

import java.io.File;
import java.nio.file.*;
import java.util.*;

/**
 * Host evidence for phased team mode with real on-device models (llama.cpp via the app's JNI bridge): plan → phases →
 * review per phase, memory on disk, model switching as on the phone. Prints each step, prompt size and peak memory.
 * Not a phone test. Usage: HostPhasedTest <model-dir> <planner.gguf> <coder.gguf> <reviewer.gguf> <workdir> [context]
 */
public class HostPhasedTest {
 static long hwm()throws Exception{for(String l:Files.readAllLines(Paths.get("/proc/self/status")))if(l.startsWith("VmHWM"))return Long.parseLong(l.replaceAll("[^0-9]",""))/1024;return -1;}
 static long peak(){try{return hwm();}catch(Exception e){return -1;}}
 public static void main(String[] a)throws Exception{
  int ctx=a.length>5?Integer.parseInt(a[5]):2048;EmbeddedEngine engine=new EmbeddedEngine(new NativeLlama());engine.configure(ctx,768,4);
  Map<String,File> files=Map.of("planner",new File(a[0],a[1]),"coder",new File(a[0],a[2]),"reviewer",new File(a[0],a[3]));
  ModelRouter r=new ModelRouter(new ModelRouter.Route(EmbeddedEngine.ENDPOINT,"planner"));
  r.assign(ModelRouter.Role.CODER,new ModelRouter.Route(EmbeddedEngine.ENDPOINT,"coder"));r.assign(ModelRouter.Role.EXPERT,new ModelRouter.Route(EmbeddedEngine.ENDPOINT,"coder"));
  r.assign(ModelRouter.Role.REVIEWER,new ModelRouter.Route(EmbeddedEngine.ENDPOINT,"reviewer"));
  int budget=PhasedTeam.budgetFor(ctx,768);int[] maxChars={0};long t0=System.currentTimeMillis();
  PhasedTeam team=new PhasedTeam(new File(a[4]),r,budget);
  ModelRouter.Result res=team.run("Write a small Python command-line to-do list: add a task, list tasks, mark a task done, and save tasks to a JSON file.",null,null,(role,route,prompt)->{
   if(!route.model.equals(engine.loaded())){if(engine.loaded()!=null)engine.unload();engine.load(route.model,files.get(route.model));}
   maxChars[0]=Math.max(maxChars[0],prompt.length());EmbeddedEngine.Result out=engine.complete(route.model,prompt);
   System.out.printf("  [%s] %s prompt=%d chars out=%d tokens %.1fs peak=%dMB%n",role.label,route.model,prompt.length(),out.tokens,out.millis/1000.0,peak());return out.text;},msg->System.out.println("• "+msg),()->false);
  System.out.println("\nPassed="+res.passed+" phases="+res.rounds+" steps="+res.steps.size()+" maxPrompt="+maxChars[0]+" chars (budget "+budget+") total="+(System.currentTimeMillis()-t0)/1000+"s peak="+hwm()+"MB");
  System.out.println("Files: "+String.join(", ",new TreeSet<>(Arrays.asList(new File(a[4]).list()))));
  System.out.println("\nNOTES\n"+team.read("notes.md"));
 }
}
