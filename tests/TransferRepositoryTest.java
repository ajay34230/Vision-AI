import dev.vision.mobile.TransferRepository;
import java.nio.file.*;
import java.util.*;
public class TransferRepositoryTest {
 static int checks;
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);checks++;}
 interface Action{void run()throws Exception;} static void rejects(Action a){try{a.run();throw new AssertionError("expected rejection");}catch(Exception e){checks++;}}
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("vision-transfer-repo");
  TransferRepository.Source src=new TransferRepository.Source("content-uri","content://model",100,true,"0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef","etag","rev","wifi-only");
  TransferRepository.Destination dst=new TransferRepository.Destination("models","foo.gguf","foo.gguf.part","");
  TransferRepository.Metadata meta=new TransferRepository.Metadata(1,1,"Apache-2.0","Q4",true);
  TransferRepository repo=new TransferRepository(root.toFile());
  TransferRepository.Operation op=repo.create(TransferRepository.Kind.MODEL_IMPORT,src,dst,meta);
  check(op.id!=null&&!op.id.isEmpty(),"operation id");
  check(op.state==TransferRepository.State.READY,"initial state");
  check(repo.get(op.id)!=null&&repo.get(op.id).id.equals(op.id),"get operation");
  check(repo.list().size()==1,"list operation");
  TransferRepository repo2=new TransferRepository(root.toFile());
  check(repo2.get(op.id)!=null&&repo2.get(op.id).state==TransferRepository.State.READY,"durable reload");
  repo.start(op.id);
  check(repo.get(op.id).state==TransferRepository.State.DOWNLOADING,"start transition");
  check(repo.get(op.id).attemptCount==1,"attempt count");
  repo.updateProgress(op.id,42,42);
  check(repo.get(op.id).bytesTransferred==42,"progress");
  repo.pause(op.id);
  check(repo.get(op.id).state==TransferRepository.State.PAUSING,"pause transition");
  repo.completePause(op.id);
  check(repo.get(op.id).state==TransferRepository.State.PAUSED,"completed pause");
  repo.start(op.id);
  check(repo.get(op.id).state==TransferRepository.State.DOWNLOADING,"resume transition");
  repo.beginVerification(op.id);
  check(repo.get(op.id).state==TransferRepository.State.VERIFYING,"verify transition");
  repo.markInstalled(op.id,"foo.gguf");
  check(repo.get(op.id).state==TransferRepository.State.INSTALLED,"installed transition");
  check("foo.gguf".equals(repo.get(op.id).destination.installedPath),"installed path");
  rejects(()->repo.start(op.id));
  rejects(()->repo.transition(op.id,TransferRepository.State.DOWNLOADING,"bad"));
  TransferRepository.Operation op2=repo.create("op2",TransferRepository.Kind.MODEL_DOWNLOAD,src,dst,meta);
  repo.start(op2.id);
  repo.cancel(op2.id);
  check(repo.get(op2.id).state==TransferRepository.State.READY,"cancel transition");
  TransferRepository.Operation op3=repo.create(TransferRepository.Kind.MODEL_DOWNLOAD,src,dst,meta);
  repo.start(op3.id);
  repo.beginVerification(op3.id);
  repo.markFailed(op3.id,"bad-hash","checksum mismatch");
  check(repo.get(op3.id).state==TransferRepository.State.FAILED,"failed transition");
  check("bad-hash".equals(repo.get(op3.id).lastErrorCode),"failure code");
  TransferRepository.Operation op4=repo.create(TransferRepository.Kind.MODEL_DOWNLOAD,src,dst,meta);
  repo.reconcile(op4.id,7);
  check(repo.get(op4.id).bytesTransferred==7,"reconcile");
  repo.remove(op4.id);
  check(repo.get(op4.id)==null,"remove");
  check(TransferRepository.legalTransition(TransferRepository.State.READY,TransferRepository.State.DOWNLOADING),"legal transition");
  check(!TransferRepository.legalTransition(TransferRepository.State.INSTALLED,TransferRepository.State.DOWNLOADING),"illegal transition");
  System.out.println("TransferRepositoryTest passed "+checks+" checks");
 }
}
