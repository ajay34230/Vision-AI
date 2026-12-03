package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** 05.04/05.13: GGUF architecture detection and refusal of models the bundled runtime cannot load. */
public class ModelCompatTest {
 static int checks;
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);checks++;}
 interface Body{void run()throws Exception;}
 static void fails(Body b,String why,String contains){try{b.run();}catch(Exception e){if(contains!=null&&(e.getMessage()==null||!e.getMessage().contains(contains)))throw new AssertionError(why+": wrong message "+e.getMessage());checks++;return;}throw new AssertionError("expected failure: "+why);}
 public static void main(String[] args)throws Exception{
  check("qwen2".equals(ModelCompat.architecture(new ByteArrayInputStream(GgufFixture.header("qwen2",0)))),"reads architecture");
  check("lfm2".equals(ModelCompat.architecture(new ByteArrayInputStream(GgufFixture.header("lfm2",3)))),"skips preceding array metadata");
  check(ModelCompat.architecture(new ByteArrayInputStream(GgufFixture.header(null,1)))==null,"absent architecture is null");
  byte[] h=GgufFixture.header("qwen2",0);
  fails(()->ModelCompat.architecture(new ByteArrayInputStream(Arrays.copyOf(h,h.length-3))),"truncated header",null);
  fails(()->ModelCompat.architecture(new ByteArrayInputStream("NOTGGUF.........".getBytes())),"bad magic","Not a GGUF");
  byte[] bad=h.clone();bad[16]=(byte)0xff;bad[23]=(byte)0x7f; // kv count absurd
  fails(()->ModelCompat.architecture(new ByteArrayInputStream(bad)),"implausible kv count","Implausible");
  check(ModelCompat.supported("qwen2")&&ModelCompat.supported("gemma3")&&ModelCompat.supported("lfm2"),"catalogue runtimes present");
  check(ModelCompat.supported("qwen35")&&ModelCompat.RUNTIME.contains("b10000"),"05.05: runtime b10000 loads Qwen3.5");
  for(String no:new String[]{"bert","t5encoder","t5","clip","llada","dream","eagle3","gemma-embedding","unknown","futurearch"})check(!ModelCompat.supported(no),"non-generative/unverified excluded: "+no);
  // catalogue: every entry's architecture is loadable by the pinned runtime; the gate still exists for future entries
  ModelCatalog.Entry q35=ModelCatalog.find("Qwen3.5-0.8B-Instruct-GGUF");
  for(ModelCatalog.Entry e:ModelCatalog.entries())if(!ModelCatalog.isCustom(e))check(ModelCompat.catalogArchitecture(e)!=null&&!ModelCompat.catalogUnsupported(e),"catalogue entry loadable: "+e.id);
  check(ModelCompat.unsupportedArch("futurearch")&&!ModelCompat.unsupportedArch("qwen35")&&!ModelCompat.unsupportedArch(null),"gate logic");
  check(!ModelCatalogueAudit.compatibilityLabel(q35).equals("NEEDS NEWER NATIVE RUNTIME"),"Qwen3.5 no longer labelled unsupported");
  ModelCatalog.Entry rec=ModelCatalog.recommend(64L*ModelCatalog.GIB,32L*ModelCatalog.GIB,1L<<40,true);
  check(rec!=null&&!ModelCompat.catalogUnsupported(rec),"recommendation never picks an unloadable model: "+(rec==null?null:rec.id));
  Path dir=Files.createTempDirectory("vision-compat");
  try{
   // load path: EmbeddedEngine refuses before touching the native backend
   boolean[] touched={false};
   EmbeddedEngine engine=new EmbeddedEngine(new EmbeddedEngine.Backend(){
    public void load(String p){touched[0]=true;} public void unload(){} public void prepare(){}
    public EmbeddedEngine.Result generate(String p,int c,int o,int t){throw new UnsupportedOperationException();} public void cancel(){}});
   File f35=dir.resolve("q35.gguf").toFile();Files.write(f35.toPath(),GgufFixture.header("futurearch",1));
   fails(()->engine.load("q35",f35),"unsupported architecture refused at load","futurearch");
   check(!touched[0]&&engine.loaded()==null,"native backend never called for unsupported model");
   File none=dir.resolve("none.gguf").toFile();Files.write(none.toPath(),GgufFixture.header(null,0));
   fails(()->engine.load("none",none),"missing architecture refused","no general.architecture");
   File ok=dir.resolve("ok.gguf").toFile();Files.write(ok.toPath(),GgufFixture.header("gemma3",2));
   engine.load("ok",ok);check(touched[0]&&"ok".equals(engine.loaded()),"supported architecture loads");
  }finally{try(var all=Files.walk(dir)){all.sorted(Comparator.reverseOrder()).forEach(p->p.toFile().delete());}}
  System.out.println("ModelCompatTest passed "+checks+" checks");
 }
}
