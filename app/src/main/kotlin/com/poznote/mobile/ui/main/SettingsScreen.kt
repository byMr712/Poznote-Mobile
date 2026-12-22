package com.poznote.mobile.ui.main

import com.poznote.mobile.ui.components.AppDropdownMenu
import com.poznote.mobile.ui.AppToast

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import com.poznote.mobile.ui.components.AppPrimaryButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppLockMode
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.BuildConfig
import com.poznote.mobile.R
import com.poznote.mobile.data.SecurityPin
import com.poznote.mobile.i18n.I18n
import com.poznote.mobile.ui.UpdateChangelog
import com.poznote.mobile.ui.UpdateDownloadButton
import com.poznote.mobile.ui.UpdateInfoRow
import com.poznote.mobile.ui.components.AppCardIcon
import com.poznote.mobile.ui.theme.AppTheme
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import com.poznote.mobile.ui.theme.selectedSurface
import java.io.File

private enum class SettingsSection { THEME, LANGUAGE, SECURITY, DATA, UPDATES, ABOUT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val context = LocalContext.current
    var pendingExport by remember { mutableStateOf<File?>(null) }
    var pendingRestore by remember { mutableStateOf<File?>(null) }
    var showTools by remember { mutableStateOf(false) }
    var showServerAccessDialog by remember { mutableStateOf(false) }
    var showAutoSyncConfirm by remember { mutableStateOf(false) }
    var showCancelSyncConfirm by remember { mutableStateOf(false) }
    var openSection by remember { mutableStateOf<SettingsSection?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val file = pendingExport
        pendingExport = null
        if (uri != null && file != null) {
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    file.inputStream().use { input -> input.copyTo(output) }
                }
                true
            }.getOrDefault(false)
            AppToast.show(I18n.translate(if (saved) "Архив сохранён" else "Не удалось сохранить архив"))
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val target = File(context.cacheDir, "imports/import-${System.currentTimeMillis()}.zip")
        target.parentFile?.mkdirs()
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            true
        }.getOrDefault(false)
        if (!copied) {
            AppToast.show(I18n.translate("Не удалось открыть архив"))
            return@rememberLauncherForActivityResult
        }
        if (vm.isLocalFullBackup(target)) {
            pendingRestore = target
        } else {
            vm.importLocalArchive(target) { _, message ->
                AppToast.show(message ?: I18n.translate("Импорт завершён"))
            }
        }
    }
    LaunchedEffect(Unit) { vm.loadDrafts() }
    LaunchedEffect(state.appUpdate.prompt) {
        // The update dialog is a separate window. Close the settings sheet so
        // the same styled dialog is visible for both automatic and manual checks.
        if (state.appUpdate.prompt != null) openSection = null
    }
    val exportLocalFullData: () -> Unit = {
        val file = File(
            context.cacheDir,
            "exports/poznote-backup-${System.currentTimeMillis()}.zip",
        )
        vm.exportLocalFullBackup(file) { exported ->
            if (exported == null) {
                AppToast.show(I18n.translate("Не удалось создать архив"))
            } else {
                pendingExport = exported
                exportLauncher.launch(com.poznote.mobile.util.ExportNames.archive("PozNote-Mobile-backup"))
            }
        }
    }
    val exportLocalStructuredData: () -> Unit = {
        val file = File(
            context.cacheDir,
            "exports/poznote-local-${System.currentTimeMillis()}.zip",
        )
        vm.exportLocalArchive(file) { exported ->
            if (exported == null) {
                AppToast.show(I18n.translate("Не удалось создать архив"))
            } else {
                pendingExport = exported
                exportLauncher.launch(com.poznote.mobile.util.ExportNames.archive("PozNote-Mobile-local"))
            }
        }
    }
    val importLocalData: () -> Unit = {
        importLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
    }
    if (showTools) {
        ServerToolsScreen(state, vm) { showTools = false }
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Настройки", style = MaterialTheme.typography.headlineSmall)
            Text(
                if (state.localMode) "Локальные данные, внешний вид и язык" else "Аккаунт, внешний вид и подключение",
                color = palette.textMuted,
                fontSize = 12.sp,
            )
        }

        item {
            SettingsCard(icon = { Icon(Icons.Outlined.Person, contentDescription = null) }, title = "Аккаунт") {
                if (state.localMode) {
                    InfoRow("Режим", "Локальный, без сервера")
                    InfoRow("Хранилище", "SQLite на устройстве")
                    InfoRow("Заметки", state.notes.size.toString())
                    Text(
                        "Данные не отправляются в сеть. Выйдите из аккаунта, чтобы подключиться к серверу Poznote.",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                } else {
                    InfoRow("Пользователь", state.session?.username ?: "—")
                    InfoRow("Сервер", state.session?.server ?: "—")
                    InfoRow(
                        "Версия Poznote",
                        buildString {
                            append(state.serverVersion ?: "-")
                            if (state.serverUpdateAvailable) {
                                append(" (")
                                append(I18n.translate("Есть обновление"))
                                append(")")
                            }
                        },
                    )
                    InfoRow("Заметки", state.notes.size.toString())
                val serverMajor = state.serverVersion?.substringBefore('.')?.toIntOrNull()
                if (serverMajor != null && serverMajor > 7) {
                    Text(
                        "Сервер новее приложения. Новые функции могут быть недоступны и показаны как заглушки.",
                        color = palette.warning,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                    if (state.offline) {
                        Text(
                            "Сейчас показаны офлайн-данные. Проверь соединение и обнови список.",
                            color = palette.warning,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }

        item {
            SettingsBanner(icon = { Icon(Icons.Outlined.Palette, contentDescription = null) }, title = "Тема") {
                openSection = SettingsSection.THEME
            }
        }

        item {
            SettingsBanner(icon = { Icon(Icons.Outlined.Language, contentDescription = null) }, title = "Язык") {
                openSection = SettingsSection.LANGUAGE
            }
        }

        if (!state.localMode) {
            item {
                SettingsBanner(icon = { Icon(Icons.Outlined.Settings, contentDescription = null) }, title = "Серверные инструменты") {
                    if (state.offline) {
                        showServerAccessDialog = true
                    } else {
                        showTools = true
                    }
                }
            }
        }

        item {
            SettingsBanner(icon = { Icon(Icons.Outlined.Shield, contentDescription = null) }, title = "Безопасность") {
                openSection = SettingsSection.SECURITY
            }
        }

        item {
            SettingsBanner(icon = { Icon(Icons.Outlined.Storage, contentDescription = null) }, title = "Данные") {
                openSection = SettingsSection.DATA
            }
        }

        item {
            SettingsBanner(icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) }, title = "Обновления приложения") {
                openSection = SettingsSection.UPDATES
            }
        }

        item {
            SettingsBanner(icon = { Icon(Icons.Outlined.Info, contentDescription = null) }, title = "О приложении") {
                openSection = SettingsSection.ABOUT
            }
        }

        item {
            Button(
                onClick = vm::logout,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.danger,
                    contentColor = androidx.compose.ui.graphics.Color.White,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Выйти из аккаунта")
            }
        }

        item {
            Text(
                "PozNote Mobile • неофициальный клиент\nby Mr712, 2026",
                color = palette.textSubtle,
                fontSize = 10.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }
    }
    openSection?.let { section ->
        ModalBottomSheet(
            onDismissRequest = { openSection = null },
            sheetState = sheetState,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
            ) {
                when (section) {
                    SettingsSection.THEME -> ThemeSheetContent(state, vm)
                    SettingsSection.LANGUAGE -> LanguageSheetContent(state, vm)
                    SettingsSection.SECURITY -> SecuritySheetContent(state, vm)
                    SettingsSection.DATA -> DataSheetContent(
                        state = state,
                        vm = vm,
                        onExportFull = exportLocalFullData,
                        onExportStructured = exportLocalStructuredData,
                        onRestore = importLocalData,
                        onEnableAutoSync = { showAutoSyncConfirm = true },
                        onDisableAutoSync = { vm.setAutoSyncAllCache(false) },
                    )
                    SettingsSection.ABOUT -> AboutSheetContent(state)
                    SettingsSection.UPDATES -> AppUpdatesSheetContent(state, vm)
                }
            }
        }
    }
    if (showServerAccessDialog) {
        ServerAccessDialog(onDismiss = { showServerAccessDialog = false })
    }

    if (showAutoSyncConfirm) {
        AlertDialog(
            onDismissRequest = { showAutoSyncConfirm = false },
            containerColor = palette.surfaceAlt,
            titleContentColor = palette.text,
            textContentColor = palette.textSecondary,
            shape = RoundedCornerShape(12.dp),
            icon = {
                Surface(
                    color = palette.accentSoft,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        Icons.Outlined.Sync,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(28.dp),
                    )
                }
            },
            title = {
                Text(
                    "Автоматическая синхронизация",
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    "Вы точно хотите, чтоб смартфон автоматически загружал все данные с сервера, " +
                        "включая заметки, вложения, задачи, корзину и напоминания? Если вы сейчас " +
                        "подтвердите, откроется окно загрузки, а затем данные будут " +
                        "синхронизироваться автоматически при открытии приложения.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            },
            confirmButton = {
                Column(Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            showAutoSyncConfirm = false
                            vm.setAutoSyncAllCache(true)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                    ) {
                        Text(
                            "Подтверждаю",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { showAutoSyncConfirm = false },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Отмена", color = palette.textMuted, fontSize = 12.sp)
                    }
                }
            },
        )
    }

    if (state.cacheSync.manual) {
        CacheSyncDialog(
            sync = state.cacheSync,
            onCancelRequest = { showCancelSyncConfirm = true },
            onDismiss = vm::dismissCacheSyncResult,
        )
    }

    if (showCancelSyncConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelSyncConfirm = false },
            containerColor = palette.surfaceAlt,
            titleContentColor = palette.text,
            textContentColor = palette.textSecondary,
            shape = RoundedCornerShape(12.dp),
            title = {
                Text(
                    "Отменить загрузку?",
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    "Текущая загрузка будет остановлена, автоматическая синхронизация не включится.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            },
            confirmButton = {
                Column(Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            showCancelSyncConfirm = false
                            vm.cancelCacheSync()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                    ) {
                        Text(
                            "Отменить загрузку",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { showCancelSyncConfirm = false },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Продолжить", color = palette.textMuted, fontSize = 12.sp)
                    }
                }
            },
        )
    }

    pendingRestore?.let { file ->
        AlertDialog(
            onDismissRequest = {
                pendingRestore = null
                file.delete()
            },
            title = { Text("Восстановить резервную копию?") },
            text = {
                Text(
                    "Все текущие локальные данные будут полностью заменены: пространства, " +
                        "заметки, архив, корзина, история версий, вложения, напоминания и настройки. " +
                        "Отменить это действие нельзя.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    vm.restoreLocalFullBackup(file) { _, message ->
                        AppToast.show(message ?: I18n.translate("Резервная копия восстановлена"))
                        file.delete()
                    }
                }) {
                    Text("Восстановить")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    file.delete()
                }) {
                    Text("Отмена")
                }
            },
        )
    }
}

@Composable
private fun SettingsBanner(
    icon: @Composable () -> Unit,
    title: String,
    onClick: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    PoznoteSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppCardIcon { icon() }
            Spacer(Modifier.size(8.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.text,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SettingsSheetHeader(icon: @Composable () -> Unit, title: String) {
    val palette = LocalPoznotePalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = palette.accentSoft,
            shape = RoundedCornerShape(9.dp),
        ) {
            Column(Modifier.padding(8.dp)) { icon() }
        }
        Spacer(Modifier.size(10.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = palette.text)
    }
}

@Composable
private fun ThemeSheetContent(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    SettingsSheetHeader({ Icon(Icons.Outlined.Palette, contentDescription = null) }, "Тема")
    PoznoteSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(4.dp)) {
            AppTheme.entries.forEach { theme ->
                val selected = state.theme == theme
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectedSurface(selected, palette.selection)
                        .clickable { vm.setTheme(theme) }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = themePreview(theme),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.size(22.dp),
                    ) {}
                    Spacer(Modifier.size(10.dp))
                    Text(
                        theme.label,
                        color = if (selected) palette.accent else palette.text,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = palette.accent)
                    }
                }
            }
            if (state.theme == AppTheme.SYSTEM) {
                HorizontalDivider(color = palette.borderLight, modifier = Modifier.padding(vertical = 4.dp))
                ThemeTargetPicker(
                    label = "Дневная тема",
                    selected = state.dayTheme,
                    options = AppTheme.entries.filter { it != AppTheme.SYSTEM && it != AppTheme.SERVER },
                    onSelect = vm::setDayTheme,
                )
                ThemeTargetPicker(
                    label = "Ночная тема",
                    selected = state.nightTheme,
                    options = AppTheme.entries.filter { it != AppTheme.SYSTEM && it != AppTheme.SERVER },
                    onSelect = vm::setNightTheme,
                )
            }
            HorizontalDivider(color = palette.borderLight, modifier = Modifier.padding(vertical = 6.dp))
            Text(
                "Блоки кода",
                color = palette.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
            CodeBlockSettingRow(
                title = "Нумеровать строки",
                checked = state.codeBlockLineNumbers,
                onChange = vm::setCodeBlockLineNumbers,
            )
            CodeBlockSettingRow(
                title = "Переносить длинные строки",
                checked = state.codeBlockWordWrap,
                onChange = vm::setCodeBlockWordWrap,
            )
        }
    }
}

@Composable
private fun CodeBlockSettingRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            color = palette.text,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun LanguageSheetContent(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    SettingsSheetHeader({ Icon(Icons.Outlined.Language, contentDescription = null) }, "Язык")
    PoznoteSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(4.dp)) {
            if (!state.localMode) {
                val autoSelected = state.languageMode == "auto"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectedSurface(autoSelected, palette.selection)
                        .clickable { vm.setAppLanguage("auto") }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Как на сервере",
                            color = if (autoSelected) palette.accent else palette.text,
                            fontSize = 14.sp,
                            fontWeight = if (autoSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        Text(
                            I18n.languages.firstOrNull { it.code == (state.serverLanguage ?: "en") }?.label ?: "English",
                            color = palette.textMuted,
                            fontSize = 11.sp,
                        )
                    }
                    if (autoSelected) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = palette.accent)
                    }
                }
                HorizontalDivider(color = palette.borderLight, modifier = Modifier.padding(vertical = 4.dp))
            }
            I18n.languages.forEach { language ->
                val selected = state.language == language.code &&
                    (state.localMode || state.languageMode == "manual")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectedSurface(selected, palette.selection)
                        .clickable { vm.setAppLanguage("manual", language.code) }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        language.label,
                        color = if (selected) palette.accent else palette.text,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = palette.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun SecuritySheetContent(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val security = state.security
    var pinDialog by remember { mutableStateOf(false) }
    var pendingMode by remember { mutableStateOf<AppLockMode?>(null) }
    var confirmRemovePin by remember { mutableStateOf(false) }

    val chooseMode: (AppLockMode) -> Unit = { mode ->
        if (mode != AppLockMode.OFF && !security.pinSet) {
            pendingMode = mode
            pinDialog = true
        } else {
            vm.setAppLockMode(mode)
        }
    }

    SettingsSheetHeader({ Icon(Icons.Outlined.Shield, contentDescription = null) }, "Безопасность")

    PoznoteSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(4.dp)) {
            LockOptionRow(
                label = "Не блокировать",
                hint = "Приложение открывается без проверки",
                selected = security.mode == AppLockMode.OFF,
                onClick = { chooseMode(AppLockMode.OFF) },
            )
            LockOptionRow(
                label = "PIN-код",
                hint = "4–8 цифр, проверка при каждом запуске",
                selected = security.mode == AppLockMode.PIN,
                onClick = { chooseMode(AppLockMode.PIN) },
            )
            LockOptionRow(
                label = "PIN-код и биометрия",
                hint = if (security.biometricAvailable) {
                    "Отпечаток или лицо, PIN как резервный способ"
                } else {
                    "Биометрия недоступна на этом устройстве"
                },
                selected = security.mode == AppLockMode.BOTH,
                enabled = security.biometricAvailable,
                onClick = { chooseMode(AppLockMode.BOTH) },
            )
        }
    }

    Spacer(Modifier.height(10.dp))
    PoznoteSurface(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("PIN-код", color = palette.text, fontSize = 13.sp)
                    Text(
                        if (security.pinSet) "Задан" else "Не задан",
                        color = if (security.pinSet) palette.success else palette.textMuted,
                        fontSize = 11.sp,
                    )
                }
                if (security.pinSet) {
                    TextButton(onClick = { pinDialog = true }) {
                        Text("Сменить PIN", fontSize = 12.sp)
                    }
                } else {
                    TextButton(onClick = { pinDialog = true }) {
                        Text("Задать PIN", fontSize = 12.sp)
                    }
                }
            }
            if (security.pinSet && security.mode == AppLockMode.OFF) {
                HorizontalDivider(color = palette.borderLight)
                TextButton(
                    onClick = { confirmRemovePin = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                ) {
                    Text("Удалить PIN", color = palette.danger, fontSize = 12.sp)
                }
            }
        }
    }

    if (security.mode != AppLockMode.OFF) {
        Spacer(Modifier.height(10.dp))
        PoznoteSurface(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(4.dp)) {
                Text(
                    "Блокировать после",
                    color = palette.text,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                )
                listOf(
                    0 to "Сразу",
                    30 to "30 секунд",
                    60 to "1 минута",
                    300 to "5 минут",
                ).forEach { (seconds, label) ->
                    val selected = security.timeoutSec == seconds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectedSurface(selected, palette.selection)
                            .clickable { vm.setAppLockTimeout(seconds) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            label,
                            color = if (selected) palette.accent else palette.text,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = palette.accent)
                        }
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))
    PoznoteSurface(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Шифрование локальных данных", color = palette.text, fontSize = 13.sp)
                    Text(
                        if (security.encryptCache) "XChaCha20-Poly1305 включено" else "Выключено",
                        color = if (security.encryptCache) palette.success else palette.textMuted,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = security.encryptCache,
                    onCheckedChange = vm::setEncryptLocalCache,
                )
            }
            HorizontalDivider(color = palette.borderLight)
            Text(
                "Кэш заметок, шаблоны, история версий и очередь черновиков шифруются " +
                    "XChaCha20-Poly1305. Ключ создаётся на устройстве, обёрнут ключом Android Keystore " +
                    "и не покидает его. При выключении новые файлы пишутся без шифрования, " +
                    "уже зашифрованные остаются читаемыми.",
                color = palette.textMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }

    if (security.keyLost) {
        Spacer(Modifier.height(8.dp))
        Text(
            "Ключ шифрования был сброшен системой. Старый локальный кэш недоступен, " +
                "заметки на сервере не затронуты. Новый ключ уже создан.",
            color = palette.warning,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )
    }

    if (security.mode != AppLockMode.OFF) {
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = vm::lockApp,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
        ) {
            Text("Заблокировать сейчас")
        }
    }

    if (pinDialog) {
        PinSetupDialog(
            title = if (security.pinSet) "Сменить PIN" else "Задать PIN",
            onDismiss = {
                pinDialog = false
                pendingMode = null
            },
            onConfirm = { pin ->
                if (vm.setAppLockPin(pin)) {
                    pendingMode?.let { vm.setAppLockMode(it) }
                    pendingMode = null
                    pinDialog = false
                }
            },
        )
    }

    if (confirmRemovePin) {
        AlertDialog(
            onDismissRequest = { confirmRemovePin = false },
            title = { Text("Удалить PIN?") },
            text = {
                Text(
                    "Без PIN-кода приложение будет открываться без блокировки. " +
                        "Шифрование локальных данных продолжит работать.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearAppLockPin()
                    confirmRemovePin = false
                }) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemovePin = false }) {
                    Text("Отмена")
                }
            },
        )
    }
}

@Composable
private fun LockOptionRow(
    label: String,
    hint: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectedSurface(selected, palette.selection)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                label,
                color = when {
                    !enabled -> palette.textSubtle
                    selected -> palette.accent
                    else -> palette.text
                },
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
            Text(
                hint,
                color = palette.textMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
            )
        }
        if (selected) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = palette.accent)
        }
    }
}

@Composable
private fun PinSetupDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    var pin by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val valid = SecurityPin.isValid(pin)
    val match = pin == repeat
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(
                    "PIN из ${SecurityPin.MIN_LENGTH}–${SecurityPin.MAX_LENGTH} цифр. " +
                        "Он хранится только в виде хеша и нужен для разблокировки приложения.",
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { value -> pin = value.filter { it in '0'..'9' }.take(SecurityPin.MAX_LENGTH) },
                    label = { Text("PIN-код") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = repeat,
                    onValueChange = { value -> repeat = value.filter { it in '0'..'9' }.take(SecurityPin.MAX_LENGTH) },
                    label = { Text("Повторите PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (repeat.isNotEmpty() && !match) {
                    Spacer(Modifier.height(6.dp))
                    Text("PIN-коды не совпадают", color = palette.danger, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(pin) },
                enabled = valid && match,
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        },
    )
}

@Composable
private fun DataSheetContent(
    state: AppUiState,
    vm: AppViewModel,
    onExportFull: () -> Unit,
    onExportStructured: () -> Unit,
    onRestore: () -> Unit,
    onEnableAutoSync: () -> Unit,
    onDisableAutoSync: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    SettingsSheetHeader({ Icon(Icons.Outlined.Storage, contentDescription = null) }, "Данные")
    if (!state.localMode) {
        Surface(
            color = palette.surfaceAlt,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.borderLight),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Автоматическая синхронизация всех данных в кеш",
                        color = palette.text,
                        fontSize = 13.sp,
                    )
                    Text(
                        if (state.autoSyncAllCache) "Да" else "Нет",
                        color = if (state.autoSyncAllCache) palette.success else palette.textMuted,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = state.autoSyncAllCache || state.cacheSync.running,
                    enabled = !state.cacheSync.running,
                    onCheckedChange = { enabled ->
                        if (enabled) onEnableAutoSync() else onDisableAutoSync()
                    },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }
    PoznoteSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            if (state.localMode) {
        Text(
            "Полная резервная копия содержит все пространства, заметки, архив, корзину, " +
                "историю версий, вложения, напоминания и настройки. " +
                "При восстановлении текущие локальные данные будут заменены.",
            color = palette.textMuted,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = palette.borderLight)
        InfoRow("Заметок в текущем пространстве", state.notes.size.toString())
        InfoRow("Пространств", state.workspaces.size.toString())
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onExportFull,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Полная резервная копия")
        }
        TextButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()) {
            Text("Восстановить из копии")
        }
        TextButton(onClick = onExportStructured, modifier = Modifier.fillMaxWidth()) {
            Text("Экспорт заметок для Poznote", fontSize = 12.sp)
        }
    } else {
        Text(
            "Кэш заметок и несохранённые черновики хранятся на устройстве. " +
                "Ключ доступа шифруется через Android Keystore.",
            color = palette.textMuted,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = palette.borderLight)
        InfoRow("Черновики в очереди", state.drafts.size.toString())
        TextButton(onClick = vm::openDrafts) { Text("Открыть очередь черновиков") }
        if (!state.localMode) {
            var showOfflineInfo by remember { mutableStateOf(false) }
            InfoRow("Заметки офлайн", state.offlineNoteIds.size.toString())
            TextButton(onClick = { showOfflineInfo = true }) { Text("Информация об офлайне") }
            if (showOfflineInfo) {
                AlertDialog(
                    onDismissRequest = { showOfflineInfo = false },
                    containerColor = palette.surface,
                    title = { Text("Офлайн-режим", color = palette.text) },
                    text = {
                        Text(
                            "• Заметки, отмеченные «Хранить офлайн», а также недавно открытые заметки и вложения сохраняются на устройстве.\n" +
                                "• Чтобы убрать заметку из офлайна, откройте её меню (⋮) и нажмите «Больше не хранить офлайн».\n" +
                                "• Несохранённые правки остаются в очереди черновиков до появления сети.",
                            color = palette.textMuted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { showOfflineInfo = false }) { Text("Понятно") }
                    },
                )
            }
        }
            }
        }
    }
}

@Composable
private fun AppUpdatesSheetContent(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val uriHandler = LocalUriHandler.current
    val update = state.appUpdate
    SettingsSheetHeader(
        { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
        "Обновления приложения",
    )
    Surface(
        color = palette.surfaceAlt,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.borderLight),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                "PozNote Mobile",
                color = palette.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            UpdateInfoRow("Текущая версия", BuildConfig.VERSION_NAME)
            if (update.autoCheck) {
                UpdateInfoRow("Последняя версия", update.latest?.version ?: "—")
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Surface(
        color = palette.surfaceAlt,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.borderLight),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Автоматическая проверка",
                color = palette.text,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (update.autoCheck) "Да" else "Нет",
                color = palette.textMuted,
                fontSize = 12.sp,
            )
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = update.autoCheck,
                onCheckedChange = vm::setAppUpdateAutoCheck,
            )
        }
    }
    if (!update.autoCheck) {
        Spacer(Modifier.height(8.dp))
        Text(
            "Автоматическая проверка отключена. Приложение не будет проверять обновления и показывать предложение обновиться.",
            color = palette.textMuted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )
        Spacer(Modifier.height(8.dp))
        when {
            update.checking -> Text("Проверяем…", color = palette.accent, fontSize = 12.sp)
            update.updateAvailable -> Text(
                "Доступно обновление",
                color = palette.success,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            update.latest != null -> Text("Установлена последняя версия", color = palette.textMuted, fontSize = 11.sp)
        }
        update.error?.let {
            Text(it, color = palette.danger, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = { vm.checkAppUpdate(manual = true) },
            enabled = !update.checking,
        ) {
            Text("Проверить сейчас", fontSize = 12.sp)
        }
        return
    }
    Spacer(Modifier.height(10.dp))
    when {
        update.checking -> Text("Проверяем…", color = palette.accent, fontSize = 12.sp)
        update.updateAvailable -> Text(
            "Доступно обновление",
            color = palette.success,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        update.latest != null -> Text("Установлена последняя версия", color = palette.textMuted, fontSize = 11.sp)
        else -> Text("Релизов пока нет", color = palette.textMuted, fontSize = 11.sp)
    }
    update.error?.let {
        Text(it, color = palette.danger, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    update.downloadError?.let {
        Text(it, color = palette.danger, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    val release = update.latest
    if (update.updateAvailable && release != null) {
        UpdateChangelog(release.notes)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { vm.checkAppUpdate(manual = true) },
                enabled = !update.checking,
            ) {
                Text("Проверить сейчас", fontSize = 12.sp)
            }
            if (release.apkUrl != null) {
                UpdateDownloadButton(
                    update = update,
                    onDownload = vm::downloadAppUpdate,
                    modifier = Modifier.weight(1f),
                )
            } else {
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(release.pageUrl) } },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Открыть на GitHub", fontSize = 12.sp)
                }
            }
        }
    } else {
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = { vm.checkAppUpdate(manual = true) },
            enabled = !update.checking,
        ) {
            Text("Проверить сейчас", fontSize = 12.sp)
        }
    }
}

@Composable
private fun AboutSheetContent(state: AppUiState) {
    val palette = LocalPoznotePalette.current
    val uriHandler = LocalUriHandler.current
    SettingsSheetHeader({ Icon(Icons.Outlined.Info, contentDescription = null) }, "О приложении")
    PoznoteSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            InfoRow("Приложение", "PozNote Mobile")
            InfoRow("Версия", BuildConfig.VERSION_NAME)
            InfoRow("Автор клиента", "Mr712")
            InfoRow("Лицензия", "MIT")
        }
    }
    Spacer(Modifier.height(10.dp))
    Surface(
        color = palette.selection,
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { uriHandler.openUri("https://github.com/byMr712/Poznote-Mobile") },
    ) {
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Исходный код на GitHub",
                color = palette.accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painterResource(R.drawable.ic_github),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    Text(
        "Poznote — проект Timothé Poznanski. Исходный код распространяется по лицензии MIT. " +
            "Этот клиент не связан с автором оригинального проекта.",
        color = palette.textMuted,
        fontSize = 11.sp,
        lineHeight = 17.sp,
    )
}

@Composable
private fun SettingsCard(
    icon: @Composable () -> Unit,
    title: String,
    content: @Composable () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    PoznoteSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppCardIcon { icon() }
                Spacer(Modifier.size(8.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, color = palette.text)
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val palette = LocalPoznotePalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Text(label, color = palette.textMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text(value, color = palette.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ThemeTargetPicker(
    label: String,
    selected: AppTheme,
    options: List<AppTheme>,
    onSelect: (AppTheme) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true }
                .padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, color = palette.text, fontSize = 13.sp)
                Text(selected.label, color = palette.textMuted, fontSize = 11.sp)
            }
            Surface(
                color = themePreview(selected),
                shape = RoundedCornerShape(5.dp),
                modifier = Modifier.size(18.dp),
            ) {}
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        AppDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { theme ->
                val isSelected = theme == selected
                DropdownMenuItem(
                    modifier = Modifier.selectedSurface(isSelected, palette.selection),
                    text = {
                        Text(
                            theme.label,
                            color = if (isSelected) palette.accent else palette.text,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    leadingIcon = {
                        Surface(
                            color = themePreview(theme),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.size(16.dp),
                        ) {}
                    },
                    trailingIcon = {
                        if (isSelected) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = palette.accent)
                        }
                    },
                    onClick = {
                        onSelect(theme)
                        expanded = false
                    },
                )
            }
        }
    }
}

private fun themePreview(theme: AppTheme) = when (theme) {
    AppTheme.SERVER -> androidx.compose.ui.graphics.Color(0xFFF6ECD8)
    AppTheme.SYSTEM -> androidx.compose.ui.graphics.Color(0xFF6B7280)
    AppTheme.LIGHT -> androidx.compose.ui.graphics.Color(0xFFFFFFFF)
    AppTheme.DARK -> androidx.compose.ui.graphics.Color(0xFF252526)
    AppTheme.BLACK -> androidx.compose.ui.graphics.Color(0xFF141821)
    AppTheme.LAVENDER -> androidx.compose.ui.graphics.Color(0xFFF3E3FF)
    AppTheme.SEPIA -> androidx.compose.ui.graphics.Color(0xFFF6ECD8)
    AppTheme.TERMINAL -> androidx.compose.ui.graphics.Color(0xFF041008)
}
