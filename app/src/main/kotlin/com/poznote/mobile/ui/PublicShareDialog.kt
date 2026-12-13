package com.poznote.mobile.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.poznote.mobile.ui.components.AppSecondaryButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.data.Note
import com.poznote.mobile.data.ShareState
import com.poznote.mobile.util.MIN_SHARE_PASSWORD_LENGTH
import com.poznote.mobile.util.isSharePasswordTooShort
import com.poznote.mobile.ui.components.AppShareAccessChips
import com.poznote.mobile.ui.components.AppShareLabel
import com.poznote.mobile.ui.components.AppShareSection
import com.poznote.mobile.ui.components.AppShareSwitchRow
import com.poznote.mobile.ui.components.AppShareTextField
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import com.poznote.mobile.ui.theme.selectionChipColors
import com.poznote.mobile.ui.theme.selectionChipElevation

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PublicShareDialog(
    note: Note,
    state: AppUiState,
    vm: AppViewModel,
    onDismiss: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val share = state.share
    val server = state.session?.server

    var theme by remember { mutableStateOf("light") }
    var creationAccess by remember { mutableStateOf(if (note.type == "tasklist") "full" else "read_only") }
    var creationPassword by remember { mutableStateOf("") }
    var creationIndexable by remember { mutableStateOf(false) }
    var creationToken by remember { mutableStateOf("") }
    var tokenDraft by remember(share?.url) { mutableStateOf("") }
    var confirmRevoke by remember { mutableStateOf(false) }
    var passwordDraft by remember(share?.passwordValue) { mutableStateOf(share?.passwordValue.orEmpty()) }

    LaunchedEffect(note.id) {
        vm.loadShare(note.id)
        vm.loadShareProfiles()
    }

    val link = absoluteShareUrl(server, share?.url)
    val isPublic = share?.public == true
    val busy = state.shareLoading || state.shareSaving
    val sharedWith = share?.allowedUsers.orEmpty().toSet()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.text,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(color = palette.accentSoft, shape = RoundedCornerShape(10.dp)) {
                    Icon(
                        Icons.Outlined.Share,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.padding(9.dp).size(21.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Поделиться", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    Text(
                        note.heading.ifBlank { "Без названия" },
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (busy) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                }
            }
            HorizontalDivider(color = palette.borderLight)

            if (share == null && state.shareLoading) {
                Box(
                    Modifier.fillMaxWidth().height(140.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp)
                }
            } else if (!isPublic) {
                Text(
                    "Ссылка откроет заметку без входа в Poznote. Настройте её ниже.",
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 12.dp),
                )
                ShareSection("Тема страницы") {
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
                }
                ShareSection("Доступ") {
                    AccessChips(
                        type = note.type,
                        selected = creationAccess,
                        enabled = !busy,
                        onSelect = { creationAccess = it },
                    )
                }
                ShareSection("Пароль (необязательно)") {
                    ShareTextField(
                        value = creationPassword,
                        onValueChange = { creationPassword = it },
                        placeholder = "Без пароля",
                        keyboardType = KeyboardType.Password,
                        isPassword = true,
                    )
                    Text(
                        if (isSharePasswordTooShort(creationPassword)) {
                            "Минимум $MIN_SHARE_PASSWORD_LENGTH символов."
                        } else {
                            "Посетитель введёт пароль перед просмотром."
                        },
                        color = if (isSharePasswordTooShort(creationPassword)) palette.danger else palette.textMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                ShareSection("Короткий адрес (необязательно)") {
                    ShareTextField(
                        value = creationToken,
                        onValueChange = { creationToken = it },
                        placeholder = "my-note",
                        keyboardType = KeyboardType.Text,
                        isPassword = false,
                    )
                }
                SwitchRow(
                    title = "Индексировать в поисковиках",
                    checked = creationIndexable,
                    enabled = !busy,
                    onCheckedChange = { creationIndexable = it },
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        vm.createShare(
                            noteId = note.id,
                            theme = theme,
                            indexable = creationIndexable,
                            password = creationPassword.trim(),
                            accessMode = creationAccess,
                            customToken = creationToken.trim(),
                        )
                    },
                    enabled = !busy && !isSharePasswordTooShort(creationPassword),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Создать ссылку")
                }
            } else {
                PoznoteSurface(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 11.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusDot(active = share?.disabled == 0)
                            Spacer(Modifier.width(7.dp))
                            Text(
                                if (share?.disabled == 0) "Ссылка активна" else "Ссылка отключена",
                                color = if (share?.disabled == 0) palette.success else palette.danger,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (link.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            SelectionContainer {
                                Text(link, color = palette.accent, fontSize = 12.sp)
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(link))
                            AppToast.show(com.poznote.mobile.i18n.I18n.translate("Ссылка скопирована"))
                        },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Копировать", fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                        },
                        enabled = link.isNotBlank(),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Открыть", fontSize = 11.sp, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, note.heading)
                                putExtra(Intent.EXTRA_TEXT, "${note.heading}\n\n$link")
                            }
                            context.startActivity(Intent.createChooser(intent, "Поделиться ссылкой"))
                        },
                        enabled = link.isNotBlank(),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Поделиться", fontSize = 11.sp, maxLines = 1)
                    }
                }

                ShareSection("Показ") {
                    SwitchRow(
                        title = "Показывать посетителям",
                        checked = share?.disabled == 0,
                        enabled = !busy,
                        onCheckedChange = { active -> vm.updateShare(note.id, disabled = !active) },
                    )
                    if (share?.disabled != 0) {
                        Text(
                            "Пока ссылка отключена, посетители увидят «страница не найдена».",
                            color = palette.danger,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
                ShareSection("Доступ") {
                    AccessChips(
                        type = note.type,
                        selected = share?.accessMode ?: "read_only",
                        enabled = !busy,
                        onSelect = { vm.updateShare(note.id, accessMode = it) },
                    )
                    Spacer(Modifier.height(4.dp))
                    SwitchRow(
                        title = "Индексировать в поисковиках",
                        checked = (share?.indexable ?: 0) != 0,
                        enabled = !busy,
                        onCheckedChange = { vm.updateShare(note.id, indexable = it) },
                    )
                }
                ShareSection("Доступ по аккаунтам") {
                    Text(
                        "Выберите аккаунты, которым доступна эта заметка. Они увидят её " +
                            "в разделе «Общее → Со мной».",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    when {
                        state.shareProfilesLoading -> {
                            CircularProgressIndicator(
                                color = palette.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        state.shareProfiles.isEmpty() -> {
                            Text(
                                state.shareProfilesError
                                    ?: "Других аккаунтов не найдено на этом сервере.",
                                color = if (state.shareProfilesError != null) palette.danger else palette.textMuted,
                                fontSize = 11.sp,
                            )
                        }

                        else -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                state.shareProfiles.forEach { profile ->
                                    val selected = profile.id in sharedWith
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            val next = if (selected) {
                                                sharedWith - profile.id
                                            } else {
                                                sharedWith + profile.id
                                            }
                                            vm.updateShare(
                                                note.id,
                                                allowedUsers = next.toList(),
                                                setAllowedUsers = true,
                                            )
                                        },
                                        label = { Text(profile.username, fontSize = 12.sp) },
                                        colors = selectionChipColors(),
                                        elevation = selectionChipElevation(selected),
                                        enabled = !busy,
                                    )
                                }
                            }
                            if (sharedWith.isNotEmpty()) {
                                TextButton(
                                    onClick = {
                                        vm.updateShare(
                                            note.id,
                                            allowedUsers = emptyList(),
                                            setAllowedUsers = true,
                                        )
                                    },
                                    enabled = !busy,
                                ) {
                                    Text("Открыть всем, у кого есть ссылка", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    if (sharedWith.isNotEmpty()) {
                        Text(
                            "Ссылка доступна только выбранным аккаунтам.",
                            color = palette.success,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                ShareSection(if (share?.hasPassword == true) "Пароль задан" else "Пароль не задан") {
                    ShareTextField(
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
                            onClick = { vm.updateShare(note.id, password = passwordDraft.trim()) },
                            enabled = !busy && passwordDraft.isNotBlank() &&
                                !isSharePasswordTooShort(passwordDraft, share?.passwordValue),
                        ) { Text("Сохранить пароль", fontSize = 12.sp) }
                        if (share?.hasPassword == true) {
                            TextButton(
                                onClick = { vm.updateShare(note.id, password = "") },
                                enabled = !busy,
                                colors = ButtonDefaults.textButtonColors(contentColor = palette.danger),
                            ) { Text("Убрать пароль", fontSize = 12.sp) }
                        }
                    }
                    if (passwordDraft.isNotBlank() && passwordDraft == share?.passwordValue) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = palette.success, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Пароль сохранён", color = palette.success, fontSize = 11.sp)
                        }
                    }
                }
                ShareSection("Короткий адрес") {
                    ShareTextField(
                        value = tokenDraft,
                        onValueChange = { tokenDraft = it },
                        placeholder = "оставьте пустым, чтобы не менять",
                        keyboardType = KeyboardType.Text,
                        isPassword = false,
                    )
                    TextButton(
                        onClick = { vm.updateShare(note.id, customToken = tokenDraft.trim()) },
                        enabled = !busy && tokenDraft.isNotBlank(),
                    ) { Text("Сохранить адрес", fontSize = 12.sp) }
                }
                if (share?.sharedViaFolder != null && share.sharedViaFolder.isJsonNull.not()) {
                    Text(
                        "Заметка также доступна через общую папку. Удаление этой ссылки не закроет доступ к папке.",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 10.dp), color = palette.borderLight)
                TextButton(
                    onClick = { confirmRevoke = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.danger),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Удалить ссылку", fontSize = 12.sp)
                }
            }

            if (state.shareError != null) {
                Text(
                    state.shareError,
                    color = palette.danger,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Закрыть", color = palette.textMuted)
            }
        }
    }

    if (confirmRevoke) {
        AlertDialog(
            onDismissRequest = { confirmRevoke = false },
            title = { Text("Удалить ссылку?") },
            text = { Text("Ссылка перестанет работать. Это нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRevoke = false
                    vm.revokeShare(note.id)
                }) { Text("Удалить", color = palette.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRevoke = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun ShareSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    AppShareSection(title, content)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccessChips(
    type: String,
    selected: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    val options = if (type == "tasklist") {
        listOf("read_only" to "Чтение", "check_only" to "Отметки", "full" to "Полный")
    } else {
        listOf("read_only" to "Чтение", "edit" to "Редактирование")
    }
    AppShareAccessChips(options, selected, enabled, onSelect)
}

@Composable
private fun SectionLabel(text: String) {
    AppShareLabel(text)
}

@Composable
private fun ShareTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    isPassword: Boolean,
) {
    AppShareTextField(value, onValueChange, placeholder, keyboardType, isPassword)
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    AppShareSwitchRow(title, checked, enabled, onCheckedChange)
}

@Composable
private fun StatusDot(active: Boolean) {
    val palette = LocalPoznotePalette.current
    Box(
        Modifier
            .size(8.dp)
            .background(if (active) palette.success else palette.danger, RoundedCornerShape(4.dp)),
    )
}

fun absoluteShareUrl(server: String?, url: String?): String {
    val raw = url?.trim().orEmpty()
    if (raw.isBlank()) return ""
    return when {
        raw.startsWith("http://") || raw.startsWith("https://") -> raw
        raw.startsWith("//") -> "${server?.substringBefore("://") ?: "https"}:$raw"
        else -> server.orEmpty().trimEnd('/') + "/" + raw.trimStart('/')
    }
}
