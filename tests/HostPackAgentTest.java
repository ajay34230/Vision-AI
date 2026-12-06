package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;
/**
 * Host evidence for chat-attached folders with a long development pack (owner example prompt): a small model must read
 * START_HERE/QUICK_RULES, work through micro-tasks one at a time, keep progress files and checkpoint.
 * Usage: HostPackAgentTest <models-dir> <threads> <id> [rounds]
 */
public class HostPackAgentTest {
 public static void main(String[] a)throws Exception{
  File models=new File(a[0]);int threads=Integer.parseInt(a[1]);String id=a[2];int rounds=a.length>3?Integer.parseInt(a[3]):3;EmbeddedEngine e=new EmbeddedEngine(new NativeLlama());e.configure(8192,900,threads);e.load(id,new File(models,ModelCatalog.find(id).file));
  File root=Files.createTempDirectory("BusFleetPro").toFile();ProjectFiles.Local fs=new ProjectFiles.Local(root,"BusFleet Pro");
  fs.write("START_HERE.txt","BusFleet Pro development pack\n\n1. Read QUICK_RULES.txt.\n2. Open blueprint/B00.md and do its micro-tasks in order (B00-01, B00-02, B00-03).\n3. After each micro-task update progress/PROGRESS.md (one line: id + what was done) and progress/TASK.md (the next micro-task id).\n4. Record problems in progress/ERRORS.md and what must be tested in progress/TESTING.md.\n");
  fs.write("QUICK_RULES.txt","- One micro-task at a time.\n- Never fabricate test results.\n- Keep progress files up to date.\n- Kotlin, package com.busfleet.\n");
  fs.write("blueprint/B00.md","# B00 Project foundation\n\nB00-01: List the development tools available here and write them to docs/TOOLS.md (what you can and cannot do: read, write, edit files; no compiler, no tests).\nB00-02: Create app/src/main/java/com/busfleet/model/Bus.kt with: data class Bus(val id: String, val plate: String, val seats: Int)\nB00-03: Create app/src/main/java/com/busfleet/model/Route.kt with: data class Route(val id: String, val name: String, val stops: List<String>)\n");
  fs.write("progress/PROGRESS.md","# Progress\n");fs.write("progress/TASK.md","Next: B00-01\n");fs.write("progress/ERRORS.md","# Errors\n");fs.write("progress/TESTING.md","# Testing\n");
  String task="Read START_HERE.txt and QUICK_RULES.txt from the BusFleet Pro development pack.\n\nYou are running in Qwen 3.5 2B low-memory mode. Never load the complete master prompt into context. Read only the current microtask, relevant requirements, necessary code and saved progress.\n\nComplete blueprint phases B00–B44 first, followed by development phases D00–D48.\n\nWork on one small task at a time. Inspect, implement, test, fix and save progress before resetting context. Never skip requirements, leave broken functions or fabricate test results.\n\nMaintain persistent task, progress, error and testing files. Automatically continue through the agent controller if supported; otherwise wait for CONTINUE after each checkpoint.\n\nPreserve all application features, premium UI, animations, offline functionality, security and future cloud compatibility.\n\nCheck the available development tools and start B00-01 now.";
  ProjectAgent.Model model=(sys,prompt)->{long t0=System.currentTimeMillis();String r=EmbeddedEngine.forChat(e.chat(id,ChatPrompt.messages(sys,Collections.emptyList(),prompt),null));System.out.printf(Locale.ROOT,"    [model %.1f s, prompt %d chars]%n",(System.currentTimeMillis()-t0)/1000.0,prompt.length()+sys.length());if(Boolean.getBoolean("raw"))System.out.println("    RAW>> "+r.replace("\n","\n    RAW>> "));return r;};
  ProjectAgent ag=new ProjectAgent(fs,Files.createTempDirectory("agent").toFile(),model,q->false,s->System.out.println("  "+s),20,12,6);ag.continuous=true;ag.maxRounds=rounds;
  ag.start(task);long t0=System.currentTimeMillis();ProjectAgent.Status st=ag.run(null);
  System.out.printf(Locale.ROOT,"%s: %s after %d steps in %.0f s; checkpoints %s%n",id,st,ag.step,(System.currentTimeMillis()-t0)/1000.0,ag.completed);
  for(ProjectFiles.Entry f:fs.walk("",100)){System.out.println("=== "+f.path);System.out.print(fs.read(f.path));}
 }
}
