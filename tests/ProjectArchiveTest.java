package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** 04.06/04.07: project ZIP import preview, path safety, archive bombs, apply, and round trip with export. */
public class ProjectArchiveTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static byte[] zip(Object... nameData)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(b)){for(int i=0;i<nameData.length;i+=2){z.putNextEntry(new ZipEntry((String)nameData[i]));Object d=nameData[i+1];z.write(d instanceof String?((String)d).getBytes(StandardCharsets.UTF_8):(byte[])d);z.closeEntry();}}return b.toByteArray();}
 static ProjectTools.ArchivePreview read(byte[] z)throws IOException{return ProjectTools.readArchive(new ByteArrayInputStream(z));}
 static String refused(byte[] z){try{read(z);return null;}catch(IOException e){return e.getMessage();}}

 public static void main(String[] a)throws Exception{
  // GitHub-style wrapper folder removed; nested paths kept.
  ProjectTools.ArchivePreview p=read(zip("repo-main/index.html","<h1>hi</h1>","repo-main/src/app.js","let x=1;","repo-main/README.md","# r"));
  ok(p.strippedRoot.equals("repo-main")&&p.files.keySet().equals(new TreeSet<>(Arrays.asList("README.md","index.html","src/app.js"))),"root stripped: "+p.files.keySet());
  // Unsafe paths are skipped, never written.
  p=read(zip("ok.txt","fine","../evil.txt","x","/abs.txt","x","a/../../b.txt","x","C:\\\\win.txt","x",".git/config","x","node_modules/m.js","x","keys/release.jks","x","local.properties","sdk.dir=/x","b\u0001ad.txt","x"));
  ok(p.files.keySet().equals(Collections.singleton("ok.txt"))&&p.skipped.size()==9,"unsafe skipped: "+p.skipped);
  // Binary / non-UTF-8 / oversize skipped with reasons.
  p=read(zip("t.txt","text","img.png",new byte[]{(byte)0x89,'P','N','G',0,0,(byte)0xff,(byte)0xfe},"nul.txt","a\0b","big.txt",new byte[1_000_001]));
  ok(p.files.keySet().equals(Collections.singleton("t.txt")),"only text kept");
  ok(String.join("|",p.skipped).contains("img.png (binary)")&&String.join("|",p.skipped).contains("nul.txt (binary)")&&String.join("|",p.skipped).contains("big.txt (over 1 MB)"),"reasons: "+p.skipped);
  // Refusals
  ok(refused(zip())!=null&&refused(zip())!=null&&refused(zip("only.png",new byte[]{(byte)0xff}))!=null,"empty / nothing importable refused");
  String bomb=refused(zip("zeros.txt",new byte[70_000_000]));
  ok(bomb!=null&&(bomb.contains("compression ratio")||bomb.contains("expands beyond")),"archive bomb refused: "+bomb);
  ByteArrayOutputStream many=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(many)){for(int i=0;i<=ProjectTools.IMPORT_MAX_ENTRIES;i++){z.putNextEntry(new ZipEntry("d/"+i+".txt"));z.closeEntry();}}
  ok(refused(many.toByteArray()).contains("too many entries"),"entry flood refused");
  ok(refused("not a zip".getBytes())!=null,"garbage refused");

  // Apply into a workspace: overwrite listed, files written, summary accurate.
  Path dir=Files.createTempDirectory("vision-archive");Workspace w=new Workspace(dir.resolve("ws").toFile());
  w.write("index.html","old");
  p=read(zip("index.html","new","src/a.js","1"));
  ok(p.overwrites(w).equals(Collections.singletonList("index.html")),"overwrite detected");
  ok(p.summary(w).contains("2 text files")&&p.summary(w).contains("1 existing files will be replaced"),"summary: "+p.summary(w));
  ok(ProjectTools.apply(w,p)==2&&w.read("index.html").equals("new")&&w.read("src/a.js").equals("1"),"applied");
  // A symlink planted inside the workspace stops the import; nothing is written outside.
  Path outside=Files.createDirectories(dir.resolve("outside"));
  Files.createSymbolicLink(dir.resolve("ws").resolve("link"),outside);
  p=read(zip("aaa.txt","ok","link/pwn.txt","x"));
  try{ProjectTools.apply(w,p);ok(false,"symlink");}catch(IOException e){ok(e.getMessage().contains("Imported 1 of 2")&&e.getMessage().contains("Symbolic link"),"stopped at symlink: "+e.getMessage());}
  ok(!Files.exists(outside.resolve("pwn.txt")),"nothing written through the link");

  // Round trip with the existing export.
  Workspace w2=new Workspace(dir.resolve("ws2").toFile());w2.write("index.html","<p>é ✓</p>");w2.write("css/s.css","p{}");
  ProjectTools.Snapshot snap=ProjectTools.capture(w2,"index.html\ncss/s.css",false);
  ByteArrayOutputStream out=new ByteArrayOutputStream();ProjectTools.export(snap,out);
  ProjectTools.ArchivePreview back=read(out.toByteArray());
  ok(back.files.get("index.html").equals("<p>é ✓</p>")&&back.files.get("css/s.css").equals("p{}"),"export → import round trip");

  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")));
  ok(ui.contains("startActivityForResult(i,IMPORT_PROJECT)")&&ui.contains("previewProjectImport(d.getData())")&&ui.contains("ProjectTools.readArchive(in)")&&ui.contains("ProjectTools.apply(workspace,preview)"),"UI: preview then confirm then apply");
  System.out.println("ProjectArchiveTest passed "+checks);
 }
}
