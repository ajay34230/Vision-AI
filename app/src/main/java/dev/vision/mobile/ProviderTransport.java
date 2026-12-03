package dev.vision.mobile;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;
/** HTTP transport shared by local and online providers, deliberately no redirect or retry. */
public final class ProviderTransport {
 public static String post(String endpoint,String key,String body,boolean localOnly)throws IOException{
  URL url=ProviderEndpoint.validate(endpoint,localOnly);
  HttpURLConnection c=(HttpURLConnection)(localOnly?url.openConnection(Proxy.NO_PROXY):url.openConnection());
  try {c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(localOnly?300000:120000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");if(!key.isEmpty())c.setRequestProperty("Authorization","Bearer "+key);
   byte[] bytes=body.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(bytes.length);try(OutputStream out=c.getOutputStream()){out.write(bytes);}
   int code=c.getResponseCode();if(code<200||code>=300)throw new IOException("Provider returned HTTP "+code);
   ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>2000000)throw new IOException("Response too large");out.write(buf,0,n);}}return out.toString("UTF-8");
  }finally{c.disconnect();}
 }
 public interface Event { void accept(String data)throws IOException; }
 public static void stream(String endpoint,String key,String body,boolean localOnly,Event event)throws IOException{
  URL url=ProviderEndpoint.validate(endpoint,localOnly);HttpURLConnection c=(HttpURLConnection)(localOnly?url.openConnection(Proxy.NO_PROXY):url.openConnection());
  try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(localOnly?300000:120000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Accept","text/event-stream");if(!key.isEmpty())c.setRequestProperty("Authorization","Bearer "+key);byte[] b=body.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(b.length);try(OutputStream out=c.getOutputStream()){out.write(b);}int code=c.getResponseCode();if(code<200||code>=300)throw new IOException("Provider returned HTTP "+code);if(c.getContentType()==null||!c.getContentType().toLowerCase(java.util.Locale.ROOT).contains("text/event-stream"))throw new IOException("Provider does not support SSE; disable streaming and retry");try(InputStream in=c.getInputStream()){readEvents(in,event);}}
  finally{c.disconnect();}
 }
 static void readEvents(InputStream input,Event event)throws IOException{try(Reader r=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))){StringBuilder line=new StringBuilder(),data=new StringBuilder();int n,total=0;while((n=r.read())!=-1){if(++total>2000000)throw new IOException("Stream too large");if(n=='\r')continue;if(n!='\n'){if(line.length()>=200000)throw new IOException("SSE line too large");line.append((char)n);continue;}String s=line.toString();line.setLength(0);if(s.isEmpty()){if(data.length()>0){String d=data.toString();data.setLength(0);if(d.equals("[DONE]"))return;event.accept(d);}}else if(s.startsWith("data:")){String value=s.substring(5);if(value.startsWith(" "))value=value.substring(1);if(data.length()>0)data.append('\n');data.append(value);}}if(data.length()>0){String d=data.toString();data.setLength(0);if(!d.equals("[DONE]"))event.accept(d);}}}
}
