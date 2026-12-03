import dev.vision.mobile.UploadExportSupport;
import java.io.*;
import java.nio.file.*;
public class UploadExportSupportTest {
 static int checks;static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);checks++;}
 interface Action{void run()throws Exception;}static void rejects(Action a){try{a.run();throw new AssertionError("expected rejection");}catch(Exception e){checks++;}}
 public static void main(String[] args)throws Exception{
  check(!UploadExportSupport.EndpointAudit.remoteUploadsEnabled(),"remote uploads disabled");
  check(UploadExportSupport.EndpointAudit.supportedEndpoints().contains("model-local-export"),"export endpoint");
  check(!UploadExportSupport.EndpointAudit.auditSummary().isEmpty(),"audit summary");
  UploadExportSupport.Consent c=new UploadExportSupport.Consent("file:///out.zip",10,true,"Privacy notice");
  check(c.canProceed(),"consent proceeds");
  check(!new UploadExportSupport.Consent("x",10,false,"n").canProceed(),"consent rejected");
  UploadExportSupport.OutboundTransfer t=new UploadExportSupport.OutboundTransfer("up-1",100);
  t.updateProgress(40);
  check(t.percent()==40,"progress percent");
  t.updateProgress(200);
  check(t.bytesTransferred==100,"progress clamp");
  t.cancel();
  check(t.isCancelled(),"cancelled");
  t.recordResponse(503,"service unavailable");
  check(t.retryable(),"503 retryable");
  t.recordResponse(404,"not found");
  check(!t.retryable(),"404 permanent");
  // model exchange
  Path dir=Files.createTempDirectory("vision-upload");
  File src=new File(dir.toFile(),"source.gguf");
  Files.write(src.toPath(),new byte[]{1,2,3});
  File exported=new File(dir.toFile(),"exported.gguf");
  UploadExportSupport.ModelExchange.exportModel(src,exported);
  check(exported.isFile(),"exported");
  boolean threw=false; try{UploadExportSupport.ModelExchange.exportModel(src,exported);}catch(Exception e){threw=true;} check(threw,"duplicate export rejected");
  File imported=new File(dir.toFile(),"imported.gguf");
  boolean refused=false;try{UploadExportSupport.ModelExchange.importModel(exported,imported,null);}catch(Exception e){refused=true;}check(refused&&!imported.exists(),"import without trusted checksum refused");
  UploadExportSupport.ModelExchange.importModel(exported,imported,"039058c6f2c0cb492c533b0a4d14ef77cc0f78abccced5287d84a1a2011cfb81");
  check(imported.isFile(),"imported");
  check(exported.isFile()&&exported.length()==3,"source file retained after import (copy, not move)");
  check(!UploadExportSupport.ModelExchange.remoteUploadSupported(),"remote upload disabled");
  check(UploadExportSupport.TransferQa.allTransitionsCovered(),"qa matrix: "+UploadExportSupport.TransferQa.mismatches());
  System.out.println("UploadExportSupportTest passed "+checks+" checks");
 }
}
