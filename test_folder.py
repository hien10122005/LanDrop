import os,sys,subprocess,tempfile,time,cv2,zipfile
from pathlib import Path
from playwright.sync_api import sync_playwright

tmp=tempfile.TemporaryDirectory(ignore_cleanup_errors=True)
root=Path(tmp.name)
app=subprocess.Popen(sys.argv[1:] or ['release/LanDrop-Windows.exe'],env=dict(os.environ,LANDROP_PORT='18765',LANDROP_HOME=tmp.name,LANDROP_TEST='1'))
errors=[]
try:
    for i in range(150):
        if (root/'test-url').exists():break
        assert app.poll() is None, (root/'fail.log').read_text() if (root/'fail.log').exists() else 'failed'
        time.sleep(.1)
    url=(root/'test-url').read_text()
    (root/'test-url').unlink()
    subprocess.run(app.args,env=dict(os.environ,LANDROP_PORT='18765',LANDROP_HOME=tmp.name,LANDROP_TEST='1'),timeout=12,check=True)
    time.sleep(.7)
    assert (root/'test-url').read_text()==url
    print("Reopen OK")
    with sync_playwright() as p:
        b=p.chromium.launch(args=['--no-proxy-server'])
        a=b.new_page(viewport=dict(width=1440,height=920))
        g=b.new_page(viewport=dict(width=375,height=800))
        q=b.new_page()
        for page in (a,g,q):
            page.set_default_timeout(7000)
            page.on('pageerror',lambda exc: (print(exc),errors.append(exc)))
            page.on('response',lambda r: print(r.status,r.url) if r.status>=400 else None)
        a.goto(url)
        a.wait_for_selector('#qr')
        Path('build').mkdir(exist_ok=True)
        a.locator('#qr').screenshot(path='build/qr-test.png')
        link=cv2.QRCodeDetector().detectAndDecode(cv2.imread('build/qr-test.png'))[0]
        ip=a.inner_text('#url')
        print('QR',link.startswith(ip+'/#'))
        a.click('#android')
        a.locator('#apkQR').screenshot(path='build/apkqr.png')
        apk_link=cv2.QRCodeDetector().detectAndDecode(cv2.imread('build/apkqr.png'))[0]
        assert apk_link==ip+'/LanDrop-Android.apk',apk_link
        assert a.request.get(apk_link).body()==Path('release/LanDrop-Android.apk').read_bytes()
        a.click('#back')
        print('APK download OK')
        g.goto(ip)
        g.fill('#device','Điện thoại')
        g.fill('#pin',a.inner_text('#code'))
        g.click('#login button')
        g.wait_for_selector('#pick')
        assert link
        q.goto(link)
        q.wait_for_selector('#pick')
        for w in (320,768,800,1024,1440,375):
            for page in (a,g):
                page.set_viewport_size(dict(width=w,height=820))
                assert page.evaluate('document.documentElement.scrollWidth<=innerWidth'),w
        a.set_viewport_size(dict(width=1160,height=850))
        raw=os.urandom(9000000)
        g.set_input_files('#file',dict(name='Ảnh thử.bin',mimeType='application/octet-stream',buffer=raw))
        a.wait_for_selector('#items a')
        with a.expect_download() as dl:
            a.click('#items a')
        assert dl.value.path().read_bytes()==raw
        a.select_option('#to',label='Điện thoại')
        a.set_input_files('#file',[dict(name='Ảnh thử.bin',mimeType='application/octet-stream',buffer=b'abc'),dict(name='zero.txt',mimeType='text/plain',buffer=b'')])
        g.click('#inbox')
        g.wait_for_selector('#items a >> nth=1')
        assert '(1)' in g.inner_text('#items')
        with g.expect_download() as dl:
            g.locator('#items a').filter(has_not_text='ignore').locator('..').filter(has_text='Ảnh thử').locator('a').click()
        assert dl.value.path().read_bytes()==b'abc'
        # Test preview modal on text & image + open link action on text
        a.set_input_files('#file',dict(name='ghi-chu.txt',mimeType='text/plain',buffer=b'Xin chao LanDrop 3.4'))
        g.get_by_text('ghi-chu.txt',exact=True).wait_for()
        g.locator('#items .line').filter(has_text='ghi-chu.txt').get_by_role('button',name='Xem').click()
        g.locator('#previewDialog[open]').wait_for()
        assert 'Xin chao LanDrop 3.4' in g.inner_text('#previewBody pre')
        g.click('#previewClose')
        a.click('#write')
        a.fill('#msg','Xin chào https://example.com/test')
        a.click('#send')
        g.get_by_text('Xin chào https://example.com/test').wait_for()
        assert g.locator('#items a').filter(has_text='Mở link').first.get_attribute('href')=='https://example.com/test'
        q.click('#all')
        assert q.locator('#items a').count()==0 and 'Xin chào' not in q.inner_text('#items')
        (root/'folder'/'sub').mkdir(parents=True)
        (root/'folder'/'sub'/'vi.txt').write_bytes(b'folder content')
        (root/'folder'/'Tài liệu.txt').write_text("Nội dung",encoding='utf8')
        a.set_input_files('#tree',root/'folder')
        g.wait_for_function("state.items.filter(x=>x.folderId).length===2")
        g.locator('.folderRow .downloadFolder').wait_for()
        assert g.locator('.folderRow').count()==1
        with g.expect_download() as dl:
            g.click('.folderRow .downloadFolder')
        assert dl.value.suggested_filename=='folder.zip'
        with zipfile.ZipFile(dl.value.path()) as z:
            assert sorted(z.namelist())==sorted(['folder/sub/vi.txt','folder/Tài liệu.txt'])
        a.wait_for_function("state.items.filter(x=>x.folderId).length===2")
        # Test droppedPaths + collectEntry folder drop pipeline directly
        drop_ok=a.evaluate("""async ()=>{
            const f=new File([new TextEncoder().encode('dropped-body')],'drop.txt',{type:'text/plain'})
            droppedPaths.set(f,'DroppedDir/Sub/drop.txt')
            enqueue([f])
            return droppedPaths.get(f)
        }""")
        assert drop_ok=='DroppedDir/Sub/drop.txt'
        g.wait_for_function("state.items.some(x=>x.folder==='DroppedDir/Sub/' && x.name==='drop.txt')")
        with g.expect_download() as dl:
            g.locator('.folderRow').filter(has_text='DroppedDir').locator('.downloadFolder').click()
        with zipfile.ZipFile(dl.value.path()) as z:
            assert z.read('DroppedDir/Sub/drop.txt')==b'dropped-body'
        g.locator('.folderRow').filter(has_text='folder').locator('.expandDir').click()
        g.get_by_text('folder/sub/vi.txt').wait_for()
        g.fill('#search','vi.txt')
        assert g.locator('#items .contents a').count()==1
        with g.expect_download() as dl:
            g.click('#zip')
        with zipfile.ZipFile(dl.value.path()) as z:
            assert z.read('folder/sub/vi.txt')==b'folder content'
            assert next(root.glob('*/folder/sub/vi.txt')).read_bytes()==b'folder content'
        a.click('#check')
        a.locator('#rights select').first.select_option('write')
        a.get_by_text('Đã cập nhật quyền.',exact=True).wait_for()
        a.click('#hideTools')
        g.wait_for_function("state.library==='write'")
        g.click('#toolsBtn')
        g.click('[data-page=library]')
        g.set_input_files('#sharedFiles',dict(name='Share.txt',mimeType='text/plain',buffer=b'hello'))
        g.wait_for_function("state.items.some(x=>x.name==='Share.txt')")
        assert (root/'Chia se'/'Share.txt').read_bytes()==b'hello'
        g.click('#toolsBtn')
        (root/'Chia se'/'Hồ sơ'/'abc').mkdir(parents=True)
        (root/'Chia se'/'Hồ sơ'/'abc'/'data.txt').write_bytes(b'example')
        (root/'Chia se'/'Hồ sơ'/'empty').mkdir()
        g.click('[data-page=library]')
        g.click('#libRefresh')
        g.locator('#libRows .downloadFolder').first.wait_for()
        with g.expect_download() as dl:
            g.locator('#libRows .downloadFolder').first.click()
        with zipfile.ZipFile(dl.value.path()) as z:
            assert z.read('Hồ sơ/abc/data.txt')==b'example'
            assert 'Hồ sơ/empty/' in z.namelist()
            assert 'Share.txt' not in str(z.namelist())
        a.click('[data-page=transfer]')
        g.get_by_text('Share.txt · 5 B',exact=True).wait_for()
        g.click('#hideTools')
        a.click('#quick .plain')
        a.locator('dialog[open] input[type=checkbox]').first.check()
        a.locator('dialog[open] input[type=checkbox]').last.check()
        a.locator('dialog[open] button.primary').click()
        a.click('[data-page=clipboard]')
        a.fill('#clip','Group test')
        a.click('#clipSend')
        q.get_by_text('Group test',exact=True).wait_for()
        g.fill('#search','')
        g.click('#inbox')
        g.get_by_text('Group test',exact=True).wait_for()
        print('UI tools, preview, folder drop, shared folder and multi-recipient OK')
        wk=p.webkit.launch()
        ios=wk.new_page(**p.devices['iPhone 13'])
        ios.set_default_timeout(10000)
        ios.on('pageerror',lambda exc: (print(exc),errors.append(exc)))
        ios.goto(link)
        ios.wait_for_selector('#pick')
        ios.set_input_files('#file',dict(name='Safari.txt',mimeType='text/plain',buffer=b'ios-webkit'))
        a.click('#inbox')
        a.get_by_text('Safari.txt',exact=True).wait_for()
        a.select_option('#to',label='iPhone')
        a.set_input_files('#file',dict(name='PC.txt',mimeType='text/plain',buffer=b'to-ios'))
        ios.click('#inbox')
        ios.get_by_text('PC.txt',exact=True).wait_for()
        with ios.expect_download() as download:
            ios.locator('#items a').first.click()
        assert download.value.path().read_bytes()==b'to-ios'
        wk.close()
        print('iPhone WebKit OK')
        a.set_viewport_size(dict(width=1080,height=910))
        a.evaluate("document.getElementById('limit').value='0.25'")
        files=[]
        for i in range(8):
            tmpfile=root/('bulk-'+str(i)+'.bin')
            tmpfile.write_bytes(b'x'*5300000)
            files.append(tmpfile)
        previous=a.evaluate('state.items.length')
        a.set_input_files('#file',files)
        a.wait_for_function("document.querySelectorAll('#uploads progress[value]').length==2 && [...document.querySelectorAll('#uploads progress')].every(x=>x.value>0)")
        a.get_by_role('button',name='Tạm dừng',exact=True).first.click()
        assert a.inner_text('#queueInfo')=='1 đang gửi · 1 tạm dừng · 6 chờ'
        a.once('dialog',lambda d:d.dismiss())
        a.click('#cancelAll')
        assert a.locator('#uploads > div').count()==8
        a.get_by_role('button',name='Hủy chờ',exact=True).first.click()
        assert a.inner_text('#queueTotal')=='Còn 7 file'
        a.once('dialog',lambda d:d.accept())
        a.click('#cancelAll')
        a.wait_for_function('current.size===0 && waiting.length===0')
        assert a.locator('#queueBar').is_hidden()
        assert not list((root/'.uploads').glob('*.part'))
        assert not list(root.glob('*/bulk-*.bin'))
        assert a.evaluate('state.items.length')==previous
        assert not a.evaluate("Object.keys(localStorage).some(k=>k.startsWith('part:'))")
        a.set_input_files('#file',dict(name='after-cancel.txt',mimeType='text/plain',buffer=b'next'))
        a.get_by_text('after-cancel.txt',exact=True).wait_for()
        assert not errors,errors
        print("Cancel decline, single, paused, active, waiting, cleanup and next send OK")
        a.on('dialog',lambda d:d.accept())
        a.click('#prefs')
        a.click('#quit')
        assert app.wait(timeout=8)==0
        b.close()
        print('PASS')
finally:
    if app.poll() is None:
        subprocess.run(['taskkill','/PID',str(app.pid),'/T','/F'],capture_output=True)
