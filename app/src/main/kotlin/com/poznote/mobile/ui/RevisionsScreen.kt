package com.poznote.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import com.poznote.mobile.ui.components.AppPrimaryButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import com.poznote.mobile.i18n.I18n
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.data.Note
import com.poznote.mobile.data.Snapshot
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import com.poznote.mobile.util.DiaryDates
import com.poznote.mobile.util.DiffLine
import com.poznote.mobile.util.diffLines

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RevisionsScreen(
    note: Note,
    state: AppUiState,
    vm: AppViewModel,
    onClose: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    var restoreTarget by remember { mutableStateOf<Snapshot?>(null) }
    var deleteTarget by remember { mutableStateOf<Snapshot?>(null) }
    var diffMode by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    BackHandler(onBack = onClose)
    LaunchedEffect(note.id) { vm.loadSnapshots(note.id) }

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .appSafeDrawingPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = I18n.translate("Назад"), tint = palette.text)
            }
            Icon(Icons.Outlined.History, contentDescription = null, tint = palette.accent, modifier = Modifier.size(21.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("История версий", style = MaterialTheme.typography.titleLarge, color = palette.text)
                Text(
                    note.heading.ifBlank { "Заметка #${note.id}" },
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { vm.loadSnapshots(note.id) }) {
                Icon(Icons.Outlined.Refresh, contentDescription = I18n.translate("Обновить"), tint = palette.textMuted)
            }
            TextButton(onClick = { vm.createSnapshot(note.id) }) {
                Text("Сохранить версию", fontSize = 12.sp)
            }
        }

        if (state.snapshotsLoading && state.snapshots.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    CurrentVersionCard(note)
                }
                if (state.snapshots.isEmpty()) {
                    item {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(30.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                Icons.Outlined.History,
                                contentDescription = null,
                                tint = palette.textSubtle,
                                modifier = Modifier.size(42.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("Версий пока нет", color = palette.text, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Автоматическая версия появится после редактирования заметки. Можно сохранить версию вручную.",
                                color = palette.textMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                } else {
                    items(state.snapshots, key = { it.snapshotKey }) { snapshot ->
                        SnapshotCard(
                            snapshot = snapshot,
                            sameAsCurrent = snapshot.contentHash != null && snapshot.contentHash == state.snapshotsCurrentHash,
                            onClick = { vm.loadSnapshotDetail(note.id, snapshot.snapshotKey) },
                            onRestore = { restoreTarget = snapshot },
                            onDelete = { deleteTarget = snapshot },
                        )
                    }
                }
            }
        }
    }

    if (state.snapshotDetail != null || state.snapshotDetailLoading) {
        ModalBottomSheet(
            onDismissRequest = { vm.clearSnapshotDetail() },
            sheetState = sheetState,
        ) {
            val snapshot = state.snapshotDetail
            if (snapshot == null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp)
                }
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 22.dp),
                ) {
                    Text(
                        snapshot.heading?.ifBlank { note.heading } ?: note.heading,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.text,
                    )
                    Text(
                        listOfNotNull(
                            snapshot.createdAt,
                            snapshot.date,
                            if (snapshot.manual) "вручную" else "автоматически",
                            snapshot.origin?.takeIf { it.isNotBlank() }?.let { "origin: $it" },
                        ).joinToString(" · "),
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    if (!snapshot.tags.isNullOrBlank()) {
                        Text(
                            snapshot.tags,
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = palette.borderLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { diffMode = false }) {
                            Text(
                                "Текст",
                                fontSize = 12.sp,
                                color = if (!diffMode) palette.accent else palette.textMuted,
                                fontWeight = if (!diffMode) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                        TextButton(onClick = { diffMode = true }) {
                            Text(
                                "Сравнить с текущей",
                                fontSize = 12.sp,
                                color = if (diffMode) palette.accent else palette.textMuted,
                                fontWeight = if (diffMode) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                    if (diffMode) {
                        val oldText = previewText(snapshot.type, snapshot.content.orEmpty())
                        val newText = previewText(note.type, note.content)
                        val lines = remember(oldText, newText) { diffLines(oldText, newText) }
                        if (lines.none { it.kind != 0 }) {
                            Text("Содержимое совпадает с текущей версией.", color = palette.textMuted, fontSize = 13.sp)
                        } else {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 380.dp)
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                lines.forEach { line ->
                                    val bg = when (line.kind) {
                                        1 -> palette.success.copy(alpha = 0.14f)
                                        -1 -> palette.danger.copy(alpha = 0.14f)
                                        else -> palette.surface.copy(alpha = 0f)
                                    }
                                    Text(
                                        (if (line.kind == 1) "+ " else if (line.kind == -1) "− " else "  ") + line.text,
                                        color = when (line.kind) {
                                            1 -> palette.success
                                            -1 -> palette.danger
                                            else -> palette.textMuted
                                        },
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(bg)
                                            .padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        SelectionContainer {
                            Text(
                                snapshotPreview(snapshot),
                                color = palette.text,
                                fontSize = if (snapshot.type == "note") 14.sp else 13.sp,
                                fontFamily = if (snapshot.type == "markdown" || snapshot.type == "tasklist") {
                                    FontFamily.Monospace
                                } else {
                                    FontFamily.Default
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 380.dp)
                                    .verticalScroll(rememberScrollState()),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                vm.clearSnapshotDetail()
                                restoreTarget = snapshot
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Восстановить")
                        }
                        TextButton(
                            onClick = {
                                vm.clearSnapshotDetail()
                                deleteTarget = snapshot
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.danger),
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Удалить")
                        }
                    }
                }
            }
        }
    }

    if (restoreTarget != null) {
        AlertDialog(
            onDismissRequest = { restoreTarget = null },
            title = { Text("Восстановить версию?") },
            text = {
                Text(
                    I18n.tr(
                        "Содержимое заметки будет заменено версией от {0}. " +
                            "Текущее состояние не сохранится автоматически — при необходимости сначала нажми «Сохранить версию».",
                        restoreTarget?.createdAt ?: restoreTarget?.date ?: "",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = restoreTarget
                    restoreTarget = null
                    if (target != null) vm.restoreSnapshot(note.id, target.snapshotKey)
                }) { Text("Восстановить") }
            },
            dismissButton = { TextButton(onClick = { restoreTarget = null }) { Text("Отмена") } },
        )
    }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить версию?") },
            text = { Text("Версия будет удалена навсегда. Содержимое заметки не изменится.") },
            confirmButton = {
                TextButton(onClick = {
                    val target = deleteTarget
                    deleteTarget = null
                    if (target != null) vm.deleteSnapshot(note.id, target.snapshotKey)
                }) { Text("Удалить", color = palette.danger) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun CurrentVersionCard(note: Note) {
    val palette = LocalPoznotePalette.current
    PoznoteSurface(
        color = palette.selection,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Текущая версия", color = palette.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            Text(
                note.heading,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                listOfNotNull(DiaryDates.displayDateTime(note.updated), "${note.wordCount} слов").joinToString(" · "),
                color = palette.textMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun SnapshotCard(
    snapshot: Snapshot,
    sameAsCurrent: Boolean,
    onClick: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    PoznoteSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        snapshot.heading?.ifBlank { "Без названия" } ?: "Без названия",
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            snapshot.createdAt,
                            snapshot.date,
                            "${snapshot.size} Б",
                        ).joinToString(" · "),
                        color = palette.textMuted,
                        fontSize = 10.sp,
                    )
                }
                if (sameAsCurrent) {
                    Text(
                        "как сейчас",
                        color = palette.success,
                        fontSize = 9.sp,
                        modifier = Modifier
                            .background(palette.success.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
                if (snapshot.manual) {
                    Text(
                        "вручную",
                        color = palette.accent,
                        fontSize = 9.sp,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .background(palette.accentSoft, RoundedCornerShape(6.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onRestore) { Text("Восстановить", fontSize = 11.sp) }
                TextButton(onClick = onDelete) { Text("Удалить", fontSize = 11.sp, color = palette.danger) }
            }
        }
    }
}

private fun snapshotPreview(snapshot: Snapshot): String =
    previewText(snapshot.type, snapshot.content.orEmpty())

private fun previewText(type: String, rawContent: String): String {
    val raw = rawContent.ifBlank { "" }
    return if (type == "note") {
        raw.replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    } else {
        raw
    }
}


