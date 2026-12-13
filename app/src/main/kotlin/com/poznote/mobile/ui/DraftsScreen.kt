package com.poznote.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import com.poznote.mobile.ui.components.AppPrimaryButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.i18n.I18n
import com.poznote.mobile.ui.components.AppTextButton as TextButton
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
import com.poznote.mobile.data.FileCache
import com.poznote.mobile.util.diffLines
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DraftsScreen(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    var deleteTarget by remember { mutableStateOf<FileCache.Draft?>(null) }

    BackHandler(onBack = vm::closeDrafts)
    LaunchedEffect(Unit) { vm.loadDrafts() }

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
            IconButton(onClick = vm::closeDrafts) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = I18n.translate("Назад"), tint = palette.text)
            }
            Icon(Icons.Outlined.Storage, contentDescription = null, tint = palette.accent, modifier = Modifier.size(21.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Черновики", style = MaterialTheme.typography.titleLarge, color = palette.text)
                Text(
                    I18n.tr(
                        "{0} {1} в очереди",
                        state.drafts.size,
                        pluralDrafts(state.drafts.size),
                    ),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                )
            }
            if (state.drafts.isNotEmpty()) {
                TextButton(onClick = vm::syncDrafts, enabled = !state.draftsSyncing) {
                    Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Отправить все", fontSize = 12.sp)
                }
            }
        }

        Text(
            "Черновики, не ушедшие на сервер. При отправке версия на сервере сравнивается с базовой; если заметку изменили, откроется выбор версии.",
            color = palette.textMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
        )

        state.draftsMessage?.let { message ->
            Surface(
                color = palette.accentSoft,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            ) {
                Text(
                    message,
                    color = palette.accent,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
        }

        if (state.draftsSyncing) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            }
        }

        when {
            state.draftsLoading && state.drafts.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp)
                }
            }

            state.drafts.isEmpty() -> {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = palette.textSubtle, modifier = Modifier.size(46.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Очередь пуста", color = palette.text, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Всё сохранено на сервере. Если сеть пропадёт во время редактирования, черновик появится здесь.",
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 5.dp),
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.drafts, key = { it.noteId }) { draft ->
                        DraftCard(
                            draft = draft,
                            busy = state.draftsSyncing,
                            onOpen = {
                                vm.closeDrafts()
                                vm.openNote(draft.noteId)
                            },
                            onSend = { vm.syncDraft(draft.noteId) },
                            onResolve = { vm.openConflict(draft) },
                            onDelete = { deleteTarget = draft },
                        )
                    }
                }
            }
        }
    }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить черновик?") },
            text = { Text("Несохранённые изменения этой заметки будут потеряны. Версия на сервере не изменится.") },
            confirmButton = {
                TextButton(onClick = {
                    val target = deleteTarget
                    deleteTarget = null
                    if (target != null) vm.discardDraft(target.noteId)
                }) { Text("Удалить", color = palette.danger) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Отмена") }
            },
        )
    }

    if (state.conflictDraft != null) {
        ConflictDialog(state = state, vm = vm)
    }
}

@Composable
private fun DraftCard(
    draft: FileCache.Draft,
    busy: Boolean,
    onOpen: () -> Unit,
    onSend: () -> Unit,
    onResolve: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val preview = previewText(draft.content, draft.type)
    PoznoteSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = if (draft.conflict) onResolve else onOpen),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        draft.heading.ifBlank { "Без названия" },
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            formatDraftTime(draft.savedAt),
                            draft.workspace?.takeIf { it.isNotBlank() },
                            draft.type,
                        ).joinToString(" · "),
                        color = palette.textSubtle,
                        fontSize = 10.sp,
                    )
                }
                val (label, color) = when {
                    draft.conflict -> "конфликт" to palette.danger
                    draft.lastError != null -> "ошибка" to palette.warning
                    else -> "ждёт отправки" to palette.accent
                }
                Text(
                    label,
                    color = color,
                    fontSize = 9.sp,
                    modifier = Modifier
                        .background(color.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
            if (preview.isNotBlank()) {
                Text(
                    preview,
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (draft.lastError != null) {
                Text(
                    draft.lastError,
                    color = palette.warning,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onOpen) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Открыть", fontSize = 11.sp)
                }
                if (draft.conflict) {
                    TextButton(onClick = onResolve) { Text("Разрешить", fontSize = 11.sp) }
                } else {
                    TextButton(onClick = onSend, enabled = !busy) {
                        Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Отправить", fontSize = 11.sp)
                    }
                }
                TextButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = palette.danger, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun ConflictDialog(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val draft = state.conflictDraft ?: return
    val server = state.conflictNote
    var showDiff by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = vm::closeConflict,
        title = { Text("Конфликт версий") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    "Заметку изменили на сервере после того, как был сохранён черновик. Что оставить?",
                    color = palette.text,
                    fontSize = 13.sp,
                )
                state.conflictError?.let { error ->
                    Text(
                        error,
                        color = palette.danger,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (state.conflictLoading) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(80.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                } else {
                    if (server != null && draft.type != "tasklist") {
                        TextButton(
                            onClick = { showDiff = !showDiff },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (showDiff) "Скрыть различия" else "Показать различия", fontSize = 11.sp)
                        }
                    }
                    if (showDiff && server != null) {
                        val lines = remember(draft.content, server.content) {
                            diffLines(
                                previewText(draft.content, draft.type, limit = 0),
                                previewText(server.content, server.type, limit = 0),
                            )
                        }
                        if (lines.none { it.kind != 0 }) {
                            Text(
                                "Содержимое совпадает. Отличаться могут только заголовок или теги.",
                                color = palette.textMuted,
                                fontSize = 11.sp,
                            )
                        } else {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp)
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
                        PreviewBlock(
                            title = "На устройстве",
                            text = previewText(draft.content, draft.type),
                            heading = draft.heading,
                            tint = palette.accent,
                        )
                        if (server != null) {
                            PreviewBlock(
                                title = "На сервере",
                                text = previewText(server.content, server.type),
                                heading = server.heading,
                                tint = palette.warning,
                            )
                        }
                    }
                }
                if (draft.type != "tasklist") {
                    TextButton(
                        onClick = { vm.resolveConflict(useLocal = true, merge = true) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Объединить изменения автоматически", fontSize = 11.sp)
                    }
                    TextButton(
                        onClick = { vm.resolveConflict(useLocal = true, appendLocal = true) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "Если не получится — добавить моё в конец серверного",
                            fontSize = 10.sp,
                            color = palette.textMuted,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.resolveConflict(useLocal = true) }) { Text("Моё") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = vm::closeConflict) { Text("Отмена", color = palette.textMuted) }
                TextButton(onClick = { vm.resolveConflict(useLocal = false) }) { Text("Серверное") }
            }
        },
    )
}

@Composable
private fun PreviewBlock(title: String, heading: String, text: String, tint: androidx.compose.ui.graphics.Color) {
    val palette = LocalPoznotePalette.current
    Column(Modifier.padding(top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(7.dp)
                    .background(tint, RoundedCornerShape(4.dp)),
            )
            Spacer(Modifier.width(5.dp))
            Text(title, color = tint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(
            heading.ifBlank { "Без названия" },
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 3.dp),
        )
        Surface(
            color = palette.surfaceSunken,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        ) {
            Text(
                text.ifBlank { "Пустая заметка" },
                color = palette.textSecondary,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            )
        }
    }
}

private fun previewText(content: String, type: String?, limit: Int = 900): String {
    val raw = if (type == "note") {
        content
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    } else {
        content
    }
    val trimmed = raw.trim()
    return if (limit > 0) trimmed.take(limit) else trimmed
}

private fun formatDraftTime(time: Long): String =
    SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(time))

private fun pluralDrafts(count: Int): String = when {
    count % 10 == 1 && count % 100 != 11 -> "черновик"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "черновика"
    else -> "черновиков"
}
