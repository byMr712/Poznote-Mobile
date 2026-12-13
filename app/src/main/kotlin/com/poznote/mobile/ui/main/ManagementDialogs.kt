package com.poznote.mobile.ui.main

import com.poznote.mobile.ui.AppToast

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import com.poznote.mobile.ui.components.AppPrimaryButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.data.Folder
import com.poznote.mobile.data.NoteSummary
import com.poznote.mobile.data.ShareState
import com.poznote.mobile.data.Workspace
import com.poznote.mobile.ui.components.AppShareLabel
import com.poznote.mobile.ui.components.AppShareSwitchRow
import com.poznote.mobile.ui.components.AppShareTextField
import com.poznote.mobile.ui.absoluteShareUrl
import com.poznote.mobile.ui.noteIconChoices
import com.poznote.mobile.ui.notePaletteColors
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import com.poznote.mobile.ui.theme.selectionChipColors
import com.poznote.mobile.ui.theme.selectionChipElevation
import com.poznote.mobile.ui.theme.NoteColors
import com.poznote.mobile.util.MIN_SHARE_PASSWORD_LENGTH
import com.poznote.mobile.util.isSharePasswordTooShort

@Composable
fun ManagementTextDialog(
    title: String,
    label: String,
    initial: String = "",
    confirmText: String = "Сохранить",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(value.trim()) },
                enabled = value.isNotBlank(),
            ) { Text(confirmText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
fun PaletteColorDialog(
    title: String,
    onDismiss: () -> Unit,
    onPick: (String?) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                val rows = notePaletteColors.chunked(5)
                rows.forEach { row ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { color ->
                            Box(
                                Modifier
                                    .size(34.dp)
                                    .background(NoteColors.color(color.id, palette.isDark) ?: palette.accent, CircleShape)
                                    .clickable { onPick(color.hex) },
                            )
                        }
                    }
                }
                TextButton(
                    onClick = { onPick(null) },
                    modifier = Modifier.padding(top = 6.dp),
                ) { Text("Без цвета", color = palette.textMuted) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
    )
}

@Composable
fun FolderMoveDialog(
    folder: Folder,
    folders: List<Folder>,
    workspaces: List<Workspace>,
    currentWorkspace: String?,
    onDismiss: () -> Unit,
    onMove: (Int?, String?) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val forbidden = remember(folder.id, folders) {
        val result = mutableSetOf<Int>()
        fun walk(id: Int) {
            folders.filter { it.parentId == id }.forEach { child ->
                if (result.add(child.id)) walk(child.id)
            }
        }
        walk(folder.id)
        result
    }
    val candidates = folders.filter { it.id != folder.id && it.id !in forbidden }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Переместить папку") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                item {
                    Text("Внутри «${currentWorkspace ?: ""}»", color = palette.textMuted, fontSize = 11.sp)
                }
                item {
                    MoveTargetRow("Корень пространства", 0, onClick = { onMove(null, currentWorkspace) })
                }
                items(candidates, key = { it.id }) { target ->
                    MoveTargetRow(
                        target.path ?: target.name,
                        0,
                        onClick = { onMove(target.id, currentWorkspace) },
                    )
                }
                if (workspaces.size > 1) {
                    item {
                        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = palette.borderLight)
                        Text("В другое пространство", color = palette.textMuted, fontSize = 11.sp)
                    }
                    items(workspaces.filter { it.name != currentWorkspace }, key = { "ws-${it.name}" }) { workspace ->
                        MoveTargetRow(workspace.name, 0, onClick = { onMove(null, workspace.name) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun MoveTargetRow(label: String, depth: Int, onClick: () -> Unit) {
    val palette = LocalPoznotePalette.current
    Text(
        label,
        color = palette.text,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = (8 + depth * 14).dp, top = 9.dp, bottom = 9.dp),
    )
}

@Composable
fun WorkspaceCreateDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, tags: String, color: String?) -> Unit,
) {
    WorkspaceFormDialog(
        title = "Новое пространство",
        initialName = "",
        initialTags = "",
        initialColor = null,
        onDismiss = onDismiss,
        onSave = { name, tags, color -> onCreate(name, tags, color) },
    )
}

@Composable
fun WorkspaceEditDialog(
    workspace: Workspace,
    permanentDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (newName: String, tags: String, color: String?) -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    WorkspaceFormDialog(
        title = "Пространство",
        initialName = workspace.name,
        initialTags = workspace.tags.joinToString(", "),
        initialColor = workspace.color,
        onDismiss = onDismiss,
        onSave = { name, tags, color -> onSave(name, tags, color) },
        extraAction = {
            TextButton(onClick = { confirmDelete = true }) {
                Text("Удалить пространство", color = LocalPoznotePalette.current.danger)
            }
        },
    )
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(if (permanentDelete) "Удалить пространство навсегда?" else "Удалить пространство?") },
            text = {
                Text(
                    if (permanentDelete) {
                        "Пространство «${workspace.name}» и всё его содержимое — заметки, папки, вложения, публичные ссылки и доступы — будут удалены безвозвратно. Это действие нельзя отменить."
                    } else {
                        "Папки пространства «${workspace.name}» будут удалены. Заметки не пропадут: сервер перенесёт их в другое пространство."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text("Удалить", color = LocalPoznotePalette.current.danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun WorkspaceFormDialog(
    title: String,
    initialName: String,
    initialTags: String,
    initialColor: String?,
    onDismiss: () -> Unit,
    onSave: (name: String, tags: String, color: String?) -> Unit,
    extraAction: (@Composable () -> Unit)? = null,
) {
    val palette = LocalPoznotePalette.current
    var name by remember { mutableStateOf(initialName) }
    var tags by remember { mutableStateOf(initialTags) }
    var color by remember { mutableStateOf(initialColor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("Теги через запятую") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text("Цвет", color = palette.textMuted, fontSize = 11.sp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    notePaletteColors.take(10).forEach { item ->
                        val swatch = NoteColors.color(item.id, palette.isDark) ?: palette.accent
                        val selected = NoteColors.id(color) == item.id
                        Box(
                            Modifier
                                .size(28.dp)
                                .background(swatch, CircleShape)
                                .border(2.dp, if (selected) palette.accent else Color.Transparent, CircleShape)
                                .clickable { color = item.hex },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Text("✓", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                TextButton(onClick = { color = null }, modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        "Без цвета",
                        color = if (color == null) palette.accent else palette.textMuted,
                        fontWeight = if (color == null) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
                if (extraAction != null) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = palette.borderLight)
                    extraAction()
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim(), tags.trim(), color) },
                enabled = name.isNotBlank(),
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
fun TemplatesDialog(
    templates: List<NoteSummary>,
    loading: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onPick: (NoteSummary) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Из шаблона") },
        text = {
            if (loading) {
                Box(Modifier.fillMaxWidth().height(90.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp)
                }
            } else if (error != null) {
                Text(
                    error,
                    color = palette.danger,
                    fontSize = 12.sp,
                )
            } else if (templates.isEmpty()) {
                Text(
                    "Шаблонов пока нет. Создай заметку в папке или пространстве «Templates» — она появится здесь.",
                    color = palette.textMuted,
                    fontSize = 12.sp,
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(templates, key = { it.id }) { template ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(template) }
                                .padding(vertical = 9.dp),
                        ) {
                            Text(template.heading.ifBlank { "Без названия" }, color = palette.text, fontSize = 14.sp)
                            Text(
                                listOfNotNull(template.folder, template.workspace).joinToString(" · "),
                                color = palette.textSubtle,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderIconDialog(
    initial: String?,
    onDismiss: () -> Unit,
    onPick: (String?) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Иконка папки") },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    noteIconChoices.forEach { choice ->
                        Surface(
                            color = if (initial == choice.id) palette.selection else palette.surfaceAlt,
                            shape = RoundedCornerShape(8.dp),
                            border = if (initial == choice.id) {
                                androidx.compose.foundation.BorderStroke(2.dp, palette.accent)
                            } else {
                                null
                            },
                            shadowElevation = if (initial == choice.id) 2.dp else 0.dp,
                            modifier = Modifier
                                .size(44.dp)
                                .clickable { onPick(choice.id) },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    choice.icon,
                                    contentDescription = choice.label,
                                    tint = if (initial == choice.id) palette.accent else palette.textMuted,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = palette.borderLight)
                TextButton(onClick = { onPick(null) }) {
                    Text("Без иконки", color = palette.textMuted)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderShareDialog(
    folder: Folder,
    state: AppUiState,
    vm: AppViewModel,
    onDismiss: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val share = state.folderShare
    var theme by remember { mutableStateOf("light") }
    var password by remember { mutableStateOf("") }
    var indexable by remember { mutableStateOf(false) }
    var customToken by remember { mutableStateOf("") }
    var tokenDraft by remember(share?.url) { mutableStateOf("") }
    var passwordDraft by remember(share?.passwordValue) { mutableStateOf(share?.passwordValue.orEmpty()) }
    var confirmRevoke by remember { mutableStateOf(false) }

    LaunchedEffect(folder.id) { vm.loadFolderShare(folder.id) }

    val link = absoluteShareUrl(state.session?.server, share?.url)
    val isPublic = share?.public == true
    val busy = state.folderShareLoading || state.folderShareSaving

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Public, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("Поделиться", modifier = Modifier.weight(1f))
                if (busy) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                }
            }
        },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                if (share == null && state.folderShareLoading) {
                    Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp)
                    }
                } else if (!isPublic) {
                    Text(
                        "Все заметки папки «${folder.name}» и её подпапок станут доступны по ссылке без входа в Poznote.",
                        color = palette.textMuted,
                        fontSize = 12.sp,
                    )
                    FolderShareLabel("Тема страницы")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("light" to "Светлая", "dark" to "Тёмная", "black" to "Чёрная").forEach { (id, label) ->
                            FilterChip(
                                selected = theme == id,
                                onClick = { theme = id },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = selectionChipColors(),
                                elevation = selectionChipElevation(theme == id),
                                enabled = !busy,
                            )
                        }
                    }
                    FolderShareLabel("Пароль (необязательно)")
                    AppShareTextField(
                        value = password,
                        onValueChange = { password = it },
                        placeholder = "Без пароля",
                        keyboardType = KeyboardType.Password,
                        isPassword = true,
                    )
                    Text(
                        if (isSharePasswordTooShort(password)) {
                            "Минимум $MIN_SHARE_PASSWORD_LENGTH символов."
                        } else {
                            "Посетитель введёт пароль перед просмотром."
                        },
                        color = if (isSharePasswordTooShort(password)) palette.danger else palette.textMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    FolderShareLabel("Короткий адрес (необязательно)")
                    AppShareTextField(
                        value = customToken,
                        onValueChange = { customToken = it },
                        placeholder = "my-folder",
                    )
                    FolderShareSwitch(
                        title = "Индексировать в поисковиках",
                        checked = indexable,
                        enabled = !busy,
                        onCheckedChange = { indexable = it },
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { vm.createFolderShare(folder.id, theme, indexable, password.trim(), customToken.trim()) },
                        enabled = !busy && !isSharePasswordTooShort(password),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Создать ссылку")
                    }
                } else {
                    Text(
                        if (share?.disabled == 0) "Ссылка активна" else "Ссылка отключена",
                        color = if (share?.disabled == 0) palette.success else palette.danger,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    PoznoteSurface(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    ) {
                        SelectionContainer {
                            Text(
                                link,
                                color = palette.accent,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            )
                        }
                    }
                    FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(link))
                            AppToast.show(com.poznote.mobile.i18n.I18n.translate("Ссылка скопирована"))
                        }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Копировать", fontSize = 12.sp)
                        }
                        TextButton(
                            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) } },
                            enabled = link.isNotBlank(),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Открыть", fontSize = 12.sp)
                        }
                        TextButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, folder.name)
                                    putExtra(Intent.EXTRA_TEXT, "${folder.name}\n\n$link")
                                }
                                context.startActivity(Intent.createChooser(intent, "Поделиться ссылкой"))
                            },
                            enabled = link.isNotBlank(),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Поделиться", fontSize = 12.sp)
                        }
                    }

                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = palette.borderLight)
                    FolderShareSwitch(
                        title = "Индексировать в поисковиках",
                        checked = (share?.indexable ?: 0) != 0,
                        enabled = !busy,
                        onCheckedChange = { vm.updateFolderShare(folder.id, indexable = it) },
                    )
                    FolderShareLabel(if (share?.hasPassword == true) "Пароль задан" else "Пароль не задан")
                    AppShareTextField(
                        value = passwordDraft,
                        onValueChange = { passwordDraft = it },
                        placeholder = "Новый пароль",
                        keyboardType = KeyboardType.Password,
                        isPassword = true,
                    )
                    if (isSharePasswordTooShort(passwordDraft, share?.passwordValue)) {
                        Text(
                            "Минимум $MIN_SHARE_PASSWORD_LENGTH символов.",
                            color = palette.danger,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = { vm.updateFolderShare(folder.id, password = passwordDraft.trim()) },
                            enabled = !busy && passwordDraft.isNotBlank() &&
                                !isSharePasswordTooShort(passwordDraft, share?.passwordValue),
                        ) { Text("Сохранить пароль", fontSize = 12.sp) }
                        if (share?.hasPassword == true) {
                            TextButton(
                                onClick = { vm.updateFolderShare(folder.id, password = "") },
                                enabled = !busy,
                                colors = ButtonDefaults.textButtonColors(contentColor = palette.danger),
                            ) { Text("Убрать пароль", fontSize = 12.sp) }
                        }
                    }
                    FolderShareLabel("Короткий адрес")
                    AppShareTextField(
                        value = tokenDraft,
                        onValueChange = { tokenDraft = it },
                        placeholder = "оставьте пустым, чтобы не менять",
                    )
                    TextButton(
                        onClick = { vm.updateFolderShare(folder.id, customToken = tokenDraft.trim()) },
                        enabled = !busy && tokenDraft.isNotBlank(),
                    ) { Text("Сохранить адрес", fontSize = 12.sp) }

                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = palette.borderLight)
                    TextButton(
                        onClick = { confirmRevoke = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.danger),
                    ) { Text("Удалить ссылку", fontSize = 12.sp) }
                }

                if (state.folderShareError != null) {
                    Text(
                        state.folderShareError,
                        color = palette.danger,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
    )

    if (confirmRevoke) {
        AlertDialog(
            onDismissRequest = { confirmRevoke = false },
            title = { Text("Удалить ссылку?") },
            text = { Text("Ссылка перестанет работать для папки и всех её заметок.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRevoke = false
                    vm.revokeFolderShare(folder.id)
                }) { Text("Удалить", color = palette.danger) }
            },
            dismissButton = { TextButton(onClick = { confirmRevoke = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun FolderShareLabel(text: String) {
    AppShareLabel(text)
}

@Composable
private fun FolderShareSwitch(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    AppShareSwitchRow(title, checked, enabled, onCheckedChange)
}

@Composable
fun FolderFilesMoveDialog(
    folder: Folder,
    folders: List<Folder>,
    onDismiss: () -> Unit,
    onMove: (Int) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Переместить заметки из «${folder.name}»") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                item {
                    Text("Куда переместить все заметки папки:", color = palette.textMuted, fontSize = 11.sp)
                }
                item {
                    Text(
                        "Корень пространства",
                        color = palette.text,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onMove(0) }
                            .padding(vertical = 9.dp),
                    )
                }
                items(folders.filter { it.id != folder.id }, key = { it.id }) { target ->
                    Text(
                        target.path ?: target.name,
                        color = palette.text,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onMove(target.id) }
                            .padding(vertical = 9.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}
