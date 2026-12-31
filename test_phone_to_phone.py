import os, subprocess, tempfile, zipfile
from pathlib import Path

HARNESS = r'''package vn.landroplocal.transfer;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.*;
import vn.landroplocal.transfer.host.PhoneHostCore;

public class PhoneToPhoneTest {
    public static void main(String[] args) throws Exception {
        File tmpRoot = new File(args[0]);
        File savedDir = new File(tmpRoot, "saved");
        File partsDir = new File(tmpRoot, "parts");
        savedDir.mkdirs();
        partsDir.mkdirs();

        Map<String, File> storedDisk = new HashMap<>();
        AtomicInteger notifyCount = new AtomicInteger(0);
        PhoneHostCore host = new PhoneHostCore(partsDir, new PhoneHostCore.HostSink() {
            public long freeBytes() { return 500_000_000L; }
            public PhoneHostCore.StoredFile persistFile(String safeFolder, String cleanName, File stagedPart) throws IOException {
                File dir = safeFolder.isEmpty() ? savedDir : new File(savedDir, safeFolder);
                dir.mkdirs();
                File dest = new File(dir, cleanName);
                int idx = 1;
                while (dest.exists()) {
                    int dot = cleanName.lastIndexOf('.');
                    String stem = dot > 0 ? cleanName.substring(0, dot) : cleanName;
                    String ext = dot > 0 ? cleanName.substring(dot) : "";
                    dest = new File(dir, stem + " (" + idx++ + ")" + ext);
                }
                Files.copy(stagedPart.toPath(), dest.toPath());
                String key = dest.getAbsolutePath();
                storedDisk.put(key, dest);
                return new PhoneHostCore.StoredFile(key, dest.getName(), dest.length());
            }
            public InputStream openStored(PhoneHostCore.StoredFile file) throws IOException {
                return new FileInputStream(new File(file.ref));
            }
            public File apkFile() { return null; }
            public List<String> localAddresses() { return Arrays.asList("127.0.0.1", "192.168.43.1"); }
            public void onStateChanged() { notifyCount.incrementAndGet(); }
        }, "RedmiReceive", 0);

        host.start();
        try {
            int port = host.getPort();
            String baseUrl = "http://127.0.0.1:" + port;
            String pin = host.getPin();
            String pairLink = host.pairLink("192.168.43.1");
            if (!LanValidation.validPeerQr(pairLink.replace(":" + port, ":8875"))) {
                throw new AssertionError("Invalid peer QR format: " + pairLink);
            }

            // 1. Mobile browser GET / check (must serve 2MB chunked uploader)
            HttpURLConnection home = (HttpURLConnection) new URL(baseUrl + "/").openConnection();
            if (home.getResponseCode() != 200) throw new AssertionError("GET / failed");
            try (InputStream hin = home.getInputStream()) {
                String html = new String(hin.readAllBytes(), StandardCharsets.UTF_8);
                if (!html.contains("CHUNK=2*1024*1024")) throw new AssertionError("Mobile web missing 2MB chunker");
            }
            home.disconnect();

            // 2. Pair Phone C via valid PIN BEFORE testing IP PIN brute-force rate limit
            String keyC = (String) new Link(baseUrl, "", "").post("pair", new JSONObject().put("name", "PhoneC").put("code", pin));
            Link phoneC = new Link(baseUrl, keyC, "");

            // 3. Wrong PIN brute-force rate limit (6 fails -> 429) while QR invite bypasses PIN lock
            for (int i = 0; i < 6; i++) {
                try {
                    new Link(baseUrl, "", "").post("pair", new JSONObject().put("name", "Attacker").put("code", "000000"));
                    if (!"000000".equals(pin)) throw new AssertionError("Expected 401 on wrong PIN");
                } catch (SecurityException expected) {
                }
            }
            try {
                new Link(baseUrl, "", "").post("pair", new JSONObject().put("name", "Attacker").put("code", "000000"));
                throw new AssertionError("Expected 429 lockout");
            } catch (java.net.ProtocolException rateLimited) {
                // 429 maps to ProtocolException in Link.java
            }

            // 4. Pair Phone A via QR invite even while same IP PIN is rate-limited
            String inviteCode = pairLink.substring(pairLink.indexOf('#') + 1, pairLink.indexOf('#') + 33);
            String keyA = (String) new Link(baseUrl, "", "").post("pair", new JSONObject().put("name", "PhoneA").put("code", inviteCode));
            Link phoneA = new Link(baseUrl, keyA, "");

            // Verify phone library browsing stays disabled (403)
            try {
                phoneA.post("browse", new JSONObject());
                throw new AssertionError("Expected 403 on phone browse");
            } catch (java.net.ProtocolException expected) {}

            // 4. Multi-chunk 4.5MB file with simulated mid-transfer drop & resume
            final byte[] payload = new byte[4_500_000];
            for (int i = 0; i < payload.length; i++) payload[i] = (byte) ((i * 17) & 0xff);
            AtomicInteger tries = new AtomicInteger(0);
            phoneA.send(() -> {
                int n = tries.incrementAndGet();
                if (n == 1) {
                    return new InputStream() {
                        int p = 0;
                        public int read() throws IOException {
                            if (p >= 2_400_000) throw new IOException("Hotspot blip");
                            return payload[p++] & 0xff;
                        }
                        public int read(byte[] b, int off, int len) throws IOException {
                            if (p >= 2_400_000) throw new IOException("Hotspot blip");
                            int take = Math.min(len, 2_400_000 - p);
                            System.arraycopy(payload, p, b, off, take);
                            p += take;
                            return take;
                        }
                    };
                }
                return new ByteArrayInputStream(payload);
            }, "hotspot-big.bin", payload.length, "host", "send", "", "", 0, (pct, s) -> {}, new AtomicBoolean(false));
            if (tries.get() < 2) throw new AssertionError("Expected retry");
            File written = new File(savedDir, "hotspot-big.bin");
            if (!written.isFile() || written.length() != payload.length) throw new AssertionError("Saved file mismatch");
            if (!Arrays.equals(Files.readAllBytes(written.toPath()), payload)) throw new AssertionError("Saved file content mismatch");

            // 5. Folder push from Phone A -> PhoneHost + ZIP download by Phone C
            byte[] p1 = "img-one".getBytes(StandardCharsets.UTF_8);
            byte[] p2 = "img-two".getBytes(StandardCharsets.UTF_8);
            phoneA.send(() -> new ByteArrayInputStream(p1), "1.jpg", p1.length, new JSONArray().put("host").put(((JSONObject) phoneC.post("state", new JSONObject())).getString("me")), "send", "ChuyenDi/Album", "p2p-batch-1", 2, (p, s) -> {}, new AtomicBoolean(false));
            phoneA.send(() -> new ByteArrayInputStream(p2), "2.jpg", p2.length, new JSONArray().put("host").put(((JSONObject) phoneC.post("state", new JSONObject())).getString("me")), "send", "ChuyenDi/Album/Sub", "p2p-batch-1", 2, (p, s) -> {}, new AtomicBoolean(false));

            JSONObject stateC = (JSONObject) phoneC.post("state", new JSONObject().put("compact", true));
            JSONArray itemsC = stateC.getJSONArray("items");
            String fId = null;
            for (int i = 0; i < itemsC.length(); i++) {
                JSONObject it = itemsC.getJSONObject(i);
                if (it.optString("folder").startsWith("ChuyenDi/")) {
                    fId = it.getString("folderId");
                    break;
                }
            }
            if (fId == null) throw new AssertionError("Folder missing on Phone C");
            String zipUrl = (String) phoneC.post("zip", new JSONObject().put("folderId", fId));
            File zipOut = new File(tmpRoot, "bundle.zip");
            try (InputStream zin = phoneC.open(zipUrl.substring(1)).getInputStream(); FileOutputStream zf = new FileOutputStream(zipOut)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = zin.read(buf)) != -1) zf.write(buf, 0, n);
            }

            // 6. Text + Host bidirectional reply + Revoke folder check
            phoneA.post("text", new JSONObject().put("to", "all").put("text", "Xin chao tu dien thoai A"));
            host.hostSendText("Phan hoi tu may nhan B", "all");
            JSONObject hostSnap = host.snapshotForHost();
            if (hostSnap.getJSONArray("items").length() < 3) throw new AssertionError("Host snapshot missing items");
            phoneA.post("revoke", new JSONObject().put("folderId", fId));
            JSONObject afterRevoke = (JSONObject) phoneC.post("state", new JSONObject().put("compact", true));
            for (int i = 0; i < afterRevoke.getJSONArray("items").length(); i++) {
                if (fId.equals(afterRevoke.getJSONArray("items").getJSONObject(i).optString("folderId"))) {
                    throw new AssertionError("Revoked folder still visible on Phone C");
                }
            }

            System.out.println("PHONE_TO_PHONE_PASS|" + zipOut.getAbsolutePath() + "|" + notifyCount.get());
        } finally {
            host.stop();
        }
    }
}
'''

def main():
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
        root = Path(tmp)
        classes = root / 'classes'
        classes.mkdir()
        src = root / 'PhoneToPhoneTest.java'
        src.write_text(HARNESS, encoding='utf-8')
        subprocess.run([
            'javac', '-encoding', 'UTF-8', '-cp', 'tests_lib/json.jar', '-d', str(classes),
            'android/src/main/java/vn/landroplocal/transfer/LanValidation.java',
            'android/src/main/java/vn/landroplocal/transfer/Link.java',
            'android/src/main/java/vn/landroplocal/transfer/host/PhoneHostCore.java',
            str(src)
        ], check=True)
        res = subprocess.run([
            'java', '-cp', f'{classes};tests_lib/json.jar',
            'vn.landroplocal.transfer.PhoneToPhoneTest', str(root)
        ], check=True, capture_output=True, text=True)
        print(res.stdout.strip())
        _, zip_path, _ = res.stdout.strip().split('|')
        with zipfile.ZipFile(zip_path) as zf:
            names = sorted(zf.namelist())
            assert names == ['ChuyenDi/Album/1.jpg', 'ChuyenDi/Album/Sub/2.jpg'], names
        print('PASS: Phone-to-Phone direct server + QR + brute-force lockout + retry/resume + folder ZIP + bidirectional text')

if __name__ == '__main__':
    main()
