package dev.vision.mobile;

import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** 11.03: model discovery — URL derivation, strict parsing, and a real loopback HTTP exchange. */
public class ProviderModelsTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 interface IO{void run()throws IOException;}
 static void refuses(String why,IO r){try{r.run();ok(false,why);}catch(IOException expected){ok(true,why+": "+expected.getMessage());}}
 public static void main(String[] a)throws Exception{
  ok(ProviderTransport.modelsUrl("http://127.0.0.1:8080/v1/chat/completions",true).equals("http://127.0.0.1:8080/v1/models"),"local url");
  ok(ProviderTransport.modelsUrl("https://api.example.com/openai/v1/chat/completions",false).equals("https://api.example.com/openai/v1/models"),"online url");
  refuses("online refused in local-only",()->ProviderTransport.modelsUrl("https://api.example.com/v1/chat/completions",true));
  refuses("http refused online",()->ProviderTransport.modelsUrl("http://api.example.com/v1/chat/completions",false));
  refuses("wrong path",()->ProviderTransport.modelsUrl("https://api.example.com/v1/completions",false));
  // Parser: only data[].id; nested ids ignored; escapes; errors.
  String json="{\"object\":\"list\",\"id\":\"root-id\",\"data\":[{\"id\":\"qwen2.5\",\"object\":\"model\",\"permission\":[{\"id\":\"perm-1\"}],\"meta\":{\"id\":\"nested\"}},{\"created\":1,\"id\":\"llama\\u002d3\\\"x\"},{\"id\":123}]}";
  ok(ProviderTransport.parseModelIds(json).equals(List.of("qwen2.5","llama-3\"x")),"ids "+ProviderTransport.parseModelIds(json));
  refuses("empty list",()->ProviderTransport.parseModelIds("{\"data\":[]}"));
  refuses("truncated",()->ProviderTransport.parseModelIds("{\"data\":[{\"id\":\"x\""));
  refuses("not data",()->ProviderTransport.parseModelIds("{\"models\":[{\"id\":\"x\"}]}"));
  // Real loopback exchange.
  HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  String[] auth={null};
  server.createContext("/v1/models",ex->{auth[0]=ex.getRequestHeaders().getFirst("Authorization");byte[] b="{\"data\":[{\"id\":\"local-model\"}]}".getBytes(StandardCharsets.UTF_8);ex.sendResponseHeaders(200,b.length);ex.getResponseBody().write(b);ex.close();});
  server.createContext("/denied/models",ex->{ex.sendResponseHeaders(401,-1);ex.close();});
  server.createContext("/moved/models",ex->{ex.getResponseHeaders().add("Location","http://127.0.0.1:1/v1/models");ex.sendResponseHeaders(302,-1);ex.close();});
  server.start();int port=server.getAddress().getPort();
  try{
   ok(ProviderTransport.models("http://127.0.0.1:"+port+"/v1/chat/completions","secret",true).equals(List.of("local-model")),"loopback list");
   ok("Bearer secret".equals(auth[0]),"key sent only as bearer header");
   ProviderTransport.models("http://127.0.0.1:"+port+"/v1/chat/completions","",true);ok(auth[0]==null,"no key, no header");
   refuses("401",()->ProviderTransport.fetchModels(new java.net.URL("http://127.0.0.1:"+port+"/denied/models"),"",true));
   refuses("redirect not followed",()->ProviderTransport.fetchModels(new java.net.URL("http://127.0.0.1:"+port+"/moved/models"),"",true));
  }finally{server.stop(0);}
  String ui=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),StandardCharsets.UTF_8);
  ok(ui.contains("ProviderTransport.models(ep,k,local)")&&ui.contains("Find models on this server"),"discovery wired");
  System.out.println("ProviderModelsTest passed "+checks);
 }
}
