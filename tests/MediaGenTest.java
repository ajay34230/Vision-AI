package dev.vision.mobile;
import java.io.*;import java.nio.file.*;import java.util.*;
/** Owner request: audio generation and faster pictures (SD 1.5 "Best" took 5+ minutes on the phone). */
public class MediaGenTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 public static void main(String[] a)throws Exception{
  ok(AudioGen.validate("")!=null&&AudioGen.validate("...")!=null&&AudioGen.validate("x".repeat(AudioGen.MAX_TEXT+1))!=null&&AudioGen.validate("Hello there")==null,"speech text is checked");
  String longText="Welcome to Vision. Your project folder has twelve files. The agent finished task B zero zero one and is now working on the next small task. Say continue when you are ready. "+"This sentence keeps going without any stop at all so that it must be cut somewhere sensible ".repeat(3);
  List<String> c=AudioGen.chunks(longText);boolean small=true;for(String s:c)small&=s.length()<=AudioGen.CHUNK;
  ok(c.size()>=3&&small&&String.join(" ",c).replaceAll("\\s+"," ").trim().equals(longText.replaceAll("\\s+"," ").trim()),"long text is split into short pieces without losing words");
  ok(AudioGen.maxCodes("one two three")>=3*70&&AudioGen.maxCodes("w ".repeat(500))==4000,"code budget grows with words, capped");
  File d=Files.createTempDirectory("wav").toFile();File p1=new File(d,"a.wav"),p2=new File(d,"b.wav"),out=new File(d,"o.wav");AudioGen.writeWav(p1,new byte[4800]);AudioGen.writeWav(p2,new byte[2400]);AudioGen.join(Arrays.asList(p1,p2),out,0.25);
  ok(out.length()==44+4800+2400+(int)(AudioGen.RATE*0.25)*2,"pieces are joined into one WAV with a pause");
  ok(ModelCatalog.findAny(AudioGen.TTS.id)!=null&&ModelCatalog.findAny(AudioGen.VOCODER.file)!=null&&ModelCatalog.findAny(ImageGen.LCM_DS7.id)!=null,"voice files and the LCM picture model can be downloaded and verified like other models");
  ok(AudioGen.TTS.sha256.length()==64&&AudioGen.TTS.download.contains("/resolve/ae0577d")&&AudioGen.TTS.license.equals("CC-BY-SA-4.0"),"pinned, hashed, licence shown");
  ImageGen.Model m=ImageGen.model("lcm7");ImageGen.Request fast=m.request("cat",ImageGen.NEGATIVE,ImageGen.Quality.FAST,1);ImageGen.Request bal=m.request("cat",ImageGen.NEGATIVE,ImageGen.Quality.BALANCED,1);
  ok(m==ImageGen.M_LCM7&&fast.steps==2&&bal.steps==4&&m.request("cat","",ImageGen.Quality.BEST,1).steps==6&&bal.cfg==1f&&bal.method.equals("lcm")&&bal.negative.isEmpty(),"LCM DreamShaper 7: 2/4/6 steps, no guidance (SD 1.5 Best is 30 guided steps = 60 passes)");
  ok(m.refine(bal,2).steps==8&&m.refine(bal,2).cfg==1f&&Math.abs(m.refineStrength()-0.3f)<1e-6&&(int)Math.floor(8*m.refineStrength())==2&&ImageGen.MODELS.indexOf(ImageGen.M_LCM7)<ImageGen.MODELS.indexOf(ImageGen.M_SD15),"LCM refine: 8 steps at 0.3 runs only the last 2 (keeps the layout, adds detail); offered before classic SD 1.5");
  String sd=new String(Files.readAllBytes(Paths.get("imagegen/src/main/cpp/vision_sd.cpp")));String tts=new String(Files.readAllBytes(Paths.get("app/src/main/cpp/vision_tts.cpp")));
  ok(tts.contains("mp.load_mode=LLAMA_LOAD_MODE_MMAP")&&tts.contains("llama_model_free")&&tts.contains("MIT licence"),"native: speech weights memory-mapped, one model resident at a time; attribution kept");
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("MediaGenTest passed");}
}
