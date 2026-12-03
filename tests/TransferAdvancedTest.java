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
  // background policy
  check(TransferAdvanced.BackgroundPolicy.supportsForegroundService(),"foreground service support");
  check(!TransferAdvanced.BackgroundPolicy.notificationChannelId().isEmpty(),"channel id");
  System.out.println("TransferAdvancedTest passed "+checks+" checks");
 }
}
