package dev.vision.mobile;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/**
 * Internet access for the agent, used only when the owner turns it on: a web search (DuckDuckGo's HTML page, free and
 * keyless) and reading a page as plain text. HTTPS only; addresses on this phone or its local network are refused, so a
 * model cannot reach the router or other devices; redirects are re-checked; responses are size-limited. What comes back
 * is untrusted reference text for the model, never instructions and never executed. Android-free.
 */
final class WebTools {
 static final int MAX_BYTES=1_500_000,MAX_TEXT=20_000;
 /** Network access, replaceable in tests. */
 interface Http{Page get(URL url)throws IOException;}
 static final class Page{final int code;final String type,location,body;Page(int code,String type,String location,String body){this.code=code;this.type=type==null?"":type;this.location=location;this.body=body==null?"":body;}}
 private final Http http;
 WebTools(Http http){this.http=http==null?WebTools::fetchReal:http;}

 /** HTTPS address with a public host; the host is resolved and private, loopback and link-local addresses are refused. */
 static URL check(String value)throws IOException{URI u;try{u=new URI(value.trim());}catch(URISyntaxException e){throw new IOException("Not a web address: "+value);}
  if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getRawUserInfo()!=null)throw new IOException("Only https:// web addresses can be opened: "+value);
  if(u.getPort()!=-1&&u.getPort()!=443)throw new IOException("Only the standard https port is allowed: "+value);
  String h=u.getHost().toLowerCase(Locale.ROOT);if(h.equals("localhost")||h.endsWith(".local")||h.endsWith(".internal")||h.endsWith(".lan")||h.endsWith(".home.arpa"))throw new IOException("Local network addresses are not allowed: "+h);
  return u.toURL();}
 static void checkResolved(String host,InetAddress[] all)throws IOException{for(InetAddress a:all)if(a.isLoopbackAddress()||a.isSiteLocalAddress()||a.isLinkLocalAddress()||a.isAnyLocalAddress()||a.isMulticastAddress()||isUniqueLocal(a)||isCarrierNat(a))throw new IOException("Local network addresses are not allowed: "+host);}
 private static boolean isUniqueLocal(InetAddress a){byte[] b=a.getAddress();return b.length==16&&(b[0]&0xfe)==0xfc;}
 private static boolean isCarrierNat(InetAddress a){byte[] b=a.getAddress();return b.length==4&&(b[0]&0xff)==100&&(b[1]&0xc0)==64;}

 /** Reads a page as plain text (HTML is reduced to its text), following up to 3 checked redirects. */
 String fetch(String address)throws IOException{Object[] g=load(address);Page p=(Page)g[1];return cut(textOf(p).trim(),MAX_TEXT);}
 /** Scrapes a page: its text plus up to {@code maxLinks} links (same site first) the model may open next. */
 String read(String address,int maxLinks)throws IOException{Object[] g=load(address);Page p=(Page)g[1];String text=cut(textOf(p).trim(),MAX_TEXT);if(maxLinks<=0||!isHtml(p))return text;
  List<String[]> l=links(p.body,(URL)g[0],maxLinks);if(l.isEmpty())return text;StringBuilder b=new StringBuilder(text).append("\n\nLinks on this page:\n");for(String[] x:l)b.append("- ").append(x[0]).append(" — ").append(x[1]).append('\n');return b.toString().trim();}
 private Object[] load(String address)throws IOException{URL url=check(address);for(int hop=0;hop<4;hop++){Page p=http.get(url);
   if(p.code>=300&&p.code<400&&p.location!=null){if(hop==3)throw new IOException("Too many redirects");url=check(new URL(url,p.location).toString());continue;}
   if(p.code<200||p.code>=300)throw new IOException("The page answered "+p.code+": "+url);
   String t=p.type.toLowerCase(Locale.ROOT);if(!(t.isEmpty()||t.startsWith("text/")||t.contains("json")||t.contains("xml")||t.contains("javascript")))throw new IOException("Not a text page ("+p.type+"): "+url);
   return new Object[]{url,p};}
  throw new IOException("Too many redirects");}
 private static boolean isHtml(Page p){return p.type.toLowerCase(Locale.ROOT).contains("html")||p.body.trim().startsWith("<");}
 private static String textOf(Page p){return isHtml(p)?htmlToText(p.body):p.body;}
 private static final Pattern ANCHOR=Pattern.compile("(?is)<a\\s[^>]*href\\s*=\\s*[\"']([^\"'#]+)[^\"']*[\"'][^>]*>(.*?)</a>");
 /** {text, absolute https url} for links on a page; same-site links first, no duplicates, no scripts or mail links. */
 static List<String[]> links(String html,URL base,int max){List<String[]> same=new ArrayList<>(),other=new ArrayList<>();Set<String> seen=new HashSet<>();Matcher m=ANCHOR.matcher(html==null?"":html);
  while(m.find()){String href=decode(m.group(1)).trim(),text=htmlToText(m.group(2)).replaceAll("\\s+"," ").trim();if(text.isEmpty()||text.length()>120||href.startsWith("javascript:")||href.startsWith("mailto:"))continue;
   try{URL u=new URL(base,href);if(!"https".equals(u.getProtocol()))continue;String s=u.toString();if(!seen.add(s)||s.equals(base.toString()))continue;(u.getHost().equalsIgnoreCase(base.getHost())?same:other).add(new String[]{text,s});}catch(MalformedURLException e){}}
  List<String[]> out=new ArrayList<>(same);out.addAll(other);return out.subList(0,Math.min(max,out.size()));}
 /** Search results as {title, url, snippet}. */
 List<String[]> results(String query)throws IOException{String q=query==null?"":query.trim();if(q.isEmpty()||q.length()>300)throw new IOException("Search for 1–300 characters");
  Page p=http.get(new URL("https://html.duckduckgo.com/html/?q="+URLEncoder.encode(q,"UTF-8")));if(p.code!=200)throw new IOException("Web search answered "+p.code);
  List<String[]> r=parseResults(p.body);if(r.isEmpty())throw new IOException(p.body.contains("anomaly")||p.body.contains("captcha")?"Web search is asking for a human check; try again later":"No web results for: "+q);return r;}
 /**
  * DuckDuckGo first; when it fails (no results, an error, or a human check) Wikipedia's official search API, which is free
  * and keyless. Both failing is reported with both reasons.
  */
 List<String[]> searchAny(String query)throws IOException{try{return results(query);}catch(IOException ddg){List<String[]> w;try{w=wikipedia(query);}catch(IOException wiki){throw new IOException(ddg.getMessage()+"; Wikipedia: "+wiki.getMessage());}if(w.isEmpty())throw ddg;return w;}}
 /** Wikipedia (English) search results as {title, article url, snippet}. */
 List<String[]> wikipedia(String query)throws IOException{String q=query==null?"":query.trim();if(q.isEmpty()||q.length()>300)throw new IOException("Search for 1–300 characters");
  Page p=http.get(new URL("https://en.wikipedia.org/w/api.php?action=query&list=search&format=json&utf8=1&srlimit=4&srsearch="+URLEncoder.encode(q,"UTF-8")));if(p.code!=200)throw new IOException("answered "+p.code);
  List<String[]> out=new ArrayList<>();for(Object hit:Json.arr(Json.obj(Json.parse(p.body),"query"),"search")){String title=Json.str(hit,"title");if(title.isEmpty())continue;
   out.add(new String[]{title+" — Wikipedia","https://en.wikipedia.org/wiki/"+URLEncoder.encode(title.replace(' ','_'),"UTF-8"),htmlToText(Json.str(hit,"snippet"))});}
  return out;}
 /** Up to {@code n} results as "title — url\nsnippet". */
 String search(String query,int n)throws IOException{return format(results(query),n);}
 static String format(List<String[]> r,int n){
  StringBuilder b=new StringBuilder();for(int i=0;i<Math.min(n,r.size());i++)b.append(i+1).append(". ").append(r.get(i)[0]).append(" — ").append(r.get(i)[1]).append('\n').append(r.get(i)[2].isEmpty()?"":r.get(i)[2]+"\n");return b.toString().trim();}
 private static final Pattern RESULT=Pattern.compile("<a[^>]*class=\"[^\"]*result__a[^\"]*\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>(.*?)(?=<a[^>]*class=\"[^\"]*result__a|\\z)",Pattern.DOTALL),
  SNIPPET=Pattern.compile("class=\"[^\"]*result__snippet[^\"]*\"[^>]*>(.*?)</(?:a|td|div)>",Pattern.DOTALL);
 /** {title, url, snippet} from DuckDuckGo's HTML results; redirect links are unwrapped to the real address. */
 static List<String[]> parseResults(String html){List<String[]> out=new ArrayList<>();Matcher m=RESULT.matcher(html==null?"":html);
  while(m.find()&&out.size()<10){String href=decode(m.group(1)),url=href;int at=href.indexOf("uddg=");if(at>=0){String v=href.substring(at+5);int amp=v.indexOf('&');if(amp>=0)v=v.substring(0,amp);try{url=URLDecoder.decode(v,"UTF-8");}catch(Exception e){continue;}}
   if(url.startsWith("//"))url="https:"+url;if(!url.startsWith("http")||url.contains("duckduckgo.com/y.js"))continue;Matcher s=SNIPPET.matcher(m.group(3));out.add(new String[]{htmlToText(m.group(2)).trim(),url,s.find()?htmlToText(s.group(1)).trim():""});}
  return out;}

 static String htmlToText(String html){String s=html.replaceAll("(?is)<(script|style|noscript|svg|head)[^>]*>.*?</\\1>"," ").replaceAll("(?is)<!--.*?-->"," ");
  s=s.replaceAll("(?i)<br\\s*/?>","\n").replaceAll("(?i)</(p|div|li|h[1-6]|tr|pre|section|article)>","\n").replaceAll("(?i)<li[^>]*>","• ").replaceAll("(?s)<[^>]+>"," ");
  s=decode(s);s=s.replaceAll("[ \\t\\x0B\\f\\r]+"," ").replaceAll(" *\n *","\n").replaceAll("\n{3,}","\n\n");return s.trim();}
 private static String decode(String s){s=s.replace("&nbsp;"," ").replace("&lt;","<").replace("&gt;",">").replace("&quot;","\"").replace("&#39;","'").replace("&#x27;","'").replace("&#x2F;","/");
  Matcher m=Pattern.compile("&#(x?)([0-9a-fA-F]{1,6});").matcher(s);StringBuffer b=new StringBuffer();while(m.find()){int c;try{c=Integer.parseInt(m.group(2),m.group(1).isEmpty()?10:16);}catch(NumberFormatException e){c='?';}m.appendReplacement(b,Matcher.quoteReplacement(Character.isValidCodePoint(c)?new String(Character.toChars(c)):"?"));}m.appendTail(b);return b.toString().replace("&amp;","&");}
 private static String cut(String s,int n){return s.length()<=n?s:s.substring(0,n)+"\n… (page shortened)";}

 /** Real network: no automatic redirects (each hop is re-checked), DNS checked against local ranges, size and time limits. */
 static Page fetchReal(URL url)throws IOException{checkResolved(url.getHost(),InetAddress.getAllByName(url.getHost()));HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(20000);
  c.setRequestProperty("User-Agent","Mozilla/5.0 (Android) VisionAgent");c.setRequestProperty("Accept","text/html,text/plain,application/json;q=0.9,*/*;q=0.5");
  try{int code=c.getResponseCode();String type=c.getContentType(),loc=c.getHeaderField("Location");if(code>=300&&code<400)return new Page(code,type,loc,"");InputStream in=code>=400?c.getErrorStream():c.getInputStream();if(in==null)return new Page(code,type,null,"");
   try(InputStream s=in;ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=s.read(buf))!=-1){if(o.size()+n>MAX_BYTES){o.write(buf,0,MAX_BYTES-o.size());break;}o.write(buf,0,n);}return new Page(code,type,null,new String(o.toByteArray(),StandardCharsets.UTF_8));}}
  finally{c.disconnect();}}
}
