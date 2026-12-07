package dev.vision.mobile;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * Compensating security for a cluster worker. The ggml-rpc protocol that PrivateLM and llama.cpp use has no
 * authentication and no encryption: whoever can connect can load tensors into this phone and run compute on it. So the
 * engine listens on loopback only and this gate is the one thing that listens on the Wi-Fi:
 * <ul>
 * <li>only private-network addresses (10/8, 172.16/12, 192.168/16, 169.254/16) can connect; everything else is closed at once;</li>
 * <li>only master devices the user approved (by IP address) are relayed; a new one is offered to the user
 * ({@link Decision}) and refused if nobody answers within the timeout;</li>
 * <li>one master address at a time, with up to {@link #MAX_CONNECTIONS} parallel connections (ggml-rpc protocol 7 opens several
 * per master); a connection from another address while a master is active is refused, not queued;</li>
 * <li>the engine is contacted only after the master sent its first bytes, so a bare TCP probe (PrivateLM's worker check)
 * costs nothing and does not touch the engine;</li>
 * <li>a refused address that keeps retrying is ignored for a while; silent connections are closed after 10 s and idle
 * ones after 10 minutes.</li></ul>
 * An approved address is a device identity only as far as IP addresses are: it keeps unknown phones and other apps out,
 * it does not stop a device that takes over an approved address on the same Wi-Fi. Use trusted networks. Android-free.
 */
final class RpcGate implements Closeable {
 /** Asked when an unknown private address connects; may block (the gate waits up to {@code approvalMillis}). */
 interface Decision{boolean approve(String ip);}
 interface Listener{void event(String message);}

 private final String bindHost;private final int port,enginePort;private final Set<String> trusted=new ConcurrentSkipListSet<>();
 private final Decision decision;private final Listener listener;private ServerSocket server;private volatile boolean closed;
 static final int MAX_CONNECTIONS=8;/** Tests only: accept 127.x sources. On a phone a loopback client is another app, never a master. */ static volatile boolean allowLoopback=false;
 private final Set<Socket> active=ConcurrentHashMap.newKeySet();private final Object lock=new Object();private int conns;private String activeIp="";
 private final Map<String,long[]> refusals=new ConcurrentHashMap<>();private final ExecutorService pool=Executors.newCachedThreadPool(r->{Thread t=new Thread(r,"vision-rpc-gate");t.setDaemon(true);return t;});
 final AtomicLong accepted=new AtomicLong(),refused=new AtomicLong(),bytesIn=new AtomicLong(),bytesOut=new AtomicLong(),probes=new AtomicLong();
 int approvalMillis=60_000,silentMillis=10_000,idleMillis=600_000,banAfter=3,banMillis=300_000;

 RpcGate(String bindHost,int port,int enginePort,Collection<String> trustedIps,Decision decision,Listener listener){
  this.bindHost=bindHost;this.port=port;this.enginePort=enginePort;if(trustedIps!=null)for(String ip:trustedIps)if(acceptSource(ip))trusted.add(ip);this.decision=decision;this.listener=listener==null?m->{}:listener;}

 /** Binds and starts accepting; the port actually bound is returned (useful when 0 was asked). */
 int start()throws IOException{server=new ServerSocket();server.setReuseAddress(true);server.bind(new InetSocketAddress(bindHost,port),4);pool.execute(this::acceptLoop);return server.getLocalPort();}
 Set<String> trusted(){return Collections.unmodifiableSet(new TreeSet<>(trusted));}
 void trust(String ip){if(acceptSource(ip))trusted.add(ip);}
 void revoke(String ip){trusted.remove(ip);for(Socket s:active){String r=((InetSocketAddress)s.getRemoteSocketAddress()).getAddress().getHostAddress();if(r.equals(ip))close(s);}}
 /** IP of the master being served, or "". */
 String activeMaster(){synchronized(lock){return conns>0?activeIp:"";}}
 static boolean acceptSource(String ip){return LanProvider.privateAddress(ip)||allowLoopback&&ip!=null&&ip.matches("127(\\.\\d{1,3}){3}");}

 private void acceptLoop(){while(!closed){Socket c;try{c=server.accept();}catch(IOException e){if(!closed)listener.event("Worker stopped listening: "+e.getMessage());return;}
  final Socket client=c;pool.execute(()->handle(client));}}

 private void handle(Socket client){String ip=((InetSocketAddress)client.getRemoteSocketAddress()).getAddress().getHostAddress();
  try{client.setTcpNoDelay(true);
   if(!acceptSource(ip)){refuse(client,ip,"not a private network address");return;}
   long[] r=refusals.get(ip);long now=System.currentTimeMillis();if(r!=null&&r[1]>now){close(client);return;}
   if(!trusted.contains(ip)){
    if(decision==null){refuse(client,ip,"not approved");ban(ip);return;}
    boolean ok;try{ok=askWithTimeout(ip);}catch(Exception e){ok=false;}
    if(!ok){refuse(client,ip,"you did not approve it");ban(ip);return;}trusted.add(ip);listener.event("Approved master "+ip);}
   synchronized(lock){if(conns>0&&!ip.equals(activeIp)){refuse(client,ip,"another master ("+activeIp+") is connected");return;}if(conns>=MAX_CONNECTIONS){refuse(client,ip,"too many connections");return;}if(conns==0){activeIp=ip;listener.event("Master connected: "+ip);}conns++;}
   active.add(client);accepted.incrementAndGet();
   try{relay(client);}finally{active.remove(client);close(client);boolean last;synchronized(lock){conns--;last=conns==0;if(last)activeIp="";}if(last)listener.event("Master disconnected: "+ip);}
  }catch(IOException e){close(client);}}

 private boolean askWithTimeout(String ip)throws Exception{Future<Boolean> f=pool.submit(()->decision.approve(ip));try{return f.get(approvalMillis,TimeUnit.MILLISECONDS);}catch(TimeoutException e){f.cancel(true);return false;}}
 private void ban(String ip){long[] r=refusals.computeIfAbsent(ip,k->new long[2]);long now=System.currentTimeMillis();if(r[1]!=0&&now>r[1])r[0]=0;r[0]++;if(r[0]>=banAfter){r[1]=now+banMillis;r[0]=0;listener.event("Ignoring "+ip+" for "+banMillis/60000+" min after repeated refused attempts");}}
 private void refuse(Socket c,String ip,String why){refused.incrementAndGet();listener.event("Refused "+ip+": "+why);close(c);}
 private static void close(Socket s){try{s.close();}catch(IOException ignored){}}

 private void relay(Socket client)throws IOException{
  client.setSoTimeout(silentMillis);InputStream in=client.getInputStream();OutputStream out=client.getOutputStream();
  byte[] first=new byte[65536];int n;try{n=in.read(first);}catch(SocketTimeoutException e){listener.event("Silent connection closed");return;}
  if(n<0){probes.incrementAndGet();return;}/* connect-and-close: a probe */
  client.setSoTimeout(idleMillis);
  try(Socket engine=new Socket()){engine.connect(new InetSocketAddress("127.0.0.1",enginePort),3000);engine.setTcpNoDelay(true);
   OutputStream eo=engine.getOutputStream();InputStream ei=engine.getInputStream();eo.write(first,0,n);eo.flush();bytesIn.addAndGet(n);
   Future<?> back=pool.submit(()->{byte[] b=new byte[65536];int m;try{while((m=ei.read(b))>=0){out.write(b,0,m);out.flush();bytesOut.addAndGet(m);}}catch(IOException ignored){}finally{close(client);}});
   byte[] b=new byte[65536];int m;try{while((m=in.read(b))>=0){eo.write(b,0,m);eo.flush();bytesIn.addAndGet(m);}}catch(SocketTimeoutException e){listener.event("Idle master disconnected");}catch(IOException ignored){}
   try{engine.shutdownOutput();}catch(IOException ignored){}try{back.get(2,TimeUnit.SECONDS);}catch(Exception ignored){}}
  catch(ConnectException e){listener.event("The worker engine is not running");}}

 @Override public void close(){closed=true;try{if(server!=null)server.close();}catch(IOException ignored){}for(Socket s:active)close(s);pool.shutdownNow();}
}
