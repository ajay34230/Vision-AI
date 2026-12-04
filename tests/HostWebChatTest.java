package dev.vision.mobile;

import java.io.*;
import java.util.*;

/**
 * Host evidence for Chat with internet on, using real local models and a fake web (fixed search results and pages whose
 * facts a model cannot know, so a right answer must come from the results). "old" replays 0.17.3 (the model is asked to
 * reply with WEB: lines, the app then searches); "new" is the app-decided search with the question grounded in passages.
 * Usage: HostWebChatTest <models-dir> <threads> <new|old> <id> [id...]
 */
public class HostWebChatTest {
 static final String[][] CASES={
  {"Who won the 2026 Kestrel Cup final?","kestrel cup 2026","aurora",
   "<nav>Home | Sports | News | Sign in</nav><p>Subscribe to our newsletter for daily updates and offers.</p><p>The 2026 Kestrel Cup final was played on 12 July 2026 in Lisbon in front of 48,000 fans.</p><p>Team Aurora won the 2026 Kestrel Cup, beating Team Nova 3–1 in the final, with two goals from captain Ines Ribeiro.</p><p>Related: tickets, schedules and more from our partners.</p>"},
  {"What is the price of the Lumo X2 phone?","lumo x2 price","499",
   "<nav>Shop | Deals | Cart</nav><p>Cookies help us deliver our services. By using them you agree.</p><p>The Lumo X2 launched in November 2026 with a 6.4-inch screen and a 5,000 mAh battery.</p><p>Price: the Lumo X2 costs $499 for the 128 GB model and $579 for 256 GB.</p>"},
  {"How tall is the Veridian Tower in Oslo?","veridian tower height","312",
   "<p>Menu</p><p>The Veridian Tower is a mixed-use skyscraper in Oslo completed in 2025.</p><p>At 312 metres, the Veridian Tower is the tallest building in Norway, with 78 floors of offices and apartments.</p><p>Photo gallery and visitor information below.</p>"},
 };
 static final EmbeddedEngine ENGINE=new EmbeddedEngine(new NativeLlama());
 public static void main(String[] a)throws Exception{
  File models=new File(a[0]);int threads=Integer.parseInt(a[1]);boolean old=a[2].equals("old");ENGINE.configure(4096,512,threads);
  int pass=0,total=0;StringBuilder table=new StringBuilder("| Model | Correct from web | Seconds |\n|---|---|---|\n");
  for(int i=3;i<a.length;i++){String id=a[i];ModelCatalog.Entry e=ModelCatalog.find(id);File f=new File(models,e.file);if(!f.isFile())continue;
   ENGINE.load(id,f);long t0=System.currentTimeMillis();int ok=0;
   for(String[] c:CASES){WebResearch wr=new WebResearch(web(c),null,x->{},()->false);String r;
    try{r=old?oldPath(id,c[0],wr):newPath(id,c[0],wr);}catch(IOException ex){r="ERROR "+ex.getMessage();}
    boolean good=r.toLowerCase(Locale.ROOT).contains(c[2])&&WebResearch.requests(r).isEmpty();if(good)ok++;
    System.out.println("=== "+id+" | "+c[0]+" | "+(good?"OK":"WRONG")+"\n"+r.trim()+"\n");}
   pass+=ok;total+=CASES.length;table.append("| ").append(id).append(" | ").append(ok).append("/").append(CASES.length).append(" | ").append((System.currentTimeMillis()-t0)/1000).append(" |\n");ENGINE.unload();}
  System.out.println(table);System.out.println("TOTAL "+pass+"/"+total);
 }
 /** Search page with the fixture as the first result; the page itself. */
 static WebTools web(String[] c){return new WebTools(url->{String s=url.toString();
  if(url.getHost().equals("html.duckduckgo.com"))return new WebTools.Page(200,"text/html",null,"<a class=\"result__a\" href=\"https://news.example.org/a\">"+c[0]+"</a><a class=\"result__snippet\">Latest coverage.</a>");
  if(s.startsWith("https://news.example.org/a"))return new WebTools.Page(200,"text/html",null,"<html><body>"+c[3]+"</body></html>");
  return new WebTools.Page(404,"text/html",null,"");});}
 static String newPath(String id,String q,WebResearch wr)throws IOException{String msg=wr.localMessage(q,q,3000);return EmbeddedEngine.forChat(ENGINE.chat(id,ChatPrompt.messages(ChatPrompt.system(""),Collections.emptyList(),msg),null));}
 /** 0.17.3: question + WEB: hint; if the model only asked for lookups, search and ask again with the results appended. */
 static String oldPath(String id,String q,WebResearch wr)throws IOException{String r=EmbeddedEngine.forChat(ENGINE.chat(id,ChatPrompt.messages(ChatPrompt.system(""),Collections.emptyList(),q+"\n\n"+WebResearch.HINT),null));
  if(WebResearch.onlyRequests(r)){String found=wr.lookUp(WebResearch.requests(r),2500);r=EmbeddedEngine.forChat(ENGINE.chat(id,ChatPrompt.messages(ChatPrompt.system(""),Collections.emptyList(),q+"\n\n"+WebResearch.results(found)),null));}return r;}
}
