package dev.vision.mobile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Trusted LAN model servers, such as a PrivateLM 1.0.7 phone running its "API server" with "Allow network" on.
 * A separate provider mode from loopback: the user adds each server by its private IPv4 address and port and confirms
 * that its traffic is plain HTTP on the local network. Only those exact host:port pairs are accepted, only private
 * addresses (10/8, 172.16/12, 192.168/16, 169.254/16), no host names (no DNS, so no rebinding to a public address),
 * no redirects and no proxy. A trusted LAN server counts as local for Local-only mode: it never reaches the internet.
 * Android-free for JVM tests.
 */
final class LanProvider {
 private LanProvider(){}
 /** PrivateLM's API server port (lib/controllers/server_controller.dart: port = 8080). */
 static final int PRIVATELM_API_PORT=8080;
 private static final Set<String> TRUSTED=new CopyOnWriteArraySet<>();

 /** True for an IPv4 literal in a private or link-local range; loopback and public addresses are false. */
 static boolean privateAddress(String host){if(host==null||!host.matches("\\d{1,3}(\\.\\d{1,3}){3}"))return false;int[] o=new int[4];String[] p=host.split("\\.");
  for(int i=0;i<4;i++){if(p[i].length()>1&&p[i].startsWith("0"))return false;o[i]=Integer.parseInt(p[i]);if(o[i]>255)return false;}
  return o[0]==10||o[0]==172&&o[1]>=16&&o[1]<=31||o[0]==192&&o[1]==168||o[0]==169&&o[1]==254&&o[2]>0&&o[2]<255;}
 /** "host:port" after checking both; throws with a message the user can act on. */
 static String hostPort(String host,int port)throws IOException{String h=host==null?"":host.trim();
  if(!privateAddress(h))throw new IOException("Enter the server's Wi-Fi IP address, for example 192.168.1.20 (only private network addresses are allowed)");
  if(port<1||port>65535)throw new IOException("Port must be 1–65535");return h+":"+port;}
 static String chatEndpoint(String host,int port)throws IOException{return "http://"+hostPort(host,port)+"/v1/chat/completions";}
 static void setTrusted(Collection<String> hostPorts){TRUSTED.clear();for(String s:hostPorts)if(s!=null&&s.contains(":")&&privateAddress(s.substring(0,s.lastIndexOf(':'))))TRUSTED.add(s.trim());}
 static Set<String> trusted(){return Collections.unmodifiableSet(new TreeSet<>(TRUSTED));}
 /** True when {@code endpoint} is exactly http://trusted-host:port/v1/chat/completions (or that server's /v1/models). */
 static boolean allows(String endpoint){try{URI u=new URI(endpoint);String h=u.getHost();int port=u.getPort();
   if(!"http".equals(u.getScheme())||h==null||port<1||u.getRawUserInfo()!=null||u.getRawQuery()!=null||u.getRawFragment()!=null)return false;
   String path=u.getRawPath();if(!"/v1/chat/completions".equals(path)&&!"/v1/models".equals(path))return false;
   return privateAddress(h)&&TRUSTED.contains(h+":"+port);}catch(java.net.URISyntaxException|RuntimeException e){return false;}}

 /** A cluster worker address "ip:port": private IPv4 and a valid port. Workers are separate from API servers (own trust list). */
 static boolean allowsWorker(String hostPort){if(hostPort==null)return false;int c=hostPort.lastIndexOf(':');if(c<1)return false;String h=hostPort.substring(0,c);if(!privateAddress(h)&&!"127.0.0.1".equals(h))return false;try{int p=Integer.parseInt(hostPort.substring(c+1));return p>=1&&p<=65535;}catch(NumberFormatException e){return false;}}
 // ------------------------------------------------------------------ checking a server
 /** What a server answered: its model ids and, for PrivateLM, its capabilities. */
 static final class Info{final List<String> models;final String capabilities;final long millis;
  Info(List<String> models,String capabilities,long millis){this.models=models;this.capabilities=capabilities;this.millis=millis;}
  boolean privateLm(){return capabilities!=null&&!capabilities.isEmpty();}
  /** "streaming: yes" style summary of PrivateLM's /v1/server/capabilities, or "" for other servers. */
  /** "runtime gguf, streaming" style summary of PrivateLM's /v1/server/capabilities ({"runtime":…,"capabilities":{"text":true,…}}), or "". */
  String summary(){if(!privateLm())return "";try{Map<String,Object> m=Json.object(capabilities);List<String> on=new ArrayList<>();Object c=m.get("capabilities");
    if(c instanceof Map)for(Map.Entry<?,?> e:((Map<?,?>)c).entrySet())if(Boolean.TRUE.equals(e.getValue()))on.add(String.valueOf(e.getKey()));Collections.sort(on);
    Object rt=m.get("runtime");return (rt instanceof String&&!((String)rt).isEmpty()?"runtime "+rt+(on.isEmpty()?"":", "):"")+String.join(", ",on);}catch(IOException|RuntimeException e){return "";}}}
 /** GET /v1/models (required) and /v1/server/capabilities (PrivateLM only; other servers may answer 404). No prompt is sent. */
 static Info check(String host,int port,String key,int timeoutMs)throws IOException{return checkBase("http://"+hostPort(host,port),key,timeoutMs);}
 /** The checks against an already validated base URL (tests use a loopback fake server). */
 static Info checkBase(String base,String key,int timeoutMs)throws IOException{long t0=System.nanoTime();
  String models=get(base+"/v1/models",key,timeoutMs,1<<20);String caps=null;
  try{caps=get(base+"/v1/server/capabilities",key,timeoutMs,64<<10);Json.object(caps);}catch(IOException e){caps=null;}
  List<String> ids;try{ids=ProviderTransport.parseModelIds(models);}catch(IOException e){/* PrivateLM lists no model until one is loaded */throw new IOException(caps!=null?"PrivateLM is running but has no model loaded. Load a GGUF model on that device, then test again.":"The server listed no models");}
  return new Info(ids,caps,(System.nanoTime()-t0)/1_000_000);}
 static boolean loopbackForTests(String host){return "127.0.0.1".equals(host);}
 private static String get(String address,String key,int timeoutMs,int max)throws IOException{URL url=new URL(address);if(!privateAddress(url.getHost())&&!"127.0.0.1".equals(url.getHost()))throw new IOException("Refused address");
  if(ProviderTransport.lan(url)){/* private Wi-Fi address: Android blocks cleartext in HttpURLConnection, use LanHttp */
   LanHttp.Response r;try{r=LanHttp.request("GET",address,key,null,"application/json",timeoutMs,timeoutMs);}catch(java.net.SocketTimeoutException e){throw new IOException("No answer from "+url.getHost()+":"+url.getPort()+" within "+timeoutMs/1000+" s. Is the server on and on the same Wi-Fi?");}catch(java.net.ConnectException e){throw new IOException("Nothing is listening at "+url.getHost()+":"+url.getPort()+". Start the API server with network access on that device.");}
   try{if(r.code==401||r.code==403)throw new IOException("The server refused the API key (HTTP "+r.code+")");if(r.code<200||r.code>=300)throw new IOException("The server answered HTTP "+r.code+" for "+url.getPath());
    ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=r.body.read(b))!=-1){if(out.size()+n>max)throw new IOException("Response too large");out.write(b,0,n);}return out.toString(StandardCharsets.UTF_8.name());}
   catch(java.net.SocketTimeoutException e){throw new IOException("The server stopped answering from "+url.getHost()+":"+url.getPort());}finally{r.close();}}
  HttpURLConnection c=(HttpURLConnection)url.openConnection(Proxy.NO_PROXY);
  try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(timeoutMs);c.setReadTimeout(timeoutMs);c.setRequestProperty("Accept","application/json");if(key!=null&&!key.isEmpty())c.setRequestProperty("Authorization","Bearer "+key);
   int code;try{code=c.getResponseCode();}catch(java.net.SocketTimeoutException e){throw new IOException("No answer from "+url.getHost()+":"+url.getPort()+" within "+timeoutMs/1000+" s. Is the server on and on the same Wi-Fi?");}catch(java.net.ConnectException e){throw new IOException("Nothing is listening at "+url.getHost()+":"+url.getPort()+". Start the API server with network access on that device.");}
   if(code==401||code==403)throw new IOException("The server refused the API key (HTTP "+code+")");if(code<200||code>=300)throw new IOException("The server answered HTTP "+code+" for "+url.getPath());
   ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("Response too large");out.write(b,0,n);}}
   return out.toString(StandardCharsets.UTF_8.name());}finally{c.disconnect();}}
}
