package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Small-phase team runs: plan parsing, on-disk memory, bounded prompts, per-phase review/fix and resume after a stop. */
public class PhasedTeamTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 public static void main(String[] a)throws Exception{
  List<PhasedTeam.Phase> ph=PhasedTeam.parsePhases("<think>x</think>\nHere is the plan:\nPhase 1: Data model — unit test\n**Phase 2:** Settings screen — open it\n3. Save toggle — restart keeps it\nStep 4) Tests — run them\nnot a phase","task");
  ok(ph.size()==4&&ph.get(1).title.startsWith("Settings screen")&&ph.get(2).title.startsWith("Save toggle")&&ph.get(3).number==4,"parse "+ph.size());
  ok(PhasedTeam.parsePhases("Phase 1: Add a task — <How to check it>\n- Open a terminal","t").get(0).title.equals("Add a task"),"template placeholders removed "+PhasedTeam.parsePhases("Phase 1: Add a task — <How to check it>","t").get(0).title);
  ok(PhasedTeam.parsePhases("no numbers here","Build X").size()==1&&PhasedTeam.parsePhases(null,"Build X").get(0).title.equals("Build X"),"fallback one phase");
  StringBuilder many=new StringBuilder();for(int i=1;i<=15;i++)many.append("Phase ").append(i).append(": part ").append(i).append('\n');ok(PhasedTeam.parsePhases(many.toString(),"t").size()==PhasedTeam.MAX_PHASES,"capped");
  ok(PhasedTeam.summary("code\nSUMMARY: added Settings.kt with toggle()").equals("added Settings.kt with toggle()")&&PhasedTeam.summary("```\nfirst line").equals("first line"),"summary");
  ok(PhasedTeam.summary("This app does things.\n```python\nclass TodoList:\n    def add_task(self):\n        pass\ndef main():\n```").equals("defines TodoList, add_task, main"),"summary from definitions "+PhasedTeam.summary("class TodoList:\n    def add_task(self):"));
  ok(PhasedTeam.budgetFor(4096,1024)==(4096-1024-600)*3&&PhasedTeam.budgetFor(512,256)==1200,"budget");

  File dir=Files.createTempDirectory("phased").toFile();int budget=3000;
  String bigTask="Build a notes app with a dark theme settings screen. "+"Details. ".repeat(400);
  ModelRouter r=new ModelRouter(new ModelRouter.Route(EmbeddedEngine.ENDPOINT,"m"));
  List<String> calls=new ArrayList<>();int[] maxPrompt={0};int[] stopAfter={-1};int[] reviewsOfPhase2={0};
  ModelRouter.Caller caller=(role,route,p)->{calls.add(role.name());maxPrompt[0]=Math.max(maxPrompt[0],p.length());
   if(role==ModelRouter.Role.PLANNER)return "Phase 1: Note list — shows notes\nPhase 2: Editor screen — edit saves\nPhase 3: Dark theme — toggle works";
   if(role==ModelRouter.Role.DESIGNER)return "Dark surfaces, one list, a FAB.";
   if(role==ModelRouter.Role.REVIEWER){if(p.contains("Phase 2 to review")&&++reviewsOfPhase2[0]==1)return "VERDICT: FIX\n1. save button missing";return "VERDICT: PASS";}
   String phase=p.contains("YOUR PHASE 1")?"1":p.contains("YOUR PHASE 2")?"2":p.contains("YOUR PHASE 3")?"3":"fix";
   if(phase.equals("3"))ok(p.contains("Phase 1 (Note list")&&p.contains("Phase 2 (Editor screen")&&!p.contains("BODY-OF-PHASE-1"),"phase 3 sees notes, not phase 1's full work");
   return "BODY-OF-PHASE-"+phase+"\n"+"x".repeat(5000)+"\nSUMMARY: built part "+phase;};
  // First run stops after phase 1 is done.
  java.util.function.BooleanSupplier stop=()->calls.stream().filter("REVIEWER"::equals).count()>=1&&calls.get(calls.size()-1).equals("REVIEWER");
  PhasedTeam t=new PhasedTeam(dir,r,budget);
  try{t.run(bigTask,null,ModelRouter.Role.CODER,caller,null,stop);ok(false,"should stop");}catch(InterruptedIOException expected){}
  ok(new File(dir,"plan.md").isFile()&&new File(dir,"design.md").isFile()&&new File(dir,"phase-01.md").isFile()&&!new File(dir,"phase-02.md").exists(),"phase 1 saved before stop");
  ok(t.nextPhase()==2&&t.canResume(bigTask)&&!t.canResume("other task"),"resume point");
  int before=calls.size();List<String> progress=new ArrayList<>();
  ModelRouter.Result res=new PhasedTeam(dir,r,budget).run(bigTask,null,ModelRouter.Role.CODER,caller,progress::add,()->false);
  List<String> second=calls.subList(before,calls.size());
  ok(!second.contains("PLANNER")&&!second.contains("DESIGNER"),"plan and design read from disk, not regenerated "+second);
  ok(second.equals(List.of("CODER","REVIEWER","EXPERT","REVIEWER","CODER","REVIEWER")),"phase 2 fixed by expert, phase 3 passed "+second);
  ok(progress.get(0).equals("Resuming at phase 2"),"progress says resume");
  ok(res.passed&&res.rounds==3&&res.output.contains("## Phase 3: Dark theme")&&new File(dir,"result.md").isFile(),"result assembled");
  ok(maxPrompt[0]<budget*2,"prompts bounded: "+maxPrompt[0]+" chars for budget "+budget+" (task alone was "+bigTask.length()+")");
  String notes=new String(Files.readAllBytes(new File(dir,"notes.md").toPath()));
  ok(notes.split("\n").length==3&&notes.contains("built part fix"),"notes, one line per phase "+notes);
  ok(!t.canResume(bigTask),"finished task does not resume");
  // A new task clears the folder.
  calls.clear();new PhasedTeam(dir,r,budget).run("Write a sorting function",null,ModelRouter.Role.CODER,(role,route,p)->role==ModelRouter.Role.PLANNER?"Phase 1: Sort — tests pass":role==ModelRouter.Role.REVIEWER?"VERDICT: PASS":"code\nSUMMARY: sort()",null,()->false);
  ok(!new File(dir,"phase-02.md").exists()&&!new File(dir,"design.md").exists(),"new task starts clean");
  // TeamAdvisor can learn from phased runs too.
  TeamAdvisor adv=new TeamAdvisor();adv.record(res);ok(adv.results(ModelRouter.Role.EXPERT).get(0).passes==1,"advisor records phased steps");
  System.out.println("PhasedTeamTest passed "+checks);
 }
}
