package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;
/**
 * Host evidence for the workspace agent with a real small model on a sample BusFleet project.
 * Usage: HostProjectAgentTest <models-dir> <threads> <id> [id...]
 */
public class HostProjectAgentTest {
 public static void main(String[] a)throws Exception{
  File models=new File(a[0]);int threads=Integer.parseInt(a[1]);EmbeddedEngine e=new EmbeddedEngine(new NativeLlama());e.configure(8192,700,threads);
  for(int k=2;k<a.length;k++){String id=a[k];ModelCatalog.Entry m=ModelCatalog.find(id);File f=new File(models,m.file);if(!f.isFile()){System.out.println("missing "+id);continue;}e.load(id,f);
   File root=Files.createTempDirectory("BusFleet").toFile();ProjectFiles.Local fs=new ProjectFiles.Local(root,"BusFleet");
   fs.write("README.md","# BusFleet\n\nTracks the buses of a small depot.\n");
   fs.write("app/src/main/java/com/busfleet/Bus.kt","package com.busfleet\n\ndata class Bus(val id: Int, val route: String, val seats: Int)\n");
   fs.write("app/src/main/java/com/busfleet/Fleet.kt","package com.busfleet\n\nclass Fleet(private val buses: List<Bus>) {\n    fun count(): Int = buses.size\n\n    fun onRoute(route: String): List<Bus> = buses.filter { it.route == route }\n}\n");
   fs.write("app/build.gradle","plugins { id 'org.jetbrains.kotlin.jvm' }\n");
   String task=System.getProperty("task","In Fleet.kt add a function totalSeats(): Int that returns the sum of the seats of all buses. Then finish.");
   ProjectAgent.Model model=(sys,prompt)->{long t0=System.currentTimeMillis();String r=EmbeddedEngine.forChat(e.chat(id,ChatPrompt.messages(sys,Collections.emptyList(),prompt),null));System.out.printf(Locale.ROOT,"    [model %.1f s, prompt %d chars]%n",(System.currentTimeMillis()-t0)/1000.0,prompt.length()+sys.length());if(Boolean.getBoolean("raw"))System.out.println("    RAW>> "+r.replace("\n","\n    RAW>> "));return r;};
   ProjectAgent ag=new ProjectAgent(fs,Files.createTempDirectory("agent").toFile(),model,q->{System.out.println("    approval asked: "+q.replace('\n',' ')+" -> no");return false;},s->System.out.println("  "+s),16,10,6);
   ag.callStyle(ProjectAgent.wantsCallStyle(id));
   ag.start(task);long t0=System.currentTimeMillis();ProjectAgent.Status st=ag.run(null);
   String fleet=fs.read("app/src/main/java/com/busfleet/Fleet.kt");boolean good=fleet.contains("totalSeats")&&fleet.contains("seats")&&fleet.contains("fun count()");
   System.out.printf(Locale.ROOT,"%s: %s after %d steps in %.0f s; Fleet.kt %s%n%s%n",id,st,ag.step,(System.currentTimeMillis()-t0)/1000.0,good?"has totalSeats":"unchanged/incorrect",fleet);}
 }
}
