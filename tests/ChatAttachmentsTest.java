package dev.vision.mobile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** 07.10: attachment validation, budgets and safe composition. */
public class ChatAttachmentsTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static void refuses(String why,ThrowingRunnable r){try{r.run();ok(false,why);}catch(IOException expected){ok(true,why);}}
 interface ThrowingRunnable{void run()throws IOException;}
 public static void main(String[] a)throws Exception{
  ChatAttachments.File f=ChatAttachments.decode("src/Main.kt","\uFEFFfun main() = println(\"hi\")".getBytes(StandardCharsets.UTF_8));
  ok(f.name.equals("Main.kt")&&f.text.startsWith("fun main"),"decoded, path and BOM stripped");
  refuses("binary",()->ChatAttachments.decode("a.png",new byte[]{(byte)0x89,'P','N','G',0,1}));
  refuses("invalid utf8",()->ChatAttachments.decode("a.txt",new byte[]{'a',(byte)0xC3,'(' }));
  refuses("too large",()->ChatAttachments.decode("a.txt",new byte[ChatAttachments.MAX_FILE_BYTES+1]));
  refuses("empty",()->ChatAttachments.decode("a.txt","  \n".getBytes(StandardCharsets.UTF_8)));
  ok(ChatAttachments.cleanName("../x/`evil`\n.txt").equals("evil.txt")&&ChatAttachments.cleanName(null).equals("file"),"names cleaned");
  List<ChatAttachments.File> list=new ArrayList<>();ChatAttachments.add(list,f,true);list.add(f);
  refuses("duplicate",()->ChatAttachments.add(list,f,false));
  ChatAttachments.File big=new ChatAttachments.File("big.txt","x".repeat(ChatAttachments.totalLocal(EmbeddedEngine.DEFAULT_CONTEXT)));
  refuses("local budget",()->ChatAttachments.add(list,big,true));
  ok(ChatAttachments.totalLocal(65536)==120_000&&ChatAttachments.totalLocal(2048)==ChatAttachments.TOTAL_LOCAL,"local budget grows with the context");
  ChatAttachments.add(list,big,false);list.add(big);ChatAttachments.add(list,new ChatAttachments.File("c.txt","c"),false);list.add(new ChatAttachments.File("c.txt","c"));
  refuses("max files",()->ChatAttachments.add(list,new ChatAttachments.File("d.txt","d"),false));
  // Composition survives fences inside the file and round-trips through ChatFormat.
  ChatAttachments.File md=new ChatAttachments.File("README.md","# T\n```java\nint x;\n```\nend");
  String msg=ChatAttachments.compose("Review this",List.of(md,f));
  ok(msg.startsWith("Review this\n\nAttached file: README.md\n````md\n"),"longer fence: "+msg);
  List<ChatFormat.Block> b=ChatFormat.parse(msg);
  ok(b.size()==4&&b.get(1).kind==ChatFormat.Kind.CODE&&b.get(1).text.equals(md.text)&&b.get(1).language.equals("md")&&!b.get(1).open,"file kept whole: "+b);
  ok(b.get(3).kind==ChatFormat.Kind.CODE&&b.get(3).language.equals("kt")&&b.get(3).text.equals(f.text),"second file");
  ok(ChatAttachments.compose("hi",List.of()).equals("hi"),"no attachments");ok(ChatAttachments.language("Makefile").isEmpty(),"no extension");
  ok(f.label().equals("Main.kt (26 chars)")&&big.label().equals("big.txt (8.2k chars)"),"labels "+f.label());
  // UI wiring.
  String ui=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),StandardCharsets.UTF_8);
  ok(ui.contains("ChatAttachments.compose(typed,attached)")&&ui.contains("ChatAttachments.decode(")&&ui.contains("ATTACH_FILE")&&ui.contains("workspace.list()"),"attachments wired");
  System.out.println("ChatAttachmentsTest passed "+checks);
 }
}
