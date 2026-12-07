package dev.vision.mobile;

import java.io.IOException;
import java.net.*;
import java.util.*;

/**
 * Mode 4 core, free of Android classes so the same code runs in the ":cluster" service process and in host tests:
 * the ggml-rpc engine (protocol 7, loopback only) on one thread and {@link RpcGate} on the network. It cannot be stopped
 * in place: the engine has no stop call, so the owner of the process ends the process (the service does).
 */
final class ClusterWorker {
 static final int DEFAULT_PORT=50052,DEFAULT_ENGINE_PORT=50053;
 private final RpcGate gate;private final int enginePort,threads;private volatile String error="";private volatile boolean engineUp;private Thread engine;

 ClusterWorker(String bindHost,int port,int enginePort,int threads,Collection<String> trustedMasters,RpcGate.Decision decision,RpcGate.Listener listener){
  this.enginePort=enginePort<=0?freePort():enginePort;this.threads=threads;this.gate=new RpcGate(bindHost,port,this.enginePort,trustedMasters,decision,listener);}

 /** Starts the engine, waits until it answers, then opens the gate. Returns the port the gate listens on. */
 int start()throws IOException{
  engine=new Thread(()->{try{NativeRpc.serve("127.0.0.1:"+enginePort,threads);}catch(Throwable t){error=t.getMessage()==null?t.toString():t.getMessage();}engineUp=false;},"vision-rpc-engine");engine.setDaemon(true);engine.start();
  long end=System.currentTimeMillis()+15000;
  while(System.currentTimeMillis()<end){if(!error.isEmpty())throw new IOException("Worker engine failed: "+error);
   try(Socket s=new Socket()){s.connect(new InetSocketAddress("127.0.0.1",enginePort),300);engineUp=true;break;}catch(IOException notYet){try{Thread.sleep(100);}catch(InterruptedException e){throw new IOException("Interrupted");}}}
  if(!engineUp)throw new IOException("Worker engine did not start within 15 s"+(error.isEmpty()?"":": "+error));
  return gate.start();}
 /** A free loopback port, so other apps cannot know where the unauthenticated engine listens (a limit, not a lock: see SECURITY.md). */
 static int freePort(){try(ServerSocket s=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){return s.getLocalPort();}catch(IOException e){return DEFAULT_ENGINE_PORT;}}
 RpcGate gate(){return gate;}
 boolean engineRunning(){return engineUp&&engine!=null&&engine.isAlive()&&error.isEmpty();}
 String error(){return error;}
 /** Closes the gate (no master can connect any more). The engine thread ends with its process. */
 void close(){gate.close();}
}
