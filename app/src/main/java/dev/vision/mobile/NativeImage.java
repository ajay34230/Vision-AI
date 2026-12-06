package dev.vision.mobile;
import java.io.IOException;
import java.util.*;
/** JNI bridge to stable-diffusion.cpp (libvision_sd). Image generation runs fully on-device on the CPU. */
public final class NativeImage {
 private static final boolean AVAILABLE;
 static{boolean ok;try{System.loadLibrary("vision_sd");ok=true;}catch(LinkageError e){ok=false;}AVAILABLE=ok;}
 private NativeImage(){}
 public static boolean available(){return AVAILABLE;}
 /** The engine's native code targets Android 9 (API 28) because stable-diffusion.cpp uses posix_spawn. */
 public static final int MIN_API=28;
 public static String unavailableReason(int sdk){return sdk<MIN_API?"Image generation needs Android 9 or newer.":"This build does not include the image engine (native arm64 build required).";}
 private static native boolean nLoadParts(String[] keys,String[] values,int threads,int maxRamGiB);
 private static native boolean nSupportsVideo();
 private static native int[] nGenerateVideo(String prompt,String negative,int width,int height,int frames,int steps,float cfg,long seed,String method,float flowShift,int fps);
 private static native int[] nGenerate(String prompt,String negative,int width,int height,int steps,float cfg,long seed,String method,int[] init,float strength,String lora);
 private static native int nProgress();
 private static native void nCancel();
 private static native void nUnload();
 private static native String nError();
 private static String loaded;
 public static synchronized void load(String path,int threads)throws IOException{load(new String[]{"model_path"},new String[]{path},threads,0);}
 /**
  * Loads a model from one or more files. {@code roles} are engine options from {@link ImageGen#ROLES}; {@code maxRamGiB}: 0 = normal, -1 = lean (memory-mapped, tiled; see {@link ImageGen#memoryPlan}),
  * (0 = none) caps resident weights so the engine frees idle parts (e.g. the text encoder) and re-reads them from storage.
  */
 public static synchronized void load(String[] roles,String[] paths,int threads,int maxRamGiB)throws IOException{
  if(!AVAILABLE)throw new IOException("Image engine not included in this build or ABI unsupported");
  if(roles.length==0||roles.length!=paths.length)throw new IOException("No model files");
  for(String r:roles)if(!ImageGen.ROLES.contains(r))throw new IOException("Unsupported model part: "+r);
  String key=key(roles,paths,maxRamGiB);if(key.equals(loaded))return;loaded=null;
  if(!nLoadParts(roles,paths,Math.max(1,threads),Math.max(-1,maxRamGiB)))throw new IOException("Could not load image model: "+nError());loaded=key;}
 static String key(String[] roles,String[] paths,int maxRam){StringBuilder b=new StringBuilder();for(int i=0;i<roles.length;i++)b.append(roles[i]).append('=').append(paths[i]).append(';');return b.append("ram=").append(maxRam).toString();}
 public static synchronized boolean loaded(String path){return path!=null&&key(new String[]{"model_path"},new String[]{path},0).equals(loaded);}
 public static synchronized boolean loaded(String[] roles,String[] paths,int maxRam){return key(roles,paths,maxRam).equals(loaded);}
 public static synchronized boolean supportsVideo(){return AVAILABLE&&loaded!=null&&nSupportsVideo();}
 /** Text-to-video: {@code frames} frames of r.width×r.height ARGB pixels. */
 public static List<int[]> generateVideo(ImageGen.Request r,int frames,float flowShift,int fps)throws IOException{
  if(!AVAILABLE)throw new IOException("Image engine not included in this build");
  int[] px=nGenerateVideo(r.prompt,r.negative,r.width,r.height,frames,r.steps,r.cfg,r.seed,r.method,flowShift,fps);if(px==null)throw new IOException(nError());
  int plane=r.width*r.height;if(plane<=0||px.length%plane!=0)throw new IOException("unexpected video size");List<int[]> out=new ArrayList<>();for(int i=0;i<px.length/plane;i++)out.add(Arrays.copyOfRange(px,i*plane,(i+1)*plane));return out;}
 /** ARGB pixels, row-major. {@code init} (nullable) enables image-to-image with {@code strength} in (0,1]. */
 public static int[] generate(ImageGen.Request r,int[] init,float strength)throws IOException{
  if(!AVAILABLE)throw new IOException("Image engine not included in this build");
  int[] px=nGenerate(r.prompt,r.negative,r.width,r.height,r.steps,r.cfg,r.seed,r.method,init,strength,r.lora);
  if(px==null)throw new IOException(nError());return px;
 }
 /** Sampling progress in 0..1000, or -1 when unknown. */
 public static int progress(){return AVAILABLE?nProgress():-1;}
 public static void cancel(){if(AVAILABLE)nCancel();}
 /** Frees the image model (no-op when none is loaded); called before a text model loads so both are never resident. */
 public static synchronized void unload(){if(AVAILABLE&&loaded!=null)nUnload();loaded=null;}
}
