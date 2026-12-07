package dev.vision.mobile;
import java.io.File;import java.nio.file.Files;import java.util.*;
public class ClusterStatusTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 public static void main(String[] a)throws Exception{
  File d=Files.createTempDirectory("cs").toFile();File f=new File(d,"status");
  ok(ClusterStatus.read(f).state.equals("stopped"),"no file means stopped");
  ClusterStatus s=new ClusterStatus();s.state="running";s.port=50052;s.pid=77;s.engine=true;s.master="192.168.1.9";s.accepted=3;s.bytesIn=1234567890123L;s.ramFreeGb=2.5;s.bwGbps=11.25;s.event("one");s.event("two\nthree");s.write(f);
  ClusterStatus r=ClusterStatus.read(f);ok(r.state.equals("running")&&r.port==50052&&r.pid==77&&r.engine&&r.master.equals("192.168.1.9")&&r.accepted==3&&r.bytesIn==1234567890123L&&r.ramFreeGb==2.5&&r.bwGbps==11.25,"fields round trip");
  ok(r.events.equals(Arrays.asList("one","two three")),"events kept, newlines flattened");
  ok(r.shown(System.currentTimeMillis())=="running"||r.shown(System.currentTimeMillis()).equals("running"),"fresh file shows running");
  ok(r.shown(System.currentTimeMillis()+10_000).equals("stopped"),"a file nobody refreshes for 5 s means the process died: shown as stopped");
  for(int i=0;i<100;i++)s.event("e"+i);ok(s.events.size()==30&&s.events.get(29).equals("e99"),"only the newest 30 events kept");
  Files.write(f.toPath(),new byte[70000]);ok(ClusterStatus.read(f).state.equals("stopped"),"an oversized file is ignored");
  Files.write(f.toPath(),"garbage \\u12 ===".getBytes());ok(ClusterStatus.read(f).state.equals("stopped"),"a damaged file is ignored");
  File t=new File(d,"trusted");ClusterStatus.writeTrusted(t,Arrays.asList("192.168.1.9","8.8.8.8","10.0.0.2","192.168.1.9","bad"));
  ok(ClusterStatus.readTrusted(t).equals(Arrays.asList("10.0.0.2","192.168.1.9")),"only private, unique, sorted addresses are stored: "+ClusterStatus.readTrusted(t));
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("ClusterStatusTest passed");}
}
