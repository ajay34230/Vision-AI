package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;
/**
 * Host evidence for "create an app" with a real small model: planner features, SPEC.md checklist, folder agent rounds
 * until the checklist is done (or the round limit). Usage: HostAppBuilderTest <models-dir> <threads> <id> [platform]
 */
public class HostAppBuilderTest {
 public static void main(String[] a)throws Exception{
  File models=new File(a[0]);int threads=Integer.parseInt(a[1]);String id=a[2];AppBuilder.Platform p=AppBuilder.Platform.valueOf(a.length>3?a[3]:"WEB");
  EmbeddedEngine e=new EmbeddedEngine(new NativeLlama());e.configure(8192,Integer.getInteger("out",900),threads);ModelCatalog.Entry m=ModelCatalog.find(id);e.load(id,new File(models,m.file));
  String request=System.getProperty("request","Create an advanced expense tracker app");String slug=AppBuilder.projectName(request);
  long t0=System.currentTimeMillis();String plan=EmbeddedEngine.forChat(e.chat(id,ChatPrompt.messages(ChatPrompt.SYSTEM,Collections.emptyList(),AppBuilder.plannerPrompt(request,p)),null));
  List<String> features=AppBuilder.features(plan);System.out.printf(Locale.ROOT,"planner: %d features in %.0f s%n  %s%n",features.size(),(System.currentTimeMillis()-t0)/1000.0,String.join("\n  ",features));
  File root=Files.createTempDirectory(slug).toFile();ProjectFiles.Local fs=new ProjectFiles.Local(root,slug);for(Map.Entry<String,String> f:AppBuilder.scaffold(p,slug).entrySet())fs.write(f.getKey(),f.getValue());fs.write("SPEC.md",AppBuilder.spec(request,p,slug,features));
  String raw=System.getProperty("raw");AppWriter.Model model=(sys,prompt)->{EmbeddedEngine.Result r=e.chat(id,ChatPrompt.messages(sys,Collections.emptyList(),prompt),null);if(raw!=null)try(FileWriter w=new FileWriter(raw,true)){w.write("=== RAW ("+r.tokens+" tokens, truncated="+r.truncated+")\n"+r.text+"\n");}return EmbeddedEngine.forChat(r);};
  int n=0,okCount=0;String item;while((item=AppBuilder.nextItem(fs.read("SPEC.md")))!=null&&n<Integer.getInteger("items",30)){int[] pr=AppBuilder.progress(fs.read("SPEC.md"));n++;long t1=System.currentTimeMillis();
   AppWriter.Result res=AppWriter.build(fs,model,p,slug,item,pr[1]-pr[0]+1,pr[1],s->System.out.println("  "+s),()->false);
   System.out.printf(Locale.ROOT,"item %d (%s): %s after %.0f s, %.0f s total  %s%n",n,item,res.ok?"OK":"FAILED",(System.currentTimeMillis()-t1)/1000.0,(System.currentTimeMillis()-t0)/1000.0,res.note);
   if(res.ok){okCount++;fs.write("SPEC.md",AppBuilder.tick(fs.read("SPEC.md"),item));for(String f:res.files)System.out.println("    "+f+" "+syntax(root,f));}}
  System.out.println("items ok: "+okCount+" of "+n);
  if(p==AppBuilder.Platform.WEB){try{Process pr=new ProcessBuilder("node","tests/dom-stub.js",root.getPath()).redirectErrorStream(true).start();System.out.println("--- run in a stub DOM (features that throw show as 'failed:') ---\n"+new String(pr.getInputStream().readAllBytes()));pr.waitFor();}catch(Exception ex){System.out.println("(no node: "+ex.getMessage()+")");}}
  System.out.println("files:");for(ProjectFiles.Entry f:fs.walk("",500))if(!f.folder)System.out.println("  "+f.path+" ("+f.size+" B)");
  System.out.println("--- SPEC.md ---\n"+fs.read("SPEC.md"));for(String f:new String[]{"index.html"})if(fs.exists(f))System.out.println("--- "+f+" ---\n"+fs.read(f));}

 /** Real syntax check of one written file with node or python on this machine. */
 static String syntax(File root,String path){try{String[] cmd=path.endsWith(".js")?new String[]{"node","--check",path}:path.endsWith(".py")?new String[]{"python3","-m","py_compile",path}:null;if(cmd==null)return "";
  Process pr=new ProcessBuilder(cmd).directory(root).redirectErrorStream(true).start();String o=new String(pr.getInputStream().readAllBytes());int c=pr.waitFor();return c==0?"syntax ok":"SYNTAX ERROR: "+o.trim().split("\n")[0];}catch(Exception ex){return "(no checker: "+ex.getMessage()+")";}}
}
