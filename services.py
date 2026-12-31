import os, ssl, hashlib, time, secrets, json, socket, ipaddress
from datetime import datetime,timedelta,timezone
from pathlib import Path
from aiohttp import web
from cryptography import x509
from cryptography.hazmat.primitives import hashes,serialization
from cryptography.hazmat.primitives.asymmetric import ec

home=Path(os.environ.get("LANDROP_HOME",Path.home()/"Downloads"/"LanDrop"))
config=home/".config" if os.getenv("LANDROP_TEST") else Path(os.environ["LOCALAPPDATA"])/"LanDrop"/"v3"
config.mkdir(exist_ok=True,parents=True)
shared=home/"Chia se"
backups=home/"Backup"
parts=home/".uploads"
for folder in (parts,shared,backups):
    folder.mkdir(parents=True,exist_ok=True)
for p in parts.glob("*.part"):
    if time.time()-p.stat().st_mtime>7*86400 and len(p.stem)==32:
        p.unlink(missing_ok=True)

PREVIEW_MIME={
    ".jpg":"image/jpeg",".jpeg":"image/jpeg",".png":"image/png",".webp":"image/webp",".gif":"image/gif",
    ".mp4":"video/mp4",".webm":"video/webm",".mov":"video/quicktime",
    ".mp3":"audio/mpeg",".wav":"audio/wav",".ogg":"audio/ogg",".m4a":"audio/mp4",
    ".pdf":"application/pdf",
    ".txt":"text/plain; charset=utf-8",".md":"text/plain; charset=utf-8",
    ".json":"text/plain; charset=utf-8",".log":"text/plain; charset=utf-8",".csv":"text/plain; charset=utf-8",
}

def tls():
    path=config/"identity.pem"
    if not path.exists():
        key=ec.generate_private_key(ec.SECP256R1())
        subject=x509.Name([x509.NameAttribute(x509.oid.NameOID.COMMON_NAME,"LanDrop local")])
        now=datetime.now(timezone.utc)
        cert=(x509.CertificateBuilder().subject_name(subject).issuer_name(subject)
             .public_key(key.public_key()).serial_number(x509.random_serial_number())
             .not_valid_before(now-timedelta(days=1)).not_valid_after(now+timedelta(days=1825))
             .sign(key,hashes.SHA256()))
        path.write_bytes(cert.public_bytes(serialization.Encoding.PEM)+key.private_bytes(serialization.Encoding.PEM,serialization.PrivateFormat.PKCS8,serialization.NoEncryption()))
    ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    ctx.load_cert_chain(path)
    cert=x509.load_pem_x509_certificate(path.read_bytes())
    return ctx,cert.fingerprint(hashes.SHA256()).hex()

def addresses():
    import psutil
    out=[]
    for name,addrs in psutil.net_if_addrs().items():
        for a in addrs:
            if a.family!=socket.AF_INET:continue
            ip=ipaddress.ip_address(a.address)
            if ip.is_private and not ip.is_loopback and not ip.is_link_local:
                out.append(a.address)
    return list(dict.fromkeys(out))

def broadcasts():
    import psutil
    targets={"255.255.255.255"}
    for addrs in psutil.net_if_addrs().values():
        for a in addrs:
            if a.family!=socket.AF_INET:continue
            try:
                ip=ipaddress.ip_address(a.address)
                if ip.is_private and not ip.is_loopback and not ip.is_link_local and a.netmask:
                    net=ipaddress.IPv4Network(f"{a.address}/{a.netmask}",strict=False)
                    targets.add(str(net.broadcast_address))
            except ValueError:
                pass
    return list(targets)

def digest(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f,"sha256").hexdigest()

def safe(base,rel):
    if ":" in rel or "\\" in rel or any(x in (".","..") for x in rel.split("/")):
        raise web.HTTPForbidden()
    path=(base/rel).resolve()
    if not path.is_relative_to(base.resolve()) or base.is_symlink() or base.is_junction():
        raise web.HTTPForbidden()
    return path

class Tools:
    def __init__(self):
        self.trust=config/"trusted.json"
        self.saved=json.loads(self.trust.read_text()) if self.trust.exists() else {}
        self.reset()
    def reset(self):
        self.permissions={}
        self.tickets={}
        self.last="Chưa có yêu cầu từ thiết bị khác"
    def save(self):
        tmp=self.trust.with_suffix(".tmp")
        tmp.write_text(json.dumps(self.saved))
        tmp.replace(self.trust)
    def mode(self,key):
        return self.permissions.get(key,"off")
    def token(self,key,path):
        ticket=secrets.token_urlsafe(24)
        self.tickets[ticket]=(key,path,time.monotonic()+900)
        return "/library/"+ticket
    def stream(self,req):
        key,rel,expires=self.tickets.get(req.path.split("/")[-1],(None,"",0))
        if time.monotonic()>expires or self.mode(key)=="off":
            raise web.HTTPForbidden()
        path=safe(shared,rel)
        if not path.is_file():raise web.HTTPNotFound()
        from urllib.parse import quote
        mime=PREVIEW_MIME.get(path.suffix.lower())
        disposition="inline" if mime and "download" not in req.query else "attachment"
        return web.FileResponse(path,headers={"Content-Type":mime or "application/octet-stream","Content-Disposition":disposition+"; filename*=UTF-8''"+quote(path.name),"Cache-Control":"no-store","X-Content-Type-Options":"nosniff","Content-Security-Policy":"default-src 'none'; media-src 'self'; img-src 'self'"})
    def browse(self,key,rel):
        if self.mode(key)=="off":raise web.HTTPForbidden()
        path=safe(shared,rel)
        if not path.is_dir():raise web.HTTPNotFound()
        self.tickets={k:v for k,v in self.tickets.items() if v[2]>time.monotonic()}
        entries=[]
        for f in sorted(path.iterdir(),key=lambda f:(not f.is_dir(),f.name.lower())):
            if f.is_symlink() or f.is_junction() or f.name.startswith('.'):continue
            r=f.relative_to(shared.resolve()).as_posix()
            entries.append(dict(name=f.name,rel=r,dir=f.is_dir(),size=f.stat().st_size,url=None if f.is_dir() else self.token(key,r)))
        return entries
