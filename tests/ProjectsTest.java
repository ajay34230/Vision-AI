package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** 09.02: multiple projects — legacy workspace kept in place, create/rename/duplicate/delete, isolation. */
public class ProjectsTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 interface IO{void run()throws IOException;}
 static void refuses(String why,IO r){try{r.run();ok(false,why);}catch(IOException expected){ok(true,why);}}
 public static void main(String[] a)throws Exception{
  File files=Files.createTempDirectory("proj").toFile();
  Workspace legacy=new Workspace(new File(files,"workspace"));legacy.write("index.html","<h1>hi</h1>");legacy.write("src/app.js","x=1");
  Projects p=new Projects(files);
  ok(p.count()==1&&p.current().equals(Projects.LEGACY)&&p.info(Projects.LEGACY).name.equals("My project"),"legacy project");
  ok(p.workspaceDir(Projects.LEGACY).equals(new File(files,"workspace"))&&p.historyDir(Projects.LEGACY).equals(new File(files,"history")),"legacy folders kept in place");
  ok(new Workspace(p.workspaceDir(p.current())).read("index.html").equals("<h1>hi</h1>"),"existing files visible");
  Thread.sleep(3);Projects.Info b=p.create("  Shop   app ");ok(b.name.equals("Shop app")&&p.current().equals(b.id),"create selects");
  ok(new Workspace(p.workspaceDir(b.id)).list().isEmpty(),"new project empty");
  refuses("duplicate name",()->p.create("shop APP"));refuses("blank name",()->p.create("  "));refuses("long name",()->p.create("x".repeat(61)));
  p.rename(b.id,"Shop");ok(p.info(b.id).name.equals("Shop"),"rename");refuses("rename clash",()->p.rename(b.id,"my project"));p.rename(b.id,"SHOP");ok(p.info(b.id).name.equals("SHOP"),"rename own case");
  // Duplicate copies files, not symlinks; isolated afterwards.
  Path outside=Files.createTempFile("secret",".txt");Files.write(outside,"secret".getBytes());
  boolean linked=false;try{Files.createSymbolicLink(new File(files,"workspace/link.txt").toPath(),outside);linked=true;}catch(UnsupportedOperationException|IOException ignored){}
  Projects.Info c=p.duplicate(Projects.LEGACY,"Copy");
  Workspace wc=new Workspace(p.workspaceDir(c.id));ok(wc.read("src/app.js").equals("x=1")&&wc.read("index.html").startsWith("<h1>"),"duplicated files");
  if(linked)ok(!new File(p.workspaceDir(c.id),"link.txt").exists(),"symlink not copied");
  wc.write("index.html","changed");ok(legacy.read("index.html").equals("<h1>hi</h1>"),"projects isolated");
  refuses("duplicate name clash",()->p.duplicate(Projects.LEGACY,"copy"));
  // List, search, persistence.
  p.select(Projects.LEGACY);ok(p.list("").get(0).id.equals(Projects.LEGACY),"recent first");ok(p.list("sho").size()==1,"search");
  Projects re=new Projects(files);ok(re.count()==3&&re.current().equals(Projects.LEGACY)&&re.info(c.id).name.equals("Copy"),"persisted");
  // Delete: removes files/history, current falls back, last one kept.
  new File(re.historyDir(c.id),"x").createNewFile();
  re.select(c.id);re.delete(c.id);ok(!re.workspaceDir(c.id).exists()&&!new File(files,"projects/"+c.id).exists()&&re.count()==2&&!re.current().equals(c.id),"delete");
  if(linked)ok(Files.exists(outside),"delete never follows links outside");
  re.delete(b.id);refuses("keep last",()->re.delete(Projects.LEGACY));
  ok(!Projects.validId("../x")&&Projects.validId(Projects.LEGACY),"ids validated");
  // UI wiring.
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),java.nio.charset.StandardCharsets.UTF_8);
  ok(ui.contains("projects=new Projects(getFilesDir())")&&ui.contains("new Workspace(projects.workspaceDir(")&&ui.contains("new ProjectHistory(workspace,projects.historyDir(projects.current()))")&&ui.contains("projects.duplicate(")&&ui.contains("projects.delete(")&&ui.contains("projects.rename(")&&ui.contains("projects.create("),"projects wired");
  System.out.println("ProjectsTest passed "+checks);
 }
}
