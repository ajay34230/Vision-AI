package dev.vision.mobile;

import java.io.IOException;
import java.util.*;
import java.util.regex.*;

/**
 * "Create an app" from chat (owner report: chat answered "make an advanced app" with one basic Python script). The app
 * asks for the platform, makes a real project for it (build files and folders), writes SPEC.md with the request, a
 * quality bar and a checklist of features, and the folder agent then builds it item by item, ticking SPEC.md as it
 * goes. Optionally the finished project is uploaded to a new GitHub repository with the name the user chose.
 * Android-free for JVM tests.
 */
final class AppBuilder {
 private AppBuilder(){}

 enum Platform{
  ANDROID("Android app","Kotlin, Android SDK and Gradle; the APK is built on GitHub"),
  WEB("Web app","HTML, CSS and JavaScript; preview it on this phone with Host site"),
  PYTHON("Python app","Python 3 package with tests"),
  OTHER("As I described","the language and tools named in the request");
  final String label,stack;Platform(String l,String s){label=l;stack=s;}}

 private static final Pattern VERB=Pattern.compile("(?i)\\b(build|create|make|develop|code|write|design|generate|program|bana(o|do|na)?)\\b"),
  TARGET=Pattern.compile("(?i)(?<![\\w-])(apps?|application|web ?apps?|web ?sites?|website|games?|dashboard|software|portal|e-?commerce|online store|landing page|pwa|android|ios|mobile app|desktop app)(?![\\w-])"),
  REPO_FIRST=Pattern.compile("(?i)\\b(create|make|start|set up|setup|open|new)\\s+(a\\s+|an\\s+|new\\s+|my\\s+)*(private\\s+|public\\s+|empty\\s+)*(github\\s+|git hub\\s+)?(repo|repository)\\b"),
  QUESTION=Pattern.compile("(?i)^\\s*(how (do|can|to|would)|what (is|are)|why|explain|which|can you explain|tell me about)\\b"),
  NAMED=Pattern.compile("(?i)\\b(?:app|application|website|game|project|it)\\b[^\\n]{0,15}?\\b(?:called|named)\\s+[\"'“`]?([\\p{L}\\p{N} _.-]{1,60})"),
  BEFORE=Pattern.compile("(?i)\\b(?:a|an|my|the)\\s+((?:[\\p{L}\\p{N}-]+\\s+){0,3}?)(?:app|application|website|web app|game)\\b");
 private static final Set<String> FILLER=new HashSet<>(Arrays.asList("advanced","advance","simple","basic","full","complete","new","good","nice","best","professional","modern","small","big","mobile","android","web","python","fully","functional","working","proper","real","great","awesome","beautiful","cool","powerful","complex"));

 /** True when the message asks to build an app, website or game (not a question about one, not a single script). */
 static boolean asksToBuildApp(String text){if(text==null)return false;String t=text.trim();if(t.length()<8||t.length()>4000)return false;String first=t.split("\n")[0];
  if(QUESTION.matcher(first).find())return false;if(REPO_FIRST.matcher(first).find())return false;Matcher v=VERB.matcher(first);if(!v.find()||v.start()>80)return false;return TARGET.matcher(first).find();}

 /** The platform the message names, or null when the user should choose. */
 static Platform guess(String text){String t=text==null?"":text.toLowerCase(Locale.ROOT);
  if(t.matches("(?s).*\\b(android|apk|kotlin|play store|jetpack)\\b.*"))return Platform.ANDROID;
  if(t.matches("(?s).*\\b(website|web ?site|web ?app|webapp|html|javascript|react|landing page|pwa|browser|e-?commerce site|portal)\\b.*"))return Platform.WEB;
  if(t.matches("(?s).*\\b(python|django|flask|fastapi|tkinter|pygame|streamlit)\\b.*"))return Platform.PYTHON;
  if(t.matches("(?s).*\\b(flutter|swift|ios|c\\+\\+|rust|golang|node\\.?js|electron|unity|java desktop)\\b.*"))return Platform.OTHER;return null;}

 /** A project name from the message ("called Bus Tracker", "a todo app" gives "todo-app"), or "my-app". */
 static String projectName(String text){if(text==null)return "my-app";Matcher m=NAMED.matcher(text);if(m.find()){String n=slug(m.group(1).split("(?i)\\s+(with|for|that|which|and|in|using|on|to)\\b")[0]);if(!n.isEmpty())return n;}
  m=BEFORE.matcher(text);while(m.find()){List<String> words=new ArrayList<>();for(String w:m.group(1).trim().split("\\s+"))if(!w.isEmpty()&&!FILLER.contains(w.toLowerCase(Locale.ROOT)))words.add(w);if(!words.isEmpty()){String n=slug(String.join("-",words)+"-app");if(!n.isEmpty())return n;}}
  return "my-app";}
 /** Lowercase letters, digits and hyphens, starting with a letter, at most 40: valid as a folder, Gradle project and repository name. */
 static String slug(String s){String v=(s==null?"":s).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","-").replaceAll("^[^a-z]+","").replaceAll("-+$","");if(v.length()>40)v=v.substring(0,40).replaceAll("-+$","");return v;}
 /** Display name from a slug: "bus-tracker" gives "Bus Tracker". */
 static String label(String slug){StringBuilder b=new StringBuilder();for(String w:slug.split("-")){if(w.isEmpty())continue;if(b.length()>0)b.append(' ');b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));}return b.length()==0?"My App":b.toString();}
 static String androidPackage(String slug){String p=slug.replaceAll("[^a-z0-9]","");if(p.isEmpty()||!Character.isLetter(p.charAt(0)))p="app"+p;return "com.vision."+(p.length()>30?p.substring(0,30):p);}

 /** Starter files for the platform: real build files and folders, so the agent extends a project instead of writing one script. */

 /** The small core every web feature registers with (see AppWriter). */
 static final String WEB_CORE="'use strict';\n// NAME: core. Every feature lives in its own file js/<feature>.js and registers here.\nconst App = {\n  modules: [],\n  handlers: {},\n  register(name, render) { this.modules.push({ name, render }); },\n  store: {\n    get(key, fallback) { try { const v = localStorage.getItem('app.' + key); return v === null ? fallback : JSON.parse(v); } catch (e) { return fallback; } },\n    set(key, value) { localStorage.setItem('app.' + key, JSON.stringify(value)); },\n    has(key) { return localStorage.getItem('app.' + key) !== null; },\n    remove(key) { localStorage.removeItem('app.' + key); },\n  },\n  uid() { return Date.now().toString(36) + Math.random().toString(36).slice(2, 7); },\n  today() { return new Date().toISOString().slice(0, 10); },\n  money(n) { return (Number(n) || 0).toFixed(2); },\n  clear(node) { while (node.firstChild) node.removeChild(node.firstChild); node.textContent = ''; return node; },\n  el(tag, attrs, ...children) {\n    const node = document.createElement(tag);\n    for (const [k, v] of Object.entries(attrs || {})) {\n      if (k.startsWith('on') && typeof v === 'function') node.addEventListener(k.slice(2), v);\n      else if (k === 'class') node.className = v;\n      else if (k === 'value' || k === 'checked') node[k] = v;\n      else if (v !== false && v != null) node.setAttribute(k, v === true ? '' : v);\n    }\n    for (const c of children.flat()) node.append(c instanceof Node ? c : document.createTextNode(String(c)));\n    return node;\n  },\n  on(event, fn) { (this.handlers[event] = this.handlers[event] || []).push(fn); },\n  emit(event, data) { for (const fn of this.handlers[event] || []) { try { fn(data); } catch (e) { console.error(e); } } },\n  start() {\n    const root = document.getElementById('app');\n    for (const m of this.modules) {\n      const section = document.createElement('section');\n      section.id = 'feature-' + m.name;\n      root.appendChild(section);\n      try { m.render(section); } catch (e) { section.textContent = m.name + ' failed: ' + e.message; console.error(e); }\n    }\n  },\n};\nwindow.addEventListener('DOMContentLoaded', () => App.start());\n";
 static final String ANDROID_MAIN="package PKG\n\nimport android.app.Activity\nimport android.os.Bundle\nimport android.widget.LinearLayout\nimport android.widget.ScrollView\nimport android.widget.TextView\n\nclass MainActivity : Activity() {\n    override fun onCreate(savedInstanceState: Bundle?) {\n        super.onCreate(savedInstanceState)\n        val pad = (16 * resources.displayMetrics.density).toInt()\n        val column = LinearLayout(this).apply {\n            orientation = LinearLayout.VERTICAL\n            setPadding(pad, pad, pad, pad)\n        }\n        column.addView(TextView(this).apply { text = \"NAME\"; textSize = 24f })\n        for (feature in Features.all) {\n            column.addView(TextView(this).apply { text = feature.title; textSize = 18f; setPadding(0, pad, 0, pad / 2) })\n            try {\n                column.addView(feature.view(this))\n            } catch (e: Exception) {\n                column.addView(TextView(this).apply { text = feature.title + \" failed: \" + e.message })\n            }\n        }\n        setContentView(ScrollView(this).apply { addView(column) })\n    }\n}\n";
 static final String PY_STORE="\"\"\"Saves the app's data as JSON files, so it survives restarts.\"\"\"\nimport json\nimport os\nfrom pathlib import Path\n\n\ndef _folder() -> Path:\n    base = os.environ.get(\"PKGENV_HOME\") or str(Path.home() / \".PKG\")\n    path = Path(base)\n    path.mkdir(parents=True, exist_ok=True)\n    return path\n\n\ndef load(name, default=None):\n    try:\n        return json.loads((_folder() / (name + \".json\")).read_text(encoding=\"utf-8\"))\n    except (OSError, ValueError):\n        return default\n\n\ndef save(name, data):\n    target = _folder() / (name + \".json\")\n    temp = target.with_suffix(\".tmp\")\n    temp.write_text(json.dumps(data, indent=2), encoding=\"utf-8\")\n    temp.replace(target)\n";
 static final String PY_MAIN="\"\"\"NAME: finds every feature module in this package and runs the command you type.\"\"\"\nimport importlib\nimport pkgutil\nimport shlex\nimport sys\n\nfrom . import __version__\n\n\ndef find_commands() -> dict:\n    commands = {}\n    package = importlib.import_module(__package__)\n    for info in pkgutil.iter_modules(package.__path__):\n        if info.name in (\"__main__\", \"store\"):\n            continue\n        module = importlib.import_module(__package__ + \".\" + info.name)\n        if hasattr(module, \"register\"):\n            module.register(commands)\n    return commands\n\n\ndef show_help(commands: dict) -> None:\n    print(\"NAME \" + __version__)\n    if not commands:\n        print(\"No commands yet.\")\n    for name in sorted(commands):\n        print(\"  \" + name + \" - \" + commands[name][1])\n    print(\"  help - show this list\\n  quit - leave\")\n\n\ndef run(commands: dict, words: list) -> int:\n    if not words or words[0] == \"help\":\n        show_help(commands)\n        return 0\n    if words[0] not in commands:\n        print(\"Unknown command: \" + words[0] + \". Type help.\")\n        return 2\n    return commands[words[0]][0](words[1:]) or 0\n\n\ndef main() -> int:\n    commands = find_commands()\n    if len(sys.argv) > 1:\n        return run(commands, sys.argv[1:])\n    show_help(commands)\n    while True:\n        try:\n            line = input(\"> \").strip()\n        except EOFError:\n            return 0\n        if line in (\"quit\", \"exit\"):\n            return 0\n        if line:\n            run(commands, shlex.split(line))\n\n\nif __name__ == \"__main__\":\n    sys.exit(main())\n";
 static Map<String,String> scaffold(Platform p,String slug)throws IOException{String s=slug(slug);if(s.isEmpty())throw new IOException("Choose a project name with letters");String name=label(s);Map<String,String> f=new LinkedHashMap<>();
  switch(p){
   case ANDROID:f.putAll(AndroidBuildKit.template(s.replace('-','_'),name,androidPackage(s),true));f.put(".github/workflows/android.yml",GithubSync.ANDROID_WORKFLOW);{String pkg=androidPackage(s),dir="app/src/main/kotlin/"+pkg.replace('.','/')+"/";f.put(dir+"MainActivity.kt",ANDROID_MAIN.replace("PKG",pkg).replace("NAME",name));f.put(dir+"Feature.kt","package "+pkg+"\n\nimport android.content.Context\nimport android.view.View\n\n/** One feature of the app: a title and the view that shows it. Each feature is its own file. */\ninterface Feature {\n    val title: String\n    fun view(context: Context): View\n}\n");f.put(dir+"Features.kt","package "+pkg+"\n\n/** Every feature of the app, in the order the main screen shows them. Rewritten by Vision when a feature is added. */\nobject Features {\n    val all: List<Feature> = listOf()\n}\n");}f.put(".gitignore",".gradle/\nbuild/\n*/build/\nlocal.properties\n*.jks\n*.keystore\n.idea/\n");break;
   case WEB:f.put("index.html","<!doctype html>\n<html lang=\"en\">\n<head>\n  <meta charset=\"utf-8\">\n  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n  <title>"+name+"</title>\n  <link rel=\"stylesheet\" href=\"css/style.css\">\n</head>\n<body>\n  <header><h1>"+name+"</h1></header>\n  <main id=\"app\"></main>\n  <script src=\"js/app.js\"></script>\n</body>\n</html>\n");
    f.put("css/style.css",":root { --bg: #ffffff; --text: #1d1d1f; --accent: #4f46e5; }\n* { box-sizing: border-box; }\nbody { margin: 0; font-family: system-ui, sans-serif; background: var(--bg); color: var(--text); }\nheader { padding: 16px; }\nmain { padding: 16px; max-width: 960px; margin: 0 auto; }\n");
    f.put("js/app.js",WEB_CORE.replace("NAME",name));f.put(".gitignore","node_modules/\n.env\n");break;
   case PYTHON:{String pkg=s.replace('-','_');f.put(pkg+"/__init__.py","\"\"\""+name+".\"\"\"\n__version__ = \"0.1.0\"\n");f.put(pkg+"/__main__.py",PY_MAIN.replace("NAME",name));f.put(pkg+"/store.py",PY_STORE.replace("PKGENV",pkg.toUpperCase(Locale.ROOT)).replace("PKG",pkg));
    f.put("tests/test_"+pkg+".py","import "+pkg+"\n\n\ndef test_version():\n    assert "+pkg+".__version__\n");f.put("requirements.txt","");f.put(".gitignore","__pycache__/\n*.pyc\n.venv/\n.env\n");break;}
   default:break;}
  f.put("README.md","# "+name+"\n\n"+p.label+" ("+p.stack+"). Built with Vision from SPEC.md.\n");return f;}

 /** Generic checklist items for the platform; the planner's feature items come first. */
 static List<String> baseItems(Platform p){switch(p){
  case ANDROID:return Arrays.asList("Data model classes for the app's main items","Storage that survives restarts (Room or SharedPreferences/JSON in app storage)","Main screen listing the items, with an empty state","Screen or dialog to add and edit an item, with input validation","Delete with confirmation, and search or filter","Settings screen (theme and other options)","Error messages for failures instead of crashes","README.md: features and how to build the APK on GitHub");
  case WEB:return Arrays.asList("Data model and localStorage persistence in js/app.js","Main view listing the items, with an empty state","Form to add and edit items, with validation","Delete with confirmation, search and filter","Responsive layout for phone and desktop in css/style.css","Keyboard and screen-reader friendly controls","README.md: features and how to open the app");
  case PYTHON:return Arrays.asList("Data model module","Storage module (JSON or SQLite file) that survives restarts","Command-line or GUI interface with every feature reachable","Input validation and clear error messages","Tests in tests/ for the main logic","README.md: features, install and run");
  default:return Arrays.asList("Project layout and build files for the chosen stack","Core data model and storage","Every main feature reachable from the interface","Input validation and error handling","Tests for the main logic","README.md: features, build and run");}}

 /** Prompt for the planner: concrete features of an advanced version of the requested app. */
 static String plannerPrompt(String request,Platform p){return "The user wants this app:\n"+PhasedTeam.cut(request,1500)+"\n\nPlatform: "+p.label+" ("+p.stack+").\nList 8 to 14 concrete features a complete, advanced version of this app needs (screens, data, actions, settings). One feature per line, each starting with \"- \". No code, no explanations.";}
 /** Feature lines from the planner's reply (at most 14, each at most 160 characters). */
 static List<String> features(String reply){List<String> out=new ArrayList<>();if(reply==null)return out;for(String line:reply.split("\n")){Matcher m=Pattern.compile("^\\s*(?:[-*•]|\\d{1,2}[.)])\\s+(?:\\[[ xX]\\]\\s*)?(.{4,})$").matcher(line);if(!m.matches())continue;
   String f=m.group(1).replaceAll("\\*\\*","").trim();if(f.length()>160)f=f.substring(0,157)+"…";if(f.matches("(?i).*(feature \\d|placeholder|example feature|\\.\\.\\.).*"))continue;if(!out.contains(f))out.add(f);if(out.size()>=14)break;}return out;}

 /** SPEC.md: request, platform, quality bar and the checklist the agent ticks. */
 static String spec(String request,Platform p,String slug,List<String> features){StringBuilder b=new StringBuilder("# "+label(slug)+": specification\n\n## Request\n"+request.trim()+"\n\n## Platform\n"+p.label+": "+p.stack+".\n\n");
  b.append("## Quality bar\nThis is a complete, advanced app, not a demo or a single script. Split the code into files by purpose. Every feature in the checklist must really work: no TODO, placeholder or fake data. Save the user's data so it survives restarts. Validate input and show clear errors.\n\n## Checklist\n");
  for(String f:features)b.append("- [ ] ").append(f).append("\n");for(String f:baseItems(p))b.append("- [ ] ").append(f).append("\n");return b.toString();}
 /** The task given to the folder agent. */
 static String agentTask(){return "Build the app described in SPEC.md, in this folder. Read SPEC.md first. Then take the first unticked checklist item (\"- [ ]\"), create or edit the files it needs, and tick it in SPEC.md (\"- [x]\"). Repeat until every item is ticked. Keep the existing project layout and build files; never replace the project with one script.";}
 /** Extra agent runs while SPEC.md still has open items (small models often stop early). */
 static final int MAX_ROUNDS=6;
 static String continueTask(int open){return "Continue building the app in this folder. SPEC.md still has "+open+" unticked checklist item"+(open==1?"":"s")+". Read SPEC.md, take the first \"- [ ]\" item, make the files it needs work, tick it (\"- [x]\"), and repeat until none are left.";}
 /** The first unticked checklist item in SPEC.md, or null when all are done. */
 static String nextItem(String spec){if(spec==null)return null;for(String l:spec.split("\n")){Matcher m=Pattern.compile("^\\s*- \\[ \\]\\s*(.+)$").matcher(l);if(m.matches())return m.group(1).trim();}return null;}
 /** SPEC.md with that item ticked (the app ticks it, so small models only have to write code). */
 static String tick(String spec,String item){if(spec==null||item==null)return spec;String[] lines=spec.split("\n",-1);for(int i=0;i<lines.length;i++){Matcher m=Pattern.compile("^(\\s*- )\\[ \\](\\s*)(.+)$").matcher(lines[i]);if(m.matches()&&m.group(3).trim().equals(item)){lines[i]=m.group(1)+"[x]"+m.group(2)+m.group(3);break;}}return String.join("\n",lines);}
 /** Main files for the platform, named in each item task so the agent edits the real project. */
 static String mainFiles(Platform p,String slug){String s=slug(slug);switch(p){case ANDROID:return "app/src/main/kotlin/"+androidPackage(s).replace('.','/')+"/ (Kotlin sources), app/src/main/res/ and app/build.gradle";case WEB:return "index.html, css/style.css and js/app.js";case PYTHON:return s.replace('-','_')+"/ (modules) and tests/";default:return "the project's source folders";}}
 /** One small, concrete task for the folder agent: a single checklist item, with complete code, then DONE. */
 static String itemTask(Platform p,String slug,String item,int number,int total){return "You are building "+label(slug)+", a "+p.label+" ("+p.stack+"). SPEC.md describes the whole app.\nDo only item "+number+" of "+total+" now: "+item+"\nWrite complete, working code for it in "+mainFiles(p,slug)+" (create new files where that is cleaner; for a short file you may WRITE it again in full). Keep what is already there working. Do not edit SPEC.md. When this item works, finish.";}
 /** Unticked and total checklist items in SPEC.md. */
 static int[] progress(String spec){int open=0,all=0;if(spec!=null)for(String l:spec.split("\n")){if(l.matches("^\\s*- \\[ \\].*")){open++;all++;}else if(l.matches("^\\s*- \\[[xX]\\].*"))all++;}return new int[]{open,all};}
}
