from pathlib import Path
from playwright.sync_api import sync_playwright
import os,sys,subprocess,tempfile,time,zipfile
with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
    root=Path(tmp)
    folder=root/'Dự án'
    files={}
    for n in range(583):
        path=folder/f'Nhóm {n%10}'/f'tài liệu {n}.txt'
        path.parent.mkdir(exist_ok=True,parents=True)
        path.write_bytes(f'LanDrop test #{n}'.encode())
        files[path.relative_to(root).as_posix()]=path.read_bytes()
    proc=subprocess.Popen(sys.argv[1:] or [r'release\LanDrop-Windows.exe'],env=dict(os.environ,LANDROP_PORT='19871',LANDROP_TEST='1',LANDROP_HOME=tmp))
    try:
        for n in range(200):
            if (root/'test-url').exists():break
            time.sleep(.1)
        with sync_playwright() as p:
            b=p.chromium.launch(args=['--no-proxy-server'])
            a=b.new_page(viewport={'width':1210,'height':910})
            guest=b.new_page(viewport={'width':1366,'height':890})
            for page in (a,guest):
                page.on('pageerror',lambda exc: print(exc))
            a.goto((root/'test-url').read_text())
            a.wait_for_selector('#qr')
            guest.goto(a.inner_text('#url'))
            guest.fill('#device','Laptop')
            guest.fill('#pin',a.inner_text('#code'))
            guest.click('#login button')
            a.get_by_text('Laptop',exact=True).first.wait_for()
            a.set_input_files('#tree',folder)
            guest.wait_for_function("state.items.length===1 && state.items[0].count===583",timeout=120000)
            assert guest.locator('#items .folderRow').count()==1
            assert guest.locator('#items .contents a').count()==0
            with guest.expect_download(timeout=30000) as dl:
                guest.click('.downloadFolder')
            with zipfile.ZipFile(dl.value.path()) as z:
                assert len(z.namelist())==583
                assert all(z.read(k)==v for k,v in files.items())
            print('PASS 583/583 files | 10 subfolders | ZIP verified')
            a.on('dialog',lambda d:d.accept())
            a.click('#outbox')
            a.click('.expandDir')
            a.wait_for_function("document.querySelectorAll('.contents a').length===60")
            a.locator('.contents button').filter(has_text='Tiếp').first.click()
            a.wait_for_function("document.querySelectorAll('.contents a').length===60")
            a.fill('#search','tài liệu 582.txt')
            a.wait_for_function("document.querySelectorAll('.contents a').length===1")
            link=a.locator('.contents a').first.get_attribute('href')
            gid=guest.evaluate('state.items[0].folderId')
            ticket=guest.evaluate("api('zip',{folderId:state.items[0].folderId})")
            assert guest.evaluate("api('revoke',{folderId:state.items[0].folderId}).catch(e=>e.status)")==403
            assert guest.request.get(guest.url.rstrip('/')+link).status==200
            a.locator('.contents .retract').first.click()
            guest.wait_for_function("state.items[0]?.count===582")
            for href in [link,ticket]:
                assert guest.request.get(guest.url.rstrip('/')+href).status==(410 if href==ticket else 404)
            a.fill('#search','')
            a.wait_for_function("state.search===''&&state.items[0]?.count===582")
            a.locator('.folderRow .retract').click()
            guest.wait_for_function("state.items.length===0")
            assert len(list(folder.rglob('*.txt')))==583
            print('PASS paging, search, permission, revoke file, cached ZIP, folder, originals')
            result=a.evaluate("""()=>{
                const f=new File([new Uint8Array(5300000)],'big.bin')
                Object.defineProperty(f,'webkitRelativePath',{value:'Test/big.bin'})
                const files=new Proxy({length:115231},{get:(obj,k)=>k==='length'?obj.length:f})
                $('limit').value=0.25
                const t=performance.now()
                enqueue(files)
                return [performance.now()-t,$('uploads').childElementCount,$('queueTotal').textContent]
            }""")
            print('Queue synthetic [ms,rows,count]',result)
            assert result[1]==8 and '115231' in result[2]
            a.click('#cancelAll')
            a.wait_for_function('!current.size&&!remaining&&!waiting.length')
            a.evaluate("$('limit').value=0")
            large=root/'large.bin'
            large.write_bytes(b'LanDrop'*1600000)
            a.set_input_files('#file',large)
            guest.wait_for_function("state.items[0]?.name==='large.bin'")
            assert guest.request.get(guest.url.rstrip('/')+'/get/'+guest.evaluate('state.items[0].id')).body()==large.read_bytes()
            a.locator('#items .retract').first.click()
            guest.wait_for_function("state.items.length===0")
            print('PASS hash worker, multi-chunk upload and individual revoke')
            a.evaluate("""()=>{
                $('limit').value=0.25
                enqueue(Array.from({length:14},(_,i)=>{
                  const f=new File([new Uint8Array(i?5300000:60)],i+'.bin')
                  Object.defineProperty(f,'webkitRelativePath',{value:'Ongoing/'+f.name})
                  return f
                }))
            }""")
            a.wait_for_selector('.folderRow .retract')
            a.locator('.folderRow .retract').click()
            a.wait_for_function("!current.size&&!waiting.length&&!remaining&&!state.items.length")
            assert not list((root/'.uploads').glob('*.part'))
            guest.wait_for_function('!state.items.length')
            print('PASS revoke active folder + pending cleanup')
            a.click('#prefs')
            a.click('#quit')
            proc.wait(timeout=8)
            b.close()
    finally:
        if proc.poll() is None:subprocess.run(['taskkill','/PID',str(proc.pid),'/T','/F'],capture_output=True)

