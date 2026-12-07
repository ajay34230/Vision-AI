package dev.vision.mobile;
import com.sun.net.httpserver.HttpServer;
import java.io.*;import java.net.InetSocketAddress;import java.nio.charset.StandardCharsets;import java.util.*;
/**
 * Mode 2: Vision as a client of a PrivateLM 1.0.7 API server. The fake server below answers like
 * lib/services/openai_server_service_io.dart at tag 1.0.7-cluster: Bearer key, /v1/models (empty until a model is
 * loaded), /v1/server/capabilities, and streams without finish_reason that end with "data: [DONE]".
 */
public class LanProviderTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 static void no(Runnable r,String m){try{r.run();ok(false,m);}catch(RuntimeException e){ok(true,m);}}
 interface Io{void run()throws Exception;}
 static boolean throwsIo(Io r){try{r.run();return false;}catch(Exception e){return true;}}
 static volatile boolean loaded=true,interrupt=false,slow=false,busy=false;static volatile String lastAuth="";
 public static void main(String[] a)throws Exception{
  // ---- addresses and trust
  ok(LanProvider.privateAddress("192.168.1.20")&&LanProvider.privateAddress("10.0.0.5")&&LanProvider.privateAddress("172.16.0.1")&&LanProvider.privateAddress("172.31.255.1")&&LanProvider.privateAddress("169.254.10.2"),"private IPv4 ranges accepted");
  for(String bad:new String[]{"127.0.0.1","8.8.8.8","172.32.0.1","192.169.0.1","192.0.2.2","192.168.1","192.168.1.256","192.168.01.2","printer.local","example.com","::1","fe80::1","",null})ok(!LanProvider.privateAddress(bad),"refused: "+bad);
  ok(throwsIo(()->LanProvider.hostPort("example.com",8080))&&throwsIo(()->LanProvider.hostPort("192.168.1.20",0))&&LanProvider.hostPort(" 192.168.1.20 ",8080).equals("192.168.1.20:8080"),"host and port checked");
  String ep="http://192.168.1.20:8080/v1/chat/completions";
  LanProvider.setTrusted(Collections.emptyList());
  ok(!LanProvider.allows(ep)&&throwsIo(()->ProviderEndpoint.validate(ep,true)),"an untrusted LAN server is refused in local-only mode (old behaviour kept)");
  LanProvider.setTrusted(Arrays.asList("192.168.1.20:8080","8.8.8.8:80","garbage"));
  ok(LanProvider.trusted().equals(new TreeSet<>(Arrays.asList("192.168.1.20:8080"))),"only private host:port entries can be trusted");
  ok(LanProvider.allows(ep)&&ProviderEndpoint.validate(ep,true).getHost().equals("192.168.1.20"),"a trusted LAN server is accepted in local-only mode");
  ok(!LanProvider.allows("http://192.168.1.20:8081/v1/chat/completions")&&!LanProvider.allows("https://192.168.1.20:8080/v1/chat/completions")&&!LanProvider.allows("http://192.168.1.20:8080/v1/chat/completions?x=1")&&!LanProvider.allows("http://u:p@192.168.1.20:8080/v1/chat/completions")&&!LanProvider.allows("http://192.168.1.20:8080/admin"),"only that exact server and API path");
  ok(throwsIo(()->ProviderEndpoint.validate(ep,false)),"online mode still requires HTTPS: a LAN server never counts as an online provider");
  ok(ProviderEndpoint.validate(ProviderEndpoint.LOCAL,true)!=null&&throwsIo(()->ProviderEndpoint.validate("http://10.0.0.9:8080/v1/chat/completions",true)),"loopback still works; other LAN hosts still refused");
  ok(StudioUi.routeLine(ep,"qwen",true,null).startsWith("Local network server • 192.168.1.20"),"chat header says local network");

  // ---- fake PrivateLM API server on loopback
  HttpServer srv=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);int port=srv.getAddress().getPort();String key="sk-test";
  srv.createContext("/",ex->{String path=ex.getRequestURI().getPath();lastAuth=String.valueOf(ex.getRequestHeaders().getFirst("Authorization"));byte[] out;int code=200;String type="application/json";
   if(path.startsWith("/v1/")&&!("Bearer "+key).equals(lastAuth)){code=401;out="{\"error\":\"Unauthorized\"}".getBytes();}
   else if(path.equals("/v1/models"))out=(loaded?"{\"object\":\"list\",\"data\":[{\"id\":\"Qwen2.5-Coder-1.5B-Instruct-Q4_K_M.gguf\",\"object\":\"model\",\"created\":1,\"owned_by\":\"local\"}]}":"{\"object\":\"list\",\"data\":[]}").getBytes();
   else if(path.equals("/v1/server/capabilities"))out=("{\"server\":\"AI Chat Local OpenAI API\",\"running\":true,\"model\":"+(loaded?"\"q\"":"null")+",\"runtime\":\"gguf\",\"requires_litert\":false,\"capabilities\":{\"text\":"+loaded+",\"image\":false,\"audio\":false,\"streaming\":"+loaded+",\"gguf\":"+loaded+"}}").getBytes();
   else if(path.equals("/v1/chat/completions")&&busy){code=429;out="{\"error\":\"Server is busy with another request\"}".getBytes();}
   else if(path.equals("/v1/chat/completions")){String body=new String(ex.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);
    if(slow)try{Thread.sleep(8000);}catch(InterruptedException ie){}
    if(body.contains("\"stream\":true")){type="text/event-stream";StringBuilder b=new StringBuilder();for(String t:new String[]{"Hel","lo ","there"})b.append("data: {\"id\":\"chatcmpl-1\",\"object\":\"chat.completion.chunk\",\"created\":1,\"model\":\"q\",\"choices\":[{\"index\":0,\"delta\":{\"content\":\"").append(t).append("\"},\"finish_reason\":null}]}\n\n");
     b.append(interrupt?"data: {\"error\":{\"message\":\"Generation was interrupted\",\"type\":\"interrupted\"}}\n\n":"data: [DONE]\n\n");out=b.toString().getBytes();}
    else out="{\"id\":\"chatcmpl-2\",\"object\":\"chat.completion\",\"created\":1,\"model\":\"q\",\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\"Hi\"},\"finish_reason\":\"stop\"}]}".getBytes();}
   else{code=404;out="{\"error\":\"Not found\"}".getBytes();}
   ex.getResponseHeaders().add("Content-Type",type);ex.sendResponseHeaders(code,out.length);try(OutputStream o=ex.getResponseBody()){o.write(out);}});
  srv.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());srv.start();String base="http://127.0.0.1:"+port;
  try{
   LanProvider.Info info=LanProvider.checkBase(base,key,4000);
   ok(info.models.equals(Arrays.asList("Qwen2.5-Coder-1.5B-Instruct-Q4_K_M.gguf"))&&info.privateLm()&&info.summary().equals("runtime gguf, gguf, streaming, text"),"test connection: model list and PrivateLM capabilities ("+info.summary()+")");
   try{LanProvider.checkBase(base,"wrong",4000);ok(false,"wrong key");}catch(IOException e){ok(e.getMessage().contains("refused the API key"),"wrong key: clear message: "+e.getMessage());}
   loaded=false;try{LanProvider.checkBase(base,key,4000);ok(false,"no model");}catch(IOException e){ok(e.getMessage().contains("no model loaded"),"PrivateLM without a loaded model: says to load one");}loaded=true;
   try{LanProvider.checkBase("http://127.0.0.1:1",key,1500);ok(false,"closed port");}catch(IOException e){ok(e.getMessage().contains("Nothing is listening")||e.getMessage().contains("No answer"),"closed port: clear message: "+e.getMessage());}
   String chat=base+"/v1/chat/completions";
   StringBuilder got=new StringBuilder();boolean done=ProviderTransport.stream(chat,key,"{\"model\":\"q\",\"stream\":true,\"messages\":[]}",true,d->{Map<String,Object> m=Json.object(d);Object ch=((List<?>)m.get("choices")).get(0);got.append(((Map<?,?>)((Map<?,?>)ch).get("delta")).get("content"));});
   ok(done&&got.toString().equals("Hello there"),"streamed answer joined; [DONE] reported (PrivateLM sends no finish_reason)");
   interrupt=true;List<String> events=new ArrayList<>();boolean done2=ProviderTransport.stream(chat,key,"{\"stream\":true}",true,events::add);interrupt=false;
   ok(!done2&&events.get(events.size()-1).contains("\"interrupted\""),"an interrupted stream is not reported as finished");
   String raw=ProviderTransport.post(chat,key,"{\"model\":\"q\",\"stream\":false,\"messages\":[]}",true);ok(raw.contains("\"finish_reason\":\"stop\"")&&lastAuth.equals("Bearer sk-test"),"non-streamed answer, Bearer key sent");
   ok(ProviderTransport.models(chat,key,true).equals(Arrays.asList("Qwen2.5-Coder-1.5B-Instruct-Q4_K_M.gguf")),"Find models works against PrivateLM");
   // Stop while the server is still thinking (no chunk yet): the request must end at once, not after the read timeout.
   slow=true;long t0=System.nanoTime();long[] stopAt={System.nanoTime()+500_000_000L};String stopMsg="";
   try{ProviderTransport.stream(chat,key,"{\"stream\":true}",true,d->{},()->System.nanoTime()>stopAt[0]);}catch(IOException e){stopMsg=e.getMessage();}
   long ms=(System.nanoTime()-t0)/1_000_000;slow=false;ok(ms<2500&&stopMsg.contains("Stopped"),"Stop ends a stalled answer in "+ms+" ms: "+stopMsg);
   busy=true;String busyMsg="";try{ProviderTransport.stream(chat,key,"{\"stream\":true}",true,d->{});}catch(IOException e){busyMsg=e.getMessage();}busy=false;
   ok(busyMsg.contains("busy"),"HTTP 429 explained: "+busyMsg);
   String keyMsg="";try{ProviderTransport.post(chat,"bad","{}",true);}catch(IOException e){keyMsg=e.getMessage();}ok(keyMsg.contains("API key"),"HTTP 401 explained: "+keyMsg);
  }finally{srv.stop(0);}
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("LanProviderTest passed");}
}
