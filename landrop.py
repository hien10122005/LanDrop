import pc
import tempfile
import hashlib
import services as svc
import desktop, zipstream, shutil
import asyncio, io, json, os, re, secrets, socket, sys, time, webbrowser
from pathlib import Path
from urllib.parse import quote
from datetime import datetime
from aiohttp import web
import qrcode

def token():
    return secrets.token_urlsafe(24)

def local_ip():
    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
        try:
            s.connect(("192.168.1.1", 80))
            return s.getsockname()[0]
        except OSError:
            return "127.0.0.1"

tools=svc.Tools()
context,fingerprint=svc.tls()
addresses=svc.addresses()
ip = local_ip()
if ip not in addresses and addresses:ip=addresses[0]
secure_keys=set()
backup_index=svc.config/"backup.json"
saved_backups=json.loads(backup_index.read_text()) if backup_index.exists() else {}

port = int(os.getenv("LANDROP_PORT","8875"))
url = f"http://{ip}:{port}"
pin = f"{secrets.randbelow(1000000):06}"
host, invite = token(), token()
root = Path(os.getenv("LANDROP_HOME",Path.home() / "Downloads" / "LanDrop")) / datetime.now().strftime("%Y%m%d-%H%M%S-%f")
stop=asyncio.Event()
worker=Path(__file__).with_name("sha256.js").read_bytes()+b"""
;let hash
onmessage=({data:{bytes,reset,final}})=>{
 if(reset)hash=sha256.create()
 hash.update(bytes)
 postMessage({bytes,hex:final?hash.hex():''},[bytes])
}
"""
html = Path(__file__).with_name("index.html").read_bytes().replace(b"</script>",b"\n".join(Path(__file__).with_name(name).read_bytes() for name in ("sha256.js","ui.js","tools.js"))+b"</script>")
clients = {host: socket.gethostname()[:40]}
seen, failures, pending, files, peers = {}, {}, {}, {}, {}
ids = {host:"host"}
targets, receipts, archives = {}, {}, {}
for k,v in tools.saved.items():
    clients[k]=v["name"]
    ids[k]=v["id"]
    secure_keys.add(k)
metadata={}
canceling=set()
history = []
qr = io.BytesIO()
qrcode.make(url+"/#"+invite+"."+fingerprint).save(qr,format="PNG")

apk=Path(__file__).with_name("LanDrop-Android.apk")
if not apk.exists():
    apk=Path(__file__).parent/"release"/"LanDrop-Android.apk"
apk_qr=io.BytesIO()
qrcode.make(url+"/LanDrop-Android.apk").save(apk_qr,format="PNG")

def clean(name):
    name = re.sub(r'[<>:"/\\|?*\x00-\x1f]', '_',name)[:140].strip(" .")
    if not name or re.match(r'(?i)^(con|prn|aux|nul|com\d|lpt\d)(\.|$)',name):
        name = "_" + name
    return name

def recipient(data):
    target = data.get("to","all")
    if isinstance(target,list):
        if target and all(isinstance(t,str) and t in ids.values() for t in target):
            return target
        raise web.HTTPConflict()
    if target not in ids.values() and target!="all":
        raise web.HTTPConflict()
    return target

def publish(key, target, **item):
    label=next((clients[k] for k,v in ids.items() if v==target),"Mọi thiết bị")
    if isinstance(target,list):label=", ".join(clients[k] for k,v in ids.items() if v in target)
    row=dict(sender=clients[key],source=ids[key],to=target,label=label,at=time.time(),**item)
    history.append(row)
    index_row(row)
    global revision
    revision+=1

revision=0
cards={}
groups={}
totals={}
revoked=set()
removed={}

def index_row(row):
    group=row.get("folderId")
    if group:
        groups.setdefault(group,[]).append(row)
        totals[group]=totals.get(group,0)+row["size"]
    k=group or row.get("id") or token()
    cards.pop(k,None)
    cards[k]=row

def allowed(key,i):
    return key==host or i['to']=='all' or ids[key] in (i['source'],i['to']) or isinstance(i['to'],list) and ids[key] in i['to']

def visible(key):
    return [i for i in reversed(history) if allowed(key,i)]

def matches(row,q):
    return not q or q in ' '.join(row.get(field,'') for field in ('folder','name','text','sender','label')).lower()

def compact(key,q):
    result=[]
    for row in reversed(cards.values()):
        if not allowed(key,row):continue
        g=row.get('folderId')
        if not g:
            if matches(row,q):result.append(row)
            continue
        batch=groups[g]
        if len(batch)<=60 and not removed.get(g):
            result.extend(reversed(batch))
            continue
        count=sum(matches(x,q) for x in batch) if q else len(batch)
        if count:
            result.append(dict(row,count=len(batch),matched=count,total=totals[g],
                expected=max(0,row['expected']-removed.get(g,0))))
    return result

def revoke(key,data):
    global revision
    g=data.get('folderId')
    fid=data.get('id')
    if not (g or fid):raise web.HTTPBadRequest()
    rows=groups.get(g,[]) if g else [i for i in history if i.get('id')==fid]
    if not rows:raise web.HTTPNotFound()
    if any(i["source"]!=ids[key] or i.get("mode")!="send" for i in rows):
        raise web.HTTPForbidden()
    if g:revoked.add(g)
    elif rows[0].get("folderId"):
        parent=rows[0]["folderId"]
        removed[parent]=removed.get(parent,0)+1
    gone={i["id"] for i in rows}
    for f in gone:files.pop(f,None)
    for ticket,info in list(archives.items()):
        if not gone.isdisjoint(info["ids"]):drop_ticket(ticket)
    history[:]=[i for i in history if i.get("id") not in gone]
    groups.clear()
    totals.clear()
    cards.clear()
    for i in history:index_row(i)
    revision+=1
    return len(gone)

def library_archive(rel):
    directory=svc.safe(svc.shared,rel)
    if not directory.is_dir():raise web.HTTPNotFound()
    base=directory.name if rel else 'LanDrop'
    pack=zipstream.ZipStream()
    stack=[directory]
    while stack:
        here=stack.pop()
        prefix=Path(base)/here.relative_to(directory)
        pack.add(b'',prefix.as_posix()+'/')
        for child in here.iterdir():
            if child.name.startswith('.') or child.is_symlink() or child.is_junction():continue
            if not child.resolve().is_relative_to(directory):raise web.HTTPForbidden()
            if child.is_dir():stack.append(child)
            elif child.is_file():pack.add_path(str(child),arcname=(prefix/child.name).as_posix(),recurse=False)
    return pack,base

zip_cache=Path(tempfile.mkdtemp(prefix="zip-",dir=svc.config))
zip_jobs=asyncio.Semaphore(2)
ZIP_TTL=1800

def drop_ticket(ticket):
    info=archives.pop(ticket,None)
    if info:
        try:info["path"].unlink(missing_ok=True)
        except PermissionError:pass

async def expire_zips():
    while True:
        await asyncio.sleep(60)
        now=time.monotonic()
        for ticket,info in list(archives.items()):
            if info["deadline"]<=now:drop_ticket(ticket)
        for f in zip_cache.glob("*.zip"):
            if f.stem not in archives and time.time()-f.stat().st_mtime>ZIP_TTL:
                try:f.unlink(missing_ok=True)
                except PermissionError:pass

def build_archive(dest,rel,entries,base):
    if rel is not None:
        pack,base=library_archive(rel)
    else:
        pack=zipstream.ZipStream()
        for f,arcname in entries:
            if not f.is_file() or f.is_symlink():raise web.HTTPNotFound()
            pack.add_path(str(f),arcname=arcname,recurse=False)
    if not pack:raise web.HTTPNotFound()
    with dest.open("xb") as stream:
        for block in pack:stream.write(block)
    return clean(base)+".zip"

async def prepare_zip(key,data):
    rel=data.get("directory")
    group=data.get("folderId")
    entries=[]
    included=set()
    search=data.get('search','')
    selected=set(data.get('groups',[]))
    base="LanDrop"
    if rel is None:
        wanted=set(data.get("ids",[]))
        for item in visible(key):
            if "id" not in item:continue
            if group:
                if item.get("folderId")!=group:continue
                base=item["folder"].split("/")[0]
            elif item["id"] not in wanted and not (item.get('folderId') in selected and matches(item,search)):continue
            included.add(item['id'])
            f=files[item["id"]]
            entries.append((f,item.get("folder","")+(item.get("original",f.name) if group else f.name)))
    ticket=token()
    dest=zip_cache/(ticket+".zip")
    generation=invite
    async with zip_jobs:
        try:
            name=await asyncio.to_thread(build_archive,dest,rel,entries,base)
            if generation!=invite or key not in clients or (rel is not None and tools.mode(key)=="off"):
                raise web.HTTPForbidden()
            if any(fid not in files for fid in included):raise web.HTTPGone()
            archives[ticket]=dict(ids=included,key=key,path=dest,name=name,library=rel is not None,deadline=time.monotonic()+ZIP_TTL)
            return "/zip/"+ticket
        except OSError as err:
            if err.errno==28:raise web.HTTPInsufficientStorage()
            raise
        finally:
            if ticket not in archives:dest.unlink(missing_ok=True)

def serve_zip(ticket):
    info=archives.get(ticket)
    if not info or info["deadline"]<=time.monotonic() or info["key"] not in clients:
        raise web.HTTPGone(text="Liên kết đã hết hạn. Bấm tải lại trong LanDrop.")
    if info["library"] and tools.mode(info["key"])=="off":raise web.HTTPForbidden()
    return web.FileResponse(info["path"],headers={"Content-Type":"application/zip",
        "Content-Disposition":"attachment; filename*=UTF-8''"+quote(info["name"]),
        "Cache-Control":"private, no-store","X-Content-Type-Options":"nosniff"})

def unique(data):
    name=str(data.get("name","")).strip()[:36] or "Khách"
    result=name
    n=2
    while result in clients.values():
        result=f"{name} ({n})"
        n+=1
    return result

def append_chunk(path,block):
    with path.open("ab") as f:f.write(block)

async def handle(r):
    global pin, invite, qr, revision
    path = r.path
    if r.host not in [f"{addr}:{port+int(r.secure)}" for addr in ["127.0.0.1",*addresses]]:
        raise web.HTTPForbidden()
    if r.remote!="127.0.0.1" and path in ("/","/pair","/state"):
        tools.last=datetime.now().strftime("%H:%M:%S")+" · "+r.remote+" · "+{"/":"Đã mở trang","/pair":"Đang ghép đôi","/state":"Đã kết nối"}[path]
    if path.startswith("/library/") and r.method in ("GET","HEAD"):return tools.stream(r)
    if r.headers.get("Origin", "http://"+r.host) != "http://"+r.host:
        raise web.HTTPForbidden()
    if path=="/hash.js" and r.method=="GET":
        return web.Response(body=worker,content_type="application/javascript")
    if path == "/" and r.method=="GET":
        return web.Response(body=html,content_type="text/html",headers={"Referrer-Policy":"no-referrer","X-Frame-Options":"DENY"})
    if path=="/LanDrop-Android.apk" and r.method in ("GET","HEAD"):
        return web.FileResponse(apk,headers={"Content-Type":"application/vnd.android.package-archive","Content-Disposition":"attachment; filename=LanDrop-Android.apk","Cache-Control":"no-store"})
    if path.startswith("/zip/") and r.method in ("GET","HEAD"):
        return serve_zip(path[5:])
    if path.startswith("/get/") and r.method in ("GET","HEAD"):
        f = files.get(path[5:])
        if not f or not f.is_file():
            raise web.HTTPNotFound()
        mime = svc.PREVIEW_MIME.get(f.suffix.lower()) if "inline" in r.query else None
        disposition = "inline" if mime else "attachment"
        return web.FileResponse(f,headers={"Content-Disposition":disposition+"; filename*=UTF-8''"+quote(f.name),"X-Content-Type-Options":"nosniff","Content-Type":mime or "application/octet-stream","Cache-Control":"no-store","Content-Security-Policy":"default-src 'none'; media-src 'self'; img-src 'self'"})
    if r.method!="POST" or "X-Lan" not in r.headers:
        raise web.HTTPForbidden()
    key = r.headers["X-Lan"]
    now = time.monotonic()
    data = {} if path=="/chunk" else await r.json()
    reply = web.json_response
    if path=="/pair":
        if r.secure and r.host.endswith(":"+str(port)):raise web.HTTPForbidden()
        tries = failures.setdefault(r.remote,[])
        tries[:] = [t for t in tries if t>now-60]
        code = data.get("code")
        if code!=invite:
            if len(tries)>=6:
                raise web.HTTPTooManyRequests()
            if code!=pin:
                tries.append(now)
                raise web.HTTPUnauthorized()
        key = token()
        ids[key]=token()
        clients[key]=unique(data)
        if r.secure:secure_keys.add(key)
        seen[key]=now
        return reply(key)
    if key not in clients or (key in secure_keys and not r.secure) or (key==host and (r.remote!="127.0.0.1" or not r.host.startswith("127.0.0.1:"))):
        raise web.HTTPUnauthorized()
    if path=="/integrate" and key==host:
        return reply(await asyncio.to_thread(pc.integrate,bool(data.get("on"))))
    if path=="/explorer" and key==host:
        target=recipient(data)
        for t in data["tokens"]:
            file=pc.queue.pop(t,None)
            if file is not None and data.get("send"):
                dest=await asyncio.to_thread(pc.local_copy,file,root)
                fid=token()
                files[fid]=dest
                publish(host,target,name=dest.name,size=dest.stat().st_size,id=fid,folder="",sha256=await asyncio.to_thread(svc.digest,dest),mode="send")
        return reply(True)
    if path=="/revoke":return reply(revoke(key,data))
    if path=="/children":
        batch=groups.get(data.get("folderId"))
        if not batch or not allowed(key,batch[0]):raise web.HTTPNotFound()
        start=max(0,int(data.get("start",0)))
        q=data.get("search","")
        if q:batch=[i for i in batch if matches(i,q)]
        return reply(batch[start:start+60])
    if path=="/state":
        seen[key] = now
        online=[dict(id=ids[k],name=clients[k]) for k in clients if k==host or k in seen and now-seen[k]<20]
        info = dict(me=ids[key],name=clients[key],devices=online,items=None if data.get("rev")==revision else (compact(key,data.get("search","")) if data.get("compact") else visible(key)),rev=revision,url=url,version="3.4")
        info.update(library=tools.mode(key),trusted=key in tools.saved,secure=r.secure)
        if key==host:
            info.update(pairLink=url+"/#"+invite+"."+fingerprint,sendTo=pc.shortcut().exists(),queued=pc.queued())
            info["access"]=[dict(id=ids[k],name=clients[k],secure=k in secure_keys,trusted=k in tools.saved,mode=tools.mode(k)) for k in clients if k!=host and (k in tools.saved or k in seen and now-seen[k]<60)]
            info.update(last=tools.last,addresses=addresses,free=shutil.disk_usage(root).free,shared=str(svc.shared))
            info.update(pin=pin,folder=str(root),peers=[p for p,t in peers.items() if now-t<12])
        return reply(info)
    if path=="/rights" and key==host:
        peer=next((k for k in clients if ids[k]==data.get("id") and k!=host),None)
        if not peer:raise web.HTTPNotFound()
        if "mode" in data:
            if data["mode"] not in ("off","read","write"):raise web.HTTPBadRequest()
            tools.permissions[peer]=data["mode"]
            if data["mode"]=="off":
                for ticket,info in list(archives.items()):
                    if info["key"]==peer and info["library"]:drop_ticket(ticket)
            tools.tickets={t:v for t,v in tools.tickets.items() if v[0]!=peer}
        if "trust" in data:
            if peer not in secure_keys:raise web.HTTPForbidden()
            if data["trust"]:tools.saved[peer]=dict(name=clients[peer],id=ids[peer])
            else:
                tools.saved.pop(peer,None)
                tools.permissions.pop(peer,None)
                del clients[peer],ids[peer]
                seen.pop(peer,None)
            tools.save()
        return reply(True)
    if path=="/open" and key==host:
        os.startfile(svc.shared if data.get("type")=="shared" else svc.backups)
        return reply(True)
    if path=="/browse":
        if key==host:tools.permissions[host]="write"
        return reply(tools.browse(key,data.get("dir","")))
    if path=="/zip":
        if 'directory' in data:
            if key==host:tools.permissions[key]="write"
            if tools.mode(key)=="off":raise web.HTTPForbidden()
            if not isinstance(data['directory'],str):raise web.HTTPBadRequest()
            svc.safe(svc.shared,data['directory'])
        return reply(await prepare_zip(key,data))
    if path=="/rename":
        if data.get("name")!=clients[key]:
            clients[key]=unique(data)
        return reply(clients[key])
    if path=="/quit" and key==host:
        asyncio.get_running_loop().call_later(.35,stop.set)
        return reply(True)
    if path=="/reset" and key==host:
        pin=f"{secrets.randbelow(1000000):06}"
        invite=token()
        qr=io.BytesIO()
        qrcode.make(url+"/#"+invite+"."+fingerprint).save(qr,format="PNG")
        for k in list(clients):
            if k!=host:
                del clients[k],ids[k]
        tools.reset()
        tools.saved.clear()
        tools.save()
        secure_keys.clear()
        metadata.clear()
        seen.clear()
        history.clear()
        cards.clear()
        groups.clear()
        totals.clear()
        revoked.clear()
        removed.clear()
        revision+=1
        files.clear()
        for ticket in list(archives):drop_ticket(ticket)
        failures.clear()
        for uid,(_,tmp,*_) in list(pending.items()):
            try:tmp.unlink(missing_ok=True)
            except PermissionError:pass
        canceling.clear()
        pending.clear()
        targets.clear()
        receipts.clear()
        return reply(True)
    if path=="/androidqr" and key==host:
        return web.Response(body=apk_qr.getvalue(),content_type="image/png")
    if path=="/qr" and key==host:
        return web.Response(body=qr.getvalue(),content_type="image/png")
    if path=="/folder" and key==host:
        os.startfile(root)
        return reply(True)
    if path=="/text":
        msg=str(data["text"]).strip()[:20000]
        if msg:
            publish(key,recipient(data),text=msg)
        return reply(True)
    if path=="/start":
        uid=token()
        size=int(data["size"])
        if size<0:
            raise web.HTTPBadRequest()
        mode=data.get("mode","send")
        if mode not in ("send","backup","shared"):raise web.HTTPBadRequest()
        if mode=="shared" and key!=host and tools.mode(key)!="write":raise web.HTTPForbidden()
        folder=str(data.get('folder','')).split('/')[:32]
        folder=''.join(clean(part)+'/' for part in folder if part)
        name=clean(data["name"])
        target=recipient(data) if mode=="send" else "host"
        identity=ids[key]
        if mode=="backup":
            folder=clean(clients[key])+"/"+datetime.now().strftime("%Y-%m")+"/"+folder
        resume=data.get("resume","")
        if re.fullmatch(r"[A-Za-z0-9_-]{32}",resume) and resume not in receipts:
            if resume in pending:
                previous=pending[resume]
                if previous[4].locked() or previous[2:4]!=(name,size):
                    raise web.HTTPConflict()
            uid=resume
        tmp=svc.parts/(uid+".part")
        offset=tmp.stat().st_size if tmp.exists() else 0
        if offset>size or offset and not data.get("verify"):
            raise web.HTTPConflict()
        if size-offset>shutil.disk_usage(root).free:raise web.HTTPInsufficientStorage()
        targets[uid]=(target,folder)
        batch=str(data.get("batch",""))[:64]
        folder_id=""
        expected=0
        if folder and mode=="send":
            group_info=json.dumps([identity,target,folder.split('/')[0],batch])
            folder_id=hashlib.sha256(group_info.encode()).hexdigest()
            if folder_id in revoked:
                targets.pop(uid,None)
                raise web.HTTPGone()
            expected=max(0,int(data.get("expected",0)))
        metadata[uid]=(mode,bool(data.get("verify")),identity,folder_id,expected,batch)
        pending[uid]=(key,tmp,name,size,asyncio.Lock())
        return reply(uid)
    uid=r.query.get("id")
    if path=="/offset" and uid in receipts and receipts[uid][0]==key:
        return reply(dict(complete=True,size=receipts[uid][1]))
    if uid not in pending or pending[uid][0]!=key:
        raise web.HTTPNotFound()
    _,tmp,name,size,lock=pending[uid]
    if path=="/cancel":
        canceling.add(uid)
    async with lock:
        if uid not in pending:
            raise web.HTTPNotFound()
        offset=tmp.stat().st_size if tmp.exists() else 0
        if path=="/offset":
            return reply(offset)
        if path=="/cancel":
            canceling.discard(uid)
            tmp.unlink(missing_ok=True)
            del pending[uid],targets[uid],metadata[uid]
            return reply(True)
        if path=="/chunk":
            block=await r.read()
            if uid not in pending:
                raise web.HTTPNotFound()
            if uid in canceling:raise web.HTTPConflict()
            if int(r.query["offset"])!=offset or offset+len(block)>size:
                raise web.HTTPConflict()
            mode,verify,identity,folder_id,expected,upload_batch=metadata[uid]
            if mode=="shared" and key!=host and tools.mode(key)!="write":raise web.HTTPForbidden()
            await asyncio.to_thread(append_chunk,tmp,block)
            offset+=len(block)
            if offset==size:
                target,folder=targets[uid]
                digest=await asyncio.to_thread(svc.digest,tmp)
                if uid not in pending or key not in clients:
                    tmp.unlink(missing_ok=True)
                    raise web.HTTPUnauthorized()
                if uid in canceling:raise web.HTTPConflict()
                if folder_id in revoked:
                    tmp.unlink(missing_ok=True)
                    del targets[uid],pending[uid],metadata[uid]
                    raise web.HTTPGone()
                if verify and digest!=r.headers.get("X-SHA256"):
                    tmp.unlink(missing_ok=True)
                    raise web.HTTPUnprocessableEntity()
                if mode=="shared" and key!=host and tools.mode(key)!="write":raise web.HTTPForbidden()
                base={"send":root,"shared":svc.shared,"backup":svc.backups}[mode]
                directory=svc.safe(base,folder)
                directory.mkdir(parents=True,exist_ok=True)
                backup_key=identity+":"+digest
                if mode=="backup" and backup_key in saved_backups:
                    previous=svc.safe(base,saved_backups[backup_key])
                    if previous.is_file() and previous.stat().st_size==size:
                        tmp.unlink(missing_ok=True)
                        receipts[uid]=(key,size)
                        del targets[uid],pending[uid],metadata[uid]
                        return reply(offset)
                dest=directory/name
                i=1
                while dest.exists():
                    dest=directory/f"{Path(name).stem} ({i}){Path(name).suffix}"
                    i+=1
                tmp.rename(dest)
                if mode=="backup":
                    saved_backups[backup_key]=dest.relative_to(base.resolve()).as_posix()
                    tmp_idx=backup_index.with_suffix(".tmp")
                    tmp_idx.write_text(json.dumps(saved_backups))
                    tmp_idx.replace(backup_index)
                fid=token()
                files[fid]=dest
                publish(key,target,original=name,name=dest.name,size=size,id=fid,folder=folder,sha256=digest,mode=mode,folderId=folder_id,expected=expected,batch=upload_batch)
                receipts[uid]=(key,size)
                del targets[uid],pending[uid],metadata[uid]
            return reply(offset)
    raise web.HTTPNotFound()

async def discover():
    loop=asyncio.get_running_loop()
    with socket.socket(socket.AF_INET,socket.SOCK_DGRAM) as s:
        s.setsockopt(socket.SOL_SOCKET,socket.SO_REUSEADDR,1)
        s.setsockopt(socket.SOL_SOCKET,socket.SO_BROADCAST,1)
        s.setblocking(False)
        try:
            s.bind(("",38875))
        except OSError:
            return
        while True:
            try:
                for bcast in svc.broadcasts():
                    try:
                        await loop.sock_sendto(s,b"LanDrop-3",(bcast,38875))
                    except OSError:
                        pass
                async with asyncio.timeout(3):
                    while True:
                        data,addr=await loop.sock_recvfrom(s,64)
                        if data==b"LanDrop-3" and addr[0] not in addresses:
                            peers["http://"+addr[0]+":8875"]=time.monotonic()
            except (TimeoutError,OSError):
                await asyncio.sleep(.2)

async def monitor(runner,sites):
    global addresses,ip,url,qr,apk_qr
    while True:
        await asyncio.sleep(4)
        current=await asyncio.to_thread(svc.addresses)
        if current==addresses:continue
        for addr in set(addresses)-set(current):
            for site in sites.pop(addr,[]):await site.stop()
        for addr in set(current)-set(addresses):
            try:await bind(runner,addr,sites)
            except OSError:current.remove(addr)
        addresses=current
        preferred=local_ip()
        ip=preferred if preferred in current else next(iter(current),"127.0.0.1")
        url=f"http://{ip}:{port}"
        qr=io.BytesIO()
        qrcode.make(url+"/#"+invite+"."+fingerprint).save(qr,format="PNG")
        apk_qr=io.BytesIO()
        qrcode.make(url+"/LanDrop-Android.apk").save(apk_qr,format="PNG")

async def bind(runner,addr,sites):
    sites[addr]=[]
    try:
        for n,ctx in enumerate([None,context]):
            site=web.TCPSite(runner,addr,port+n,ssl_context=ctx)
            await site.start()
            sites[addr].append(site)
    except OSError:
        for site in sites.pop(addr):await site.stop()
        raise

async def main():
    root.mkdir(parents=True)
    app=web.Application(client_max_size=5*1024**2)
    app.router.add_route("*","/{tail:.*}",handle)
    runner=web.AppRunner(app,access_log=None)
    await runner.setup()
    sites={}
    for addr in ["127.0.0.1",*addresses]:
        await bind(runner,addr,sites)
    expiry=asyncio.create_task(expire_zips())
    network=asyncio.create_task(monitor(runner,sites))
    local=f"http://127.0.0.1:{port}/#{host}"
    task=asyncio.create_task(discover())
    try:
        await desktop.run(local,root,stop)
    finally:
        expiry.cancel()
        network.cancel()
        task.cancel()
        await runner.cleanup()
        shutil.rmtree(zip_cache,ignore_errors=True)


if __name__=="__main__":
    try:
        pc.submit()
        if desktop.first_launch():
            asyncio.run(main())
    except Exception as err:
        if os.getenv("LANDROP_TEST"):
            import traceback
            (root.parent/"fail.log").write_text(traceback.format_exc())
            raise
        import ctypes
        ctypes.windll.user32.MessageBoxW(None,f"Không mở được LanDrop. Kiểm tra mạng và cổng {port}.\n{err}","LanDrop",16)


