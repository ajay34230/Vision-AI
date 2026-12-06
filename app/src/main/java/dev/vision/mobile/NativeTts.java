package dev.vision.mobile;
import java.io.*;import java.nio.charset.StandardCharsets;
/** JNI adapter for on-device speech (vision_tts.cpp in the llama.cpp library). */
final class NativeTts {
 private NativeTts(){}
 static boolean available(){return NativeLlama.available();}
 /** Writes a 24 kHz WAV; returns {codes, seconds, words the model stopped before}. */
 static double[] speak(File ttc,File cts,String text,File out,int threads,int maxCodes,int seed)throws IOException{if(!available())throw new IOException("Native library not included in this build or ABI unsupported");
  String r=nSpeak(b(ttc.getPath()),b(cts.getPath()),b(text),b(out.getPath()),threads,maxCodes,seed);String[] p=r.split(" ");return new double[]{Double.parseDouble(p[0]),Double.parseDouble(p[1]),p.length>2?Double.parseDouble(p[2]):0};}
 static void cancel(){if(available())nCancel();}
 static int progress(){return available()?nProgress():0;}
 private static byte[] b(String s){return s.getBytes(StandardCharsets.UTF_8);}
 private static native String nSpeak(byte[] ttc,byte[] cts,byte[] text,byte[] out,int threads,int maxCodes,int seed)throws IOException;
 private static native void nCancel();private static native int nProgress();
}
