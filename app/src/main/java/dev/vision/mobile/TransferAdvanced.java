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
