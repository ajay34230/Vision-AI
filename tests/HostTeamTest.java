package dev.vision.mobile;

import java.io.File;
import java.util.*;

/**
 * Host evidence for team mode: real on-device models (llama.cpp via the app's JNI bridge) run plan → code → review,
 * switching the loaded model between roles exactly as MainActivity.ensureLoaded does. Not a phone test.
 * Usage: HostTeamTest <model-dir> <planner.gguf> <coder.gguf> <reviewer.gguf>
 */
public class HostTeamTest {
 public static void main(String[] a)throws Exception{
  EmbeddedEngine engine=new EmbeddedEngine(new NativeLlama());engine.configure(4096,768,4);
  Map<String,File> files=Map.of("planner",new File(a[0],a[1]),"coder",new File(a[0],a[2]),"reviewer",new File(a[0],a[3]));
  int[] loads={0};
  ModelRouter r=new ModelRouter(new ModelRouter.Route(EmbeddedEngine.ENDPOINT,"planner"));
  r.assign(ModelRouter.Role.CODER,new ModelRouter.Route(EmbeddedEngine.ENDPOINT,"coder"));r.assign(ModelRouter.Role.EXPERT,new ModelRouter.Route(EmbeddedEngine.ENDPOINT,"coder"));
  r.assign(ModelRouter.Role.REVIEWER,new ModelRouter.Route(EmbeddedEngine.ENDPOINT,"reviewer"));
  ModelRouter.Result res=r.run("Write a Python function is_palindrome(s) that ignores case and non-alphanumeric characters, with two example asserts.",null,null,2,(role,route,prompt)->{
   if(!route.model.equals(engine.loaded())){if(engine.loaded()!=null)engine.unload();engine.load(route.model,files.get(route.model));loads[0]++;}
   EmbeddedEngine.Result out=engine.complete(route.model,prompt);System.out.println("  ["+role.label+"/"+route.model+"] "+out.stats()+(out.truncated?" TRUNCATED":""));if(out.truncated)throw new java.io.IOException(role.label+" reply stopped at the output limit");return CompletionGuard.answerOnly(out.text);},
   msg->System.out.println(msg),()->false);
  System.out.println("\n===== REPORT =====\n"+res.report());
  System.out.println("\nmodel loads: "+loads[0]+" • passed: "+res.passed+" • rounds: "+res.rounds);
  if(res.steps.size()<3||loads[0]<3)throw new AssertionError("expected plan, code and review on three models");
  engine.unload();
 }
}
