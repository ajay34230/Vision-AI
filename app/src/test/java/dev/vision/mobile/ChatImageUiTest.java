package dev.vision.mobile;

import static org.junit.Assert.*;
import static dev.vision.mobile.WorkspaceUiTest.*;

import android.view.View;
import android.widget.*;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

import java.io.*;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Owner requests in the real app: pictures are made in the same chat (image mode with the model and options above the
 * message box, Wan 2.1 in the model list), Refine/Variation/Save under each chat picture, and "create a GitHub repo"
 * asks for the details. Screenshots when -Dshots=<dir> is given.
 */
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk=34,qualifiers="w411dp-h891dp-port-xxhdpi")
public class ChatImageUiTest {
 @Before public void setUp(){RuntimeEnvironment.getApplication().getSharedPreferences("MainActivity",0).edit().putBoolean("onboarded",true).putBoolean("dark",true).commit();}
 static View dialogView(){android.app.Dialog d=org.robolectric.shadows.ShadowDialog.getLatestDialog();assertNotNull(d);assertTrue(d.isShowing());return d.getWindow().getDecorView();}
 static Object addTurn(MainActivity a,String user,String reply)throws Exception{Object target=call(a,"captureChat",new Class<?>[]{});for(Method m:MainActivity.class.getDeclaredMethods())if(m.getName().equals("addChatTurn")&&m.getParameterCount()==3){m.setAccessible(true);return m.invoke(a,target,user,reply);}throw new AssertionError("addChatTurn");}

 @Test public void imageModeInChat()throws Exception{
  MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();idle();
  call(a,"plusMenu",new Class<?>[]{});idle();android.app.AlertDialog menu=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();ListView lv=menu.getListView();int idx=-1;
  for(int i=0;i<lv.getAdapter().getCount();i++)if(String.valueOf(lv.getAdapter().getItem(i)).contains("Create an image or video (here in chat)"))idx=i;assertTrue(idx>=0);org.robolectric.Shadows.shadowOf(lv).performItemClick(idx);idle();
  assertEquals("Agent",field(a,"currentPage"));LinearLayout chips=(LinearLayout)field(a,"attachRow");
  assertTrue(shows(chips,"🎨 Image mode")&&shows(chips,"SDXS 512")&&shows(chips,"download")&&shows(chips,"Style:"));
  assertEquals("Describe the image to create",((EditText)field(a,"task")).getHint().toString());shot(a,"chat-image-mode");

  call(a,"chatImageModelSheet",new Class<?>[]{});idle();View sheet=dialogView();
  assertTrue(shows(sheet,"Picture and video model")&&shows(sheet,"LCM DreamShaper 7")&&shows(sheet,"Wan 2.1 text-to-video 1.3B")&&shows(sheet,"can refine")&&shows(sheet,"tap to download"));shot(a,"chat-image-models");
  org.robolectric.shadows.ShadowDialog.getLatestDialog().dismiss();idle();

  File dir=new File(a.getFilesDir(),"images");dir.mkdirs();android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(512,512,android.graphics.Bitmap.Config.ARGB_8888);b.eraseColor(0xff3366aa);
  String name="image-20261206-120000-7.png";try(OutputStream o=new FileOutputStream(new File(dir,name))){b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,o);}
  addTurn(a,"🎨 a lighthouse at dusk",StudioUi.imageReply(name,"Image ready • 4 steps • seed 7"));idle();
  View chat=(View)field(a,"chatPanel");assertNotNull(button(chat,"✨ Refine"));assertNotNull(button(chat,"🔁 Variation"));assertNotNull(button(chat,"💾 Save"));shot(a,"chat-image-actions");
  assertEquals("a lighthouse at dusk",MainActivity.chatPicturePrompt("✨ Refine: a lighthouse at dusk"));
  button(chat,"✨ Refine").performClick();idle();String st=((TextView)field(a,"status")).getText().toString();
  assertTrue(st,st.contains("Refine needs LCM DreamShaper 7")||st.contains("image engine"));
  String refined="refined-20261206-120100-9.png";new File(dir,name).renameTo(new File(dir,refined));assertEquals(refined,StudioUi.imageFile(StudioUi.imageReply(refined,"Refined picture ready")));
 }

 @Test public void chatCreatesGithubRepo()throws Exception{
  MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();idle();call(a,"showPage",new Class<?>[]{String.class},"Agent");
  ((EditText)field(a,"task")).setText("Create a GitHub repo called notes-app");call(a,"askChat",new Class<?>[]{});idle();View d=dialogView();
  assertTrue(shows(d,"Create a GitHub repository")&&shows(d,"Private: only you")&&shows(d,"Start with a README")&&shows(d,"Create a token on GitHub"));
  boolean named=false;ArrayDeque<View> q=new ArrayDeque<>();q.add(d);while(!q.isEmpty()){View x=q.poll();if(x instanceof EditText&&((EditText)x).getText().toString().equals("notes-app"))named=true;if(x instanceof android.view.ViewGroup)for(int i=0;i<((android.view.ViewGroup)x).getChildCount();i++)q.add(((android.view.ViewGroup)x).getChildAt(i));}
  assertTrue("name filled from the message",named);shot(a,"chat-create-repo");
 }

 @Test public void chatBuildsAppWithPlatformAndRepo()throws Exception{
  MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();idle();call(a,"showPage",new Class<?>[]{String.class},"Agent");
  ((EditText)field(a,"task")).setText("Create an advanced expense tracker app and upload it to a GitHub repo called money-app");call(a,"askChat",new Class<?>[]{});idle();View d=dialogView();
  assertTrue(shows(d,"Build an app")&&shows(d,"Android app")&&shows(d,"Web app")&&shows(d,"Python app")&&shows(d,"When finished, upload it to a new GitHub repository"));
  List<String> fields=new ArrayList<>();ArrayDeque<View> q=new ArrayDeque<>();q.add(d);while(!q.isEmpty()){View x=q.poll();if(x instanceof EditText)fields.add(((EditText)x).getText().toString());if(x instanceof android.view.ViewGroup)for(int i=0;i<((android.view.ViewGroup)x).getChildCount();i++)q.add(((android.view.ViewGroup)x).getChildAt(i));}
  assertTrue(fields.toString(),fields.contains("expense-tracker-app")&&fields.contains("money-app"));shot(a,"chat-build-app");
  android.app.AlertDialog ad=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();ad.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();idle();
  assertTrue("platform must be chosen when the message names none",ad.isShowing()&&shows(d,"Choose the platform"));
 }
}
