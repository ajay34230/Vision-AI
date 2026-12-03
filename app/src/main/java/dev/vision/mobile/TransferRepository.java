package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/** Durable, file-backed repository for transfer operations and stable operation IDs. */
public final class TransferRepository {
 public enum Kind { MODEL_DOWNLOAD, MODEL_IMPORT, PROJECT_EXPORT, PROJECT_UPLOAD }
 public enum State { READY, DOWNLOADING, PAUSING, PAUSED, VERIFYING, CANCELING, FAILED, INSTALLED }

 public static final class Source {
  public final String type;
  public final String uri;
  public final long expectedSize;
  public final boolean sizeKnown;
  public final String sha256;
  public final String etag;
  public final String revision;
  public final String networkPolicy;
  public Source(String type, String uri, long expectedSize, boolean sizeKnown, String sha256, String etag, String revision, String networkPolicy) {
   this.type = type; this.uri = uri; this.expectedSize = expectedSize; this.sizeKnown = sizeKnown;
   this.sha256 = sha256; this.etag = etag; this.revision = revision; this.networkPolicy = networkPolicy;
  }
  Source with() { return this; }
 }

 public static final class Destination {
  public final String vault;
  public final String relativePath;
  public final String partialPath;
  public final String installedPath;
  public Destination(String vault, String relativePath, String partialPath, String installedPath) {
   this.vault = vault; this.relativePath = relativePath; this.partialPath = partialPath; this.installedPath = installedPath;
  }
  public Destination withInstalledPath(String path) { return new Destination(vault, relativePath, partialPath, path); }
 }

 public static final class Metadata {
  public final long minRamBytes;
  public final long minAvailableBytes;
  public final String license;
  public final String quantization;
  public final boolean userAcknowledgedLicense;
  public Metadata(long minRamBytes, long minAvailableBytes, String license, String quantization, boolean userAcknowledgedLicense) {
   this.minRamBytes = minRamBytes; this.minAvailableBytes = minAvailableBytes; this.license = license;
   this.quantization = quantization; this.userAcknowledgedLicense = userAcknowledgedLicense;
  }
 }

 public static final class Operation {
  public final String id;
  public final Kind kind;
  public final State state;
  public final Source source;
  public final Destination destination;
  public final Metadata metadata;
  public final long bytesTransferred;
  public final long bytesVerified;
  public final long createdAt;
  public final long updatedAt;
  public final long attemptCount;
  public final String lastErrorCode;
  public final String lastErrorMessage;
  public Operation(String id, Kind kind, State state, Source source, Destination destination, Metadata metadata,
    long bytesTransferred, long bytesVerified, long createdAt, long updatedAt, long attemptCount,
    String lastErrorCode, String lastErrorMessage) {
   this.id = id; this.kind = kind; this.state = state; this.source = source; this.destination = destination;
   this.metadata = metadata; this.bytesTransferred = bytesTransferred; this.bytesVerified = bytesVerified;
   this.createdAt = createdAt; this.updatedAt = updatedAt; this.attemptCount = attemptCount;
   this.lastErrorCode = lastErrorCode; this.lastErrorMessage = lastErrorMessage;
  }
  public Operation withState(State value) { return new Operation(id, kind, value, source, destination, metadata, bytesTransferred, bytesVerified, createdAt, updatedAt, attemptCount, lastErrorCode, lastErrorMessage); }
  public Operation withUpdatedAt(long value) { return new Operation(id, kind, state, source, destination, metadata, bytesTransferred, bytesVerified, createdAt, value, attemptCount, lastErrorCode, lastErrorMessage); }
  public Operation withProgress(long transferred, long verified) { return new Operation(id, kind, state, source, destination, metadata, transferred, verified, createdAt, updatedAt, attemptCount, lastErrorCode, lastErrorMessage); }
  public Operation withAttemptCount(long value) { return new Operation(id, kind, state, source, destination, metadata, bytesTransferred, bytesVerified, createdAt, updatedAt, value, lastErrorCode, lastErrorMessage); }
  public Operation withError(String code, String message) { return new Operation(id, kind, state, source, destination, metadata, bytesTransferred, bytesVerified, createdAt, updatedAt, attemptCount, code, message); }
  public Operation clearError() { return new Operation(id, kind, state, source, destination, metadata, bytesTransferred, bytesVerified, createdAt, updatedAt, attemptCount, "", ""); }
  public Operation withInstalledPath(String path) { return new Operation(id, kind, state, source, new Destination(destination.vault, destination.relativePath, destination.partialPath, path), metadata, bytesTransferred, bytesVerified, createdAt, updatedAt, attemptCount, lastErrorCode, lastErrorMessage); }
  public Operation withTimestamps(long created, long updated) { return new Operation(id, kind, state, source, destination, metadata, bytesTransferred, bytesVerified, created, updated, attemptCount, lastErrorCode, lastErrorMessage); }
 }

 private final File root;
 private final File store;
 private final Map<String, Operation> operations = new LinkedHashMap<>();
 private final Object lock = new Object();
 private static final long MAX_OPERATIONS = 10000;
 private static final Pattern HEX64 = Pattern.compile("[0-9a-f]{64}");

 private static final Map<String, TransferRepository> SHARED = new HashMap<>();
 /** Bound on retained finished (INSTALLED / idle READY) records; active and failed records are never pruned. */
 static final int MAX_FINISHED = 200;

 /**
  * 02.02/02.09: the single process-wide repository for a directory. All writers share one instance (and one lock),
  * so concurrent components cannot overwrite each other's records with stale copies.
  */
 public static TransferRepository shared(File root) throws IOException {
  if (root == null) throw new IOException("Transfer repository root is required");
  String key = root.getCanonicalPath();
  synchronized (SHARED) {
   TransferRepository repo = SHARED.get(key);
   if (repo == null) { repo = new TransferRepository(root); SHARED.put(key, repo); }
   return repo;
  }
 }

 public TransferRepository(File root) throws IOException {
  if (root == null) throw new IOException("Transfer repository root is required");
  this.root = root.getCanonicalFile();
  Files.createDirectories(this.root.toPath());
  this.store = new File(this.root, "transfers.json");
  try { load(); }
  catch (IOException | RuntimeException corrupt) {
   // 02.10: keep the unreadable store for diagnosis and start with an empty, valid repository.
   operations.clear();
   File aside = new File(this.root, "transfers.json.corrupt-" + System.currentTimeMillis());
   Files.move(store.toPath(), aside.toPath(), StandardCopyOption.REPLACE_EXISTING);
  }
  Files.deleteIfExists(new File(this.root, "transfers.json.tmp").toPath());
 }

 public static boolean legalTransition(State from, State to) {
  if (from == to) return true;
  switch (from) {
   case READY: return to == State.DOWNLOADING;
   case PAUSED: return to == State.DOWNLOADING || to == State.CANCELING;
   case FAILED: return to == State.DOWNLOADING || to == State.CANCELING;
   case DOWNLOADING: return to == State.PAUSING || to == State.PAUSED || to == State.CANCELING || to == State.VERIFYING || to == State.FAILED;
   case PAUSING: return to == State.PAUSED || to == State.CANCELING || to == State.FAILED || to == State.VERIFYING;
   case CANCELING: return to == State.READY || to == State.FAILED;
   case VERIFYING: return to == State.INSTALLED || to == State.FAILED;
   case INSTALLED: return false;
   default: return false;
  }
 }

 public Operation create(Kind kind, Source source, Destination destination, Metadata metadata) throws IOException {
  return create(null, kind, source, destination, metadata);
 }

 public Operation create(String requestedId, Kind kind, Source source, Destination destination, Metadata metadata) throws IOException {
  return create(requestedId, kind, source, destination, metadata, State.READY);
 }
 public Operation create(String requestedId, Kind kind, Source source, Destination destination, Metadata metadata, State initialState) throws IOException {
  validate(kind, source, destination, metadata);
  if (initialState == null || (initialState != State.READY && initialState != State.PAUSED && initialState != State.FAILED)) throw new IOException("Unsupported initial transfer state");
  String id = (requestedId == null || requestedId.trim().isEmpty()) ? UUID.randomUUID().toString() : requestedId.trim();
  if (!id.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")) throw new IOException("Invalid transfer operation id");
  long now = System.currentTimeMillis();
  Operation operation = new Operation(id, kind, initialState, source, destination, metadata, 0, 0, now, now, 0, "", "");
  synchronized (lock) {
   if (operations.containsKey(id)) throw new IOException("Transfer operation already exists: " + id);
   pruneLocked();
   if (operations.size() >= MAX_OPERATIONS) throw new IOException("Transfer repository is full");
   operations.put(id, operation);
   saveLocked();
  }
  return operation;
 }

 private void pruneLocked() {
  int finished = 0;
  for (Operation op : operations.values()) if (finishedRecord(op)) finished++;
  Iterator<Map.Entry<String, Operation>> it = operations.entrySet().iterator(); // insertion order = oldest first
  while (finished >= MAX_FINISHED && it.hasNext()) { if (finishedRecord(it.next().getValue())) { it.remove(); finished--; } }
 }
 private static boolean finishedRecord(Operation op) { return op.state == State.INSTALLED || (op.state == State.READY && op.bytesTransferred == 0); }

 /** Newest operation of {@code kind} for a destination path, or null. */
 public Operation latest(Kind kind, String relativePath) {
  synchronized (lock) {
   Operation found = null;
   for (Operation op : operations.values()) if (op.kind == kind && op.destination.relativePath.equals(relativePath)) found = op;
   return found;
  }
 }

 /**
  * 03.18: after process death no transfer thread is running, so active states are stale. Downloads become PAUSED
  * (resumable), verification and imports become FAILED with a reason, cancellations complete. Returns records changed.
  */
 private boolean recovered;
 public int recoverInterrupted() throws IOException {
  synchronized (lock) {
   if (recovered) return 0; // once per process: later callers may own live transfers
   recovered = true;
   int changed = 0; long now = System.currentTimeMillis();
   for (Map.Entry<String, Operation> e : operations.entrySet()) {
    Operation op = e.getValue(); Operation next = null;
    if ((op.state == State.DOWNLOADING || op.state == State.PAUSING) && op.kind == Kind.MODEL_DOWNLOAD) next = op.withState(State.PAUSED);
    else if (op.state == State.DOWNLOADING || op.state == State.PAUSING || op.state == State.VERIFYING) next = op.withState(State.FAILED).withError("interrupted", "Interrupted when the app stopped; retry to continue");
    else if (op.state == State.CANCELING) next = op.withState(State.READY).withProgress(0, 0).clearError();
    if (next != null) { e.setValue(next.withUpdatedAt(now)); changed++; }
   }
   if (changed > 0) saveLocked();
   return changed;
  }
 }

 public Operation get(String id) {
  if (id == null) return null;
  synchronized (lock) { return operations.get(id); }
 }

 public List<Operation> list() {
  synchronized (lock) { return new ArrayList<>(operations.values()); }
 }

 public Operation transition(String id, State to, String reason) throws IOException {
  synchronized (lock) {
   Operation current = requireLocked(id);
   if (!legalTransition(current.state, to)) throw new IOException("Illegal transfer transition: " + current.state + " -> " + to);
   Operation next = current.withState(to).withUpdatedAt(System.currentTimeMillis());
   if (to == State.DOWNLOADING) next = next.withAttemptCount(current.attemptCount + 1).clearError();
   else if (to == State.FAILED) next = next.withError("transition", reason == null ? "" : reason);
   else if (to != State.CANCELING) next = next.clearError();
   operations.put(id, next);
   saveLocked();
   return next;
  }
 }

 public Operation start(String id) throws IOException { return transition(id, State.DOWNLOADING, ""); }
 public Operation pause(String id) throws IOException { return transition(id, State.PAUSING, "pause requested"); }
 public Operation completePause(String id) throws IOException { return transition(id, State.PAUSED, ""); }
 public Operation beginVerification(String id) throws IOException { return transition(id, State.VERIFYING, ""); }
 public Operation markInstalled(String id, String installedPath) throws IOException {
  if (installedPath == null || installedPath.trim().isEmpty()) throw new IOException("Installed path is required");
  synchronized (lock) {
   Operation current = requireLocked(id);
   if (!legalTransition(current.state, State.INSTALLED)) throw new IOException("Illegal transfer transition: " + current.state + " -> " + State.INSTALLED);
   Operation next = current.withState(State.INSTALLED).withInstalledPath(installedPath.trim()).withUpdatedAt(System.currentTimeMillis()).clearError();
   operations.put(id, next);
   saveLocked();
   return next;
  }
 }
 public Operation markFailed(String id, String code, String message) throws IOException {
  synchronized (lock) {
   Operation current = requireLocked(id);
   if (!legalTransition(current.state, State.FAILED)) throw new IOException("Illegal transfer transition: " + current.state + " -> " + State.FAILED);
   Operation next = current.withState(State.FAILED).withUpdatedAt(System.currentTimeMillis())
     .withError(code == null ? "failed" : code, message == null ? "" : message);
   operations.put(id, next);
   saveLocked();
   return next;
  }
 }
 public Operation cancel(String id) throws IOException {
  synchronized (lock) {
   Operation current = requireLocked(id);
   if (current.state == State.READY || current.state == State.INSTALLED) throw new IOException("Nothing to cancel");
   if (current.state != State.CANCELING && !legalTransition(current.state, State.CANCELING)) throw new IOException("Illegal transfer transition: " + current.state + " -> " + State.CANCELING);
   if (current.state != State.CANCELING) {
    Operation canceling = current.withState(State.CANCELING).withUpdatedAt(System.currentTimeMillis());
    operations.put(id, canceling);
   }
   Operation canceling = operations.get(id);
   if (!legalTransition(canceling.state, State.READY)) throw new IOException("Illegal transfer transition: " + canceling.state + " -> " + State.READY);
   Operation ready = canceling.withState(State.READY).withProgress(0, 0).withUpdatedAt(System.currentTimeMillis()).clearError();
   operations.put(id, ready);
   saveLocked();
   return ready;
  }
 }
 /** 03.07: records the remote validator (ETag) and revision seen for this transfer. */
 public Operation updateIdentity(String id, String etag, String revision) throws IOException {
  String e = etag == null ? "" : etag, r = revision == null ? "" : revision;
  if (e.length() > 256 || r.length() > 256 || !e.matches("[\\x20-\\x7e]*") || !r.matches("[\\x20-\\x7e]*")) throw new IOException("Invalid transfer identity");
  synchronized (lock) {
   Operation current = requireLocked(id);
   Source s = current.source;
   Source next = new Source(s.type, s.uri, s.expectedSize, s.sizeKnown, s.sha256, e, r, s.networkPolicy);
   Operation op = new Operation(current.id, current.kind, current.state, next, current.destination, current.metadata, current.bytesTransferred, current.bytesVerified, current.createdAt, System.currentTimeMillis(), current.attemptCount, current.lastErrorCode, current.lastErrorMessage);
   operations.put(id, op);
   saveLocked();
   return op;
  }
 }
 public Operation updateProgress(String id, long bytesTransferred, long bytesVerified) throws IOException {
  if (bytesTransferred < 0 || bytesVerified < 0) throw new IOException("Progress cannot be negative");
  synchronized (lock) {
   Operation current = requireLocked(id);
   if (current.state != State.DOWNLOADING && current.state != State.PAUSING && current.state != State.VERIFYING)
    throw new IOException("Progress is only valid for active transfer states");
   Operation next = current.withProgress(bytesTransferred, bytesVerified).withUpdatedAt(System.currentTimeMillis());
   operations.put(id, next);
   saveLocked();
   return next;
  }
 }
 public Operation reconcile(String id, long partialLength) throws IOException {
  if (partialLength < 0) throw new IOException("Partial length cannot be negative");
  synchronized (lock) {
   Operation current = requireLocked(id);
   if (current.state == State.INSTALLED) throw new IOException("Installed operation cannot be reconciled");
   Operation next = current.withProgress(partialLength, current.bytesVerified).withUpdatedAt(System.currentTimeMillis());
   operations.put(id, next);
   saveLocked();
   return next;
  }
 }
 public void remove(String id) throws IOException {
  synchronized (lock) {
   if (!operations.containsKey(id)) throw new IOException("Unknown transfer operation: " + id);
   operations.remove(id);
   saveLocked();
  }
 }
 public void clear() throws IOException {
  synchronized (lock) {
   operations.clear();
   saveLocked();
  }
 }

 private Operation requireLocked(String id) throws IOException {
  Operation operation = operations.get(id);
  if (operation == null) throw new IOException("Unknown transfer operation: " + id);
  return operation;
 }

 private static void validate(Kind kind, Source source, Destination destination, Metadata metadata) throws IOException {
  if (kind == null) throw new IOException("Transfer kind is required");
  if (source == null) throw new IOException("Transfer source is required");
  if (destination == null) throw new IOException("Transfer destination is required");
  if (metadata == null) throw new IOException("Transfer metadata is required");
  if (source.type == null || source.type.trim().isEmpty()) throw new IOException("Transfer source type is required");
  if (source.uri == null || source.uri.trim().isEmpty()) throw new IOException("Transfer source URI is required");
  if (source.expectedSize < 0) throw new IOException("Transfer expected size cannot be negative");
  if (source.sizeKnown && source.expectedSize <= 0) throw new IOException("Known transfer size must be positive");
  if (source.sha256 != null && !source.sha256.isEmpty() && !HEX64.matcher(source.sha256).matches()) throw new IOException("Transfer SHA-256 must be 64 hexadecimal characters");
  if (!source.networkPolicy.equals("wifi-only") && !source.networkPolicy.equals("cellular-allowed")) throw new IOException("Invalid transfer network policy");
  if (source.etag == null || source.revision == null) throw new IOException("Transfer source identity is required");
  if (destination.vault == null || destination.vault.trim().isEmpty()) throw new IOException("Transfer vault is required");
  if (!safePath(destination.relativePath) || !safePath(destination.partialPath)) throw new IOException("Unsafe transfer path");
  if (destination.installedPath != null && !destination.installedPath.trim().isEmpty() && !safePath(destination.installedPath)) throw new IOException("Unsafe installed path");
  if (metadata.minRamBytes < 0 || metadata.minAvailableBytes < 0) throw new IOException("Transfer RAM values cannot be negative");
  if (metadata.license == null || metadata.license.trim().isEmpty()) throw new IOException("Transfer license is required");
  if (metadata.quantization == null || metadata.quantization.trim().isEmpty()) throw new IOException("Transfer quantization is required");
 }

 private static boolean safePath(String path) {
  if (path == null || path.trim().isEmpty() || path.length() > 240) return false;
  if (path.contains("\\") || path.startsWith("/") || path.contains("\n") || path.contains("\r") || path.contains("\t")) return false;
  for (String part : path.split("/", -1)) {
   if (part.isEmpty() || part.equals(".") || part.equals("..")) return false;
  }
  return true;
 }

 private void load() throws IOException {
  if (!store.isFile()) return;
  String text = new String(Files.readAllBytes(store.toPath()), StandardCharsets.UTF_8);
  if (text.trim().isEmpty()) return;
  Object parsed = new JsonParser(text).parse();
  if (!(parsed instanceof Map)) throw new IOException("Invalid transfer repository");
  Map<?, ?> rootMap = (Map<?, ?>) parsed;
  Object version = rootMap.get("schemaVersion");
  if (version != null && asLong(version, "schemaVersion") != 1) throw new IOException("Unsupported transfer repository schema");
  Object ops = rootMap.get("operations");
  if (ops == null) return;
  if (!(ops instanceof List)) throw new IOException("Invalid transfer operations");
  for (Object item : (List<?>) ops) {
   if (!(item instanceof Map)) continue;
   try {
    Operation operation = fromMap((Map<?, ?>) item);
    operations.put(operation.id, operation);
   } catch (RuntimeException ignored) {
    // Skip corrupt operation records while preserving readable ones.
   }
  }
  if (operations.size() > MAX_OPERATIONS) throw new IOException("Transfer repository is too large");
 }

 private Operation fromMap(Map<?, ?> raw) {
  String id = reqString(raw, "id");
  Kind kind = Kind.valueOf(reqString(raw, "kind"));
  State state = State.valueOf(reqString(raw, "state"));
  Source source = sourceFromMap(asMap(raw, "source"));
  Destination destination = destinationFromMap(asMap(raw, "destination"));
  Metadata metadata = metadataFromMap(asMap(raw, "metadata"));
  long bytesTransferred = optLong(raw, "bytesTransferred", 0);
  long bytesVerified = optLong(raw, "bytesVerified", 0);
  long createdAt = optLong(raw, "createdAt", System.currentTimeMillis());
  long updatedAt = optLong(raw, "updatedAt", createdAt);
  long attemptCount = optLong(raw, "attemptCount", 0);
  String code = optString(raw, "lastErrorCode", "");
  String message = optString(raw, "lastErrorMessage", "");
  return new Operation(id, kind, state, source, destination, metadata, bytesTransferred, bytesVerified, createdAt, updatedAt, attemptCount, code, message);
 }

 private Source sourceFromMap(Map<?, ?> raw) {
  return new Source(
   reqString(raw, "type"),
   reqString(raw, "uri"),
   optLong(raw, "expectedSize", 0),
   optBoolean(raw, "sizeKnown", false),
   optString(raw, "sha256", ""),
   optString(raw, "etag", ""),
   optString(raw, "revision", ""),
   optString(raw, "networkPolicy", "wifi-only")
  );
 }

 private Destination destinationFromMap(Map<?, ?> raw) {
  return new Destination(
   optString(raw, "vault", "models"),
   reqString(raw, "relativePath"),
   reqString(raw, "partialPath"),
   optString(raw, "installedPath", "")
  );
 }

 private Metadata metadataFromMap(Map<?, ?> raw) {
  return new Metadata(
   optLong(raw, "minRamBytes", 0),
   optLong(raw, "minAvailableBytes", 0),
   reqString(raw, "license"),
   reqString(raw, "quantization"),
   optBoolean(raw, "userAcknowledgedLicense", false)
  );
 }

 private void saveLocked() throws IOException {
  StringBuilder b = new StringBuilder();
  b.append("{\n \"schemaVersion\": 1,\n \"operations\": [");
  boolean first = true;
  for (Operation op : operations.values()) {
   if (!first) b.append(",");
   first = false;
   b.append("\n  ").append(toJson(op));
  }
  if (!operations.isEmpty()) b.append("\n ");
  b.append("]\n}\n");
  File tmp = new File(root, "transfers.json.tmp");
  // 02.08: flush to disk before the atomic rename so a crash leaves either the old or the new complete store.
  try (FileOutputStream out = new FileOutputStream(tmp)) { out.write(b.toString().getBytes(StandardCharsets.UTF_8)); out.getFD().sync(); }
  Files.move(tmp.toPath(), store.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
 }

 private String toJson(Operation op) {
  StringBuilder b = new StringBuilder();
  b.append("{");
  field(b, "id", op.id); b.append(",");
  field(b, "kind", op.kind.name()); b.append(",");
  field(b, "state", op.state.name()); b.append(",");
  b.append("\"source\":{");
  field(b, "type", op.source.type); b.append(",");
  field(b, "uri", op.source.uri); b.append(",");
  num(b, "expectedSize", op.source.expectedSize); b.append(",");
  bool(b, "sizeKnown", op.source.sizeKnown); b.append(",");
  field(b, "sha256", op.source.sha256); b.append(",");
  field(b, "etag", op.source.etag); b.append(",");
  field(b, "revision", op.source.revision); b.append(",");
  field(b, "networkPolicy", op.source.networkPolicy);
  b.append("},\"destination\":{");
  field(b, "vault", op.destination.vault); b.append(",");
  field(b, "relativePath", op.destination.relativePath); b.append(",");
  field(b, "partialPath", op.destination.partialPath); b.append(",");
  field(b, "installedPath", op.destination.installedPath == null ? "" : op.destination.installedPath);
  b.append("},\"metadata\":{");
  num(b, "minRamBytes", op.metadata.minRamBytes); b.append(",");
  num(b, "minAvailableBytes", op.metadata.minAvailableBytes); b.append(",");
  field(b, "license", op.metadata.license); b.append(",");
  field(b, "quantization", op.metadata.quantization); b.append(",");
  bool(b, "userAcknowledgedLicense", op.metadata.userAcknowledgedLicense);
  b.append("},");
  num(b, "bytesTransferred", op.bytesTransferred); b.append(",");
  num(b, "bytesVerified", op.bytesVerified); b.append(",");
  num(b, "createdAt", op.createdAt); b.append(",");
  num(b, "updatedAt", op.updatedAt); b.append(",");
  num(b, "attemptCount", op.attemptCount); b.append(",");
  field(b, "lastErrorCode", op.lastErrorCode); b.append(",");
  field(b, "lastErrorMessage", op.lastErrorMessage);
  b.append("}");
  return b.toString();
 }

 private static void field(StringBuilder b, String name, String value) {
  b.append("\"").append(name).append("\":").append(json(value));
 }
 private static void num(StringBuilder b, String name, long value) {
  b.append("\"").append(name).append("\":").append(value);
 }
 private static void bool(StringBuilder b, String name, boolean value) {
  b.append("\"").append(name).append("\":").append(value);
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
  return asLong(value, key);
 }
 private static boolean optBoolean(Map<?, ?> map, String key, boolean fallback) {
  Object value = map.get(key);
  if (value == null) return fallback;
  if (!(value instanceof Boolean)) throw new IllegalArgumentException("Invalid boolean field: " + key);
  return (Boolean) value;
 }
 private static Map<?, ?> asMap(Map<?, ?> map, String key) {
  Object value = map.get(key);
  if (!(value instanceof Map)) throw new IllegalArgumentException("Missing object field: " + key);
  return (Map<?, ?>) value;
 }
 private static long asLong(Object value, String key) {
  if (value instanceof Long) return (Long) value;
  if (value instanceof Integer) return (Integer) value;
  if (value instanceof Double) return ((Double) value).longValue();
  if (value instanceof String) {
   try { return Long.parseLong((String) value); } catch (NumberFormatException ex) { throw new IllegalArgumentException("Invalid number field: " + key); }
  }
  throw new IllegalArgumentException("Invalid number field: " + key);
 }

 public static final class JsonParser {
  private final String text;
  private int pos;
  JsonParser(String text) { this.text = text; }
  Object parse() {
   skipWs();
   Object value = parseValue();
   skipWs();
   if (pos != text.length()) throw new IllegalArgumentException("Trailing JSON data");
   return value;
  }
  private Object parseValue() {
   skipWs();
   if (pos >= text.length()) throw new IllegalArgumentException("Unexpected end of JSON");
   char c = text.charAt(pos);
   if (c == '{') return parseObject();
   if (c == '[') return parseArray();
   if (c == '"') return parseString();
   if (c == 't' || c == 'f') return parseBoolean();
   if (c == 'n') return parseNull();
   return parseNumber();
  }
  private Map<String, Object> parseObject() {
   Map<String, Object> result = new LinkedHashMap<>();
   expect('{');
   skipWs();
   if (peek() == '}') { pos++; return result; }
   while (true) {
    skipWs();
    String key = parseString();
    skipWs();
    expect(':');
    Object value = parseValue();
    result.put(key, value);
    skipWs();
    char c = peek();
    if (c == ',') { pos++; continue; }
    if (c == '}') { pos++; break; }
    throw new IllegalArgumentException("Expected , or }");
   }
   return result;
  }
  private List<Object> parseArray() {
   List<Object> result = new ArrayList<>();
   expect('[');
   skipWs();
   if (peek() == ']') { pos++; return result; }
   while (true) {
    result.add(parseValue());
    skipWs();
    char c = peek();
    if (c == ',') { pos++; continue; }
    if (c == ']') { pos++; break; }
    throw new IllegalArgumentException("Expected , or ]");
   }
   return result;
  }
  private String parseString() {
   expect('"');
   StringBuilder b = new StringBuilder();
   while (pos < text.length()) {
    char c = text.charAt(pos++);
    if (c == '"') return b.toString();
    if (c == '\\') {
     if (pos >= text.length()) throw new IllegalArgumentException("Bad escape");
     char e = text.charAt(pos++);
     switch (e) {
      case '"': b.append('"'); break;
      case '\\': b.append('\\'); break;
      case '/': b.append('/'); break;
      case 'n': b.append('\n'); break;
      case 'r': b.append('\r'); break;
      case 't': b.append('\t'); break;
      case 'b': b.append('\b'); break;
      case 'f': b.append('\f'); break;
      case 'u':
       if (pos + 4 > text.length()) throw new IllegalArgumentException("Bad unicode escape");
       b.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
       pos += 4;
       break;
      default: throw new IllegalArgumentException("Bad escape");
     }
    } else {
     b.append(c);
    }
   }
   throw new IllegalArgumentException("Unterminated string");
  }
  private boolean parseBoolean() {
   if (text.startsWith("true", pos)) { pos += 4; return true; }
   if (text.startsWith("false", pos)) { pos += 5; return false; }
   throw new IllegalArgumentException("Invalid boolean");
  }
  private Object parseNull() {
   if (text.startsWith("null", pos)) { pos += 4; return null; }
   throw new IllegalArgumentException("Invalid null");
  }
  private Object parseNumber() {
   int start = pos;
   while (pos < text.length()) {
    char c = text.charAt(pos);
    if (c == ',' || c == '}' || c == ']' || Character.isWhitespace(c)) break;
    pos++;
   }
   String token = text.substring(start, pos);
   if (token.contains(".") || token.contains("e") || token.contains("E")) return Double.parseDouble(token);
   return Long.parseLong(token);
  }
  private void expect(char c) {
   skipWs();
   if (pos >= text.length() || text.charAt(pos) != c) throw new IllegalArgumentException("Expected " + c);
   pos++;
  }
  private char peek() { skipWs(); return pos < text.length() ? text.charAt(pos) : 0; }
  private void skipWs() { while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++; }
 }
}
