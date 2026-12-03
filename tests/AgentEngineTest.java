package dev.vision.mobile;
import java.nio.file.*;import java.util.*;import java.io.*;
public class AgentEngineTest {
 static int count=0;static void check(boolean ok){if(!ok)throw new AssertionError();count++;}
 interface Throwing{void run()throws Exception;}
 static void reject(Throwing r)throws Exception{try{r.run();throw new AssertionError("Accepted invalid action");}catch(IOException e){count++;}}
 public static void main(String[] args)throws Exception{
 Workspace w=new Workspace(Files.createTempDirectory("agent-test").toFile());Map<String,String> refs=Map.of("skills/android.md","Android guide","skills/python.md","Python guide");
 check(AgentEngine.skills(refs,List.of(),"Android app",1000).contains("Android guide"));check(!AgentEngine.skills(refs,List.of(),"Android app",1000).contains("Python guide"));
 check(AgentEngine.plan(p->"1. Build", "Build app","",List.of()).equals("1. Build"));reject(()->AgentEngine.plan(p->"x"," ","",List.of()));
 AgentEngine.Edit e=AgentEngine.propose(p->"<vision-file>hello</vision-file>",w,"task","plan","index.html","");check(!w.exists("index.html"));AgentEngine.apply(w,e);check(w.read("index.html").equals("hello"));check(w.read(AgentEngine.JOURNAL).contains("index.html"));
 AgentEngine.apply(w,new AgentEngine.Edit("index.html","updated","hello"));check(w.list().stream().anyMatch(p->p.startsWith(".vision/backups/")));check(w.read("index.html").equals("updated"));
 reject(()->AgentEngine.propose(p->"bad",w,"t","p","index.html",""));reject(()->AgentEngine.propose(p->"<vision-file>x</vision-file>",w,"t","p","../bad",""));reject(()->AgentEngine.apply(w,new AgentEngine.Edit(AgentEngine.JOURNAL,"bad",null)));reject(()->AgentEngine.apply(w,new AgentEngine.Edit(".git/config","bad",null)));System.out.println("PASS: "+count+" agent checks");
 }
}
