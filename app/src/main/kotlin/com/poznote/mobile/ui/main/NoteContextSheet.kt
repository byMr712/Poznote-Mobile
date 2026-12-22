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
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.LabelOff
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.data.NoteSummary
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.theme.LocalPoznotePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteContextSheet(
    note: NoteSummary,
    isOffline: Boolean,
    localMode: Boolean = false,
    readOnly: Boolean = false,
    sharedWorkspace: Boolean = false,
    diaryMode: Boolean = false,
    onCopyLink: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onFavorite: () -> Unit,
    onAddTags: () -> Unit,
    onClearTags: () -> Unit,
    onSpeedDial: () -> Unit,
    onOffline: () -> Unit,
    onDuplicate: () -> Unit,
    onShortcut: () -> Unit,
    onMove: () -> Unit,
    onTransfer: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isFavorite = note.isFavorite
    val isSpeedDial = note.tagList.any { it.equals("speed-dial", ignoreCase = true) }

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
            item { NoteContextRow(Icons.AutoMirrored.Outlined.OpenInNew, "Открыть", onClick = onOpen) }
            if (diaryMode) {
                onCopyLink?.let { copy ->
                    item { NoteContextRow(Icons.Outlined.Link, "Скопировать ссылки вставки", onClick = copy) }
                }
                if (!readOnly) {
                    item { HorizontalDivider(color = palette.borderLight) }
                    item {
                        NoteContextRow(
                            Icons.Outlined.DeleteOutline,
                            "Удалить запись",
                            danger = true,
                            onClick = onDelete,
                        )
                    }
                }
            } else {
            if (!readOnly) {
                item { NoteContextRow(Icons.Outlined.Edit, "Переименовать заметку", onClick = onRename) }
                item {
                    NoteContextRow(
                        if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        if (isFavorite) "Убрать из избранного" else "Добавить в избранное",
                        onClick = onFavorite,
                    )
                }
                item { NoteContextRow(Icons.AutoMirrored.Outlined.Label, "Добавить теги", onClick = onAddTags) }
                item { NoteContextRow(Icons.AutoMirrored.Outlined.LabelOff, "Удалить теги", onClick = onClearTags) }
                item {
                    NoteContextRow(
                        Icons.Outlined.Bolt,
                        if (isSpeedDial) "Убрать из быстрого доступа" else "Добавить в быстрый доступ",
                        onClick = onSpeedDial,
                    )
                }
            }
            if (!localMode && !sharedWorkspace) {
                item {
                    NoteContextRow(
                        if (isOffline) Icons.Outlined.Cloud else Icons.Outlined.CloudOff,
                        if (isOffline) "Больше не хранить офлайн" else "Хранить офлайн",
                        onClick = onOffline,
                    )
                }
            }
            item { NoteContextRow(Icons.Outlined.Link, "Создать ярлык", onClick = onShortcut) }
            if (!readOnly) {
                item { HorizontalDivider(color = palette.borderLight) }
                item { NoteContextRow(Icons.Outlined.ContentCopy, "Дублировать", onClick = onDuplicate) }
                item { NoteContextRow(Icons.AutoMirrored.Outlined.DriveFileMove, "Переместить заметку", onClick = onMove) }
                if (!sharedWorkspace) {
                    item { NoteContextRow(Icons.AutoMirrored.Outlined.Send, "Отправить на другой аккаунт", onClick = onTransfer) }
                    item { NoteContextRow(Icons.Outlined.Share, "Поделиться", onClick = onShare) }
                    item { HorizontalDivider(color = palette.borderLight) }
                    item { NoteContextRow(Icons.Outlined.Archive, "В архив", onClick = onArchive) }
                }
                item {
                    NoteContextRow(
                        Icons.Outlined.DeleteOutline,
                        "Удалить заметку",
                        danger = true,
                        onClick = onDelete,
                    )
                }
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
private fun NoteContextRow(
    icon: ImageVector,
    label: String,
    hint: String? = null,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val color = if (danger) palette.danger else palette.text
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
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
            color = color,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
        )
        if (hint != null) {
            Text(
                hint,
                color = palette.textSubtle,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}
