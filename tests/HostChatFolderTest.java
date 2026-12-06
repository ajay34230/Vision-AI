package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;
/** Host evidence: the owner's two folder questions with a real small model, before (bare) and after (app reads the folder). */
public class HostChatFolderTest {
 public static void main(String[] a)throws Exception{File models=new File(a[0]);EmbeddedEngine e=new EmbeddedEngine(new NativeLlama());e.configure(8192,300,Integer.parseInt(a[1]));
  File root=Files.createTempDirectory("bus").toFile();ProjectFiles.Local fs=new ProjectFiles.Local(root,"bus");
  fs.write("README.md","# Bus depot app\nTracks 12 buses on 3 routes.\n");fs.write("routes/route-7.txt","Route 7: Central Station -> Airport, every 20 minutes, first bus 05:40\n");fs.write("app/src/Fleet.kt","class Fleet(val buses: List<Bus>) { fun count() = buses.size }\n");
  for(int k=2;k<a.length;k++){String id=a[k];ModelCatalog.Entry m=ModelCatalog.find(id);e.load(id,new File(models,m.file));
   String q1="Can you read my my internal folders?";System.out.println("== "+id+"\nQ: "+q1+"\nA: "+ask(e,id,q1));
   String q2="Okay then in internet memory read bus folder files";String snap=ChatFolders.snapshot(fs,"bus",q2,6000);
   System.out.println("Q: "+q2+" (app read the folder: "+ChatFolders.asksForFiles(q2)+", hint "+ChatFolders.folderHint(q2)+")\nA: "+ask(e,id,ChatAttachments.compose(q2,Collections.singletonList(new ChatAttachments.File("folder bus",snap)))));
   String q3="When does the first bus on route 7 leave?";System.out.println("Q: "+q3+"\nA: "+ask(e,id,ChatAttachments.compose(q3,Collections.singletonList(new ChatAttachments.File("folder bus",ChatFolders.snapshot(fs,"bus",q3,6000))))));}}
 static String ask(EmbeddedEngine e,String id,String user)throws Exception{return EmbeddedEngine.forChat(e.chat(id,ChatPrompt.messages(ChatPrompt.SYSTEM,Collections.emptyList(),user),null)).trim();}
}
