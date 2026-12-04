package dev.vision.mobile;
import java.util.*;
public final class StudioUiTest {
 private static int count;
 private static void ok(boolean value,String label){if(!value)throw new AssertionError(label);count++;}
 public static void main(String[] args)throws Exception{
  ok(!StudioUi.wide(360),"phone");ok(!StudioUi.wide(719),"threshold below");ok(StudioUi.wide(720),"tablet threshold");ok(StudioUi.wide(1024),"tablet");
  ok(new HashSet<>(Arrays.asList(StudioUi.PAGES)).size()==StudioUi.PAGES.length,"unique routes");
  List<String> entries=Arrays.asList("skills/Web.md","agents/java.md","rules/WEB.md","agents/other.md");
  ok(StudioUi.filter(entries," WEB ").equals(Arrays.asList("rules/WEB.md","skills/Web.md")),"trim and case-insensitive");
  ok(StudioUi.filter(entries,"none").isEmpty(),"no matches");ok(StudioUi.filter(entries,null).size()==4,"null query");
  List<String> many=new ArrayList<>();for(int i=0;i<121;i++)many.add("file"+i);
  ok(StudioUi.page(many,0).size()==60,"first page");ok(StudioUi.page(many,60).size()==60,"second page");ok(StudioUi.page(many,120).equals(Arrays.asList("file120")),"last page");ok(StudioUi.page(many,500).isEmpty(),"large offset");ok(StudioUi.page(many,-1).size()==60,"negative offset");
  ok(Arrays.equals(StudioUi.progress("File 1 / 12: app.java"),new int[]{0,12}),"no premature completed file");ok(Arrays.equals(StudioUi.progress("File 12 / 12: app.java"),new int[]{11,12}),"last file not yet saved");ok(Arrays.equals(StudioUi.progress("Batch completed: 12 files. Not compiled or tested."),new int[]{12,12}),"completion");
  for(String bad:Arrays.asList("File 0 / 5: x","File 7 / 5: x","File 1 / 13: x","File 1 / 0: x","Batch paused; resume from saved checkpoint.","Planning approved file queue","Batch completed: 13 files. Not compiled or tested.","Batch completed: 0 files. Not compiled or tested.","Model response says File 2 / 4: x"))ok(StudioUi.progress(bad)==null,bad);
  for(boolean dark:new boolean[]{true,false}){StudioUi.Palette p=new StudioUi.Palette(dark);ok(StudioUi.contrast(0xffffffff,p.grad1)>=4.5&&StudioUi.contrast(0xffffffff,p.grad2)>=4.5,"white text on gradient buttons");for(int c:new int[]{p.danger,p.warning,p.info,p.success})ok(StudioUi.contrast(c,p.surface)>=3,"severity colours visible");}
  for(boolean dark:new boolean[]{true,false}){StudioUi.Palette p=new StudioUi.Palette(dark);for(int bg:new int[]{p.bg,p.surface,p.field}){ok(StudioUi.contrast(p.ink,bg)>=4.5,"normal text contrast");ok(StudioUi.contrast(p.muted,bg)>=4.5,"muted text contrast");}ok(StudioUi.contrast(p.onAccent,p.accent)>=4.5,"button text contrast");}
  // 06.08/06.10: five primary destinations in the required order; every section belongs to exactly one of them.
  ok(Arrays.asList(StudioUi.PRIMARY).equals(Arrays.asList("Chat","Projects","Models","Activity","Settings")),"primary navigation");
  Set<String> covered=new HashSet<>();for(String p:StudioUi.PRIMARY)for(String sec:StudioUi.sections(p)){ok(covered.add(sec),"section in one destination: "+sec);ok(StudioUi.primaryOf(sec).equals(p),"primaryOf "+sec);}
  ok(covered.equals(new HashSet<>(Arrays.asList(StudioUi.PAGES))),"every section reachable from primary navigation");
  ok(StudioUi.sections("Chat")[0].equals("Agent")&&StudioUi.sectionLabel("Agent").equals("Chat")&&StudioUi.sectionLabel("Results").equals("Output"),"labels");
  for(String p:StudioUi.PRIMARY)ok(!StudioUi.glyph(p).equals("·")&&!PremiumCore.nav(p,true).equals(p),"primary has glyph and Hindi label: "+p);
  ok(StudioUi.transferLine("MODEL_DOWNLOAD","m.gguf","FAILED",5_000_000,10_000_000,0,"HTTP 503").equals("Download • m.gguf • Failed • 5.0 MB / 10.0 MB\n  HTTP 503"),"transfer line: "+StudioUi.transferLine("MODEL_DOWNLOAD","m.gguf","FAILED",5_000_000,10_000_000,0,"HTTP 503"));
  ok(StudioUi.transferLine("MODEL_IMPORT","x.gguf","INSTALLED",2_000_000_000L,2_000_000_000L,0,"old").equals("Import • x.gguf • Installed • 2.00 GB / 2.00 GB"),"no stale error on success");
  for(String page:StudioUi.PAGES)ok(!StudioUi.glyph(page).equals("·"),"route has glyph: "+page);
  ok(!StudioUi.showsTabs("Chat")&&StudioUi.showsTabs("Projects")&&!StudioUi.showsTabs("Activity")&&StudioUi.primaryOf("Tools").equals("Chat")&&StudioUi.sectionLabel("Tools").equals("Agent tools"),"chat pages via drawer, not tabs");
  {java.util.TimeZone z=java.util.TimeZone.getTimeZone("Asia/Kolkata");java.util.Calendar c=java.util.Calendar.getInstance(z);c.set(2026,11,4,10,30,0);long now=c.getTimeInMillis();
  {String r=StudioUi.imageReply("image-20261204-101500-42.png","Image ready • seed 42");ok(r.startsWith("[[image:image-20261204-101500-42.png]]"),"image marker");ok("image-20261204-101500-42.png".equals(StudioUi.imageFile(r)),"image file parsed");ok(StudioUi.withoutImage(r).equals("Image ready • seed 42"),"caption kept");
   ok(StudioUi.imageFile("[[image:../../shared_prefs/x.xml]]\nhi")==null&&StudioUi.withoutImage("[[image:../x.png]] hi").equals("[[image:../x.png]] hi"),"path tricks rejected and left as text");
   ok(StudioUi.imageFile("Plain reply")==null&&StudioUi.imageFile(null)==null&&StudioUi.imageFile("[[image:animation-20261204-101500-7.gif")==null,"no marker");
   ok("animation-20261204-101500-7.gif".equals(StudioUi.imageFile("[[image:animation-20261204-101500-7.gif]]")),"animation marker");
   boolean threw=false;try{StudioUi.imageReply("evil/../a.png","x");}catch(IllegalArgumentException ex){threw=true;}ok(threw,"only Vision names can be written");}
   c.set(2026,11,4,0,0,1);ok(StudioUi.dateGroup(c.getTimeInMillis(),now,z).equals("Today"),"today");
   c.set(2026,11,3,23,59,59);ok(StudioUi.dateGroup(c.getTimeInMillis(),now,z).equals("Yesterday"),"yesterday "+StudioUi.dateGroup(c.getTimeInMillis(),now,z));
   c.set(2026,11,3,0,0,0);ok(StudioUi.dateGroup(c.getTimeInMillis(),now,z).equals("Yesterday"),"yesterday start");
   c.set(2026,10,29,12,0,0);ok(StudioUi.dateGroup(c.getTimeInMillis(),now,z).equals("Previous 7 days"),"week");
   c.set(2026,10,10,12,0,0);ok(StudioUi.dateGroup(c.getTimeInMillis(),now,z).equals("Previous 30 days"),"month");
   c.set(2026,7,15,12,0,0);ok(StudioUi.dateGroup(c.getTimeInMillis(),now,z).equals("August 2026"),"older "+StudioUi.dateGroup(c.getTimeInMillis(),now,z));
   ok(StudioUi.dateGroup(now+60_000,now,z).equals("Today"),"clock skew: future counts as today");}
  ok(StudioUi.replyPreview(null).startsWith("No output"),"empty preview");ok(StudioUi.replyPreview("").startsWith("No output"),"empty string preview");ok(StudioUi.replyPreview("hello").equals("hello"),"small output unchanged");ok(StudioUi.replyPreview("x".repeat(6000)).length()==6000,"limit unchanged");ok(StudioUi.replyPreview("x".repeat(6001)).endsWith("Open full output in Results."),"long output linked to full result");String unicode=StudioUi.replyPreview("x".repeat(5999)+"😀abc");ok(!Character.isHighSurrogate(unicode.charAt(5998))&&unicode.charAt(5999)=='\n',"do not split surrogate pair");
  ok(StudioUi.editorInfo("",false).equals("1 line  ·  0 chars  ·  No unsaved changes"),"empty editor");ok(StudioUi.editorInfo("a\nb\n",true).equals("3 lines  ·  4 chars  ·  Unsaved changes"),"dirty multiline editor");
  ok(StudioUi.providerLabel(false,"","coder").contains("not configured"),"missing endpoint");ok(StudioUi.providerLabel(true,"local"," ").contains("not configured"),"missing model");ok(StudioUi.providerLabel(true,"local","coder").contains("connection unverified"),"do not claim verified connection");ok(StudioUi.providerLabel(true,"local","coder").startsWith("Local only"),"local mode label");
  for(boolean dark:new boolean[]{true,false}){StudioUi.Palette p=new StudioUi.Palette(dark);for(int bg:new int[]{p.bg,p.surface,p.field,p.heroStart,p.heroEnd}){ok(StudioUi.contrast(p.accentText,bg)>=4.5,"accent text contrast");ok(StudioUi.contrast(p.ink,bg)>=4.5,"ink contrast on new surfaces");ok(StudioUi.contrast(p.muted,bg)>=4.5,"muted contrast on new surfaces");}}
  ok(StudioUi.routeLine("","",false,null).startsWith("No model selected"),"route none");
  ok(StudioUi.routeLine(EmbeddedEngine.ENDPOINT,"qwen",true,"qwen").equals("On-device • qwen • loaded • local-only"),"route embedded loaded");
  ok(StudioUi.routeLine(EmbeddedEngine.ENDPOINT,"qwen",false,null).contains("not loaded")&&StudioUi.routeLine(EmbeddedEngine.ENDPOINT,"qwen",false,null).contains("blocked"),"embedded needs local-only");
  ok(StudioUi.routeLine("https://api.example.com/v1/chat/completions","m",false,null).equals("Online provider • api.example.com • m"),"route online");
  ok(StudioUi.routeLine("https://api.example.com/v1/chat/completions","m",true,null).contains("blocked"),"online blocked when local-only");
  ok(StudioUi.routeLine("http://127.0.0.1:8080/v1/chat/completions","m",true,null).startsWith("Local server • 127.0.0.1"),"route local server");
  ok(StudioUi.chatError(new java.io.IOException("Provider returned HTTP 401")).startsWith("The provider rejected the API key")&&StudioUi.chatError(new java.io.IOException("Provider returned HTTP 401")).endsWith("(Provider returned HTTP 401)"),"401 advice keeps original");
  ok(StudioUi.chatError(new java.io.IOException("Provider returned HTTP 429")).contains("rate-limiting"),"429");ok(StudioUi.chatError(new java.io.IOException("Provider returned HTTP 503")).contains("server error"),"5xx");
  ok(StudioUi.chatError(new java.net.UnknownHostException("api.x")).contains("No internet"),"offline");ok(StudioUi.chatError(new java.io.IOException("Load the selected local model first")).contains("tap Load"),"load first");
  ok(StudioUi.chatError(new java.io.IOException("Embedded model requires local-only mode")).contains("Local-only"),"local-only");ok(StudioUi.chatError(new java.io.IOException("weird")).equals("weird"),"unknown error unchanged");
  ok(StudioUi.chatError(new NullPointerException()).equals("NullPointerException"),"no message");
  {String ui=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),java.nio.charset.StandardCharsets.UTF_8);
  ok(ui.contains("consolidateSettings();\n  for(Map.Entry<String,LinearLayout> e:pages.entrySet())")&&ui.contains("moveTo(localMode);moveTo(teamAuto);")&&ui.contains("moveTo(rememberChat);moveTo(streamChat);moveTo(saveChat);")&&ui.contains("moveTo(autosave);"),"options consolidated into Settings");
  ok(!ui.contains("button(\"Embedded inference settings\""),"inference settings only in Settings");}
  System.out.println("StudioUiTest: "+count+" checks passed (display logic only, not Android UI)");
 }
}
