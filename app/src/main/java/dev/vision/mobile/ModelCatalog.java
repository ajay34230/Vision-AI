package dev.vision.mobile;
import java.io.*;
import java.security.*;
import java.util.*;
public final class ModelCatalog {
 public static final long GIB=1024L*1024*1024;
 public static final class Entry {
  public final String id,file,page,download,sha256,license;public final long bytes,minRam,minAvailable;
  Entry(String size,long bytes,long minRam,long minAvailable,String sha){this(size,bytes,minRam,minAvailable,sha,"Apache-2.0");}
  Entry(String size,long bytes,long minRam,long minAvailable,String sha,String license){
   id="Qwen2.5-Coder-"+size+"-Instruct-GGUF";
   file="qwen2.5-coder-"+size.toLowerCase(Locale.ROOT)+"-instruct-q4_k_m.gguf";
   page="https://huggingface.co/Qwen/"+id;download=page+"/resolve/main/"+file;
   this.bytes=bytes;this.minRam=minRam;this.minAvailable=minAvailable;sha256=sha;this.license=license;
  }
 }
 private static final List<Entry> MODELS=Collections.unmodifiableList(Arrays.asList(
  new Entry("0.5B",491_000_000L,3*GIB, GIB+GIB/2,"1d9614638d18024d0fbb36575a15f1302a3adf044df10345688ec4f6e1c4ff32"),
  new Entry("1.5B",1_120_000_000L,5*GIB, 3*GIB,"cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046"),
  new Entry("3B",2_100_000_000L,8*GIB,4*GIB,"724fb256bec1ff062b2f65e4569e871ad2e95ab2a3989723d1769c54294730b7","Qwen Research"),
  new Entry("7B",4_680_000_000L,12*GIB,7*GIB,"509287f78cb4d4cf6b3843734733b914b2c158e43e22a7f4bf5e963800894d3c")
 ));
 public static List<Entry> entries(){return MODELS;}
 public static Entry find(String id){for(Entry e:MODELS)if(e.id.equalsIgnoreCase(id)||e.file.equalsIgnoreCase(id))return e;return null;}
 public static boolean researchOnly(Entry e){return !e.license.equals("Apache-2.0");}
 public static String requirements(Entry e){return "ARM64 CPU • Android 8+ (Vision) • "+e.minRam/GIB+" GiB physical RAM • "+(e.minAvailable/(double)GIB)+" GiB available RAM • ~"+String.format(Locale.ROOT,"%.1f",(e.bytes+512L*1024*1024)/(double)GIB)+" GiB free storage • GPU not required (CPU backend)";}
 public static boolean fits(Entry e,long total,long available,long storage,boolean arm64){return arm64&&total>=e.minRam&&available>=e.minAvailable&&storage>=e.bytes+512L*1024*1024;}
 public static Entry recommend(long total,long available,long storage,boolean arm64){Entry best=null;for(Entry e:MODELS)if(!researchOnly(e)&&fits(e,total,available,storage,arm64))best=e;return best;}
 /** Stream verification; does not load the file into RAM. Reject oversize or non-GGUF files. */
 public static String digestGguf(InputStream stream,long maxBytes)throws IOException {
  if(stream==null||maxBytes<8)throw new IOException("Invalid model input");
  try(InputStream in=stream){MessageDigest hash=MessageDigest.getInstance("SHA-256");byte[] header=new byte[8];int at=0;while(at<header.length){int n=in.read(header,at,header.length-at);if(n<=0)throw new IOException("Truncated GGUF header");at+=n;}
   if(header[0]!='G'||header[1]!='G'||header[2]!='U'||header[3]!='F'||header[4]<2||header[4]>3||header[5]!=0||header[6]!=0||header[7]!=0)throw new IOException("Unsupported GGUF header");
   hash.update(header);long total=8;byte[] buf=new byte[128*1024];int n;while((n=in.read(buf))!=-1){if(n==0)continue;if(n>maxBytes-total)throw new IOException("Model exceeds allowed size");hash.update(buf,0,n);total+=n;}
   StringBuilder hex=new StringBuilder();for(byte b:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));return hex.toString();
  }catch(NoSuchAlgorithmException ex){throw new IOException(ex);}
 }
 public static boolean verify(Entry e,InputStream stream)throws IOException{return e.sha256.equals(digestGguf(stream,e.bytes+32*1024*1024));}
}
