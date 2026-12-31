# LanDrop (PC 3.4 · Android 3.7)

- [Hướng dẫn sử dụng](release/Huong-dan.txt)
- Thư mục phát hành duy nhất nằm tại `release/` (`LanDrop-Windows.exe`, `LanDrop-Android.apk`, `Huong-dan.txt`, `SHA256.txt`, `sha256-license.txt`).
- Mã nguồn Windows & Web: `landrop.py`, `services.py`, `pc.py`, `desktop.py`, `index.html`, `ui.js`, `tools.js`, `sha256.js`.
- Mã nguồn Android (Kotlin + Jetpack Compose Material 3 + Java HTTP Server core + ZXing): nằm trong `android/` (`src/main/...`, build bằng Gradle + `android\build.ps1`), tự đóng gói Web UI từ bộ nguồn web gốc khi biên dịch. Hỗ trợ cả kết nối PC (TLS/PIN) lẫn chế độ **Máy chủ điện thoại** đầy đủ (QR/PIN, Hotspot/Wi-Fi, Thư mục chung, quản lý thiết bị/quyền, Range 206, Web UI đầy đủ).

## Đóng gói trên máy phát triển

Dùng PowerShell tại `e:\DuAn\Toll\v3`. Cần Python 3.14 tại `..\.venv`, Java JDK 26 và Android SDK 36.1. `android\build.ps1` dùng khóa ký tại `%LOCALAPPDATA%\LanDrop\signing`. Chứng chỉ cục bộ và danh sách thiết bị ghi nhớ lưu ở `%LOCALAPPDATA%\LanDrop\v3`.

```powershell
..\.venv\Scripts\python -m pip install -r requirements.txt
powershell -ExecutionPolicy Bypass -File .\android\build.ps1
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

## Kiểm thử

Chạy khi không có máy chủ LanDrop nào đang mở cùng cổng. Python hệ thống dùng OpenCV và Playwright (Chromium, WebKit); `..\.venv\Scripts\python.exe` chạy bộ kiểm thử server `aiohttp`.

```powershell
..\.venv\Scripts\python.exe test_v3.py release\LanDrop-Windows.exe
..\.venv\Scripts\python.exe test_phone_to_phone.py
python test_phone_server_e2e.py
..\.venv\Scripts\python.exe test_android_client.py release\LanDrop-Windows.exe
python test_folder.py release\LanDrop-Windows.exe
python test_large_folder.py release\LanDrop-Windows.exe
..\.venv\Scripts\python.exe test_retry_zip.py release\LanDrop-Windows.exe
python android\check-qr.py
```
