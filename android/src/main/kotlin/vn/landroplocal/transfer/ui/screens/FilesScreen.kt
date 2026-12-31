package vn.landroplocal.transfer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.landroplocal.transfer.HistoryFilter
import vn.landroplocal.transfer.LanDropUiState
import vn.landroplocal.transfer.MediaPreviewHelper
import vn.landroplocal.transfer.TransferItem
import vn.landroplocal.transfer.ui.components.EmptyNoticeState
import vn.landroplocal.transfer.ui.components.LanCardSurface
import vn.landroplocal.transfer.ui.components.MediaTransferCard
import vn.landroplocal.transfer.ui.theme.LanSpacing
import vn.landroplocal.transfer.ui.theme.LanTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    state: LanDropUiState,
    formatSize: (Long) -> String,
    resolveThumbnail: (TransferItem) -> Any?,
    onPreviewImage: (TransferItem) -> Unit,
    onFilterChange: (HistoryFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onSwitchSource: (Boolean) -> Unit,
    onDownloadRemoteItem: (TransferItem) -> Unit,
    onSaveAsItem: (TransferItem) -> Unit,
    onOpenLocalItem: (TransferItem) -> Unit,
    onDownloadLocalCopy: (TransferItem) -> Unit,
    onDownloadFolderZip: (TransferItem) -> Unit,
    onDownloadAllZip: (List<TransferItem>) -> Unit,
    onViewFolderChildren: (TransferItem) -> Unit,
    onCopyText: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onAskRevoke: (TransferItem) -> Unit,
    onGoConnect: () -> Unit,
    onGoServer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LanTheme.palette
    val activeSourceItems = when {
        state.historyShowHostRoom && state.isHosting -> state.hostItems
        state.isConnected -> state.remoteItems
        state.isHosting -> state.hostItems
        else -> emptyList()
    }

    val counts = remember(activeSourceItems) {
        var inCount = 0
        var outCount = 0
        for (item in activeSourceItems) {
            val w = item.count.coerceAtLeast(1)
            if (item.mine) outCount += w else inCount += w
        }
        Triple(inCount + outCount, inCount, outCount)
    }

    val query = state.searchQuery.trim().lowercase()
    val filtered = remember(activeSourceItems, state.historyFilter, query) {
        activeSourceItems.filter { item ->
            val passTab = when (state.historyFilter) {
                HistoryFilter.ALL -> true
                HistoryFilter.INBOX -> !item.mine
                HistoryFilter.OUTBOX -> item.mine
            }
            if (!passTab) return@filter false
            if (query.isEmpty()) return@filter true
            val hay = "${item.folder} ${item.name} ${item.text} ${item.sender} ${item.targetLabel}".lowercase()
            hay.contains(query) || item.batchChildren.any {
                "${it.folder} ${it.name}".lowercase().contains(query)
            }
        }
    }

    val isRemoteView = state.isConnected && !(state.historyShowHostRoom && state.isHosting)
    val downloadableRemoteCount = remember(filtered, isRemoteView) {
        if (!isRemoteView) 0 else filtered.count { it.id.isNotEmpty() || it.folderId.isNotEmpty() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = LanSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(LanSpacing.md)
    ) {
        if (state.isConnected && state.isHosting) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !state.historyShowHostRoom,
                    onClick = { onSwitchSource(false) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) {
                    Text("Phiên kết nối (${state.remoteItems.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = state.historyShowHostRoom,
                    onClick = { onSwitchSource(true) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) {
                    Text("Máy chủ này (${state.hostItems.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Rounded white search bar paired with optional Amber ZIP square action (like reference screen #4)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm),
            modifier = Modifier.fillMaxWidth()
        ) {
            LanCardSurface(
                cornerRadius = 18.dp,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 52.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (state.searchQuery.isEmpty()) {
                            Text(
                                text = "Tìm tệp, thư mục, tin nhắn",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp)
                        )
                    }
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.defaultMinSize(minWidth = LanSpacing.touchMin, minHeight = LanSpacing.touchMin)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xóa tìm kiếm")
                        }
                    }
                }
            }

            if (downloadableRemoteCount > 1) {
                Surface(
                    onClick = { onDownloadAllZip(filtered) },
                    color = palette.amberAccent,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .size(52.dp)
                        .semantics { contentDescription = "Tải tất cả thành file ZIP" }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.FolderZip,
                            contentDescription = null,
                            tint = palette.onAmberAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        val tabs = listOf(
            HistoryFilter.ALL to "Tất cả (${counts.first})",
            HistoryFilter.INBOX to "Nhận (${counts.second})",
            HistoryFilter.OUTBOX to "Gửi (${counts.third})"
        )
        LanCardSurface(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp)
            ) {
                tabs.forEach { (filter, label) ->
                    val active = state.historyFilter == filter
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = LanSpacing.touchMin)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest)
                            .clickable(role = Role.Tab) { onFilterChange(filter) }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (!state.isConnected && !state.isHosting) {
            EmptyNoticeState(
                title = "Chưa có phiên nào đang mở",
                subtitle = "Kết nối tới PC/điện thoại khác hoặc bật Máy chủ ngay trên điện thoại này.",
                actionLabel = "Mở Máy chủ ngay",
                onAction = onGoServer
            )
        } else if (filtered.isEmpty()) {
            EmptyNoticeState(
                title = if (query.isNotEmpty()) "Không tìm thấy kết quả" else "Chưa có mục nào",
                subtitle = if (query.isNotEmpty()) {
                    "Thử từ khóa khác hoặc xóa bộ lọc tìm kiếm."
                } else {
                    "File, thư mục và tin nhắn gửi hoặc nhận sẽ hiện tại đây."
                },
                actionLabel = if (query.isNotEmpty()) "Xóa tìm kiếm" else if (state.isConnected) "Gửi dữ liệu ngay" else "Mở Máy chủ",
                onAction = {
                    if (query.isNotEmpty()) onSearchChange("")
                    else if (state.isConnected) onGoConnect()
                    else onGoServer()
                }
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(filtered, key = { _, it -> it.stableKey }) { _, item ->
                    val primaryFn = {
                        when {
                            item.folderId.isNotEmpty() && !item.isLocalHostItem -> onDownloadFolderZip(item)
                            item.folderId.isNotEmpty() -> onViewFolderChildren(item)
                            item.id.isNotEmpty() && item.isLocalHostItem -> onOpenLocalItem(item)
                            item.id.isNotEmpty() -> onDownloadRemoteItem(item)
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
                        onDownloadDirect = if (item.id.isNotEmpty() && item.folderId.isEmpty()) ({
                            if (item.isLocalHostItem) onDownloadLocalCopy(item) else onDownloadRemoteItem(item)
                        }) else null,
                        onSaveAs = if (item.id.isNotEmpty() && item.folderId.isEmpty()) ({ onSaveAsItem(item) }) else null,
                        onOpenLocal = if (item.id.isNotEmpty() && item.folderId.isEmpty() && item.isLocalHostItem) ({ onOpenLocalItem(item) }) else null,
                        onDownloadZip = if (item.folderId.isNotEmpty() && !item.isLocalHostItem) ({ onDownloadFolderZip(item) }) else null,
                        onViewFolderChildren = if (item.folderId.isNotEmpty()) ({ onViewFolderChildren(item) }) else null,
                        onCopyText = if (item.id.isEmpty() && item.folderId.isEmpty()) ({ onCopyText(item.text) }) else null,
                        onOpenLink = onOpenLink,
                        onAskRevoke = { onAskRevoke(item) }
                    )
                }
                item(key = "files_bottom") {
                    Spacer(Modifier.height(LanSpacing.lg))
                }
            }
        }
    }
}
