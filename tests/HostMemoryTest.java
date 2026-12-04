package dev.vision.mobile;

import java.io.File;
import java.nio.file.*;

/**
 * Host evidence for memory use: loads a real model through EmbeddedEngine/NativeLlama, runs one reply with the given
 * context setting and prompt size, and prints the process's peak resident memory (VmHWM). Run each case in a fresh JVM.
 * Usage: HostMemoryTest <model.gguf> <context> <promptChars>
 */
public class HostMemoryTest {
 static long kb(String field)throws Exception{for(String l:Files.readAllLines(Paths.get("/proc/self/status")))if(l.startsWith(field))return Long.parseLong(l.replaceAll("[^0-9]",""));return -1;}
 public static void main(String[] a)throws Exception{
  File f=new File(a[0]);int ctx=Integer.parseInt(a[1]),chars=Integer.parseInt(a[2]);
  EmbeddedEngine e=new EmbeddedEngine(new NativeLlama());e.configure(ctx,128,4);e.load("m",f);long afterLoad=kb("VmHWM");
  StringBuilder p=new StringBuilder("Summarise these notes in one sentence.\n");while(p.length()<chars)p.append("Phase notes: the settings screen has a dark mode toggle saved in preferences. ");
  long t0=System.currentTimeMillis();EmbeddedEngine.Result r=e.complete("m",p.toString());long ms=System.currentTimeMillis()-t0;
  System.out.printf("context=%d promptChars=%d tokensOut=%d time=%dms peakAfterLoad=%dMB peakTotal=%dMB%n",ctx,p.length(),r.tokens,ms,afterLoad/1024,kb("VmHWM")/1024);
 }
}
