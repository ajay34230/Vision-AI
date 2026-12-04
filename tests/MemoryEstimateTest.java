package dev.vision.mobile;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** 05.14 physical RAM and 05.15 KV-cache/runtime memory estimates. */
public class MemoryEstimateTest {
 static int checks;static final long G=ModelCatalog.GIB,MI=1024*1024;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 // ---- tiny GGUF writer
 static final class W{ByteArrayOutputStream o=new ByteArrayOutputStream();int n;ByteArrayOutputStream kv=new ByteArrayOutputStream();
  void str(OutputStream s,String v)throws IOException{byte[] b=v.getBytes(StandardCharsets.UTF_8);s.write(le(8,b.length));s.write(b);}
  W s(String k,String v)throws IOException{str(kv,k);kv.write(le(4,8));str(kv,v);n++;return this;}
  W u(String k,long v)throws IOException{str(kv,k);kv.write(le(4,4));kv.write(le(4,v));n++;return this;}
  W arr(String k,long... v)throws IOException{str(kv,k);kv.write(le(4,9));kv.write(le(4,5));kv.write(le(8,v.length));for(long x:v)kv.write(le(4,x));n++;return this;}
  W tokens(int count)throws IOException{str(kv,"tokenizer.ggml.tokens");kv.write(le(4,9));kv.write(le(4,8));kv.write(le(8,count));for(int i=0;i<count;i++)str(kv,"t"+i);n++;return this;}
  byte[] bytes()throws IOException{o.write(new byte[]{'G','G','U','F'});o.write(le(4,3));o.write(le(8,0));o.write(le(8,n));o.write(kv.toByteArray());return o.toByteArray();}
 }
 static byte[] le(int n,long v){ByteBuffer b=ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN);if(n==4)b.putInt((int)v);else b.putLong(v);return b.array();}
 static ModelCompat.Shape shape(byte[] b)throws IOException{return ModelCompat.shape(new ByteArrayInputStream(b));}
 static boolean fails(byte[] b){try{shape(b);return false;}catch(IOException e){return true;}}

 public static void main(String[] a)throws Exception{
  // Qwen2.5-0.5B-like: scalar heads, head size from embedding_length/head_count; tokens array may precede arch.
  ModelCompat.Shape q=shape(new W().tokens(100).s("general.architecture","qwen2").u("qwen2.block_count",24).u("qwen2.embedding_length",896).u("qwen2.attention.head_count",14).u("qwen2.attention.head_count_kv",2).bytes());
  ok(q.layers==24&&q.kvBytesPerToken==12288&&q.vocab==100,"qwen2 shape "+q);
  // head_count_kv absent → equals head_count (MHA)
  ok(shape(new W().s("general.architecture","llama").u("llama.block_count",2).u("llama.embedding_length",64).u("llama.attention.head_count",4).bytes()).kvBytesPerToken==2*2*4*(16+16),"MHA default");
  // LFM2-like hybrid: per-layer kv heads with zeros (conv layers carry no KV cache)
  ModelCompat.Shape l=shape(new W().s("general.architecture","lfm2").u("lfm2.block_count",4).u("lfm2.embedding_length",2048).u("lfm2.attention.head_count",32).arr("lfm2.attention.head_count_kv",0,8,0,8).bytes());
  ok(l.kvBytesPerToken==2L*2*8*(64+64),"hybrid only counts attention layers "+l);
  // Gemma-3-like explicit key/value length
  ok(shape(new W().s("general.architecture","gemma3").u("gemma3.block_count",26).u("gemma3.embedding_length",1152).u("gemma3.attention.head_count",4).u("gemma3.attention.head_count_kv",1).u("gemma3.attention.key_length",256).u("gemma3.attention.value_length",256).bytes()).kvBytesPerToken==26624,"gemma3 = measured 26624");
  // Qwen3.5-like hybrid: 8 layers, interval 4 → layers 3 and 7 keep KV; explicit recurrent_layers overrides
  ok(shape(new W().s("general.architecture","qwen35").u("qwen35.block_count",8).u("qwen35.embedding_length",1024).u("qwen35.attention.head_count",8).u("qwen35.attention.head_count_kv",2).u("qwen35.attention.key_length",256).u("qwen35.attention.value_length",256).u("qwen35.full_attention_interval",4).bytes()).kvBytesPerToken==2*2L*2*512,"qwen35 interval");
  ok(shape(new W().s("general.architecture","qwen35").u("qwen35.block_count",8).u("qwen35.embedding_length",1024).u("qwen35.attention.head_count",8).u("qwen35.attention.head_count_kv",2).u("qwen35.attention.key_length",256).u("qwen35.attention.value_length",256).bytes()).kvBytesPerToken==2*2L*2*512,"qwen35 default interval 4");
  ok(fails(new W().s("general.architecture","qwen35").u("qwen35.block_count",8).u("qwen35.attention.key_length",8).u("qwen35.attention.value_length",8).u("qwen35.attention.head_count_kv",1).u("qwen35.full_attention_interval",0).bytes()),"interval 0 rejected");
  ok(fails(new W().s("general.architecture","qwen2").bytes()),"missing block_count");
  ok(fails(new W().u("x.block_count",2).bytes()),"missing architecture");
  ok(shape(new W().s("general.architecture","mamba").u("mamba.block_count",2).bytes()).kvBytesPerToken==0,"recurrent model: no KV cache");
  ok(fails(new W().s("general.architecture","x").u("x.block_count",2).u("x.attention.head_count",4).bytes()),"heads but no head size");
  ok(fails("GGUX....".getBytes()),"not GGUF");

  // Every loadable catalogue model has a shape; host-measured llama.cpp KV/compute sizes are reproduced.
  for(ModelCatalog.Entry e:ModelCatalog.entries())ok(ModelCompat.catalogUnsupported(e)||ModelCompat.catalogShape(e)!=null,"shape for "+e.id);
  ModelCompat.Shape ds=ModelCompat.catalogShape(ModelCatalog.find("DeepSeek-R1-Distill-Qwen-1.5B-GGUF"));
  ok(ds.kvBytesPerToken*2048==56*MI,"DeepSeek KV at 2048 = 56 MiB measured");
  ok(ModelCompat.catalogShape(ModelCatalog.find("Gemma-3-1B-IT-GGUF")).kvBytesPerToken*2048==52*MI,"Gemma KV 8+44 MiB measured");
  ok(ModelCompat.catalogShape(ModelCatalog.find("LFM2-1.2B-Instruct-GGUF")).kvBytesPerToken*2048==24*MI,"LFM2 KV 24 MiB measured");
  long compute=ds.vocab*ModelCompat.UBATCH*4;ok(compute<=74.94*MI&&compute>73*MI,"compute buffer ~74.94 MiB measured");
  long est=ModelCompat.estimateBytes(1_000_000_000L,ds,4096);
  ok(est==1_000_000_000L+28672L*4096+151936L*512+ModelCompat.RUNTIME_OVERHEAD,"estimate formula");
  ok(ModelCompat.estimateBytes(1,null,4096)==-1&&ModelCompat.estimateText(1,null,4096).contains("unavailable"),"unknown shape");
  ok(ModelCompat.estimateText(1_000_000_000L,ds,4096).contains("4096-token context"),"text names context");

  // requiredAvailable / fits use the configured context.
  ModelCatalog.Entry q7=ModelCatalog.find("Qwen2.5-Coder-7B-Instruct-GGUF");
  for(int c:new int[]{512,4096,8192})ok(ModelCatalog.requiredAvailable(q7,c)>=q7.minAvailable&&ModelCatalog.requiredAvailable(q7,c)>=ModelCompat.estimateBytes(q7.bytes,ModelCompat.catalogShape(q7),c),"required >= both");
  ModelCatalog.Entry q05=ModelCatalog.find("Qwen2.5-Coder-0.5B-Instruct-GGUF");
  ok(ModelCatalog.fits(q05,4*G,2*G,4*G,true,4096)&&!ModelCatalog.fits(q05,4*G,1*G,4*G,true,4096),"fits respects available");

  // memoryRefusal: estimate-dominated refusal suggests lowering context; minimum-dominated does not.
  ok(ModelCompat.memoryRefusal(q05.minAvailable,q05.bytes,ModelCompat.catalogShape(q05),4096,2*G)==null,"enough RAM");
  String big=ModelCompat.memoryRefusal(0,3*G,ds,8192,2*G);ok(big!=null&&big.contains("lower the context")&&big.contains("Estimated RAM"),"estimate refusal: "+big);
  String min=ModelCompat.memoryRefusal(2*G,100*MI,ds,512,1*G);ok(min!=null&&min.contains("needs 2.00 GiB")&&!min.contains("lower the context"),"minimum refusal: "+min);

  // 05.14 physical RAM
  ok(ModelCatalog.physicalRam((long)(7.3*G),0)==8*G,"7.3 GiB usable → 8 GiB device");
  ok(ModelCatalog.physicalRam((long)(3.6*G),0)==4*G,"3.6 → 4");
  ok(ModelCatalog.physicalRam((long)(5.6*G),0)==6*G,"5.6 → 6");
  ok(ModelCatalog.physicalRam(4*G,0)==4*G,"exact");
  ok(ModelCatalog.physicalRam((long)(4.5*G),0)==(long)(4.5*G),"not within 20% of 6 → unchanged");
  ok(ModelCatalog.physicalRam((long)(7.3*G),12*G)==12*G,"advertisedMem wins");
  ok(ModelCatalog.physicalRam(0,0)==0,"unknown");

  // Wiring in the activity.
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")));
  ok(ui.contains("ModelCompat.memoryRefusal(entry.minAvailable,ModelCompat.residentWeights(entry,file.length()),shape,ModelCompat.loadCheckContext(context),info.availMem)")&&ui.contains("ModelClient.EMBEDDED.load(entry.id,file,fromStorage)")&&ui.contains("offerLowMemory(entry,refusal,context)"),"load checks real file at configured context (up to the size checked at load)");
  // Big models streamed from storage (AirLLM-style).
  ModelCatalog.Entry sbig=ModelCatalog.find("Qwen3-Coder-30B-A3B-Streamed-GGUF"),dense=ModelCatalog.find("Qwen2.5-Coder-14B-Instruct-Streamed-GGUF"),small=ModelCatalog.find("LFM2.5-1.2B-Instruct-GGUF");
  ok(sbig!=null&&dense!=null&&ModelCompat.streamed(sbig)&&ModelCompat.streamed(dense)&&!ModelCompat.streamed(small),"streamed models marked");
  ok(ModelCompat.residentWeights(sbig,sbig.bytes)==ModelCompat.STREAM_WORKING_SET&&ModelCompat.residentWeights(small,small.bytes)==small.bytes,"only a working set of streamed weights counts as resident");
  long need=ModelCatalog.requiredAvailable(sbig,4096);ok(need<4L*ModelCatalog.GIB&&need>=ModelCompat.STREAM_WORKING_SET,"18.6 GB streamed model needs under 4 GiB free: "+need);
  ok(ModelCatalog.fits(sbig,12L*ModelCatalog.GIB,5L*ModelCatalog.GIB,30L*ModelCatalog.GIB,true,4096)&&!ModelCatalog.fits(sbig,12L*ModelCatalog.GIB,5L*ModelCatalog.GIB,10L*ModelCatalog.GIB,true,4096),"streamed model still needs the storage for its file");
  ModelCatalog.Entry rec=ModelCatalog.recommend(16L*ModelCatalog.GIB,12L*ModelCatalog.GIB,100L*ModelCatalog.GIB,true,4096);ok(rec!=null&&!ModelCompat.streamed(rec),"recommendation never picks a slow streamed model: "+(rec==null?null:rec.id));
  ok(ModelHub.family(sbig).equals("Streamed")&&java.util.Arrays.asList(ModelHub.FAMILIES).contains("Streamed")&&ModelCatalogueAudit.compatibilityLabel(sbig).contains("VERY SLOW"),"streamed filter chip and honest label");
  ok(ui.contains("!ModelCompat.streamed(e))c.add(")&&ui.contains("Run a big model from storage?"),"team roles skip streamed models; first load asks");
  ok(ui.contains("ModelCatalog.recommend(physical,mem.availMem,free,arm,context)")&&ui.contains("m.advertisedMem"),"hub uses physical RAM and context");
  ok(!ui.contains("info.totalMem<entry.minRam"),"no raw totalMem gate");
  System.out.println("MemoryEstimateTest passed "+checks);
 }
}
