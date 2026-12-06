package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;
/** The app builder writes one file per question, joins cut-off replies, checks the code, and wires files in itself. */
public class AppWriterTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 static String fence(String body){return "```javascript\n"+body+"\n```";}
 public static void main(String[] a)throws Exception{
  String n=AppWriter.moduleName("Dashboard with real-time spending summary and category breakdown",Collections.emptySet());
  ok(n.startsWith("dashboard_spending")&&n.length()<=24&&!n.endsWith("_")&&n.matches("[a-z0-9_]+"),"module name from the item, whole words: "+n);
  ok(AppWriter.moduleName("Dashboard",new HashSet<>(Arrays.asList("dashboard"))).equals("dashboard_2")&&AppWriter.moduleName("Main",Collections.emptySet()).equals("main_part")&&AppWriter.moduleName("!!!",Collections.emptySet()).equals("feature"),"names never clash with taken ones or the core files");
  ok(AppWriter.camel("budget_progress").equals("BudgetProgress"),"CamelCase for Kotlin objects");

  AppWriter.Extracted e=AppWriter.extract("<think>plan</think>\nHere:\n```js\nline1\nline2\n```\nbye");ok(e!=null&&e.complete&&e.code.equals("line1\nline2"),"fenced code is taken, think block and chatter dropped");
  e=AppWriter.extract("```js\nline1\nline2\n");ok(e!=null&&!e.complete,"a missing closing fence means the reply was cut off");
  ok(AppWriter.extract("sorry I cannot")==null&&AppWriter.extract("a\nb\nc\nd").complete,"no fence: only code-like multi-line text is accepted");
  ok(AppWriter.unwrap("js/x.js","<script>\nlet a = 1;\n</script>\n<footer></footer>").equals("let a = 1;")&&AppWriter.unwrap("js/x.js","let a = 1;\n</script>\n</body>").equals("let a = 1;")&&AppWriter.unwrap("css/x.css","<style>a{}</style>").equals("a{}"),"script/style wrappers removed");

  ok(AppWriter.balance("function f(){ return [1,2,(3)]; } // }",false)==null&&AppWriter.balance("const s = '}'; const t = \"{\"; `${x}`",false)==null,"balanced code, brackets in strings and comments ignored");
  ok(AppWriter.balance("function f(){ if(x){ }",false)!=null&&AppWriter.balance("f(]",false)!=null&&AppWriter.balance("a)",false)!=null,"unbalanced code is found");
  ok(AppWriter.balance("def f():\n    return '''{'''  # (\n",true)==null,"python: triple quotes and # comments");
  ok(AppWriter.check("js/x.js","a\nb\nc\nd\n// TODO write this\nf()",null)!=null&&AppWriter.check("js/x.js","a();\nb();\nc();\nd();\ne();",null)==null&&AppWriter.check("js/x.js","a();\nb();\nc();\nd();\ne();","App.register")!=null&&AppWriter.check("js/x.js","a();",null)!=null,"checks: placeholder, must-contain, too short");

  // ---- web: truncated reply joined, css written, tags added to index.html
  File root=Files.createTempDirectory("aw").toFile();ProjectFiles.Local fs=new ProjectFiles.Local(root,"t");
  for(Map.Entry<String,String> f:AppBuilder.scaffold(AppBuilder.Platform.WEB,"expense-tracker").entrySet())fs.write(f.getKey(),f.getValue());
  fs.write("SPEC.md",AppBuilder.spec("Create an expense tracker app",AppBuilder.Platform.WEB,"expense-tracker",Arrays.asList("Dashboard with spending summary","Add expense form")));
  List<String> asked=new ArrayList<>();
  String part1="App.register('dashboard_spending', function (root) {\n  const box = App.el('div', {class: 'dashboard_spending-box'}, 'Total');\n  const total = App.store.get('expenses', []).length;";
  String part2="  box.append(' ' + total);\n  root.appendChild(box);\n});";
  AppWriter.Model m=(sys,prompt)->{asked.add(prompt);
   if(prompt.contains("Write the file js/"))return "```javascript\n"+part1+"\n";                  /* cut off: no closing fence */
   if(prompt.contains("You were writing the file"))return fence(part1.split("\n")[2]+"\n"+part2);   /* repeats the last line */
   if(prompt.contains("styles these CSS classes"))return "```css\n.dashboard_spending-box { padding: 12px; border-radius: 8px; background: #eef; }\n.dashboard_spending-box:hover { background: #dde; }\n```";
   return "";};
  AppWriter.Result r=AppWriter.build(fs,m,AppBuilder.Platform.WEB,"expense-tracker","Dashboard with spending summary",1,2,null,()->false);
  ok(r.ok&&r.files.contains("js/dashboard_spending.js")&&r.files.contains("css/dashboard_spending.css")&&r.files.contains("index.html"),"web item written: "+r.files+" "+r.note);
  String js=fs.read("js/dashboard_spending.js");ok(js.contains("App.register('dashboard_spending'")&&js.contains("box.append")&&js.indexOf("const total")==js.lastIndexOf("const total"),"cut-off reply joined without a repeated line");
  String html=fs.read("index.html");ok(html.contains("<script src=\"js/dashboard_spending.js\"></script>")&&html.contains("<link rel=\"stylesheet\" href=\"css/dashboard_spending.css\">")&&html.indexOf("js/app.js")<html.indexOf("js/dashboard_spending.js"),"index.html wired by the app, after the core");
  ok(asked.get(0).contains("Already built: nothing yet")&&asked.get(0).contains("Add expense form")&&asked.get(0).contains("App.register")&&asked.get(0).contains("under about 120 lines"),"the prompt names the item, the whole app, and the core API");
  // second item: earlier store keys are offered, name does not clash
  fs.write("SPEC.md",AppBuilder.tick(fs.read("SPEC.md"),"Dashboard with spending summary"));asked.clear();
  AppWriter.Result r2=AppWriter.build(fs,(s,p)->{asked.add(p);return fence("App.register('add_expense_form', function (root) {\n  const list = App.store.get('expenses', []);\n  root.appendChild(App.el('p', {}, String(list.length)));\n  App.emit('data-changed');\n});");},AppBuilder.Platform.WEB,"expense-tracker","Add expense form",2,2,null,()->false);
  ok(r2.ok&&asked.get(0).contains("Data keys used by earlier features")&&asked.get(0).contains("expenses")&&asked.get(0).contains("Already built: Dashboard with spending summary"),"later items see the data keys and the finished items");
  // a model that keeps writing broken code: nothing is written, item fails, no fake success
  int before=fs.walk("",500).size();String idx=fs.read("index.html");
  AppWriter.Result bad=AppWriter.build(fs,(s,p)->fence("App.register('x', function (root) {\n  if (a) {\n  b();\n  c();\n  d();"),AppBuilder.Platform.WEB,"expense-tracker","Charts of monthly totals",3,3,null,()->false);
  ok(!bad.ok&&bad.note.contains("could not write")&&fs.walk("",500).size()==before&&fs.read("index.html").equals(idx),"unbalanced code twice: item fails, no file is changed: "+bad.note);
  ok(!AppWriter.build(fs,(s,p)->fence("a();\nb();\nc();\nd();\ne();"),AppBuilder.Platform.WEB,"expense-tracker","x",1,1,null,()->true).ok,"stop request ends the item");
  // the retry carries the problem text
  List<String> retry=new ArrayList<>();int[] calls={0};
  AppWriter.Result fixed=AppWriter.build(fs,(s,p)->{retry.add(p);return calls[0]++==0?fence("App.register('budget_limits', function (root) {\n  a();\n  b();\n  c();\n  d();"):fence("App.register('budget_limits', function (root) {\n  a();\n  b();\n  c();\n});");},AppBuilder.Platform.WEB,"expense-tracker","Budget limits",3,3,null,()->false);
  ok(fixed.ok&&retry.size()>=2&&retry.get(1).contains("Your last file had a problem")&&retry.get(1).contains("never closed"),"one retry that names the problem");

  // ---- python
  File proot=Files.createTempDirectory("awp").toFile();ProjectFiles.Local pf=new ProjectFiles.Local(proot,"p");
  for(Map.Entry<String,String> f:AppBuilder.scaffold(AppBuilder.Platform.PYTHON,"expense-tracker").entrySet())pf.write(f.getKey(),f.getValue());
  ok(pf.read("expense_tracker/__main__.py").contains("pkgutil.iter_modules")&&pf.read("expense_tracker/store.py").contains("EXPENSE_TRACKER_HOME"),"python scaffold finds modules and saves JSON");
  pf.write("SPEC.md",AppBuilder.spec("x",AppBuilder.Platform.PYTHON,"expense-tracker",Arrays.asList("Add and list expenses")));
  AppWriter.Result pr=AppWriter.build(pf,(s,p)->p.contains("pytest file")?"```python\nfrom expense_tracker import add_list_expenses\n\n\ndef test_add(tmp_path, monkeypatch):\n    monkeypatch.setenv('EXPENSE_TRACKER_HOME', str(tmp_path))\n    assert add_list_expenses.add(['5', 'food']) == 0\n\n\ndef test_usage():\n    assert add_list_expenses.add([]) == 1\n```":"```python\nfrom .store import load, save\n\n\ndef add(args):\n    if len(args) < 2:\n        print('usage')\n        return 1\n    save('expenses', load('expenses', []) + [args])\n    return 0\n\n\ndef register(commands):\n    commands['add'] = (add, 'Add an expense')\n```",AppBuilder.Platform.PYTHON,"expense-tracker","Add and list expenses",1,1,null,()->false);
  ok(pr.ok&&pf.exists("expense_tracker/add_list_expenses.py")&&pf.exists("tests/test_add_list_expenses.py"),"python item: module and test: "+pr.files+" "+pr.note);

  // ---- android
  File aroot=Files.createTempDirectory("awa").toFile();ProjectFiles.Local af=new ProjectFiles.Local(aroot,"a");
  for(Map.Entry<String,String> f:AppBuilder.scaffold(AppBuilder.Platform.ANDROID,"bus-tracker").entrySet())af.write(f.getKey(),f.getValue());
  String dir="app/src/main/kotlin/com/vision/bustracker/";ok(af.exists(dir+"Feature.kt")&&af.read(dir+"Features.kt").contains("listOf()")&&af.read(dir+"MainActivity.kt").contains("Features.all"),"android scaffold: Feature interface, empty list, main screen shows features");
  af.write("SPEC.md",AppBuilder.spec("x",AppBuilder.Platform.ANDROID,"bus-tracker",Arrays.asList("Stop list")));
  String kt="package wrong.name\n\nimport android.content.Context\nimport android.view.View\nimport android.widget.TextView\n\nobject StopListFeature : Feature {\n    override val title = \"Stops\"\n    override fun view(context: Context): View = TextView(context).apply { text = \"Stops\" }\n}\n";
  AppWriter.Result ar=AppWriter.build(af,(s,p)->"```kotlin\n"+kt+"```",AppBuilder.Platform.ANDROID,"bus-tracker","Stop list",1,1,null,()->false);
  ok(ar.ok&&af.read(dir+"StopListFeature.kt").startsWith("package com.vision.bustracker")&&af.read(dir+"Features.kt").contains("        StopListFeature")&&!af.read(dir+"Features.kt").contains("listOf()"),"android item: package fixed, feature listed in Features.kt: "+ar.note);
  AppWriter.Result ar2=AppWriter.build(af,(s,p)->"```kotlin\n"+kt.replace("StopList","Fares")+"```",AppBuilder.Platform.ANDROID,"bus-tracker","Fares",2,2,null,()->false);
  String list=af.read(dir+"Features.kt");ok(ar2.ok&&list.contains("StopListFeature")&&list.contains("FaresFeature"),"second android feature is added to the list");
  ok(AppWriter.supports(AppBuilder.Platform.WEB)&&!AppWriter.supports(AppBuilder.Platform.OTHER),"the folder agent still handles \"as I described\"");
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("AppWriterTest passed");}
}
