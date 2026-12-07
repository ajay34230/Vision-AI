package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 05.04 / 05.13: what the bundled native runtime can actually load.
 * The architecture list is taken from the pinned llama.cpp revision's LLM_ARCH_NAMES (src/llama-arch.cpp at b10000),
 * minus encoder-only/encoder-decoder, embedding, diffusion, speculative-draft, OCR and unverified architectures that
 * cannot serve this bridge's text chat completion.
 */
public final class ModelCompat {
 private ModelCompat(){}
 public static final String RUNTIME="llama.cpp b10000 (47a39665)";
 static final Set<String> SUPPORTED=Collections.unmodifiableSet(new TreeSet<>(Arrays.asList(
  "llama","llama4","deci","falcon","grok","gpt2","gptj","gptneox","mpt","baichuan","starcoder","refact","bloom",
  "stablelm","qwen","qwen2","qwen2moe","qwen2vl","qwen3","qwen3moe","qwen3next","qwen3vl","qwen3vlmoe","qwen35",
  "qwen35moe","phi2","phi3","phimoe","plamo","plamo2","plamo3","codeshell","orion","internlm2","minicpm","minicpm3",
  "gemma","gemma2","gemma3","gemma3n","gemma4","starcoder2","mamba","mamba2","jamba","falcon-h1","xverse","command-r",
  "cohere2","cohere2moe","dbrx","olmo","olmo2","olmoe","openelm","arctic","deepseek","deepseek2","deepseek32",
  "deepseek4","chatglm","glm4","glm4moe","glm-dsa","bitnet","jais","jais2","nemotron","nemotron_h","nemotron_h_moe",
  "exaone","exaone4","exaone-moe","rwkv6","rwkv6qwen2","rwkv7","arwkv7","granite","granitemoe","granitehybrid",
  "chameleon","plm","bailingmoe","bailingmoe2","dots1","arcee","afmoe","ernie4_5","ernie4_5-moe","hunyuan-moe",
  "hunyuan-dense","hunyuan_vl","hy_v3","smollm3","gpt-oss","lfm2","lfm2moe","smallthinker","seed_oss","grovemoe",
  "apertus","minimax-m2","cogvlm","pangu-embedded","mistral3","mistral4","mimo2","step35","maincoder","kimi-linear",
  "mellum")));
 /** Architecture of each built-in model, from the upstream GGUF metadata (docs/engineering/MODEL_UPSTREAM_AUDIT.json). */
 static final Map<String,String> CATALOG_ARCH;
 static{
  Map<String,String> m=new HashMap<>();
  for(String id:new String[]{"Qwen2.5-Coder-0.5B-Instruct-GGUF","Qwen2.5-Coder-1.5B-Instruct-GGUF","Qwen2.5-Coder-3B-Instruct-GGUF","Qwen2.5-Coder-7B-Instruct-GGUF","DeepSeek-R1-Distill-Qwen-1.5B-GGUF"})m.put(id,"qwen2");
  m.put("Qwen3.5-0.8B-Instruct-GGUF","qwen35");m.put("Qwen3.5-2B-Instruct-GGUF","qwen35");
  m.put("LFM2-1.2B-Instruct-GGUF","lfm2");m.put("Gemma-3-1B-IT-GGUF","gemma3");m.put("OLMoE-1B-7B-0924-GGUF","olmoe");
  m.put("LFM2.5-230M-GGUF","lfm2");m.put("LFM2.5-230M-Q8_0-GGUF","lfm2");m.put("LFM2.5-350M-GGUF","lfm2");m.put("LFM2.5-350M-Q8_0-GGUF","lfm2");m.put("LFM2-350M-GGUF","lfm2");m.put("LFM2-700M-GGUF","lfm2");m.put("LFM2-700M-Q8_0-GGUF","lfm2");m.put("LFM2.5-1.2B-Instruct-GGUF","lfm2");m.put("LFM2.5-1.2B-Instruct-Q5_K_M-GGUF","lfm2");m.put("LFM2.5-1.2B-Instruct-Q8_0-GGUF","lfm2");m.put("LFM2.5-1.2B-Thinking-GGUF","lfm2");m.put("LFM2.5-2.6B-GGUF","lfm2");m.put("LFM2.5-2.6B-Q8_0-GGUF","lfm2");m.put("LFM2.5-8B-A1B-GGUF","lfm2moe");m.put("LFM2.5-24B-A2B-Streamed-GGUF","lfm2moe");m.put("Qwen2.5-Coder-0.5B-Instruct-Q8_0-GGUF","qwen2");m.put("Qwen2.5-Coder-1.5B-Instruct-Q5_K_M-GGUF","qwen2");m.put("Qwen2.5-Coder-1.5B-Instruct-Q8_0-GGUF","qwen2");m.put("Qwen2.5-Coder-7B-Instruct-Q3_K_M-GGUF","qwen2");m.put("Qwen3.5-2B-Instruct-Q8_0-GGUF","qwen35");m.put("Qwen3.5-2B-Instruct-Q3_K_M-GGUF","qwen35");m.put("Gemma-3-1B-IT-Q8_0-GGUF","gemma3");m.put("Qwen2.5-Coder-14B-Instruct-Streamed-GGUF","qwen2");m.put("Qwen3-Coder-30B-A3B-Streamed-GGUF","qwen3moe");
  CATALOG_ARCH=Collections.unmodifiableMap(m);
 }
 /** Parsed from the pinned GGUF files (scripts/host-native-test.sh re-checks this table against real downloads). */
 static final Map<String,Shape> CATALOG_SHAPE;
 static{
  Map<String,Shape> m=new HashMap<>();
  m.put("Qwen2.5-Coder-0.5B-Instruct-GGUF",new Shape("qwen2",24,12288,151936));
  m.put("Qwen2.5-Coder-1.5B-Instruct-GGUF",new Shape("qwen2",28,28672,151936));
  m.put("Qwen2.5-Coder-3B-Instruct-GGUF",new Shape("qwen2",36,36864,151936));
  m.put("Qwen2.5-Coder-7B-Instruct-GGUF",new Shape("qwen2",28,57344,152064));
  m.put("DeepSeek-R1-Distill-Qwen-1.5B-GGUF",new Shape("qwen2",28,28672,151936));
  m.put("LFM2-1.2B-Instruct-GGUF",new Shape("lfm2",16,12288,65536));
  m.put("Qwen3.5-0.8B-Instruct-GGUF",new Shape("qwen35",24,12288,248320));
  m.put("Qwen3.5-2B-Instruct-GGUF",new Shape("qwen35",24,12288,248320));
  m.put("Gemma-3-1B-IT-GGUF",new Shape("gemma3",26,26624,262144));
  m.put("LFM2.5-230M-GGUF",new Shape("lfm2",14,12288,65536));
  m.put("LFM2.5-230M-Q8_0-GGUF",new Shape("lfm2",14,12288,65536));
  m.put("LFM2.5-350M-GGUF",new Shape("lfm2",16,12288,65536));
  m.put("LFM2.5-350M-Q8_0-GGUF",new Shape("lfm2",16,12288,65536));
  m.put("LFM2-350M-GGUF",new Shape("lfm2",16,12288,65536));
  m.put("LFM2-700M-GGUF",new Shape("lfm2",16,12288,65536));
  m.put("LFM2-700M-Q8_0-GGUF",new Shape("lfm2",16,12288,65536));
  m.put("LFM2.5-1.2B-Instruct-GGUF",new Shape("lfm2",16,12288,65536));
  m.put("LFM2.5-1.2B-Instruct-Q5_K_M-GGUF",new Shape("lfm2",16,12288,65536));
  m.put("LFM2.5-1.2B-Instruct-Q8_0-GGUF",new Shape("lfm2",16,12288,65536));
  m.put("LFM2.5-1.2B-Thinking-GGUF",new Shape("lfm2",16,12288,65536));
  m.put("LFM2.5-2.6B-GGUF",new Shape("lfm2",30,16384,128000));
  /* LFM2.5-8B-A1B (lfm2_moe): 24 layers, 6 with attention, 8 KV heads x 64 dims, f16: 6x2x8x64x2 bytes per token */
  m.put("LFM2.5-8B-A1B-GGUF",new Shape("lfm2moe",24,12288,128000));
  /* OLMoE-1B-7B-0924: 16 layers, 16 KV heads x 128 dims: 16x2x16x128x2 bytes per token */
  m.put("OLMoE-1B-7B-0924-GGUF",new Shape("olmoe",16,131072,50304));
  m.put("LFM2.5-2.6B-Q8_0-GGUF",new Shape("lfm2",30,16384,128000));
  m.put("LFM2.5-24B-A2B-Streamed-GGUF",new Shape("lfm2moe",40,20480,128000));
  m.put("Qwen2.5-Coder-0.5B-Instruct-Q8_0-GGUF",new Shape("qwen2",24,12288,151936));
  m.put("Qwen2.5-Coder-1.5B-Instruct-Q5_K_M-GGUF",new Shape("qwen2",28,28672,151936));
  m.put("Qwen2.5-Coder-1.5B-Instruct-Q8_0-GGUF",new Shape("qwen2",28,28672,151936));
  m.put("Qwen2.5-Coder-7B-Instruct-Q3_K_M-GGUF",new Shape("qwen2",28,57344,152064));
  m.put("Qwen3.5-2B-Instruct-Q8_0-GGUF",new Shape("qwen35",24,12288,248320));
  m.put("Qwen3.5-2B-Instruct-Q3_K_M-GGUF",new Shape("qwen35",24,12288,248320));
  m.put("Gemma-3-1B-IT-Q8_0-GGUF",new Shape("gemma3",26,26624,262144));
  m.put("Qwen2.5-Coder-14B-Instruct-Streamed-GGUF",new Shape("qwen2",48,196608,152064));
  m.put("Qwen3-Coder-30B-A3B-Streamed-GGUF",new Shape("qwen3moe",48,98304,151936));
  CATALOG_SHAPE=Collections.unmodifiableMap(m);
 }
 /** 08.08: catalogue models that loaded and answered correctly with the pinned runtime on the host harness (not on a phone). */
 static final Set<String> HOST_VERIFIED=Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
  "Qwen2.5-Coder-0.5B-Instruct-GGUF","Qwen2.5-Coder-1.5B-Instruct-GGUF","Qwen3.5-0.8B-Instruct-GGUF","Qwen3.5-2B-Instruct-GGUF",
  "Gemma-3-1B-IT-GGUF","LFM2-1.2B-Instruct-GGUF","DeepSeek-R1-Distill-Qwen-1.5B-GGUF",
  // 2026-12-04 host run (scripts/host-native-test.sh, b10000): LFM2/LFM2.5 family and a Q8_0 variant
  "LFM2.5-350M-GGUF","LFM2.5-1.2B-Instruct-GGUF","LFM2.5-1.2B-Thinking-GGUF","LFM2-700M-GGUF","LFM2.5-2.6B-GGUF",
  "Qwen2.5-Coder-1.5B-Instruct-Q8_0-GGUF","LFM2.5-8B-A1B-GGUF")));
 public static boolean hostVerified(ModelCatalog.Entry e){return e!=null&&HOST_VERIFIED.contains(e.id);}
 /**
  * Big models streamed from storage (the AirLLM idea, done with llama.cpp's memory-mapped weights): only a working set of
  * the weights stays in RAM and the rest is read from storage as each layer runs. Loads with far less free RAM, but every
  * word can take seconds. Mixture-of-experts models (few active weights per word) suffer least.
  */
 static final Set<String> STREAMED=Collections.unmodifiableSet(new HashSet<>(Arrays.asList("LFM2.5-24B-A2B-Streamed-GGUF","Qwen2.5-Coder-14B-Instruct-Streamed-GGUF","Qwen3-Coder-30B-A3B-Streamed-GGUF")));
 /** Weights assumed resident while a streamed model runs; the rest stays on storage. */
 static final long STREAM_WORKING_SET=3L*ModelCatalog.GIB/2;
 public static boolean streamed(ModelCatalog.Entry e){return e!=null&&STREAMED.contains(e.id);}
 /** Bytes of weights that must fit in RAM: all of them, or only the working set for streamed models. */
 public static long residentWeights(ModelCatalog.Entry e,long weightBytes){return streamed(e)?Math.min(weightBytes,STREAM_WORKING_SET):weightBytes;}
 public static Shape catalogShape(ModelCatalog.Entry e){return e==null?null:CATALOG_SHAPE.get(e.id);}

 /** Matches vision_llama.cpp (n_ubatch=128): the logits buffer dominates the compute buffer. */
 static final int UBATCH=128;
 /** Allocator, context state, sampler and JNI copies; measured compute buffers exceeded n_vocab*n_ubatch*4 by ~1 MiB. */
 static final long RUNTIME_OVERHEAD=64L*1024*1024;
 /** Estimated resident memory while generating: mapped weights + f16 KV cache at {@code context} + compute buffer + overhead. */
 /** Above this many tokens the K/V cache is 8-bit (vision_llama.cpp): 8.5 bits per value instead of 16. */
 public static final int QUANT_KV_ABOVE=8192;
 public static long kvBytes(Shape s,int tokens){long f16=s.kvBytesPerToken*(long)tokens;return tokens>QUANT_KV_ABOVE?f16*17/32:f16;}
 /** The K/V cache is sized to each call, so loading only needs room for an ordinary chat; longer calls are checked when they run. */
 public static int loadCheckContext(int context){return Math.min(context,QUANT_KV_ABOVE);}
 public static long estimateBytes(long weightBytes,Shape s,int context){
  if(s==null||weightBytes<=0||context<=0)return -1;
  return weightBytes+kvBytes(s,context)+s.vocab*UBATCH*4L+RUNTIME_OVERHEAD;
 }
 /** One-line breakdown for the UI. */
 public static String estimateText(long weightBytes,Shape s,int context){
  long total=estimateBytes(weightBytes,s,context);if(total<0)return "Memory estimate unavailable (model shape unknown)";
  return String.format(Locale.ROOT,"Estimated RAM at %d-token context: %.2f GiB (weights %.2f + KV cache %.2f + runtime %.2f)",context,gib(total),gib(weightBytes),gib(kvBytes(s,context)),gib(s.vocab*UBATCH*4L+RUNTIME_OVERHEAD));
 }
 /**
  * Load-time memory gate for any GGUF (catalogue or custom): null when available RAM covers both the catalogue minimum
  * and the estimate for the real file at the configured context, otherwise a message that says what to change.
  */
 public static String memoryRefusal(long minAvailable,long weightBytes,Shape s,int context,long available){
  long estimate=estimateBytes(weightBytes,s,context),need=Math.max(minAvailable,estimate);
  if(available>=need)return null;
  String why=estimate>=minAvailable?String.format(Locale.ROOT,"%s; Android reports %.2f GiB available",estimateText(weightBytes,s,context),gib(available))
   :String.format(Locale.ROOT,"This model needs %.2f GiB available RAM; Android reports %.2f GiB",gib(need),gib(available));
  return why+". Close other apps"+(estimate>=minAvailable&&context>EmbeddedEngine.MIN_CONTEXT?", lower the context size in inference settings":"")+" or choose a smaller model.";
 }
 private static double gib(long b){return b/(double)ModelCatalog.GIB;}


 public static boolean supported(String arch){return arch!=null&&SUPPORTED.contains(arch);}
 /** Catalogue architecture, or null for custom models (read from the file instead). */
 public static String catalogArchitecture(ModelCatalog.Entry e){return e==null?null:CATALOG_ARCH.get(e.id);}
 /** True when a built-in model is known not to load on the bundled runtime. */
 public static boolean catalogUnsupported(ModelCatalog.Entry e){return unsupportedArch(catalogArchitecture(e));}
 static boolean unsupportedArch(String a){return a!=null&&!supported(a);}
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
 /** Memory-relevant model dimensions (05.15). kvBytesPerToken assumes the f16 K/V cache llama.cpp uses by default. */
 public static final class Shape{
  public final String arch;public final int layers;public final long kvBytesPerToken;public final long vocab;
  Shape(String arch,int layers,long kvBytesPerToken,long vocab){this.arch=arch;this.layers=layers;this.kvBytesPerToken=kvBytesPerToken;this.vocab=vocab;}
  @Override public String toString(){return arch+" layers="+layers+" kvBytesPerToken="+kvBytesPerToken+" vocab="+vocab;}
  @Override public boolean equals(Object o){if(!(o instanceof Shape))return false;Shape x=(Shape)o;return arch.equals(x.arch)&&layers==x.layers&&kvBytesPerToken==x.kvBytesPerToken&&vocab==x.vocab;}
  @Override public int hashCode(){return Objects.hash(arch,layers,kvBytesPerToken,vocab);}
 }
 /** Reads every metadata pair (bounded) and derives KV-cache size per token and vocabulary size. */
 public static Shape shape(InputStream in)throws IOException{
  DataInput d=new LittleEndian(in);
  byte[] magic=new byte[4];d.readFully(magic);
  if(magic[0]!='G'||magic[1]!='G'||magic[2]!='U'||magic[3]!='F')throw new IOException("Not a GGUF file");
  int version=d.readInt();if(version<2||version>3)throw new IOException("Unsupported GGUF version "+version);
  d.readLong();long kv=d.readLong();if(kv<0||kv>MAX_KV)throw new IOException("Implausible GGUF metadata count");
  Map<String,long[]> nums=new HashMap<>();String arch=null;long vocab=0;
  for(long i=0;i<kv;i++){
   String key=string(d);int type=d.readInt();
   if(type==8){String v=string(d);if("general.architecture".equals(key))arch=v;continue;}
   if(type==9){int t=d.readInt();long n=d.readLong();if(n<0||n>MAX_ARRAY)throw new IOException("Implausible GGUF array length");
    if("tokenizer.ggml.tokens".equals(key))vocab=n;
    if(integer(t)&&n<=4096){long[] v=new long[(int)n];for(int j=0;j<n;j++)v[j]=readInt(d,t);nums.put(key,v);}else for(long j=0;j<n;j++)skip(d,t);
    continue;}
   if(integer(type))nums.put(key,new long[]{readInt(d,type)});else skip(d,type);
  }
  if(arch==null)throw new IOException("GGUF file has no general.architecture");
  long[] blocks=nums.get(arch+".block_count");if(blocks==null||blocks.length!=1||blocks[0]<=0||blocks[0]>1024)throw new IOException("GGUF file has no valid block_count");
  int layers=(int)blocks[0];long[] embd=nums.get(arch+".embedding_length");
  long perToken=0;
  // Hybrid linear-attention models (Qwen3-Next/Qwen3.5): only every full_attention_interval-th layer of the main stack
  // keeps a KV cache, unless attention.recurrent_layers lists them explicitly (llama.cpp b10000 models/qwen35.cpp).
  long[] recurrent=nums.get(arch+".attention.recurrent_layers");
  boolean interval=HYBRID_INTERVAL.contains(arch)||nums.containsKey(arch+".full_attention_interval");
  long every=layer(nums.get(arch+".full_attention_interval"),0,4),nextn=layer(nums.get(arch+".nextn_predict_layers"),0,0);
  if(every<=0)throw new IOException("Invalid full_attention_interval");
  for(int l=0;l<layers;l++){
   if(recurrent!=null?l<recurrent.length&&recurrent[l]!=0:interval&&l<layers-nextn&&(l+1)%every!=0)continue;
   long hkv=layer(nums.get(arch+".attention.head_count_kv"),l,-1),heads=layer(nums.get(arch+".attention.head_count"),l,0);
   if(hkv<0)hkv=heads; // llama.cpp: head_count_kv defaults to head_count
   if(hkv==0)continue;  // recurrent / convolution layer without KV cache (e.g. LFM2)
   long headDim=heads>0&&embd!=null?embd[0]/heads:0;
   long k=layer(nums.get(arch+".attention.key_length"),0,headDim),v=layer(nums.get(arch+".attention.value_length"),0,headDim);
   if(k<=0||v<=0)throw new IOException("Cannot determine attention head size");
   perToken=Math.addExact(perToken,Math.multiplyExact(2L,Math.multiplyExact(hkv,k+v)));
  }
  return new Shape(arch,layers,perToken,vocab);
 }
 static final Set<String> HYBRID_INTERVAL=new HashSet<>(Arrays.asList("qwen3next","qwen35","qwen35moe"));
 private static long layer(long[] v,int l,long fallback){if(v==null)return fallback;return v.length==1?v[0]:l<v.length?v[l]:fallback;}
 private static boolean integer(int t){return t<=5||t==7||t==10||t==11;} // bool arrays carry per-layer flags
 private static long readInt(DataInput d,int t)throws IOException{switch(t){case 0:case 7:return d.readUnsignedByte();case 1:return d.readByte();case 2:return d.readUnsignedShort();case 3:return d.readShort();case 4:return d.readInt()&0xffffffffL;case 5:return d.readInt();default:return d.readLong();}}
 public static Shape shape(File gguf)throws IOException{try(InputStream in=new BufferedInputStream(new FileInputStream(gguf),64*1024)){return shape(in);}}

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
