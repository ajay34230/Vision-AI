package dev.vision.mobile;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.nio.file.*;import java.util.*;
/** Owner report: chat answered "can you read my internal folders?" with invented abilities, and looked things up online first. */
public class ChatFoldersTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 public static void main(String[] a)throws Exception{
  ok(ChatFolders.asksForFiles("Can you read my my internal folders?"),"the owner's question is a file request");
  ok(ChatFolders.asksForFiles("Okay then in internet memory read bus folder files")&&"bus".equals(ChatFolders.folderHint("Okay then in internet memory read bus folder files")),"\"read bus folder files\" names the bus folder");
  ok(!ChatFolders.asksForFiles("write a python file that sorts a list")&&!ChatFolders.asksForFiles("explain how files work in linux")&&!ChatFolders.asksForFiles("hello"),"general coding and questions about files stay normal chat");
  ok(ChatFolders.isTask("Read START_HERE.txt in the BusFleet project and start B00-01")&&!ChatFolders.isTask("what is in my bus folder?"),"a task goes to the folder agent, a question gets an answer");
  ok("BusFleet".equals(ChatFolders.folderHint("what is in the folder called BusFleet Pro")),"folder called X");
  List<String[]> ch=Arrays.asList(new String[]{"","Vision project: Notes"},new String[]{"f1","Downloads"},new String[]{"f2","BusFleet Pro"});
  ok(ChatFolders.match(ch,"bus")==2&&ChatFolders.match(ch,"downloads")==1&&ChatFolders.match(ch,"photos")<0&&ChatFolders.match(ch,null)<0,"the named folder is found among added folders; unknown names ask");

  File root=Files.createTempDirectory("bus").toFile();ProjectFiles.Local fs=new ProjectFiles.Local(root,"Bus");
  fs.write("README.md","# Bus depot\nStart with docs/plan.md\n");fs.write("docs/plan.md","Phase 1: list the buses\n");fs.write("app/src/deep/nested/Route.kt","class Route(val stops: Int) // timetable logic\n");
  fs.write(".env","API_KEY=secret123\n");fs.write("keys/release.jks","notakey");fs.write("big/log.txt","x".repeat(50_000));
  String snap=ChatFolders.snapshot(fs,"Bus","where is the timetable logic?",6000);
  ok(snap.contains("app/src/deep/nested/Route.kt")&&snap.contains("timetable logic"),"files in folders inside folders are found and searched");
  ok(!snap.contains("secret123")&&!snap.contains(".env")&&!snap.contains("release.jks"),"hidden and key files are never shown to the model");
  ok(snap.length()<=6200&&snap.indexOf("--- app/src/deep/nested/Route.kt ---")>=0&&snap.indexOf("--- app/src/deep/nested/Route.kt ---")<snap.indexOf("--- README.md ---"),"within budget; the matching file comes first");

  ok(!WebResearch.fresh("What is the capital of France?")&&WebResearch.fresh("latest Android version")&&WebResearch.fresh("bitcoin price today"),"local first: only time-sensitive questions are searched before answering");
  ok(WebResearch.unsure("I'm not sure about that.")&&WebResearch.unsure("As of my last update, I don't know")&&!WebResearch.unsure("Paris is the capital of France."),"an unsure local answer can fall back to the internet");
  ok(ChatPrompt.SYSTEM.contains("never invent abilities")&&ChatPrompt.SYSTEM.contains("sub-folders")&&ChatPrompt.SYSTEM.contains("cannot run a terminal"),"chat is told the app's real abilities and limits");
  Map<String,String> sk=new LinkedHashMap<>();sk.put("image-prompts.md","Write optimised prompts for image generators");sk.put("kotlin.md","Kotlin style rules");
  ok(SkillStore.relevantContext(sk,sk.keySet(),3000,"Can you read my internal folders?").isEmpty()&&SkillStore.relevantContext(sk,sk.keySet(),3000,"improve this image prompt").contains("image-prompts"),"on-device chat only gets skills about the message");

  ok(ChatFolders.asksToHost("host the website locally")&&ChatFolders.asksToHost("Can you preview my site on this phone")&&!ChatFolders.asksToHost("what is web hosting?"),"hosting requests are recognised");
  fs.write("site/index.html","<h1>Depot</h1>");fs.write("site/app.js","console.log(1)");
  try(LocalHost lh=new LocalHost(fs,0)){
   ok(get(lh,"/site/").contains("<h1>Depot</h1>")&&get(lh,"/site/app.js").contains("console.log"),"the local server serves index.html and files");
   ok(get(lh,"/.env").startsWith("403")&&get(lh,"/keys/release.jks").startsWith("403")&&get(lh,"/../../etc/passwd").matches("(?s)^(403|404).*")&&get(lh,"/nope.html").startsWith("404"),"hidden, key and outside paths are refused");
   ok(lh.url().startsWith("http://127.0.0.1:"),"bound to this phone only");}
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("ChatFoldersTest passed");}
 static String get(LocalHost lh,String path)throws IOException{try(Socket s=new Socket("127.0.0.1",lh.port())){s.getOutputStream().write(("GET "+path+" HTTP/1.1\r\nHost: x\r\n\r\n").getBytes(StandardCharsets.US_ASCII));String r=new String(s.getInputStream().readAllBytes(),StandardCharsets.UTF_8);String code=r.substring(9,12);return code.equals("200")?r.substring(r.indexOf("\r\n\r\n")+4):code+" "+r;}}
}
