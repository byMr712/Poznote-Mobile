package com.poznote.mobile.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.i18n.I18n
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.data.ReminderNotification
import com.poznote.mobile.data.SharedWorkspace
import com.poznote.mobile.data.serverFeatures
import com.poznote.mobile.ui.components.AppEmptyState
import com.poznote.mobile.ui.components.AppScreenHeader
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import com.poznote.mobile.util.DiaryDates
import com.poznote.mobile.util.Plurals

@Composable
fun RemindersScreen(state: AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    LaunchedEffect(Unit) {
        vm.loadReminders()
        vm.loadSharedWithMe()
    }
    var confirmClear by remember { mutableStateOf(false) }

    // "Прочитано" removes the card, so only unread entries are listed.
    val fired = state.reminders.filter { it.state == "fired" && !it.isRead }
    val upcoming = state.reminders.filter { it.state == "upcoming" && !it.isRead }
    val workspaceShares = state.unreadWorkspaceShares
    val unread = state.reminderUnread + workspaceShares.size

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Column(Modifier.fillMaxWidth()) {
            AppScreenHeader(
                title = "Напоминания",
                subtitle = if (unread > 0) {
                    Plurals.unread(unread)
                } else {
                    "Всё прочитано"
                },
                icon = Icons.Outlined.Notifications,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = vm::loadReminders) {
                    Icon(Icons.Outlined.Refresh, contentDescription = I18n.translate("Обновить"), tint = palette.textMuted)
                }
                if (fired.isNotEmpty()) {
                    TextButton(onClick = { confirmClear = true }) {
                        Text("Очистить все", color = palette.textMuted, fontSize = 12.sp)
                    }
                }
            }
        }

        if (fired.isEmpty() && upcoming.isEmpty() && workspaceShares.isEmpty()) {
            AppEmptyState(
                title = "Оповещений нет",
                text = "Здесь появятся напоминания и пространства, которыми с вами поделились.",
                icon = Icons.Outlined.Notifications,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (workspaceShares.isNotEmpty()) {
                    item { SectionLabel("Общие пространства") }
                    items(workspaceShares, key = { "shared-workspace-${it.ownerId}-${it.workspace}" }) { share ->
                        WorkspaceShareCard(
                            share = share,
                            onOpen = {
                                vm.markWorkspaceShareSeen(share)
                                val ownerId = share.ownerId
                                if (state.serverFeatures.sharedWorkspaceApi && ownerId != null && ownerId > 0) {
                                    vm.openSharedWorkspace(
                                        ownerId = ownerId,
                                        ownerName = share.ownerName,
                                        workspace = share.workspace,
                                        readOnly = share.readOnly,
                                    )
                                }
                            },
                            onRead = { vm.markWorkspaceShareSeen(share) },
                        )
                    }
                }
                if (fired.isNotEmpty()) {
                    items(fired, key = { "fired-${it.id}" }) { item ->
                        ReminderCard(
                            item = item,
                            onOpen = {
                                vm.markReminderRead(item.id)
                                item.noteId?.let(vm::openNote)
                            },
                            onRead = { vm.markReminderRead(item.id) },
                        )
                    }
                }
                if (upcoming.isNotEmpty()) {
                    item { SectionLabel("Предстоящие") }
                    items(upcoming, key = { "upcoming-${it.id}" }) { item ->
                        ReminderCard(
                            item = item,
                            onOpen = { item.noteId?.let(vm::openNote) },
                            onRead = { vm.markReminderRead(item.id) },
                        )
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Очистить все?") },
            text = { Text("Все оповещения будут удалены.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.dismissAllReminders()
                }) {
                    Text("Очистить", color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalPoznotePalette.current
    Text(
        text,
        color = palette.textSecondary,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun WorkspaceShareCard(
    share: SharedWorkspace,
    onOpen: () -> Unit,
    onRead: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    PoznoteSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Group,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "С вами поделились пространством",
                    color = palette.textMuted,
                    fontSize = 10.sp,
                )
                Text(
                    share.workspace,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        share.ownerName?.let { "@$it" },
                        if (share.readOnly) "только чтение" else null,
                    ).joinToString(" · "),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            TextButton(onClick = onRead) {
                Text("Прочитано", color = palette.accent, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun ReminderCard(
    item: ReminderNotification,
    onOpen: () -> Unit,
    onRead: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    PoznoteSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!item.isRead && item.state == "fired") {
                        Text(
                            "●",
                            color = palette.accent,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(end = 5.dp),
                        )
                    }
                    Text(
                        item.displayTitle,
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    listOfNotNull(
                        item.workspace,
                        DiaryDates.formatReminderTime(item.triggerAt).takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 3.dp),
                )
                if (!item.recurrence.isNullOrBlank()) {
                    Text(
                        I18n.tr("Повтор: {0}", item.recurrence),
                        color = palette.textSubtle,
                        fontSize = 10.sp,
                    )
                }
            }
            TextButton(onClick = onRead) {
                Text("Прочитано", color = palette.accent, fontSize = 11.sp)
            }
        }
    }
}
