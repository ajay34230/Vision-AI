import dev.vision.mobile.TransferRepository;
import dev.vision.mobile.TransferSupport;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
public class TransferSupportTest {
 static int checks;static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);checks++;}
 interface Action{void run()throws Exception;}static void rejects(Action a){try{a.run();throw new AssertionError("expected rejection");}catch(Exception e){checks++;}}
 public static void main(String[] args)throws Exception{
  // policy
  check(TransferSupport.policyAllows(TransferSupport.Policy.WIFI_ONLY,new TransferSupport.NetworkState(true,false,true)),"wifi allowed");
  check(!TransferSupport.policyAllows(TransferSupport.Policy.WIFI_ONLY,new TransferSupport.NetworkState(false,true,false)),"cellular blocked by wifi-only");
  check(TransferSupport.policyAllows(TransferSupport.Policy.CELLULAR_ALLOWED,new TransferSupport.NetworkState(false,true,true)),"cellular allowed");
  check(TransferSupport.requiresDataConfirmation(10, true),"metered confirmation");
  check(TransferSupport.requiresDataConfirmation(200L*1024*1024,false),"large confirmation");
  check(!TransferSupport.requiresDataConfirmation(10,false),"small no confirmation");
  // hosts
  check(TransferSupport.Hosts.trusted(new URL("https://huggingface.co/x")),"trusted host");
  check(!TransferSupport.Hosts.trusted(new URL("http://huggingface.co/x")),"http rejected");
  URL next=TransferSupport.Hosts.validateRedirect(new URL("https://huggingface.co/a"),"/b");
  check("huggingface.co".equals(next.getHost()),"redirect host");
  rejects(()->TransferSupport.Hosts.validateRedirect(new URL("https://huggingface.co/a"),"https://evil.com/b"));
  // ranges
  check(TransferSupport.Ranges.rangeTotal("bytes 8-11/12",8,20)==12,"range total");
  rejects(()->TransferSupport.Ranges.rangeTotal("bytes 0-11/12",8,20));
  check(TransferSupport.Ranges.partialLength(null)==0,"null partial");
  // lengths
  TransferSupport.Lengths.validateDeclared(10,20);
  rejects(()->TransferSupport.Lengths.validateDeclared(0,20));
  rejects(()->TransferSupport.Lengths.validateDeclared(21,20));
  TransferSupport.Lengths.validateChunk(5,4,10);
  rejects(()->TransferSupport.Lengths.validateChunk(5,6,10));
  TransferSupport.Lengths.validatePartial(5,10);
  rejects(()->TransferSupport.Lengths.validatePartial(11,10));
  check(TransferSupport.Lengths.truncated(10,5),"truncated");
  check(!TransferSupport.Lengths.truncated(10,10),"complete");
  Path root=Files.createTempDirectory("vision-support");
  check(TransferSupport.Lengths.enoughSpace(root.toFile(),1,1024),"space check");
  // identity
  check(TransferSupport.Identity.same("e1","e1","r1","r1",10,10),"same identity");
  check(!TransferSupport.Identity.same("e1","e2","r1","r1",10,10),"etag mismatch");
  check(!TransferSupport.Identity.same("e1","e1","r1","r2",10,10),"revision mismatch");
  check(!TransferSupport.Identity.same("e1","e1","r1","r1",10,11),"size mismatch");
  // migration
  File mroot=Files.createTempDirectory("vision-migrate").toFile();
  Files.write(new File(mroot,"model.gguf.download.part").toPath(),new byte[]{1,2,3});
  TransferRepository repo=new TransferRepository(new File(mroot,"repo"));
  int migrated=TransferSupport.Migration.migratePartials(mroot,repo);
  check(migrated==1,"migrated one partial");
  check(repo.list().size()==1,"repository has operation");
  check(repo.list().get(0).state==TransferRepository.State.PAUSED,"migrated state paused");
  check(repo.list().get(0).bytesTransferred==3,"migrated bytes");
  int migratedAgain=TransferSupport.Migration.migratePartials(mroot,repo);
  check(migratedAgain==0,"migration idempotent");
  // locks
  TransferSupport.Locks locks=new TransferSupport.Locks();
  try (var guard=locks.acquire("model-a",100)) { check(true,"lock acquired"); }
  try (var guard=locks.acquire("model-a",100)) { check(true,"lock reacquired"); }
  // network pause reasons
  check(TransferSupport.pauseReason(TransferSupport.NetworkChangeReason.WIFI_LOST).contains("Wi-Fi"),"pause reason");
  System.out.println("TransferSupportTest passed "+checks+" checks");
 }
}
