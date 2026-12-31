from pathlib import Path
import os,sys,asyncio,tempfile,subprocess,io,zipfile,aiohttp
async def main():
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as temp:
        root=Path(temp)
        exe=sys.argv[1]
        app=subprocess.Popen([exe],env=dict(os.environ,LANDROP_HOME=temp,LANDROP_TEST='1',LANDROP_PORT='19171'))
        try:
            for _ in range(200):
                if (root/'test-url').exists():break
                await asyncio.sleep(.1)
            url,secret=(root/'test-url').read_text().split('#')
            async with aiohttp.ClientSession() as client:
                async def post(task,value={},session=secret):
                    async with client.post(url+task,headers={'X-Lan':session},json=value) as r:
                        assert r.status==200,(task,r.status)
                        return await r.json()
                async def get(ticket,method='GET',headers={}):
                    async with client.request(method,url.rstrip('/')+ticket,headers=headers) as r:
                        return r.status,await r.read(),r.headers
                pin=(await post("state"))["pin"]
                guest=await post("pair",dict(code=pin,name="test"),"pairing")
                gid=(await post("state",{},guest))["me"]
                await post("rights",dict(id=gid,mode="read"))
                folder=root/'Chia se'/'02_Dữ Liệu Quy Chế'
                folder.mkdir(parents=True)
                for i in range(1299):
                    (folder/f'{i}.txt').write_bytes(f'item{i}'.encode())
                ticket=await post("zip",dict(directory=folder.name),guest)
                first=await get(ticket)
                head=await get(ticket,'HEAD')
                again=await get(ticket)
                print("GET, HEAD, GET:",first[0],head[0],again[0])
                if 'baseline' not in sys.argv:
                    assert first[0]==head[0]==again[0]==200 and first[1]==again[1]
                    assert int(head[2]['Content-Length'])==len(first[1]) and head[1]==b''
                    a,b=await asyncio.gather(get(ticket,headers={'Range':'bytes=0-9999'}),get(ticket,headers={'Range':'bytes=10000-'}))
                    assert a[0]==b[0]==206 and a[1]+b[1]==first[1]
                    with zipfile.ZipFile(io.BytesIO(a[1]+b[1])) as z:
                        assert all(z.read(f'{folder.name}/{i}.txt')==f'item{i}'.encode() for i in range(1299))
                    await post('rights',dict(id=gid,mode='off'))
                    assert (await get(ticket))[0] in (403,404,410)
                    print("PASS: parallel range + retry + 1299 files + revoke")
                await post('quit')
                app.wait(10)
        finally:
            if app.poll() is None:subprocess.run(['taskkill','/PID',str(app.pid),'/T','/F'],capture_output=True)
asyncio.run(main())
