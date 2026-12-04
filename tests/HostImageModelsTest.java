package dev.vision.mobile;

import java.io.*;
import java.util.*;

/**
 * Host evidence for every picture/video model on the Images page: each file is checked against its pinned SHA-256, the
 * model is loaded through the app's JNI bridge (libvision_sd) with the same roles the app uses, then a picture (or a
 * short Wan 2.1 clip) is generated with the model's own defaults and written as GIF. Reports time, contrast, motion and
 * peak RSS. Not a phone test. Usage: HostImageModelsTest <files-dir> <out-dir> <threads> <model-id> [side frames steps maxRamGiB]
 */
public class HostImageModelsTest {
 public static void main(String[] a)throws Exception{
  File dir=new File(a[0]),out=new File(a[1]);out.mkdirs();int threads=Integer.parseInt(a[2]);ImageGen.Model m=ImageGen.model(a[3]);
  if(!m.id.equals(a[3]))throw new AssertionError("unknown model "+a[3]);
  int side=a.length>4?Integer.parseInt(a[4]):m.side,frames=a.length>5?Integer.parseInt(a[5]):m.frames,steps=a.length>6?Integer.parseInt(a[6]):m.steps,maxRam=a.length>7?Integer.parseInt(a[7]):0;
  String[] roles=new String[m.parts.size()],paths=new String[m.parts.size()];
  for(int i=0;i<m.parts.size();i++){ImageGen.Part p=m.parts.get(i);File f=new File(dir,p.entry.file);long t=System.currentTimeMillis();
   try(InputStream in=new FileInputStream(f)){if(!ModelCatalog.verify(p.entry,in))throw new AssertionError(p.entry.id+": SHA-256 mismatch");}
   System.out.println(p.entry.id+": SHA-256 ok ("+(System.currentTimeMillis()-t)+" ms)");roles[i]=p.role;paths[i]=f.getPath();}
  long t0=System.currentTimeMillis();NativeImage.load(roles,paths,threads,maxRam);System.out.println(m.id+": load "+(System.currentTimeMillis()-t0)+" ms"+(maxRam>0?" (max_ram "+maxRam+" GiB)":""));
  ImageGen.Request r=new ImageGen.Request(m.video?"a red fox running through fresh snow in a forest, cinematic":"a cozy wooden cabin by a mountain lake at sunset, detailed, photo",m.video?"":"blurry, low quality",side,side,steps,m.cfg,1234,m.method);
  System.out.println("video support: "+NativeImage.supportsVideo());
  if(m.video){String why=ImageGen.validateVideo(r,frames);if(why!=null)throw new AssertionError(why);
   t0=System.currentTimeMillis();List<int[]> clip=NativeImage.generateVideo(r,frames,m.flowShift,m.fps);long ms=System.currentTimeMillis()-t0;
   if(clip.isEmpty())throw new AssertionError("no frames");double c=0,motion=0;for(int i=0;i<clip.size();i++){c+=ImageGen.contrast(clip.get(i));if(i>0)motion+=diff(clip.get(i-1),clip.get(i));}c/=clip.size();motion/=Math.max(1,clip.size()-1);
   System.out.printf(Locale.ROOT,"%s: %d frames %dx%d, %d steps, cfg %.1f: %d ms, mean contrast %.1f, mean frame-to-frame change %.1f/255, peak RSS %s%n",m.id,clip.size(),side,side,steps,r.cfg,ms,c,motion,peak());
   if(c<10)throw new AssertionError("flat video");if(motion<0.3)throw new AssertionError("no motion between frames");
   try(OutputStream o=new FileOutputStream(new File(out,m.id+".gif"))){ImageGen.writeGif(o,clip,side,side,1000/m.fps);}}
  else{String why=ImageGen.validate(r);if(why!=null)throw new AssertionError(why);
   t0=System.currentTimeMillis();int[] px=NativeImage.generate(r,null,0);long ms=System.currentTimeMillis()-t0;double c=ImageGen.contrast(px);
   System.out.printf(Locale.ROOT,"%s: %dx%d, %d steps, cfg %.1f, %s: %d ms, contrast %.1f, peak RSS %s%n",m.id,side,side,steps,r.cfg,r.method,ms,c,peak());
   if(c<20)throw new AssertionError("washed-out image");
   int[] again=NativeImage.generate(r,null,0);System.out.println("same seed identical: "+Arrays.equals(px,again));
   try(OutputStream o=new FileOutputStream(new File(out,m.id+".gif"))){ImageGen.writeGif(o,Collections.singletonList(px),side,side,100);}}
  NativeImage.unload();System.out.println(m.id+": PASS");
 }
 static String peak(){try{for(String l:java.nio.file.Files.readAllLines(new File("/proc/self/status").toPath()))if(l.startsWith("VmHWM"))return l.substring(6).trim();}catch(IOException ignored){}return "?";}
 static double diff(int[] a,int[] b){long s=0;for(int i=0;i<a.length;i++)for(int k=0;k<24;k+=8)s+=Math.abs((a[i]>>k&255)-(b[i]>>k&255));return s/(3.0*a.length);}
}
