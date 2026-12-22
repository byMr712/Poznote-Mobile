package com.poznote.mobile.ui.main

import com.poznote.mobile.ui.components.AppDropdownMenu
import com.poznote.mobile.i18n.I18n

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.data.NoteSummary
import com.poznote.mobile.ui.iconForNote
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import com.poznote.mobile.util.DiaryDates

@Composable
fun SpeedDialScreen(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("poznote_prefs", Context.MODE_PRIVATE) }
    var listView by remember { mutableStateOf(prefs.getBoolean("speed_dial_list_view", false)) }
    var contextNote by remember { mutableStateOf<NoteSummary?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Bolt, contentDescription = null, tint = palette.accent, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Быстрый доступ",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text,
                )
                Text(
                    "${state.speedDial.size} ${pluralTiles(state.speedDial.size)} · ${state.workspace ?: "Пространство"}",
                    color = palette.textSubtle,
                    fontSize = 11.sp,
                )
            }
            IconButton(
                onClick = {
                    val next = !listView
                    listView = next
                    prefs.edit().putBoolean("speed_dial_list_view", next).apply()
                },
            ) {
                Icon(
                    if (listView) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.ViewList,
                    contentDescription = I18n.translate(if (listView) "Плитки" else "Список"),
                    tint = palette.textMuted,
                )
            }
            IconButton(onClick = { vm.loadSpeedDial() }) {
                Icon(Icons.Outlined.Refresh, contentDescription = I18n.translate("Обновить"), tint = palette.textMuted)
            }
        }

        Text(
            "Заметки с тегом speed-dial. Добавляй их через меню заметки → «Добавить в быстрый доступ».",
            color = palette.textMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
        )

        AnimatedContent(
            targetState = when {
                state.speedDialLoading && state.speedDial.isEmpty() -> "loading"
                state.speedDialError != null -> "error"
                state.speedDial.isEmpty() -> "empty"
                listView -> "list"
                else -> "grid"
            },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "speed_dial_content",
        ) { mode ->
            when (mode) {
                "loading" -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp)
                    }
                }

                "error" -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(state.speedDialError.orEmpty(), color = palette.danger, fontSize = 13.sp)
                        TextButton(onClick = { vm.loadSpeedDial() }) { Text("Повторить") }
                    }
                }

                "empty" -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Outlined.Bolt,
                            contentDescription = null,
                            tint = palette.textSubtle,
                            modifier = Modifier.size(46.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Пока пусто", color = palette.text, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Открой нужную заметку, открой меню и выбери «Добавить в быстрый доступ». Она появится здесь плиткой.",
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 5.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Также можно вручную добавить заметке тег speed-dial.",
                            color = palette.textSubtle,
                            fontSize = 11.sp,
                        )
                    }
                }

                "list" -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.speedDial, key = { it.id }) { note ->
                            SpeedDialListRow(note = note, onOpen = { vm.openNote(note.id) }, onMenu = { contextNote = note })
                        }
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(148.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.speedDial, key = { it.id }) { note ->
                            SpeedDialTile(note = note, onOpen = { vm.openNote(note.id) }, onMenu = { contextNote = note })
                        }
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
            onDismiss = { contextNote = null },
            onOpen = {
                contextNote = null
                vm.openNote(note.id)
            },
            onRename = { contextNote = null; vm.openNote(note.id) },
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
            onAddTags = { contextNote = null; vm.openNote(note.id) },
            onClearTags = { contextNote = null; vm.openNote(note.id) },
            onSpeedDial = {
                vm.removeFromSpeedDial(note)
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
            onShortcut = { contextNote = null },
            onMove = { contextNote = null },
            onTransfer = { contextNote = null },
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
private fun SpeedDialTile(
    note: NoteSummary,
    onOpen: () -> Unit,
    onMenu: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val iconColor = parseColor(note.iconColor, palette.isDark) ?: palette.icon

    PoznoteSurface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onOpen, onLongClick = onMenu),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(iconColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        iconForNote(note.type, note.icon),
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onMenu, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = I18n.translate("Действия"),
                        tint = palette.textSubtle,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                note.heading.ifBlank { "Без названия" },
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    note.folder?.takeIf { it.isNotBlank() },
                    DiaryDates.displayDate(note.updated).orEmpty(),
                ).joinToString(" · ").ifBlank { note.type },
                color = palette.textSubtle,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpeedDialListRow(
    note: NoteSummary,
    onOpen: () -> Unit,
    onMenu: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val iconColor = parseColor(note.iconColor, palette.isDark) ?: palette.icon

    PoznoteSurface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onOpen, onLongClick = onMenu),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(iconColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    iconForNote(note.type, note.icon),
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    note.heading.ifBlank { "Без названия" },
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        note.folder?.takeIf { it.isNotBlank() },
                        DiaryDates.displayDate(note.updated).orEmpty(),
                    ).joinToString(" · ").ifBlank { note.type },
                    color = palette.textSubtle,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onMenu, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Outlined.MoreVert,
                    contentDescription = I18n.translate("Действия"),
                    tint = palette.textSubtle,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

private fun pluralTiles(count: Int): String = when {
    count % 10 == 1 && count % 100 != 11 -> "плитка"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "плитки"
    else -> "плиток"
}
