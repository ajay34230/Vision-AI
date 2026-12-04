package dev.vision.mobile;
import java.io.*;import java.util.*;
/** Pure-Java parts of on-device image and animation generation: request validation, frame plans and an animated GIF encoder. */
public final class ImageGen {
 private ImageGen(){}
 /** SDXS-512 (one-step distilled SD 1.5 class model), Q8_0 GGUF, openrail++ licence. Kept out of the text catalogue. */
 public static final ModelCatalog.Entry SDXS=new ModelCatalog.Entry("SDXS-512-Image-GGUF","sdxs-512-tinysd-q8_0.gguf",
  "https://huggingface.co/concedo/sdxs-512-tinySDdistilled-GGUF",
  "https://huggingface.co/concedo/sdxs-512-tinySDdistilled-GGUF/resolve/3144d898d61492f8382ffcabec055733fc5b2a0e/sdxs-512-tinySDdistilled_Q8_0.gguf",
  682_847_200L,3*ModelCatalog.GIB,ModelCatalog.GIB+ModelCatalog.GIB/2,"409ab23582ee074c6b9d5395784fc0741b0599fb9d138686c69087c71678eb6a","openrail++","Q8_0");
 public static final int MIN_SIDE=128,MAX_SIDE=768,MAX_STEPS=30,MAX_FRAMES=16,MAX_PROMPT=1000;
 public static final class Request {
  public final String prompt,negative,method;public final int width,height,steps;public final float cfg;public final long seed;
  public Request(String prompt,String negative,int width,int height,int steps,float cfg,long seed,String method){this.prompt=prompt;this.negative=negative==null?"":negative;this.width=width;this.height=height;this.steps=steps;this.cfg=cfg;this.seed=seed;this.method=method==null?"":method;}
  public Request withSeed(long s){return new Request(prompt,negative,width,height,steps,cfg,s,method);}
  public Request withSteps(int s){return new Request(prompt,negative,width,height,s,cfg,seed,method);}
 }
 /** Defaults tuned for SDXS: a single Euler-ancestral step without classifier-free guidance. */
 public static Request sdxs(String prompt,long seed){return new Request(prompt,"",512,512,1,1f,seed,"euler_a");}
 /** Null when valid, otherwise a user-readable reason. */
 public static String validate(Request r){
  if(r.prompt==null||r.prompt.trim().isEmpty())return "Describe the image you want";
  if(r.prompt.length()>MAX_PROMPT||r.negative.length()>MAX_PROMPT)return "Prompt is too long (max "+MAX_PROMPT+" characters)";
  if(r.width<MIN_SIDE||r.height<MIN_SIDE||r.width>MAX_SIDE||r.height>MAX_SIDE||r.width%64!=0||r.height%64!=0)return "Size must be a multiple of 64 between "+MIN_SIDE+" and "+MAX_SIDE;
  if(r.steps<1||r.steps>MAX_STEPS)return "Steps must be 1-"+MAX_STEPS;
  if(!(r.cfg>=1f&&r.cfg<=20f))return "Guidance must be 1-20";
  if(r.seed<0)return "Seed must not be negative";
  return null;
 }
 /**
  * Animation plan. Frame 0 is text-to-image; each later keyframe is image-to-image from the previous keyframe with a new
  * seed, which keeps the scene's subject and palette while the composition shifts. Host measurement with SDXS: a
  * one-step model ignores strength, and multi-step low-strength img2img degrades into noise, so keyframes always use the
  * request's own step count. Smooth motion between keyframes comes from {@link #assemble} (crossfade + slow zoom):
  * this is keyframe animation, not motion-aware video synthesis.
  */
 public static final class Frame {public final int index;public final long seed;public final boolean fromPrevious;public final int steps;public final float strength;Frame(int i,long s,boolean p,int st,float str){index=i;seed=s;fromPrevious=p;steps=st;strength=str;}}
 public static final int MAX_KEYFRAMES=8,MAX_TWEENS=8;
 public static final float KEY_STRENGTH=0.6f;
 public static List<Frame> plan(Request base,int keyframes){
  if(keyframes<2||keyframes>MAX_KEYFRAMES)throw new IllegalArgumentException("Keyframes must be 2-"+MAX_KEYFRAMES);
  List<Frame> out=new ArrayList<>();out.add(new Frame(0,base.seed,false,base.steps,1f));
  for(int i=1;i<keyframes;i++)out.add(new Frame(i,base.seed+i,true,base.steps,KEY_STRENGTH));
  return out;
 }
 /** Linear blend of two ARGB frames; t in [0,1]. */
 public static int[] blend(int[] a,int[] b,float t){if(a.length!=b.length)throw new IllegalArgumentException("size");int k=Math.round(Math.max(0,Math.min(1,t))*256);int[] o=new int[a.length];for(int i=0;i<a.length;i++){int x=a[i],y=b[i];int r=((x>>16&255)*(256-k)+(y>>16&255)*k)>>8,g=((x>>8&255)*(256-k)+(y>>8&255)*k)>>8,bl=((x&255)*(256-k)+(y&255)*k)>>8;o[i]=0xFF000000|r<<16|g<<8|bl;}return o;}
 /** Centre zoom by {@code scale} (>=1) with bilinear sampling. */
 public static int[] zoom(int[] src,int w,int h,float scale){
  if(scale<=1.0001f)return src.clone();int[] o=new int[w*h];float cx=(w-1)/2f,cy=(h-1)/2f;
  for(int y=0;y<h;y++){float sy=cy+(y-cy)/scale;int y0=(int)sy,y1=Math.min(h-1,y0+1);float fy=sy-y0;
   for(int x=0;x<w;x++){float sx=cx+(x-cx)/scale;int x0=(int)sx,x1=Math.min(w-1,x0+1);float fx=sx-x0;int c=0;
    for(int s=0;s<24;s+=8){float v=(src[y0*w+x0]>>s&255)*(1-fx)*(1-fy)+(src[y0*w+x1]>>s&255)*fx*(1-fy)+(src[y1*w+x0]>>s&255)*(1-fx)*fy+(src[y1*w+x1]>>s&255)*fx*fy;c|=Math.min(255,Math.round(v))<<s;}
    o[y*w+x]=0xFF000000|c;}}
  return o;
 }
 /** Keyframes plus {@code tweens} crossfade frames between each pair (looping back to the first), with a slow zoom up to {@code maxZoom}. */
 public static List<int[]> assemble(List<int[]> keys,int w,int h,int tweens,float maxZoom){
  if(keys.isEmpty())throw new IllegalArgumentException("No keyframes");if(tweens<0||tweens>MAX_TWEENS)throw new IllegalArgumentException("Transitions must be 0-"+MAX_TWEENS);
  if(!(maxZoom>=1f&&maxZoom<=1.5f))throw new IllegalArgumentException("Zoom must be 1-1.5");
  List<int[]> raw=new ArrayList<>();int n=keys.size();
  for(int i=0;i<n;i++){raw.add(keys.get(i));if(n>1)for(int t=1;t<=tweens;t++)raw.add(blend(keys.get(i),keys.get((i+1)%n),t/(float)(tweens+1)));}
  List<int[]> out=new ArrayList<>(raw.size());int total=raw.size();
  for(int i=0;i<total;i++){float phase=total<2?0:(float)(0.5-0.5*Math.cos(2*Math.PI*i/total));out.add(zoom(raw.get(i),w,h,1+(maxZoom-1)*phase));}
  return out;
 }
 /** Luma standard deviation; low values mean a flat or washed-out (failed) frame. */
 public static double contrast(int[] px){double m=0,v=0;for(int p:px)m+=((p>>16&255)+(p>>8&255)+(p&255))/3.0;m/=px.length;for(int p:px){double g=((p>>16&255)+(p>>8&255)+(p&255))/3.0-m;v+=g*g;}return Math.sqrt(v/px.length);}
 /** Elapsed-time based ETA in seconds for the remaining frames, or -1 when unknown. */
 public static long eta(long elapsedMs,int done,int total){if(done<=0||total<=done)return done>=total?0:-1;return (elapsedMs/done*(total-done)+999)/1000;}

 // ---------------- Animated GIF (GIF89a, LZW, 6x7x6 palette + 4x4 ordered dither) ----------------
 private static final int[] PALETTE=new int[256];
 static{int i=0;for(int r=0;r<6;r++)for(int g=0;g<7;g++)for(int b=0;b<6;b++)PALETTE[i++]=(r*255/5)<<16|(g*255/6)<<8|(b*255/5);for(;i<256;i++){int v=(i-252)*255/3;PALETTE[i]=v<<16|v<<8|v;}}
 private static final int[] BAYER={0,8,2,10,12,4,14,6,3,11,1,9,15,7,13,5};
 /** Ordered-dither quantization; centred thresholds keep exact palette levels (incl. floored ones like 42) unchanged. */
 static int quant(int v,int levels,int t){int max=levels-1;int q=(v*max*32+(2*t+1)*255)/(255*32);return Math.min(max,Math.max(0,q));}
 static byte[] indices(int[] argb,int w,int h){byte[] out=new byte[w*h];for(int y=0;y<h;y++)for(int x=0;x<w;x++){int p=argb[y*w+x],t=BAYER[(y&3)*4+(x&3)];int r=quant(p>>16&255,6,t),g=quant(p>>8&255,7,t),b=quant(p&255,6,t);out[y*w+x]=(byte)(r*42+g*6+b);}return out;}
 public static void writeGif(OutputStream os,List<int[]> frames,int w,int h,int delayMs)throws IOException{
  if(frames.isEmpty()||w<=0||h<=0||w>65535||h>65535)throw new IOException("Nothing to encode");
  DataOutputStream out=new DataOutputStream(new BufferedOutputStream(os));
  out.writeBytes("GIF89a");le(out,w);le(out,h);out.write(0xF7);out.write(0);out.write(0);
  for(int c:PALETTE){out.write(c>>16&255);out.write(c>>8&255);out.write(c&255);}
  if(frames.size()>1){out.write(0x21);out.write(0xFF);out.write(11);out.writeBytes("NETSCAPE2.0");out.write(3);out.write(1);le(out,0);out.write(0);}
  int delay=Math.max(2,Math.min(65535,delayMs/10));
  for(int[] f:frames){if(f.length!=w*h)throw new IOException("Frame size mismatch");
   out.write(0x21);out.write(0xF9);out.write(4);out.write(0x04);le(out,delay);out.write(0);out.write(0);
   out.write(0x2C);le(out,0);le(out,0);le(out,w);le(out,h);out.write(0);
   lzw(out,indices(f,w,h));}
  out.write(0x3B);out.flush();
 }
 private static void le(DataOutputStream o,int v)throws IOException{o.write(v&255);o.write(v>>8&255);}
 private static void lzw(DataOutputStream out,byte[] data)throws IOException{
  final int min=8,clear=256,eoi=257;out.write(min);
  ByteArrayOutputStream blocks=new ByteArrayOutputStream();
  int[] bitBuf={0,0};// value, count
  java.util.function.IntConsumer[] emit=new java.util.function.IntConsumer[1];
  int[] size={min+1};
  emit[0]=code->{bitBuf[0]|=code<<bitBuf[1];bitBuf[1]+=size[0];while(bitBuf[1]>=8){blocks.write(bitBuf[0]&255);bitBuf[0]>>>=8;bitBuf[1]-=8;}};
  HashMap<Integer,Integer> dict=new HashMap<>();int next=eoi+1;
  emit[0].accept(clear);
  int prefix=data.length>0?data[0]&255:-1;
  for(int i=1;i<data.length;i++){int k=data[i]&255;int key=prefix<<8|k;Integer c=dict.get(key);if(c!=null){prefix=c;continue;}
   emit[0].accept(prefix);
   if(next<4096){dict.put(key,next++);if(next>(1<<size[0])&&size[0]<12)size[0]++;}
   else{emit[0].accept(clear);dict.clear();next=eoi+1;size[0]=min+1;}
   prefix=k;}
  if(prefix>=0)emit[0].accept(prefix);
  emit[0].accept(eoi);
  if(bitBuf[1]>0)blocks.write(bitBuf[0]&255);
  byte[] b=blocks.toByteArray();for(int i=0;i<b.length;i+=255){int n=Math.min(255,b.length-i);out.write(n);out.write(b,i,n);}
  out.write(0);
 }
}
