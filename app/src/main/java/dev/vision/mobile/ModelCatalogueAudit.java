package dev.vision.mobile;

import java.util.*;

/** Pure-Java audit helpers for Stage D model catalogue metadata and fit estimates. */
public final class ModelCatalogueAudit {
 private ModelCatalogueAudit() {}

 public enum Classification { VERIFIED, RESEARCH_ONLY, CUSTOM, UNSUPPORTED }

 public static Classification classify(ModelCatalog.Entry e) {
  if (e == null) return Classification.UNSUPPORTED;
  if (ModelCatalog.researchOnly(e)) return Classification.RESEARCH_ONLY;
  if (e.id.endsWith("-Custom-GGUF")) return Classification.CUSTOM;
  return Classification.VERIFIED;
 }

 public static boolean metadataMatches(ModelCatalog.Entry actual, ModelCatalog.Entry expected) {
  if (actual == null || expected == null) return false;
  return Objects.equals(actual.id, expected.id)
    && Objects.equals(actual.file, expected.file)
    && Objects.equals(actual.sha256, expected.sha256)
    && actual.bytes == expected.bytes
    && actual.minRam == expected.minRam
    && actual.minAvailable == expected.minAvailable
    && Objects.equals(actual.license, expected.license)
    && Objects.equals(actual.quant, expected.quant);
 }

 public static List<String> auditCatalog(List<ModelCatalog.Entry> actual) {
  List<String> findings = new ArrayList<>();
  List<ModelCatalog.Entry> expected = ModelCatalog.entries();
  if (actual == null || actual.size() != expected.size()) findings.add("catalog size mismatch: expected " + expected.size() + " got " + (actual == null ? "null" : actual.size()));
  if (actual != null) {
   for (int i = 0; i < Math.min(actual.size(), expected.size()); i++) {
    if (!metadataMatches(actual.get(i), expected.get(i))) findings.add("metadata mismatch at index " + i + ": " + (actual.get(i) == null ? "null" : actual.get(i).id));
   }
  }
  return findings;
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
  if (classify(e) == Classification.CUSTOM) return "custom-unverified";
  return "metadata-verified-native-unverified";
 }
}
