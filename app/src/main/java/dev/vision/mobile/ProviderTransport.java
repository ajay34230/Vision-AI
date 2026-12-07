package dev.vision.mobile;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;
/** HTTP transport shared by local and online providers, deliberately no redirect or retry. */
public final class ProviderTransport {
 /** A user-trusted private Wi-Fi address: Android's cleartext policy blocks HttpURLConnection there, so {@link LanHttp} carries it. */
 static boolean lan(URL u){return "http".equals(u.getProtocol())&&!"127.0.0.1".equals(u.getHost())&&LanProvider.privateAddress(u.getHost());}
 private static byte[] readAll(InputStream in,int max)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>max)throw new IOException("Response too large");out.write(buf,0,n);}return out.toByteArray();}
 public static String post(String endpoint,String key,String body,boolean localOnly)throws IOException{
  URL url=ProviderEndpoint.validate(endpoint,localOnly);
  if(lan(url)){LanHttp.Response r=LanHttp.request("POST",endpoint,key,body.getBytes(StandardCharsets.UTF_8),"application/json",15000,300000);try{if(r.code<200||r.code>=300)throw new IOException(httpError(r.code));return new String(readAll(r.body,2000000),StandardCharsets.UTF_8);}finally{r.close();}}
  HttpURLConnection c=(HttpURLConnection)(localOnly?url.openConnection(Proxy.NO_PROXY):url.openConnection());
  try {c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(localOnly?300000:120000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");if(!key.isEmpty())c.setRequestProperty("Authorization","Bearer "+key);
   byte[] bytes=body.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(bytes.length);try(OutputStream out=c.getOutputStream()){out.write(bytes);}
   int code=c.getResponseCode();if(code<200||code>=300)throw new IOException(httpError(code));
   ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>2000000)throw new IOException("Response too large");out.write(buf,0,n);}}return out.toString("UTF-8");
  }finally{c.disconnect();}
 }
 public interface Event { void accept(String data)throws IOException; }
 /** @return true when the server ended the stream with [DONE]. */
 public static boolean stream(String endpoint,String key,String body,boolean localOnly,Event event)throws IOException{return stream(endpoint,key,body,localOnly,event,null);}
 /** As above; {@code stopped} is polled every 200 ms and closes the connection at once, even while the server has sent nothing yet. */
 public static boolean stream(String endpoint,String key,String body,boolean localOnly,Event event,java.util.function.BooleanSupplier stopped)throws IOException{
  URL url=ProviderEndpoint.validate(endpoint,localOnly);
  if(lan(url))return streamLan(endpoint,key,body,event,stopped);
  HttpURLConnection c=(HttpURLConnection)(localOnly?url.openConnection(Proxy.NO_PROXY):url.openConnection());
  java.util.concurrent.atomic.AtomicBoolean over=new java.util.concurrent.atomic.AtomicBoolean(),cut=new java.util.concurrent.atomic.AtomicBoolean();
  if(stopped!=null){Thread w=new Thread(()->{while(!over.get()){if(stopped.getAsBoolean()){cut.set(true);c.disconnect();return;}try{Thread.sleep(200);}catch(InterruptedException e){return;}}},"vision-stream-stop");w.setDaemon(true);w.start();}
  try{return streamOn(c,key,body,localOnly,event);}catch(IOException e){if(cut.get())throw new InterruptedIOException("Stopped by you");throw e;}finally{over.set(true);c.disconnect();}
 }
 private static boolean streamLan(String endpoint,String key,String body,Event event,java.util.function.BooleanSupplier stopped)throws IOException{
  java.util.concurrent.atomic.AtomicBoolean over=new java.util.concurrent.atomic.AtomicBoolean(),cut=new java.util.concurrent.atomic.AtomicBoolean();java.util.concurrent.atomic.AtomicReference<LanHttp.Response> ref=new java.util.concurrent.atomic.AtomicReference<>();
  if(stopped!=null){Thread w=new Thread(()->{while(!over.get()){if(stopped.getAsBoolean()){cut.set(true);LanHttp.Response r=ref.get();if(r!=null)r.close();return;}try{Thread.sleep(200);}catch(InterruptedException e){return;}}},"vision-stream-stop");w.setDaemon(true);w.start();}
  try{LanHttp.Response r=LanHttp.request("POST",endpoint,key,body.getBytes(StandardCharsets.UTF_8),"text/event-stream",15000,300000);ref.set(r);if(cut.get()){r.close();throw new InterruptedIOException("Stopped by you");}
   try{if(r.code<200||r.code>=300)throw new IOException(httpError(r.code));String ct=r.header("content-type");if(ct==null||!ct.toLowerCase(java.util.Locale.ROOT).contains("text/event-stream"))throw new IOException("Provider does not support SSE; disable streaming and retry");return readEvents(r.body,event);}finally{r.close();}}
  catch(IOException e){if(cut.get())throw new InterruptedIOException("Stopped by you");throw e;}finally{over.set(true);}
 }
 /** A plain message for the HTTP errors a model server gives (PrivateLM: 401 wrong key, 429 busy). */
 static String httpError(int code){if(code==401||code==403)return "The server refused the API key (HTTP "+code+")";if(code==429)return "The server is busy with another answer (HTTP 429). Try again when it has finished.";if(code==404)return "The server has no such API path (HTTP 404). Check the address and port.";return "Provider returned HTTP "+code;}
 private static boolean streamOn(HttpURLConnection c,String key,String body,boolean localOnly,Event event)throws IOException{
  try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(localOnly?300000:120000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Accept","text/event-stream");if(!key.isEmpty())c.setRequestProperty("Authorization","Bearer "+key);byte[] b=body.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(b.length);try(OutputStream out=c.getOutputStream()){out.write(b);}int code=c.getResponseCode();if(code<200||code>=300)throw new IOException(httpError(code));if(c.getContentType()==null||!c.getContentType().toLowerCase(java.util.Locale.ROOT).contains("text/event-stream"))throw new IOException("Provider does not support SSE; disable streaming and retry");try(InputStream in=c.getInputStream()){return readEvents(in,event);}}
  finally{c.disconnect();}
 }
 /** @return true when the stream ended with "data: [DONE]" (some servers, e.g. PrivateLM, send no finish_reason and end with [DONE] only). */
 static boolean readEvents(InputStream input,Event event)throws IOException{try(Reader r=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))){StringBuilder line=new StringBuilder(),data=new StringBuilder();int n,total=0;while((n=r.read())!=-1){if(++total>2000000)throw new IOException("Stream too large");if(n=='\r')continue;if(n!='\n'){if(line.length()>=200000)throw new IOException("SSE line too large");line.append((char)n);continue;}String s=line.toString();line.setLength(0);if(s.isEmpty()){if(data.length()>0){String d=data.toString();data.setLength(0);if(d.equals("[DONE]"))return true;event.accept(d);}}else if(s.startsWith("data:")){String value=s.substring(5);if(value.startsWith(" "))value=value.substring(1);if(data.length()>0)data.append('\n');data.append(value);}}if(data.length()>0){String d=data.toString();data.setLength(0);if(d.equals("[DONE]"))return true;event.accept(d);}}return false;}
 /** 11.03: the server's /models URL derived from a validated chat endpoint (same scheme, host and port). */
 static String modelsUrl(String chatEndpoint,boolean localOnly)throws IOException{URL u=ProviderEndpoint.validate(chatEndpoint,localOnly);String p=u.getPath();String tail="/chat/completions";if(!p.endsWith(tail))throw new IOException("Model discovery needs an endpoint ending in /chat/completions");return new URL(u.getProtocol(),u.getHost(),u.getPort(),p.substring(0,p.length()-tail.length())+"/models").toString();}
 /** 11.03: GET /models (OpenAI-compatible). No redirects; no proxy for local servers; 1 MB cap; ids only. */
 public static java.util.List<String> models(String chatEndpoint,String key,boolean localOnly)throws IOException{
  return fetchModels(new URL(modelsUrl(chatEndpoint,localOnly)),key,localOnly);
 }
 static java.util.List<String> fetchModels(URL url,String key,boolean localOnly)throws IOException{
  if(lan(url)){LanHttp.Response r=LanHttp.request("GET",url.toString(),key,null,"application/json",15000,30000);try{if(r.code<200||r.code>=300)throw new IOException(httpError(r.code));return parseModelIds(new String(readAll(r.body,1000000),StandardCharsets.UTF_8));}finally{r.close();}}
  HttpURLConnection c=(HttpURLConnection)(localOnly?url.openConnection(Proxy.NO_PROXY):url.openConnection());
  try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setRequestMethod("GET");c.setRequestProperty("Accept","application/json");if(!key.isEmpty())c.setRequestProperty("Authorization","Bearer "+key);
   int code=c.getResponseCode();if(code<200||code>=300)throw new IOException(httpError(code));
   ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>1000000)throw new IOException("Response too large");out.write(buf,0,n);}}
   return parseModelIds(out.toString("UTF-8"));
  }finally{c.disconnect();}
 }
 /** Reads only {"data":[{"id":"..."}]}: ids of the objects directly inside the top-level "data" array (nested ids ignored). */
 static java.util.List<String> parseModelIds(String json)throws IOException{
  java.util.List<String> ids=new java.util.ArrayList<>();java.util.ArrayDeque<String> stack=new java.util.ArrayDeque<>();String lastKey=null;boolean expectValue=false;int i=0,n=json.length();
  while(i<n){char ch=json.charAt(i);
   if(ch=='"'){StringBuilder b=new StringBuilder();i++;while(i<n&&json.charAt(i)!='"'){char x=json.charAt(i);if(x=='\\'&&i+1<n){char e=json.charAt(++i);switch(e){case 'n':b.append('\n');break;case 't':b.append('\t');break;case 'u':if(i+4<n){b.append((char)Integer.parseInt(json.substring(i+1,i+5),16));i+=4;}break;default:b.append(e);}}else b.append(x);i++;}
    if(i>=n)throw new IOException("Invalid model list");i++;String str=b.toString();
    if(expectValue){if("id".equals(lastKey)&&stack.size()==3&&"{".equals(stack.peekFirst())&&isDataItem(stack)&&!str.isEmpty()&&str.length()<=200&&ids.size()<500)ids.add(str);expectValue=false;}
    else{int k=i;while(k<n&&Character.isWhitespace(json.charAt(k)))k++;if(k<n&&json.charAt(k)==':'){lastKey=str;expectValue=true;i=k+1;}}
    continue;}
   if(ch=='{'||ch=='['){stack.push((ch=='{'?"{":"[")+(expectValue&&lastKey!=null?lastKey:""));expectValue=false;if(stack.size()>64)throw new IOException("Invalid model list");}
   else if(ch=='}'||ch==']'){if(stack.isEmpty())throw new IOException("Invalid model list");stack.pop();expectValue=false;}
   else if(ch==',')expectValue=false;
   else if(!Character.isWhitespace(ch)&&expectValue){while(i<n&&",}] \n\r\t".indexOf(json.charAt(i))<0)i++;expectValue=false;continue;}
   i++;}
  if(!stack.isEmpty())throw new IOException("Invalid model list");
  if(ids.isEmpty())throw new IOException("The server listed no models");
  return ids;
 }
 private static boolean isDataItem(java.util.ArrayDeque<String> stack){java.util.Iterator<String> it=stack.iterator();it.next();String arr=it.next(),root=it.next();return arr.equals("[data")&&root.equals("{");}
}
