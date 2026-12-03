import dev.vision.mobile.ModelCatalog;
import dev.vision.mobile.ModelCatalogueAudit;
import java.util.*;
public class ModelCatalogueAuditTest {
 static int checks;static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);checks++;}
 public static void main(String[] args){
  ModelCatalog.Entry e=ModelCatalog.entries().get(0);
  check(ModelCatalogueAudit.classify(e)==ModelCatalogueAudit.Classification.VERIFIED,"verified classification");
  ModelCatalog.Entry research=ModelCatalog.entries().get(2);
  check(ModelCatalogueAudit.classify(research)==ModelCatalogueAudit.Classification.RESEARCH_ONLY,"research classification");
  check(ModelCatalogueAudit.compatibilityStatus(e).contains("native-unverified"),"compatibility status");
  check(ModelCatalogueAudit.compatibilityLabel(e).contains("PHONE UNTESTED")||ModelCatalogueAudit.compatibilityLabel(e).contains("NOT RUN YET"),"label does not overclaim");
  check(ModelCatalogueAudit.compatibilityLabel(ModelCatalog.find("Gemma-3-1B-IT-GGUF")).equals("RUNS ON TEST HOST • PHONE UNTESTED"),"host evidence shown, phone not claimed");
  check(ModelCatalogueAudit.compatibilityLabel(ModelCatalog.find("Qwen2.5-Coder-7B-Instruct-GGUF")).equals("UPSTREAM-VERIFIED FILE • NOT RUN YET"),"7B never run: not claimed");
  check(ModelCatalogueAudit.compatibilityLabel(research).contains("RESEARCH"),"research label");
  System.out.println("ModelCatalogueAuditTest passed "+checks+" checks");
 }
}
