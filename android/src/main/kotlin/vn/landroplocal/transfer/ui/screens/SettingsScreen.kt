package vn.landroplocal.transfer.ui.screens

import android.os.Build
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.landroplocal.transfer.LanDropUiState
import vn.landroplocal.transfer.R
import vn.landroplocal.transfer.ThemePreference
import vn.landroplocal.transfer.ui.components.ActionFilledButton
import vn.landroplocal.transfer.ui.components.ActionOutlinedButton
import vn.landroplocal.transfer.ui.components.ActionTonalButton
import vn.landroplocal.transfer.ui.components.LanCardSurface
import vn.landroplocal.transfer.ui.components.SectionHeading
import vn.landroplocal.transfer.ui.components.TabularText
import vn.landroplocal.transfer.ui.theme.LanSpacing
import vn.landroplocal.transfer.ui.theme.LanTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: LanDropUiState,
    appVersionName: String,
    onDeviceNameChange: (String) -> Unit,
    onSaveDeviceName: (String) -> Unit,
    onPickReceiveFolder: () -> Unit,
    onResetReceiveFolderDefault: () -> Unit,
    onThemeMode: (ThemePreference) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onBackupChargingOnly: (Boolean) -> Unit,
    onPickBackupFolder: () -> Unit,
    onRunBackupNow: () -> Unit,
    onDisableBackup: () -> Unit,
    onRefreshNetwork: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LanTheme.palette

    LazyColumn(
        contentPadding = PaddingValues(start = LanSpacing.lg, end = LanSpacing.lg, top = LanSpacing.sm, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(LanSpacing.lg),
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        item(key = "sec_device") {
            LanCardSurface(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(LanSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(LanSpacing.md)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(Icons.Rounded.Smartphone, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                        SectionHeading("Định danh & lưu trữ")
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = state.deviceNameInput,
                            onValueChange = onDeviceNameChange,
                            label = { Text("Tên điện thoại hiển thị") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { onSaveDeviceName(state.deviceNameInput) }),
                            modifier = Modifier.weight(1f)
                        )
                        ActionTonalButton(
                            label = "Lưu",
                            icon = null,
                            onClick = { onSaveDeviceName(state.deviceNameInput) }
                        )
                    }

                    HorizontalDivider(color = palette.cardBorder)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LanSpacing.md),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.skySoft)
                        ) {
                            Icon(Icons.Rounded.Folder, null, tint = palette.skyAccent, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Thư mục lưu file mặc định", style = MaterialTheme.typography.titleSmall)
                            TabularText(
                                text = state.hostSaveFolderLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                mono = true
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = onPickReceiveFolder,
                                modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                            ) { Text("Chọn") }
                            if (state.hostSaveFolderLabel != "Download/LanDrop") {
                                TextButton(
                                    onClick = onResetReceiveFolderDefault,
                                    modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                                ) { Text("Mặc định") }
                            }
                        }
                    }
                }
            }
        }

        item(key = "sec_theme") {
            LanCardSurface(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(LanSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(LanSpacing.md)
                ) {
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
                            Icon(Icons.Rounded.Palette, null, tint = palette.skyAccent, modifier = Modifier.size(20.dp))
                        }
                        SectionHeading("Giao diện & Màu sắc")
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = state.themeMode == ThemePreference.SYSTEM,
                            onClick = { onThemeMode(ThemePreference.SYSTEM) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                            modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                        ) { Text("Hệ thống", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        SegmentedButton(
                            selected = state.themeMode == ThemePreference.LIGHT,
                            onClick = { onThemeMode(ThemePreference.LIGHT) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                            modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                        ) { Text("Sáng", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        SegmentedButton(
                            selected = state.themeMode == ThemePreference.DARK,
                            onClick = { onThemeMode(ThemePreference.DARK) },
                            shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                            modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                        ) { Text("Tối", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = LanSpacing.touchMin)
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = LanSpacing.sm)) {
                                Text("Màu theo hình nền (Android 12+)", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = "Tắt để giữ bảng màu tím-xanh đặc trưng của LanDrop",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = state.dynamicColor, onCheckedChange = onDynamicColor)
                        }
                    }
                }
            }
        }

        item(key = "sec_backup") {
            LanCardSurface(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(LanSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(LanSpacing.md)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.amberSoft)
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, null, tint = palette.onAmberSoft, modifier = Modifier.size(20.dp))
                        }
                        SectionHeading("Sao lưu ảnh & video về PC")
                    }

                    val readyBackup = state.isConnected && state.hostKind == "pc" && state.isTrusted
                    Text(
                        text = when {
                            readyBackup -> "Tự đồng bộ ảnh/video trong thư mục đã chọn khi dùng Wi-Fi không giới hạn. ${state.backupLastSummary}"
                            state.isConnected && state.hostKind == "pc" -> "Quét QR trên PC rồi chọn Ghi nhớ máy trong phần Thiết bị và quyền trên PC để bật sao lưu."
                            else -> "Kết nối tới LanDrop PC (quét QR và chọn Ghi nhớ máy) để sao lưu ảnh định kỳ."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = LanSpacing.touchMin)
                    ) {
                        Text("Chỉ sao lưu khi đang sạc", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = state.backupChargingOnly, onCheckedChange = onBackupChargingOnly)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm), modifier = Modifier.fillMaxWidth()) {
                        ActionFilledButton(
                            label = "Chọn thư mục",
                            icon = R.drawable.ic_folder,
                            onClick = onPickBackupFolder,
                            enabled = readyBackup,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.backupEnabled) {
                            ActionTonalButton(
                                label = "Chạy ngay",
                                icon = R.drawable.ic_refresh,
                                onClick = onRunBackupNow,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (state.backupEnabled) {
                        ActionOutlinedButton(
                            label = "Tắt sao lưu tự động",
                            icon = null,
                            onClick = onDisableBackup,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        item(key = "sec_diag") {
            LanCardSurface(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(LanSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(LanSpacing.sm)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LanSpacing.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.emeraldSoft)
                        ) {
                            Icon(Icons.Rounded.Router, null, tint = palette.emeraldOk, modifier = Modifier.size(20.dp))
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            SectionHeading("Mạng & hệ thống")
                        }
                        TextButton(
                            onClick = onRefreshNetwork,
                            modifier = Modifier.defaultMinSize(minHeight = LanSpacing.touchMin)
                        ) { Text("Kiểm tra") }
                    }
                    val ipText = if (state.hostEndpoints.isEmpty()) {
                        "Chưa có IP Wi-Fi hoặc Hotspot"
                    } else {
                        state.hostEndpoints.joinToString("\n") { "• ${it.label}" }
                    }
                    TabularText(
                        text = "$ipText\n• Cổng: 8875 (HTTP) / 8876 (TLS PC) / UDP 38875\n• Phiên bản: LanDrop Android $appVersionName",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        mono = true
                    )
                }
            }
        }

        item(key = "settings_bottom") {
            Spacer(Modifier.height(LanSpacing.md))
        }
    }
}
