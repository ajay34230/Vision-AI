package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Pure-Java helpers for retry, metrics, checkpoints, atomic install and import integration. */
public final class TransferAdvanced {
 private TransferAdvanced() {}

 public static final class Retry {
  private Retry() {}
  public static boolean retryable(int httpCode, String message) {
   String m = message == null ? "" : message.toLowerCase(Locale.ROOT);
   if (m.contains("sha-256") || m.contains("checksum") || m.contains("untrusted") || m.contains("invalid") || m.contains("policy")) return false;
   if (httpCode == 408 || httpCode == 429 || httpCode == 500 || httpCode == 502 || httpCode == 503 || httpCode == 504) return true;
   if (httpCode >= 400 && httpCode < 500) return false;
   return m.contains("timeout") || m.contains("reset") || m.contains("broken pipe") || m.contains("network") || m.contains("disconnect");
  }
  public static long backoffMs(int attempt, long baseMs, long maxMs) {
   if (attempt < 1) attempt = 1;
   if (baseMs < 0) baseMs = 0;
   if (maxMs < baseMs) maxMs = baseMs;
   long delay = baseMs;
   for (int i = 1; i < attempt && i < 62; i++) {
    if (delay > maxMs / 2) { delay = maxMs; break; }
    delay *= 2;
   }
   return Math.min(delay, maxMs);
  }
  public static int maxAttempts() { return 5; }
 }

 public static final class Metrics {
  public final long bytesTransferred;
  public final long elapsedMs;
  public Metrics(long bytesTransferred, long elapsedMs) {
   this.bytesTransferred = Math.max(0, bytesTransferred);
   this.elapsedMs = Math.max(0, elapsedMs);
  }
  public long rateBytesPerSecond() {
   if (elapsedMs <= 0) return 0;
   return bytesTransferred * 1000L / elapsedMs;
  }
  public long etaSeconds(long remainingBytes) {
   long rate = rateBytesPerSecond();
   if (rate <= 0 || remainingBytes < 0) return -1;
   return remainingBytes / rate;
  }
 }

 public static final class Checkpoint {
  public final String operationId;
  public final long bytesTransferred;
  public final long expectedSize;
  public final String etag;
  public final String revision;
  public final long updatedAt;
  public Checkpoint(String operationId, long bytesTransferred, long expectedSize, String etag, String revision, long updatedAt) {
   this.operationId = operationId; this.bytesTransferred = bytesTransferred; this.expectedSize = expectedSize;
   this.etag = etag == null ? "" : etag; this.revision = revision == null ? "" : revision; this.updatedAt = updatedAt;
  }
  public String toJson() {
   return "{\"operationId\":" + json(operationId) + ",\"bytesTransferred\":" + bytesTransferred
     + ",\"expectedSize\":" + expectedSize + ",\"etag\":" + json(etag) + ",\"revision\":" + json(revision)
     + ",\"updatedAt\":" + updatedAt + "}";
  }
  public static Checkpoint fromJson(String text) {
   Object parsed = new TransferRepository.JsonParser(text).parse();
   if (!(parsed instanceof Map)) throw new IllegalArgumentException("Invalid checkpoint");
   Map<?, ?> m = (Map<?, ?>) parsed;
   return new Checkpoint(
     reqString(m, "operationId"),
     optLong(m, "bytesTransferred", 0),
     optLong(m, "expectedSize", 0),
     optString(m, "etag", ""),
     optString(m, "revision", ""),
     optLong(m, "updatedAt", 0)
   );
  }
  public static void save(File file, Checkpoint checkpoint) throws IOException {
   if (file == null || checkpoint == null) throw new IOException("Checkpoint file and value are required");
   Files.createDirectories(file.toPath().getParent());
   Files.write(file.toPath(), checkpoint.toJson().getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
  }
  public static Checkpoint load(File file) throws IOException {
   if (file == null || !file.isFile()) return null;
   String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
   if (text.trim().isEmpty()) return null;
   return fromJson(text);
  }
 }

 public static final class AtomicInstall {
  private AtomicInstall() {}
  public static File install(File partial, File destination, String expectedSha256) throws IOException {
   if (partial == null || !partial.isFile()) throw new IOException("Partial file is required");
   if (destination == null) throw new IOException("Destination is required");
   if (destination.exists()) throw new IOException("Destination already exists");
   // 02.13: a trusted checksum is mandatory for model installation.
   if (expectedSha256 == null || !expectedSha256.trim().toLowerCase(java.util.Locale.ROOT).matches("[0-9a-f]{64}")) throw new IOException("Trusted SHA-256 is required to install a model");
   String actual = sha256(partial);
   if (!expectedSha256.trim().equalsIgnoreCase(actual)) {
    try { Files.deleteIfExists(partial.toPath()); } catch (IOException ignored) {}
    throw new IOException("SHA-256 mismatch; retry starts fresh");
   }
   try {
    Files.move(partial.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE);
   } catch (AtomicMoveNotSupportedException e) {
    Files.move(partial.toPath(), destination.toPath()); // never overwrite an existing destination
   }
   return destination;
  }
  static String sha256(File file) throws IOException {
   MessageDigest digest;
   try { digest = MessageDigest.getInstance("SHA-256"); } catch (Exception e) { throw new IOException("SHA-256 unavailable", e); }
   try (InputStream in = Files.newInputStream(file.toPath())) {
    byte[] buf = new byte[128 * 1024];
    int n;
    while ((n = in.read(buf)) >= 0) digest.update(buf, 0, n);
   }
   StringBuilder b = new StringBuilder();
   for (byte x : digest.digest()) b.append(String.format("%02x", x));
   return b.toString();
  }
 }

 public static final class ImportBridge {
  private ImportBridge() {}
  public static TransferRepository.Operation register(TransferRepository repo, ModelCatalog.Entry entry, File partial) throws IOException {
   if (repo == null || entry == null) throw new IOException("Repository and entry are required");
   TransferRepository.Source source = new TransferRepository.Source(
     "import", entry.download == null ? "" : entry.download, entry.bytes, entry.bytes > 0, entry.sha256, "", "", "wifi-only");
   TransferRepository.Destination destination = new TransferRepository.Destination(
     "models", entry.file, entry.file + ".download.part", "");
   TransferRepository.Metadata metadata = new TransferRepository.Metadata(entry.minRam, entry.minAvailable, entry.license, entry.quant, false);
   TransferRepository.Operation op = repo.create(null, TransferRepository.Kind.MODEL_IMPORT, source, destination, metadata);
   if (partial != null && partial.isFile()) repo.reconcile(op.id, partial.length());
   return op;
  }
  public static ModelCatalog.Entry complete(TransferRepository repo, String operationId, ModelCatalog.Entry entry, File installed, long actualBytes) throws IOException {
   if (repo == null || operationId == null || entry == null || installed == null) throw new IOException("Import completion requires all values");
   TransferRepository.Operation op = repo.get(operationId);
   if (op == null) throw new IOException("Unknown transfer operation");
   if (op.state == TransferRepository.State.INSTALLED) throw new IOException("Import already completed");
   if (op.state == TransferRepository.State.READY || op.state == TransferRepository.State.PAUSED) repo.start(operationId);
   if (repo.get(operationId).state != TransferRepository.State.VERIFYING) repo.beginVerification(operationId);
   // 02.14: verify the installed bytes before anything is marked complete.
   String why = null;
   if (!installed.isFile()) why = "Installed file missing";
   else if (actualBytes > 0 && installed.length() != actualBytes) why = "Installed size " + installed.length() + " does not match " + actualBytes;
   else if (entry.sha256 == null || !entry.sha256.equalsIgnoreCase(AtomicInstall.sha256(installed))) why = "Installed file failed SHA-256 verification";
   if (why != null) { repo.markFailed(operationId, "VERIFY_FAILED", why); throw new IOException(why); }
   long size = installed.length();
   ModelCatalog.Entry finalEntry = new ModelCatalog.Entry(entry.id, entry.file, entry.page, entry.download, size, entry.minRam, entry.minAvailable, entry.sha256, entry.license, entry.quant);
   // 02.12: registration and INSTALLED state are committed together; registration is rolled back if the state write fails.
   boolean registered = ModelCatalog.isCustom(entry);
   if (registered) ModelCatalog.replaceCustomEntry(entry, finalEntry); else ModelCatalog.addCustomEntry(finalEntry);
   try { repo.markInstalled(operationId, installed.getName()); }
   catch (IOException | RuntimeException ex) { if (registered) ModelCatalog.replaceCustomEntry(finalEntry, entry); else ModelCatalog.removeCustomEntry(finalEntry); throw ex; }
   return finalEntry;
  }
 }

 public static final class BackgroundPolicy {
  private BackgroundPolicy() {}
  public static boolean supportsForegroundService() { return true; }
  public static String notificationChannelId() { return "vision-transfers"; }
  public static String notificationChannelName() { return "Model transfers"; }
 }

 private static String json(String value) {
  if (value == null) return "null";
  return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\"";
 }
 private static String reqString(Map<?, ?> map, String key) {
  Object value = map.get(key);
  if (!(value instanceof String) || ((String) value).trim().isEmpty()) throw new IllegalArgumentException("Missing string field: " + key);
  return ((String) value).trim();
 }
 private static String optString(Map<?, ?> map, String key, String fallback) {
  Object value = map.get(key);
  if (value == null) return fallback;
  if (!(value instanceof String)) throw new IllegalArgumentException("Invalid string field: " + key);
  return (String) value;
 }
 private static long optLong(Map<?, ?> map, String key, long fallback) {
  Object value = map.get(key);
  if (value == null) return fallback;
  if (value instanceof Long) return (Long) value;
  if (value instanceof Integer) return (Integer) value;
  if (value instanceof Double) return ((Double) value).longValue();
  if (value instanceof String) {
   try { return Long.parseLong((String) value); } catch (NumberFormatException ex) { throw new IllegalArgumentException("Invalid number field: " + key); }
  }
  throw new IllegalArgumentException("Invalid number field: " + key);
 }
}
