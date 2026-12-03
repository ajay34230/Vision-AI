package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Speed: picks the inference thread count from the device's fast cores. Phones mix fast ("big"/"prime") and slow
 * ("little") cores; llama.cpp runs best on the fast ones only, because slow threads hold back each step. Reads
 * cpuinfo_max_freq for every core and counts cores within 80% of the fastest. Android-free (path is injectable).
 */
final class CpuInfo {
 private CpuInfo(){}
 /** Fast-core count clamped to [MIN_THREADS, MAX_THREADS]; {@code fallback} when frequencies are unreadable. */
 static int recommendedThreads(File cpuDir,int available,int fallback){
  List<Long> freqs=new ArrayList<>();File[] cores=cpuDir==null?null:cpuDir.listFiles((d,n)->n.matches("cpu[0-9]+"));
  if(cores!=null)for(File c:cores){try{String v=new String(Files.readAllBytes(new File(c,"cpufreq/cpuinfo_max_freq").toPath())).trim();long f=Long.parseLong(v);if(f>0)freqs.add(f);}catch(IOException|NumberFormatException|SecurityException ignored){}}
  int n;
  if(freqs.isEmpty())n=available>=6?available/2:fallback; // unknown layout: half the cores avoids the slow cluster on typical 8-core phones
  else{long max=Collections.max(freqs);n=0;for(long f:freqs)if(f>=max*8/10)n++;if(n<2&&freqs.size()>=4)n=Math.min(4,freqs.size()/2);}
  return Math.max(EmbeddedEngine.MIN_THREADS,Math.min(EmbeddedEngine.MAX_THREADS,Math.min(Math.max(1,available),n)));
 }
}
