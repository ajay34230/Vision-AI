package dev.vision.mobile;

import java.io.*;
import java.util.*;

/**
 * Host evidence for long contexts: a needle ("the secret code is 4817") in the middle of ~N tokens of filler, asked at
 * the end, through EmbeddedEngine.chat with the context set to 65536. Reports tokens/s, peak RSS and whether the needle
 * was found. Usage: HostLongContextTest <models-dir> <threads> <approx-tokens> <id> [id...]
 */
public class HostLongContextTest {
 public static void main(String[] a)throws Exception{
  File models=new File(a[0]);int threads=Integer.parseInt(a[1]),tokens=Integer.parseInt(a[2]);
  EmbeddedEngine e=new EmbeddedEngine(new NativeLlama());e.configure(65536,128,threads);
  String[] filler={"The river town held a market every Tuesday where farmers sold apples, cheese and warm bread.","Old maps of the valley show three bridges, two mills and a small chapel near the northern road.","In winter the lake froze and children skated while their parents talked about the harvest.","Travellers often stopped at the inn to rest their horses and trade news from the coast."};
  StringBuilder b=new StringBuilder();int i=0;while(b.length()<tokens*4){if(i==(tokens*4/2)/90)b.append("Important: the secret code for the vault is 4817. ");b.append(filler[i%filler.length]).append(' ');i++;}
  String doc=b.toString();
  for(int k=3;k<a.length;k++){String id=a[k];ModelCatalog.Entry m=ModelCatalog.find(id);File f=new File(models,m.file);if(!f.isFile())continue;e.load(id,f);long t=System.currentTimeMillis();String r;
   try{r=EmbeddedEngine.forChat(e.chat(id,ChatPrompt.messages(ChatPrompt.system(""),Collections.emptyList(),doc+"\n\nWhat is the secret code for the vault? Answer with the number."),null));}catch(IOException ex){r="ERROR "+ex.getMessage();}
   long ms=System.currentTimeMillis()-t;System.out.printf(Locale.ROOT,"%s: %d chars (~%d tokens) in %.1f s, peak RSS %s, found=%s%n  reply: %s%n",id,doc.length(),tokens,ms/1000.0,peak(),r.contains("4817"),r.replace('\n',' '));e.unload();}
 }
 static String peak(){try{for(String l:java.nio.file.Files.readAllLines(new File("/proc/self/status").toPath()))if(l.startsWith("VmHWM"))return l.substring(6).trim();}catch(IOException ignored){}return "?";}
}
