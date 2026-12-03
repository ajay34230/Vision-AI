package dev.vision.mobile;
import java.io.*;import java.util.*;
public class ModelCatalogTest {
 static int checks;static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);checks++;}
 public static void main(String[] args)throws Exception {
  // find built-in
  var big=ModelCatalog.entries().get(3);
  check(ModelCatalog.find(big.id)==big,"find built-in by id");
  check(ModelCatalog.find("nope")==null,"find unknown");
  // custom add + find + size roundtrip
  String sha="0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
  ModelCatalog.Entry c=new ModelCatalog.Entry("my-custom","custom-"+sha+".gguf","user-provided","user-provided",12345L,4*ModelCatalog.GIB,2*ModelCatalog.GIB,sha,"Custom","Q4_K_M");
  ModelCatalog.addCustomEntry(c);
  check(ModelCatalog.find(c.id)==c,"find custom by id");
  check(ModelCatalog.find(c.file)==c,"find custom by file");
  check(ModelCatalog.customEntries().size()==1,"custom count");
  String ser=ModelCatalog.serializeCustom();
  ModelCatalog.clearCustomEntries();
  check(ModelCatalog.customEntries().isEmpty(),"cleared");
  ModelCatalog.deserializeCustom(ser);
  check(ModelCatalog.customEntries().size()==1,"deserialized count");
  check(ModelCatalog.customEntries().get(0).bytes==12345L,"exact size preserved");
  check(ModelCatalog.customEntries().get(0).id.equals(c.id),"id preserved");
  // duplicate id rejection
  try{ModelCatalog.addCustomEntry(new ModelCatalog.Entry(c.id,"other.gguf","u","u",1,ModelCatalog.GIB,ModelCatalog.GIB/2,sha,"Custom","Q4_K_M"));throw new AssertionError("dup id accepted");}catch(IllegalArgumentException e){checks++;}
  // filename collision with built-in
  try{ModelCatalog.addCustomEntry(new ModelCatalog.Entry("zzz",ModelCatalog.entries().get(0).file,"u","u",1,ModelCatalog.GIB,ModelCatalog.GIB/2,sha,"Custom","Q4_K_M"));throw new AssertionError("collision accepted");}catch(IllegalArgumentException e){checks++;}
  // invalid id delimiter
  try{ModelCatalog.addCustomEntry(new ModelCatalog.Entry("bad|id","custom-"+sha+".gguf","u","u",1,ModelCatalog.GIB,ModelCatalog.GIB/2,sha,"Custom","Q4_K_M"));throw new AssertionError("delimiter accepted");}catch(IllegalArgumentException e){checks++;}
  // bad sha
  try{ModelCatalog.addCustomEntry(new ModelCatalog.Entry("x2","custom-"+sha+".gguf","u","u",1,ModelCatalog.GIB,ModelCatalog.GIB/2,"zzzz", "Custom","Q4_K_M"));throw new AssertionError("bad sha accepted");}catch(IllegalArgumentException e){checks++;}
  // negative bytes
  try{ModelCatalog.addCustomEntry(new ModelCatalog.Entry("x3","custom-"+sha+".gguf","u","u",-1,ModelCatalog.GIB,ModelCatalog.GIB/2,sha,"Custom","Q4_K_M"));throw new AssertionError("negative bytes accepted");}catch(IllegalArgumentException e){checks++;}
  // zero/negative minRam
  try{ModelCatalog.addCustomEntry(new ModelCatalog.Entry("x4","custom-"+sha+".gguf","u","u",1,0,0,sha,"Custom","Q4_K_M"));throw new AssertionError("zero ram accepted");}catch(IllegalArgumentException e){checks++;}
  // remove
  ModelCatalog.Entry toRemove=ModelCatalog.customEntries().get(0);
  ModelCatalog.removeCustomEntry(toRemove);
  check(ModelCatalog.find(toRemove.id)==null,"removed");
  // recommend excludes zero-byte custom
  ModelCatalog.Entry zero=new ModelCatalog.Entry("zero","custom-"+sha+".gguf","u","u",0L,ModelCatalog.GIB,ModelCatalog.GIB/2,sha,"Custom","Q4_K_M");
  // add via bypass? addCustomEntry allows bytes=0; but collision now? file same as before removed, ok
  ModelCatalog.addCustomEntry(zero);
  check(ModelCatalog.recommend(8*ModelCatalog.GIB,4*ModelCatalog.GIB,8*ModelCatalog.GIB,true)!=zero,"zero-byte not recommended");
  ModelCatalog.clearCustomEntries();
  // corrupted catalogue deserialization
  ModelCatalog.deserializeCustom("{not json");
  check(ModelCatalog.customEntries().isEmpty(),"corrupted ignored");
  ModelCatalog.deserializeCustom("{\"v\":1,\"custom\":[{broken}]}");
  check(ModelCatalog.customEntries().isEmpty(),"broken ignored");
  // legacy pipe fallback
  String legacy="legacy-id|legacy.gguf|p|d|5000|2147483648|1073741824|"+sha+"|Custom";
  ModelCatalog.deserializeCustom(legacy);
  check(ModelCatalog.customEntries().size()==1,"legacy parsed");
  check(ModelCatalog.customEntries().get(0).bytes==5000L,"legacy size");
  ModelCatalog.clearCustomEntries();
  // digest maxBytes enforcement
  byte[] data={'G','G','U','F',3,0,0,0,1,2,3,4};
  try{ModelCatalog.digestGguf(new ByteArrayInputStream(data),9);throw new AssertionError("limit not enforced");}catch(IOException e){checks++;}
  System.out.println("ModelCatalogTest passed "+checks+" checks");
 }
}
