package dev.vision.mobile;

import java.util.*;

/**
 * Mode 3 (master) allocator: decides how many transformer layers each worker phone holds, the rest stay on this phone,
 * and what speed to expect. Rules from the cluster plan: this phone may use 70 % of its free RAM, each worker 75 % of its
 * free RAM. Output and token embedding stay on this phone. The KV cache and a fixed overhead are reserved first.
 *
 * Layers go to workers first, weighted by memory bandwidth (water-filling: each worker takes up to its room). The master
 * keeps the remainder and must fit it. Throughput is an estimate: a decoded token reads every layer once, so time per
 * token = sum(bytes on device / bandwidth) + one network hop per worker. Real numbers come from a measured run, not from
 * this estimate. Android-free.
 */
final class ClusterPlanner {
 private ClusterPlanner(){}
 static final double MASTER_SHARE=0.70,WORKER_SHARE=0.75;
 static final double MIN_BW=0.01;

 /** One phone. {@code freeBytes} is the RAM it may be asked to use right now; {@code bwGbps} is measured memory bandwidth. */
 static final class Node{final String name;final long freeBytes;final double bwGbps;
  Node(String name,long freeBytes,double bwGbps){this.name=name;this.freeBytes=Math.max(0,freeBytes);this.bwGbps=Math.max(MIN_BW,bwGbps);}}

 static final class Plan{
  final boolean ok;final String reason;final int[] workerLayers;final int masterLayers;final long[] workerBytes;final long masterBytes;final double tokensPerSecond;
  Plan(boolean ok,String reason,int[] workerLayers,int masterLayers,long[] workerBytes,long masterBytes,double tokensPerSecond){this.ok=ok;this.reason=reason;this.workerLayers=workerLayers;this.masterLayers=masterLayers;this.workerBytes=workerBytes;this.masterBytes=masterBytes;this.tokensPerSecond=tokensPerSecond;}
  /** Native tensor_split weights: one per worker, proportional to its layers (the master takes the rest). */
  float[] split(){float[] s=new float[workerLayers.length];for(int i=0;i<s.length;i++)s[i]=workerLayers[i];return s;}
  /** Layers offloaded to the workers (n_gpu_layers). */
  int offloaded(){int n=0;for(int l:workerLayers)n+=l;return n;}
 }

 /**
  * @param totalLayers  transformer layers in the model
  * @param layerBytes   weight bytes of all transformer layers together
  * @param ioBytes      output + token embedding bytes (kept on the master)
  * @param kvBytes      KV cache bytes for the chosen context (kept on the master)
  * @param overheadBytes fixed overhead per phone (buffers, graph, runtime)
  * @param latencyMs    network time per token per worker hop
  */
 static Plan plan(int totalLayers,long layerBytes,long ioBytes,long kvBytes,long overheadBytes,Node master,List<Node> workers,double latencyMs){
  if(totalLayers<1||layerBytes<=0)return fail("The model has no layers to split.",workers.size());
  long perLayer=(layerBytes+totalLayers-1)/totalLayers;
  long masterCap=(long)(master.freeBytes*MASTER_SHARE)-ioBytes-kvBytes-overheadBytes;
  if(masterCap<0)return fail("This phone keeps output, token embedding and the cache, and needs "+mb(ioBytes+kvBytes+overheadBytes)+" more than its "+mb((long)(master.freeBytes*MASTER_SHARE))+" share.",workers.size());
  int n=workers.size();long[] cap=new long[n];int[] got=new int[n];
  for(int i=0;i<n;i++){long room=(long)(workers.get(i).freeBytes*WORKER_SHARE)-overheadBytes;cap[i]=Math.max(0,room/perLayer);}
  int target=(int)Math.min(totalLayers,Arrays.stream(cap).sum());
  /* water-filling by bandwidth: each pass gives every worker with room a share of what is left (at least one layer) */
  int rem=target;boolean progress=true;
  while(rem>0&&progress){progress=false;double sw=0;for(int i=0;i<n;i++)if(got[i]<cap[i])sw+=workers.get(i).bwGbps;if(sw<=0)break;
   List<Integer> order=new ArrayList<>();for(int i=0;i<n;i++)if(got[i]<cap[i])order.add(i);order.sort((a,b)->Double.compare(workers.get(b).bwGbps,workers.get(a).bwGbps));
   for(int i:order){if(rem<=0)break;long room=cap[i]-got[i];if(room<=0)continue;int want=(int)Math.max(1,Math.round(rem*workers.get(i).bwGbps/sw));int give=(int)Math.min(Math.min(want,room),rem);if(give>0){got[i]+=give;rem-=give;progress=true;}}}
  int masterLayers=totalLayers-target;
  if(masterLayers*perLayer>masterCap)return fail("Not enough memory across this phone and "+n+" worker(s): "+(totalLayers-target)+" layers would stay here and need "+mb(masterLayers*perLayer)+", but only "+mb(masterCap)+" is free for them.",n);
  long[] wb=new long[n];for(int i=0;i<n;i++)wb[i]=got[i]*perLayer;long mb=masterLayers*perLayer;
  double sec=0;for(int i=0;i<n;i++)sec+=wb[i]/(workers.get(i).bwGbps*1e9);sec+=mb/(master.bwGbps*1e9);sec+=(target>0?n:0)*latencyMs/1000.0;
  double tps=sec>0?1.0/sec:0;
  String msg="Plan: "+target+" of "+totalLayers+" layers on "+n+" worker(s), "+masterLayers+" on this phone. Estimate "+String.format(Locale.ROOT,"%.1f",tps)+" tokens/s.";
  return new Plan(true,msg,got,masterLayers,wb,mb,tps);}

 private static Plan fail(String why,int workers){return new Plan(false,why,new int[workers],0,new long[workers],0,0);}
 static String mb(long bytes){return String.format(Locale.ROOT,"%.0f MB",bytes/1048576.0);}
}
