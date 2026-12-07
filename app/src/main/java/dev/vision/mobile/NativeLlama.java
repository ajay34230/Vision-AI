package dev.vision.mobile;
import java.io.*;import java.nio.charset.StandardCharsets;
/** JNI adapter. Library is compiled into the APK, not fetched on the device. */
public final class NativeLlama implements EmbeddedEngine.Backend {
 private static final boolean AVAILABLE;
 static{boolean ok;try{System.loadLibrary("vision_llama");ok=true;}catch(LinkageError e){ok=false;}AVAILABLE=ok;}
 public static boolean available(){return AVAILABLE;}
 private static void require()throws IOException{if(!AVAILABLE)throw new IOException("Native llama.cpp library not included in this build or ABI unsupported");}
 public void load(String path)throws IOException{load(path,false);}
 @Override public void load(String path,boolean streamed)throws IOException{require();nLoad(path.getBytes(StandardCharsets.UTF_8),streamed);}
 /**
  * Cluster master: load {@code path} with its layers spread over the workers (ggml-rpc, protocol 7). {@code endpoints} are
  * "ip:port" of workers the user trusted; {@code split} is one share per worker; {@code layers} how many layers go to the
  * workers (the rest, and the output/token_embd weights when {@code keepIoLocal}, stay on this phone).
  */
 public void loadCluster(String path,java.util.List<String> endpoints,float[] split,int layers,boolean keepIoLocal)throws IOException{require();
  byte[][] eps=new byte[endpoints.size()][];for(int i=0;i<eps.length;i++){String e=endpoints.get(i);if(!LanProvider.allowsWorker(e))throw new IOException("Not a trusted worker address: "+e);eps[i]=e.getBytes(StandardCharsets.UTF_8);}
  nLoadCluster(path.getBytes(StandardCharsets.UTF_8),eps,split,layers,keepIoLocal);}
 public void unload(){if(AVAILABLE)nUnload();}
 public void prepare(){if(AVAILABLE)nPrepare();}
 public void cancel(){if(AVAILABLE)nCancel();}
 public EmbeddedEngine.Result generate(String prompt,int context,int output,int threads)throws IOException{return generate(prompt,context,output,threads,null);}
 @Override public EmbeddedEngine.Result generate(String prompt,int context,int output,int threads,String prefill)throws IOException{require();long start=System.nanoTime();byte[] raw=nGenerate(prompt.getBytes(StandardCharsets.UTF_8),prefill==null||prefill.isEmpty()?null:prefill.getBytes(StandardCharsets.UTF_8),context,output,threads);return parse(new String(raw,StandardCharsets.UTF_8),(System.nanoTime()-start)/1000000);}
 /** Native reply format: "&lt;tokens&gt; &lt;1 finished|0 truncated&gt;\n&lt;text&gt;". */
 static EmbeddedEngine.Result parse(String value,long millis)throws IOException{int split=value.indexOf('\n');if(split<0)throw new IOException("Invalid native response");String[] head=value.substring(0,split).split(" ");if(head.length!=2||!(head[1].equals("0")||head[1].equals("1")))throw new IOException("Invalid native response header");try{int tokens=Integer.parseInt(head[0]);if(tokens<0)throw new NumberFormatException();return new EmbeddedEngine.Result(value.substring(split+1),tokens,millis,head[1].equals("0"));}catch(NumberFormatException ex){throw new IOException("Invalid token count",ex);}}
 private static native void nLoad(byte[] path,boolean streamed)throws IOException;
 private static native void nLoadCluster(byte[] path,byte[][] endpoints,float[] split,int layers,boolean keepIoLocal)throws IOException;
 private static native void nUnload();private static native void nPrepare();private static native void nCancel();
 @Override public String partial(){if(!available())return "";byte[] b=nPartial();return b==null?"":completeUtf8(b);}
 /** Decodes only whole UTF-8 sequences: a poll may land in the middle of a multi-byte character. */
 static String completeUtf8(byte[] b){int end=b.length,i=end-1,back=0;while(i>=0&&back<4&&(b[i]&0xC0)==0x80){i--;back++;}
  if(i>=0){int lead=b[i]&0xFF,need=lead>=0xF0?4:lead>=0xE0?3:lead>=0xC0?2:1;if(need>end-i)end=i;}
  return new String(b,0,end,StandardCharsets.UTF_8);}
 private static native byte[] nPartial();
 @Override public EmbeddedEngine.Result chat(String[] messages,int context,int output,int threads,String prefill,float temperature)throws IOException{require();long start=System.nanoTime();byte[][] parts=new byte[messages.length][];for(int i=0;i<messages.length;i++)parts[i]=messages[i].getBytes(StandardCharsets.UTF_8);byte[] raw=nChat(parts,prefill==null||prefill.isEmpty()?null:prefill.getBytes(StandardCharsets.UTF_8),context,output,threads,temperature);return parse(new String(raw,StandardCharsets.UTF_8),(System.nanoTime()-start)/1000000);}
 private static native byte[] nChat(byte[][] messages,byte[] prefill,int context,int output,int threads,float temperature)throws IOException;
 private static native byte[] nGenerate(byte[] prompt,byte[] prefill,int context,int output,int threads)throws IOException;
}
