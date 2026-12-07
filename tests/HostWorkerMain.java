package dev.vision.mobile;
/** Host worker process: the real protocol-7 engine behind the gate. Usage: HostWorkerMain <gatePort> <enginePort> <threads> <trustedIp>... */
public class HostWorkerMain {
 public static void main(String[] a)throws Exception{
  int port=Integer.parseInt(a[0]),engine=Integer.parseInt(a[1]),threads=Integer.parseInt(a[2]);java.util.List<String> trusted=java.util.Arrays.asList(a).subList(3,a.length);
  RpcGate.allowLoopback=true;
  ClusterWorker w=new ClusterWorker("127.0.0.1",port,engine,threads,trusted,null,m->System.out.println("[worker] "+m));
  int p=w.start();System.out.println("WORKER_READY "+p+" protocol="+NativeRpc.protocol());System.out.flush();
  Thread.sleep(Long.MAX_VALUE);}
}
