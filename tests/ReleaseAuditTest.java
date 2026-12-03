package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;import java.util.zip.*;
public class ReleaseAuditTest {
 static int checks;static void check(boolean v){if(!v)throw new AssertionError("check "+(checks+1));checks++;}
 interface Action{void run()throws Exception;}static void reject(Action a)throws Exception{try{a.run();throw new AssertionError("Unexpected acceptance");}catch(IOException ex){checks++;}}
 static byte[] zip(String... paths)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(b)){for(String p:paths){z.putNextEntry(new ZipEntry(p));z.write(new byte[100]);z.closeEntry();}}return b.toByteArray();}
 public static void main(String[] args)throws Exception{
  Workspace w=new Workspace(Files.createTempDirectory("audit").toFile());
  w.write("a.txt","old");AgentEngine.Edit e=AgentEngine.propose(p->"<vision-file>new</vision-file>",w,"task","plan","a.txt","");w.write("a.txt","manual");reject(()->AgentEngine.apply(w,e));check(w.read("a.txt").equals("manual"));
  AgentEngine.Edit fresh=AgentEngine.propose(p->"<vision-file>new</vision-file>",w,"task","plan","a.txt","");AgentEngine.apply(w,fresh);check(w.read("a.txt").equals("new"));check(w.list().stream().anyMatch(p->p.startsWith(".vision/backups/")));
  AgentEngine.Edit missing=AgentEngine.propose(p->"<vision-file>new</vision-file>",w,"task","plan","b.txt","");w.write("b.txt","");reject(()->AgentEngine.apply(w,missing));check(w.read("b.txt").isEmpty());
  AgentEngine.Edit removed=AgentEngine.propose(p->"<vision-file>new</vision-file>",w,"task","plan","a.txt","");Files.delete(w.resolve("a.txt"));reject(()->AgentEngine.apply(w,removed));check(!w.exists("a.txt"));
  reject(()->AgentEngine.validate(w,"a\nb.txt"));
  var m=SkillStore.read(new ByteArrayInputStream(zip("skills/one.md","ECC/agents/two.md","/skills/abs.md","../skills/traversal.md","ECC/skills/../bad.md","ECC/skills//bad.md","ECC/hooks/ignored.js")));check(m.size()==2);check(m.containsKey("skills/one.md"));check(m.containsKey("agents/two.md"));
  reject(()->SkillStore.read(new ByteArrayInputStream(zip("ECC/skills/one.md","skills/one.md"))));
  reject(()->SkillStore.read(new ByteArrayInputStream(zip("ECC/ignored.bin","ECC/skills/one.md")),150));
  reject(()->SkillStore.read(new ByteArrayInputStream(zip("ECC/ignored.bin")),99));
  check(SkillStore.read(new ByteArrayInputStream(zip("ECC/ignored.bin")),100).isEmpty());
  CompletionGuard.requireComplete("stop");check(true);for(String reason:new String[]{"length","content_filter","tool_calls","",null,"error"})reject(()->CompletionGuard.requireComplete(reason));
  System.out.println("ReleaseAuditTest: "+checks+" checks passed");
 }
}
