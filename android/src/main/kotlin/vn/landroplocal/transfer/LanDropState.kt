package vn.landroplocal.transfer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.format.Formatter
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.ProtocolException
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.ArrayDeque
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import vn.landroplocal.transfer.host.AndroidStorageSink
import vn.landroplocal.transfer.host.LanNetUtils
import vn.landroplocal.transfer.host.NetworkEndpoint
import vn.landroplocal.transfer.host.PhoneHostCore
import vn.landroplocal.transfer.host.PhoneHostService
import vn.landroplocal.transfer.host.QrGenerator

enum class NavTab { CONNECT, SERVER, FILES, SETTINGS }
enum class HistoryFilter { ALL, INBOX, OUTBOX }
enum class ThemePreference { SYSTEM, LIGHT, DARK }
enum class HostSharedMode(val apiValue: String, val label: String) {
    OFF("off", "Tắt"),
    READ("read", "Chỉ xem"),
    WRITE("write", "Cho tải lên")
}

data class RecipientOption(val id: String, val name: String, val isHost: Boolean)

data class TransferItem(
    val stableKey: String,
    val mine: Boolean,
    val sender: String,
    val targetLabel: String,
    val mode: String,
    val folder: String,
    val folderId: String,
    val id: String,
    val name: String,
    val size: Long,
    val text: String,
    val count: Int,
    val expected: Int,
    val totalBytes: Long,
    val batchChildren: List<TransferItem>,
    val isLocalHostItem: Boolean
)

data class UploadQueueState(
    val currentName: String,
    val percent: Int,
    val detail: String
)

data class SharedEntry(
    val name: String,
    val rel: String,
    val url: String,
    val isDir: Boolean
)

data class SharedFolderState(
    val path: String,
    val loading: Boolean,
    val error: String?,
    val writable: Boolean,
    val entries: List<SharedEntry>,
    val isLocalHost: Boolean = false
)

data class FolderChildrenState(
    val folderId: String,
    val title: String,
    val items: List<TransferItem>,
    val start: Int,
    val totalCount: Int,
    val loading: Boolean,
    val error: String?,
    val isLocalHost: Boolean = false
)

data class RevokePrompt(
    val field: String,
    val id: String,
    val title: String,
    val isLocalHost: Boolean
)

data class PendingFilePick(
    val forServer: Boolean,
    val mode: String,
    val folder: String,
    val dest: Any
)

data class SnackbarEvent(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

data class LanDropUiState(
    val activeTab: NavTab = NavTab.CONNECT,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val hostDisplayName: String = "",
    val hostKind: String = "pc",
    val baseUrl: String = "",
    val isTls: Boolean = false,
    val isTrusted: Boolean = false,
    val libraryMode: String = "off",
    val statusText: String = "",
    val ipInput: String = "",
    val pinInput: String = "",
    val deviceNameInput: String = Build.MODEL,
    val ipError: String? = null,
    val pinError: String? = null,
    val connectError: String? = null,
    val showPinForm: Boolean = true,
    val isDiscovering: Boolean = false,
    val discoveredIps: List<String> = emptyList(),
    val meId: String = "",
    val recipients: List<RecipientOption> = emptyList(),
    val selectedRecipientId: String = "host",
    val multiRecipientIds: Set<String> = emptySet(),
    val remoteItems: List<TransferItem> = emptyList(),
    val uploadQueue: UploadQueueState? = null,
    val isDownloading: Boolean = false,
    val pendingShareUris: List<Uri> = emptyList(),
    val pendingShareText: String = "",
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val searchQuery: String = "",
    val historyShowHostRoom: Boolean = false,
    val isHosting: Boolean = false,
    val hostStartError: String? = null,
    val hostPin: String = "",
    val hostEndpoints: List<NetworkEndpoint> = emptyList(),
    val selectedEndpointIndex: Int = 0,
    val hostPairLink: String = "",
    val hostQrBitmap: Bitmap? = null,
    val hostApkUrl: String = "",
    val hostApkQrBitmap: Bitmap? = null,
    val hostSaveFolderLabel: String = "Download/LanDrop",
    val hostSharedMode: HostSharedMode = HostSharedMode.OFF,
    val hostSharedFolderLabel: String = "Thư mục ChiaSe nội bộ",
    val hostSharedIsCustom: Boolean = false,
    val hostClients: List<PhoneHostCore.ConnectedClientInfo> = emptyList(),
    val hostSelectedRecipientId: String = "all",
    val hostMultiRecipientIds: Set<String> = emptySet(),
    val hostIncoming: List<PhoneHostCore.IncomingProgress> = emptyList(),
    val hostItems: List<TransferItem> = emptyList(),
    val themeMode: ThemePreference = ThemePreference.SYSTEM,
    val dynamicColor: Boolean = false,
    val backupEnabled: Boolean = false,
    val backupChargingOnly: Boolean = true,
    val backupLastSummary: String = "",
    val sharedFolderModal: SharedFolderState? = null,
    val folderChildrenModal: FolderChildrenState? = null,
    val revokePrompt: RevokePrompt? = null,
    val textDialogForServer: Boolean = false,
    val showTextDialog: Boolean = false,
    val multiPickerForServer: Boolean = false,
    val showMultiPicker: Boolean = false,
    val showQrZoomDialog: Boolean = false,
    val showApkQrDialog: Boolean = false,
    val showDisconnectDialog: Boolean = false,
    val showRescanConfirmDialog: Boolean = false,
    val mediaSessionVersion: Int = 0
)

class LanDropController(private val appContext: Context) {
    private val prefs: SharedPreferences = appContext.getSharedPreferences("lan", 0)
    private val tasks = Executors.newSingleThreadExecutor()
    private val downloads = Executors.newSingleThreadExecutor()
    private val uploads = Executors.newSingleThreadExecutor()
    private val timer = Handler(Looper.getMainLooper())
    private val queueLock = Any()
    private val uploadQueue = ArrayDeque<Uploader.Item>()
    private val cancelUpload = AtomicBoolean(false)

    private val storageSink = AndroidStorageSink(
        context = appContext,
        treeUriProvider = { prefs.getString("receiveTree", "").orEmpty() },
        sharedTreeProvider = { prefs.getString("sharedTree", "").orEmpty() },
        sharedModeProvider = { prefs.getString("sharedMode", "off").orEmpty() }
    )

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<LanDropUiState> = _uiState.asStateFlow()

    private val _snackbars = MutableSharedFlow<SnackbarEvent>(extraBufferCapacity = 8)
    val snackbars: SharedFlow<SnackbarEvent> = _snackbars.asSharedFlow()

    @Volatile private var base = ""
    @Volatile private var key = ""
    @Volatile private var fingerprint = ""
    @Volatile private var uploadActive = false
    @Volatile private var resumed = false
    @Volatile private var requesting = false
    @Volatile private var searching = false
    private var coldRestoring = false
    private var rev = -1
    private var deviceSignature = ""

    var pendingDownloadId: String = ""
    var pendingDownloadName: String = ""
    var pendingZipPayload: JSONObject? = null
    var pendingDownloadLocalHost: Boolean = false
    var pendingUploadPick: PendingFilePick = PendingFilePick(false, "send", "", "host")
    var onSaveAsRequested: ((String, String) -> Unit)? = null
    var onOpenSavedFile: ((String, String) -> Unit)? = null

    private val hostListener: () -> Unit = { syncHostSnapshot() }
    private val tick = Runnable { poll() }

    init {
        PhoneHostService.addListener(hostListener)
        val savedKey = prefs.getString("session", "").orEmpty()
        val savedBase = prefs.getString("base", "").orEmpty()
        if (savedKey.isNotEmpty() && savedBase.isNotEmpty()) {
            key = savedKey
            base = savedBase
            fingerprint = prefs.getString("pin", "").orEmpty()
            val trusted = fingerprint.isNotEmpty() && prefs.getBoolean("trusted", false)
            coldRestoring = !trusted
            _uiState.update {
                it.copy(
                    isConnected = true,
                    baseUrl = base,
                    isTls = fingerprint.isNotEmpty(),
                    isTrusted = trusted,
                    statusText = "Đang kết nối lại…"
                )
            }
        } else {
            discover()
        }
        syncHostSnapshot()
    }

    private fun loadInitialState(): LanDropUiState {
        val theme = when (prefs.getString("themeMode", "SYSTEM")) {
            "LIGHT" -> ThemePreference.LIGHT
            "DARK" -> ThemePreference.DARK
            else -> ThemePreference.SYSTEM
        }
        val customReceive = prefs.getString("receiveTree", "").orEmpty()
        val folderLabel = if (customReceive.isEmpty()) "Download/LanDrop" else resolveTreeLabel(customReceive)
        val sharedMode = when (prefs.getString("sharedMode", "off")) {
            "read" -> HostSharedMode.READ
            "write" -> HostSharedMode.WRITE
            else -> HostSharedMode.OFF
        }
        val customShared = prefs.getString("sharedTree", "").orEmpty()
        val sharedLabel = if (customShared.isEmpty()) "Thư mục ChiaSe nội bộ" else resolveTreeLabel(customShared)
        return LanDropUiState(
            ipInput = prefs.getString("ip", "").orEmpty(),
            deviceNameInput = prefs.getString("name", Build.MODEL).orEmpty().ifBlank { Build.MODEL },
            themeMode = theme,
            dynamicColor = prefs.getBoolean("dynamicColor", false),
            hostSaveFolderLabel = folderLabel,
            hostSharedMode = sharedMode,
            hostSharedFolderLabel = sharedLabel,
            hostSharedIsCustom = customShared.isNotEmpty(),
            backupEnabled = prefs.getString("tree", "").orEmpty().isNotEmpty(),
            backupChargingOnly = prefs.getBoolean("charging", true),
            backupLastSummary = prefs.getString("last", "").orEmpty()
        )
    }

    private fun resolveTreeLabel(uriStr: String): String {
        return try {
            val docId = android.provider.DocumentsContract.getTreeDocumentId(Uri.parse(uriStr))
            val colon = docId.indexOf(':')
            val tail = if (colon >= 0) docId.substring(colon + 1) else docId
            if (tail.isBlank()) "Thư mục đã chọn" else tail
        } catch (_: Exception) {
            "Thư mục đã chọn"
        }
    }

    fun selectTab(tab: NavTab) {
        _uiState.update {
            val nextSource = when {
                tab != NavTab.FILES -> it.historyShowHostRoom
                it.isHosting && !it.isConnected -> true
                it.isConnected && !it.isHosting -> false
                else -> it.historyShowHostRoom
            }
            it.copy(activeTab = tab, historyShowHostRoom = nextSource)
        }
        if (tab == NavTab.SERVER) syncHostSnapshot()
    }

    fun onIpChanged(v: String) {
        _uiState.update { it.copy(ipInput = v, ipError = null, connectError = null) }
    }

    fun onPinChanged(v: String) {
        val digitsOnly = v.filter { it.isDigit() }.take(6)
        _uiState.update { it.copy(pinInput = digitsOnly, pinError = null, connectError = null) }
    }

    fun onDeviceNameChanged(v: String) {
        val trimmed = v.take(40)
        _uiState.update { it.copy(deviceNameInput = trimmed) }
    }

    fun saveDeviceName(rawName: String) {
        val cleaned = rawName.trim().ifBlank { Build.MODEL }.take(40)
        prefs.edit().putString("name", cleaned).apply()
        _uiState.update { it.copy(deviceNameInput = cleaned) }
        PhoneHostService.activeCore?.setHostName(cleaned)
        if (key.isNotEmpty() && base.isNotEmpty()) {
            val activeKey = key
            tasks.execute {
                try {
                    val actual = Link(base, activeKey, fingerprint).post("rename", JSONObject().put("name", cleaned)) as String
                    postMain {
                        prefs.edit().putString("name", actual).apply()
                        _uiState.update { it.copy(deviceNameInput = actual) }
                        toast("Đã cập nhật tên máy: $actual")
                        poll()
                    }
                } catch (_: Exception) {
                    postMain { toast("Đã lưu tên máy cục bộ: $cleaned") }
                }
            }
        } else {
            toast("Đã lưu tên thiết bị: $cleaned")
        }
    }

    fun setThemeMode(mode: ThemePreference) {
        prefs.edit().putString("themeMode", mode.name).apply()
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean("dynamicColor", enabled).apply()
        _uiState.update { it.copy(dynamicColor = enabled) }
    }

    fun setBackupChargingOnly(only: Boolean) {
        prefs.edit().putBoolean("charging", only).apply()
        _uiState.update { it.copy(backupChargingOnly = only) }
    }

    fun selectEndpoint(index: Int) {
        _uiState.update { s ->
            val eps = s.hostEndpoints
            if (index !in eps.indices) return@update s
            val core = PhoneHostService.activeCore ?: return@update s
            val link = core.pairLink(eps[index].ip)
            val apkUrl = "http://${eps[index].ip}:${core.port}/LanDrop-Android.apk"
            s.copy(
                selectedEndpointIndex = index,
                hostPairLink = link,
                hostQrBitmap = QrGenerator.generate(link, 512),
                hostApkUrl = apkUrl,
                hostApkQrBitmap = if (s.showApkQrDialog) QrGenerator.generate(apkUrl, 512) else null
            )
        }
    }

    fun setQrZoomDialog(show: Boolean) {
        _uiState.update { it.copy(showQrZoomDialog = show) }
    }

    fun setApkQrDialog(show: Boolean) {
        _uiState.update { s ->
            val bmp = if (show && s.hostApkUrl.isNotEmpty()) QrGenerator.generate(s.hostApkUrl, 512) else null
            s.copy(showApkQrDialog = show, hostApkQrBitmap = bmp)
        }
    }

    fun startPhoneHost() {
        val name = _uiState.value.deviceNameInput.trim().ifBlank { Build.MODEL }
        prefs.edit().putString("name", name).apply()
        _uiState.update { it.copy(hostStartError = null) }
        PhoneHostService.startHosting(appContext, name)
        syncHostSnapshot()
    }

    fun stopPhoneHost() {
        PhoneHostService.stopHosting(appContext)
        _uiState.update { it.copy(showQrZoomDialog = false, showApkQrDialog = false) }
        syncHostSnapshot()
    }

    fun resetPhoneHostRoom() {
        PhoneHostService.activeCore?.resetRoom()
        syncHostSnapshot()
        toast("Đã tạo mã QR & PIN mới")
    }

    fun setHostSharedMode(mode: HostSharedMode) {
        prefs.edit().putString("sharedMode", mode.apiValue).apply()
        _uiState.update { it.copy(hostSharedMode = mode) }
        PhoneHostService.activeCore?.notifyLibraryModeChanged()
        toast("Thư mục chung: ${mode.label}")
    }

    fun setHostSharedTree(uri: Uri) {
        try {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            prefs.edit().putString("sharedTree", uri.toString()).apply()
            val label = resolveTreeLabel(uri.toString())
            val nextMode = if (_uiState.value.hostSharedMode == HostSharedMode.OFF) HostSharedMode.READ else _uiState.value.hostSharedMode
            if (nextMode != _uiState.value.hostSharedMode) {
                prefs.edit().putString("sharedMode", nextMode.apiValue).apply()
            }
            _uiState.update {
                it.copy(
                    hostSharedFolderLabel = label,
                    hostSharedIsCustom = true,
                    hostSharedMode = nextMode
                )
            }
            PhoneHostService.activeCore?.notifyLibraryModeChanged()
            toast("Đã chọn Thư mục chung: $label")
        } catch (_: Exception) {
            toast("Không thể cấp quyền đọc ghi cho thư mục này")
        }
    }

    fun resetHostSharedTree() {
        prefs.edit().remove("sharedTree").apply()
        _uiState.update {
            it.copy(hostSharedFolderLabel = "Thư mục ChiaSe nội bộ", hostSharedIsCustom = false)
        }
        PhoneHostService.activeCore?.notifyLibraryModeChanged()
        toast("Đã dùng lại thư mục ChiaSe mặc định")
    }

    fun setHostClientMode(clientId: String, mode: String) {
        if (PhoneHostService.activeCore?.setClientMode(clientId, mode) == true) {
            syncHostSnapshot()
            toast("Đã cập nhật quyền truy cập")
        }
    }

    fun kickHostClient(clientId: String, name: String) {
        if (PhoneHostService.activeCore?.kickClient(clientId) == true) {
            syncHostSnapshot()
            toast("Đã ngắt kết nối $name")
        }
    }

    fun selectHostSingleRecipient(id: String) {
        _uiState.update { it.copy(hostSelectedRecipientId = id, hostMultiRecipientIds = emptySet()) }
    }

    fun applyHostMultiRecipients(ids: Set<String>) {
        _uiState.update { it.copy(hostMultiRecipientIds = ids, showMultiPicker = false) }
    }

    fun setReceiveFolderTree(uri: Uri) {
        try {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            prefs.edit().putString("receiveTree", uri.toString()).apply()
            _uiState.update { it.copy(hostSaveFolderLabel = resolveTreeLabel(uri.toString())) }
            toast("Đã đặt nơi lưu: ${_uiState.value.hostSaveFolderLabel}")
        } catch (_: Exception) {
            toast("Không thể cấp quyền thư mục này")
        }
    }

    fun resetReceiveFolderDefault() {
        prefs.edit().remove("receiveTree").apply()
        _uiState.update { it.copy(hostSaveFolderLabel = "Download/LanDrop") }
        toast("Đã đặt lại nơi lưu mặc định: Download/LanDrop")
    }

    fun refreshEndpointsOnly(): List<NetworkEndpoint> {
        val eps = LanNetUtils.listEndpoints()
        _uiState.update { it.copy(hostEndpoints = eps) }
        return eps
    }

    fun syncHostSnapshot() {
        val core = PhoneHostService.activeCore
        val eps = LanNetUtils.listEndpoints()
        if (core == null || !core.isRunning) {
            val startErr = PhoneHostService.lastError
            _uiState.update {
                it.copy(
                    isHosting = false,
                    hostStartError = startErr,
                    hostPin = "",
                    hostPairLink = "",
                    hostQrBitmap = null,
                    hostApkUrl = "",
                    hostApkQrBitmap = null,
                    hostEndpoints = eps,
                    hostClients = emptyList(),
                    hostIncoming = emptyList(),
                    hostItems = emptyList(),
                    historyShowHostRoom = if (it.isConnected) false else it.historyShowHostRoom
                )
            }
            return
        }
        val prevIdx = _uiState.value.selectedEndpointIndex
        val idx = if (prevIdx in eps.indices) prevIdx else 0
        val ip = eps.getOrNull(idx)?.ip ?: "127.0.0.1"
        val link = core.pairLink(ip)
        val apkUrl = "http://$ip:${core.port}/LanDrop-Android.apk"
        val snap = core.snapshotForHost()
        val parsed = parseCompactItems(snap.optJSONArray("items"), "host", isLocalHost = true)
        val clientDetails = core.connectedClientDetails()
        val validClientIds = clientDetails.map { it.id }.toSet() + "all"
        val qrBitmap = if (_uiState.value.hostPairLink == link && _uiState.value.hostQrBitmap != null) {
            _uiState.value.hostQrBitmap
        } else {
            QrGenerator.generate(link, 512)
        }
        _uiState.update {
            val nextHostSel = if (it.hostSelectedRecipientId in validClientIds) it.hostSelectedRecipientId else "all"
            val nextHostMulti = it.hostMultiRecipientIds.intersect(validClientIds - "all")
            it.copy(
                isHosting = true,
                hostStartError = null,
                hostPin = core.pin,
                hostEndpoints = eps,
                selectedEndpointIndex = idx,
                hostPairLink = link,
                hostQrBitmap = qrBitmap,
                hostApkUrl = apkUrl,
                hostApkQrBitmap = if (it.showApkQrDialog) QrGenerator.generate(apkUrl, 512) else it.hostApkQrBitmap,
                hostClients = clientDetails,
                hostSelectedRecipientId = nextHostSel,
                hostMultiRecipientIds = nextHostMulti,
                hostIncoming = core.activeTransfers(),
                hostItems = parsed,
                historyShowHostRoom = if (!it.isConnected) true else it.historyShowHostRoom
            )
        }
    }

    fun captureShareIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return
        val incoming = ArrayList<Uri>()
        if (action == Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            val u = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            if (u != null) incoming.add(u)
        } else {
            @Suppress("DEPRECATION")
            val list = intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
            if (list != null) list.filterNotNullTo(incoming)
        }
        if (incoming.isEmpty() && intent.clipData != null) {
            val cd = intent.clipData!!
            for (i in 0 until cd.itemCount) cd.getItemAt(i).uri?.let { incoming.add(it) }
        }
        if (incoming.isNotEmpty()) {
            _uiState.update {
                val targetTab = if (!it.isConnected && it.isHosting) NavTab.SERVER else NavTab.CONNECT
                it.copy(pendingShareUris = incoming, pendingShareText = "", activeTab = targetTab)
            }
        } else {
            val txt = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            if (txt.isNotEmpty()) {
                _uiState.update {
                    val targetTab = if (!it.isConnected && it.isHosting) NavTab.SERVER else NavTab.CONNECT
                    it.copy(pendingShareText = txt, pendingShareUris = emptyList(), activeTab = targetTab)
                }
            }
        }
    }

    fun dismissShareBanner() {
        _uiState.update { it.copy(pendingShareUris = emptyList(), pendingShareText = "") }
    }

    fun sendPendingShare(preferServer: Boolean = false) {
        val state = _uiState.value
        val sendViaServer = if (preferServer) state.isHosting else (!state.isConnected && state.isHosting)
        val dest = if (sendViaServer) currentHostTargetPayload() else currentClientTargetPayload()
        if (state.pendingShareUris.isNotEmpty()) {
            val uris = ArrayList(state.pendingShareUris)
            dismissShareBanner()
            if (sendViaServer) hostSendUris(uris, dest)
            else if (state.isConnected) {
                tasks.execute {
                    val items = Uploader.collectFiles(appContext, uris, "", "send", dest)
                    postMain { enqueueClientItems(items) }
                }
            }
        } else if (state.pendingShareText.isNotEmpty()) {
            val txt = state.pendingShareText
            dismissShareBanner()
            if (sendViaServer) sendText(txt, forServer = true, dest = dest)
            else if (state.isConnected) sendText(txt, forServer = false, dest = dest)
        }
    }

    fun handleQrResult(rawLink: String?) {
        if (rawLink == null) return
        when {
            LanValidation.valid(rawLink, true) -> {
                val baseHttp = rawLink.split("#")[0].removeSuffix("/")
                val frag = rawLink.split("#")[1]
                fingerprint = frag.substring(33)
                val inviteCode = frag.substring(0, 32)
                pair(baseHttp, inviteCode)
            }
            LanValidation.validPeerQr(rawLink) -> {
                val baseHttp = rawLink.split("#")[0].removeSuffix("/")
                val frag = rawLink.split("#")[1]
                val inviteCode = frag.substring(0, 32)
                fingerprint = ""
                pair(baseHttp, inviteCode)
            }
            else -> toast("Mã QR không đúng định dạng LanDrop")
        }
    }

    fun connectWithPin() {
        val s = _uiState.value
        val cleanedIp = s.ipInput.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .removeSuffix("/")
            .replaceFirst(Regex(":8875$"), "")
            .replaceFirst(Regex(":8876$"), "")
        if (!LanValidation.validPrivateHost(cleanedIp)) {
            _uiState.update { it.copy(ipError = "Nhập IP nội bộ hợp lệ (VD: 192.168.1.10)") }
            return
        }
        val code = s.pinInput.trim()
        if (!code.matches(Regex("[0-9]{6}"))) {
            _uiState.update { it.copy(pinError = "Nhập đủ 6 chữ số PIN trên thiết bị nhận") }
            return
        }
        fingerprint = ""
        pair("http://$cleanedIp:8875", code)
    }

    private fun pair(url: String, code: String) {
        if (_uiState.value.isConnecting) return
        if (!LanValidation.valid(url, false)) {
            _uiState.update { it.copy(ipError = "Địa chỉ phải nằm trong mạng nội bộ LAN/Wi-Fi") }
            return
        }
        cancelAllUploads()
        val targetBase = if (fingerprint.isEmpty()) url else url.replace("http://", "https://").replace(":8875", ":8876")
        val devName = _uiState.value.deviceNameInput.trim().ifBlank { Build.MODEL }
        _uiState.update {
            it.copy(
                activeTab = NavTab.CONNECT,
                isConnecting = true,
                connectError = null,
                pinError = null,
                ipError = null,
                isTrusted = false,
                recipients = emptyList(),
                multiRecipientIds = emptySet(),
                sharedFolderModal = null,
                folderChildrenModal = null,
                revokePrompt = null,
                showRescanConfirmDialog = false,
                mediaSessionVersion = it.mediaSessionVersion + 1
            )
        }
        tasks.execute {
            try {
                val link = Link(targetBase, "", fingerprint)
                val session = link.post("pair", JSONObject().put("name", devName).put("code", code)) as String
                base = targetBase
                key = session
                coldRestoring = false
                rev = -1
                deviceSignature = ""
                val hostIp = url.substring(7, url.lastIndexOf(':'))
                prefs.edit()
                    .putString("ip", hostIp)
                    .putString("name", devName)
                    .putString("session", session)
                    .putString("base", targetBase)
                    .putString("pin", fingerprint)
                    .putBoolean("trusted", false)
                    .apply()
                postMain {
                    _uiState.update {
                        it.copy(
                            isConnecting = false,
                            isConnected = true,
                            baseUrl = targetBase,
                            isTls = fingerprint.isNotEmpty(),
                            isTrusted = false,
                            ipInput = hostIp,
                            pinInput = "",
                            statusText = "Đã ghép đôi · Đang tải thông tin phòng…",
                            remoteItems = emptyList(),
                            historyShowHostRoom = false,
                            mediaSessionVersion = it.mediaSessionVersion + 1
                        )
                    }
                    poll()
                }
            } catch (e: Exception) {
                val err = errorMessage(e)
                postMain {
                    _uiState.update {
                        it.copy(
                            isConnecting = false,
                            connectError = err,
                            pinError = if (e is SecurityException) err else it.pinError
                        )
                    }
                }
            }
        }
    }

    fun disconnectClient() {
        cancelAllUploads()
        disableBackup()
        prefs.edit().remove("session").remove("pin").remove("base").remove("trusted").apply()
        key = ""
        base = ""
        fingerprint = ""
        coldRestoring = false
        rev = -1
        deviceSignature = ""
        timer.removeCallbacks(tick)
        _uiState.update {
            it.copy(
                isConnected = false,
                isConnecting = false,
                hostDisplayName = "",
                statusText = "",
                remoteItems = emptyList(),
                recipients = emptyList(),
                multiRecipientIds = emptySet(),
                showDisconnectDialog = false,
                showRescanConfirmDialog = false,
                sharedFolderModal = null,
                folderChildrenModal = null,
                backupEnabled = false,
                historyShowHostRoom = it.isHosting,
                mediaSessionVersion = it.mediaSessionVersion + 1
            )
        }
        discover()
    }

    fun setDisconnectDialog(show: Boolean) {
        _uiState.update { it.copy(showDisconnectDialog = show) }
    }

    fun setRescanConfirmDialog(show: Boolean) {
        _uiState.update { it.copy(showRescanConfirmDialog = show) }
    }

    fun currentMediaCredentials(): Triple<String, String, String> = Triple(base, key, fingerprint)

    fun resolveThumbnailModel(item: TransferItem, forLightbox: Boolean = false): Any? {
        val allowed = if (forLightbox) {
            MediaPreviewHelper.isPreviewableLightbox(item)
        } else {
            MediaPreviewHelper.isPreviewableThumbnail(item)
        }
        if (!allowed) return null
        if (item.isLocalHostItem) {
            val pair = getLocalStoredRefAndName(item.id) ?: return null
            val ref = pair.first
            return if (ref.startsWith("content://")) Uri.parse(ref) else File(ref).takeIf { it.isFile }
        }
        if (base.isEmpty()) return null
        return "${base.trimEnd('/')}/get/${item.id}?inline=1"
    }

    fun discover() {
        if (searching) return
        searching = true
        _uiState.update { it.copy(isDiscovering = true) }
        val existingKey = key
        val existingFp = fingerprint
        Thread({
            val ips = LinkedHashSet<String>()
            val localIps = LanNetUtils.listEndpoints().map { it.ip }.toSet()
            var mcastLock: WifiManager.MulticastLock? = null
            var sock: DatagramSocket? = null
            try {
                runCatching {
                    val wm = appContext.applicationContext.getSystemService(WifiManager::class.java)
                    mcastLock = wm?.createMulticastLock("LanDrop:Discover")?.apply {
                        setReferenceCounted(false)
                        acquire()
                    }
                }
                sock = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(38875))
                    soTimeout = 900
                }
                val end = System.currentTimeMillis() + 3400L
                while (System.currentTimeMillis() < end) {
                    val packet = DatagramPacket(ByteArray(64), 64)
                    try {
                        sock.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        continue
                    }
                    val ip = packet.address.hostAddress ?: continue
                    val payload = String(packet.data, 0, packet.length, StandardCharsets.UTF_8)
                    if (payload == "LanDrop-3" && ip !in localIps && LanValidation.valid("http://$ip:8875", false)) {
                        ips.add(ip)
                    }
                }
            } catch (_: Exception) {
            } finally {
                try { sock?.close() } catch (_: Exception) {}
                runCatching { mcastLock?.let { if (it.isHeld) it.release() } }
            }

            if (existingKey.isNotEmpty() && existingFp.isNotEmpty()) {
                for (ip in ips) {
                    try {
                        val candidate = "https://$ip:8876"
                        Link(candidate, existingKey, existingFp).post("state", JSONObject())
                        if (key == existingKey) {
                            base = candidate
                            prefs.edit().putString("base", candidate).apply()
                        }
                        break
                    } catch (_: Exception) {}
                }
            }
            val found = ips.toList()
            postMain {
                searching = false
                _uiState.update { s ->
                    val nextIp = if (s.ipInput.isBlank() && found.isNotEmpty()) found.first() else s.ipInput
                    s.copy(isDiscovering = false, discoveredIps = found, ipInput = nextIp)
                }
            }
        }, "LanDrop-Discover").start()
    }

    fun onResume() {
        resumed = true
        syncHostSnapshot()
        if (key.isNotEmpty()) poll()
    }

    fun onPause() {
        resumed = false
        timer.removeCallbacks(tick)
    }

    fun destroy() {
        PhoneHostService.removeListener(hostListener)
        cancelAllUploads()
        tasks.shutdownNow()
        downloads.shutdownNow()
        uploads.shutdownNow()
    }

    fun poll() {
        timer.removeCallbacks(tick)
        if (!resumed || key.isEmpty() || requesting) return
        requesting = true
        val activeSession = key
        val requestedRev = rev
        tasks.execute {
            try {
                val state = Link(base, activeSession, fingerprint).post(
                    "state",
                    JSONObject().put("rev", requestedRev).put("compact", true)
                ) as JSONObject
                postMain {
                    if (activeSession == key) {
                        coldRestoring = false
                        applyServerState(state)
                    }
                    scheduleNextPoll()
                }
            } catch (e: Exception) {
                postMain {
                    if (activeSession == key) {
                        if ((e is SecurityException || coldRestoring) && !uploadActive) {
                            val notice = if (coldRestoring) {
                                "Phiên trước đã hết hạn. Quét QR hoặc nhập PIN mới."
                            } else {
                                errorMessage(e)
                            }
                            disconnectClient()
                            _uiState.update { it.copy(connectError = notice) }
                        } else {
                            _uiState.update { it.copy(statusText = errorMessage(e)) }
                            if (_uiState.value.isTrusted && !searching) discover()
                        }
                    }
                    scheduleNextPoll()
                }
            }
        }
    }

    private fun scheduleNextPoll() {
        requesting = false
        if (resumed && key.isNotEmpty()) timer.postDelayed(tick, 1600L)
    }

    private fun applyServerState(s: JSONObject) {
        val me = s.optString("me")
        val libMode = s.optString("library", "off")
        val trusted = s.optBoolean("trusted") && fingerprint.isNotEmpty()
        prefs.edit().putBoolean("trusted", trusted).apply()
        val hostKind = s.optString("hostKind", "pc")
        val clientDisplayName = s.optString("name", "LanDrop")
        val addrDisplay = base.substringAfter("://")
        val secLabel = if (fingerprint.isEmpty()) "HTTP" else "TLS"
        val trustLabel = if (trusted) " · Ghi nhớ" else ""

        val devicesArr = s.optJSONArray("devices")
        val nextRecipients = ArrayList<RecipientOption>()
        var nextSelected = _uiState.value.selectedRecipientId
        var nextMulti = _uiState.value.multiRecipientIds
        var resolvedHostName = _uiState.value.hostDisplayName
        if (devicesArr != null) {
            val sig = devicesArr.toString()
            if (sig != deviceSignature) {
                deviceSignature = sig
                for (i in 0 until devicesArr.length()) {
                    val d = devicesArr.optJSONObject(i) ?: continue
                    val id = d.optString("id")
                    val dName = d.optString("name")
                    if (id == "host") resolvedHostName = dName
                    if (id == me) continue
                    val label = dName + if (id == "host" && hostKind == "pc") " (PC)" else ""
                    nextRecipients.add(RecipientOption(id, label, id == "host"))
                }
                nextRecipients.add(RecipientOption("all", "Mọi thiết bị", false))
                val validIds = nextRecipients.map { it.id }.toSet()
                nextMulti = nextMulti.intersect(validIds)
                if (nextSelected !in validIds) {
                    nextSelected = nextRecipients.firstOrNull()?.id ?: "host"
                }
            } else {
                nextRecipients.addAll(_uiState.value.recipients)
            }
        }
        val devName = resolvedHostName.ifBlank { if (hostKind == "phone") "Điện thoại chủ" else "LanDrop PC" }
        val banner = "$clientDisplayName · $addrDisplay · $secLabel$trustLabel"

        val itemsArr = s.optJSONArray("items")
        val nextItems = if (itemsArr != null) {
            rev = s.optInt("rev")
            parseCompactItems(itemsArr, me, isLocalHost = false)
        } else {
            _uiState.value.remoteItems
        }

        _uiState.update {
            it.copy(
                isConnected = true,
                hostDisplayName = devName,
                hostKind = hostKind,
                libraryMode = libMode,
                isTrusted = trusted,
                statusText = banner,
                meId = me,
                recipients = nextRecipients,
                selectedRecipientId = nextSelected,
                multiRecipientIds = nextMulti,
                remoteItems = nextItems
            )
        }
    }

    private fun parseCompactItems(arr: JSONArray?, meId: String, isLocalHost: Boolean): List<TransferItem> {
        if (arr == null) return emptyList()
        val raw = ArrayList<JSONObject>(arr.length())
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { raw.add(it) }

        val grouped = LinkedHashMap<String, MutableList<JSONObject>>()
        for (obj in raw) {
            val g = obj.optString("folderId")
            if (g.isNotEmpty()) grouped.computeIfAbsent(g) { ArrayList() }.add(obj)
        }
        val seenGroups = HashSet<String>()
        val out = ArrayList<TransferItem>()
        for ((idx, obj) in raw.withIndex()) {
            val mine = obj.optString("source") == meId
            val g = obj.optString("folderId")
            if (g.isNotEmpty() && !seenGroups.add(g)) continue
            val batch = if (g.isNotEmpty()) grouped[g].orEmpty() else emptyList()
            val mappedChildren = batch.mapIndexed { cIdx, c ->
                TransferItem(
                    stableKey = "${c.optString("id")}_$cIdx",
                    mine = c.optString("source") == meId,
                    sender = c.optString("sender"),
                    targetLabel = c.optString("label"),
                    mode = c.optString("mode"),
                    folder = c.optString("folder"),
                    folderId = g,
                    id = c.optString("id"),
                    name = c.optString("name"),
                    size = c.optLong("size"),
                    text = "",
                    count = 1,
                    expected = 0,
                    totalBytes = c.optLong("size"),
                    batchChildren = emptyList(),
                    isLocalHostItem = isLocalHost
                )
            }
            val totalSum = if (obj.has("total")) obj.optLong("total") else batch.sumOf { it.optLong("size") }
            val countVal = if (obj.has("count")) obj.optInt("count", 1) else if (g.isNotEmpty()) batch.size else 1
            out.add(
                TransferItem(
                    stableKey = if (g.isNotEmpty()) "g_$g" else obj.optString("id").ifEmpty { "t_${idx}_${obj.optString("at")}" },
                    mine = mine,
                    sender = obj.optString("sender"),
                    targetLabel = obj.optString("label"),
                    mode = obj.optString("mode"),
                    folder = obj.optString("folder"),
                    folderId = g,
                    id = obj.optString("id"),
                    name = obj.optString("name"),
                    size = obj.optLong("size"),
                    text = obj.optString("text"),
                    count = countVal,
                    expected = obj.optInt("expected", 0),
                    totalBytes = totalSum,
                    batchChildren = mappedChildren,
                    isLocalHostItem = isLocalHost
                )
            )
        }
        return out
    }

    fun selectSingleRecipient(id: String) {
        _uiState.update { it.copy(selectedRecipientId = id, multiRecipientIds = emptySet()) }
    }

    fun applyMultiRecipients(ids: Set<String>) {
        _uiState.update {
            if (it.multiPickerForServer) it.copy(hostMultiRecipientIds = ids, showMultiPicker = false)
            else it.copy(multiRecipientIds = ids, showMultiPicker = false)
        }
    }

    fun openMultiPicker(forServer: Boolean) {
        _uiState.update { it.copy(multiPickerForServer = forServer, showMultiPicker = true) }
    }

    fun closeMultiPicker() {
        _uiState.update { it.copy(showMultiPicker = false) }
    }

    fun openTextDialog(forServer: Boolean) {
        _uiState.update { it.copy(textDialogForServer = forServer, showTextDialog = true) }
    }

    fun closeTextDialog() {
        _uiState.update { it.copy(showTextDialog = false) }
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun onSearchQueryChanged(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
    }

    fun setHistorySourceHostRoom(showHostRoom: Boolean) {
        _uiState.update { it.copy(historyShowHostRoom = showHostRoom) }
    }

    fun currentClientTargetPayload(): Any {
        val s = _uiState.value
        val valid = s.recipients.map { it.id }.toSet()
        val picked = s.multiRecipientIds.filter { it in valid }
        if (picked.isNotEmpty()) return JSONArray(picked)
        return if (s.selectedRecipientId in valid) s.selectedRecipientId else "host"
    }

    fun currentHostTargetPayload(): Any {
        val s = _uiState.value
        val valid = s.hostClients.map { it.id }.toSet()
        val picked = s.hostMultiRecipientIds.filter { it in valid }
        if (picked.isNotEmpty()) return JSONArray(picked)
        return if (s.hostSelectedRecipientId in valid) s.hostSelectedRecipientId else "all"
    }

    fun readClipboard(): String? {
        val cm = appContext.getSystemService(ClipboardManager::class.java) ?: return null
        if (!cm.hasPrimaryClip()) return null
        val cd = cm.primaryClip ?: return null
        if (cd.itemCount == 0) return null
        val s = cd.getItemAt(0).coerceToText(appContext)?.toString()?.trim().orEmpty()
        return s.ifEmpty { null }
    }

    fun copyToClipboard(label: String, content: String) {
        val cm = appContext.getSystemService(ClipboardManager::class.java) ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, content))
        toast("Đã sao chép")
    }

    fun sendText(msg: String, forServer: Boolean = _uiState.value.textDialogForServer, dest: Any? = null) {
        val trimmed = msg.trim()
        if (trimmed.isEmpty()) return
        if (forServer) {
            val core = PhoneHostService.activeCore ?: run {
                toast("Máy chủ đang tắt")
                return
            }
            core.hostSendText(trimmed, dest ?: currentHostTargetPayload())
            _uiState.update { it.copy(showTextDialog = false) }
            syncHostSnapshot()
            toast("Đã gửi văn bản")
            return
        }
        val targetDest = dest ?: currentClientTargetPayload()
        tasks.execute {
            try {
                Link(base, key, fingerprint).post("text", JSONObject().put("to", targetDest).put("text", trimmed))
                postMain {
                    toast("Đã gửi văn bản")
                    _uiState.update { it.copy(historyFilter = HistoryFilter.OUTBOX, showTextDialog = false) }
                    poll()
                }
            } catch (e: Exception) {
                postMain { toast(errorMessage(e)) }
            }
        }
    }

    fun sendPickedFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val pick = pendingUploadPick
        tasks.execute {
            val items = Uploader.collectFiles(appContext, uris, pick.folder, pick.mode, pick.dest)
            postMain {
                if (pick.forServer && pick.mode == "shared") hostAddFilesToShared(items, pick.folder)
                else if (pick.forServer) hostPublishCollectedItems(items, pick.dest)
                else enqueueClientItems(items)
            }
        }
    }

    fun sendPickedFolder(treeUri: Uri) {
        val pick = pendingUploadPick
        toast("Đang quét thư mục…")
        tasks.execute {
            try {
                val items = Uploader.collectTree(appContext, treeUri, pick.dest)
                postMain {
                    if (pick.forServer) hostPublishCollectedItems(items, pick.dest)
                    else enqueueClientItems(items)
                }
            } catch (e: Exception) {
                postMain { toast(errorMessage(e)) }
            }
        }
    }

    private fun hostAddFilesToShared(items: List<Uploader.Item>, relDir: String) {
        tasks.execute {
            var added = 0
            for (item in items) {
                var staged: File? = null
                try {
                    val tmp = File.createTempFile("hsh", ".part", appContext.cacheDir)
                    staged = tmp
                    appContext.contentResolver.openInputStream(item.uri)?.use { inp ->
                        tmp.outputStream().use { inp.copyTo(it, 65536) }
                    } ?: continue
                    storageSink.persistSharedFile(relDir, PhoneHostCore.clean(item.name), tmp)
                    added++
                } catch (_: Exception) {
                } finally {
                    staged?.delete()
                }
            }
            val finalAdded = added
            postMain {
                toast(if (finalAdded > 0) "Đã thêm $finalAdded file vào Thư mục chung" else "Không thể ghi vào Thư mục chung")
                browseShared(relDir, localHost = true)
            }
        }
    }

    private fun hostSendUris(uris: List<Uri>, dest: Any) {
        tasks.execute {
            val items = Uploader.collectFiles(appContext, uris, "", "send", dest)
            hostPublishCollectedItems(items, dest)
        }
    }

    private fun hostPublishCollectedItems(items: List<Uploader.Item>, dest: Any) {
        val core = PhoneHostService.activeCore ?: run {
            postMain { toast("Máy chủ đang tắt") }
            return
        }
        tasks.execute {
            val storedList = ArrayList<PhoneHostCore.StoredFile>(items.size)
            val folders = ArrayList<String>(items.size)
            val expectedCount = items.firstOrNull()?.expected ?: 0
            val batchId = items.firstOrNull()?.batch.orEmpty()
            var skipped = 0
            for (item in items) {
                try {
                    appContext.contentResolver.takePersistableUriPermission(item.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {}
                val refPath: String = try {
                    if (item.size <= 0L) {
                        val staged = Uploader.stageToTempIfNeeded(appContext, item)
                        if (staged != null) {
                            val dir = File(appContext.cacheDir, "host_staged").apply { mkdirs() }
                            val permanent = File.createTempFile("hs_", "_" + PhoneHostCore.clean(item.name), dir)
                            staged.copyTo(permanent, overwrite = true)
                            staged.delete()
                            permanent.absolutePath
                        } else {
                            item.uri.toString()
                        }
                    } else {
                        item.uri.toString()
                    }
                } catch (_: Exception) {
                    skipped++
                    continue
                }
                val folderWithSlash = if (item.folder.isNullOrEmpty()) "" else if (item.folder.endsWith("/")) item.folder else "${item.folder}/"
                storedList.add(PhoneHostCore.StoredFile(refPath, item.name, item.size))
                folders.add(folderWithSlash)
            }
            if (storedList.isNotEmpty()) {
                core.hostPublishStoredFiles(storedList, folders, expectedCount, batchId, dest)
            }
            postMain {
                syncHostSnapshot()
                val msg = when {
                    storedList.isEmpty() -> "Không đọc được file nào để chia sẻ"
                    skipped > 0 -> "Đã chia sẻ ${storedList.size} file ($skipped file lỗi đọc)"
                    else -> "Đã chia sẻ ${storedList.size} file"
                }
                toast(msg)
            }
        }
    }

    private fun enqueueClientItems(items: List<Uploader.Item>) {
        if (items.isEmpty()) {
            toast("Không có file nào để gửi")
            return
        }
        synchronized(queueLock) { uploadQueue.addAll(items) }
        startUploadLoop()
    }

    private fun startUploadLoop() {
        val count = synchronized(queueLock) { uploadQueue.size }
        _uiState.update {
            it.copy(uploadQueue = UploadQueueState("Đang chuẩn bị ($count file)…", 0, "Chờ bắt đầu…"))
        }
        if (uploadActive) return
        uploadActive = true
        cancelUpload.set(false)
        uploads.execute {
            var sentCount = 0
            var lastError: String? = null
            try {
                while (!cancelUpload.get()) {
                    var item: Uploader.Item?
                    var left: Int
                    synchronized(queueLock) {
                        item = uploadQueue.pollFirst()
                        left = uploadQueue.size
                    }
                    val current = item ?: break
                    postMain {
                        _uiState.update {
                            it.copy(uploadQueue = UploadQueueState(current.name, 0, "0% · Còn $left file chờ"))
                        }
                    }
                    var staged: File? = null
                    try {
                        staged = Uploader.stageToTempIfNeeded(appContext, current)
                        val tempFile = staged
                        val src = Link.StreamSource {
                            if (tempFile != null) tempFile.inputStream() else appContext.contentResolver.openInputStream(current.uri)
                        }
                        Link(base, key, fingerprint).send(
                            src, current.name, current.size, current.to, current.mode,
                            current.folder, current.batch, current.expected,
                            { pct, sentBytes ->
                                val fmtSent = Formatter.formatFileSize(appContext, sentBytes)
                                val fmtTotal = Formatter.formatFileSize(appContext, current.size)
                                val tail = if (left > 0) " · Còn $left file chờ" else ""
                                postMain {
                                    _uiState.update {
                                        it.copy(uploadQueue = UploadQueueState(current.name, pct, "$fmtSent / $fmtTotal$tail"))
                                    }
                                }
                            },
                            cancelUpload
                        )
                        sentCount++
                    } catch (e: Exception) {
                        if (!cancelUpload.get()) lastError = errorMessage(e)
                        if (e is SecurityException) break
                    } finally {
                        staged?.delete()
                    }
                }
            } finally {
                uploadActive = false
                val done = sentCount
                val err = lastError
                val canceled = cancelUpload.get()
                postMain {
                    val msg = when {
                        canceled -> "Đã hủy lượt gửi ($done file đã xong)"
                        err != null -> err
                        else -> "Đã đẩy xong $done file"
                    }
                    _uiState.update { it.copy(uploadQueue = null) }
                    toast(msg)
                    poll()
                }
            }
        }
    }

    fun cancelAllUploads() {
        cancelUpload.set(true)
        synchronized(queueLock) { uploadQueue.clear() }
    }

    /** Direct 1-tap download into Download/LanDrop (or user-selected receive folder) without picker friction */
    fun downloadItemDirect(item: TransferItem) {
        if (item.isLocalHostItem) {
            saveLocalCopyDirect(item.id, item.name)
            return
        }
        val resId = if (item.id.startsWith("library/")) item.id else "get/${item.id}"
        downloadResourceDirect(resId, item.name, isZip = false, zipBody = null)
    }

    fun downloadSharedEntryDirect(entry: SharedEntry, isLocalHost: Boolean) {
        if (isLocalHost) {
            val core = PhoneHostService.activeCore ?: return
            downloads.execute {
                val tmp = File.createTempFile("lsh", ".part", appContext.cacheDir)
                val event = try {
                    val sf = storageSink.openSharedFile(entry.rel)
                    storageSink.openStored(sf).use { inp -> tmp.outputStream().use { inp.copyTo(it, 65536) } }
                    val saved = storageSink.persistFile("", PhoneHostCore.clean(entry.name), tmp)
                    SnackbarEvent("Đã lưu ${saved.displayName}", "Mở") {
                        onOpenSavedFile?.invoke(saved.ref, saved.displayName)
                    }
                } catch (e: Exception) {
                    SnackbarEvent("Không lưu được ${entry.name}")
                } finally {
                    tmp.delete()
                }
                postMain { _snackbars.tryEmit(event) }
            }
            return
        }
        downloadResourceDirect(entry.url.removePrefix("/"), entry.name, isZip = false, zipBody = null)
    }

    fun downloadZipDirect(kind: String, value: String, title: String) {
        val cleanName = "${PhoneHostCore.clean(title).ifEmpty { "LanDrop" }}.zip"
        downloadResourceDirect("", cleanName, isZip = true, zipBody = JSONObject().put(kind, value))
    }

    fun downloadFilteredZip(items: List<TransferItem>) {
        val ids = JSONArray()
        val groups = JSONArray()
        for (it in items) {
            if (it.folderId.isNotEmpty()) groups.put(it.folderId)
            else if (it.id.isNotEmpty()) ids.put(it.id)
        }
        if (ids.length() == 0 && groups.length() == 0) return
        val payload = JSONObject()
            .put("ids", ids)
            .put("groups", groups)
            .put("search", _uiState.value.searchQuery.trim())
        downloadResourceDirect("", "LanDrop-All.zip", isZip = true, zipBody = payload)
    }

    private fun downloadResourceDirect(resourcePath: String, fileName: String, isZip: Boolean, zipBody: JSONObject?) {
        if (_uiState.value.isDownloading) {
            toast("Đang tải một file khác, chờ xong.")
            return
        }
        if (key.isEmpty()) return
        _uiState.update { it.copy(isDownloading = true) }
        toast("Đang tải $fileName…")
        downloads.execute {
            val temp = File.createTempFile("ld_dl", ".part", appContext.cacheDir)
            val event = try {
                val path = if (isZip) (Link(base, key, fingerprint).post("zip", zipBody) as String).substring(1) else resourcePath
                val conn = Link(base, key, fingerprint).open(path)
                try {
                    if (conn.responseCode != 200) throw java.io.IOException("HTTP ${conn.responseCode}")
                    conn.inputStream.use { inp -> temp.outputStream().use { inp.copyTo(it, 65536) } }
                } finally {
                    conn.disconnect()
                }
                val saved = storageSink.persistFile("", PhoneHostCore.clean(fileName), temp)
                SnackbarEvent("Đã lưu ${saved.displayName}", "Mở") {
                    onOpenSavedFile?.invoke(saved.ref, saved.displayName)
                }
            } catch (e: Exception) {
                SnackbarEvent(errorMessage(e))
            } finally {
                temp.delete()
            }
            postMain {
                _uiState.update { it.copy(isDownloading = false) }
                _snackbars.tryEmit(event)
                poll()
            }
        }
    }

    private fun saveLocalCopyDirect(storedId: String, fileName: String) {
        val core = PhoneHostService.activeCore ?: return
        val sf = core.storedFileById(storedId) ?: run {
            toast("File không còn trong phòng")
            return
        }
        downloads.execute {
            val temp = File.createTempFile("ld_cp", ".part", appContext.cacheDir)
            val event = try {
                storageSink.openStored(sf).use { inp -> temp.outputStream().use { inp.copyTo(it, 65536) } }
                val saved = storageSink.persistFile("", PhoneHostCore.clean(fileName), temp)
                SnackbarEvent("Đã lưu ${saved.displayName}", "Mở") {
                    onOpenSavedFile?.invoke(saved.ref, saved.displayName)
                }
            } catch (_: Exception) {
                SnackbarEvent("Không thể lưu $fileName")
            } finally {
                temp.delete()
            }
            postMain { _snackbars.tryEmit(event) }
        }
    }

    /** Optional Save-As picker using proper MIME type (avoids MIUI .bin suffix) */
    fun requestSaveAs(item: TransferItem) {
        if (_uiState.value.isDownloading) {
            toast("Đang tải một file khác, chờ hoàn tất.")
            return
        }
        pendingDownloadLocalHost = item.isLocalHostItem
        pendingDownloadId = if (item.isLocalHostItem) item.id else if (item.id.startsWith("library/")) item.id else "get/${item.id}"
        pendingDownloadName = item.name
        pendingZipPayload = null
        onSaveAsRequested?.invoke(item.name, AndroidStorageSink.detectMimeType(item.name))
    }

    fun saveToChosenDocument(destUri: Uri) {
        val local = pendingDownloadLocalHost
        val resId = pendingDownloadId
        val title = pendingDownloadName
        if (local) {
            val core = PhoneHostService.activeCore ?: return
            val sf = core.storedFileById(resId) ?: run {
                toast("File không còn trong phòng")
                return
            }
            downloads.execute {
                val res = try {
                    storageSink.openStored(sf).use { inp ->
                        appContext.contentResolver.openOutputStream(destUri, "w")?.use { inp.copyTo(it, 65536) }
                            ?: throw java.io.IOException()
                    }
                    "Đã lưu $title"
                } catch (_: Exception) {
                    "Không thể lưu $title"
                }
                postMain { toast(res) }
            }
            return
        }
        if (_uiState.value.isDownloading || key.isEmpty()) return
        val isZip = pendingZipPayload != null
        val zipBody = pendingZipPayload
        _uiState.update { it.copy(isDownloading = true) }
        toast("Đang tải về máy…")
        downloads.execute {
            val result = try {
                val resource = if (isZip) (Link(base, key, fingerprint).post("zip", zipBody) as String).substring(1) else resId
                val conn = Link(base, key, fingerprint).open(resource)
                try {
                    if (conn.responseCode != 200) throw java.io.IOException("HTTP ${conn.responseCode}")
                    conn.inputStream.use { input ->
                        appContext.contentResolver.openOutputStream(destUri, "w")?.use { output ->
                            input.copyTo(output, 65536)
                        } ?: throw java.io.IOException("Không mở được nơi lưu")
                    }
                } finally {
                    conn.disconnect()
                }
                "Đã lưu $title"
            } catch (e: Exception) {
                errorMessage(e)
            }
            postMain {
                _uiState.update { it.copy(isDownloading = false) }
                toast(result)
                poll()
            }
        }
    }

    fun getLocalStoredRefAndName(storedId: String): Pair<String, String>? {
        val sf = PhoneHostService.activeCore?.storedFileById(storedId) ?: return null
        return sf.ref to sf.displayName
    }

    fun askRevoke(item: TransferItem) {
        val isFolder = item.folderId.isNotEmpty()
        val field = if (isFolder) "folderId" else "id"
        val id = if (isFolder) item.folderId else item.id
        val title = if (isFolder) item.folder.substringBefore('/') else item.name
        _uiState.update { it.copy(revokePrompt = RevokePrompt(field, id, title, item.isLocalHostItem)) }
    }

    fun dismissRevokePrompt() {
        _uiState.update { it.copy(revokePrompt = null) }
    }

    fun confirmRevoke() {
        val p = _uiState.value.revokePrompt ?: return
        _uiState.update { it.copy(revokePrompt = null) }
        if (p.isLocalHost) {
            val core = PhoneHostService.activeCore ?: return
            tasks.execute {
                try {
                    Link("http://127.0.0.1:${core.port}", core.hostKey, "")
                        .post("revoke", JSONObject().put(p.field, p.id))
                    postMain {
                        syncHostSnapshot()
                        toast("Đã xóa khỏi phòng")
                    }
                } catch (_: Exception) {
                    postMain { toast("Không thể thu hồi mục này") }
                }
            }
            return
        }
        tasks.execute {
            try {
                Link(base, key, fingerprint).post("revoke", JSONObject().put(p.field, p.id))
                postMain {
                    toast("Đã thu hồi khỏi phiên gửi")
                    poll()
                }
            } catch (e: Exception) {
                postMain { toast(errorMessage(e)) }
            }
        }
    }

    fun openFolderChildren(item: TransferItem, start: Int = 0) {
        val title = item.folder.substringBefore('/').ifEmpty { item.name }
        if (item.batchChildren.isNotEmpty() && item.count <= 60) {
            _uiState.update {
                it.copy(folderChildrenModal = FolderChildrenState(item.folderId, title, item.batchChildren, 0, item.batchChildren.size, false, null, item.isLocalHostItem))
            }
            return
        }
        _uiState.update {
            it.copy(folderChildrenModal = FolderChildrenState(item.folderId, title, emptyList(), start, item.count, true, null, item.isLocalHostItem))
        }
        tasks.execute {
            try {
                val link = if (item.isLocalHostItem) {
                    val core = PhoneHostService.activeCore ?: throw IllegalStateException()
                    Link("http://127.0.0.1:${core.port}", core.hostKey, "")
                } else {
                    Link(base, key, fingerprint)
                }
                val page = link.post("children", JSONObject().put("folderId", item.folderId).put("start", start)) as JSONArray
                val list = ArrayList<TransferItem>()
                for (i in 0 until page.length()) {
                    val x = page.optJSONObject(i) ?: continue
                    list.add(
                        TransferItem(
                            stableKey = "${x.optString("id")}_$i",
                            mine = item.mine,
                            sender = item.sender,
                            targetLabel = item.targetLabel,
                            mode = item.mode,
                            folder = x.optString("folder"),
                            folderId = item.folderId,
                            id = x.optString("id"),
                            name = x.optString("name"),
                            size = x.optLong("size"),
                            text = "",
                            count = 1,
                            expected = 0,
                            totalBytes = x.optLong("size"),
                            batchChildren = emptyList(),
                            isLocalHostItem = item.isLocalHostItem
                        )
                    )
                }
                postMain {
                    _uiState.update { s ->
                        s.copy(folderChildrenModal = s.folderChildrenModal?.copy(items = list, start = start, loading = false, error = null))
                    }
                }
            } catch (e: Exception) {
                postMain {
                    _uiState.update { s ->
                        s.copy(folderChildrenModal = s.folderChildrenModal?.copy(loading = false, error = errorMessage(e)))
                    }
                }
            }
        }
    }

    fun closeFolderChildren() {
        _uiState.update { it.copy(folderChildrenModal = null) }
    }

    fun browseShared(folder: String, localHost: Boolean = false) {
        _uiState.update {
            it.copy(
                sharedFolderModal = SharedFolderState(
                    path = folder,
                    loading = true,
                    error = null,
                    writable = localHost || it.libraryMode == "write",
                    entries = emptyList(),
                    isLocalHost = localHost
                )
            )
        }
        tasks.execute {
            try {
                val list = if (localHost) {
                    storageSink.listShared(folder).map { n ->
                        SharedEntry(n.name, n.rel, n.rel, n.dir)
                    }
                } else {
                    val arr = Link(base, key, fingerprint).post("browse", JSONObject().put("dir", folder)) as JSONArray
                    ArrayList<SharedEntry>(arr.length()).apply {
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            add(SharedEntry(o.optString("name"), o.optString("rel"), o.optString("url"), o.optBoolean("dir")))
                        }
                    }
                }
                postMain {
                    _uiState.update { s ->
                        s.copy(
                            sharedFolderModal = SharedFolderState(
                                path = folder,
                                loading = false,
                                error = null,
                                writable = localHost || s.libraryMode == "write",
                                entries = list,
                                isLocalHost = localHost
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                postMain {
                    _uiState.update { s ->
                        s.copy(
                            sharedFolderModal = SharedFolderState(
                                path = folder,
                                loading = false,
                                error = errorMessage(e),
                                writable = localHost || s.libraryMode == "write",
                                entries = emptyList(),
                                isLocalHost = localHost
                            )
                        )
                    }
                }
            }
        }
    }

    fun closeSharedModal() {
        _uiState.update { it.copy(sharedFolderModal = null) }
    }

    fun enableBackupWithTree(uri: Uri) {
        try {
            if (uri.toString() != prefs.getString("tree", "")) disableBackup()
            appContext.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            prefs.edit().putString("tree", uri.toString()).apply()
            Backup.schedule(appContext, _uiState.value.backupChargingOnly)
            _uiState.update { it.copy(backupEnabled = true) }
            runBackupNow()
        } catch (_: Exception) {
            toast("Chưa thể cấp quyền thư mục sao lưu")
        }
    }

    fun runBackupNow() {
        if (!_uiState.value.isTrusted) {
            toast("Quét QR trong app, rồi bật Ghi nhớ máy trên PC")
            return
        }
        downloads.execute {
            val msg = try {
                val count = Backup.sync(appContext)
                "Đã sao lưu $count file mới"
            } catch (e: Exception) {
                errorMessage(e)
            }
            postMain {
                _uiState.update { it.copy(backupLastSummary = prefs.getString("last", "").orEmpty()) }
                toast(msg)
                poll()
            }
        }
    }

    fun disableBackup() {
        appContext.getSystemService(android.app.job.JobScheduler::class.java)?.cancel(Backup.ID)
        val tree = prefs.getString("tree", "").orEmpty()
        prefs.edit().remove("tree").remove("last").apply()
        if (tree.isNotEmpty()) {
            try { appContext.contentResolver.releasePersistableUriPermission(Uri.parse(tree), Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        }
        _uiState.update { it.copy(backupEnabled = false, backupLastSummary = "") }
    }

    fun errorMessage(e: Exception): String {
        return when (e) {
            is SecurityException -> "PIN sai hoặc phiên đã hết hạn. Vui lòng ghép đôi lại."
            is ProtocolException -> e.message ?: "Yêu cầu chưa được chấp nhận."
            else -> "Không kết nối được thiết bị. Kiểm tra Wi-Fi/Hotspot và địa chỉ IP."
        }
    }

    fun notifyInfo(message: String) {
        toast(message)
    }

    fun formatSize(bytes: Long): String = Formatter.formatFileSize(appContext, bytes.coerceAtLeast(0L))

    private fun toast(message: String) {
        _snackbars.tryEmit(SnackbarEvent(message))
    }

    private fun postMain(fn: () -> Unit) {
        timer.post(fn)
    }
}
