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

 public static boolean fitsWithOverhead(ModelCatalog.Entry e, long totalRam, long availableRam, long storage, boolean arm64) {
  if (e == null || !arm64) return false;
  long storageNeed = e.bytes + 512L * 1024 * 1024;
  long availableNeed = e.minAvailable + 256L * 1024 * 1024;
  return totalRam >= e.minRam && availableRam >= availableNeed && storage >= storageNeed;
 }

 public static List<String> validateInferenceSettings(int contextSize, int threads, double temperature) {
  List<String> errors = new ArrayList<>();
  if (contextSize < 128 || contextSize > 32768) errors.add("context size out of range");
  if (threads < 1 || threads > 16) errors.add("thread count out of range");
  if (temperature < 0 || temperature > 2 || Double.isNaN(temperature) || Double.isInfinite(temperature)) errors.add("temperature out of range");
  return errors;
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
   case "metadata-verified-native-unverified": return "UPSTREAM-VERIFIED FILE • DEVICE UNTESTED";
   default: return "UNSUPPORTED";
  }
 }
}
