package dev.vision.mobile;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.security.MessageDigest;import java.util.*;import java.util.concurrent.atomic.AtomicInteger;import com.sun.net.httpserver.HttpServer;
public class OfflineCoreTest {
 static int count=0;static void check(boolean good,String label){if(!good)throw new AssertionError(label);count++;}
 interface Attempt {void run()throws Exception;}
 static void reject(Attempt a,String label)throws Exception{try{a.run();}catch(IOException ex){count++;return;}throw new AssertionError(label);}
 public static void main(String[] args)throws Exception{
  check(ProviderEndpoint.validate(ProviderEndpoint.LOCAL,true).getHost().equals("127.0.0.1"),"local valid");
  check(ProviderEndpoint.validate("https://example.com/v1/chat/completions",false).getProtocol().equals("https"),"online valid");
  for(String url:List.of("https://example.com/v1/chat/completions","http://localhost:8080/v1/chat/completions","http://127.0.0.2:8080/v1/chat/completions","http://127.0.0.1:8080/other","http://127.0.0.1:8080/v1/chat/completions?q=1","http://127.0.0.1/v1/chat/completions","http://127.0.0.1:8080/v1/chat/completions#x","http://127.0.0.1:8080@evil.example/v1/chat/completions","http://127.0.0.1:65536/v1/chat/completions","http://127.0.0.1:8080/v1/chat/completions/..","file:///tmp/model"))reject(()->ProviderEndpoint.validate(url,true),url);
  reject(()->ProviderEndpoint.validate(ProviderEndpoint.LOCAL,false),"online cannot silently use HTTP");
  reject(()->ProviderEndpoint.validate("https://u:p@example.com/v1/chat/completions",false),"embedded credentials");
  long g=ModelCatalog.GIB;var a=ModelCatalog.entries().get(0);var b=ModelCatalog.entries().get(1);
  ModelCatalog.Entry roomy=ModelCatalog.recommend(6*g,4*g,5*g,true);
  check(roomy!=null&&ModelCatalog.fits(roomy,6*g,4*g,5*g,true),"6GB roomy");
  ModelCatalog.Entry tight=ModelCatalog.recommend(6*g,1*g,5*g,true);
  check(roomy!=null&&(tight==null||tight.bytes<=roomy.bytes),"available RAM matters (nothing loadable fits 1 GiB free)");
  check(ModelCatalog.recommend(1*g,1*g,5*g,true)==null,"low physical RAM");
  check(ModelCatalog.recommend(8*g,4*g,500_000_000,true)==null,"storage");
  check(ModelCatalog.recommend(8*g,4*g,5*g,false)==null,"ABI");
  check(a.download.startsWith("https://huggingface.co/Qwen/")&&b.download.endsWith(b.file),"official paths");
  check(a.sha256.matches("[0-9a-f]{64}")&&b.sha256.matches("[0-9a-f]{64}"),"checksums");
  byte[] data={'G','G','U','F',3,0,0,0,9,1,2};String expected=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
  check(ModelCatalog.digestGguf(new ByteArrayInputStream(data),100).equals(expected),"stream hash");
  check(!ModelCatalog.verify(a,new ByteArrayInputStream(data)),"untrusted file mismatch");
  reject(()->ModelCatalog.digestGguf(new ByteArrayInputStream(data),9),"limit");
  reject(()->ModelCatalog.digestGguf(new ByteArrayInputStream(new byte[]{'G','G'}),100),"truncated");
  reject(()->ModelCatalog.digestGguf(new ByteArrayInputStream(new byte[8]),100),"bad magic");
  byte[] bad=data.clone();bad[4]=1;reject(()->ModelCatalog.digestGguf(new ByteArrayInputStream(bad),100),"bad version");
  AtomicInteger redirects=new AtomicInteger();AtomicInteger calls=new AtomicInteger();HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/other",x->{redirects.incrementAndGet();x.sendResponseHeaders(200,-1);x.close();});
  server.createContext("/v1/chat/completions",x->{int n=calls.incrementAndGet();byte[] request=x.getRequestBody().readAllBytes();if(n==1){byte[] out=(x.getRequestMethod()+"|"+x.getRequestHeaders().getFirst("Authorization")+"|"+new String(request,StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);x.sendResponseHeaders(200,out.length);x.getResponseBody().write(out);}else if(n==2){x.getResponseHeaders().set("Location","/other");x.sendResponseHeaders(302,-1);}else{x.sendResponseHeaders(503,-1);}x.close();});server.start();
  try {String url="http://127.0.0.1:"+server.getAddress().getPort()+"/v1/chat/completions";check(ProviderTransport.post(url,"local-test","{}",true).equals("POST|Bearer local-test|{}"),"real loopback POST");reject(()->ProviderTransport.post(url,"","{}",true),"redirect blocked");check(redirects.get()==0,"no follow");reject(()->ProviderTransport.post(url,"","{}",true),"error surfaced");check(calls.get()==3,"no retry or fallback");}finally{server.stop(0);}
  System.out.println("OfflineCoreTest passed "+count+" checks");
 }
}
