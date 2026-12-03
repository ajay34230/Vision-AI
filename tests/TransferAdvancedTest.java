import dev.vision.mobile.ModelCatalog;
import dev.vision.mobile.TransferAdvanced;
import dev.vision.mobile.TransferRepository;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public class TransferAdvancedTest {
 static int checks;static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);checks++;}
 interface Action{void run()throws Exception;}static void rejects(Action a){try{a.run();throw new AssertionError("expected rejection");}catch(Exception e){checks++;}}
 public static void main(String[] args)throws Exception{
  // retry
  check(TransferAdvanced.Retry.retryable(503,"server unavailable"),"503 retryable");
  check(TransferAdvanced.Retry.retryable(429,"rate limit"),"429 retryable");
  check(!TransferAdvanced.Retry.retryable(404,"not found"),"404 permanent");
  check(!TransferAdvanced.Retry.retryable(200,"SHA-256 mismatch"),"checksum permanent");
  check(TransferAdvanced.Retry.backoffMs(1,100,1000)==100,"backoff 1");
  check(TransferAdvanced.Retry.backoffMs(2,100,1000)==200,"backoff 2");
  check(TransferAdvanced.Retry.backoffMs(10,100,1000)==1000,"backoff cap");
  check(TransferAdvanced.Retry.maxAttempts()==5,"max attempts");
  // metrics
  TransferAdvanced.Metrics m=new TransferAdvanced.Metrics(1000,2000);
  check(m.rateBytesPerSecond()==500,"rate");
  check(m.etaSeconds(1000)==2,"eta");
  check(new TransferAdvanced.Metrics(10,0).rateBytesPerSecond()==0,"zero elapsed");
  // checkpoint
  Path dir=Files.createTempDirectory("vision-checkpoint");
  File cpFile=new File(dir.toFile(),"cp.json");
  TransferAdvanced.Checkpoint cp=new TransferAdvanced.Checkpoint("op-1",42,100,"etag","rev",123);
  TransferAdvanced.Checkpoint.save(cpFile,cp);
  TransferAdvanced.Checkpoint loaded=TransferAdvanced.Checkpoint.load(cpFile);
  check(loaded!=null && loaded.operationId.equals("op-1") && loaded.bytesTransferred==42,"checkpoint round trip");
  check(TransferAdvanced.Checkpoint.load(new File(dir.toFile(),"missing.json"))==null,"missing checkpoint");
  // atomic install
  File partial=new File(dir.toFile(),"model.part");
  Files.write(partial.toPath(),new byte[]{1,2,3});
  File dest=new File(dir.toFile(),"model.gguf");
  String hash="039058c6f2c0cb492c533b0a4d14ef77cc0f78abccced5287d84a1a2011cfb81"; // sha256 of 1,2,3? verify computed
  // compute actual
  // We'll use mismatch to test cleanup? Instead test success with null expected
  rejects(()->TransferAdvanced.AtomicInstall.install(partial,dest,null));
  rejects(()->TransferAdvanced.AtomicInstall.install(partial,dest,""));
  check(partial.isFile()&&!dest.exists(),"02.13 missing checksum refused without side effects");
  File installed=TransferAdvanced.AtomicInstall.install(partial,dest,hash);
  check(installed==dest && dest.isFile() && !partial.exists(),"atomic install");
  Files.write(partial.toPath(),new byte[]{9});
  File dest2=new File(dir.toFile(),"model2.gguf");
  rejects(()->TransferAdvanced.AtomicInstall.install(partial,dest2,"0000000000000000000000000000000000000000000000000000000000000000"));
  check(!partial.exists(),"mismatch cleanup");
  // import bridge
  File root=Files.createTempDirectory("vision-import-bridge").toFile();
  TransferRepository repo=new TransferRepository(new File(root,"repo"));
  ModelCatalog.Entry base=ModelCatalog.entries().get(1);
  StringBuilder hx=new StringBuilder();for(byte x:java.security.MessageDigest.getInstance("SHA-256").digest(new byte[]{1,2,3,4}))hx.append(String.format("%02x",x));
  ModelCatalog.Entry customEntry=new ModelCatalog.Entry("Custom-Test","custom-test.gguf",base.page,base.download,0L,base.minRam,base.minAvailable,hx.toString(),base.license,base.quant);
  // 02.14: wrong bytes must fail verification, never reach INSTALLED or register the model
  File wrong=new File(root,"wrong.gguf");Files.write(wrong.toPath(),new byte[]{9,9,9,9});
  TransferRepository.Operation badOp=TransferAdvanced.ImportBridge.register(repo,customEntry,null);
  rejects(()->TransferAdvanced.ImportBridge.complete(repo,badOp.id,customEntry,wrong,4));
  check(repo.get(badOp.id).state==TransferRepository.State.FAILED,"unverified import marked FAILED, not INSTALLED");
  check(ModelCatalog.find("Custom-Test")==null,"unverified import not registered");
  rejects(()->TransferAdvanced.ImportBridge.complete(repo,badOp.id,customEntry,new File(root,"missing.gguf"),4));
  File p=new File(root,"custom.part");
  Files.write(p.toPath(),new byte[]{1,2,3,4});
  TransferRepository.Operation op=TransferAdvanced.ImportBridge.register(repo,customEntry,p);
  check(op.kind==TransferRepository.Kind.MODEL_IMPORT,"import operation kind");
  check(repo.get(op.id).bytesTransferred==4,"import progress");
  File installedFile=new File(root,"custom.gguf");
  Files.write(installedFile.toPath(),new byte[]{1,2,3,4});
  ModelCatalog.Entry finalEntry=TransferAdvanced.ImportBridge.complete(repo,op.id,customEntry,installedFile,4);
  check(finalEntry.bytes==4,"import final size");
  check(repo.get(op.id).state==TransferRepository.State.INSTALLED,"import installed");
  // background policy
  check(TransferAdvanced.BackgroundPolicy.supportsForegroundService(),"foreground service support");
  check(!TransferAdvanced.BackgroundPolicy.notificationChannelId().isEmpty(),"channel id");
  System.out.println("TransferAdvancedTest passed "+checks+" checks");
 }
}
