package dev.vision.mobile;

import java.util.*;
import java.util.function.Predicate;

/** Phase 08: Model Hub screen logic (tabs, search, family filter) kept Android-free so it is unit-tested. */
final class ModelHub {
 private ModelHub(){}
 enum Tab{AVAILABLE("Available"),INSTALLED("Installed"),TRANSFERS("Transfers"),IMPORT("Import");final String label;Tab(String l){label=l;}}
 static final String ALL="All";
 static final String MEDIA="Image & video";
 static final String[] FAMILIES={ALL,"Qwen","Gemma","LFM","DeepSeek","Streamed",MEDIA,"Custom","Other"};
 /** Picture/video models shown in the hub for a tab (they are set up and run on the Images page). */
 static List<ImageGen.Model> media(Tab tab,String query,String family,Predicate<ImageGen.Model> installed,Predicate<ImageGen.Model> transferring){List<ImageGen.Model> out=new ArrayList<>();if(tab==Tab.IMPORT||family!=null&&!family.equals(ALL)&&!family.equals(MEDIA))return out;
  for(ImageGen.Model m:ImageGen.MODELS){String hay=(m.name+" "+m.blurb+" "+(m.video?"video":"image picture")).toLowerCase(Locale.ROOT);boolean hit=true;if(query!=null)for(String w:query.trim().toLowerCase(Locale.ROOT).split("\\s+"))if(!w.isEmpty()&&!hay.contains(w))hit=false;if(!hit)continue;
   boolean inst=installed.test(m);if(tab==Tab.AVAILABLE&&inst||tab==Tab.INSTALLED&&!inst||tab==Tab.TRANSFERS&&!transferring.test(m))continue;out.add(m);}
  return out;}

 static String family(ModelCatalog.Entry e){
  if(ModelCatalog.isCustom(e))return "Custom";
  if(ModelCompat.streamed(e))return "Streamed";
  String id=e.id.toLowerCase(Locale.ROOT);
  if(id.startsWith("deepseek"))return "DeepSeek";
  if(id.startsWith("qwen"))return "Qwen";
  if(id.startsWith("gemma"))return "Gemma";
  if(id.startsWith("lfm"))return "LFM";
  return "Other";
 }
 static boolean matches(ModelCatalog.Entry e,String query){
  if(query==null||query.trim().isEmpty())return true;
  String hay=(e.id+" "+family(e)+" "+e.quant+" "+e.license+" "+ModelCompat.catalogArchitecture(e)).toLowerCase(Locale.ROOT);
  for(String w:query.trim().toLowerCase(Locale.ROOT).split("\\s+"))if(!hay.contains(w))return false;
  return true;
 }
 /**
  * AVAILABLE: catalogue models not installed; INSTALLED: installed weights (catalogue or custom);
  * TRANSFERS: anything queued, downloading, paused, verifying or failed; IMPORT: custom entries (the import form is shown above them).
  */
 static List<ModelCatalog.Entry> filter(List<ModelCatalog.Entry> all,Tab tab,String query,String family,Predicate<ModelCatalog.Entry> installed,Predicate<ModelCatalog.Entry> transferring){
  List<ModelCatalog.Entry> out=new ArrayList<>();
  for(ModelCatalog.Entry e:all){
   if(family!=null&&!family.equals(ALL)&&!family.equals(family(e)))continue;
   if(!matches(e,query))continue;
   boolean inst=installed.test(e);
   switch(tab){
    case AVAILABLE:if(inst||ModelCatalog.isCustom(e))continue;break;
    case INSTALLED:if(!inst)continue;break;
    case TRANSFERS:if(!transferring.test(e))continue;break;
    default:if(!ModelCatalog.isCustom(e))continue;
   }
   out.add(e);
  }
  return out;
 }
 static boolean transferState(ModelDownloads.State s){return s!=ModelDownloads.State.READY&&s!=ModelDownloads.State.INSTALLED;}
 static String emptyText(Tab tab,boolean filtered){
  if(filtered)return "No models match the search or family filter.";
  switch(tab){
   case AVAILABLE:return "Every catalogue model is installed.";
   case INSTALLED:return "No models installed yet. Download one from Available, or import a GGUF file.";
   case TRANSFERS:return "No downloads in progress. Finished and failed transfers are listed in Activity.";
   default:return "No custom models yet. Import a GGUF file you trust with its SHA-256 checksum.";
  }
 }
}
