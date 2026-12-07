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
 static final long MB=1024L*1024;
 /** SD-Turbo (distilled SD 2.1, 1–4 steps, no guidance), 8-bit UNet + f16 rest. Stability AI community licence. */
 public static final ModelCatalog.Entry SD_TURBO=new ModelCatalog.Entry("SD-Turbo-Image-GGUF","sd-turbo-f16-q8_0.gguf",
  "https://huggingface.co/Green-Sky/SD-Turbo-GGUF",
  "https://huggingface.co/Green-Sky/SD-Turbo-GGUF/resolve/19a31586d02d64a73b4419bc193b3ecfaf38e1f0/sd_turbo-f16-q8_0.gguf",
  2_023_745_376L,6*ModelCatalog.GIB,4*ModelCatalog.GIB,"d50be7655f0a554cf8041c145d88b210bd5f3c545423119dee62ae08cae51580","Stability AI Community","Q8_0");
 /** Stable Diffusion 1.5 (full multi-step model), 4-bit. CreativeML OpenRAIL-M. */
 public static final ModelCatalog.Entry SD15=new ModelCatalog.Entry("SD-1.5-Image-GGUF","sd-1.5-q4_0.gguf",
  "https://huggingface.co/second-state/stable-diffusion-v1-5-GGUF",
  "https://huggingface.co/second-state/stable-diffusion-v1-5-GGUF/resolve/031b5f5df991f511b3f5fa8fed6d99048ababb69/stable-diffusion-v1-5-pruned-emaonly-Q4_0.gguf",
  1_566_768_416L,6*ModelCatalog.GIB,7*ModelCatalog.GIB/2,"b8944e9fe0b69b36ae1b5bb0185b3a7b8ef14347fe0fa9af6c64c4829022261f","CreativeML OpenRAIL-M","Q4_0");
 /** SD 1.5 with Latent Consistency distillation built in (DreamShaper 7): good pictures in 4 steps without guidance. */
 public static final ModelCatalog.Entry LCM_DS7=new ModelCatalog.Entry("LCM-DreamShaper-7-Image-GGUF","lcm-dreamshaper-v7-q5_1.gguf",
  "https://huggingface.co/acojaco/dreamshaper-lcm-gguf",
  "https://huggingface.co/acojaco/dreamshaper-lcm-gguf/resolve/0c0cc988773d38a5b86746295515caa459961b17/LCM_Dreamshaper_v7_fp16-q5_1.gguf",
  1_691_405_376L,6*ModelCatalog.GIB,7*ModelCatalog.GIB/2,"aa6ce9a6f6eb6716f6b36deab8d0599b110ac4d78402d9ca011ba80b2a64a712","CreativeML OpenRAIL-M","Q5_1");
 static final int[] LCM_STEPS={2,4,6};
 /** Wan 2.1 text-to-video 1.3B: three files (video model, UMT5-XXL text encoder, VAE). Apache-2.0. */
 public static final ModelCatalog.Entry WAN_DIT=new ModelCatalog.Entry("Wan2.1-T2V-1.3B-Video-GGUF","wan2.1-t2v-1.3b-q4_k_m.gguf",
  "https://huggingface.co/samuelchristlie/Wan2.1-T2V-1.3B-GGUF",
  "https://huggingface.co/samuelchristlie/Wan2.1-T2V-1.3B-GGUF/resolve/5a512b15fc35d1b67a074cfe55a591be9e9ef9b5/Wan2.1-T2V-1.3B-Q4_K_M.gguf",
  982_716_640L,8*ModelCatalog.GIB,9*ModelCatalog.GIB/2,"1e22a68152e6c4432524c61c78185efa35e6b305483ceb5fe238b2d51964cea7","Apache-2.0","Q4_K_M");
 public static final ModelCatalog.Entry WAN_T5=new ModelCatalog.Entry("UMT5-XXL-Encoder-Video-GGUF","umt5-xxl-encoder-q3_k_s.gguf",
  "https://huggingface.co/city96/umt5-xxl-encoder-gguf",
  "https://huggingface.co/city96/umt5-xxl-encoder-gguf/resolve/b535255bee98c2b0a59ea7c0ae2dcd0c6657b3b7/umt5-xxl-encoder-Q3_K_S.gguf",
  2_858_489_696L,8*ModelCatalog.GIB,9*ModelCatalog.GIB/2,"f64f8d6dc4d8a24276df69d0ccea789aae686f7417950a41e6568c30cb478a5c","Apache-2.0","Q3_K_S");
 public static final ModelCatalog.Entry WAN_VAE=new ModelCatalog.Entry("Wan2.1-VAE-Video","wan_2.1_vae.safetensors",
  "https://huggingface.co/Comfy-Org/Wan-2.1",
  "https://huggingface.co/Comfy-Org/Wan-2.1/resolve/d6258323e18f14c60d37899da97ca555f3118259/split_files/vae/wan_2.1_vae.safetensors",
  253_815_318L,8*ModelCatalog.GIB,9*ModelCatalog.GIB/2,"2fc39d31359a4b0a64f55876d8ff7fa8d780956ae2cb13463b0223e15148976b","Apache-2.0","F16");

 /** One file of a model and the engine option it is passed as. */
 public static final class Part{public final String role;public final ModelCatalog.Entry entry;Part(String role,ModelCatalog.Entry e){this.role=role;entry=e;}}
 /** A picture or video model as offered on the Images page, with its tuned defaults. */
 public static final class Model{
  public final String id,name,blurb;public final boolean video;public final List<Part> parts;public final int side,steps,frames,fps;public final float cfg,flowShift;public final String method,scheduler,status;public final long minRam,minAvailable;
  Model(String id,String name,String blurb,boolean video,int side,int steps,float cfg,String method,String scheduler,float flowShift,int frames,int fps,long minRam,long minAvailable,String status,Part... parts){this.id=id;this.name=name;this.blurb=blurb;this.video=video;this.side=side;this.steps=steps;this.cfg=cfg;this.method=method;this.scheduler=scheduler;this.flowShift=flowShift;this.frames=frames;this.fps=fps;this.minRam=minRam;this.minAvailable=minAvailable;this.status=status;this.parts=Collections.unmodifiableList(Arrays.asList(parts));}
  public long bytes(){long b=0;for(Part p:parts)b+=p.entry.bytes;return b;}
  public List<ModelCatalog.Entry> entries(){List<ModelCatalog.Entry> l=new ArrayList<>();for(Part p:parts)l.add(p.entry);return l;}
  /** The request for a still with this model's defaults. */
  public Request request(String prompt,long seed){return new Request(prompt,"",side,side,steps,cfg,seed,method);}
  /** Steps for a quality choice: one-step SDXS has no choice; SD-Turbo and SD 1.5 trade time for detail (host-measured). */
  public int steps(Quality q){if(id.equals("sdxs")||video)return steps;int[] s=id.equals("sd-turbo")?TURBO_STEPS:id.equals("lcm7")?LCM_STEPS:SD15_STEPS;return s[q.ordinal()];}
  /** A still with the chosen quality, style-enhanced prompt and negative prompt (the negative only matters with guidance above 1). */
  public Request request(String prompt,String negative,Quality q,long seed){return new Request(prompt,cfg>1f?(negative==null?"":negative.trim()):"",side,side,steps(q),cfg,seed,method);}
  /** Refine = image-to-image from a finished picture: keeps its layout and adds detail. SDXS (one step) ignores strength, so it cannot refine. */
  public boolean canRefine(){return !video&&!id.equals("sdxs");}
  /** stable-diffusion.cpp encodes the negative prompt and runs the unconditional pass only when guidance is not 1 (generation_program.cpp, predictor.cpp), so SDXS, SD-Turbo and LCM cannot use one. */
  public boolean usesNegative(){return cfg>1f;}
  /** The refine pass for a picture made with {@code last}: a new seed, the model's refine steps and strength. */
  public Request refine(Request last,long seed){if(id.equals("lcm7"))return new Request(last.prompt,last.negative,last.width,last.height,LCM_REFINE_STEPS,1f,seed,last.method);return new Request(last.prompt,last.negative,last.width,last.height,id.equals("sd-turbo")?TURBO_REFINE_STEPS:SD15_REFINE_STEPS,last.cfg,seed,last.method);}
  public float refineStrength(){return id.equals("lcm7")?LCM_REFINE_STRENGTH:id.equals("sd-turbo")?TURBO_REFINE_STRENGTH:SD15_REFINE_STRENGTH;}
 }
 /** Picture quality choice on the Images page. */
 public enum Quality{FAST("Fast"),BALANCED("Balanced"),BEST("Best");public final String label;Quality(String l){label=l;}}
 static final int[] TURBO_STEPS={1,2,4},SD15_STEPS={12,20,30};
 /** LCM refine: 8 steps at strength 0.3 runs the last 2 steps (host test: keeps the layout, sharper detail); 4 steps at 0.45 redrew too much. */
 static final int LCM_REFINE_STEPS=8;static final float LCM_REFINE_STRENGTH=0.3f;
 static final int TURBO_REFINE_STEPS=4,SD15_REFINE_STEPS=30;static final float TURBO_REFINE_STRENGTH=0.5f,SD15_REFINE_STRENGTH=0.45f;
 public static final Model M_SDXS=new Model("sdxs","SDXS 512 (fastest)","One-step model: a picture in seconds. 512×512, simple scenes.",false,512,1,1f,"euler_a","",0,0,0,3*ModelCatalog.GIB,ModelCatalog.GIB+ModelCatalog.GIB/2,"Host-tested, phone untested",new Part("model_path",SDXS));
 public static final Model M_TURBO=new Model("sd-turbo","SD-Turbo (fast, better)","Distilled Stable Diffusion 2.1: good pictures in 1–4 steps. 512×512.",false,512,2,1f,"euler_a","",0,0,0,6*ModelCatalog.GIB,4*ModelCatalog.GIB,"Host-tested, phone untested",new Part("model_path",SD_TURBO));
 public static final Model M_SD15=new Model("sd15","Stable Diffusion 1.5 (classic)","The full 1.5 model: 20 steps with guidance, best with a negative prompt. Slow on a phone (minutes); for speed use LCM DreamShaper 7.",false,512,20,7f,"euler_a","",0,0,0,6*ModelCatalog.GIB,7*ModelCatalog.GIB/2,"Host-tested, phone untested",new Part("model_path",SD15));
 public static final Model M_LCM7=new Model("lcm7","LCM DreamShaper 7 (fast, detailed)","Stable Diffusion 1.5 with LCM built in: detailed 512×512 pictures in 2–6 steps without guidance, about 10× fewer model passes than SD 1.5. 1.7 GB.",false,512,4,1f,"lcm","",0,0,0,6*ModelCatalog.GIB,7*ModelCatalog.GIB/2,"Host-tested, phone untested",new Part("model_path",LCM_DS7));
 public static final Model M_WAN=new Model("wan21","Wan 2.1 text-to-video 1.3B","Real motion video from text (Apache-2.0). Three files, 4 GB. Very slow on a phone: a short clip at 256 px can take a long time. Flagship phones with 8 GB+ RAM only.",true,256,8,5f,"euler","",3f,9,8,8*ModelCatalog.GIB,9*ModelCatalog.GIB/2,"Host-tested, phone untested",new Part("diffusion_model_path",WAN_DIT),new Part("t5xxl_path",WAN_T5),new Part("vae_path",WAN_VAE));
 public static final List<Model> MODELS=Collections.unmodifiableList(Arrays.asList(M_SDXS,M_TURBO,M_LCM7,M_SD15,M_WAN));
 public static Model model(String id){for(Model m:MODELS)if(m.id.equals(id))return m;return M_SDXS;}
 /** Every file the downloader and vault may handle for pictures and video. */
 public static List<ModelCatalog.Entry> allEntries(){List<ModelCatalog.Entry> l=new ArrayList<>();for(Model m:MODELS)for(Part p:m.parts)if(!l.contains(p.entry))l.add(p.entry);return l;}
 /** Engine context options allowed from Java; anything else is refused before it reaches native code. */
 public static final Set<String> ROLES=Collections.unmodifiableSet(new HashSet<>(Arrays.asList("model_path","diffusion_model_path","t5xxl_path","vae_path")));
 public static final int MAX_VIDEO_FRAMES=33,MAX_VIDEO_SIDE=512,MAX_VIDEO_STEPS=30;
 /**
  * Resident-weight cap for video in GiB: free memory minus 1 GiB of headroom, between 2 and 6. Under the cap the engine
  * releases idle parts (the 2.9 GB text encoder once the prompt is encoded) and re-reads them from storage when needed.
  */
 /**
  * How to load a model: 0 = normally, -1 = lean (weights memory-mapped from the file so Android can reclaim them
  * instead of the app being killed; tiled decoding), or a cap in GiB for models that cannot fit in RAM at all (Wan video,
  * or weights plus about 1.25 GiB of working memory over 3/4 of the phone's RAM). Only a cap makes the engine re-read
  * weights from storage during sampling, which is very slow, so stills that fit never get one.
  */
 public static int memoryPlan(Model m,long physicalBytes,long availableBytes){if(m.video)return videoRamCap(availableBytes);
  if(m.bytes()+ModelCatalog.GIB*5/4>physicalBytes*3/4)return videoRamCap(availableBytes);return availableBytes<m.minAvailable?-1:0;}
 public static int videoRamCap(long availableBytes){long g=availableBytes/ModelCatalog.GIB-1;return (int)Math.max(2,Math.min(6,g));}
 /** Wan needs 4n+1 frames and sides that are multiples of 16; null when valid. */
 public static String validateVideo(Request r,int frames){
  if(r.prompt==null||r.prompt.trim().isEmpty())return "Describe the video you want";
  if(r.prompt.length()>MAX_PROMPT||r.negative.length()>MAX_PROMPT)return "Prompt is too long (max "+MAX_PROMPT+" characters)";
  if(r.width<128||r.height<128||r.width>MAX_VIDEO_SIDE||r.height>MAX_VIDEO_SIDE||r.width%16!=0||r.height%16!=0)return "Video size must be a multiple of 16 between 128 and "+MAX_VIDEO_SIDE;
  if(frames<5||frames>MAX_VIDEO_FRAMES||(frames-1)%4!=0)return "Frames must be 5, 9, 13 … "+MAX_VIDEO_FRAMES;
  if(r.steps<1||r.steps>MAX_VIDEO_STEPS)return "Steps must be 1-"+MAX_VIDEO_STEPS;
  if(!(r.cfg>=1f&&r.cfg<=20f))return "Guidance must be 1-20";
  if(r.seed<0)return "Seed must not be negative";
  return null;
 }
 public static final int MIN_SIDE=128,MAX_SIDE=768,MAX_STEPS=30,MAX_FRAMES=16,MAX_PROMPT=1000;
 public static final class Request {
  public final String prompt,negative,method,lora;public final int width,height,steps;public final float cfg;public final long seed;
  public Request(String prompt,String negative,int width,int height,int steps,float cfg,long seed,String method){this(prompt,negative,width,height,steps,cfg,seed,method,"");}
  /** {@code lora}: path of a LoRA applied for this picture ("" = none), e.g. the LCM speed-up. */
  public Request(String prompt,String negative,int width,int height,int steps,float cfg,long seed,String method,String lora){this.prompt=prompt;this.negative=negative==null?"":negative;this.width=width;this.height=height;this.steps=steps;this.cfg=cfg;this.seed=seed;this.method=method==null?"":method;this.lora=lora==null?"":lora;}
  public Request withSeed(long s){return new Request(prompt,negative,width,height,steps,cfg,s,method,lora);}
  public Request withSteps(int s){return new Request(prompt,negative,width,height,s,cfg,seed,method,lora);}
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
/** Default negative prompt: the usual failure modes of Stable Diffusion at 512 px. Used only where guidance is above 1 (SD 1.5, Wan). */
 public static final String NEGATIVE="blurry, low quality, deformed, distorted, disfigured, bad anatomy, extra limbs, extra fingers, mutated hands, poorly drawn face, duplicate, cropped, out of frame, text, watermark, jpeg artifacts";
 /** Style choices on the Images page; "none" leaves the prompt as typed. */
 public static final List<String> STYLES=Collections.unmodifiableList(Arrays.asList("plain","detail","photo","illustration","anime","3d","painting"));
 public static String styleLabel(String style){switch(style){case "plain":return "As typed";case "detail":return "Auto detail";case "photo":return "Photo";case "illustration":return "Illustration";case "anime":return "Anime";case "3d":return "3D render";case "painting":return "Painting";default:return style;}}
 private static String styleWords(String style){switch(style==null?"":style){case "photo":return "professional photograph, natural lighting, 35mm";case "illustration":return "digital illustration, clean lines, vibrant colors";case "anime":return "anime style, cel shading, vivid colors";case "3d":return "3d render, octane render, soft studio lighting";case "painting":return "oil painting, brush strokes, rich colors";default:return "";}}
 /**
  * Adds a style and the detail words Stable Diffusion responds to (subject centred, sharp, detailed) to a typed prompt.
  * Words already present are not repeated; a prompt near the length limit is returned unchanged.
  */
 public static String enhance(String prompt,String style){String p=prompt==null?"":prompt.trim();if(p.isEmpty()||"plain".equals(style))return p;StringBuilder b=new StringBuilder(p);
  for(String w:(styleWords(style)+(styleWords(style).isEmpty()?"":", ")+"highly detailed, sharp focus, well composed, centered subject").split(",\\s*")){if(w.isEmpty()||p.toLowerCase(Locale.ROOT).contains(w.toLowerCase(Locale.ROOT)))continue;b.append(", ").append(w);}
  return b.length()>MAX_PROMPT?p:b.toString();}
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
