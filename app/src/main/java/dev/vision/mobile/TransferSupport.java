package dev.vision.mobile;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure-Java helpers for Stage C transfer policy, migration, locking and validation. */
public final class TransferSupport {
 private TransferSupport() {}

 public enum Policy { WIFI_ONLY, CELLULAR_ALLOWED }

 public static final class NetworkState {
  public final boolean wifiAvailable;
  public final boolean cellularAvailable;
  public final boolean metered;
  public NetworkState(boolean wifiAvailable, boolean cellularAvailable, boolean metered) {
   this.wifiAvailable = wifiAvailable; this.cellularAvailable = cellularAvailable; this.metered = metered;
  }
 }

 public static boolean policyAllows(Policy policy, NetworkState state) {
  if (policy == null || state == null) return false;
  if (state.wifiAvailable) return true;
  return policy == Policy.CELLULAR_ALLOWED && state.cellularAvailable;
 }

 public static boolean requiresDataConfirmation(long bytes, boolean metered) {
  if (bytes < 0) return true;
  return metered || bytes > 100L * 1024 * 1024;
 }

 public static final class Hosts {
  private Hosts() {}
  public static boolean trusted(URL u) {
   if (u == null) return false;
   String h = u.getHost();
   if (h == null) return false;
   h = h.toLowerCase(Locale.ROOT);
   return "https".equals(u.getProtocol()) && u.getUserInfo() == null
     && (u.getPort() == -1 || u.getPort() == 443)
     && (h.equals("huggingface.co") || h.endsWith(".huggingface.co")
       || h.equals("hf.co") || h.endsWith(".hf.co"));
  }
  public static URL validateRedirect(URL base, String location) throws IOException {
   if (base == null || location == null || location.trim().isEmpty()) throw new IOException("Missing redirect location");
   URL next = new URL(base, location.trim());
   if (!trusted(next)) throw new IOException("Untrusted redirect host");
   if (next.getUserInfo() != null) throw new IOException("Credentials in redirect URL");
   return next;
  }
 }

 public static final class Ranges {
  private static final Pattern CONTENT_RANGE = Pattern.compile("bytes (\\d+)-(\\d+)/(\\d+)");
  private Ranges() {}
  public static long rangeTotal(String value, long offset, long max) throws IOException {
   Matcher m = CONTENT_RANGE.matcher(value == null ? "" : value);
   if (!m.matches()) throw new IOException("Invalid Content-Range");
   try {
    long start = Long.parseLong(m.group(1));
    long end = Long.parseLong(m.group(2));
    long all = Long.parseLong(m.group(3));
    if (start != offset || end < start || all <= end || all > max) throw new IOException("Unexpected resume range");
    return all;
   } catch (NumberFormatException ex) {
    throw new IOException("Invalid range number", ex);
   }
  }
  public static long partialLength(File partial) {
   return partial != null && partial.isFile() ? partial.length() : 0L;
  }
 }

 public static final class Lengths {
  private Lengths() {}
  public static long unknownMax() { return ModelCatalog.MAX_CUSTOM_BYTES; }
  public static void validateDeclared(long length, long max) throws IOException {
   if (length <= 0 || length > max) throw new IOException("Unexpected download length");
  }
  public static void validateChunk(long pos, int n, long limit) throws IOException {
   if (n < 0) throw new IOException("Unexpected end of stream");
   if (pos + n > limit) throw new IOException("Download exceeds declared length");
  }
  public static void validatePartial(long partialLength, long max) throws IOException {
   if (partialLength < 0 || partialLength > max) throw new IOException("Partial file too large; cancel to reset");
  }
  public static boolean truncated(long expected, long actual) {
   return expected > 0 && actual >= 0 && actual < expected;
  }
  public static boolean enoughSpace(File root, long reserve, long safety) {
   if (root == null) return false;
   return root.getUsableSpace() >= reserve + safety;
  }
 }

 public static final class Identity {
  private Identity() {}
  public static boolean same(String oldEtag, String newEtag, String oldRevision, String newRevision, long oldSize, long newSize) {
   if (oldEtag != null && !oldEtag.isEmpty() && newEtag != null && !newEtag.isEmpty() && !oldEtag.equals(newEtag)) return false;
   if (oldRevision != null && !oldRevision.isEmpty() && newRevision != null && !newRevision.isEmpty() && !oldRevision.equals(newRevision)) return false;
   if (oldSize > 0 && newSize > 0 && oldSize != newSize) return false;
   return true;
  }
 }

 public enum NetworkChangeReason { WIFI_LOST, METERED_NETWORK, AIRPLANE_MODE, POLICY_CHANGED }

 public static String pauseReason(NetworkChangeReason reason) {
  if (reason == null) return "network changed";
  switch (reason) {
   case WIFI_LOST: return "Wi-Fi lost; transfer paused";
   case METERED_NETWORK: return "Metered network; transfer paused";
   case AIRPLANE_MODE: return "Airplane mode; transfer paused";
   case POLICY_CHANGED: return "Transfer policy changed; transfer paused";
   default: return "network changed";
  }
 }
}
