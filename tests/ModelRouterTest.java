package dev.vision.mobile;

import java.io.IOException;
import java.util.*;

/** Team mode: role selection, per-role routes, review loop with escalation, honest outcomes. */
public class ModelRouterTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 public static void main(String[] a)throws Exception{
  ok(ModelRouter.codingRole("add a button that shows a toast")==ModelRouter.Role.CODER,"simple → coder");
  ok(ModelRouter.codingRole("Fix the crash when rotating")==ModelRouter.Role.EXPERT&&ModelRouter.codingRole("refactor the sync architecture")==ModelRouter.Role.EXPERT,"hard/bug → expert");
  ok(ModelRouter.needsDesign("Build a landing page with a dark theme")&&ModelRouter.needsDesign("improve the UI.")&&!ModelRouter.needsDesign("build a quick sort in kotlin")&&!ModelRouter.needsDesign("guide the user"),"design detection (whole word ui)");
  ok(ModelRouter.passed("VERDICT: PASS\n")&&ModelRouter.passed("\n verdict:pass")&&!ModelRouter.passed("VERDICT: FIX\n1. x")&&!ModelRouter.passed("Looks good, PASS")&&!ModelRouter.passed(null),"verdict parsing is strict");
  ok(ModelRouter.passed("<think>\n\n</think>\n\nVERDICT: PASS\nNo issues")&&ModelRouter.passed("**VERDICT: PASS**")&&!ModelRouter.passed("a\nb\nc\nVERDICT: PASS"),"verdict after reasoning/markdown; not buried");
  ok(ModelRouter.trimEcho("def f(): pass  # long enough answer text here\n\nPREVIOUS ANSWER\ndef f(): pass").equals("def f(): pass  # long enough answer text here")&&ModelRouter.trimEcho("<think>x</think>ok").equals("ok"),"echo trimmed");
  ModelRouter.Route def=new ModelRouter.Route("https://api.example.com/v1/chat/completions","general"),local=new ModelRouter.Route(EmbeddedEngine.ENDPOINT,"Qwen2.5-Coder-1.5B");
  ok(ModelRouter.Route.parse(local.serialize()).model.equals("Qwen2.5-Coder-1.5B")&&ModelRouter.Route.parse("bad")==null&&local.embedded()&&local.toString().startsWith("on-device"),"route serialize");
  ModelRouter r=new ModelRouter(def);r.assign(ModelRouter.Role.CODER,local);r.assign(ModelRouter.Role.REVIEWER,new ModelRouter.Route(def.endpoint,"reviewer-model"));
  ok(r.route(ModelRouter.Role.PLANNER)==def&&r.route(ModelRouter.Role.CODER)==local,"fallback and assignment");
  // Review loop: first review fails, fix escalates to expert, second passes.
  List<String> calls=new ArrayList<>();int[] reviews={0};
  ModelRouter.Caller caller=(role,route,prompt)->{calls.add(role+"@"+route.model);ok(prompt.startsWith("You are the "+role.label),"skill prompt for "+role);
   if(role==ModelRouter.Role.REVIEWER)return ++reviews[0]==1?"VERDICT: FIX\n1. null check missing":"VERDICT: PASS";
   if(role==ModelRouter.Role.EXPERT)ok(prompt.contains("null check missing")&&prompt.contains("PREVIOUS ANSWER\ncode v1"),"findings sent back");
   return role==ModelRouter.Role.CODER?"code v1":role==ModelRouter.Role.EXPERT?"code v2":"plan text";};
  List<String> progress=new ArrayList<>();
  ModelRouter.Result res=r.run("add a settings screen toggle",null,null,3,caller,progress::add,()->false);
  ok(res.passed&&res.rounds==2&&res.output.equals("code v2"),"passes after fix");
  ok(calls.equals(List.of("PLANNER@general","DESIGNER@general","CODER@Qwen2.5-Coder-1.5B","REVIEWER@reviewer-model","EXPERT@general","REVIEWER@reviewer-model")),"call order "+calls);
  ok(res.steps.size()==6&&res.steps.get(3).outcome.equals("FIX requested")&&res.steps.get(5).outcome.equals("PASS")&&progress.size()==6,"steps recorded");
  ok(res.report().startsWith("Reviewer: PASS after 2 round(s)"),"report");
  // Never passes → honest failure with open review.
  ModelRouter.Result fail=r.run("write a sorter",null,ModelRouter.Role.CODER,2,(role,route,p)->role==ModelRouter.Role.REVIEWER?"VERDICT: FIX\n1. wrong":"x",null,null);
  ok(!fail.passed&&fail.rounds==2&&fail.report().contains("did not pass")&&fail.report().contains("OPEN REVIEW"),"honest failure");
  // Manual forced expert, stop, missing model, empty reply.
  List<String> c2=new ArrayList<>();r.run("tiny",null,ModelRouter.Role.EXPERT,1,(role,route,p)->{c2.add(role.name());return role==ModelRouter.Role.REVIEWER?"VERDICT: PASS":"ok";},null,null);ok(c2.contains("EXPERT")&&!c2.contains("CODER"),"manual role");
  try{r.run("x",null,null,1,(role,route,p)->"x",null,()->true);ok(false,"stop");}catch(java.io.InterruptedIOException e){ok(true,"stopped");}
  try{new ModelRouter(null).run("x",null,null,1,(role,route,p)->"x",null,null);ok(false,"no model");}catch(IOException e){ok(e.getMessage().contains("No model for Planner"),"no model message");}
  try{r.run("x",null,null,1,(role,route,p)->" ",null,null);ok(false,"empty");}catch(IOException e){ok(e.getMessage().contains("empty reply"),"empty reply");}
  try{r.run("  ",null,null,1,(role,route,p)->"x",null,null);ok(false,"blank task");}catch(IOException e){ok(true,"blank task");}
  // Built-in skills: role defaults + keyword matches within budget; on-device steps get a smaller budget.
  List<String> ids=new ArrayList<>();for(BuiltinSkills.Skill k:BuiltinSkills.pick(ModelRouter.Role.EXPERT,"fix the crash in my android activity",2000))ids.add(k.id);
  ok(ids.get(0).equals("android")&&ids.contains("debugging")&&ids.contains("clean-code")&&!ids.contains("ui-design"),"skills picked "+ids);
  ok(BuiltinSkills.pick(ModelRouter.Role.DESIGNER,"design a login screen",2000).get(0).id.equals("ui-design"),"designer skill");
  ok(BuiltinSkills.guidance(ModelRouter.Role.CODER,"x",0).isEmpty()&&BuiltinSkills.guidance(ModelRouter.Role.CODER,"python script",400).length()<=420,"budget respected");
  for(BuiltinSkills.Skill k:BuiltinSkills.ALL_SKILLS)ok(!k.roles.isEmpty()&&k.text.length()<400,"skill short: "+k.id);
  String[] seen=new String[1];new ModelRouter(local).run("python script",null,null,1,(role,route,p)->{if(role==ModelRouter.Role.CODER)seen[0]=p;return role==ModelRouter.Role.REVIEWER?"VERDICT: PASS":"ok";},null,null);
  ok(seen[0].contains("Guidelines:")&&seen[0].contains("Python:")&&seen[0].indexOf("Guidelines:")<seen[0].indexOf("Request:"),"guidance in prompt");
  String ui=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),java.nio.charset.StandardCharsets.UTF_8);
  ok(ui.contains("r.run(t,refsBox[0],forced,3,")&&ui.contains("ensureLoaded(")&&ui.contains("teamAssign("),"team mode wired");
  System.out.println("ModelRouterTest passed "+checks);
 }
}
