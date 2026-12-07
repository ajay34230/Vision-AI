package dev.vision.mobile;
import java.util.*;
public class ClusterPlannerTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 static final long GIB=1L<<30,MIB=1L<<20;
 public static void main(String[] a){
  // 32 layers, 4 GiB of layer weights (128 MiB each), 300 MiB output+embedding, 256 MiB KV, 256 MiB overhead per phone
  long layers=4*GIB;
  ClusterPlanner.Node master=new ClusterPlanner.Node("master",8*GIB,10),w1=new ClusterPlanner.Node("w1",4*GIB,20),w2=new ClusterPlanner.Node("w2",4*GIB,10);
  ClusterPlanner.Plan p=ClusterPlanner.plan(32,layers,300*MIB,256*MIB,256*MIB,master,Arrays.asList(w1,w2),2);
  ok(p.ok,"a model that fits is planned: "+p.reason);
  ok(p.offloaded()+p.masterLayers==32,"every layer is placed once");
  ok(p.workerLayers[0]>=p.workerLayers[1],"faster worker (20 GB/s) takes at least as many layers as the slower one");
  long cap1=(long)(4*GIB*ClusterPlanner.WORKER_SHARE)-256*MIB;ok(p.workerBytes[0]<=cap1&&p.workerBytes[1]<=(long)(4*GIB*ClusterPlanner.WORKER_SHARE)-256*MIB,"no worker exceeds 75 % of its free RAM minus overhead");
  ok(p.masterBytes<=(long)(8*GIB*ClusterPlanner.MASTER_SHARE)-300*MIB-256*MIB-256*MIB,"the master keeps within 70 % of its free RAM, after output, embedding, KV cache and overhead");
  ok(p.tokensPerSecond>0&&p.split().length==2&&p.split()[0]==p.workerLayers[0],"speed estimate positive and split weights match layer counts");
  ClusterPlanner.Plan none=ClusterPlanner.plan(32,layers,300*MIB,256*MIB,256*MIB,new ClusterPlanner.Node("m",2*GIB,10),Collections.emptyList(),2);
  ok(!none.ok&&none.reason.contains("Not enough memory"),"a small master with no workers is refused: "+none.reason);
  ClusterPlanner.Plan tiny=ClusterPlanner.plan(32,layers,300*MIB,256*MIB,256*MIB,new ClusterPlanner.Node("m",600*MIB,10),Arrays.asList(w1),2);
  ok(!tiny.ok&&tiny.reason.contains("output, token embedding"),"a master that cannot keep output and cache is refused before any worker is used");
  ClusterPlanner.Plan dead=ClusterPlanner.plan(32,layers,300*MIB,256*MIB,256*MIB,master,Arrays.asList(new ClusterPlanner.Node("zero",0,10)),2);
  ok(dead.ok&&dead.offloaded()==0&&dead.masterLayers==32,"a worker with no free RAM gets no layers; the master keeps all 32");
  ClusterPlanner.Plan big=ClusterPlanner.plan(80,40*GIB,1*GIB,1*GIB,256*MIB,new ClusterPlanner.Node("m",12*GIB,20),Arrays.asList(w1,w2),2);
  ok(!big.ok,"a 40 GiB model does not fit 12 GiB + 2 × 4 GiB: refused");
  ClusterPlanner.Plan one=ClusterPlanner.plan(32,layers,300*MIB,256*MIB,256*MIB,master,Arrays.asList(w2),2);
  ok(one.ok&&one.workerLayers.length==1,"one worker works");
  ClusterPlanner.Plan slowNet=ClusterPlanner.plan(32,layers,300*MIB,256*MIB,256*MIB,master,Arrays.asList(w1,w2),200);
  ok(slowNet.tokensPerSecond<p.tokensPerSecond,"more network latency lowers the estimate");
  ok(ClusterPlanner.plan(1,0,0,0,0,master,Arrays.asList(w1),1).ok==false,"no layers is refused");
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("ClusterPlannerTest passed");}
}
