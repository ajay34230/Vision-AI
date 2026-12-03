package dev.vision.mobile;

import java.io.IOException;

/** 09.05: tab state, eviction, close order, moves and deletes. */
public class EditorTabsTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 public static void main(String[] a)throws Exception{
  EditorTabs t=new EditorTabs();
  EditorTabs.Tab x=t.open("src/A.kt","a");ok(t.active().equals("src/A.kt")&&x.title().equals("A.kt")&&!x.dirty(),"open");
  x.text="a2";ok(x.dirty()&&x.title().equals("A.kt ●"),"dirty marker");
  EditorTabs.Tab y=t.open("B.kt","b");ok(t.active().equals("B.kt")&&t.all().size()==2,"second tab");
  ok(t.open("src/A.kt","ignored")==x&&x.text.equals("a2")&&t.active().equals("src/A.kt"),"reopen keeps unsaved text");
  // Eviction: least recently used saved, inactive tab.
  for(int i=0;i<6;i++)t.open("f"+i+".txt","x");ok(t.all().size()==8,"full");
  t.open("g.txt","g");ok(t.all().size()==8&&t.get("B.kt")==null&&t.get("src/A.kt")!=null,"evicted LRU clean tab, kept dirty");
  for(EditorTabs.Tab k:t.all())k.text=k.text+"!";
  try{t.open("h.txt","h");ok(false,"all dirty refused");}catch(IOException expected){ok(expected.getMessage().contains("unsaved"),"all dirty refused");}
  // Close: neighbour becomes active; closing inactive keeps active.
  EditorTabs c=new EditorTabs();c.open("1","1");c.open("2","2");c.open("3","3");c.activate("2");
  ok(c.close("2").path.equals("3")&&c.active().equals("3"),"neighbour after close");ok(c.close("1")==null&&c.active().equals("3"),"inactive close");
  ok(c.close("3")==null&&c.active().isEmpty()&&c.all().isEmpty(),"last closed");
  // Moves and deletes.
  EditorTabs m=new EditorTabs();m.open("src/a/X.kt","x");m.open("src/b.kt","b");m.moved("src/a","lib/a");ok(m.get("lib/a/X.kt")!=null&&m.active().equals("src/b.kt"),"folder move");
  m.moved("src/b.kt","src/c.kt");ok(m.active().equals("src/c.kt"),"active follows move");
  ok(m.deleted("lib").equals(java.util.List.of("lib/a/X.kt"))&&m.get("lib/a/X.kt").dirty(),"deleted tab becomes unsaved buffer");
  ok(!m.anyDirty()==false,"anyDirty");m.clear();ok(m.all().isEmpty()&&m.active().isEmpty(),"clear");
  String ui=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),java.nio.charset.StandardCharsets.UTF_8);
  ok(ui.contains("tabs.open(file,text)")&&ui.contains("editor.useHistory(")&&ui.contains("renderTabs()")&&ui.contains("tabs.moved(target,to)")&&ui.contains("tabs.deleted(target)")&&ui.contains("tabs.clear()"),"tabs wired");
  System.out.println("EditorTabsTest passed "+checks);
 }
}
