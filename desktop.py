import asyncio
import ctypes
from ctypes import wintypes
import os
from pathlib import Path
import subprocess
import webbrowser

def first_launch():
    global event
    win = ctypes.WinDLL("kernel32", use_last_error=True)
    win.CreateEventW.restype = wintypes.HANDLE
    name = "Local\\LanDrop.UI.3."+os.getenv("LANDROP_PORT","8875")
    event = wintypes.HANDLE(win.CreateEventW(None, False, False, name))
    if ctypes.get_last_error() == 183:
        import http.client
        connection=http.client.HTTPConnection("127.0.0.1",int(os.getenv("LANDROP_PORT","8875")),timeout=2)
        try:
            connection.request("GET","/")
            if b"<title>LanDrop 3.4 " not in connection.getresponse().read():
                ctypes.windll.user32.MessageBoxW(None,
                    "Một phiên LanDrop cũ đang chạy. Hãy hoàn tất lượt gửi, chọn Thoát LanDrop ở khay hệ thống rồi mở lại bản 3.4. Đóng cửa sổ không dừng ứng dụng.",
                    "LanDrop 3.4 · Phiên cũ đang chạy", 64)
                return False
        except (OSError,http.client.HTTPException):
            pass
        finally:
            connection.close()
        win.SetEvent(event)
        return False
    return True

def open_window(url):
    if os.getenv("LANDROP_TEST"):
        (Path(os.environ['LANDROP_HOME'])/"test-url").write_text(url)
        return
    for base in ("ProgramFiles(x86)", "ProgramFiles", "LOCALAPPDATA"):
        exe = Path(os.getenv(base, "")) / "Microsoft/Edge/Application/msedge.exe"
        if exe.exists():
            try:
                subprocess.Popen([str(exe), "--app="+url, "--window-size=1210,910"])
                return
            except OSError:
                pass
    webbrowser.open(url)

async def run(local, root, stop):
    import pystray
    loop=asyncio.get_running_loop()
    from PIL import Image
    icon = pystray.Icon("LanDrop", Image.open(Path(__file__).with_name("app.ico")), "LanDrop 3.4",
        pystray.Menu(
            pystray.MenuItem("Mở LanDrop", lambda: open_window(local), default=True),
            pystray.MenuItem("Mở thư mục nhận", lambda: os.startfile(root)),
            pystray.MenuItem("Thoát LanDrop", lambda: loop.call_soon_threadsafe(stop.set))))
    icon.run_detached()
    try:
        open_window(local)
        while not stop.is_set():
            if ctypes.windll.kernel32.WaitForSingleObject(event, 0)==0:
                open_window(local)
            await asyncio.sleep(.35)
    finally:
        icon.stop()
