package dev.vision.mobile;
import java.io.*;import java.net.*;import java.security.MessageDigest;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;
/** The worker's gate: only approved private-network masters reach the unauthenticated ggml-rpc engine. */
public class RpcGateTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 static final AtomicInteger engineConnections=new AtomicInteger();
 /** Stand-in for the engine: echoes bytes back. */
 static ServerSocket echo()throws IOException{ServerSocket s=new ServerSocket(0,8,InetAddress.getByName("127.0.0.1"));Thread t=new Thread(()->{while(!s.isClosed()){try{Socket c=s.accept();engineConnections.incrementAndGet();new Thread(()->{try(c){byte[] b=new byte[8192];int n;InputStream i=c.getInputStream();OutputStream o=c.getOutputStream();while((n=i.read(b))>=0){o.write(b,0,n);o.flush();}}catch(IOException ignored){}}).start();}catch(IOException e){return;}}});t.setDaemon(true);t.start();return s;}
 static Socket connect(int port)throws IOException{Socket s=new Socket();s.connect(new InetSocketAddress("127.0.0.1",port),2000);s.setSoTimeout(3000);return s;}
 static boolean closedByPeer(Socket s){try{while(true){if(s.getInputStream().read()<0)return true;}}catch(IOException e){return true;}}
 static void sleep(long ms){try{Thread.sleep(ms);}catch(InterruptedException ignored){}}
 public static void main(String[] a)throws Exception{
  ok(RpcGate.acceptSource("192.168.1.5")&&RpcGate.acceptSource("10.1.2.3")&&!RpcGate.acceptSource("8.8.8.8")&&!RpcGate.acceptSource("203.0.113.9")&&!RpcGate.acceptSource("100.64.0.1")&&!RpcGate.acceptSource("::1")&&!RpcGate.acceptSource("127.0.0.1"),"only private-network sources may even ask; a loopback client (another app) is not a master");
  RpcGate.allowLoopback=true;
  ServerSocket eng=echo();int ep=eng.getLocalPort();List<String> events=Collections.synchronizedList(new ArrayList<>());

  // trusted master: bytes pass both ways intact, counters move
  RpcGate g=new RpcGate("127.0.0.1",0,ep,Arrays.asList("127.0.0.1","127.0.0.2","8.8.8.8"),null,events::add);int port=g.start();
  ok(g.trusted().equals(new TreeSet<>(Arrays.asList("127.0.0.1","127.0.0.2"))),"a public address cannot be put on the trusted list");
  try(Socket s=connect(port)){byte[] data=new byte[3_000_000];new Random(7).nextBytes(data);Thread w=new Thread(()->{try{s.getOutputStream().write(data);s.getOutputStream().flush();}catch(IOException ignored){}});w.start();
   MessageDigest in=MessageDigest.getInstance("SHA-256"),got=MessageDigest.getInstance("SHA-256");in.update(data);byte[] b=new byte[65536];int total=0,n;InputStream is=s.getInputStream();while(total<data.length&&(n=is.read(b))>=0){got.update(b,0,n);total+=n;}
   ok(total==data.length&&Arrays.equals(in.digest(),got.digest()),"3 MB relayed to the engine and back unchanged");ok(g.activeMaster().equals("127.0.0.1"),"active master is known while connected");}
  sleep(300);ok(g.accepted.get()==1&&g.bytesIn.get()>=3_000_000&&g.bytesOut.get()>=3_000_000&&g.activeMaster().isEmpty(),"counters and release after disconnect");

  // a bare TCP probe never reaches the engine
  int before=engineConnections.get();try(Socket s=connect(port)){}sleep(300);ok(g.probes.get()==1&&engineConnections.get()==before,"a connect-and-close probe does not touch the engine");

  // silent connection closed
  g.silentMillis=300;try(Socket s=connect(port)){ok(closedByPeer(s),"a connection that sends nothing is closed after the silent timeout");}
  // engine down
  ServerSocket dead=new ServerSocket(0);int deadPort=dead.getLocalPort();dead.close();RpcGate g2=new RpcGate("127.0.0.1",0,deadPort,Arrays.asList("127.0.0.1"),null,events::add);int p2=g2.start();
  try(Socket s=connect(p2)){s.getOutputStream().write(1);s.getOutputStream().flush();ok(closedByPeer(s),"engine not running: master is disconnected, nothing hangs");}g2.close();

  // protocol 7 opens several connections per master: all from one address are served; another address is refused; the cap holds
  List<Socket> many=new ArrayList<>();for(int i=0;i<RpcGate.MAX_CONNECTIONS;i++){Socket m=connect(port);m.getOutputStream().write(i);m.getOutputStream().flush();many.add(m);}
  boolean allEcho=true;for(int i=0;i<many.size();i++)allEcho&=many.get(i).getInputStream().read()==i;ok(allEcho,RpcGate.MAX_CONNECTIONS+" parallel connections from the same master are all relayed");
  try(Socket extra=connect(port)){extra.getOutputStream().write(1);ok(closedByPeer(extra),"the connection over the cap is refused");}
  Socket other=new Socket();other.bind(new InetSocketAddress("127.0.0.2",0));other.connect(new InetSocketAddress("127.0.0.1",port),2000);other.setSoTimeout(3000);other.getOutputStream().write(1);ok(closedByPeer(other)&&g.refused.get()>=2,"a different address is refused while a master is connected, not queued");other.close();
  Socket first=many.remove(0);for(Socket m:many)m.close();
  // revoke ends the active connection
  g.revoke("127.0.0.1");ok(closedByPeer(first),"revoking trust ends the active connection");first.close();g.close();

  // untrusted: refused, then ignored after repeated attempts, engine untouched
  engineConnections.set(0);AtomicInteger asked=new AtomicInteger();RpcGate u=new RpcGate("127.0.0.1",0,ep,Collections.emptyList(),ip->{asked.incrementAndGet();return false;},events::add);u.banAfter=3;int up=u.start();
  for(int i=0;i<3;i++)try(Socket s=connect(up)){s.getOutputStream().write(1);ok(closedByPeer(s),"unapproved master #"+(i+1)+" refused");}
  try(Socket s=connect(up)){ok(closedByPeer(s)&&asked.get()==3,"after 3 refusals the address is ignored without asking again (asked "+asked.get()+" times)");}
  ok(engineConnections.get()==0&&u.trusted().isEmpty(),"engine never reached, nothing trusted");u.close();

  // approval: yes adds to trusted and relays; no answer within the timeout refuses
  RpcGate y=new RpcGate("127.0.0.1",0,ep,Collections.emptyList(),ip->true,events::add);int yp=y.start();
  try(Socket s=connect(yp)){s.getOutputStream().write(42);s.getOutputStream().flush();ok(s.getInputStream().read()==42,"approved master is relayed");}ok(y.trusted().contains("127.0.0.1"),"approval is remembered");y.close();
  RpcGate t=new RpcGate("127.0.0.1",0,ep,Collections.emptyList(),ip->{sleep(5000);return true;},events::add);t.approvalMillis=300;int tp=t.start();
  try(Socket s=connect(tp)){s.getOutputStream().write(1);ok(closedByPeer(s)&&t.trusted().isEmpty(),"no answer from the user within the timeout counts as No");}t.close();
  ok(events.stream().anyMatch(e->e.startsWith("Refused"))&&events.stream().anyMatch(e->e.startsWith("Master connected")),"events are reported for the screen");
  eng.close();
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("RpcGateTest passed");}
}
