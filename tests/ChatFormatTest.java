package dev.vision.mobile;

import java.util.*;

/** 07.06: reply formatting (reasoning, code fences, markdown runs). */
public class ChatFormatTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 public static void main(String[] a)throws Exception{
  ok(ChatFormat.parse(null).isEmpty()&&ChatFormat.parse("").isEmpty(),"empty");
  List<ChatFormat.Block> b=ChatFormat.parse("<think>\nplan it\n</think>\n\nHere:\n```kotlin\nfun a() = 1\n\nval b = 2\n```\nDone.");
  ok(b.size()==4,"blocks "+b);
  ok(b.get(0).kind==ChatFormat.Kind.THINK&&b.get(0).text.equals("plan it")&&!b.get(0).open,"think");
  ok(b.get(1).kind==ChatFormat.Kind.TEXT&&b.get(1).text.equals("Here:"),"text before code");
  ok(b.get(2).kind==ChatFormat.Kind.CODE&&b.get(2).language.equals("kotlin")&&b.get(2).text.equals("fun a() = 1\n\nval b = 2")&&!b.get(2).open,"code keeps blank lines");
  ok(b.get(3).text.equals("Done."),"text after");
  // Streaming / truncated forms.
  List<ChatFormat.Block> s=ChatFormat.parse("<think>still thinking");ok(s.size()==1&&s.get(0).open&&s.get(0).kind==ChatFormat.Kind.THINK,"open think");
  List<ChatFormat.Block> o=ChatFormat.parse("x\n```py\nprint(1)");ok(o.size()==2&&o.get(1).open&&o.get(1).text.equals("print(1)"),"open fence");
  ok(ChatFormat.parse("<think></think>Hi").size()==1,"empty think dropped");
  ok(ChatFormat.parse("```\ncode\n```").get(0).language.isEmpty(),"no language");
  ok(ChatFormat.parse("```<script>\nx\n```").get(0).language.isEmpty(),"odd language rejected");
  ok(ChatFormat.parse("Mid <think>x</think>").get(0).kind==ChatFormat.Kind.TEXT,"think only when leading");
  // Inline runs.
  List<ChatFormat.Run> r=ChatFormat.inline("## Title\n- **bold** and `code` and *it*\n* item\n---\n2 * 3 * 4");
  String plain=ChatFormat.plain(r);
  ok(plain.equals("Title\n• bold and code and it\n• item\n────────\n2 * 3 * 4"),"plain: "+plain);
  ok(has(r,"Title",ChatFormat.HEADING|ChatFormat.BOLD),"heading");ok(has(r,"bold",ChatFormat.BOLD),"bold");ok(has(r,"code",ChatFormat.CODE),"inline code");ok(has(r,"it",ChatFormat.ITALIC),"italic");
  ok(has(r,"\n2 * 3 * 4",0)||plain.endsWith("2 * 3 * 4"),"spaced asterisks stay literal");
  ok(ChatFormat.plain(ChatFormat.inline("**unclosed and `tick")).equals("**unclosed and `tick"),"unclosed markers literal");
  ok(ChatFormat.plain(ChatFormat.inline("snake_case_name")).equals("snake_case_name"),"underscores untouched");
  // UI wiring.
  String ui=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")),java.nio.charset.StandardCharsets.UTF_8);
  ok(ui.contains("ChatFormat.parse(")&&ui.contains("copyText(\"Code\",blk.text)")&&ui.contains("Show reasoning"),"chat renders formatted replies");
  System.out.println("ChatFormatTest passed "+checks);
 }
 static boolean has(List<ChatFormat.Run> r,String t,int style){for(ChatFormat.Run x:r)if(x.text.equals(t)&&x.style==style)return true;return false;}
}
