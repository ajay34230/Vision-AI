package dev.vision.mobile;

/** 09.07/09.08: undo/redo coalescing, bounds, indentation and find/replace. */
public class EditHistoryTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 public static void main(String[] a){
  EditHistory h=new EditHistory();String text="";long t=1000;
  for(char c:"abc".toCharArray()){int at=text.length();text=text+c;h.record(at,"",String.valueOf(c),t+=100);}
  ok(h.canUndo()&&!h.canRedo(),"typed");
  EditHistory.Edit e=h.undo();text=EditHistory.revert(text,e);ok(text.isEmpty()&&!h.canUndo(),"typing coalesced into one step");
  e=h.redo();text=EditHistory.reapply(text,e);ok(text.equals("abc")&&!h.canRedo(),"redo");
  // Pause > 1 s starts a new step; newline is its own step.
  h.record(3,"","d",t+=5000);text+="d";h.record(4,"","\n",t+=10);text+="\n";h.record(5,"","e",t+=10);text+="e";
  text=EditHistory.revert(text,h.undo());ok(text.equals("abcd\n"),"after newline separate: "+text);
  text=EditHistory.revert(text,h.undo());ok(text.equals("abcd"),"newline undone");
  text=EditHistory.revert(text,h.undo());ok(text.equals("abc"),"pause split");
  // Backspaces coalesce.
  h.record(2,"c","",t+=10);text="ab";h.record(1,"b","",t+=10);text="a";
  text=EditHistory.revert(text,h.undo());ok(text.equals("abc"),"backspace coalesced: "+text);
  // New edit clears redo.
  h.record(3,"","x",t+=5000);ok(!h.canRedo(),"new edit clears redo");
  // Replacement (paste over selection).
  EditHistory p=new EditHistory();String s="hello world";p.record(6,"world","there",1);s="hello there";ok(EditHistory.revert(s,p.undo()).equals("hello world"),"replace undo");
  // Bounds.
  EditHistory big=new EditHistory();for(int i=0;i<EditHistory.MAX_STEPS+50;i++)big.record(0,"","\n",i*5000L);int n=0;while(big.canUndo()){big.undo();n++;}ok(n==EditHistory.MAX_STEPS,"step bound "+n);
  EditHistory huge=new EditHistory();huge.record(0,"","x".repeat(1_500_000),1);huge.record(0,"","y".repeat(1_500_000),10_000);huge.undo();ok(!huge.canUndo(),"char bound drops oldest");
  // Indentation.
  ok(EditHistory.indentAfter("  if (x) {\n",10).equals("      "),"indent after brace");
  ok(EditHistory.indentAfter("    val a = 1\n",13).equals("    "),"keep indent");
  ok(EditHistory.indentAfter("\tdef f():",9).equals("\t\t"),"tab indent after colon");
  ok(EditHistory.indentAfter("x",1).isEmpty(),"no indent");
  // Find / replace.
  String src="Foo foo FOO bar";
  ok(EditHistory.find(src,"foo",0,false)==0&&EditHistory.find(src,"foo",1,false)==4&&EditHistory.find(src,"foo",9,false)==0,"find wraps");
  ok(EditHistory.find(src,"foo",1,true)==4&&EditHistory.find(src,"baz",0,false)==-1&&EditHistory.find(src,"",0,false)==-1,"case/absent/empty");
  ok(EditHistory.count(src,"foo",false)==3&&EditHistory.count(src,"foo",true)==1,"count");
  ok(EditHistory.replaceAll(src,"foo","x",false).equals("x x x bar")&&EditHistory.replaceAll(src,"foo","x",true).equals("Foo x FOO bar"),"replace all");
  ok(EditHistory.replaceAll("aaa","a","aa",true).equals("aaaaaa"),"no re-scan of replacement");
  // UI wiring (source check).
  String ui;try{ui=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),java.nio.charset.StandardCharsets.UTF_8)+new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/dev/vision/mobile/CodeEditor.java")),java.nio.charset.StandardCharsets.UTF_8);}catch(java.io.IOException ex){throw new RuntimeException(ex);}
  ok(ui.contains("history.record(")&&ui.contains("editor.undoEdit()")&&ui.contains("editor.redoEdit()")&&ui.contains("EditHistory.indentAfter(")&&ui.contains("EditHistory.replaceAll(")&&ui.contains("autosaveEditor()"),"editor wired");
  System.out.println("EditHistoryTest passed "+checks);
 }
}
