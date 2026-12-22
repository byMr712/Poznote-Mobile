package com.poznote.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import com.poznote.mobile.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.R
import com.poznote.mobile.data.serverFeatures
import com.poznote.mobile.ui.main.ArchiveScreen
import com.poznote.mobile.ui.main.AccountsSheet
import com.poznote.mobile.ui.main.DashboardScreen
import com.poznote.mobile.ui.main.Destination
import com.poznote.mobile.ui.main.DiaryScreen
import com.poznote.mobile.ui.main.IconRail
import com.poznote.mobile.ui.main.KanbanScreen
import com.poznote.mobile.ui.main.NotesScreen
import com.poznote.mobile.ui.main.NotesLanding
import com.poznote.mobile.ui.main.RemindersScreen
import com.poznote.mobile.ui.main.SettingsScreen
import com.poznote.mobile.ui.main.SHOW_SHARED_COLLABORATION
import com.poznote.mobile.ui.main.SharedScreen
import com.poznote.mobile.ui.main.SpeedDialScreen
import com.poznote.mobile.ui.main.TagsScreen
import com.poznote.mobile.ui.main.TasksScreen
import com.poznote.mobile.ui.main.TrashScreen
import com.poznote.mobile.ui.theme.AppTheme
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun AppRoot(vm: AppViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
    when {
        state.restored && state.security.locked && state.security.mode != com.poznote.mobile.AppLockMode.OFF ->
            AppLockScreen(state.security, vm)
        !state.restored -> SplashScreen()
        state.session == null || state.addingAccount -> LoginScreen(
            busy = state.loginBusy,
            error = state.loginError,
            initialServer = state.lastServer,
            initialUsername = state.lastUsername,
            otpRequired = state.loginOtpRequired,
            accounts = state.accounts.filterNot { it.isLocal },
            currentKey = state.session?.let { "${it.server}|${it.username}" },
            switching = state.accountSwitching,
            onLogin = vm::login,
            onLocalMode = vm::startLocalMode,
            onCancelOtp = vm::cancelOtp,
            onSwitchAccount = { vm.switchAccount(it) },
            onCancel = if (state.addingAccount) vm::cancelAddAccount else null,
        )
        else -> Box(Modifier.fillMaxSize()) {
            // Keep the list, board or viewer composed underneath the note: its
            // LazyColumn scroll position, expanded folders, search query and
            // landing page survive opening a note and come back unchanged.
            when {
                state.sharedViewer != null -> SharedViewerScreen(state, vm)
                state.boardFolderId != null -> KanbanScreen(state, vm)
                state.draftsOpen -> DraftsScreen(state, vm)
                else -> MainShell(state, vm)
            }
            if (state.selectedNote != null) {
                key(state.noteReloadKey) { NoteScreen(state, vm) }
                if (state.excalidraw != null) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                                    }
                                }
                            },
                    )
                    ExcalidrawScreen(state, vm)
                }
            }
        }
    }
    if (state.restored && !state.security.locked) {
        state.appUpdate.prompt?.let { release ->
            AppUpdateDialog(
                release = release,
                update = state.appUpdate,
                onDismiss = vm::dismissAppUpdatePrompt,
                onDownload = vm::downloadAppUpdate,
            )
        }
    }
    AppToastHost(Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun SplashScreen() {
    val palette = LocalPoznotePalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .appSafeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.poznote_icon),
            contentDescription = "PozNote Mobile",
            modifier = Modifier.size(140.dp),
            contentScale = ContentScale.Fit,
        )
        Spacer(Modifier.height(26.dp))
        CircularProgressIndicator(
            color = palette.accent,
            strokeWidth = 2.dp,
            modifier = Modifier.size(26.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text("Подключаюсь…", color = palette.textMuted, fontSize = 13.sp)
    }
}

@Composable
private fun MainShell(state: com.poznote.mobile.AppUiState, vm: AppViewModel) {
    val palette = LocalPoznotePalette.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var destination by rememberSaveable { mutableStateOf(Destination.NOTES) }
    var lastSessionKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showGraph by rememberSaveable { mutableStateOf(false) }
    var notesLanding by rememberSaveable { mutableStateOf(NotesLanding.TOP.name) }
    var showAccounts by rememberSaveable { mutableStateOf(false) }
    var requestFolderDialog by rememberSaveable { mutableStateOf(false) }
    var returnToOverview by rememberSaveable { mutableStateOf(false) }
    var settingsResetKey by rememberSaveable { mutableStateOf(0) }

    // Switching profiles should not leave the previous account's page open.
    // The first session of a cold start keeps the default page; every later
    // change (another saved account, local mode, a new sign-in) opens Overview.
    val sessionKey = state.session?.let { "${it.server}|${it.username}" }
    LaunchedEffect(sessionKey) {
        if (sessionKey != null && lastSessionKey != null && lastSessionKey != sessionKey) {
            showGraph = false
            notesLanding = NotesLanding.TOP.name
            returnToOverview = false
            showAccounts = false
            destination = Destination.DASHBOARD
        }
        if (sessionKey != null) lastSessionKey = sessionKey
    }

    BackHandler(
        enabled = showGraph || returnToOverview || notesLanding != NotesLanding.TOP.name ||
            destination != Destination.NOTES,
    ) {
        when {
            showGraph -> showGraph = false
            returnToOverview -> {
                returnToOverview = false
                notesLanding = NotesLanding.TOP.name
                destination = Destination.DASHBOARD
            }
            notesLanding != NotesLanding.TOP.name -> notesLanding = NotesLanding.TOP.name
            else -> destination = Destination.NOTES
        }
    }

    BackHandler(enabled = state.sharedWorkspace != null) { vm.closeSharedWorkspace() }

    LaunchedEffect(state.accountError) {
        if (state.accountError != null) showAccounts = true
    }

    LaunchedEffect(destination) {
        when (destination) {
            Destination.TASKS, Destination.DASHBOARD -> vm.loadTasks()
            Destination.TRASH -> vm.loadTrash()
            Destination.ARCHIVE -> vm.loadArchive()
            Destination.DIARY -> vm.loadDiarySettings()
            Destination.REMINDERS -> vm.loadReminders()
            Destination.SPEED_DIAL -> vm.loadSpeedDial()
            else -> Unit
        }
    }

    LaunchedEffect(state.sharedWorkspace?.ownerId, state.sharedWorkspace?.workspace) {
        if (state.sharedWorkspace != null) {
            destination = Destination.NOTES
            notesLanding = NotesLanding.TOP.name
            returnToOverview = false
        }
    }

    LaunchedEffect(state.session?.server, state.session?.username) {
        if (SHOW_SHARED_COLLABORATION) {
            vm.loadMentions()
            vm.loadSharedWithMe()
        }
    }

    LaunchedEffect(state.localMode) {
        if (state.localMode && destination == Destination.SHARED) destination = Destination.NOTES
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, state.session?.username, state.offline, destination) {
        if (state.session == null || state.offline) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var tick = 0
            while (isActive) {
                vm.syncSilently(full = tick % 6 == 0)
                // Keep the "Shared" section current: a note can be shared with
                // this account from the web or another device while the screen
                // stays open.
                if (SHOW_SHARED_COLLABORATION && destination == Destination.SHARED && tick % 6 == 0) {
                    vm.loadMentions()
                    vm.loadSharedWithMe()
                    vm.loadSharedLinks()
                }
                tick++
                delay(5_000L)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .appSafeDrawingPadding(),
    ) {
        IconRail(
            destination = destination,
            theme = state.theme,
            reminderUnread = state.reminderUnread + state.unreadWorkspaceShares.size,
            mentionUnread = if (SHOW_SHARED_COLLABORATION) state.mentionsOpen else 0,
            localMode = state.localMode,
            showRichText = state.serverFeatures.richTextNotes,
            canCreate = state.sharedWorkspace?.readOnly != true,
            onSelect = {
                focusManager.clearFocus()
                keyboardController?.hide()
                showGraph = false
                returnToOverview = false
                if (it == Destination.NOTES) notesLanding = NotesLanding.TOP.name
                // Tapping the rail's gear always returns to the top level of
                // settings, even when a section is already open.
                if (it == Destination.SETTINGS) settingsResetKey++
                destination = it
            },
            onTheme = {
                val concrete = AppTheme.entries.filter { it != AppTheme.SERVER && it != AppTheme.SYSTEM }
                val idx = concrete.indexOf(state.theme)
                val next = if (idx >= 0) concrete[(idx + 1) % concrete.size] else concrete.first()
                vm.setTheme(next)
            },
            onAccounts = { showAccounts = true },
            onCreateNote = {
                vm.createNote(state.serverFeatures.defaultNoteType, null)
            },
            onCreateNoteType = { vm.createNote(it, null) },
            onOpenTemplates = {
                showGraph = false
                destination = Destination.NOTES
                notesLanding = NotesLanding.TOP.name
                vm.openTemplates()
            },
            onCreateFolder = {
                showGraph = false
                destination = Destination.NOTES
                notesLanding = NotesLanding.TOP.name
                requestFolderDialog = true
            },
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            if (showGraph) {
                GraphScreen(
                    state = state,
                    vm = vm,
                    onOpenNote = { vm.openNote(it) },
                    onClose = { showGraph = false },
                )
            } else {
                when (destination) {
                    Destination.DASHBOARD -> DashboardScreen(
                        state = state,
                        vm = vm,
                        onOpenNotes = {
                            notesLanding = NotesLanding.TOP.name
                            destination = Destination.NOTES
                            returnToOverview = true
                        },
                        onOpenFavorites = {
                            notesLanding = NotesLanding.FAVORITES.name
                            destination = Destination.NOTES
                            returnToOverview = true
                        },
                        onOpenTasks = {
                            destination = Destination.TASKS
                            returnToOverview = true
                        },
                        onOpenFolders = {
                            notesLanding = NotesLanding.FOLDERS.name
                            destination = Destination.NOTES
                            returnToOverview = true
                        },
                    )
                    Destination.NOTES -> key(notesLanding) {
                        NotesScreen(
                            state = state,
                            vm = vm,
                            landing = NotesLanding.entries.firstOrNull { it.name == notesLanding } ?: NotesLanding.TOP,
                            onShowAll = { notesLanding = NotesLanding.TOP.name },
                            onOpenGraph = { showGraph = true },
                            openFolderDialog = requestFolderDialog,
                            onFolderDialogConsumed = { requestFolderDialog = false },
                        )
                    }
                    Destination.SPEED_DIAL -> SpeedDialScreen(state, vm)
                    Destination.TASKS -> TasksScreen(state, vm)
                    Destination.DIARY -> DiaryScreen(state, vm)
                    Destination.REMINDERS -> RemindersScreen(state, vm)
                    Destination.SHARED -> SharedScreen(state, vm)
                    Destination.TAGS -> TagsScreen(state, vm)
                    Destination.ARCHIVE -> ArchiveScreen(state, vm) { destination = Destination.NOTES }
                    Destination.TRASH -> TrashScreen(state, vm)
                    Destination.SETTINGS -> key(settingsResetKey) { SettingsScreen(state, vm) }
                }
            }
        }
    }
    if (state.accountSwitching) {
        Box(
            Modifier
                .fillMaxSize()
                .background(palette.background.copy(alpha = 0.88f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp)
                Spacer(Modifier.height(10.dp))
                Text("Переключаю аккаунт…", color = palette.textMuted, fontSize = 13.sp)
            }
        }
    }
    }
    if (showAccounts) {
        AccountsSheet(
            state = state,
            onDismiss = {
                showAccounts = false
                vm.clearAccountError()
            },
            onSelect = { account ->
                showAccounts = false
                vm.switchAccount(account)
            },
            onAdd = {
                showAccounts = false
                vm.beginAddAccount()
            },
        )
    }
}
