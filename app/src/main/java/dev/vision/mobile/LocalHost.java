package dev.vision.mobile;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/**
 * Serves a workspace folder as a website on this phone only (127.0.0.1), so a site the agent made can be opened in a
 * browser. Read-only GET/HEAD; hidden and key files are never served; paths cannot leave the folder.
 */
final class LocalHost implements Closeable {
 private final ProjectFiles fs;private final ServerSocket server;private final ExecutorService pool=Executors.newFixedThreadPool(4,r->{Thread t=new Thread(r,"local-host");t.setDaemon(true);return t;});
 private volatile boolean open=true;

 LocalHost(ProjectFiles fs,int port)throws IOException{this.fs=fs;server=new ServerSocket();server.setReuseAddress(true);server.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),port));
  Thread t=new Thread(this::accept,"local-host-accept");t.setDaemon(true);t.start();}
 int port(){return server.getLocalPort();}
 String url(){return "http://127.0.0.1:"+port()+"/";}
 boolean running(){return open;}

 private void accept(){while(open){try{Socket s=server.accept();pool.execute(()->serve(s));}catch(IOException e){if(!open)return;}}}

 private void serve(Socket s){try(Socket sock=s){sock.setSoTimeout(10000);InputStream in=new BufferedInputStream(sock.getInputStream());String line=readLine(in);if(line==null)return;
   String h;int headers=0;while((h=readLine(in))!=null&&!h.isEmpty())if(++headers>100)return;
   String[] p=line.split(" ");OutputStream out=sock.getOutputStream();if(p.length<2){send(out,400,"text/plain",bytes("Bad request"),true);return;}
   boolean head=p[0].equals("HEAD");if(!head&&!p[0].equals("GET")){send(out,405,"text/plain",bytes("Only GET"),true);return;}
   Object[] r=resolve(p[1]);send(out,(int)r[0],(String)r[1],(byte[])r[2],!head);}
  catch(IOException ignored){}}

 /** {status, content type, body} for a request target. */
 Object[] resolve(String target){String path=target;int q=path.indexOf('?');if(q>=0)path=path.substring(0,q);int f=path.indexOf('#');if(f>=0)path=path.substring(0,f);
  try{path=URLDecoder.decode(path.replace("+","%2B"),"UTF-8");}catch(Exception e){return err(400,"Bad path");}
  String rel=path.replaceFirst("^/+","");
  try{rel=rel.isEmpty()?"":ProjectFiles.clean(rel,true);}catch(IOException e){return err(403,"Outside the folder");}
  for(String part:rel.split("/"))if(part.startsWith(".")||hiddenName(part))return err(403,"Not served");
  try{ProjectFiles.Entry e=rel.isEmpty()?null:fs.stat(rel);boolean folder=rel.isEmpty()||e!=null&&e.folder;
   if(folder){String index=ProjectFiles.child(rel,"index.html");if(fs.exists(index))return ok(index);return listing(rel);}
   if(e==null)return err(404,"Not found: /"+rel);if(e.size>20_000_000)return err(413,"File too large");return ok(rel);}
  catch(IOException ex){return err(500,"Could not read: "+ex.getMessage());}}
 private Object[] ok(String rel)throws IOException{return new Object[]{200,type(rel),fs.readBytes(rel,20_000_000)};}
 private Object[] listing(String rel)throws IOException{StringBuilder b=new StringBuilder("<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width'><title>/"+esc(rel)+"</title><h3>/"+esc(rel)+"</h3><ul>");
  if(!rel.isEmpty())b.append("<li><a href='/").append(esc(ProjectFiles.parent(rel))).append("'>..</a>");
  for(ProjectFiles.Entry e:fs.list(rel)){if(e.name.startsWith(".")||hiddenName(e.name))continue;b.append("<li><a href='/").append(esc(e.path)).append(e.folder?"/":"").append("'>").append(esc(e.name)).append(e.folder?"/":"").append("</a>");}
  return new Object[]{200,"text/html; charset=utf-8",bytes(b.append("</ul>").toString())};}
 private static boolean hiddenName(String n){String l=n.toLowerCase(Locale.ROOT);return l.endsWith(".jks")||l.endsWith(".keystore")||l.endsWith(".pem")||l.endsWith(".key")||l.equals("local.properties")||l.startsWith(".env");}
 private static Object[] err(int code,String msg){return new Object[]{code,"text/plain; charset=utf-8",bytes(msg)};}
 static String type(String name){String n=name.toLowerCase(Locale.ROOT);int d=n.lastIndexOf('.');switch(d<0?"":n.substring(d+1)){
  case "html":case "htm":return "text/html; charset=utf-8";case "css":return "text/css; charset=utf-8";case "js":case "mjs":return "text/javascript; charset=utf-8";case "json":return "application/json";
  case "svg":return "image/svg+xml";case "png":return "image/png";case "jpg":case "jpeg":return "image/jpeg";case "gif":return "image/gif";case "webp":return "image/webp";case "ico":return "image/x-icon";
  case "wasm":return "application/wasm";case "txt":case "md":return "text/plain; charset=utf-8";case "xml":return "application/xml";case "woff2":return "font/woff2";default:return "application/octet-stream";}}
 private static void send(OutputStream out,int code,String type,byte[] body,boolean withBody)throws IOException{String reason=code==200?"OK":code==404?"Not Found":code==403?"Forbidden":code==405?"Method Not Allowed":code==413?"Payload Too Large":code==400?"Bad Request":"Error";
  out.write(("HTTP/1.1 "+code+" "+reason+"\r\nContent-Type: "+type+"\r\nContent-Length: "+body.length+"\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));if(withBody)out.write(body);out.flush();}
 private static String readLine(InputStream in)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();int c;while((c=in.read())!=-1){if(c=='\n')break;if(c!='\r')b.write(c);if(b.size()>8192)throw new IOException("Line too long");}return c==-1&&b.size()==0?null:b.toString("UTF-8");}
 private static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
 private static String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("'","&#39;");}
 @Override public void close(){open=false;try{server.close();}catch(IOException ignored){}pool.shutdownNow();}
}
