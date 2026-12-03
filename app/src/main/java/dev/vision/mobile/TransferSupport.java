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
