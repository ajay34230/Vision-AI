package dev.vision.mobile;
import java.io.*;import java.net.URL;import java.nio.file.*;import java.util.*;
/** Internet chat for on-device models: search decided by the app, relevant passages, grounded question, honest failures. */
public class WebChatLocalTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 static final String PAGE="<html><nav><a href=\"/\">Home</a> <a href=\"/about\">About</a></nav><p>Accept cookies to continue browsing this website today.</p>"
  +"<p>The Solar System has eight planets that orbit the Sun in nearly circular paths, from Mercury outwards to Neptune.</p>"
  +"<p>Jupiter is the largest planet in the Solar System, more than eleven times the diameter of Earth and a gas giant.</p>"
  +"<p>Saturn is famous for its rings, which are made mostly of ice particles with some rocky debris and dust.</p></html>";
 public static void main(String[] a)throws Exception{
  // When to search
  ok(WebResearch.autoQuery("hi")==null&&WebResearch.autoQuery("thank you!")==null,"no search for small talk");
  ok(WebResearch.autoQuery("Write a Python function to sort a list")==null&&WebResearch.autoQuery("```\ncode\n```")==null,"no search for writing or code");
  ok("What is the largest planet in the solar system".equals(WebResearch.autoQuery("What is the largest planet in the solar system?")),"fact question searched as typed: "+WebResearch.autoQuery("What is the largest planet in the solar system?"));
  ok("who won the 2026 world cup".equals(WebResearch.autoQuery("Can you tell me who won the 2026 world cup?")),"polite prefix removed");
  ok(WebResearch.keywords("What is the largest planet?").equals(Arrays.asList("largest","planet")),"keywords");
  // Relevant passages, not menus
  String text=WebTools.htmlToText(PAGE),pass=WebResearch.passages(text,"largest planet in the solar system",400);
  ok(pass.contains("Jupiter is the largest planet")&&!pass.contains("Accept cookies")&&!pass.contains("Home"),"passages keep the answer, drop menus and cookie notices: "+pass);
  ok(pass.indexOf("eight planets")<pass.indexOf("Jupiter")||!pass.contains("eight planets"),"passages stay in page order");
  ok(WebResearch.passages(text,"zebra",150).length()<=151&&!WebResearch.passages(text,"zebra",150).isEmpty(),"no match: first paragraphs within the limit");
  // DuckDuckGo human check → Wikipedia API fallback, then the article is read
  List<String> asked=new ArrayList<>();
  WebTools web=new WebTools(url->{asked.add(url.getHost()+url.getPath());
   if(url.getHost().equals("html.duckduckgo.com"))return new WebTools.Page(202,"text/html",null,"<html>anomaly</html>");
   if(url.getPath().equals("/w/api.php"))return new WebTools.Page(200,"application/json",null,"{\"query\":{\"search\":[{\"title\":\"Jupiter\",\"snippet\":\"<span>Jupiter</span> is the fifth planet\"}]}}");
   if(url.getPath().equals("/wiki/Jupiter"))return new WebTools.Page(200,"text/html",null,PAGE);
   return new WebTools.Page(404,"text/html",null,"");});
  WebResearch wr=new WebResearch(web,null,x->{},()->false);
  // Local first: a stable fact is answered by the model, no lookup before it
  ok(wr.localMessage("What is the largest planet in the solar system?",null,3000).equals("What is the largest planet in the solar system?")&&asked.isEmpty(),"local first: no lookup for a stable fact");
  String msg=wr.fallbackMessage("What is the largest planet in the solar system?",null,3000);
  ok(asked.contains("html.duckduckgo.com/html/")&&asked.contains("en.wikipedia.org/w/api.php")&&asked.contains("en.wikipedia.org/wiki/Jupiter"),"after an unsure local answer: falls back to Wikipedia and reads the article: "+asked);
  ok(msg.startsWith("Web search results:")&&msg.contains("Jupiter is the largest planet")&&msg.contains("Question: What is the largest planet in the solar system?")&&msg.indexOf("Jupiter is")<msg.indexOf("Question:"),"results come before the question");
  ok(wr.notice().isEmpty()&&wr.sourcesText().contains("https://en.wikipedia.org/wiki/Jupiter"),"sources listed, no failure notice");
  // Everything fails: question unchanged, honest notice
  WebResearch down=new WebResearch(new WebTools(url->{throw new IOException("no network");}),null,x->{},()->false);
  String plain=down.localMessage("What is the latest news about the largest planet?",null,3000);
  ok(plain.equals("What is the latest news about the largest planet?")&&down.fallbackMessage("What is the largest planet?",null,3000)==null,"failed lookups are not shown to the model");
  ok(down.notice().contains("Internet lookup didn't work")&&down.notice().contains("from the model alone"),"failure reported to the person: "+down.notice());
  // Small talk: no network at all
  List<String> none=new ArrayList<>();WebResearch quiet=new WebResearch(new WebTools(url->{none.add(url.toString());throw new IOException("x");}),null,x->{},()->false);
  ok(quiet.localMessage("hi","hi",3000).equals("hi")&&none.isEmpty()&&quiet.notice().isEmpty(),"greeting sends no request");
  // Wiring
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")));
  ok(ui.contains("wr.localMessage(user,typed,3000)")&&ui.contains("WebResearch.unsure(r0)")&&ui.contains("String note=wr.notice();"),"on-device chat uses the grounded path");
  if(failed>0)System.exit(1);
 }
}
