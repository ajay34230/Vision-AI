package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 05.04 / 05.13: what the bundled native runtime can actually load.
 * The architecture list is taken from the pinned llama.cpp revision's LLM_ARCH_NAMES (src/llama-arch.cpp at b6500),
 * minus encoder-only, embedding and diffusion architectures that cannot serve chat completion.
 */
public final class ModelCompat {
 private ModelCompat(){}
 public static final String RUNTIME="llama.cpp b6500 (a7a98e0f)";
 static final Set<String> SUPPORTED=Collections.unmodifiableSet(new TreeSet<>(Arrays.asList(
  "llama","llama4","deci","falcon","grok","gpt2","gptj","gptneox","mpt","baichuan","starcoder","refact","bloom","stablelm",
  "qwen","qwen2","qwen2moe","qwen2vl","qwen3","qwen3moe","phi2","phi3","phimoe","plamo","plamo2","codeshell","orion",
  "internlm2","minicpm","minicpm3","gemma","gemma2","gemma3","gemma3n","starcoder2","mamba","mamba2","jamba","falcon-h1",
  "xverse","command-r","cohere2","dbrx","olmo","olmo2","olmoe","openelm","arctic","deepseek","deepseek2","chatglm","glm4",
  "glm4moe","bitnet","jais","nemotron","nemotron_h","exaone","exaone4","rwkv6","rwkv6qwen2","rwkv7","arwkv7","granite",
  "granitemoe","granitehybrid","chameleon","plm","bailingmoe","dots1","arcee","ernie4_5","ernie4_5-moe","hunyuan-moe",
  "hunyuan-dense","smollm3","gpt-oss","lfm2","smallthinker","seed_oss")));
 /** Architecture of each built-in model, from the upstream GGUF metadata (docs/engineering/MODEL_UPSTREAM_AUDIT.json). */
 static final Map<String,String> CATALOG_ARCH;
 static{
  Map<String,String> m=new HashMap<>();
  for(String id:new String[]{"Qwen2.5-Coder-0.5B-Instruct-GGUF","Qwen2.5-Coder-1.5B-Instruct-GGUF","Qwen2.5-Coder-3B-Instruct-GGUF","Qwen2.5-Coder-7B-Instruct-GGUF","DeepSeek-R1-Distill-Qwen-1.5B-GGUF"})m.put(id,"qwen2");
  m.put("Qwen3.5-0.8B-Instruct-GGUF","qwen35");m.put("Qwen3.5-2B-Instruct-GGUF","qwen35");
  m.put("LFM2-1.2B-Instruct-GGUF","lfm2");m.put("Gemma-3-1B-IT-GGUF","gemma3");
  CATALOG_ARCH=Collections.unmodifiableMap(m);
 }

 public static boolean supported(String arch){return arch!=null&&SUPPORTED.contains(arch);}
 /** Catalogue architecture, or null for custom models (read from the file instead). */
 public static String catalogArchitecture(ModelCatalog.Entry e){return e==null?null:CATALOG_ARCH.get(e.id);}
 /** True when a built-in model is known not to load on the bundled runtime. */
 public static boolean catalogUnsupported(ModelCatalog.Entry e){String a=catalogArchitecture(e);return a!=null&&!supported(a);}
 public static String unsupportedMessage(String arch){return "This model uses the \""+arch+"\" architecture, which the bundled "+RUNTIME+" runtime cannot load. It needs a newer native runtime.";}

 /** Throws a clear error if the GGUF file's architecture cannot be served by the bundled runtime. */
 public static String requireSupported(File gguf)throws IOException{
  String arch;try(InputStream in=new BufferedInputStream(new FileInputStream(gguf),64*1024)){arch=architecture(in);}
  if(arch==null)throw new IOException("GGUF file has no general.architecture; cannot determine compatibility");
  if(!supported(arch))throw new IOException(unsupportedMessage(arch));
  return arch;
 }

 // ---- bounded GGUF metadata reader (v2/v3, little-endian)
 static final int MAX_KV=100_000; static final long MAX_STRING=1L<<20, MAX_ARRAY=1L<<26;
 /** Returns general.architecture from a GGUF header, or null if absent. Reads only the metadata section. */
 public static String architecture(InputStream in)throws IOException{
  DataInput d=new LittleEndian(in);
  byte[] magic=new byte[4];d.readFully(magic);
  if(magic[0]!='G'||magic[1]!='G'||magic[2]!='U'||magic[3]!='F')throw new IOException("Not a GGUF file");
  int version=d.readInt();if(version<2||version>3)throw new IOException("Unsupported GGUF version "+version);
  d.readLong(); // tensor count
  long kv=d.readLong();if(kv<0||kv>MAX_KV)throw new IOException("Implausible GGUF metadata count");
  for(long i=0;i<kv;i++){
   String key=string(d);int type=d.readInt();
   if("general.architecture".equals(key)){if(type!=8)throw new IOException("general.architecture is not a string");return string(d);}
   skip(d,type);
  }
  return null;
 }
 private static String string(DataInput d)throws IOException{long n=d.readLong();if(n<0||n>MAX_STRING)throw new IOException("Implausible GGUF string length");byte[] b=new byte[(int)n];d.readFully(b);return new String(b,StandardCharsets.UTF_8);}
 private static void skip(DataInput d,int type)throws IOException{
  switch(type){
   case 0:case 1:case 7:d.skipBytes(1);return;          // u8, i8, bool
   case 2:case 3:skipFully(d,2);return;                  // u16, i16
   case 4:case 5:case 6:skipFully(d,4);return;           // u32, i32, f32
   case 10:case 11:case 12:skipFully(d,8);return;        // u64, i64, f64
   case 8:string(d);return;
   case 9:{int t=d.readInt();long n=d.readLong();if(n<0||n>MAX_ARRAY)throw new IOException("Implausible GGUF array length");for(long i=0;i<n;i++)skip(d,t);return;}
   default:throw new IOException("Unknown GGUF value type "+type);
  }
 }
 private static void skipFully(DataInput d,int n)throws IOException{d.readFully(new byte[n]);}

 /** Minimal little-endian DataInput over a stream. */
 static final class LittleEndian implements DataInput{
  private final DataInputStream in;LittleEndian(InputStream s){in=new DataInputStream(s);}
  public void readFully(byte[] b)throws IOException{in.readFully(b);}
  public void readFully(byte[] b,int o,int l)throws IOException{in.readFully(b,o,l);}
  public int skipBytes(int n)throws IOException{readFully(new byte[n]);return n;}
  public boolean readBoolean()throws IOException{return in.readByte()!=0;}
  public byte readByte()throws IOException{return in.readByte();}
  public int readUnsignedByte()throws IOException{return in.readUnsignedByte();}
  public short readShort()throws IOException{return Short.reverseBytes(in.readShort());}
  public int readUnsignedShort()throws IOException{return readShort()&0xffff;}
  public char readChar()throws IOException{return (char)readShort();}
  public int readInt()throws IOException{return Integer.reverseBytes(in.readInt());}
  public long readLong()throws IOException{return Long.reverseBytes(in.readLong());}
  public float readFloat()throws IOException{return Float.intBitsToFloat(readInt());}
  public double readDouble()throws IOException{return Double.longBitsToDouble(readLong());}
  public String readLine(){throw new UnsupportedOperationException();}
  public String readUTF(){throw new UnsupportedOperationException();}
 }
}
