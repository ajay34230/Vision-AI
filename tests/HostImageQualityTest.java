package dev.vision.mobile;

import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * Host experiment for picture quality settings (steps, guidance, negative prompt, prompt detail, Refine = image-to-image
 * from the previous picture). Writes one PNG per setting plus a labelled contact sheet so the results can be compared by
 * eye. Usage: HostImageQualityTest <files-dir> <out-dir> <threads> <model-id> "<prompt>" <setting>...
 * A setting is steps:cfg:neg(0|1):enhance(0|1)[:refine-strength:refine-steps]
 */
public class HostImageQualityTest {
 public static void main(String[] a)throws Exception{
  File dir=new File(a[0]),out=new File(a[1]);out.mkdirs();int threads=Integer.parseInt(a[2]);ImageGen.Model m=ImageGen.model(a[3]);String prompt=a[4];
  String[] roles=new String[m.parts.size()],paths=new String[m.parts.size()];
  for(int i=0;i<m.parts.size();i++){roles[i]=m.parts.get(i).role;paths[i]=new File(dir,m.parts.get(i).entry.file).getPath();}
  NativeImage.load(roles,paths,threads,Integer.getInteger("maxram",0));List<BufferedImage> sheet=new ArrayList<>();List<String> labels=new ArrayList<>();
  for(int i=5;i<a.length;i++){String[] s=a[i].split(":");int steps=Integer.parseInt(s[0]);float cfg=Float.parseFloat(s[1]);boolean neg=s[2].equals("1"),enh=s[3].equals("1");
   String p=enh?ImageGen.enhance(prompt,"photo"):prompt,n=neg?ImageGen.NEGATIVE:"";
   ImageGen.Request r=new ImageGen.Request(p,n,m.side,m.side,steps,cfg,42,m.method);long t=System.currentTimeMillis();int[] px=NativeImage.generate(r,null,0);
   String label=a[i];if(s.length>=6){float st=Float.parseFloat(s[4]);int rs=Integer.parseInt(s[5]);px=NativeImage.generate(r.withSeed(43).withSteps(rs),px,st);}
   long ms=System.currentTimeMillis()-t;System.out.printf(Locale.ROOT,"%s %s: %d ms, contrast %.1f%n",m.id,label,ms,ImageGen.contrast(px));
   BufferedImage img=new BufferedImage(m.side,m.side,BufferedImage.TYPE_INT_RGB);img.setRGB(0,0,m.side,m.side,px,0,m.side);ImageIO.write(img,"png",new File(out,m.id+"-"+label.replace(':','_')+".png"));sheet.add(img);labels.add(label+" "+ms/1000+"s");}
  int cell=256,cols=Math.min(4,sheet.size()),rows=(sheet.size()+cols-1)/cols;BufferedImage all=new BufferedImage(cols*cell,rows*(cell+18),BufferedImage.TYPE_INT_RGB);java.awt.Graphics2D g=all.createGraphics();
  for(int i=0;i<sheet.size();i++){int x=i%cols*cell,y=i/cols*(cell+18);g.drawImage(sheet.get(i),x,y+18,cell,cell,null);g.setColor(java.awt.Color.WHITE);g.drawString(labels.get(i),x+4,y+13);}
  ImageIO.write(all,"png",new File(out,m.id+"-sheet.png"));NativeImage.unload();for(String ln:java.nio.file.Files.readAllLines(java.nio.file.Paths.get("/proc/self/status")))if(ln.startsWith("VmHWM"))System.out.println(m.id+" peak "+ln);
 }
}
