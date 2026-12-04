package dev.vision.mobile;

import java.io.*;
import java.util.*;

/**
 * Host evidence for on-device image generation: stable-diffusion.cpp via the app's JNI bridge (libvision_sd) with the
 * catalogue's SDXS model, then a 4-keyframe animation (img2img chain + crossfade/zoom) encoded with ImageGen.writeGif. Not a phone test.
 * Usage: HostImageTest <model.gguf> <out-dir> [threads]
 */
public class HostImageTest {
 public static void main(String[] a)throws Exception{
  File model=new File(a[0]),out=new File(a[1]);out.mkdirs();int threads=a.length>2?Integer.parseInt(a[2]):4;
  try(InputStream in=new FileInputStream(model)){if(!ModelCatalog.verify(ImageGen.SDXS,in))throw new AssertionError("model SHA-256 mismatch");}
  long t0=System.currentTimeMillis();NativeImage.load(model.getPath(),threads);System.out.println("load: "+(System.currentTimeMillis()-t0)+" ms");
  ImageGen.Request r=ImageGen.sdxs("a cozy wooden cabin by a mountain lake at sunset, detailed, photo",1234);
  if(ImageGen.validate(r)!=null)throw new AssertionError(ImageGen.validate(r));
  t0=System.currentTimeMillis();int[] px=NativeImage.generate(r,null,0);long ms=System.currentTimeMillis()-t0;
  System.out.println("txt2img 512x512, "+r.steps+" step: "+ms+" ms, progress="+NativeImage.progress());
  if(px.length!=512*512)throw new AssertionError("pixel count");
  stats(px);
  try(OutputStream o=new FileOutputStream(new File(out,"still.gif"))){ImageGen.writeGif(o,Collections.singletonList(px),512,512,100);}
  // determinism: same seed -> same image
  int[] again=NativeImage.generate(r,null,0);System.out.println("same seed identical: "+Arrays.equals(px,again));
  int[] other=NativeImage.generate(r.withSeed(99),null,0);if(Arrays.equals(px,other))throw new AssertionError("different seed gave identical image");
  // animation: AI keyframes (img2img chain) + crossfade/zoom transitions
  List<ImageGen.Frame> plan=ImageGen.plan(r,4);List<int[]> keys=new ArrayList<>();int[] prev=null;t0=System.currentTimeMillis();
  for(ImageGen.Frame f:plan){ImageGen.Request fr=r.withSeed(f.seed).withSteps(f.steps);int[] img=f.fromPrevious?NativeImage.generate(fr,prev,f.strength):px;
   double c=ImageGen.contrast(img);System.out.printf(Locale.ROOT,"keyframe %d contrast %.1f",f.index,c);if(c<25)throw new AssertionError("washed-out keyframe");
   if(prev!=null){double d=diff(prev,img);System.out.printf(Locale.ROOT,", change vs previous %.1f/255",d);if(d<0.5)throw new AssertionError("keyframe did not change");}
   System.out.println();keys.add(img);prev=img;}
  System.out.println("3 img2img keyframes: "+(System.currentTimeMillis()-t0)+" ms");
  t0=System.currentTimeMillis();List<int[]> frames=ImageGen.assemble(keys,512,512,4,1.08f);
  File gif=new File(out,"animation.gif");try(OutputStream o=new FileOutputStream(gif)){ImageGen.writeGif(o,frames,512,512,90);}
  System.out.println("assembled "+frames.size()+" frames + GIF in "+(System.currentTimeMillis()-t0)+" ms, bytes: "+gif.length());
  // cancellation from another thread stops a long generation
  ImageGen.Request slow=r.withSteps(20);Thread c=new Thread(()->{try{Thread.sleep(300);}catch(InterruptedException ignored){}NativeImage.cancel();});c.start();
  t0=System.currentTimeMillis();String res;try{NativeImage.generate(slow,null,0);res="completed";}catch(IOException e){res="cancelled: "+e.getMessage();}c.join();
  System.out.println("20-step run with cancel at 300ms -> "+res+" after "+(System.currentTimeMillis()-t0)+" ms");
  int[] after=NativeImage.generate(r,null,0);System.out.println("generation after cancel ok, identical to first: "+Arrays.equals(px,after));
  NativeImage.unload();
  boolean threw=false;try{NativeImage.generate(r,null,0);}catch(IOException e){threw=true;System.out.println("after unload: "+e.getMessage());}if(!threw)throw new AssertionError("generate after unload");
 }
 static void stats(int[] px){double m=0,v=0;for(int p:px){int g=((p>>16&255)+(p>>8&255)+(p&255))/3;m+=g;}m/=px.length;for(int p:px){int g=((p>>16&255)+(p>>8&255)+(p&255))/3;v+=(g-m)*(g-m);}double sd=Math.sqrt(v/px.length);System.out.printf(Locale.ROOT,"luma mean %.1f sd %.1f%n",m,sd);if(sd<5)throw new AssertionError("flat image");}
 static double diff(int[] a,int[] b){long s=0;for(int i=0;i<a.length;i++)for(int k=0;k<24;k+=8)s+=Math.abs((a[i]>>k&255)-(b[i]>>k&255));return s/(3.0*a.length);}
}
