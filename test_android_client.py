import asyncio,os,sys,subprocess,tempfile,zipfile,io,aiohttp
from pathlib import Path

JAVA_HARNESS = r'''package vn.landroplocal.transfer;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.*;

public class AndroidClientTest {
    static boolean valid(String s,boolean qr){
        if(s==null||!s.matches("http://[0-9]{1,3}(\\.[0-9]{1,3}){3}:8875"+(qr?"/?#[A-Za-z0-9_-]{32}\\.[a-f0-9]{64}":"")))return false;
        String[] parts=s.substring(7,s.indexOf(':',7)).split("\\.");
        for(String p:parts)if(Integer.parseInt(p)>255||p.length()>1&&p.startsWith("0"))return false;
        int b=Integer.parseInt(parts[1]);
        return parts[0].equals("10")||parts[0].equals("192")&&b==168||parts[0].equals("172")&&b>=16&&b<=31;
    }

    public static void main(String[] args) throws Exception {
        String pairLink = args[0];
        String pin = args[1];
        String baseHttp = pairLink.split("#")[0].replaceFirst("/$", "");
        String tlsUrl = baseHttp.replaceFirst("^http://", "https://").replace(":19271", ":19272");
        String httpUrl = baseHttp;
        String frag = pairLink.split("#")[1];
        String code = frag.substring(0, 32);
        String fp = frag.substring(33);

        // 1. Validate URL/QR matcher
        if (!valid(pairLink.replace(":19271", ":8875"), true)) throw new AssertionError("QR valid failed");
        if (valid("http://8.8.8.8:8875", false)) throw new AssertionError("Public IP should be rejected");

        // 2. Pair via TLS (QR) & verify session
        Link pairing = new Link(tlsUrl, "", fp);
        String tlsKey = (String) pairing.post("pair", new JSONObject().put("name", "RedmiTest").put("code", code));
        Link phoneTls = new Link(tlsUrl, tlsKey, fp);
        JSONObject state = (JSONObject) phoneTls.post("state", new JSONObject());
        String phoneId = state.getString("me");

        // 3. Pair second device via PIN (HTTP)
        Link guestPin = new Link(httpUrl, "", "");
        String httpKey = (String) guestPin.post("pair", new JSONObject().put("name", "PhoneHTTP").put("code", pin));
        Link phoneHttp = new Link(httpUrl, httpKey, "");
        String httpId = ((JSONObject) phoneHttp.post("state", new JSONObject())).getString("me");

        // 4. Multi-chunk upload (4.5 MB) + simulated transient IOException retry & resume!
        final byte[] big = new byte[4500000];
        for (int i = 0; i < big.length; i++) big[i] = (byte) ((i * 31) & 0xff);
        final AtomicInteger attempts = new AtomicInteger(0);
        phoneTls.send(() -> {
            int n = attempts.incrementAndGet();
            if (n == 1) {
                // First attempt fails after reading 2.5 MB
                return new InputStream() {
                    int pos = 0;
                    public int read() throws IOException {
                        if (pos >= 2500000) throw new IOException("Simulated Wi-Fi drop");
                        return big[pos++] & 0xff;
                    }
                    public int read(byte[] b, int off, int len) throws IOException {
                        if (pos >= 2500000) throw new IOException("Simulated Wi-Fi drop");
                        int take = Math.min(len, 2500000 - pos);
                        System.arraycopy(big, pos, b, off, take);
                        pos += take;
                        return take;
                    }
                };
            }
            return new ByteArrayInputStream(big);
        }, "retry-big.bin", big.length, "host", "send", "", "", 0, (pct, sent) -> {}, new AtomicBoolean(false));
        if (attempts.get() < 2) throw new AssertionError("Expected retry attempt");

        // 5. Push 0-byte file cleanly via HTTP PIN session
        phoneHttp.send(() -> new ByteArrayInputStream(new byte[0]), "empty-from-phone.txt", 0, "host", "send", "", "", 0, (pct, s) -> {}, new AtomicBoolean(false));

        // 6. Push folder tree to multi-recipient array [host, httpId]
        JSONArray targets = new JSONArray().put("host").put(httpId);
        byte[] f1 = "Noi dung anh 1".getBytes(StandardCharsets.UTF_8);
        byte[] f2 = "Noi dung anh 2".getBytes(StandardCharsets.UTF_8);
        phoneTls.send(() -> new ByteArrayInputStream(f1), "a.txt", f1.length, targets, "send", "AnhPhone/Ngay1", "batch-android-1", 2, (p, s) -> {}, new AtomicBoolean(false));
        phoneTls.send(() -> new ByteArrayInputStream(f2), "b.txt", f2.length, targets, "send", "AnhPhone/Ngay1/Sub", "batch-android-1", 2, (p, s) -> {}, new AtomicBoolean(false));

        // 7. Cancel mid-stream cleanly
        AtomicBoolean cancelFlag = new AtomicBoolean(false);
        try {
            phoneTls.send(() -> new InputStream() {
                int pos = 0;
                public int read() { return 1; }
                public int read(byte[] b, int off, int len) {
                    pos += len;
                    if (pos > 2200000) cancelFlag.set(true);
                    return len;
                }
            }, "canceled.bin", 5000000, "host", "send", "", "", 0, (p, s) -> {}, cancelFlag);
            throw new AssertionError("Expected cancel exception");
        } catch (InterruptedIOException expected) {
            // Expected cancellation path
        }

        // Verify pushed folder and files visible to HTTP recipient
        JSONObject httpState = (JSONObject) phoneHttp.post("state", new JSONObject().put("compact", true));
        JSONArray items = httpState.getJSONArray("items");
        String folderId = null;
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.getJSONObject(i);
            if ("AnhPhone/Ngay1/".equals(it.optString("folder")) || "AnhPhone/Ngay1/Sub/".equals(it.optString("folder"))) {
                folderId = it.getString("folderId");
                break;
            }
        }
        if (folderId == null) throw new AssertionError("Folder pushed from Android not found on recipient state");
        String zipUrl = (String) phoneHttp.post("zip", new JSONObject().put("folderId", folderId));
        System.out.println("ANDROID_JAVA_OK|" + phoneId + "|" + zipUrl);
    }
}
'''

async def main():
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as temp:
        root=Path(temp)
        exe=sys.argv[1] if len(sys.argv)>1 else 'release/LanDrop-Windows.exe'
        proc=subprocess.Popen([exe],env=dict(os.environ,LANDROP_HOME=temp,LANDROP_TEST='1',LANDROP_PORT='19271'))
        try:
            for _ in range(180):
                if (root/'test-url').exists():break
                await asyncio.sleep(.1)
            url,secret=(root/'test-url').read_text().split('#')
            async with aiohttp.ClientSession() as client:
                async with client.post(url+'state',headers={'X-Lan':secret},json={}) as r:
                    assert r.status==200
                    st=await r.json()
                pair_link=st['pairLink']
                pin=st['pin']
                compile_dir=root/'java_classes'
                compile_dir.mkdir()
                harness=compile_dir/'AndroidClientTest.java'
                harness.write_text(JAVA_HARNESS,encoding='utf-8')
                subprocess.run([
                    'javac','-encoding','UTF-8','--release','8','-cp','tests_lib/json.jar',
                    '-d',str(compile_dir),'android/src/main/java/vn/landroplocal/transfer/Link.java',str(harness)
                ],check=True)
                res=subprocess.run([
                    'java','-cp',f'{compile_dir};tests_lib/json.jar',
                    'vn.landroplocal.transfer.AndroidClientTest',pair_link,pin
                ],check=True,capture_output=True,text=True)
                print(res.stdout.strip())
                _, _, zip_path = res.stdout.strip().split('|')
                async with client.get(url.rstrip('/')+zip_path) as r:
                    assert r.status==200
                    zbytes=await r.read()
                with zipfile.ZipFile(io.BytesIO(zbytes)) as z:
                    assert sorted(z.namelist())==sorted(['AnhPhone/Ngay1/a.txt','AnhPhone/Ngay1/Sub/b.txt'])
                big_dest=next(root.rglob('retry-big.bin'))
                assert big_dest.stat().st_size==4500000
                empty_dest=next(root.rglob('empty-from-phone.txt'))
                assert empty_dest.stat().st_size==0
                assert not list((root/'.uploads').glob('*.part'))
                print('PASS: Android Link.java TLS + HTTP PIN + retry/resume + 0-byte + folder push + ZIP + cancel cleanup')
                await client.post(url+'quit',headers={'X-Lan':secret},json={})
                proc.wait(10)
        finally:
            if proc.poll() is None:
                subprocess.run(['taskkill','/PID',str(proc.pid),'/T','/F'],capture_output=True)

asyncio.run(main())
