# LanDrop Android 3.7 UI Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Redesign the Android app (`android/`) to version `3.7` (`30700`) with a cohesive Violet-Lavender + Sky-Blue + White Bento card aesthetic matching the user's reference style, complete with offline bundled fonts, Coil image thumbnails + TLS-pinned preview lightbox, custom Compose Canvas illustrations, 6-cell OTP PIN input, and above-the-fold connected devices on `ServerScreen`.

**Architecture:** Modular Jetpack Compose UI layered cleanly on top of `LanDropController` and `PhoneHostCore`. Add `coil-compose:2.7.0` and `material-icons-extended` (trimmed via R8), bundle `Plus Jakarta Sans` + `JetBrains Mono` variable `.ttf` fonts under `res/font/`, add `LanPalette` extended tokens in `Theme.kt`, separate `Illustrations.kt` and `MediaLoader.kt` from `Components.kt` and `LanDropState.kt`, and update `Main.kt` + 4 tab screens + `Sheets.kt`.

**Tech Stack:** Kotlin 2.3.21, Jetpack Compose BOM `2026.06.01`, Material 3, `io.coil-kt:coil-compose:2.7.0`, `material-icons-extended`, Android Gradle Plugin 9.1.1, R8 minify/resource shrink, Android API 26–36.

**Spec:** [2026-12-30-android-ui-redesign-design.md](../specs/2026-12-30-android-ui-redesign-design.md)

## Global Constraints
- Scope: Only `android/` (plus `README.md` / `release/Huong-dan.txt` version sync and `build.ps1` EXE packaging). Do NOT modify `index.html`, `ui.js`, `tools.js`, `landrop.py`, or wire protocol.
- Offline operation: Fonts, icons, illustrations, and Coil decoders run 100% offline with zero internet fetches.
- Size ceiling: Signed release APK stays compact (`<< 200 MB`, target `< 10 MB`).
- Native Android discipline: Edge-to-edge (`WindowInsets.safeDrawing`, `imePadding`), native Back (`BackHandler`), `>= 48.dp` touch targets, TalkBack semantics, `Reduce Motion` respect, scalable `sp`, and dedicated Light (`#F5F6FC`) + Dark (`#0D0C18`) palettes (`>= 4.5:1` text contrast).
- Version consistency: `3.7` (`versionCode = 30700`) across `android/build.gradle.kts`, `Main.kt`, `PhoneHostService.kt`, `StorageSink.kt`, `PhoneHostCore.java`, `README.md`, `release/Huong-dan.txt`.

## Review Focus
1. **Remote thumbnail privacy & `Cache-Control: no-store`:** Remote `/get/<id>?inline=1` returns `no-store` and self-signed HTTPS (`8876`); Coil must respect pinned SHA-256 certificates, cache only up to `15 MB` images per session in `cacheDir/media_cache`, and purge memory + disk cache on disconnect/destroy.
2. **Center QR Quick-Scan FAB while connected or uploading:** Tapping the persistent center QR button when `isConnected == true` or `uploadQueue != null` must never corrupt active transfers or route queued files to a new peer; requires guard + disconnect confirmation and atomic cleanup in `pair()`.
3. **6-cell `OtpPinRow` paste & hardware/soft backspace behavior:** Pasting a 6-digit PIN from clipboard or typing/backspacing on emulator/hardware keyboards must update `state.pinInput` cleanly without dropped digits or focus jumps.
4. **Above-the-fold `Thiết bị đã kết nối` on `ServerScreen` (`1080x2400` at 100% & 200% font scale):** Compact gradient Hero Command Card keeps QR, PIN, URL, network chips, and `Thiết bị đã kết nối` visible without vertical crowding or clipped badges.
5. **1-tap direct download/open vs lightbox preview split:** Tapping the row/thumbnail of previewable images opens `ImagePreviewDialog`; tapping the trailing sky-blue circular button preserves instant 1-tap `Download/LanDrop` save (remote) or external viewer open (local) without regression.

---

### Task 1: Dependencies, Variable Fonts, Brand Palette & Theme Foundations

**Files:**
- Download: `android/src/main/res/font/plus_jakarta_sans.ttf`, `android/src/main/res/font/jetbrains_mono.ttf`
- Modify: `android/build.gradle.kts`, `android/proguard-rules.pro`, `android/src/main/res/values/themes.xml`, `android/src/main/res/values-night/themes.xml`, `android/src/main/kotlin/vn/landroplocal/transfer/ui/theme/Theme.kt`

**Interfaces:**
- Produces:
  - `LanFonts.Display: FontFamily` and `LanFonts.Mono: FontFamily`
  - `data class LanPalette(val heroStart: Color, val heroEnd: Color, val onHero: Color, val skyAccent: Color, val onSkyAccent: Color, val skySoft: Color, val amberAccent: Color, val amberSoft: Color, val emeraldOk: Color, val emeraldSoft: Color, val cardBorder: Color, val snackbarBg: Color, val snackbarAction: Color)` + `val LocalLanPalette` + `val LanTheme.palette` helper

- [ ] **Step 1: Download Google Fonts variable TTFs into `android/src/main/res/font/`**
  - Download `PlusJakartaSans[wght].ttf` -> `plus_jakarta_sans.ttf` and `JetBrainsMono[wght].ttf` -> `jetbrains_mono.ttf` via `curl.exe -fSL`. Verify non-zero TTF headers (`0x00 0x01 0x00 0x00`).
- [ ] **Step 2: Add `coil-compose:2.7.0` and `material-icons-extended` to `android/build.gradle.kts`, bump version to `3.7` / `30700`**, and update `GeneratePhoneHostAssetsTask` replacement from `"3.6"` to `"3.7"`; add `-dontwarn okio.**` / OkHttp keep rules if R8 needs them in `proguard-rules.pro`.
- [ ] **Step 3: Update `values/themes.xml` (`#F5F6FC`) and `values-night/themes.xml` (`#0D0C18`)** window backgrounds.
- [ ] **Step 4: Rewrite `Theme.kt`** defining `LanFonts` (`FontVariation.weight(400..700)`), `LightColors`, `DarkColors`, `LanPalette` (`LocalLanPalette`), updated `LanDropShapes`, and `LanDropTypography`.
- [ ] **Step 5: Verify Gradle release compile (`gradle compileReleaseKotlin`)** passes with exit code `0`.

---

### Task 2: TLS-Safe Coil `MediaLoader` & Controller Session Safety

**Files:**
- Create: `android/src/main/kotlin/vn/landroplocal/transfer/MediaLoader.kt`
- Modify: `android/src/main/kotlin/vn/landroplocal/transfer/LanDropState.kt`, `android/src/main/java/vn/landroplocal/transfer/host/PhoneHostCore.java`, `android/src/main/kotlin/vn/landroplocal/transfer/host/PhoneHostService.kt`, `android/src/main/kotlin/vn/landroplocal/transfer/host/StorageSink.kt`

**Interfaces:**
- Produces:
  - `object MediaPreviewHelper`:
    - `fun isImageName(name: String): Boolean`
    - `fun isVideoName(name: String): Boolean`
    - `fun isPreviewableThumbnail(item: TransferItem): Boolean` (`isImageName` && (`isLocalHostItem` || `size in 1..15_728_640L`))
    - `fun isPreviewableLightbox(item: TransferItem): Boolean` (`isImageName` && (`isLocalHostItem` || `size in 1..26_214_400L`))
    - `fun buildImageLoader(context: Context, base: String, key: String, pin: String): ImageLoader`
    - `fun clearSessionCache(loader: ImageLoader)`
  - On `LanDropController`:
    - `val mediaCredentials: Triple<String, String, String>` (current `base`, `key`, `fingerprint` + triggers cache reset on `disconnectClient()` / `pair()` / `destroy()`)
    - `fun resolveThumbnailModel(item: TransferItem): Any?` (returns local `File`/`Uri` for `isLocalHostItem` or `"$base/get/${item.id}?inline=1"` when `base.isNotEmpty()`)
    - `fun disconnectAndPrepareRescan()` + atomic reset inside `pair()` canceling `uploadQueue` and resetting `recipients`, `multiRecipientIds`, modal states, and `backupEnabled` trust before starting new session.
  - Version `"3.7"` aligned in `PhoneHostCore.java`, `PhoneHostService.kt`, `StorageSink.kt`.

- [ ] **Step 1: Implement `MediaLoader.kt`** with TLS-pinned `OkHttpClient` reusing `Link`'s `X509TrustManager` + `hostnameVerifier`, `X-Lan` header interceptor, `respectCacheHeaders(false)`, and `cacheDir/media_cache` (max 32 MB).
- [ ] **Step 2: Harden `LanDropController.pair()`, `disconnectClient()`, and `destroy()` in `LanDropState.kt`**, expose `resolveThumbnailModel(item)` and session credentials snapshot (`mediaSessionKey`) + update `HostSharedMode` / host version strings to `3.7`.
- [ ] **Step 3: Sync version string `"3.7"` in `PhoneHostCore.java`, `PhoneHostService.kt`, `StorageSink.kt`.**
- [ ] **Step 4: Run `gradle compileReleaseKotlin` and `python test_phone_to_phone.py` + `python test_android_client.py`** -> verify exit `0`.

---

### Task 3: Custom Canvas Vector Illustrations & Core Styled Components

**Files:**
- Create: `android/src/main/kotlin/vn/landroplocal/transfer/ui/components/Illustrations.kt`
- Modify: `android/src/main/kotlin/vn/landroplocal/transfer/ui/components/Components.kt`

**Interfaces:**
- Produces in `Illustrations.kt`:
  - `LanBrandLogo(modifier: Modifier)` (`28.dp` violet gradient squircle mark)
  - `ConnectHeroArtwork(modifier: Modifier)` (stylized laptop + phone + arc wave vector artwork)
  - `RadarDiscoveryCanvas(active: Boolean, reduceMotion: Boolean, modifier: Modifier)` (3-ring animated LAN sweep)
  - `ServerOfflineArtwork(modifier: Modifier)` (phone broadcast dome + floating packets)
  - `EmptyFilesArtwork(modifier: Modifier)` (stacked floating document cards)
- Produces in `Components.kt`:
  - `GradientPillButton(label, icon, onClick, modifier, enabled)` (violet gradient CTA + right white circle badge)
  - `SkyActionCircle(icon, contentDescription, onClick, modifier)` (`48.dp` hit box around `38.dp` sky-blue circle button)
  - `BentoActionTile(title, subtitle, icon, tintColor, onClick, modifier)` (2-col Bento tile with corner sky-blue circle)
  - `OtpPinRow(value, onValueChange, onDone, isError, modifier)` (6-cell PIN input backed by `BasicTextField` supporting full paste & hardware/soft backspace)
  - `MediaTransferCard(item, thumbnailModel, formatSize, onRowClick, onPrimaryAction, onDownloadDirect, onSaveAs, onOpenLocal, onDownloadZip, onViewFolderChildren, onCopyText, onOpenLink, onAskRevoke, modifier)`
  - Updated `SendComposerSection` (Bento 2×2 action tiles + recipient bar), `UploadQueueBanner`, `ShareIntentBanner`, `QrCodeCanvas`, `EmptyNoticeState`, `TabularText` (`JetBrains Mono` option).

- [ ] **Step 1: Create `Illustrations.kt`** drawing crisp vector art with `MaterialTheme` + `LanTheme.palette` colors for full Light/Dark parity and `reduceMotion` checks.
- [ ] **Step 2: Rewrite `Components.kt`** implementing `GradientPillButton`, `SkyActionCircle`, `BentoActionTile`, `OtpPinRow`, `MediaTransferCard` (Coil thumbnail + size-first Mono metadata + 1-tap sky-blue action + `⋮` menu), and upgraded shared banners.
- [ ] **Step 3: Run `gradle compileReleaseKotlin`** -> verify zero compile/import errors.

---

### Task 4: Top Chrome, Center-QR Bottom Navigation Bar, 4 Screens & Dialogs

**Files:**
- Modify: `android/src/main/kotlin/vn/landroplocal/transfer/Main.kt`
- Modify: `android/src/main/kotlin/vn/landroplocal/transfer/ui/screens/ConnectScreen.kt`
- Modify: `android/src/main/kotlin/vn/landroplocal/transfer/ui/screens/ServerScreen.kt`
- Modify: `android/src/main/kotlin/vn/landroplocal/transfer/ui/screens/FilesScreen.kt`
- Modify: `android/src/main/kotlin/vn/landroplocal/transfer/ui/screens/SettingsScreen.kt`
- Modify: `android/src/main/kotlin/vn/landroplocal/transfer/ui/screens/Sheets.kt`

**Interfaces:**
- Consumes: `Theme.kt`, `Illustrations.kt`, `Components.kt`, `MediaLoader.kt`, `LanDropController`.
- Produces:
  - Updated `Main.kt` (`CompositionLocalProvider(LocalImageLoader provides ...)` clearing cache on session changes, branded TopAppBar + live pill, floating bottom bar with raised center Quick QR FAB + safe connected-session scan guard, centralized `previewItem: TransferItem?` Lightbox state + `BackHandler`).
  - Redesigned `ConnectScreen`, `ServerScreen` (compact Command Card + above-the-fold `Thiết bị đã kết nối`), `FilesScreen` (Search Pill + Amber/Sky ZIP button + `MediaTransferCard`), `SettingsScreen`, `Sheets.kt` (styled sheets + `ImagePreviewDialog`).

- [ ] **Step 1: Update `Main.kt`** with branded header, center Quick-QR bottom nav bar + `NavigationRail`, guarded `requestScanQrOrPrompt()`, Coil `LocalImageLoader` lifecycle, branded `Snackbar` colors, `3.7` fallback, and centralized `ImagePreviewDialog` trigger + `BackHandler`.
- [ ] **Step 2: Redesign `ConnectScreen.kt`** (Gradient Hero + `ConnectHeroArtwork` + `GradientPillButton`, `RadarDiscoveryCanvas` + peer chips/cards, `OtpPinRow` + IP Mono input, and connected Bento 2×2 quick-send grid).
- [ ] **Step 3: Redesign `ServerScreen.kt`** (Standby Hero with `ServerOfflineArtwork`, compact active Gradient Command Card + visible `Thiết bị đã kết nối` right below fold line, `SendComposerSection`, `SharedFolderServerCard`, `ReceiveFolderServerCard`, recent `MediaTransferCard`s).
- [ ] **Step 4: Redesign `FilesScreen.kt`, `SettingsScreen.kt`, and `Sheets.kt`** (Search Pill + ZIP icon square, `MediaTransferCard` list, styled settings cards, styled dialogs + `ImagePreviewDialog`).
- [ ] **Step 5: Build & sign `LanDrop-Android.apk` via `.\android\build.ps1`** -> verify `BUILD SUCCESSFUL`, valid APK signature, and compact size (`<< 200 MB`).

---

### Task 5: AVD E2E Verification, Light/Dark/FontScale Visual QA, EXE Sync & Regression Suite

**Files:**
- Modify: `README.md`, `release/Huong-dan.txt` (bump `3.6` -> `3.7`)
- Outputs: `release/LanDrop-Android.apk`, `release/LanDrop-Windows.exe`, `release/SHA256.txt`, `E:\DuAn\Toll\Anh\13-android-*.png`..`22-android-*.png`

- [ ] **Step 1: Sync `README.md` and `release/Huong-dan.txt` for Android 3.7** and rebuild `LanDrop-Windows.exe` + `SHA256.txt` via `.\build.ps1` (clean up `dist/` & `build/`).
- [ ] **Step 2: Run updated bidirectional E2E script on `LanDrop_Light` (`emulator-5554`)**:
  - Verify `OtpPinRow` receives 6-digit PIN from `192.168.1.176:8875`, downloads `PC-gui-cho-Android.txt`, and captures Light connected state.
  - Switch to `Máy chủ`, verify `Thiết bị đã kết nối` appears above the fold on the initial screen capture (`1080x2400`) without scrolling, upload `.png` + `.txt` + note from Windows client, verify real `.png` thumbnail renders in `Tệp tin`, open `ImagePreviewDialog` lightbox, test Light + Dark mode + `font_scale 2.0` + `0` errors in `logcat`.
  - Capture clean binary PNGs into `E:\DuAn\Toll\Anh\13-android-*.png`..`22-android-*.png` (removing stale Android PNGs).
- [ ] **Step 3: Dispatch fresh visual QA reviewer subagent** across all new Android screenshots (`13`..`22`) checking Light, Dark, 200% font scale, contrast, thumbnails, and above-the-fold server clients; fix any Critical/Important issue found.
- [ ] **Step 4: Run all 8 repo regression tests** (`test_phone_server_e2e.py`, `test_phone_to_phone.py`, `test_v3.py`, `test_android_client.py`, `test_folder.py`, `test_large_folder.py`, `test_retry_zip.py release/LanDrop-Windows.exe`, `android/check-qr.py`) -> verify all 8 pass after final edit.
