package dev.vision.mobile;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * The QR / link a worker shows so a master can add it: {@code privatelm://worker?host=&port=&name=&ram=&bw=&id=}, the same
 * form PrivateLM 1.0.7 writes and reads (lib/services/cluster at tag 1.0.7-cluster). Only a private Wi-Fi address and a valid
 * port are accepted; the text is parsed, never evaluated. Android-free.
 */
final class ClusterPairing {
 private ClusterPairing(){}
 static final class Worker{final String host,name,id;final int port;final double ramGb,bwGbps;
  Worker(String host,int port,String name,double ramGb,double bwGbps,String id){this.host=host;this.port=port;this.name=name;this.ramGb=ramGb;this.bwGbps=bwGbps;this.id=id;}
  String hostPort(){return host+":"+port;}}

 static String link(Worker w){return "privatelm://worker?host="+w.host+"&port="+w.port+"&name="+enc(w.name)+"&ram="+num(w.ramGb)+"&bw="+num(w.bwGbps)+"&id="+enc(w.id);}
 private static String enc(String s){try{return URLEncoder.encode(s==null?"":s,"UTF-8");}catch(java.io.UnsupportedEncodingException e){return "";}}
 private static String num(double d){return String.format(Locale.ROOT,"%.2f",d);}

 static Worker parse(String text)throws IOException{
  if(text==null||text.length()>600)throw new IOException("Not a worker code");
  URI u;try{u=new URI(text.trim());}catch(java.net.URISyntaxException e){throw new IOException("Not a worker code");}
  if(!"privatelm".equals(u.getScheme())||!"worker".equals(u.getHost()))throw new IOException("Not a PrivateLM worker code");
  Map<String,String> q=new HashMap<>();String raw=u.getRawQuery();if(raw==null)throw new IOException("The code has no address");
  for(String kv:raw.split("&")){int i=kv.indexOf('=');if(i>0)try{q.put(kv.substring(0,i),java.net.URLDecoder.decode(kv.substring(i+1),"UTF-8"));}catch(java.io.UnsupportedEncodingException|IllegalArgumentException e){throw new IOException("The code is damaged");}}
  String host=q.get("host");if(!LanProvider.privateAddress(host))throw new IOException("The worker must be on your private Wi-Fi (10.x, 172.16-31.x, 192.168.x)");
  int port;try{port=Integer.parseInt(q.getOrDefault("port",""));}catch(NumberFormatException e){throw new IOException("The code has no valid port");}if(port<1||port>65535)throw new IOException("The code has no valid port");
  String name=clean(q.get("name"),40);String id=clean(q.get("id"),64);
  return new Worker(host,port,name.isEmpty()?host:name,positive(q.get("ram")),positive(q.get("bw")),id);}
 private static String clean(String s,int max){if(s==null)return "";StringBuilder b=new StringBuilder();for(char c:s.toCharArray()){if(b.length()>=max)break;if(c>=32&&c!=127)b.append(c);}return b.toString().trim();}
 private static double positive(String s){try{double d=Double.parseDouble(s);return d>0&&d<4096&&!Double.isNaN(d)?d:0;}catch(RuntimeException e){return 0;}}
}
