package dev.vision.mobile;
import java.awt.image.BufferedImage;import java.io.*;import java.util.*;import javax.imageio.ImageIO;
/** Host evidence for LCM DreamShaper 7 (fast SD 1.5): HostLcmTest <files-dir> <out-dir> <threads> "<prompt>" */
public class HostLcmTest {
 public static void main(String[] a)throws Exception{File dir=new File(a[0]),out=new File(a[1]);out.mkdirs();int th=Integer.parseInt(a[2]);ImageGen.Model m=ImageGen.M_LCM7;
  NativeImage.load(new String[]{"model_path"},new String[]{new File(dir,ImageGen.LCM_DS7.file).getPath()},th,0);
  for(ImageGen.Quality q:ImageGen.Quality.values())run(m.request(ImageGen.enhance(a[3],"photo"),ImageGen.NEGATIVE,q,42),out,"lcm7-"+q);}
 static void run(ImageGen.Request r,File out,String name)throws Exception{long t=System.currentTimeMillis();int[] px=NativeImage.generate(r,null,0);long ms=System.currentTimeMillis()-t;
  System.out.printf(Locale.ROOT,"%s: %d steps, cfg %.0f, %s: %.1f s, contrast %.1f%n",name,r.steps,r.cfg,r.method,ms/1000.0,ImageGen.contrast(px));BufferedImage img=new BufferedImage(r.width,r.height,BufferedImage.TYPE_INT_RGB);img.setRGB(0,0,r.width,r.height,px,0,r.width);ImageIO.write(img,"png",new File(out,name+".png"));}
}
