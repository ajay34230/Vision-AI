package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Pure-Java helpers for audit, consent, outbound transfer progress and model exchange. */
public final class UploadExportSupport {
 private UploadExportSupport() {}

 public static final class EndpointAudit {
  private EndpointAudit() {}
  public static boolean remoteUploadsEnabled() { return false; }
  public static List<String> supportedEndpoints() { return Arrays.asList("local-project-snapshot-zip", "model-local-export", "model-local-import"); }
  public static List<String> requiredPermissions() { return Arrays.asList("READ_EXTERNAL_STORAGE (legacy)", "Storage Access Framework"); }
  public static String auditSummary() {
   return "Remote uploads are disabled. Only explicitly user-selected local snapshot/export/import operations are supported.";
  }
 }

 public static final class Consent {
  public final String destination;
  public final long sizeBytes;
  public final boolean accepted;
  public final String privacyNotice;
  public Consent(String destination, long sizeBytes, boolean accepted, String privacyNotice) {
   this.destination = destination == null ? "" : destination;
   this.sizeBytes = Math.max(0, sizeBytes);
   this.accepted = accepted;
   this.privacyNotice = privacyNotice == null ? "" : privacyNotice;
  }
  public boolean canProceed() {
   return accepted && !destination.trim().isEmpty() && !privacyNotice.trim().isEmpty();
  }
 }

 public static final class OutboundTransfer {
  public final String id;
  public volatile long bytesTransferred;
  public volatile long totalBytes;
  public volatile boolean cancelled;
  public volatile int lastResponseCode;
  public volatile String lastError;
  public OutboundTransfer(String id, long totalBytes) {
   this.id = id; this.totalBytes = Math.max(0, totalBytes); this.bytesTransferred = 0; this.cancelled = false;
   this.lastResponseCode = 0; this.lastError = "";
  }
  public synchronized void updateProgress(long bytes) {
   if (bytes < 0) bytes = 0;
   if (bytes > totalBytes && totalBytes > 0) bytes = totalBytes;
   bytesTransferred = bytes;
  }
  public synchronized void cancel() { cancelled = true; }
  public synchronized boolean isCancelled() { return cancelled; }
  public int percent() {
   if (totalBytes <= 0) return 0;
   return (int) Math.min(100, bytesTransferred * 100L / totalBytes);
  }
  public synchronized void recordResponse(int code, String error) {
   lastResponseCode = code;
   lastError = error == null ? "" : error;
  }
  public boolean retryable() {
   return TransferAdvanced.Retry.retryable(lastResponseCode, lastError);
  }
 }

 public static final class ModelExchange {
  private ModelExchange() {}
  public static File exportModel(File source, File destination) throws IOException {
   if (source == null || !source.isFile()) throw new IOException("Source model is required");
   if (destination == null) throw new IOException("Destination is required");
   if (destination.exists()) throw new IOException("Destination already exists");
   Files.copy(source.toPath(), destination.toPath(), StandardCopyOption.COPY_ATTRIBUTES);
   return destination;
  }
  /** Copies {@code source} to a private staging file and installs it; the user's source file is never moved or deleted. */
  public static File importModel(File source, File destination, String expectedSha256) throws IOException {
   if (source == null || !source.isFile()) throw new IOException("Source model is required");
   if (destination == null) throw new IOException("Destination is required");
   File staging = new File(destination.getAbsoluteFile().getParentFile(), destination.getName() + "." + java.util.UUID.randomUUID().toString().replace("-", "") + ".vimport");
   try {
    Files.copy(source.toPath(), staging.toPath());
    return TransferAdvanced.AtomicInstall.install(staging, destination, expectedSha256);
   } finally { Files.deleteIfExists(staging.toPath()); }
  }
  public static boolean remoteUploadSupported() { return false; }
 }

 public static final class TransferQa {
  private TransferQa() {}
  /**
   * 02.15: independent specification of the transfer state machine (docs/engineering/TRANSFER_DOMAIN.md).
   * Each row is "FROM:TO,TO". Self-transitions are always legal and not listed.
   */
  static final String[] SPEC = {
   "READY:DOWNLOADING",
   "DOWNLOADING:PAUSING,PAUSED,CANCELING,VERIFYING,FAILED",
   "PAUSING:PAUSED,CANCELING,FAILED,VERIFYING",
   "PAUSED:DOWNLOADING,CANCELING",
   "VERIFYING:INSTALLED,FAILED",
   "CANCELING:READY,FAILED",
   "FAILED:DOWNLOADING,CANCELING",
   "INSTALLED:"
  };
  /** Every (from,to) pair where TransferRepository.legalTransition disagrees with {@link #SPEC}. */
  public static java.util.List<String> mismatches() {
   java.util.Map<TransferRepository.State, java.util.Set<TransferRepository.State>> spec = new java.util.EnumMap<>(TransferRepository.State.class);
   for (String row : SPEC) {
    String[] p = row.split(":", -1);
    java.util.Set<TransferRepository.State> to = java.util.EnumSet.noneOf(TransferRepository.State.class);
    for (String t : p[1].split(",")) if (!t.isEmpty()) to.add(TransferRepository.State.valueOf(t));
    spec.put(TransferRepository.State.valueOf(p[0]), to);
   }
   java.util.List<String> out = new java.util.ArrayList<>();
   for (TransferRepository.State from : TransferRepository.State.values()) {
    if (!spec.containsKey(from)) { out.add(from + ": missing from specification"); continue; }
    for (TransferRepository.State to : TransferRepository.State.values()) {
     boolean expected = from == to || spec.get(from).contains(to);
     if (expected != TransferRepository.legalTransition(from, to)) out.add(from + "->" + to + (expected ? " should be legal" : " should be illegal"));
    }
   }
   return out;
  }
  public static boolean allTransitionsCovered() { return mismatches().isEmpty(); }
 }
}
