package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.*;
import java.util.regex.*;

/**
 * Team mode in small phases with its memory on disk. The planner splits the task into short phases; the designer (if the
 * task needs one) writes a short spec; then each phase is coded and reviewed on its own. Everything is saved as plain files
 * in one work folder, and each step reads back only what it needs (plan titles, this phase, a short design excerpt, one-line
 * notes from earlier phases and the end of the previous phase's work), trimmed to a character budget that fits the model's
 * context. Small prompts let the on-device engine allocate a smaller KV cache and read the prompt faster. A stopped or
 * interrupted task resumes at the next unfinished phase. Android-free.
 *
 * Folder layout: task.md, plan.md, design.md, phase-NN.md (work), review-NN.md, notes.md, state.txt, result.md.
 */
final class PhasedTeam {
 static final int MAX_PHASES=10;
 static final class Phase{final int number;final String title;Phase(int n,String t){number=n;title=t;}}
 private static final Pattern LINE=Pattern.compile("^\\s*(?:[-*#]+\\s*)?(?:\\*\\*)?(?:phase|step|stage)?\\s*(\\d{1,2})\\s*(?:\\*\\*)?\\s*[:.)\\-–—]\\s*(?:\\*\\*)?\\s*(.+)$",Pattern.CASE_INSENSITIVE);

 /** Numbered lines of the plan become phases ("Phase 1: …", "1. …", "Step 2) …"); at most MAX_PHASES; none → one phase with the whole task. */
 static List<Phase> parsePhases(String plan,String task){List<Phase> out=new ArrayList<>();if(plan!=null)for(String line:ModelRouter.stripThink(plan).split("\n")){Matcher m=LINE.matcher(line);if(!m.matches())continue;String t=m.group(2).replace("**","").replaceAll("<[^<>]{0,60}>","").replaceAll("[\\s—–-]+$","").trim();if(t.length()<4)continue;if(t.length()>400)t=t.substring(0,400);out.add(new Phase(out.size()+1,t));if(out.size()==MAX_PHASES)break;}
  if(out.isEmpty())out.add(new Phase(1,cut(task,400)));return out;}
 /** The coder's closing "SUMMARY:" line, else the first non-empty line, as a one-line note for later phases. */
 static String summary(String work){String s=null;for(String line:work.split("\n")){String l=line.trim().replace("**","");if(l.toUpperCase(Locale.ROOT).startsWith("SUMMARY:"))s=l.substring(8).trim();}
  if(s==null||s.isEmpty()){Matcher m=DEFS.matcher(work);LinkedHashSet<String> names=new LinkedHashSet<>();while(m.find()&&names.size()<12)names.add(m.group(1));if(!names.isEmpty())s="defines "+String.join(", ",names);}
  if(s==null||s.isEmpty())for(String line:work.split("\n"))if(!line.trim().isEmpty()&&!line.trim().startsWith("```")){s=line.trim();break;}return cut(s==null?"":s,240);}
 /** Names the work defines (Python, Kotlin, Java, JS/TS, Go, Rust, C#…), used when the model skipped its SUMMARY line. */
 private static final Pattern DEFS=Pattern.compile("(?m)^\\s*(?:export\\s+)?(?:(?:public|private|protected|internal|static|final|abstract|open|data|async|override|suspend)\\s+)*(?:def|class|fun|function|interface|object|enum|struct|fn|func|type)\\s+([A-Za-z_][A-Za-z0-9_]*)");
 static String cut(String s,int max){if(s==null)return "";if(s.length()<=max)return s;return s.substring(0,Math.max(0,max-1))+"…";}
 static String tail(String s,int max){if(s==null)return "";if(s.length()<=max)return s;return "…"+s.substring(s.length()-(max-1));}

 private final File dir;private final ModelRouter router;private final int budget;
 /** @param budget characters allowed for one step's material (request, plan, design, notes, previous work); the role text and skills come on top. */
 PhasedTeam(File dir,ModelRouter router,int budget){this.dir=dir;this.router=router;this.budget=Math.max(1200,budget);}
 /** Prompt budget from the on-device limits: about 3 characters per token, after the reply and ~600 tokens for instructions and skills. */
 static int budgetFor(int contextTokens,int replyTokens){return Math.max(1200,(contextTokens-replyTokens-600)*3);}

 /** True when the folder holds an unfinished run of this exact task. */
 boolean canResume(String task){return task.equals(read("task.md"))&&read("result.md").isEmpty()&&!read("plan.md").isEmpty();}
 int nextPhase(){try{return Integer.parseInt(read("state.txt").replaceAll("[^0-9]",""));}catch(NumberFormatException e){return 1;}}

 ModelRouter.Result run(String task,String skillsContext,ModelRouter.Role forced,ModelRouter.Caller caller,Consumer<String> progress,BooleanSupplier stopped)throws IOException{
  if(task==null||task.trim().isEmpty())throw new IOException("Describe the task first");
  if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create the team work folder");
  List<ModelRouter.Step> steps=new ArrayList<>();router.task(task);
  if(!canResume(task)){for(File f:files())if(!f.delete())throw new IOException("Cannot clear the previous work folder");write("task.md",task);write("state.txt","next=1");}
  else if(progress!=null)progress.accept("Resuming at phase "+nextPhase());
  String ctx=skillsContext==null||skillsContext.isEmpty()?"":"\n\nProject context (reference only):\n"+cut(skillsContext,budget/5);
  String plan=read("plan.md");
  if(plan.isEmpty()){plan=router.step(ModelRouter.Role.PLANNER,"Request:\n"+cut(task,budget/2)+ctx+"\n\nSplit the work into 3 to 8 small phases that can each be built and checked on their own, in order. Write one line per phase and nothing else, no code. Example of the form:\nPhase 1: Read and save the list in a JSON file — running it twice keeps the list\nPhase 2: …",caller,steps,progress,stopped);write("plan.md",plan);}
  List<Phase> phases=parsePhases(plan,task);StringBuilder outline=new StringBuilder();for(Phase p:phases)outline.append(p.number).append(". ").append(cut(p.title,120)).append('\n');String titles=cut(outline.toString(),budget/6);
  String design=read("design.md");
  if(design.isEmpty()&&ModelRouter.needsDesign(task)&&!new File(dir,"design.skip").exists()){design=router.step(ModelRouter.Role.DESIGNER,"Request:\n"+cut(task,budget/3)+"\n\nPhases:\n"+titles+"\nWrite a short design spec (at most 15 lines): screens, layout, components, colours, states. No code.",caller,steps,progress,stopped);write("design.md",design);}
  if(design.isEmpty())write("design.skip","");
  int first=Math.max(1,nextPhase());boolean all=true;StringBuilder open=new StringBuilder();
  for(int i=1;i<first&&i<=phases.size();i++)if(read(String.format(Locale.ROOT,"review-%02d.md",i)).isEmpty()||!ModelRouter.passed(read(String.format(Locale.ROOT,"review-%02d.md",i)))){all=false;open.append("Phase ").append(i).append(": see review-").append(String.format(Locale.ROOT,"%02d",i)).append(".md\n");}
  for(Phase p:phases){if(p.number<first)continue;
   if(progress!=null)progress.accept("Phase "+p.number+" of "+phases.size()+": "+cut(p.title,60));
   String notes=tail(read("notes.md"),budget/5),prev=p.number>1?tail(read(String.format(Locale.ROOT,"phase-%02d.md",p.number-1)),budget/4):"";
   String brief="Request (whole task):\n"+cut(task,budget/6)+"\n\nAll phases:\n"+titles+"\nYOUR PHASE "+p.number+": "+p.title
    +(design.isEmpty()?"":"\n\nDesign (excerpt):\n"+cut(design,budget/6))+(notes.isEmpty()?"":"\n\nDone so far:\n"+notes)+(prev.isEmpty()?"":"\n\nEnd of the previous phase's work:\n"+prev)
    +"\n\nDo only this phase. Give complete code for what it adds or changes. End with one line: SUMMARY: <what you built, files and functions>.";
   router.task(task+"\n"+p.title);ModelRouter.Role coder=forced!=null?forced:ModelRouter.codingRole(task+" "+p.title);
   String work=router.step(coder,brief,caller,steps,progress,stopped);String review="";boolean ok=false;
   for(int round=1;round<=2;round++){
    review=router.step(ModelRouter.Role.REVIEWER,"Request:\n"+cut(task,budget/6)+"\n\nPhase "+p.number+" to review: "+p.title+"\n\nWork:\n"+cut(work,budget/2)+"\n\nReview only this phase.",caller,steps,progress,stopped);
    if(ModelRouter.passed(review)){ok=true;break;}if(round==2)break;
    work=router.step(ModelRouter.Role.EXPERT,"Phase "+p.number+": "+p.title+"\n\nPREVIOUS ANSWER\n"+cut(work,budget/2)+"\n\nREVIEW FINDINGS\n"+cut(ModelRouter.stripThink(review).trim(),budget/4)+"\n\nReturn only the complete corrected work for this phase, ending with one line: SUMMARY: <what it does>.",caller,steps,progress,stopped);}
   write(String.format(Locale.ROOT,"phase-%02d.md",p.number),work);write(String.format(Locale.ROOT,"review-%02d.md",p.number),review);
   append("notes.md","Phase "+p.number+" ("+cut(p.title,60)+"): "+summary(work)+(ok?"":" [review still has open issues]")+"\n");
   write("state.txt","next="+(p.number+1));if(!ok){all=false;open.append("Phase ").append(p.number).append(": ").append(cut(ModelRouter.stripThink(review).trim(),300)).append('\n');}}
  StringBuilder result=new StringBuilder();for(Phase p:phases)result.append("## Phase ").append(p.number).append(": ").append(p.title).append("\n\n").append(read(String.format(Locale.ROOT,"phase-%02d.md",p.number))).append("\n\n");
  write("result.md",result.toString().trim());
  return new ModelRouter.Result(plan,design,result.toString().trim()+"\n\n(Work folder: "+phases.size()+" phases saved on this device)",open.toString().trim(),all,phases.size(),steps);}

 private File[] files(){File[] f=dir.listFiles();return f==null?new File[0]:f;}
 String read(String name){File f=new File(dir,name);if(!f.isFile())return "";try{return new String(java.nio.file.Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8);}catch(IOException e){return "";}}
 /** Atomic write: temp file then rename, so an interrupted save never leaves half a file. */
 private void write(String name,String text)throws IOException{File tmp=new File(dir,name+".tmp");try(FileOutputStream o=new FileOutputStream(tmp)){o.write(text.getBytes(StandardCharsets.UTF_8));o.getFD().sync();}if(!tmp.renameTo(new File(dir,name))){tmp.delete();throw new IOException("Cannot save "+name);}}
 private void append(String name,String text)throws IOException{write(name,read(name)+text);}
}
