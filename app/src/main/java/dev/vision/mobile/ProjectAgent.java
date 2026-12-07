package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.regex.*;

/**
 * Autonomous, controlled work on one workspace ({@link ProjectFiles}: a Vision project or a folder picked on the phone).
 *
 * <p>Each step the model sees a compact prompt (task, saved progress notes, a short folder overview and only the last
 * few steps) and answers with one ACTION: LIST, READ (80 numbered lines at a time), SEARCH, WRITE, EDIT (search/replace),
 * RENAME, DELETE, MKDIR, NOTE or DONE. That keeps every request small enough for 1–2B on-device models.
 *
 * <p>Control: the state is checkpointed after every step in the app's private storage (never in the person's folder),
 * so Pause, Cancel, a crash or an app restart can be resumed from the last step. Every few steps the model rewrites its
 * progress notes and the step log is cleared (context reset). Malformed replies are retried with a format reminder;
 * repeated failures or loops pause the run. Safeguards: deletes need the person's approval, every overwritten or deleted
 * file is backed up first (Undo restores the run), hidden and key/secret files are off limits, writes per run and steps
 * are capped. Android-free.
 */
final class ProjectAgent {
 interface Model {String reply(String system,String prompt)throws Exception;}
 interface Approver {boolean approve(String question);}
 interface Listener {void step(String line);}

 static final int READ_LINES=80,LIST_MAX=60,SEARCH_MAX=20,OBS_CHARS=1800,NOTES_CHARS=1200,KEEP_STEPS=4,MAX_FORMAT_ERRORS=3,MAX_FAILURES=4,MAX_REPEATS=3;
 static final long BACKUP_MAX=2_000_000;static final int FOLDER_DELETE_MAX=200;
 final int maxSteps,maxWrites,resetEvery;

 enum Status {READY,RUNNING,PAUSED,DONE,CANCELLED,FAILED}
 static final class Step {final String action,result;Step(String a,String r){action=a;result=r;}}

 private final ProjectFiles files;private final File dir;private final Model model;private final Approver approver;private final Listener listener;
 // durable state
 String task="",notes="",summary="",lastError="";Status status=Status.READY;int budgetEnd=0,step=0,writes=0,formatErrors=0,failures=0,sinceReset=0;
 final List<Step> recent=new ArrayList<>();final LinkedHashSet<String> changed=new LinkedHashSet<>();final List<String> undo=new ArrayList<>();
 private volatile boolean pauseAsked,cancelAsked;
 /** Long tasks (a development pack): DONE ends one small task (a checkpoint) and work continues; FINISH ends everything. */
 boolean continuous,autoContinue=true;int maxRounds=20,rounds=0,changeMark=0;final List<String> completed=new ArrayList<>();private boolean doneChallenged,bracesChecked,prefetched;
 /** Files read in this task (newest last), shown so a small model does not read the same file again and again. */
 final LinkedHashSet<String> readFiles=new LinkedHashSet<>();
 /** Instruction documents (README, START_HERE.txt, a plan) are pinned; code files named in the task are read normally, with line numbers to edit by (owner report: a pinned js/app.js could not be READ, so a 2B model re-read it until it paused). */
 static boolean instructionFile(String path){String n=path.toLowerCase(java.util.Locale.ROOT);return n.endsWith(".md")||n.endsWith(".txt")||n.endsWith(".rst")||!n.contains(".");}
 /** Opens short files the task names ("Read START_HERE.txt and QUICK_RULES.txt") before the first step. */
 private void prefetch(){int total=0;for(String f:namedFiles().split(", ")){if(f.isEmpty())continue;try{ProjectFiles.Entry e=files.stat(f);if(e==null||e.folder||e.size>2500||total+e.size>3500||!ProjectFiles.textName(e.name)||!instructionFile(f))continue;total+=e.size;
   String text=files.read(f).trim();pinned+=(pinned.isEmpty()?"":"\n")+"=== "+f+" ===\n"+text;readFiles.add(f);log("📌 Opened "+f+" (kept in view for the whole task)");}catch(IOException ignored){}}}
 /** The content block after an action line: a ``` fence (also one the model never closed, e.g. cut off by the output limit), or the plain text. */
 static String block(String body)throws AgentEngine.FormatException{String b=body==null?"":body.replace("\r\n","\n");String[] lines=b.split("\n",-1);int open=-1;for(int i=0;i<lines.length;i++)if(lines[i].trim().startsWith("```")){open=i;break;}
  if(open<0){String t=b.replaceAll("^\\s*\n","").replaceAll("\\s+$","");if(t.isEmpty())throw new AgentEngine.FormatException("no content");return t+"\n";}
  StringBuilder out=new StringBuilder();for(int i=open+1;i<lines.length;i++){if(lines[i].trim().startsWith("```"))break;out.append(lines[i]).append('\n');}
  String t=out.toString().replaceAll("\\s+$","");if(t.isEmpty())throw new AgentEngine.FormatException("empty block");return t+"\n";}
 private static final Pattern MICRO=Pattern.compile("(?m)^[ \\t>*#-]*\\**([A-Z]{1,3}\\d{1,3}-\\d{1,3})\\b\\**[:.)]?\\s*(.*)$");
 /** The first micro-task (a line starting with an id like B00-02) in the instruction files that no checkpoint has completed. */
 String currentMicroTask(){Matcher m=MICRO.matcher(pinned+"\n"+phasePin);while(m.find()){String id=m.group(1);boolean done=false;for(String c:completed)if(c.matches("(?s).*\\b"+Pattern.quote(id)+"\\b.*"))done=true;if(!done)return PhasedTeam.cut(id+" "+m.group(2).trim(),300);}return "";}
 /** The project's own progress file (PROGRESS.md anywhere, nearest the top), or null. */
 String progressFile(){try{String best=null;for(ProjectFiles.Entry e:files.walk("",ProjectFiles.MAX_WALK))if(e.name.equalsIgnoreCase("PROGRESS.md")&&!hidden(e.path)&&(best==null||e.path.split("/").length<best.split("/").length))best=e.path;return best;}catch(IOException e){return null;}}
 /** Instruction files the task names, kept in every prompt (they survive context resets). */
 String pinned="";
 /** The latest file the instructions point to (e.g. the current phase's task list), also kept in view. */
 String phasePin="";

 ProjectAgent(ProjectFiles files,File stateDir,Model model,Approver approver,Listener listener,int maxSteps,int maxWrites,int resetEvery)throws IOException{
  this.files=files;this.dir=stateDir;this.model=model;this.approver=approver;this.listener=listener==null?s->{}:listener;this.maxSteps=maxSteps;this.maxWrites=maxWrites;this.resetEvery=resetEvery;Files.createDirectories(dir.toPath());load();}
 ProjectAgent(ProjectFiles files,File stateDir,Model model,Approver approver,Listener listener)throws IOException{this(files,stateDir,model,approver,listener,40,30,6);}

 // ---------------------------------------------------------------- control
 void pause(){pauseAsked=true;}
 void cancel(){cancelAsked=true;}
 boolean unfinished(){return status==Status.RUNNING||status==Status.PAUSED||status==Status.FAILED&&!task.isEmpty();}
 /** Starts a new task; an unfinished one must be finished, cancelled or discarded first. */
 void start(String newTask)throws IOException{if(unfinished())throw new IOException("An unfinished task exists: resume, cancel or discard it first");String t=newTask==null?"":newTask.trim();if(t.isEmpty()||t.length()>4000)throw new IOException("Describe the task (1–4000 characters)");
  task=t;notes="";summary="";completed.clear();readFiles.clear();prefetched=false;pinned="";phasePin="";changeMark=0;lastError="";status=Status.PAUSED;step=writes=formatErrors=failures=sinceReset=0;recent.clear();changed.clear();clearUndo();save();log("▶ New task: "+t);}
 void discard()throws IOException{task="";completed.clear();changeMark=0;status=Status.READY;recent.clear();notes="";summary="";lastError="";step=0;save();}

 /** Runs until DONE, the step limit, Pause, Cancel or an error that needs the person. Resumes from the last checkpoint. */
 Status run(BooleanSupplier stopNow)throws IOException{
  if(task.isEmpty())throw new IOException("No task");if(status==Status.DONE||status==Status.CANCELLED)throw new IOException("This task is "+status.name().toLowerCase(Locale.ROOT)+"; start a new one");
  pauseAsked=false;cancelAsked=false;writes=0;rounds=0;budgetEnd=step+maxSteps;status=Status.RUNNING;lastError="";failures=Math.min(failures,MAX_FAILURES-1);formatErrors=0;save();log("▶ "+(step==0?"Starting":"Resuming at step "+(step+1)));
  while(true){
   if(cancelAsked){status=Status.CANCELLED;save();log("■ Cancelled after "+step+" steps. Undo can restore the files changed.");return status;}
   if(pauseAsked||stopNow!=null&&stopNow.getAsBoolean()){status=Status.PAUSED;save();log("⏸ Paused after step "+step+". Resume continues from here.");return status;}
   if(step>=budgetEnd){status=Status.PAUSED;lastError="Reached the limit of "+maxSteps+" steps per run";save();log("⏸ Step limit reached ("+maxSteps+" steps). Resume to allow "+maxSteps+" more.");return status;}
   if(sinceReset>=resetEvery)resetContext();
   if(step==0&&recent.isEmpty()&&!prefetched){prefetched=true;prefetch();save();}
   String reply;
   try{reply=model.reply(system(),prompt());}
   catch(Exception ex){failures++;lastError=msg(ex);log("⚠️ Model error: "+lastError);
    if(cancelAsked||pauseAsked)continue;if(failures>=MAX_FAILURES){status=Status.FAILED;save();log("✖ Stopped: the model failed "+failures+" times. Check the model, then Resume.");return status;}
    resetContext();continue;}
   failures=0;Action a=parse(reply);
   if(a==null&&!cancelAsked&&!pauseAsked){String said=PhasedTeam.cut(ModelRouter.stripThink(reply==null?"":reply).trim(),600);try{String again=model.reply(system(),prompt()+"\n\nYou answered:\n"+said+"\n\nNow reply with only the ACTION line for that, for example: ACTION: READ "+exampleFile());Action b=parse(again);if(b!=null){a=b;log("↻ Asked again for the action line");}}catch(Exception ignored){}}
   if(a==null){formatErrors++;step++;sinceReset++;record("(no valid action)","Your reply had no ACTION line. Reply with exactly one line like: ACTION: READ "+exampleFile());
    if(formatErrors>=MAX_FORMAT_ERRORS){status=Status.PAUSED;lastError="The model did not follow the action format "+formatErrors+" times";save();log("⏸ "+lastError+". Try a larger model, then Resume.");return status;}save();continue;}
   formatErrors=0;
   if(a.kind.matches("WRITE|INSERT|REPLACE|EDIT")&&a.body.trim().isEmpty()&&!cancelAsked&&!pauseAsked)a=withBody(a);
   if(repeats(a.line())>=MAX_REPEATS){step++;sinceReset++;record(a.line(),"You already did exactly this "+MAX_REPEATS+" times. Do something different, or DONE if the task is complete.");
    if(repeats(a.line())>=MAX_REPEATS+2){status=Status.PAUSED;lastError="The model is repeating the same action";save();log("⏸ "+lastError+". Resume to let it try again.");return status;}save();continue;}
   String result;
   if(a.kind.equals("DONE")&&changed.size()>changeMark&&!bracesChecked){bracesChecked=true;String bad=unbalanced();if(!bad.isEmpty()){step++;sinceReset++;record(a.line(),"Check before finishing: "+bad+" READ the file and fix it with REPLACE, then DONE.");save();continue;}}
   if(a.kind.equals("DONE")&&changed.size()<=changeMark&&!doneChallenged&&!continuous){doneChallenged=true;step++;sinceReset++;record(a.line(),"No file has been changed yet. If the task needs a change, do it now (READ, then INSERT or REPLACE). If it really needs no change, reply DONE again with the reason.");save();continue;}
   try{result=execute(a);}catch(IOException ex){result="ERROR: "+msg(ex);}
   if(a.kind.matches("WRITE|RENAME|DELETE|MKDIR"))overview=null;
   step++;sinceReset++;record(a.line(),result);
   if(a.kind.equals("FINISH")||a.kind.equals("DONE")&&!continuous){status=Status.DONE;summary=a.arg;save();writeProgress();log("✔ Done: "+a.arg);return status;}
   if(a.kind.equals("DONE")&&(changed.size()<=changeMark||!completed.isEmpty()&&completed.get(completed.size()-1).equalsIgnoreCase(PhasedTeam.cut(a.arg.replaceAll("\\s+"," "),160)))){
    step++;sinceReset++;record(a.line(),"Not a checkpoint: no file was created or changed since the last one"+(completed.isEmpty()?"":" ("+completed.get(completed.size()-1)+")")+". Start the next small task from the instructions now (the first one that is not in Completed so far) and change the files it asks for.");save();continue;}
   if(a.kind.equals("DONE")){completed.add(PhasedTeam.cut(a.arg.replaceAll("\\s+"," "),160));while(completed.size()>40)completed.remove(0);rounds++;summary=a.arg;log("✔ Checkpoint "+completed.size()+": "+a.arg);
    String pf=progressFile();if(pf!=null){backup(pf,files.read(pf));try{String old=files.read(pf);files.write(pf,old+(old.isEmpty()||old.endsWith("\n")?"":"\n")+"- "+new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.ROOT).format(new Date())+" "+completed.get(completed.size()-1)+" (checkpoint "+completed.size()+")\n");changed.add(pf);}catch(IOException ex){log("⚠️ Could not update "+pf+": "+msg(ex));}}
    doneChallenged=false;bracesChecked=false;changeMark=changed.size();writes=0;budgetEnd=step+maxSteps;resetContext();writeProgress();
    if(!autoContinue||rounds>=maxRounds){status=Status.PAUSED;lastError=autoContinue?"Paused after "+rounds+" checkpoints; say continue to go on":"Checkpoint saved; say continue for the next task";save();log("⏸ "+lastError);return status;}
    save();continue;}
   save();
  }
 }

 // ---------------------------------------------------------------- actions
/** Small models often stop right after "ACTION: WRITE file"; ask once for the content that belongs under that line. */
 private Action withBody(Action a){String what=a.kind.equals("WRITE")?"the whole content of "+a.arg:a.kind.equals("EDIT")?"the SEARCH/REPLACE block for "+a.arg:"the new lines for "+a.arg;
  try{String again=ModelRouter.stripThink(model.reply(system(),prompt()+"\n\nYou answered:\nACTION: "+a.line()+"\n\nThat line needs its content below it. Now write "+what+(a.kind.equals("EDIT")?"":" in one ``` block")+". Reply with only that, no ACTION line."));
   Action b=parse(again);String body=b!=null&&b.kind.equals(a.kind)?b.body:b==null?again:"";if(!body.trim().isEmpty()){log("↻ Asked for the content of "+a.arg);return new Action(a.kind,a.arg,"\n"+body);}}catch(Exception ignored){}
  return a;}
 static final class Action{final String kind,arg,body;Action(String k,String a,String b){kind=k;arg=a;body=b;}String line(){return kind+(arg.isEmpty()?"":" "+arg);}}
 private static final Pattern ACTION=Pattern.compile("(?im)^[ \\t>*`#-]*(?:\\d+[.)]\\s*)?(?:\\*\\*)?(?:ACTION\\s*:?\\s*)?(?:\\*\\*)?\\s*(LIST|READ|SEARCH|WRITE|EDIT|INSERT|REPLACE|RENAME|DELETE|MKDIR|NOTE|DONE|FINISH)\\b[ \\t:]*(.*)$");
 static Action parse(String reply){if(reply==null)return null;String r=ModelRouter.stripThink(reply).replace("\r\n","\n");
  boolean marked=r.contains("<|tool_call_start|>")||r.contains("<tool_call>");Matcher m=ACTION.matcher(r);if(marked||!m.find())return fromToolCall(r);
  String kind=m.group(1).toUpperCase(Locale.ROOT),arg=m.group(2).replaceAll("[`*]+$","").replaceAll("^[`*]+","").trim();String body=r.substring(m.end());
  arg=arg.replaceFirst("\\s+\\((?:only|use|shows|finds|the user|saves|then|added|replaces|for )[^)]*\\)?\\s*:?$","").replaceFirst("\\s+then the (?:new|whole).*$","").replaceFirst(":$","").trim();
  if(arg.startsWith("\"")&&arg.endsWith("\"")&&arg.length()>1)arg=arg.substring(1,arg.length()-1);
  if((kind.equals("SEARCH")||kind.equals("NOTE"))&&arg.isEmpty()||(kind.equals("DONE")||kind.equals("FINISH"))&&!arg.matches("(?s).*\\p{L}{3}.*"))return null;
  if(kind.equals("DONE")||kind.equals("FINISH"))arg=arg.replaceAll("(^|\\s)<([^<>]+)>?\\s*$","$1$2").trim();/* models copied the example's <angle brackets> */
  return new Action(kind,arg,body);}

 /** LFM2.5 pythonic calls ([read_file(path='a.kt')]) and Qwen JSON calls, mapped to the same actions (first call only). */
 static Action fromToolCall(String r){List<ToolCalls.Call> calls=ToolCalls.parse(r);if(calls.isEmpty())return null;ToolCalls.Call c=calls.get(0);String kind=ToolCalls.kind(c.name);if(kind==null)return null;
  String path=c.get("path","file","filename","file_path","filepath","folder","dir","directory","name");boolean textFirst=kind.equals("SEARCH")||kind.equals("NOTE")||kind.equals("DONE")||kind.equals("FINISH");if(path==null&&!textFirst)path=c.pos(0);String start=c.get("start","start_line","from_line","first"),end=c.get("end","end_line","to_line","last");
  String content=c.get("content","text","code","body","new_content","lines","data");if(content==null&&kind.equals("WRITE"))content=c.pos(1);String arg;
  switch(kind){
   case "READ":arg=(path==null?"":path)+(start!=null&&end!=null?" "+start+"-"+end:c.get("range","lines")!=null&&content==null?" "+c.get("range","lines"):"");break;
   case "LIST":arg=path==null?"":path;break;
   case "SEARCH":arg=c.get("query","pattern","text","term","q");if(arg==null)arg=c.pos(0);break;
   case "INSERT":{String at=c.get("line","after","after_line","at","position");arg=path==null||at==null?null:path+" "+at;break;}
   case "REPLACE":arg=path==null||start==null?null:path+" "+start+(end==null?"":"-"+end);break;
   case "RENAME":{String from=c.get("from","old","source","src","old_path","path"),to=c.get("to","new","target","dest","destination","new_path");if(from==null)from=c.pos(0);if(to==null)to=c.pos(1);arg=from==null||to==null?null:from+" -> "+to;break;}
   case "NOTE":case "DONE":case "FINISH":arg=c.get("summary","note","message","text","result","description");if(arg==null)arg=c.pos(0);if(arg==null)arg="";break;
   default:arg=path;}
  if(arg==null||(kind.equals("SEARCH")||kind.equals("NOTE"))&&arg.isEmpty()||(kind.equals("DONE")||kind.equals("FINISH"))&&!arg.matches("(?s).*\\p{L}{3}.*"))return null;
  String body=content==null?"":kind.equals("EDIT")?"\n"+content:"\n```\n"+content+"\n```\n";
  return new Action(kind,arg.trim(),body);}

 String execute(Action a)throws IOException{
  switch(a.kind){
   case "LIST":{String d=a.arg.isEmpty()||a.arg.equals(".")||a.arg.equals("/")?"":ProjectFiles.clean(a.arg,true);if(!d.isEmpty()&&hidden(d))throw new IOException("Hidden folders are off limits");
    List<ProjectFiles.Entry> es=files.list(d);StringBuilder b=new StringBuilder((d.isEmpty()?"Top folder":d)+" ("+es.size()+" items):");int n=0;
    for(ProjectFiles.Entry e:es){if(e.name.startsWith("."))continue;if(++n>LIST_MAX){b.append("\n… ").append(es.size()-LIST_MAX).append(" more");break;}b.append("\n").append(e.folder?"[dir] "+e.path+"/":e.path+"  ("+size(e.size)+")");}return b.toString();}
   case "READ":{String[] p=splitRange(a.arg);String f=resolve(allowed(p[0]));
    if(p[1]==null&&(pinned.contains("=== "+f+" ===\n")||phasePin.startsWith("=== "+f+" ===\n"))&&!changed.contains(f))return "You already have "+f+": it is shown under \"Instructions from the files named in the task\". Do what it says next.";
    if(p[1]==null)for(Step r:recent)if(r.action.startsWith("READ ")&&r.result.startsWith(f+" (")&&!changed.contains(f))return "You already read "+f+"; its content is in the steps above. Do not read it again: do what it says next (READ another file, or change a file).";
    if(!files.exists(f))throw new IOException("Not found: "+f+". It does not exist yet. To create it reply: ACTION: WRITE "+f+" and then its whole content in a ``` block.");
    readFiles.remove(f);readFiles.add(f);
    if(p[1]==null&&instructionFile(f)&&!changed.contains(f)&&!pinned.contains("=== "+f+" ===")&&(pinned.contains(f)||task.contains(f))&&!phasePin.startsWith("=== "+f+" ===")){String c=files.read(f).trim();if(c.length()<=2500){phasePin="=== "+f+" ===\n"+c;log("📌 Keeping "+f+" in view (named in the instructions)");}}String text=files.read(f);String[] lines=text.split("\n",-1);int total=text.endsWith("\n")?lines.length-1:lines.length;
    int from=p[1]==null?1:Math.max(1,Integer.parseInt(p[1])),to=p[2]==null?from+READ_LINES-1:Math.min(Integer.parseInt(p[2]),from+READ_LINES-1);to=Math.min(to,total);
    if(total==0)return f+" is empty.";if(from>total)throw new IOException(f+" has only "+total+" lines");
    StringBuilder b=new StringBuilder(f+" ("+total+" lines), lines "+from+"-"+to+":");for(int i=from;i<=to;i++)b.append("\n").append(i).append("| ").append(lines[i-1]);
    String full=b.substring(0,Math.min(b.length(),OBS_CHARS-2));for(Step r:recent)if(r.action.startsWith("READ ")&&r.result.startsWith(full))return "You already read this part of "+f+" and it has not changed since. Do not read it again: do the next thing the task needs (change a file, or DONE when this small task is finished).";if(to<total)b.append("\n… more: READ ").append(f).append(" ").append(to+1).append("-").append(Math.min(total,to+READ_LINES));return b.toString();}
   case "SEARCH":{List<String> hits=new ArrayList<>();for(String h:files.search(a.arg,SEARCH_MAX*2))if(!hidden(h.substring(0,h.indexOf(':')))&&hits.size()<SEARCH_MAX)hits.add(h);return hits.isEmpty()?"No matches for \""+a.arg+"\".":hits.size()+" matches:\n"+String.join("\n",hits);}
   case "MKDIR":{String d=allowed(a.arg);if(files.exists(d))throw new IOException(d+" already exists");files.mkdirs(d);changed.add(d+"/");undo("mkdir",d,null);return "Created folder "+d;}
   case "WRITE":{String f=allowed(a.arg);countWrite();String content;try{content=block(a.body);}catch(AgentEngine.FormatException ex){throw new IOException("Put the whole file content in a ``` block after the WRITE line ("+ex.getMessage()+")");}
    if(content.trim().isEmpty())throw new IOException("The file content is empty");String before=files.exists(f)?files.read(f):null;backup(f,before);files.write(f,content.endsWith("\n")?content:content+"\n");changed.add(f);
    return (before==null?"Created ":"Replaced ")+f+" ("+content.split("\n",-1).length+" lines)."+(a.body.split("```",-1).length%2==0?" (The ``` block was not closed. If the end of the file is missing, add it with INSERT; otherwise go on with the next task.)":"")+(before==null?"":"\n"+PhasedTeam.cut(CodeEdits.diff(f,before,files.read(f)),600));}
   case "EDIT":{String f=resolve(allowed(a.arg));countWrite();List<CodeEdits.Edit> edits=CodeEdits.parse("FILE: "+f+"\n"+a.body);if(edits.isEmpty())throw new IOException("After EDIT "+f+" write a block:\n<<<<<<< SEARCH\nexact old lines\n=======\nnew lines\n>>>>>>> REPLACE");
    String before=files.exists(f)?files.read(f):null;CodeEdits.Applied ap=CodeEdits.apply(edits,p->p.equals(f)?before:null,p->p.equals(f));if(!ap.errors.isEmpty())throw new IOException(String.join("\n",ap.errors)+(before==null?"":"\nREAD the file to copy the exact lines."));
    String after=ap.files.get(f);backup(f,before);files.write(f,after);changed.add(f);return "Edited "+f+":\n"+PhasedTeam.cut(CodeEdits.diff(f,before,after),900);}
   case "INSERT":case "REPLACE":{Matcher m=Pattern.compile("^(.+?)\\s+(?:after\\s+)?(?:lines?\\s+)?(\\d+)(?:\\s*(?:-|to|\\.\\.)\\s*(\\d+))?(?:[\\s:,(].*)?$",Pattern.CASE_INSENSITIVE).matcher(a.arg.trim());
    if(!m.matches())throw new IOException(a.kind.equals("INSERT")?"Use: INSERT <file> <line number>, then the new lines in a ``` block (they go after that line; 0 = at the top)":"Use: REPLACE <file> <from>-<to>, then the new lines in a ``` block");
    String f=resolve(allowed(m.group(1)));countWrite();
    if(!files.exists(f)){if(a.kind.equals("REPLACE"))throw new IOException("Not found: "+f+". To create it reply: ACTION: WRITE "+f+" and then its whole content in a ``` block.");String nb;try{nb=block(a.body);}catch(AgentEngine.FormatException ex){throw new IOException("Not found: "+f+". To create it reply: ACTION: WRITE "+f+" and then its whole content in a ``` block.");}
     backup(f,null);files.write(f,nb.endsWith("\n")?nb:nb+"\n");changed.add(f);overview=null;return "Created "+f+" ("+nb.split("\n",-1).length+" lines), because it did not exist.";}
    String before=files.read(f);List<String> lines=new ArrayList<>(Arrays.asList(before.split("\n",-1)));boolean endNl=before.endsWith("\n");if(endNl)lines.remove(lines.size()-1);
    String block;try{block=block(a.body);}catch(AgentEngine.FormatException ex){throw new IOException("Put the new lines in a ``` block after the "+a.kind+" line");}if(block.endsWith("\n"))block=block.substring(0,block.length()-1);
    List<String> add=Arrays.asList(block.split("\n",-1));int from=Integer.parseInt(m.group(2)),to=m.group(3)==null?from:Integer.parseInt(m.group(3));
    if(a.kind.equals("INSERT")){if(from<0||from>lines.size())throw new IOException(f+" has "+lines.size()+" lines; INSERT after 0-"+lines.size());lines.addAll(from,add);}
    else{if(from<1||to<from||to>lines.size())throw new IOException(f+" has "+lines.size()+" lines; REPLACE a range like 2-3 inside 1-"+lines.size());for(int i=from;i<=to;i++)lines.remove(from-1);lines.addAll(from-1,add);}
    String after=String.join("\n",lines)+(endNl?"\n":"");backup(f,before);files.write(f,after);changed.add(f);
    int first=a.kind.equals("INSERT")?from+1:from,last=first+add.size()-1;StringBuilder r=new StringBuilder((a.kind.equals("INSERT")?"Inserted "+add.size()+" lines after line "+from+" of ":"Replaced lines "+from+"-"+to+" of ")+f+". Now lines "+Math.max(1,first-2)+"-"+Math.min(lines.size(),last+2)+":");
    for(int i=Math.max(1,first-2);i<=Math.min(lines.size(),last+2);i++)r.append("\n").append(i).append("| ").append(lines.get(i-1));
    if(a.kind.equals("INSERT")&&from>0&&lines.get(from-1).equals("}")&&!add.isEmpty()&&add.get(0).matches("\\s+\\S.*"))r.append("\nWarning: the new indented lines are after line ").append(from).append(" '}', which closes a block. If they belong inside it, fix it with REPLACE so they come before that '}'.");
    return r.toString();}
   case "RENAME":{String[] p=a.arg.split("\\s*(?:->|→|\\s+to\\s+)\\s*",2);if(p.length<2)throw new IOException("Use: RENAME old/path -> new/path");String from=allowed(p[0].trim()),to=allowed(p[1].trim());files.rename(from,to);changed.add(to);undo("rename",from,to);return "Renamed "+from+" to "+to;}
   case "DELETE":{String f=allowed(a.arg);ProjectFiles.Entry e=files.stat(f);if(e==null)throw new IOException("Not found: "+f);List<ProjectFiles.Entry> inside=e.folder?files.walk(f,FOLDER_DELETE_MAX+1):Collections.singletonList(e);
    if(inside.size()>FOLDER_DELETE_MAX)throw new IOException("Folder "+f+" has more than "+FOLDER_DELETE_MAX+" files; the agent may not delete it");
    if(approver==null||!approver.approve("Delete "+(e.folder?"the folder "+f+" ("+inside.size()+" files)":f)+"?\nA backup is kept so Undo can restore it."))return "The user did not allow deleting "+f+". Continue without deleting it.";
    for(ProjectFiles.Entry x:inside)backup(x.path,x.size<=BACKUP_MAX?files.read(x.path):null);files.delete(f);changed.add(f+" (deleted)");return "Deleted "+f;}
   case "NOTE":{notes=PhasedTeam.cut((notes.isEmpty()?"":notes+"\n")+"- "+a.arg,NOTES_CHARS);return "Noted.";}
   case "DONE":return "Finished: "+a.arg;
   case "FINISH":return "Whole task finished: "+a.arg;
   default:throw new IOException("Unknown action");}}

 private void countWrite()throws IOException{if(++writes>maxWrites)throw new IOException("Write limit for this run reached ("+maxWrites+"); finish with DONE or let the person continue");}
 /** Paths the agent may touch: inside the workspace, not hidden (.git, .env), not keys or secrets. */
 String allowed(String raw)throws IOException{String p=ProjectFiles.clean(raw.replaceAll("^[`'\"]+|[`'\"]+$",""),false);if(hidden(p))throw new IOException("Hidden files and folders (like .git) are off limits: "+p);
  String n=p.substring(p.lastIndexOf('/')+1).toLowerCase(Locale.ROOT);if(n.endsWith(".jks")||n.endsWith(".keystore")||n.endsWith(".pem")||n.endsWith(".key")||n.endsWith(".p12")||n.equals("local.properties")||n.equals("google-services.json")||n.contains("secret")||n.contains("credential")||n.startsWith("id_rsa"))throw new IOException("Key and secret files are off limits: "+p);return p;}
 /** A path the model got slightly wrong ("src/Fleet.kt" for "app/src/.../Fleet.kt"): a unique file of that name is used instead. */
 String resolve(String p)throws IOException{if(files.exists(p))return p;String name=p.substring(p.lastIndexOf('/')+1);String found=null;
  for(ProjectFiles.Entry e:files.walk("",ProjectFiles.MAX_WALK))if(e.name.equals(name)&&!hidden(e.path)){if(found!=null)return p;found=e.path;}return found==null?p:found;}
 private String exampleFile(){try{for(ProjectFiles.Entry e:files.walk("",20))if(!hidden(e.path))return e.path;}catch(IOException ignored){}return "README.md";}
 private static boolean hidden(String p){for(String s:p.split("/"))if(s.startsWith("."))return true;return false;}
 private static String[] splitRange(String arg){Matcher m=Pattern.compile("^(.*?)(?:\\s+(?:lines?\\s+)?(\\d+)\\s*(?:-|to|\\.\\.)\\s*(\\d+))?\\s*$").matcher(arg.trim());if(m.matches())return new String[]{m.group(1).trim(),m.group(2),m.group(3)};return new String[]{arg.trim(),null,null};}
 private static String size(long b){return b<1024?b+" B":b<1024*1024?(b/1024)+" KB":(b/1024/1024)+" MB";}
 private int repeats(String line){int n=0;for(int i=recent.size()-1;i>=0;i--){if(recent.get(i).action.equals(line))n++;else break;}return n;}
 private void record(String action,String result){recent.add(new Step(action,PhasedTeam.cut(result,OBS_CHARS)));while(recent.size()>KEEP_STEPS*3)recent.remove(0);log((result.startsWith("ERROR")?"⚠️ ":"• ")+"Step "+step+": "+action+" → "+firstLine(result));}
 private static String firstLine(String s){int i=s.indexOf('\n');String l=i<0?s:s.substring(0,i);return l.length()>140?l.substring(0,140)+"…":l;}
 private static String msg(Throwable t){return t.getMessage()==null?t.toString():t.getMessage();}
 private void log(String s){listener.step(s);try{Files.write(new File(dir,"log.txt").toPath(),(s+"\n").getBytes(StandardCharsets.UTF_8),StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(IOException ignored){}}

 // ---------------------------------------------------------------- prompts
 static final String SYSTEM="You are a careful coding agent. You work on the files of one project by replying with exactly ONE action per reply. The first line of every reply starts with ACTION:\n"+
  "The actions (each example line is a complete action line):\n"+
  "To see a folder:\nACTION: LIST app/src\n"+
  "To see 80 numbered lines of a file (add a range like 81-160 for more):\nACTION: READ app/src/Main.kt\n"+
  "To find text in all files:\nACTION: SEARCH fun main\n"+
  "To add lines after line 12 (0 = at the top), write the new lines in a ``` block below the action line:\nACTION: INSERT app/src/Main.kt 12\n"+
  "To replace lines 5 to 7 with the lines in a ``` block below the action line:\nACTION: REPLACE app/src/Main.kt 5-7\n"+
  "To create a new file, write its whole content in a ``` block below the action line:\nACTION: WRITE docs/notes.md\n"+
  "To rename or move:\nACTION: RENAME old/Name.kt -> new/Name.kt\n"+
  "To delete (the user must approve):\nACTION: DELETE old/File.kt\n"+
  "To make a folder:\nACTION: MKDIR docs\n"+
  "To save a progress note:\nACTION: NOTE the parser is in Parser.kt\n"+
  "When the whole task is finished, say what you changed:\nACTION: DONE Added totalSeats() to Main.kt\n"+
  "(Bigger models may also use EDIT <file> with <<<<<<< SEARCH, exact old lines, =======, new lines, >>>>>>> REPLACE.)\n"+
  "Rules: paths are relative to the project, exactly as in the file list. READ a file before you change it and use the line numbers READ shows. Never invent file contents you have not read.";
 static final String CONTINUOUS="\nThis is a long task done in small steps. Work on ONE small task at a time: read only what it needs, make the change, save progress in the project's own progress file if it has one. When that small task is done reply ACTION: DONE <what you finished, with its id if it has one>; the work then continues with the next small task. Only when every part of the whole task is finished reply ACTION: FINISH <summary>.\nYou cannot run, compile or test code here. Never claim that tests passed; write what must be tested into the project's testing notes instead.";
 /** LFM2 / LFM2.5 write tool calls, not ACTION lines (LiquidAI chat_template.jinja); this shows them the call form for every action, so they do more than READ. */
 static final String CALL_STYLE="\nYou may also write each action as one tool call in brackets instead of an ACTION line, for example:\n[list(path=\"app/src\")]\n[read_file(path=\"app/Main.kt\")]\n[search(query=\"fun main\")]\n[insert(path=\"app/Main.kt\", line=12, content=\"fun a() {}\")]\n[replace_lines(path=\"app/Main.kt\", start=5, end=7, content=\"new text\")]\n[write_file(path=\"docs/notes.md\", content=\"text\")]\n[done(summary=\"what you changed\")]\nAfter you have read a file, change it with insert or replace_lines, then call done.";
 private boolean callStyle;/** True for models that answer with tool calls (LFM2 family). */ void callStyle(boolean on){callStyle=on;}
 static boolean wantsCallStyle(String modelId){return modelId!=null&&modelId.toLowerCase(java.util.Locale.ROOT).startsWith("lfm");}
 String system(){String base=callStyle?SYSTEM+CALL_STYLE:SYSTEM;return continuous?base+CONTINUOUS:base;}
 String prompt()throws IOException{StringBuilder b=new StringBuilder();b.append("Task: ").append(task).append("\n");String named=namedFiles();if(!named.isEmpty())b.append("Files named in the task: ").append(named).append("\n");if(!pinned.isEmpty())b.append("\nInstructions from the files named in the task (follow them step by step):\n").append(pinned).append(phasePin.isEmpty()?"":"\n"+phasePin).append("\n");
  if(!notes.isEmpty())b.append("\nProgress notes:\n").append(notes).append("\n");
  if(!readFiles.isEmpty()){List<String> rf=new ArrayList<>(readFiles);b.append("\nFiles you have read: ").append(String.join(", ",rf.subList(Math.max(0,rf.size()-10),rf.size()))).append("\n");}
  if(!completed.isEmpty()){b.append("\nCompleted so far:");for(String c:completed.subList(Math.max(0,completed.size()-8),completed.size()))b.append("\n- ").append(c);b.append("\n");}
  if(!changed.isEmpty())b.append("\nChanged so far: ").append(PhasedTeam.cut(String.join(", ",changed),400)).append("\n");
  b.append("\n").append(overview());
  List<Step> show=recent.subList(Math.max(0,recent.size()-KEEP_STEPS),recent.size());if(!show.isEmpty()){b.append("\nLast steps:");int n=step-show.size()+1;for(Step s:show)b.append("\n[").append(n++).append("] ").append(s.action).append("\n").append(s.result);b.append("\n");}
  String cur=continuous?currentMicroTask():"";if(!cur.isEmpty())b.append("\nCurrent small task: ").append(cur).append("\nDo only this one now. When it is done reply ACTION: DONE ").append(cur.substring(0,cur.indexOf(' ')<0?cur.length():cur.indexOf(' '))).append(" <what you did>.\n");
  b.append("\nStep ").append(step+1).append(". Reply with one ACTION line.");return b.toString();}
 /** The top of the folder, a few levels, kept short. */
 String overview()throws IOException{if(overview!=null&&sinceReset>0)return overview;StringBuilder b=new StringBuilder("Project files:");int n=0;for(ProjectFiles.Entry e:files.walk("",30)){if(hidden(e.path))continue;b.append("\n").append(e.path);if(++n>=30){b.append("\n… more: use LIST or SEARCH");break;}}if(n==0)b.append(" (none yet)");return overview=b.toString();}
 private String overview;
 /** Files the task mentions by name ("Fleet.kt"), with their real paths, so a small model does not have to hunt for them. */
 String namedFiles(){List<String> out=new ArrayList<>();try{Matcher m=Pattern.compile("[A-Za-z0-9_./-]+\\.[A-Za-z0-9]{1,6}").matcher(task);Set<String> seen=new HashSet<>();List<ProjectFiles.Entry> all=null;
  while(m.find()&&out.size()<5){String w=m.group();String name=w.substring(w.lastIndexOf('/')+1);if(!seen.add(name))continue;if(all==null)all=files.walk("",ProjectFiles.MAX_WALK);for(ProjectFiles.Entry e:all)if(!hidden(e.path)&&(e.path.equals(w)||e.name.equals(name)))out.add(e.path);}}catch(IOException ignored){}return String.join(", ",out);}

 /** Context reset: the model condenses what it learned into the progress notes, then the step log starts fresh. */
 void resetContext(){if(recent.isEmpty()){sinceReset=0;return;}
  StringBuilder p=new StringBuilder("Task: "+task+"\n");if(!notes.isEmpty())p.append("Notes so far:\n").append(notes).append("\n");p.append("Recent steps:\n");for(Step s:recent)p.append("- ").append(s.action).append(" → ").append(firstLine(s.result)).append("\n");
  if(!changed.isEmpty())p.append("Files changed: ").append(String.join(", ",changed)).append("\n");
  p.append("\nIn one short line, what should be done next for the task? If the task is complete, write: finished. Only that line.");
  String next=null;try{next=CompletionGuard.answerOnly(model.reply("You plan the next step of a coding task. Be brief and factual.",p.toString()));}catch(Exception ex){log("⚠️ Could not ask for the next step: "+msg(ex));}
  notes=factualNotes(next);
  recent.clear();sinceReset=0;try{save();writeProgress();}catch(IOException ignored){}log("🧠 Context reset at step "+step+": progress notes saved");}

 /** Notes built from what really happened (small models invent progress), plus the model's one-line next step. */
 String factualNotes(String next){LinkedHashSet<String> facts=new LinkedHashSet<>();if(!notes.isEmpty())for(String l:notes.split("\n"))if(!l.startsWith("- Next:")&&!l.trim().isEmpty())facts.add(l);
  for(Step s:recent){String r=firstLine(s.result);if(s.action.startsWith("READ ")&&!r.startsWith("ERROR"))facts.add("- Read "+r.replaceFirst(":$",""));else if(s.action.startsWith("LIST")&&!r.startsWith("ERROR"))facts.add("- Listed "+r.replaceFirst(":$",""));else if(s.action.startsWith("SEARCH"))facts.add("- "+s.action+": "+r);else if(r.startsWith("ERROR"))facts.add("- Failed: "+s.action+" ("+PhasedTeam.cut(r.substring(6).trim(),100)+")");else if(!s.action.startsWith("NOTE"))facts.add("- "+r.replaceFirst(":$",""));}
  List<String> l=new ArrayList<>(facts);while(l.size()>10)l.remove(0);String n=next==null?"":next.trim().replaceAll("\\s+"," ");if(n.startsWith("-"))n=n.substring(1).trim();
  return PhasedTeam.cut(String.join("\n",l)+(n.isEmpty()?"":"\n- Next: "+PhasedTeam.cut(n,200)),NOTES_CHARS);}

 /** Changed code files whose { } count differs (a frequent small-model slip); "" when all look balanced. */
 String unbalanced(){StringBuilder b=new StringBuilder();for(String f:changed){if(f.endsWith("/")||f.endsWith(" (deleted)")||!f.matches(".*\\.(kt|kts|java|js|ts|c|cpp|h|cs|swift|go|rs|dart|gradle|json|css|php|scala)$"))continue;
  try{String t=files.read(f);int o=0,c=0;for(int i=0;i<t.length();i++){char ch=t.charAt(i);if(ch=='{')o++;else if(ch=='}')c++;}if(o!=c)b.append(f).append(" has ").append(o).append(" '{' but ").append(c).append(" '}'. ");}catch(IOException ignored){}}return b.toString().trim();}

 // ---------------------------------------------------------------- backups and undo
 private File backups(){return new File(dir,"backup");}
 /** Before a file is overwritten or deleted: keep its old content (null = the file is new). */
 private void backup(String path,String before)throws IOException{if(before==null&&!changed.contains(path)&&!alreadyBacked(path)){undo("create",path,null);return;}if(before==null||alreadyBacked(path))return;
  Files.createDirectories(backups().toPath());String name=String.format(Locale.ROOT,"%04d",undo.size())+".bak";Files.write(new File(backups(),name).toPath(),before.getBytes(StandardCharsets.UTF_8));undo("restore",path,name);}
 private boolean alreadyBacked(String path){for(String u:undo){String[] p=u.split("\t");if(p.length>1&&p[1].equals(path))return true;}return false;}
 private void undo(String op,String a,String b){undo.add(op+"\t"+a+(b==null?"":"\t"+b));}
 private void clearUndo(){undo.clear();File[] old=backups().listFiles();if(old!=null)for(File f:old)f.delete();}
 boolean canUndo(){return !undo.isEmpty();}
 /** Puts every file this task changed back as it was before (newest change first). */
 List<String> undoAll()throws IOException{if(status==Status.RUNNING)throw new IOException("Pause the agent first");List<String> done=new ArrayList<>();
  for(int i=undo.size()-1;i>=0;i--){String[] u=undo.get(i).split("\t");try{switch(u[0]){
   case "restore":files.write(u[1],new String(Files.readAllBytes(new File(backups(),u[2]).toPath()),StandardCharsets.UTF_8));done.add("restored "+u[1]);break;
   case "create":if(files.exists(u[1])){files.delete(u[1]);done.add("removed "+u[1]);}break;
   case "rename":if(files.exists(u[2])&&!files.exists(u[1])){files.rename(u[2],u[1]);done.add("renamed back "+u[1]);}break;
   case "mkdir":if(files.exists(u[1])&&files.list(u[1]).isEmpty()){files.delete(u[1]);done.add("removed folder "+u[1]);}break;}}catch(IOException ex){done.add("could not undo "+u[1]+": "+ex.getMessage());}}
  clearUndo();changed.clear();save();log("↩ Undo: "+(done.isEmpty()?"nothing to undo":String.join(", ",done)));return done;}

 // ---------------------------------------------------------------- persistence
 private File stateFile(){return new File(dir,"agent.properties");}
 void save()throws IOException{Properties p=new Properties();p.setProperty("task",task);p.setProperty("continuous",""+continuous);p.setProperty("autoContinue",""+autoContinue);p.setProperty("changeMark",""+changeMark);p.setProperty("completed",String.join("\n",completed));p.setProperty("readFiles",String.join("\n",readFiles));p.setProperty("prefetched",""+prefetched);p.setProperty("pinned",pinned);p.setProperty("phasePin",phasePin);p.setProperty("notes",notes);p.setProperty("summary",summary);p.setProperty("lastError",lastError);p.setProperty("status",status.name());
  p.setProperty("step",""+step);p.setProperty("writes",""+writes);p.setProperty("formatErrors",""+formatErrors);p.setProperty("failures",""+failures);p.setProperty("sinceReset",""+sinceReset);
  p.setProperty("changed",String.join("\n",changed));p.setProperty("undo",String.join("\n",undo));p.setProperty("steps",""+recent.size());for(int i=0;i<recent.size();i++){p.setProperty("a"+i,recent.get(i).action);p.setProperty("r"+i,recent.get(i).result);}
  File tmp=new File(dir,"agent.properties.tmp");try(Writer w=new OutputStreamWriter(new FileOutputStream(tmp),StandardCharsets.UTF_8)){p.store(w,"Vision agent checkpoint");}Files.move(tmp.toPath(),stateFile().toPath(),StandardCopyOption.REPLACE_EXISTING);}
 private void load()throws IOException{if(!stateFile().isFile())return;Properties p=new Properties();try(Reader r=new InputStreamReader(new FileInputStream(stateFile()),StandardCharsets.UTF_8)){p.load(r);}
  task=p.getProperty("task","");continuous=Boolean.parseBoolean(p.getProperty("continuous","false"));autoContinue=Boolean.parseBoolean(p.getProperty("autoContinue","true"));changeMark=Integer.parseInt(p.getProperty("changeMark","0"));for(String c:p.getProperty("completed","").split("\n"))if(!c.isEmpty())completed.add(c);for(String c:p.getProperty("readFiles","").split("\n"))if(!c.isEmpty())readFiles.add(c);prefetched=Boolean.parseBoolean(p.getProperty("prefetched","false"));pinned=p.getProperty("pinned","");phasePin=p.getProperty("phasePin","");notes=p.getProperty("notes","");summary=p.getProperty("summary","");lastError=p.getProperty("lastError","");try{status=Status.valueOf(p.getProperty("status","READY"));}catch(IllegalArgumentException e){status=Status.READY;}
  if(status==Status.RUNNING){status=Status.PAUSED;lastError="The app stopped during step "+(Integer.parseInt(p.getProperty("step","0"))+1)+"; resume to continue";}
  step=Integer.parseInt(p.getProperty("step","0"));writes=Integer.parseInt(p.getProperty("writes","0"));formatErrors=Integer.parseInt(p.getProperty("formatErrors","0"));failures=Integer.parseInt(p.getProperty("failures","0"));sinceReset=Integer.parseInt(p.getProperty("sinceReset","0"));
  for(String c:p.getProperty("changed","").split("\n"))if(!c.isEmpty())changed.add(c);for(String u:p.getProperty("undo","").split("\n"))if(!u.isEmpty())undo.add(u);
  int n=Integer.parseInt(p.getProperty("steps","0"));for(int i=0;i<n;i++)recent.add(new Step(p.getProperty("a"+i,""),p.getProperty("r"+i,"")));}
 /** A readable progress report (shown in the app). */
 String progress(){StringBuilder b=new StringBuilder();b.append("Task: ").append(task.isEmpty()?"(none)":task).append("\nStatus: ").append(status.name().toLowerCase(Locale.ROOT)).append(" • step ").append(step).append(" • ").append(writes).append(" file change").append(writes==1?"":"s");
  if(!lastError.isEmpty())b.append("\nNote: ").append(lastError);if(!summary.isEmpty())b.append("\nResult: ").append(summary);if(!completed.isEmpty())b.append("\nCompleted (").append(completed.size()).append("): ").append(String.join("; ",completed.subList(Math.max(0,completed.size()-10),completed.size())));if(!changed.isEmpty())b.append("\nChanged: ").append(String.join(", ",changed));if(!notes.isEmpty())b.append("\n\nProgress notes:\n").append(notes);return b.toString();}
 private void writeProgress(){try{Files.write(new File(dir,"PROGRESS.md").toPath(),("# Agent progress\n\n"+progress()+"\n").getBytes(StandardCharsets.UTF_8));}catch(IOException ignored){}}
 String logText(int maxChars){try{String s=new String(Files.readAllBytes(new File(dir,"log.txt").toPath()),StandardCharsets.UTF_8);return s.length()>maxChars?"…"+s.substring(s.length()-maxChars):s;}catch(IOException e){return "";}}
}
