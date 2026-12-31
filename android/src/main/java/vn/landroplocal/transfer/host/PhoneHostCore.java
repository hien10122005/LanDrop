package vn.landroplocal.transfer.host;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.json.*;

/**
 * Embedded HTTP/1.1 LAN server implementing full LanDrop protocol parity on Android:
 * multi-device room, QR/PIN auth, chunked SHA-256 resume, HTTP byte-range streaming,
 * shared folder browse/upload/ZIP, per-device rights, and desktop/mobile Web UI serving.
 */
public class PhoneHostCore {
    public static final int PORT = 8875;
    private static final int MAX_HEADER_BYTES = 32 * 1024;
    private static final int MAX_JSON_BYTES = 2 * 1024 * 1024;
    private static final int MAX_CHUNK_BYTES = 5 * 1024 * 1024;
    private static final long ZIP_TTL_MS = 10 * 60 * 1000L;
    private static final long LIBRARY_TICKET_TTL_MS = 15 * 60 * 1000L;
    private static final String TOKEN_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";

    public static final class StoredFile {
        public final String ref;
        public final String displayName;
        public final long size;

        public StoredFile(String ref, String displayName, long size) {
            this.ref = ref;
            this.displayName = displayName;
            this.size = size;
        }
    }

    public static final class SharedNode {
        public final String name;
        public final String rel;
        public final boolean dir;
        public final long size;

        public SharedNode(String name, String rel, boolean dir, long size) {
            this.name = name;
            this.rel = rel;
            this.dir = dir;
            this.size = size;
        }
    }

    public static final class SharedZipLeaf {
        public final String archivePath;
        public final StoredFile file;

        public SharedZipLeaf(String archivePath, StoredFile file) {
            this.archivePath = archivePath;
            this.file = file;
        }
    }

    public static final class IncomingProgress {
        public final String id;
        public final String name;
        public final String sender;
        public final long received;
        public final long total;

        public IncomingProgress(String id, String name, String sender, long received, long total) {
            this.id = id;
            this.name = name;
            this.sender = sender;
            this.received = received;
            this.total = total;
        }
    }

    public static final class ConnectedClientInfo {
        public final String id;
        public final String name;
        public final String ip;
        public final String libraryMode;
        public final boolean hasExplicitMode;

        public ConnectedClientInfo(String id, String name, String ip, String libraryMode, boolean hasExplicitMode) {
            this.id = id;
            this.name = name;
            this.ip = ip;
            this.libraryMode = libraryMode;
            this.hasExplicitMode = hasExplicitMode;
        }
    }

    public interface HostSink {
        long freeBytes();
        StoredFile persistFile(String safeFolder, String cleanName, File stagedPart) throws IOException;
        InputStream openStored(StoredFile file) throws IOException;
        File apkFile();
        List<String> localAddresses();
        void onStateChanged();

        default StoredFile persistBackupFile(String deviceFolder, String cleanName, File stagedPart) throws IOException {
            return persistFile("SaoLuu/" + deviceFolder, cleanName, stagedPart);
        }

        default String sharedDefaultMode() { return "off"; }

        default List<SharedNode> listShared(String relDir) throws IOException {
            throw new IOException("Shared folder disabled");
        }

        default StoredFile openSharedFile(String relPath) throws IOException {
            throw new IOException("Shared file unavailable");
        }

        default List<SharedZipLeaf> collectSharedTree(String relDir) throws IOException {
            throw new IOException("Shared folder unavailable");
        }

        default StoredFile persistSharedFile(String relDir, String cleanName, File stagedPart) throws IOException {
            return persistFile(relDir, cleanName, stagedPart);
        }

        default byte[] webHtmlBytes() { return null; }
        default byte[] hashJsBytes() { return null; }
        default String serverVersion() { return "3.7"; }
    }

    private static final Map<String, String> PREVIEW_MIME = new HashMap<>();
    static {
        PREVIEW_MIME.put(".jpg", "image/jpeg");
        PREVIEW_MIME.put(".jpeg", "image/jpeg");
        PREVIEW_MIME.put(".png", "image/png");
        PREVIEW_MIME.put(".webp", "image/webp");
        PREVIEW_MIME.put(".gif", "image/gif");
        PREVIEW_MIME.put(".mp4", "video/mp4");
        PREVIEW_MIME.put(".webm", "video/webm");
        PREVIEW_MIME.put(".mov", "video/quicktime");
        PREVIEW_MIME.put(".mp3", "audio/mpeg");
        PREVIEW_MIME.put(".wav", "audio/wav");
        PREVIEW_MIME.put(".ogg", "audio/ogg");
        PREVIEW_MIME.put(".m4a", "audio/mp4");
        PREVIEW_MIME.put(".pdf", "application/pdf");
        PREVIEW_MIME.put(".txt", "text/plain; charset=utf-8");
        PREVIEW_MIME.put(".md", "text/plain; charset=utf-8");
        PREVIEW_MIME.put(".json", "text/plain; charset=utf-8");
        PREVIEW_MIME.put(".log", "text/plain; charset=utf-8");
        PREVIEW_MIME.put(".csv", "text/plain; charset=utf-8");
    }

    private static final class PendingUpload {
        final String key;
        final File tmp;
        final String name;
        final long size;
        final String mode;
        final boolean verify;
        final String identity;
        final String folderId;
        final int expected;
        final String batch;
        final Object target;
        final String folder;
        final ReentrantLock lock = new ReentrantLock();
        volatile boolean canceled;
        long offset;

        PendingUpload(String key, File tmp, String name, long size, String mode, boolean verify,
                      String identity, String folderId, int expected, String batch, Object target, String folder, long offset) {
            this.key = key;
            this.tmp = tmp;
            this.name = name;
            this.size = size;
            this.mode = mode;
            this.verify = verify;
            this.identity = identity;
            this.folderId = folderId;
            this.expected = expected;
            this.batch = batch;
            this.target = target;
            this.folder = folder;
            this.offset = offset;
        }
    }

    private static final class ZipTicket {
        final List<JSONObject> entries;
        final String sharedDirRel;
        final String clientKey;
        final String archiveName;
        final long expiresAt;

        ZipTicket(List<JSONObject> entries, String sharedDirRel, String clientKey, String archiveName, long expiresAt) {
            this.entries = entries;
            this.sharedDirRel = sharedDirRel;
            this.clientKey = clientKey;
            this.archiveName = archiveName;
            this.expiresAt = expiresAt;
        }
    }

    private static final class LibraryTicket {
        final String clientKey;
        final String relPath;
        final long expiresAt;

        LibraryTicket(String clientKey, String relPath, long expiresAt) {
            this.clientKey = clientKey;
            this.relPath = relPath;
            this.expiresAt = expiresAt;
        }
    }

    private final SecureRandom random = new SecureRandom();
    private final File tempDir;
    private final HostSink sink;
    private final int port;
    private volatile String hostName;

    private final Object stateLock = new Object();
    private String pin;
    private String invite;
    private final String hostKey;
    private int revision = 0;

    private final Map<String, String> clients = new LinkedHashMap<>();
    private final Map<String, String> ids = new LinkedHashMap<>();
    private final Map<String, String> clientIps = new HashMap<>();
    private final Map<String, String> deviceModes = new HashMap<>();
    private final Map<String, Long> seen = new HashMap<>();
    private final Map<String, List<Long>> failures = new HashMap<>();

    private final List<JSONObject> history = new ArrayList<>();
    private final Map<String, JSONObject> cards = new LinkedHashMap<>();
    private final Map<String, List<JSONObject>> groups = new LinkedHashMap<>();
    private final Map<String, Long> totals = new HashMap<>();
    private final Set<String> revoked = new HashSet<>();
    private final Map<String, Integer> removed = new HashMap<>();
    private final Map<String, StoredFile> files = new HashMap<>();
    private final Map<String, PendingUpload> pending = new HashMap<>();
    private final Map<String, long[]> receipts = new HashMap<>();
    private final Map<String, ZipTicket> zipTickets = new HashMap<>();
    private final Map<String, LibraryTicket> libraryTickets = new HashMap<>();

    private ServerSocket serverSocket;
    private ExecutorService workers;
    private Thread acceptThread;
    private volatile boolean running;

    public PhoneHostCore(File tempDir, HostSink sink, String hostName) {
        this(tempDir, sink, hostName, PORT);
    }

    public PhoneHostCore(File tempDir, HostSink sink, String hostName, int port) {
        this.tempDir = tempDir;
        this.sink = sink;
        this.hostName = sanitizeDeviceName(hostName, "LanDrop Phone");
        this.port = port;
        this.tempDir.mkdirs();
        this.hostKey = randomToken();
        this.pin = String.format(Locale.US, "%06d", random.nextInt(1_000_000));
        this.invite = randomToken();
        clients.put(hostKey, this.hostName);
        ids.put(hostKey, "host");
    }

    private static String sanitizeDeviceName(String raw, String fallback) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) s = fallback;
        return s.length() > 40 ? s.substring(0, 40) : s;
    }

    public synchronized void start() throws IOException {
        if (running) return;
        ServerSocket sock = new ServerSocket();
        sock.setReuseAddress(true);
        sock.bind(new InetSocketAddress("0.0.0.0", port), 64);
        this.serverSocket = sock;
        AtomicInteger threadSeq = new AtomicInteger(1);
        this.workers = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "LanDrop-HostW-" + threadSeq.getAndIncrement());
            t.setDaemon(true);
            return t;
        });
        this.running = true;
        this.acceptThread = new Thread(this::acceptLoop, "LanDrop-PhoneHost");
        this.acceptThread.setDaemon(true);
        this.acceptThread.start();
    }

    public synchronized void stop() {
        running = false;
        if (serverSocket != null) {
            try { serverSocket.close(); } catch (IOException ignored) {}
            serverSocket = null;
        }
        if (acceptThread != null) acceptThread.interrupt();
        if (workers != null) workers.shutdownNow();
        synchronized (stateLock) {
            for (PendingUpload up : pending.values()) up.tmp.delete();
            pending.clear();
        }
    }

    public boolean isRunning() { return running; }
    public int getPort() { return serverSocket != null ? serverSocket.getLocalPort() : port; }

    public String getPin() { synchronized (stateLock) { return pin; } }
    public String getInvite() { synchronized (stateLock) { return invite; } }
    public String getHostKey() { return hostKey; }

    public void setHostName(String newName) {
        String trimmed = sanitizeDeviceName(newName, "LanDrop Phone");
        synchronized (stateLock) {
            if (trimmed.equals(this.hostName)) return;
            this.hostName = trimmed;
            clients.put(hostKey, trimmed);
            revision++;
        }
        sink.onStateChanged();
    }

    public String pairLink(String ip) {
        synchronized (stateLock) {
            return "http://" + ip + ":" + getPort() + "/#" + invite + ".lan";
        }
    }

    public void resetRoom() {
        synchronized (stateLock) {
            pin = String.format(Locale.US, "%06d", random.nextInt(1_000_000));
            invite = randomToken();
            clients.clear();
            ids.clear();
            clientIps.clear();
            deviceModes.clear();
            clients.put(hostKey, hostName);
            ids.put(hostKey, "host");
            seen.clear();
            failures.clear();
            history.clear();
            cards.clear();
            groups.clear();
            totals.clear();
            revoked.clear();
            removed.clear();
            files.clear();
            receipts.clear();
            zipTickets.clear();
            libraryTickets.clear();
            for (PendingUpload up : pending.values()) up.tmp.delete();
            pending.clear();
            revision++;
        }
        sink.onStateChanged();
    }

    public void notifyLibraryModeChanged() {
        synchronized (stateLock) {
            String def = normalizeMode(sink.sharedDefaultMode());
            if ("off".equals(def)) {
                libraryTickets.clear();
                zipTickets.values().removeIf(t -> t.sharedDirRel != null);
            }
            revision++;
        }
        sink.onStateChanged();
    }

    public boolean setClientMode(String clientId, String mode) {
        String cleanMode = mode == null ? "inherit" : mode.trim();
        if (!"inherit".equals(cleanMode) && !"off".equals(cleanMode) && !"read".equals(cleanMode) && !"write".equals(cleanMode)) {
            return false;
        }
        synchronized (stateLock) {
            String targetKey = findClientKeyByIdLocked(clientId);
            if (targetKey == null) return false;
            if ("inherit".equals(cleanMode)) deviceModes.remove(targetKey);
            else deviceModes.put(targetKey, cleanMode);
            if ("off".equals(effectiveLibraryModeLocked(targetKey))) {
                libraryTickets.values().removeIf(t -> targetKey.equals(t.clientKey));
                zipTickets.values().removeIf(t -> t.sharedDirRel != null && targetKey.equals(t.clientKey));
            }
            revision++;
        }
        sink.onStateChanged();
        return true;
    }

    public boolean kickClient(String clientId) {
        synchronized (stateLock) {
            String targetKey = findClientKeyByIdLocked(clientId);
            if (targetKey == null) return false;
            clients.remove(targetKey);
            ids.remove(targetKey);
            clientIps.remove(targetKey);
            deviceModes.remove(targetKey);
            seen.remove(targetKey);
            libraryTickets.values().removeIf(t -> targetKey.equals(t.clientKey));
            for (PendingUpload up : pending.values()) {
                if (targetKey.equals(up.key)) up.canceled = true;
            }
            revision++;
        }
        sink.onStateChanged();
        return true;
    }

    private String findClientKeyByIdLocked(String clientId) {
        if (clientId == null || clientId.isEmpty() || "host".equals(clientId)) return null;
        for (Map.Entry<String, String> e : ids.entrySet()) {
            if (!e.getKey().equals(hostKey) && clientId.equals(e.getValue())) return e.getKey();
        }
        return null;
    }

    private static String normalizeMode(String raw) {
        if ("read".equals(raw) || "write".equals(raw)) return raw;
        return "off";
    }

    private String effectiveLibraryModeLocked(String key) {
        if (hostKey.equals(key)) return "write";
        String explicit = deviceModes.get(key);
        if (explicit != null) return normalizeMode(explicit);
        return normalizeMode(sink.sharedDefaultMode());
    }

    public List<String> connectedPeers() {
        long now = System.currentTimeMillis();
        synchronized (stateLock) {
            List<String> out = new ArrayList<>();
            for (Map.Entry<String, String> e : clients.entrySet()) {
                String k = e.getKey();
                if (k.equals(hostKey)) continue;
                Long t = seen.get(k);
                if (t != null && now - t < 25_000L) out.add(e.getValue());
            }
            return out;
        }
    }

    public List<ConnectedClientInfo> connectedClientDetails() {
        long now = System.currentTimeMillis();
        synchronized (stateLock) {
            List<ConnectedClientInfo> out = new ArrayList<>();
            for (Map.Entry<String, String> e : clients.entrySet()) {
                String k = e.getKey();
                if (k.equals(hostKey)) continue;
                Long t = seen.get(k);
                if (t != null && now - t < 25_000L) {
                    String eff = effectiveLibraryModeLocked(k);
                    out.add(new ConnectedClientInfo(
                        ids.get(k),
                        e.getValue(),
                        clientIps.getOrDefault(k, ""),
                        eff,
                        deviceModes.containsKey(k)
                    ));
                }
            }
            return out;
        }
    }

    public List<IncomingProgress> activeTransfers() {
        synchronized (stateLock) {
            List<IncomingProgress> out = new ArrayList<>();
            for (PendingUpload up : pending.values()) {
                String sender = clients.getOrDefault(up.key, "Thiết bị");
                out.add(new IncomingProgress(up.tmp.getName(), up.name, sender, up.offset, up.size));
            }
            return out;
        }
    }

    public JSONObject snapshotForHost() {
        synchronized (stateLock) {
            try {
                return buildState(hostKey, -1, "", true);
            } catch (JSONException e) {
                return new JSONObject();
            }
        }
    }

    public StoredFile storedFileById(String fid) {
        synchronized (stateLock) {
            return files.get(fid);
        }
    }

    public void hostSendText(String msg, Object dest) {
        String trimmed = msg == null ? "" : msg.trim();
        if (trimmed.isEmpty()) return;
        if (trimmed.length() > 20_000) trimmed = trimmed.substring(0, 20_000);
        synchronized (stateLock) {
            Object target = safeHostTargetLocked(dest);
            try {
                JSONObject item = new JSONObject().put("text", trimmed);
                publishLocked(hostKey, target, item);
            } catch (JSONException ignored) {}
        }
        sink.onStateChanged();
    }

    public void hostPublishStoredFiles(List<StoredFile> storedList, List<String> folders, int expected, String batch, Object dest) {
        synchronized (stateLock) {
            Object target = safeHostTargetLocked(dest);
            for (int i = 0; i < storedList.size(); i++) {
                StoredFile stored = storedList.get(i);
                String folder = (folders != null && i < folders.size()) ? folders.get(i) : "";
                if (folder == null) folder = "";
                if (!folder.isEmpty() && !folder.endsWith("/")) folder += "/";
                String folderId = "";
                if (!folder.isEmpty()) {
                    String top = folder.substring(0, folder.indexOf('/'));
                    folderId = computeFolderId("host", target, top, batch == null ? "" : batch);
                }
                String fid = randomToken();
                files.put(fid, stored);
                try {
                    JSONObject item = new JSONObject()
                        .put("original", stored.displayName)
                        .put("name", stored.displayName)
                        .put("size", stored.size)
                        .put("id", fid)
                        .put("folder", folder)
                        .put("sha256", "")
                        .put("mode", "send")
                        .put("folderId", folderId)
                        .put("expected", expected)
                        .put("batch", batch == null ? "" : batch);
                    publishLocked(hostKey, target, item);
                } catch (JSONException ignored) {}
            }
        }
        sink.onStateChanged();
    }

    private Object safeHostTargetLocked(Object dest) {
        if (dest == null || dest == JSONObject.NULL) return "all";
        if (dest instanceof JSONArray) {
            JSONArray arr = (JSONArray) dest;
            List<String> valid = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                String id = arr.optString(i, "");
                if (ids.containsValue(id)) valid.add(id);
            }
            return valid.isEmpty() ? "all" : valid;
        }
        if (dest instanceof List<?>) {
            List<String> valid = new ArrayList<>();
            for (Object o : (List<?>) dest) {
                String id = String.valueOf(o);
                if (ids.containsValue(id)) valid.add(id);
            }
            return valid.isEmpty() ? "all" : valid;
        }
        String s = String.valueOf(dest);
        return ("all".equals(s) || ids.containsValue(s)) ? s : "all";
    }

    private static String computeFolderId(String identity, Object target, String top, String batch) {
        try {
            String groupInfo = new JSONArray()
                .put(identity)
                .put(target instanceof List ? new JSONArray((List<?>) target) : String.valueOf(target))
                .put(top)
                .put(batch == null ? "" : batch)
                .toString();
            return sha256Hex(groupInfo.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return "";
        }
    }

    private String randomToken() {
        StringBuilder sb = new StringBuilder(32);
        for (int i = 0; i < 32; i++) sb.append(TOKEN_CHARS.charAt(random.nextInt(TOKEN_CHARS.length())));
        return sb.toString();
    }

    public static String clean(String name) {
        if (name == null) return "file";
        String cleaned = name.replaceAll("[<>:\"/\\\\|?*\\x00-\\x1f]", "_");
        if (cleaned.length() > 140) cleaned = cleaned.substring(0, 140);
        cleaned = cleaned.replaceAll("^[ .]+|[ .]+$", "");
        if (cleaned.isEmpty() || cleaned.matches("(?i)^(con|prn|aux|nul|com\\d|lpt\\d)(\\..*)?$")) {
            cleaned = "_" + cleaned;
        }
        return cleaned;
    }

    private static String sanitizeRelPath(String raw) throws HttpErr {
        String rel = raw == null ? "" : raw.trim();
        while (rel.startsWith("/")) rel = rel.substring(1);
        while (rel.endsWith("/")) rel = rel.substring(0, rel.length() - 1);
        if (rel.contains(":") || rel.contains("\\")) throw new HttpErr(403, "Forbidden path");
        if (rel.isEmpty()) return "";
        for (String seg : rel.split("/")) {
            if (seg.isEmpty() || ".".equals(seg) || "..".equals(seg)) throw new HttpErr(403, "Forbidden path");
        }
        return rel;
    }

    private String uniqueName(String rawName) {
        String candidate = rawName == null ? "" : rawName.trim();
        if (candidate.isEmpty()) candidate = "Thiet bi";
        if (candidate.length() > 40) candidate = candidate.substring(0, 40);
        Set<String> taken = new HashSet<>(clients.values());
        if (!taken.contains(candidate)) return candidate;
        int n = 2;
        while (taken.contains(candidate + " (" + n + ")")) n++;
        return candidate + " (" + n + ")";
    }

    private Object resolveRecipientLocked(Object raw) throws HttpErr {
        if (raw == null || raw == JSONObject.NULL) return "all";
        if (raw instanceof JSONArray) {
            JSONArray arr = (JSONArray) raw;
            if (arr.length() == 0) throw new HttpErr(409, "No recipients");
            List<String> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                String id = arr.optString(i, "");
                if (!ids.containsValue(id)) throw new HttpErr(409, "Unknown recipient");
                list.add(id);
            }
            return list;
        }
        String s = String.valueOf(raw);
        if (!"all".equals(s) && !ids.containsValue(s)) throw new HttpErr(409, "Unknown recipient");
        return s;
    }

    private void publishLocked(String senderKey, Object target, JSONObject row) throws JSONException {
        String label = "Mọi thiết bị";
        if (target instanceof List<?>) {
            List<?> tList = (List<?>) target;
            List<String> names = new ArrayList<>();
            for (Map.Entry<String, String> e : ids.entrySet()) {
                if (tList.contains(e.getValue())) names.add(clients.get(e.getKey()));
            }
            label = String.join(", ", names);
            row.put("to", new JSONArray(tList));
        } else {
            String tStr = String.valueOf(target);
            for (Map.Entry<String, String> e : ids.entrySet()) {
                if (tStr.equals(e.getValue())) { label = clients.get(e.getKey()); break; }
            }
            row.put("to", tStr);
        }
        row.put("sender", clients.get(senderKey));
        row.put("source", ids.get(senderKey));
        row.put("label", label);
        row.put("at", System.currentTimeMillis() / 1000.0);
        history.add(row);
        String g = row.optString("folderId", "");
        if (!g.isEmpty()) {
            groups.computeIfAbsent(g, k -> new ArrayList<>()).add(row);
            totals.put(g, totals.getOrDefault(g, 0L) + Math.max(0L, row.optLong("size", 0L)));
        }
        String cardKey = !g.isEmpty() ? g : row.optString("id", randomToken());
        cards.remove(cardKey);
        cards.put(cardKey, row);
        revision++;
    }

    private boolean allowedLocked(String key, JSONObject row) {
        if (key.equals(hostKey)) return true;
        String myId = ids.get(key);
        if (myId == null) return false;
        Object to = row.opt("to");
        if ("all".equals(to)) return true;
        if (myId.equals(row.optString("source")) || myId.equals(String.valueOf(to))) return true;
        if (to instanceof JSONArray) {
            JSONArray arr = (JSONArray) to;
            for (int i = 0; i < arr.length(); i++) {
                if (myId.equals(arr.optString(i))) return true;
            }
        }
        return false;
    }

    private boolean matchesQuery(JSONObject row, String q) {
        if (q == null || q.isEmpty()) return true;
        String hay = (row.optString("folder") + " " + row.optString("name") + " " + row.optString("text")
            + " " + row.optString("sender") + " " + row.optString("label")).toLowerCase(Locale.ROOT);
        return hay.contains(q);
    }

    private JSONArray compactItemsLocked(String key, String q) throws JSONException {
        JSONArray res = new JSONArray();
        List<JSONObject> ordered = new ArrayList<>(cards.values());
        Collections.reverse(ordered);
        for (JSONObject row : ordered) {
            if (!allowedLocked(key, row)) continue;
            String g = row.optString("folderId", "");
            if (g.isEmpty()) {
                if (matchesQuery(row, q)) res.put(row);
                continue;
            }
            List<JSONObject> batch = groups.get(g);
            if (batch == null) continue;
            if (batch.size() <= 60 && !removed.containsKey(g)) {
                for (int i = batch.size() - 1; i >= 0; i--) {
                    if (matchesQuery(batch.get(i), q)) res.put(batch.get(i));
                }
            } else {
                int count = 0;
                if (q != null && !q.isEmpty()) {
                    for (JSONObject x : batch) if (matchesQuery(x, q)) count++;
                } else count = batch.size();
                if (count > 0) {
                    JSONObject summary = new JSONObject(row.toString());
                    summary.put("count", batch.size());
                    summary.put("matched", count);
                    summary.put("total", totals.getOrDefault(g, 0L));
                    summary.put("expected", Math.max(0, row.optInt("expected", 0) - removed.getOrDefault(g, 0)));
                    res.put(summary);
                }
            }
        }
        return res;
    }

    private JSONArray visibleItemsLocked(String key) {
        JSONArray res = new JSONArray();
        for (int i = history.size() - 1; i >= 0; i--) {
            JSONObject row = history.get(i);
            if (allowedLocked(key, row)) res.put(row);
        }
        return res;
    }

    private JSONObject buildState(String key, int revRequested, String search, boolean compact) throws JSONException {
        long now = System.currentTimeMillis();
        JSONArray online = new JSONArray();
        for (Map.Entry<String, String> e : clients.entrySet()) {
            String k = e.getKey();
            Long last = seen.get(k);
            if (k.equals(hostKey) || (last != null && now - last < 20_000L)) {
                online.put(new JSONObject().put("id", ids.get(k)).put("name", e.getValue()));
            }
        }
        JSONObject info = new JSONObject();
        info.put("me", ids.get(key));
        info.put("name", clients.get(key));
        info.put("devices", online);
        if (revRequested == revision) {
            info.put("items", JSONObject.NULL);
        } else {
            info.put("items", compact ? compactItemsLocked(key, search.toLowerCase(Locale.ROOT)) : visibleItemsLocked(key));
        }
        info.put("rev", revision);
        info.put("version", sink.serverVersion());
        info.put("library", effectiveLibraryModeLocked(key));
        info.put("trusted", false);
        info.put("secure", false);
        info.put("hostKind", "phone");
        return info;
    }

    private void acceptLoop() {
        while (running && serverSocket != null && !serverSocket.isClosed()) {
            try {
                Socket client = serverSocket.accept();
                workers.execute(() -> handleSocket(client));
            } catch (IOException e) {
                if (running) continue;
                break;
            }
        }
    }

    private static final class HttpErr extends Exception {
        final int code;
        HttpErr(int code, String msg) { super(msg); this.code = code; }
    }

    private void handleSocket(Socket sock) {
        try (Socket s = sock) {
            InputStream rawIn = new BufferedInputStream(s.getInputStream(), 65536);
            OutputStream rawOut = new BufferedOutputStream(s.getOutputStream(), 65536);
            String localIp = cleanIp(s.getLocalAddress() != null ? s.getLocalAddress().getHostAddress() : "");
            while (true) {
                s.setSoTimeout(12_000);
                HttpReq req = readRequest(rawIn, rawOut, s);
                if (req == null) return;
                s.setSoTimeout(60_000);
                boolean keepAlive = !"close".equalsIgnoreCase(req.headers.get("connection"));
                try {
                    boolean handled = dispatch(req, rawOut, keepAlive, localIp);
                    rawOut.flush();
                    if (!handled || !keepAlive) return;
                } catch (HttpErr err) {
                    sendSimple(rawOut, err.code, err.getMessage(), "text/plain; charset=utf-8", false);
                    rawOut.flush();
                    return;
                }
            }
        } catch (Exception ignored) {}
    }

    private static String cleanIp(String ip) {
        if (ip == null) return "";
        int zone = ip.indexOf('%');
        return zone >= 0 ? ip.substring(0, zone) : ip;
    }

    private static final class HttpReq {
        final String method;
        final String path;
        final Map<String, String> query;
        final Map<String, String> headers;
        final byte[] body;
        final String remoteIp;

        HttpReq(String method, String path, Map<String, String> query, Map<String, String> headers, byte[] body, String remoteIp) {
            this.method = method;
            this.path = path;
            this.query = query;
            this.headers = headers;
            this.body = body;
            this.remoteIp = remoteIp;
        }
    }

    private HttpReq readRequest(InputStream in, OutputStream out, Socket sock) throws IOException, HttpErr {
        ByteArrayOutputStream headerBuf = new ByteArrayOutputStream(1024);
        int state = 0;
        while (true) {
            int b = in.read();
            if (b == -1) return null;
            headerBuf.write(b);
            if (headerBuf.size() > MAX_HEADER_BYTES) throw new HttpErr(400, "Headers too large");
            if (b == '\r') state = (state == 2) ? 3 : 1;
            else if (b == '\n') {
                if (state == 3) break;
                state = (state == 1) ? 2 : 0;
            } else state = 0;
        }
        String rawHead = headerBuf.toString("ISO-8859-1");
        String[] lines = rawHead.split("\r\n");
        if (lines.length == 0 || lines[0].isEmpty()) return null;
        String[] reqLine = lines[0].split(" ");
        if (reqLine.length < 2) throw new HttpErr(400, "Bad request");
        String method = reqLine[0].toUpperCase(Locale.US);
        String target = reqLine[1];
        String path = target;
        Map<String, String> query = new HashMap<>();
        int qIdx = target.indexOf('?');
        if (qIdx >= 0) {
            path = target.substring(0, qIdx);
            for (String pair : target.substring(qIdx + 1).split("&")) {
                int eq = pair.indexOf('=');
                if (eq > 0) {
                    query.put(URLDecoder.decode(pair.substring(0, eq), "UTF-8"),
                              URLDecoder.decode(pair.substring(eq + 1), "UTF-8"));
                } else if (!pair.isEmpty()) {
                    query.put(URLDecoder.decode(pair, "UTF-8"), "");
                }
            }
        }
        Map<String, String> headers = new HashMap<>();
        for (int i = 1; i < lines.length; i++) {
            int col = lines[i].indexOf(':');
            if (col > 0) headers.put(lines[i].substring(0, col).trim().toLowerCase(Locale.US), lines[i].substring(col + 1).trim());
        }
        if ("100-continue".equalsIgnoreCase(headers.get("expect"))) {
            out.write("HTTP/1.1 100 Continue\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            out.flush();
        }
        long cl = 0;
        if (headers.containsKey("content-length")) {
            try { cl = Long.parseLong(headers.get("content-length")); } catch (NumberFormatException e) { throw new HttpErr(400, "Bad content-length"); }
        }
        long maxBody = "/chunk".equals(path) ? MAX_CHUNK_BYTES : MAX_JSON_BYTES;
        if (cl < 0 || cl > maxBody) throw new HttpErr(413, "Payload too large");
        byte[] body = new byte[(int) cl];
        int read = 0;
        while (read < cl) {
            int n = in.read(body, read, (int) cl - read);
            if (n < 0) throw new EOFException("Unexpected EOF");
            read += n;
        }
        String remote = cleanIp(((InetSocketAddress) sock.getRemoteSocketAddress()).getAddress().getHostAddress());
        return new HttpReq(method, path, query, headers, body, remote);
    }

    private boolean isAllowedHost(String hostHeader, String socketLocalIp) {
        if (hostHeader == null || hostHeader.isEmpty()) return false;
        int p = getPort();
        String expectedSuffix = ":" + p;
        if (hostHeader.equals("127.0.0.1" + expectedSuffix) || hostHeader.equals("localhost" + expectedSuffix)) return true;
        if (!socketLocalIp.isEmpty() && hostHeader.equals(socketLocalIp + expectedSuffix)) return true;
        for (String addr : sink.localAddresses()) {
            if (hostHeader.equals(addr + expectedSuffix)) return true;
        }
        // Fallback for link-local/tethering IPs when interface query lags slightly
        try {
            int colon = hostHeader.lastIndexOf(':');
            if (colon > 0) {
                int reqPort = Integer.parseInt(hostHeader.substring(colon + 1));
                String hostOnly = hostHeader.substring(0, colon);
                if (reqPort == p && NetworkInterface.getByInetAddress(InetAddress.getByName(hostOnly)) != null) {
                    return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private boolean dispatch(HttpReq r, OutputStream out, boolean keepAlive, String localIp) throws Exception {
        String hostHdr = r.headers.get("host");
        if (!isAllowedHost(hostHdr, localIp)) throw new HttpErr(403, "Invalid host");
        String origin = r.headers.get("origin");
        if (origin != null && !"null".equalsIgnoreCase(origin) && !origin.equals("http://" + hostHdr)) {
            throw new HttpErr(403, "Forbidden origin");
        }

        if ("/".equals(r.path) && ("GET".equals(r.method) || "HEAD".equals(r.method))) {
            byte[] custom = sink.webHtmlBytes();
            byte[] html = custom != null ? custom : fallbackMobileWebHtml().getBytes(StandardCharsets.UTF_8);
            sendBytes(out, 200, "HEAD".equals(r.method) ? new byte[0] : html, "text/html; charset=utf-8",
                "Referrer-Policy: no-referrer\r\nX-Frame-Options: DENY\r\nCache-Control: no-store\r\n", keepAlive);
            return true;
        }
        if ("/hash.js".equals(r.path) && "GET".equals(r.method)) {
            byte[] js = sink.hashJsBytes();
            if (js == null) throw new HttpErr(404, "Not found");
            sendBytes(out, 200, js, "application/javascript; charset=utf-8", "Cache-Control: no-store\r\n", keepAlive);
            return true;
        }
        if ("/LanDrop-Android.apk".equals(r.path) && ("GET".equals(r.method) || "HEAD".equals(r.method))) {
            File apk = sink.apkFile();
            if (apk == null || !apk.isFile()) throw new HttpErr(404, "APK not found");
            sendFileStream(out, new FileInputStream(apk), apk.length(), r.headers.get("range"),
                "application/vnd.android.package-archive",
                "Content-Disposition: attachment; filename=LanDrop-Android.apk\r\nCache-Control: no-store\r\n",
                "HEAD".equals(r.method));
            return false;
        }
        if (r.path.startsWith("/get/") && ("GET".equals(r.method) || "HEAD".equals(r.method))) {
            StoredFile sf = storedFileById(r.path.substring(5));
            if (sf == null) throw new HttpErr(404, "Not found");
            serveStoredFile(out, sf, r.query.containsKey("inline"), r.headers.get("range"), "HEAD".equals(r.method));
            return false;
        }
        if (r.path.startsWith("/library/") && ("GET".equals(r.method) || "HEAD".equals(r.method))) {
            String ticketId = r.path.substring(9);
            LibraryTicket ticket;
            synchronized (stateLock) {
                long now = System.currentTimeMillis();
                libraryTickets.values().removeIf(t -> t.expiresAt < now);
                ticket = libraryTickets.get(ticketId);
                if (ticket == null || !clients.containsKey(ticket.clientKey) || "off".equals(effectiveLibraryModeLocked(ticket.clientKey))) {
                    throw new HttpErr(403, "Forbidden");
                }
            }
            StoredFile sf;
            try {
                sf = sink.openSharedFile(ticket.relPath);
            } catch (IOException e) {
                throw new HttpErr(404, "Not found");
            }
            if (sf == null) throw new HttpErr(404, "Not found");
            boolean wantInline = !r.query.containsKey("download");
            serveStoredFile(out, sf, wantInline, r.headers.get("range"), "HEAD".equals(r.method));
            return false;
        }
        if (r.path.startsWith("/zip/") && ("GET".equals(r.method) || "HEAD".equals(r.method))) {
            ZipTicket ticket;
            synchronized (stateLock) {
                long now = System.currentTimeMillis();
                zipTickets.values().removeIf(t -> t.expiresAt < now);
                ticket = zipTickets.get(r.path.substring(5));
                if (ticket != null && ticket.sharedDirRel != null && (!clients.containsKey(ticket.clientKey) || "off".equals(effectiveLibraryModeLocked(ticket.clientKey)))) {
                    ticket = null;
                }
            }
            if (ticket == null) throw new HttpErr(404, "Zip expired");
            String encoded = URLEncoder.encode(ticket.archiveName, "UTF-8").replace("+", "%20");
            String headers = "HTTP/1.1 200 OK\r\nContent-Type: application/zip\r\n"
                + "Content-Disposition: attachment; filename*=UTF-8''" + encoded + "\r\n"
                + "Cache-Control: no-store\r\nConnection: close\r\n\r\n";
            out.write(headers.getBytes(StandardCharsets.US_ASCII));
            if (!"HEAD".equals(r.method)) {
                try (ZipOutputStream zos = new ZipOutputStream(out)) {
                    byte[] buf = new byte[32768];
                    Set<String> used = new HashSet<>();
                    if (ticket.sharedDirRel != null) {
                        for (SharedZipLeaf leaf : sink.collectSharedTree(ticket.sharedDirRel)) {
                            String arcName = leaf.archivePath;
                            if (!used.add(arcName)) arcName = used.size() + "_" + arcName;
                            zos.putNextEntry(new ZipEntry(arcName));
                            try (InputStream in = sink.openStored(leaf.file)) {
                                int n;
                                while ((n = in.read(buf)) != -1) zos.write(buf, 0, n);
                            }
                            zos.closeEntry();
                        }
                    } else {
                        for (JSONObject item : ticket.entries) {
                            StoredFile sf = storedFileById(item.optString("id"));
                            if (sf == null) continue;
                            String arcName = item.optString("folder", "") + item.optString("name", sf.displayName);
                            if (!used.add(arcName)) arcName = item.optString("id").substring(0, Math.min(6, item.optString("id").length())) + "_" + arcName;
                            zos.putNextEntry(new ZipEntry(arcName));
                            try (InputStream in = sink.openStored(sf)) {
                                int n;
                                while ((n = in.read(buf)) != -1) zos.write(buf, 0, n);
                            }
                            zos.closeEntry();
                        }
                    }
                    zos.finish();
                }
            }
            return false;
        }
        if (!"POST".equals(r.method) || !r.headers.containsKey("x-lan")) throw new HttpErr(403, "Forbidden");
        String key = r.headers.get("x-lan");
        if ("/chunk".equals(r.path)) {
            handleChunk(key, r, out, keepAlive);
            return true;
        }
        JSONObject data;
        try {
            String raw = r.body.length == 0 ? "{}" : new String(r.body, StandardCharsets.UTF_8);
            data = new JSONObject(raw);
        } catch (JSONException e) {
            throw new HttpErr(400, "Invalid JSON");
        }
        Object reply = handleJsonPost(key, r.path, r.query, data, r.remoteIp);
        byte[] jsonBytes = toJsonBytes(reply);
        sendBytes(out, 200, jsonBytes, "application/json; charset=utf-8", "Cache-Control: no-store\r\n", keepAlive);
        return true;
    }

    private void serveStoredFile(OutputStream out, StoredFile sf, boolean inlineRequested, String rangeHeader, boolean headOnly) throws IOException {
        int dot = sf.displayName.lastIndexOf('.');
        String ext = dot >= 0 ? sf.displayName.substring(dot).toLowerCase(Locale.ROOT) : "";
        String previewMime = PREVIEW_MIME.get(ext);
        String mime = (inlineRequested && previewMime != null) ? previewMime : "application/octet-stream";
        String disp = (inlineRequested && previewMime != null) ? "inline" : "attachment";
        String encoded = URLEncoder.encode(sf.displayName, "UTF-8").replace("+", "%20");
        String extra = "Content-Disposition: " + disp + "; filename*=UTF-8''" + encoded + "\r\n"
            + "X-Content-Type-Options: nosniff\r\nCache-Control: no-store\r\n"
            + "Content-Security-Policy: default-src 'none'; media-src 'self'; img-src 'self'\r\n";
        sendFileStream(out, sink.openStored(sf), sf.size, rangeHeader, mime, extra, headOnly);
    }

    private Object handleJsonPost(String key, String path, Map<String, String> query, JSONObject data, String remoteIp) throws Exception {
        long now = System.currentTimeMillis();
        if ("/pair".equals(path)) {
            synchronized (stateLock) {
                List<Long> tries = failures.computeIfAbsent(remoteIp, k -> new ArrayList<>());
                tries.removeIf(t -> t <= now - 60_000L);
                String code = data.optString("code", "");
                if (!code.equals(invite)) {
                    if (tries.size() >= 6) throw new HttpErr(429, "Too many attempts");
                    if (!code.equals(pin)) {
                        tries.add(now);
                        throw new HttpErr(401, "Wrong PIN");
                    }
                }
                String newKey = randomToken();
                ids.put(newKey, randomToken());
                clients.put(newKey, uniqueName(data.optString("name", "")));
                clientIps.put(newKey, remoteIp);
                seen.put(newKey, now);
                revision++;
                sink.onStateChanged();
                return newKey;
            }
        }
        synchronized (stateLock) {
            if (!clients.containsKey(key)) throw new HttpErr(401, "Unauthorized");
        }
        if ("/browse".equals(path)) {
            String relDir = sanitizeRelPath(data.optString("dir", ""));
            synchronized (stateLock) {
                if ("off".equals(effectiveLibraryModeLocked(key))) {
                    throw new HttpErr(403, "Phone library is off");
                }
            }
            List<SharedNode> nodes = sink.listShared(relDir);
            JSONArray out = new JSONArray();
            synchronized (stateLock) {
                if (!clients.containsKey(key) || "off".equals(effectiveLibraryModeLocked(key))) {
                    throw new HttpErr(403, "Phone library is off");
                }
                libraryTickets.values().removeIf(t -> t.expiresAt < now);
                for (SharedNode n : nodes) {
                    JSONObject row = new JSONObject()
                        .put("name", n.name)
                        .put("rel", n.rel)
                        .put("dir", n.dir)
                        .put("size", n.size);
                    if (!n.dir) {
                        String tk = randomToken();
                        libraryTickets.put(tk, new LibraryTicket(key, n.rel, now + LIBRARY_TICKET_TTL_MS));
                        row.put("url", "/library/" + tk);
                    } else {
                        row.put("url", JSONObject.NULL);
                    }
                    out.put(row);
                }
            }
            return out;
        }
        if ("/rights".equals(path) && hostKey.equals(key)) {
            String targetId = data.optString("id", "");
            if (data.optBoolean("kick", false)) {
                if (!kickClient(targetId)) throw new HttpErr(404, "Not found");
                return Boolean.TRUE;
            }
            if (data.has("mode")) {
                if (!setClientMode(targetId, data.optString("mode", "off"))) throw new HttpErr(400, "Invalid rights");
                return Boolean.TRUE;
            }
            throw new HttpErr(400, "Bad rights payload");
        }
        if ("/state".equals(path)) {
            synchronized (stateLock) {
                seen.put(key, now);
                return buildState(key, data.optInt("rev", -1), data.optString("search", ""), data.optBoolean("compact", false));
            }
        }
        if ("/rename".equals(path)) {
            synchronized (stateLock) {
                String wanted = data.optString("name", "");
                if (!wanted.equals(clients.get(key))) {
                    clients.put(key, uniqueName(wanted));
                    revision++;
                    sink.onStateChanged();
                }
                return clients.get(key);
            }
        }
        if ("/text".equals(path)) {
            String msg = data.optString("text", "").trim();
            if (msg.length() > 20_000) msg = msg.substring(0, 20_000);
            synchronized (stateLock) {
                Object target = resolveRecipientLocked(data.opt("to"));
                if (!msg.isEmpty()) publishLocked(key, target, new JSONObject().put("text", msg));
            }
            sink.onStateChanged();
            return Boolean.TRUE;
        }
        if ("/children".equals(path)) {
            synchronized (stateLock) {
                List<JSONObject> batch = groups.get(data.optString("folderId", ""));
                if (batch == null || batch.isEmpty() || !allowedLocked(key, batch.get(0))) throw new HttpErr(404, "Not found");
                int start = Math.max(0, data.optInt("start", 0));
                String q = data.optString("search", "").toLowerCase(Locale.ROOT);
                List<JSONObject> filtered = new ArrayList<>();
                for (JSONObject item : batch) if (matchesQuery(item, q)) filtered.add(item);
                JSONArray page = new JSONArray();
                for (int i = start; i < Math.min(filtered.size(), start + 60); i++) page.put(filtered.get(i));
                return page;
            }
        }
        if ("/zip".equals(path)) {
            if (data.has("directory")) {
                String dirRel = sanitizeRelPath(data.optString("directory", ""));
                synchronized (stateLock) {
                    if ("off".equals(effectiveLibraryModeLocked(key))) throw new HttpErr(403, "Forbidden");
                    String label = dirRel.isEmpty() ? "ChiaSe" : dirRel.substring(dirRel.lastIndexOf('/') + 1);
                    String ticket = randomToken();
                    zipTickets.put(ticket, new ZipTicket(null, dirRel, key, clean(label) + ".zip", now + ZIP_TTL_MS));
                    return "/zip/" + ticket;
                }
            }
            synchronized (stateLock) {
                List<JSONObject> selected = new ArrayList<>();
                String archiveLabel = "LanDrop";
                String folderId = data.optString("folderId", "");
                if (!folderId.isEmpty()) {
                    List<JSONObject> batch = groups.get(folderId);
                    if (batch == null || batch.isEmpty() || !allowedLocked(key, batch.get(0))) throw new HttpErr(404, "Not found");
                    selected.addAll(batch);
                    String rootDir = batch.get(0).optString("folder", "LanDrop").split("/")[0];
                    if (!rootDir.isEmpty()) archiveLabel = rootDir;
                } else {
                    String q = data.optString("search", "").toLowerCase(Locale.ROOT);
                    JSONArray idArr = data.optJSONArray("ids");
                    Set<String> wantIds = new HashSet<>();
                    if (idArr != null) for (int i = 0; i < idArr.length(); i++) wantIds.add(idArr.optString(i));
                    JSONArray grpArr = data.optJSONArray("groups");
                    if (grpArr != null) {
                        for (int i = 0; i < grpArr.length(); i++) {
                            List<JSONObject> batch = groups.get(grpArr.optString(i));
                            if (batch == null || batch.isEmpty() || !allowedLocked(key, batch.get(0))) continue;
                            for (JSONObject item : batch) if (matchesQuery(item, q)) selected.add(item);
                        }
                    }
                    if (!wantIds.isEmpty()) {
                        for (JSONObject item : history) {
                            String fid = item.optString("id");
                            if (wantIds.contains(fid) && allowedLocked(key, item) && matchesQuery(item, q)) selected.add(item);
                        }
                    }
                    if (selected.isEmpty()) throw new HttpErr(404, "Not found");
                }
                String ticket = randomToken();
                zipTickets.put(ticket, new ZipTicket(selected, null, key, clean(archiveLabel) + ".zip", now + ZIP_TTL_MS));
                return "/zip/" + ticket;
            }
        }
        if ("/revoke".equals(path)) {
            boolean changed = false;
            synchronized (stateLock) {
                String myId = ids.get(key);
                String folderId = data.optString("folderId", "");
                String itemId = data.optString("id", "");
                if (!folderId.isEmpty()) {
                    List<JSONObject> batch = groups.get(folderId);
                    if (batch == null || batch.isEmpty()) throw new HttpErr(404, "Not found");
                    if (!key.equals(hostKey) && !myId.equals(batch.get(0).optString("source"))) throw new HttpErr(403, "Forbidden");
                    revoked.add(folderId);
                    cards.remove(folderId);
                    groups.remove(folderId);
                    totals.remove(folderId);
                    removed.remove(folderId);
                    for (JSONObject row : batch) files.remove(row.optString("id"));
                    history.removeIf(r -> folderId.equals(r.optString("folderId")));
                    for (PendingUpload up : pending.values()) {
                        if (folderId.equals(up.folderId)) up.canceled = true;
                    }
                    changed = true;
                } else if (!itemId.isEmpty()) {
                    JSONObject row = null;
                    for (JSONObject item : history) {
                        if (itemId.equals(item.optString("id"))) { row = item; break; }
                    }
                    if (row == null) throw new HttpErr(404, "Not found");
                    if (!key.equals(hostKey) && !myId.equals(row.optString("source"))) throw new HttpErr(403, "Forbidden");
                    history.remove(row);
                    files.remove(itemId);
                    String g = row.optString("folderId", "");
                    if (g.isEmpty()) cards.remove(itemId);
                    else {
                        List<JSONObject> batch = groups.get(g);
                        if (batch != null) {
                            batch.remove(row);
                            totals.put(g, Math.max(0L, totals.getOrDefault(g, 0L) - row.optLong("size", 0L)));
                            removed.put(g, removed.getOrDefault(g, 0) + 1);
                            if (batch.isEmpty()) { cards.remove(g); groups.remove(g); totals.remove(g); removed.remove(g); }
                            else cards.put(g, batch.get(batch.size() - 1));
                        }
                    }
                    changed = true;
                }
                if (changed) revision++;
            }
            if (changed) sink.onStateChanged();
            return Boolean.TRUE;
        }
        if ("/start".equals(path)) {
            long size = data.optLong("size", -1L);
            if (size < 0) throw new HttpErr(400, "Bad size");
            String mode = data.optString("mode", "send");
            if (!"send".equals(mode) && !"shared".equals(mode) && !"backup".equals(mode)) {
                throw new HttpErr(400, "Bad mode");
            }
            String folder;
            if ("shared".equals(mode)) {
                synchronized (stateLock) {
                    if (!"write".equals(effectiveLibraryModeLocked(key))) throw new HttpErr(403, "Shared write disabled");
                }
                folder = sanitizeRelPath(data.optString("folder", ""));
                if (!folder.isEmpty()) folder += "/";
            } else {
                String[] rawParts = data.optString("folder", "").split("/");
                StringBuilder cleanFolder = new StringBuilder();
                for (int i = 0; i < Math.min(32, rawParts.length); i++) {
                    if (!rawParts[i].isEmpty()) cleanFolder.append(clean(rawParts[i])).append('/');
                }
                folder = cleanFolder.toString();
                if ("backup".equals(mode)) {
                    String devPart = clean(clients.get(key));
                    Calendar cal = Calendar.getInstance();
                    String ym = String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1);
                    folder = devPart + "/" + ym + "/" + folder;
                }
            }
            String name = clean(data.optString("name", "file"));
            String resume = data.optString("resume", "");
            String uid = randomToken();
            synchronized (stateLock) {
                Object target = "send".equals(mode) ? resolveRecipientLocked(data.opt("to")) : "host";
                String identity = ids.get(key);
                if (resume.matches("[A-Za-z0-9_-]{32}") && !receipts.containsKey(resume) && pending.containsKey(resume)) {
                    PendingUpload prev = pending.get(resume);
                    if (prev.lock.isLocked() || !prev.name.equals(name) || prev.size != size) throw new HttpErr(409, "Resume mismatch");
                    uid = resume;
                }
                File tmp = new File(tempDir, uid + ".part");
                long offset = tmp.exists() ? tmp.length() : 0L;
                boolean verify = data.optBoolean("verify", false);
                if (offset > size || (offset > 0 && !verify)) throw new HttpErr(409, "Offset invalid");
                if (size - offset > sink.freeBytes()) throw new HttpErr(507, "No storage space");
                String batch = data.optString("batch", "");
                if (batch.length() > 64) batch = batch.substring(0, 64);
                String folderId = "";
                int expected = 0;
                if (!folder.isEmpty() && "send".equals(mode)) {
                    String top = folder.substring(0, folder.indexOf('/'));
                    folderId = computeFolderId(identity, target, top, batch);
                    if (revoked.contains(folderId)) throw new HttpErr(410, "Folder revoked");
                    expected = Math.max(0, data.optInt("expected", 0));
                }
                pending.put(uid, new PendingUpload(key, tmp, name, size, mode, verify, identity, folderId, expected, batch, target, folder, offset));
                sink.onStateChanged();
                return uid;
            }
        }
        String uid = query.get("id");
        if (uid == null) throw new HttpErr(404, "Missing id");
        if ("/offset".equals(path)) {
            synchronized (stateLock) {
                long[] done = receipts.get(uid);
                if (done != null) {
                    PendingUpload pCheck = pending.get(uid);
                    if (pCheck == null) return new JSONObject().put("complete", true).put("size", done[0]);
                }
                PendingUpload up = pending.get(uid);
                if (up == null || !up.key.equals(key)) throw new HttpErr(404, "Not found");
                return up.tmp.exists() ? up.tmp.length() : 0L;
            }
        }
        if ("/cancel".equals(path)) {
            PendingUpload up;
            synchronized (stateLock) {
                up = pending.get(uid);
                if (up == null || !up.key.equals(key)) throw new HttpErr(404, "Not found");
                up.canceled = true;
            }
            up.lock.lock();
            try {
                up.tmp.delete();
                synchronized (stateLock) { pending.remove(uid); }
            } finally { up.lock.unlock(); }
            sink.onStateChanged();
            return Boolean.TRUE;
        }
        throw new HttpErr(404, "Unknown route");
    }

    private void handleChunk(String key, HttpReq r, OutputStream out, boolean keepAlive) throws Exception {
        synchronized (stateLock) {
            if (!clients.containsKey(key)) throw new HttpErr(401, "Unauthorized");
        }
        String uid = r.query.get("id");
        if (uid == null) throw new HttpErr(404, "Missing id");
        PendingUpload up;
        synchronized (stateLock) { up = pending.get(uid); }
        if (up == null || !up.key.equals(key)) throw new HttpErr(404, "Not found");

        long reqOffset;
        try { reqOffset = Long.parseLong(r.query.get("offset")); } catch (Exception e) { throw new HttpErr(409, "Bad offset"); }

        up.lock.lock();
        try {
            synchronized (stateLock) {
                if (!pending.containsKey(uid)) throw new HttpErr(404, "Gone");
                if ("shared".equals(up.mode) && !"write".equals(effectiveLibraryModeLocked(key))) {
                    throw new HttpErr(403, "Forbidden");
                }
            }
            if (up.canceled) throw new HttpErr(409, "Canceled");
            long currentOffset = up.tmp.exists() ? up.tmp.length() : 0L;
            if (reqOffset != currentOffset || currentOffset + r.body.length > up.size) throw new HttpErr(409, "Offset mismatch");
            if (r.body.length > 0) {
                try (FileOutputStream fos = new FileOutputStream(up.tmp, true)) { fos.write(r.body); }
            }
            currentOffset += r.body.length;
            up.offset = currentOffset;
            if (currentOffset == up.size) {
                String actualSha = sha256File(up.tmp);
                synchronized (stateLock) {
                    if (!clients.containsKey(key)) { up.tmp.delete(); throw new HttpErr(401, "Unauthorized"); }
                    if (!up.folderId.isEmpty() && revoked.contains(up.folderId)) {
                        up.tmp.delete();
                        pending.remove(uid);
                        throw new HttpErr(410, "Revoked");
                    }
                }
                if (up.canceled) { up.tmp.delete(); synchronized (stateLock) { pending.remove(uid); } throw new HttpErr(409, "Canceled"); }
                if (up.verify && !actualSha.equalsIgnoreCase(String.valueOf(r.headers.get("x-sha256")))) {
                    up.tmp.delete();
                    synchronized (stateLock) { pending.remove(uid); }
                    throw new HttpErr(422, "SHA-256 mismatch");
                }
                StoredFile saved;
                if ("shared".equals(up.mode)) {
                    saved = sink.persistSharedFile(up.folder, up.name, up.tmp);
                } else if ("backup".equals(up.mode)) {
                    saved = sink.persistBackupFile(up.folder, up.name, up.tmp);
                } else {
                    saved = sink.persistFile(up.folder, up.name, up.tmp);
                }
                up.tmp.delete();
                synchronized (stateLock) {
                    String fid = randomToken();
                    files.put(fid, saved);
                    JSONObject item = new JSONObject()
                        .put("original", up.name)
                        .put("name", saved.displayName)
                        .put("size", saved.size)
                        .put("id", fid)
                        .put("folder", up.folder)
                        .put("sha256", actualSha)
                        .put("mode", up.mode)
                        .put("folderId", up.folderId)
                        .put("expected", up.expected)
                        .put("batch", up.batch);
                    publishLocked(key, up.target, item);
                    receipts.put(uid, new long[]{saved.size});
                    pending.remove(uid);
                }
            }
            sink.onStateChanged();
            sendBytes(out, 200, toJsonBytes(currentOffset), "application/json; charset=utf-8", "Cache-Control: no-store\r\n", keepAlive);
        } finally {
            up.lock.unlock();
        }
    }

    private static String sha256Hex(byte[] data) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(data);
        StringBuilder sb = new StringBuilder(64);
        for (byte b : d) sb.append(String.format(Locale.US, "%02x", b & 0xff));
        return sb.toString();
    }

    private static String sha256File(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] buf = new byte[65536];
        if (f.exists()) {
            try (InputStream in = new FileInputStream(f)) {
                int n;
                while ((n = in.read(buf)) != -1) md.update(buf, 0, n);
            }
        }
        byte[] d = md.digest();
        StringBuilder sb = new StringBuilder(64);
        for (byte b : d) sb.append(String.format(Locale.US, "%02x", b & 0xff));
        return sb.toString();
    }

    private static byte[] toJsonBytes(Object val) {
        if (val == null || val == JSONObject.NULL) return "null".getBytes(StandardCharsets.UTF_8);
        if (val instanceof String) return JSONObject.quote((String) val).getBytes(StandardCharsets.UTF_8);
        return String.valueOf(val).getBytes(StandardCharsets.UTF_8);
    }

    private static void sendSimple(OutputStream out, int code, String text, String mime, boolean keepAlive) throws IOException {
        sendBytes(out, code, (text == null ? "" : text).getBytes(StandardCharsets.UTF_8), mime, "", keepAlive);
    }

    private static void sendBytes(OutputStream out, int code, byte[] body, String mime, String extraHeaders, boolean keepAlive) throws IOException {
        String reason = code == 200 ? "OK" : ("Err " + code);
        String head = "HTTP/1.1 " + code + " " + reason + "\r\nContent-Type: " + mime + "\r\nContent-Length: " + body.length
            + "\r\n" + extraHeaders + "Connection: " + (keepAlive ? "keep-alive" : "close") + "\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
    }

    private static void sendFileStream(OutputStream out, InputStream in, long length, String rangeHeader,
                                       String mime, String extraHeaders, boolean headOnly) throws IOException {
        try (InputStream src = in) {
            long start = 0;
            long end = length > 0 ? length - 1 : -1;
            boolean partial = false;
            if (rangeHeader != null && length > 0 && rangeHeader.toLowerCase(Locale.US).startsWith("bytes=")) {
                String spec = rangeHeader.substring(6).split(",")[0].trim();
                int dash = spec.indexOf('-');
                if (dash >= 0) {
                    try {
                        String a = spec.substring(0, dash).trim();
                        String b = spec.substring(dash + 1).trim();
                        if (a.isEmpty() && !b.isEmpty()) {
                            long suffix = Long.parseLong(b);
                            if (suffix <= 0) throw new IllegalArgumentException();
                            start = Math.max(0L, length - suffix);
                            end = length - 1;
                        } else if (!a.isEmpty()) {
                            start = Long.parseLong(a);
                            end = b.isEmpty() ? (length - 1) : Math.min(length - 1, Long.parseLong(b));
                        }
                        if (start < 0 || start >= length || end < start) {
                            String h416 = "HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */" + length
                                + "\r\nConnection: close\r\n\r\n";
                            out.write(h416.getBytes(StandardCharsets.US_ASCII));
                            return;
                        }
                        partial = true;
                    } catch (Exception ignored) {}
                }
            }

            long remaining = partial ? (end - start + 1) : length;
            StringBuilder head = new StringBuilder();
            head.append(partial ? "HTTP/1.1 206 Partial Content\r\n" : "HTTP/1.1 200 OK\r\n");
            head.append("Content-Type: ").append(mime).append("\r\n");
            head.append("Accept-Ranges: bytes\r\n");
            if (partial) {
                head.append("Content-Range: bytes ").append(start).append('-').append(end).append('/').append(length).append("\r\n");
            }
            if (remaining >= 0) head.append("Content-Length: ").append(remaining).append("\r\n");
            head.append(extraHeaders).append("Connection: close\r\n\r\n");
            out.write(head.toString().getBytes(StandardCharsets.US_ASCII));

            if (!headOnly) {
                byte[] buf = new byte[65536];
                long toSkip = start;
                while (toSkip > 0) {
                    long skipped = src.skip(toSkip);
                    if (skipped > 0) { toSkip -= skipped; continue; }
                    int r = src.read(buf, 0, (int) Math.min(buf.length, toSkip));
                    if (r < 0) return;
                    toSkip -= r;
                }
                if (remaining < 0) {
                    int n;
                    while ((n = src.read(buf)) != -1) out.write(buf, 0, n);
                } else {
                    while (remaining > 0) {
                        int n = src.read(buf, 0, (int) Math.min(buf.length, remaining));
                        if (n < 0) break;
                        out.write(buf, 0, n);
                        remaining -= n;
                    }
                }
            }
        }
    }

    private String fallbackMobileWebHtml() {
        return "<!doctype html><html lang='vi'><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>"
            + "<title>LanDrop · Điện thoại</title><style>body{font-family:system-ui,sans-serif;background:#f4f6f4;color:#13231d;margin:0;padding:16px}"
            + ".card{background:#fff;border-radius:16px;padding:16px;margin-bottom:12px;border:1px solid #dbe5dd}h1{margin:0 0 8px;font-size:20px;color:#1b4d3e}"
            + "input,button{font:inherit;min-height:48px;border-radius:12px;box-sizing:border-box}input{width:100%;padding:10px 12px;border:1px solid #6e8077;margin:6px 0}"
            + "button{border:0;padding:12px 16px;background:#1b4d3e;color:#fff;font-weight:600;width:100%}button.sec{background:#e9efe9;color:#13231d}"
            + ".item{padding:10px 0;border-bottom:1px solid #e9efe9;display:flex;justify-content:space-between;gap:8px;align-items:center}a{color:#1b4d3e;font-weight:600}</style></head>"
            + "<body><div class='card'><h1>LanDrop · Kết nối điện thoại</h1><div id='auth'>"
            + "<input id='pin' inputmode='numeric' placeholder='PIN 6 số trên điện thoại nhận'><input id='dev' placeholder='Tên thiết bị của bạn' value='Trình duyệt'>"
            + "<button onclick='pair()'>Kết nối</button><p id='msg'></p></div>"
            + "<div id='room' style='display:none'><input type='file' id='f' multiple onchange='sendFiles(this.files)'>"
            + "<p id='prog'></p><input id='txt' placeholder='Gửi văn bản nhanh...'><button class='sec' onclick='sendText()'>Gửi văn bản</button>"
            + "<div id='list' style='margin-top:12px'></div></div></div>"
            + "<script>let k=sessionStorage.getItem('ldk')||'',rev=-1;const h=location.hash.slice(1).split('.')[0],CHUNK=2*1024*1024;"
            + "async function post(p,b,bin){const r=await fetch('/'+p,{method:'POST',headers:{'X-Lan':k||'pair','Content-Type':bin?'application/octet-stream':'application/json'},body:bin?b:JSON.stringify(b||{})});if(!r.ok)throw new Error(await r.text()||('HTTP '+r.status));return r.json();}"
            + "async function pair(code){try{k=await post('pair',{name:dev.value||'Web',code:code||pin.value.trim()});sessionStorage.setItem('ldk',k);auth.style.display='none';room.style.display='block';poll();}catch(e){msg.textContent='PIN sai hoặc phòng đã đóng.';}}"
            + "async function sendFiles(fs){try{for(const file of fs){const id=await post('start',{name:file.name,size:file.size,to:'host',verify:false,mode:'send'});let off=0;while(off<file.size||file.size===0){const slice=file.slice(off,Math.min(file.size,off+CHUNK));off=await post('chunk?id='+id+'&offset='+off,slice,true);prog.textContent='Đang gửi '+file.name+': '+Math.round((file.size?off*100/file.size:100))+'%';if(file.size===0)break;}}prog.textContent='Đã gửi xong.';}catch(e){prog.textContent='Lỗi gửi: '+e.message;}poll();}"
            + "async function sendText(){if(!txt.value.trim())return;await post('text',{to:'host',text:txt.value});txt.value='';poll();}"
            + "async function poll(){if(!k)return;try{const s=await post('state',{rev});if(s.items){rev=s.rev;list.innerHTML=s.items.map(i=>`<div class='item'><div><b>${(i.name||i.text||'').replace(/</g,'&lt;')}</b><div><small>${i.sender}</small></div></div>${i.id?`<a href='/get/${i.id}'>Tải</a>`:''}</div>`).join('')||'Chưa có mục nào';}setTimeout(poll,1800);}catch(e){k='';sessionStorage.removeItem('ldk');auth.style.display='block';room.style.display='none';}}"
            + "if(k){auth.style.display='none';room.style.display='block';poll();}else if(h.length===32)pair(h);</script></body></html>";
    }
}
