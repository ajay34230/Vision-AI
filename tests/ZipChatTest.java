package dev.vision.mobile;
import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;import java.util.zip.*;
/** Owner report: "Do it support zip" got an invented answer, and the Team searched for the instruction's example text. */
public class ZipChatTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 static byte[] zip(String[]... entries)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(b)){for(String[] e:entries){z.putNextEntry(new ZipEntry(e[0]));z.write(e[1].getBytes(StandardCharsets.UTF_8));z.closeEntry();}}return b.toByteArray();}
 public static void main(String[] a)throws Exception{
  byte[] z=zip(new String[]{"BusFleet/README.md","# BusFleet\n"},new String[]{"BusFleet/app/Fleet.kt","class Fleet\n"},new String[]{"BusFleet/logo.png","\u0000\u0001binary"});
  ok(ChatAttachments.isZip("x.zip",new byte[0])&&ChatAttachments.isZip("upload",z)&&!ChatAttachments.isZip("a.txt","hi".getBytes()),"ZIP recognised by name or content");
  ChatAttachments.File f=ChatAttachments.fromZip("BusFleet.zip",z,8000);
  ok(f.name.equals("BusFleet.zip")&&f.text.contains("2 text files")&&f.text.contains("- app/Fleet.kt")&&f.text.contains("--- README.md ---\n# BusFleet")&&f.text.contains("Contents of all files"),"listing and contents of the text files");
  ok(f.text.contains("binary or unsafe entries skipped")&&!f.text.contains("logo.png ---"),"binary entries skipped");
  StringBuilder big=new StringBuilder();for(int i=0;i<3000;i++)big.append("line ").append(i).append('\n');
  ChatAttachments.File cut=ChatAttachments.fromZip("p.zip",zip(new String[]{"small.txt","tiny\n"},new String[]{"big.txt",big.toString()}),4000);
  ok(cut.text.length()<=4000&&cut.text.contains("--- small.txt ---")&&!cut.text.contains("--- big.txt ---")&&cut.text.contains("1 larger file is not included")&&cut.text.contains("- big.txt"),"fits the on-device budget: small files first, the rest listed");
  try{ChatAttachments.fromZip("evil.zip",zip(new String[]{"../../etc/x","x"}),8000);ok(false,"traversal refused");}catch(IOException e){ok(true,"traversal refused: "+e.getMessage());}
  try{ChatAttachments.fromZip("img.zip",zip(new String[]{"a.png","\u0000\u0000"}),8000);ok(false,"no text");}catch(IOException e){ok(e.getMessage().contains("no text or code files"),"ZIP without text files explained");}
  try{ChatAttachments.fromZip("x.zip",z,100);ok(false,"no room");}catch(IOException e){ok(e.getMessage().contains("No room"),"no room left explained");}
  ok(ChatPrompt.SYSTEM.contains("never claim to have opened")&&ChatPrompt.SYSTEM.contains("Attach a file"),"chat is told what it can see and how files get in");
  // placeholder lookups
  ok(WebResearch.requests("WEB: search words\nFETCH: https://exact.page/address").isEmpty(),"copied example lookups ignored");
  ok(WebResearch.requests("WEB: <what to search for>\nWEB: kotlin sumOf").size()==1,"angle-bracket placeholders ignored, real query kept");
  ok(!WebResearch.HINT.contains("exact.page")&&!WebResearch.HINT.contains("search words"),"instruction has no copyable example values");
  List<String[]> r=WebResearch.relevant(Arrays.asList(new String[]{"WEB","word search puzzles"},new String[]{"WEB","Kotlin sealed class"},new String[]{"FETCH","https://example.com"}),"Build a Kotlin app with a sealed class for results");
  ok(r.size()==1&&r.get(0)[1].equals("Kotlin sealed class"),"Team lookups must be about the task");
  System.out.println(failed==0?"ZipChatTest: all passed":"ZipChatTest: "+failed+" FAILED");if(failed>0)System.exit(1);}
}
