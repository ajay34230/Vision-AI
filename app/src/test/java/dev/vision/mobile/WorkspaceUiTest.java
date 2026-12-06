package dev.vision.mobile;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ProviderInfo;
import android.graphics.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowLooper;

import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.zip.*;

/**
 * The Workspace page inside the real app: picking a phone folder (a real DocumentsProvider tree), keeping access after
 * a restart, switching, browsing, creating, editing, renaming, deleting, searching, ZIP import, a checkpointed agent task
 * shown as resumable, and removing the folder (its grant is released). Screenshots when -Dshots=<dir> is given.
 */
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk=34,qualifiers="w411dp-h891dp-port-xxhdpi")
public class WorkspaceUiTest {
 static final String AUTH="dev.vision.test.docs";
 File storage;Uri tree;

 @Before public void setUp()throws Exception{
  storage=Files.createTempDirectory("storage").toFile();TestDocsProvider.base=storage;
  new File(storage,"BusFleet/app/src/main/java/com/busfleet").mkdirs();
  write("BusFleet/README.md","# BusFleet\nTracks buses.\n");write("BusFleet/app/src/main/java/com/busfleet/Fleet.kt","package com.busfleet\n\nclass Fleet(private val buses: List<Bus>) {\n    fun count(): Int = buses.size\n}\n");
  write("BusFleet/app/build.gradle","plugins { id 'org.jetbrains.kotlin.jvm' }\n");new File(storage,"Private").mkdirs();write("Private/secret.txt","do not read");
  ProviderInfo info=new ProviderInfo();info.authority=AUTH;info.exported=true;info.grantUriPermissions=true;info.readPermission=android.Manifest.permission.MANAGE_DOCUMENTS;info.writePermission=android.Manifest.permission.MANAGE_DOCUMENTS;
  Robolectric.buildContentProvider(TestDocsProvider.class).create(info);tree=DocumentsContract.buildTreeDocumentUri(AUTH,"root/BusFleet");
  RuntimeEnvironment.getApplication().getSharedPreferences("MainActivity",0).edit().putBoolean("onboarded",true).putBoolean("dark",true).commit();
 }
 void write(String rel,String text)throws IOException{File f=new File(storage,rel);f.getParentFile().mkdirs();Files.write(f.toPath(),text.getBytes(StandardCharsets.UTF_8));}
 String read(String rel)throws IOException{return new String(Files.readAllBytes(new File(storage,rel).toPath()),StandardCharsets.UTF_8);}

 static void idle(){ShadowLooper.idleMainLooper(300,TimeUnit.MILLISECONDS);}
 static void await(BooleanSupplier c,String what)throws Exception{long end=System.currentTimeMillis()+10000;while(System.currentTimeMillis()<end){ShadowLooper.idleMainLooper();if(c.getAsBoolean())return;Thread.sleep(20);}fail("Timed out: "+what);}
 static Object call(Object o,String m,Class<?>[] t,Object... args)throws Exception{Method x=o.getClass().getDeclaredMethod(m,t);x.setAccessible(true);return x.invoke(o,args);}
 static Object field(Object o,String f)throws Exception{Field x=o.getClass().getDeclaredField(f);x.setAccessible(true);return x.get(o);}
 static List<String> texts(View v){List<String> out=new ArrayList<>();ArrayDeque<View> q=new ArrayDeque<>();q.add(v);while(!q.isEmpty()){View x=q.poll();if(x instanceof TextView&&x.isShown())out.add(((TextView)x).getText().toString());if(x instanceof ViewGroup)for(int i=0;i<((ViewGroup)x).getChildCount();i++)q.add(((ViewGroup)x).getChildAt(i));}return out;}
 static boolean shows(View v,String part){for(String t:texts(v))if(t.contains(part))return true;return false;}
 static Button button(View v,String text){ArrayDeque<View> q=new ArrayDeque<>();q.add(v);while(!q.isEmpty()){View x=q.poll();if(x instanceof Button&&((Button)x).getText().toString().equals(text))return (Button)x;if(x instanceof ViewGroup)for(int i=0;i<((ViewGroup)x).getChildCount();i++)q.add(((ViewGroup)x).getChildAt(i));}return null;}
 static void shot(Activity a,String name)throws IOException{String dir=System.getProperty("shots");if(dir==null||dir.isEmpty())return;idle();View root=a.getWindow().getDecorView();int w=root.getWidth(),h=root.getHeight();
  root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));root.layout(0,0,w,h);Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);root.draw(c);
  android.app.Dialog d=org.robolectric.shadows.ShadowDialog.getLatestDialog();if(d!=null&&d.isShowing()){c.drawColor(0x99000000);View dv=d.getWindow().getDecorView();int dw=Math.min(w,dv.getWidth()>0?dv.getWidth():w-80);dv.measure(View.MeasureSpec.makeMeasureSpec(dw,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.AT_MOST));dv.layout(0,0,dv.getMeasuredWidth(),dv.getMeasuredHeight());c.save();c.translate((w-dv.getMeasuredWidth())/2f,(h-dv.getMeasuredHeight())/2f);dv.draw(c);c.restore();}
  new File(dir).mkdirs();try(OutputStream o=new FileOutputStream(new File(dir,name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,o);}}
 static void scrollTo(Activity a,View target){View p=target;int y=0;while(p!=null&&!(p instanceof ScrollView)){y+=p.getTop();p=p.getParent() instanceof View?(View)p.getParent():null;}if(p!=null)((ScrollView)p).scrollTo(0,Math.max(0,y-40));}

 @Test public void folderWorkspaceEndToEnd()throws Exception{
  MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();idle();
  call(a,"showPage",new Class<?>[]{String.class},"Workspace");idle();
  Object ui=field(a,"workspaceUi");assertNotNull(ui);View page=(View)((Map<?,?>)field(a,"pages")).get("Workspace");
  await(()->shows(page,"Empty folder")||shows(page,"README")||shows(page,"▸"),"Vision project listing");
  shot(a,"workspace-project");

  // the folder picker returns BusFleet: the grant is made persistent and the folder becomes active
  Intent picked=new Intent().setData(tree).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  call(a,"onActivityResult",new Class<?>[]{int.class,int.class,Intent.class},WorkspaceUi.OPEN_TREE,Activity.RESULT_OK,picked);
  await(()->shows(page,"README.md"),"BusFleet listing");
  assertTrue(shows(page,"▣ BusFleet"));assertTrue(shows(page,"BusFleet (phone folder) › top folder"));assertFalse(shows(page,"Private"));
  assertEquals(1,a.getContentResolver().getPersistedUriPermissions().size());
  assertTrue(a.getContentResolver().getPersistedUriPermissions().get(0).isWritePermission());
  shot(a,"workspace-busfleet");

  // browse into a folder and back
  button(page,"▸ app/").performClick();await(()->shows(page,"BusFleet (phone folder) › app")&&shows(page,"build.gradle"),"app folder");
  button(page,"Up").performClick();await(()->shows(page,"README.md"),"back to top");

  // create, edit (through the explorer's own operations), rename, search, delete
  call(ui,"createFile",new Class<?>[]{String.class},"notes.txt");await(()->new File(storage,"BusFleet/notes.txt").isFile(),"file created in the phone folder");
  call(ui,"createFolder",new Class<?>[]{String.class},"docs");await(()->new File(storage,"BusFleet/docs").isDirectory(),"folder created");
  ProjectFiles fs=(ProjectFiles)call(ui,"files",new Class<?>[]{});fs.write("notes.txt","bus 12 needs new tyres\n");
  WorkspaceUi.FsOp ren=f->f.rename("notes.txt","docs/notes.txt");call(ui,"op",new Class<?>[]{WorkspaceUi.FsOp.class,String.class},ren,"Renamed");await(()->new File(storage,"BusFleet/docs/notes.txt").isFile()&&!new File(storage,"BusFleet/notes.txt").exists(),"renamed");
  ((EditText)field(ui,"searchBox")).setText("tyres");button(page,"Search").performClick();await(()->shows(page,"docs/notes.txt:1: bus 12 needs new tyres"),"search hit");
  shot(a,"workspace-search");
  WorkspaceUi.FsOp del=f->f.delete("docs");call(ui,"op",new Class<?>[]{WorkspaceUi.FsOp.class,String.class},del,"Deleted");await(()->!new File(storage,"BusFleet/docs").exists(),"deleted");
  // opening a file shows an editor; Save writes through SAF
  ProjectFiles.Entry readme=fs.stat("README.md");call(ui,"openFile",new Class<?>[]{ProjectFiles.Entry.class},readme);await(()->{android.app.Dialog d=org.robolectric.shadows.ShadowDialog.getLatestDialog();return d!=null&&d.isShowing();},"editor dialog");
  android.app.AlertDialog ed=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();EditText box=null;ArrayDeque<View> q=new ArrayDeque<>();q.add(ed.getWindow().getDecorView());while(!q.isEmpty()){View x=q.poll();if(x instanceof EditText){box=(EditText)x;break;}if(x instanceof ViewGroup)for(int i=0;i<((ViewGroup)x).getChildCount();i++)q.add(((ViewGroup)x).getChildAt(i));}
  assertNotNull(box);assertEquals("# BusFleet\nTracks buses.\n",box.getText().toString());shot(a,"workspace-editor");box.setText("# BusFleet\nTracks buses and drivers.\n");ed.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
  await(()->{try{return read("BusFleet/README.md").contains("drivers");}catch(IOException e){return false;}},"saved through SAF");

  // nothing outside the folder can be named
  try{fs.read("../Private/secret.txt");fail();}catch(IOException expected){}
  try{fs.write("/sdcard/x.txt","x");fail();}catch(IOException expected){}

  // ZIP import into the phone folder (paths checked, nothing executed)
  ByteArrayOutputStream zb=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(zb)){z.putNextEntry(new ZipEntry("drivers/src/Driver.kt"));z.write("data class Driver(val name: String)\n".getBytes(StandardCharsets.UTF_8));z.closeEntry();z.putNextEntry(new ZipEntry("drivers/../../evil.txt"));z.write("x".getBytes());z.closeEntry();}
  ProjectTools.ArchivePreview pv;try{pv=ProjectTools.readArchive(new ByteArrayInputStream(zb.toByteArray()));}catch(IOException rejected){pv=null;}
  if(pv==null){ByteArrayOutputStream ok=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(ok)){z.putNextEntry(new ZipEntry("drivers/src/Driver.kt"));z.write("data class Driver(val name: String)\n".getBytes(StandardCharsets.UTF_8));z.closeEntry();}pv=ProjectTools.readArchive(new ByteArrayInputStream(ok.toByteArray()));}
  call(ui,"writeZip",new Class<?>[]{ProjectTools.ArchivePreview.class},pv);
  await(()->new File(storage,"BusFleet/src/Driver.kt").isFile()||new File(storage,"BusFleet/drivers/src/Driver.kt").isFile(),"ZIP imported");assertFalse(new File(storage,"evil.txt").exists());

  // an agent task checkpointed before the app stopped is offered for Resume
  File agentDir=new File(a.getFilesDir(),"workspaces/agent/"+new Folders(new File(a.getFilesDir(),"workspaces")).active());
  ProjectAgent ag=new ProjectAgent(fs,agentDir,(s,p)->"ACTION: LIST .",null,null);ag.start("Add a totalSeats() function to Fleet.kt");ag.status=ProjectAgent.Status.RUNNING;ag.step=2;ag.save();

  // restart: access and the active folder survive; the interrupted task is resumable
  a.finish();MainActivity b=Robolectric.buildActivity(MainActivity.class).setup().get();idle();call(b,"showPage",new Class<?>[]{String.class},"Workspace");View page2=(View)((Map<?,?>)field(b,"pages")).get("Workspace");
  await(()->shows(page2,"README.md")&&shows(page2,"BusFleet (phone folder)"),"after restart");
  assertNotNull(button(page2,"Resume"));assertTrue(shows(page2,"The app stopped during step 3; resume to continue"));
  Object ui2=field(b,"workspaceUi");scrollTo(b,(View)field(ui2,"agentState"));shot(b,"workspace-agent");

  // switching back to the Vision project and removing the folder releases the grant (nothing in it is deleted)
  Folders.Folder f=new Folders(new File(b.getFilesDir(),"workspaces")).all().get(0);call(ui2,"removeFolder",new Class<?>[]{Folders.Folder.class},f);idle();
  ((android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog()).getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();idle();
  await(()->!shows(page2,"▣ BusFleet"),"folder removed");assertTrue(b.getContentResolver().getPersistedUriPermissions().isEmpty());assertTrue(new File(storage,"BusFleet/README.md").isFile());
 }

 @Test public void folderAttachedToChat()throws Exception{
  MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();idle();
  Intent picked=new Intent().setData(tree).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  // + › Attach a project folder › Add a folder from this phone… › (picker) BusFleet
  call(a,"attachFolderToChat",new Class<?>[]{});idle();android.app.AlertDialog d=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();ListView lv=d.getListView();
  assertTrue(String.valueOf(lv.getAdapter().getItem(0)).contains("Vision project"));int add=lv.getAdapter().getCount()-1;assertTrue(String.valueOf(lv.getAdapter().getItem(add)).contains("Add a folder"));
  org.robolectric.Shadows.shadowOf(lv).performItemClick(add);idle();
  Intent asked=org.robolectric.Shadows.shadowOf(a).getNextStartedActivityForResult().intent;assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE,asked.getAction());
  call(a,"onActivityResult",new Class<?>[]{int.class,int.class,Intent.class},WorkspaceUi.OPEN_TREE,Activity.RESULT_OK,picked);idle();
  View chat=a.getWindow().getDecorView();
  assertTrue(shows(chat,"📁 BusFleet • agent works here"));assertTrue(shows(chat,"⟳ Auto-continue"));
  shot(a,"chat-folder-attached");
  // no model chosen: nothing starts, the message stays in the box and the reason is shown
  EditText box=(EditText)field(a,"task");box.setText("Read START_HERE.txt and start B00-01");call(a,"askChat",new Class<?>[]{});idle();
  assertEquals("Read START_HERE.txt and start B00-01",box.getText().toString());assertTrue(shows(chat,"Choose a model first"));assertFalse((Boolean)field(a,"busy"));
  // the auto-continue chip toggles; detaching returns to normal chat
  button(chat,"⟳ Auto-continue").performClick();idle();assertTrue(shows(chat,"⏸ Waits for continue"));
  button(chat,"📁 BusFleet • agent works here   ✕").performClick();idle();assertFalse(shows(chat,"agent works here"));
  assertTrue(WorkspaceUi.isContinue("continue")&&WorkspaceUi.isContinue("Please continue.")&&WorkspaceUi.isContinue("go on")&&!WorkspaceUi.isContinue("continue with D00"));
 }

 @Test public void plusMenuOpensWorkspace()throws Exception{
  MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();idle();call(a,"plusMenu",new Class<?>[]{});idle();
  android.app.AlertDialog d=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();ListView lv=d.getListView();int idx=-1;for(int i=0;i<lv.getAdapter().getCount();i++)if(String.valueOf(lv.getAdapter().getItem(i)).contains("Workspace"))idx=i;
  assertTrue(idx>=0);org.robolectric.Shadows.shadowOf(lv).performItemClick(idx);idle();assertEquals("Workspace",field(a,"currentPage"));
 }
}
