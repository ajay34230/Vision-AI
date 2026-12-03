package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** 09.03/09.04: workspace delete/rename/search confinement and explorer wiring. */
public class ExplorerTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 interface IO{void run()throws IOException;}
 static void refuses(String why,IO r){try{r.run();ok(false,why);}catch(IOException expected){ok(true,why);}}
 public static void main(String[] a)throws Exception{
  Path dir=Files.createTempDirectory("explorer");Workspace w=new Workspace(dir.toFile());
  w.write("src/App.kt","fun main() {\n  println(\"Hello Vision\")\n}\n");w.write("src/util/Text.kt","val greeting = \"hello\"");w.write("index.html","<p>HELLO</p>");
  Files.write(dir.resolve("bin.dat"),new byte[]{(byte)0xff,(byte)0xfe,0,1});
  List<String> hits=w.search("hello",50);
  ok(hits.contains("src/App.kt:2: println(\"Hello Vision\")")&&hits.contains("index.html:1: <p>HELLO</p>")&&hits.size()==3,"content search "+hits);
  ok(w.search("hello",1).size()==1&&w.search("  ",10).isEmpty(),"search limits");
  // Rename/move.
  w.rename("src/util","lib/util");ok(w.read("lib/util/Text.kt").startsWith("val")&&!w.isFolder("src/util"),"folder moved");
  w.rename("index.html","web/index.html");ok(w.exists("web/index.html")&&!w.exists("index.html"),"file moved");
  refuses("no overwrite",()->w.rename("src/App.kt","web/index.html"));refuses("into itself",()->w.rename("lib","lib/inner"));
  refuses("missing source",()->w.rename("nope.txt","x.txt"));refuses("escape",()->w.rename("src/App.kt","../App.kt"));
  // Delete never follows links out of the workspace.
  Path outside=Files.createTempDirectory("outside");Files.write(outside.resolve("keep.txt"),"keep".getBytes());
  boolean linked=false;try{Files.createSymbolicLink(dir.resolve("lib/link"),outside);linked=true;}catch(UnsupportedOperationException|IOException ignored){}
  refuses("linked path rejected",()->w.delete("lib/link/keep.txt"));
  w.delete("lib");ok(!Files.exists(dir.resolve("lib"),LinkOption.NOFOLLOW_LINKS),"folder deleted");if(linked)ok(Files.exists(outside.resolve("keep.txt")),"link target untouched");
  w.delete("web/index.html");ok(!w.exists("web/index.html"),"file deleted");refuses("delete missing",()->w.delete("web/index.html"));refuses("delete root",()->w.delete("."));
  // UI wiring.
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),java.nio.charset.StandardCharsets.UTF_8);
  ok(ui.contains("workspace.search(q,200)")&&ui.contains("workspace.rename(target,to)")&&ui.contains("workspace.delete(target)")&&ui.contains("openInEditor(f,1)")&&ui.contains("fileActions(row.path,row.folder,refresh)"),"explorer wired");
  System.out.println("ExplorerTest passed "+checks);
 }
}
