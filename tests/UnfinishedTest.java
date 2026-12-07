package dev.vision.mobile;
import java.io.File;import java.nio.file.Files;
public class UnfinishedTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 public static void main(String[] a)throws Exception{
  File d=Files.createTempDirectory("uf").toFile();File f=new File(d,"u");
  ok(Unfinished.load(f)==null,"nothing saved means nothing restored");
  Unfinished.save(f,"c1","Write a poem\nabout rain","Rain falls\nsoftly — ✓");
  Unfinished.Saved s=Unfinished.load(f);ok(s!=null&&s.conversation.equals("c1")&&s.user.equals("Write a poem\nabout rain")&&s.partial.equals("Rain falls\nsoftly — ✓")&&s.time>0,"text, newlines and unicode round trip");
  Unfinished.save(f,"c1","Write a poem","Rain falls softly and then more");ok(Unfinished.load(f).partial.endsWith("more"),"a newer save replaces the old one");
  ok(Unfinished.restored(Unfinished.load(f)).startsWith("Rain falls softly and then more\n\n⏸ This reply was interrupted")&&Unfinished.restored(Unfinished.load(f)).contains("\"continue\""),"restored text keeps the partial and says how to go on");
  Unfinished.save(f,"c1","Hi","");ok(Unfinished.restored(Unfinished.load(f)).contains("nothing had been written yet"),"no partial text is stated honestly");
  StringBuilder big=new StringBuilder();for(int i=0;i<300000;i++)big.append('x');Unfinished.save(f,"c","u",big.toString());ok(Unfinished.load(f).partial.length()==Unfinished.MAX,"very long partial is capped");
  Unfinished.clear(f);ok(Unfinished.load(f)==null&&!f.exists(),"clear removes it");
  Files.write(f.toPath(),"\u0000garbage".getBytes());ok(Unfinished.load(f)==null,"a damaged file is ignored");
  Unfinished.save(f,"c","   ","text");ok(Unfinished.load(f)==null,"no user message means nothing to restore");
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("UnfinishedTest passed");}
}
