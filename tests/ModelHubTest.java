package dev.vision.mobile;

import java.util.*;

/** Phase 08: Model Hub tabs, search and family filter. */
public class ModelHubTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static List<String> ids(List<ModelCatalog.Entry> l){List<String> r=new ArrayList<>();for(ModelCatalog.Entry e:l)r.add(e.id);return r;}
 public static void main(String[] a)throws Exception{
  ModelCatalog.clearCustomEntries();
  String sha="ab".repeat(32);
  ModelCatalog.Entry custom=ModelCatalog.customFromInput("my-model",sha,"2");ModelCatalog.addCustomEntry(custom);
  List<ModelCatalog.Entry> all=ModelCatalog.entries();
  Set<String> installed=new HashSet<>(Arrays.asList("Gemma-3-1B-IT-GGUF",custom.id));Set<String> moving=new HashSet<>(Collections.singletonList("LFM2-1.2B-Instruct-GGUF"));
  java.util.function.Predicate<ModelCatalog.Entry> inst=e->installed.contains(e.id),tr=e->moving.contains(e.id);
  List<ModelCatalog.Entry> avail=ModelHub.filter(all,ModelHub.Tab.AVAILABLE,"",ModelHub.ALL,inst,tr);
  ok(avail.size()==all.size()-2&&!ids(avail).contains("Gemma-3-1B-IT-GGUF")&&!ids(avail).contains(custom.id),"available = not installed catalogue models");
  ok(ids(ModelHub.filter(all,ModelHub.Tab.INSTALLED,"",ModelHub.ALL,inst,tr)).equals(Arrays.asList("Gemma-3-1B-IT-GGUF",custom.id)),"installed incl. custom");
  ok(ids(ModelHub.filter(all,ModelHub.Tab.TRANSFERS,"",ModelHub.ALL,inst,tr)).equals(Collections.singletonList("LFM2-1.2B-Instruct-GGUF")),"transfers");
  ok(ids(ModelHub.filter(all,ModelHub.Tab.IMPORT,"",ModelHub.ALL,inst,tr)).equals(Collections.singletonList(custom.id)),"import tab lists custom entries");
  ok(ids(ModelHub.filter(all,ModelHub.Tab.AVAILABLE,"coder 7b",ModelHub.ALL,inst,tr)).equals(Arrays.asList("Qwen2.5-Coder-7B-Instruct-GGUF","Qwen2.5-Coder-7B-Instruct-Q3_K_M-GGUF")),"multi-word search");
  ok(ids(ModelHub.filter(all,ModelHub.Tab.AVAILABLE,"coder 7b q3_k_m",ModelHub.ALL,inst,tr)).equals(Collections.singletonList("Qwen2.5-Coder-7B-Instruct-Q3_K_M-GGUF")),"search by quantisation");
  ok(ModelHub.filter(all,ModelHub.Tab.AVAILABLE,"","LFM",inst,tr).size()==15&&ModelHub.filter(all,ModelHub.Tab.AVAILABLE,"","Streamed",inst,tr).size()==3,"LFM family and streamed chip");
  ok(ModelHub.filter(all,ModelHub.Tab.AVAILABLE,"qwen35",ModelHub.ALL,inst,tr).size()==4,"search by architecture");
  ok(ModelHub.filter(all,ModelHub.Tab.AVAILABLE,"MIT",ModelHub.ALL,inst,tr).size()>=1,"search by licence");
  ok(ModelHub.filter(all,ModelHub.Tab.AVAILABLE,"",ModelHub.ALL,inst,tr).size()==ModelHub.filter(all,ModelHub.Tab.AVAILABLE,null,null,inst,tr).size(),"null query/family = all");
  for(ModelCatalog.Entry e:ModelHub.filter(all,ModelHub.Tab.AVAILABLE,"","Qwen",inst,tr))ok(ModelHub.family(e).equals("Qwen"),"family filter");
  ok(ModelHub.family(ModelCatalog.find("DeepSeek-R1-Distill-Qwen-1.5B-GGUF")).equals("DeepSeek"),"DeepSeek not counted as Qwen");
  // 2026-12-04 owner report "no download progress": cards rebuilt while their page is visible must start polling at once
  String mainUi=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),"UTF-8");
  ok(mainUi.contains("if(card.isAttachedToWindow())uiHandler.post(poll);}"),"download cards poll even when built on a visible page");
  ok(mainUi.contains("private void beginDownload(ModelCatalog.Entry e){if(busy||BatchAgent.running()){status.setText("),"busy download start explains itself");
  // picture/video models appear in the hub (set up on the Images page)
  ok(ModelHub.media(ModelHub.Tab.AVAILABLE,"",ModelHub.ALL,m->false,m->false).size()==ImageGen.MODELS.size(),"all media models available");
  ok(ModelHub.media(ModelHub.Tab.AVAILABLE,"video",ModelHub.MEDIA,m->false,m->false).equals(Collections.singletonList(ImageGen.M_WAN)),"video search");
  ok(ModelHub.media(ModelHub.Tab.AVAILABLE,"",ModelHub.MEDIA,m->m==ImageGen.M_SDXS,m->false).size()==ImageGen.MODELS.size()-1,"installed media hidden from Available");
  ok(ModelHub.media(ModelHub.Tab.INSTALLED,"",ModelHub.ALL,m->m==ImageGen.M_SDXS,m->false).equals(Collections.singletonList(ImageGen.M_SDXS)),"installed tab");
  ok(ModelHub.media(ModelHub.Tab.TRANSFERS,"",ModelHub.ALL,m->false,m->m==ImageGen.M_TURBO).equals(Collections.singletonList(ImageGen.M_TURBO)),"transfers tab");
  ok(ModelHub.media(ModelHub.Tab.AVAILABLE,"","LFM",m->false,m->false).isEmpty()&&ModelHub.media(ModelHub.Tab.IMPORT,"",ModelHub.ALL,m->false,m->false).isEmpty(),"other families / import tab hide media");
  for(ModelCatalog.Entry e:all)ok(Arrays.asList(ModelHub.FAMILIES).contains(ModelHub.family(e)),"every model has a filter chip: "+e.id);
  ok(ModelHub.transferState(ModelDownloads.State.PAUSED)&&ModelHub.transferState(ModelDownloads.State.FAILED)&&!ModelHub.transferState(ModelDownloads.State.INSTALLED)&&!ModelHub.transferState(ModelDownloads.State.READY),"transfer states");
  for(ModelHub.Tab t:ModelHub.Tab.values()){ok(!ModelHub.emptyText(t,false).isEmpty(),"empty text "+t);}
  ok(ModelHub.emptyText(ModelHub.Tab.INSTALLED,true).contains("match"),"filtered empty text");
  String ui=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")));
  ok(!ui.contains("setTitle(\"Offline model library\")"),"oversized dialog replaced");
  ok(ui.contains("ModelHub.filter(ModelCatalog.entries(),hubTab,")&&ui.contains("private void renderHub()"),"screen renders filtered list");
  ok(ui.contains("private void refreshHub(){updateRoute();if(\"Models\".equals(currentPage))renderHub();}")&&ui.split("refreshHub\\(\\);",-1).length>=8,"hub re-renders after load/unload/delete/import/export");
  ok(ui.contains("button(\"Configure AI provider\",()->showPage(\"Providers\"))")&&StudioUi.sections("Models").length==3&&StudioUi.sections("Models")[2].equals("Cluster"),"providers and the device cluster have their own pages");
  ModelCatalog.clearCustomEntries();
  System.out.println("ModelHubTest passed "+checks);
 }
}
