package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;
/** Owner report: "create an advanced app" gave one basic Python script. Now: platform asked, real project, checklist, agent, GitHub upload with the chosen name. */
public class AppBuilderTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 public static void main(String[] a)throws Exception{
  ok(AppBuilder.asksToBuildApp("Create an advanced expense tracker app")&&AppBuilder.asksToBuildApp("make a website for my bakery with online orders")&&AppBuilder.asksToBuildApp("Build a snake game")&&AppBuilder.asksToBuildApp("ek todo app banao"),"app, website and game requests start the app builder");
  ok(!AppBuilder.asksToBuildApp("how do I create an app?")&&!AppBuilder.asksToBuildApp("what is the best app for notes")&&!AppBuilder.asksToBuildApp("write a python script to rename files")&&!AppBuilder.asksToBuildApp("fix the bug in my app")&&!AppBuilder.asksToBuildApp("Create a GitHub repo called notes-app")&&!AppBuilder.asksToBuildApp("make a new private repository for my todo app"),"questions, scripts and fixes stay normal chat");
  ok(AppBuilder.guess("create an android app for notes")==AppBuilder.Platform.ANDROID&&AppBuilder.guess("build a website")==AppBuilder.Platform.WEB&&AppBuilder.guess("make a flask app")==AppBuilder.Platform.PYTHON&&AppBuilder.guess("create an advanced app")==null,"platform guessed when named, otherwise the user chooses");
  ok(AppBuilder.projectName("Create an advanced expense tracker app").equals("expense-tracker-app")&&AppBuilder.projectName("build an app called Bus Tracker Pro").equals("bus-tracker-pro")&&AppBuilder.projectName("make an app").equals("my-app"),"project name from the message");
  ok(AppBuilder.slug("9 Lives!! App").equals("lives-app")&&AppBuilder.label("bus-tracker").equals("Bus Tracker")&&AppBuilder.androidPackage("bus-tracker").equals("com.vision.bustracker"),"names are valid for folders, Gradle and GitHub");

  Map<String,String> and=AppBuilder.scaffold(AppBuilder.Platform.ANDROID,"bus-tracker");
  ok(and.containsKey("settings.gradle")&&and.containsKey("app/build.gradle")&&and.containsKey("app/src/main/AndroidManifest.xml")&&and.containsKey("app/src/main/kotlin/com/vision/bustracker/MainActivity.kt")&&and.get(".github/workflows/android.yml").contains("assembleDebug")&&and.get(".gitignore").contains("*.jks"),"Android: a real Gradle project with a GitHub APK build");
  Map<String,String> web=AppBuilder.scaffold(AppBuilder.Platform.WEB,"bakery");ok(web.get("index.html").contains("css/style.css")&&web.get("index.html").contains("js/app.js")&&web.containsKey("css/style.css"),"Web: index.html, css and js files");
  Map<String,String> py=AppBuilder.scaffold(AppBuilder.Platform.PYTHON,"expense-tracker");ok(py.containsKey("expense_tracker/__main__.py")&&py.containsKey("tests/test_expense_tracker.py"),"Python: a package with tests, not one script");

  List<String> f=AppBuilder.features("Here are the features:\n- Add expenses with amount, category and date\n2. Monthly charts\n* **Budgets** per category\n- Feature 4\nSome text\n- Export to CSV");
  ok(f.equals(Arrays.asList("Add expenses with amount, category and date","Monthly charts","Budgets per category","Export to CSV")),"planner features parsed; placeholders dropped");
  String spec=AppBuilder.spec("Create an advanced expense tracker app",AppBuilder.Platform.ANDROID,"expense-tracker",f);
  ok(spec.contains("## Quality bar")&&spec.contains("not a demo or a single script")&&spec.contains("- [ ] Monthly charts")&&spec.contains("- [ ] Settings screen"),"SPEC.md: request, quality bar, checklist");
  int[] pr=AppBuilder.progress(spec);ok(pr[0]==pr[1]&&pr[1]==f.size()+AppBuilder.baseItems(AppBuilder.Platform.ANDROID).size(),"all items open at the start");
  ok(AppBuilder.progress(spec.replaceFirst("- \\[ \\]","- [x]"))[0]==pr[0]-1,"ticked items are counted");
  ok(AppBuilder.agentTask().contains("SPEC.md")&&AppBuilder.agentTask().contains("never replace the project with one script")&&AppBuilder.agentTask().length()<4000&&AppBuilder.continueTask(3).contains("3 unticked"),"agent task works through the checklist");
  ok(AppBuilder.nextItem(spec).equals("Add expenses with amount, category and date")&&AppBuilder.nextItem(AppBuilder.tick(spec,"Add expenses with amount, category and date")).equals("Monthly charts"),"the app hands out one item at a time and ticks it itself");
  String all=spec;String it;int guard=0;while((it=AppBuilder.nextItem(all))!=null&&guard++<50)all=AppBuilder.tick(all,it);ok(AppBuilder.nextItem(all)==null&&AppBuilder.progress(all)[0]==0&&guard==pr[1],"every item is reached once");
  String task=AppBuilder.itemTask(AppBuilder.Platform.WEB,"expense-tracker","Monthly charts",2,17);ok(task.contains("item 2 of 17")&&task.contains("Monthly charts")&&task.contains("js/app.js")&&task.contains("Do not edit SPEC.md")&&task.length()<1000,"one small concrete task per item, naming the real files (owner report: a 2B model given the whole checklist only re-read files)");
  ok(AppBuilder.plannerPrompt("x",AppBuilder.Platform.WEB).contains("8 to 14 concrete features"),"planner asked for concrete features");

  // upload: create the repository with the user's name, link it, push the project
  File dir=Files.createTempDirectory("appb").toFile();Workspace ws=new Workspace(dir);for(Map.Entry<String,String> e:and.entrySet())ws.write(e.getKey(),e.getValue());ws.write("SPEC.md",spec);ws.write("local.properties","sdk.dir=/secret");
  List<String> created=new ArrayList<>();
  GithubSyncTest.FakeGithub gh=new GithubSyncTest.FakeGithub(){@Override public GithubSync.Response call(String m,String p,String j)throws IOException{if(m.equals("POST")&&p.equals("/user/repos")){created.add(j);put("main",Map.of("README.md","# app\n"));return r(201,Json.map("full_name","me/app","html_url","https://github.com/me/app","default_branch","main"));}return super.call(m,p,j);}};
  GithubSync sync=new GithubSync(gh);String[] r=sync.createRepo("app","Built with Vision",true,true);File sf=new File(dir.getParentFile(),"state-"+System.nanoTime()+".json");
  GithubSync.State st=sync.linkNew(r[0],r[2],sf);sync.push(ws,st,sf,"First version, built with Vision",null);
  ok(created.get(0).contains("\"name\":\"app\"")&&created.get(0).contains("\"auto_init\":true"),"repository created with the chosen name");
  ok(gh.text("main","settings.gradle")!=null&&gh.text("main","SPEC.md").contains("Quality bar")&&gh.text("main",".github/workflows/android.yml")!=null&&gh.text("main","README.md").contains("Built with Vision"),"the whole project is pushed as the first commit");
  ok(gh.text("main","local.properties")==null,"secret files are never uploaded");
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("AppBuilderTest passed");}
}
