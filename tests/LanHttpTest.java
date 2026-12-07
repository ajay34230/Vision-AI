package dev.vision.mobile;
import com.sun.net.httpserver.HttpServer;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;
/** LanHttp: the raw-socket HTTP client used for private Wi-Fi servers (Android blocks cleartext there). Tested on loopback. */
public class LanHttpTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 static String all(InputStream in)throws IOException{ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[512];int n;while((n=in.read(b))>0)o.write(b,0,n);return o.toString("UTF-8");}
 public static void main(String[] a)throws Exception{
  HttpServer s=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);int port=s.getAddress().getPort();String base="http://127.0.0.1:"+port;
  s.createContext("/len",x->{byte[] b="hello lan".getBytes();x.getResponseHeaders().add("X-T",x.getRequestHeaders().getFirst("Authorization")+"|"+x.getRequestMethod());x.sendResponseHeaders(200,b.length);x.getResponseBody().write(b);x.close();});
  s.createContext("/chunk",x->{x.getResponseHeaders().add("Content-Type","text/event-stream");x.sendResponseHeaders(200,0);OutputStream o=x.getResponseBody();o.write("data: one\n\n".getBytes());o.flush();o.write("data: two\n\ndata: [DONE]\n\n".getBytes());o.close();});
  s.createContext("/echo",x->{byte[] in=x.getRequestBody().readAllBytes();x.sendResponseHeaders(200,in.length);x.getResponseBody().write(in);x.close();});
  s.createContext("/err",x->{x.sendResponseHeaders(429,-1);x.close();});
  s.start();
  LanHttp.Response r=LanHttp.request("GET",base+"/len","k1",null,"application/json",3000,3000);
  ok(r.code==200&&all(r.body).equals("hello lan")&&r.header("x-t").equals("Bearer k1|GET"),"Content-Length body, status, headers and Bearer key");r.close();
  r=LanHttp.request("POST",base+"/echo",null,"{\"a\":1}".getBytes(StandardCharsets.UTF_8),"application/json",3000,3000);
  ok(r.code==200&&all(r.body).equals("{\"a\":1}"),"POST body sent and echoed");r.close();
  r=LanHttp.request("POST",base+"/chunk","",new byte[0],"text/event-stream",3000,3000);String t=all(r.body);
  ok(r.code==200&&"text/event-stream".equals(r.header("content-type"))&&t.equals("data: one\n\ndata: two\n\ndata: [DONE]\n\n"),"chunked server-sent events decoded:\n"+t);r.close();
  final int[] n={0};ProviderTransport.readEvents(LanHttp.request("POST",base+"/chunk",null,new byte[0],"text/event-stream",3000,3000).body,d->n[0]++);ok(n[0]==2,"the SSE reader works over the chunked body");
  r=LanHttp.request("GET",base+"/err",null,null,null,3000,3000);ok(r.code==429&&all(r.body).isEmpty(),"error status passed to the caller");r.close();
  boolean refused=false;try{LanHttp.request("GET","http://8.8.8.8:80/",null,null,null,500,500);}catch(IOException e){refused=e.getMessage().contains("Refused");}ok(refused,"a public address is refused before any connection");
  refused=false;try{LanHttp.request("GET","https://192.168.1.2:80/",null,null,null,500,500);}catch(IOException e){refused=true;}ok(refused,"https and other schemes are not handled here");
  refused=false;try{LanHttp.request("GET","http://192.168.1.2/x",null,null,null,500,500);}catch(IOException e){refused=e.getMessage().contains("port");}ok(refused,"a port is required");
  refused=false;try{LanHttp.request("GET",base+"/len","bad\r\nX: y",null,null,500,500);}catch(IOException e){refused=e.getMessage().contains("API key");}ok(refused,"header injection through the key is refused");
  s.stop(0);
  // hostile servers: truncated body, giant header, not HTTP
  try(ServerSocket ss=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){int p=ss.getLocalPort();
   Thread th=new Thread(()->{for(int i=0;i<3;i++)try(Socket c=ss.accept()){c.getInputStream().read(new byte[2048]);OutputStream o=c.getOutputStream();
     if(i==0)o.write("HTTP/1.1 200 OK\r\nContent-Length: 50\r\n\r\nshort".getBytes());else if(i==1){StringBuilder h=new StringBuilder("HTTP/1.1 200 OK\r\n");for(int k=0;k<500;k++)h.append("X-").append(k).append(": ").append("v".repeat(100)).append("\r\n");o.write(h.append("\r\n").toString().getBytes());}else o.write("garbage\r\n\r\n".getBytes());o.flush();}catch(IOException e){}});th.setDaemon(true);th.start();
   r=LanHttp.request("GET","http://127.0.0.1:"+p+"/",null,null,null,2000,2000);boolean cut=false;try{all(r.body);}catch(IOException e){cut=true;}ok(cut,"a body cut short is an error, not a silent partial answer");r.close();
   boolean big=false;try{LanHttp.request("GET","http://127.0.0.1:"+p+"/",null,null,null,2000,2000);}catch(IOException e){big=e.getMessage().contains("too large");}ok(big,"oversized response headers are refused");
   boolean nonHttp=false;try{LanHttp.request("GET","http://127.0.0.1:"+p+"/",null,null,null,2000,2000);}catch(IOException e){nonHttp=e.getMessage().contains("HTTP");}ok(nonHttp,"a non-HTTP answer is refused");}
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("LanHttpTest passed");}
}
