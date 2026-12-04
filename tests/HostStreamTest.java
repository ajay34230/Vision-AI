package dev.vision.mobile;

import java.io.*;

/**
 * Host evidence for "streamed from storage" models: loads a GGUF through the app's NativeLlama in streamed mode
 * (mmap, no repacked weight copies) and generates, meant to run inside a memory cgroup smaller than the model so the
 * kernel must page weights in from storage. Prints the cgroup limit, peak usage and speed.
 * Usage: HostStreamTest <model.gguf> <threads> [streamed=true|false] [output-tokens]
 */
public class HostStreamTest {
 public static void main(String[] a)throws Exception{
  File f=new File(a[0]);int threads=Integer.parseInt(a[1]);boolean streamed=a.length<3||Boolean.parseBoolean(a[2]);int out=a.length>3?Integer.parseInt(a[3]):48;
  NativeLlama n=new NativeLlama();
  EmbeddedEngine engine=new EmbeddedEngine(new EmbeddedEngine.Backend(){
   public void load(String p)throws IOException{n.load(p,streamed);}
   public void unload(){n.unload();}public void prepare(){n.prepare();}
   public EmbeddedEngine.Result generate(String p,int c,int o,int t)throws IOException{return n.generate(p,c,o,t);}
   public void cancel(){n.cancel();}public String partial(){return n.partial();}});
  engine.configure(1024,out,threads);
  System.out.printf("model %s: %.2f GiB on disk, streamed=%s, cgroup limit %s%n",f.getName(),f.length()/1073741824.0,streamed,cg("memory.limit_in_bytes"));
  long t0=System.nanoTime();engine.load("stream-test",f);System.out.printf("load %d ms, RSS %s%n",(System.nanoTime()-t0)/1_000_000,rss());
  EmbeddedEngine.Result r=engine.complete("stream-test","Write a Python function that returns the sum of a list of integers. Reply with code only.");
  System.out.printf("generated %d tokens in %d ms (%.2f tok/s)%nRSS %s, cgroup peak %s%n---%n%s%n---%n",r.tokens,r.millis,r.tokens*1000.0/Math.max(1,r.millis),rss(),cg("memory.max_usage_in_bytes"),r.text.trim());
  if(r.text.trim().isEmpty()||r.tokens<=0)throw new AssertionError("empty generation");
  engine.unload();System.out.println("PASS");
 }
 static String cg(String k){try{String v=new String(java.nio.file.Files.readAllBytes(new File("/sys/fs/cgroup/memory/vstream/"+k).toPath())).trim();long b=Long.parseLong(v);return String.format("%.2f GiB",b/1073741824.0);}catch(Exception e){return "n/a";}}
 static String rss(){try{StringBuilder b=new StringBuilder();for(String l:java.nio.file.Files.readAllLines(new File("/proc/self/status").toPath()))if(l.startsWith("RssAnon")||l.startsWith("RssFile")||l.startsWith("VmHWM"))b.append(l.replaceAll("\\s+"," ")).append("; ");return b.toString();}catch(IOException e){return "?";}}
}
