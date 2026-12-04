package dev.vision.mobile;
import java.io.*;import java.security.*;import java.util.*;import java.util.regex.*;
public final class ModelCatalog {
 public static final long GIB=1024L*1024*1024;
 public static final long MAX_CUSTOM_BYTES=16L*GIB;
 public static final class Entry {
  public final String id,file,page,download,sha256,license,quant;public final long bytes,minRam,minAvailable;
  public Entry(String id,String file,String page,String download,long bytes,long minRam,long minAvailable,String sha,String license){this(id,file,page,download,bytes,minRam,minAvailable,sha,license,"Q4_K_M");}
  public Entry(String id,String file,String page,String download,long bytes,long minRam,long minAvailable,String sha,String license,String quant){this.id=id;this.file=file;this.page=page;this.download=download;this.bytes=bytes;this.minRam=minRam;this.minAvailable=minAvailable;sha256=sha;this.license=license;this.quant=quant;}
 }
 private static final List<Entry> MODELS=Collections.unmodifiableList(Arrays.asList(
  new Entry("Qwen2.5-Coder-0.5B-Instruct-GGUF","qwen2.5-coder-0.5b-instruct-q4_k_m.gguf","https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF","https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF/resolve/ebb2015119c907b064c512bf053e945850b5875f/qwen2.5-coder-0.5b-instruct-q4_k_m.gguf",491_400_064L,3*GIB,GIB+GIB/2,"1d9614638d18024d0fbb36575a15f1302a3adf044df10345688ec4f6e1c4ff32","Apache-2.0","Q4_K_M"),
  new Entry("Qwen2.5-Coder-1.5B-Instruct-GGUF","qwen2.5-coder-1.5b-instruct-q4_k_m.gguf","https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF","https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/f86cb2c1fa58255f8052cc32aeede1b7482d4361/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",1_117_320_768L,5*GIB,3*GIB,"cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046","Apache-2.0","Q4_K_M"),
  new Entry("Qwen2.5-Coder-3B-Instruct-GGUF","qwen2.5-coder-3b-instruct-q4_k_m.gguf","https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct-GGUF","https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct-GGUF/resolve/f74adce6aa16316c625447af059dbebe4983757c/qwen2.5-coder-3b-instruct-q4_k_m.gguf",2_104_932_800L,8*GIB,4*GIB,"724fb256bec1ff062b2f65e4569e871ad2e95ab2a3989723d1769c54294730b7","Qwen Research","Q4_K_M"),
  new Entry("Qwen2.5-Coder-7B-Instruct-GGUF","qwen2.5-coder-7b-instruct-q4_k_m.gguf","https://huggingface.co/Qwen/Qwen2.5-Coder-7B-Instruct-GGUF","https://huggingface.co/Qwen/Qwen2.5-Coder-7B-Instruct-GGUF/resolve/13fb94bfda8c8cf22497dc57b78f391a9acb426a/qwen2.5-coder-7b-instruct-q4_k_m.gguf",4_683_073_536L,12*GIB,7*GIB,"509287f78cb4d4cf6b3843734733b914b2c158e43e22a7f4bf5e963800894d3c","Apache-2.0","Q4_K_M"),
  new Entry("Qwen3.5-0.8B-Instruct-GGUF","qwen3.5-0.8b-q4_k_m.gguf","https://huggingface.co/unsloth/Qwen3.5-0.8B-GGUF","https://huggingface.co/unsloth/Qwen3.5-0.8B-GGUF/resolve/6ab461498e2023f6e3c1baea90a8f0fe38ab64d0/Qwen3.5-0.8B-Q4_K_M.gguf",532_517_120L,2*GIB,GIB,"bd258782e35f7f458f8aced1adc053e6e92e89bc735ba3be89d38a06121dc517","Apache-2.0","Q4_K_M"),
  new Entry("Qwen3.5-2B-Instruct-GGUF","qwen3.5-2b-q4_k_m.gguf","https://huggingface.co/unsloth/Qwen3.5-2B-GGUF","https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/f6d5376be1edb4d416d56da11e5397a961aca8ae/Qwen3.5-2B-Q4_K_M.gguf",1_280_835_840L,4*GIB,2*GIB,"aaf42c8b7c3cab2bf3d69c355048d4a0ee9973d48f16c731c0520ee914699223","Apache-2.0","Q4_K_M"),
  new Entry("LFM2-1.2B-Instruct-GGUF","lfm2-1.2b-q4_k_m.gguf","https://huggingface.co/LiquidAI/LFM2-1.2B-GGUF","https://huggingface.co/LiquidAI/LFM2-1.2B-GGUF/resolve/5399e76c648f4eb8c053feb1ab747277dea5bf8b/LFM2-1.2B-Q4_K_M.gguf",730_893_248L,3*GIB,GIB+GIB/2,"55175400e3f509a9616227afeffd58d87e80b9f628a5d3d54ada884d85221fed","LFM1.0","Q4_K_M"),
  new Entry("Gemma-3-1B-IT-GGUF","gemma-3-1b-it-q4_k_m.gguf","https://huggingface.co/ggml-org/gemma-3-1b-it-GGUF","https://huggingface.co/ggml-org/gemma-3-1b-it-GGUF/resolve/f9c28bcd85737ffc5aef028638d3341d49869c27/gemma-3-1b-it-Q4_K_M.gguf",806_058_240L,3*GIB,GIB+GIB/2,"8ccc5cd1f1b3602548715ae25a66ed73fd5dc68a210412eea643eb20eb75a135","Gemma","Q4_K_M"),
  new Entry("DeepSeek-R1-Distill-Qwen-1.5B-GGUF","deepseek-r1-distill-qwen-1.5b-q4_0.gguf","https://huggingface.co/ggml-org/DeepSeek-R1-Distill-Qwen-1.5B-Q4_0-GGUF","https://huggingface.co/ggml-org/DeepSeek-R1-Distill-Qwen-1.5B-Q4_0-GGUF/resolve/13473bfed142c4ee3c087f6140fe4911b4ddf9fb/deepseek-r1-distill-qwen-1.5b-q4_0.gguf",1_066_227_008L,4*GIB,2*GIB,"0d3f4820ee66ab44884b8176f17371eb1baa1d63df15740ffd5873d9e03e8978","MIT","Q4_0")
 ));
 /** Non-text models (image generation). Never offered for chat, recommendations or team roles; downloadable and verifiable like the rest. */
 private static final List<Entry> AUX=Collections.unmodifiableList(Arrays.asList(ImageGen.SDXS));
 public static List<Entry> auxiliary(){return AUX;}
 /** Text and auxiliary models: everything the downloader and vault may handle. */
 public static synchronized List<Entry> all(){List<Entry> l=new ArrayList<>(entries());l.addAll(AUX);return Collections.unmodifiableList(l);}
 public static boolean known(Entry e){return e!=null&&(AUX.contains(e)||entries().contains(e));}
 /** Like {@link #find} but also matches auxiliary models. */
 public static Entry findAny(String id){Entry e=find(id);if(e!=null||id==null)return e;for(Entry x:AUX)if(x.id.equalsIgnoreCase(id)||x.file.equalsIgnoreCase(id))return x;return null;}
 public static boolean researchOnly(Entry e){return e.license.equals("Qwen Research");}
 private static final List<Entry> CUSTOM=new ArrayList<>();
 public static synchronized List<Entry> entries(){List<Entry> all=new ArrayList<>(MODELS);all.addAll(CUSTOM);return Collections.unmodifiableList(all);}
 /** Suffix appended to user-supplied custom model IDs. */
 public static final String CUSTOM_SUFFIX="-Custom-GGUF";
 public static final int MAX_ID=64, MAX_USER_ID=MAX_ID-CUSTOM_SUFFIX.length();
 public static final long MAX_RAM=256L*GIB;
 /**
  * Single validator for every custom-entry path (UI registration, JSON and legacy deserialization).
  * Returns null when valid, otherwise a short reason. Collisions are checked against built-ins and {@code others}.
  */
 public static String validateCustom(Entry e,List<Entry> others){
  if(e==null)return "null entry";
  if(e.id==null||e.id.isEmpty()||e.id.length()>MAX_ID)return "invalid id length";
  if(!e.id.matches("[A-Za-z0-9][A-Za-z0-9._ -]{0,63}"))return "invalid id chars";
  if(e.file==null||e.file.isEmpty()||e.file.length()>128||e.file.contains("/")||e.file.contains("\\")||e.file.contains("..")||e.file.startsWith("."))return "invalid file";
  if(!e.file.toLowerCase(Locale.ROOT).endsWith(".gguf"))return "invalid extension";
  if(e.sha256==null||!e.sha256.matches("[0-9a-f]{64}"))return "SHA-256 must be 64 lowercase hex chars";
  if(e.bytes<0||e.bytes>MAX_CUSTOM_BYTES)return "invalid bytes";
  if(e.minRam<=0||e.minRam>MAX_RAM)return "invalid minRam";
  if(e.minAvailable<0||e.minAvailable>e.minRam)return "invalid minAvailable";
  if(e.license==null||e.license.isEmpty()||e.license.length()>64)return "invalid license";
  if(e.quant==null||e.quant.isEmpty()||e.quant.length()>32)return "invalid quant";
  if(e.page!=null&&e.page.length()>512||e.download!=null&&e.download.length()>512)return "invalid source";
  for(Entry x:AUX)if(x.id.equalsIgnoreCase(e.id)||x.file.equalsIgnoreCase(e.file)||x.sha256.equalsIgnoreCase(e.sha256))return "collides with built-in model";
  for(Entry x:MODELS)if(x.id.equalsIgnoreCase(e.id)||x.file.equalsIgnoreCase(e.file)||x.sha256.equalsIgnoreCase(e.sha256))return "collides with built-in model";
  if(others!=null)for(Entry x:others){if(x==e)continue;if(x.id.equalsIgnoreCase(e.id))return "duplicate custom id";if(x.file.equalsIgnoreCase(e.file))return "duplicate custom file";if(x.sha256.equalsIgnoreCase(e.sha256))return "duplicate custom entry";}
  return null;
 }
 /**
  * Builds a custom entry from user input with overflow-safe RAM conversion and bounded ID length.
  * @throws IllegalArgumentException with a user-readable reason
  */
 public static Entry customFromInput(String userId,String sha,String ramGib){
  String id=userId==null?"":userId.trim();String hash=sha==null?"":sha.trim().toLowerCase(Locale.ROOT);
  if(id.isEmpty()||id.length()>MAX_USER_ID||!id.matches("[A-Za-z0-9][A-Za-z0-9._ -]*"))throw new IllegalArgumentException("Model ID must be 1-"+MAX_USER_ID+" letters, digits, space, dot, dash or underscore");
  if(!hash.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("SHA-256 must be 64 hex characters");
  long gib;try{gib=Long.parseLong(ramGib==null?"":ramGib.trim());}catch(NumberFormatException ex){throw new IllegalArgumentException("Invalid RAM value");}
  if(gib<=0||gib>MAX_RAM/GIB)throw new IllegalArgumentException("RAM must be between 1 and "+MAX_RAM/GIB+" GiB");
  long minRam=Math.multiplyExact(gib,GIB);
  return new Entry(id+CUSTOM_SUFFIX,"custom-"+hash+".gguf","user-provided","user-provided",0L,minRam,minRam/2,hash,"Custom","Unknown");
 }
 public static boolean isCustom(Entry e){synchronized(ModelCatalog.class){return CUSTOM.contains(e);}}
 public static synchronized void addCustomEntry(Entry e){
  String why=validateCustom(e,CUSTOM);
  if(why!=null)throw new IllegalArgumentException("Invalid custom entry: "+why);
  CUSTOM.add(e);
 }
 /** Atomically swaps a registered custom entry for an updated one (e.g. with its verified size). */
 public static synchronized void replaceCustomEntry(Entry old,Entry updated){
  int i=CUSTOM.indexOf(old);if(i<0)throw new IllegalArgumentException("Custom entry not registered");
  List<Entry> others=new ArrayList<>(CUSTOM);others.remove(i);
  String why=validateCustom(updated,others);if(why!=null)throw new IllegalArgumentException("Invalid custom entry: "+why);
  CUSTOM.set(i,updated);
 }
 public static synchronized List<Entry> customEntries(){return Collections.unmodifiableList(new ArrayList<>(CUSTOM));}
 public static synchronized void clearCustomEntries(){CUSTOM.clear();}
 public static synchronized void removeCustomEntry(Entry e){CUSTOM.remove(e);}
 public static synchronized String serializeCustom(){
  StringBuilder sb=new StringBuilder();sb.append("{\"v\":1,\"custom\":[");
  for(int i=0;i<CUSTOM.size();i++){if(i>0)sb.append(',');Entry e=CUSTOM.get(i);sb.append('{');
   sb.append("\"id\":").append(json(e.id)).append(',');
   sb.append("\"file\":").append(json(e.file)).append(',');
   sb.append("\"page\":").append(json(e.page)).append(',');
   sb.append("\"download\":").append(json(e.download)).append(',');
   sb.append("\"bytes\":").append(e.bytes).append(',');
   sb.append("\"minRam\":").append(e.minRam).append(',');
   sb.append("\"minAvailable\":").append(e.minAvailable).append(',');
   sb.append("\"sha256\":").append(json(e.sha256)).append(',');
   sb.append("\"license\":").append(json(e.license)).append(',');
   sb.append("\"quant\":").append(json(e.quant));
   sb.append('}');}
  sb.append("]}");return sb.toString();
 }
 public static synchronized void deserializeCustom(String data){
  CUSTOM.clear();if(data==null||data.trim().isEmpty())return;
  String s=data.trim();
  if(!s.startsWith("{")){tryLegacy(s);return;}
  int arrStart=s.indexOf('[');int arrEnd=s.lastIndexOf(']');
  if(arrStart<0||arrEnd<arrStart)return;
  String body=s.substring(arrStart+1,arrEnd).trim();
  if(body.isEmpty())return;
  // split top-level objects
  List<String> objs=new ArrayList<>();int depth=0,start=-1;boolean inStr=false,esc=false;
  for(int i=0;i<body.length();i++){char c=body.charAt(i);if(esc){esc=false;continue;}if(c=='\\'){esc=true;continue;}if(c=='"'){inStr=!inStr;continue;}if(inStr)continue;if(c=='{'){if(depth==0)start=i;depth++;}else if(c=='}'){depth--;if(depth==0&&start>=0){objs.add(body.substring(start,i+1));start=-1;}}}
  for(String o:objs){try{
   String id=field(o,"id");String file=field(o,"file");String page=field(o,"page");String download=field(o,"download");
   long bytes=num(o,"bytes");long minRam=num(o,"minRam");long minAvailable=num(o,"minAvailable");
   String sha=field(o,"sha256");String license=field(o,"license");String quant=field(o,"quant");if(quant==null||quant.isEmpty())quant="Q4_K_M";
   if(id==null||file==null||sha==null)continue;
   String lic=license==null?"Custom":license;
   if(quant.length()>32)quant="Q4_K_M";
   Entry e=new Entry(id,file,page==null?"":page,download==null?"":download,bytes,minRam,minAvailable,sha,lic,quant);
   if(validateCustom(e,CUSTOM)==null)CUSTOM.add(e);
  }catch(Exception ignored){}}
 }
 private static String field(String o,String key){Matcher m=Pattern.compile("\""+key+"\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").matcher(o);if(!m.find())return null;return unjson(m.group(1));}
 private static long num(String o,String key){Matcher m=Pattern.compile("\""+key+"\"\\s*:\\s*(-?\\d+)").matcher(o);if(!m.find())return 0;try{return Long.parseLong(m.group(1));}catch(NumberFormatException e){return 0;}}
 private static String json(String v){if(v==null)return "null";StringBuilder sb=new StringBuilder("\"");for(int i=0;i<v.length();i++){char c=v.charAt(i);switch(c){case '"':sb.append("\\\"");break;case '\\':sb.append("\\\\");break;case '\n':sb.append("\\n");break;case '\r':sb.append("\\r");break;case '\t':sb.append("\\t");break;default:if(c<0x20)sb.append(String.format("\\u%04x", (int)c));else sb.append(c);}}sb.append('"');return sb.toString();}
 private static String unjson(String v){StringBuilder sb=new StringBuilder();int i=0;while(i<v.length()){char c=v.charAt(i);if(c=='\\'&&i+1<v.length()){char n=v.charAt(i+1);switch(n){case '"':sb.append('"');i+=2;continue;case '\\':sb.append('\\');i+=2;continue;case 'n':sb.append('\n');i+=2;continue;case 'r':sb.append('\r');i+=2;continue;case 't':sb.append('\t');i+=2;continue;case 'u':if(i+5<v.length()){try{sb.append((char)Integer.parseInt(v.substring(i+2,i+6),16));}catch(Exception e){sb.append(n);}i+=6;continue;}default:sb.append(n);i+=2;continue;}}sb.append(c);i++;}return sb.toString();}
 private static void tryLegacy(String data){for(String line2:data.split("\n")){String[] p=line2.split("\\|",-1);if(p.length<9)continue;try{Entry e=new Entry(p[0],p[1],p[2],p[3],Long.parseLong(p[4]),Long.parseLong(p[5]),Long.parseLong(p[6]),p[7],p[8]);if(validateCustom(e,CUSTOM)==null)CUSTOM.add(e);}catch(Exception ignored){}}}
 public static Entry find(String id){if(id==null)return null;for(Entry e:MODELS)if(e.id.equalsIgnoreCase(id)||e.file.equalsIgnoreCase(id))return e;for(Entry e:CUSTOM)if(e.id.equalsIgnoreCase(id)||e.file.equalsIgnoreCase(id))return e;return null;}
 public static String requirements(Entry e){return "ARM64 CPU • Android 8+ (Vision) • "+e.minRam/GIB+" GiB physical RAM • "+(e.minAvailable/(double)GIB)+" GiB available RAM • ~"+String.format(Locale.ROOT,"%.1f",(e.bytes+512L*1024*1024)/(double)GIB)+" GiB free storage • GPU not required (CPU backend)";}
 public static boolean fits(Entry e,long total,long available,long storage,boolean arm64){return fits(e,total,available,storage,arm64,EmbeddedEngine.DEFAULT_CONTEXT);}
 /** total = physical RAM ({@link #physicalRam}); available must cover both the published minimum and the runtime estimate at {@code context}. */
 public static boolean fits(Entry e,long total,long available,long storage,boolean arm64,int context){return arm64&&total>=e.minRam&&available>=requiredAvailable(e,context)&&storage>=e.bytes+512L*1024*1024;}
 /** Larger of the catalogue minimum and the 05.15 estimate (weights + KV cache at context + runtime); minimum only if the shape is unknown. */
 public static long requiredAvailable(Entry e,int context){return Math.max(e.minAvailable,ModelCompat.estimateBytes(e.bytes,ModelCompat.catalogShape(e),context));}
 private static final long[] MARKETED_GIB={1,2,3,4,6,8,10,12,16,18,20,24,32,48,64};
 /**
  * 05.14: physical RAM. ActivityManager.MemoryInfo.totalMem excludes kernel/firmware reservations (an "8 GB" phone
  * reports ~7.3 GiB), so it would fail an 8 GiB requirement. Uses advertisedMem (API 34+) when present; otherwise
  * rounds totalMem up to the next marketed size if it is within 20 % of it.
  */
 public static long physicalRam(long totalMem,long advertisedMem){
  if(advertisedMem>0)return advertisedMem;
  if(totalMem<=0)return 0;
  for(long g:MARKETED_GIB){long size=g*GIB;if(size>=totalMem)return totalMem>=size*8/10?size:totalMem;}
  return totalMem;
 }
 public static Entry recommend(long total,long available,long storage,boolean arm64){return recommend(total,available,storage,arm64,EmbeddedEngine.DEFAULT_CONTEXT);}
 public static Entry recommend(long total,long available,long storage,boolean arm64,int context){Entry best=null;for(Entry e:entries())if(!researchOnly(e)&&!ModelCompat.catalogUnsupported(e)&&e.bytes>0&&fits(e,total,available,storage,arm64,context)){if(best==null||e.bytes>best.bytes)best=e;}return best;}
 public static String digestGguf(InputStream stream,long maxBytes)throws IOException {
  if(stream==null||maxBytes<8)throw new IOException("Invalid model input");
  try(InputStream in=stream){MessageDigest hash=MessageDigest.getInstance("SHA-256");byte[] header=new byte[8];int at=0;while(at<header.length){int n=in.read(header,at,header.length-at);if(n<=0)throw new IOException("Truncated GGUF header");at+=n;}
   if(header[0]!='G'||header[1]!='G'||header[2]!='U'||header[3]!='F'||header[4]<2||header[4]>3||header[5]!=0||header[6]!=0||header[7]!=0)throw new IOException("Unsupported GGUF header");
   hash.update(header);long total=8;byte[] buf=new byte[128*1024];int n;while((n=in.read(buf))!=-1){if(n==0)continue;if(total+n>maxBytes)throw new IOException("Model exceeds allowed size");hash.update(buf,0,n);total+=n;}
   StringBuilder hex=new StringBuilder();for(byte b:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));return hex.toString();
  }catch(NoSuchAlgorithmException ex){throw new IOException(ex);}
 }
 public static boolean verify(Entry e,InputStream stream)throws IOException{return e.sha256.equals(digestGguf(stream,e.bytes>0?e.bytes+32*1024*1024:MAX_CUSTOM_BYTES));}
}