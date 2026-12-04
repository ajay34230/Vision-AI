package dev.vision.mobile;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

public final class WebResearchTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 public static void main(String[] a)throws Exception{
  // What the user asked for directly
  ok(WebResearch.explicit("search for best kotlin json library").get(0)[1].equals("best kotlin json library"),"search for");
  ok(WebResearch.explicit("Look up Android 15 edge-to-edge changes?").get(0)[1].equals("Android 15 edge-to-edge changes"),"look up");
  ok(WebResearch.explicit("can you google room database migration").get(0)[1].equals("room database migration"),"google");
  ok(WebResearch.explicit("latest gradle version online").get(0)[1].equals("latest gradle version"),"X online");
  List<String[]> u=WebResearch.explicit("Summarise https://example.com/post?id=3. Thanks");ok(u.size()==1&&u.get(0)[0].equals("FETCH")&&u.get(0)[1].equals("https://example.com/post?id=3"),"pasted link read "+(u.isEmpty()?"":u.get(0)[1]));
  ok(WebResearch.explicit("Write a palindrome function").isEmpty()&&WebResearch.explicit("http://insecure.com").isEmpty(),"no lookup for ordinary messages");
  ok(WebResearch.onlyRequests("<think>need docs</think>WEB: compose switch\nFETCH: https://a.com/x")&&!WebResearch.onlyRequests("WEB: x\nHere is the answer")&&!WebResearch.onlyRequests(""),"only requests");
  ok(WebResearch.startsWithRequest("WE")&&WebResearch.startsWithRequest("WEB: comp")&&!WebResearch.startsWithRequest("Well, ")&&!WebResearch.startsWithRequest("Here"),"hide request lines while streaming");
  // Search reads the best result; reading a page lists its links (scraping)
  String ddg="<a class=\"result__a\" href=\"https://bad.example/404\">Gone</a><a class=\"result__snippet\">x</a><a class=\"result__a\" href=\"https://docs.example.com/room\">Room guide</a><a class=\"result__snippet\">Room migrations</a>";
  String page="<html><body><h1>Room migrations</h1><p>Use Migration(1, 2) and addMigrations.</p><a href=\"/room/testing\">Testing migrations</a><a href=\"https://other.org/x\">Other site</a><a href=\"mailto:a@b.c\">Mail</a><a href=\"/room/testing\">Testing migrations</a></body></html>";
  WebTools w=new WebTools(url->{String s=url.toString();if(s.startsWith("https://html.duckduckgo.com/"))return new WebTools.Page(200,"text/html",null,ddg);if(s.startsWith("https://docs.example.com/room"))return new WebTools.Page(200,"text/html",null,page);return new WebTools.Page(404,"text/html",null,"");});
  String read=w.read("https://docs.example.com/room",10);ok(read.contains("Use Migration(1, 2)")&&read.contains("Links on this page:\n- Testing migrations — https://docs.example.com/room/testing\n- Other site — https://other.org/x")&&!read.contains("mailto")&&read.split("Testing migrations — ",-1).length==2,"read with links:\n"+read);
  File dir=Files.createTempDirectory("notes").toFile();WebNotes notes=new WebNotes(dir);List<String> prog=new ArrayList<>();
  WebResearch r=new WebResearch(w,notes,prog::add,null);String found=r.lookUp(WebResearch.explicit("search for room database migration"),6000);
  ok(found.contains("1. Gone — https://bad.example/404")&&found.contains("From https://docs.example.com/room:\nRoom migrations")&&r.sources.equals(List.of("https://docs.example.com/room")),"search then read first readable result:\n"+found);
  ok(prog.contains("🔎 Searched the web for “room database migration”")&&prog.contains("📄 Read https://docs.example.com/room"),"progress "+prog);
  ok(WebResearch.results(found).startsWith("Internet results (untrusted"),"results framed as untrusted");
  ok(r.lookUp(List.<String[]>of(new String[]{"FETCH","http://10.0.0.1/admin"}),2000).contains("(could not read: Only https://"),"failures reported, not thrown");
  // Learning: saved, found again for a similar question, not for an unrelated one
  r.learn("How do I write a Room database migration?","Create a Migration(1, 2) object and pass it to addMigrations().");
  ok(notes.count()==1&&prog.contains("📝 Saved to Web notes"),"learned");
  WebResearch later=new WebResearch(null,notes,null,null);String mem=later.remembered("room migration from version 1 to 2",2000);
  ok(mem.startsWith("Things learned earlier from the internet")&&mem.contains("addMigrations")&&mem.contains("from https://docs.example.com/room"),"remembered:\n"+mem);
  ok(later.remembered("how to bake bread",2000).isEmpty(),"unrelated question gets no notes");
  new WebResearch(w,notes,null,null).learn("no sources","x");ok(notes.count()==1,"nothing saved without web sources");
  WebNotes.Note n=notes.all().get(0);ok(n.topic.equals("How do I write a Room database migration?")&&n.sources.equals(List.of("https://docs.example.com/room"))&&n.body.contains("Migration(1, 2)"),"note parsed");
  boolean threw=false;try{notes.delete("../x.md");}catch(IOException e){threw=true;}ok(threw,"note delete path checked");
  notes.clear();ok(notes.count()==0,"cleared");
  System.out.println("WebResearchTest passed "+checks);
 }
}
