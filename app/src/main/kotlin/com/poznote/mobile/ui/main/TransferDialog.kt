package com.poznote.mobile.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.AlertDialog
import com.poznote.mobile.ui.components.AppPrimaryButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.data.DirectoryProfile
import com.poznote.mobile.data.SavedAccount
import com.poznote.mobile.data.TransferResult
import com.poznote.mobile.i18n.I18n
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.theme.LocalPoznotePalette

/**
 * Sends a note or a folder to another account of the same Poznote instance.
 * Administrators pick an account from the directory and may move or copy;
 * everyone else types a username and sends a copy, which the server does not
 * confirm to exist.
 */
@Composable
fun TransferDialog(
    vm: AppViewModel,
    kind: String,
    itemId: Int,
    itemTitle: String,
    isAdmin: Boolean,
    profiles: List<DirectoryProfile>,
    loading: Boolean,
    sending: Boolean,
    result: TransferResult?,
    error: String?,
    accounts: List<SavedAccount> = emptyList(),
    serverAvailable: Boolean = true,
    onSendToAccount: (SavedAccount) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    var username by remember { mutableStateOf("") }
    var accountQuery by remember { mutableStateOf("") }
    val accountListScroll = rememberScrollState()
    val visibleAccounts = accounts.filter { account ->
        accountQuery.isBlank() ||
            account.username.contains(accountQuery.trim(), ignoreCase = true) ||
            account.server.contains(accountQuery.trim(), ignoreCase = true)
    }
    val accountsNeedScroll = visibleAccounts.size > 3

    LaunchedEffect(Unit) { vm.prepareTransfer() }

    if (result != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Отправлено") },
            text = {
                Column {
                    val recipient = result.recipient?.username.orEmpty()
                    if (recipient.isNotBlank()) {
                        Text("Получатель", color = palette.textMuted, fontSize = 11.sp)
                        Text(recipient, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Заметок", color = palette.textSecondary)
                        Spacer(Modifier.weight(1f))
                        Text("${result.notes}")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Папок", color = palette.textSecondary)
                        Spacer(Modifier.weight(1f))
                        Text("${result.folders}")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (result.delivery == "unconfirmed") {
                            "Копия отправлена."
                        } else {
                            "Доставлено."
                        },
                        color = palette.textSecondary,
                    )
                    if (!result.warning.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(result.warning, color = palette.warning)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text("Готово") }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Отправить на другой аккаунт") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    if (kind == "folder") "Папка" else "Заметка",
                    color = palette.textMuted,
                    fontSize = 11.sp,
                )
                Text(itemTitle, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = palette.borderLight)
                Spacer(Modifier.height(10.dp))

                if (serverAvailable) {
                    Text("Поиск по имени", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    if (loading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                color = palette.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Загрузка аккаунтов…", color = palette.textSecondary)
                        }
                    } else {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Имя пользователя") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            when {
                                !isAdmin -> "Будет отправлена копия. Аккаунт не обязан существовать: сервер это не подтверждает."
                                profiles.isEmpty() -> "Других аккаунтов нет. Введите имя пользователя."
                                else -> "Введите имя пользователя вручную."
                            },
                            color = palette.textMuted,
                            fontSize = 11.sp,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = palette.borderLight)
                    Spacer(Modifier.height(10.dp))
                } else {
                    Text("Поиск по имени", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = accountQuery,
                        onValueChange = { accountQuery = it },
                        label = { Text("Имя аккаунта") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Показывает сохранённые аккаунты по имени.",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = palette.borderLight)
                    Spacer(Modifier.height(10.dp))
                }

                if (kind == "note" && accounts.isNotEmpty()) {
                    Text("Мои аккаунты", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    if (visibleAccounts.isEmpty()) {
                        Text(
                            "Ничего не найдено",
                            color = palette.textMuted,
                            fontSize = 12.sp,
                        )
                    } else {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .then(
                                    if (accountsNeedScroll) {
                                        Modifier
                                            .heightIn(max = 168.dp)
                                            .verticalScroll(accountListScroll)
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            visibleAccounts.forEach { account ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !sending) { onSendToAccount(account) }
                                        .padding(vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (account.isLocal) Icons.Outlined.PhoneAndroid else Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            if (account.isLocal) I18n.translate("Работать локально") else account.username,
                                            fontSize = 13.sp,
                                        )
                                        Text(
                                            if (account.isLocal) {
                                                I18n.translate("Заметки на этом телефоне")
                                            } else {
                                                account.server.removePrefix("https://").removePrefix("http://").trimEnd('/')
                                            },
                                            color = palette.textMuted,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = palette.borderLight)
                    Spacer(Modifier.height(10.dp))
                }

                Text(
                    "Всегда создаётся копия: оригинал остаётся на месте.",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(10.dp))
                if (!serverAvailable && accounts.isEmpty()) {
                    Text(
                        "Нет других аккаунтов. Добавьте аккаунт в меню профиля.",
                        color = palette.textMuted,
                        fontSize = 12.sp,
                    )
                }
                if (!error.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Ошибка", color = palette.danger, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Text(error, color = palette.danger, fontSize = 12.sp)
                    if (serverAvailable && username.isBlank() && !loading) {
                        TextButton(onClick = { vm.prepareTransfer() }) { Text("Повторить") }
                    }
                }
            }
        },
        confirmButton = {
            if (serverAvailable) {
                Button(
                    onClick = {
                        vm.transferToAccount(
                            kind = kind,
                            id = itemId,
                            userId = null,
                            username = username.trim().takeIf { it.isNotBlank() },
                            mode = "copy",
                        )
                    },
                    enabled = !loading && !sending && username.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    if (sending) {
                        CircularProgressIndicator(
                            color = palette.onAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (sending) "Отправка…" else "Скопировать")
                }
            } else {
                TextButton(onClick = onDismiss) { Text("Готово") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}
