package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;
/**
 * Real distributed inference on one host, two processes: a worker process (Vision's engine + gate) and this master
 * process splitting a model over it with ggml-rpc protocol 7; the answers must equal the single-process answers.
 * Usage: HostClusterTest <models-dir> <gguf> <threads> <gatePort> <enginePort> <hostLibDir> <classpath>
 */
public class HostClusterTest {
 static final String[] PROMPTS={"What is the capital of France? Answer in one word.","Write a Python function add(a, b) that returns the sum. Only the code.","Count from 1 to 10 separated by commas."};
 public static void main(String[] a)throws Exception{
  File model=new File(a[0],a[1]);int threads=Integer.parseInt(a[2]);boolean external=a[3].startsWith("ext:");String endpoint=external?a[3].substring(4):"127.0.0.1:"+a[3];int gate=external?0:Integer.parseInt(a[3]),eng=Integer.parseInt(a[4]);
  NativeLlama n=new NativeLlama();List<String> local=new ArrayList<>();
  n.load(model.getAbsolutePath());for(String p:PROMPTS){n.prepare();local.add(n.generate(p,2048,64,threads).text.trim());}n.unload();
  Process worker=external?null:new ProcessBuilder("java","-Djava.library.path="+a[5],"-cp",a[6],"dev.vision.mobile.HostWorkerMain",""+gate,""+eng,""+threads,"127.0.0.1").redirectErrorStream(true).start();
  if(!external){BufferedReader r=new BufferedReader(new InputStreamReader(worker.getInputStream()));String line;boolean ready=false;long end=System.currentTimeMillis()+60000;
  while(System.currentTimeMillis()<end&&(line=r.readLine())!=null){System.out.println(line);if(line.startsWith("WORKER_READY")){ready=line.contains("protocol=70000");break;}}
  if(!ready)throw new AssertionError("worker did not start (or is not protocol 7)");
  Thread drain=new Thread(()->{try{String l;while((l=r.readLine())!=null)if(l.startsWith("[worker]"))System.out.println(l);}catch(IOException ignored){}});drain.setDaemon(true);drain.start();}
  int bad=0;
  try{long t0=System.currentTimeMillis();n.loadCluster(model.getAbsolutePath(),Arrays.asList(endpoint),new float[]{1f},999,true);System.out.println("cluster load "+(System.currentTimeMillis()-t0)+" ms");
   for(int i=0;i<PROMPTS.length;i++){n.prepare();long t1=System.currentTimeMillis();String got=n.generate(PROMPTS[i],2048,64,threads).text.trim();boolean same=got.equals(local.get(i));if(!same)bad++;
    System.out.println((same?"SAME ":"DIFF ")+"["+(System.currentTimeMillis()-t1)+" ms] "+PROMPTS[i]+" -> "+got.replace('\n',' ')+(same?"":"   (local: "+local.get(i).replace('\n',' ')+")"));}
   n.unload();}
  finally{if(worker!=null){worker.destroy();worker.waitFor();}}
  if(bad>0){System.out.println(bad+" answers differ");System.exit(1);}System.out.println("HostClusterTest passed: distributed answers equal local answers");}
}
