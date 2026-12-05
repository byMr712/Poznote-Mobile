package com.poznote.mobile.ui.main

import com.poznote.mobile.ui.components.AppDropdownMenu
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.i18n.I18n
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.data.LinkShare
import com.poznote.mobile.data.Folder
import com.poznote.mobile.data.Mention
import com.poznote.mobile.data.SharedItem
import com.poznote.mobile.data.SharedWorkspace
import com.poznote.mobile.data.serverFeatures
import com.poznote.mobile.ui.AppToast
import com.poznote.mobile.ui.absoluteShareUrl
import com.poznote.mobile.ui.components.AppConfirmDialog
import com.poznote.mobile.ui.components.AppContentRow
import com.poznote.mobile.ui.components.AppEmptyState
import com.poznote.mobile.ui.components.AppErrorState
import com.poznote.mobile.ui.components.AppLoadingState
import com.poznote.mobile.ui.components.AppSearchField
import com.poznote.mobile.ui.components.AppScreenHeader
import com.poznote.mobile.ui.components.AppSectionHeader
import com.poznote.mobile.ui.iconForNote
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import com.poznote.mobile.ui.theme.selectedSurface
import com.poznote.mobile.ui.theme.selectionChipColors
import com.poznote.mobile.ui.theme.selectionChipElevation
import com.poznote.mobile.util.DiaryDates

/**
 * Shared collaboration is enabled for both server generations. On 7.x the
 * app opens mentions and shared items natively; on 6.x and 7.0.0-beta it
 * falls back to the browser. The feature flags live in ServerFeatures.
 */
const val SHOW_SHARED_COLLABORATION = true

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SharedScreen(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val isServer = !state.localMode
    val mentionsTab = if (isServer) 1 else 0
    val sharedTab = if (isServer) 2 else 1
    var workspaceMenu by remember { mutableStateOf(false) }
    // On a server account the section opens on "Links", in local mode on
    // "Mentions". Entering the section always starts from that default.
    var tab by remember(state.localMode, state.session?.server) { mutableIntStateOf(0) }

    LaunchedEffect(
        state.session?.server,
        state.session?.username,
        state.localMode,
        state.workspace,
        tab,
    ) {
        when {
            !SHOW_SHARED_COLLABORATION -> if (isServer) vm.loadSharedLinks()
            isServer && tab == 0 -> vm.loadSharedLinks()
            tab == mentionsTab -> vm.loadMentions()
            else -> vm.loadSharedWithMe()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        AppScreenHeader(
            icon = Icons.Outlined.Group,
            actions = {
                IconButton(onClick = {
                    when {
                        !SHOW_SHARED_COLLABORATION -> if (isServer) vm.loadSharedLinks()
                        isServer && tab == 0 -> vm.loadSharedLinks()
                        tab == mentionsTab -> vm.loadMentions()
                        else -> vm.loadSharedWithMe()
                    }
                }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = I18n.translate("Обновить"), tint = palette.textMuted)
                }
            },
            titleContent = {
                Box(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { workspaceMenu = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Text(
                            "Общее",
                            color = palette.textSubtle,
                            fontSize = 10.sp,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                state.workspace ?: "Пространство",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                Icons.Outlined.KeyboardArrowDown,
                                contentDescription = null,
                                tint = palette.textMuted,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                    AppDropdownMenu(expanded = workspaceMenu, onDismissRequest = { workspaceMenu = false }) {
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
                    }
                }
            },
        )

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isServer) {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    colors = selectionChipColors(),
                    elevation = selectionChipElevation(tab == 0),
                    label = {
                        Text("Ссылки", fontSize = 12.sp)
                    },
                    leadingIcon = {
                        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                )
            }
            if (SHOW_SHARED_COLLABORATION) {
                FilterChip(
                    selected = tab == mentionsTab,
                    onClick = { tab = mentionsTab },
                    colors = selectionChipColors(),
                    elevation = selectionChipElevation(tab == mentionsTab),
                    label = {
                        Text("Упоминания", fontSize = 12.sp)
                    },
                    leadingIcon = {
                        Icon(Icons.Outlined.AlternateEmail, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                )
                if (isServer) {
                    FilterChip(
                        selected = tab == sharedTab,
                        onClick = { tab = sharedTab },
                        colors = selectionChipColors(),
                        elevation = selectionChipElevation(tab == sharedTab),
                        label = { Text("Со мной", fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                    )
                }
            }
        }

        Box(Modifier.weight(1f)) {
            when {
                isServer && (!SHOW_SHARED_COLLABORATION || tab == 0) -> LinksTab(state, vm)
                SHOW_SHARED_COLLABORATION && tab == mentionsTab -> MentionsTab(state, vm)
                SHOW_SHARED_COLLABORATION && isServer && tab == sharedTab -> SharedTab(state, vm)
                else -> LinksTab(state, vm)
            }
        }
    }
}

private val linkSortOptions = listOf(
    "updated_desc" to "По изменению",
    "created_desc" to "По созданию",
    "heading_asc" to "По имени",
    "type_asc" to "По типу",
    "manual" to "Вручную",
)

private data class LinkFolderNode(
    val id: Int,
    val name: String,
    val folderLink: LinkShare?,
    val noteLinks: List<LinkShare>,
    val children: List<LinkFolderNode>,
) {
    val linkCount: Int
        get() = noteLinks.size + (if (folderLink != null) 1 else 0) +
            children.sumOf { it.linkCount }
    /** The server's note count for a shared folder, otherwise the links it contains. */
    val displayCount: Int
        get() = folderLink?.noteCount ?: linkCount
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun LinksTab(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var active by remember { mutableStateOf<LinkShare?>(null) }
    var deleteTarget by remember { mutableStateOf<LinkShare?>(null) }
    var searchOpen by remember(state.workspace) { mutableStateOf(false) }
    var query by remember(state.workspace) { mutableStateOf("") }
    var sort by remember(state.workspace) { mutableStateOf("updated_desc") }
    var sortMenu by remember { mutableStateOf(false) }
    var expandedSections by remember(state.workspace) { mutableStateOf(setOf("recent")) }
    var expandedFolders by remember(state.workspace) { mutableStateOf(emptySet<Int>()) }

    val noteMeta = remember(state.notes) { state.notes.associateBy { it.id } }
    val folderMeta = remember(state.folders) { state.folders.associateBy { it.id } }
    fun isFavorite(link: LinkShare): Boolean =
        if (link.isFolder) folderMeta[link.folderId]?.favorite == 1
        else noteMeta[link.noteId]?.isFavorite == true

    fun isPinned(link: LinkShare): Boolean =
        if (link.isFolder) folderMeta[link.folderId]?.pinned == 1
        else noteMeta[link.noteId]?.pinned == 1

    val visibleLinks = state.linkShares.filter { link -> matchesLinkQuery(link, query) }
    val sortedLinks = sortLinks(visibleLinks, sort)
    val recentLinks = sortedLinks
        .filter { !it.viaFolder }
        .sortedByDescending { (it.updated ?: it.sharedDate).orEmpty() }
        .take(5)
    val pinnedLinks = sortedLinks.filter { !it.viaFolder && isPinned(it) }
    val favoriteLinks = sortedLinks.filter { !it.viaFolder && isFavorite(it) }
    val rootLinks = sortedLinks.filter {
        !it.isFolder && !it.viaFolder && (it.folderId == null || !folderMeta.containsKey(it.folderId))
    }
    val folderTree = buildLinkFolderTree(state.folders, sortedLinks)
    val folderIds = collectLinkFolderIds(folderTree)

    val sectionKeys = buildList {
        if (pinnedLinks.isNotEmpty()) add("pinned")
        if (recentLinks.isNotEmpty()) add("recent")
        if (favoriteLinks.isNotEmpty()) add("favorites")
        if (rootLinks.isNotEmpty()) add("root")
        if (folderTree.isNotEmpty()) add("folders")
    }
    val allExpanded = sectionKeys.isNotEmpty() &&
        sectionKeys.all { it in expandedSections } &&
        folderIds.all { it in expandedFolders }

    fun toggleSection(key: String) {
        expandedSections = if (key in expandedSections) expandedSections - key else expandedSections + key
    }

    // Notes that are only reachable through a shared folder have no link of
    // their own: the folder row manages that link.
    fun menuFor(link: LinkShare): (() -> Unit)? =
        if (link.viaFolder) null else ({ active = link })

    Column(Modifier.fillMaxSize()) {
        if (state.linkShares.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    if (searchOpen) {
                        searchOpen = false
                        query = ""
                    } else {
                        searchOpen = true
                    }
                }) {
                    Icon(
                        Icons.Outlined.Search,
                        contentDescription = I18n.translate("Поиск"),
                        tint = if (searchOpen) palette.accent else palette.textMuted,
                    )
                }
                Box {
                    IconButton(onClick = { sortMenu = true }) {
                        Icon(Icons.Outlined.SwapVert, contentDescription = I18n.translate("Сортировка"), tint = palette.textMuted)
                    }
                    AppDropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }, centerOnAnchor = true) {
                        linkSortOptions.forEach { (id, label) ->
                            val isSelected = sort == id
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
                                    sort = id
                                    sortMenu = false
                                },
                            )
                        }
                    }
                }
                IconButton(onClick = {
                    if (allExpanded) {
                        expandedSections = setOf("recent")
                        expandedFolders = emptySet()
                    } else {
                        expandedSections = sectionKeys.toSet()
                        expandedFolders = folderIds.toSet()
                    }
                }) {
                    Icon(
                        if (allExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = I18n.translate(
                            if (allExpanded) "Свернуть все" else "Развернуть все",
                        ),
                        tint = if (allExpanded) palette.accent else palette.textMuted,
                    )
                }
            }
            if (searchOpen) {
                AppSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Поиск по ссылкам...",
                )
            }
        }

        when {
            state.linksLoading && state.linkShares.isEmpty() -> LoadingBox()
            state.linksError != null && state.linkShares.isEmpty() -> ErrorBox(state.linksError) { vm.loadSharedLinks() }
            state.linkShares.isEmpty() -> EmptyBox(
                icon = Icons.Outlined.Link,
                title = "Ссылок пока нет",
                text = "Создайте ссылку в меню заметки или папки — она появится здесь.",
            )
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    if (state.linksError != null) {
                        item {
                            Text(
                                state.linksError,
                                color = palette.danger,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (query.isNotBlank()) {
                        item(key = "search-header") {
                            LinkSectionHeader(
                                title = "Результаты поиска",
                                icon = Icons.Outlined.Search,
                                count = sortedLinks.size,
                            )
                        }
                        items(sortedLinks, key = { "search-${it.key}" }) { link ->
                            LinkCard(
                                link = link,
                                onClick = { active = link },
                                onMenu = menuFor(link),
                            )
                        }
                        if (sortedLinks.isEmpty()) {
                            item { LinkEmptyHint("Ничего не найдено") }
                        }
                    } else {
                        if (pinnedLinks.isNotEmpty()) {
                            item(key = "section-pinned") {
                                LinkSectionHeader(
                                    "Закреплённые",
                                    Icons.Outlined.PushPin,
                                    pinnedLinks.size,
                                    "pinned" in expandedSections,
                                ) { toggleSection("pinned") }
                            }
                            if ("pinned" in expandedSections) {
                                items(pinnedLinks, key = { "pinned-${it.key}" }) { link ->
                                    LinkCard(
                                        link = link,
                                        onClick = { active = link },
                                        onMenu = menuFor(link),
                                    )
                                }
                            }
                        }
                        item(key = "section-recent") {
                            LinkSectionHeader(
                                "Недавние",
                                Icons.Outlined.Refresh,
                                null,
                                "recent" in expandedSections,
                            ) { toggleSection("recent") }
                        }
                        if ("recent" in expandedSections) {
                            items(recentLinks, key = { "recent-${it.key}" }) { link ->
                                LinkCard(
                                    link = link,
                                    onClick = { active = link },
                                    onMenu = menuFor(link),
                                )
                            }
                        }
                        if (favoriteLinks.isNotEmpty()) {
                            item(key = "section-favorites") {
                                LinkSectionHeader(
                                    "Избранные",
                                    Icons.Outlined.Star,
                                    favoriteLinks.size,
                                    "favorites" in expandedSections,
                                ) { toggleSection("favorites") }
                            }
                            if ("favorites" in expandedSections) {
                                items(favoriteLinks, key = { "fav-${it.key}" }) { link ->
                                    LinkCard(
                                        link = link,
                                        onClick = { active = link },
                                        onMenu = menuFor(link),
                                    )
                                }
                            }
                        }
                        if (rootLinks.isNotEmpty()) {
                            item(key = "section-root") {
                                LinkSectionHeader(
                                    "Без папки",
                                    Icons.Outlined.Description,
                                    rootLinks.size,
                                    "root" in expandedSections,
                                ) { toggleSection("root") }
                            }
                            if ("root" in expandedSections) {
                                items(rootLinks, key = { "root-${it.key}" }) { link ->
                                    LinkCard(
                                        link = link,
                                        onClick = { active = link },
                                        onMenu = menuFor(link),
                                    )
                                }
                            }
                        }
                        if (folderTree.isNotEmpty()) {
                            item(key = "section-folders") {
                                LinkSectionHeader(
                                    "Папки",
                                    Icons.Outlined.Folder,
                                    folderIds.size,
                                    "folders" in expandedSections,
                                ) { toggleSection("folders") }
                            }
                            if ("folders" in expandedSections) {
                                folderTree.forEach { node ->
                                    addLinkFolderNode(
                                        node = node,
                                        depth = 0,
                                        expandedFolders = expandedFolders,
                                        onToggleFolder = { id ->
                                            expandedFolders = if (id in expandedFolders) {
                                                expandedFolders - id
                                            } else {
                                                expandedFolders + id
                                            }
                                        },
                                        onOpenMenu = { active = it },
                                        onOpenLink = { link ->
                                            if (link.viaFolder) {
                                                openShareUrl(context, state.session?.server, link.url)
                                            } else {
                                                active = link
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    active?.let { link ->
        LinkShareSheet(
            link = link,
            onDismiss = { active = null },
            onOpen = {
                active = null
                openShareUrl(context, state.session?.server, link.url)
            },
            onCopy = {
                active = null
                val url = absoluteShareUrl(state.session?.server, link.url)
                if (url.isNotBlank()) {
                    clipboard.setText(AnnotatedString(url))
                    AppToast.show(I18n.translate("Ссылка скопирована"))
                }
            },
            onShare = {
                active = null
                val url = absoluteShareUrl(state.session?.server, link.url)
                if (url.isNotBlank()) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, link.title)
                        putExtra(Intent.EXTRA_TEXT, "${link.title}\n\n$url")
                    }
                    context.startActivity(Intent.createChooser(intent, I18n.translate("Поделиться ссылкой")))
                }
            },
            onToggleDisabled = {
                active = null
                vm.setLinkShareDisabled(link, !link.disabled)
            },
            onDelete = {
                active = null
                deleteTarget = link
            },
        )
    }

    deleteTarget?.let { link ->
        AppConfirmDialog(
            title = "Удалить ссылку?",
            text = I18n.tr(
                "Ссылка на «{0}» перестанет работать. Это действие нельзя отменить.",
                link.title.ifBlank { "Без названия" },
            ),
            confirmText = "Удалить",
            danger = true,
            onConfirm = {
                vm.revokeLinkShare(link)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }

    if (state.linksAuthExpired) {
        AlertDialog(
            onDismissRequest = vm::dismissLinksAuthExpired,
            containerColor = palette.surfaceAlt,
            titleContentColor = palette.text,
            textContentColor = palette.textSecondary,
            shape = RoundedCornerShape(12.dp),
            title = { Text("Доступ к ссылкам закрыт", fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "Срок действия доступа истёк или app password был отозван. " +
                        "Войдите в аккаунт заново, чтобы снова просматривать ссылки и вносить изменения.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.dismissLinksAuthExpired()
                    vm.logout()
                }) {
                    Text("Войти заново", color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = vm::dismissLinksAuthExpired) { Text("Понятно") }
            },
        )
    }
}

@Composable
private fun LinkSectionHeader(
    title: String,
    icon: ImageVector,
    count: Int?,
    expanded: Boolean? = null,
    onToggle: (() -> Unit)? = null,
) {
    AppSectionHeader(title, icon, count, expanded, onToggle)
}

@Composable
private fun LinkEmptyHint(text: String) {
    val palette = LocalPoznotePalette.current
    Text(
        text,
        color = palette.textMuted,
        fontSize = 13.sp,
        modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LinkCard(
    link: LinkShare,
    onClick: () -> Unit,
    onMenu: (() -> Unit)?,
    indent: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val palette = LocalPoznotePalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp + indent, end = 12.dp, top = 1.dp, bottom = 1.dp)
            .clip(RoundedCornerShape(7.dp))
            .combinedClickable(onClick = onClick, onLongClick = onMenu)
            .padding(vertical = 8.dp, horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (link.isFolder) Icons.Outlined.Folder else iconForNote(link.noteType ?: "note", null),
            contentDescription = null,
            tint = if (link.disabled) palette.textSubtle else palette.accent,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            link.title.ifBlank { "Без названия" },
            style = MaterialTheme.typography.bodyMedium,
            color = if (link.disabled) palette.textMuted else palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onMenu != null) {
            IconButton(onClick = onMenu, modifier = Modifier.size(30.dp)) {
                Icon(
                    Icons.Outlined.MoreVert,
                    contentDescription = I18n.translate("Управление ссылкой"),
                    tint = palette.textMuted,
                    modifier = Modifier.size(17.dp),
                )
            }
        } else {
            Spacer(Modifier.width(30.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LinkFolderRow(
    node: LinkFolderNode,
    depth: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    onMenu: (() -> Unit)?,
) {
    val palette = LocalPoznotePalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = (12 + depth * 16).dp, end = 12.dp)
            .clip(RoundedCornerShape(7.dp))
            .combinedClickable(onClick = onToggle, onLongClick = { onMenu?.invoke() })
            .padding(vertical = 7.dp, horizontal = 4.dp),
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
            if (expanded) Icons.Outlined.FolderOpen else Icons.Outlined.Folder,
            contentDescription = null,
            tint = if (node.folderLink != null) palette.accent else palette.textMuted,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            node.name.ifBlank { "Папка" },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (node.folderLink != null) {
            Icon(
                Icons.Outlined.Link,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            "${node.displayCount}",
            color = palette.textSubtle,
            fontSize = 11.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surfaceSunken)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        if (onMenu != null) {
            IconButton(onClick = onMenu, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Outlined.MoreVert,
                    contentDescription = I18n.translate("Управление ссылкой"),
                    tint = palette.textMuted,
                    modifier = Modifier.size(17.dp),
                )
            }
        } else {
            Spacer(Modifier.width(28.dp))
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.addLinkFolderNode(
    node: LinkFolderNode,
    depth: Int,
    expandedFolders: Set<Int>,
    onToggleFolder: (Int) -> Unit,
    onOpenMenu: (LinkShare) -> Unit,
    onOpenLink: (LinkShare) -> Unit,
) {
    val expanded = node.id in expandedFolders
    item(key = "link-folder-${node.id}") {
        LinkFolderRow(
            node = node,
            depth = depth,
            expanded = expanded,
            onToggle = { onToggleFolder(node.id) },
            onMenu = node.folderLink?.let { link -> { onOpenMenu(link) } },
        )
    }
    if (!expanded) return
    node.noteLinks.forEach { link ->
        item(key = "link-folder-${node.id}-note-${link.key}") {
            LinkCard(
                link = link,
                onClick = { onOpenLink(link) },
                onMenu = if (link.viaFolder) null else ({ onOpenMenu(link) }),
                indent = ((depth + 1) * 16).dp,
            )
        }
    }
    node.children.forEach { child ->
        addLinkFolderNode(child, depth + 1, expandedFolders, onToggleFolder, onOpenMenu, onOpenLink)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkShareSheet(
    link: LinkShare,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onToggleDisabled: () -> Unit,
    onDelete: () -> Unit,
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
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                ) {
                    Text(
                        link.title.ifBlank { "Без названия" },
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            item { HorizontalDivider(color = palette.borderLight) }
            item { LinkActionRow(Icons.AutoMirrored.Outlined.OpenInNew, "Открыть", onClick = onOpen) }
            item { LinkActionRow(Icons.Outlined.ContentCopy, "Копировать ссылку", onClick = onCopy) }
            item { LinkActionRow(Icons.Outlined.Share, "Поделиться", onClick = onShare) }
            item {
                LinkActionRow(
                    if (link.disabled) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    if (link.disabled) "Включить ссылку" else "Отключить ссылку",
                    onClick = onToggleDisabled,
                )
            }
            item { HorizontalDivider(color = palette.borderLight) }
            item {
                LinkActionRow(
                    Icons.Outlined.DeleteOutline,
                    "Удалить ссылку",
                    danger = true,
                    onClick = onDelete,
                )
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
private fun LinkActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (danger) palette.danger else palette.textMuted,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            color = if (danger) palette.danger else palette.text,
            fontSize = 16.sp,
        )
    }
}

private fun matchesLinkQuery(link: LinkShare, query: String): Boolean {
    val needle = query.trim()
    if (needle.isEmpty()) return true
    return link.title.contains(needle, ignoreCase = true) ||
        link.folderPath?.contains(needle, ignoreCase = true) == true ||
        link.token?.contains(needle, ignoreCase = true) == true
}

private fun sortLinks(links: List<LinkShare>, sort: String): List<LinkShare> = when (sort) {
    "heading_asc" -> links.sortedBy { it.title.lowercase() }
    "type_asc" -> links.sortedWith(compareBy({ it.itemType }, { it.title.lowercase() }))
    "created_desc" -> links.sortedByDescending { it.sharedDate.orEmpty() }
    "updated_desc" -> links.sortedByDescending { (it.updated ?: it.sharedDate).orEmpty() }
    else -> links
}

private fun collectLinkFolderIds(nodes: List<LinkFolderNode>): List<Int> =
    nodes.flatMap { listOf(it.id) + collectLinkFolderIds(it.children) }

private fun buildLinkFolderTree(folders: List<Folder>, links: List<LinkShare>): List<LinkFolderNode> {
    val folderById = folders.associateBy { it.id }.toMutableMap()
    links.filter { it.isFolder && it.folderId != null }.forEach { link ->
        val id = link.folderId ?: return@forEach
        if (folderById[id] == null) {
            folderById[id] = Folder(id = id, name = link.title)
        }
    }
    val notesByFolder = links
        .filter { !it.isFolder && it.folderId != null }
        .groupBy { it.folderId!! }
    val folderLinks = links
        .filter { it.isFolder && it.folderId != null }
        .associateBy { it.folderId!! }
    val relevant = mutableSetOf<Int>()
    fun markWithAncestors(id: Int?) {
        var current = id
        var guard = 0
        while (current != null && guard++ < 100) {
            if (!relevant.add(current)) break
            current = folderById[current]?.parentId
        }
    }
    notesByFolder.keys.forEach { markWithAncestors(it) }
    folderLinks.keys.forEach { markWithAncestors(it) }

    fun node(id: Int): LinkFolderNode? {
        val folder = folderById[id] ?: return null
        val children = folderById.values
            .filter { it.parentId == id && it.id in relevant }
            .sortedWith(compareBy({ it.displayOrder }, { it.name.lowercase() }))
            .mapNotNull { node(it.id) }
        return LinkFolderNode(
            id = id,
            name = folder.name,
            folderLink = folderLinks[id],
            noteLinks = notesByFolder[id].orEmpty(),
            children = children,
        )
    }

    return folderById.values
        .filter { it.id in relevant && (it.parentId == null || it.parentId !in relevant) }
        .sortedWith(compareBy({ it.displayOrder }, { it.name.lowercase() }))
        .mapNotNull { node(it.id) }
}

private fun openShareUrl(context: Context, server: String?, url: String?) {
    val absolute = absoluteShareUrl(server, url)
    if (absolute.isNotBlank()) openUrl(context, absolute)
}

@Composable
private fun MentionsTab(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val context = LocalContext.current
    val visibleMentions = state.mentions.filterNot { it.handled }

    when {
        state.mentionsLoading && state.mentions.isEmpty() -> LoadingBox()
        state.mentionsError != null && state.mentions.isEmpty() -> ErrorBox(state.mentionsError) { vm.loadMentions() }
        visibleMentions.isEmpty() -> EmptyBox(
            icon = Icons.Outlined.AlternateEmail,
            title = "Тебя пока не упоминают",
            text = I18n.tr(
                "Когда в общей рабочей области напишут @{0}, заметка появится здесь.",
                state.session?.username ?: "username",
            ),
        )
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                items(visibleMentions, key = { "${it.ownerUserId}-${it.noteId}" }) { mention ->
                    MentionCard(
                        mention = mention,
                        currentUsername = state.session?.username,
                        onHandled = { vm.setMentionHandled(mention, true) },
                        onOpen = {
                            if (state.serverFeatures.sharedWorkspaceApi && !mention.workspace.isNullOrBlank()) {
                                vm.openMention(mention)
                            } else {
                                openUrl(context, webNoteUrl(state.session?.server, mention.workspace, mention.noteId))
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MentionCard(
    mention: Mention,
    currentUsername: String?,
    onHandled: () -> Unit,
    onOpen: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val excerpt = mention.excerpt
        ?.takeIf { it.isNotBlank() }
        ?.let { text ->
            val name = currentUsername?.trim().orEmpty()
            if (name.isBlank()) {
                text
            } else {
                text.replace(Regex("(?i)@${Regex.escape(name)}\\b"), "")
                    .replace(Regex("\\s{2,}"), " ")
                    .trim()
            }
        }
        ?.takeIf { it.isNotBlank() }
    Column(Modifier.fillMaxWidth()) {
        AppContentRow(
            title = mention.title.ifBlank { "Без названия" },
            icon = Icons.Outlined.AlternateEmail,
            iconTint = if (mention.handled) palette.textSubtle else palette.accent,
            meta = listOfNotNull(
                mention.ownerUsername?.let { "@$it" },
                mention.workspace?.takeIf { it.isNotBlank() },
                DiaryDates.displayDateTime(mention.updated),
            ).joinToString(" · "),
            onClick = onOpen,
            trailing = {
                if (!mention.handled && mention.count > 0) {
                    Text(
                        "${mention.count} ${pluralMentions(mention.count)}",
                        color = palette.accent,
                        fontSize = 9.sp,
                    )
                }
                TextButton(onClick = onHandled) {
                    Text(
                        "Прочитано",
                        fontSize = 11.sp,
                        color = palette.accent,
                    )
                }
            },
        )
        excerpt?.let { excerpt ->
            Text(
                excerpt,
                color = palette.textSubtle,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 33.dp, end = 12.dp, bottom = 6.dp),
            )
        }
    }
}

@Composable
private fun SharedTab(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val context = LocalContext.current
    val receivedNotes = state.receivedNotes

    when {
        state.sharedLoading && state.sharedItems.isEmpty() && state.sharedWorkspaces.isEmpty() && receivedNotes.isEmpty() -> LoadingBox()
        state.sharedError != null && state.sharedItems.isEmpty() && receivedNotes.isEmpty() ->
            ErrorBox(state.sharedError) { vm.loadSharedWithMe() }
        state.sharedItems.isEmpty() && state.sharedWorkspaces.isEmpty() && receivedNotes.isEmpty() -> EmptyBox(
            icon = Icons.Outlined.Share,
            title = "С тобой пока не поделились",
            text = "Заметки, папки и рабочие пространства, которыми поделился другой аккаунт, появятся здесь.",
        )
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                if (receivedNotes.isNotEmpty()) {
                    item {
                        AppSectionHeader(
                            title = "Заметки",
                            icon = Icons.Outlined.Inbox,
                            count = receivedNotes.size,
                        )
                    }
                    items(receivedNotes, key = { "received-note-${it.id}" }) { note ->
                        NoteRow(
                            note = note,
                            onClick = { vm.openReceivedNote(note) },
                            showFolder = true,
                        )
                    }
                }
                if (state.sharedItems.isNotEmpty()) {
                    item {
                        AppSectionHeader(
                            title = "Заметки и папки",
                            icon = Icons.Outlined.Description,
                            count = state.sharedItems.size,
                        )
                    }
                    items(state.sharedItems, key = { "${it.itemType}-${it.noteId ?: it.folderId}-${it.url}" }) { item ->
                        SharedItemCard(item = item) {
                            if (state.serverFeatures.sharedItemContentApi && !item.token.isNullOrBlank()) {
                                vm.openSharedItem(item)
                            } else {
                                val url = absoluteShareUrl(state.session?.server, item.url).ifBlank {
                                    if (item.noteId != null) webNoteUrl(state.session?.server, item.workspace, item.noteId)
                                    else state.session?.server.orEmpty()
                                }
                                openUrl(context, url)
                            }
                        }
                    }
                }
                if (state.sharedWorkspaces.isNotEmpty()) {
                    item {
                        AppSectionHeader(
                            title = "Пространства",
                            icon = Icons.Outlined.Group,
                            count = state.sharedWorkspaces.size,
                        )
                    }
                    items(state.sharedWorkspaces, key = { "${it.ownerId}-${it.workspace}" }) { workspace ->
                        SharedWorkspaceCard(workspace) {
                            val ownerId = workspace.ownerId
                            if (state.serverFeatures.sharedWorkspaceApi && ownerId != null && ownerId > 0) {
                                vm.openSharedWorkspace(
                                    ownerId = ownerId,
                                    ownerName = workspace.ownerName,
                                    workspace = workspace.workspace,
                                    readOnly = workspace.readOnly,
                                )
                            } else {
                                openUrl(context, webWorkspaceUrl(state.session?.server, workspace.workspace))
                            }
                        }
                    }
                    if (!state.serverFeatures.sharedWorkspaceApi) {
                        item {
                            Text(
                                "Рабочие пространства других аккаунтов открываются в веб-версии Poznote: REST API даёт доступ только к своему профилю.",
                                color = palette.textSubtle,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SharedItemCard(item: SharedItem, onOpen: () -> Unit) {
    val palette = LocalPoznotePalette.current
    val isFolder = item.itemType.contains("folder")
    AppContentRow(
        title = (item.heading ?: item.folderName ?: item.name).orEmpty().ifBlank { "Без названия" },
        icon = if (isFolder) Icons.Outlined.Folder else iconForNote("note", null),
        iconTint = palette.accent,
        meta = listOfNotNull(
            item.ownerName?.let { I18n.tr("от {0}", it) },
            item.workspace?.takeIf { it.isNotBlank() },
            if (isFolder) "папка" else "заметка",
        ).joinToString(" · "),
        onClick = onOpen,
        trailing = {
            Icon(
                Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = I18n.translate("Открыть"),
                tint = palette.textMuted,
                modifier = Modifier.size(17.dp),
            )
        },
    )
}

@Composable
private fun SharedWorkspaceCard(workspace: SharedWorkspace, onOpen: () -> Unit) {
    val palette = LocalPoznotePalette.current
    AppContentRow(
        title = workspace.workspace.ifBlank { "Пространство" },
        icon = Icons.Outlined.Group,
        iconTint = palette.accent,
        meta = listOfNotNull(
            workspace.ownerName?.let { I18n.tr("владелец: {0}", it) },
            if (workspace.readOnly) "только чтение" else "можно редактировать",
        ).joinToString(" · "),
        onClick = onOpen,
        trailing = {
            Icon(
                Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = I18n.translate("Открыть"),
                tint = palette.textMuted,
                modifier = Modifier.size(17.dp),
            )
        },
    )
}

@Composable
private fun LoadingBox() {
    AppLoadingState()
}

@Composable
private fun ErrorBox(message: String, retry: () -> Unit) {
    AppErrorState(message, retry)
}

@Composable
private fun EmptyBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    text: String,
) {
    AppEmptyState(title = title, text = text, icon = icon)
}

private fun openUrl(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

private fun webNoteUrl(server: String?, workspace: String?, noteId: Int): String {
    val root = server.orEmpty().trimEnd('/')
    val workspacePart = workspace?.takeIf { it.isNotBlank() }?.let { "&workspace=${Uri.encode(it)}" }.orEmpty()
    return "$root/index.php?note=$noteId$workspacePart"
}

private fun webWorkspaceUrl(server: String?, workspace: String): String {
    val root = server.orEmpty().trimEnd('/')
    return "$root/index.php?workspace=${Uri.encode(workspace)}"
}

private fun pluralMentions(count: Int): String = when {
    count % 10 == 1 && count % 100 != 11 -> "упоминание"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "упоминания"
    else -> "упоминаний"
}
