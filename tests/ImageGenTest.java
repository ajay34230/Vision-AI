package dev.vision.mobile;

import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;

public class ImageGenTest {
 static int checks=0;
 static void check(boolean c,String m){if(!c)throw new AssertionError(m);checks++;}
 public static void main(String[] a)throws Exception{
  // validation
  check(ImageGen.validate(ImageGen.sdxs("a red fox",42))==null,"sdxs defaults valid");
  check(ImageGen.validate(ImageGen.sdxs("  ",1))!=null,"empty prompt rejected");
  check(ImageGen.validate(new ImageGen.Request("x","",500,512,1,1,1,""))!=null,"non-64 size rejected");
  check(ImageGen.validate(new ImageGen.Request("x","",1024,512,1,1,1,""))!=null,"oversize rejected");
  check(ImageGen.validate(ImageGen.sdxs("x",1).withSteps(0))!=null,"zero steps rejected");
  check(ImageGen.validate(new ImageGen.Request("x","",512,512,1,0.5f,1,""))!=null,"cfg<1 rejected");
  check(ImageGen.validate(new ImageGen.Request("x","",512,512,1,Float.NaN,1,""))!=null,"NaN cfg rejected");
  check(ImageGen.validate(ImageGen.sdxs("x",-1))!=null,"negative seed rejected");
  check(ImageGen.validate(ImageGen.sdxs("x".repeat(1001),1))!=null,"long prompt rejected");
  // image model is not in the text catalogue
  for(ModelCatalog.Entry e:ModelCatalog.entries())check(!e.id.equals(ImageGen.SDXS.id),"image model kept out of text catalogue");
  check(ModelCatalog.known(ImageGen.SDXS)&&ModelCatalog.all().contains(ImageGen.SDXS)&&ModelCatalog.auxiliary().contains(ImageGen.SDXS),"image model known to downloader/vault");
  check(ModelCatalog.find(ImageGen.SDXS.id)==null&&ModelCatalog.findAny(ImageGen.SDXS.id)==ImageGen.SDXS&&ModelCatalog.findAny(ImageGen.SDXS.file)==ImageGen.SDXS,"find is text-only, findAny includes image model");
  check(ModelCatalog.recommend(64*ModelCatalog.GIB,32*ModelCatalog.GIB,500*ModelCatalog.GIB,true)!=ImageGen.SDXS,"never recommended for text");
  check(ModelCatalog.validateCustom(new ModelCatalog.Entry("x1","custom-a.gguf","user-provided","user-provided",0,ModelCatalog.GIB,1,ImageGen.SDXS.sha256,"Custom","Unknown"),null)!=null,"custom entry cannot reuse image model hash");
  check(!ModelCatalog.known(new ModelCatalog.Entry("SDXS-512-Image-GGUF","x.gguf","","",1,1,1,ImageGen.SDXS.sha256,"x","x")),"look-alike entry is not known");
  java.io.File tmpVault=java.nio.file.Files.createTempDirectory("vault").toFile();ModelVault vault=new ModelVault(tmpVault);check(!vault.installed(ImageGen.SDXS),"vault accepts image entry");
  byte[] fake=new byte[64];fake[0]='G';fake[1]='G';fake[2]='U';fake[3]='F';fake[4]=3;boolean bad=false;try{vault.install(ImageGen.SDXS,new java.io.ByteArrayInputStream(fake));}catch(java.io.IOException e){bad=true;}check(bad&&!vault.installed(ImageGen.SDXS),"vault rejects wrong bytes for image model");
  check(ImageGen.SDXS.sha256.matches("[0-9a-f]{64}")&&ImageGen.SDXS.download.startsWith("https://huggingface.co/")&&ImageGen.SDXS.download.contains("/resolve/3144d898"),"pinned download");
  check(ModelDownloads.trusted(new java.net.URL(ImageGen.SDXS.download)),"download host trusted");
  // plan
  List<ImageGen.Frame> p=ImageGen.plan(ImageGen.sdxs("x",100),4);
  check(p.size()==4&&!p.get(0).fromPrevious&&p.get(0).steps==1&&p.get(0).seed==100,"first frame txt2img");
  for(int i=1;i<4;i++){ImageGen.Frame f=p.get(i);check(f.fromPrevious&&f.seed==100+i&&f.steps==1&&f.strength==ImageGen.KEY_STRENGTH,"keyframes chain img2img at the request's steps");}
  boolean threw=false;try{ImageGen.plan(ImageGen.sdxs("x",1),1);}catch(IllegalArgumentException e){threw=true;}check(threw,"1 keyframe rejected");
  threw=false;try{ImageGen.plan(ImageGen.sdxs("x",1),9);}catch(IllegalArgumentException e){threw=true;}check(threw,"9 keyframes rejected");
  // blend / zoom / assemble
  int[] black={0xFF000000,0xFF000000},white={0xFFFFFFFF,0xFFFFFFFF};
  check(ImageGen.blend(black,white,0)[0]==0xFF000000&&ImageGen.blend(black,white,1)[1]==0xFFFFFFFF,"blend ends");
  int mid=ImageGen.blend(black,white,0.5f)[0]&255;check(mid>=126&&mid<=129,"blend midpoint "+mid);
  int[] grad=new int[16*16];for(int i=0;i<grad.length;i++)grad[i]=0xFF000000|((i%16)*17)*0x10101;
  check(Arrays.equals(ImageGen.zoom(grad,16,16,1f),grad),"zoom 1 identity");
  int[] z=ImageGen.zoom(grad,16,16,2f);check((z[8]&255)>(z[0]&255)&&(z[0]&255)>0&&(z[15]&255)<255,"zoom crops toward centre");
  List<int[]> keys=Arrays.asList(black,white,black);
  List<int[]> anim=ImageGen.assemble(keys,2,1,3,1f);check(anim.size()==12&&Arrays.equals(anim.get(0),black)&&Arrays.equals(anim.get(4),white),"assemble: keys + 3 tweens each, looping");
  check((anim.get(2)[0]&255)>100&&(anim.get(2)[0]&255)<156,"assemble tween midway");
  check(ImageGen.assemble(Collections.singletonList(grad),16,16,4,1.2f).size()==1,"single keyframe");
  threw=false;try{ImageGen.assemble(keys,2,1,9,1f);}catch(IllegalArgumentException e){threw=true;}check(threw,"too many tweens rejected");
  threw=false;try{ImageGen.assemble(keys,2,1,2,2f);}catch(IllegalArgumentException e){threw=true;}check(threw,"zoom >1.5 rejected");
  check(ImageGen.contrast(black)==0&&ImageGen.contrast(grad)>70,"contrast");
  check(ImageGen.eta(10_000,2,6)==20&&ImageGen.eta(0,0,6)==-1&&ImageGen.eta(5000,6,6)==0,"eta");
  // GIF: decode with the JDK's independent decoder; palette colours must survive exactly, others within dither error.
  int w=97,h=61;Random rnd=new Random(7);
  int[] f1=new int[w*h],f2=new int[w*h],f3=new int[w*h];
  for(int i=0;i<w*h;i++){f1[i]=0xFF000000|(i%6*51)<<16|(i/7%7*255/6)<<8|(i/3%6*51);f2[i]=0xFF000000|rnd.nextInt(0x1000000);f3[i]=0xFF000000|((i%w)*255/w)*0x10101;}
  ByteArrayOutputStream bo=new ByteArrayOutputStream();ImageGen.writeGif(bo,Arrays.asList(f1,f2,f3),w,h,120);
  byte[] gif=bo.toByteArray();check(new String(gif,0,6,"US-ASCII").equals("GIF89a")&&gif[gif.length-1]==0x3B,"gif framing");
  ImageReader r=ImageIO.getImageReadersByFormatName("gif").next();
  try(ImageInputStream in=ImageIO.createImageInputStream(new ByteArrayInputStream(gif))){r.setInput(in);
   check(r.getNumImages(true)==3,"3 frames decoded");
   BufferedImage d1=r.read(0);check(d1.getWidth()==w&&d1.getHeight()==h,"size");
   for(int i=0;i<w*h;i++)check((d1.getRGB(i%w,i/w)&0xFFFFFF)==(f1[i]&0xFFFFFF),"palette-exact pixel "+i);
   for(int k=1;k<3;k++){BufferedImage d=r.read(k);int[] src=k==1?f2:f3;long err=0;for(int i=0;i<w*h;i++){int x=d.getRGB(i%w,i/w),y=src[i];for(int s=0;s<24;s+=8){int e=Math.abs((x>>s&255)-(y>>s&255));check(e<=64,"dither error bounded");err+=e;}}check(err/(3.0*w*h)<40,"mean error small: "+err/(3.0*w*h));}
   String delay=((org.w3c.dom.Element)r.getImageMetadata(1).getAsTree("javax_imageio_gif_image_1.0").getChildNodes().item(1)).getAttribute("delayTime");
   check("12".equals(delay),"delay 120ms -> 12cs, got "+delay);
  }
  // large noisy frame forces LZW table resets (4096 codes)
  int W=512,H=512;int[] big=new int[W*H];for(int i=0;i<big.length;i++)big[i]=0xFF000000|PALETTE(rnd);
  bo.reset();ImageGen.writeGif(bo,Collections.singletonList(big),W,H,100);
  BufferedImage db=ImageIO.read(new ByteArrayInputStream(bo.toByteArray()));
  for(int i=0;i<big.length;i++)check((db.getRGB(i%W,i/W)&0xFFFFFF)==(big[i]&0xFFFFFF),"large frame exact "+i);
  threw=false;try{ImageGen.writeGif(new ByteArrayOutputStream(),Collections.singletonList(new int[5]),2,2,100);}catch(IOException e){threw=true;}check(threw,"size mismatch rejected");
  System.out.println("ImageGenTest OK ("+checks+" checks)");
 }
 static int PALETTE(Random r){int[] lv6={0,51,102,153,204,255};int g=r.nextInt(7)*255/6;return lv6[r.nextInt(6)]<<16|g<<8|lv6[r.nextInt(6)];}
}
