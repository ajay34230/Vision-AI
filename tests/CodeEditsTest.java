package dev.vision.mobile;

import java.util.*;

/** Search/replace edit blocks: parsing, exact and whitespace-tolerant apply, safety, diffs. */
public class CodeEditsTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 public static void main(String[] a)throws Exception{
  String reply="Here are the changes.\n\nFILE: app/Main.kt\n```kotlin\n<<<<<<< SEARCH\nfun main() {\n    println(\"hi\")\n}\n=======\nfun main() {\n    println(greet(\"Vision\"))\n}\n>>>>>>> REPLACE\n```\n\n**FILE: `app/Greet.kt`**\n<<<<<<< SEARCH\n=======\nfun greet(n: String) = \"Hello, $n\"\n>>>>>>> REPLACE\n\nDELETE: old.txt\n";
  List<CodeEdits.Edit> e=CodeEdits.parse(reply);ok(e.size()==3&&e.get(0).path.equals("app/Main.kt")&&e.get(1).path.equals("app/Greet.kt")&&e.get(1).search.isEmpty()&&e.get(2).delete,"parse "+e.size());
  Map<String,String> files=new HashMap<>(Map.of("app/Main.kt","package app\n\nfun main() {\n    println(\"hi\")\n}\n","old.txt","x"));
  CodeEdits.Applied r=CodeEdits.apply(e,files::get,p->!p.contains(".."));
  ok(r.errors.isEmpty(),"errors "+r.errors);ok(r.files.get("app/Main.kt").equals("package app\n\nfun main() {\n    println(greet(\"Vision\"))\n}\n"),"exact replace");
  ok(r.files.get("app/Greet.kt").startsWith("fun greet")&&r.files.containsKey("old.txt")&&r.files.get("old.txt")==null,"create and delete");
  // Whitespace-tolerant match with indentation fixed
  String src="class A {\n    fun f() {\n        return 1\n    }\n}\n";
  CodeEdits.Applied w=CodeEdits.apply(CodeEdits.parse("FILE: A.kt\n<<<<<<< SEARCH\nfun f() {\n    return 1\n}\n=======\nfun f() {\n    return 2\n}\n>>>>>>> REPLACE"),p->src,p->true);
  ok(w.errors.isEmpty()&&w.files.get("A.kt").equals("class A {\n    fun f() {\n        return 2\n    }\n}\n"),"loose match reindented: "+w.files.get("A.kt"));
  // Failures change nothing and explain
  CodeEdits.Applied bad=CodeEdits.apply(CodeEdits.parse("FILE: A.kt\n<<<<<<< SEARCH\nnot there\n=======\nx\n>>>>>>> REPLACE\nFILE: ../etc/passwd\n<<<<<<< SEARCH\n=======\nx\n>>>>>>> REPLACE\nFILE: A.kt\n<<<<<<< SEARCH\n=======\nnew\n>>>>>>> REPLACE"),p->src,p->!p.contains(".."));
  ok(bad.files.isEmpty()&&bad.errors.size()==3&&bad.errors.get(0).contains("not found")&&bad.errors.get(1).contains("not allowed")&&bad.errors.get(2).contains("already exists"),"errors "+bad.errors);
  CodeEdits.Applied dup=CodeEdits.apply(CodeEdits.parse("FILE: B\n<<<<<<< SEARCH\nx = 1\n=======\nx = 2\n>>>>>>> REPLACE"),p->"x = 1\nx = 1\n",p->true);ok(dup.errors.get(0).contains("more than once"),"ambiguous refused");
  boolean threw=false;try{CodeEdits.parse("<<<<<<< SEARCH\na\n=======\nb\n>>>>>>> REPLACE");}catch(java.io.IOException ex){threw=true;}ok(threw,"block without FILE");
  threw=false;try{CodeEdits.parse("FILE: a\n<<<<<<< SEARCH\na\n=======\nb\n");}catch(java.io.IOException ex){threw=ex.getMessage().contains("REPLACE");}ok(threw,"unterminated");
  ok(CodeEdits.parse("<think>FILE: x\n<<<<<<< SEARCH</think>\nno edits").isEmpty(),"reasoning ignored");
  // Two edits in one file apply in sequence
  CodeEdits.Applied seq=CodeEdits.apply(CodeEdits.parse("FILE: s\n<<<<<<< SEARCH\na\n=======\nA\n>>>>>>> REPLACE\nFILE: s\n<<<<<<< SEARCH\nc\n=======\nC\n>>>>>>> REPLACE"),p->"a\nb\nc\n",p->true);ok("A\nb\nC\n".equals(seq.files.get("s")),"sequential "+seq.files);
  // Diff
  String before="l1\nl2\nl3\nl4\nl5\nl6\nl7\nl8\nl9\nl10\nl11\nl12\nl13\nl14\nl15\nl16\nl17\nl18\nl19\nl20\n",after=before.replace("l2\n","L2\n").replace("l18\n","l18\nnew\n");
  String d=CodeEdits.diff("f.txt",before,after);
  ok(d.startsWith("--- a/f.txt\n+++ b/f.txt\n@@ -1,5 +1,5 @@\n l1\n-l2\n+L2\n l3\n")&&d.endsWith("@@ -16,5 +16,6 @@\n l16\n l17\n l18\n+new\n l19\n l20\n"),"diff:\n"+d);
  ok(CodeEdits.diff("n",null,"a\n").equals("--- /dev/null\n+++ b/n\n@@ -0,0 +1,1 @@\n+a\n")&&CodeEdits.diff("x","same","same").isEmpty(),"new file diff:\n"+CodeEdits.diff("n",null,"a\n"));
  int[] st=CodeEdits.stats(d);ok(st[0]==2&&st[1]==1,"stats "+st[0]+"/"+st[1]);
  System.out.println("CodeEditsTest passed "+checks);
 }
}
