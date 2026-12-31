package vn.landroplocal.transfer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import vn.landroplocal.transfer.FolderChildrenState
import vn.landroplocal.transfer.LanDropUiState
import vn.landroplocal.transfer.R
import vn.landroplocal.transfer.RecipientOption
import vn.landroplocal.transfer.RevokePrompt
import vn.landroplocal.transfer.SharedEntry
import vn.landroplocal.transfer.SharedFolderState
import vn.landroplocal.transfer.TransferItem
import vn.landroplocal.transfer.ui.components.ActionFilledButton
import vn.landroplocal.transfer.ui.components.ActionOutlinedButton
import vn.landroplocal.transfer.ui.components.ActionTonalButton
import vn.landroplocal.transfer.ui.components.GradientPillButton
import vn.landroplocal.transfer.ui.components.QrCodeCanvas
import vn.landroplocal.transfer.ui.components.SectionHeading
import vn.landroplocal.transfer.ui.components.SkyActionCircle
import vn.landroplocal.transfer.ui.components.TabularText
import vn.landroplocal.transfer.ui.components.toComposeBitmap
import vn.landroplocal.transfer.ui.theme.LanFonts
import vn.landroplocal.transfer.ui.theme.LanSpacing
import vn.landroplocal.transfer.ui.theme.LanTheme

@Composable
fun ImagePreviewDialog(
    item: TransferItem,
    model: Any?,
    formatSize: (Long) -> String,
    onPrimarySave: () -> Unit,
    onSaveAs: () -> Unit,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val swallowInteraction = remember { MutableInteractionSource() }

    Surface(
        color = Color(0xFF0A0914),
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = swallowInteraction,
                indication = null,
                onClick = {}
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sz = if (item.size >= 0) formatSize(item.size) else "Ảnh"
                    TabularText(
                        text = "$sz · ${if (item.mine) "Đến ${item.targetLabel}" else "Từ ${item.sender}"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFC5C2DF),
                        mono = true
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .defaultMinSize(minWidth = LanSpacing.touchMin, minHeight = LanSpacing.touchMin)
                        .clip(CircleShape)
                        .background(Color(0xFF23203A))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Đóng xem ảnh", tint = Color.White)
                }
            }

            // Image viewport
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                if (model != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(model)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Xem trước ${item.name}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                    )
                } else {
                    Text(
                        text = "Không tải được ảnh xem trước.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFFC5C2DF)
                    )
                }
            }

            // Footer actions aligned with Spec section 5.3
            Row(
                horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm),
                modifier = Modifier.fillMaxWidth()
            ) {
                val pillBg = Color(0xFF23203A)
                val pillBorder = BorderStroke(1.dp, Color(0x3DFFFFFF))
                if (item.isLocalHostItem) {
                    GradientPillButton(
                        label = "Mở bằng app khác",
                        leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = onOpenExternal,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = onPrimarySave,
                        color = pillBg,
                        border = pillBorder,
                        shape = CircleShape,
                        modifier = Modifier.defaultMinSize(minHeight = 52.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Text("Lưu bản sao", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else {
                    GradientPillButton(
                        label = "Tải vào Download",
                        leadingIcon = Icons.Rounded.Download,
                        onClick = onPrimarySave,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = onSaveAs,
                        color = pillBg,
                        border = pillBorder,
                        shape = CircleShape,
                        modifier = Modifier.defaultMinSize(minHeight = 52.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Text("Chọn nơi lưu…", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SendTextDialog(
    readClipboard: () -> String?,
    onEmptyClipboard: () -> Unit,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text("Gửi văn bản") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(LanSpacing.sm)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Nội dung hoặc đường dẫn") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                ActionOutlinedButton(
                    label = "Dán từ clipboard",
                    icon = R.drawable.ic_copy,
                    onClick = {
                        val clip = readClipboard()
                        if (clip != null) draft = clip else onEmptyClipboard()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (draft.isNotBlank()) onSend(draft) },
                enabled = draft.isNotBlank(),
                modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
            ) { Text("Gửi") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
            ) { Text("Hủy") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiRecipientSheet(
    state: LanDropUiState,
    onApply: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val options: List<RecipientOption> = if (state.multiPickerForServer) {
        state.hostClients.map { RecipientOption(it.id, it.name, false) }
    } else {
        state.recipients.filter { it.id != "all" }
    }
    val initial = if (state.multiPickerForServer) state.hostMultiRecipientIds else state.multiRecipientIds
    var selected by remember(initial) { mutableStateOf(initial) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LanSpacing.lg)
                .padding(bottom = LanSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(LanSpacing.sm)
        ) {
            SectionHeading("Chọn nhiều thiết bị nhận")
            options.forEach { opt ->
                val checked = opt.id in selected
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = LanSpacing.touchMin)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            selected = if (checked) selected - opt.id else selected + opt.id
                        }
                        .padding(vertical = LanSpacing.xs)
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = {
                            selected = if (it) selected + opt.id else selected - opt.id
                        }
                    )
                    Text(opt.name, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(Modifier.height(LanSpacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm), modifier = Modifier.fillMaxWidth()) {
                ActionOutlinedButton(
                    label = "Mọi thiết bị",
                    icon = null,
                    onClick = { onApply(emptySet()) },
                    modifier = Modifier.weight(1f)
                )
                ActionFilledButton(
                    label = "Áp dụng (${selected.size})",
                    icon = R.drawable.ic_check,
                    onClick = { onApply(selected) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedFolderSheet(
    modal: SharedFolderState,
    onNavigate: (String) -> Unit,
    onDownloadZip: (String) -> Unit,
    onDownloadEntry: (SharedEntry) -> Unit,
    onUploadIntoFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LanTheme.palette
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LanSpacing.lg)
                .padding(bottom = LanSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(LanSpacing.sm)
        ) {
            SectionHeading(
                if (modal.isLocalHost) "Thư mục chung trên máy" else "Thư mục chung trên máy chủ"
            )
            TabularText(
                text = if (modal.path.isEmpty()) "/" else "/${modal.path}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                mono = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm), modifier = Modifier.fillMaxWidth()) {
                if (modal.path.isNotEmpty()) {
                    val parent = modal.path.substringBeforeLast('/', "")
                    ActionOutlinedButton(
                        label = "Lên cấp",
                        icon = null,
                        onClick = { onNavigate(parent) }
                    )
                }
                if (!modal.isLocalHost) {
                    ActionTonalButton(
                        label = "Tải ZIP thư mục",
                        icon = R.drawable.ic_download,
                        onClick = { onDownloadZip(modal.path) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (modal.writable) {
                    ActionFilledButton(
                        label = "Tải file lên",
                        icon = R.drawable.ic_upload_file,
                        onClick = { onUploadIntoFolder(modal.path) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (modal.loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else if (modal.error != null) {
                Text(modal.error, color = MaterialTheme.colorScheme.error)
            } else if (modal.entries.isEmpty()) {
                Text(
                    text = "Thư mục đang trống.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = LanSpacing.md)
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(modal.entries, key = { it.rel }) { entry ->
                        ListItem(
                            headlineContent = { Text(entry.name) },
                            leadingContent = {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (entry.isDir) MaterialTheme.colorScheme.primaryContainer else palette.skySoft)
                                ) {
                                    Icon(
                                        imageVector = if (entry.isDir) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile,
                                        contentDescription = null,
                                        tint = if (entry.isDir) MaterialTheme.colorScheme.primary else palette.skyAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            trailingContent = {
                                if (!entry.isDir) {
                                    SkyActionCircle(
                                        icon = if (modal.isLocalHost) Icons.AutoMirrored.Rounded.OpenInNew else Icons.Rounded.Download,
                                        contentDescription = "Lưu ${entry.name}",
                                        onClick = { onDownloadEntry(entry) },
                                        size = 34.dp
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = LanSpacing.touchMin)
                                .clickable {
                                    if (entry.isDir) onNavigate(entry.rel) else onDownloadEntry(entry)
                                }
                        )
                        HorizontalDivider(color = palette.cardBorder)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderChildrenSheet(
    modal: FolderChildrenState,
    formatSize: (Long) -> String,
    onPage: (Int) -> Unit,
    onSaveChild: (TransferItem) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LanTheme.palette
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LanSpacing.lg)
                .padding(bottom = LanSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(LanSpacing.sm)
        ) {
            SectionHeading(modal.title)
            if (modal.loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else if (modal.error != null) {
                Text(modal.error, color = MaterialTheme.colorScheme.error)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(modal.items, key = { it.stableKey }) { child ->
                        val sizeText = if (child.size >= 0) formatSize(child.size) else "Không rõ dung lượng"
                        ListItem(
                            headlineContent = { Text("${child.folder}${child.name}") },
                            supportingContent = { TabularText(sizeText, MaterialTheme.typography.bodyMedium, MaterialTheme.colorScheme.onSurfaceVariant, mono = true) },
                            trailingContent = {
                                SkyActionCircle(
                                    icon = if (child.isLocalHostItem) Icons.AutoMirrored.Rounded.OpenInNew else Icons.Rounded.Download,
                                    contentDescription = "Lưu ${child.name}",
                                    onClick = { onSaveChild(child) },
                                    size = 34.dp
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = LanSpacing.touchMin)
                                .clickable { onSaveChild(child) }
                        )
                        HorizontalDivider(color = palette.cardBorder)
                    }
                }
                if (modal.totalCount > 60) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        TextButton(
                            onClick = { onPage((modal.start - 60).coerceAtLeast(0)) },
                            enabled = modal.start > 0,
                            modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                        ) { Text("Trang trước") }
                        TextButton(
                            onClick = { onPage(modal.start + 60) },
                            enabled = modal.start + 60 < modal.totalCount,
                            modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                        ) { Text("Trang sau") }
                    }
                }
            }
        }
    }
}

@Composable
fun QrDialogs(
    state: LanDropUiState,
    onCopy: (String) -> Unit,
    onDismissZoom: () -> Unit,
    onDismissApk: () -> Unit
) {
    if (state.showQrZoomDialog && state.isHosting) {
        AlertDialog(
            onDismissRequest = onDismissZoom,
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            title = { Text("Quét để kết nối máy này") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(LanSpacing.md),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QrCodeCanvas(
                        bitmap = state.hostQrBitmap.toComposeBitmap(),
                        contentDescription = "Mã QR phóng to kết nối Máy chủ LanDrop",
                        size = 240.dp
                    )
                    Text(
                        text = "PIN: ${state.hostPin}",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = LanFonts.Mono,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 3.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    TabularText(
                        text = state.hostPairLink.substringBefore("#"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        mono = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissZoom, modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)) {
                    Text("Đóng")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onCopy(state.hostPin) },
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) { Text("Chép PIN") }
            }
        )
    }

    if (state.showApkQrDialog && state.isHosting) {
        AlertDialog(
            onDismissRequest = onDismissApk,
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            title = { Text("Chia sẻ app Android ngoại tuyến") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(LanSpacing.md),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QrCodeCanvas(
                        bitmap = state.hostApkQrBitmap.toComposeBitmap(),
                        contentDescription = "Mã QR tải file APK LanDrop từ điện thoại này",
                        size = 220.dp
                    )
                    Text(
                        text = "Quét mã bằng camera máy Android kia hoặc mở đường dẫn bên dưới trên trình duyệt để tải app:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TabularText(
                        text = state.hostApkUrl,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        mono = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissApk, modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)) {
                    Text("Đóng")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onCopy(state.hostApkUrl) },
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) { Text("Chép link APK") }
            }
        )
    }
}

@Composable
fun ConfirmDialogs(
    showDisconnect: Boolean,
    showRescanConfirm: Boolean,
    revokePrompt: RevokePrompt?,
    onConfirmDisconnect: () -> Unit,
    onDismissDisconnect: () -> Unit,
    onConfirmRescan: () -> Unit,
    onDismissRescan: () -> Unit,
    onConfirmRevoke: () -> Unit,
    onDismissRevoke: () -> Unit
) {
    if (showDisconnect) {
        AlertDialog(
            onDismissRequest = onDismissDisconnect,
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            title = { Text("Ngắt kết nối hiện tại?") },
            text = { Text("Ngắt ghép đôi thiết bị nhận hiện tại và dừng sao lưu tự động nếu đang bật.") },
            confirmButton = {
                TextButton(
                    onClick = onConfirmDisconnect,
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) { Text("Ngắt kết nối") }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissDisconnect,
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) { Text("Hủy") }
            }
        )
    }
    if (showRescanConfirm) {
        AlertDialog(
            onDismissRequest = onDismissRescan,
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            title = { Text("Ngắt kết nối để quét mã mới?") },
            text = { Text("Bạn đang kết nối với một thiết bị. Ngắt phiên hiện tại trước khi mở camera quét mã QR mới.") },
            confirmButton = {
                TextButton(
                    onClick = onConfirmRescan,
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) { Text("Ngắt & quét mới") }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissRescan,
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) { Text("Giữ kết nối") }
            }
        )
    }
    if (revokePrompt != null) {
        AlertDialog(
            onDismissRequest = onDismissRevoke,
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            title = { Text("Xóa khỏi phiên gửi?") },
            text = { Text("${revokePrompt.title}\nLiên kết tải xuống sẽ hết hiệu lực. File đã lưu về thiết bị vẫn giữ nguyên.") },
            confirmButton = {
                TextButton(
                    onClick = onConfirmRevoke,
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) { Text("Thu hồi", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissRevoke,
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) { Text("Giữ lại") }
            }
        )
    }
}
