package dev.vision.mobile;

import java.io.*;
import java.util.*;

/**
 * Turns a GGUF file, this phone's free RAM and the chosen workers into the arguments of a cluster load: the endpoints that
 * get layers, one tensor-split weight per endpoint (its layer count), the number of layers offloaded to them, and the plan
 * the person sees before loading. Output and token embedding stay on this phone (keepIoLocal).
 *
 * Estimates (stated in the preview): output + embedding bytes are taken as 2/(layers+2) of the file, the per-phone overhead
 * as 256 MiB, context as {@link EmbeddedEngine#DEFAULT_CONTEXT}. Worker free RAM is not known to the master; the RAM a worker
 * reported when paired is used as its free RAM (conservative only if the phone is otherwise idle). Android-free.
 */
final class ClusterLoad {
 private ClusterLoad(){}
 static final long OVERHEAD=256L*1024*1024;
 static final double LATENCY_MS=2.0;

 static final class Request{
  final List<String> endpoints;final float[] split;final int layers;final boolean keepIoLocal;final ClusterPlanner.Plan plan;final String summary;
  Request(List<String> endpoints,float[] split,int layers,boolean keepIoLocal,ClusterPlanner.Plan plan,String summary){this.endpoints=endpoints;this.split=split;this.layers=layers;this.keepIoLocal=keepIoLocal;this.plan=plan;this.summary=summary;}}

 /** Plans the load. Throws IOException with the reason when the model cannot be split across this phone and the workers. */
 static Request prepare(File gguf,long masterFreeBytes,double masterBwGbps,List<ClusterWorkers.Worker> workers)throws IOException{
  return prepare(ModelCompat.shape(gguf),gguf.length(),masterFreeBytes,masterBwGbps,workers);}

 /** Same plan from a known model shape and file size (no file read). */
 static Request prepare(ModelCompat.Shape s,long bytes,long masterFreeBytes,double masterBwGbps,List<ClusterWorkers.Worker> workers)throws IOException{
  if(workers.isEmpty())throw new IOException("Add at least one worker phone first.");
  int layers=s.layers;
  if(layers<1)throw new IOException("The model reports no layers.");
  long io=2L*bytes/(layers+2);long layerBytes=bytes-io;
  long kv=(long)s.kvBytesPerToken*EmbeddedEngine.DEFAULT_CONTEXT;
  List<ClusterPlanner.Node> nodes=new ArrayList<>();
  for(ClusterWorkers.Worker w:workers)nodes.add(new ClusterPlanner.Node(w.name.isEmpty()?w.hostPort:w.name,(long)(w.ramGb*1024L*1024*1024),w.bwGbps>0?w.bwGbps:ClusterPlanner.MIN_BW));
  ClusterPlanner.Node master=new ClusterPlanner.Node("this phone",masterFreeBytes,masterBwGbps);
  ClusterPlanner.Plan p=ClusterPlanner.plan(layers,layerBytes,io,kv,OVERHEAD,master,nodes,LATENCY_MS);
  if(!p.ok)throw new IOException(p.reason);
  List<String> eps=new ArrayList<>();List<Float> sp=new ArrayList<>();
  for(int i=0;i<workers.size();i++)if(p.workerLayers[i]>0){eps.add(workers.get(i).hostPort);sp.add((float)p.workerLayers[i]);}
  if(eps.isEmpty())throw new IOException("No worker can take a layer with its free RAM; the model would load only on this phone. Use a smaller model or add a worker with more RAM.");
  float[] split=new float[sp.size()];for(int i=0;i<split.length;i++)split[i]=sp.get(i);
  String summary=p.reason+"\n"+"Layers: "+p.offloaded()+" on workers, "+p.masterLayers+" on this phone. Output and embedding on this phone."
   +"\nEstimates (not measured): output+embedding "+ClusterPlanner.mb(io)+", cache for "+EmbeddedEngine.DEFAULT_CONTEXT+" tokens "+ClusterPlanner.mb(kv)+", overhead "+ClusterPlanner.mb(OVERHEAD)+" per phone.";
  return new Request(eps,split,p.offloaded(),true,p,summary);}
}
