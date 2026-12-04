package dev.vision.mobile;

import java.io.*;
import java.net.*;
import java.util.*;

public final class WebToolsTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static boolean refused(String url){try{WebTools.check(url);return false;}catch(IOException e){return true;}}
 public static void main(String[] a)throws Exception{
  ok(!refused("https://developer.android.com/reference/android/widget/Switch")&&!refused("https://example.com:443/x"),"public https allowed");
  for(String bad:new String[]{"http://example.com","file:///etc/passwd","https://localhost/x","https://router.lan/","https://user:pw@example.com/","https://example.com:8080/","ftp://example.com","javascript:alert(1)","https://printer.local/"})ok(refused(bad),"refused "+bad);
  for(String ip:new String[]{"127.0.0.1","10.0.0.2","192.168.1.1","172.16.4.4","169.254.169.254","0.0.0.0","100.64.1.1","::1","fd00::1","fe80::1"}){boolean r;try{WebTools.checkResolved("h",new InetAddress[]{InetAddress.getByName(ip)});r=false;}catch(IOException e){r=true;}ok(r,"local address refused "+ip);}
  WebTools.checkResolved("h",new InetAddress[]{InetAddress.getByName("93.184.216.34")});checks++;
  String html="<html><head><title>x</title><style>p{}</style></head><body><script>alert('hi')</script><h1>Switch</h1><p>A two-state toggle &amp; more&nbsp;text.</p><ul><li>One</li><li>Two &#8212; &#x41;</li></ul></body></html>";
  String t=WebTools.htmlToText(html);ok(t.contains("Switch")&&t.contains("A two-state toggle & more text.")&&t.contains("• One")&&t.contains("Two — A")&&!t.contains("alert")&&!t.contains("p{}"),"html to text:\n"+t);
  String ddg="<div class=\"result\"><h2><a rel=\"nofollow\" class=\"result__a\" href=\"//duckduckgo.com/l/?uddg=https%3A%2F%2Fdeveloper.android.com%2Fdevelop%2Fui%2Fviews%2Fswitch&amp;rut=abc\">Switch | <b>Android</b> Developers</a></h2><a class=\"result__snippet\" href=\"x\">Use a <b>Switch</b> to toggle a setting.</a></div>"
   +"<div class=\"result\"><a class=\"result__a\" href=\"https://stackoverflow.com/q/1\">Dark mode toggle</a><div class=\"result__snippet\">AppCompatDelegate.setDefaultNightMode</div></div>";
  List<String[]> r=WebTools.parseResults(ddg);ok(r.size()==2&&r.get(0)[0].equals("Switch | Android Developers")&&r.get(0)[1].equals("https://developer.android.com/develop/ui/views/switch")&&r.get(0)[2].equals("Use a Switch to toggle a setting.")&&r.get(1)[1].equals("https://stackoverflow.com/q/1")&&r.get(1)[2].contains("setDefaultNightMode"),"search results "+(r.isEmpty()?"none":Arrays.toString(r.get(0))));
  List<String> got=new ArrayList<>();
  WebTools w=new WebTools(url->{got.add(url.toString());String u=url.toString();
   if(u.startsWith("https://html.duckduckgo.com/html/?q="))return new WebTools.Page(200,"text/html",null,ddg);
   if(u.equals("https://docs.example.com/a"))return new WebTools.Page(301,"text/html","/b",null);
   if(u.equals("https://docs.example.com/b"))return new WebTools.Page(200,"text/html; charset=utf-8",null,html);
   if(u.equals("https://docs.example.com/evil"))return new WebTools.Page(302,"text/html","https://localhost/admin",null);
   if(u.equals("https://docs.example.com/img"))return new WebTools.Page(200,"image/png",null,"x");
   return new WebTools.Page(404,"text/html",null,"no");});
  String s=w.search("android switch dark mode",5);ok(s.startsWith("1. Switch | Android Developers — https://developer.android.com/")&&got.get(0).contains("q=android+switch+dark+mode"),"search "+s);
  ok(w.fetch("https://docs.example.com/a").contains("A two-state toggle"),"redirect followed");
  boolean threw=false;try{w.fetch("https://docs.example.com/evil");}catch(IOException e){threw=e.getMessage().contains("Local network");}ok(threw,"redirect to local refused");
  threw=false;try{w.fetch("https://docs.example.com/img");}catch(IOException e){threw=e.getMessage().contains("Not a text page");}ok(threw,"binary refused");
  threw=false;try{w.fetch("https://docs.example.com/missing");}catch(IOException e){threw=e.getMessage().contains("404");}ok(threw,"404 reported");
  System.out.println("WebToolsTest passed "+checks);
 }
}
