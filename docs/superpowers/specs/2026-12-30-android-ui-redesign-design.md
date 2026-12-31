# LanDrop Android 3.7 UI Redesign — Design Specification

- **Date:** 2026-12-30
- **Scope:** Android native app (`android/`) only. PC Python host (`landrop.py`, `desktop.py`, `services.py`), Web UI (`index.html`, `ui.js`, `tools.js`), and wire protocol remain unchanged.
- **Target Aesthetic:** Reference style supplied by the user — electric violet-purple gradients, soft lavender-white canvas, pure white floating bento/list cards with crisp hairlines, sky-blue circular primary row actions, warm amber micro-badges, playful flat geometric vector illustrations, and a raised central quick-scan circle in the bottom navigation bar — adapted strictly to native **Android Jetpack Compose & Material 3**.

---

## 1. Goals, Non-Goals, and Anti-Goals

### Goals
- Replace the plain form-like Android Material layout with a distinctive, cohesive commercial visual identity across `Main.kt`, `Theme.kt`, `Components.kt`, `ConnectScreen.kt`, `ServerScreen.kt`, `FilesScreen.kt`, `SettingsScreen.kt`, and `Sheets.kt`.
- Support **100% offline LAN operation** (all fonts, icons, illustrations, and image loaders bundled directly inside the APK; zero runtime internet dependency; final signed APK kept compact << 200 MB).
- Render **real media thumbnails** for image files (both local `content://` / `File` on Phone Host and remote HTTP/pinned-HTTPS files from PC Server) plus an in-app fullscreen image preview lightbox.
- Upgrade discovery and pairing with a live **LAN radar visualization**, device cards, and a **6-cell OTP PIN input** (`OtpPinRow`).
- Re-balance `ServerScreen` so **`Thiết bị đã kết nối`** appears visibly above the fold when hosting is ON.
- Preserve every existing controller action, Intent flow (`ACTION_SEND`, SAF pickers, `CreateDocument`), accessibility contract (`>= 48.dp` touch targets, TalkBack labels, `liveRegion`, `Reduce Motion`, scalable `sp`), and designed Dark Mode.

### Non-Goals
- Do not modify Web UI (`index.html`, `ui.js`, `tools.js`), Python desktop/server files, or network endpoints.
- Do not introduce iOS patterns (no fake home indicator bars, Cupertino toggles, or iOS back chevrons).

### Anti-Goals
- Never break `Link.java` SHA-256 certificate pinning when loading remote thumbnails via Coil.
- Never hardcode raw per-screen light hex values that wash out in Dark Mode or clip under 200% font scaling.

---

## 2. Approaches Considered & Selected Architecture

| Option | Summary | Tradeoff | Decision |
| :--- | :--- | :--- | :--- |
| **A. Native Compose M3 + Extended Violet/Sky Tokens + Coil 2.7.0 + R8-Shrunk Material Icons + Bundled Google Fonts + Compose `Canvas` Vector Art** | Pure Compose UI using `MaterialTheme` + `LocalLanColors`, bundled `.ttf` fonts (`Plus Jakarta Sans` + `JetBrains Mono`), `coil-compose:2.7.0` with custom pinned TLS bridge, `material-icons-extended` trimmed by R8, and theme-reactive `Canvas` illustrations. | Slightly larger APK (~3–5 MB vs 1.6 MB), tiny Compose `Canvas` code for illustrations. | **Selected** — crisp native performance, full Dark Mode parity, TLS-safe image thumbnails, offline fonts, zero WebView/Lottie color conflicts. |
| B. Lottie JSON vector animations + third-party glass kits | External Lottie assets & blur wrappers. | Static Lottie JSON fills clash with Light/Dark themes and dynamic tokens; blur kits add GPU/API-level issues on older Android 8+. | Rejected |
| C. Hybrid WebView UI | Reuse Web HTML inside Android `WebView`. | Loses native Android feel, ripple, TalkBack, edge-to-edge responsiveness, and offline asset agility. | Rejected |

---

## 3. Libraries & Offline Resources (`android/build.gradle.kts` & `res/`)

1. **Dependencies added to `android/build.gradle.kts`:**
   - `implementation("io.coil-kt:coil-compose:2.7.0")` — async image decoding, memory/disk cache, rounded thumbnails, and full-screen lightbox loading. Pulls OkHttp cleanly.
   - `implementation("androidx.compose.material:material-icons-extended")` — consistent outlined/rounded vector glyphs matching the target UI (`isMinifyEnabled = true` + `isShrinkResources = true` strips unused icons).
2. **Bundled Offline Fonts (`android/src/main/res/font/`):**
   - `plus_jakarta_regular.ttf`, `plus_jakarta_medium.ttf`, `plus_jakarta_semibold.ttf`, `plus_jakarta_bold.ttf` (Google Fonts OFL)
   - `jetbrains_mono_regular.ttf`, `jetbrains_mono_semibold.ttf` (Google Fonts OFL)
   - Exposed via `LanFonts.Display` (`PlusJakartaFontFamily`) and `LanFonts.Mono` (`JetBrainsMonoFamily`).
- **Window Startup Background (`res/values/themes.xml`, `res/values-night/themes.xml`):** Update `landrop_bg` from green `#F4F6F4` / `#0E1512` to `#F5F6FC` / `#0D0C18` so cold launch matches Compose canvas with zero flash.
- **Version Sync (`3.7`, `30700`):** Update Android `versionCode = 30700`, `versionName = "3.7"` across `android/build.gradle.kts`, `Main.kt`, `PhoneHostService.kt`, `StorageSink.kt`, `PhoneHostCore.java`, `README.md`, and `release/Huong-dan.txt`.

### TLS-Safe Media Loader (`MediaLoader` + Session Privacy)
- Exposes `controller.buildCoilImageLoader(context)`:
  - Loads local `content://` / `file://` URIs natively on Phone Host (`isLocalHostItem`).
  - Attaches an OkHttp client with `Link`'s exact SHA-256 `SSLSocketFactory` + `HostnameVerifier` + `X-Lan: <key>` header for remote HTTP/pinned-HTTPS (`/get/<id>?inline=1`) thumbnails (`1..15_728_640` bytes; larger images & videos show category vector icons).
  - Sets `respectCacheHeaders(false)` during the active session (`cacheDir/media_cache`), wiping both memory and disk cache in `disconnectClient()`, on `pair()` reset, and on `destroy()` so revoked files never linger after disconnect.

---

## 4. Visual Token System (`Theme.kt`)

`LanDropTheme` provides standard M3 `MaterialTheme.colorScheme` plus a `CompositionLocalOf` (`LocalLanPalette`) for brand gradients and secondary semantic accents so components never hardcode raw hex strings:

| Role | Light Value | Dark Value | Usage |
| :--- | :--- | :--- | :--- |
| `background` / canvas | `#F5F6FC` | `#0D0C18` | App canvas (soft lavender mist / cosmic obsidian) |
| `surfaceContainerLowest` | `#FFFFFF` | `#161528` | Floating cards, Bento tiles, OTP cells, search pill |
| `surfaceContainerLow` | `#EEF0FA` | `#1E1C34` | Secondary subtle wells & inactive chips |
| `outlineVariant` | `#E3E6F4` | `#2B2848` | `1.dp` crisp hairline borders (especially crucial in Dark Mode) |
| `primary` | `#6C47FF` | `#917BFF` | Primary brand violet & focus ring |
| `heroGradientStart` -> `End` | `#6641FF` -> `#9B6EFF` | `#4F2EDB` -> `#7858FA` | Hero banners, active host command card, primary CTA pill, center QR FAB |
| `skyAccent` / `skySoft` | `#25B0FF` / `#E5F5FF` | `#4DC3FF` / `#132B3D` | Circular row action buttons (`+`, Download, Open, Copy), discovery highlight |
| `amberAccent` / `amberSoft` | `#FF9F43` / `#FFF3E2` | `#FFB35C` / `#332512` | Filter/ZIP badge button, trust/status highlight |
| `emeraldOk` / `emeraldSoft` | `#16A34A` / `#E7F9EE` | `#34D399` / `#113122` | Connected / live status dot & checkmark |
| `error` / `errorContainer` | `#E11D48` / `#FFE4E9` | `#FB7185` / `#4A1424` | Stop server pill, destructive confirm actions |
| `snackbar` / action | `#1F1D36` / `#4DC3FF` | `#24223D` / `#4DC3FF` | High-contrast branded action (`Mở`) replacing M3 purple-pink leak |

- `dynamicColor` default remains `false` so the custom violet/sky identity stays intact unless enabled by the user in Settings.
- All text/icon pairs maintain `>= 4.5:1` contrast (normal text) and `>= 3.0:1` (large/non-text UI) in both Light and Dark themes.
- `Shapes`: `medium = 14.dp`, `large = 20.dp`, `extraLarge = 24.dp`.

---

## 5. Screen & Component Architecture

### 5.1 App Chrome (`Main.kt`)
- **Top Bar:** Compact edge-to-edge header (`surface` transparent/matching canvas) showing:
  - Left: Custom `28.dp` rounded-squircle LanDrop vector emblem (violet gradient background + crisp white geometric transfer paper-plane/arrow mark) + `"LanDrop"` bold title.
  - Right: Compact **Status Pill** (`"Sẵn sàng"`, `"Đã nối • <name>"`, or `"Máy chủ <pin>"`) with `8.dp` live colored dot and `JetBrains Mono` PIN/port hint — concise so it never truncates into `"Android SDK bu..."`.
- **Bottom Navigation Bar (`!isWide`):**
  - Clean curved floating bottom bar (`NavigationBar` style container with `1.dp` top hairline, `navigationBarsPadding`, minimum `68.dp` bar height).
  - 4 destinations arranged evenly (`Kết nối`, `Máy chủ`, `Tệp tin` with badge, `Cài đặt`), split **2 left + center raised Quick QR button + 2 right**:
    - Center button: `54.dp` circle (within `>=48.dp` accessible container), violet gradient fill, `4.dp` white/canvas halo border, subtle shadow, camera/QR icon, `contentDescription = "Quét mã QR"`.
    - **Session-safe behavior when `state.isConnected == true`:** If `state.uploadQueue != null`, blocks scan with snackbar `"Đang đẩy file — hủy hoặc chờ hoàn tất trước khi quét thiết bị mới"` and jumps to `NavTab.CONNECT`. If connected & idle, opens a confirmation dialog (`"Ngắt kết nối hiện tại để quét mã mới?"` -> confirms atomic `disconnectClient()` + opens scanner + switches to `NavTab.CONNECT`). Furthermore, `LanDropController.pair()` atomically resets stale `uploadQueue`, `recipients`, `multiRecipientIds`, modal sheets, incompatible `backupEnabled` trust, and remote media cache before pairing.
  - Wide layout (`isWide` >= `600.dp`): Keeps `NavigationRail` with top QR Scan FAB (`FloatingActionButton` in violet gradient, same safe guard).
- **Snackbars & Back Navigation:**
  - `SnackbarHost` renders styled Snackbar (`containerColor`, `actionContentColor = skyAccent`), honoring all `controller.snackbars` actions (`"Mở"`).
  - `BackHandler` places `previewItem != null` at highest priority so Android Back closes the in-app image lightbox before modals or tab switching. (`Main.kt` holds `previewItem: TransferItem?` centrally so all 3 transfer lists share one lightbox).

### 5.2 Shared Components (`Components.kt`)
1. **`LanIllustrationCard` / Compose `Canvas` Art (`Illustrations.kt`):**
   - `ConnectHeroArtwork`: Laptop & Phone stylized silhouettes connected by curved dashed violet/sky data arc + floating file mini-badges + soft radial glow dots.
   - `RadarDiscoveryCanvas`: Animated 3-ring concentric radar pulse (`animateFloat` / static clean rings when `isReduceMotionEnabled`) around a center phone node while `state.isDiscovering` is active.
   - `ServerOfflineArtwork`: Stylized phone silhouette broadcasting clean Wi-Fi dome arcs with floating sky-blue/amber file bubbles.
   - `EmptyFilesArtwork`: Stacked soft cards illustration for empty states.
2. **`GradientPillButton`:** Full-pill button with horizontal violet gradient background, bold white label, and right-aligned `28.dp` white circular badge carrying a violet arrow/icon (inspired by reference `"Start Learning >"` button; disabled state smoothly desaturates cleanly).
3. **`OtpPinRow` (6-Cell PIN Input):**
   - 6 crisp square/rounded cells (`48.dp` height, `surfaceContainerLowest`, `1.5.dp` `primary` border on active cell, `JetBrains Mono` bold `20.sp` digits) backed by a transparent `BasicTextField` so system clipboard paste (`"123456"`), IME Done submission, hardware keyboard input, and TalkBack (`"Mã PIN 6 số"`) work seamlessly with zero focus-jumping bugs.
4. **`BentoActionTile`:** 2-column compact white card (`20.dp` corner, `1.dp` border, clickable >= `48.dp` min height) with soft tinted icon square top-left, crisp title + 1-line micro caption bottom-left, and `30.dp` **sky-blue circular `+` / arrow badge** bottom-right (matching reference phone #3/#4 grid cards!).
5. **`MediaTransferCard` (replaces `CompactTransferRow` across `FilesScreen`, `ConnectScreen` Recent, `ServerScreen` Recent):**
   - White card (`20.dp` radius, `1.dp` border) inside padded list with `10.dp` vertical spacing (replacing flat divider rows!).
   - Left (`52.dp` rounded `14.dp`): For image extensions (`png`, `jpg`, `jpeg`, `webp`, `gif`, `bmp`) when `isLocalHostItem` OR remote `size in 1..15_728_640`, loads `ContentScale.Crop` thumbnail via `Coil` (`LocalImageLoader` with TLS trust); otherwise renders a color-coded soft icon box (violet for folder, sky-blue for video/docs/archive, amber for text note).
   - Center: Title (`maxLines = 2`, `TextOverflow.Ellipsis`), plus **metadata line with size/type FIRST** in `JetBrains Mono` (`180 B · Từ Laptop-Windows`, `Văn bản · Từ Hien`, `3 file · 1.2 MB · Đến Mọi máy`, `maxLines = 2`).
   - **Tap separation:**
     - **Row / thumbnail tap (`onRowClick`):** On previewable images (`isLocalHostItem` or remote `size in 1..26_214_400`), opens `ImagePreviewDialog`; on non-image items, runs `onPrimaryAction`.
     - **Trailing sky-blue circular button (`onPrimaryAction`):** Always keeps 1-tap direct action (`Tải <name>` for remote items -> saves to `Download/LanDrop`; `Mở <name>` for local Phone Host items -> external viewer; `Sao chép văn bản` for text). Visual `38.dp` circle inside `48.dp` minimum touch target, plus `⋮` overflow `IconButton` (`48.dp`) with full menu actions (`Mở file`, `Tải vào Download`, `Lưu vào vị trí khác…`, `Xem từng file trong thư mục`, `Tải gói ZIP`, `Sao chép`, `Mở liên kết`, `Thu hồi`).

### 5.3 Tab Screens
1. **`ConnectScreen.kt`:**
   - *Pending Share Banner:* Styled amber-tinted notification card when Android received external share intent.
   - *Disconnected:*
     - **Violet Gradient Hero Card:** `ConnectHeroArtwork` + concise title `"Truyền tức thì qua Wi-Fi"` + 1-line TLS/Hotspot subtitle + `GradientPillButton("Quét mã QR")`.
     - **Thiết bị cùng mạng Card:** Header + `"Tìm lại"` chip; `RadarDiscoveryCanvas` when scanning; `PeerDiscoveryCard` rows (OS icon + IP in `JetBrains Mono` + sky-blue circular connect icon) or concise empty prompt.
     - **Manual PIN Card:** Clean IP input (`JetBrains Mono`) + **`OtpPinRow`** (6 cells!) + full-width `"Kết nối bằng PIN"` button + inline `errorContainer` banner when error occurs.
     - **Server Switch Tile:** Compact white row `"Đặt máy này làm Máy chủ LanDrop"` -> jumps to Server tab.
   - *Connected:*
     - **Violet Gradient Connected Peer Card:** Device badge (PC/Phone), `hostDisplayName`, live status in `JetBrains Mono` (`IP:Port · TLS/HTTP`), and crisp white/translucent `"Ngắt"` pill button (`48.dp`).
     - **2×2 Bento Quick-Send Grid (`Gửi tới <target>`):** Header with recipient picker pill + `"Nhiều máy"` button, followed by 2×2 `BentoActionTile` grid (`Chọn file`, `Thư mục`, `Văn bản`, `Dán nhanh`), plus optional `"Thư mục chung"` & `"Sao lưu ảnh"` Bento shortcuts when supported by host!
     - **`UploadQueueBanner`:** Gradient progress bar + file counter + cancel button.
     - **`Hoạt động gần đây`:** Last 6 `MediaTransferCard` items + `"Xem tất cả"` link to `Tệp tin`.
2. **`ServerScreen.kt`:**
   - *Server OFF:* Engaging **Violet Gradient + Illustration Hero Card** (`ServerOfflineArtwork`, concise copy, `GradientPillButton("Bật Máy chủ")`), followed by `Thư mục chung trên điện thoại` (`Tắt / Chỉ xem / Cho tải lên` + `Chọn thư mục`) and `Nơi lưu mặc định` (`Download/LanDrop` + `Đổi`).
   - *Server ON (Connected Devices Visible Above the Fold!):*
     - **Compact Violet Gradient Command Card:**
       - Header row: `"Máy chủ đang bật"` + live client badge (`0 nối` or `N thiết bị`) + `Tạo mã mới` icon + high-contrast error-tonal `"Tắt"` pill.
       - Split body: Left crisp white rounded QR card (`112.dp`, tappable to zoom); Right column holds large spaced **`JetBrains Mono` PIN pill** (`tap to copy`), compact **`http://IP:8875` copy chip**, and horizontal scrollable/flow **Network Interface chips** (`✓ Wi-Fi (IP)`, `Hotspot`, etc.) + compact 2-button toolbar (`Phóng to QR`, `Chia sẻ APK`).
     - **Connected Clients Section (`Thiết bị đã kết nối (N)` — visibly immediately below Command Card!):**
       - Styled after reference `Invite friends` cards: white card rows with left circular initial/device avatar, client name + `IP · Kho chung: <mode>`, right sky-blue circular `Quyền` icon/chip + clean `×` kick button. Shows friendly compact waiting hint when `0`.
     - **`Gửi từ Máy chủ` 2×2 Bento Grid:** Recipient selector + 2×2 `BentoActionTile` (`Chọn file`, `Thư mục`, `Văn bản`, `Dán nhanh`).
     - **Host Storage & Library:** `Thư mục chung` card + `Nơi lưu mặc định` card + recent host transfers preview (`MediaTransferCard`).
3. **`FilesScreen.kt`:**
   - Top source switcher (`Phiên kết nối` / `Máy chủ này`) when both active.
   - Rounded white **Search Pill** (`52.dp` height, shadow subtle, search icon, clear `×`) + right-side **Amber/Sky Square Action Button** (`Tải ZIP tất cả` when `downloadableRemoteCount > 1`).
   - Clean custom pill filter strip (`Tất cả (N)`, `Nhận (N)`, `Gửi (N)` with active violet fill + white bold label).
   - `LazyColumn` of **`MediaTransferCard`** items (with **real Coil thumbnails** + no truncation!). Tapping an image item opens the **In-App Image Lightbox (`ImagePreviewDialog`)** if previewable (with actions `Mở ngoài`, `Lưu vào máy`, `Đóng`), keeping non-image behavior intact (`Mở file` / `Tải vào Download`).
   - Empty states use `EmptyFilesArtwork` + primary CTA.
4. **`SettingsScreen.kt`:**
   - White cards (`20.dp` radius, `1.dp` border):
     - `Định danh & lưu trữ`: Device name input + save CTA; Default save folder (`Download/LanDrop`) + `Chọn` / `Mặc định`.
     - `Giao diện & Màu sắc`: `Hệ thống / Sáng / Tối` pill selector + `"Màu theo hình nền (Android 12+)"` switch (clarifying violet/sky brand vs wallpaper dynamic colors).
     - `Sao lưu ảnh & video về PC`: Status card + `"Chỉ sao lưu khi đang sạc"` switch + `"Chọn thư mục"` / `"Chạy ngay"` / `"Tắt"` actions.
     - `Mạng & Hệ thống`: Monospace IP list, ports (`8875 / 8876 / UDP 38875`), app version badge, `"Kiểm tra"` refresh button.
5. **`Sheets.kt`:**
   - Restyle all dialogs & sheets (`SendTextDialog`, `MultiRecipientSheet`, `SharedFolderSheet`, `FolderChildrenSheet`, `QrDialogs`, `ConfirmDialogs`) with matching rounded white/obsidian surfaces, `1.dp` hairlines, sky-blue circular download/action buttons, and `JetBrains Mono` readouts. (`SharedFolderSheet` and `FolderChildrenSheet` keep clean 1-tap download/open without nested lightbox-over-sheet overlays.)
   - Add **`ImagePreviewDialog`** (fullscreen dark scrim, pinch/zoom or clear framed `Coil` preview with pinned TLS / local file support, top filename + size bar):
     - On **remote** images (`!item.isLocalHostItem`): actions are `"Tải vào Download"` (`downloadItemDirect` + dismiss) and `"Lưu vào vị trí khác…"` (`requestSaveAs` + dismiss).
     - On **local** Phone Host images (`item.isLocalHostItem`): actions are `"Mở bằng app khác"` (`onOpenLocalStored` + dismiss) and `"Lưu bản sao"` (`downloadItemDirect` + dismiss).

---

## 6. Verification Plan
1. **Build & Signing:** `.\android\build.ps1` (`assembleRelease`, R8 minify + resource shrink, `zipalign`, `apksigner verify`), ensuring APK remains compact (target `< 10 MB`, strict limit `< 200 MB`). Sync `.\build.ps1` (`LanDrop-Windows.exe` embeds APK + `SHA256.txt`).
2. **Real Android 15 Emulator (`LanDrop_Light`, `emulator-5554`) End-to-End Test:**
   - Bidirectional transfers (Client -> PC `192.168.1.176:8875` AND Phone Server -> Windows Client via `adb forward tcp:8875 tcp:8875`).
   - Verify real `.png` image thumbnails render in `Tệp tin` + Lightbox preview opens cleanly + 6-cell `OtpPinRow` accepts PIN input + `Thiết bị đã kết nối` sits above the fold on `Máy chủ`.
   - Zero `AndroidRuntime:E` / `LanDrop:E` crash entries in `logcat`.
3. **Visual QA & Accessibility Audit:**
   - Capture updated screenshots in `E:\DuAn\Toll\Anh` (`13`..`22+`, replacing older `13`–`21` Android screenshots cleanly per `AGENTS.md`), covering Light mode, Dark mode, Connected state, Server ON above-the-fold clients, Files with thumbnails, Lightbox image preview, QR dialog, and Settings.
   - Verify `200% font scale` (`font_scale 2.0`), `Reduced Motion`, `>= 48.dp` touch targets, and Light/Dark contrast via fresh visual review subagent.
4. **Full Regression Suite:** Re-run all 8 Python/Android regression tests (`test_phone_server_e2e.py`, `test_phone_to_phone.py`, `test_v3.py`, `test_android_client.py`, `test_folder.py`, `test_large_folder.py`, `test_retry_zip.py`, `android\check-qr.py`).
