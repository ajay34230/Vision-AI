package dev.vision.mobile;

import java.io.File;
import java.nio.file.*;

/** Speed: fast-core thread selection on typical phone layouts. */
public class CpuInfoTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static File cpus(long... freqs)throws Exception{Path d=Files.createTempDirectory("cpu");for(int i=0;i<freqs.length;i++){Path f=d.resolve("cpu"+i+"/cpufreq");Files.createDirectories(f);Files.write(f.resolve("cpuinfo_max_freq"),(freqs[i]+"\n").getBytes());}Files.createDirectories(d.resolve("cpufreq"));Files.createDirectories(d.resolve("cpuidle"));return d.toFile();}
 public static void main(String[] a)throws Exception{
  // 1 prime + 3 big + 4 little (e.g. 3.2/2.8/2.0 GHz): prime+big within 80%? 2.8/3.2=0.875 yes → 4.
  ok(CpuInfo.recommendedThreads(cpus(2000000,2000000,2000000,2000000,2800000,2800000,2800000,3200000),8,2)==4,"1+3+4 → 4");
  // 2 big + 6 little.
  ok(CpuInfo.recommendedThreads(cpus(1800000,1800000,1800000,1800000,1800000,1800000,2600000,2600000),8,2)==2,"2+6 → 2");
  // Uniform 4 cores (host/emulator).
  ok(CpuInfo.recommendedThreads(cpus(2400000,2400000,2400000,2400000),4,2)==4,"uniform 4");
  // Lone prime core among 7 slower: avoid running on one thread.
  ok(CpuInfo.recommendedThreads(cpus(1800000,1800000,1800000,1800000,2200000,2200000,2200000,3300000),8,2)==4,"lone prime → 4");
  // Unreadable: half of 8 cores; small devices use the fallback; clamps.
  ok(CpuInfo.recommendedThreads(Files.createTempDirectory("none").toFile(),8,2)==4&&CpuInfo.recommendedThreads(null,4,2)==2,"unknown layout");
  long[] many=new long[16];java.util.Arrays.fill(many,3000000);ok(CpuInfo.recommendedThreads(cpus(many),16,2)==EmbeddedEngine.MAX_THREADS,"clamped to max");
  ok(CpuInfo.recommendedThreads(cpus(2000000,2000000),1,2)==1,"never more than available");
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")));
  ok(ui.contains("CpuInfo.recommendedThreads(new File(\"/sys/devices/system/cpu\"),Runtime.getRuntime().availableProcessors(),EmbeddedEngine.DEFAULT_THREADS)"),"used as default");
  System.out.println("CpuInfoTest passed "+checks);
 }
}
