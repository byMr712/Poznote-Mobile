package com.poznote.mobile.ui.main

import com.poznote.mobile.i18n.I18n

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.poznote.mobile.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.ui.components.AppEmptyState
import com.poznote.mobile.ui.components.AppScreenHeader
import com.poznote.mobile.data.TaskItem
import com.poznote.mobile.data.TaskNote
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import com.poznote.mobile.ui.theme.selectionChipColors
import com.poznote.mobile.ui.theme.selectionChipElevation
import com.poznote.mobile.ui.theme.NoteColors
import java.time.LocalDate

private enum class TaskFilter(val label: String) {
    OPEN("Открытые"),
    DONE("Готовые"),
    ALL("Все"),
    IMPORTANT("Важные"),
    OVERDUE("Просроченные"),
    DATED("Со сроком"),
    HIGH("Высокий"),
    MEDIUM("Средний"),
    LOW("Низкий"),
}

@Composable
fun TasksScreen(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    var filter by rememberSaveable { mutableStateOf(TaskFilter.OPEN) }

    val allTasks = remember(state.tasks) { state.tasks.flatMap { note -> note.tasks } }
    val completed = remember(allTasks) { allTasks.count { it.completed } }
    val total = allTasks.size
    val progress = if (total == 0) 0f else completed.toFloat() / total
    val lists = remember(state.tasks, filter) {
        state.tasks.mapNotNull { note ->
            visibleTasksFor(note, filter).takeIf { it.isNotEmpty() }?.let { note to it }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        AppScreenHeader(
            title = "Задачи",
            subtitle = if (total == 0) "Нет задач" else "$completed из $total выполнено",
            actions = {
                IconButton(onClick = vm::loadTasks) {
                    Icon(Icons.Outlined.Refresh, contentDescription = I18n.translate("Обновить"), tint = palette.textMuted)
                }
            },
        )

        if (total > 0) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = palette.accent,
                trackColor = palette.surfaceSunken,
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TaskFilter.entries.forEach { item ->
                FilterChip(
                    selected = filter == item,
                    onClick = { filter = item },
                    colors = selectionChipColors(),
                    elevation = selectionChipElevation(filter == item),
                    label = { Text(item.label, fontSize = 12.sp) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.tasks.isEmpty()) {
                item {
                    AppEmptyState(
                        title = "Списков задач пока нет",
                        text = "Создай заметку типа «Список задач» и добавь пункты.",
                        icon = Icons.Outlined.CheckCircle,
                    )
                }
            } else if (lists.isEmpty()) {
                item {
                    AppEmptyState(
                        title = "Нет задач",
                        text = "Под выбранный фильтр списков нет.",
                        icon = Icons.Outlined.CheckCircle,
                    )
                }
            }
            items(lists, key = { "tasknote-${it.first.id}" }) { (note, visible) ->
                TaskNoteCard(note, visible, onClickNote = { vm.openNote(note.id) }, vm = vm)
            }
        }
    }
}

/**
 * "Open" and "Done" describe whole lists: a list stays open while at least one
 * of its items is unchecked, and becomes done only when every item is checked.
 * The card keeps all its items, so completed ones remain visible and the
 * "1 / 3" counter reads naturally.
 */
private fun visibleTasksFor(note: TaskNote, filter: TaskFilter): List<TaskItem> = when (filter) {
    TaskFilter.OPEN -> note.tasks.takeIf { list -> list.any { !it.completed } }
    TaskFilter.DONE -> note.tasks.takeIf { list -> list.isNotEmpty() && list.all { it.completed } }
    TaskFilter.ALL -> note.tasks
    TaskFilter.IMPORTANT -> note.tasks.filter { it.important || it.priority == "high" }
    TaskFilter.OVERDUE -> note.tasks.filter { !it.completed && isOverdue(it.dueAt) }
    TaskFilter.DATED -> note.tasks.filter { !it.dueAt.isNullOrBlank() }
    TaskFilter.HIGH -> note.tasks.filter { it.priority == "high" }
    TaskFilter.MEDIUM -> note.tasks.filter { it.priority == "medium" }
    TaskFilter.LOW -> note.tasks.filter { it.priority == "low" }
}.orEmpty()

@Composable
private fun TaskNoteCard(note: TaskNote, visible: List<TaskItem>, onClickNote: () -> Unit, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val done = note.tasks.count { it.completed }
    val total = note.tasks.size
    PoznoteSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClickNote)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    note.heading.ifBlank { "Список задач" },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "$done / $total",
                    color = palette.textSubtle,
                    fontSize = 11.sp,
                )
            }
            if (total > 0) {
                LinearProgressIndicator(
                    progress = { done.toFloat() / total },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = palette.accent,
                    trackColor = palette.surfaceSunken,
                )
            }
            visible.forEach { task ->
                TaskRow(note.id, task, vm)
            }
        }
    }
}

@Composable
private fun TaskRow(noteId: Int, task: TaskItem, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val priorityColor = when (task.priority) {
        "high" -> palette.danger
        "medium" -> NoteColors.color("orange", palette.isDark) ?: palette.warning
        "low" -> palette.success
        else -> Color.Transparent
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 11.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = task.completed,
            onCheckedChange = { vm.toggleTask(noteId, task) },
            modifier = Modifier.size(34.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                task.text,
                color = if (task.completed) palette.textSubtle else palette.text,
                fontSize = 13.sp,
                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (task.priority != null) {
                    Icon(
                        Icons.Outlined.Flag,
                        contentDescription = null,
                        tint = priorityColor,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                }
                if (!task.dueAt.isNullOrBlank()) {
                    Icon(
                        Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = palette.textSubtle,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        " ${task.dueAt}",
                        color = palette.textSubtle,
                        fontSize = 10.sp,
                    )
                }
            }
        }
    }
}

private fun isOverdue(dueAt: String?): Boolean {
    if (dueAt.isNullOrBlank()) return false
    return runCatching {
        val date = LocalDate.parse(dueAt.take(10))
        date.isBefore(LocalDate.now())
    }.getOrDefault(false)
}
