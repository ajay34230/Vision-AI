package dev.vision.mobile;

import java.util.*;

/**
 * Model classification and compatibility labels. Upstream metadata verification lives in scripts/audit-catalog.py +
 * CatalogPinTest (independent Hugging Face API data), not here.
 */
public final class ModelCatalogueAudit {
 private ModelCatalogueAudit() {}

 public enum Classification { VERIFIED, RESEARCH_ONLY, CUSTOM, UNSUPPORTED }

 public static Classification classify(ModelCatalog.Entry e) {
  if (e == null) return Classification.UNSUPPORTED;
  if (ModelCatalog.researchOnly(e)) return Classification.RESEARCH_ONLY;
  if (e.id.endsWith("-Custom-GGUF")) return Classification.CUSTOM;
  return Classification.VERIFIED;
 }

 public static String compatibilityStatus(ModelCatalog.Entry e) {
  if (e == null) return "unsupported";
  if (ModelCatalog.researchOnly(e)) return "research-only";
  if (ModelCompat.catalogUnsupported(e)) return "runtime-unsupported";
  if (classify(e) == Classification.CUSTOM) return "custom-unverified";
  return "metadata-verified-native-unverified";
 }

 /** 08.08: user-facing label that separates upstream-verified files from untested runtime compatibility. */
 public static String compatibilityLabel(ModelCatalog.Entry e) {
  switch (compatibilityStatus(e)) {
   case "research-only": return "RESEARCH LICENCE";
   case "custom-unverified": return "CUSTOM • YOUR CHECKSUM";
   case "runtime-unsupported": return "NEEDS NEWER NATIVE RUNTIME";
   case "metadata-verified-native-unverified": return ModelCompat.streamed(e) ? "STREAMED FROM STORAGE • VERY SLOW • NOT RUN YET" : ModelCompat.hostVerified(e) ? "RUNS ON TEST HOST • PHONE UNTESTED" : "UPSTREAM-VERIFIED FILE • NOT RUN YET";
   default: return "UNSUPPORTED";
  }
 }
}
