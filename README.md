<div align="center">

<img src="android/src/main/res/drawable-nodpi/icon.png" width="88" height="88" alt="LanDrop Logo" />

# LanDrop

**Truyền tệp, thư mục, ghi chú & vận hành Máy chủ di động ngay trong mạng nội bộ (Wi-Fi / Hotspot)**<br />
*Không cần Internet · Không qua máy chủ đám mây · Hỗ trợ song song PC Windows, Android & Trình duyệt Web*

<p>
  <a href="https://github.com/hien10122005/LanDrop/releases/tag/v3.7">
    <img src="https://img.shields.io/badge/Release-PC_3.4_%C2%B7_Android_3.7-6342FF?style=for-the-badge&logo=github" alt="Release PC 3.4 & Android 3.7" />
  </a>
  <img src="https://img.shields.io/badge/Windows-Python_3.14_%C2%B7_aiohttp-0E8AE6?style=for-the-badge&logo=python&logoColor=white" alt="Windows Python aiohttp" />
  <img src="https://img.shields.io/badge/Android-Kotlin_%C2%B7_Material_3-7F52FF?style=for-the-badge&logo=android&logoColor=white" alt="Android Kotlin Jetpack Compose" />
  <img src="https://img.shields.io/badge/Network-LAN_%C2%B7_Zero_Cloud-16A34A?style=for-the-badge" alt="LAN Zero Cloud" />
</p>

[Tính năng](#-tính-năng-cốt-lõi) •
[Ảnh thực tế](#-giao-diện-thực-tế) •
[Kiến trúc hệ thống](#-kiến-trúc--giao-thức) •
[Bảo mật](#-thiết-kế-bảo-mật) •
[Tải về & Dùng ngay](#-tải-về--sử-dụng-nhanh) •
[Phát triển & Kiểm thử](#-dành-cho-nhà-phát-triển)

</div>

---

> [!TIP]
> **Dùng ngay không cần cài đặt môi trường:** Tải bản phát hành mới nhất tại [**GitHub Releases `v3.7`**](https://github.com/hien10122005/LanDrop/releases/tag/v3.7) hoặc trực tiếp từ thư mục [`release/`](release/):
> - **Windows (`23,8 MB`):** [`LanDrop-Windows.exe`](https://github.com/hien10122005/LanDrop/releases/download/v3.7/LanDrop-Windows.exe) *(tích hợp sẵn Web UI & bộ cài APK Android 3.7)*
> - **Android 8.0+ (`2,03 MB`):** [`LanDrop-Android.apk`](https://github.com/hien10122005/LanDrop/releases/download/v3.7/LanDrop-Android.apk)
> - **Toàn vẹn & Tài liệu:** [`SHA256.txt`](release/SHA256.txt) · [`Hướng dẫn chi tiết`](release/Huong-dan.txt)

---

## Tổng quan

**LanDrop** giải quyết bài toán trao đổi dữ liệu hai chiều tốc độ cao giữa **Windows PC**, **Android** và **trình duyệt bất kỳ (iOS / macOS / Linux / PC khác)** trên cùng Wi-Fi hoặc Hotspot điện thoại — không phụ thuộc cáp USB, không nén mất chất lượng ảnh/video và không đưa dữ liệu ra khỏi mạng nội bộ.

Khác với các công cụ chỉ hỗ trợ 1 chiều từ PC xuống điện thoại, **LanDrop Android 3.7** tích hợp đầy đủ **cơ chế Máy chủ độc lập (`PhoneHostCore`)**: điện thoại có thể tự mở phòng, phát mã QR/PIN, chia sẻ chính file APK cài đặt cho máy Android khác không cần Internet, phục vụ toàn bộ Web UI hai chiều và cấp quyền truy cập Thư mục chung.

---

## ✨ Tính năng cốt lõi

| Nhóm năng lực | PC Windows (`3.4`) | Android App (`3.7`) | Trình duyệt Web (PC / iOS / Android khách) |
| :--- | :---: | :---: | :---: |
| **Gửi / nhận tệp tin không giới hạn số lượng** | ✅ Kéo thả · Đa luồng | ✅ Picker · Chia sẻ từ app khác | ✅ Kéo thả · `Ctrl+V` dán ảnh |
| **Gửi cả cây thư mục & tải nén ZIP streaming** | ✅ `zipstream-ng` | ✅ SAF + `ZipOutputStream` | ✅ `webkitdirectory` / Drag & Drop |
| **Vận hành Máy chủ độc lập (không cần PC)** | ✅ `aiohttp` Dual HTTP/TLS | ✅ `PhoneHostService` (Foreground) | ➖ Kết nối làm khách vào PC / Điện thoại |
| **Tự động dò tìm thiết bị cùng LAN (UDP `38875`)** | ✅ Quét & phản hồi | ✅ Radar LAN tự dò | ✅ Liên kết chuyển tiếp sang peer |
| **Ghép đôi QR TLS ghim vân tay SHA-256** | ✅ Sinh QR + Cert `SECP256R1` | ✅ Quét QR ZXing + Pinning | ✅ PIN 6 số / Invite Token qua HTTP |
| **Thư mục chung & phân quyền theo từng thiết bị** | ✅ `Tắt / Chỉ đọc / Ghi` | ✅ Chọn thư mục SAF & kiểm soát máy | ✅ Duyệt, tải & tải lên theo quyền |
| **Xem trước đa phương tiện & tua nhanh (HTTP `206`)** | ✅ Ảnh · Video · Audio · PDF · Text | ✅ Ảnh thu nhỏ Coil + Lightbox | ✅ Trình xem trực tiếp + Range `206` |
| **Kiểm tra SHA-256 từng chunk & truyền tiếp (`.part`)** | ✅ Worker + khôi phục 7 ngày | ✅ SHA-256 + tiếp tục khi rớt mạng | ✅ Web Worker `sha256.js` |
| **Chia sẻ lại file APK trực tiếp qua Wi-Fi / Hotspot** | ✅ Phục vụ `/LanDrop-Android.apk` | ✅ Nút **Chia sẻ APK** trong Máy chủ | ✅ Tải APK trực tiếp qua QR/URL |
| **Tích hợp hệ điều hành tiện dụng** | ✅ Khay hệ thống & `Send to` | ✅ Material 3 Light/Dark & Auto Backup ảnh | ✅ Giao diện Responsive Sáng / Tối |

---

## 📸 Giao diện thực tế

### Android 3.7 (Jetpack Compose · Material 3)

<table>
  <thead>
    <tr>
      <th align="center">Kết nối (Sáng)</th>
      <th align="center">Đã ghép đôi PC</th>
      <th align="center">Máy chủ (Sáng)</th>
      <th align="center">Máy chủ (Tối)</th>
      <th align="center">Xem ảnh Lightbox</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><img src="docs/screenshots/13-android-ket-noi.png" width="165" alt="Android 3.7 - Kết nối" /></td>
      <td align="center"><img src="docs/screenshots/14-android-ket-noi-da-noi.png" width="165" alt="Android 3.7 - Đã kết nối PC" /></td>
      <td align="center"><img src="docs/screenshots/16-android-may-chu.png" width="165" alt="Android 3.7 - Máy chủ điện thoại" /></td>
      <td align="center"><img src="docs/screenshots/22-android-may-chu-toi.png" width="165" alt="Android 3.7 - Máy chủ Dark Mode" /></td>
      <td align="center"><img src="docs/screenshots/19-android-xem-anh.png" width="165" alt="Android 3.7 - Xem ảnh toàn màn hình" /></td>
    </tr>
  </tbody>
</table>

### Windows Desktop & Web UI nội bộ (`PC 3.4`)

<table>
  <thead>
    <tr>
      <th align="center">Màn hình sẵn sàng & Ghép đôi QR</th>
      <th align="center">Không gian truyền nhận & Xem trước</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><img src="docs/screenshots/01-desktop-san-sang.png" width="420" alt="PC Web UI - Sẵn sàng ghép đôi" /></td>
      <td align="center"><img src="docs/screenshots/02-desktop-truyen-nhan.png" width="420" alt="PC Web UI - Truyền nhận tệp tin" /></td>
    </tr>
  </tbody>
</table>

---

## 🏗 Kiến trúc & Giao thức

LanDrop vận hành hoàn toàn ngang hàng trong LAN. Cả **PC Host (`landrop.py`)** và **Phone Host (`PhoneHostCore.java`)** cùng tuân thủ chung một bộ giao thức HTTP/JSON + nhị phân theo chunk để Web UI và Android Client có thể kết nối chéo minh bạch.

```mermaid
flowchart LR
    subgraph PC["Windows Host · landrop.py (aiohttp)"]
        PHTTP["HTTP + Web UI · TCP 8875"]
        PTLS["TLS SECP256R1 · TCP 8876"]
        PUDP["LAN Beacon · UDP 38875"]
        PTRAY["System Tray & Explorer SendTo"]
    end

    subgraph AND["Android 3.7 · Kotlin + Compose + Java Core"]
        ACLIENT["Client Engine · Link / Uploader / Backup / Coil"]
        ASRV["PhoneHostService + PhoneHostCore · TCP 8875"]
        ASSETS["Bundled Web UI · web_host.html + hash.js"]
        STORAGE["StorageSink · MediaStore / SAF"]
        ASRV --> ASSETS
        ASRV --> STORAGE
    end

    subgraph WEB["Trình duyệt bất kỳ (iOS / macOS / PC)"]
        BUI["index.html · ui.js · tools.js · sha256.js"]
    end

    ACLIENT -- "QR TLS + SHA-256 Pin (TCP 8876)" --> PTLS
    ACLIENT -. "Tìm máy trên LAN (UDP 38875)" .- PUDP
    BUI -- "PIN 6 số / Web HTTP (TCP 8875)" --> PHTTP
    BUI -- "PIN 6 số / Web HTTP (TCP 8875)" --> ASRV
    ACLIENT -- "Android ↔ Android HTTP (TCP 8875)" --> ASRV
```

### Quy ước cổng mạng

| Cổng | Giao thức | Mục đích | Ghi chú |
| :---: | :---: | :--- | :--- |
| **`8875`** | `TCP / HTTP` | Giao diện Web UI, API truyền tệp, tải `/LanDrop-Android.apk`, tải ZIP & stream `Range 206` | Mặc định trên cả PC và Máy chủ điện thoại (`LANDROP_PORT` cho phép đổi cổng khi test) |
| **`8876`** | `TCP / TLS` | Kênh mã hóa đầu cuối cho app Android ghép đôi qua QR với PC | Tự động bind song song `port + 1` cùng chứng chỉ ECDSA |
| **`38875`** | `UDP` | Quảng bá & dò tìm máy LanDrop đang bật trong cùng dải subnet (`LanDrop-3`) | Hoạt động không cần cấu hình IP thủ công |

<details>
<summary><strong>Cấu trúc mã nguồn dự án (nhấn để mở rộng)</strong></summary>

```text
LanDrop/
├── landrop.py                 # Server chính trên Windows (aiohttp HTTP 8875 + TLS 8876 + UDP 38875)
├── services.py                # Sinh chứng chỉ ECDSA SECP256R1, cấu hình, dọn phần .part > 7 ngày
├── pc.py                      # Hàng đợi chuột phải Windows Explorer -> Send to & mở thư mục nhận
├── desktop.py                 # Biểu tượng khay hệ thống (pystray), kiểm soát single-instance
├── index.html                 # Giao diện Web UI hợp nhất (Sáng/Tối, xem trước media, PIN, cài đặt)
├── ui.js / tools.js           # Điều phối truyền tải chunk, Worker SHA-256, quản lý quyền & clipboard
├── sha256.js                  # Thư viện băm SHA-256 chạy offline trong Web Worker
├── build.ps1                  # Đóng gói PyInstaller LanDrop-Windows.exe kèm APK & sinh SHA256.txt
├── android/
│   ├── build.gradle.kts       # Compose BOM 2026.06.01, Coil 2.7.0, ZXing 3.5.3, GeneratePhoneHostAssetsTask
│   ├── build.ps1              # Build Release R8/Minify + ký APK (v2/v3) xuất vào release/
│   ├── check-qr.py            # Kiểm thử giải mã ZXing QR & xác thực định dạng địa chỉ
│   ├── lib/core-3.5.3.jar     # ZXing Core offline
│   └── src/main/
│       ├── java/.../
│       │   ├── Link.java / Scan.java / Uploader.java / Backup.java / LanValidation.java
│       │   └── host/PhoneHostCore.java      # Pure-Java HTTP Server (chunk 5MB, Range 206, ZIP, lock)
│       └── kotlin/.../
│           ├── Main.kt / LanDropState.kt / MediaLoader.kt
│           ├── host/PhoneHostService.kt / StorageSink.kt
│           └── ui/{theme,components,screens}/  # Material 3 Design System (Android 3.7)
├── release/
│   ├── LanDrop-Windows.exe    # Bản chạy Windows độc lập (không cần cài Python)
│   ├── LanDrop-Android.apk    # Bản cài đặt Android 8.0+ (signed release, ~2.03 MB)
│   ├── Huong-dan.txt          # Tài liệu hướng dẫn nhanh tiếng Việt
│   ├── SHA256.txt             # Mã kiểm tra toàn vẹn các file phát hành
│   └── sha256-license.txt     # Giấy phép thành phần js-sha256
├── docs/
│   ├── screenshots/           # Ảnh giao diện thực tế (PC & Android 3.7)
│   └── superpowers/           # Đặc tả thiết kế & kế hoạch triển khai UI Android 3.7
├── tests_lib/json.jar         # org.json phục vụ biên dịch kiểm thử Java/Android độc lập
└── test_*.py                  # 8 bộ kiểm thử tự động (API, TLS, Phone Host, Folder, Large Folder, ZIP, Retry)
```

</details>

---

## 🔒 Thiết kế bảo mật

LanDrop được thiết kế theo mô hình **LAN-only Zero Trust on untrusted Wi-Fi**:

1. **Chống nghe lén & giả mạo MITM (`TLS + SHA-256 Pinning`):**
   - PC khởi tạo cặp khóa ECDSA `SECP256R1` lưu tại `%LOCALAPPDATA%\LanDrop\v3\identity.pem` (hiệu lực 1.825 ngày).
   - Mã QR kết nối có dạng `http://<IP>:8875/#<invite>.<sha256_fingerprint>`: app Android sử dụng mã băm SHA-256 này để **ghim chặt chứng chỉ máy chủ** (`Link.java` & `MediaLoader.kt`), từ chối mọi chứng chỉ lạ dù tự ký.
2. **Chống dò mã PIN (`Brute-force Lockout`):**
   - Nhập sai mã PIN 6 lần trong vòng 60 giây trên cùng IP nguồn bị khóa tạm bằng `HTTP 429` trên cả PC lẫn `PhoneHostCore`.
3. **Cô lập quyền quản trị & chống leo thang thư mục:**
   - Quản trị phiên trên PC (`host`) chỉ hợp lệ qua loopback nội bộ; trên điện thoại điều khiển qua màn hình app gốc.
   - Mọi tên tệp và đường dẫn thư mục đều đi qua bộ lọc chống Path Traversal (`LanValidation.java` / `clean()`), chặn tên thiết bị dành riêng trên Windows (`CON`, `PRN`, `AUX`, `NUL`, `COM*`, `LPT*`).
   - Vé truy cập Thư mục chung hết hạn sau `15 phút` (`LIBRARY_TICKET_TTL_MS`), vé tải ZIP hết hạn sau `10 phút` (`ZIP_TTL_MS`); tệp xem trước inline ép `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, `X-Frame-Options: DENY` và CSP thu hẹp.
4. **Tính toàn vẹn dữ liệu:**
   - Truyền nhị phân từng phân mảnh (`MAX_CHUNK_BYTES = 5 MB`) kèm kiểm tra checksum `SHA-256`; các bản ghi `.part` dang dở tự động được dọn sau `7 ngày`.

---

## 🚀 Tải về & Sử dụng nhanh

### 1. Trên Windows PC
1. Tải [`LanDrop-Windows.exe`](https://github.com/hien10122005/LanDrop/releases/download/v3.7/LanDrop-Windows.exe) từ trang Releases (không cần cài Python).
2. Khởi chạy file `.exe` — trình duyệt sẽ tự mở bảng điều khiển kèm **mã QR TLS**, **PIN 6 số** và nút **Tải ứng dụng Android** để cài thẳng xuống điện thoại qua Wi-Fi.
3. Đóng cửa sổ trình duyệt để app chạy ẩn ở khay hệ thống; chọn **Thoát LanDrop** ở khay hệ thống hoặc trong *Cài đặt* khi muốn dừng hoàn toàn.

### 2. Trên Android (`8.0+`)
- **Kết nối tới PC / Điện thoại khác:** Mở tab **Kết nối** → chạm nút **Quét mã QR** ở giữa thanh điều hướng (hoặc chọn máy vừa dò thấy trên Radar LAN và nhập 6 số PIN).
- **Biến điện thoại thành Máy chủ (không cần PC):** Mở tab **Máy chủ** → chạm **Bật Máy chủ** (qua Wi-Fi hoặc Điểm phát Wi-Fi cá nhân) → các thiết bị khác quét QR hoặc mở `http://<IP>:8875` để truyền hai chiều, duyệt **Thư mục chung** hoặc quét nút **Chia sẻ APK** để nhận app cài trực tiếp.
- **Thư mục lưu mặc định:** Tải trực tiếp vào `Download/LanDrop` (có thể đổi qua SAF trong tab **Cài đặt**).

### Kiểm tra toàn vẹn bản phát hành (PowerShell)

```powershell
Get-FileHash .\LanDrop-Windows.exe, .\LanDrop-Android.apk -Algorithm SHA256
# Đối chiếu kết quả với nội dung trong release/SHA256.txt
```

---

## 🛠 Dành cho nhà phát triển

### Yêu cầu môi trường
- **Python:** `3.14+` (cài phụ thuộc trong [`requirements.txt`](requirements.txt); khuyến nghị dùng môi trường ảo `.venv`)
- **Java & Android SDK:** JDK `21` (hoặc `26`), Android SDK Platform `36.1` & Build-Tools `36.1.0`
- **Kiểm thử trình duyệt E2E (tùy chọn):** Python có gói `playwright` (Chromium + WebKit) và `opencv-python`

### Cài đặt phụ thuộc & Đóng gói

```powershell
# 1. Cài đặt thư viện Python
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt

# 2. Biên dịch & ký APK Android 3.7 (khóa ký ngoài repo tại %LOCALAPPDATA%\LanDrop\signing)
powershell -ExecutionPolicy Bypass -File .\android\build.ps1

# 3. Đóng gói LanDrop-Windows.exe (nhúng sẵn Web UI + APK 3.7) và cập nhật release\SHA256.txt
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

> [!NOTE]
> Task `generatePhoneHostAssets` trong [`android/build.gradle.kts`](android/build.gradle.kts) tự động hợp nhất `index.html`, `ui.js`, `tools.js` và `sha256.js` thành `web_host.html` + `hash.js` trong APK mỗi khi build Android — không cần đồng bộ tay giữa Web PC và Web nhúng trên điện thoại.

### Bộ kiểm thử tự động (8 suites)

Đảm bảo cổng `8875` / `8876` đang trống trước khi chạy tuần tự các bài kiểm thử:

| Lệnh kiểm thử | Phạm vi xác minh |
| :--- | :--- |
| `python test_v3.py release\LanDrop-Windows.exe` | Giao thức HTTP/TLS, chứng chỉ, thu hồi tệp, auto-backup, cô lập đa người nhận, truyền tiếp `.part` |
| `python test_phone_to_phone.py` | Giao tiếp trực tiếp Android ↔ `PhoneHostCore` (QR, brute-force lockout, retry/resume, folder ZIP) |
| `python test_phone_server_e2e.py` | E2E `PhoneHostCore` + Web UI + Worker SHA-256 + Range `206` + Kick trên Chromium & WebKit |
| `python test_android_client.py release\LanDrop-Windows.exe` | Kiểm thử `Link.java` (TLS pinning, HTTP PIN, đẩy file 0-byte & thư mục, hủy giữa chừng) |
| `python test_folder.py release\LanDrop-Windows.exe` | Kéo thả thư mục, xem trước media, tải APK qua QR, giao diện WebKit trên iPhone |
| `python test_large_folder.py release\LanDrop-Windows.exe` | Truyền tải 583 tệp / 10 thư mục con, phân trang, tìm kiếm, hàng đợi giả lập 115k tệp |
| `python test_retry_zip.py release\LanDrop-Windows.exe` | Truyền song song Range/HEAD/GET, retry và đóng gói ZIP 1.299 tệp |
| `python android\check-qr.py` | Kiểm định tạo & giải mã ZXing QR và bộ kiểm tra địa chỉ mạng Android |

---

<div align="center">
  <sub>Lưu trữ cấu hình cục bộ PC tại <code>%LOCALAPPDATA%\LanDrop\v3</code> · Tài liệu hướng dẫn tại <a href="release/Huong-dan.txt"><code>release/Huong-dan.txt</code></a></sub>
</div>
