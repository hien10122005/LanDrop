import io, os, subprocess, tempfile, time, zipfile, urllib.request
from pathlib import Path
from playwright.sync_api import sync_playwright

JAVA_SERVER_HARNESS = r'''package vn.landroplocal.transfer;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import org.json.*;
import vn.landroplocal.transfer.host.PhoneHostCore;

public class PhoneServerE2E {
    private static volatile String sharedMode = "read";

    public static void main(String[] args) throws Exception {
        File tmpRoot = new File(args[0]);
        File assetsDir = new File(args[1]);
        File savedDir = new File(tmpRoot, "saved");
        File sharedDir = new File(tmpRoot, "shared");
        File partsDir = new File(tmpRoot, "parts");
        savedDir.mkdirs();
        sharedDir.mkdirs();
        partsDir.mkdirs();

        // Populate Shared Folder with sample nested files
        File subDir = new File(sharedDir, "TaiLieu");
        subDir.mkdirs();
        Files.write(new File(sharedDir, "gioi-thieu.txt").toPath(), "Noi dung kho chung tren dien thoai".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(subDir, "so-tay.txt").toPath(), "Tai lieu ben trong thu muc con".getBytes(StandardCharsets.UTF_8));

        byte[] webHtml = Files.readAllBytes(new File(assetsDir, "web_host.html").toPath());
        byte[] hashJs = Files.readAllBytes(new File(assetsDir, "hash.js").toPath());

        PhoneHostCore host = new PhoneHostCore(partsDir, new PhoneHostCore.HostSink() {
            public long freeBytes() { return 500_000_000L; }
            public PhoneHostCore.StoredFile persistFile(String safeFolder, String cleanName, File stagedPart) throws IOException {
                File dir = safeFolder.isEmpty() ? savedDir : new File(savedDir, safeFolder);
                dir.mkdirs();
                File dest = new File(dir, cleanName);
                int i = 1;
                while (dest.exists()) {
                    int dot = cleanName.lastIndexOf('.');
                    dest = new File(dir, (dot > 0 ? cleanName.substring(0, dot) : cleanName) + " (" + i++ + ")" + (dot > 0 ? cleanName.substring(dot) : ""));
                }
                Files.copy(stagedPart.toPath(), dest.toPath());
                return new PhoneHostCore.StoredFile(dest.getAbsolutePath(), dest.getName(), dest.length());
            }
            public PhoneHostCore.StoredFile persistSharedFile(String relDir, String cleanName, File stagedPart) throws IOException {
                File dir = relDir.isEmpty() ? sharedDir : new File(sharedDir, relDir);
                dir.mkdirs();
                File dest = new File(dir, cleanName);
                Files.copy(stagedPart.toPath(), dest.toPath());
                return new PhoneHostCore.StoredFile(dest.getAbsolutePath(), dest.getName(), dest.length());
            }
            public InputStream openStored(PhoneHostCore.StoredFile file) throws IOException {
                return new FileInputStream(new File(file.ref));
            }
            public File apkFile() { return null; }
            public List<String> localAddresses() { return Arrays.asList("127.0.0.1"); }
            public void onStateChanged() {}
            public String sharedDefaultMode() { return sharedMode; }
            public List<PhoneHostCore.SharedNode> listShared(String relDir) throws IOException {
                File base = relDir.isEmpty() ? sharedDir : new File(sharedDir, relDir);
                if (!base.isDirectory()) throw new IOException("Missing dir");
                List<PhoneHostCore.SharedNode> out = new ArrayList<>();
                File[] arr = base.listFiles();
                if (arr != null) {
                    Arrays.sort(arr, Comparator.comparing(File::isFile).thenComparing(f -> f.getName().toLowerCase()));
                    for (File f : arr) {
                        if (f.getName().startsWith(".")) continue;
                        String rel = relDir.isEmpty() ? f.getName() : (relDir + "/" + f.getName());
                        out.add(new PhoneHostCore.SharedNode(f.getName(), rel, f.isDirectory(), f.isDirectory() ? 0L : f.length()));
                    }
                }
                return out;
            }
            public PhoneHostCore.StoredFile openSharedFile(String relPath) throws IOException {
                File f = new File(sharedDir, relPath);
                if (!f.getCanonicalPath().startsWith(sharedDir.getCanonicalPath()) || !f.isFile()) throw new IOException("404");
                return new PhoneHostCore.StoredFile(f.getAbsolutePath(), f.getName(), f.length());
            }
            public List<PhoneHostCore.SharedZipLeaf> collectSharedTree(String relDir) throws IOException {
                List<PhoneHostCore.SharedZipLeaf> leaves = new ArrayList<>();
                File start = relDir.isEmpty() ? sharedDir : new File(sharedDir, relDir);
                String prefix = relDir.isEmpty() ? "ChiaSe" : new File(relDir).getName();
                walk(start, prefix, leaves);
                return leaves;
            }
            private void walk(File dir, String prefix, List<PhoneHostCore.SharedZipLeaf> leaves) {
                File[] arr = dir.listFiles();
                if (arr == null) return;
                for (File f : arr) {
                    if (f.isDirectory()) walk(f, prefix + "/" + f.getName(), leaves);
                    else leaves.add(new PhoneHostCore.SharedZipLeaf(prefix + "/" + f.getName(), new PhoneHostCore.StoredFile(f.getAbsolutePath(), f.getName(), f.length())));
                }
            }
            public byte[] webHtmlBytes() { return webHtml; }
            public byte[] hashJsBytes() { return hashJs; }
        }, "XiaomiServer", 0);

        host.start();
        try {
            File metaTmp = new File(tmpRoot, "server_info.tmp");
            File meta = new File(tmpRoot, "server_info.json");
            Files.write(metaTmp.toPath(), new JSONObject()
                .put("url", "http://127.0.0.1:" + host.getPort())
                .put("pin", host.getPin())
                .put("pairLink", host.pairLink("127.0.0.1"))
                .toString().getBytes(StandardCharsets.UTF_8));
            metaTmp.renameTo(meta);

            // Wait for control commands from Python stdin
            BufferedReader cmdIn = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            String line;
            while ((line = cmdIn.readLine()) != null) {
                if (line.equals("QUIT")) break;
                if (line.startsWith("SHARED_MODE ")) {
                    sharedMode = line.substring(12).trim();
                    host.notifyLibraryModeChanged();
                    System.out.println("ACK " + sharedMode);
                    System.out.flush();
                } else if (line.startsWith("HOST_PUBLISH ")) {
                    String target = line.substring(13).trim();
                    File hostSample = new File(tmpRoot, "from_phone_host.bin");
                    byte[] raw = new byte[4096];
                    for (int i = 0; i < raw.length; i++) raw[i] = (byte) (i & 0xff);
                    Files.write(hostSample.toPath(), raw);
                    host.hostPublishStoredFiles(
                        Collections.singletonList(new PhoneHostCore.StoredFile(hostSample.getAbsolutePath(), "from_phone_host.bin", raw.length)),
                        Collections.singletonList(""), 0, "", target
                    );
                    System.out.println("ACK_PUBLISHED");
                    System.out.flush();
                } else if (line.startsWith("RIGHTS ")) {
                    String[] p = line.split(" ");
                    boolean ok = host.setClientMode(p[1], p[2]);
                    System.out.println("ACK_RIGHTS " + ok);
                    System.out.flush();
                } else if (line.startsWith("KICK ")) {
                    boolean ok = host.kickClient(line.substring(5).trim());
                    System.out.println("ACK_KICK " + ok);
                    System.out.flush();
                } else if (line.equals("CLIENTS")) {
                    JSONArray arr = new JSONArray();
                    for (PhoneHostCore.ConnectedClientInfo c : host.connectedClientDetails()) {
                        arr.put(new JSONObject().put("id", c.id).put("name", c.name).put("mode", c.libraryMode));
                    }
                    System.out.println("CLIENTS_JSON " + arr.toString());
                    System.out.flush();
                }
            }
        } finally {
            host.stop();
        }
    }
}
'''


def main():
    assets_dir = Path('android/build/intermediates/assets/release/mergeReleaseAssets')
    if not (assets_dir / 'web_host.html').exists():
        # Locate generated assets dir from Gradle
        gen_candidates = list(Path('android/build').rglob('web_host.html'))
        assert gen_candidates, 'Build APK first so web_host.html & hash.js exist'
        assets_dir = gen_candidates[0].parent

    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
        root = Path(tmp)
        classes = root / 'classes'
        classes.mkdir()
        src = root / 'PhoneServerE2E.java'
        src.write_text(JAVA_SERVER_HARNESS, encoding='utf-8')
        subprocess.run([
            'javac', '-encoding', 'UTF-8', '-cp', 'tests_lib/json.jar', '-d', str(classes),
            'android/src/main/java/vn/landroplocal/transfer/LanValidation.java',
            'android/src/main/java/vn/landroplocal/transfer/Link.java',
            'android/src/main/java/vn/landroplocal/transfer/host/PhoneHostCore.java',
            str(src)
        ], check=True)

        proc = subprocess.Popen(
            ['java', '-cp', f'{classes};tests_lib/json.jar', 'vn.landroplocal.transfer.PhoneServerE2E', str(root), str(assets_dir)],
            stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True, bufsize=1
        )
        try:
            info_path = root / 'server_info.json'
            for _ in range(100):
                if info_path.exists():
                    break
                time.sleep(0.05)
            import json
            info = json.loads(info_path.read_text(encoding='utf-8'))
            url = info['url']
            pin = info['pin']
            pair_link = info['pairLink']

            errors = []
            with sync_playwright() as p:
                for engine_name, launcher in (('chromium', p.chromium), ('webkit', p.webkit)):
                    browser = launcher.launch(args=['--no-proxy-server'] if engine_name == 'chromium' else [])
                    page = browser.new_page(viewport={'width': 375, 'height': 800})
                    page.set_default_timeout(8000)
                    page.on('pageerror', lambda e: errors.append(f'{engine_name}: {e}'))

                    # 1. Guest pairs via QR invite link or PIN depending on engine
                    if engine_name == 'chromium':
                        page.goto(pair_link)
                    else:
                        page.goto(url)
                        page.fill('#device', 'iPhoneGuest')
                        page.fill('#pin', pin)
                        page.click('#login button[type=submit]')
                    page.wait_for_selector('#pick')
                    assert page.evaluate('document.documentElement.scrollWidth <= innerWidth'), f'{engine_name} overflow'

                    # Toggle dark mode & verify no overflow
                    page.click('#themeQuick')
                    assert page.evaluate("document.body.classList.contains('dark')")
                    assert page.evaluate('document.documentElement.scrollWidth <= innerWidth')
                    page.click('#themeQuick')

                    # 2. Upload 1.5MB file (uses /hash.js WebWorker SHA-256)
                    if engine_name == 'chromium':
                        raw = os.urandom(1_500_000)
                        page.set_input_files('#file', {'name': 'worker-test.bin', 'mimeType': 'application/octet-stream', 'buffer': raw})
                        page.click('#outbox')
                        page.wait_for_selector('#items a')
                        assert (root / 'saved' / 'worker-test.bin').read_bytes() == raw

                        # 3. Verify Shared Folder browse & ZIP download from Web UI
                        page.click('#toolsBtn')
                        page.click('[data-page=library]')
                        page.wait_for_selector('#libRows button.openDir')
                        with page.expect_download() as dl:
                            page.click('#libZip')
                        zbytes = dl.value.path().read_bytes()
                        with zipfile.ZipFile(io.BytesIO(zbytes)) as zf:
                            assert 'ChiaSe/gioi-thieu.txt' in zf.namelist()
                            assert 'ChiaSe/TaiLieu/so-tay.txt' in zf.namelist()

                        # 4. Verify HTTP Range 206 on /get/ when phone host publishes file
                        proc.stdin.write('HOST_PUBLISH all\n')
                        proc.stdin.flush()
                        assert proc.stdout.readline().strip() == 'ACK_PUBLISHED'
                        page.click('#hideTools')
                        page.click('#inbox')
                        page.wait_for_selector('#items a')
                        href = page.locator('#items a').first.get_attribute('href')
                        req = urllib.request.Request(url + href, headers={'Range': 'bytes=100-199'})
                        with urllib.request.urlopen(req) as resp:
                            assert resp.status == 206, resp.status
                            assert resp.headers.get('Content-Range') == 'bytes 100-199/4096'
                            assert len(resp.read()) == 100

                        # 5. Verify connected client rights escalation + shared upload + kick
                        proc.stdin.write('CLIENTS\n')
                        proc.stdin.flush()
                        clients_line = proc.stdout.readline().strip()
                        clients = json.loads(clients_line.split(' ', 1)[1])
                        cid = clients[-1]['id']
                        proc.stdin.write(f'RIGHTS {cid} write\n')
                        proc.stdin.flush()
                        assert 'true' in proc.stdout.readline()

                        page.click('#toolsBtn')
                        page.click('[data-page=library]')
                        page.wait_for_selector('#libPut:not([hidden])')
                        page.set_input_files('#sharedFiles', {'name': 'tu-web-vao-kho.txt', 'mimeType': 'text/plain', 'buffer': b'hello shared'})
                        for _ in range(40):
                            if (root / 'shared' / 'tu-web-vao-kho.txt').exists():
                                break
                            time.sleep(0.1)
                        assert (root / 'shared' / 'tu-web-vao-kho.txt').read_bytes() == b'hello shared'

                        # Kick client & verify unauthorized login redirect
                        proc.stdin.write(f'KICK {cid}\n')
                        proc.stdin.flush()
                        assert 'true' in proc.stdout.readline()
                        page.wait_for_selector('#login:not([hidden])', timeout=6000)

                    browser.close()

            assert not errors, errors
            proc.stdin.write('QUIT\n')
            proc.stdin.flush()
            proc.wait(5)
            print('PASS: PhoneHostCore Web UI + Worker SHA256 + Shared Folder + ZIP + Range 206 + Kick (Chromium & WebKit)')
        finally:
            if proc.poll() is None:
                proc.terminate()


if __name__ == '__main__':
    main()
