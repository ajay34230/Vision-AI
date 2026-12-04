package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;import java.util.concurrent.atomic.*;
public class BatchAgentTest {
 static int checks;static void check(boolean b){if(!b)throw new AssertionError("check "+(checks+1));checks++;}
 interface Test {void run()throws Exception;}
 static void reject(Test t)throws Exception{try{t.run();throw new AssertionError("Unexpected acceptance");}catch(IOException e){checks++;}}
 public static void main(String[] args)throws Exception{
 Workspace w=new Workspace(Files.createTempDirectory("batch-test").toFile());BatchAgent b=new BatchAgent(w);String ep="https://example.invalid/v1/chat/completions",m="test";
 reject(()->BatchAgent.paths(w,"../escape"));reject(()->BatchAgent.paths(w,".vision/batch.properties"));reject(()->BatchAgent.paths(w,"a\na"));reject(()->BatchAgent.paths(w,"a\na/b"));reject(()->BatchAgent.paths(w,".git/config"));reject(()->BatchAgent.paths(w,""));reject(()->BatchAgent.paths(w,String.join("\n",java.util.stream.IntStream.range(0,13).mapToObj(i->"f"+i).toArray(String[]::new))));
 w.write("index.html","old");b.start("build website","index.html\nstyle.css\nscript.js",ep,m,"guide");check(b.describe().contains("0 / 3"));reject(()->b.start("overwrite","file",ep,m,""));reject(()->b.run(p->"bad",ep,"different",()->false,x->{}));
 AtomicInteger calls=new AtomicInteger();AtomicBoolean stop=new AtomicBoolean();
 b.run(p->{int i=calls.incrementAndGet();if(i==1)return "1. HTML 2. CSS 3. JS";if(i==2)return "invalid format";return "<vision-file>new html</vision-file>";},ep,m,stop::get,s->{if(s.startsWith("File 2"))stop.set(true);});
 check(calls.get()==3);check(w.read("index.html").equals("new html"));check(!w.exists("style.css"));check(b.describe().contains("1 / 3"));check(w.list().stream().anyMatch(x->x.endsWith("/original")));check(w.read(BatchAgent.REPORT).contains("[x] index.html"));
 reject(()->b.run(p->{throw new IOException("network unavailable");},ep,m,()->false,x->{}));check(b.describe().contains("1 / 3"));check(!BatchAgent.running());
 AtomicInteger remaining=new AtomicInteger();b.run(p->{check(p.contains("new html"));return "<vision-file>file "+remaining.incrementAndGet()+"</vision-file>";},ep,m,()->false,x->{});check(remaining.get()==2);check(w.read("style.css").equals("file 1"));check(w.read("script.js").equals("file 2"));check(b.describe().contains("3 / 3"));check(w.read(BatchAgent.REPORT).contains("[x] script.js"));
 b.run(p->{throw new AssertionError("Already complete");},ep,m,()->false,x->{});check(!BatchAgent.running());
 b.start("second task","index.html",ep,m,"");reject(()->b.run(p->{if(p.contains("Write a short numbered implementation plan"))return "plan";w.write("index.html","external change");return "<vision-file>generated</vision-file>";},ep,m,()->false,x->{}));check(w.read("index.html").equals("external change"));check(b.describe().contains("0 / 1"));
 b.discard();reject(b::describe);check(w.read("index.html").equals("external change"));
 // Simulate interruption after the proposal is durably staged, before file write.
 b.start("recovery","index.html",ep,m,"");AtomicBoolean generated=new AtomicBoolean();AtomicInteger afterGen=new AtomicInteger();
 b.run(p->{if(p.contains("Write a short numbered implementation plan"))return "plan";generated.set(true);return "<vision-file>recovered</vision-file>";},ep,m,()->generated.get()&&afterGen.incrementAndGet()>=2,x->{});
 check(b.describe().contains("0 / 1"));check(w.read("index.html").equals("external change"));check(w.read(BatchAgent.STATE).contains("before="));
 // A user change must not be overwritten by a staged proposal.
 w.write("index.html","changed after staging");reject(()->b.run(p->{throw new AssertionError("No new request expected");},ep,m,()->false,x->{}));check(w.read("index.html").equals("changed after staging"));
 // Simulate the crash window after file write but before next-index checkpoint.
 w.write("index.html","recovered");b.run(p->{throw new AssertionError("No new request expected");},ep,m,()->false,x->{});check(b.describe().contains("1 / 1"));check(w.read("index.html").equals("recovered"));
 System.out.println("PASS: "+checks+" batch checks");
 }
}
