package vn.landroplocal.transfer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.landroplocal.transfer.LanDropUiState
import vn.landroplocal.transfer.MediaPreviewHelper
import vn.landroplocal.transfer.TransferItem
import vn.landroplocal.transfer.ui.components.ConnectHeroArtwork
import vn.landroplocal.transfer.ui.components.GradientPillButton
import vn.landroplocal.transfer.ui.components.LanCardSurface
import vn.landroplocal.transfer.ui.components.MediaTransferCard
import vn.landroplocal.transfer.ui.components.OtpPinRow
import vn.landroplocal.transfer.ui.components.RadarDiscoveryCanvas
import vn.landroplocal.transfer.ui.components.SectionHeading
import vn.landroplocal.transfer.ui.components.SendComposerSection
import vn.landroplocal.transfer.ui.components.ShareIntentBanner
import vn.landroplocal.transfer.ui.components.SkyActionCircle
import vn.landroplocal.transfer.ui.components.TabularText
import vn.landroplocal.transfer.ui.components.UploadQueueBanner
import vn.landroplocal.transfer.ui.components.isReduceMotionEnabled
import vn.landroplocal.transfer.ui.theme.LanFonts
import vn.landroplocal.transfer.ui.theme.LanSpacing
import vn.landroplocal.transfer.ui.theme.LanTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectScreen(
    state: LanDropUiState,
    formatSize: (Long) -> String,
    resolveThumbnail: (TransferItem) -> Any?,
    onPreviewImage: (TransferItem) -> Unit,
    onScanQr: () -> Unit,
    onDiscover: () -> Unit,
    onSelectDiscoveredIp: (String) -> Unit,
    onIpChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onConnectPin: () -> Unit,
    onJumpToServer: () -> Unit,
    onSelectRecipient: (String) -> Unit,
    onOpenMultiPicker: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenTextDialog: () -> Unit,
    onSendClipboard: () -> Unit,
    onCancelUploads: () -> Unit,
    onOpenSharedLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onAskDisconnect: () -> Unit,
    onDownloadItem: (TransferItem) -> Unit,
    onSaveAsItem: (TransferItem) -> Unit,
    onDownloadZip: (TransferItem) -> Unit,
    onViewFolderChildren: (TransferItem) -> Unit,
    onCopyText: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onAskRevoke: (TransferItem) -> Unit,
    onSendShareIntent: () -> Unit,
    onDismissShareIntent: () -> Unit,
    onJumpToFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val palette = LanTheme.palette
    val reduceMotion = remember { isReduceMotionEnabled(context) }
    val listState = rememberLazyListState()

    LaunchedEffect(state.isConnected) {
        listState.scrollToItem(0)
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = LanSpacing.lg, end = LanSpacing.lg, top = LanSpacing.sm, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(LanSpacing.lg),
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        if (state.pendingShareUris.isNotEmpty() || state.pendingShareText.isNotEmpty()) {
            item(key = "share_banner") {
                val summary = if (state.pendingShareUris.isNotEmpty()) {
                    "Đã chọn ${state.pendingShareUris.size} file chia sẻ" +
                        if (state.isConnected) " — sẵn sàng gửi tới thiết bị đã chọn." else " — quét QR hoặc kết nối để gửi ngay."
                } else {
                    "Nội dung chia sẻ: ${state.pendingShareText.take(80)}"
                }
                ShareIntentBanner(
                    summary = summary,
                    primaryLabel = if (state.isConnected) "Gửi ngay" else "Quét QR",
                    onSend = { if (state.isConnected) onSendShareIntent() else onScanQr() },
                    onDismiss = onDismissShareIntent
                )
            }
        }

        if (!state.isConnected) {
            item(key = "connect_hero") {
                val heroShape = RoundedCornerShape(24.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = if (palette.isDark) 0.dp else 10.dp,
                            shape = heroShape,
                            ambientColor = palette.heroStart,
                            spotColor = palette.heroStart
                        )
                        .clip(heroShape)
                        .background(palette.heroBrush)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(LanSpacing.md)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(LanSpacing.md),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Kết nối tới PC hoặc điện thoại",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = palette.onHero,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    text = "Quét QR để ghép đôi tức thì có mã hóa TLS hoặc truyền qua Wi-Fi / Hotspot.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onHero.copy(alpha = 0.88f)
                                )
                            }
                            ConnectHeroArtwork()
                        }

                        GradientPillButton(
                            label = "Quét mã QR",
                            leadingIcon = Icons.Rounded.QrCodeScanner,
                            invertedWhite = true,
                            onClick = onScanQr,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item(key = "discover_card") {
                LanCardSurface(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(LanSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(LanSpacing.md)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(LanSpacing.md),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadarDiscoveryCanvas(
                                active = state.isDiscovering,
                                reduceMotion = reduceMotion
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Thiết bị cùng mạng",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when {
                                        state.isDiscovering -> "Đang dò tín hiệu LanDrop trên LAN…"
                                        state.discoveredIps.isNotEmpty() -> "Tìm thấy ${state.discoveredIps.size} thiết bị sẵn sàng"
                                        else -> "Nhấn Tìm lại hoặc nhập IP bên dưới"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                onClick = onDiscover,
                                enabled = !state.isDiscovering,
                                color = palette.skySoft,
                                shape = CircleShape,
                                modifier = Modifier.defaultMinSize(minWidth = LanSpacing.touchMin, minHeight = LanSpacing.touchMin)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = palette.onSkySoft,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (state.isDiscovering) "Đang tìm" else "Tìm lại",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.onSkySoft
                                    )
                                }
                            }
                        }

                        if (state.discoveredIps.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(LanSpacing.xs)
                            ) {
                                state.discoveredIps.forEach { ip ->
                                    val selected = state.ipInput.trim() == ip
                                    Surface(
                                        onClick = { onSelectDiscoveredIp(ip) },
                                        color = if (selected) palette.skyAccent else MaterialTheme.colorScheme.surfaceContainer,
                                        shape = CircleShape,
                                        modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Computer,
                                                contentDescription = null,
                                                tint = if (selected) palette.onSkyAccent else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            TabularText(
                                                text = ip,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) palette.onSkyAccent else MaterialTheme.colorScheme.onSurface,
                                                mono = true
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "pin_form") {
                LanCardSurface(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(LanSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(LanSpacing.md)
                    ) {
                        SectionHeading("Hoặc nhập IP và mã PIN")

                        if (state.connectError != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.connectError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(LanSpacing.md)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = state.ipInput,
                            onValueChange = onIpChange,
                            label = { Text("Địa chỉ IP (VD: 192.168.1.10)") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = LanFonts.Mono),
                            isError = state.ipError != null,
                            supportingText = state.ipError?.let { err -> { Text(err) } },
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Mã PIN 6 số",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.pinError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OtpPinRow(
                                value = state.pinInput,
                                onValueChange = onPinChange,
                                onDone = onConnectPin,
                                isError = state.pinError != null
                            )
                            if (state.pinError != null) {
                                Text(
                                    text = state.pinError,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        GradientPillButton(
                            label = if (state.isConnecting) "Đang kết nối…" else "Kết nối bằng PIN",
                            enabled = !state.isConnecting,
                            onClick = onConnectPin,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item(key = "switch_to_server") {
                LanCardSurface(
                    onClick = onJumpToServer,
                    cornerRadius = 20.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LanSpacing.md),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 68.dp)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.skySoft)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiTethering,
                                contentDescription = null,
                                tint = palette.skyAccent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Đặt máy này làm Máy chủ LanDrop",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Phát QR/PIN cho điện thoại hoặc trình duyệt PC nối trực tiếp",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        SkyActionCircle(
                            icon = Icons.Rounded.ChevronRight,
                            contentDescription = "Chuyển sang Máy chủ",
                            onClick = onJumpToServer,
                            size = 34.dp
                        )
                    }
                }
            }
        } else {
            item(key = "connected_hero") {
                val heroShape = RoundedCornerShape(24.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = if (palette.isDark) 0.dp else 10.dp,
                            shape = heroShape,
                            ambientColor = palette.heroStart,
                            spotColor = palette.heroStart
                        )
                        .clip(heroShape)
                        .background(palette.heroBrush)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(LanSpacing.md),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(palette.heroSoftOverlay)
                            ) {
                                Icon(
                                    imageVector = if (state.hostKind == "phone") Icons.Rounded.Smartphone else Icons.Rounded.Computer,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.hostDisplayName.ifBlank { "Đã ghép đôi" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.onHero,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (state.hostKind == "phone") "Đang kết nối tới điện thoại" else "Đang kết nối tới máy tính",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.onHero.copy(alpha = 0.85f),
                                    maxLines = 1
                                )
                            }
                            Surface(
                                onClick = onAskDisconnect,
                                color = palette.heroSoftOverlay,
                                border = BorderStroke(1.dp, Color(0x38FFFFFF)),
                                shape = CircleShape,
                                modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "Ngắt",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.onHero,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Surface(
                            color = palette.heroSoftOverlay,
                            border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TabularText(
                                text = state.statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onHero,
                                mono = true,
                                maxLines = 2,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            item(key = "connected_composer") {
                SendComposerSection(
                    recipients = state.recipients,
                    selectedRecipientId = state.selectedRecipientId,
                    multiRecipientIds = state.multiRecipientIds,
                    onSelectRecipient = onSelectRecipient,
                    onOpenMultiPicker = onOpenMultiPicker,
                    onPickFiles = onPickFiles,
                    onPickFolder = onPickFolder,
                    onOpenTextDialog = onOpenTextDialog,
                    onSendClipboard = onSendClipboard
                )
            }

            if (state.uploadQueue != null || !reduceMotion) {
                item(key = "upload_queue") {
                    if (reduceMotion) {
                        state.uploadQueue?.let { q ->
                            UploadQueueBanner(q.currentName, q.percent, q.detail, onCancelUploads)
                        }
                    } else {
                        AnimatedVisibility(visible = state.uploadQueue != null) {
                            state.uploadQueue?.let { q ->
                                UploadQueueBanner(q.currentName, q.percent, q.detail, onCancelUploads)
                            }
                        }
                    }
                }
            }

            if (state.libraryMode != "off" || state.hostKind == "pc") {
                item(key = "host_capabilities") {
                    Column(verticalArrangement = Arrangement.spacedBy(LanSpacing.sm)) {
                        if (state.libraryMode != "off") {
                            LanCardSurface(onClick = onOpenSharedLibrary, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(LanSpacing.md),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.skySoft)
                                    ) {
                                        Icon(Icons.Rounded.FolderShared, null, tint = palette.skyAccent)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Thư mục chung trên máy chủ", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = if (state.libraryMode == "write") "Đọc, tải xuống và tải file lên" else "Chỉ xem và tải xuống",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (state.hostKind == "pc") {
                            LanCardSurface(onClick = onOpenSettings, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(LanSpacing.md),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.amberSoft)
                                    ) {
                                        Icon(Icons.Rounded.PhotoLibrary, null, tint = palette.onAmberSoft)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Sao lưu ảnh & video về PC", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = when {
                                                state.backupEnabled -> "Đang bật · ${state.backupLastSummary.ifBlank { "Chờ chu kỳ đồng bộ" }}"
                                                state.isTrusted -> "Chưa bật · Chạm để chọn thư mục sao lưu"
                                                else -> "Chạm để mở cài đặt (cần Ghi nhớ máy trên PC)"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            if (state.remoteItems.isNotEmpty()) {
                val recent = state.remoteItems.take(4)
                item(key = "recent_head") {
                    SectionHeading(
                        title = "Hoạt động gần đây (${state.remoteItems.size})",
                        action = {
                            TextButton(
                                onClick = onJumpToFiles,
                                modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                            ) { Text("Xem tất cả") }
                        }
                    )
                }
                itemsIndexed(recent, key = { _, it -> "rc_${it.stableKey}" }) { _, item ->
                    val primaryFn = {
                        when {
                            item.folderId.isNotEmpty() -> onDownloadZip(item)
                            item.id.isNotEmpty() -> onDownloadItem(item)
                            else -> onCopyText(item.text)
                        }
                    }
                    MediaTransferCard(
                        item = item,
                        thumbnailModel = resolveThumbnail(item),
                        formatSize = formatSize,
                        onRowClick = {
                            if (MediaPreviewHelper.isPreviewableLightbox(item)) onPreviewImage(item)
                            else primaryFn()
                        },
                        onPrimaryAction = primaryFn,
                        onDownloadDirect = if (item.id.isNotEmpty() && item.folderId.isEmpty()) ({ onDownloadItem(item) }) else null,
                        onSaveAs = if (item.id.isNotEmpty() && item.folderId.isEmpty()) ({ onSaveAsItem(item) }) else null,
                        onOpenLocal = null,
                        onDownloadZip = if (item.folderId.isNotEmpty()) ({ onDownloadZip(item) }) else null,
                        onViewFolderChildren = if (item.folderId.isNotEmpty()) ({ onViewFolderChildren(item) }) else null,
                        onCopyText = if (item.id.isEmpty() && item.folderId.isEmpty()) ({ onCopyText(item.text) }) else null,
                        onOpenLink = onOpenLink,
                        onAskRevoke = { onAskRevoke(item) }
                    )
                }
            }
        }
    }
}
