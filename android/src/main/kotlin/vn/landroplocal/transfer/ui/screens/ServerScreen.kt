package vn.landroplocal.transfer.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.landroplocal.transfer.HostSharedMode
import vn.landroplocal.transfer.LanDropUiState
import vn.landroplocal.transfer.MediaPreviewHelper
import vn.landroplocal.transfer.R
import vn.landroplocal.transfer.RecipientOption
import vn.landroplocal.transfer.TransferItem
import vn.landroplocal.transfer.host.PhoneHostCore
import vn.landroplocal.transfer.ui.components.ActionOutlinedButton
import vn.landroplocal.transfer.ui.components.ActionTonalButton
import vn.landroplocal.transfer.ui.components.GradientPillButton
import vn.landroplocal.transfer.ui.components.LanCardSurface
import vn.landroplocal.transfer.ui.components.MediaTransferCard
import vn.landroplocal.transfer.ui.components.QrCodeCanvas
import vn.landroplocal.transfer.ui.components.SectionHeading
import vn.landroplocal.transfer.ui.components.SendComposerSection
import vn.landroplocal.transfer.ui.components.ServerOfflineArtwork
import vn.landroplocal.transfer.ui.components.ShareIntentBanner
import vn.landroplocal.transfer.ui.components.SkyActionCircle
import vn.landroplocal.transfer.ui.components.TabularText
import vn.landroplocal.transfer.ui.components.toComposeBitmap
import vn.landroplocal.transfer.ui.theme.LanFonts
import vn.landroplocal.transfer.ui.theme.LanSpacing
import vn.landroplocal.transfer.ui.theme.LanTheme

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ServerScreen(
    state: LanDropUiState,
    formatSize: (Long) -> String,
    resolveThumbnail: (TransferItem) -> Any?,
    onPreviewImage: (TransferItem) -> Unit,
    onStartHosting: () -> Unit,
    onStopHosting: () -> Unit,
    onResetRoom: () -> Unit,
    onRefreshEndpoints: () -> Unit,
    onSelectEndpoint: (Int) -> Unit,
    onZoomQr: () -> Unit,
    onOpenApkQr: () -> Unit,
    onCopyPin: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onSelectRecipient: (String) -> Unit,
    onOpenMultiPicker: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenTextDialog: () -> Unit,
    onSendClipboard: () -> Unit,
    onSetClientMode: (String, String) -> Unit,
    onKickClient: (String, String) -> Unit,
    onSetSharedMode: (HostSharedMode) -> Unit,
    onPickSharedFolder: () -> Unit,
    onResetSharedFolderDefault: () -> Unit,
    onOpenSharedBrowser: () -> Unit,
    onPickReceiveFolder: () -> Unit,
    onResetReceiveFolderDefault: () -> Unit,
    onOpenLocalItem: (TransferItem) -> Unit,
    onDownloadLocalCopy: (TransferItem) -> Unit,
    onSaveAsLocalItem: (TransferItem) -> Unit,
    onViewFolderChildren: (TransferItem) -> Unit,
    onCopyText: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onAskRevoke: (TransferItem) -> Unit,
    onSendShareIntent: () -> Unit,
    onDismissShareIntent: () -> Unit,
    onJumpToFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LanTheme.palette

    LazyColumn(
        contentPadding = PaddingValues(start = LanSpacing.lg, end = LanSpacing.lg, top = LanSpacing.sm, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(LanSpacing.lg),
        modifier = modifier.fillMaxSize()
    ) {
        if (state.isHosting && (state.pendingShareUris.isNotEmpty() || state.pendingShareText.isNotEmpty())) {
            item(key = "server_share_banner") {
                val summary = if (state.pendingShareUris.isNotEmpty()) {
                    "Đã chọn ${state.pendingShareUris.size} file chia sẻ — sẵn sàng phát từ Máy chủ tới người nhận."
                } else {
                    "Nội dung chia sẻ: ${state.pendingShareText.take(80)}"
                }
                ShareIntentBanner(
                    summary = summary,
                    primaryLabel = "Phát từ Máy chủ",
                    onSend = onSendShareIntent,
                    onDismiss = onDismissShareIntent
                )
            }
        }

        if (!state.isHosting) {
            item(key = "server_standby_hero") {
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
                                    text = "Điện thoại làm\nMáy chủ",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = palette.onHero,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    text = "Phát Wi-Fi hoặc Hotspot cho điện thoại khác và trình duyệt PC truy cập 2 chiều.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onHero.copy(alpha = 0.88f)
                                )
                            }
                            ServerOfflineArtwork()
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Truyền 2 chiều", "Thư mục chung", "Web không cần app").forEach { tag ->
                                Surface(
                                    color = palette.heroSoftOverlay,
                                    border = BorderStroke(1.dp, Color(0x38FFFFFF)),
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.onHero,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        if (state.hostStartError != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.hostStartError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(LanSpacing.md)
                                )
                            }
                        }

                        GradientPillButton(
                            label = "Bật Máy chủ",
                            leadingIcon = Icons.Rounded.WifiTethering,
                            invertedWhite = true,
                            onClick = onStartHosting,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item(key = "standby_shared_cfg") {
                SharedFolderServerCard(
                    state = state,
                    onSetMode = onSetSharedMode,
                    onPickFolder = onPickSharedFolder,
                    onResetDefault = onResetSharedFolderDefault,
                    onOpenBrowser = null
                )
            }

            item(key = "standby_receive_cfg") {
                ReceiveFolderServerCard(
                    folderLabel = state.hostSaveFolderLabel,
                    onPickFolder = onPickReceiveFolder,
                    onResetDefault = onResetReceiveFolderDefault
                )
            }
        } else {
            val activeEp = state.hostEndpoints.getOrNull(state.selectedEndpointIndex)
            val webUrl = activeEp?.let { "http://${it.ip}:8875" } ?: "http://127.0.0.1:8875"

            // Compact Hero Command Card so Connected Devices sit visibly above the fold!
            item(key = "active_server_card") {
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
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Máy chủ: ${state.deviceNameInput}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.onHero,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.semantics { heading() }
                                )
                                TabularText(
                                    text = if (state.hostClients.isEmpty()) "Cổng 8875 · Đang chờ kết nối"
                                    else "Đang phát · ${state.hostClients.size} thiết bị kết nối",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.onHero.copy(alpha = 0.85f),
                                    mono = true
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onResetRoom,
                                    modifier = Modifier.defaultMinSize(minWidth = LanSpacing.touchMin, minHeight = LanSpacing.touchMin)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Tạo mã QR và PIN mới",
                                        tint = palette.onHero
                                    )
                                }
                                Surface(
                                    onClick = onStopHosting,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = "Tắt",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            QrCodeCanvas(
                                bitmap = state.hostQrBitmap.toComposeBitmap(),
                                contentDescription = "Mã QR kết nối Máy chủ LanDrop",
                                size = 106.dp,
                                onClick = onZoomQr
                            )

                            Surface(
                                onClick = { onCopyPin(state.hostPin) },
                                color = Color.White,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(106.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "Mã PIN 6 số (chạm chép)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFF545272)
                                        )
                                        Text(
                                            text = state.hostPin,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontFamily = LanFonts.Mono,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 3.sp
                                            ),
                                            color = Color(0xFF16142B)
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = Color(0xFF6342FF),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = { onCopyUrl(webUrl) },
                            color = palette.heroSoftOverlay,
                            border = BorderStroke(1.dp, Color(0x38FFFFFF)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInBrowser,
                                    contentDescription = null,
                                    tint = palette.onHero,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                TabularText(
                                    text = webUrl,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.onHero,
                                    mono = true,
                                    maxLines = 2,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = palette.onHero.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        if (state.hostEndpoints.size > 1) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(LanSpacing.xs),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                state.hostEndpoints.forEachIndexed { idx, ep ->
                                    val selected = idx == state.selectedEndpointIndex
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectEndpoint(idx) },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = palette.heroSoftOverlay,
                                            labelColor = palette.onHero,
                                            selectedContainerColor = Color.White,
                                            selectedLabelColor = Color(0xFF4F2EDB),
                                            selectedLeadingIconColor = Color(0xFF4F2EDB)
                                        ),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                        label = { Text(ep.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                                    )
                                }
                            }
                        } else if (state.hostEndpoints.isEmpty()) {
                            Text(
                                text = "Chưa có IP Wi-Fi hoặc Hotspot. Hãy bật Wi-Fi / Điểm phát rồi làm mới.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onHero
                            )
                            ActionTonalButton(
                                label = "Tìm lại địa chỉ mạng",
                                icon = R.drawable.ic_refresh,
                                onClick = onRefreshEndpoints,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm), modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                onClick = onZoomQr,
                                color = Color.White,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = LanSpacing.touchMin)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Rounded.QrCode2, null, tint = Color(0xFF4F2EDB), modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Phóng to QR", style = MaterialTheme.typography.labelLarge, color = Color(0xFF4F2EDB), maxLines = 1)
                                }
                            }
                            Surface(
                                onClick = onOpenApkQr,
                                color = palette.heroSoftOverlay,
                                border = BorderStroke(1.dp, Color(0x38FFFFFF)),
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = LanSpacing.touchMin)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Rounded.Smartphone, null, tint = palette.onHero, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Chia sẻ APK", style = MaterialTheme.typography.labelLarge, color = palette.onHero, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            if (state.hostIncoming.isNotEmpty()) {
                item(key = "incoming_header") {
                    SectionHeading("Đang nhận vào máy")
                }
                items(state.hostIncoming, key = { it.id }) { item ->
                    val pct = if (item.total > 0) ((item.received * 100L) / item.total).toInt().coerceIn(0, 100) else 0
                    LanCardSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(LanSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(LanSpacing.sm)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${item.sender}: ${item.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                TabularText(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    mono = true
                                )
                            }
                            LinearProgressIndicator(
                                progress = { pct / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary
                            )
                            TabularText(
                                text = "${formatSize(item.received)} / ${formatSize(item.total)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                mono = true
                            )
                        }
                    }
                }
            }

            // Connected clients placed directly above the fold right beneath the Hero Command Card!
            item(key = "connected_clients_card") {
                Column(verticalArrangement = Arrangement.spacedBy(LanSpacing.sm)) {
                    SectionHeading("Thiết bị đã kết nối (${state.hostClients.size})")
                    if (state.hostClients.isEmpty()) {
                        LanCardSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Chưa có thiết bị nào nối vào phòng. Đưa mã QR hoặc địa chỉ Web cho máy khác quét.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(LanSpacing.lg)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(LanSpacing.sm)) {
                            state.hostClients.forEach { client ->
                                ConnectedClientCard(
                                    client = client,
                                    onSetMode = { mode -> onSetClientMode(client.id, mode) },
                                    onKick = { onKickClient(client.id, client.name) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "server_composer") {
                val hostRecipients = remember(state.hostClients) {
                    listOf(RecipientOption("all", "Mọi thiết bị", false)) +
                        state.hostClients.map { RecipientOption(it.id, it.name, false) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(LanSpacing.sm)) {
                    SectionHeading("Gửi từ Máy chủ")
                    SendComposerSection(
                        recipients = hostRecipients,
                        selectedRecipientId = state.hostSelectedRecipientId,
                        multiRecipientIds = state.hostMultiRecipientIds,
                        onSelectRecipient = onSelectRecipient,
                        onOpenMultiPicker = onOpenMultiPicker,
                        onPickFiles = onPickFiles,
                        onPickFolder = onPickFolder,
                        onOpenTextDialog = onOpenTextDialog,
                        onSendClipboard = onSendClipboard
                    )
                }
            }

            item(key = "active_shared_cfg") {
                SharedFolderServerCard(
                    state = state,
                    onSetMode = onSetSharedMode,
                    onPickFolder = onPickSharedFolder,
                    onResetDefault = onResetSharedFolderDefault,
                    onOpenBrowser = onOpenSharedBrowser
                )
            }

            item(key = "active_receive_cfg") {
                ReceiveFolderServerCard(
                    folderLabel = state.hostSaveFolderLabel,
                    onPickFolder = onPickReceiveFolder,
                    onResetDefault = onResetReceiveFolderDefault
                )
            }

            if (state.hostItems.isNotEmpty()) {
                val recent = state.hostItems.take(4)
                item(key = "server_recent_head") {
                    SectionHeading(
                        title = "Tệp vừa trao đổi (${state.hostItems.size})",
                        action = {
                            TextButton(
                                onClick = onJumpToFiles,
                                modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                            ) { Text("Xem tất cả") }
                        }
                    )
                }
                itemsIndexed(recent, key = { _, it -> "srv_${it.stableKey}" }) { _, item ->
                    val primaryFn = {
                        when {
                            item.folderId.isNotEmpty() -> onViewFolderChildren(item)
                            item.id.isNotEmpty() -> onOpenLocalItem(item)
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
                        onDownloadDirect = if (item.id.isNotEmpty() && item.folderId.isEmpty()) ({ onDownloadLocalCopy(item) }) else null,
                        onSaveAs = if (item.id.isNotEmpty() && item.folderId.isEmpty()) ({ onSaveAsLocalItem(item) }) else null,
                        onOpenLocal = if (item.id.isNotEmpty() && item.folderId.isEmpty()) ({ onOpenLocalItem(item) }) else null,
                        onDownloadZip = null,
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

@Composable
private fun ConnectedClientCard(
    client: PhoneHostCore.ConnectedClientInfo,
    onSetMode: (String) -> Unit,
    onKick: () -> Unit
) {
    val palette = LanTheme.palette
    var menuOpen by remember { mutableStateOf(false) }
    val modeLabel = when {
        !client.hasExplicitMode -> "Mặc định (${modeText(client.libraryMode)})"
        else -> modeText(client.libraryMode)
    }

    LanCardSurface(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LanSpacing.md),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Devices,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = client.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TabularText(
                    text = "${client.ip} · Kho chung: $modeLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    mono = true,
                    maxLines = 2
                )
            }
            Box {
                SkyActionCircle(
                    icon = Icons.Rounded.Tune,
                    contentDescription = "Quyền cho ${client.name}",
                    onClick = { menuOpen = true },
                    size = 36.dp
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Theo cài đặt chung") }, onClick = { menuOpen = false; onSetMode("inherit") })
                    DropdownMenuItem(text = { Text("Tắt kho chung") }, onClick = { menuOpen = false; onSetMode("off") })
                    DropdownMenuItem(text = { Text("Chỉ xem & tải") }, onClick = { menuOpen = false; onSetMode("read") })
                    DropdownMenuItem(text = { Text("Xem & tải lên") }, onClick = { menuOpen = false; onSetMode("write") })
                }
            }
            IconButton(
                onClick = onKick,
                modifier = Modifier.defaultMinSize(minWidth = LanSpacing.touchMin, minHeight = LanSpacing.touchMin)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Ngắt kết nối ${client.name}",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun modeText(raw: String): String = when (raw) {
    "read" -> "Chỉ xem"
    "write" -> "Tải lên"
    else -> "Tắt"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SharedFolderServerCard(
    state: LanDropUiState,
    onSetMode: (HostSharedMode) -> Unit,
    onPickFolder: () -> Unit,
    onResetDefault: () -> Unit,
    onOpenBrowser: (() -> Unit)?
) {
    val palette = LanTheme.palette
    LanCardSurface(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(LanSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(LanSpacing.md)
        ) {
            SectionHeading("Thư mục chung trên điện thoại")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.skySoft)
                ) {
                    Icon(Icons.Rounded.Folder, null, tint = palette.skyAccent, modifier = Modifier.size(20.dp))
                }
                Text(
                    text = state.hostSharedFolderLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                HostSharedMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = state.hostSharedMode == mode,
                        onClick = { onSetMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = HostSharedMode.entries.size),
                        modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                    ) {
                        Text(mode.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm), modifier = Modifier.fillMaxWidth()) {
                ActionTonalButton(
                    label = "Chọn thư mục",
                    icon = R.drawable.ic_folder,
                    onClick = onPickFolder,
                    modifier = Modifier.weight(1f)
                )
                if (onOpenBrowser != null && state.hostSharedMode != HostSharedMode.OFF) {
                    ActionOutlinedButton(
                        label = "Duyệt kho",
                        icon = null,
                        onClick = onOpenBrowser,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (state.hostSharedIsCustom) {
                TextButton(
                    onClick = onResetDefault,
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) {
                    Text("Dùng lại thư mục ChiaSe mặc định")
                }
            }
        }
    }
}

@Composable
private fun ReceiveFolderServerCard(
    folderLabel: String,
    onPickFolder: () -> Unit,
    onResetDefault: () -> Unit
) {
    val palette = LanTheme.palette
    LanCardSurface(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LanSpacing.md),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.emeraldSoft)
            ) {
                Icon(Icons.Rounded.Download, null, tint = palette.emeraldOk)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Nơi lưu file nhận vào máy", style = MaterialTheme.typography.titleSmall)
                TabularText(
                    text = folderLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    mono = true
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onPickFolder,
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) { Text("Đổi") }
                if (folderLabel != "Download/LanDrop") {
                    TextButton(
                        onClick = onResetDefault,
                        modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                    ) { Text("Mặc định") }
                }
            }
        }
    }
}
