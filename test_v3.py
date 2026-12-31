import asyncio,os,sys,subprocess,tempfile,time,json,hashlib,aiohttp
from pathlib import Path

async def main():
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as temp:
        root=Path(temp)
        procs=[]
        async def launch(port):
            home=root/str(port)
            home.mkdir(exist_ok=True)
            url=home/'test-url'
            url.unlink(missing_ok=True)
            app=subprocess.Popen(sys.argv[1:] or ['release/LanDrop-Windows.exe'],env=dict(os.environ,LANDROP_TEST="1",LANDROP_HOME=str(home),LANDROP_PORT=str(port)))
            procs.append(app)
            for _ in range(180):
                if url.exists() and url.stat().st_size:break
                assert app.poll() is None
                await asyncio.sleep(.1)
            return url.read_text().split('#')[1]
        async with aiohttp.ClientSession() as client:
            async def call(key,action,payload=None,expected=200,port=8875,tls=False,digest=None):
                url=("https://" if tls else "http://")+"127.0.0.1:"+str(port+int(tls))+"/"+action
                headers={"X-Lan":key}
                if digest:headers["X-SHA256"]=digest
                async with client.post(url,headers=headers,data=payload if isinstance(payload,bytes) else json.dumps(payload or {}),ssl=fp if tls else True) as res:
                    assert res.status==expected,(action,res.status,await res.text())
                    if expected==200:return await res.json()
            async def shutdown(k,port=8875):
                await call(k,"quit",port=port)
                await asyncio.sleep(1)
            try:
                P=19575
                host=await launch(P)
                s=await call(host,'state',port=P)
                assert s["version"]=="3.4"
                code,cert=s["pairLink"].split("#")[1].split(".")
                fp=aiohttp.Fingerprint(bytes.fromhex(cert))
                k=await call("pair","pair",dict(name="Android",code=code),port=P,tls=True)
                k2=await call("pair","pair",dict(name="Tablet",code=s["pin"]),port=P,tls=False)
                k3=await call("pair","pair",dict(name="Other",code=s["pin"]),port=P,tls=False)
                phone=await call(k,"state",port=P,tls=True)
                device=phone["me"]
                tablet=(await call(k2,"state",port=P))["me"]
                await call(k,"state",port=P,expected=401)
                await call(k,"browse",port=P,expected=403,tls=True)
                for removed in ("touch","request","media","clipboard","clip-sync","disable"):
                    await call(host,removed,{},port=P,expected=404)
                await call(host,"rights",dict(id=device,trust=True,mode="read"),port=P)
                await call(k,"start",dict(name="1",size=1,mode="shared"),port=P,expected=403,tls=True)
                await call(k,"browse",dict(dir="../"),port=P,expected=403,tls=True)
                await call(host,"rights",dict(id=device,mode="write"),port=P)
                raw=b'hello'*5000
                sha=hashlib.sha256(raw).hexdigest()
                for mode in ("shared","backup","backup"):
                    uid=await call(k,"start",dict(name="sample.txt",size=len(raw),mode=mode,verify=True),port=P,tls=True)
                    await call(k,"chunk?id="+uid+"&offset=0",raw,digest=sha,port=P,tls=True)
                assert len(list((root/str(P)/'Backup').rglob('sample.txt')))==1
                listing=await call(k,"browse",port=P,tls=True)
                url=f'https://127.0.0.1:{P+1}'+listing[0]['url']
                async with client.get(url,ssl=fp,headers={"Range":"bytes=1-5"}) as res:
                    assert res.status==206 and await res.read()==raw[1:6]
                await call(host,"rights",dict(id=device,mode="off"),port=P)
                async with client.get(url,ssl=fp) as res:assert res.status==403
                print("TLS, access, range, revocation, backup, pruned routes OK")
                # Inline preview & multi-recipient isolation
                txt=b"Noi dung xem truoc"
                uid=await call(k,"start",dict(name="note.txt",size=len(txt),to=[tablet],verify=True),port=P,tls=True)
                await call(k,"chunk?id="+uid+"&offset=0",txt,digest=hashlib.sha256(txt).hexdigest(),port=P,tls=True)
                svg=b"<svg xmlns='http://www.w3.org/2000/svg'></svg>"
                uid2=await call(k,"start",dict(name="icon.svg",size=len(svg),to="all",verify=True),port=P,tls=True)
                await call(k,"chunk?id="+uid2+"&offset=0",svg,digest=hashlib.sha256(svg).hexdigest(),port=P,tls=True)
                t_items=(await call(k2,"state",port=P))["items"]
                o_items=(await call(k3,"state",port=P))["items"]
                note_item=next(x for x in t_items if x["name"]=="note.txt")
                svg_item=next(x for x in t_items if x["name"]=="icon.svg")
                assert not any(x["name"]=="note.txt" for x in o_items)
                async with client.get(f"http://127.0.0.1:{P}/get/"+note_item["id"]+"?inline=1") as res:
                    assert res.status==200 and "inline" in res.headers["Content-Disposition"] and "text/plain" in res.headers["Content-Type"]
                    assert "default-src 'none'" in res.headers["Content-Security-Policy"]
                async with client.get(f"http://127.0.0.1:{P}/get/"+svg_item["id"]+"?inline=1") as res:
                    assert res.status==200 and "attachment" in res.headers["Content-Disposition"] and res.headers["Content-Type"]=="application/octet-stream"
                print("Inline preview safety and multi-recipient isolation OK")
                record=dict(name="large.bin",size=len(raw),to="host",verify=True)
                uid=await call(k,"start",record,port=P,tls=True)
                await call(k,"chunk?id="+uid+"&offset=0",raw,port=P,tls=True,digest="0"*64,expected=422)
                await call(k,"chunk?id="+uid+"&offset=0",raw[:500],port=P,tls=True)
                await shutdown(host,port=P)
                await asyncio.to_thread(procs[-1].wait,10)
                host=await launch(P)
                assert (await call(k,"state",port=P,tls=True))["trusted"]
                assert await call(k,"start",dict(**record,resume=uid),port=P,tls=True)==uid
                assert await call(k,"offset?id="+uid,port=P,tls=True)==500
                await call(k,"chunk?id="+uid+"&offset=500",raw[500:],port=P,tls=True,digest=sha)
                assert next(root.rglob('large.bin')).read_bytes()==raw
                await call(host,"rights",dict(id=device,trust=False),port=P)
                await call(k,"state",port=P,tls=True,expected=401)
                print("Checksum rejection, trusted reconnect and resume after restart OK")
                await shutdown(host,port=P)
            finally:
                for app in procs:
                    if app.poll() is None:
                        subprocess.run(['taskkill','/PID',str(app.pid),'/T','/F'],capture_output=True)

asyncio.run(main())
