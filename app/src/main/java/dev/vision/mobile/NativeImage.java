package dev.vision.mobile;
import java.io.IOException;
/** JNI bridge to stable-diffusion.cpp (libvision_sd). Image generation runs fully on-device on the CPU. */
public final class NativeImage {
 private static final boolean AVAILABLE;
 static{boolean ok;try{System.loadLibrary("vision_sd");ok=true;}catch(LinkageError e){ok=false;}AVAILABLE=ok;}
 private NativeImage(){}
 public static boolean available(){return AVAILABLE;}
 /** The engine's native code targets Android 9 (API 28) because stable-diffusion.cpp uses posix_spawn. */
 public static final int MIN_API=28;
 public static String unavailableReason(int sdk){return sdk<MIN_API?"Image generation needs Android 9 or newer.":"This build does not include the image engine (native arm64 build required).";}
 private static native boolean nLoad(String path,int threads);
 private static native int[] nGenerate(String prompt,String negative,int width,int height,int steps,float cfg,long seed,String method,int[] init,float strength);
 private static native int nProgress();
 private static native void nCancel();
 private static native void nUnload();
 private static native String nError();
 private static String loaded;
 public static synchronized void load(String path,int threads)throws IOException{if(!AVAILABLE)throw new IOException("Image engine not included in this build or ABI unsupported");if(path.equals(loaded))return;loaded=null;if(!nLoad(path,Math.max(1,threads)))throw new IOException("Could not load image model: "+nError());loaded=path;}
 public static synchronized boolean loaded(String path){return path!=null&&path.equals(loaded);}
 /** ARGB pixels, row-major. {@code init} (nullable) enables image-to-image with {@code strength} in (0,1]. */
 public static int[] generate(ImageGen.Request r,int[] init,float strength)throws IOException{
  if(!AVAILABLE)throw new IOException("Image engine not included in this build");
  int[] px=nGenerate(r.prompt,r.negative,r.width,r.height,r.steps,r.cfg,r.seed,r.method,init,strength);
  if(px==null)throw new IOException(nError());return px;
 }
 /** Sampling progress in 0..1000, or -1 when unknown. */
 public static int progress(){return AVAILABLE?nProgress():-1;}
 public static void cancel(){if(AVAILABLE)nCancel();}
 /** Frees the image model (no-op when none is loaded); called before a text model loads so both are never resident. */
 public static synchronized void unload(){if(AVAILABLE&&loaded!=null)nUnload();loaded=null;}
}
