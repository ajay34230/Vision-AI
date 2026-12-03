package dev.vision.mobile;
import java.util.*;
public final class StudioUiTest {
 private static int count;
 private static void ok(boolean value,String label){if(!value)throw new AssertionError(label);count++;}
 public static void main(String[] args){
  ok(!StudioUi.wide(360),"phone");ok(!StudioUi.wide(719),"threshold below");ok(StudioUi.wide(720),"tablet threshold");ok(StudioUi.wide(1024),"tablet");
  ok(new HashSet<>(Arrays.asList(StudioUi.PAGES)).size()==9,"unique routes");
  List<String> entries=Arrays.asList("skills/Web.md","agents/java.md","rules/WEB.md","agents/other.md");
  ok(StudioUi.filter(entries," WEB ").equals(Arrays.asList("rules/WEB.md","skills/Web.md")),"trim and case-insensitive");
  ok(StudioUi.filter(entries,"none").isEmpty(),"no matches");ok(StudioUi.filter(entries,null).size()==4,"null query");
  List<String> many=new ArrayList<>();for(int i=0;i<121;i++)many.add("file"+i);
  ok(StudioUi.page(many,0).size()==60,"first page");ok(StudioUi.page(many,60).size()==60,"second page");ok(StudioUi.page(many,120).equals(Arrays.asList("file120")),"last page");ok(StudioUi.page(many,500).isEmpty(),"large offset");ok(StudioUi.page(many,-1).size()==60,"negative offset");
  ok(Arrays.equals(StudioUi.progress("File 1 / 12: app.java"),new int[]{0,12}),"no premature completed file");ok(Arrays.equals(StudioUi.progress("File 12 / 12: app.java"),new int[]{11,12}),"last file not yet saved");ok(Arrays.equals(StudioUi.progress("Batch completed: 12 files. Not compiled or tested."),new int[]{12,12}),"completion");
  for(String bad:Arrays.asList("File 0 / 5: x","File 7 / 5: x","File 1 / 13: x","File 1 / 0: x","Batch paused; resume from saved checkpoint.","Planning approved file queue","Batch completed: 13 files. Not compiled or tested.","Batch completed: 0 files. Not compiled or tested.","Model response says File 2 / 4: x"))ok(StudioUi.progress(bad)==null,bad);
  for(boolean dark:new boolean[]{true,false}){StudioUi.Palette p=new StudioUi.Palette(dark);for(int bg:new int[]{p.bg,p.surface,p.field}){ok(StudioUi.contrast(p.ink,bg)>=4.5,"normal text contrast");ok(StudioUi.contrast(p.muted,bg)>=4.5,"muted text contrast");}ok(StudioUi.contrast(p.onAccent,p.accent)>=4.5,"button text contrast");}
  Set<String> routes=new HashSet<>(Arrays.asList(StudioUi.PHONE_PAGES));routes.addAll(Arrays.asList(StudioUi.MORE_PAGES));ok(routes.equals(new HashSet<>(Arrays.asList(StudioUi.PAGES))),"phone navigation covers all workspaces");ok(StudioUi.PHONE_PAGES.length+StudioUi.MORE_PAGES.length==routes.size(),"no duplicate routes");
  for(String page:StudioUi.PAGES)ok(!StudioUi.glyph(page).equals("·"),"route has glyph: "+page);
  ok(StudioUi.replyPreview(null).startsWith("No output"),"empty preview");ok(StudioUi.replyPreview("").startsWith("No output"),"empty string preview");ok(StudioUi.replyPreview("hello").equals("hello"),"small output unchanged");ok(StudioUi.replyPreview("x".repeat(6000)).length()==6000,"limit unchanged");ok(StudioUi.replyPreview("x".repeat(6001)).endsWith("Open full output in Results."),"long output linked to full result");String unicode=StudioUi.replyPreview("x".repeat(5999)+"😀abc");ok(!Character.isHighSurrogate(unicode.charAt(5998))&&unicode.charAt(5999)=='\n',"do not split surrogate pair");
  ok(StudioUi.editorInfo("",false).equals("1 line  ·  0 chars  ·  No unsaved changes"),"empty editor");ok(StudioUi.editorInfo("a\nb\n",true).equals("3 lines  ·  4 chars  ·  Unsaved changes"),"dirty multiline editor");
  ok(StudioUi.providerLabel(false,"","coder").contains("not configured"),"missing endpoint");ok(StudioUi.providerLabel(true,"local"," ").contains("not configured"),"missing model");ok(StudioUi.providerLabel(true,"local","coder").contains("connection unverified"),"do not claim verified connection");ok(StudioUi.providerLabel(true,"local","coder").startsWith("Local only"),"local mode label");
  for(boolean dark:new boolean[]{true,false}){StudioUi.Palette p=new StudioUi.Palette(dark);for(int bg:new int[]{p.bg,p.surface,p.field,p.heroStart,p.heroEnd}){ok(StudioUi.contrast(p.accentText,bg)>=4.5,"accent text contrast");ok(StudioUi.contrast(p.ink,bg)>=4.5,"ink contrast on new surfaces");ok(StudioUi.contrast(p.muted,bg)>=4.5,"muted contrast on new surfaces");}}
  System.out.println("StudioUiTest: "+count+" checks passed (display logic only, not Android UI)");
 }
}
