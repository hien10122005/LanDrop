package vn.landroplocal.transfer.ui.components

import android.content.Context
import android.provider.Settings
import android.util.Patterns
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import vn.landroplocal.transfer.MediaPreviewHelper
import vn.landroplocal.transfer.R
import vn.landroplocal.transfer.RecipientOption
import vn.landroplocal.transfer.TransferItem
import vn.landroplocal.transfer.ui.theme.LanFonts
import vn.landroplocal.transfer.ui.theme.LanSpacing
import vn.landroplocal.transfer.ui.theme.LanTheme

fun isReduceMotionEnabled(context: Context): Boolean {
    return try {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    } catch (_: Exception) {
        false
    }
}

@Composable
fun SectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        if (action != null) {
            action()
        }
    }
}

@Composable
fun TabularText(
    text: String,
    style: TextStyle,
    color: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
    mono: Boolean = false,
    maxLines: Int = Int.MAX_VALUE
) {
    Text(
        text = text,
        style = style.copy(
            fontFamily = if (mono) LanFonts.Mono else style.fontFamily,
            fontFeatureSettings = "tnum"
        ),
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun LanCardSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: @Composable () -> Unit
) {
    val palette = LanTheme.palette
    val shape = RoundedCornerShape(cornerRadius)
    val shadowMod = if (!palette.isDark) {
        Modifier.shadow(
            elevation = 6.dp,
            shape = shape,
            ambientColor = palette.cardShadow,
            spotColor = palette.cardShadow
        )
    } else {
        Modifier
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = modifier.then(shadowMod),
            content = content
        )
    } else {
        Surface(
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = modifier.then(shadowMod),
            content = content
        )
    }
}

@Composable
fun GradientPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailingIcon: ImageVector = Icons.AutoMirrored.Rounded.ArrowForward,
    leadingIcon: ImageVector? = null,
    invertedWhite: Boolean = false
) {
    val palette = LanTheme.palette
    val shape = CircleShape
    val surfaceColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest
        invertedWhite -> Color.White
        else -> palette.heroStart
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = surfaceColor,
        shadowElevation = if (enabled && !palette.isDark) 6.dp else 0.dp,
        modifier = modifier.defaultMinSize(minHeight = 52.dp)
    ) {
        val bgModifier = when {
            !enabled || invertedWhite -> Modifier
            else -> Modifier.background(palette.heroBrush)
        }
        val textColor = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
            invertedWhite -> Color(0xFF4F2EDB)
            else -> palette.onHero
        }
        val badgeBg = when {
            !enabled -> MaterialTheme.colorScheme.surfaceContainerLow
            invertedWhite -> Color(0xFF6342FF)
            else -> Color.White
        }
        val badgeInk = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
            invertedWhite -> Color.White
            else -> palette.heroStart
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = bgModifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                modifier = Modifier.weight(1f)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(badgeBg)
            ) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = badgeInk,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun SkyActionCircle(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    containerColor: Color = LanTheme.palette.skyAccent,
    contentColor: Color = LanTheme.palette.onSkyAccent
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = LanSpacing.touchMin, minHeight = LanSpacing.touchMin)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(containerColor)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

@Composable
fun BentoActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerBadgeIcon: ImageVector = Icons.Rounded.Add,
    enabled: Boolean = true
) {
    val palette = LanTheme.palette
    LanCardSurface(
        onClick = if (enabled) onClick else null,
        cornerRadius = 20.dp,
        modifier = modifier.defaultMinSize(minHeight = 104.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (enabled) iconBg else MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (enabled) iconTint else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (enabled) palette.skyAccent else MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Icon(
                        imageVector = cornerBadgeIcon,
                        contentDescription = null,
                        tint = if (enabled) palette.onSkyAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OtpPinRow(
    value: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LanTheme.palette
    var focused by remember { mutableStateOf(false) }
    val digits = value.filter { it.isDigit() }.take(6)

    BasicTextField(
        value = digits,
        onValueChange = { raw ->
            val clean = raw.filter { it.isDigit() }.take(6)
            onValueChange(clean)
        },
        singleLine = true,
        cursorBrush = SolidColor(Color.Transparent),
        textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .onFocusChanged { focused = it.isFocused }
            .semantics {
                contentDescription = "Mã PIN 6 số, đã nhập ${digits.length} trên 6 chữ số"
            },
        decorationBox = { inner ->
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.matchParentSize()) {
                    inner()
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    for (i in 0 until 6) {
                        val ch = digits.getOrNull(i)?.toString().orEmpty()
                        val activeCell = focused && (i == digits.length.coerceAtMost(5))
                        val borderColor = when {
                            isError -> MaterialTheme.colorScheme.error
                            activeCell -> MaterialTheme.colorScheme.primary
                            ch.isNotEmpty() -> palette.skyAccent.copy(alpha = 0.72f)
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = if (palette.isDark) 0.55f else 0.42f)
                        }
                        val bg = when {
                            activeCell -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (palette.isDark) 0.45f else 0.35f)
                            ch.isNotEmpty() -> MaterialTheme.colorScheme.surfaceContainerLowest
                            else -> MaterialTheme.colorScheme.surfaceContainer
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bg)
                                .border(
                                    width = if (activeCell || isError) 1.8.dp else 1.dp,
                                    color = borderColor,
                                    shape = RoundedCornerShape(14.dp)
                                )
                        ) {
                            Text(
                                text = if (ch.isNotEmpty()) ch else "•",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = LanFonts.Mono,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (ch.isNotEmpty()) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            )
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun ActionFilledButton(
    label: String,
    @DrawableRes icon: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.defaultMinSize(minHeight = LanSpacing.touchMin),
        contentPadding = ButtonDefaults.ContentPadding
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(LanSpacing.sm))
        }
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ActionTonalButton(
    label: String,
    @DrawableRes icon: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(LanSpacing.sm))
        }
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ActionOutlinedButton(
    label: String,
    @DrawableRes icon: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, LanTheme.palette.cardBorder),
        modifier = modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(LanSpacing.sm))
        }
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SendComposerSection(
    recipients: List<RecipientOption>,
    selectedRecipientId: String,
    multiRecipientIds: Set<String>,
    onSelectRecipient: (String) -> Unit,
    onOpenMultiPicker: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenTextDialog: () -> Unit,
    onSendClipboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LanTheme.palette
    var menuExpanded by remember { mutableStateOf(false) }

    val targetText = when {
        multiRecipientIds.isNotEmpty() -> {
            val names = recipients.filter { it.id in multiRecipientIds }.map { it.name }
            if (names.isEmpty()) "Mọi thiết bị" else "Nhóm (${names.size}): ${names.joinToString(", ")}"
        }
        else -> recipients.firstOrNull { it.id == selectedRecipientId }?.name
            ?: recipients.firstOrNull()?.name
            ?: "Mọi thiết bị"
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(LanSpacing.md),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm),
            modifier = Modifier.fillMaxWidth()
        ) {
            LanCardSurface(
                onClick = if (recipients.isNotEmpty()) ({ menuExpanded = true }) else null,
                cornerRadius = 16.dp,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = LanSpacing.touchMin)
            ) {
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Gửi tới",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = targetText,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Chọn thiết bị nhận",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        recipients.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.name) },
                                onClick = {
                                    onSelectRecipient(option.id)
                                    menuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            if (recipients.count { it.id != "all" } > 1) {
                ActionTonalButton(
                    label = "Nhiều máy",
                    icon = null,
                    onClick = onOpenMultiPicker
                )
            }
        }

        // 2x2 Bento Quick-Action Grid inspired by reference UI
        Row(horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm), modifier = Modifier.fillMaxWidth()) {
            BentoActionTile(
                title = "Chọn file",
                subtitle = "Ảnh, video, tài liệu",
                icon = Icons.Rounded.UploadFile,
                iconBg = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.primary,
                onClick = onPickFiles,
                modifier = Modifier.weight(1f)
            )
            BentoActionTile(
                title = "Thư mục",
                subtitle = "Gửi cả cây thư mục",
                icon = Icons.Rounded.Folder,
                iconBg = palette.skySoft,
                iconTint = palette.skyAccent,
                onClick = onPickFolder,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm), modifier = Modifier.fillMaxWidth()) {
            BentoActionTile(
                title = "Văn bản",
                subtitle = "Ghi chú hoặc link",
                icon = Icons.AutoMirrored.Rounded.TextSnippet,
                iconBg = palette.amberSoft,
                iconTint = palette.onAmberSoft,
                onClick = onOpenTextDialog,
                modifier = Modifier.weight(1f)
            )
            BentoActionTile(
                title = "Dán nhanh",
                subtitle = "Gửi clipboard ngay",
                icon = Icons.Rounded.ContentCopy,
                iconBg = palette.emeraldSoft,
                iconTint = palette.emeraldOk,
                onClick = onSendClipboard,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun MediaTransferCard(
    item: TransferItem,
    thumbnailModel: Any?,
    formatSize: (Long) -> String,
    onRowClick: () -> Unit,
    onPrimaryAction: () -> Unit,
    onDownloadDirect: (() -> Unit)?,
    onSaveAs: (() -> Unit)?,
    onOpenLocal: (() -> Unit)?,
    onDownloadZip: (() -> Unit)?,
    onViewFolderChildren: (() -> Unit)?,
    onCopyText: (() -> Unit)?,
    onOpenLink: ((String) -> Unit)?,
    onAskRevoke: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LanTheme.palette
    val isFolder = item.folderId.isNotEmpty()
    val isFile = !isFolder && item.id.isNotEmpty()
    val isImg = isFile && MediaPreviewHelper.isImageName(item.name)
    val isVid = isFile && MediaPreviewHelper.isVideoName(item.name)
    val isAud = isFile && MediaPreviewHelper.isAudioName(item.name)

    val directionText = if (item.mine) "Đến ${item.targetLabel}" else "Từ ${item.sender}"
    val titleText = when {
        isFolder -> item.folder.substringBefore('/')
        isFile -> "${item.folder}${item.name}"
        else -> item.text
    }
    val metaText = when {
        isFolder -> {
            val cnt = if (item.expected > item.count) "${item.count}/${item.expected}" else "${item.count}"
            "$cnt file · ${formatSize(item.totalBytes)} · $directionText"
        }
        isFile -> {
            val sz = if (item.size >= 0) formatSize(item.size) else "Chưa rõ"
            "$sz · $directionText"
        }
        else -> "Văn bản · $directionText"
    }

    val linkUrl = remember(item.text, isFile, isFolder) {
        if (!isFile && !isFolder) {
            val m = Patterns.WEB_URL.matcher(item.text)
            if (m.find()) {
                val raw = m.group()
                if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) raw else "https://$raw"
            } else null
        } else null
    }

    var menuOpen by remember { mutableStateOf(false) }
    val primaryDesc = when {
        isFolder && !item.isLocalHostItem -> "Tải ZIP $titleText"
        isFolder -> "Xem danh sách $titleText"
        isFile && item.isLocalHostItem -> "Mở ${item.name}"
        isFile -> "Tải ${item.name}"
        else -> "Sao chép văn bản"
    }
    val primaryIcon = when {
        isFolder && !item.isLocalHostItem -> Icons.Rounded.Download
        isFolder -> Icons.Rounded.ChevronRight
        isFile && item.isLocalHostItem -> Icons.AutoMirrored.Rounded.OpenInNew
        isFile -> Icons.Rounded.Download
        else -> Icons.Rounded.ContentCopy
    }

    LanCardSurface(
        onClick = onRowClick,
        cornerRadius = 20.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LanSpacing.md),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
        ) {
            // Left thumbnail / category badge
            val (badgeBg, badgeTint, catIcon) = when {
                isFolder -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, Icons.Rounded.Folder)
                isImg -> Triple(palette.skySoft, palette.skyAccent, Icons.Rounded.Image)
                isVid -> Triple(palette.skySoft, palette.skyAccent, Icons.Rounded.PlayCircle)
                isAud -> Triple(palette.emeraldSoft, palette.emeraldOk, Icons.Rounded.AudioFile)
                isFile -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, Icons.Rounded.Description)
                else -> Triple(palette.amberSoft, palette.onAmberSoft, Icons.AutoMirrored.Rounded.TextSnippet)
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(badgeBg)
            ) {
                Icon(
                    imageVector = catIcon,
                    contentDescription = null,
                    tint = badgeTint,
                    modifier = Modifier.size(24.dp)
                )
                if (thumbnailModel != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(thumbnailModel)
                            .size(192)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Middle title + size-first monospace metadata
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                TabularText(
                    text = metaText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    mono = true,
                    maxLines = 2
                )
            }

            // Trailing sky-blue circular 1-tap button + overflow menu
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkyActionCircle(
                    icon = primaryIcon,
                    contentDescription = primaryDesc,
                    onClick = onPrimaryAction,
                    size = 38.dp
                )
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.defaultMinSize(minWidth = LanSpacing.touchMin, minHeight = LanSpacing.touchMin)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Tùy chọn khác cho $titleText",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        if (isFile && item.isLocalHostItem && onOpenLocal != null) {
                            DropdownMenuItem(
                                text = { Text("Mở file") },
                                onClick = { menuOpen = false; onOpenLocal() }
                            )
                        }
                        if (isFile && onDownloadDirect != null) {
                            DropdownMenuItem(
                                text = { Text(if (item.isLocalHostItem) "Lưu bản sao vào Download" else "Tải vào Download") },
                                onClick = { menuOpen = false; onDownloadDirect() }
                            )
                        }
                        if (isFile && onSaveAs != null) {
                            DropdownMenuItem(
                                text = { Text("Lưu vào vị trí khác…") },
                                onClick = { menuOpen = false; onSaveAs() }
                            )
                        }
                        if (isFolder && onViewFolderChildren != null) {
                            DropdownMenuItem(
                                text = { Text("Xem từng file trong thư mục") },
                                onClick = { menuOpen = false; onViewFolderChildren() }
                            )
                        }
                        if (isFolder && onDownloadZip != null && !item.isLocalHostItem) {
                            DropdownMenuItem(
                                text = { Text("Tải cả thư mục (.zip)") },
                                onClick = { menuOpen = false; onDownloadZip() }
                            )
                        }
                        if (onCopyText != null && !isFile && !isFolder) {
                            DropdownMenuItem(
                                text = { Text("Sao chép nội dung") },
                                onClick = { menuOpen = false; onCopyText() }
                            )
                        }
                        if (linkUrl != null && onOpenLink != null) {
                            DropdownMenuItem(
                                text = { Text("Mở liên kết") },
                                onClick = { menuOpen = false; onOpenLink(linkUrl) }
                            )
                        }
                        if (onAskRevoke != null && ((item.mine && item.mode == "send") || item.isLocalHostItem)) {
                            DropdownMenuItem(
                                text = { Text("Xóa / Thu hồi", color = MaterialTheme.colorScheme.error) },
                                onClick = { menuOpen = false; onAskRevoke() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UploadQueueBanner(
    fileName: String,
    percent: Int,
    detail: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LanTheme.palette
    LanCardSurface(
        cornerRadius = 20.dp,
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (palette.isDark) 0.55f else 0.72f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(LanSpacing.lg)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm)
            ) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Đang đẩy: $fileName",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TabularText(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    mono = true
                )
            }
            Spacer(Modifier.height(LanSpacing.sm))
            LinearProgressIndicator(
                progress = { (percent.coerceIn(0, 100)) / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerLowest
            )
            Spacer(Modifier.height(LanSpacing.xs))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                TabularText(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    mono = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                ) {
                    Text("Hủy", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun ShareIntentBanner(
    summary: String,
    primaryLabel: String,
    onSend: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LanTheme.palette
    LanCardSurface(
        cornerRadius = 20.dp,
        containerColor = palette.amberSoft,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(LanSpacing.lg), verticalArrangement = Arrangement.spacedBy(LanSpacing.sm)) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = palette.onAmberSoft
            )
            Row(horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm)) {
                ActionFilledButton(
                    label = primaryLabel,
                    icon = R.drawable.ic_send,
                    onClick = onSend,
                    modifier = Modifier.weight(1f)
                )
                ActionOutlinedButton(
                    label = "Bỏ qua",
                    icon = null,
                    onClick = onDismiss
                )
            }
        }
    }
}

@Composable
fun QrCodeCanvas(
    bitmap: ImageBitmap?,
    contentDescription: String,
    size: Dp = 148.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clickMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick).semantics { this.contentDescription = "$contentDescription, chạm để phóng to" }
    } else {
        Modifier
    }
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, LanTheme.palette.cardBorder),
        modifier = modifier.then(clickMod)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .background(Color.White)
                .padding(10.dp)
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = if (onClick == null) contentDescription else null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(size)
                )
            } else {
                Spacer(Modifier.size(size))
            }
        }
    }
}

@Composable
fun EmptyNoticeState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    showArtwork: Boolean = true,
    modifier: Modifier = Modifier
) {
    LanCardSurface(
        cornerRadius = 22.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LanSpacing.sm),
            modifier = Modifier
                .fillMaxWidth()
                .padding(LanSpacing.xl)
        ) {
            if (showArtwork) {
                EmptyFilesArtwork()
                Spacer(Modifier.height(LanSpacing.xs))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(LanSpacing.sm))
                GradientPillButton(
                    label = actionLabel,
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

fun android.graphics.Bitmap?.toComposeBitmap(): ImageBitmap? = this?.asImageBitmap()
