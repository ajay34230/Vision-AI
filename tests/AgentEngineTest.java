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
 // small-model replies (host run 2026-12-04): fences, prose, reasoning, unclosed tags, snippet-only answers
 check(AgentEngine.extractFile("<think>hmm</think>\nHere you go:\n<vision-file>\na = 1\n</vision-file>\nDone.").equals("a = 1\n"));
 check(AgentEngine.extractFile("```python\ndef f():\n    return 1\n```").equals("def f():\n    return 1\n"));
 check(AgentEngine.extractFile("Here is the updated file:\ndef f():\n    return 1").equals("def f():\n    return 1\n"));
 check(AgentEngine.extractFile("<vision-file>\nx = 1\ny = 2\n").equals("x = 1\ny = 2\n"));
 check(AgentEngine.extractFile("<vision-file>\n```js\nlet a=1;\n```").equals("let a=1;\n"));
 reject(()->AgentEngine.extractFile("```a\nx\n```\n```b\ny\n```"));reject(()->AgentEngine.extractFile("<vision-file>a</vision-file><vision-file>b</vision-file>"));reject(()->AgentEngine.extractFile("ok"));reject(()->AgentEngine.extractFile("<think>only thinking"));
 String py="def add(a, b):\n    return a + b\n";
 check(AgentEngine.reconcile("m.py",py,"def is_even(n):\n    return n % 2 == 0\n").equals("def add(a, b):\n    return a + b\n\n\ndef is_even(n):\n    return n % 2 == 0\n"));
 check(AgentEngine.reconcile("m.py",py,py+"\ndef sub(a, b):\n    return a - b\n").contains("def sub"));
 String two=py+"\ndef mul(a, b):\n    return a * b\n";reject(()->AgentEngine.reconcile("m.py",two,"def add(a, b):\n    return a + b\n\ndef is_even(n):\n    return True\n"));
 String jsrc="public class M {\n    public int add(int a, int b) { return a + b; }\n}\n";String merged=AgentEngine.reconcile("M.java",jsrc,"public boolean isEven(int n) { return n % 2 == 0; }");
 check(merged.contains("public int add")&&merged.contains("    public boolean isEven")&&merged.trim().endsWith("}")&&merged.indexOf("isEven")<merged.lastIndexOf("}"));
 check(AgentEngine.reconcile("index.html","<p>a</p>\n","<p>b</p>\n").equals("<p>b</p>\n"));check(AgentEngine.reconcile("new.py","","x = 1\n").equals("x = 1\n"));
 check(AgentEngine.definitions("export default function App() {}\nclass A:\n  def b(self): pass\n  private suspend fun c() {}\n").containsAll(List.of("App","A","b","c")));
 // retry once on an unusable reply; snippet replies keep the existing code
 Workspace w2=new Workspace(java.nio.file.Files.createTempDirectory("agent2").toFile());w2.write("m.py",py);int[] calls={0};
 AgentEngine.Edit snip=AgentEngine.propose(q->++calls[0]==1?"Sure!":"```python\ndef is_even(n):\n    return n % 2 == 0\n```",w2,"add is_even","1. edit m.py","m.py","");
 check(calls[0]==2&&snip.content.contains("def add(")&&snip.content.contains("def is_even("));
 check(AgentEngine.plan(q->"<think>x</think>\n1. Edit m.py","t","",List.of()).equals("1. Edit m.py"));
 // output budget: raised for agent steps only while the prompt still fits
 check(EmbeddedEngine.budget(4096,1024,2048,1000)==2048&&EmbeddedEngine.budget(4096,1024,2048,6000)==1064&&EmbeddedEngine.budget(4096,1024,2048,7000)==1024&&EmbeddedEngine.budget(2048,512,2048,100)==1024&&EmbeddedEngine.budget(4096,1024,0,10)==1024&&EmbeddedEngine.budget(8192,2048,2048,10)==2048);
 check(EmbeddedEngine.agentPrefill("Qwen3.5-2B-Instruct-GGUF").startsWith("<think>")&&EmbeddedEngine.agentPrefill("Qwen3-Coder-30B-A3B-Streamed-GGUF")!=null&&EmbeddedEngine.agentPrefill("LFM2.5-1.2B-Instruct-GGUF")==null&&EmbeddedEngine.agentPrefill("Qwen2.5-Coder-1.5B-Instruct-GGUF")==null&&EmbeddedEngine.agentPrefill("unknown")==null);
 reject(()->AgentEngine.propose(p->"bad",w,"t","p","index.html",""));reject(()->AgentEngine.propose(p->"<vision-file>x</vision-file>",w,"t","p","../bad",""));reject(()->AgentEngine.apply(w,new AgentEngine.Edit(AgentEngine.JOURNAL,"bad",null)));reject(()->AgentEngine.apply(w,new AgentEngine.Edit(".git/config","bad",null)));System.out.println("PASS: "+count+" agent checks");
 }
}
