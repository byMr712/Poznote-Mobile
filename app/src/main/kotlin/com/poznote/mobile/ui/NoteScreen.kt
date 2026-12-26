package com.poznote.mobile.ui

import com.poznote.mobile.ui.components.AppDropdownMenu
import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Highlight
import androidx.compose.material.icons.outlined.LooksOne
import androidx.compose.material.icons.outlined.LooksTwo
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import com.poznote.mobile.ui.components.AppPrimaryButton as Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.poznote.mobile.i18n.I18n
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.R
import com.poznote.mobile.data.Attachment
import com.poznote.mobile.data.Note
import com.poznote.mobile.data.TaskItem
import com.poznote.mobile.data.serverFeatures
import com.poznote.mobile.ui.editor.MarkdownEditorView
import com.poznote.mobile.ui.editor.MarkdownPreviewView
import com.poznote.mobile.ui.editor.RichEditorView
import com.poznote.mobile.ui.editor.WebEditorController
import com.poznote.mobile.ui.main.parseColor
import com.poznote.mobile.notifications.ReminderScheduler
import com.poznote.mobile.ui.components.AppConfirmDialog
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.NoteColors
import com.poznote.mobile.ui.theme.selectedSurface
import com.poznote.mobile.util.AttachmentFiles
import com.poznote.mobile.util.DiaryDates
import com.poznote.mobile.util.ExcalidrawDiagram
import com.poznote.mobile.util.ExcalidrawParser
import com.poznote.mobile.util.MarkdownObjectTools
import com.poznote.mobile.util.MermaidParser
import com.poznote.mobile.util.HtmlTableTools
import com.poznote.mobile.util.MarkdownTableTools
import com.poznote.mobile.util.Plurals
import com.poznote.mobile.util.TableData
import com.poznote.mobile.util.TableFiles
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import org.json.JSONObject

private data class TableEditorTarget(
    val index: Int,
    val startLine: Int,
    val data: TableData,
    val isNew: Boolean = false,
)

private data class MermaidSelection(
    val index: Int,
    val source: String,
)

private data class MarkdownObject(
    val kind: String,
    val src: String = "",
    val href: String = "",
    val alt: String = "",
    val title: String = "",
    val id: String = "",
    val tag: String = "",
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NoteScreen(state: AppUiState, vm: AppViewModel) {
    val note = state.selectedNote ?: return
    val palette = LocalPoznotePalette.current
    val context = LocalContext.current
    val reminderScope = if (state.localMode) ReminderScheduler.LOCAL_SCOPE else ReminderScheduler.SERVER_SCOPE
    val clipboard = LocalClipboardManager.current
    val noteBackground = palette.background.toArgb()
    val noteScope = rememberCoroutineScope()
    val editor = remember { WebEditorController() }
    val previewController = remember { WebEditorController() }

    val sharedReadOnly = state.sharedWorkspace?.readOnly == true
    val noteScrollKey = "${state.workspace.orEmpty()}|${note.id}"
    var editing by remember(note.id) { mutableStateOf(note.content.isBlank() && !note.locked && !sharedReadOnly) }
    var title by remember(note.id) { mutableStateOf(note.heading) }
    var tags by remember(note.id) { mutableStateOf(note.tags) }
    var content by remember(note.id) { mutableStateOf(note.content) }
    var folderId by remember(note.id) { mutableStateOf(note.folderId) }
    var dirty by remember(note.id) { mutableStateOf(false) }

    // A save response can arrive after the user has typed again. Only take
    // the server copy when nothing local is unsaved, otherwise the editor
    // would jump back to the old text and the next keystrokes would land in
    // the wrong place.
    LaunchedEffect(note.id, note.version) {
        if (dirty) return@LaunchedEffect
        title = note.heading
        tags = note.tags
        content = note.content
        folderId = note.folderId
    }

    fun saveIfCurrent(
        snapshotTitle: String,
        snapshotContent: String,
        snapshotTags: String,
        snapshotFolderId: Int?,
        onSaved: () -> Unit = {},
    ) {
        vm.saveNote(note, snapshotTitle, snapshotContent, snapshotTags, snapshotFolderId) { ok ->
            if (ok && title == snapshotTitle && content == snapshotContent &&
                tags == snapshotTags && folderId == snapshotFolderId
            ) {
                dirty = false
                onSaved()
            }
        }
    }
    // Counting words on every keystroke is costly for long notes; debounce it.
    val words by produceState(initialValue = 0, content) {
        if (content.isBlank()) {
            value = 0
            return@produceState
        }
        delay(400)
        value = withContext(Dispatchers.Default) { wordCount(content) }
    }
    LaunchedEffect(dirty) { vm.setNoteDirty(dirty) }
    var moreMenu by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val imeVisible = WindowInsets.isImeVisible
    var openMenuAfterIme by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible, openMenuAfterIme) {
        if (openMenuAfterIme && !imeVisible) {
            delay(80)
            moreMenu = true
            openMenuAfterIme = false
        }
    }
    var showTags by remember { mutableStateOf(false) }
    var showMove by remember { mutableStateOf(false) }
    var showAttachments by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var showReminder by remember { mutableStateOf(false) }
    var showRevisions by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var showBacklinks by remember { mutableStateOf(false) }
    var showExcalidrawPicker by remember { mutableStateOf(false) }
    var showConvert by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var moveAttachment by remember { mutableStateOf<Attachment?>(null) }
    var diagramMenuIndex by remember { mutableStateOf<Int?>(null) }
    var mermaidMenu by remember { mutableStateOf<MermaidSelection?>(null) }
    var mermaidEditor by remember { mutableStateOf<MermaidSelection?>(null) }
    var mermaidDraft by remember { mutableStateOf("") }
    var tableEditor by remember { mutableStateOf<TableEditorTarget?>(null) }
    var tableMenu by remember { mutableStateOf<TableEditorTarget?>(null) }
    var objectMenu by remember { mutableStateOf<MarkdownObject?>(null) }
    var imageViewer by remember { mutableStateOf<MarkdownObject?>(null) }
    var pendingImageReplace by remember { mutableStateOf<String?>(null) }
    var webOverlayOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var tagDraft by remember { mutableStateOf(tags) }
    var newTask by remember { mutableStateOf("") }
    val excalidrawDiagrams = remember(content) { ExcalidrawParser.diagrams(content) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val diagramSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tableSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val objectSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val authHeader = if (state.localMode) {
        null
    } else {
        state.session?.let {
            "Basic " + Base64.encodeToString(
                "${it.username}:${it.password}".toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP,
            )
        }
    }
    val serverRoot = if (state.localMode) com.poznote.mobile.data.LocalStore.LOCAL_SERVER_ROOT else vm.serverRoot().ifBlank { state.session?.server ?: "" }

    fun diagramAttachment(diagram: ExcalidrawDiagram): Attachment? {
        val attachmentId = diagram.attachmentId ?: return null
        return state.selectedAttachments.firstOrNull { it.id == attachmentId }
            ?: Attachment(
                id = attachmentId,
                filename = "${diagram.id}.svg",
                originalFilename = "${diagram.id}.svg",
                fileType = "image/svg+xml",
            )
    }

    fun handleDiagramFile(diagram: ExcalidrawDiagram, download: Boolean) {
        val attachment = diagramAttachment(diagram)
        if (attachment == null) {
            AppToast.show(I18n.translate(if (download) "Не удалось сохранить файл" else "Не удалось открыть файл"))
            return
        }
        vm.downloadAttachment(note.id, attachment) { file ->
            if (file == null) return@downloadAttachment
            noteScope.launch {
                val target = if (AttachmentFiles.isSvg(attachment)) {
                    AttachmentFiles.rasterizeSvg(context, file, noteBackground)
                } else {
                    file
                }
                if (download) {
                    val saved = target?.let {
                        AttachmentFiles.saveToDownloads(
                            context = context,
                            source = it,
                            displayName = AttachmentFiles.downloadName(attachment),
                            mime = AttachmentFiles.downloadMime(attachment),
                        )
                    }
                    AppToast.show(I18n.translate(if (saved != null) "Скачано в Загрузки" else "Не удалось сохранить файл"))
                } else {
                    val opened = target != null &&
                        openAttachment(context, target, AttachmentFiles.downloadMime(attachment))
                    if (!opened) {
                        AppToast.show(I18n.translate("Не удалось открыть файл"))
                    }
                }
            }
        }
    }

    fun handleTableFile(target: TableEditorTarget, download: Boolean) {
        noteScope.launch {
            val name = TableFiles.fileName(note.heading, target.index)
            val file = TableFiles.renderPng(
                context = context,
                data = target.data,
                displayName = name,
                backgroundColor = noteBackground,
                textColor = palette.text.toArgb(),
                headerColor = palette.surfaceAlt.toArgb(),
                borderColor = palette.border.toArgb(),
            )
            if (file == null) {
                AppToast.show(I18n.translate(if (download) "Не удалось сохранить файл" else "Не удалось открыть файл"))
                return@launch
            }
            if (download) {
                val saved = AttachmentFiles.saveToDownloads(context, file, name, "image/png")
                AppToast.show(I18n.translate(if (saved != null) "Скачано в Загрузки" else "Не удалось сохранить файл"))
            } else if (!openAttachment(context, file, "image/png")) {
                AppToast.show(I18n.translate("Не удалось открыть файл"))
            }
        }
    }

    if (showRevisions) {
        RevisionsScreen(
            note = note,
            state = state,
            vm = vm,
            onClose = { showRevisions = false },
        )
        return
    }

    if (showBacklinks) {
        BacklinksScreen(
            note = note,
            state = state,
            vm = vm,
            onOpen = { id ->
                val openTarget = {
                    showBacklinks = false
                    vm.openNote(id)
                }
                if (dirty) {
                    vm.saveNote(note, title, content, tags, folderId) { openTarget() }
                } else {
                    openTarget()
                }
            },
            onClose = { showBacklinks = false },
        )
        return
    }

    val saveAndClose: () -> Unit = {
        if (dirty) vm.saveNote(note, title, content, tags, folderId)
        vm.closeNote()
    }
    val openExcalidrawDiagram: (ExcalidrawDiagram) -> Unit = { diagram ->
        val open = {
            vm.openExcalidraw(note.id, note.workspace, diagram.id, diagram.json)
        }
        if (dirty) {
            vm.saveNote(note, title, content, tags, folderId) { ok -> if (ok) open() }
        } else {
            open()
        }
    }
    val deleteDiagramAt: (Int) -> Unit = { index ->
        val newContent = ExcalidrawParser.removeDiagramAt(content, index)
        if (newContent != content) {
            content = newContent
            dirty = true
            if (editing) editor.setContent(newContent)
            saveIfCurrent(title, newContent, tags, folderId)
        }
    }
    val openTableMenu: (Int, Int, String) -> Unit = { index, startLine, raw ->
        if (!note.locked) {
            TableData.fromJson(raw)?.let { tableMenu = TableEditorTarget(index, startLine, it) }
        }
    }
    val deleteTableAt: (TableEditorTarget) -> Unit = { target ->
        val newContent = when {
            note.type == "markdown" ->
                MarkdownTableTools.removeAt(content, target.startLine, target.index)
            else -> HtmlTableTools.removeAt(content, target.index)
        }
        if (newContent != null) {
            content = newContent
            dirty = true
            if (editing) editor.setContent(newContent)
            saveIfCurrent(title, newContent, tags, folderId)
        } else {
            AppToast.show("Не удалось удалить таблицу")
        }
    }
    fun absoluteUrl(value: String): String {
        if (value.isBlank()) return ""
        if (value.startsWith("http://") || value.startsWith("https://")) return value
        if (value.startsWith("/")) return serverRoot.trimEnd('/') + value
        return serverRoot.trimEnd('/') + "/" + value
    }

    fun noteIdFromUrl(value: String): Int? =
        Regex("""[?&]note=(\d+)""").find(value)?.groupValues?.get(1)?.toIntOrNull()

    fun openNoteById(id: Int) {
        val open = { vm.openNote(id) }
        if (dirty) {
            vm.saveNote(note, title, content, tags, folderId) { ok -> if (ok) open() }
        } else {
            open()
        }
    }

    fun openUrl(value: String) {
        if (value.isBlank()) return
        val url = absoluteUrl(value)
        val noteId = noteIdFromUrl(url)
        if (noteId != null && url.contains("index.php")) {
            openNoteById(noteId)
            return
        }
        val opened = runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.isSuccess
        if (!opened) AppToast.show(I18n.translate("Не удалось открыть ссылку"))
    }

    fun attachmentIdFrom(value: String): String? =
        Regex("""attachments/([A-Za-z0-9._-]+)""").find(value)?.groupValues?.get(1)

    fun attachmentNoteIdFrom(value: String): Int? =
        Regex("""/notes/(\d+)/attachments/""").find(value)?.groupValues?.get(1)?.toIntOrNull()

    fun attachmentFrom(value: String, name: String): Attachment? {
        val id = attachmentIdFrom(value) ?: return null
        return state.selectedAttachments.firstOrNull { it.id == id }
            ?: Attachment(
                id = id,
                filename = name.ifBlank { id },
                originalFilename = name.takeIf { it.isNotBlank() },
            )
    }

    fun openAttachment(attachment: Attachment, href: String) {
        val sourceNote = attachmentNoteIdFrom(href) ?: note.id
        // A draw.io diagram needs the server's viewer (Poznote 7.2); the
        // phone has no drawing engine for the XML. In local mode the file is
        // downloaded and handed to an installed app, as before.
        if (attachment.isDrawio && !state.localMode) {
            val query = buildString {
                append("note=").append(sourceNote)
                append("&attachment=").append(Uri.encode(attachment.id))
                state.workspace?.takeIf { it.isNotBlank() }?.let {
                    append("&workspace=").append(Uri.encode(it))
                }
            }
            openUrl("${serverRoot.trimEnd('/')}/drawio_viewer.php?$query")
            return
        }
        vm.downloadAttachment(sourceNote, attachment) { file ->
            if (file == null) {
                AppToast.show(I18n.translate("Не удалось открыть файл"))
                return@downloadAttachment
            }
            noteScope.launch {
                val target = if (AttachmentFiles.isSvg(attachment)) {
                    AttachmentFiles.rasterizeSvg(context, file, noteBackground)
                } else {
                    file
                }
                val opened = target != null &&
                    openAttachment(context, target, AttachmentFiles.downloadMime(attachment))
                if (!opened) AppToast.show(I18n.translate("Не удалось открыть файл"))
            }
        }
    }

    fun saveAttachment(attachment: Attachment, href: String) {
        val sourceNote = attachmentNoteIdFrom(href) ?: note.id
        vm.downloadAttachment(sourceNote, attachment) { file ->
            if (file == null) {
                AppToast.show(I18n.translate("Не удалось сохранить файл"))
                return@downloadAttachment
            }
            noteScope.launch {
                val target = if (AttachmentFiles.isSvg(attachment)) {
                    AttachmentFiles.rasterizeSvg(context, file, noteBackground)
                } else {
                    file
                }
                val saved = target?.let {
                    AttachmentFiles.saveToDownloads(
                        context = context,
                        source = it,
                        displayName = AttachmentFiles.downloadName(attachment),
                        mime = AttachmentFiles.downloadMime(attachment),
                    )
                }
                AppToast.show(I18n.translate(if (saved != null) "Скачано в Загрузки" else "Не удалось сохранить файл"))
            }
        }
    }

    fun shareAttachment(attachment: Attachment, href: String) {
        val sourceNote = attachmentNoteIdFrom(href) ?: note.id
        vm.downloadAttachment(sourceNote, attachment) { file ->
            if (file == null) {
                AppToast.show(I18n.translate("Не удалось открыть файл"))
                return@downloadAttachment
            }
            noteScope.launch {
                val target = if (AttachmentFiles.isSvg(attachment)) {
                    AttachmentFiles.rasterizeSvg(context, file, noteBackground)
                } else {
                    file
                }
                if (target == null) return@launch
                runCatching {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", target)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = AttachmentFiles.downloadMime(attachment)
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, I18n.translate("Поделиться")))
                }
            }
        }
    }

    fun copyLink(value: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("link", absoluteUrl(value)))
        AppToast.show(I18n.translate("Ссылка скопирована"))
    }

    fun ownImageModel(value: String): Any {
        if (state.localMode) {
            val id = attachmentIdFrom(value)
            if (id != null) vm.localAttachmentFile(id)?.let { return it }
        }
        return if (value.startsWith("http://") || value.startsWith("https://") || value.startsWith("data:")) {
            value
        } else {
            absoluteUrl(value)
        }
    }

    fun applyObjectContent(newContent: String?) {
        if (newContent == null || newContent == content) return
        content = newContent
        dirty = true
        if (editing) editor.setContent(newContent)
        saveIfCurrent(title, newContent, tags, folderId)
    }

    fun removeObject(objectTarget: MarkdownObject) {
        if (note.locked || sharedReadOnly) return
        val updated = when (objectTarget.kind) {
            "image" -> MarkdownObjectTools.removeImage(content, objectTarget.src)
            "attachment" -> MarkdownObjectTools.removeLineContaining(content, objectTarget.href)
            "media" -> MarkdownObjectTools.removeLineContaining(content, objectTarget.src)
                ?: MarkdownObjectTools.removeLineContaining(content, objectTarget.tag)
            "note" -> MarkdownObjectTools.removeHtmlBlock(content, "note-embed")
                ?: MarkdownObjectTools.removeWikiEmbed(content, objectTarget.title)
            "tasklist" -> MarkdownObjectTools.removeHtmlBlock(content, "tasklist-embed")
            else -> null
        }
        if (updated == null) {
            AppToast.show(I18n.translate("Не удалось изменить заметку"))
        } else {
            applyObjectContent(updated)
        }
        objectMenu = null
    }

    fun objectFrom(kind: String, payload: String): MarkdownObject {
        val json = runCatching { JSONObject(payload) }.getOrElse { JSONObject() }
        return MarkdownObject(
            kind = kind,
            src = json.optString("src"),
            href = json.optString("href"),
            alt = json.optString("alt").ifBlank { json.optString("name") },
            title = json.optString("title"),
            id = json.optString("id"),
            tag = json.optString("tag"),
        )
    }

    val onMarkdownObjectLongPress: (String, String) -> Unit = { kind, payload ->
        if (!note.locked) objectMenu = objectFrom(kind, payload)
    }

    val onMarkdownObjectTap: (String, String) -> Unit = { kind, payload ->
        val objectTarget = objectFrom(kind, payload)
        when (kind) {
            "image" -> imageViewer = objectTarget
            "attachment" -> {
                val attachment = attachmentFrom(objectTarget.href, objectTarget.alt.ifBlank { objectTarget.title })
                if (attachment != null && attachment.isImage) {
                    imageViewer = objectTarget.copy(kind = "image", src = objectTarget.href)
                } else if (attachment != null) {
                    openAttachment(attachment, objectTarget.href)
                } else {
                    openUrl(objectTarget.href)
                }
            }
            "link" -> openUrl(objectTarget.href)
            "note", "tasklist" -> {
                val id = objectTarget.id.toIntOrNull()
                    ?: state.notes.firstOrNull {
                        it.heading.trim() == objectTarget.title.trim() && objectTarget.title.isNotBlank()
                    }?.id
                if (id != null) openNoteById(id) else AppToast.show(I18n.translate("Заметка не найдена"))
            }
            "media" -> openUrl(objectTarget.src)
        }
    }

    BackHandler {
        if (webOverlayOpen) {
            (if (editing) editor else previewController).eval(
                "if (typeof window.closeMermaidViewer === 'function') window.closeMermaidViewer();",
            )
            webOverlayOpen = false
        } else {
            saveAndClose()
        }
    }

    LaunchedEffect(title, tags, content, folderId, dirty) {
        if (!dirty) return@LaunchedEffect
        delay(1300)
        saveIfCurrent(title, content, tags, folderId)
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val copied = copyUriToCache(context, uri)
        if (copied != null) {
            vm.uploadAttachment(note.id, copied.first, copied.second) { attachment ->
                if (attachment != null) {
                    if (note.type == "markdown" || note.type == "note") {
                        editor.insertImage(vm.attachmentUrl(note.id, attachment.id), attachment.displayName)
                    }
                }
            }
        }
    }

    val replaceImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val oldSrc = pendingImageReplace
        pendingImageReplace = null
        if (uri == null || oldSrc == null) return@rememberLauncherForActivityResult
        val copied = copyUriToCache(context, uri)
        if (copied == null) {
            AppToast.show(I18n.translate("Не удалось загрузить изображение"))
            return@rememberLauncherForActivityResult
        }
        vm.uploadAttachment(note.id, copied.first, copied.second) { attachment ->
            if (attachment == null) {
                AppToast.show(I18n.translate("Не удалось загрузить изображение"))
                return@uploadAttachment
            }
            val newSrc = vm.attachmentUrl(note.id, attachment.id)
            applyObjectContent(MarkdownObjectTools.replaceImageSource(content, oldSrc, newSrc))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .appSafeDrawingPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = saveAndClose) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = I18n.translate("Назад"), tint = palette.text)
            }
            Icon(
                iconForNote(note.type, note.icon),
                contentDescription = null,
                tint = parseColor(note.iconColor, palette.isDark) ?: palette.icon,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                when (note.type) {
                    "markdown" -> "Markdown"
                    "tasklist" -> "Задачи"
                    else -> "Заметка"
                },
                color = palette.textMuted,
                fontSize = 11.sp,
            )
            Spacer(Modifier.weight(1f))
            if (!sharedReadOnly) {
                IconButton(
                    onClick = { vm.toggleFavorite(note) },
                    modifier = if (state.selectedNote?.isFavorite == true) {
                        Modifier
                            .shadow(2.dp, RoundedCornerShape(12.dp), clip = false)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.selection)
                    } else {
                        Modifier
                    },
                ) {
                    Icon(
                        if (state.selectedNote?.isFavorite == true) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = I18n.translate("Избранное"),
                        tint = if (state.selectedNote?.isFavorite == true) palette.accent else palette.textMuted,
                    )
                }
            }
            if (!sharedReadOnly) {
                IconButton(
                    onClick = { editing = !editing },
                    modifier = if (editing) {
                        Modifier
                            .shadow(2.dp, RoundedCornerShape(12.dp), clip = false)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.selection)
                    } else {
                        Modifier
                    },
                ) {
                    Icon(
                        when {
                            note.type == "tasklist" && editing -> Icons.Outlined.Check
                            editing -> Icons.Outlined.Visibility
                            else -> Icons.Outlined.Edit
                        },
                        contentDescription = if (editing) I18n.translate("Готово") else I18n.translate("Редактировать"),
                        tint = if (editing) palette.accent else palette.textMuted,
                    )
                }
            }
            if (state.sharedWorkspace == null) {
                IconButton(onClick = {
                    if (state.localMode) shareNote(context, note, title, content) else showShare = true
                }) {
                    Icon(Icons.Outlined.Share, contentDescription = I18n.translate("Поделиться"), tint = palette.textMuted)
                }
            }
            Box {
                IconButton(onClick = {
                    if (imeVisible) {
                        keyboardController?.hide()
                        openMenuAfterIme = true
                    } else {
                        moreMenu = true
                    }
                }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = I18n.translate("Меню"), tint = palette.textMuted)
                }
                AppDropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                    if (!sharedReadOnly) {
                        DropdownMenuItem(
                            text = { Text("Дублировать") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = { moreMenu = false; vm.duplicateNote(note.id) },
                        )
                        DropdownMenuItem(
                            text = { Text("Переместить") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = null) },
                            onClick = { moreMenu = false; showMove = true },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (state.selectedReminder?.reminderAt != null || note.reminderAt != null) {
                                        "Изменить напоминание"
                                    } else {
                                        "Напоминание"
                                    },
                                )
                            },
                            leadingIcon = { Icon(Icons.Outlined.Notifications, contentDescription = null) },
                            onClick = { moreMenu = false; showReminder = true },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("История версий") },
                        leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null) },
                        onClick = { moreMenu = false; showRevisions = true },
                    )
                    if (!sharedReadOnly) {
                        DropdownMenuItem(
                            text = { Text("Иконка и цвет") },
                            leadingIcon = { Icon(Icons.Outlined.Palette, contentDescription = null) },
                            onClick = { moreMenu = false; showAppearance = true },
                        )
                    }
                    if (state.sharedWorkspace == null) {
                        DropdownMenuItem(
                            text = { Text("Поделиться") },
                            leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                            onClick = {
                                moreMenu = false
                                if (state.localMode) shareNote(context, note, title, content) else showShare = true
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Экспорт") },
                        leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                        onClick = { moreMenu = false; showExport = true },
                    )
                    if (!state.localMode) {
                        DropdownMenuItem(
                            text = { Text(if (note.id in state.offlineNoteIds) "Убрать из офлайна" else "Хранить офлайн") },
                            leadingIcon = { Icon(Icons.Outlined.CloudOff, contentDescription = null) },
                            onClick = {
                                moreMenu = false
                                vm.setNoteOffline(note.id, note.id !in state.offlineNoteIds)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Обратные ссылки") },
                        leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                        onClick = { moreMenu = false; showBacklinks = true },
                    )
                    if (!sharedReadOnly) {
                        DropdownMenuItem(
                            text = { Text(if (note.pinned == 1) "Открепить" else "Закрепить") },
                            leadingIcon = { Icon(Icons.Outlined.PushPin, contentDescription = null) },
                            onClick = { moreMenu = false; vm.setNotePinned(note.id, note.pinned != 1) },
                        )
                    }
                    if ((note.type == "note" || note.type == "markdown") &&
                        (state.serverFeatures.noteConversion) &&
                        state.sharedWorkspace == null
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (note.type == "markdown") "Конвертировать в HTML" else "Конвертировать в Markdown") },
                            leadingIcon = { Icon(Icons.Outlined.SwapHoriz, contentDescription = null) },
                            onClick = { moreMenu = false; showConvert = true },
                        )
                    }
                    if (excalidrawDiagrams.isNotEmpty() && !sharedReadOnly) {
                        DropdownMenuItem(
                            text = { Text("Редактировать схему") },
                            leadingIcon = { Icon(Icons.Outlined.Draw, contentDescription = null) },
                            onClick = {
                                moreMenu = false
                                if (excalidrawDiagrams.size == 1) {
                                    openExcalidrawDiagram(excalidrawDiagrams.first())
                                } else {
                                    showExcalidrawPicker = true
                                }
                            },
                        )
                    }
                    if (!sharedReadOnly) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (note.tagList.any { it.equals("speed-dial", ignoreCase = true) }) {
                                        "Убрать из быстрого доступа"
                                    } else {
                                        "Добавить в быстрый доступ"
                                    }
                                )
                            },
                            leadingIcon = { Icon(Icons.Outlined.Bolt, contentDescription = null) },
                            onClick = {
                                moreMenu = false
                                val current = tags
                                val currentList = current.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                                val hasSpeedDial = currentList.any { it.equals("speed-dial", ignoreCase = true) }
                                val updatedList = if (hasSpeedDial) {
                                    currentList.filterNot { it.equals("speed-dial", ignoreCase = true) }
                                } else {
                                    currentList + "speed-dial"
                                }
                                vm.toggleSpeedDial(note.copy(tags = current))
                                tags = updatedList.joinToString(", ")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (note.locked) "Разблокировать" else "Заблокировать") },
                            leadingIcon = {
                                Icon(
                                    if (note.locked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                                    contentDescription = null,
                                )
                            },
                            onClick = { moreMenu = false; vm.setLocked(note.id, !note.locked) },
                        )
                        DropdownMenuItem(
                            text = { Text("В архив") },
                            leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                            onClick = { moreMenu = false; vm.archiveNote(note.id) },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Копировать как Markdown") },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                        onClick = {
                            moreMenu = false
                            val text = if (note.type == "markdown") content else stripHtml(content)
                            clipboard.setText(AnnotatedString(text))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Информация") },
                        leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                        onClick = { moreMenu = false; showInfo = true },
                    )
                    if (!sharedReadOnly) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Удалить") },
                            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                            onClick = { moreMenu = false; confirmDelete = true },
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Surface(
                    color = palette.chip,
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.clickable(enabled = !sharedReadOnly) { showMove = true },
                ) {
                    Row(
                        Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Folder, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            state.folders.firstOrNull { it.id == folderId }?.name ?: "Без папки",
                            fontSize = 12.sp,
                            color = palette.textSecondary,
                        )
                    }
                }
                if (state.selectedAttachments.isNotEmpty()) {
                    Surface(
                        color = palette.chip,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.clickable { showAttachments = true },
                    ) {
                        Row(
                            Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.AttachFile, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${state.selectedAttachments.size}", fontSize = 12.sp, color = palette.accent)
                        }
                    }
                }
                val reminderValue = state.selectedReminder?.reminderAt ?: note.reminderAt
                if (!reminderValue.isNullOrBlank()) {
                    Surface(
                        color = palette.chip,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.clickable(enabled = !sharedReadOnly) { showReminder = true },
                    ) {
                        Row(
                            Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Notifications, contentDescription = null, tint = palette.warning, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                DiaryDates.formatReminderTime(reminderValue),
                                fontSize = 10.sp,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }
                if (note.locked) {
                    Icon(Icons.Outlined.Lock, contentDescription = I18n.translate("Заблокирована"), tint = palette.warning, modifier = Modifier.size(16.dp))
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 7.dp),
            ) {
                tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach { tag ->
                    Surface(
                        color = palette.tagBackground,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable(enabled = !sharedReadOnly) {
                            tagDraft = tags
                            showTags = true
                        },
                    ) {
                        Text(
                            tag,
                            fontSize = 11.sp,
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                if (!sharedReadOnly) {
                    Surface(
                        color = palette.accentSoft,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            tagDraft = tags
                            showTags = true
                        },
                    ) {
                        Row(
                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.accent, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("тег", fontSize = 11.sp, color = palette.accent)
                        }
                    }
                }
            }

            BasicTextField(
                value = title,
                onValueChange = {
                    title = it
                    dirty = true
                    if (!editing && !note.locked && !sharedReadOnly && note.type != "tasklist") editing = true
                },
                textStyle = MaterialTheme.typography.headlineLarge.copy(
                    color = parseHexColor(note.titleColor, palette.isDark) ?: palette.text,
                    fontSize = note.titleSize?.sp ?: MaterialTheme.typography.headlineLarge.fontSize,
                    fontWeight = FontWeight.SemiBold,
                ),
                cursorBrush = SolidColor(palette.accent),
                readOnly = sharedReadOnly,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 2.dp),
            )

            val metaId = if (note.id < 0) "Локальная" else "#${note.id}"
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (note.type == "tasklist") {
                        "$metaId · ${DiaryDates.displayDateTime(note.updated) ?: ""} · ${Plurals.tasks(state.selectedTasks.size)}"
                    } else {
                        "$metaId · ${DiaryDates.displayDateTime(note.updated) ?: ""} · ${Plurals.words(words)}"
                    },
                    color = palette.textSubtle,
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                when {
                    state.saving -> Text("Сохранение…", color = palette.accent, fontSize = 10.sp)
                    dirty -> Text("Не сохранено", color = palette.warning, fontSize = 10.sp)
                    state.lastSavedAt != null -> Text("Сохранено", color = palette.success, fontSize = 10.sp)
                }
            }

            if (state.draftNotice) {
                Text(
                    "Загружен несохранённый черновик. Сохранение обновит заметку.",
                    color = palette.warning,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (state.conflictMessage != null) {
                Text(
                    state.conflictMessage,
                    color = palette.danger,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (state.saveError != null) {
                Text(
                    state.saveError,
                    color = palette.danger,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (state.noteError != null) {
                Text(
                    state.noteError,
                    color = palette.warning,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            HorizontalDivider(Modifier.padding(top = 10.dp), color = palette.borderLight)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth(((note.contentWidth ?: 100).coerceIn(10, 100)) / 100f)
                .weight(1f)
                .align(Alignment.CenterHorizontally),
        ) {
            when {
                note.type == "tasklist" -> TaskListEditor(
                    noteId = note.id,
                    tasks = state.selectedTasks,
                    editing = editing && !note.locked,
                    vm = vm,
                    localMode = state.localMode,
                    newTask = newTask,
                    onNewTask = { newTask = it },
                    initialFirstVisibleItemIndex = vm.taskScrollIndexFor(noteScrollKey),
                    onFirstVisibleItemChanged = { vm.saveTaskScrollIndex(noteScrollKey, it) },
                )
                note.type == "markdown" && !editing -> MarkdownPreviewView(
                    value = content,
                    theme = state.activeTheme,
                    serverRoot = serverRoot,
                    authHeader = authHeader,
                    userId = state.sharedWorkspace?.ownerId ?: state.session?.userId,
                    codeLineNumbers = state.codeBlockLineNumbers,
                    codeWordWrap = state.codeBlockWordWrap,
                    sharedWorkspace = state.sharedWorkspace?.workspace,
                    modifier = Modifier.fillMaxSize(),
                    scrollKey = note.id,
                    onExcalidrawLongPress = { index -> diagramMenuIndex = index },
                    onTableLongPress = openTableMenu,
                    onMermaidLongPress = { index, mermaidSource ->
                        mermaidMenu = MermaidSelection(index, mermaidSource)
                    },
                    onObjectTap = onMarkdownObjectTap,
                    onObjectLongPress = onMarkdownObjectLongPress,
                    onOverlayChanged = { webOverlayOpen = it },
                    controller = previewController,
                    initialScrollFraction = vm.scrollPositionFor(noteScrollKey),
                    onScrollFractionChanged = { vm.saveScrollPosition(noteScrollKey, it) },
                )
                note.type == "markdown" -> MarkdownEditorView(
                    value = content,
                    theme = state.activeTheme,
                    readOnly = !editing || note.locked,
                    serverRoot = serverRoot,
                    authHeader = authHeader,
                    userId = state.sharedWorkspace?.ownerId ?: state.session?.userId,
                    sharedWorkspace = state.sharedWorkspace?.workspace,
                    controller = editor,
                    onChanged = {
                        content = it
                        dirty = true
                    },
                    modifier = Modifier.fillMaxSize(),
                    onExcalidrawLongPress = { index -> diagramMenuIndex = index },
                    onTableLongPress = openTableMenu,
                    onMermaidLongPress = { index, mermaidSource ->
                        mermaidMenu = MermaidSelection(index, mermaidSource)
                    },
                    onObjectTap = onMarkdownObjectTap,
                    onObjectLongPress = onMarkdownObjectLongPress,
                    onOverlayChanged = { webOverlayOpen = it },
                    onBlockReference = { reference ->
                        clipboard.setText(AnnotatedString(reference))
                        AppToast.show(I18n.translate("Ссылка на блок скопирована"))
                    },
                    noteId = note.id,
                    noteTitle = title,
                    initialScrollFraction = vm.scrollPositionFor(noteScrollKey),
                    onScrollFractionChanged = { vm.saveScrollPosition(noteScrollKey, it) },
                )
                note.type == "note" -> RichEditorView(
                    value = content,
                    theme = state.activeTheme,
                    readOnly = !editing || note.locked,
                    serverRoot = serverRoot,
                    authHeader = authHeader,
                    userId = state.sharedWorkspace?.ownerId ?: state.session?.userId,
                    sharedWorkspace = state.sharedWorkspace?.workspace,
                    controller = editor,
                    onChanged = {
                        content = it
                        dirty = true
                    },
                    modifier = Modifier.fillMaxSize(),
                    onExcalidrawLongPress = { index -> diagramMenuIndex = index },
                    onTableLongPress = openTableMenu,
                    initialScrollFraction = vm.scrollPositionFor(noteScrollKey),
                    onScrollFractionChanged = { vm.saveScrollPosition(noteScrollKey, it) },
                )
                else -> UnsupportedNoteType(
                    noteType = note.type,
                    openInBrowser = if (state.localMode) null else state.session?.server?.let { server ->
                        {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(
                                        server.trimEnd('/') +
                                            "/index.php?workspace=" + Uri.encode(state.workspace.orEmpty()) +
                                            "&note=" + note.id,
                                    ),
                                ),
                            )
                        }
                    },
                )
            }
        }

        if (editing && (note.type == "note" || note.type == "markdown")) {
            FormattingBar(
                isMarkdown = note.type == "markdown",
                locked = note.locked,
                onAction = { editor.format(it) },
                onCodeBlock = { language -> editor.insertCodeBlock(language) },
                onInlineCode = { editor.insertInlineCode() },
                onTable = {
                    tableEditor = TableEditorTarget(
                        index = -1,
                        startLine = -1,
                        data = TableData(
                            rows = List(3) { List(2) { "" } },
                            alignments = List(2) { "" },
                        ),
                        isNew = true,
                    )
                },
                onAttach = { uploadLauncher.launch(arrayOf("*/*")) },
                onImage = { uploadLauncher.launch(arrayOf("image/*")) },
            )
        }
    }

    if (showTags) {
        AlertDialog(
            onDismissRequest = { showTags = false },
            title = { Text("Теги") },
            text = {
                OutlinedTextField(
                    value = tagDraft,
                    onValueChange = { tagDraft = it },
                    label = { Text("Через запятую") },
                    singleLine = false,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    tags = tagDraft.trim()
                    dirty = true
                    showTags = false
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { showTags = false }) { Text("Отмена") } },
        )
    }

    if (showMove) {
        AlertDialog(
            onDismissRequest = { showMove = false },
            title = { Text("Переместить в папку") },
            text = {
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    item {
                        DropdownMenuItem(
                            text = { Text("Без папки") },
                            leadingIcon = { Icon(Icons.Outlined.Folder, contentDescription = null) },
                            onClick = {
                                folderId = null
                                dirty = true
                                showMove = false
                            },
                        )
                    }
                    items(state.folders, key = { it.id }) { folder ->
                        DropdownMenuItem(
                            text = { Text(folder.path ?: folder.name) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = parseColor(folder.iconColor, palette.isDark) ?: palette.icon,
                                )
                            },
                            onClick = {
                                folderId = folder.id
                                dirty = true
                                showMove = false
                            },
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showMove = false }) { Text("Закрыть") } },
        )
    }

    if (confirmDelete) {
        AppConfirmDialog(
            title = "Удалить заметку?",
            text = "Заметка переместится в корзину. Её можно будет восстановить.",
            confirmText = "Удалить",
            danger = true,
            onConfirm = {
                confirmDelete = false
                vm.deleteNote(note.id)
            },
            onDismiss = { confirmDelete = false },
        )
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("Информация") },
            text = {
                Column {
                    InfoLine("ID", note.id.toString())
                    InfoLine("Тип", note.type)
                    InfoLine("Создана", DiaryDates.displayDateTime(note.created) ?: "—")
                    InfoLine("Изменена", DiaryDates.displayDateTime(note.updated) ?: "—")
                    InfoLine("Версия", note.version ?: "—")
                    InfoLine("Слов", words.toString())
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Закрыть") } },
        )
    }

    if (showShare) {
        PublicShareDialog(
            note = note,
            state = state,
            vm = vm,
            onDismiss = {
                showShare = false
                vm.clearShare()
            },
        )
    }

    if (showExcalidrawPicker) {
        AlertDialog(
            onDismissRequest = { showExcalidrawPicker = false },
            title = { Text("Выбери схему") },
            text = {
                Column {
                    excalidrawDiagrams.forEachIndexed { index, diagram ->
                        TextButton(
                            onClick = {
                                showExcalidrawPicker = false
                                openExcalidrawDiagram(diagram)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Схема ${index + 1}")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExcalidrawPicker = false }) { Text("Отмена") }
            },
        )
    }

    tableEditor?.let { target ->
        TableEditorDialog(
            initial = target.data,
            onDismiss = { tableEditor = null },
            onSave = { updated ->
                if (target.isNew) {
                    val table = if (note.type == "markdown") {
                        MarkdownTableTools.renderMarkdown(updated)
                    } else {
                        HtmlTableTools.render(updated)
                    }
                    if (table.isNotBlank()) {
                        if (note.type == "markdown") {
                            editor.insertText("\n" + table + "\n")
                        } else {
                            content = content.trimEnd() + "\n\n" + table + "\n"
                            dirty = true
                        }
                    }
                } else {
                    val newContent = when {
                        note.type == "markdown" && target.startLine >= 0 ->
                            MarkdownTableTools.replaceAt(content, target.startLine, target.index, updated)
                        else -> HtmlTableTools.replaceAt(content, target.index, updated)
                    }
                    if (newContent == null) {
                        AppToast.show("Не удалось изменить таблицу")
                    } else if (newContent != content) {
                        content = newContent
                        dirty = true
                        if (editing && note.type == "markdown") editor.setContent(newContent)
                    }
                }
                tableEditor = null
            },
            onDeleteTable = {
                tableEditor = null
                if (!target.isNew) deleteTableAt(target)
            },
            isNew = target.isNew,
        )
    }

    if (showConvert) {
        val target = if (note.type == "markdown") "html" else "markdown"
        AlertDialog(
            onDismissRequest = { showConvert = false },
            title = { Text(if (target == "markdown") "Конвертировать в Markdown?" else "Конвертировать в HTML?") },
            text = {
                Text(
                    "Сервер преобразует содержимое заметки в выбранный формат. " +
                        "Перед конвертацией стоит сохранить версию в истории изменений.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (dirty) {
                        vm.saveNote(note, title, content, tags, folderId) { ok ->
                            if (ok) {
                                showConvert = false
                                vm.convertNote(note, target)
                            }
                        }
                    } else {
                        showConvert = false
                        vm.convertNote(note, target)
                    }
                }) { Text("Конвертировать") }
            },
            dismissButton = { TextButton(onClick = { showConvert = false }) { Text("Отмена") } },
        )
    }

    if (showExport) {
        AlertDialog(
            onDismissRequest = { showExport = false },
            title = { Text("Экспорт заметки") },
            text = {
                Column {
                    Text(
                        "Файл будет скачан во временную папку и открыт через «Поделиться» Android.",
                        color = LocalPoznotePalette.current.textMuted,
                        fontSize = 12.sp,
                    )
                    listOf(
                        "html" to "HTML",
                        "markdown" to "Markdown",
                        "json" to "JSON",
                    ).forEach { (format, label) ->
                        TextButton(
                            onClick = {
                                showExport = false
                                val ext = if (format == "markdown") "md" else format
                                val file = File(
                                    context.cacheDir,
                                    "exports/note-${note.id}-${System.currentTimeMillis()}.$ext",
                                )
                                vm.exportNote(note.id, format, file) { exported ->
                                    if (exported != null) {
                                        shareExportFile(
                                            context,
                                            exported,
                                            if (format == "html") "text/html" else "text/plain",
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(label, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showExport = false }) { Text("Отмена") } },
        )
    }

    moveAttachment?.let { attachment ->
        AlertDialog(
            onDismissRequest = { moveAttachment = null },
            title = { Text("Переместить вложение") },
            text = {
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(state.notes.filter { it.id != note.id }, key = { it.id }) { target ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    moveAttachment = null
                                    vm.moveAttachment(note.id, attachment.id, target.id)
                                }
                                .padding(vertical = 8.dp),
                        ) {
                            Text(target.heading.ifBlank { "Без названия" }, color = LocalPoznotePalette.current.text, fontSize = 13.sp)
                            Text(
                                listOfNotNull(target.folder, target.workspace).joinToString(" · "),
                                color = LocalPoznotePalette.current.textSubtle,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { moveAttachment = null }) { Text("Отмена") } },
        )
    }

    if (showAppearance) {
        AppearanceDialog(
            note = note,
            onDismiss = { showAppearance = false },
            onSave = { icon, iconColor, color, titleColor, titleSize, contentWidth ->
                vm.updateNoteAppearance(note.id, icon, iconColor, color, titleColor, titleSize, contentWidth)
                showAppearance = false
            },
            onApplyTitleSizeAll = { size -> vm.applyTitleSizeToAll(size) },
        )
    }

    if (showReminder) {
        val existingReminder = state.selectedReminder?.reminderAt ?: note.reminderAt
        ReminderDialog(
            initialMillis = DiaryDates.parseReminderMillis(existingReminder)
                ?: (System.currentTimeMillis() + 60 * 60 * 1000L),
            hasExisting = !existingReminder.isNullOrBlank(),
            initialRecurrence = state.selectedReminder?.recurrence,
            initialEmail = state.selectedReminder?.emailEnabled == true,
            onDismiss = { showReminder = false },
            onSave = { millis, recurrence, email ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                vm.setNoteReminder(note.id, millis, title, recurrence, email)
                ReminderScheduler.schedule(context, note.id, title, millis, recurrence, reminderScope)
                showReminder = false
            },
            onRemove = {
                vm.removeNoteReminder(note.id)
                ReminderScheduler.cancel(context, note.id, reminderScope)
                showReminder = false
            },
        )
    }

    if (showAttachments) {
        ModalBottomSheet(
            onDismissRequest = { showAttachments = false },
            sheetState = sheetState,
        ) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Вложения", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    if (!sharedReadOnly) {
                        TextButton(onClick = { uploadLauncher.launch(arrayOf("*/*")) }) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Загрузить")
                        }
                    }
                }
                if (state.selectedAttachments.isEmpty()) {
                    Text(
                        "Файлов пока нет.",
                        color = palette.textMuted,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                } else {
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        items(state.selectedAttachments, key = { it.id }) { attachment ->
                            AttachmentRow(
                                noteId = note.id,
                                attachment = attachment,
                                vm = vm,
                                context = context,
                                background = noteBackground,
                                readOnly = sharedReadOnly,
                                onMove = { moveAttachment = attachment },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    val menuIndex = diagramMenuIndex
    if (menuIndex != null) {
        val diagram = excalidrawDiagrams.getOrNull(menuIndex)
        if (diagram == null) {
            LaunchedEffect(menuIndex) { diagramMenuIndex = null }
        } else {
            ModalBottomSheet(
                onDismissRequest = { diagramMenuIndex = null },
                sheetState = diagramSheetState,
                containerColor = palette.surface,
                contentColor = palette.text,
                scrimColor = Color.Black.copy(alpha = 0.45f),
                dragHandle = {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(palette.border),
                        )
                    }
                },
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 22.dp),
                ) {
                    Text("Схема Excalidraw", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    Text(
                        "Действия со схемой в этой заметке.",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                    )
                    if (!sharedReadOnly) {
                        DiagramActionRow(Icons.Outlined.Draw, "Редактировать схему", palette.text) {
                            diagramMenuIndex = null
                            openExcalidrawDiagram(diagram)
                        }
                    }
                    DiagramActionRow(Icons.AutoMirrored.Outlined.OpenInNew, "Открыть схему в..", palette.text) {
                        diagramMenuIndex = null
                        handleDiagramFile(diagram, download = false)
                    }
                    DiagramActionRow(Icons.Outlined.Download, "Скачать схему", palette.text) {
                        diagramMenuIndex = null
                        handleDiagramFile(diagram, download = true)
                    }
                    if (!sharedReadOnly) {
                        DiagramActionRow(Icons.Outlined.Delete, "Удалить схему", palette.danger) {
                            diagramMenuIndex = null
                            deleteDiagramAt(menuIndex)
                        }
                    }
                    TextButton(
                        onClick = { diagramMenuIndex = null },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    ) {
                        Text("Отмена", color = palette.textMuted)
                    }
                }
            }
        }
    }

    tableMenu?.let { target ->
        val rows = target.data.rows.size
        val columns = target.data.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        ModalBottomSheet(
            onDismissRequest = { tableMenu = null },
            sheetState = tableSheetState,
            containerColor = palette.surface,
            contentColor = palette.text,
            scrimColor = Color.Black.copy(alpha = 0.45f),
            dragHandle = {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(palette.border),
                    )
                }
            },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 22.dp),
            ) {
                Text("Таблица", style = MaterialTheme.typography.titleLarge, color = palette.text)
                Text(
                    "$rows × $columns",
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )
                if (!sharedReadOnly) {
                    DiagramActionRow(Icons.Outlined.GridOn, "Редактировать таблицу", palette.text) {
                        tableMenu = null
                        tableEditor = target
                    }
                }
                DiagramActionRow(Icons.AutoMirrored.Outlined.OpenInNew, "Открыть таблицу в..", palette.text) {
                    tableMenu = null
                    handleTableFile(target, download = false)
                }
                DiagramActionRow(Icons.Outlined.Download, "Скачать таблицу", palette.text) {
                    tableMenu = null
                    handleTableFile(target, download = true)
                }
                if (!sharedReadOnly) {
                    DiagramActionRow(Icons.Outlined.DeleteOutline, "Удалить таблицу", palette.danger) {
                        tableMenu = null
                        deleteTableAt(target)
                    }
                }
                TextButton(
                    onClick = { tableMenu = null },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                ) {
                    Text("Отмена", color = palette.textMuted)
                }
            }
        }
    }

    objectMenu?.let { target ->
        val heading = when (target.kind) {
            "image" -> "Изображение"
            "attachment" -> target.alt.ifBlank { target.title }.ifBlank { "Вложение" }
            "media" -> when (target.tag) {
                "audio" -> "Аудио"
                "video" -> "Видео"
                else -> "Встроенная страница"
            }
            "note" -> "Встроенная заметка"
            "tasklist" -> "Список задач"
            else -> "Объект"
        }
        val subtitle = when (target.kind) {
            "image" -> target.alt.ifBlank { "Открыть на весь экран" }
            "attachment" -> "Файл в этой заметке"
            "media" -> target.src
            "note" -> target.title.ifBlank { "Заметка в этой заметке" }
            "tasklist" -> target.title.ifBlank { "Список задач в этой заметке" }
            else -> ""
        }
        ModalBottomSheet(
            onDismissRequest = { objectMenu = null },
            sheetState = objectSheetState,
            containerColor = palette.surface,
            contentColor = palette.text,
            scrimColor = Color.Black.copy(alpha = 0.45f),
            dragHandle = {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(palette.border),
                    )
                }
            },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 22.dp),
            ) {
                Text(heading, style = MaterialTheme.typography.titleLarge, color = palette.text)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                    )
                } else {
                    Spacer(Modifier.height(10.dp))
                }
                when (target.kind) {
                    "image" -> {
                        DiagramActionRow(Icons.Outlined.OpenInFull, "Открыть", palette.text) {
                            objectMenu = null
                            imageViewer = target
                        }
                        val attachment = attachmentFrom(target.src, target.alt)
                        if (attachment != null) {
                            DiagramActionRow(Icons.Outlined.Download, "Скачать", palette.text) {
                                objectMenu = null
                                saveAttachment(attachment, target.src)
                            }
                        } else if (!target.src.startsWith("data:")) {
                            DiagramActionRow(Icons.AutoMirrored.Outlined.OpenInNew, "Открыть в браузере", palette.text) {
                                objectMenu = null
                                openUrl(target.src)
                            }
                        }
                        if (editing && !note.locked && !sharedReadOnly) {
                            DiagramActionRow(Icons.Outlined.Edit, "Заменить", palette.text) {
                                objectMenu = null
                                pendingImageReplace = target.src
                                replaceImageLauncher.launch(arrayOf("image/*"))
                            }
                            DiagramActionRow(Icons.Outlined.DeleteOutline, "Удалить", palette.danger) {
                                removeObject(target)
                            }
                        }
                    }
                    "attachment" -> {
                        val attachment = attachmentFrom(target.href, target.alt.ifBlank { target.title })
                        DiagramActionRow(Icons.AutoMirrored.Outlined.OpenInNew, "Открыть", palette.text) {
                            objectMenu = null
                            if (attachment != null) openAttachment(attachment, target.href) else openUrl(target.href)
                        }
                        if (attachment != null) {
                            DiagramActionRow(Icons.Outlined.Download, "Скачать", palette.text) {
                                objectMenu = null
                                saveAttachment(attachment, target.href)
                            }
                            DiagramActionRow(Icons.Outlined.Share, "Поделиться", palette.text) {
                                objectMenu = null
                                shareAttachment(attachment, target.href)
                            }
                        }
                        DiagramActionRow(Icons.Outlined.ContentCopy, "Скопировать ссылку", palette.text) {
                            objectMenu = null
                            copyLink(target.href)
                        }
                        if (editing && !note.locked && !sharedReadOnly) {
                            DiagramActionRow(Icons.Outlined.DeleteOutline, "Удалить из заметки", palette.danger) {
                                removeObject(target)
                            }
                        }
                    }
                    "media" -> {
                        DiagramActionRow(Icons.AutoMirrored.Outlined.OpenInNew, "Открыть в браузере", palette.text) {
                            objectMenu = null
                            openUrl(target.src)
                        }
                        val attachment = attachmentFrom(target.src, "")
                        if (attachment != null) {
                            DiagramActionRow(Icons.Outlined.Download, "Скачать", palette.text) {
                                objectMenu = null
                                saveAttachment(attachment, target.src)
                            }
                        }
                        if (editing && !note.locked && !sharedReadOnly) {
                            DiagramActionRow(Icons.Outlined.DeleteOutline, "Удалить", palette.danger) {
                                removeObject(target)
                            }
                        }
                    }
                    "note", "tasklist" -> {
                        DiagramActionRow(
                            if (target.kind == "note") Icons.AutoMirrored.Outlined.OpenInNew else Icons.Outlined.Checklist,
                            if (target.kind == "note") "Открыть заметку" else "Открыть список",
                            palette.text,
                        ) {
                            objectMenu = null
                            val id = target.id.toIntOrNull()
                                ?: state.notes.firstOrNull {
                                    it.heading.trim() == target.title.trim() && target.title.isNotBlank()
                                }?.id
                            if (id != null) openNoteById(id) else AppToast.show(I18n.translate("Заметка не найдена"))
                        }
                        if (editing && !note.locked && !sharedReadOnly) {
                            DiagramActionRow(Icons.Outlined.DeleteOutline, "Удалить вставку", palette.danger) {
                                removeObject(target)
                            }
                        }
                    }
                }
                TextButton(
                    onClick = { objectMenu = null },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                ) {
                    Text("Отмена", color = palette.textMuted)
                }
            }
        }
    }

    imageViewer?.let { target ->
        val model = remember(target.src) { ownImageModel(target.src) }
        FullScreenImageDialog(
            model = model,
            authHeader = if (!state.localMode && absoluteUrl(target.src).startsWith(serverRoot)) authHeader else null,
            userId = if (!state.localMode && absoluteUrl(target.src).startsWith(serverRoot)) {
                state.sharedWorkspace?.ownerId ?: state.session?.userId
            } else {
                null
            },
            onClose = { imageViewer = null },
        )
    }

    mermaidMenu?.let { selection ->
        ModalBottomSheet(
            onDismissRequest = { mermaidMenu = null },
            sheetState = diagramSheetState,
            containerColor = palette.surface,
            contentColor = palette.text,
            scrimColor = Color.Black.copy(alpha = 0.45f),
            dragHandle = {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(palette.border),
                    )
                }
            },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 22.dp),
            ) {
                Text("Схема Mermaid", style = MaterialTheme.typography.titleLarge, color = palette.text)
                Text(
                    "Действия со схемой в этой заметке.",
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )
                DiagramActionRow(Icons.Outlined.OpenInFull, "Увеличить", palette.text) {
                    mermaidMenu = null
                    (if (editing) editor else previewController).eval(
                        "window.openMermaidViewer(${JSONObject.quote(selection.source)})",
                    )
                }
                if (!sharedReadOnly) {
                    DiagramActionRow(Icons.Outlined.Edit, "Редактировать исходник", palette.text) {
                        mermaidDraft = selection.source
                        mermaidMenu = null
                        mermaidEditor = selection
                    }
                }
                TextButton(
                    onClick = { mermaidMenu = null },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                ) {
                    Text("Отмена", color = palette.textMuted)
                }
            }
        }
    }

    mermaidEditor?.let { selection ->
        AlertDialog(
            onDismissRequest = { mermaidEditor = null },
            title = { Text("Исходник Mermaid") },
            text = {
                OutlinedTextField(
                    value = mermaidDraft,
                    onValueChange = { mermaidDraft = it },
                    label = { Text("Код Mermaid") },
                    minLines = 8,
                    maxLines = 16,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updated = MermaidParser.replaceAt(content, selection.index, mermaidDraft)
                        if (updated != content) {
                            content = updated
                            dirty = true
                            if (editing && note.type == "markdown") editor.setContent(updated)
                        }
                        mermaidEditor = null
                    },
                    enabled = mermaidDraft.isNotBlank(),
                ) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { mermaidEditor = null }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun FullScreenImageDialog(
    model: Any,
    authHeader: String?,
    userId: Int?,
    onClose: () -> Unit,
) {
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (scale * zoomChange).coerceIn(1f, 6f)
        scale = next
        offset = if (next > 1f) offset + panChange else Offset.Zero
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler { onClose() }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val request = ImageRequest.Builder(LocalContext.current)
                .data(model)
                .apply {
                    if (authHeader != null) {
                        addHeader("Authorization", authHeader)
                        userId?.let { addHeader("X-User-ID", it.toString()) }
                    }
                }
                .build()
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    )
                    .transformable(transformState),
            )
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(12.dp),
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = I18n.translate("Назад"),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagramActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = color, fontSize = 16.sp)
    }
}

@Composable
private fun ReminderDialog(
    initialMillis: Long,
    hasExisting: Boolean,
    initialRecurrence: String? = null,
    initialEmail: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (Long, String?, Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    var millis by remember { mutableStateOf(initialMillis) }
    var recurrence by remember { mutableStateOf(initialRecurrence) }
    var email by remember { mutableStateOf(initialEmail) }
    var repeatMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val palette = LocalPoznotePalette.current
    val calendar = Calendar.getInstance().apply { timeInMillis = millis }
    val repeatLabel = when (recurrence) {
        null, "" -> "Не повторять"
        "1h" -> "Каждый час"
        "1d" -> "Каждый день"
        "1w" -> "Каждую неделю"
        "1m" -> "Каждый месяц"
        "1y" -> "Каждый год"
        else -> recurrence
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (hasExisting) "Изменить напоминание" else "Напоминание") },
        text = {
            Column {
                Text(
                    I18n.tr("Когда: {0}", DiaryDates.formatReminderTime(millis)),
                    color = LocalPoznotePalette.current.text,
                )
                Spacer(Modifier.height(8.dp))
                Row {
                    TextButton(onClick = {
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                val next = Calendar.getInstance().apply {
                                    timeInMillis = millis
                                    set(Calendar.YEAR, year)
                                    set(Calendar.MONTH, month)
                                    set(Calendar.DAY_OF_MONTH, day)
                                }
                                millis = next.timeInMillis
                            },
                            calendar.get(Calendar.YEAR),
                            calendar.get(Calendar.MONTH),
                            calendar.get(Calendar.DAY_OF_MONTH),
                        ).show()
                    }) { Text("Дата") }
                    TextButton(onClick = {
                        TimePickerDialog(
                            context,
                            { _, hour, minute ->
                                val next = Calendar.getInstance().apply {
                                    timeInMillis = millis
                                    set(Calendar.HOUR_OF_DAY, hour)
                                    set(Calendar.MINUTE, minute)
                                    set(Calendar.SECOND, 0)
                                }
                                millis = next.timeInMillis
                            },
                            calendar.get(Calendar.HOUR_OF_DAY),
                            calendar.get(Calendar.MINUTE),
                            android.text.format.DateFormat.is24HourFormat(context),
                        ).show()
                    }) { Text("Время") }
                }
                Box {
                    TextButton(onClick = { repeatMenu = true }) {
                        Text(I18n.tr("Повтор: {0}", repeatLabel))
                    }
                    AppDropdownMenu(expanded = repeatMenu, onDismissRequest = { repeatMenu = false }) {
                        listOf(
                            null to "Не повторять",
                            "1h" to "Каждый час",
                            "1d" to "Каждый день",
                            "1w" to "Каждую неделю",
                            "1m" to "Каждый месяц",
                            "1y" to "Каждый год",
                        ).forEach { (value, label) ->
                            val isSelected = recurrence == value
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
                                    recurrence = value
                                    repeatMenu = false
                                },
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = email, onCheckedChange = { email = it })
                    Text("Также отправить email", color = LocalPoznotePalette.current.text, fontSize = 13.sp)
                }
                if (hasExisting) {
                    TextButton(onClick = onRemove) {
                        Text("Удалить напоминание", color = LocalPoznotePalette.current.danger)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(millis, recurrence, email) }) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

@Composable
private fun UnsupportedNoteType(
    noteType: String,
    openInBrowser: (() -> Unit)?,
) {
    val palette = LocalPoznotePalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.Info,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(38.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Этот тип заметки пока не поддерживается приложением.",
            color = palette.text,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Сервер прислал новый тип заметки. Обновите приложение или откройте её в веб-версии Poznote.",
            color = palette.textMuted,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
        )
        if (noteType.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                noteType,
                color = palette.textSubtle,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }
        if (openInBrowser != null) {
            Spacer(Modifier.height(14.dp))
            TextButton(onClick = openInBrowser) {
                Text("Открыть в браузере")
            }
        }
    }
}

@Composable
private fun FormattingBar(
    isMarkdown: Boolean,
    locked: Boolean,
    onAction: (String) -> Unit,
    onCodeBlock: (String?) -> Unit,
    onInlineCode: () -> Unit,
    onTable: () -> Unit,
    onAttach: () -> Unit,
    onImage: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    var codeMenu by remember { mutableStateOf(false) }
    var listMenu by remember { mutableStateOf(false) }
    var customLanguage by remember { mutableStateOf(false) }
    var customLanguageText by remember { mutableStateOf("") }
    Surface(color = palette.surfaceAlt) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val actions = if (isMarkdown) {
                listOf(
                    Icons.Outlined.FormatBold to "bold",
                    Icons.Outlined.FormatItalic to "italic",
                    Icons.Outlined.FormatStrikethrough to "strikethrough",
                    Icons.Outlined.LooksOne to "h1",
                    Icons.Outlined.LooksTwo to "h2",
                    Icons.Outlined.FormatQuote to "quote",
                    Icons.Outlined.Link to "link",
                    Icons.Outlined.Bookmark to "block-reference",
                )
            } else {
                listOf(
                    Icons.Outlined.FormatBold to "bold",
                    Icons.Outlined.FormatItalic to "italic",
                    Icons.Outlined.FormatUnderlined to "underline",
                    Icons.Outlined.FormatStrikethrough to "strikethrough",
                    Icons.Outlined.LooksOne to "h1",
                    Icons.Outlined.LooksTwo to "h2",
                    Icons.AutoMirrored.Outlined.FormatListBulleted to "list",
                    Icons.Outlined.FormatListNumbered to "ordered-list",
                    Icons.Outlined.Checklist to "checklist",
                    Icons.Outlined.FormatQuote to "quote",
                    Icons.Outlined.Link to "link",
                    Icons.Outlined.FormatColorText to "color",
                    Icons.Outlined.Highlight to "highlight",
                )
            }
            actions.forEach { (icon, action) ->
                ToolbarIcon(
                    icon = icon,
                    label = toolbarLabel(action),
                    enabled = !locked,
                    onClick = { onAction(action) },
                )
            }
            if (isMarkdown) {
                Box {
                    ToolbarIcon(
                        icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                        label = "Списки",
                        enabled = !locked,
                        onClick = { listMenu = true },
                    )
                    AppDropdownMenu(expanded = listMenu, onDismissRequest = { listMenu = false }) {
                        listOf(
                            Triple(Icons.AutoMirrored.Outlined.FormatListBulleted, "Маркированный список", "list"),
                            Triple(Icons.Outlined.FormatListNumbered, "Нумерованный список", "ordered-list"),
                            Triple(Icons.Outlined.FormatListNumbered, "Список буквами", "lettered-list"),
                            Triple(Icons.Outlined.FormatListNumbered, "Римские цифры", "roman-list"),
                            Triple(Icons.Outlined.Checklist, "Чек-лист", "checklist"),
                        ).forEach { (icon, title, action) ->
                            DropdownMenuItem(
                                text = { Text(title) },
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, tint = palette.textSecondary)
                                },
                                onClick = {
                                    listMenu = false
                                    onAction(action)
                                },
                            )
                        }
                    }
                }
            }
            Box {
                ToolbarIcon(
                    icon = Icons.Outlined.Code,
                    label = "Блок кода",
                    enabled = !locked,
                    onClick = { codeMenu = true },
                )
                AppDropdownMenu(expanded = codeMenu, onDismissRequest = { codeMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Встроенный код") },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Terminal,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            codeMenu = false
                            onInlineCode()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Обычный блок") },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Description,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            codeMenu = false
                            onCodeBlock(null)
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text("Блок кода")
                                Text(
                                    "Без автоматической подсветки, но части блока можно выделять маркером, делать жирными, раскрашивать…",
                                    color = palette.textSubtle,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Code,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            codeMenu = false
                            onCodeBlock("code")
                        },
                    )
                    HorizontalDivider()
                    Text(
                        "Языки блоков",
                        color = palette.textSubtle,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                    )
                    codeLanguages.forEach { language ->
                        DropdownMenuItem(
                            text = { Text(language.label) },
                            leadingIcon = {
                                val iconModifier = Modifier.size(20.dp)
                                val tint = palette.textSecondary
                                when {
                                    language.iconRes != null -> Icon(
                                        painterResource(language.iconRes),
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = iconModifier,
                                    )
                                    language.icon != null -> Icon(
                                        language.icon,
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = iconModifier,
                                    )
                                }
                            },
                            onClick = {
                                codeMenu = false
                                onCodeBlock(language.value)
                            },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Свой вариант…") },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            codeMenu = false
                            customLanguageText = ""
                            customLanguage = true
                        },
                    )
                }
            }
            if (isMarkdown) {
                ToolbarIcon(
                    icon = Icons.Outlined.GridOn,
                    label = "Таблица",
                    enabled = !locked,
                    onClick = onTable,
                )
            }
            ToolbarIcon(
                icon = Icons.Outlined.Image,
                label = "Картинка",
                enabled = !locked,
                onClick = onImage,
            )
            ToolbarIcon(
                icon = Icons.Outlined.AttachFile,
                label = "Файл",
                enabled = !locked,
                onClick = onAttach,
            )
        }
    }
    if (customLanguage) {
        AlertDialog(
            onDismissRequest = { customLanguage = false },
            title = { Text("Язык кода") },
            text = {
                OutlinedTextField(
                    value = customLanguageText,
                    onValueChange = { customLanguageText = it },
                    label = { Text("Название") },
                    placeholder = { Text("cpp") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val language = customLanguageText.trim().ifBlank { null }
                        customLanguage = false
                        onCodeBlock(language)
                    },
                ) { Text("Вставить") }
            },
            dismissButton = {
                TextButton(onClick = { customLanguage = false }) { Text("Отмена") }
            },
        )
    }
}

private data class CodeLanguageChoice(
    val label: String,
    val value: String,
    val iconRes: Int? = null,
    val icon: ImageVector? = null,
)

private val codeLanguages = listOf(
    CodeLanguageChoice("Bash", "bash", R.drawable.ic_code_bash),
    CodeLanguageChoice("C#", "csharp", R.drawable.ic_code_csharp),
    CodeLanguageChoice("C++", "cpp", R.drawable.ic_code_cpp),
    CodeLanguageChoice("CSS", "css", R.drawable.ic_code_css),
    CodeLanguageChoice("Go", "go", R.drawable.ic_code_go),
    CodeLanguageChoice("HTML", "html", R.drawable.ic_code_html),
    CodeLanguageChoice("Java", "java", R.drawable.ic_code_java),
    CodeLanguageChoice("JavaScript", "javascript", R.drawable.ic_code_javascript),
    CodeLanguageChoice("JSON", "json", R.drawable.ic_code_json),
    CodeLanguageChoice("Markdown", "markdown", R.drawable.ic_code_markdown),
    CodeLanguageChoice("PHP", "php", R.drawable.ic_code_php),
    CodeLanguageChoice("PowerShell", "powershell", R.drawable.ic_code_powershell),
    CodeLanguageChoice("Python", "python", R.drawable.ic_code_python),
    CodeLanguageChoice("Ruby", "ruby", R.drawable.ic_code_ruby),
    CodeLanguageChoice("Rust", "rust", R.drawable.ic_code_rust),
    CodeLanguageChoice("SQL", "sql", icon = Icons.Outlined.Storage),
    CodeLanguageChoice("Terraform", "terraform", R.drawable.ic_code_terraform),
    CodeLanguageChoice("TOML", "toml", icon = Icons.Outlined.Settings),
    CodeLanguageChoice("TypeScript", "typescript", R.drawable.ic_code_typescript),
    CodeLanguageChoice("XML", "xml", icon = Icons.Outlined.Code),
    CodeLanguageChoice("YAML", "yaml", R.drawable.ic_code_yaml),
)

private fun toolbarLabel(action: String): String = when (action) {
    "bold" -> "Жирный"
    "italic" -> "Курсив"
    "underline" -> "Подчёркнутый"
    "strikethrough" -> "Зачёркнутый"
    "h1" -> "Заголовок 1"
    "h2" -> "Заголовок 2"
    "list" -> "Список"
    "ordered-list" -> "Нумерованный список"
    "lettered-list" -> "Список буквами"
    "roman-list" -> "Римские цифры"
    "checklist" -> "Чек-лист"
    "quote" -> "Цитата"
    "link" -> "Ссылка"
    "block-reference" -> "Ссылка на блок"
    "color" -> "Цвет текста"
    "highlight" -> "Выделение"
    else -> action
}

@Composable
private fun ToolbarIcon(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(40.dp),
    ) {
        Icon(
            icon,
            contentDescription = I18n.translate(label),
            tint = if (enabled) palette.textSecondary else palette.textSubtle,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun TaskListEditor(
    noteId: Int,
    tasks: List<TaskItem>,
    editing: Boolean,
    vm: AppViewModel,
    localMode: Boolean,
    newTask: String,
    onNewTask: (String) -> Unit,
    initialFirstVisibleItemIndex: Int,
    onFirstVisibleItemChanged: (Int) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val done = tasks.count { it.completed }
    val total = tasks.size
    val listState = remember(noteId) { LazyListState(initialFirstVisibleItemIndex) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { onFirstVisibleItemChanged(it) }
    }
    Column(Modifier.fillMaxSize()) {
        if (total > 0) {
            Row(
                Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LinearProgressIndicator(
                    progress = { done.toFloat() / total },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = palette.accent,
                    trackColor = palette.surfaceSunken,
                )
                Spacer(Modifier.width(10.dp))
                Text("$done / $total", color = palette.textMuted, fontSize = 11.sp)
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(tasks, key = { it.idText }) { task ->
                TaskEditRow(noteId, task, vm, editing, localMode)
            }
            if (tasks.isEmpty()) {
                item {
                    Text(
                        "Список пуст. Добавь первый пункт.",
                        color = palette.textMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        }
        if (editing) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = newTask,
                    onValueChange = onNewTask,
                    placeholder = { Text("Новый пункт…") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(7.dp))
                IconButton(
                    onClick = {
                        if (newTask.isNotBlank()) {
                            vm.addTask(noteId, newTask)
                            onNewTask("")
                        }
                    },
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = I18n.translate("Добавить"), tint = palette.accent)
                }
            }
        }
    }
}

@Composable
private fun TaskEditRow(noteId: Int, task: TaskItem, vm: AppViewModel, editing: Boolean, localMode: Boolean) {
    val palette = LocalPoznotePalette.current
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var showDue by remember { mutableStateOf(false) }
    var showReminder by remember { mutableStateOf(false) }
    var editingText by remember { mutableStateOf(false) }
    var textDraft by remember(task.text) { mutableStateOf(task.text) }
    var newSubtask by remember { mutableStateOf("") }
    val priorityColor = when (task.priority) {
        "high" -> palette.danger
        "medium" -> NoteColors.color("orange", palette.isDark) ?: palette.warning
        "low" -> palette.success
        else -> palette.textSubtle
    }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = task.completed,
                onCheckedChange = { vm.toggleTask(noteId, task) },
                enabled = editing,
                modifier = Modifier.size(38.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    task.text,
                    color = if (task.completed) palette.textSubtle else palette.text,
                    fontSize = 14.sp,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    modifier = Modifier.clickable(enabled = editing) {
                        textDraft = task.text
                        editingText = true
                    },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!task.dueAt.isNullOrBlank()) {
                        Text(
                            task.dueAt,
                            color = palette.textSubtle,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .clickable(enabled = editing) { showDue = true }
                                .padding(end = 8.dp),
                        )
                    } else if (editing) {
                        Text(
                            "Срок",
                            color = palette.textSubtle,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .clickable { showDue = true }
                                .padding(end = 8.dp),
                        )
                    }
                    if (task.dueReminder) {
                        Text("напоминание", color = palette.accent, fontSize = 10.sp)
                    }
                    if (task.subtasks.isNotEmpty()) {
                        Text(
                            " · ${task.subtasks.count { it.completed }}/${task.subtasks.size}",
                            color = palette.textSubtle,
                            fontSize = 10.sp,
                        )
                    }
                }
            }
            if (task.subtasks.isNotEmpty() || editing) {
                IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(32.dp)) {
                    Text(if (expanded) "▾" else "▸", color = palette.textMuted, fontSize = 14.sp)
                }
            }
            IconButton(
                onClick = {
                    if (editing) {
                        val next = when (task.priority) {
                            "high" -> "medium"
                            "medium" -> "low"
                            "low" -> "none"
                            else -> "high"
                        }
                        vm.setTaskPriority(noteId, task, next)
                    }
                },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.Outlined.Flag,
                    contentDescription = I18n.translate("Приоритет"),
                    tint = priorityColor,
                    modifier = Modifier.size(17.dp),
                )
            }
            if (editing) {
                IconButton(onClick = { showReminder = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.Notifications, contentDescription = I18n.translate("Напоминание задачи"), tint = palette.textSubtle, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = { vm.deleteTask(noteId, task) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = I18n.translate("Удалить"), tint = palette.textSubtle, modifier = Modifier.size(17.dp))
                }
            }
        }

        if (expanded) {
            task.subtasks.forEach { subtask ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 38.dp, top = 1.dp, bottom = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = subtask.completed,
                        onCheckedChange = { vm.toggleSubtask(noteId, task, subtask) },
                        enabled = editing,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        subtask.text,
                        color = if (subtask.completed) palette.textSubtle else palette.textSecondary,
                        fontSize = 12.sp,
                        textDecoration = if (subtask.completed) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.weight(1f),
                    )
                    if (editing) {
                        IconButton(onClick = { vm.deleteSubtask(noteId, task, subtask) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Outlined.Close, contentDescription = I18n.translate("Удалить подзадачу"), tint = palette.textSubtle, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
            if (editing) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 38.dp, top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newSubtask,
                        onValueChange = { newSubtask = it },
                        placeholder = { Text("Подзадача…", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        if (newSubtask.isNotBlank()) {
                            vm.addSubtask(noteId, task, newSubtask)
                            newSubtask = ""
                        }
                    }) {
                        Icon(Icons.Outlined.Add, contentDescription = I18n.translate("Добавить подзадачу"), tint = palette.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    if (showDue) {
        val cal = Calendar.getInstance().apply {
            DiaryDates.parseReminderMillis(task.dueAt)?.let { timeInMillis = it }
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val value = String.format("%04d-%02d-%02d", year, month + 1, day)
                showDue = false
                vm.setTaskDue(noteId, task, value)
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH),
        ).apply {
            setOnCancelListener { showDue = false }
            setButton(android.content.DialogInterface.BUTTON_NEUTRAL, "Без срока") { _, _ ->
                showDue = false
                vm.setTaskDue(noteId, task, null)
            }
        }.show()
    }

    if (showReminder) {
        ReminderDialog(
            initialMillis = DiaryDates.parseReminderMillis(task.dueAt)
                ?: (System.currentTimeMillis() + 60 * 60 * 1000L),
            hasExisting = task.dueReminder,
            initialRecurrence = task.dueRecurrence,
            initialEmail = false,
            onDismiss = { showReminder = false },
            onSave = { millis, recurrence, email ->
                vm.setTaskReminder(noteId, task, millis, task.text, recurrence, email)
                ReminderScheduler.scheduleTask(
                    context,
                    noteId,
                    task.idText,
                    task.text,
                    millis,
                    recurrence,
                    if (localMode) ReminderScheduler.LOCAL_SCOPE else ReminderScheduler.SERVER_SCOPE,
                )
                showReminder = false
            },
            onRemove = {
                vm.removeTaskReminder(noteId, task)
                ReminderScheduler.cancelTask(
                    context,
                    noteId,
                    task.idText,
                    if (localMode) ReminderScheduler.LOCAL_SCOPE else ReminderScheduler.SERVER_SCOPE,
                )
                showReminder = false
            },
        )
    }

    if (editingText) {
        AlertDialog(
            onDismissRequest = { editingText = false },
            title = { Text("Текст задачи") },
            text = {
                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { textDraft = it },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        editingText = false
                        vm.setTaskText(noteId, task, textDraft)
                    },
                    enabled = textDraft.isNotBlank(),
                ) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { editingText = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun AttachmentRow(
    noteId: Int,
    attachment: Attachment,
    vm: AppViewModel,
    context: Context,
    background: Int,
    readOnly: Boolean,
    onMove: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val scope = rememberCoroutineScope()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (attachment.isImage) Icons.Outlined.Image else if ((attachment.fileType ?: "").contains("pdf")) Icons.Outlined.PictureAsPdf else Icons.Outlined.Description,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(attachment.displayName, color = palette.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${attachment.fileSize / 1024} КБ", color = palette.textSubtle, fontSize = 10.sp)
        }
        IconButton(onClick = {
            vm.downloadAttachment(noteId, attachment) { file ->
                if (file == null) return@downloadAttachment
                scope.launch {
                    val target = if (AttachmentFiles.isSvg(attachment)) {
                        AttachmentFiles.rasterizeSvg(context, file, background)
                    } else {
                        file
                    }
                    val opened = target != null &&
                        openAttachment(context, target, AttachmentFiles.downloadMime(attachment))
                    if (!opened) {
                        AppToast.show(I18n.translate("Не удалось открыть файл"))
                    }
                }
            }
        }) {
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = I18n.translate("Открыть"), tint = palette.textMuted)
        }
        if (!readOnly) {
            IconButton(onClick = onMove) {
                Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = I18n.translate("Переместить"), tint = palette.textMuted)
            }
        }
        IconButton(onClick = {
            vm.downloadAttachment(noteId, attachment) { file ->
                if (file == null) return@downloadAttachment
                scope.launch {
                    val target = if (AttachmentFiles.isSvg(attachment)) {
                        AttachmentFiles.rasterizeSvg(context, file, background)
                    } else {
                        file
                    }
                    val saved = target?.let {
                        AttachmentFiles.saveToDownloads(
                            context = context,
                            source = it,
                            displayName = AttachmentFiles.downloadName(attachment),
                            mime = AttachmentFiles.downloadMime(attachment),
                        )
                    }
                    AppToast.show(I18n.translate(if (saved != null) "Скачано в Загрузки" else "Не удалось сохранить файл"))
                }
            }
        }) {
            Icon(Icons.Outlined.Download, contentDescription = I18n.translate("Скачать"), tint = palette.textMuted)
        }
        if (!readOnly) {
            IconButton(onClick = { vm.deleteAttachment(noteId, attachment.id) }) {
                Icon(Icons.Outlined.Delete, contentDescription = I18n.translate("Удалить"), tint = palette.danger)
            }
        }
    }
}

private fun openAttachment(context: Context, file: File, mime: String): Boolean = runCatching {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, I18n.translate("Открыть")))
}.isSuccess

@Composable
private fun InfoLine(label: String, value: String) {
    val palette = LocalPoznotePalette.current
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(label, color = palette.textMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(value, color = palette.text, fontSize = 12.sp)
    }
}

private fun noteTypeIcon(note: Note) = when (note.type) {
    "markdown" -> Icons.Outlined.Description
    "tasklist" -> Icons.Outlined.Checklist
    else -> Icons.Outlined.Description
}

private fun shareExportFile(context: Context, file: File, mime: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Сохранить или поделиться"))
    }
}

private fun copyUriToCache(context: Context, uri: Uri): Pair<File, String>? {
    return runCatching {
        var name = "file"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) name = cursor.getString(index) ?: name
        }
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        val file = File(context.cacheDir, "uploads/${System.currentTimeMillis()}_${name.replace(Regex("[^A-Za-z0-9._-]"), "_")}")
        file.parentFile?.mkdirs()
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        file to mime
    }.getOrNull()
}

private fun shareNote(context: Context, note: Note, title: String, content: String) {
    val text = if (note.type == "markdown") content else stripHtml(content)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, "$title\n\n$text")
    }
    context.startActivity(Intent.createChooser(intent, "Поделиться заметкой"))
}

private fun stripHtml(html: String): String =
    html.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace(Regex("&nbsp;"), " ")
        .replace(Regex("&amp;"), "&")
        .replace(Regex("&lt;"), "<")
        .replace(Regex("&gt;"), ">")
        .trim()

private val excalidrawContainerBlock = Regex(
    """(?is)<div\b[^>]*class\s*=\s*["'][^"']*excalidraw-container[^"']*["'][^>]*>.*?</div>""",
)

private fun wordCount(content: String): Int {
    if (content.isBlank()) return 0
    val withoutDiagrams = content.replace(excalidrawContainerBlock, " ")
    val plain = stripHtml(withoutDiagrams).replace(Regex("[#*_`>\\[\\]()!~-]"), " ")
    return plain.split(Regex("\\s+")).count { it.isNotBlank() }
}
