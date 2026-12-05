package com.poznote.mobile.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.SharedViewer
import com.poznote.mobile.i18n.I18n
import com.poznote.mobile.ui.components.AppContentRow
import com.poznote.mobile.ui.components.AppEmptyState
import com.poznote.mobile.ui.components.AppLoadingState
import com.poznote.mobile.ui.components.AppScreenHeader
import com.poznote.mobile.ui.editor.MarkdownPreviewView
import com.poznote.mobile.ui.editor.RichEditorView
import com.poznote.mobile.ui.editor.WebEditorController
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface

/**
 * Read-only view for a note or folder shared directly by another account.
 * Such shares are addressed by their token and never write back.
 */
@Composable
fun SharedViewerScreen(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val context = LocalContext.current
    val authHeader = state.session?.let {
        "Basic " + Base64.encodeToString(
            "${it.username}:${it.password}".toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP,
        )
    }
    val serverRoot = state.session?.server.orEmpty()

    BackHandler { vm.closeSharedViewer() }

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        AppScreenHeader(
            title = "Общий доступ",
            icon = Icons.Outlined.Group,
            onBack = vm::closeSharedViewer,
        )
        val viewer = state.sharedViewer
        when {
            state.sharedViewerLoading -> AppLoadingState()
            state.sharedViewerError != null -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.sharedViewerError, color = palette.danger, fontSize = 13.sp)
                    if (!state.sharedViewerFallbackUrl.isNullOrBlank()) {
                        TextButton(onClick = { openViewerUrl(context, state.sharedViewerFallbackUrl) }) {
                            Text("Открыть в браузере")
                        }
                    }
                }
            }
            viewer is SharedViewer.NoteView -> SharedNoteViewer(
                viewer = viewer,
                state = state,
                serverRoot = serverRoot,
                authHeader = authHeader,
                context = context,
            )
            viewer is SharedViewer.FolderView -> SharedFolderViewer(viewer = viewer, vm = vm)
            else -> AppEmptyState(
                title = "Ничего не выбрано",
                icon = Icons.Outlined.Description,
            )
        }
    }
}

@Composable
private fun SharedNoteViewer(
    viewer: SharedViewer.NoteView,
    state: AppUiState,
    serverRoot: String,
    authHeader: String?,
    context: Context,
) {
    val palette = LocalPoznotePalette.current
    val note = viewer.note
    val controller = androidx.compose.runtime.remember { WebEditorController() }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            Text(note.heading.ifBlank { "Без названия" }, color = palette.text, fontSize = 20.sp)
            Text(
                listOfNotNull(
                    viewer.ownerName?.let { I18n.tr("от {0}", it) },
                    note.workspace,
                    note.updated,
                ).joinToString(" · "),
                color = palette.textMuted,
                fontSize = 11.sp,
            )
        }
        PoznoteSurface(
            color = palette.surface,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            when (note.type) {
                "markdown" -> MarkdownPreviewView(
                    value = note.content,
                    theme = state.activeTheme,
                    serverRoot = serverRoot,
                    authHeader = authHeader,
                    userId = state.session?.userId,
                    codeLineNumbers = state.codeBlockLineNumbers,
                    codeWordWrap = state.codeBlockWordWrap,
                    modifier = Modifier.fillMaxSize(),
                    scrollKey = note.id,
                )
                "tasklist" -> Text(
                    note.content,
                    color = palette.text,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                )
                else -> RichEditorView(
                    value = note.content,
                    theme = state.activeTheme,
                    readOnly = true,
                    serverRoot = serverRoot,
                    authHeader = authHeader,
                    userId = state.session?.userId,
                    controller = controller,
                    onChanged = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (!viewer.fallbackUrl.isNullOrBlank()) {
            TextButton(
                onClick = { openViewerUrl(context, viewer.fallbackUrl) },
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = null)
                Text("Открыть в браузере", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SharedFolderViewer(viewer: SharedViewer.FolderView, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                Text(viewer.folder.name.ifBlank { "Папка" }, color = palette.text, fontSize = 20.sp)
                Text(
                    listOfNotNull(viewer.ownerName?.let { I18n.tr("от {0}", it) }, viewer.folder.workspace)
                        .joinToString(" · "),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                )
            }
        }
        items(viewer.folders, key = { "shared-folder-${it.id}" }) { folder ->
            AppContentRow(
                title = folder.name,
                icon = Icons.Outlined.Folder,
                meta = viewer.folder.workspace,
                onClick = {},
            )
        }
        items(viewer.notes, key = { "shared-note-${it.id}" }) { note ->
            AppContentRow(
                title = note.heading.ifBlank { "Без названия" },
                icon = Icons.Outlined.Description,
                meta = note.updated,
                onClick = {
                    vm.openSharedFolderNote(
                        token = viewer.token,
                        noteId = note.id,
                        ownerName = viewer.ownerName,
                        fallbackUrl = viewer.fallbackUrl,
                    )
                },
            )
        }
        if (viewer.folders.isEmpty() && viewer.notes.isEmpty()) {
            item {
                AppEmptyState(
                    title = "В этой папке пока пусто",
                    icon = Icons.Outlined.Folder,
                )
            }
        }
        item { androidx.compose.foundation.layout.Spacer(Modifier.padding(bottom = 18.dp)) }
    }
}

private fun openViewerUrl(context: Context, url: String?) {
    if (url.isNullOrBlank()) return
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}
