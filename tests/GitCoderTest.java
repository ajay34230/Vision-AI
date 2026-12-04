package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** GitHub coder end to end with a scripted model and a fake GitHub: plan, edit, review, approval, branch, PR, CI failure → fix → pass. */
public class GitCoderTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 /** Fake GitHub plus Actions runs whose outcome the test controls per commit. */
 static final class Gh extends GithubSyncTest.FakeGithub{final Map<String,String> ci=new HashMap<>();int polls;
  @Override public GithubSync.Response call(String method,String path,String json)throws IOException{if(path.startsWith("/repos/me/app/actions/runs?head_sha=")){polls++;String sha=path.substring(path.indexOf('=')+1,path.indexOf('&'));String c=ci.get(sha);if(c==null)return r(200,Json.map("workflow_runs",List.of()));
    boolean done=polls%2==0;return r(200,Json.map("workflow_runs",List.of(Json.map("id",7L,"name","Android build","status",done?"completed":"in_progress","conclusion",done?c:null,"html_url","https://github.com/me/app/actions/runs/7"))));}
   if(path.startsWith("/repos/me/app/actions/runs/7/jobs"))return r(200,Json.map("jobs",List.of(Json.map("id",99L,"name","build","conclusion","failure","steps",List.of(Json.map("name","Compile","conclusion","failure"))))));
   return super.call(method,path,json);}}
 public static void main(String[] a)throws Exception{
  ok(GitCoder.slug("Add a Dark Mode toggle to Settings!").equals("add-a-dark-mode-toggle-to-settings")&&GitCoder.slug("!!!").equals("change"),"slug");
  ok(GitCoder.plannedFiles("Files:\n- FILE: app/Settings.kt — add toggle\n2. **FILE:** `app/Prefs.kt`\nFILE: app/Settings.kt").equals(List.of("app/Settings.kt","app/Prefs.kt")),"planned "+GitCoder.plannedFiles("- FILE: app/Settings.kt — add toggle\n**FILE:** `app/Prefs.kt`"));
  String big="line\n".repeat(400)+"fun darkMode() {}\n"+"tail\n".repeat(400);String ex=GitCoder.excerpt(big,"add dark mode: darkMode",2000);ok(ex.contains("fun darkMode() {}")&&ex.contains("… (lines not shown)")&&ex.length()<2600,"excerpt focuses on task words");

  Gh gh=new Gh();gh.put("main",Map.of("app/Settings.kt","class Settings {\n    fun load() {}\n}\n","README.md","# App\n","local.properties","sdk.dir=/x\n"));
  File dir=Files.createTempDirectory("coder").toFile();Workspace ws=new Workspace(dir);File state=new File(Files.createTempDirectory("cs").toFile(),"gh.json");GithubSync sync=new GithubSync(gh);
  sync.applyPull(sync.planPull("me/app","main",ws,new GithubSync.State()),ws,GithubSync.load(state),state,null);
  GitCoder probe=new GitCoder(ws,sync,state,null,null,null,null,null,ms->{});ok(probe.repoMap(5000).contains("app/Settings.kt: Settings, load")&&!probe.repoMap(5000).contains("local.properties"),"repo map:\n"+probe.repoMap(5000));
  ok(probe.relevant("settings toggle",3).get(0).equals("app/Settings.kt"),"relevant");

  List<String> asked=new ArrayList<>();int[] coderCalls={0};
  GitCoder.Model model=(role,prompt)->{asked.add(role.name());
   if(role==ModelRouter.Role.PLANNER){ok(prompt.contains("app/Settings.kt: Settings, load"),"planner sees the map");return "FILE: app/Settings.kt — add darkMode\nFILE: app/Theme.kt — new theme helper\n1. add toggle\n2. test";}
   if(role==ModelRouter.Role.REVIEWER)return asked.stream().filter("REVIEWER"::equals).count()==1?"VERDICT: FIX\n1. darkMode must persist":"VERDICT: PASS";
   if(prompt.contains("fails on GitHub Actions")){ok(prompt.contains("Unresolved reference: Theme")&&prompt.contains("--- app/Settings.kt ---"),"CI fix sees log and files");return "FILE: app/Theme.kt\n<<<<<<< SEARCH\nobject Theme\n=======\nobject Theme { val dark = true }\n>>>>>>> REPLACE";}
   if(prompt.contains("REVIEW FINDINGS"))return "FILE: app/Settings.kt\n<<<<<<< SEARCH\n    var dark = false\n=======\n    var dark = false // saved by Prefs\n>>>>>>> REPLACE";
   if(prompt.contains("could not be applied"))return "FILE: app/Settings.kt\n<<<<<<< SEARCH\n    fun load() {}\n=======\n    fun load() {}\n    var dark = false\n>>>>>>> REPLACE";
   if(prompt.contains("Current content of app/Settings.kt")){coderCalls[0]++;return "FILE: app/Settings.kt\n<<<<<<< SEARCH\n    fun loadd() {}\n=======\nbroken\n>>>>>>> REPLACE";}
   if(prompt.contains("app/Theme.kt does not exist"))return "FILE: app/Theme.kt\n<<<<<<< SEARCH\n=======\nobject Theme\n>>>>>>> REPLACE\nFILE: local.properties\n<<<<<<< SEARCH\n=======\nsecret\n>>>>>>> REPLACE";
   return "";};
  List<String> gates=new ArrayList<>();GitCoder.Gate gate=(title,details)->{gates.add(title+"\n"+details);return GitCoder.Decision.PUSH;};
  long[] slept={0};List<String> progress=new ArrayList<>();
  GitCoder coder=new GitCoder(ws,sync,state,model,gate,(repo,job)->"...\ne: app/Settings.kt:3: Unresolved reference: Theme\nFAILURE: Build failed",progress::add,()->false,ms->{slept[0]+=ms;String head=gh.refs.get("vision/add-dark-mode-to-settings");if(head!=null&&!gh.ci.containsKey(head))gh.ci.put(head,gh.ci.isEmpty()?"failure":"success");});
  GitCoder.Options o=new GitCoder.Options();o.pollMs=1000;
  GitCoder.Report rep=coder.run("Add dark mode to settings",o);
  ok(rep.changed.containsAll(List.of("app/Settings.kt","app/Theme.kt"))&&!rep.changed.contains("local.properties"),"changed "+rep.changed);
  ok(ws.read("app/Settings.kt").contains("var dark = false // saved by Prefs")&&ws.read("app/Theme.kt").contains("val dark = true"),"edits applied: "+ws.read("app/Settings.kt"));
  ok(!ws.exists("local.properties")&&gh.text("vision/add-dark-mode-to-settings","local.properties").equals("sdk.dir=/x\n"),"secret file neither pulled nor written nor pushed");
  ok(gh.refs.get("main").equals(gh.refs.get("main"))&&gh.text("main","app/Theme.kt")==null,"base branch never pushed to");
  ok(gh.text("vision/add-dark-mode-to-settings","app/Theme.kt").contains("val dark = true"),"branch has the fix");
  ok(rep.prUrl.endsWith("/pull/1")&&rep.pushed&&rep.ciPassed&&rep.ci.startsWith("passed"),"PR and CI "+rep.ci);
  ok(gates.size()==2&&gates.get(0).contains("+++ b/app/Theme.kt")&&gates.get(0).startsWith("Push 2 files")&&gates.get(1).contains("failing build"),"approvals with diffs: "+gates.size());
  ok(asked.indexOf("PLANNER")==0&&Collections.frequency(asked,"REVIEWER")==2,"roles "+asked);
  ok(rep.text().contains("Pull request: https://github.com/me/app/pull/1")&&rep.text().contains("CI: passed"),"report:\n"+rep.text());
  ok(slept[0]>0&&progress.stream().anyMatch(p->p.startsWith("CI failed"))&&progress.stream().anyMatch(p->p.startsWith("Pushed CI fix"))&&progress.stream().anyMatch(p->p.startsWith("CI passed")),"CI fail → fix → pass "+progress);
  ok(progress.stream().anyMatch(p->p.startsWith("Ignored edits"))&&progress.stream().anyMatch(p->p.startsWith("Edits did not apply cleanly")),"protected file refused; bad SEARCH retried");

  // Cancel → nothing written; local only → written but not pushed
  gh.put("main",Map.of("app/Settings.kt","class Settings {\n    fun load() {}\n}\n"));File d2=Files.createTempDirectory("c2").toFile();Workspace w2=new Workspace(d2);File s2=new File(Files.createTempDirectory("s2").toFile(),"gh.json");sync.applyPull(sync.planPull("me/app","main",w2,new GithubSync.State()),w2,GithubSync.load(s2),s2,null);
  GitCoder.Model simple=(role,p)->role==ModelRouter.Role.PLANNER?"FILE: app/Settings.kt — x":role==ModelRouter.Role.REVIEWER?"VERDICT: PASS":"FILE: app/Settings.kt\n<<<<<<< SEARCH\n    fun load() {}\n=======\n    fun load() { }\n>>>>>>> REPLACE";
  String before=gh.refs.toString();GitCoder.Report c1=new GitCoder(w2,sync,s2,simple,(t,x)->GitCoder.Decision.CANCEL,null,null,null,ms->{}).run("tidy load",new GitCoder.Options());
  ok(c1.changed.isEmpty()&&w2.read("app/Settings.kt").contains("fun load() {}")&&gh.refs.toString().equals(before),"cancel changes nothing");
  GitCoder.Report c2=new GitCoder(w2,sync,s2,simple,(t,x)->GitCoder.Decision.LOCAL_ONLY,null,null,null,ms->{}).run("tidy load",new GitCoder.Options());
  ok(c2.local&&!c2.pushed&&w2.read("app/Settings.kt").contains("fun load() { }")&&gh.refs.toString().equals(before),"local only");
  // Never the base branch; unlinked project refused
  GitCoder.Options same=new GitCoder.Options();same.branch="main";boolean threw=false;try{new GitCoder(w2,sync,s2,simple,(t,x)->GitCoder.Decision.PUSH,null,null,null,ms->{}).run("x",same);}catch(IOException e){threw=e.getMessage().contains("never directly");}ok(threw,"base branch refused");
  threw=false;try{new GitCoder(w2,sync,new File(d2.getParentFile(),"none.json"),simple,null,null,null,null,ms->{}).run("x",new GitCoder.Options());}catch(IOException e){threw=e.getMessage().contains("Link this project");}ok(threw,"unlinked refused");
  System.out.println("GitCoderTest passed "+checks);
 }
}
