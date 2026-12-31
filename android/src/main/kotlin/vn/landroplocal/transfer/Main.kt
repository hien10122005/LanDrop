package vn.landroplocal.transfer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.ImageLoader
import kotlinx.coroutines.launch
import vn.landroplocal.transfer.host.AndroidStorageSink
import vn.landroplocal.transfer.ui.components.LanBrandLogo
import vn.landroplocal.transfer.ui.components.TabularText
import vn.landroplocal.transfer.ui.screens.ConfirmDialogs
import vn.landroplocal.transfer.ui.screens.ConnectScreen
import vn.landroplocal.transfer.ui.screens.FilesScreen
import vn.landroplocal.transfer.ui.screens.FolderChildrenSheet
import vn.landroplocal.transfer.ui.screens.ImagePreviewDialog
import vn.landroplocal.transfer.ui.screens.MultiRecipientSheet
import vn.landroplocal.transfer.ui.screens.QrDialogs
import vn.landroplocal.transfer.ui.screens.SendTextDialog
import vn.landroplocal.transfer.ui.screens.ServerScreen
import vn.landroplocal.transfer.ui.screens.SettingsScreen
import vn.landroplocal.transfer.ui.screens.SharedFolderSheet
import vn.landroplocal.transfer.ui.theme.LanSpacing
import vn.landroplocal.transfer.ui.theme.LanTheme
import vn.landroplocal.transfer.ui.theme.LanDropTheme

class Main : ComponentActivity() {
    private lateinit var controller: LanDropController
    private var currentSaveMime: String = "*/*"
    private var appVersionName: String = "3.7"

    private var transientNotifier: ((String) -> Unit)? = null

    private val pickFilesLauncher = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (!uris.isNullOrEmpty()) controller.sendPickedFiles(uris)
    }

    private val pickUploadFolderLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) controller.sendPickedFolder(uri)
    }

    private val createDocumentLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument(currentSaveMime)) { uri ->
        if (uri != null) controller.saveToChosenDocument(uri)
    }

    private val pickReceiveFolderLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) controller.setReceiveFolderTree(uri)
    }

    private val pickSharedFolderLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) controller.setHostSharedTree(uri)
    }

    private val pickBackupFolderLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) controller.enableBackupWithTree(uri)
    }

    private val scanLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val raw = res.data?.getStringExtra("link").orEmpty()
        if (res.resultCode == RESULT_OK && raw.isNotEmpty()) {
            controller.handleQrResult(raw)
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchScanner()
        else showTransientMessage("Chưa cấp quyền camera. Bạn có thể nhập IP và PIN.")
    }

    private val notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        controller.startPhoneHost()
    }

    private fun showTransientMessage(msg: String) {
        transientNotifier?.invoke(msg)
    }

    private fun launchScanner() {
        scanLauncher.launch(Intent(this, Scan::class.java))
    }

    private fun requestScanQr() {
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchScanner()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun requestStartPhoneHost() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            controller.startPhoneHost()
        }
    }

    private fun openRefExternally(ref: String, name: String) {
        val intent = AndroidStorageSink.buildViewIntent(this, ref, name)
        if (intent != null) {
            try {
                startActivity(intent)
                return
            } catch (_: Exception) {}
        }
        showTransientMessage("Không có app mở trực tiếp $name — file nằm trong thư mục lưu.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        appVersionName = runCatching {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).versionName ?: "3.7"
        }.getOrDefault("3.7")

        controller = LanDropController(applicationContext)
        controller.captureShareIntent(intent)
        controller.onSaveAsRequested = { fileName, mime ->
            currentSaveMime = mime
            createDocumentLauncher.launch(fileName)
        }
        controller.onOpenSavedFile = { ref, name ->
            openRefExternally(ref, name)
        }

        setContent {
            val state by controller.uiState.collectAsState()
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            // Session-scoped Coil ImageLoader (supports pinned TLS certificates & cleans up on disconnect)
            val appCtx = LocalContext.current.applicationContext
            var previousLoader by remember { mutableStateOf<ImageLoader?>(null) }
            val activeLoader = remember(state.mediaSessionVersion, state.baseUrl, state.isConnected) {
                val (b, k, fp) = controller.currentMediaCredentials()
                MediaPreviewHelper.buildImageLoader(appCtx, b, k, fp)
            }
            LaunchedEffect(activeLoader) {
                if (previousLoader != null && previousLoader !== activeLoader) {
                    MediaPreviewHelper.clearSessionCache(previousLoader)
                }
                previousLoader = activeLoader
                Coil.setImageLoader(activeLoader)
            }
            DisposableEffect(Unit) {
                onDispose {
                    MediaPreviewHelper.clearSessionCache(previousLoader)
                }
            }

            DisposableEffect(Unit) {
                transientNotifier = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                onDispose { transientNotifier = null }
            }

            LaunchedEffect(Unit) {
                controller.snackbars.collect { ev ->
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val res = snackbarHostState.showSnackbar(
                        message = ev.message,
                        actionLabel = ev.actionLabel,
                        duration = if (ev.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) ev.onAction?.invoke()
                }
            }

            val dark = when (state.themeMode) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            var previewOpen by remember { mutableStateOf(false) }

            LaunchedEffect(dark, previewOpen) {
                val darkBars = dark || previewOpen
                enableEdgeToEdge(
                    statusBarStyle = if (darkBars) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkBars) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
            }

            LaunchedEffect(state.uploadQueue != null, state.hostIncoming.isNotEmpty()) {
                if (state.uploadQueue != null || state.hostIncoming.isNotEmpty()) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LanDropTheme(darkTheme = dark, dynamicColor = state.dynamicColor) {
                LanDropAppScaffold(
                    state = state,
                    appVersionName = appVersionName,
                    snackbarHostState = snackbarHostState,
                    controller = controller,
                    onPreviewOpenChange = { previewOpen = it },
                    onScanQr = ::requestScanQr,
                    onStartHosting = ::requestStartPhoneHost,
                    onPickFiles = { forServer, mode, folder, dest ->
                        controller.pendingUploadPick = PendingFilePick(forServer, mode, folder, dest)
                        pickFilesLauncher.launch(arrayOf("*/*"))
                    },
                    onPickUploadFolder = { forServer, dest ->
                        controller.pendingUploadPick = PendingFilePick(forServer, "send", "", dest)
                        pickUploadFolderLauncher.launch(null)
                    },
                    onPickReceiveFolder = { pickReceiveFolderLauncher.launch(null) },
                    onPickSharedFolder = { pickSharedFolderLauncher.launch(null) },
                    onPickBackupFolder = { pickBackupFolderLauncher.launch(null) },
                    onOpenLocalStored = { item ->
                        val pair = controller.getLocalStoredRefAndName(item.id)
                        if (pair != null) openRefExternally(pair.first, pair.second)
                        else controller.downloadItemDirect(item)
                    },
                    onOpenWebUrl = { href ->
                        try {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(href)))
                        } catch (_: Exception) {
                            showTransientMessage("Không mở được liên kết.")
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        controller.captureShareIntent(intent)
        setIntent(Intent(Intent.ACTION_MAIN))
    }

    override fun onResume() {
        super.onResume()
        controller.onResume()
    }

    override fun onPause() {
        controller.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        controller.destroy()
        super.onDestroy()
    }
}

private data class NavTabSpec(
    val tab: NavTab,
    val label: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanDropAppScaffold(
    state: LanDropUiState,
    appVersionName: String,
    snackbarHostState: SnackbarHostState,
    controller: LanDropController,
    onPreviewOpenChange: (Boolean) -> Unit,
    onScanQr: () -> Unit,
    onStartHosting: () -> Unit,
    onPickFiles: (Boolean, String, String, Any) -> Unit,
    onPickUploadFolder: (Boolean, Any) -> Unit,
    onPickReceiveFolder: () -> Unit,
    onPickSharedFolder: () -> Unit,
    onPickBackupFolder: () -> Unit,
    onOpenLocalStored: (TransferItem) -> Unit,
    onOpenWebUrl: (String) -> Unit
) {
    val isWide = LocalConfiguration.current.screenWidthDp >= 600
    val palette = LanTheme.palette
    var previewItem by remember { mutableStateOf<TransferItem?>(null) }

    LaunchedEffect(previewItem) {
        onPreviewOpenChange(previewItem != null)
    }

    LaunchedEffect(state.isConnected, state.isHosting) {
        val current = previewItem ?: return@LaunchedEffect
        if ((current.isLocalHostItem && !state.isHosting) || (!current.isLocalHostItem && !state.isConnected)) {
            previewItem = null
        }
    }

    val handleQuickQrTap: () -> Unit = {
        when {
            !state.isConnected -> onScanQr()
            state.uploadQueue != null -> {
                controller.selectTab(NavTab.CONNECT)
                controller.notifyInfo("Đang đẩy file — hủy hoặc chờ xong trước khi quét thiết bị mới")
            }
            else -> controller.setRescanConfirmDialog(true)
        }
    }

    BackHandler(
        enabled = previewItem != null ||
            state.showRescanConfirmDialog ||
            state.showQrZoomDialog ||
            state.showApkQrDialog ||
            state.sharedFolderModal != null ||
            state.folderChildrenModal != null ||
            state.showMultiPicker ||
            state.showTextDialog ||
            (state.activeTab == NavTab.FILES && state.searchQuery.isNotEmpty()) ||
            state.activeTab != NavTab.CONNECT
    ) {
        when {
            previewItem != null -> previewItem = null
            state.showRescanConfirmDialog -> controller.setRescanConfirmDialog(false)
            state.showQrZoomDialog -> controller.setQrZoomDialog(false)
            state.showApkQrDialog -> controller.setApkQrDialog(false)
            state.sharedFolderModal != null -> controller.closeSharedModal()
            state.folderChildrenModal != null -> controller.closeFolderChildren()
            state.showMultiPicker -> controller.closeMultiPicker()
            state.showTextDialog -> controller.closeTextDialog()
            state.activeTab == NavTab.FILES && state.searchQuery.isNotEmpty() -> controller.onSearchQueryChanged("")
            state.activeTab != NavTab.CONNECT -> controller.selectTab(NavTab.CONNECT)
        }
    }

    val navItems = listOf(
        NavTabSpec(NavTab.CONNECT, "Kết nối", Icons.Rounded.SwapHoriz),
        NavTabSpec(NavTab.SERVER, "Máy chủ", Icons.Rounded.WifiTethering),
        NavTabSpec(NavTab.FILES, "Tệp tin", Icons.Rounded.FolderCopy),
        NavTabSpec(NavTab.SETTINGS, "Cài đặt", Icons.Rounded.Settings)
    )

    val filesBadgeCount = if (state.historyShowHostRoom && state.isHosting) state.hostItems.size
    else if (state.isConnected) state.remoteItems.size else state.hostItems.size

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = palette.snackbarBg,
                    contentColor = palette.snackbarInk,
                    actionColor = palette.snackbarAction,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LanBrandLogo(size = 32.dp)
                        Text(
                            text = "LanDrop",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                    }
                },
                actions = {
                    val (pillLabel, dotColor, pillBg, pillInk) = when {
                        state.activeTab == NavTab.SERVER && state.isHosting -> QuadStatus(
                            "PIN ${state.hostPin}",
                            palette.emeraldOk,
                            palette.emeraldSoft,
                            palette.onEmeraldSoft
                        )
                        state.isConnected -> QuadStatus(
                            state.hostDisplayName.ifBlank { "Đã nối" },
                            palette.skyAccent,
                            palette.skySoft,
                            palette.onSkySoft
                        )
                        state.isHosting -> QuadStatus(
                            "Máy chủ bật",
                            palette.emeraldOk,
                            palette.emeraldSoft,
                            palette.onEmeraldSoft
                        )
                        else -> QuadStatus(
                            "Sẵn sàng",
                            palette.amberAccent,
                            palette.amberSoft,
                            palette.onAmberSoft
                        )
                    }
                    Surface(
                        color = pillBg,
                        shape = CircleShape,
                        modifier = Modifier.padding(end = LanSpacing.md)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            TabularText(
                                text = pillLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = pillInk,
                                mono = state.activeTab == NavTab.SERVER && state.isHosting,
                                maxLines = 1,
                                modifier = Modifier.widthIn(max = 156.dp)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
            )
        },
        bottomBar = {
            if (!isWide) {
                LanBottomNavWithCenterQr(
                    navItems = navItems,
                    activeTab = state.activeTab,
                    filesBadgeCount = filesBadgeCount,
                    onSelectTab = controller::selectTab,
                    onCenterQrClick = handleQuickQrTap
                )
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            if (isWide) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    header = {
                        Spacer(Modifier.height(LanSpacing.sm))
                        FloatingActionButton(
                            onClick = handleQuickQrTap,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White,
                            shape = CircleShape,
                            elevation = FloatingActionButtonDefaults.elevation(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = "Quét mã QR"
                            )
                        }
                        Spacer(Modifier.height(LanSpacing.sm))
                    }
                ) {
                    navItems.forEach { spec ->
                        NavigationRailItem(
                            selected = state.activeTab == spec.tab,
                            onClick = { controller.selectTab(spec.tab) },
                            icon = {
                                if (spec.tab == NavTab.FILES && filesBadgeCount > 0) {
                                    BadgedBox(badge = { Badge { Text(filesBadgeCount.coerceAtMost(99).toString()) } }) {
                                        Icon(spec.icon, contentDescription = null)
                                    }
                                } else {
                                    Icon(spec.icon, contentDescription = null)
                                }
                            },
                            label = { Text(spec.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                val resolveThumb: (TransferItem) -> Any? = { item -> controller.resolveThumbnailModel(item, forLightbox = false) }
                val openPreview: (TransferItem) -> Unit = { item -> previewItem = item }

                when (state.activeTab) {
                    NavTab.CONNECT -> ConnectScreen(
                        state = state,
                        formatSize = controller::formatSize,
                        resolveThumbnail = resolveThumb,
                        onPreviewImage = openPreview,
                        onScanQr = onScanQr,
                        onDiscover = controller::discover,
                        onSelectDiscoveredIp = controller::onIpChanged,
                        onIpChange = controller::onIpChanged,
                        onPinChange = controller::onPinChanged,
                        onConnectPin = controller::connectWithPin,
                        onJumpToServer = { controller.selectTab(NavTab.SERVER) },
                        onSelectRecipient = controller::selectSingleRecipient,
                        onOpenMultiPicker = { controller.openMultiPicker(forServer = false) },
                        onPickFiles = { onPickFiles(false, "send", "", controller.currentClientTargetPayload()) },
                        onPickFolder = { onPickUploadFolder(false, controller.currentClientTargetPayload()) },
                        onOpenTextDialog = { controller.openTextDialog(forServer = false) },
                        onSendClipboard = {
                            val clip = controller.readClipboard()
                            if (clip == null) controller.notifyInfo("Clipboard đang trống.")
                            else controller.sendText(clip, forServer = false)
                        },
                        onCancelUploads = controller::cancelAllUploads,
                        onOpenSharedLibrary = { controller.browseShared("", localHost = false) },
                        onOpenSettings = { controller.selectTab(NavTab.SETTINGS) },
                        onAskDisconnect = { controller.setDisconnectDialog(true) },
                        onDownloadItem = controller::downloadItemDirect,
                        onSaveAsItem = controller::requestSaveAs,
                        onDownloadZip = { item ->
                            controller.downloadZipDirect("folderId", item.folderId, item.folder.substringBefore('/'))
                        },
                        onViewFolderChildren = { item -> controller.openFolderChildren(item) },
                        onCopyText = { txt -> controller.copyToClipboard("LanDrop", txt) },
                        onOpenLink = onOpenWebUrl,
                        onAskRevoke = controller::askRevoke,
                        onSendShareIntent = { controller.sendPendingShare(preferServer = false) },
                        onDismissShareIntent = controller::dismissShareBanner,
                        onJumpToFiles = {
                            controller.setHistorySourceHostRoom(false)
                            controller.selectTab(NavTab.FILES)
                        }
                    )

                    NavTab.SERVER -> ServerScreen(
                        state = state,
                        formatSize = controller::formatSize,
                        resolveThumbnail = resolveThumb,
                        onPreviewImage = openPreview,
                        onStartHosting = onStartHosting,
                        onStopHosting = controller::stopPhoneHost,
                        onResetRoom = controller::resetPhoneHostRoom,
                        onRefreshEndpoints = controller::syncHostSnapshot,
                        onSelectEndpoint = controller::selectEndpoint,
                        onZoomQr = { controller.setQrZoomDialog(true) },
                        onOpenApkQr = { controller.setApkQrDialog(true) },
                        onCopyPin = { txt -> controller.copyToClipboard("LanDrop PIN", txt) },
                        onCopyUrl = { txt -> controller.copyToClipboard("LanDrop URL", txt) },
                        onSelectRecipient = controller::selectHostSingleRecipient,
                        onOpenMultiPicker = { controller.openMultiPicker(forServer = true) },
                        onPickFiles = { onPickFiles(true, "send", "", controller.currentHostTargetPayload()) },
                        onPickFolder = { onPickUploadFolder(true, controller.currentHostTargetPayload()) },
                        onOpenTextDialog = { controller.openTextDialog(forServer = true) },
                        onSendClipboard = {
                            val clip = controller.readClipboard()
                            if (clip == null) controller.notifyInfo("Clipboard đang trống.")
                            else controller.sendText(clip, forServer = true)
                        },
                        onSetClientMode = controller::setHostClientMode,
                        onKickClient = controller::kickHostClient,
                        onSetSharedMode = controller::setHostSharedMode,
                        onPickSharedFolder = onPickSharedFolder,
                        onResetSharedFolderDefault = controller::resetHostSharedTree,
                        onOpenSharedBrowser = { controller.browseShared("", localHost = true) },
                        onPickReceiveFolder = onPickReceiveFolder,
                        onResetReceiveFolderDefault = controller::resetReceiveFolderDefault,
                        onOpenLocalItem = onOpenLocalStored,
                        onDownloadLocalCopy = controller::downloadItemDirect,
                        onSaveAsLocalItem = controller::requestSaveAs,
                        onViewFolderChildren = { item -> controller.openFolderChildren(item) },
                        onCopyText = { txt -> controller.copyToClipboard("LanDrop", txt) },
                        onOpenLink = onOpenWebUrl,
                        onAskRevoke = controller::askRevoke,
                        onSendShareIntent = { controller.sendPendingShare(preferServer = true) },
                        onDismissShareIntent = controller::dismissShareBanner,
                        onJumpToFiles = {
                            controller.setHistorySourceHostRoom(true)
                            controller.selectTab(NavTab.FILES)
                        }
                    )

                    NavTab.FILES -> FilesScreen(
                        state = state,
                        formatSize = controller::formatSize,
                        resolveThumbnail = resolveThumb,
                        onPreviewImage = openPreview,
                        onFilterChange = controller::setHistoryFilter,
                        onSearchChange = controller::onSearchQueryChanged,
                        onSwitchSource = controller::setHistorySourceHostRoom,
                        onDownloadRemoteItem = controller::downloadItemDirect,
                        onSaveAsItem = controller::requestSaveAs,
                        onOpenLocalItem = onOpenLocalStored,
                        onDownloadLocalCopy = controller::downloadItemDirect,
                        onDownloadFolderZip = { item ->
                            controller.downloadZipDirect("folderId", item.folderId, item.folder.substringBefore('/'))
                        },
                        onDownloadAllZip = { list -> controller.downloadFilteredZip(list) },
                        onViewFolderChildren = { item -> controller.openFolderChildren(item) },
                        onCopyText = { txt -> controller.copyToClipboard("LanDrop", txt) },
                        onOpenLink = onOpenWebUrl,
                        onAskRevoke = controller::askRevoke,
                        onGoConnect = { controller.selectTab(NavTab.CONNECT) },
                        onGoServer = { controller.selectTab(NavTab.SERVER) }
                    )

                    NavTab.SETTINGS -> SettingsScreen(
                        state = state,
                        appVersionName = appVersionName,
                        onDeviceNameChange = controller::onDeviceNameChanged,
                        onSaveDeviceName = controller::saveDeviceName,
                        onPickReceiveFolder = onPickReceiveFolder,
                        onResetReceiveFolderDefault = controller::resetReceiveFolderDefault,
                        onThemeMode = controller::setThemeMode,
                        onDynamicColor = controller::setDynamicColor,
                        onBackupChargingOnly = controller::setBackupChargingOnly,
                        onPickBackupFolder = onPickBackupFolder,
                        onRunBackupNow = controller::runBackupNow,
                        onDisableBackup = controller::disableBackup,
                        onRefreshNetwork = {
                            controller.refreshEndpointsOnly()
                            controller.notifyInfo("Đã làm mới địa chỉ mạng LAN")
                        }
                    )
                }
            }
        }
    }

        previewItem?.let { item ->
            val fullModel = controller.resolveThumbnailModel(item, forLightbox = true)
            ImagePreviewDialog(
                item = item,
                model = fullModel,
                formatSize = controller::formatSize,
                onPrimarySave = {
                    previewItem = null
                    controller.downloadItemDirect(item)
                },
                onSaveAs = {
                    previewItem = null
                    controller.requestSaveAs(item)
                },
                onOpenExternal = {
                    previewItem = null
                    onOpenLocalStored(item)
                },
                onDismiss = { previewItem = null }
            )
        }
    }

    if (state.showTextDialog) {
        SendTextDialog(
            readClipboard = controller::readClipboard,
            onEmptyClipboard = { controller.notifyInfo("Clipboard đang trống.") },
            onDismiss = controller::closeTextDialog,
            onSend = { msg -> controller.sendText(msg) }
        )
    }

    if (state.showMultiPicker) {
        MultiRecipientSheet(
            state = state,
            onApply = controller::applyMultiRecipients,
            onDismiss = controller::closeMultiPicker
        )
    }

    state.sharedFolderModal?.let { modal ->
        SharedFolderSheet(
            modal = modal,
            onNavigate = { rel -> controller.browseShared(rel, modal.isLocalHost) },
            onDownloadZip = { dir ->
                controller.downloadZipDirect("directory", dir, dir.ifEmpty { "LanDrop" }.substringAfterLast('/'))
            },
            onDownloadEntry = { entry ->
                controller.downloadSharedEntryDirect(entry, modal.isLocalHost)
            },
            onUploadIntoFolder = { dir ->
                if (modal.isLocalHost) {
                    onPickFiles(true, "shared", dir, "host")
                } else {
                    onPickFiles(false, "shared", dir, "host")
                }
            },
            onDismiss = controller::closeSharedModal
        )
    }

    state.folderChildrenModal?.let { modal ->
        FolderChildrenSheet(
            modal = modal,
            formatSize = controller::formatSize,
            onPage = { nextStart ->
                controller.openFolderChildren(
                    TransferItem(
                        stableKey = modal.folderId,
                        mine = false,
                        sender = "",
                        targetLabel = "",
                        mode = "send",
                        folder = modal.title,
                        folderId = modal.folderId,
                        id = "",
                        name = modal.title,
                        size = 0L,
                        text = "",
                        count = modal.totalCount,
                        expected = 0,
                        totalBytes = 0L,
                        batchChildren = emptyList(),
                        isLocalHostItem = modal.isLocalHost
                    ),
                    nextStart
                )
            },
            onSaveChild = { child ->
                if (child.isLocalHostItem) onOpenLocalStored(child)
                else controller.downloadItemDirect(child)
            },
            onDismiss = controller::closeFolderChildren
        )
    }

    QrDialogs(
        state = state,
        onCopy = { txt -> controller.copyToClipboard("LanDrop", txt) },
        onDismissZoom = { controller.setQrZoomDialog(false) },
        onDismissApk = { controller.setApkQrDialog(false) }
    )

    ConfirmDialogs(
        showDisconnect = state.showDisconnectDialog,
        showRescanConfirm = state.showRescanConfirmDialog,
        revokePrompt = state.revokePrompt,
        onConfirmDisconnect = controller::disconnectClient,
        onDismissDisconnect = { controller.setDisconnectDialog(false) },
        onConfirmRescan = {
            controller.disconnectClient()
            controller.selectTab(NavTab.CONNECT)
            onScanQr()
        },
        onDismissRescan = { controller.setRescanConfirmDialog(false) },
        onConfirmRevoke = controller::confirmRevoke,
        onDismissRevoke = controller::dismissRevokePrompt
    )
}

private data class QuadStatus(
    val label: String,
    val dot: Color,
    val bg: Color,
    val ink: Color
)

@Composable
private fun LanBottomNavWithCenterQr(
    navItems: List<NavTabSpec>,
    activeTab: NavTab,
    filesBadgeCount: Int,
    onSelectTab: (NavTab) -> Unit,
    onCenterQrClick: () -> Unit
) {
    val palette = LanTheme.palette
    val barShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = barShape,
            border = BorderStroke(1.dp, palette.cardBorder),
            shadowElevation = if (palette.isDark) 0.dp else 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                BottomNavTabSlot(
                    spec = navItems[0],
                    selected = activeTab == navItems[0].tab,
                    badgeCount = 0,
                    onClick = { onSelectTab(navItems[0].tab) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavTabSlot(
                    spec = navItems[1],
                    selected = activeTab == navItems[1].tab,
                    badgeCount = 0,
                    onClick = { onSelectTab(navItems[1].tab) },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(68.dp))
                BottomNavTabSlot(
                    spec = navItems[2],
                    selected = activeTab == navItems[2].tab,
                    badgeCount = filesBadgeCount,
                    onClick = { onSelectTab(navItems[2].tab) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavTabSlot(
                    spec = navItems[3],
                    selected = activeTab == navItems[3].tab,
                    badgeCount = 0,
                    onClick = { onSelectTab(navItems[3].tab) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Raised central quick-scan QR button (matches reference floating center circle)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .navigationBarsPadding()
                .offset(y = (-14).dp)
                .size(62.dp)
                .shadow(
                    elevation = if (palette.isDark) 8.dp else 12.dp,
                    shape = CircleShape,
                    ambientColor = palette.heroStart,
                    spotColor = palette.heroStart
                )
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(4.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(palette.heroBrush)
                    .clickable(role = Role.Button, onClick = onCenterQrClick)
                    .semantics { contentDescription = "Quét mã QR" }
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomNavTabSlot(
    spec: NavTabSpec,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeInk = MaterialTheme.colorScheme.primary
    val inactiveInk = MaterialTheme.colorScheme.onSurfaceVariant
    val tint = if (selected) activeInk else inactiveInk

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (selected) activeInk.copy(alpha = 0.12f) else Color.Transparent)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            if (badgeCount > 0) {
                BadgedBox(badge = { Badge { Text(badgeCount.coerceAtMost(99).toString()) } }) {
                    Icon(spec.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                }
            } else {
                Icon(spec.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = spec.label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
