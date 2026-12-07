package dev.vision.mobile;
import java.io.*;import java.nio.charset.StandardCharsets;import java.nio.file.*;import java.util.*;
/**
 * Engine regression evidence: the same greedy prompts on each model, written to a file, so outputs of two llama.cpp
 * revisions can be compared. Usage: HostEngineCompare <models-dir> <threads> <out-file> <gguf>...
 */
public class HostEngineCompare {
 static final String[] PROMPTS={"What is the capital of France? Answer in one word.","Write a Python function add(a, b) that returns the sum. Only the code.","Count from 1 to 10 separated by commas."};
 public static void main(String[] a)throws Exception{
  NativeLlama n=new NativeLlama();int threads=Integer.parseInt(a[1]);StringBuilder out=new StringBuilder();
  for(int k=3;k<a.length;k++){File f=new File(a[0],a[k]);long t0=System.nanoTime();n.load(f.getAbsolutePath());long load=(System.nanoTime()-t0)/1_000_000;out.append("## ").append(a[k]).append(" (load ").append(load).append(" ms)\n");
   for(String p:PROMPTS){n.prepare();long t1=System.nanoTime();EmbeddedEngine.Result r=n.generate(p,2048,64,threads);long ms=(System.nanoTime()-t1)/1_000_000;
    out.append("> ").append(p).append("\n").append(r.text.trim()).append("\n[").append(ms).append(" ms]\n\n");System.out.println(a[k]+" | "+p+" -> "+r.text.trim().replace('\n',' ')+" ["+ms+" ms]");}
   n.unload();}
  Files.write(Paths.get(a[2]),out.toString().getBytes(StandardCharsets.UTF_8));}
}
