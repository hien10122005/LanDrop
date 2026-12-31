import json, os, secrets, shutil, subprocess, sys, time
from pathlib import Path
from aiohttp import web
from services import config

def shortcut():
    return Path(os.environ['APPDATA'])/'Microsoft/Windows/SendTo/LanDrop 3.lnk'

def integrate(enable):
    path=shortcut()
    if not enable:
        path.unlink(missing_ok=True)
        return False
    if not getattr(sys,'frozen',False):raise web.HTTPBadRequest()
    command="""$s=(New-Object -ComObject WScript.Shell).CreateShortcut($env:LAN_SHORTCUT)
$s.TargetPath=$env:LAN_EXE
$s.Arguments='--send'
$s.Save()"""
    subprocess.run(['powershell.exe','-NonInteractive','-NoProfile','-Command',command],
        env={**os.environ,'LAN_SHORTCUT':str(path),'LAN_EXE':sys.executable},check=True,creationflags=subprocess.CREATE_NO_WINDOW)
    return path.exists()

def submit():
    if len(sys.argv)<3 or sys.argv[1]!='--send':return
    name=config/(secrets.token_hex(12)+'.queue')
    tmp=name.with_suffix('.tmp')
    tmp.write_text(json.dumps([str(Path(s).absolute()) for s in sys.argv[2:] if Path(s).is_file()]))
    tmp.replace(name)

queue={}
def queued():
    for path in config.glob('*.queue'):
        if time.time()-path.stat().st_mtime<1800:
            for file in json.loads(path.read_text()):
                f=Path(file)
                if f.is_file():queue[secrets.token_urlsafe(20)]=f
        path.unlink(missing_ok=True)
    return [dict(token=t,name=f.name) for t,f in queue.items()]

def local_copy(path,directory):
    import tempfile
    with tempfile.NamedTemporaryFile(dir=directory,delete=False) as f:
        tmp=Path(f.name)
    try:
        shutil.copyfile(path,tmp)
        dest=directory/path.name
        n=1
        while dest.exists():
            dest=directory/f"{path.stem} ({n}){path.suffix}"
            n+=1
        tmp.rename(dest)
        return dest
    finally:
        tmp.unlink(missing_ok=True)
