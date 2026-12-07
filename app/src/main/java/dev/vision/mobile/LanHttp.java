package dev.vision.mobile;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Plain HTTP/1.1 over a raw socket for the one case Android's cleartext policy cannot express: a model server on the
 * user's own Wi-Fi (PrivateLM's API server has no TLS). Vision's network security config permits cleartext only for
 * 127.0.0.1 and cannot list address ranges, so HttpURLConnection refuses "http://192.168.1.20:8080". This client is the
 * narrow exception: it connects only to an address {@link LanProvider#allows} accepts (a private IPv4 the user added and
 * confirmed, an exact port, the chat or model path), follows no redirects, uses no proxy, never resolves a host name, and
 * caps header and body sizes. Everything else in the app keeps the platform's HTTPS-only rule. Android-free.
 */
final class LanHttp {
 private LanHttp(){}
 static final class Response{final int code;final Map<String,String> headers;final InputStream body;private final Socket socket;
  Response(int code,Map<String,String> headers,InputStream body,Socket socket){this.code=code;this.headers=headers;this.body=body;this.socket=socket;}
  String header(String name){return headers.get(name.toLowerCase(Locale.ROOT));}
  void close(){try{socket.close();}catch(IOException ignored){}}}

 /** Sends one request and returns once the status line and headers are read; the caller reads {@code body} and calls {@code close()}. */
 static Response request(String method,String address,String key,byte[] body,String accept,int connectMs,int readMs)throws IOException{
  URL url=new URL(address);if(!"http".equals(url.getProtocol()))throw new IOException("Only http");String host=url.getHost();int port=url.getPort();if(port<1)throw new IOException("A port is required");
  if(!LanProvider.privateAddress(host)&&!LanProvider.loopbackForTests(host))throw new IOException("Refused address");
  String path=url.getFile().isEmpty()?"/":url.getFile();
  Socket s=new Socket(Proxy.NO_PROXY);boolean ok=false;
  try{s.connect(new InetSocketAddress(InetAddress.getByAddress(ipv4(host)),port),connectMs);s.setSoTimeout(readMs);s.setTcpNoDelay(true);
   StringBuilder h=new StringBuilder();h.append(method).append(' ').append(path).append(" HTTP/1.1\r\nHost: ").append(host).append(':').append(port).append("\r\nUser-Agent: Vision\r\nAccept: ").append(accept==null?"*/*":accept).append("\r\nConnection: close\r\n");
   if(key!=null&&!key.isEmpty()){if(key.indexOf('\r')>=0||key.indexOf('\n')>=0)throw new IOException("Invalid API key");h.append("Authorization: Bearer ").append(key).append("\r\n");}
   if(body!=null)h.append("Content-Type: application/json\r\nContent-Length: ").append(body.length).append("\r\n");h.append("\r\n");
   OutputStream out=s.getOutputStream();out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));if(body!=null)out.write(body);out.flush();
   InputStream in=new BufferedInputStream(s.getInputStream(),8192);
   String status=line(in);if(status==null||!status.startsWith("HTTP/1."))throw new IOException("The server did not answer with HTTP");String[] sp=status.split(" ",3);int code;try{code=Integer.parseInt(sp[1]);}catch(RuntimeException e){throw new IOException("Bad HTTP status");}
   Map<String,String> headers=new HashMap<>();int total=0;String l;while((l=line(in))!=null&&!l.isEmpty()){total+=l.length();if(total>16384||headers.size()>64)throw new IOException("Response headers too large");int c=l.indexOf(':');if(c>0)headers.put(l.substring(0,c).trim().toLowerCase(Locale.ROOT),l.substring(c+1).trim());}
   if(l==null)throw new IOException("The server closed the connection");
   InputStream payload;String te=headers.get("transfer-encoding");
   if(te!=null&&te.toLowerCase(Locale.ROOT).contains("chunked"))payload=new Chunked(in);
   else if(headers.get("content-length")!=null){long n;try{n=Long.parseLong(headers.get("content-length"));}catch(NumberFormatException e){throw new IOException("Bad Content-Length");}payload=new Bounded(in,n);}
   else payload=in;
   ok=true;return new Response(code,headers,payload,s);
  }finally{if(!ok)try{s.close();}catch(IOException ignored){}}}

 private static byte[] ipv4(String host)throws IOException{String[] p=host.split("\\.");if(p.length!=4)throw new IOException("Not an IPv4 address");byte[] b=new byte[4];for(int i=0;i<4;i++)b[i]=(byte)Integer.parseInt(p[i]);return b;}
 /** One header line without CR LF; null at end of stream. */
 private static String line(InputStream in)throws IOException{StringBuilder b=new StringBuilder();int c;while((c=in.read())!=-1){if(c=='\n'){int n=b.length();if(n>0&&b.charAt(n-1)=='\r')b.setLength(n-1);return b.toString();}if(b.length()>8192)throw new IOException("Header line too long");b.append((char)c);}return b.length()==0?null:b.toString();}

 /** Content-Length body. */
 private static final class Bounded extends InputStream{private final InputStream in;private long left;Bounded(InputStream in,long n){this.in=in;this.left=n;}
  @Override public int read()throws IOException{if(left<=0)return -1;int c=in.read();if(c<0)throw new IOException("The server ended the answer early");left--;return c;}
  @Override public int read(byte[] b,int o,int n)throws IOException{if(left<=0)return -1;int m=in.read(b,o,(int)Math.min(n,left));if(m<0)throw new IOException("The server ended the answer early");left-=m;return m;}}

 /** Transfer-Encoding: chunked (Dart's HttpServer streams server-sent events this way). */
 private static final class Chunked extends InputStream{private final InputStream in;private long left;private boolean done;Chunked(InputStream in){this.in=in;}
  private boolean next()throws IOException{if(done)return false;if(left>0)return true;String l=line(in);if(l==null)throw new IOException("The server ended the answer early");int semi=l.indexOf(';');if(semi>=0)l=l.substring(0,semi);l=l.trim();long n;try{n=Long.parseLong(l,16);}catch(NumberFormatException e){throw new IOException("Bad chunk size");}
   if(n<0||n>(1L<<30))throw new IOException("Bad chunk size");if(n==0){done=true;while(true){String t=line(in);if(t==null||t.isEmpty())break;}return false;}left=n;return true;}
  @Override public int read()throws IOException{if(!next())return -1;int c=in.read();if(c<0)throw new IOException("The server ended the answer early");if(--left==0){line(in);}return c;}
  @Override public int read(byte[] b,int o,int n)throws IOException{if(!next())return -1;int m=in.read(b,o,(int)Math.min(n,left));if(m<0)throw new IOException("The server ended the answer early");left-=m;if(left==0)line(in);return m;}}
}
