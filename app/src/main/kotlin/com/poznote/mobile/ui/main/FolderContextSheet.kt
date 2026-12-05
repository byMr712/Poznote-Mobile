package com.poznote.mobile.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.data.Folder
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.theme.LocalPoznotePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderContextSheet(
    folder: Folder,
    count: Int,
    pinned: Boolean,
    favorite: Boolean,
    offline: Boolean,
    localMode: Boolean,
    readOnly: Boolean = false,
    onDismiss: () -> Unit,
    onAction: (FolderAction) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.text,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(21.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        folder.name,
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text("$count", color = palette.textSubtle, fontSize = 12.sp)
                }
                HorizontalDivider(color = palette.borderLight)
            }
            if (!readOnly) {
                item { FolderContextRow(Icons.Outlined.Edit, "Переименовать", onAction, FolderAction.RENAME) }
                item { FolderContextRow(Icons.Outlined.CreateNewFolder, "Новая подпапка", onAction, FolderAction.SUBFOLDER) }
                item { FolderContextRow(Icons.AutoMirrored.Outlined.DriveFileMove, "Переместить", onAction, FolderAction.MOVE) }
                item { FolderContextRow(Icons.Outlined.SwapHoriz, "Переместить заметки", onAction, FolderAction.MOVE_FILES) }
                item { FolderContextRow(Icons.Outlined.ContentCopy, "Дублировать", onAction, FolderAction.DUPLICATE) }
                item { HorizontalDivider(color = palette.borderLight) }
                item { FolderContextRow(Icons.Outlined.Image, "Иконка", onAction, FolderAction.ICON) }
                item { FolderContextRow(Icons.Outlined.Palette, "Цвет", onAction, FolderAction.COLOR) }
                if (!localMode) {
                    item { FolderContextRow(Icons.Outlined.Share, "Поделиться", onAction, FolderAction.SHARE) }
                    item { FolderContextRow(Icons.AutoMirrored.Outlined.Send, "Отправить на другой аккаунт", onAction, FolderAction.TRANSFER) }
                }
            }
            item { FolderContextRow(Icons.Outlined.Download, "Экспорт ZIP", onAction, FolderAction.EXPORT) }
            if (!localMode) {
                item {
                    FolderContextRow(
                        if (offline) Icons.Outlined.Cloud else Icons.Outlined.CloudOff,
                        if (offline) "Убрать из офлайна" else "Хранить офлайн",
                        onAction,
                        FolderAction.OFFLINE,
                    )
                }
            }
            if (!readOnly) {
                item { HorizontalDivider(color = palette.borderLight) }
                item { FolderContextRow(Icons.Outlined.ArrowUpward, "Выше в списке", onAction, FolderAction.UP) }
                item { FolderContextRow(Icons.Outlined.ArrowDownward, "Ниже в списке", onAction, FolderAction.DOWN) }
                item {
                    FolderContextRow(
                        Icons.Outlined.PushPin,
                        if (pinned) "Открепить" else "Закрепить",
                        onAction,
                        FolderAction.PIN,
                    )
                }
                item {
                    FolderContextRow(
                        if (favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        if (favorite) "Убрать из избранного" else "В избранное",
                        onAction,
                        FolderAction.FAVORITE,
                    )
                }
                item { HorizontalDivider(color = palette.borderLight) }
                item { FolderContextRow(Icons.Outlined.Archive, "В архив", onAction, FolderAction.ARCHIVE) }
                item { FolderContextRow(Icons.Outlined.DeleteSweep, "Очистить", onAction, FolderAction.EMPTY) }
                item {
                    FolderContextRow(
                        Icons.Outlined.DeleteOutline,
                        "Удалить",
                        onAction,
                        FolderAction.DELETE,
                        danger = true,
                    )
                }
            }
            item {
                HorizontalDivider(color = palette.borderLight, modifier = Modifier.padding(top = 6.dp))
            }
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .padding(top = 2.dp),
                    ) {
                        Text("Отмена", color = palette.textMuted)
                    }
                }
            }
            item { Spacer(Modifier.height(6.dp)) }
        }
    }
}

@Composable
private fun FolderContextRow(
    icon: ImageVector,
    label: String,
    onAction: (FolderAction) -> Unit,
    action: FolderAction,
    danger: Boolean = false,
) {
    val palette = LocalPoznotePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onAction(action) }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (danger) palette.danger else palette.textSecondary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            label,
            color = if (danger) palette.danger else palette.text,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
        )
    }
}
