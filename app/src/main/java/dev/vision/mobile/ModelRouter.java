package dev.vision.mobile;

import java.io.IOException;
import java.util.*;
import java.util.function.*;

/**
 * Team mode: each step of a task goes to the model assigned to its role — planner, designer, coder, expert coder,
 * reviewer — and the reviewer's findings go back to the coder until the reviewer passes the work or the round limit is
 * reached. Roles can be chosen automatically (from the task text) or fixed by the user. Every step is recorded with
 * the model used, time and outcome; nothing is reported as passed unless the reviewer said PASS. Android-free.
 */
final class ModelRouter {
 enum Role {
  PLANNER("Planner","Break the request into a short, ordered plan. List requirements, files to touch, risks and how to verify. No code."),
  DESIGNER("Designer","Specify the user interface: screens, layout, components, spacing, colours, states (empty, loading, error) and accessibility. Be concrete; no code unless asked."),
  CODER("Coder","Write complete, working code that follows the plan. Keep existing behaviour, handle errors and edge cases, and do not leave placeholders or TODOs."),
  EXPERT("Expert coder","Solve the hard parts: architecture, concurrency, performance, security and tricky bugs. Explain key decisions briefly, then give complete code."),
  REVIEWER("Reviewer","Inspect the work against the request and plan. Look for bugs, missing requirements, crashes, security issues and broken edge cases. "
   +"Answer with the first line exactly 'VERDICT: PASS' or 'VERDICT: FIX', then a numbered list of concrete problems and fixes (empty for PASS).");
  final String label,skill;Role(String l,String s){label=l;skill=s;}
 }
 /** Where one role's requests go. Keys are never stored here. */
 static final class Route {
  final String endpoint,model;
  Route(String endpoint,String model){this.endpoint=endpoint==null?"":endpoint.trim();this.model=model==null?"":model.trim();}
  boolean embedded(){return EmbeddedEngine.ENDPOINT.equals(endpoint);}
  @Override public String toString(){return (embedded()?"on-device ":"")+model;}
  String serialize(){return endpoint+"\t"+model;}
  static Route parse(String s){if(s==null||!s.contains("\t"))return null;String[] p=s.split("\t",2);return p[0].isEmpty()||p[1].isEmpty()?null:new Route(p[0],p[1]);}
 }
 /** Sends one prompt to a route. */
 interface Caller{String call(Role role,Route route,String prompt)throws IOException;}
 /** Runs a whole team task (all at once, or in phases). */
 interface Runner{Result go(Caller caller,Consumer<String> progress,BooleanSupplier stopped)throws IOException;}
 static final class Step {
  final Role role;final String model,outcome;final long millis;/** The route used (endpoint + model, never a key), for per-model results. */final Route route;
  Step(Role role,Route route,String outcome,long millis){this.role=role;this.route=route;this.model=route.toString();this.outcome=outcome;this.millis=millis;}
  @Override public String toString(){return role.label+" • "+model+" • "+outcome+" • "+String.format(Locale.ROOT,"%.1f s",millis/1000.0);}
 }
 static final class Result {
  final String plan,design,output,review;final boolean passed;final int rounds;final List<Step> steps;
  Result(String plan,String design,String output,String review,boolean passed,int rounds,List<Step> steps){this.plan=plan;this.design=design;this.output=output;this.review=review;this.passed=passed;this.rounds=rounds;this.steps=steps;}
  String report(){StringBuilder b=new StringBuilder();b.append(passed?"Reviewer: PASS after "+rounds+" round(s)":"Reviewer did not pass the work after "+rounds+" round(s) — review the open issues below").append("\n\nSteps:\n");for(Step s:steps)b.append("• ").append(s).append('\n');
   b.append("\nPLAN\n").append(plan);if(!design.isEmpty())b.append("\n\nDESIGN\n").append(design);b.append("\n\nRESULT\n").append(output);if(!passed)b.append("\n\nOPEN REVIEW\n").append(review);return b.toString();}
 }

 private final EnumMap<Role,Route> routes=new EnumMap<>(Role.class);private Route fallback;
 ModelRouter(Route fallback){this.fallback=fallback;}
 /** Characters of built-in skill guidance per step (0 = none). Small for on-device models. */
 private int skillBudget=900;private String currentTask="";
 void skillBudget(int chars){skillBudget=Math.max(0,chars);}
 void setFallback(Route r){fallback=r;}
 void assign(Role role,Route route){if(route==null)routes.remove(role);else routes.put(role,route);}
 Route assigned(Role role){return routes.get(role);}
 /** The route a role uses: its own assignment, else the default model. */
 Route route(Role role){Route r=routes.get(role);return r!=null?r:fallback;}

 private static final String[] DESIGN={"design","ui","ux","layout","screen","theme","colour","color","style","css","animation","logo","landing page","responsive","figma","mockup","icon"};
 private static final String[] HARD={"architecture","concurren","thread","race","deadlock","performance","optimi","memory leak","security","encrypt","refactor","migrat","algorithm","complex","multi-file","database","sync","crash","native","jni","compiler"};
 private static final String[] BUG={"bug","error","fix","exception","crash","not working","fails","failing","broken","stack trace","debug"};
 static boolean needsDesign(String task){return containsAny(task,DESIGN);}
 /** Auto mode: the expert coder for hard or long tasks and bug hunts, otherwise the coder. */
 static Role codingRole(String task){String t=task==null?"":task;return containsAny(t,HARD)||containsAny(t,BUG)||t.length()>1500?Role.EXPERT:Role.CODER;}
 private static final String[] BUILD={"build","create","make","write","implement","develop","code ","program","refactor","fix","debug","design","convert","port ","optimi","add "};
 private static final String[] TARGET={"app","application","code","function","program","script","website","web page","api","game","class","module","bug","project","database","server","backend","frontend","algorithm","feature","component","library","android","python","java","kotlin","c++","html","css","sql","react","flutter","plugin","bot"};
 private static final String[] BIG={"complete","full ","entire","whole","from scratch","production","step by step","end to end","end-to-end","with login","authentication","multiple","several"};
 /**
  * Chat auto-Team: a request to build or fix software that is also hard (expert words, a bug hunt, a long or
  * multi-part spec, or "complete/from scratch"). Questions, small snippets and everyday chat stay in normal chat.
  */
 static boolean hardChatTask(String text){if(text==null)return false;String t=text.trim();if(t.length()<25)return false;
  if(!containsAny(t,BUILD)||!containsAny(t,TARGET))return false;
  int parts=0;for(String line:t.split("\n"))if(line.trim().matches("^([-*•]|\\d+[.)]).+"))parts++;
  return codingRole(t)==Role.EXPERT||containsAny(t,BIG)||parts>=3||t.length()>400;}
 private static boolean containsAny(String text,String[] words){String t=" "+(text==null?"":text.toLowerCase(Locale.ROOT))+" ";for(String w:words){String p=w.length()<=3?" "+w+" ":w;if(t.contains(p)||(w.length()<=3&&(t.contains(" "+w+",")||t.contains(" "+w+"."))))return true;}return false;}
 /** PASS only if the first verdict line (after any reasoning block, within the first lines) says PASS. */
 static boolean passed(String review){if(review==null)return false;String r=stripThink(review);int seen=0;for(String line:r.split("\n")){String l=line.trim().replace("*","").replace("#","").trim();if(l.isEmpty())continue;String u=l.toUpperCase(Locale.ROOT).replace(" ","");if(u.startsWith("VERDICT:"))return u.startsWith("VERDICT:PASS");if(++seen>=3)return false;}return false;}
 static String stripThink(String s){String t=s.stripLeading();if(t.startsWith("<think>")){int e=t.indexOf("</think>");return e<0?"":t.substring(e+8);}return s;}
 /** Small models sometimes echo the prompt's section labels; keep only the answer before an echoed label. */
 static String trimEcho(String out){String o=stripThink(out);for(String marker:new String[]{"PREVIOUS ANSWER","REVIEW FINDINGS","\nRequest:\n","\nPlan:\n"}){int i=o.indexOf(marker);if(i>40)o=o.substring(0,i);}return o.trim();}

 /**
  * Runs plan → (design) → code → review → fix… Stops at PASS or after {@code maxRounds} reviews. {@code forced} picks the
  * coding role manually (null = automatic). {@code progress} receives one line per step; {@code stopped} is checked between steps.
  */
 Result run(String task,String context,Role forced,int maxRounds,Caller caller,Consumer<String> progress,BooleanSupplier stopped)throws IOException{
  if(task==null||task.trim().isEmpty())throw new IOException("Describe the task first");
  currentTask=task;int rounds=Math.max(1,Math.min(4,maxRounds));List<Step> steps=new ArrayList<>();String ctx=context==null||context.isEmpty()?"":"\n\nProject context (reference only):\n"+context;
  String plan=step(Role.PLANNER,"Request:\n"+task+ctx,caller,steps,progress,stopped);
  String design="";if(needsDesign(task))design=step(Role.DESIGNER,"Request:\n"+task+"\n\nPlan:\n"+plan,caller,steps,progress,stopped);
  Role coder=forced!=null?forced:codingRole(task);
  String brief="Request:\n"+task+"\n\nPlan:\n"+plan+(design.isEmpty()?"":"\n\nDesign:\n"+design)+ctx;
  String output=step(coder,brief,caller,steps,progress,stopped);String review="";boolean ok=false;int done=0;
  for(int r=1;r<=rounds;r++){
   review=step(Role.REVIEWER,"Request:\n"+task+"\n\nPlan:\n"+plan+"\n\nWork to review:\n"+output,caller,steps,progress,stopped);done=r;
   if(passed(review)){ok=true;break;}
   if(r==rounds)break;
   Role fixer=Role.EXPERT; // a failed review always goes to the expert coder
   output=step(fixer,"Request:\n"+task+"\n\nPREVIOUS ANSWER\n"+output+"\n\nREVIEW FINDINGS\n"+stripThink(review).trim()+"\n\nReturn only the complete corrected answer. Fix every finding, keep what already works, and do not repeat these instructions or section titles.",caller,steps,progress,stopped);
  }
  return new Result(plan,design,output,review,ok,done,steps);
 }
 /** The task text used to pick built-in skills for each step (PhasedTeam sets it before asking). */
 void task(String t){currentTask=t==null?"":t;}
 /** One role step: route, role instructions, skills, clean-up and step record. Used by run() and by PhasedTeam. */
 String step(Role role,String body,Caller caller,List<Step> steps,Consumer<String> progress,BooleanSupplier stopped)throws IOException{
  if(stopped!=null&&stopped.getAsBoolean())throw new java.io.InterruptedIOException("Stopped by you");
  Route r=route(role);if(r==null||r.endpoint.isEmpty()||r.model.isEmpty())throw new IOException("No model for "+role.label+". Choose a default model or assign one in Team settings.");
  if(progress!=null)progress.accept(role.label+" working on "+r+"…");
  long t0=System.currentTimeMillis();String out;
  String guide=BuiltinSkills.guidance(role,currentTask,r.embedded()?Math.min(skillBudget,500):skillBudget);
  try{out=caller.call(role,r,"You are the "+role.label+" in a software team. "+role.skill+(guide.isEmpty()?"":"\n"+guide)+"\n\n"+body);}
  catch(IOException ex){steps.add(new Step(role,r,"failed: "+ex.getMessage(),System.currentTimeMillis()-t0));throw ex;}
  if(out==null||out.trim().isEmpty()){steps.add(new Step(role,r,"empty reply",System.currentTimeMillis()-t0));throw new IOException(role.label+" returned an empty reply");}
  String clean=role==Role.REVIEWER?stripThink(out).trim():trimEcho(out);if(clean.isEmpty()){steps.add(new Step(role,r,"empty reply",System.currentTimeMillis()-t0));throw new IOException(role.label+" returned an empty reply");}
  steps.add(new Step(role,r,role==Role.REVIEWER?(passed(clean)?"PASS":"FIX requested"):"done",System.currentTimeMillis()-t0));
  return clean;
 }
}
