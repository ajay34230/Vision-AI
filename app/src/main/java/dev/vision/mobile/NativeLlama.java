package dev.vision.mobile;
import java.io.*;import java.nio.charset.StandardCharsets;
/** JNI adapter. Library is compiled into the APK, not fetched on the device. */
public final class NativeLlama implements EmbeddedEngine.Backend {
 private static final boolean AVAILABLE;
 static{boolean ok;try{System.loadLibrary("vision_llama");ok=true;}catch(LinkageError e){ok=false;}AVAILABLE=ok;}
 public static boolean available(){return AVAILABLE;}
 private static void require()throws IOException{if(!AVAILABLE)throw new IOException("Native llama.cpp library not included in this build or ABI unsupported");}
 public void load(String path)throws IOException{require();nLoad(path.getBytes(StandardCharsets.UTF_8));}
 public void unload(){if(AVAILABLE)nUnload();}
 public void prepare(){if(AVAILABLE)nPrepare();}
 public void cancel(){if(AVAILABLE)nCancel();}
 public EmbeddedEngine.Result generate(String prompt,int context,int output,int threads)throws IOException{require();long start=System.nanoTime();byte[] raw=nGenerate(prompt.getBytes(StandardCharsets.UTF_8),context,output,threads);return parse(new String(raw,StandardCharsets.UTF_8),(System.nanoTime()-start)/1000000);}
 /** Native reply format: "&lt;tokens&gt; &lt;1 finished|0 truncated&gt;\n&lt;text&gt;". */
 static EmbeddedEngine.Result parse(String value,long millis)throws IOException{int split=value.indexOf('\n');if(split<0)throw new IOException("Invalid native response");String[] head=value.substring(0,split).split(" ");if(head.length!=2||!(head[1].equals("0")||head[1].equals("1")))throw new IOException("Invalid native response header");try{int tokens=Integer.parseInt(head[0]);if(tokens<0)throw new NumberFormatException();return new EmbeddedEngine.Result(value.substring(split+1),tokens,millis,head[1].equals("0"));}catch(NumberFormatException ex){throw new IOException("Invalid token count",ex);}}
 private static native void nLoad(byte[] path)throws IOException;
 private static native void nUnload();private static native void nPrepare();private static native void nCancel();
 private static native byte[] nGenerate(byte[] prompt,int context,int output,int threads)throws IOException;
}
