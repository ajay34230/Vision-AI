package dev.vision.mobile;
import java.io.IOException;import java.util.*;
public class ClusterLoadTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 static final long G=ModelCatalog.GIB;
 static ClusterWorkers.Worker w(String host,double ram){return new ClusterWorkers.Worker(host+":50052","","",ram,10);}
 static boolean refused(ModelCompat.Shape s,long bytes,long master,List<ClusterWorkers.Worker> ws){try{ClusterLoad.prepare(s,bytes,master,10,ws);return false;}catch(IOException e){return true;}}
 public static void main(String[] a)throws Exception{
  ModelCompat.Shape s=new ModelCompat.Shape("lfm2moe",24,12288,128000);
  long bytes=5L*G;
  List<ClusterWorkers.Worker> one=Collections.singletonList(w("192.168.1.31",8));
  ClusterLoad.Request r=ClusterLoad.prepare(s,bytes,2*G,10,one);
  int sum=0;for(float f:r.split)sum+=(int)f;
  ok(r.keepIoLocal,"output and embedding stay on this phone");
  ok(r.endpoints.equals(Collections.singletonList("192.168.1.31:50052")),"worker endpoint used");
  ok(r.split.length==r.endpoints.size(),"one split weight per endpoint");
  ok(sum==r.layers&&r.layers==r.plan.offloaded()&&r.layers>0&&r.layers<=s.layers,"split sums to offloaded layers");
  ok(r.plan.masterLayers+r.layers==s.layers,"every layer placed on a phone");
  ok(r.summary.contains("Estimates (not measured)"),"summary states estimates");
  ok(refused(s,bytes,2*G,new ArrayList<>()),"no workers refused");
  ok(refused(s,bytes,2*G,Collections.singletonList(w("192.168.1.32",0))),"zero-RAM worker cannot take layers");
  ok(refused(new ModelCompat.Shape("lfm2moe",0,12288,128000),bytes,2*G,one),"model with no layers refused");
  ok(refused(s,400L*G,1*G,one),"model too big for master and worker refused");
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("ClusterLoadTest passed");}
}
