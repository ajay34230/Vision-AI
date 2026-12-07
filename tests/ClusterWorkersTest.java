package dev.vision.mobile;
import java.io.File;import java.nio.file.Files;import java.util.*;
public class ClusterWorkersTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 static boolean bad(String s){try{ClusterWorkers.fromInput(s);return false;}catch(java.io.IOException e){return true;}}
 public static void main(String[] a)throws Exception{
  ClusterWorkers.Worker w=ClusterWorkers.fromInput(" 192.168.1.30:50052 ");
  ok(w.hostPort.equals("192.168.1.30:50052")&&w.name.isEmpty(),"typed host:port accepted");
  ClusterWorkers.Worker l=ClusterWorkers.fromInput("privatelm://worker?host=192.168.1.31&port=50052&name=Galaxy+S10&ram=6.00&bw=11.50&id=abc");
  ok(l.hostPort.equals("192.168.1.31:50052")&&l.name.equals("Galaxy S10")&&l.ramGb==6.0&&l.bwGbps==11.5,"pairing link accepted with name, RAM and bandwidth");
  ok(bad("8.8.8.8:50052")&&bad("example.com:50052")&&bad("192.168.1.30")&&bad("192.168.1.30:0")&&bad("192.168.1.30:abc")&&bad("")&&bad(null),"public, named, portless and bad-port inputs refused");
  List<ClusterWorkers.Worker> list=ClusterWorkers.add(new ArrayList<>(),w);list=ClusterWorkers.add(list,l);
  ok(list.size()==2,"two workers added");
  list=ClusterWorkers.add(list,new ClusterWorkers.Worker("192.168.1.30:50052","renamed","",4,0));
  ok(list.size()==2&&list.get(0).name.equals("renamed"),"same address replaces the entry, no duplicate");
  List<ClusterWorkers.Worker> full=new ArrayList<>();for(int i=0;i<ClusterWorkers.MAX;i++)full=ClusterWorkers.add(full,new ClusterWorkers.Worker("192.168.1."+(10+i)+":50052","","",0,0));
  boolean refused=false;try{ClusterWorkers.add(full,new ClusterWorkers.Worker("192.168.1.99:50052","","",0,0));}catch(java.io.IOException e){refused=true;}
  ok(refused,"ninth worker refused");
  ok(ClusterWorkers.remove(list,"192.168.1.31:50052").size()==1,"remove by address");
  File d=Files.createTempDirectory("cw").toFile();File f=new File(d,"w.tsv");
  ClusterWorkers.write(f,list);
  List<ClusterWorkers.Worker> back=ClusterWorkers.read(f);
  ok(back.size()==2&&back.get(1).name.equals("Galaxy S10")&&back.get(1).bwGbps==11.5,"saved and read back");
  Files.write(f.toPath(),"8.8.8.8:50052\tbad\t\t1\t1\n192.168.1.40:50052\tok\t\t2\t3\nnot a line\n".getBytes());
  List<ClusterWorkers.Worker> filtered=ClusterWorkers.read(f);
  ok(filtered.size()==1&&filtered.get(0).hostPort.equals("192.168.1.40:50052"),"public and damaged lines skipped on read");
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("ClusterWorkersTest passed");}
}
