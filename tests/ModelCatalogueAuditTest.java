import dev.vision.mobile.ModelCatalog;
import dev.vision.mobile.ModelCatalogueAudit;
import java.util.*;
public class ModelCatalogueAuditTest {
 static int checks;static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);checks++;}
 public static void main(String[] args){
  check(ModelCatalogueAudit.auditCatalog(ModelCatalog.entries()).isEmpty(),"catalog audit");
  ModelCatalog.Entry e=ModelCatalog.entries().get(0);
  check(ModelCatalogueAudit.classify(e)==ModelCatalogueAudit.Classification.VERIFIED,"verified classification");
  ModelCatalog.Entry research=ModelCatalog.entries().get(2);
  check(ModelCatalogueAudit.classify(research)==ModelCatalogueAudit.Classification.RESEARCH_ONLY,"research classification");
  check(ModelCatalogueAudit.fitsWithOverhead(e, e.minRam, e.minAvailable+256L*1024*1024, e.bytes+512L*1024*1024, true),"fit with overhead");
  check(!ModelCatalogueAudit.fitsWithOverhead(e, e.minRam, e.minAvailable, e.bytes+512L*1024*1024, true),"insufficient available");
  check(ModelCatalogueAudit.validateInferenceSettings(2048,4,0.7).isEmpty(),"valid settings");
  check(!ModelCatalogueAudit.validateInferenceSettings(1,4,0.7).isEmpty(),"invalid context");
  check(!ModelCatalogueAudit.validateInferenceSettings(2048,0,0.7).isEmpty(),"invalid threads");
  check(!ModelCatalogueAudit.validateInferenceSettings(2048,4,3).isEmpty(),"invalid temperature");
  check(ModelCatalogueAudit.compatibilityStatus(e).contains("native-unverified"),"compatibility status");
  System.out.println("ModelCatalogueAuditTest passed "+checks+" checks");
 }
}
