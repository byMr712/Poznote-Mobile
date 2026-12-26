package com.poznote.mobile.ui.main

import com.poznote.mobile.i18n.I18n

import com.poznote.mobile.ui.AppToast

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.core.content.FileProvider
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.MainActivity
import com.poznote.mobile.R
import com.poznote.mobile.data.Folder
import com.poznote.mobile.data.LOCAL_ACCOUNT_SERVER
import com.poznote.mobile.data.NoteSummary
import com.poznote.mobile.data.Workspace
import com.poznote.mobile.data.serverFeatures
import com.poznote.mobile.data.Note
import com.poznote.mobile.ui.PublicShareDialog
import com.poznote.mobile.ui.iconForFolder
import com.poznote.mobile.ui.iconForNote
import com.poznote.mobile.ui.components.AppConfirmDialog
import com.poznote.mobile.ui.components.AppDropdownMenu
import com.poznote.mobile.ui.components.AppErrorBanner
import com.poznote.mobile.ui.components.AppSearchField
import com.poznote.mobile.ui.components.AppSectionHeader
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.NoteColors
import com.poznote.mobile.ui.theme.selectedSurface
import com.poznote.mobile.util.NoteListSort
import java.time.LocalDate
import com.poznote.mobile.util.DiaryDates
import com.poznote.mobile.util.Plurals
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

private data class FolderNode(
    val folder: Folder,
    val folders: List<FolderNode>,
    val notes: List<NoteSummary>,
)

enum class FolderAction {    RENAME, SUBFOLDER, MOVE, MOVE_FILES, DUPLICATE, ICON, COLOR, SHARE, TRANSFER, EXPORT, OFFLINE, UP, DOWN, PIN, FAVORITE, ARCHIVE, EMPTY, DELETE,
}

enum class NotesLanding {
    TOP,
    FAVORITES,
    FOLDERS,
}

private enum class NotesSection {
    FAVORITES,
    ROOT,
    FOLDERS,
}

private data class FolderActionRequest(
    val folder: Folder,
    val action: FolderAction,
)

private sealed class TransferTarget {
    abstract val kind: String
    abstract val id: Int
    abstract val title: String

    data class NoteTarget(val note: NoteSummary) : TransferTarget() {
        override val kind: String = "note"
        override val id: Int = note.id
        override val title: String = note.heading.ifBlank { "Без названия" }
    }

    data class FolderTarget(val folder: Folder) : TransferTarget() {
        override val kind: String = "folder"
        override val id: Int = folder.id
        override val title: String = folder.name
    }
}

private val noteTreeViewOptions = listOf(
    "folders" to "По папкам",
    "notes" to "Все заметки",
    "dates" to "По датам",
)

private val noteSortOptions = listOf(
    "updated_desc" to "По изменению",
    "updated_folders_desc" to "По изменению (заметки и папки)",
    "created_desc" to "По созданию",
    "heading_asc" to "По имени",
    "manual" to "Вручную",
)

@Composable
fun NotesScreen(
    state: AppUiState,
    vm: AppViewModel,
    landing: NotesLanding = NotesLanding.TOP,
    onShowAll: () -> Unit = {},
    onOpenGraph: () -> Unit = {},
    openFolderDialog: Boolean = false,
    onFolderDialogConsumed: () -> Unit = {},
) {
    val palette = LocalPoznotePalette.current
    val context = LocalContext.current
    var workspaceMenu by remember { mutableStateOf(false) }
    var createMenu by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = query.isNotEmpty() || landing != NotesLanding.TOP) {
        if (query.isNotEmpty()) {
            query = ""
        } else {
            onShowAll()
        }
    }
    var showFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var sortMenu by remember { mutableStateOf(false) }
    val prefs = remember(context) { context.getSharedPreferences("poznote_prefs", Context.MODE_PRIVATE) }
    var rowSpacingDp by remember { mutableFloatStateOf(prefs.getFloat("note_row_spacing", 0f)) }
    var treeView by remember {
        mutableStateOf(NoteListSort.normalizeTreeView(prefs.getString("note_tree_view", "folders")))
    }
    var folderRequest by remember { mutableStateOf<FolderActionRequest?>(null) }
    val sharedReadOnly = state.sharedWorkspace?.readOnly == true
    var workspaceCreate by remember { mutableStateOf(false) }
    var workspaceEdit by remember { mutableStateOf<Workspace?>(null) }
    var workspaceShare by remember { mutableStateOf<Workspace?>(null) }
    var contextNote by remember { mutableStateOf<NoteSummary?>(null) }
    var shareTarget by remember { mutableStateOf<NoteSummary?>(null) }
    var moveTarget by remember { mutableStateOf<NoteSummary?>(null) }
    var renameTarget by remember { mutableStateOf<NoteSummary?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var cutTarget by remember { mutableStateOf<NoteSummary?>(null) }
    var trashTarget by remember { mutableStateOf<NoteSummary?>(null) }
    var tagsTarget by remember { mutableStateOf<NoteSummary?>(null) }
    var tagsDraft by remember { mutableStateOf("") }
    var clearTagsTarget by remember { mutableStateOf<NoteSummary?>(null) }
    var transferTarget by remember { mutableStateOf<TransferTarget?>(null) }
    val clipboard = remember {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    }

    LaunchedEffect(query) {
        if (query.isBlank()) {
            vm.clearSearch()
        } else {
            delay(350)
            vm.search(query)
        }
    }

    LaunchedEffect(openFolderDialog) {
        if (openFolderDialog) {
            showFolderDialog = true
            onFolderDialogConsumed()
        }
    }

    val foldersById = remember(state.folders) { state.folders.associateBy { it.id } }
    val rootNotes = remember(state.notes, foldersById) {
        state.notes.filter { it.folderId == null || !foldersById.containsKey(it.folderId) }
    }
    val favoriteNotes = remember(state.notes) { state.notes.filter { it.isFavorite } }
    val pinnedNotes = remember(state.notes) { state.notes.filter { it.pinned == 1 } }
    val recentNotes = remember(state.notes) {
        state.notes.sortedByDescending { it.updated ?: "" }.take(5)
    }
    val effectiveSort = remember(treeView, state.sortMode) {
        NoteListSort.effectiveSortForView(treeView, state.sortMode)
    }
    val sortedAllNotes = remember(state.notes, effectiveSort) {
        sortNotesForList(state.notes, effectiveSort)
    }
    val groupedByDate = remember(sortedAllNotes, effectiveSort, state.language) {
        val today = LocalDate.now()
        val byCreated = effectiveSort == "created_desc"
        val locale = if (state.language.lowercase().startsWith("en")) java.util.Locale.ENGLISH else java.util.Locale("ru")
        sortedAllNotes
            .groupBy { note ->
                val stamp = if (byCreated) (note.created ?: note.updated) else (note.updated ?: note.created)
                NoteListSort.dateGroupKey(stamp, today)
            }
            .entries
            .map { (key, list) -> Triple(key, NoteListSort.dateGroupLabel(key, locale), list) }
    }
    val tree = remember(state.folders, state.notes, state.sortMode) {
        buildTree(state.folders, state.notes, state.sortMode)
    }
    val folderParents = remember(state.folders) { state.folders.associate { it.id to it.parentId } }
    var openSection by remember(state.workspace) { mutableStateOf<NotesSection?>(null) }
    var openFolderId by remember(state.workspace) { mutableStateOf<Int?>(null) }
    val currentWorkspace = state.workspaces.firstOrNull { it.name == state.workspace }
    val onNoteLongPress: (NoteSummary) -> Unit = { contextNote = it }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surfaceAlt),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.padding(horizontal = 12.dp)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { workspaceMenu = true }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.workspace ?: "Пространство",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = Plurals.notes(state.notes.size),
                            color = palette.textSubtle,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Icon(
                        Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(22.dp),
                    )
                }
                AppDropdownMenu(expanded = workspaceMenu, onDismissRequest = { workspaceMenu = false }, centerOnAnchor = true) {
                    state.workspaces.forEach { workspace ->
                        val isCurrent = workspace.name == state.workspace
                        DropdownMenuItem(
                            modifier = Modifier.selectedSurface(isCurrent, palette.selection),
                            text = {
                                Text(
                                    workspace.name,
                                    color = if (isCurrent) palette.accent else palette.text,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                workspaceMenu = false
                                vm.selectWorkspace(workspace.name)
                            },
                            leadingIcon = {
                                Box(
                                    Modifier
                                        .size(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(parseColor(workspace.colorHex, palette.isDark) ?: palette.accent),
                                )
                            },
                            trailingIcon = {
                                if (isCurrent) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, tint = palette.accent)
                                }
                            },
                        )
                    }
                    HorizontalDivider()
                    if (state.sharedWorkspace != null) {
                        DropdownMenuItem(
                            text = { Text("Выйти из общего пространства") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null) },
                            onClick = {
                                workspaceMenu = false
                                vm.closeSharedWorkspace()
                            },
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Новое пространство") },
                            leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            onClick = {
                                workspaceMenu = false
                                workspaceCreate = true
                            },
                        )
                        if (currentWorkspace != null) {
                            DropdownMenuItem(
                                text = { Text("Настройки пространства") },
                                leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                                onClick = {
                                    workspaceMenu = false
                                    workspaceEdit = currentWorkspace
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Поделиться пространством") },
                                leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                onClick = {
                                    workspaceMenu = false
                                    if (state.serverFeatures.workspaceSharesApi) {
                                        workspaceShare = currentWorkspace
                                    } else {
                                        val url = "${state.session?.server.orEmpty().trimEnd('/')}/workspaces.php"
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onOpenGraph) {
                    Icon(Icons.Outlined.Hub, contentDescription = I18n.translate("Граф заметок"), tint = palette.textMuted)
                }
                Box {
                    IconButton(onClick = { sortMenu = true }) {
                        Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = I18n.translate("Сортировка"), tint = palette.textMuted)
                    }
                    AppDropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }, centerOnAnchor = true) {
                        Text(
                            "Вид списка",
                            color = palette.textSubtle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 2.dp),
                        )
                        noteTreeViewOptions.forEach { (view, label) ->
                            val isSelected = view == treeView
                            DropdownMenuItem(
                                modifier = Modifier.selectedSurface(isSelected, palette.selection),
                                text = {
                                    Text(
                                        label,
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
                                    treeView = view
                                    prefs.edit().putString("note_tree_view", view).apply()
                                },
                            )
                        }
                        HorizontalDivider(color = palette.borderLight, modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            "Сортировка",
                            color = palette.textSubtle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 2.dp),
                        )
                        noteSortOptions.forEach { (mode, label) ->
                            val isSelected = mode == effectiveSort || (treeView == "folders" && mode == state.sortMode)
                            DropdownMenuItem(
                                modifier = Modifier.selectedSurface(isSelected, palette.selection),
                                text = {
                                    Text(
                                        label,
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
                                    vm.setSortMode(mode)
                                },
                            )
                        }
                        HorizontalDivider(color = palette.borderLight, modifier = Modifier.padding(vertical = 4.dp))
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        ) {
                            Text(
                                "Интервал строк: ${rowSpacingDp.toInt()} dp",
                                color = palette.textMuted,
                                fontSize = 11.sp,
                            )
                            @OptIn(ExperimentalMaterial3Api::class)
                            Slider(
                                value = rowSpacingDp,
                                onValueChange = { rowSpacingDp = it },
                                onValueChangeFinished = {
                                    prefs.edit().putFloat("note_row_spacing", rowSpacingDp).apply()
                                },
                                valueRange = 0f..10f,
                                steps = 9,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.accent,
                                    activeTrackColor = palette.accent,
                                    inactiveTrackColor = palette.borderLight,
                                ),
                                thumb = {
                                    Box(
                                        Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent),
                                    )
                                },
                                track = { sliderState ->
                                    SliderDefaults.Track(
                                        sliderState = sliderState,
                                        modifier = Modifier.height(4.dp),
                                        colors = SliderDefaults.colors(
                                            activeTrackColor = palette.accent,
                                            inactiveTrackColor = palette.borderLight,
                                        ),
                                        thumbTrackGapSize = 0.dp,
                                        drawStopIndicator = null,
                                    )
                                },
                            )
                        }
                        HorizontalDivider(color = palette.borderLight, modifier = Modifier.padding(vertical = 4.dp))
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Закрыть",
                                    color = palette.accent,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            },
                            onClick = { sortMenu = false },
                        )
                    }
                }
                if (!sharedReadOnly) {
                    IconButton(onClick = { createMenu = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = I18n.translate("Создать"), tint = palette.accent)
                    }
                }
                IconButton(onClick = { vm.refresh() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = I18n.translate("Обновить"), tint = palette.textMuted)
                }
            }
            if (createMenu && !sharedReadOnly) {
                CreateNoteSheet(
                    onDismissRequest = { createMenu = false },
                    onCreateNote = { type -> vm.createNote(type, null) },
                    onOpenTemplates = { vm.openTemplates() },
                    onCreateFolder = { showFolderDialog = true },
                    showRichText = state.serverFeatures.richTextNotes,
                )
            }
        }

        AppSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Поиск по заметкам…",
        )

        if (landing != NotesLanding.TOP) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (landing == NotesLanding.FAVORITES) "Избранное" else "Папки",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.accent,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    (if (landing == NotesLanding.FAVORITES) favoriteNotes.size else state.folders.size).toString(),
                    color = palette.textSubtle,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onShowAll) { Text("Все заметки") }
            }
        }

        if (state.listError != null && state.notes.isEmpty()) {
            ErrorBanner(state.listError, onRetry = vm::refresh)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
        ) {
            if (state.loading && state.notes.isEmpty()) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Загружаю заметки…", color = palette.textMuted, fontSize = 13.sp)
                }
            } else {
                CompositionLocalProvider(LocalNoteRowSpacing provides rowSpacingDp.dp) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 28.dp),
                ) {
                    if (state.searchResults != null && landing == NotesLanding.TOP) {
                        item {
                            SectionHeader("Результаты поиска", Icons.Outlined.Search, state.searchResults.size)
                        }
                        items(state.searchResults, key = { "search-${it.id}" }) { note ->
                            NoteRow(note, onClick = { vm.openNote(note.id) }, showFolder = true, onMenu = { contextNote = note }, onLongClick = { onNoteLongPress(note) })
                        }
                        if (state.searchResults.isEmpty()) {
                            item { EmptyHint("Ничего не найдено") }
                        }
                    } else if (landing == NotesLanding.TOP && treeView == "notes") {
                        if (sortedAllNotes.isEmpty() && !state.loading) {
                            item { EmptyState(onCreate = if (sharedReadOnly) null else ({ vm.createNote("note", null) })) }
                        } else {
                            items(sortedAllNotes, key = { "flat-${it.id}" }) { note ->
                                NoteRow(
                                    note = note,
                                    onClick = { vm.openNote(note.id) },
                                    showFolder = true,
                                    onMenu = { contextNote = note },
                                    onLongClick = { onNoteLongPress(note) },
                                )
                            }
                        }
                    } else if (landing == NotesLanding.TOP && treeView == "dates") {
                        if (groupedByDate.isEmpty() && !state.loading) {
                            item { EmptyState(onCreate = if (sharedReadOnly) null else ({ vm.createNote("note", null) })) }
                        } else {
                            groupedByDate.forEach { (key, label, groupNotes) ->
                                item(key = "date-hdr-$key") {
                                    SectionHeader(label, Icons.Outlined.CalendarToday, groupNotes.size)
                                }
                                items(groupNotes, key = { "date-${it.id}" }) { note ->
                                    NoteRow(
                                        note = note,
                                        onClick = { vm.openNote(note.id) },
                                        showFolder = true,
                                        onMenu = { contextNote = note },
                                        onLongClick = { onNoteLongPress(note) },
                                    )
                                }
                            }
                        }
                    } else {
                        if (landing == NotesLanding.TOP && pinnedNotes.isNotEmpty()) {
                            item { SectionHeader("Закреплённые", Icons.Outlined.PushPin, pinnedNotes.size) }
                            items(pinnedNotes, key = { "pin-${it.id}" }) { note ->
                                NoteRow(note, onClick = { vm.openNote(note.id) }, showFolder = true, onMenu = { contextNote = note }, onLongClick = { onNoteLongPress(note) })
                            }
                        }
                        if (landing == NotesLanding.TOP && recentNotes.isNotEmpty()) {
                            item { SectionHeader("Недавние", Icons.Outlined.Refresh, null) }
                            items(recentNotes, key = { "recent-${it.id}" }) { note ->
                                NoteRow(note, onClick = { vm.openNote(note.id) }, showFolder = true, onMenu = { contextNote = note }, onLongClick = { onNoteLongPress(note) })
                            }
                        }
                        if (landing == NotesLanding.TOP && favoriteNotes.isNotEmpty()) {
                            item {
                                SectionHeader(
                                    "Избранное",
                                    Icons.Outlined.Star,
                                    favoriteNotes.size,
                                    expanded = openSection == NotesSection.FAVORITES,
                                    onToggle = {
                                        openSection = if (openSection == NotesSection.FAVORITES) null else NotesSection.FAVORITES
                                    },
                                )
                            }
                            if (openSection == NotesSection.FAVORITES) {
                                items(favoriteNotes, key = { "fav-${it.id}" }) { note ->
                                    NoteRow(note, onClick = { vm.openNote(note.id) }, onMenu = { contextNote = note }, onLongClick = { onNoteLongPress(note) })
                                }
                            }
                        }
                        if (landing == NotesLanding.FAVORITES) {
                            if (favoriteNotes.isEmpty()) {
                                item { EmptyHint("Нет избранных заметок") }
                            } else {
                                items(favoriteNotes, key = { "fav-${it.id}" }) { note ->
                                    NoteRow(note, onClick = { vm.openNote(note.id) }, onMenu = { contextNote = note }, onLongClick = { onNoteLongPress(note) })
                                }
                            }
                        }
                        if (landing == NotesLanding.TOP && rootNotes.isNotEmpty()) {
                            item {
                                SectionHeader(
                                    "Без папки",
                                    Icons.Outlined.Description,
                                    rootNotes.size,
                                    expanded = openSection == NotesSection.ROOT,
                                    onToggle = {
                                        openSection = if (openSection == NotesSection.ROOT) null else NotesSection.ROOT
                                    },
                                )
                            }
                            if (openSection == NotesSection.ROOT) {
                                items(rootNotes, key = { "root-${it.id}" }) { note ->
                                    NoteRow(note, onClick = { vm.openNote(note.id) }, onMenu = { contextNote = note }, onLongClick = { onNoteLongPress(note) })
                                }
                            }
                        }
                        if (landing != NotesLanding.FAVORITES && tree.isNotEmpty()) {
                            if (landing == NotesLanding.TOP) {
                                item {
                                    SectionHeader(
                                        "Папки",
                                        Icons.Outlined.Folder,
                                        state.folders.size,
                                        expanded = openSection == NotesSection.FOLDERS,
                                        onToggle = {
                                            openSection = if (openSection == NotesSection.FOLDERS) null else NotesSection.FOLDERS
                                        },
                                    )
                                }
                            }
                            if (landing != NotesLanding.TOP || openSection == NotesSection.FOLDERS) {
                                tree.forEach { node ->
                                addFolderNode(
                                    node = node,
                                    state = state,
                                    openFolderId = openFolderId,
                                    folderParents = folderParents,
                                    depth = 0,
                                    onOpen = vm::openNote,
                                    onOpenBoard = vm::openBoard,
                                    onToggleFolder = { id, open ->
                                        openFolderId = if (open) id else folderParents[id]
                                        vm.setFolderTreeState(id, open)
                                    },
                                    readOnly = sharedReadOnly,
                                    onFolderAction = { folder, action ->
                                        if (!sharedReadOnly ||
                                            action == FolderAction.EXPORT ||
                                            action == FolderAction.OFFLINE
                                        ) {
                                            when (action) {
                                                FolderAction.PIN -> vm.setFolderPinned(folder, folder.id !in state.pinnedFolders)
                                                FolderAction.FAVORITE -> vm.setFolderFavorite(folder, folder.id !in state.favoriteFolders)
                                                FolderAction.UP -> vm.moveFolderInOrder(folder, true)
                                                FolderAction.DOWN -> vm.moveFolderInOrder(folder, false)
                                                FolderAction.TRANSFER -> transferTarget = TransferTarget.FolderTarget(folder)
                                                else -> folderRequest = FolderActionRequest(folder, action)
                                            }
                                        }
                                    },
                                    onNoteMenu = { contextNote = it },
                                    onNoteLongPress = onNoteLongPress,
                                )
                            }
                            }
                        } else if (landing == NotesLanding.FOLDERS) {
                            item { EmptyHint("Папок пока нет") }
                        }
                        if (landing == NotesLanding.TOP && state.notes.isEmpty() && state.folders.isEmpty() && !state.loading) {
                            item { EmptyState(onCreate = if (sharedReadOnly) null else ({ vm.createNote("note", null) })) }
                        }
                    }
                }
                }
            }
        }
    }

    val copyToClipboard: (String) -> Unit = { text ->
        clipboard.setPrimaryClip(ClipData.newPlainText("Poznote", text))
        AppToast.show("Скопировано")
    }

    contextNote?.let { note ->
        NoteContextSheet(
            note = note,
            isOffline = note.id in state.offlineNoteIds,
            localMode = state.localMode,
            readOnly = sharedReadOnly,
            sharedWorkspace = state.sharedWorkspace != null,
            onDismiss = { contextNote = null },
            onOpen = {
                contextNote = null
                vm.openNote(note.id)
            },
            onRename = {
                renameDraft = note.heading
                renameTarget = note
                contextNote = null
            },
            onShare = {
                contextNote = null
                if (!state.localMode && state.session != null) {
                    shareTarget = note
                } else {
                    vm.copyNoteText(note) { text ->
                        if (text.isNullOrBlank()) {
                            AppToast.show("Не удалось открыть заметку")
                        } else {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, note.heading)
                                putExtra(Intent.EXTRA_TEXT, note.heading + "\n\n" + text)
                            }
                            context.startActivity(Intent.createChooser(intent, "Поделиться заметкой"))
                        }
                    }
                }
            },
            onFavorite = {
                vm.setNoteFavorite(note, !note.isFavorite)
                contextNote = null
            },
            onAddTags = {
                tagsDraft = note.tagList.joinToString(", ")
                tagsTarget = note
                contextNote = null
            },
            onClearTags = {
                clearTagsTarget = note
                contextNote = null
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
                createNoteShortcut(context, note)
                contextNote = null
            },
            onMove = {
                moveTarget = note
                contextNote = null
            },
            onTransfer = {
                transferTarget = TransferTarget.NoteTarget(note)
                contextNote = null
            },
            onArchive = {
                vm.archiveNote(note.id)
                contextNote = null
            },
            onDelete = {
                trashTarget = note
                contextNote = null
            },
        )
    }

    shareTarget?.let { note ->
        PublicShareDialog(
            note = Note(
                id = note.id,
                heading = note.heading,
                type = note.type,
                tags = note.tags,
                folder = note.folder,
                folderId = note.folderId,
                workspace = note.workspace,
                favorite = note.favorite,
                pinned = note.pinned,
                updated = note.updated,
                created = note.created,
            ),
            state = state,
            vm = vm,
            onDismiss = {
                shareTarget = null
                vm.clearShare()
            },
        )
    }

    renameTarget?.let { note ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Переименовать заметку") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = renameDraft.trim()
                    if (name.isNotBlank()) vm.renameNote(note.id, name)
                    renameTarget = null
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Отмена") }
            },
        )
    }

    moveTarget?.let { note ->
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("Переместить заметку") },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    MoveNoteRow("Без папки", note.folderId == null) {
                        vm.moveNote(note.id, null)
                        moveTarget = null
                    }
                    state.folders.forEach { folder ->
                        MoveNoteRow(folder.name, note.folderId == folder.id) {
                            vm.moveNote(note.id, folder.id)
                            moveTarget = null
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveTarget = null }) { Text("Отмена") }
            },
        )
    }

    tagsTarget?.let { note ->
        AlertDialog(
            onDismissRequest = { tagsTarget = null },
            title = { Text("Добавить теги") },
            text = {
                OutlinedTextField(
                    value = tagsDraft,
                    onValueChange = { tagsDraft = it },
                    label = { Text("Теги") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setNoteTags(note.id, tagsDraft)
                    tagsTarget = null
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { tagsTarget = null }) { Text("Отмена") }
            },
        )
    }

    clearTagsTarget?.let { note ->
        AlertDialog(
            onDismissRequest = { clearTagsTarget = null },
            title = { Text("Очистить теги?") },
            text = { Text("Все теги будут удалены из заметки.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.setNoteTags(note.id, "")
                    clearTagsTarget = null
                }) { Text("Удалить", color = palette.danger) }
            },
            dismissButton = {
                TextButton(onClick = { clearTagsTarget = null }) { Text("Отмена") }
            },
        )
    }

    cutTarget?.let { note ->
        AlertDialog(
            onDismissRequest = { cutTarget = null },
            title = { Text("Вырезать заметку?") },
            text = { Text("Текст будет скопирован, а заметка переместится в корзину.") },
            confirmButton = {
                TextButton(onClick = {
                    cutTarget = null
                    vm.copyNoteText(note) { text ->
                        if (text.isNullOrBlank()) {
                            AppToast.show("Не удалось скопировать заметку")
                        } else {
                            copyToClipboard(text)
                            vm.deleteNote(note.id)
                        }
                    }
                }) { Text("Вырезать") }
            },
            dismissButton = {
                TextButton(onClick = { cutTarget = null }) { Text("Отмена") }
            },
        )
    }

    trashTarget?.let { note ->
        AlertDialog(
            onDismissRequest = { trashTarget = null },
            title = { Text("Удалить заметку?") },
            text = { Text("Заметка переместится в корзину.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteNote(note.id)
                    trashTarget = null
                }) { Text("Удалить", color = palette.danger) }
            },
            dismissButton = {
                TextButton(onClick = { trashTarget = null }) { Text("Отмена") }
            },
        )
    }

    transferTarget?.let { target ->
        val currentAccountKey = if (state.localMode) {
            LOCAL_ACCOUNT_SERVER
        } else {
            state.session?.let { "${it.server}|${it.username}" }
        }
        TransferDialog(
            vm = vm,
            kind = target.kind,
            itemId = target.id,
            itemTitle = target.title,
            isAdmin = state.transferAdmin,
            profiles = state.transferProfiles,
            loading = state.transferLoading,
            sending = state.transferSending,
            result = state.transferResult,
            error = state.transferError,
            accounts = state.accounts.filter { it.key != currentAccountKey },
            serverAvailable = !state.localMode,
            onSendToAccount = { account -> vm.transferNoteToSavedAccount(target.id, account) },
            onDismiss = {
                transferTarget = null
                vm.cancelTransfer()
            },
        )
    }

    if (showFolderDialog) {
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text("Новая папка") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Название") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            vm.createFolder(newFolderName.trim())
                            newFolderName = ""
                            showFolderDialog = false
                        }
                    },
                ) { Text("Создать") }
            },
            dismissButton = { TextButton(onClick = { showFolderDialog = false }) { Text("Отмена") } },
        )
    }

    if (workspaceCreate) {
        WorkspaceCreateDialog(
            onDismiss = { workspaceCreate = false },
            onCreate = { name, tags, color ->
                workspaceCreate = false
                vm.createWorkspace(name, tags, color)
            },
        )
    }

    workspaceEdit?.let { workspace ->
        WorkspaceEditDialog(
            workspace = workspace,
            permanentDelete = state.serverFeatures.workspaceDeletePermanent,
            onDismiss = { workspaceEdit = null },
            onSave = { name, tags, color ->
                vm.updateWorkspace(
                    oldName = workspace.name,
                    newName = name.takeIf { it != workspace.name },
                    tags = tags,
                    color = color,
                    clearColor = color == null,
                    onDone = { workspaceEdit = null },
                )
            },
            onDelete = {
                vm.deleteWorkspace(workspace.name) { workspaceEdit = null }
            },
        )
    }

    workspaceShare?.let { workspace ->
        WorkspaceShareDialog(
            state = state,
            vm = vm,
            workspace = workspace,
            onDismiss = {
                workspaceShare = null
                vm.closeWorkspaceShares()
            },
        )
    }

    if (state.templatesOpen) {
        TemplatesDialog(
            templates = state.templates,
            loading = state.templatesLoading,
            error = state.templatesError,
            onDismiss = vm::closeTemplates,
            onPick = { template -> vm.createFromTemplate(template, null) },
        )
    }

    folderRequest?.let { request ->
        val folder = request.folder
        when (request.action) {
            FolderAction.RENAME -> ManagementTextDialog(
                title = "Переименовать папку",
                label = "Название",
                initial = folder.name,
                onDismiss = { folderRequest = null },
                onConfirm = { name ->
                    folderRequest = null
                    if (name.isNotBlank()) vm.renameFolder(folder, name)
                },
            )
            FolderAction.SUBFOLDER -> ManagementTextDialog(
                title = "Новая подпапка",
                label = "Название",
                onDismiss = { folderRequest = null },
                onConfirm = { name ->
                    folderRequest = null
                    if (name.isNotBlank()) vm.createSubfolder(folder, name)
                },
            )
            FolderAction.MOVE -> FolderMoveDialog(
                folder = folder,
                folders = state.folders,
                workspaces = state.workspaces,
                currentWorkspace = state.workspace,
                onDismiss = { folderRequest = null },
                onMove = { parentId, workspace ->
                    folderRequest = null
                    vm.moveFolder(folder, parentId, workspace)
                },
            )
            FolderAction.MOVE_FILES -> FolderFilesMoveDialog(
                folder = folder,
                folders = state.folders,
                onDismiss = { folderRequest = null },
                onMove = { targetId ->
                    folderRequest = null
                    vm.moveFolderFiles(folder, targetId)
                },
            )
            FolderAction.DUPLICATE -> ConfirmDialog(
                title = "Дублировать папку?",
                text = "Будет создана копия папки «${folder.name}» со всеми заметками и подпапками.",
                confirmText = "Дублировать",
                onDismiss = { folderRequest = null },
                onConfirm = {
                    folderRequest = null
                    vm.duplicateFolder(folder)
                },
            )
            FolderAction.ICON -> FolderIconDialog(
                initial = folder.icon,
                onDismiss = { folderRequest = null },
                onPick = { icon ->
                    folderRequest = null
                    vm.setFolderIcon(folder, icon)
                },
            )
            FolderAction.SHARE -> FolderShareDialog(
                folder = folder,
                state = state,
                vm = vm,
                onDismiss = {
                    folderRequest = null
                    vm.clearFolderShare()
                },
            )
            FolderAction.EXPORT -> {
                folderRequest = null
                val file = File(
                    context.cacheDir,
                    "exports/${com.poznote.mobile.util.ExportNames.archive(folder.name)}",
                )
                vm.exportFolder(folder.id, file) { exported ->
                    if (exported != null) shareFolderFile(context, exported)
                }
            }
            FolderAction.OFFLINE -> {
                folderRequest = null
                vm.setFolderOffline(folder, folder.id !in state.offlineFolderIds)
            }
            FolderAction.COLOR -> PaletteColorDialog(
                title = "Цвет папки",
                onDismiss = { folderRequest = null },
                onPick = { color ->
                    folderRequest = null
                    vm.setFolderColor(folder, color)
                },
            )
            FolderAction.ARCHIVE -> ConfirmDialog(
                title = "В архив?",
                text = "Папка «${folder.name}» вместе с подпапками и заметками будет перемещена в пространство Archives.",
                confirmText = "В архив",
                onDismiss = { folderRequest = null },
                onConfirm = {
                    folderRequest = null
                    vm.archiveFolder(folder)
                },
            )
            FolderAction.EMPTY -> ConfirmDialog(
                title = "Очистить папку?",
                text = "Все заметки внутри «${folder.name}» будут перемещены в корзину. Подпапки останутся.",
                confirmText = "Очистить",
                danger = true,
                onDismiss = { folderRequest = null },
                onConfirm = {
                    folderRequest = null
                    vm.emptyFolder(folder)
                },
            )
            FolderAction.DELETE -> ConfirmDialog(
                title = "Удалить папку?",
                text = "Папка «${folder.name}» и её подпапки будут удалены. Заметки попадут в корзину.",
                confirmText = "Удалить",
                danger = true,
                onDismiss = { folderRequest = null },
                onConfirm = {
                    folderRequest = null
                    vm.deleteFolder(folder)
                },
            )
            else -> Unit
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirmText: String,
    danger: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AppConfirmDialog(
        title = title,
        text = text,
        confirmText = confirmText,
        danger = danger,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

private fun LazyListScope.addFolderNode(
    node: FolderNode,
    state: AppUiState,
    openFolderId: Int?,
    folderParents: Map<Int, Int?>,
    depth: Int,
    readOnly: Boolean,
    onOpen: (Int) -> Unit,
    onOpenBoard: (Int) -> Unit,
    onToggleFolder: (Int, Boolean) -> Unit,
    onFolderAction: (Folder, FolderAction) -> Unit,
    onNoteMenu: (NoteSummary) -> Unit,
    onNoteLongPress: (NoteSummary) -> Unit,
) {
    val isExpanded = folderIsOnPath(node.folder.id, openFolderId, folderParents)
    item(key = "folder-${node.folder.id}") {
        FolderRow(
            folder = node.folder,
            depth = depth,
            count = state.counts[node.folder.id] ?: node.notes.size,
            expanded = isExpanded,
            pinned = node.folder.id in state.pinnedFolders,
            favorite = node.folder.id in state.favoriteFolders,
            offline = node.folder.id in state.offlineFolderIds,
            localMode = state.localMode,
            readOnly = readOnly,
            onToggle = {
                val next = !isExpanded
                onToggleFolder(node.folder.id, next)
            },
            onOpenBoard = { onOpenBoard(node.folder.id) },
            onAction = { action -> onFolderAction(node.folder, action) },
        )
    }
    if (isExpanded) {
        node.folders.forEach { child ->
            addFolderNode(
                node = child,
                state = state,
                openFolderId = openFolderId,
                folderParents = folderParents,
                depth = depth + 1,
                readOnly = readOnly,
                onOpen = onOpen,
                onOpenBoard = onOpenBoard,
                onToggleFolder = onToggleFolder,
                onFolderAction = onFolderAction,
                onNoteMenu = onNoteMenu,
                onNoteLongPress = onNoteLongPress,
            )
        }
        items(node.notes, key = { "folder-note-${it.id}" }) { note ->
            NoteRow(note, onClick = { onOpen(note.id) }, depth = depth + 1, onMenu = { onNoteMenu(note) }, onLongClick = { onNoteLongPress(note) })
        }
    }
}

private fun folderIsOnPath(
    folderId: Int,
    openFolderId: Int?,
    parents: Map<Int, Int?>,
): Boolean {
    var current = openFolderId
    while (current != null) {
        if (current == folderId) return true
        current = parents[current]
    }
    return false
}

@Composable
private fun SectionHeader(
    title: String,
    icon: ImageVector,
    count: Int?,
    expanded: Boolean? = null,
    onToggle: (() -> Unit)? = null,
) {
    AppSectionHeader(title, icon, count, expanded, onToggle)
}

@OptIn(ExperimentalFoundationApi::class)
private val LocalNoteRowSpacing = compositionLocalOf { 0.dp }

@Composable
private fun FolderRow(
    folder: Folder,
    depth: Int,
    count: Int,
    expanded: Boolean,
    pinned: Boolean,
    favorite: Boolean,
    offline: Boolean,
    localMode: Boolean,
    readOnly: Boolean,
    onToggle: () -> Unit,
    onOpenBoard: () -> Unit,
    onAction: (FolderAction) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val folderColor = parseColor(folder.colorHex ?: folder.iconColor, palette.isDark) ?: palette.icon
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (12 + depth * 14).dp, end = 12.dp)
            .clip(RoundedCornerShape(7.dp))
            .combinedClickable(onClick = onToggle, onLongClick = { menuOpen = true })
            .padding(vertical = 7.dp + LocalNoteRowSpacing.current, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (expanded) Icons.Outlined.KeyboardArrowDown else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSubtle,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(6.dp))
        Icon(
            if (folder.icon.isNullOrBlank()) {
                if (expanded) Icons.Outlined.FolderOpen else Icons.Outlined.Folder
            } else {
                iconForFolder(folder.icon)
            },
            contentDescription = null,
            tint = folderColor,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(8.dp))
        androidx.compose.material3.Text(
            DiaryDates.displayMonthFolder(folder.name, I18n.currentLanguage),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (pinned) {
            Icon(Icons.Outlined.PushPin, contentDescription = I18n.translate("Закреплена"), tint = palette.accent, modifier = Modifier.size(13.dp))
        }
        if (favorite) {
            Icon(Icons.Outlined.Star, contentDescription = I18n.translate("В избранном"), tint = palette.accent, modifier = Modifier.size(13.dp))
        }
        IconButton(
            onClick = onOpenBoard,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(
                Icons.Outlined.ViewKanban,
                contentDescription = "Kanban",
                tint = palette.textSubtle,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            count.toString(),
            color = palette.textSubtle,
            fontSize = 11.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surfaceSunken)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Outlined.MoreVert, contentDescription = I18n.translate("Действия с папкой"), tint = palette.textMuted, modifier = Modifier.size(17.dp))
        }
        if (menuOpen) {
            FolderContextSheet(
                folder = folder,
                count = count,
                pinned = pinned,
                favorite = favorite,
                offline = offline,
                localMode = localMode,
                readOnly = readOnly,
                onDismiss = { menuOpen = false },
                onAction = { action ->
                    menuOpen = false
                    onAction(action)
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteRow(
    note: NoteSummary,
    onClick: () -> Unit,
    showFolder: Boolean = false,
    depth: Int = 0,
    onMenu: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val palette = LocalPoznotePalette.current
    val icon = iconForNote(note.type, note.icon)
    val iconColor = parseColor(note.iconColor, palette.isDark) ?: palette.icon
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (12 + depth * 14).dp, end = 12.dp, top = 1.dp, bottom = 1.dp)
            .clip(RoundedCornerShape(7.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(vertical = 8.dp + LocalNoteRowSpacing.current, horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val noteColor = parseColor(note.colorHex, palette.isDark)
        if (noteColor != null) {
            Box(
                Modifier
                    .width(3.dp)
                    .height(30.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(noteColor),
            )
            Spacer(Modifier.width(5.dp))
        }
        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                note.heading.ifBlank { "Без названия" },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showFolder) {
                Text(
                    listOfNotNull(note.folder?.takeIf { it.isNotBlank() }, DiaryDates.displayDateTime(note.updated))
                        .joinToString(" · "),
                    color = palette.textSubtle,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (note.id < 0) {
            Icon(
                Icons.Outlined.CloudOff,
                contentDescription = I18n.translate("Ждёт отправки на сервер"),
                tint = palette.warning,
                modifier = Modifier.size(15.dp),
            )
        }
        if (note.pinned == 1) {
            Icon(
                Icons.Outlined.PushPin,
                contentDescription = I18n.translate("Закреплена"),
                tint = palette.accent,
                modifier = Modifier.size(14.dp),
            )
        }
        if (note.isFavorite) {
            Icon(
                Icons.Outlined.Star,
                contentDescription = I18n.translate("В избранном"),
                tint = palette.accent,
                modifier = Modifier.size(15.dp),
            )
        }
        if (onMenu != null) {
            IconButton(onClick = onLongClick ?: onMenu, modifier = Modifier.size(30.dp)) {
                Icon(
                    Icons.Outlined.MoreVert,
                    contentDescription = I18n.translate("Действия"),
                    tint = palette.textMuted,
                    modifier = Modifier.size(17.dp),
                )
            }
        } else {
            Icon(
                Icons.Outlined.MoreVert,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(17.dp),
            )
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    val palette = LocalPoznotePalette.current
    Text(
        text,
        color = palette.textMuted,
        fontSize = 13.sp,
        modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
    )
}

@Composable
private fun EmptyState(onCreate: (() -> Unit)? = null) {
    val palette = LocalPoznotePalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Outlined.Description,
            contentDescription = null,
            tint = palette.textSubtle,
            modifier = Modifier.size(42.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text("Пока нет заметок", style = MaterialTheme.typography.titleMedium, color = palette.text)
        Spacer(Modifier.height(4.dp))
        Text(
            "Создай первую заметку — она появится здесь.",
            color = palette.textMuted,
            fontSize = 13.sp,
        )
        if (onCreate != null) {
            Spacer(Modifier.height(14.dp))
            androidx.compose.material3.Button(onClick = onCreate) { Text("Создать заметку") }
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onRetry: () -> Unit) {
    AppErrorBanner(message, onRetry)
}

private fun sortNotesForList(notes: List<NoteSummary>, sortMode: String): List<NoteSummary> =
    when (NoteListSort.normalizeSort(sortMode)) {
        "created_desc" -> notes.sortedByDescending { it.created ?: "" }
        "heading_asc" -> notes.sortedBy { it.heading.lowercase() }
        "manual" -> notes.sortedWith(compareBy<NoteSummary>({ if (it.displayOrder > 0) 1 else 0 }, { it.displayOrder }).thenByDescending { it.updated ?: "" })
        else -> notes.sortedByDescending { it.updated ?: "" }
    }

private fun buildTree(
    folders: List<Folder>,
    notes: List<NoteSummary>,
    sortMode: String = "updated_desc",
): List<FolderNode> {
    val normalized = NoteListSort.normalizeSort(sortMode)
    val byParent = folders.groupBy { it.parentId }
    val notesByFolder = notes
        .filter { it.folderId != null }
        .groupBy { it.folderId }
    val latestByFolder = if (normalized == "updated_folders_desc") {
        val parentById = folders.associate { it.id to it.parentId }
        val direct = notesByFolder.mapNotNull { (folderId, list) ->
            val max = list.mapNotNull { it.updated }.maxOrNull()
            if (folderId != null && max != null) folderId to max else null
        }.toMap()
        NoteListSort.folderLatestUpdates(parentById, direct)
    } else {
        emptyMap()
    }
    fun sortFolders(list: List<Folder>): List<Folder> = when (normalized) {
        "updated_folders_desc" -> list.sortedWith(
            compareByDescending<Folder> { latestByFolder[it.id].orEmpty() }
                .thenBy { it.name.lowercase() },
        )
        "manual" -> list.sortedWith(
            compareBy<Folder>({ it.displayOrder }, { it.name.lowercase() }),
        )
        else -> list.sortedBy { it.name.lowercase() }
    }
    fun build(folder: Folder): FolderNode {
        val children = sortFolders(byParent[folder.id].orEmpty())
        return FolderNode(
            folder = folder,
            folders = children.map { build(it) },
            notes = sortNotesForList(notesByFolder[folder.id].orEmpty(), normalized),
        )
    }
    return sortFolders(byParent[null].orEmpty()).map { build(it) }
}

private fun noteIcon(type: String, icon: String?): ImageVector {
    val name = icon.orEmpty()
    return when {
        name.contains("list") || type == "tasklist" -> Icons.Outlined.Checklist
        name.contains("code") || name.contains("terminal") -> Icons.Outlined.Code
        name.contains("folder") -> Icons.Outlined.Folder
        type == "markdown" -> Icons.Outlined.Code
        else -> Icons.Outlined.Description
    }
}

fun parseColor(value: String?, dark: Boolean = false): Color? {
    NoteColors.color(value, dark)?.let { return it }
    val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (!raw.startsWith("#")) return null
    return runCatching {
        val hex = raw.removePrefix("#")
        val color = when (hex.length) {
            3 -> "#" + hex.map { "$it$it" }.joinToString("")
            6 -> "#$hex"
            8 -> "#${hex.take(6)}"
            else -> return@runCatching null
        }
        Color(android.graphics.Color.parseColor(color))
    }.getOrNull()
}

@Composable
private fun MoveNoteRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPoznotePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectedSurface(selected, palette.selection)
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = if (selected) palette.accent else palette.text,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                Icons.Outlined.Check,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun createNoteShortcut(context: Context, note: NoteSummary) {
    val label = note.heading.ifBlank { "Заметка" }
    val shortcut = ShortcutInfoCompat.Builder(context, "note-${note.id}")
        .setShortLabel(label)
        .setLongLabel(label)
        .setIcon(IconCompat.createWithResource(context, R.drawable.poznote_icon))
        .setIntent(
            Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra("open_note_id", note.id)
            },
        )
        .build()
    val requested = runCatching {
        if (ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
        } else {
            false
        }
    }.getOrDefault(false)
    AppToast.show(if (requested) "Запрос на создание ярлыка отправлен" else "Не удалось создать ярлык")
}

private fun shareFolderFile(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Сохранить или поделиться"))
    }
}
