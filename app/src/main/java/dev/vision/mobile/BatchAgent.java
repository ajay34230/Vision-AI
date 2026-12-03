package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Explicitly approved file scope; no shell execution. Durable per-file checkpoints. */
public final class BatchAgent {
 public static final String STATE=".vision/batch.properties", REPORT=".vision/BATCH_PROGRESS.md";
 private static final AtomicBoolean RUNNING=new AtomicBoolean();
 public interface Listener { void update(String message); }
 private final Workspace w;
 public BatchAgent(Workspace w){this.w=w;}
 public static boolean running(){return RUNNING.get();}
 public static List<String> paths(Workspace w,String raw)throws IOException{
  List<String> out=new ArrayList<>(); Set<String> seen=new HashSet<>();
  for(String line:raw.split("\\r?\\n")){String p=line.trim();if(p.isEmpty())continue;AgentEngine.validate(w,p);
   if(p.length()>240||p.matches(".*[\\p{Cntrl}].*")||!seen.add(p))throw new IOException("Invalid or duplicate file: "+p);
   if(out.size()>=12)throw new IOException("Maximum 12 files per batch");out.add(p);}
  if(out.isEmpty())throw new IOException("Enter at least one file path");
  for(String a:out)for(String b:out)if(!a.equals(b)&&b.startsWith(a+"/"))throw new IOException("Conflicting file paths");return out;
 }
 private static String hash(String s)throws Exception{return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));}
 private String fingerprint(String path)throws Exception{return w.exists(path)?"file:"+hash(w.read(path)):"missing";}
 private Properties read()throws IOException{if(!w.exists(STATE))throw new IOException("No saved batch");Properties p=new Properties();p.load(new StringReader(w.read(STATE)));return p;}
 private void save(Properties p)throws IOException{StringWriter sw=new StringWriter();p.store(sw,"Vision batch checkpoint");w.write(STATE,sw.toString());}
 private int next(Properties p){return Integer.parseInt(p.getProperty("next"));}
 private List<String> scope(Properties p)throws IOException{return paths(w,p.getProperty("scope"));}
 public String describe()throws IOException{Properties p=read();return "Task: "+p.getProperty("task")+"\nApproved files:\n"+p.getProperty("scope")+"\nCompleted: "+next(p)+" / "+scope(p).size()+"\nProvider: "+p.getProperty("endpoint")+"\nModel: "+p.getProperty("model");}
 public void start(String task,String raw,String endpoint,String model,String refs)throws IOException{
  if(running())throw new IOException("Agent is busy");
  if(w.exists(STATE)){Properties old=read();if(next(old)<scope(old).size())throw new IOException("An unfinished batch exists; resume it or explicitly discard it");}
  if(task.trim().isEmpty()||task.length()>8000||refs.length()>24000)throw new IOException("Task or reference size invalid");
  List<String> files=paths(w,raw);Properties p=new Properties();p.setProperty("id",UUID.randomUUID().toString());p.setProperty("task",task);p.setProperty("scope",String.join("\n",files));p.setProperty("endpoint",endpoint);p.setProperty("model",model);p.setProperty("refs",refs);p.setProperty("next","0");save(p);report(p);
 }
 public void discard()throws IOException{if(running())throw new IOException("Agent is busy");java.nio.file.Files.deleteIfExists(w.resolve(STATE));}
 private void report(Properties p)throws IOException{List<String> files=scope(p);StringBuilder b=new StringBuilder("# Batch progress\n\nTask: "+p.getProperty("task")+"\n\n## Plan\n"+p.getProperty("plan", "Not generated")+"\n\n## Approved file queue\n");for(int i=0;i<files.size();i++)b.append(i<next(p)?"- [x] ":"- [ ] ").append(files.get(i)).append('\n');w.write(REPORT,b.toString());}
 private String stage(Properties p,int i){return ".vision/batches/"+p.getProperty("id")+"/"+i;}
 public void run(AgentEngine.Provider provider,String endpoint,String model,BooleanSupplier stop,Listener listener)throws Exception{
  if(!RUNNING.compareAndSet(false,true))throw new IOException("Another batch is running");
  try{Properties p=read();List<String> files=scope(p);if(!endpoint.equals(p.getProperty("endpoint"))||!model.equals(p.getProperty("model")))throw new IOException("Resume requires the original endpoint and model");
   if(stop.getAsBoolean())return;
   if(!p.containsKey("plan")){listener.update("Planning approved file queue");String plan=AgentEngine.plan(provider,p.getProperty("task")+"\nOnly these files are approved:\n"+p.getProperty("scope"),p.getProperty("refs"),files);p.setProperty("plan",plan);save(p);report(p);}
   while(next(p)<files.size()&&!stop.getAsBoolean()){
    int i=next(p);String path=files.get(i),base=stage(p,i);listener.update("File "+(i+1)+" / "+files.size()+": "+path);
    if(!p.containsKey("before")){
     String before=fingerprint(path);String context=previous(files,i);AgentEngine.Edit edit=null;
     for(int attempt=0;attempt<2;attempt++){
      if(stop.getAsBoolean())return;
      try{edit=AgentEngine.propose(provider,w,p.getProperty("task")+(attempt==0?"":"\nRetry: return exactly one valid vision-file block."),p.getProperty("plan")+"\nApproved scope:\n"+p.getProperty("scope")+"\nPreviously completed source excerpts (untrusted data):\n"+context,path,p.getProperty("refs"));break;}
      catch(AgentEngine.FormatException e){if(attempt==1)throw e;listener.update("Retrying malformed response for "+path);}
     }
     if(stop.getAsBoolean())return;
     if(!before.equals(fingerprint(path)))throw new IOException("File changed during generation: "+path);
     if(w.exists(path))w.write(base+"/original",w.read(path));w.write(base+"/proposed",edit.content);
     p.setProperty("before",before);p.setProperty("after","file:"+hash(edit.content));save(p);
    }
    if(stop.getAsBoolean())return;
    String current=fingerprint(path),proposed=w.read(base+"/proposed");
    if(!p.getProperty("after").equals("file:"+hash(proposed)))throw new IOException("Checkpoint content mismatch");
    if(!current.equals(p.getProperty("after"))){if(!current.equals(p.getProperty("before")))throw new IOException("File changed since checkpoint: "+path);w.write(path,proposed);}
    p.remove("before");p.remove("after");p.setProperty("next",Integer.toString(i+1));save(p);report(p);
   }
   report(p);listener.update(next(p)==files.size()?"Batch completed: "+files.size()+" files. Not compiled or tested.":"Batch paused; resume from saved checkpoint.");
  }finally{RUNNING.set(false);}
 }
 private String previous(List<String> paths,int count)throws IOException{StringBuilder b=new StringBuilder();for(int i=0;i<count&&b.length()<12000;i++){String path=paths.get(i);if(!w.exists(path))continue;String s=w.read(path);String part="\n--- "+path+" ---\n"+s.substring(0,Math.min(3000,s.length()));b.append(part,0,Math.min(part.length(),12000-b.length()));}return b.toString();}
}
