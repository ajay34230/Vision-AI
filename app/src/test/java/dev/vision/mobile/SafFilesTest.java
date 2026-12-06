package dev.vision.mobile;

import static org.junit.Assert.*;

import android.content.ContentResolver;
import android.content.pm.ProviderInfo;
import android.net.Uri;
import android.provider.DocumentsContract;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Every SafFiles operation against a real DocumentsProvider, including attempts to reach a folder outside the granted tree. */
@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class SafFilesTest {
 static final String AUTH="dev.vision.test.docs";
 File storage;ContentResolver cr;Uri tree;SafFiles saf;

 @Before public void setUp()throws Exception{
  storage=Files.createTempDirectory("storage").toFile();TestDocsProvider.base=storage;
  new File(storage,"BusFleet/app/src").mkdirs();Files.write(new File(storage,"BusFleet/README.md").toPath(),"# BusFleet\nRoutes and buses\n".getBytes(StandardCharsets.UTF_8));
  Files.write(new File(storage,"BusFleet/app/src/Main.kt").toPath(),"fun main() {\n    println(\"BusFleet\")\n}\n".getBytes(StandardCharsets.UTF_8));
  new File(storage,"Private").mkdirs();Files.write(new File(storage,"Private/secret.txt").toPath(),"do not read".getBytes(StandardCharsets.UTF_8));
  ProviderInfo info=new ProviderInfo();info.authority=AUTH;info.exported=true;info.grantUriPermissions=true;info.readPermission=android.Manifest.permission.MANAGE_DOCUMENTS;info.writePermission=android.Manifest.permission.MANAGE_DOCUMENTS;
  Robolectric.buildContentProvider(TestDocsProvider.class).create(info);
  cr=RuntimeEnvironment.getApplication().getContentResolver();tree=DocumentsContract.buildTreeDocumentUri(AUTH,"root/BusFleet");saf=new SafFiles(cr,tree,"BusFleet");
 }

 @Test public void listsReadsAndStats()throws Exception{
  List<ProjectFiles.Entry> root=saf.list("");assertEquals("app/",root.get(0).toString());assertEquals("README.md",root.get(1).toString());
  assertEquals("fun main() {\n    println(\"BusFleet\")\n}\n",saf.read("app/src/Main.kt"));
  assertTrue(saf.isFolder("app/src"));assertNull(saf.stat("nope.txt"));assertEquals(2,saf.walk("",100).size());
  assertEquals(Collections.singletonList("app/src/Main.kt:2: println(\"BusFleet\")"),saf.search("println",10));
 }
 @Test public void createsEditsRenamesMovesAndDeletes()throws Exception{
  saf.write("docs/notes/plan.md","step 1");assertEquals("step 1",new String(Files.readAllBytes(new File(storage,"BusFleet/docs/notes/plan.md").toPath()),StandardCharsets.UTF_8));
  saf.write("docs/notes/plan.md","short");assertEquals("short",saf.read("docs/notes/plan.md"));// overwrite truncates
  saf.rename("docs/notes/plan.md","docs/notes/roadmap.md");assertTrue(new File(storage,"BusFleet/docs/notes/roadmap.md").isFile());assertFalse(saf.exists("docs/notes/plan.md"));
  saf.rename("docs/notes/roadmap.md","app/roadmap.md");assertTrue(new File(storage,"BusFleet/app/roadmap.md").isFile());
  saf.mkdirs("empty/inner");assertTrue(new File(storage,"BusFleet/empty/inner").isDirectory());
  saf.delete("docs");assertFalse(new File(storage,"BusFleet/docs").exists());
  try{saf.rename("README.md","app/roadmap.md");fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("Already exists"));}
  try{saf.write("app","x");fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("folder"));}
 }
 @Test public void cannotLeaveTheGrantedFolder()throws Exception{
  for(String bad:new String[]{"../Private/secret.txt","/Private/secret.txt","app/../../Private/secret.txt","..","C:\\x","app/./../README.md","a\u0000b"}){
   try{saf.read(bad);fail("read "+bad);}catch(IOException expected){}
   try{saf.write(bad,"x");fail("write "+bad);}catch(IOException expected){}
   try{saf.delete(bad);fail("delete "+bad);}catch(IOException expected){}}
  assertEquals("do not read",new String(Files.readAllBytes(new File(storage,"Private/secret.txt").toPath()),StandardCharsets.UTF_8));
  assertFalse(new File(storage,"x").exists());
  // Even a forged document id outside the tree is refused by the document provider itself.
  try{cr.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree,"root/Private/secret.txt")).close();fail("provider must refuse ids outside the tree");}catch(SecurityException expected){}
 }
 @Test public void localProjectsBehaveTheSame()throws Exception{
  ProjectFiles l=new ProjectFiles.Local(new File(storage,"BusFleet"),"local");assertEquals(saf.read("app/src/Main.kt"),l.read("app/src/Main.kt"));
  assertEquals(saf.list("app").size(),l.list("app").size());try{l.read("../Private/secret.txt");fail();}catch(IOException expected){}
 }
}
