package com.poznote.mobile.ui.main

import com.poznote.mobile.ui.components.AppDropdownMenu
import com.poznote.mobile.i18n.I18n

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.data.Folder
import com.poznote.mobile.data.NoteSummary
import com.poznote.mobile.data.serverFeatures
import com.poznote.mobile.ui.appSafeDrawingPadding
import com.poznote.mobile.ui.iconForNote
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import com.poznote.mobile.ui.theme.selectedSurface
import com.poznote.mobile.util.DiaryDates
import kotlin.math.roundToInt

private enum class KanbanSort(val label: String) {
    UPDATED("По изменению"),
    HEADING("По названию"),
    COMPLETED_LAST("Готовые вниз"),
}

private data class KanbanDrag(
    val note: NoteSummary,
    val originColumn: Int,
    val pointer: Offset,
    val grab: Offset,
    val targetColumn: Int? = null,
    val targetNoteId: Int? = null,
    val insertAfter: Boolean = true,
)

@Composable
fun KanbanScreen(state: AppUiState, vm: AppViewModel) {
    BackHandler { vm.closeBoard() }
    val palette = LocalPoznotePalette.current
    val board = state.folders.firstOrNull { it.id == state.boardFolderId } ?: return
    val columns = state.folders
        .filter { it.parentId == board.id }
        .sortedWith(compareBy({ if (it.displayOrder > 0) it.displayOrder else Int.MAX_VALUE }, { it.name.lowercase() }))
    val rootNotes = remember(state.notes, board.id) {
        state.notes.filter { it.folderId == board.id }
    }
    var showAddColumn by remember { mutableStateOf(false) }
    var newColumnName by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(KanbanSort.UPDATED) }
    var sortMenu by remember { mutableStateOf(false) }
    var drag by remember { mutableStateOf<KanbanDrag?>(null) }
    var boxOrigin by remember { mutableStateOf(Offset.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val columnBounds = remember { mutableStateMapOf<Int, Rect>() }
    val cardBounds = remember { mutableStateMapOf<Int, Rect>() }
    val notesByColumn = remember(state.notes, board.id) {
        state.notes.groupBy { it.folderId ?: board.id }
    }
    val localCompleted = if (state.serverFeatures.kanbanFields) emptyMap() else state.kanbanCompleted


    fun sortNotes(notes: List<NoteSummary>): List<NoteSummary> = when (sort) {
        KanbanSort.UPDATED -> notes.sortedByDescending { it.updated ?: "" }
        KanbanSort.HEADING -> notes.sortedBy { it.heading.lowercase() }
        KanbanSort.COMPLETED_LAST -> notes.sortedWith(
            compareBy(
                { it.kanbanCompleted || localCompleted[it.id] == true },
                { it.heading.lowercase() },
            ),
        )
    }

    fun updateDrag(current: KanbanDrag, pointer: Offset): KanbanDrag {
        val targetColumn = columnBounds.entries
            .firstOrNull { it.value.contains(pointer) }
            ?.key ?: current.targetColumn ?: current.originColumn
        val targetBounds = columnBounds[targetColumn]
        val candidates = notesByColumn[targetColumn].orEmpty()
            .filter { it.id != current.note.id && cardBounds[it.id] != null }
        val over = candidates.firstOrNull { note ->
            val rect = cardBounds[note.id] ?: return@firstOrNull false
            val withinX = targetBounds == null || (pointer.x >= targetBounds.left && pointer.x <= targetBounds.right)
            pointer.y >= rect.top && pointer.y <= rect.bottom && withinX
        }
        if (over != null) {
            val rect = cardBounds[over.id]!!
            val after = pointer.y > rect.center.y
            return current.copy(targetColumn = targetColumn, targetNoteId = over.id, insertAfter = after, pointer = pointer)
        }
        return current.copy(targetColumn = targetColumn, targetNoteId = null, insertAfter = true, pointer = pointer)
    }

    fun finishDrag() {
        val current = drag ?: return
        drag = null
        val targetColumn = current.targetColumn ?: return
        val targetFolderId = targetColumn
        if (targetFolderId == current.originColumn && current.targetNoteId == null) return
        vm.kanbanMoveNote(
            noteId = current.note.id,
            targetFolderId = targetFolderId,
            targetNoteId = current.targetNoteId,
            position = if (current.insertAfter) "after" else "before",
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .appSafeDrawingPadding()
            .onGloballyPositioned { boxOrigin = it.boundsInRoot().topLeft }
            .background(palette.background),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = vm::closeBoard) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = I18n.translate("Назад"), tint = palette.text)
                }
                Icon(
                    Icons.Outlined.Checklist,
                    contentDescription = null,
                    tint = parseColor(board.iconColor, palette.isDark) ?: palette.icon,
                    modifier = Modifier.size(21.dp),
                )
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        board.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Kanban · ${columns.size} колонок",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                    )
                }
                Box {
                    IconButton(onClick = { sortMenu = true }) {
                        Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = I18n.translate("Сортировка"), tint = palette.textMuted)
                    }
                    AppDropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }, centerOnAnchor = true) {
                        KanbanSort.entries.forEach { mode ->
                            val isSelected = mode == sort
                            DropdownMenuItem(
                                modifier = Modifier.selectedSurface(isSelected, palette.selection),
                                text = {
                                    Text(
                                        mode.label,
                                        color = if (isSelected) palette.accent else palette.text,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                },
                                trailingIcon = {
                                    if (isSelected) {
                                        Icon(Icons.Outlined.Check, contentDescription = null, tint = palette.accent)
                                    }
                                },
                                onClick = {
                                    sort = mode
                                    sortMenu = false
                                },
                            )
                        }
                    }
                }
                IconButton(onClick = vm::refresh) {
                    Icon(Icons.Outlined.Refresh, contentDescription = I18n.translate("Обновить"), tint = palette.textMuted)
                }
                IconButton(onClick = { showAddColumn = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = I18n.translate("Добавить колонку"), tint = palette.accent)
                }
            }

            Row(
                Modifier
                    .fillMaxSize()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (rootNotes.isNotEmpty() || columns.isEmpty()) {
                    KanbanColumn(
                        title = "Без колонки",
                        columnKey = board.id,
                        notes = sortNotes(rootNotes),
                        columns = columns,
                        rootFolderId = board.id,
                        completedIds = localCompleted,
                        columnBounds = columnBounds,
                        cardBounds = cardBounds,
                        draggedId = drag?.note?.id,
                        drag = drag,
                        onDragStart = { note, rect, grab ->
                            drag = KanbanDrag(note, board.id, rect.topLeft + grab, grab)
                        },
                        onDrag = { amount -> drag = drag?.let { updateDrag(it, it.pointer + amount) } },
                        onDragEnd = { finishDrag() },
                        onDragCancel = { drag = null },
                        onOpen = vm::openNote,
                        onCreate = { vm.createNote("note", board.id) },
                        onMove = { noteId, folderId -> vm.moveNote(noteId, folderId) },
                        onToggleCompleted = { vm.setKanbanCompleted(it, !it.kanbanCompleted) },
                    )
                }
                columns.forEach { column ->
                    KanbanColumn(
                        title = column.name,
                        columnKey = column.id,
                        notes = sortNotes(notesByColumn[column.id].orEmpty()),
                        columns = columns,
                        rootFolderId = board.id,
                        completedIds = localCompleted,
                        columnBounds = columnBounds,
                        cardBounds = cardBounds,
                        draggedId = drag?.note?.id,
                        drag = drag,
                        onDragStart = { note, rect, grab ->
                            drag = KanbanDrag(note, column.id, rect.topLeft + grab, grab)
                        },
                        onDrag = { amount -> drag = drag?.let { updateDrag(it, it.pointer + amount) } },
                        onDragEnd = { finishDrag() },
                        onDragCancel = { drag = null },
                        onOpen = vm::openNote,
                        onCreate = { vm.createNote("note", column.id) },
                        onMove = { noteId, folderId -> vm.moveNote(noteId, folderId) },
                        onToggleCompleted = { vm.setKanbanCompleted(it, !it.kanbanCompleted) },
                    )
                }
                if (columns.isEmpty()) {
                    Column(
                        Modifier
                            .width(270.dp)
                            .fillMaxHeight()
                            .padding(top = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "В этой папке ещё нет колонок.",
                            color = palette.textMuted,
                            fontSize = 13.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { showAddColumn = true }) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Добавить колонку")
                        }
                    }
                }
            }
        }

        drag?.let { current ->
            val ghostWidth = with(density) {
                ((cardBounds[current.note.id]?.width ?: 240f) / density.density).dp
            }
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(9.dp),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .width(ghostWidth)
                    .offset {
                        IntOffset(
                            (current.pointer.x - current.grab.x - boxOrigin.x).roundToInt(),
                            (current.pointer.y - current.grab.y - boxOrigin.y).roundToInt(),
                        )
                    }
                    .alpha(0.92f),
            ) {
                Text(
                    current.note.heading.ifBlank { "Без названия" },
                    color = palette.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                )
            }
        }
    }

    if (showAddColumn) {
        AlertDialog(
            onDismissRequest = { showAddColumn = false },
            title = { Text("Новая колонка") },
            text = {
                OutlinedTextField(
                    value = newColumnName,
                    onValueChange = { newColumnName = it },
                    label = { Text("Название") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newColumnName.isNotBlank()) {
                        vm.createFolder(newColumnName.trim(), parentId = board.id)
                        newColumnName = ""
                        showAddColumn = false
                    }
                }) { Text("Создать") }
            },
            dismissButton = { TextButton(onClick = { showAddColumn = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun KanbanColumn(
    title: String,
    columnKey: Int,
    notes: List<NoteSummary>,
    columns: List<Folder>,
    rootFolderId: Int,
    completedIds: Map<Int, Boolean>,
    columnBounds: MutableMap<Int, Rect>,
    cardBounds: MutableMap<Int, Rect>,
    draggedId: Int?,
    drag: KanbanDrag?,
    onDragStart: (NoteSummary, Rect, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onOpen: (Int) -> Unit,
    onCreate: () -> Unit,
    onMove: (Int, Int?) -> Unit,
    onToggleCompleted: (NoteSummary) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val highlighted = drag != null && drag.targetColumn == columnKey
    Column(
        Modifier
            .width(272.dp)
            .fillMaxHeight()
            .onGloballyPositioned { columnBounds[columnKey] = it.boundsInRoot() }
            .then(
                if (highlighted) {
                    Modifier.shadow(3.dp, RoundedCornerShape(12.dp), clip = false)
                } else {
                    Modifier
                },
            )
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlighted) palette.selection else palette.surfaceAlt)
            .padding(8.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text("${notes.size}", color = palette.textSubtle, fontSize = 11.sp)
            IconButton(onClick = onCreate, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Outlined.Add, contentDescription = I18n.translate("Новая заметка"), tint = palette.accent, modifier = Modifier.size(17.dp))
            }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp),
        ) {
            items(notes, key = { it.id }) { note ->
                KanbanCard(
                    note = note,
                    columns = columns,
                    rootFolderId = rootFolderId,
                    completed = note.kanbanCompleted || completedIds[note.id] == true,
                    isDragging = draggedId == note.id,
                    onBounds = { cardBounds[note.id] = it },
                    onDragStart = { rect, grab -> onDragStart(note, rect, grab) },
                    onDrag = onDrag,
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel,
                    onOpen = onOpen,
                    onMove = onMove,
                    onToggleCompleted = onToggleCompleted,
                )
            }
            if (notes.isEmpty()) {
                item {
                    Text(
                        "Пусто",
                        color = palette.textSubtle,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun KanbanCard(
    note: NoteSummary,
    columns: List<Folder>,
    rootFolderId: Int,
    completed: Boolean,
    isDragging: Boolean,
    onBounds: (Rect) -> Unit,
    onDragStart: (Rect, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onOpen: (Int) -> Unit,
    onMove: (Int, Int?) -> Unit,
    onToggleCompleted: (NoteSummary) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    var menu by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    PoznoteSurface(
        color = if (completed) palette.surfaceSunken else palette.surface,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isDragging) 0.35f else 1f)
            .onGloballyPositioned {
                bounds = it.boundsInRoot()
                onBounds(bounds)
            }
            .pointerInput(note.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset -> onDragStart(bounds, offset) },
                    onDrag = { change, amount ->
                        change.consume()
                        onDrag(amount)
                    },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel,
                )
            }
            .clickable { onOpen(note.id) },
    ) {
        Column(Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    iconForNote(note.type, note.icon),
                    contentDescription = null,
                    tint = parseColor(note.iconColor, palette.isDark) ?: palette.icon,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    note.heading.ifBlank { "Без названия" },
                    color = if (completed) palette.textMuted else palette.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onToggleCompleted(note) }, modifier = Modifier.size(30.dp)) {
                    Icon(
                        if (completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (completed) I18n.translate("Вернуть в работу") else I18n.translate("Завершить"),
                        tint = if (completed) palette.success else palette.textSubtle,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = null, tint = palette.textSubtle, modifier = Modifier.size(16.dp))
                    }
                    AppDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Открыть") },
                            onClick = { menu = false; onOpen(note.id) },
                        )
                        DropdownMenuItem(
                            text = { Text(if (completed) "Вернуть в работу" else "Завершить") },
                            onClick = { menu = false; onToggleCompleted(note) },
                        )
                        DropdownMenuItem(
                            text = { Text("Переместить в…") },
                            onClick = { menu = false },
                            enabled = false,
                        )
                        columns.filter { it.id != note.folderId }.forEach { column ->
                            DropdownMenuItem(
                                text = { Text(column.name) },
                                onClick = {
                                    menu = false
                                    onMove(note.id, column.id)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Без колонки") },
                            onClick = {
                                menu = false
                                onMove(note.id, rootFolderId)
                            },
                        )
                    }
                }
            }
            if (note.tags.isNotBlank()) {
                Text(
                    note.tagList.joinToString(" · ") { "#$it" },
                    color = palette.textSubtle,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp, end = 6.dp),
                )
            }
            Text(
                DiaryDates.displayDateTime(note.updated).orEmpty(),
                color = palette.textSubtle,
                fontSize = 9.sp,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}
