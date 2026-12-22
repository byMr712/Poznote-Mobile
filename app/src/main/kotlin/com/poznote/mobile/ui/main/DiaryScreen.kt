package com.poznote.mobile.ui.main

import com.poznote.mobile.i18n.I18n

import android.app.DatePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.components.AppDropdownMenu
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.data.Folder
import com.poznote.mobile.data.NoteSummary
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import com.poznote.mobile.util.DiaryDates
import com.poznote.mobile.util.Plurals
import java.time.LocalDate

@Composable
fun DiaryScreen(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val context = LocalContext.current
    val diaries = state.folders.filter { it.isDiary }
    var selectedDiaryId by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var linkMenuOpen by rememberSaveable { mutableStateOf(false) }
    var contextNote by remember { mutableStateOf<NoteSummary?>(null) }

    LaunchedEffect(diaries) {
        if (selectedDiaryId == null || diaries.none { it.id == selectedDiaryId }) {
            selectedDiaryId = diaries.firstOrNull()?.id
        }
    }
    LaunchedEffect(Unit) { vm.loadDiarySettings() }

    val selectedDiary = diaries.firstOrNull { it.id == selectedDiaryId } ?: diaries.firstOrNull()
    val entries = if (selectedDiary != null) {
        val ids = diaryFolderIds(selectedDiary.id, state.folders)
        state.notes
            .filter { it.folderId != null && it.folderId in ids }
            .sortedByDescending { note ->
                DiaryDates.parseTitle(note.heading)?.toString() ?: note.created ?: ""
            }
    } else {
        emptyList()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.MenuBook,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(23.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Дневник", style = MaterialTheme.typography.headlineSmall)
                Text(
                    selectedDiary?.let { Plurals.entries(entries.size) } ?: "Личные записи по дням",
                    color = palette.textMuted,
                    fontSize = 12.sp,
                )
            }
            IconButton(onClick = vm::refresh) {
                Icon(Icons.Outlined.Refresh, contentDescription = I18n.translate("Обновить"), tint = palette.textMuted)
            }
        }

        if (diaries.size > 1) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                diaries.forEach { diary ->
                    val isSelected = diary.id == selectedDiary?.id
                    AssistChip(
                        onClick = { selectedDiaryId = diary.id },
                        label = {
                            Text(
                                diary.name,
                                color = if (isSelected) palette.accent else palette.text,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 12.sp,
                            )
                        },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(15.dp)) }
                        } else null,
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = if (isSelected) palette.selection else palette.surfaceAlt,
                            labelColor = if (isSelected) palette.accent else palette.text,
                            leadingIconContentColor = if (isSelected) palette.accent else palette.textMuted,
                        ),
                        elevation = AssistChipDefaults.assistChipElevation(
                            elevation = if (isSelected) 2.dp else 0.dp,
                        ),
                    )
                }
            }
        }

        if (selectedDiary == null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Outlined.MenuBook,
                    contentDescription = null,
                    tint = palette.textSubtle,
                    modifier = Modifier.size(46.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text("Дневник ещё не создан", color = palette.text, fontWeight = FontWeight.SemiBold)
                Text(
                    "Создай дневник — Poznote разложит записи по годам и месяцам.",
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )
                TextButton(onClick = vm::createDiary) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Создать дневник")
                }
            }
        } else {

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(onClick = {
                vm.openOrCreateDiaryEntry(selectedDiary.id, LocalDate.now())
            }) {
                Icon(Icons.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Сегодня")
            }
            Box {
                val copyRelativeLink: (LocalDate) -> Unit = { target ->
                    val base = runCatching { LocalDate.parse(selectedDate) }.getOrDefault(LocalDate.now())
                    val targetTitle = DiaryDates.titleFor(target, state.diarySettings)
                    val label = DiaryDates.relativeLabel(target, base, state.diarySettings.language)
                    val link = "[[$targetTitle|$label]]"
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("diary-link", link))
                    Toast.makeText(context, link, Toast.LENGTH_SHORT).show()
                }
                TextButton(onClick = { linkMenuOpen = true }) {
                    Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Ссылка")
                }
                AppDropdownMenu(expanded = linkMenuOpen, onDismissRequest = { linkMenuOpen = false }) {
                    val base = runCatching { LocalDate.parse(selectedDate) }.getOrDefault(LocalDate.now())
                    listOf(
                        "Вчера" to base.minusDays(1),
                        "Сегодня" to base,
                        "Завтра" to base.plusDays(1),
                        "Через неделю" to base.plusDays(7),
                    ).forEach { (title, target) ->
                        DropdownMenuItem(
                            text = { Text(title, color = palette.text) },
                            onClick = {
                                linkMenuOpen = false
                                copyRelativeLink(target)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Выбрать дату…", color = palette.accent) },
                        leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = palette.accent) },
                        onClick = {
                            linkMenuOpen = false
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    copyRelativeLink(LocalDate.of(year, month + 1, day))
                                },
                                base.year,
                                base.monthValue - 1,
                                base.dayOfMonth,
                            ).show()
                        },
                    )
                }
            }
            TextButton(onClick = {
                val parsed = runCatching { LocalDate.parse(selectedDate) }.getOrDefault(LocalDate.now())
                DatePickerDialog(
                    context,
                    { _, year, month, day ->
                        val date = LocalDate.of(year, month + 1, day)
                        selectedDate = date.toString()
                        vm.openOrCreateDiaryEntry(selectedDiary.id, date)
                    },
                    parsed.year,
                    parsed.monthValue - 1,
                    parsed.dayOfMonth,
                ).show()
            }) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Дата")
            }
        }

        if (entries.isEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Записей пока нет.",
                    color = palette.textMuted,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = {
                    vm.openOrCreateDiaryEntry(selectedDiary.id, LocalDate.now())
                }) { Text("Создать запись на сегодня") }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(entries, key = { it.id }) { note ->
                    DiaryEntryCard(
                        note = note,
                        onClick = { vm.openNote(note.id) },
                        onMenu = { contextNote = note },
                    )
                }
            }
        }
        }
    }

    contextNote?.let { note ->
        NoteContextSheet(
            note = note,
            isOffline = note.id in state.offlineNoteIds,
            localMode = state.localMode,
            sharedWorkspace = state.sharedWorkspace != null,
            diaryMode = true,
            onCopyLink = {
                val target = DiaryDates.parseTitle(note.heading) ?: DiaryDates.serverDate(note.created) ?: LocalDate.now()
                val base = runCatching { LocalDate.parse(selectedDate) }.getOrDefault(LocalDate.now())
                val targetTitle = DiaryDates.titleFor(target, state.diarySettings)
                val label = DiaryDates.relativeLabel(target, base, state.diarySettings.language)
                val link = "[[$targetTitle|$label]]"
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("diary-link", link))
                Toast.makeText(context, link, Toast.LENGTH_SHORT).show()
                contextNote = null
            },
            onDismiss = { contextNote = null },
            onOpen = {
                contextNote = null
                vm.openNote(note.id)
            },
            onRename = {
                contextNote = null
                vm.openNote(note.id)
            },
            onShare = {
                contextNote = null
                vm.copyNoteText(note) { text ->
                    if (!text.isNullOrBlank()) {
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_SUBJECT, note.heading)
                            putExtra(android.content.Intent.EXTRA_TEXT, note.heading + "\n\n" + text)
                        }
                        context.startActivity(android.content.Intent.createChooser(intent, "Поделиться заметкой"))
                    }
                }
            },
            onFavorite = {
                vm.setNoteFavorite(note, !note.isFavorite)
                contextNote = null
            },
            onAddTags = {
                contextNote = null
                vm.openNote(note.id)
            },
            onClearTags = {
                contextNote = null
                vm.openNote(note.id)
            },
            onSpeedDial = {
                vm.toggleSpeedDial(note)
                contextNote = null
            },
            onOffline = {
                vm.setNoteOffline(note.id, note.id !in state.offlineNoteIds)
                contextNote = null
            },
            onDuplicate = {
                vm.duplicateNote(note.id)
                contextNote = null
            },
            onShortcut = {
                contextNote = null
            },
            onMove = {
                contextNote = null
            },
            onTransfer = {
                contextNote = null
            },
            onArchive = {
                vm.archiveNote(note.id)
                contextNote = null
            },
            onDelete = {
                vm.deleteNote(note.id)
                contextNote = null
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DiaryEntryCard(note: NoteSummary, onClick: () -> Unit, onMenu: () -> Unit) {
    val palette = LocalPoznotePalette.current
    val date = DiaryDates.parseTitle(note.heading) ?: DiaryDates.serverDate(note.created)
    PoznoteSurface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onMenu),
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = palette.accentSoft,
                shape = RoundedCornerShape(9.dp),
            ) {
                Column(
                    Modifier
                        .width(54.dp)
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        date?.dayOfMonth?.toString().orEmpty(),
                        color = palette.accent,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        date?.let {
                            it.format(java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale("ru")))
                        }.orEmpty(),
                        color = palette.accent,
                        fontSize = 9.sp,
                    )
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (date != null) DiaryDates.displayDate(date) else note.heading,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        note.folder?.takeIf { it.isNotBlank() },
                        DiaryDates.displayDateTime(note.updated),
                    ).joinToString(" · "),
                    color = palette.textSubtle,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (note.tagList.isNotEmpty()) {
                    Text(
                        note.tagList.joinToString(" ") { "#$it" },
                        color = palette.textMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                }
            }
            if (note.isFavorite) {
                Icon(
                    Icons.Outlined.Favorite,
                    contentDescription = null,
                    tint = palette.danger,
                    modifier = Modifier.size(16.dp),
                )
            }
            IconButton(onClick = onMenu, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Outlined.MoreVert,
                    contentDescription = I18n.translate("Действия"),
                    tint = palette.textSubtle,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun diaryFolderIds(rootId: Int, folders: List<Folder>): Set<Int> {
    val byParent = folders.groupBy { it.parentId }
    val result = mutableSetOf<Int>()
    val queue = ArrayDeque<Int>()
    queue.add(rootId)
    while (queue.isNotEmpty()) {
        val current = queue.removeFirst()
        if (!result.add(current)) continue
        byParent[current].orEmpty().forEach { queue.add(it.id) }
    }
    return result
}

