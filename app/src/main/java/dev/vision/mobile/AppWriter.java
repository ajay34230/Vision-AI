package dev.vision.mobile;

import java.io.IOException;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds one checklist item of an app by asking the model for whole files, one question per file. Small models loop
 * when they have to drive a READ/INSERT/DONE agent, so here the app does the steering: it picks the new file's name,
 * tells the model exactly what to write, joins a reply that was cut off at the output limit, checks the code, and
 * wires the new file into the project itself. Every feature is a new, self-contained file that registers with a small
 * core created by {@link AppBuilder#scaffold}, so no file ever has to be rewritten as the app grows.
 * Nothing is written unless the code passes the checks; a failed item is reported, never ticked. Android-free.
 */
final class AppWriter {
 private AppWriter(){}
 /** One model call: a system message and a prompt in, the reply text out. */
 interface Model{String reply(String system,String prompt)throws IOException;}
 static final int MAX_PARTS=4,MAX_PROMPT_FILE=5000;
 static final String SYSTEM="You write source code files for an app. Reply with exactly one ``` code block that holds the complete file, and nothing else: no explanation before or after it.";

 static final class Result{final boolean ok;final List<String> files;final String note;
  Result(boolean ok,List<String> files,String note){this.ok=ok;this.files=files;this.note=note;}}

 /** Platforms this writer can build; "As I described" still uses the folder agent. */
 static boolean supports(AppBuilder.Platform p){return p==AppBuilder.Platform.WEB||p==AppBuilder.Platform.PYTHON||p==AppBuilder.Platform.ANDROID;}

 // ------------------------------------------------------------------ names
 private static final Set<String> STOP=new HashSet<>(Arrays.asList("a","an","the","with","and","for","to","of","in","on","or","that","is","are","by","from","at","its","their","user","users","app","screen","page","view","feature","ability","support","real","time","using","show","shows","display","displays","allow","allows","let","lets","can","each","every","all","new","your","own","into","per","as","be","it"));
 /** A short snake_case name from the checklist item that is not in {@code taken}. */
 static String moduleName(String item,Collection<String> taken){List<String> w=new ArrayList<>();for(String t:(item==null?"":item).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]"," ").split("\\s+")){if(t.length()<3||STOP.contains(t)||t.matches("\\d+"))continue;w.add(t);if(w.size()==3)break;}
  String base=w.isEmpty()?"feature":String.join("_",w);if(base.length()>24){String cut=base.substring(0,24);int u=cut.lastIndexOf('_');base=(u>3&&base.charAt(24)!='_'?cut.substring(0,u):cut).replaceAll("_+$","");}if(base.isEmpty())base="feature";if(base.matches("(?i)(app|main|core|store|test|tests|init)"))base=base+"_part";
  String n=base;int i=2;while(taken.contains(n))n=base+"_"+i++;return n;}
 static String camel(String snake){StringBuilder b=new StringBuilder();for(String p:snake.split("_"))if(!p.isEmpty())b.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));return b.toString();}

 // ------------------------------------------------------------------ reading what exists
 private static final Pattern DONE=Pattern.compile("(?m)^- \\[[xX]\\] (.+)$");
 /** Titles of the finished checklist items, newest last, as one short line. */
 static String doneLine(String spec,int max){List<String> d=new ArrayList<>();Matcher m=DONE.matcher(spec==null?"":spec);while(m.find())d.add(m.group(1).trim());
  String s=String.join("; ",d);return s.length()>max?"…"+s.substring(s.length()-max):s;}
 private static String capped(String s,int max){return s.length()<=max?s:s.substring(0,max)+"\n… (the rest of the file is left out)";}
 private static List<String> names(ProjectFiles fs,String dir,String ext)throws IOException{List<String> out=new ArrayList<>();for(ProjectFiles.Entry e:fs.walk(dir,2000))if(!e.folder&&e.path.startsWith(dir.isEmpty()?"":dir+"/")&&e.name.length()>ext.length()&&e.name.endsWith(ext))out.add(e.name.substring(0,e.name.length()-ext.length()));return out;}
 /** Keys that earlier features saved with App.store, so a new feature can read the same data. */
 static String storeKeys(ProjectFiles fs)throws IOException{Set<String> keys=new LinkedHashSet<>();Pattern k=Pattern.compile("App\\.store\\.(?:get|set)\\(\\s*['\"]([^'\"]{1,40})['\"]");
  for(ProjectFiles.Entry e:fs.walk("js",200))if(e.name.endsWith(".js")&&!e.name.equals("app.js")){Matcher m=k.matcher(fs.read(e.path));while(m.find())keys.add(m.group(1));}return String.join(", ",keys);}

 // ------------------------------------------------------------------ one item
 /** Builds the item's files. Never throws for a model problem: the Result says what failed. */
 static Result build(ProjectFiles fs,Model model,AppBuilder.Platform p,String slug,String item,int number,int total,Consumer<String> log,BooleanSupplier stop){
  List<String> written=new ArrayList<>();Consumer<String> say=log==null?s->{}:log;
  try{String spec=fs.exists("SPEC.md")?fs.read("SPEC.md"):"";String name=AppBuilder.label(slug);
   String ctx="App: "+name+" ("+p.label+", "+p.stack+").\nThe whole app, in order: "+PhasedTeam.cut(spec.replaceAll("(?s)^.*## Checklist\\n","").replaceAll("- \\[[ xX]\\] ",""),1200).replace("\n","; ")+"\nAlready built: "+(doneLine(spec,500).isEmpty()?"nothing yet":doneLine(spec,500))+".\nNow build item "+number+" of "+total+": "+item+"\n";
   if(!supports(p))return new Result(false,written,"This platform is built by the folder agent.");
   for(int attempt=1;;attempt++){try{written.clear();/* a second try starts the item over; the files of a failed try were never written */
     switch(p){case WEB:web(fs,model,slug,item,ctx,written,say,stop);break;case PYTHON:python(fs,model,slug,item,ctx,written,say,stop);break;default:android(fs,model,slug,item,ctx,written,say,stop);}break;}
    catch(IOException e){if(attempt>=2||stop.getAsBoolean())throw e;say.accept("↻ That did not work ("+e.getMessage()+") Trying the item again");}}
   return new Result(true,written,"Wrote "+String.join(", ",written));
  }catch(IOException e){return new Result(false,written,e.getMessage()==null?e.toString():e.getMessage());}}

 // ---- web: js/<name>.js registers with js/app.js; css/<name>.css and the tags in index.html are added here
 private static void web(ProjectFiles fs,Model m,String slug,String item,String ctx,List<String> out,Consumer<String> say,BooleanSupplier stop)throws IOException{
  String n=moduleName(item,names(fs,"js",".js"));String js="js/"+n+".js";String keys=storeKeys(fs);
  String prompt=ctx+"\nWrite the file "+js+" (plain JavaScript, no libraries, no build step). A small core in js/app.js is already loaded. It gives you:\n"
   +"  App.register('"+n+"', function (root) { ... })  - your feature; build its whole interface inside the element root with DOM calls.\n"
   +"  App.store.get(key, fallback), App.store.set(key, value), App.store.has(key), App.store.remove(key)  - data saved on the device (localStorage; values are saved as JSON).\n"
   +"  App.uid() new unique id, App.today() date as YYYY-MM-DD, App.money(n) number with 2 decimals, App.clear(node) empties an element.\n"
   +"  App.el(tag, attributes, ...children)  - creates an element, e.g. App.el('button', {class: '"+n+"-btn', onclick: fn}, 'Save').\n"
   +"  App.on(eventName, fn) and App.emit(eventName, data)  - tell other features that data changed (for example App.emit('data-changed')).\n"
   +(keys.isEmpty()?"":"Data keys used by earlier features, use the same ones when you need the same data: "+keys+".\n")
   +"Give your CSS classes names that start with '"+n+"-'. Use only the App helpers listed above and standard browser functions; do not invent other helpers or libraries. Build only this item (the other items are built later, so do not build the rest of the app), and keep the file under about 120 lines. Write only JavaScript: no HTML tags and no <script> element. The code must be complete and really work: real logic, input checks, saving, no TODO and no placeholder. Reply with the complete file "+js+".";
  say.accept("✍️ Writing "+js);String code=gen(m,prompt,js,s->check(js,s,"App.register('"+n+"'"),say,stop);
  write(fs,js,code,out);
  Set<String> cls=new LinkedHashSet<>();Matcher cm=Pattern.compile("(?<![\\w-])("+Pattern.quote(n)+"-[a-z0-9-]+)").matcher(code);while(cm.find())cls.add(cm.group(1));
  String css="css/"+n+".css";boolean hasCss=false;
  if(!cls.isEmpty()){say.accept("🎨 Writing "+css);String cp="App: "+AppBuilder.label(slug)+" (web app). Write the file "+css+" that styles these CSS classes, which "+js+" uses: "+String.join(", ",cls)+".\nUse these variables from css/style.css: var(--bg), var(--text), var(--accent). Make it clean and responsive for a phone screen (flex or grid, padding, rounded corners, readable font sizes). Reply with the complete file "+css+".";
   try{String c=gen(m,cp,css,s->check(css,s,null),say,stop);write(fs,css,c,out);hasCss=true;}catch(IOException e){if(stop.getAsBoolean())throw e;say.accept("⚠️ No styles for "+n+": "+e.getMessage());}}
  String html=fs.read("index.html");String tag="  <script src=\""+js+"\"></script>\n";
  if(!html.contains(js)){html=html.contains("</body>")?html.replace("</body>",tag+"</body>"):html+tag;}
  if(hasCss&&!html.contains(css)){String link="  <link rel=\"stylesheet\" href=\""+css+"\">\n";html=html.contains("</head>")?html.replace("</head>",link+"</head>"):link+html;}
  write(fs,"index.html",html,out);}

 // ---- python: <pkg>/<name>.py defines register(commands); __main__.py finds every module itself
 private static void python(ProjectFiles fs,Model m,String slug,String item,String ctx,List<String> out,Consumer<String> say,BooleanSupplier stop)throws IOException{
  String pkg=AppBuilder.slug(slug).replace('-','_');
  if(item.toLowerCase(Locale.ROOT).matches("(?s).*\\b(readme|document(ation)?)\\b.*")){String f="README.md";say.accept("✍️ Writing "+f);String old=fs.exists(f)?fs.read(f):"";
   String code=gen(m,ctx+"\nCurrent "+f+":\n```\n"+capped(old,MAX_PROMPT_FILE)+"\n```\nWrite the complete new "+f+": what the app does, the features that exist (see 'Already built'), how to install and run it, and the commands. Reply with the complete file "+f+".",f,s->s.trim().length()<40?"too short":null,say,stop);write(fs,f,code,out);return;}
  String n=AppWriter.moduleName(item,names(fs,pkg,".py"));String py=pkg+"/"+n+".py";
  String prompt=ctx+"\nWrite the file "+py+" (Python 3, standard library only). Other modules in the package are found automatically. Your module must define:\n"
   +"  def register(commands):  - add one or more commands, e.g. commands['add-expense'] = (add_expense, 'Add an expense: add-expense AMOUNT CATEGORY')\n"
   +"Each command is a function that takes args (a list of strings), prints its result, and returns 0 on success or 1 on bad input.\n"
   +"Data is saved with: from .store import load, save   (load(name, default) and save(name, data) keep JSON files, so data survives restarts).\n"
   +"Put the real logic in separate functions so tests can call them. Check every input and print clear errors. Build only this item and keep the file under about 120 lines. Complete working code: no TODO, no placeholder. Reply with the complete file "+py+".";
  say.accept("✍️ Writing "+py);String code=gen(m,prompt,py,s->check(py,s,"def register("),say,stop);write(fs,py,code,out);
  String t="tests/test_"+n+".py";say.accept("✍️ Writing "+t);
  try{String tc=gen(m,"App: "+AppBuilder.label(slug)+" (Python). Write the pytest file "+t+" for the module "+py+", which is:\n```\n"+capped(code,MAX_PROMPT_FILE)+"\n```\nImport with: from "+pkg+" import "+n+". Test the plain logic functions (not input()). Use tmp_path and monkeypatch.setenv('"+pkg.toUpperCase(Locale.ROOT)+"_HOME', str(tmp_path)) so no real data is touched. Write 3 to 6 small tests. Reply with the complete file "+t+".",t,s->check(t,s,"def test_"),say,stop);write(fs,t,tc,out);}
  catch(IOException e){if(stop.getAsBoolean())throw e;say.accept("⚠️ No tests for "+n+": "+e.getMessage());}}

 // ---- android: <Name>Feature.kt is an object implementing Feature; Features.kt lists them and is rewritten here
 private static void android(ProjectFiles fs,Model m,String slug,String item,String ctx,List<String> out,Consumer<String> say,BooleanSupplier stop)throws IOException{
  String pkg=AppBuilder.androidPackage(AppBuilder.slug(slug));String dir="app/src/main/kotlin/"+pkg.replace('.','/');
  String n=moduleName(item,names(fs,dir,"Feature.kt").stream().map(s->s.replaceAll("([A-Z])","_$1").toLowerCase(Locale.ROOT).replaceFirst("^_","")).collect(java.util.stream.Collectors.toList()));
  String cls=camel(n)+"Feature";String f=dir+"/"+cls+".kt";
  String prompt=ctx+"\nWrite the Kotlin file "+f+" with this exact package line: package "+pkg+"\nIt must contain one object: object "+cls+" : Feature { ... } where Feature is already defined as:\n"
   +"interface Feature { val title: String; fun view(context: android.content.Context): android.view.View }\n"
   +"Build the whole interface in view() with plain Android views (LinearLayout, TextView, EditText, Button, ListView-like LinearLayout rows), no Compose, no libraries beyond the Android SDK and org.json.\n"
   +"Save data with context.getSharedPreferences(\""+pkg+"\", android.content.Context.MODE_PRIVATE) (store lists as JSON strings) so it survives restarts. Check every input and show errors with android.widget.Toast. Write the imports you use. Build only this item and keep the file under about 150 lines. Complete working code: no TODO, no placeholder. Reply with the complete file "+f+".";
  say.accept("✍️ Writing "+cls+".kt");String code=gen(m,prompt,f,s->check(f,s,"object "+cls),say,stop);
  if(!code.startsWith("package ")&&!code.contains("\npackage "))code="package "+pkg+"\n\n"+code;else code=code.replaceFirst("(?m)^package\\s+[\\w.]+","package "+pkg);
  write(fs,f,code,out);
  List<String> all=new ArrayList<>();for(String x:names(fs,dir,"Feature.kt"))all.add(camel(x.replaceAll("([A-Z])","_$1").toLowerCase(Locale.ROOT).replaceFirst("^_",""))+"Feature");if(!all.contains(cls))all.add(cls);
  write(fs,dir+"/Features.kt","package "+pkg+"\n\n/** Every feature of the app, in the order the main screen shows them. Rewritten by Vision when a feature is added. */\nobject Features {\n    val all: List<Feature> = listOf(\n"+String.join(",\n",all.stream().map(a->"        "+a).collect(java.util.stream.Collectors.toList()))+"\n    )\n}\n",out);}

 private static void write(ProjectFiles fs,String path,String text,List<String> out)throws IOException{fs.write(path,text.endsWith("\n")?text:text+"\n");if(!out.contains(path))out.add(path);}

 // ------------------------------------------------------------------ asking for one file
 interface Check{/** null when the file is fine, else what is wrong. */String problem(String code);}
 /** One file: ask, join the parts if the reply was cut off, check, and ask once more with the problem named. */
 static String gen(Model m,String prompt,String path,Check check,Consumer<String> say,BooleanSupplier stop)throws IOException{
  String problem=null;for(int attempt=0;attempt<2;attempt++){if(stop.getAsBoolean())throw new IOException("Stopped");
   String ask=attempt==0?prompt:prompt+"\n\nYour last file had a problem: "+problem+" Write the complete file again and fix it.";
   String reply=m.reply(SYSTEM,ask);Extracted x=extract(reply);if(x==null){problem="there was no ``` code block";continue;}
   StringBuilder code=new StringBuilder(x.code);int parts=1;
   while(!x.complete&&parts<MAX_PARTS){if(stop.getAsBoolean())throw new IOException("Stopped");say.accept("↻ "+path+" was cut off; asking for the rest");
    /* the last line of a cut-off reply is usually half written: drop it, the model writes it again */int cutAt=code.lastIndexOf("\n");if(cutAt>=0)code.setLength(cutAt);
    String[] ls=code.toString().split("\n");int from=Math.max(0,ls.length-25);String tail=String.join("\n",Arrays.copyOfRange(ls,from,ls.length));
    Extracted c=extract(m.reply(SYSTEM,"You were writing the file "+path+" and your reply stopped here:\n```\n"+tail+"\n```\nContinue with the very next line after the last line shown. Do not repeat any line. Reply with only the remaining lines of the file in one ``` code block."));
    if(c==null)break;String add=c.code;String last=ls.length==0?"":ls[ls.length-1];String[] as=add.split("\n",-1);int skip=0;while(skip<as.length&&skip<3&&!last.trim().isEmpty()&&as[skip].equals(last)){skip++;}
    add=String.join("\n",Arrays.copyOfRange(as,skip,as.length));code.append("\n").append(add);x=new Extracted(code.toString(),c.complete);parts++;}
   String text=unwrap(path,code.toString().replaceAll("\\s+$",""));if(!x.complete){problem="the file is not finished (it ends in the middle).";continue;}
   problem=check.problem(text);if(problem==null)return text+"\n";}
  throw new IOException("The model could not write "+path+": "+problem);}

 /** A .js or .css file that came wrapped in a &lt;script&gt; or &lt;style&gt; element, or followed by page markup, gets the wrapper removed. */
 static String unwrap(String path,String text){String lower=path.toLowerCase(Locale.ROOT);String tag=lower.endsWith(".js")?"script":lower.endsWith(".css")?"style":null;if(tag==null)return text;
  Matcher open=Pattern.compile("(?is)<"+tag+"\\b[^>]*>").matcher(text);if(open.find()){int end=text.toLowerCase(Locale.ROOT).indexOf("</"+tag+">",open.end());text=end<0?text.substring(open.end()):text.substring(open.end(),end);}
  else{int end=text.toLowerCase(Locale.ROOT).indexOf("</"+tag+">");if(end>=0)text=text.substring(0,end);}
  return text.replaceAll("^\\s*\n","").replaceAll("\\s+$","");}
 static final class Extracted{final String code;final boolean complete;Extracted(String c,boolean ok){code=c;complete=ok;}}
 /** The first ``` block of a reply. {@code complete} is false when the closing fence is missing. A reply without any fence counts only if it looks like code. */
 static Extracted extract(String reply){if(reply==null)return null;String r=ModelRouter.stripThink(reply).replace("\r\n","\n");String[] lines=r.split("\n",-1);int open=-1;
  for(int i=0;i<lines.length;i++)if(lines[i].trim().startsWith("```")){open=i;break;}
  if(open<0){String t=r.trim();if(t.split("\n").length<3)return null;return new Extracted(t,true);}
  StringBuilder b=new StringBuilder();boolean closed=false;for(int i=open+1;i<lines.length;i++){if(lines[i].trim().startsWith("```")){closed=true;break;}b.append(lines[i]).append('\n');}
  String code=b.toString().replaceAll("\\s+$","");if(code.isEmpty())return null;return new Extracted(code,closed);}

 // ------------------------------------------------------------------ checks
 private static final Pattern PLACEHOLDER=Pattern.compile("(?im)^\\s*(?://|#|/\\*|\\*|<!--)\\s*(?:todo\\b|\\.\\.\\.|rest of (?:the )?(?:code|file)|existing code|your code (?:here|goes)|implement (?:this|here|me)|add (?:your|more) .{0,30} here|unchanged)");
 /** Why this code cannot be used, or null. {@code must} is text the file has to contain. */
 static String check(String path,String code,String must){String c=code==null?"":code;String lower=path.toLowerCase(Locale.ROOT);boolean css=lower.endsWith(".css"),md=lower.endsWith(".md");
  int lines=0;for(String l:c.split("\n"))if(!l.trim().isEmpty())lines++;if(lines<(css?2:md?3:5))return "the file is almost empty.";
  Matcher pm=PLACEHOLDER.matcher(c);if(pm.find())return "it has a placeholder comment ("+pm.group().trim()+"); write the real code instead.";
  if(must!=null&&!c.contains(must))return "it must contain "+must+".";
  if(!md){String b=balance(c,lower.endsWith(".py"));if(b!=null)return b;}
  return null;}
 /** Brackets, braces and parentheses must pair up; text in strings and comments is skipped. Null when balanced. */
 static String balance(String s,boolean python){Deque<Character> st=new ArrayDeque<>();int n=s.length(),line=1;
  for(int i=0;i<n;i++){char ch=s.charAt(i);if(ch=='\n'){line++;continue;}
   if(python&&ch=='#'){while(i<n&&s.charAt(i)!='\n')i++;line++;continue;}
   if(!python&&ch=='/'&&i+1<n&&s.charAt(i+1)=='/'){while(i<n&&s.charAt(i)!='\n')i++;line++;continue;}
   if(!python&&ch=='/'&&i+1<n&&s.charAt(i+1)=='*'){int e=s.indexOf("*/",i+2);if(e<0)return "a /* comment is never closed.";for(int j=i;j<e;j++)if(s.charAt(j)=='\n')line++;i=e+1;continue;}
   if(ch=='"'||ch=='\''||ch=='`'){
    if((python||s.startsWith("\"\"\"",i))&&(s.startsWith("\"\"\"",i)||s.startsWith("'''",i))){String q=s.substring(i,i+3);int e=s.indexOf(q,i+3);if(e<0)return "a triple-quoted string is never closed (line "+line+").";for(int j=i;j<e;j++)if(s.charAt(j)=='\n')line++;i=e+2;continue;}
    int j=i+1;while(j<n){char d=s.charAt(j);if(d=='\\'){j+=2;continue;}if(d==ch)break;if(d=='\n'&&ch!='`')break;if(d=='\n')line++;j++;}
    if(j>=n||s.charAt(j)!=ch){if(ch=='\''&&!python)continue;/* an apostrophe in text, e.g. a regex or a comment-like word */return "a string starting on line "+line+" is never closed.";}i=j;continue;}
   if(ch=='('||ch=='['||ch=='{')st.push(ch);
   else if(ch==')'||ch==']'||ch=='}'){if(st.isEmpty())return "there is an extra "+ch+" on line "+line+".";char o=st.pop();if(o=='('&&ch!=')'||o=='['&&ch!=']'||o=='{'&&ch!='}')return "the "+o+" opened before line "+line+" does not match the "+ch+" there.";}}
  if(!st.isEmpty())return "a "+st.peek()+" is never closed (the file ends too early).";return null;}
}
