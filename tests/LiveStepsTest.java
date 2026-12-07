package dev.vision.mobile;
import java.util.*;
/** Live reply view: code blocks fold into step lines with an arrow, a short description and running/done state. */
public class LiveStepsTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 public static void main(String[] a){
  String r="Here is your website.\n\n**index.html**\n```html\n<!doctype html>\n<html>\n<body></body>\n</html>\n```\n\nNow the styles in style.css:\n```css\n.logo {\n  font-size: 1.75rem;\n}\n.nav-links {\n  display: flex;";
  String live=LiveSteps.collapse(r,Collections.emptySet());
  ok(live.startsWith("Here is your website."),"prose shown as written");
  ok(live.contains("✓ ▸ Step 1 · index.html · HTML · 4 lines"),"finished block: ✓, closed arrow, file, language, size:\n"+live);
  ok(live.contains("● ▸ Step 2 · style.css · CSS · writing… 5 lines"),"block being written: ●, writing…");
  ok(!live.contains("font-size")&&!live.contains("<html>"),"no raw code while closed");
  String open=LiveSteps.collapse(r,new HashSet<>(Arrays.asList(2)));
  ok(open.contains("● ▾ Step 2 · style.css")&&open.contains("   font-size: 1.75rem;")&&!open.contains("<html>"),"tapping step 2 shows its lines, step 1 stays closed");
  ok(LiveSteps.stepOf("● ▾ Step 2 · style.css · CSS · writing… 5 lines")==2&&LiveSteps.stepOf("Here is")==-1,"step lines are recognised for tapping");
  StringBuilder big=new StringBuilder("```js\n");for(int i=0;i<100;i++)big.append("line").append(i).append('\n');big.append("```");
  String o=LiveSteps.collapse(big.toString(),new HashSet<>(Arrays.asList(1)));
  ok(o.contains("… 70 earlier lines")&&o.contains("   line99")&&!o.contains("line69\n"),"opened long block shows only its last 30 lines");
  ok(LiveSteps.collapse("Just an answer, no code.",null).equals("Just an answer, no code."),"plain answers unchanged");
  ok(LiveSteps.steps(r)==2,"step count");
  StringBuilder huge=new StringBuilder();for(int i=0;i<3000;i++)huge.append("word ").append(i).append('\n');String h=LiveSteps.collapse(huge.toString(),null);
  ok(h.length()<=LiveSteps.PROSE_TAIL*3+20&&h.contains("word 2999"),"very long prose keeps the newest text (the old 6,000-character preview froze)");
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("LiveStepsTest passed");}
}
