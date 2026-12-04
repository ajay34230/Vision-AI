// Robolectric UI test (run inside the screenshot harness: copy to app/src/test/java/dev/vision/mobile/).
package dev.vision.mobile;

import android.view.*;import android.widget.*;
import java.io.*;import java.lang.reflect.*;import java.util.*;import java.util.concurrent.TimeUnit;
import org.junit.*;import org.junit.runner.RunWith;
import org.robolectric.*;import org.robolectric.annotation.*;import org.robolectric.shadows.ShadowLooper;

/** Owner report 2026-12-04: "not showing download progress". Real activity, real network (production ModelDownloads). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="w411dp-h891dp-port-xxhdpi")
public class DownloadUiTest {
 static void tick(long ms){ShadowLooper.idleMainLooper(ms,TimeUnit.MILLISECONDS);}
 static Object call(Object a,String m,Class<?>[] t,Object... args)throws Exception{Method x=MainActivity.class.getDeclaredMethod(m,t);x.setAccessible(true);return x.invoke(a,args);}
 static void texts(View v,List<String> out){if(v instanceof TextView&&!(v instanceof Button))out.add(String.valueOf(((TextView)v).getText()));if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)texts(g.getChildAt(i),out);}}
 static List<String> texts(MainActivity a){List<String> l=new ArrayList<>();texts(a.getWindow().getDecorView(),l);return l;}
 static MainActivity start(ModelDownloads[] holder)throws Exception{android.content.Context c=RuntimeEnvironment.getApplication();c.getSharedPreferences("MainActivity",0).edit().putBoolean("onboarded",true).commit();
  MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();tick(600);
  Field f=MainActivity.class.getDeclaredField("downloads");f.setAccessible(true);holder[0]=new ModelDownloads(new File(a.getFilesDir(),"models"),()->true);f.set(null,holder[0]);return a;}

 @Test public void hubCardsShowStateAfterRebuild()throws Exception{ModelDownloads[] d=new ModelDownloads[1];MainActivity a=start(d);
  call(a,"showPage",new Class<?>[]{String.class},"Models");tick(1500);
  for(String fam:ModelHub.FAMILIES){Field hf=MainActivity.class.getDeclaredField("hubFamily");hf.setAccessible(true);hf.set(a,fam);call(a,"showHub",new Class<?>[]{});tick(1500);
   List<String> t=texts(a);long stuck=t.stream().filter(s->s.equals("Checking model…")).count();long shown=t.stream().filter(s->s.startsWith("Not downloaded")).count();
   System.out.println("family "+fam+": cards with state "+shown+", stuck "+stuck);Assert.assertEquals("cards stuck on 'Checking model…' in "+fam,0,stuck);}}

 @Test public void imagesCardsShowStateAfterRebuild()throws Exception{ModelDownloads[] d=new ModelDownloads[1];MainActivity a=start(d);
  call(a,"showPage",new Class<?>[]{String.class},"Images");tick(1000);
  for(ImageGen.Model m:ImageGen.MODELS){RuntimeEnvironment.getApplication().getSharedPreferences("MainActivity",0).edit().putString("img.model",m.id).commit();call(a,"renderImageModel",new Class<?>[]{});tick(1500);
   long stuck=texts(a).stream().filter(s->s.equals("Checking model…")).count();System.out.println(m.id+": stuck "+stuck);Assert.assertEquals(m.id,0,stuck);}}

 @Test public void downloadShowsLiveProgress()throws Exception{ModelDownloads[] d=new ModelDownloads[1];MainActivity a=start(d);
  call(a,"showPage",new Class<?>[]{String.class},"Models");call(a,"showHub",new Class<?>[]{});tick(1000);
  Field bf=MainActivity.class.getDeclaredField("busy");bf.setAccessible(true);System.out.println("busy before download: "+bf.get(a)+" batch="+BatchAgent.running());
  ModelCatalog.Entry e=ModelCatalog.find("LFM2.5-230M-GGUF");call(a,"beginDownload",new Class<?>[]{ModelCatalog.Entry.class},e);
  android.app.AlertDialog dlg=(android.app.AlertDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();if(dlg!=null&&dlg.isShowing()){System.out.println("dialog shown: "+org.robolectric.Shadows.shadowOf(dlg).getTitle());dlg.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();tick(300);}
  Set<String> seen=new LinkedHashSet<>();long t0=System.currentTimeMillis();
  while(System.currentTimeMillis()-t0<90000&&seen.size()<4){Thread.sleep(700);tick(800);for(String s:texts(a))if(s.startsWith("Downloading")&&s.contains("153.4 MB"))seen.add(s.replace('\n',' '));}
  for(String s:seen)System.out.println("card: "+s);
  System.out.println("snapshot: "+ModelDownloads.describe(d[0].snapshot(e)).replace('\n',' ')+" busy="+d[0].busy());Field st=MainActivity.class.getDeclaredField("status");st.setAccessible(true);System.out.println("status: "+((TextView)st.get(a)).getText());
  for(String s:texts(a))if(s.contains("230M")||s.startsWith("Not downloaded")||s.startsWith("Downloading"))System.out.println("text: "+s.replace('\n',' '));
  d[0].cancel(e);Assert.assertTrue("card never showed changing progress: "+seen,seen.size()>=3);}
}
