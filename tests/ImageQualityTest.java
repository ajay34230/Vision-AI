package dev.vision.mobile;
import java.nio.file.*;
/** Images page quality controls: style words, quality steps, negative prompt use, Refine. */
public class ImageQualityTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 public static void main(String[] a)throws Exception{
  ok(ImageGen.enhance("a red car","plain").equals("a red car"),"as typed: unchanged");
  ok(ImageGen.enhance("a red car","detail").equals("a red car, highly detailed, sharp focus, well composed, centered subject"),"auto detail words");
  ok(ImageGen.enhance("a red car, sharp focus","photo").startsWith("a red car, sharp focus, professional photograph")&&ImageGen.enhance("a red car, sharp focus","photo").split("sharp focus",-1).length==2,"style words added once");
  String longP="x".repeat(ImageGen.MAX_PROMPT-5);ok(ImageGen.enhance(longP,"photo").equals(longP),"long prompt left alone");
  for(String s:ImageGen.STYLES)ok(!ImageGen.styleLabel(s).equals(s)||s.isEmpty(),"label for "+s);
  ImageGen.Model t=ImageGen.M_TURBO,s15=ImageGen.M_SD15,x=ImageGen.M_SDXS;
  ok(x.steps(ImageGen.Quality.BEST)==1&&!x.canRefine(),"SDXS: one step, no refine");
  ok(t.steps(ImageGen.Quality.FAST)<t.steps(ImageGen.Quality.BALANCED)&&t.steps(ImageGen.Quality.BALANCED)<t.steps(ImageGen.Quality.BEST)&&t.canRefine(),"SD-Turbo steps rise with quality");
  ok(s15.steps(ImageGen.Quality.BEST)<=ImageGen.MAX_STEPS&&s15.steps(ImageGen.Quality.FAST)<s15.steps(ImageGen.Quality.BEST),"SD 1.5 steps within limit");
  ImageGen.Request r=s15.request("cat",ImageGen.NEGATIVE,ImageGen.Quality.BALANCED,7);ok(r.negative.equals(ImageGen.NEGATIVE)&&ImageGen.validate(r)==null,"SD 1.5 uses the negative prompt");
  ok(t.request("cat",ImageGen.NEGATIVE,ImageGen.Quality.BEST,7).negative.isEmpty(),"guidance 1: negative not sent");
  for(ImageGen.Model m:new ImageGen.Model[]{t,s15}){ImageGen.Request f=m.refine(m.request("cat","",ImageGen.Quality.BALANCED,1),9);ok(f.seed==9&&f.prompt.equals("cat")&&ImageGen.validate(f)==null&&m.refineStrength()>0.2f&&m.refineStrength()<0.8f&&f.steps*m.refineStrength()>=1,m.id+": refine request valid and runs at least one step");}
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")));
  ok(ui.contains("px=NativeImage.generate(req,refineFrom,m.refineStrength())")&&ui.contains("imgRefine=imgLastPx;generateImages(1);"),"Refine runs image-to-image on the last picture");
  ok(ui.contains("m.request(ImageGen.enhance(imgPrompt.getText().toString().trim(),imageStyle()),neg,imageQuality(),seed)"),"Generate uses style, negative and quality");
  if(failed>0)System.exit(1);
 }
}
