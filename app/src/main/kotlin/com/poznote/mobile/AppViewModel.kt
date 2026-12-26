package com.poznote.mobile

import com.poznote.mobile.ui.AppToast

import android.app.Application
import android.content.Intent
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import android.text.Html
import androidx.core.content.FileProvider
import androidx.biometric.BiometricManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.poznote.mobile.BuildConfig
import com.poznote.mobile.data.ApiClient
import com.poznote.mobile.data.ApiException
import com.poznote.mobile.data.AppPasswordEntry
import com.poznote.mobile.data.AppRelease
import com.poznote.mobile.data.AppLockPolicy
import com.poznote.mobile.data.AppUpdateChecker
import com.poznote.mobile.data.Attachment
import com.poznote.mobile.data.Backlink
import com.poznote.mobile.data.BacklinkMention
import com.poznote.mobile.data.BackupFile
import com.poznote.mobile.data.DiarySettings
import com.poznote.mobile.data.DirectoryProfile
import com.poznote.mobile.data.Folder
import com.poznote.mobile.data.GitSyncStatus
import com.poznote.mobile.data.GraphEdge
import com.poznote.mobile.data.HtmlToMarkdown
import com.poznote.mobile.data.GraphFolder
import com.poznote.mobile.data.GraphNode
import com.poznote.mobile.data.GraphResponse
import com.poznote.mobile.data.LocalStore
import com.poznote.mobile.data.LocalBackup
import com.poznote.mobile.data.LocalCrypto
import com.poznote.mobile.data.SecurityPin
import com.poznote.mobile.data.Mention
import com.poznote.mobile.data.MediaCache
import com.poznote.mobile.data.Note
import com.poznote.mobile.data.NoteReminder
import com.poznote.mobile.data.NoteSummary
import com.poznote.mobile.data.ReminderNotification
import com.poznote.mobile.data.SavedAccount
import com.poznote.mobile.data.LOCAL_ACCOUNT_SERVER
import com.poznote.mobile.data.LinkShare
import com.poznote.mobile.data.Session
import com.poznote.mobile.data.ShareState
import com.poznote.mobile.data.SharedItem
import com.poznote.mobile.data.SharedWorkspace
import com.poznote.mobile.data.Snapshot
import com.poznote.mobile.data.SessionStore
import com.poznote.mobile.data.Subtask
import com.poznote.mobile.data.TaskItem
import com.poznote.mobile.data.TaskNote
import com.poznote.mobile.data.TransferResult
import com.poznote.mobile.data.TransferRecipient
import com.poznote.mobile.data.UpdateNoteResult
import com.poznote.mobile.data.TrashNote
import com.poznote.mobile.data.UserProfile
import com.poznote.mobile.data.FileCache
import com.poznote.mobile.data.Workspace
import com.poznote.mobile.data.WorkspaceSharesResponse
import com.poznote.mobile.data.serverFeatures
import com.poznote.mobile.i18n.I18n
import com.poznote.mobile.notifications.ReminderScheduler
import com.poznote.mobile.ui.theme.AppTheme
import com.poznote.mobile.util.DiaryDates
import com.poznote.mobile.util.ChecklistParser
import com.poznote.mobile.util.SearchText
import com.poznote.mobile.util.ExcalidrawParser
import com.poznote.mobile.util.ReceivedTransfers
import com.poznote.mobile.util.SystemTheme
import com.poznote.mobile.util.ThreeWayMerge
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate

private const val SPEED_DIAL_TAG = "speed-dial"
private const val APP_UPDATE_NOTICE_INTERVAL_MS = 24L * 60 * 60 * 1000

data class ExcalidrawSession(
    val noteId: Int,
    val workspace: String?,
    val diagramId: String,
    val json: String,
)

data class AppUpdateState(
    val autoCheck: Boolean = true,
    val checking: Boolean = false,
    val latest: AppRelease? = null,
    val updateAvailable: Boolean = false,
    val prompt: AppRelease? = null,
    val error: String? = null,
    val downloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadError: String? = null,
)

data class CacheSyncState(
    val running: Boolean = false,
    val progress: Float = 0f,
    val status: String = "",
    val manual: Boolean = false,
    val completed: Boolean = false,
    val error: String? = null,
)

enum class AppLockMode {
    OFF,
    PIN,
    BOTH;

    companion object {
        fun fromName(value: String?): AppLockMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: OFF
    }
}

data class SecurityState(
    val mode: AppLockMode = AppLockMode.OFF,
    val timeoutSec: Int = 30,
    val pinSet: Boolean = false,
    val biometricAvailable: Boolean = false,
    val locked: Boolean = false,
    val encryptCache: Boolean = true,
    val keyLost: Boolean = false,
)

data class ServerToolsState(
    val backups: List<BackupFile> = emptyList(),
    val backupsLoading: Boolean = false,
    val backupsBusy: Boolean = false,
    val backupsError: String? = null,
    val backupsMessage: String? = null,
    val git: GitSyncStatus? = null,
    val gitLoading: Boolean = false,
    val gitBusy: Boolean = false,
    val gitError: String? = null,
    val gitMessage: String? = null,
    val profile: UserProfile? = null,
    val profileSaving: Boolean = false,
    val profileError: String? = null,
    val profileMessage: String? = null,
    val hasCustomPassword: Boolean? = null,
    val appPasswords: List<AppPasswordEntry> = emptyList(),
    val appPasswordsLoading: Boolean = false,
    val appPasswordsError: String? = null,
    val appPasswordsOtpRequired: Boolean = false,
    val newAppPasswordSecret: String? = null,
    val updateMessage: String? = null,
    val updateLoading: Boolean = false,
    val exportMessage: String? = null,
    val exportBusy: Boolean = false,
)

data class SharedWorkspaceScope(
    val ownerId: Int,
    val ownerName: String?,
    val workspace: String,
    val readOnly: Boolean,
)

sealed interface SharedViewer {
    data class NoteView(
        val note: Note,
        val ownerName: String?,
        val fallbackUrl: String?,
        val folderToken: String? = null,
    ) : SharedViewer

    data class FolderView(
        val folder: Folder,
        val folders: List<Folder>,
        val notes: List<NoteSummary>,
        val ownerName: String?,
        val token: String,
        val fallbackUrl: String?,
    ) : SharedViewer
}

data class AppUiState(
    val restored: Boolean = false,
    val session: Session? = null,
    val localMode: Boolean = false,
    val accounts: List<SavedAccount> = emptyList(),
    val accountSwitching: Boolean = false,
    val accountError: String? = null,
    val addingAccount: Boolean = false,
    val loginBusy: Boolean = false,
    val loginError: String? = null,
    val loginOtpRequired: Boolean = false,
    val theme: AppTheme = AppTheme.SERVER,
    val systemDark: Boolean = false,
    val dayTheme: AppTheme = AppTheme.SEPIA,
    val nightTheme: AppTheme = AppTheme.BLACK,
    val serverTheme: AppTheme = AppTheme.SEPIA,
    val codeBlockLineNumbers: Boolean = false,
    val codeBlockWordWrap: Boolean = true,
    val appUpdate: AppUpdateState = AppUpdateState(),
    val cacheSync: CacheSyncState = CacheSyncState(),
    val autoSyncAllCache: Boolean = false,
    val security: SecurityState = SecurityState(),
    val language: String = "en",
    val languageMode: String = "auto",
    val serverLanguage: String? = null,
    val lastServer: String = "",
    val lastUsername: String = "",
    val workspaces: List<Workspace> = emptyList(),
    val workspace: String? = null,
    val sharedWorkspace: SharedWorkspaceScope? = null,
    val sharedViewer: SharedViewer? = null,
    val sharedViewerLoading: Boolean = false,
    val sharedViewerError: String? = null,
    val sharedViewerFallbackUrl: String? = null,
    val folders: List<Folder> = emptyList(),
    val counts: Map<Int, Int> = emptyMap(),
    val notes: List<NoteSummary> = emptyList(),
    val tags: List<String> = emptyList(),
    val tasks: List<TaskNote> = emptyList(),
    val trash: List<TrashNote> = emptyList(),
    val searchResults: List<NoteSummary>? = null,
    val searchQuery: String = "",
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val listError: String? = null,
    val selectedNote: Note? = null,
    val selectedAttachments: List<Attachment> = emptyList(),
    val selectedTasks: List<TaskItem> = emptyList(),
    val noteLoading: Boolean = false,
    val noteError: String? = null,
    val saving: Boolean = false,
    val saveError: String? = null,
    val lastSavedAt: Long? = null,
    val draftNotice: Boolean = false,
    val conflictMessage: String? = null,
    val serverVersion: String? = null,
    val serverUpdateAvailable: Boolean = false,
    val offline: Boolean = false,
    val shareSubject: String? = null,
    val shareText: String? = null,
    val boardFolderId: Int? = null,
    val diarySettings: DiarySettings = DiarySettings(),
    val diaryLoading: Boolean = false,
    val selectedReminder: NoteReminder? = null,
    val reminders: List<ReminderNotification> = emptyList(),
    val reminderUnread: Int = 0,
    val seenWorkspaceShares: Set<String> = emptySet(),
    val remindersLoading: Boolean = false,
    val pendingNoteId: Int? = null,
    val snapshots: List<Snapshot> = emptyList(),
    val snapshotsLoading: Boolean = false,
    val snapshotsCurrentHash: String? = null,
    val snapshotDetail: Snapshot? = null,
    val snapshotDetailLoading: Boolean = false,
    val share: ShareState? = null,
    val shareLoading: Boolean = false,
    val shareSaving: Boolean = false,
    val shareError: String? = null,
    val shareProfiles: List<DirectoryProfile> = emptyList(),
    val shareProfilesLoading: Boolean = false,
    val shareProfilesError: String? = null,
    val folderShare: ShareState? = null,
    val folderShareLoading: Boolean = false,
    val folderShareSaving: Boolean = false,
    val folderShareError: String? = null,
    val offlineNoteIds: Set<Int> = emptySet(),
    val offlineFolderIds: Set<Int> = emptySet(),
    val backlinks: List<Backlink> = emptyList(),
    val backlinksLoading: Boolean = false,
    val backlinksError: String? = null,
    val graph: GraphResponse? = null,
    val graphLoading: Boolean = false,
    val graphError: String? = null,
    val speedDial: List<NoteSummary> = emptyList(),
    val speedDialLoading: Boolean = false,
    val speedDialError: String? = null,
    val mentions: List<Mention> = emptyList(),
    val mentionsOpen: Int = 0,
    val mentionsLoading: Boolean = false,
    val mentionsError: String? = null,
    val sharedItems: List<SharedItem> = emptyList(),
    val sharedWorkspaces: List<SharedWorkspace> = emptyList(),
    val receivedNotes: List<NoteSummary> = emptyList(),
    val sharedLoading: Boolean = false,
    val sharedError: String? = null,
    val workspaceShares: WorkspaceSharesResponse? = null,
    val workspaceSharesLoading: Boolean = false,
    val workspaceSharesSaving: Boolean = false,
    val workspaceSharesError: String? = null,
    val workspaceShareProfiles: List<DirectoryProfile> = emptyList(),
    val workspaceShareProfilesLoading: Boolean = false,
    val workspaceShareName: String? = null,
    val linkShares: List<LinkShare> = emptyList(),
    val linksWorkspace: String? = null,
    val linksLoading: Boolean = false,
    val linksError: String? = null,
    val linksAuthExpired: Boolean = false,
    val draftsOpen: Boolean = false,
    val drafts: List<FileCache.Draft> = emptyList(),
    val draftsLoading: Boolean = false,
    val draftsSyncing: Boolean = false,
    val draftsMessage: String? = null,
    val conflictDraft: FileCache.Draft? = null,
    val conflictNote: Note? = null,
    val conflictLoading: Boolean = false,
    val conflictError: String? = null,
    val excalidraw: ExcalidrawSession? = null,
    val excalidrawSaving: Boolean = false,
    val excalidrawError: String? = null,
    val noteReloadKey: Int = 0,
    val noteDirty: Boolean = false,
    val sortMode: String = "updated_desc",
    val tagColors: Map<String, String> = emptyMap(),
    val archiveNotes: List<NoteSummary> = emptyList(),
    val archiveLoading: Boolean = false,
    val archiveError: String? = null,
    val templates: List<NoteSummary> = emptyList(),
    val templatesLoading: Boolean = false,
    val templatesOpen: Boolean = false,
    val templatesError: String? = null,
    val kanbanCompleted: Map<Int, Boolean> = emptyMap(),
    val pinnedFolders: Set<Int> = emptySet(),
    val favoriteFolders: Set<Int> = emptySet(),
    val transferAdmin: Boolean = false,
    val transferProfiles: List<DirectoryProfile> = emptyList(),
    val transferLoading: Boolean = false,
    val transferSending: Boolean = false,
    val transferResult: TransferResult? = null,
    val transferError: String? = null,
    val tools: ServerToolsState = ServerToolsState(),
) {
    val isLoggedIn: Boolean get() = session != null
    val unreadWorkspaceShares: List<SharedWorkspace>
        get() {
            val current = session ?: return emptyList()
            return sharedWorkspaces.filter { share ->
                val owner = share.ownerId ?: return@filter true
                "${current.server}|${current.username}|$owner|${share.workspace}" !in seenWorkspaceShares
            }
        }
    val activeTheme: AppTheme
        get() = when (theme) {
            AppTheme.SYSTEM -> if (systemDark) nightTheme else dayTheme
            AppTheme.SERVER -> when (serverTheme) {
                AppTheme.SYSTEM -> if (systemDark) nightTheme else dayTheme
                AppTheme.SERVER -> AppTheme.SEPIA
                else -> serverTheme
            }
            else -> theme
        }
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SessionStore(application)
    private val cache = FileCache(application)
    private val localStore = LocalStore(application)
    private var api: ApiClient? = null
    /** The normal account client, kept while a shared workspace is open. */
    private var mainApi: ApiClient? = null
    private var saveJob: kotlinx.coroutines.Job? = null
    private var localLoadJob: kotlinx.coroutines.Job? = null
    private var localLoadToken: Int = 0
    private var searchJob: kotlinx.coroutines.Job? = null
    private var cacheSyncJob: Job? = null
    private var serverUpdateCheckedVersion: String? = null
    private var openNoteToken: Int = 0
    private var lastBackgroundAt: Long = 0L
    /** Last reading position per note, as a 0..1 fraction of the scroll range. */
    private val noteScrollPositions = mutableMapOf<String, Float>()
    /** First visible row of a task-list note when it was last closed. */
    private val noteTaskScrollIndices = mutableMapOf<String, Int>()

    /**
     * A lock mode without a PIN would make the app impossible to open. If the
     * hash disappeared (restored prefs, manual edit), fall back to no lock.
     */
    private val initialSecurity: SecurityState = run {
        val storedMode = AppLockMode.fromName(store.appLockMode)
        val pinSet = !store.appLockPinHash.isNullOrBlank()
        val mode = if (storedMode != AppLockMode.OFF && !pinSet) AppLockMode.OFF else storedMode
        if (mode != storedMode) store.appLockMode = mode.name
        SecurityState(
            mode = mode,
            timeoutSec = store.appLockTimeoutSec,
            pinSet = pinSet,
            biometricAvailable = biometricAvailable(),
            locked = mode != AppLockMode.OFF,
            encryptCache = store.encryptLocalCache,
            keyLost = LocalCrypto.consumeKeyLost(application),
        )
    }

    private val _state = MutableStateFlow(
        AppUiState(
            theme = store.theme,
            systemDark = systemIsDark(),
            dayTheme = store.dayTheme,
            nightTheme = store.nightTheme,
            serverTheme = store.serverTheme,
            codeBlockLineNumbers = store.codeBlockLineNumbers,
            codeBlockWordWrap = store.codeBlockWordWrap,
            appUpdate = AppUpdateState(autoCheck = store.autoAppUpdateCheck),
            autoSyncAllCache = store.autoSyncAllCache,
            security = initialSecurity,
            sortMode = store.noteSort,
            kanbanCompleted = store.kanbanCompleted.associateWith { true },
            pinnedFolders = store.pinnedFolders,
            favoriteFolders = store.favoriteFolders,
            seenWorkspaceShares = store.seenWorkspaceShares,
            restored = false,
        ),
    )
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private fun systemIsDark(): Boolean = SystemTheme.isDark(getApplication())

    private fun systemLanguage(): String {
        val locales = getApplication<Application>().resources.configuration.locales
        val tag = if (locales.isEmpty) {
            java.util.Locale.getDefault().toLanguageTag()
        } else {
            locales[0].toLanguageTag()
        }
        return I18n.normalize(tag)
    }

    private fun showToast(message: String) {
        viewModelScope.launch {
            AppToast.show(I18n.translate(message))
        }
    }

    private val connectivity = application.getSystemService(ConnectivityManager::class.java)

    private fun hasNetwork(): Boolean = connectivity?.activeNetwork != null

    private fun markOffline() {
        api?.offline = true
        _state.update { it.copy(offline = true, loading = false, refreshing = false) }
        val workspace = _state.value.workspace ?: return
        viewModelScope.launch { loadCached(workspace) }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val client = api ?: return
            viewModelScope.launch {
                // A network being available does not mean our server is reachable.
                client.offline = false
                val versionResponse = runCatching { client.version() }.getOrNull()
                if (versionResponse == null) {
                    markOffline()
                    return@launch
                }
                versionResponse.currentVersion?.let { version ->
                    store.serverVersion = version
                    _state.update { it.copy(serverVersion = version) }
                    checkServerUpdate(version)
                }
                _state.update { it.copy(offline = false) }
                if (_state.value.draftsSyncing) return@launch
                if (cache.listDrafts().isNotEmpty()) {
                    syncDraftsInternal(skipNoteId = _state.value.selectedNote?.id)
                }
                syncSilently(full = true)
            }
        }

        override fun onLost(network: Network) {
            if (_state.value.session != null) markOffline()
        }

        override fun onUnavailable() {
            if (_state.value.session != null) markOffline()
        }
    }

    init {
        val manual = if (store.languageMode == "manual") store.manualLanguage else null
        I18n.setLanguage(manual ?: systemLanguage())
        _state.update {
            it.copy(
                language = I18n.currentLanguage,
                languageMode = store.languageMode,
                serverLanguage = store.serverLanguage,
                lastServer = store.lastServer.orEmpty(),
                lastUsername = store.lastUsername.orEmpty(),
                serverVersion = store.serverVersion,
            )
        }
        _state.update { it.copy(accounts = buildAccounts()) }
        if (store.localMode) {
            restoreLocalSession()
        } else {
            restoreSession()
        }
        runCatching { connectivity?.registerDefaultNetworkCallback(networkCallback) }
        checkAppUpdate()
        viewModelScope.launch(Dispatchers.IO) {
            cache.migrateEncryption()
            cleanupUpdateCache()
        }
    }

    override fun onCleared() {
        runCatching { connectivity?.unregisterNetworkCallback(networkCallback) }
        super.onCleared()
    }

    fun startLocalMode() {
        cacheSyncJob?.cancel()
        cacheSyncJob = null
        store.localMode = true
        if (_state.value.localMode && _state.value.session != null) {
            // Already working locally: adding a local account is just a return
            // to the main screen, without resetting or reloading anything.
            _state.update { it.copy(addingAccount = false, loginBusy = false, loginError = null) }
            return
        }
        _state.update { it.copy(addingAccount = false) }
        restoreLocalSession()
    }

    private fun localAccount(): SavedAccount = SavedAccount(
        server = LOCAL_ACCOUNT_SERVER,
        username = "local",
        userId = 1,
        secret = "",
    )

    private fun buildAccounts(): List<SavedAccount> {
        val local = localAccount()
        val servers = store.accounts()
            .filterNot { it.isLocal }
            .sortedBy { "${it.server.lowercase()}|${it.username.lowercase()}" }
        return buildList {
            add(local)
            addAll(servers)
            val current = _state.value.session
            if (current != null && !_state.value.localMode &&
                none { it.server == current.server && it.username == current.username }
            ) {
                add(SavedAccount(current.server, current.username, current.userId, current.password))
            }
        }
    }

    private fun currentAccountKey(): String? =
        if (_state.value.localMode) LOCAL_ACCOUNT_SERVER
        else _state.value.session?.let { "${it.server}|${it.username}" }

    fun beginAddAccount() {
        _state.update {
            it.copy(
                addingAccount = true,
                loginBusy = false,
                loginError = null,
                loginOtpRequired = false,
            )
        }
    }

    fun cancelAddAccount() {
        _state.update {
            it.copy(
                addingAccount = false,
                loginBusy = false,
                loginError = null,
                loginOtpRequired = false,
            )
        }
    }

    fun clearAccountError() {
        _state.update { it.copy(accountError = null) }
    }

    fun switchAccount(account: SavedAccount) {
        if (_state.value.accountSwitching) return
        if (_state.value.sharedWorkspace != null) {
            api = mainApi
            _state.update {
                it.copy(
                    sharedWorkspace = null,
                    sharedViewer = null,
                    sharedViewerError = null,
                    sharedViewerFallbackUrl = null,
                    selectedNote = null,
                )
            }
        }
        if (account.isLocal) {
            if (!_state.value.localMode) {
                startLocalMode()
            }
            return
        }
        val current = _state.value
        if (!current.localMode && current.session?.server == account.server &&
            current.session.username == account.username
        ) {
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(accountSwitching = true, accountError = null, addingAccount = false) }
            try {
                val client = ApiClient(account.server, account.username, account.secret, account.userId)
                client.onOffline = { markOffline() }
                val user = client.login()
                applyServerLanguage(user.language)
                applyServerTheme(client)
                applyServerCodeBlockSettings(client)
                val session = Session(account.server, account.username, account.secret, user.id)
                store.save(session)
                store.localMode = false
                ReminderScheduler.migrateLegacy(getApplication(), ReminderScheduler.SERVER_SCOPE)
                api = client
                mainApi = client
                val workspaces = client.workspaces()
                cache.saveWorkspaces(workspaces)
                val accountKey = "${account.server}|${account.username}"
                val workspace = chooseServerWorkspace(client, workspaces, accountKey)
                rememberWorkspace(workspace, accountKey)
                _state.update {
                    it.copy(
                        localMode = false,
                        session = session,
                        accountSwitching = false,
                        accountError = null,
                        loginError = null,
                        workspaces = workspaces,
                        workspace = workspace,
                        folders = emptyList(),
                        notes = emptyList(),
                        tags = emptyList(),
                        selectedNote = null,
                        selectedAttachments = emptyList(),
                        selectedTasks = emptyList(),
                        selectedReminder = null,
                        boardFolderId = null,
                        draftsOpen = false,
                        offline = false,
                        sharedItems = emptyList(),
                        sharedWorkspaces = emptyList(),
                        sharedLoading = false,
                        sharedError = null,
                        linkShares = emptyList(),
                        linksWorkspace = null,
                        linksLoading = false,
                        linksError = null,
                        lastServer = account.server,
                        lastUsername = account.username,
                    )
                }
                _state.update { it.copy(accounts = buildAccounts()) }
                if (workspace != null) {
                    loadWorkspace(workspace, initial = true)
                    flushPendingNote()
                }
                if (cache.listDrafts().isNotEmpty()) syncDrafts()
                autoSyncAllCacheIfEnabled()
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        accountSwitching = false,
                        accountError = (e as? ApiException)?.message ?: e.message
                            ?: "Не удалось переключить аккаунт",
                    )
                }
            }
        }
    }

    private fun restoreLocalSession() {
        viewModelScope.launch {
            api = null
            mainApi = null
            val default = localStore.ensureDefaultWorkspace()
            val workspaces = localStore.workspaces()
            val workspaceName = workspaceFor(LOCAL_ACCOUNT_SERVER)
                ?.takeIf { name -> workspaces.any { it.name == name } } ?: default.name
            rememberWorkspace(workspaceName, LOCAL_ACCOUNT_SERVER)
            val language = if (store.languageMode == "manual") {
                I18n.normalize(store.manualLanguage)
            } else {
                systemLanguage()
            }
            I18n.setLanguage(language)
            _state.update {
                it.copy(
                    restored = true,
                    localMode = true,
                    language = language,
                    languageMode = store.languageMode,
                    session = Session("local://poznote", "local", "", 1),
                    workspaces = workspaces,
                    workspace = workspaceName,
                    offline = true,
                    sharedItems = emptyList(),
                    sharedWorkspaces = emptyList(),
                    sharedLoading = false,
                    sharedError = null,
                    linkShares = emptyList(),
                    linksWorkspace = null,
                    linksLoading = false,
                    linksError = null,
                    loginBusy = false,
                    loginError = null,
                    listError = null,
                    loading = true,
                )
            }
            loadLocalWorkspace(workspaceName)
            _state.update { it.copy(accounts = buildAccounts()) }
            ReminderScheduler.migrateLegacy(getApplication(), ReminderScheduler.LOCAL_SCOPE)
            if (_state.value.shareText != null) createShareNote()
        }
    }

    fun exitLocalMode() {
        store.localMode = false
        localLoadJob?.cancel()
        localLoadToken++
        searchJob?.cancel()
        api = null
        mainApi = null
        _state.update {
            it.copy(
                localMode = false,
                session = null,
                selectedNote = null,
                selectedAttachments = emptyList(),
                selectedTasks = emptyList(),
                selectedReminder = null,
                workspaces = emptyList(),
                workspace = null,
                folders = emptyList(),
                notes = emptyList(),
                tags = emptyList(),
                loading = false,
                refreshing = false,
                listError = null,
            )
        }
    }

    private data class LocalWorkspaceData(
        val folders: List<Folder>,
        val notes: List<NoteSummary>,
        val tags: List<String>,
        val counts: Map<Int, Int>,
        val tagColors: Map<String, String>,
    )

    private fun loadLocalWorkspace(workspace: String) {
        val token = ++localLoadToken
        localLoadJob?.cancel()
        rememberWorkspace(workspace, LOCAL_ACCOUNT_SERVER)
        val sortMode = _state.value.sortMode
        localLoadJob = viewModelScope.launch {
            val data = withContext(Dispatchers.IO) {
                LocalWorkspaceData(
                    folders = localStore.folders(workspace),
                    notes = localStore.notes(workspace, sortMode),
                    tags = localStore.tags(workspace),
                    counts = localStore.folderCounts(workspace),
                    tagColors = cache.loadTagColors(),
                )
            }
            if (token != localLoadToken || _state.value.workspace != workspace) return@launch
            _state.update {
                it.copy(
                    localMode = true,
                    workspace = workspace,
                    folders = data.folders,
                    notes = data.notes,
                    tags = data.tags,
                    tagColors = data.tagColors,
                    counts = data.counts,
                    loading = false,
                    refreshing = false,
                    listError = null,
                    offline = true,
                )
            }
        }
    }

    private fun sortLocalNotes(notes: List<NoteSummary>, sortMode: String): List<NoteSummary> =
        when (com.poznote.mobile.util.NoteListSort.normalizeSort(sortMode)) {
            "created_desc" -> notes.sortedByDescending { it.created ?: "" }
            "heading_asc" -> notes.sortedBy { it.heading.lowercase() }
            "manual" -> notes.sortedBy { it.displayOrder }
            else -> notes.sortedByDescending { it.updated ?: "" }
        }

    private val localGson = Gson()
    private val localExportGson = com.google.gson.GsonBuilder().disableHtmlEscaping().create()
    private val localTasksType = object : TypeToken<List<TaskItem>>() {}.type

    private fun localTasksFor(noteId: Int): List<TaskItem> =
        parseLocalTasksContent(localStore.note(noteId)?.content.orEmpty())

    private fun parseLocalTasksContent(content: String): List<TaskItem> {
        if (content.isBlank()) return emptyList()
        return runCatching {
            localGson.fromJson<List<TaskItem>>(content, localTasksType).orEmpty()
        }.getOrElse { parseLocalTaskLines(content) }
    }

    private fun parseLocalTaskLines(content: String): List<TaskItem> =
        content.lineSequence().mapNotNull { line ->
            val match = Regex("""^\s*[-*]\s+\[([ xX])]\s+(.+)$""").find(line) ?: return@mapNotNull null
            TaskItem(
                id = java.math.BigDecimal.valueOf((line.hashCode().toLong() and 0x7fffffffL) + 1),
                text = match.groupValues[2].trim(),
                completed = match.groupValues[1].equals("x", ignoreCase = true),
            )
        }.toList()

    private fun saveLocalTasks(noteId: Int, tasks: List<TaskItem>) {
        localStore.updateNoteContent(noteId, localGson.toJson(tasks))
        _state.update { it.copy(selectedTasks = tasks, saveError = null) }
        _state.value.workspace?.let {
            loadLocalWorkspace(it)
            loadTasks()
        }
    }

    private fun updateLocalTask(noteId: Int, taskId: String, transform: (TaskItem) -> TaskItem) {
        val tasks = localTasksFor(noteId)
        val updated = tasks.map { if (it.idText == taskId) transform(it) else it }
        saveLocalTasks(noteId, updated)
    }

    private fun nextTaskId(tasks: List<TaskItem>): java.math.BigDecimal {
        val max = tasks.mapNotNull { it.id?.toLong() }.maxOrNull() ?: 0L
        return java.math.BigDecimal.valueOf(max + 1)
    }

    private fun restoreSession() {
        viewModelScope.launch {
            val saved = store.load()
            if (saved == null) {
                _state.update { it.copy(restored = true) }
                return@launch
            }
            val client = ApiClient(saved.server, saved.username, saved.password, saved.userId)
            client.onOffline = { markOffline() }
            api = client
            mainApi = client
            store.lastServer = saved.server
            store.lastUsername = saved.username
            try {
                val user = client.login()
                applyServerLanguage(user.language)
                applyServerTheme(client)
                applyServerCodeBlockSettings(client)
                store.localMode = false
                ReminderScheduler.migrateLegacy(getApplication(), ReminderScheduler.SERVER_SCOPE)
                val workspaces = client.workspaces()
                cache.saveWorkspaces(workspaces)
                val accountKey = "${saved.server}|${saved.username}"
                val workspace = chooseServerWorkspace(client, workspaces, accountKey)
                rememberWorkspace(workspace, accountKey)
                _state.update {
                    it.copy(
                        restored = true,
                        localMode = false,
                        session = saved,
                        workspaces = workspaces,
                        workspace = workspace,
                        folders = emptyList(),
                        notes = emptyList(),
                        tags = emptyList(),
                        selectedNote = null,
                        selectedAttachments = emptyList(),
                        selectedTasks = emptyList(),
                        selectedReminder = null,
                        loginError = null,
                        lastServer = saved.server,
                        lastUsername = saved.username,
                    )
                }
                _state.update { it.copy(accounts = buildAccounts()) }
                if (workspace != null) {
                    loadWorkspace(workspace, initial = true)
                    flushPendingNote()
                }
                if (cache.listDrafts().isNotEmpty()) syncDrafts()
                autoSyncAllCacheIfEnabled()
                if (_state.value.shareText != null) createShareNote()
            } catch (e: ApiException) {
                if (e.statusCode == 401 || e.statusCode == 403) {
                    val savedAccounts = store.accounts()
                    store.clear()
                    savedAccounts.forEach { store.saveAccount(it) }
                    store.lastServer = saved.server
                    store.lastUsername = saved.username
                    _state.update {
                        it.copy(
                            restored = true,
                            session = null,
                            loginError = if (e.otpRequired) null else e.message,
                            loginOtpRequired = e.otpRequired,
                            lastServer = saved.server,
                            lastUsername = saved.username,
                        )
                    }
                    _state.update { it.copy(accounts = buildAccounts()) }
                } else {
                    // Keep the saved session for offline reading.
                    val cachedWorkspaces = cache.loadWorkspaces()
                    val accountKey = "${saved.server}|${saved.username}"
                    val ws = workspaceFor(accountKey)
                        ?.takeIf { name -> cachedWorkspaces.isEmpty() || cachedWorkspaces.any { it.name == name } }
                        ?: cachedWorkspaces.firstOrNull()?.name
                        ?: workspaceFor(accountKey)
                    _state.update {
                        it.copy(
                            restored = true,
                            session = saved,
                            workspaces = cachedWorkspaces,
                            workspace = ws,
                            offline = true,
                            listError = e.message,
                        )
                    }
                    if (ws != null) loadCached(ws)
                }
            } catch (e: Exception) {
                _state.update { it.copy(restored = true, loginError = e.message ?: "Не удалось войти") }
            }
        }
    }

    fun cancelOtp() {
        _state.update { it.copy(loginOtpRequired = false, loginBusy = false, loginError = null) }
    }

    fun login(server: String, username: String, secret: String, otp: String? = null) {
        if (_state.value.loginBusy) return
        viewModelScope.launch {
            _state.update { it.copy(loginBusy = true, loginError = null) }
            try {
                val normalized = ApiClient.normalizeServer(server)
                var client = ApiClient(normalized, username.trim(), secret, otp = otp)
                client.onOffline = { markOffline() }
                val user = client.login()
                var sessionSecret = secret
                if (otp != null && otp.isNotBlank()) {
                    val created = client.createAppPassword("PozNote Mobile", null)
                    val appSecret = created.secret?.trim().orEmpty()
                    if (appSecret.isEmpty()) {
                        throw ApiException(
                            500,
                            I18n.translate("Не удалось создать app password автоматически. Создайте его в веб-интерфейсе и войдите с ним."),
                        )
                    }
                    val appClient = ApiClient(normalized, username.trim(), appSecret, user.id)
                    appClient.onOffline = { markOffline() }
                    appClient.login()
                    client = appClient
                    sessionSecret = appSecret
                }
                applyServerLanguage(user.language)
                applyServerTheme(client)
                applyServerCodeBlockSettings(client)
                val session = Session(normalized, username.trim(), sessionSecret, user.id)
                store.save(session)
                store.localMode = false
                ReminderScheduler.migrateLegacy(getApplication(), ReminderScheduler.SERVER_SCOPE)
                api = client
                mainApi = client
                val workspaces = client.workspaces()
                cache.saveWorkspaces(workspaces)
                val accountKey = "${session.server}|${session.username}"
                val workspace = chooseServerWorkspace(client, workspaces, accountKey)
                rememberWorkspace(workspace, accountKey)
                _state.update {
                    it.copy(
                        localMode = false,
                        session = session,
                        loginBusy = false,
                        loginError = null,
                        loginOtpRequired = false,
                        workspaces = workspaces,
                        workspace = workspace,
                        folders = emptyList(),
                        notes = emptyList(),
                        tags = emptyList(),
                        selectedNote = null,
                        selectedAttachments = emptyList(),
                        selectedTasks = emptyList(),
                        selectedReminder = null,
                        offline = false,
                        sharedItems = emptyList(),
                        sharedWorkspaces = emptyList(),
                        sharedLoading = false,
                        sharedError = null,
                        linkShares = emptyList(),
                        linksWorkspace = null,
                        linksLoading = false,
                        linksError = null,
                        lastServer = normalized,
                        lastUsername = session.username,
                        addingAccount = false,
                    )
                }
                _state.update { it.copy(accounts = buildAccounts()) }
                if (workspace != null) {
                    loadWorkspace(workspace, initial = true)
                    flushPendingNote()
                }
                if (cache.listDrafts().isNotEmpty()) syncDrafts()
                autoSyncAllCacheIfEnabled()
                if (_state.value.shareText != null) createShareNote()
            } catch (e: Exception) {
                val apiError = e as? ApiException
                val message = apiError?.message ?: e.message ?: "Не удалось подключиться"
                val otpRequired = apiError?.otpRequired == true ||
                    message.contains("X-Poznote-OTP", ignoreCase = true) ||
                    message.contains("two-factor", ignoreCase = true) ||
                    message.contains("двухфактор", ignoreCase = true)
                val initialOtpPrompt = otp.isNullOrBlank() && otpRequired
                _state.update {
                    it.copy(
                        loginBusy = false,
                        loginError = if (initialOtpPrompt) null else message,
                        loginOtpRequired = otpRequired || it.loginOtpRequired,
                    )
                }
            }
        }
    }

    fun setSharedText(subject: String?, text: String) {
        _state.update { it.copy(shareSubject = subject, shareText = text) }
        if (_state.value.session != null) createShareNote()
    }

    private fun createShareNote() {
        val text = _state.value.shareText ?: return
        val subject = _state.value.shareSubject
        val workspace = _state.value.workspace ?: return
        val title = subject?.takeIf { it.isNotBlank() }
            ?: text.lineSequence().firstOrNull()?.take(80)?.ifBlank { null }
            ?: "Поделиться"
        if (_state.value.localMode) {
            val note = localStore.createNote(workspace, "markdown", null, title, text)
            localStore.updateNoteTags(note.id, "shared")
            _state.update { it.copy(shareSubject = null, shareText = null) }
            loadLocalWorkspace(workspace)
            openNote(note.id)
            return
        }
        viewModelScope.launch {
            try {
                val id = api?.createNote(title, text, "shared", null, workspace, "markdown") ?: return@launch
                _state.update { it.copy(shareSubject = null, shareText = null) }
                refresh()
                openNote(id)
            } catch (e: Exception) {
                _state.update { it.copy(listError = e.message) }
            }
        }
    }

    private fun updateTools(block: (ServerToolsState) -> ServerToolsState) {
        _state.update { it.copy(tools = block(it.tools)) }
    }

    fun loadBackups() {
        viewModelScope.launch {
            updateTools { it.copy(backupsLoading = true, backupsError = null) }
            try {
                val backups = api?.backups().orEmpty()
                updateTools { it.copy(backups = backups, backupsLoading = false) }
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        backupsLoading = false,
                        backupsError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun createBackup() {
        viewModelScope.launch {
            updateTools { it.copy(backupsBusy = true, backupsError = null, backupsMessage = null) }
            try {
                api?.createBackup() ?: throw ApiException(400, "Нет подключения")
                loadBackups()
                updateTools { it.copy(backupsBusy = false) }
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        backupsBusy = false,
                        backupsError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun restoreBackup(filename: String) {
        viewModelScope.launch {
            updateTools { it.copy(backupsBusy = true, backupsError = null, backupsMessage = null) }
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                client.restoreBackup(filename)

                // The restored database may hold a different set of workspaces.
                // Reload them before touching the old list, and drop every
                // per-account list that still describes the pre-restore state
                // (including "Со мной" and mentions, which are not part of the
                // workspace refresh).
                val workspaces = runCatching { client.workspaces() }.getOrDefault(emptyList())
                val names = workspaces.map { it.name }
                val target = _state.value.workspace?.takeIf { it in names }
                    ?: names.firstOrNull()
                _state.update {
                    it.copy(
                        workspaces = workspaces.ifEmpty { it.workspaces },
                        workspace = target ?: it.workspace,
                        selectedNote = null,
                        selectedAttachments = emptyList(),
                        selectedTasks = emptyList(),
                        selectedReminder = null,
                        searchResults = null,
                        searchQuery = "",
                        notes = emptyList(),
                        folders = emptyList(),
                        tags = emptyList(),
                        sharedItems = emptyList(),
                        sharedWorkspaces = emptyList(),
                        receivedNotes = emptyList(),
                        mentions = emptyList(),
                        mentionsOpen = 0,
                        linkShares = emptyList(),
                        linksWorkspace = null,
                    )
                }
                if (target != null) {
                    rememberWorkspace(target)
                    loadWorkspace(target, initial = false)
                }
                loadSharedWithMe()
                loadMentions()
                loadSharedLinks()
                val sharedCount = runCatching { client.sharedWithMe() }.getOrNull()
                    ?.let { it.items.size + it.sharedWorkspaces.size } ?: 0
                val mentionCount = runCatching { client.mentions() }.getOrNull()?.open ?: 0
                updateTools {
                    it.copy(
                        backupsBusy = false,
                        backupsMessage = I18n.tr(
                            "Копия восстановлена. Пространств: {0}, общих элементов: {1}, упоминаний: {2}.",
                            workspaces.size,
                            sharedCount,
                            mentionCount,
                        ),
                    )
                }
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        backupsBusy = false,
                        backupsError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun deleteBackup(filename: String) {
        viewModelScope.launch {
            updateTools { it.copy(backupsBusy = true, backupsError = null, backupsMessage = null) }
            try {
                api?.deleteBackup(filename) ?: throw ApiException(400, "Нет подключения")
                loadBackups()
                updateTools { it.copy(backupsBusy = false) }
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        backupsBusy = false,
                        backupsError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun downloadBackup(filename: String, target: java.io.File, onDone: (java.io.File?) -> Unit = {}) {
        viewModelScope.launch {
            try {
                val file = api?.downloadBackup(filename, target)
                onDone(file)
            } catch (e: Exception) {
                updateTools { it.copy(backupsError = (e as? ApiException)?.message ?: e.message) }
                onDone(null)
            }
        }
    }

    fun uploadBackup(file: java.io.File, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            updateTools { it.copy(backupsBusy = true, backupsError = null, backupsMessage = null) }
            try {
                api?.uploadBackup(file) ?: throw ApiException(400, "Нет подключения")
                loadBackups()
                updateTools { it.copy(backupsBusy = false) }
                onDone(true)
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        backupsBusy = false,
                        backupsError = (e as? ApiException)?.message ?: e.message,
                    )
                }
                onDone(false)
            }
        }
    }

    fun loadGitStatus() {
        viewModelScope.launch {
            updateTools { it.copy(gitLoading = true, gitError = null) }
            try {
                val status = api?.gitStatus()
                updateTools { it.copy(git = status, gitLoading = false) }
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        gitLoading = false,
                        gitError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun testGit() {
        viewModelScope.launch {
            updateTools { it.copy(gitBusy = true, gitError = null, gitMessage = null) }
            try {
                val message = api?.gitTest() ?: throw ApiException(400, "Нет подключения")
                updateTools { it.copy(gitBusy = false, gitMessage = message) }
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        gitBusy = false,
                        gitError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun pushGit() {
        viewModelScope.launch {
            updateTools { it.copy(gitBusy = true, gitError = null, gitMessage = null) }
            try {
                val message = api?.gitPush() ?: throw ApiException(400, "Нет подключения")
                updateTools { it.copy(gitBusy = false, gitMessage = message) }
                loadGitStatus()
                refresh()
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        gitBusy = false,
                        gitError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun pullGit() {
        viewModelScope.launch {
            updateTools { it.copy(gitBusy = true, gitError = null, gitMessage = null) }
            try {
                val message = api?.gitPull() ?: throw ApiException(400, "Нет подключения")
                updateTools { it.copy(gitBusy = false, gitMessage = message) }
                loadGitStatus()
                _state.value.workspace?.let { loadWorkspace(it, initial = false) }
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        gitBusy = false,
                        gitError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun saveGitConfig(
        provider: String,
        repo: String,
        token: String,
        branch: String,
        authorName: String,
        authorEmail: String,
    ) {
        viewModelScope.launch {
            updateTools { it.copy(gitBusy = true, gitError = null, gitMessage = null) }
            try {
                api?.saveGitConfig(provider, repo, token, branch, authorName, authorEmail)
                    ?: throw ApiException(400, "Нет подключения")
                updateTools { it.copy(gitBusy = false, gitMessage = "Настройки сохранены") }
                loadGitStatus()
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        gitBusy = false,
                        gitError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun loadProfile() {
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val profile = client.login()
                val custom = runCatching { client.hasCustomPassword() }.getOrNull()
                updateTools { it.copy(profile = profile, hasCustomPassword = custom, profileError = null) }
            } catch (e: Exception) {
                updateTools { it.copy(profileError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun prepareTransfer() {
        _state.update {
            it.copy(
                transferAdmin = false,
                transferProfiles = emptyList(),
                transferLoading = false,
                transferSending = false,
                transferResult = null,
                transferError = null,
            )
        }
        if (_state.value.localMode) return
        _state.update { it.copy(transferLoading = true) }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val me = client.login()
                val profiles = if (me.isAdmin) {
                    client.userProfiles().filter { it.id != me.id }
                } else {
                    emptyList()
                }
                _state.update {
                    it.copy(
                        transferAdmin = me.isAdmin,
                        transferProfiles = profiles,
                        transferLoading = false,
                        tools = it.tools.copy(profile = me),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        transferLoading = false,
                        transferError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun cancelTransfer() {
        _state.update {
            it.copy(
                transferAdmin = false,
                transferProfiles = emptyList(),
                transferLoading = false,
                transferSending = false,
                transferResult = null,
                transferError = null,
            )
        }
    }

    fun transferToAccount(
        kind: String,
        id: Int,
        userId: Int?,
        username: String?,
        mode: String,
    ) {
        if (_state.value.transferSending) return
        _state.update { it.copy(transferSending = true, transferResult = null, transferError = null) }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                // Copy only: API keys and app passwords may not be allowed to move notes.
                val result = if (kind == "folder") {
                    client.transferFolder(id, userId, username, "copy")
                } else {
                    client.transferNote(id, userId, username, "copy")
                }
                _state.update { it.copy(transferSending = false, transferResult = result) }
                refresh()
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        transferSending = false,
                        transferError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    private data class TransferAttachment(
        val oldId: String,
        val name: String,
        val mime: String,
        val bytes: ByteArray,
    )

    private data class TransferNoteData(
        val heading: String,
        val type: String,
        val content: String,
        val tags: String,
        val favorite: Boolean,
        val created: String?,
        val updated: String?,
        val folderPath: String?,
        val attachments: List<TransferAttachment>,
    )

    /** Copies a note from the current account to another saved account (local or another server). */
    fun transferNoteToSavedAccount(noteId: Int, account: SavedAccount) {
        if (_state.value.transferSending) return
        val current = _state.value
        if (account.isLocal && current.localMode) return
        if (!account.isLocal && !current.localMode &&
            current.session?.server == account.server && current.session.username == account.username
        ) {
            return
        }
        _state.update { it.copy(transferSending = true, transferResult = null, transferError = null) }
        viewModelScope.launch {
            try {
                // Two saved accounts on the same server should use the server's
                // transfer endpoint: it creates the "Received from ..." folder
                // and the notification, so the copy also shows in "With me".
                val sameServer = !account.isLocal && !current.localMode &&
                    current.session?.server == account.server
                if (sameServer && api != null) {
                    val result = runCatching {
                        api?.transferNote(
                            id = noteId,
                            userId = account.userId.takeIf { it > 0 },
                            username = account.username,
                            mode = "copy",
                        )
                    }.getOrNull()
                    if (result?.success == true) {
                        _state.update {
                            it.copy(transferSending = false, transferResult = result, transferError = null)
                        }
                        refresh()
                        return@launch
                    }
                }
                val data = readTransferNote(noteId)
                if (account.isLocal) {
                    copyTransferNoteToLocal(data)
                } else {
                    copyTransferNoteToServer(data, account)
                }
                _state.update {
                    it.copy(
                        transferSending = false,
                        transferResult = TransferResult(
                            success = true,
                            mode = "copy",
                            kind = "note",
                            delivery = "confirmed",
                            recipient = TransferRecipient(
                                id = account.userId.takeIf { id -> id > 0 },
                                username = if (account.isLocal) {
                                    I18n.translate("Работать локально")
                                } else {
                                    account.username
                                },
                            ),
                            notes = 1,
                        ),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        transferSending = false,
                        transferError = (e as? ApiException)?.message ?: e.message
                            ?: "Не удалось скопировать заметку",
                    )
                }
            }
        }
    }

    private suspend fun readTransferNote(noteId: Int): TransferNoteData {
        if (_state.value.localMode) {
            val note = localStore.note(noteId) ?: throw IllegalStateException("Заметка не найдена")
            val workspace = note.workspace ?: _state.value.workspace.orEmpty()
            val folders = localStore.folders(workspace)
            val path = localFolderSegments(folders, note.folderId)
                .joinToString("/")
                .takeIf { it.isNotBlank() }
            val attachments = localStore.attachments(noteId).mapNotNull { attachment ->
                val file = localStore.attachmentFile(attachment.id) ?: return@mapNotNull null
                TransferAttachment(
                    oldId = attachment.id,
                    name = attachment.displayName.ifBlank { attachment.filename.ifBlank { attachment.id } },
                    mime = attachment.fileType ?: transferMime(attachment.displayName),
                    bytes = file.readBytes(),
                )
            }
            return TransferNoteData(
                heading = note.heading,
                type = note.type,
                content = note.content,
                tags = note.tags,
                favorite = note.favorite == 1,
                created = note.created,
                updated = note.updated,
                folderPath = path,
                attachments = attachments,
            )
        }
        val client = api ?: throw IllegalStateException("Нет подключения")
        val note = client.note(noteId)
        val workspace = note.workspace ?: _state.value.workspace
        val folders = if (workspace != null) {
            runCatching { client.folders(workspace) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val path = localFolderSegments(folders, note.folderId)
            .joinToString("/")
            .ifBlank { note.folder.orEmpty() }
            .takeIf { it.isNotBlank() && !it.equals("Default", ignoreCase = true) }
        val dir = File(getApplication<Application>().cacheDir, "transfer/$noteId")
        val attachments = client.attachments(noteId).mapNotNull { attachment ->
            val target = File(dir, attachment.id)
            val file = runCatching {
                client.downloadAttachment(noteId, attachment.id, target)
            }.getOrNull() ?: return@mapNotNull null
            TransferAttachment(
                oldId = attachment.id,
                name = attachment.displayName.ifBlank { attachment.id },
                mime = attachment.fileType ?: transferMime(attachment.displayName),
                bytes = file.readBytes(),
            )
        }
        return TransferNoteData(
            heading = note.heading,
            type = note.type,
            content = note.content,
            tags = note.tags,
            favorite = note.favorite == 1,
            created = note.created,
            updated = note.updated,
            folderPath = path,
            attachments = attachments,
        )
    }

    private fun copyTransferNoteToLocal(data: TransferNoteData) {
        val workspace = localStore.ensureDefaultWorkspace().name
        val segments = data.folderPath
            ?.split('/')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val folderId = if (segments.isEmpty()) null else localStore.ensureFolderPath(workspace, segments)
        val note = localStore.createImportedNote(
            workspace = workspace,
            type = effectiveNoteType(data.type),
            folderId = folderId,
            heading = data.heading.ifBlank { I18n.translate("Новая заметка") },
            content = data.content,
            tags = data.tags,
            favorite = data.favorite,
            created = data.created,
            updated = data.updated,
        )
        val mapping = LinkedHashMap<String, String>()
        data.attachments.forEach { attachment ->
            val safeName = attachment.name
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(80)
                .ifBlank { "file" }
            val newId = java.util.UUID.randomUUID().toString().replace("-", "") + "_" + safeName
            localStore.saveAttachmentBytes(
                noteId = note.id,
                id = newId,
                filename = attachment.name,
                displayName = attachment.name,
                mime = attachment.mime,
                bytes = attachment.bytes,
            )
            mapping[attachment.oldId] = newId
        }
        if (mapping.isNotEmpty()) {
            val rewritten = rewriteTransferAttachmentUrls(data.content, mapping) { id ->
                "http://poznote.local/attachments/$id"
            }
            if (rewritten != data.content) {
                localStore.updateNoteContent(note.id, rewritten)
            }
        }
        if (_state.value.localMode) loadLocalWorkspace(workspace)
    }

    private suspend fun copyTransferNoteToServer(data: TransferNoteData, account: SavedAccount) {
        val client = ApiClient(account.server, account.username, account.secret, account.userId)
        client.login()
        val workspaceNames = client.workspaces().map { it.name }
        val currentWorkspace = _state.value.workspace
        val special = setOf("Archives", "Templates", "Trash")
        val workspace = workspaceNames.firstOrNull { it == currentWorkspace }
            ?: workspaceNames.firstOrNull { name -> special.none { it.equals(name, ignoreCase = true) } }
            ?: workspaceNames.firstOrNull()
            ?: throw IllegalStateException("В аккаунте нет пространств")
        // Keep saved-account copies recognisable in "With me": they land in the
        // same "Received from ..." folder the server creates for its transfer
        // endpoint, instead of a plain note at the workspace root.
        val senderName = _state.value.session?.username.orEmpty()
        val receivedName = "Received from ${senderName.ifBlank { "another account" }}"
        val receivedFolder = runCatching {
            client.folders(workspace).firstOrNull { it.name == receivedName && it.parentId == null }
        }.getOrNull() ?: runCatching {
            client.createFolder(receivedName, workspace)
        }.getOrNull()
        val receivedFolderId = receivedFolder?.id?.takeIf { it > 0 }
        val folderPath = data.folderPath?.takeIf { it.isNotBlank() }
        val newNoteId = client.createNote(
            heading = data.heading.ifBlank { I18n.translate("Новая заметка") },
            content = data.content,
            tags = data.tags,
            folderId = receivedFolderId,
            workspace = workspace,
            type = effectiveNoteType(data.type),
            folderPath = if (receivedFolderId == null) folderPath else null,
        )
        val mapping = LinkedHashMap<String, String>()
        data.attachments.forEachIndexed { index, attachment ->
            val dir = File(
                getApplication<Application>().cacheDir,
                "transfer-upload/${System.nanoTime()}-$index",
            )
            dir.mkdirs()
            val safeName = attachment.name
                .substringAfterLast('/')
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "file" }
            val file = File(dir, safeName)
            file.writeBytes(attachment.bytes)
            val newId = client.uploadAttachment(newNoteId, file, attachment.mime)
            mapping[attachment.oldId] = newId
            file.delete()
            dir.delete()
        }
        if (mapping.isNotEmpty()) {
            val rewritten = rewriteTransferAttachmentUrls(data.content, mapping) { id ->
                client.attachmentUrl(newNoteId, id)
            }
            if (rewritten != data.content) {
                client.updateNote(
                    id = newNoteId,
                    heading = null,
                    content = rewritten,
                    tags = null,
                    folderId = null,
                    workspace = null,
                    ifVersion = null,
                )
            }
        }
        if (data.favorite) {
            runCatching { client.setFavorite(newNoteId, true) }
        }
    }

    private fun rewriteTransferAttachmentUrls(
        content: String,
        mapping: Map<String, String>,
        urlFor: (String) -> String,
    ): String {
        var result = content
        mapping.forEach { (oldId, newId) ->
            val escaped = Regex.escape(oldId)
            val serverUrl = Regex(
                """(?:https?://[^\s"'<>]+)?/api/v1/notes/\d+/attachments/$escaped(?![A-Za-z0-9._-])""",
            )
            result = serverUrl.replace(result) { urlFor(newId) }
            val localUrl = Regex(
                """http://poznote\.local/attachments/$escaped(?![A-Za-z0-9._-])""",
            )
            result = localUrl.replace(result) { urlFor(newId) }
        }
        return result
    }

    private fun transferMime(name: String): String {
        val extension = name.substringAfterLast('.', "").lowercase()
        return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/octet-stream"
    }

    fun saveProfile(username: String?, firstName: String?, lastName: String?) {        viewModelScope.launch {
            updateTools { it.copy(profileSaving = true, profileError = null, profileMessage = null) }
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val profile = client.updateProfile(username, firstName, lastName)
                val current = _state.value.session
                if (current != null && profile.username.isNotBlank()) {
                    val updated = current.copy(username = profile.username)
                    store.save(updated)
                    _state.update { it.copy(session = updated) }
                }
                updateTools {
                    it.copy(
                        profile = profile,
                        profileSaving = false,
                        profileMessage = "Профиль сохранён",
                    )
                }
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        profileSaving = false,
                        profileError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun changePassword(current: String, newPassword: String, confirm: String) {
        viewModelScope.launch {
            updateTools { it.copy(profileSaving = true, profileError = null, profileMessage = null) }
            try {
                api?.changePassword(current, newPassword, confirm) ?: throw ApiException(400, "Нет подключения")
                updateTools { it.copy(profileSaving = false, profileMessage = "Пароль изменён") }
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        profileSaving = false,
                        profileError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    private suspend fun appPasswordClient(password: String?, otp: String?): ApiClient {
        val session = _state.value.session ?: throw ApiException(401, "Нет сессии")
        if (password.isNullOrBlank()) {
            if (session.password.startsWith("pzn_")) {
                throw ApiException(403, "Введите пароль аккаунта")
            }
            return api ?: throw ApiException(400, "Нет подключения")
        }
        val client = ApiClient(
            session.server,
            session.username,
            password,
            session.userId,
            otp?.trim()?.takeIf { it.isNotEmpty() },
        )
        client.onOffline = { markOffline() }
        client.login()
        return client
    }

    private fun isOtpRequiredError(e: Exception): Boolean {
        val apiError = e as? ApiException
        val message = apiError?.message.orEmpty()
        return apiError?.otpRequired == true ||
            message.contains("X-Poznote-OTP", ignoreCase = true) ||
            message.contains("two-factor", ignoreCase = true) ||
            message.contains("двухфактор", ignoreCase = true)
    }

    fun loadAppPasswords(password: String? = null, otp: String? = null) {
        viewModelScope.launch {
            updateTools { it.copy(appPasswordsLoading = true, appPasswordsError = null) }
            try {
                val list = appPasswordClient(password, otp).appPasswords()
                updateTools {
                    it.copy(
                        appPasswords = list,
                        appPasswordsLoading = false,
                        appPasswordsOtpRequired = false,
                    )
                }
            } catch (e: Exception) {
                val otpRequired = isOtpRequiredError(e)
                updateTools {
                    it.copy(
                        appPasswordsLoading = false,
                        appPasswordsError = if (otpRequired) null else (e as? ApiException)?.message ?: e.message,
                        appPasswordsOtpRequired = it.appPasswordsOtpRequired || otpRequired,
                    )
                }
            }
        }
    }

    fun createAppPassword(
        label: String,
        expiresInDays: Int?,
        password: String? = null,
        otp: String? = null,
        onDone: (String?) -> Unit = {},
    ) {
        viewModelScope.launch {
            updateTools { it.copy(appPasswordsLoading = true, appPasswordsError = null, newAppPasswordSecret = null) }
            try {
                val created = appPasswordClient(password, otp).createAppPassword(label, expiresInDays)
                updateTools {
                    it.copy(
                        appPasswordsLoading = false,
                        appPasswordsOtpRequired = false,
                        newAppPasswordSecret = created.secret,
                    )
                }
                loadAppPasswords(password, otp)
                onDone(created.secret)
            } catch (e: Exception) {
                val otpRequired = isOtpRequiredError(e)
                updateTools {
                    it.copy(
                        appPasswordsLoading = false,
                        appPasswordsError = if (otpRequired) null else (e as? ApiException)?.message ?: e.message,
                        appPasswordsOtpRequired = it.appPasswordsOtpRequired || otpRequired,
                    )
                }
                onDone(null)
            }
        }
    }

    fun revokeAppPassword(id: Int, password: String? = null, otp: String? = null) {
        viewModelScope.launch {
            updateTools { it.copy(appPasswordsLoading = true, appPasswordsError = null) }
            try {
                appPasswordClient(password, otp).revokeAppPassword(id)
                loadAppPasswords(password, otp)
            } catch (e: Exception) {
                val otpRequired = isOtpRequiredError(e)
                updateTools {
                    it.copy(
                        appPasswordsLoading = false,
                        appPasswordsError = if (otpRequired) null else (e as? ApiException)?.message ?: e.message,
                        appPasswordsOtpRequired = it.appPasswordsOtpRequired || otpRequired,
                    )
                }
            }
        }
    }

    fun checkServerUpdate() {
        viewModelScope.launch {
            updateTools { it.copy(updateLoading = true, updateMessage = null) }
            try {
                val message = api?.latestUpdate() ?: throw ApiException(400, "Нет подключения")
                updateTools { it.copy(updateLoading = false, updateMessage = message) }
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        updateLoading = false,
                        updateMessage = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun dismissAppUpdatePrompt() {
        _state.update {
            it.copy(
                appUpdate = it.appUpdate.copy(
                    prompt = null,
                    downloading = false,
                    downloadProgress = 0f,
                    downloadError = null,
                ),
            )
        }
    }

    fun downloadAppUpdate() {
        val state = _state.value.appUpdate
        val release = state.prompt ?: state.latest ?: return
        if (state.downloading || release.apkUrl.isNullOrBlank()) return
        val context = getApplication<Application>()
        if (!context.packageManager.canRequestPackageInstalls()) {
            openInstallPermissionSettings(context)
            return
        }
        val file = File(
            File(context.cacheDir, "updates"),
            "PozNote-Mobile-${release.version}.apk",
        )
        viewModelScope.launch {
            _state.update {
                it.copy(
                    appUpdate = it.appUpdate.copy(
                        downloading = true,
                        downloadProgress = 0f,
                        downloadError = null,
                    ),
                )
            }
            try {
                AppUpdateChecker.download(release, file) { progress ->
                    _state.update {
                        it.copy(appUpdate = it.appUpdate.copy(downloadProgress = progress))
                    }
                }
                _state.update {
                    it.copy(appUpdate = it.appUpdate.copy(downloading = false, downloadProgress = 1f))
                }
                installAppUpdate(file)
            } catch (e: Exception) {
                file.delete()
                File(file.parentFile, file.name + ".part").delete()
                _state.update {
                    it.copy(
                        appUpdate = it.appUpdate.copy(
                            downloading = false,
                            downloadError = e.message ?: I18n.translate("Не удалось загрузить файл"),
                        ),
                    )
                }
            }
        }
    }

    /**
     * Removes installers that have already been applied or are older than the
     * running app. A newer APK is kept: it may be an update the user downloaded
     * but has not installed yet.
     */
    private fun cleanupUpdateCache() {
        val dir = File(getApplication<Application>().cacheDir, "updates")
        val files = dir.listFiles().orEmpty()
        for (file in files) {
            when {
                !file.isFile -> Unit
                file.name.endsWith(".part", ignoreCase = true) -> file.delete()
                file.name.endsWith(".apk", ignoreCase = true) -> {
                    val version = file.name
                        .removePrefix("PozNote-Mobile-")
                        .removeSuffix(".apk")
                    if (!AppUpdateChecker.isNewer(version, BuildConfig.VERSION_NAME)) {
                        file.delete()
                    }
                }
            }
        }
        if (files.isEmpty() && dir.exists()) dir.delete()
    }

    fun setAutoSyncAllCache(enabled: Boolean) {
        if (!enabled) {
            cacheSyncJob?.cancel()
            cacheSyncJob = null
            store.autoSyncAllCache = false
            _state.update { it.copy(autoSyncAllCache = false, cacheSync = CacheSyncState()) }
            return
        }
        if (cacheSyncJob?.isActive == true) return
        startCacheSync(enableOnSuccess = true, manual = true)
    }

    fun cancelCacheSync() {
        cacheSyncJob?.cancel()
        cacheSyncJob = null
        store.autoSyncAllCache = false
        _state.update { it.copy(autoSyncAllCache = false, cacheSync = CacheSyncState()) }
    }

    fun dismissCacheSyncResult() {
        _state.update { it.copy(cacheSync = CacheSyncState()) }
    }

    private fun startCacheSync(enableOnSuccess: Boolean, manual: Boolean) {
        if (cacheSyncJob?.isActive == true) return
        val client = api
        if (client == null || _state.value.localMode) {
            if (manual) {
                _state.update {
                    it.copy(cacheSync = CacheSyncState(manual = true, error = I18n.translate("Нет доступа к серверу")))
                }
            }
            return
        }
        if (!hasNetwork()) {
            if (manual) {
                _state.update {
                    it.copy(cacheSync = CacheSyncState(manual = true, error = I18n.translate("Нет доступа к серверу")))
                }
            }
            return
        }
        _state.update {
            it.copy(
                cacheSync = CacheSyncState(
                    running = true,
                    manual = manual,
                    status = I18n.translate("Получение пространств"),
                ),
            )
        }
        cacheSyncJob = viewModelScope.launch {
            var succeeded = false
            try {
                val workspaces = client.workspaces()
                withContext(Dispatchers.IO) { cache.saveWorkspaces(workspaces) }
                runCatching { client.tagColors() }.getOrNull()?.let { colors ->
                    withContext(Dispatchers.IO) { cache.saveTagColors(colors) }
                }
                val notes = LinkedHashMap<Int, NoteSummary>()
                for (workspace in workspaces) {
                    currentCoroutineContext().ensureActive()
                    updateCacheSyncProgress(0f, "Скачивание папок и тегов")
                    val folders = client.folders(workspace.name)
                    val tags = client.tags(workspace.name)
                    withContext(Dispatchers.IO) {
                        cache.saveFolders(workspace.name, folders)
                        cache.saveTags(workspace.name, tags)
                    }
                    val list = client.allNotes(workspace.name, "updated_desc")
                    withContext(Dispatchers.IO) { cache.saveNoteList(workspace.name, list) }
                    list.forEach { notes[it.id] = it }
                    val templates = runCatching { client.templates(workspace.name) }.getOrDefault(emptyList())
                    withContext(Dispatchers.IO) { cache.saveTemplateList(workspace.name, templates) }
                    templates.forEach { notes[it.id] = it }
                    quietly { client.tasks(workspace.name) }?.all?.let { tasks ->
                        withContext(Dispatchers.IO) { cache.saveTasks(workspace.name, tasks) }
                    }
                    quietly { client.trash(workspace.name) }?.let { trash ->
                        withContext(Dispatchers.IO) { cache.saveTrash(workspace.name, trash) }
                    }
                }
                val allNotes = notes.values.toList()
                if (allNotes.isEmpty()) {
                    updateCacheSyncProgress(1f, "Сохранение в кеш")
                } else {
                    var done = 0
                    for (summary in allNotes) {
                        currentCoroutineContext().ensureActive()
                        val cached = withContext(Dispatchers.IO) { cache.loadNote(summary.id) }
                        if (cached != null && cached.updated != null && cached.updated == summary.updated) {
                            done++
                            updateCacheSyncProgress(done.toFloat() / allNotes.size, "Скачивание заметок")
                            continue
                        }
                        val note = client.note(summary.id)
                        withContext(Dispatchers.IO) { cache.saveNote(note) }
                        done++
                        updateCacheSyncProgress(
                            done.toFloat() / allNotes.size,
                            "Скачивание заметок",
                        )
                    }
                }
                cacheAllAttachments(client, allNotes)
                cacheAllSnapshots(client, allNotes)
                cacheGlobalData(client)
                succeeded = true
                if (enableOnSuccess) {
                    store.autoSyncAllCache = true
                    _state.update {
                        it.copy(
                            autoSyncAllCache = true,
                            cacheSync = CacheSyncState(
                                manual = manual,
                                completed = true,
                                progress = 1f,
                            ),
                        )
                    }
                } else {
                    _state.update { it.copy(cacheSync = CacheSyncState()) }
                }
            } catch (e: CancellationException) {
                store.autoSyncAllCache = false
                _state.update {
                    it.copy(autoSyncAllCache = false, cacheSync = CacheSyncState())
                }
                throw e
            } catch (e: Exception) {
                if (manual) {
                    _state.update {
                        it.copy(
                            cacheSync = CacheSyncState(
                                manual = true,
                                error = e.message ?: I18n.translate("Не удалось синхронизировать данные"),
                            ),
                        )
                    }
                } else {
                    _state.update { it.copy(cacheSync = CacheSyncState()) }
                }
            } finally {
                if (!succeeded && !manual) {
                    _state.update { it.copy(cacheSync = CacheSyncState()) }
                }
            }
        }
    }

    private suspend fun <T> quietly(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: ApiException) {
        if (e.statusCode == 0 || e.statusCode == 401 || e.statusCode == 403) throw e
        null
    } catch (e: java.io.IOException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private suspend fun cacheAllAttachments(client: ApiClient, notes: List<NoteSummary>) {
        if (notes.isEmpty()) {
            updateCacheSyncProgress(1f, "Скачивание вложений")
            return
        }
        val cacheDir = getApplication<Application>().cacheDir
        var done = 0
        for (summary in notes) {
            currentCoroutineContext().ensureActive()
            val attachments = quietly { client.attachments(summary.id) }.orEmpty()
            if (attachments.isNotEmpty()) {
                withContext(Dispatchers.IO) { cache.saveAttachments(summary.id, attachments) }
            }
            for (attachment in attachments) {
                if (attachment.id.isBlank()) continue
                val existing = MediaCache.file(cacheDir, attachment.id)
                if (existing != null && existing.isFile && existing.length() > 0 &&
                    (attachment.fileSize <= 0 || existing.length() == attachment.fileSize)
                ) {
                    continue
                }
                val temp = File(cacheDir, "attachment-${attachment.id}.part")
                try {
                    client.downloadAttachment(summary.id, attachment.id, temp)
                    MediaCache.save(cacheDir, attachment.id, attachment.fileType, temp)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ApiException) {
                    if (e.statusCode == 0 || e.statusCode == 401 || e.statusCode == 403) throw e
                    // A missing attachment must not fail the whole sync.
                } catch (e: java.io.IOException) {
                    throw e
                } catch (_: Exception) {
                    // A missing attachment must not fail the whole sync.
                } finally {
                    temp.delete()
                }
            }
            done++
            updateCacheSyncProgress(done.toFloat() / notes.size, "Скачивание вложений")
        }
    }

    private suspend fun cacheAllSnapshots(client: ApiClient, notes: List<NoteSummary>) {
        if (notes.isEmpty()) {
            updateCacheSyncProgress(1f, "Скачивание истории версий")
            return
        }
        var done = 0
        for (summary in notes) {
            currentCoroutineContext().ensureActive()
            val response = quietly { client.snapshots(summary.id) }
            if (response != null) {
                withContext(Dispatchers.IO) {
                    cache.saveSnapshots(summary.id, response.snapshots, response.currentHash)
                }
                for (snapshot in response.snapshots) {
                    currentCoroutineContext().ensureActive()
                    if (snapshot.snapshotKey.isBlank()) continue
                    val cached = withContext(Dispatchers.IO) {
                        cache.loadSnapshotDetail(summary.id, snapshot.snapshotKey)
                    }
                    if (cached != null) continue
                    val detail = quietly { client.snapshot(summary.id, snapshot.snapshotKey) }?.snapshot
                    if (detail != null) {
                        withContext(Dispatchers.IO) {
                            cache.saveSnapshotDetail(summary.id, snapshot.snapshotKey, detail)
                        }
                    }
                }
            }
            done++
            updateCacheSyncProgress(done.toFloat() / notes.size, "Скачивание истории версий")
        }
    }

    private suspend fun cacheGlobalData(client: ApiClient) {
        updateCacheSyncProgress(0f, "Сохранение в кеш")
        quietly { client.reminders("all", 500) }?.notifications?.let { reminders ->
            withContext(Dispatchers.IO) { cache.saveReminders(reminders) }
        }
        quietly { client.mentions() }?.takeIf { it.success }?.mentions?.let { mentions ->
            withContext(Dispatchers.IO) { cache.saveMentions(mentions) }
        }
        quietly { client.sharedWithMe() }?.takeIf { it.success }?.let { shared ->
            withContext(Dispatchers.IO) { cache.saveShared(shared.items, shared.sharedWorkspaces) }
        }
        quietly {
            client.settings(listOf("diary_date_format", "diary_default_note_type", "diary_folder", "language"))
        }?.let { map ->
            val settings = DiarySettings(
                dateFormat = map["diary_date_format"]?.ifBlank { "ymd" } ?: "ymd",
                noteType = map["diary_default_note_type"]?.ifBlank { "note" } ?: "note",
                folderName = map["diary_folder"]?.ifBlank { "Дневник" } ?: "Дневник",
                language = map["language"]?.ifBlank { "ru" } ?: "ru",
            )
            withContext(Dispatchers.IO) { cache.saveDiarySettings(settings) }
        }
    }

    private fun updateCacheSyncProgress(progress: Float, status: String) {
        _state.update {
            it.copy(
                cacheSync = it.cacheSync.copy(
                    progress = progress.coerceIn(0f, 1f),
                    status = I18n.translate(status),
                ),
            )
        }
    }

    private fun autoSyncAllCacheIfEnabled() {
        if (_state.value.sharedWorkspace != null) return
        if (store.autoSyncAllCache) {
            startCacheSync(enableOnSuccess = false, manual = false)
        }
    }

    private fun installAppUpdate(file: File) {
        val context = getApplication<Application>()
        if (!context.packageManager.canRequestPackageInstalls()) {
            openInstallPermissionSettings(context)
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onSuccess {
                _state.update {
                    it.copy(appUpdate = it.appUpdate.copy(prompt = null, downloading = false))
                }
            }
            .onFailure { e ->
                _state.update {
                    it.copy(
                        appUpdate = it.appUpdate.copy(
                            downloading = false,
                            downloadError = e.message ?: I18n.translate("Не удалось открыть файл"),
                        ),
                    )
                }
            }
    }

    private fun openInstallPermissionSettings(context: Application) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun setAppLockMode(mode: AppLockMode): Boolean {
        if (mode != AppLockMode.OFF && store.appLockPinHash.isNullOrBlank()) return false
        store.appLockMode = mode.name
        _state.update {
            it.copy(
                security = it.security.copy(
                    mode = mode,
                    locked = if (mode == AppLockMode.OFF) false else it.security.locked,
                ),
            )
        }
        return true
    }

    fun setAppLockTimeout(seconds: Int) {
        if (seconds !in listOf(0, 30, 60, 300)) return
        store.appLockTimeoutSec = seconds
        _state.update { it.copy(security = it.security.copy(timeoutSec = seconds)) }
    }

    fun setAppLockPin(pin: String): Boolean {
        if (!SecurityPin.isValid(pin)) return false
        val salt = SecurityPin.newSalt()
        store.appLockPinSalt = salt
        store.appLockPinHash = SecurityPin.hash(pin, salt)
        _state.update { it.copy(security = it.security.copy(pinSet = true)) }
        return true
    }

    fun clearAppLockPin(): Boolean {
        if (_state.value.security.mode != AppLockMode.OFF) return false
        store.appLockPinSalt = null
        store.appLockPinHash = null
        _state.update { it.copy(security = it.security.copy(pinSet = false)) }
        return true
    }

    fun verifyAppLockPin(pin: String): Boolean {
        val salt = store.appLockPinSalt ?: return false
        val hash = store.appLockPinHash ?: return false
        return SecurityPin.verify(pin, salt, hash)
    }

    fun unlockAppWithPin(pin: String): Boolean {
        if (!verifyAppLockPin(pin)) return false
        unlockApp()
        return true
    }

    fun unlockApp() {
        _state.update { it.copy(security = it.security.copy(locked = false)) }
    }

    fun lockApp() {
        if (_state.value.security.mode == AppLockMode.OFF) return
        _state.update { it.copy(security = it.security.copy(locked = true)) }
    }

    fun onAppBackgrounded(now: Long = System.currentTimeMillis()) {
        val security = _state.value.security
        if (security.mode == AppLockMode.OFF) return
        lastBackgroundAt = now
        if (AppLockPolicy.lockOnBackground(lockEnabled = true, timeoutSec = security.timeoutSec)) {
            _state.update { it.copy(security = it.security.copy(locked = true)) }
        }
    }

    fun onAppForegrounded(now: Long = System.currentTimeMillis()) {
        autoSyncAllCacheIfEnabled()
        val security = _state.value.security
        if (security.mode == AppLockMode.OFF) {
            lastBackgroundAt = 0L
            return
        }
        val started = lastBackgroundAt
        lastBackgroundAt = 0L
        if (
            AppLockPolicy.lockOnForeground(
                lockEnabled = true,
                timeoutSec = security.timeoutSec,
                backgroundedAt = started,
                now = now,
            )
        ) {
            _state.update { it.copy(security = it.security.copy(locked = true)) }
        }
    }

    fun setEncryptLocalCache(enabled: Boolean) {
        store.encryptLocalCache = enabled
        LocalCrypto.setEnabled(getApplication(), enabled)
        _state.update { it.copy(security = it.security.copy(encryptCache = enabled)) }
        if (enabled) {
            viewModelScope.launch(Dispatchers.IO) { cache.migrateEncryption() }
        }
    }

    private fun biometricAvailable(): Boolean = runCatching {
        BiometricManager.from(getApplication<Application>())
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }.getOrDefault(false)

    fun setAppUpdateAutoCheck(enabled: Boolean) {
        store.autoAppUpdateCheck = enabled
        _state.update {
            it.copy(
                appUpdate = it.appUpdate.copy(
                    autoCheck = enabled,
                    prompt = null,
                    error = null,
                ),
            )
        }
        if (enabled) checkAppUpdate()
    }

    /**
     * Checks the original Poznote releases once per server version, so the
     * settings screen can show "(update available)" next to the server
     * version. The server itself can only be updated from its own web UI, so
     * no other UI is shown for this check.
     */
    private fun checkServerUpdate(serverVersion: String) {
        if (serverUpdateCheckedVersion == serverVersion) return
        serverUpdateCheckedVersion = serverVersion
        viewModelScope.launch {
            val latest = runCatching { AppUpdateChecker.latestServerVersion() }.getOrNull()
            if (latest == null) {
                // Allow another attempt on the next load, e.g. after being offline.
                if (serverUpdateCheckedVersion == serverVersion) {
                    serverUpdateCheckedVersion = null
                }
                return@launch
            }
            val newer = AppUpdateChecker.isNewer(latest, serverVersion)
            _state.update {
                if (it.serverVersion == serverVersion) {
                    it.copy(serverUpdateAvailable = newer)
                } else {
                    it
                }
            }
        }
    }

    fun checkAppUpdate(manual: Boolean = false) {
        if (!manual && !store.autoAppUpdateCheck) return
        if (_state.value.appUpdate.checking) return
        viewModelScope.launch {
            _state.update { it.copy(appUpdate = it.appUpdate.copy(checking = true, error = null)) }
            try {
                val release = AppUpdateChecker.latest()
                if (release == null) {
                    _state.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                checking = false,
                                latest = null,
                                updateAvailable = false,
                                prompt = null,
                                error = null,
                            ),
                        )
                    }
                    return@launch
                }
                val newer = AppUpdateChecker.isNewer(release.version, BuildConfig.VERSION_NAME)
                val now = System.currentTimeMillis()
                val lastVersion = store.lastAppUpdateNoticeVersion
                val lastAt = store.lastAppUpdateNoticeAt
                val due = newer && (
                    manual ||
                        lastVersion != release.version ||
                        now - lastAt >= APP_UPDATE_NOTICE_INTERVAL_MS
                    )
                if (due) {
                    store.lastAppUpdateNoticeVersion = release.version
                    store.lastAppUpdateNoticeAt = now
                }
                _state.update { state ->
                    state.copy(
                        appUpdate = state.appUpdate.copy(
                            checking = false,
                            latest = release,
                            updateAvailable = newer,
                            // Both the automatic and the manual check use the
                            // same styled dialog. Manual checks always show it,
                            // even when automatic checks are disabled.
                            prompt = if (due) release else if (newer) state.appUpdate.prompt else null,
                            error = null,
                        ),
                    )
                }
            } catch (e: Exception) {
                if (store.autoAppUpdateCheck || manual) {
                    _state.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                checking = false,
                                error = e.message ?: "Не удалось проверить обновления",
                            ),
                        )
                    }
                }
            }
        }
    }

    fun exportAllNotes(target: java.io.File, structured: Boolean, onDone: (java.io.File?) -> Unit = {}) {
        viewModelScope.launch {
            updateTools { it.copy(exportBusy = true, exportMessage = null) }
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val workspace = _state.value.workspace
                val file = if (structured) {
                    client.exportStructuredToFile(workspace, target)
                } else {
                    client.exportAllNotesToFile(workspace, target)
                }
                updateTools { it.copy(exportBusy = false, exportMessage = "Экспорт готов: ${file.name}") }
                onDone(file)
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        exportBusy = false,
                        exportMessage = (e as? ApiException)?.message ?: e.message,
                    )
                }
                onDone(null)
            }
        }
    }

    fun exportAttachments(target: java.io.File, onDone: (java.io.File?) -> Unit = {}) {
        viewModelScope.launch {
            updateTools { it.copy(exportBusy = true, exportMessage = null) }
            try {
                val file = api?.exportAttachmentsToFile(target) ?: throw ApiException(400, "Нет подключения")
                updateTools { it.copy(exportBusy = false, exportMessage = "Экспорт готов: ${file.name}") }
                onDone(file)
            } catch (e: Exception) {
                updateTools {
                    it.copy(
                        exportBusy = false,
                        exportMessage = (e as? ApiException)?.message ?: e.message,
                    )
                }
                onDone(null)
            }
        }
    }

    fun exportNote(noteId: Int, format: String, target: java.io.File, onDone: (java.io.File?) -> Unit = {}) {
        if (_state.value.localMode) {
            val note = localStore.note(noteId)
            if (note == null) {
                onDone(null)
                return
            }
            viewModelScope.launch {
                val file = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    runCatching {
                        target.parentFile?.mkdirs()
                        target.writeText(localExportNoteText(note, format))
                        target
                    }.getOrNull()
                }
                onDone(file)
            }
            return
        }
        viewModelScope.launch {
            try {
                val file = api?.exportNoteToFile(noteId, format, target)
                onDone(file)
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
                onDone(null)
            }
        }
    }

    fun exportFolder(folderId: Int, target: java.io.File, onDone: (java.io.File?) -> Unit = {}) {
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            val folder = localStore.folders(workspace).firstOrNull { it.id == folderId }
            if (folder == null) {
                onDone(null)
                return
            }
            viewModelScope.launch {
                val file = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    runCatching {
                        target.parentFile?.mkdirs()
                        val ids = diaryFolderIds(folderId, localStore.folders(workspace))
                        val notes = localStore.notes(workspace).filter { it.folderId != null && it.folderId in ids }
                        java.util.zip.ZipOutputStream(java.io.BufferedOutputStream(target.outputStream())).use { zip ->
                            notes.forEach { summary ->
                                val note = localStore.note(summary.id) ?: return@forEach
                                val format = if (note.type == "note") "html" else "markdown"
                                val extension = if (format == "html") "html" else "md"
                                val entryName = "${localSafeFileName(note.heading.ifBlank { "note-${note.id}" })}.$extension"
                                zip.putNextEntry(java.util.zip.ZipEntry(entryName))
                                zip.write(localExportNoteText(note, format, embedImages = false).toByteArray())
                                zip.closeEntry()
                                localStore.attachments(note.id).forEach { attachment ->
                                    val source = localStore.attachmentFile(attachment.id) ?: return@forEach
                                    zip.putNextEntry(java.util.zip.ZipEntry("attachments/${attachment.id}"))
                                    source.inputStream().use { it.copyTo(zip) }
                                    zip.closeEntry()
                                }
                            }
                        }
                        target
                    }.getOrNull()
                }
                onDone(file)
            }
            return
        }
        viewModelScope.launch {
            try {
                val file = api?.exportFolderToFile(folderId, _state.value.workspace, target)
                onDone(file)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(null)
            }
        }
    }

    private fun localSafeFileName(value: String): String =
        value.replace(Regex("[\\\\/:*?\"<>|\\r\\n]"), "_").trim().ifBlank { "note" }.take(80)

    fun isLocalFullBackup(file: File): Boolean = LocalBackup.isFullBackup(file)

    fun exportLocalFullBackup(target: File, onDone: (File?) -> Unit = {}) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    LocalBackup(getApplication(), localStore, store, cache).export(target)
                    target
                }.getOrNull()
            }
            onDone(file)
        }
    }

    fun restoreLocalFullBackup(file: File, onDone: (Boolean, String?) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    LocalBackup(getApplication(), localStore, store, cache).restore(file)
                }
            }
            result.onSuccess { stats ->
                localLoadJob?.cancel()
                localLoadToken++
                applyRestoredLocalBackup()
                onDone(
                    true,
                    I18n.translate("Резервная копия восстановлена") +
                        ": ${stats.notes} ${I18n.translate("заметок")}",
                )
            }.onFailure { error ->
                onDone(
                    false,
                    I18n.translate("Не удалось восстановить резервную копию") +
                        ": " + (error.message ?: ""),
                )
            }
        }
    }

    private fun applyRestoredLocalBackup() {
        store.localMode = true
        val language = if (store.languageMode == "manual") {
            I18n.normalize(store.manualLanguage)
        } else {
            systemLanguage()
        }
        I18n.setLanguage(language)
        _state.update {
            it.copy(
                theme = store.theme,
                dayTheme = store.dayTheme,
                nightTheme = store.nightTheme,
                serverTheme = store.serverTheme,
                codeBlockLineNumbers = store.codeBlockLineNumbers,
                codeBlockWordWrap = store.codeBlockWordWrap,
                sortMode = store.noteSort,
                languageMode = store.languageMode,
                language = language,
                kanbanCompleted = store.kanbanCompleted.associateWith { true },
                pinnedFolders = store.pinnedFolders,
                favoriteFolders = store.favoriteFolders,
                notes = emptyList(),
                folders = emptyList(),
                tags = emptyList(),
                selectedNote = null,
                selectedAttachments = emptyList(),
                selectedTasks = emptyList(),
                selectedReminder = null,
                searchResults = null,
                searchQuery = "",
                loading = true,
                restored = true,
            )
        }
        ReminderScheduler.rescheduleStored(getApplication())
        restoreLocalSession()
    }

    fun exportLocalArchive(target: java.io.File, onDone: (java.io.File?) -> Unit = {}) {
        val workspace = _state.value.workspace
        if (workspace == null) {
            onDone(null)
            return
        }
        viewModelScope.launch {
            val file = kotlinx.coroutines.withContext(Dispatchers.IO) {
                runCatching {
                    writeLocalArchive(workspace, target)
                    target
                }.getOrNull()
            }
            onDone(file)
        }
    }

    private fun writeLocalArchive(workspace: String, target: java.io.File) {
        target.parentFile?.mkdirs()
        val folders = localStore.folders(workspace)
        val notes = localStore.notes(workspace, "manual")
        val addedAttachments = mutableSetOf<String>()
        java.util.zip.ZipOutputStream(java.io.BufferedOutputStream(target.outputStream())).use { zip ->
            fun add(name: String, bytes: ByteArray) {
                zip.putNextEntry(java.util.zip.ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            val readme = buildString {
                append("# Poznote Structured Export\n\n")
                append("This archive contains your Poznote notes organized in folders matching your Poznote folder structure.\n\n")
                append("**Workspace:** ").append(workspace).append("\n\n")
                append("**Export date:** ")
                append(java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))
                append("\n\n## Structure\n\n")
                append("- Each folder from Poznote is represented as a directory in this archive\n")
                append("- Notes are saved with their original type (.html or .md)\n")
                append("- Markdown files include YAML front matter with metadata (title, tags, etc.)\n")
                append("- Notes without a folder are placed in the 'Uncategorized' directory\n\n")
            }
            add("README.md", readme.toByteArray())
            notes.forEach { summary ->
                val note = localStore.note(summary.id) ?: return@forEach
                val segments = localFolderSegments(folders, note.folderId)
                val directory = if (segments.isEmpty()) "Uncategorized/" else segments.joinToString("/") + "/"
                val type = if (note.type == "markdown" || note.type == "tasklist") "md" else "html"
                val heading = archiveSafeName(note.heading.ifBlank { "New note" })
                val entryName = directory + heading + "." + type
                val depth = segments.size.coerceAtLeast(1)
                val content = if (type == "md") {
                    val body = if (note.type == "tasklist") {
                        localTasklistMarkdown(note.id)
                    } else {
                        note.content
                    }
                    localArchiveFrontMatter(note, segments.joinToString("/").ifBlank { "Default" }) +
                        "\n\n" + localizeArchiveAttachmentUrls(body, depth)
                } else {
                    localizeArchiveAttachmentUrls(note.content, depth)
                }
                add(entryName, content.toByteArray())
                localStore.attachments(note.id).forEach { attachment ->
                    if (!addedAttachments.add(attachment.id)) return@forEach
                    val source = localStore.attachmentFile(attachment.id) ?: return@forEach
                    zip.putNextEntry(java.util.zip.ZipEntry("attachments/${attachment.id}"))
                    source.inputStream().buffered().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            folders.forEach { folder ->
                val segments = localFolderSegments(folders, folder.id)
                if (segments.isEmpty()) return@forEach
                val hasDirectNotes = notes.any { it.folderId == folder.id }
                if (!hasDirectNotes) {
                    add(segments.joinToString("/") + "/.gitkeep", ByteArray(0))
                }
            }
        }
    }

    private fun localFolderSegments(folders: List<Folder>, folderId: Int?): List<String> {
        if (folderId == null) return emptyList()
        val byId = folders.associateBy { it.id }
        val segments = mutableListOf<String>()
        var current: Int? = folderId
        var guard = 0
        while (current != null && guard < 50) {
            val folder = byId[current] ?: break
            segments.add(0, folder.name)
            current = folder.parentId
            guard++
        }
        return segments
    }

    private fun archiveSafeName(value: String): String {
        val safe = value.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim('.', ' ')
        return safe.ifBlank { "Untitled" }
    }

    private fun localArchiveFrontMatter(note: Note, folderPath: String): String {
        val metadata = StringBuilder("---\n")
        metadata.append("title: ").append(localExportGson.toJson(note.heading.ifBlank { "New note" })).append('\n')
        if (note.tagList.isNotEmpty()) {
            metadata.append("tags:\n")
            note.tagList.forEach { tag ->
                metadata.append("  - ").append(localExportGson.toJson(tag)).append('\n')
            }
        }
        metadata.append("folder: ").append(localExportGson.toJson(folderPath)).append('\n')
        if (note.type == "tasklist") metadata.append("type: tasklist\n")
        metadata.append("favorite: ").append(if (note.favorite == 1) "true" else "false").append('\n')
        DiaryDates.exportStamp(note.created)?.let { metadata.append("created: ").append(localExportGson.toJson(it)).append('\n') }
        DiaryDates.exportStamp(note.updated)?.let { metadata.append("updated: ").append(localExportGson.toJson(it)).append('\n') }
        metadata.append("---\n")
        return metadata.toString()
    }

    private fun localTasklistMarkdown(noteId: Int): String = buildString {
        localTasksFor(noteId).forEach { task ->
            val priority = when {
                task.important || task.priority == "high" -> "high"
                task.priority == "medium" -> "medium"
                task.priority == "low" -> "low"
                else -> null
            }
            var text = task.text
            if (priority == "high") {
                text = text.lines().joinToString("\n") { line ->
                    if (line.isBlank()) line else "**${line.trim()}**"
                }
            }
            val suffix = when (priority) {
                "high" -> " ⭐"
                "medium" -> " 🔼"
                "low" -> " 🔽"
                else -> ""
            } + localTaskDueMarker(task.dueAt)
            append("- ").append(if (task.completed) "[x]" else "[ ]").append(' ').append(text).append(suffix).append('\n')
            task.subtasks.forEach { subtask ->
                append("    - ").append(if (subtask.completed) "[x]" else "[ ]").append(' ')
                    .append(subtask.text).append('\n')
            }
        }
    }

    private fun localTaskDueMarker(value: String?): String {
        val raw = value?.trim().orEmpty()
        val match = Regex("""^(\d{4}-\d{2}-\d{2})(?:[T ](\d{2}:\d{2}))?""").find(raw) ?: return ""
        return " 📅 " + match.groupValues[1] + match.groupValues[2].takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
    }

    private fun localizeArchiveAttachmentUrls(text: String, depth: Int): String {
        val prefix = "../".repeat(depth)
        val fake = Regex("""http://poznote\.local/attachments/([A-Za-z0-9._-]+)""")
        val file = Regex("""file://[^\s"'<>]*/attachments/([A-Za-z0-9._-]+)""")
        val localized = fake.replace(text) { match -> prefix + "attachments/" + match.groupValues[1] }
        return file.replace(localized) { match -> prefix + "attachments/" + match.groupValues[1] }
    }

    fun importLocalArchive(file: java.io.File, onDone: (Boolean, String?) -> Unit = { _, _ -> }) {
        val workspace = _state.value.workspace
        if (workspace == null) {
            onDone(false, I18n.translate("Нет локального пространства"))
            return
        }
        viewModelScope.launch {
            val result = kotlinx.coroutines.withContext(Dispatchers.IO) {
                runCatching { importLocalArchiveFile(workspace, file) }
                    .getOrElse { error -> 0 to (error.message ?: I18n.translate("Не удалось импортировать архив")) }
            }
            loadLocalWorkspace(workspace)
            onDone(result.first > 0, result.second)
        }
    }

    private fun importLocalArchiveFile(workspace: String, file: java.io.File): Pair<Int, String?> {
        val tempRoot = java.io.File(
            getApplication<Application>().cacheDir,
            "imports/attachments-${System.currentTimeMillis()}",
        ).apply { mkdirs() }
        var imported = 0
        val errors = mutableListOf<String>()
        val folderCache = mutableMapOf<String, Int?>()
        try {
            // First pass: spill attachments to the cache directory one at a time.
            // The old implementation kept every note and attachment in RAM.
            java.util.zip.ZipInputStream(file.inputStream().buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory) {
                        val name = normalizeZipEntryName(entry.name)
                        if (isAttachmentEntry(name)) {
                            val id = name.substringAfterLast('/')
                            val target = java.io.File(tempRoot, id)
                            if (isSafeAttachmentId(id) && !target.exists()) {
                                target.outputStream().buffered().use { output -> zip.copyTo(output) }
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
            // Second pass: read notes one by one and insert them in a single transaction.
            localStore.transaction {
                java.util.zip.ZipInputStream(file.inputStream().buffered()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        val name = normalizeZipEntryName(entry.name)
                        if (!entry.isDirectory && isNoteEntry(name)) {
                            val bytes = zip.readBytes()
                            runCatching {
                                importArchiveNote(
                                    workspace = workspace,
                                    name = name,
                                    bytes = bytes,
                                    attachmentsDir = tempRoot,
                                    folderCache = folderCache,
                                )
                            }.onFailure {
                                errors += name + ": " + (it.message ?: "error")
                            }.onSuccess {
                                imported++
                            }
                        }
                        zip.closeEntry()
                    }
                }
            }
        } finally {
            tempRoot.deleteRecursively()
        }
        val message = when {
            imported == 0 -> errors.firstOrNull() ?: I18n.translate("В архиве не найдено заметок")
            errors.isNotEmpty() -> "${I18n.translate("Импортировано заметок:")} $imported, " +
                "${I18n.translate("ошибок:")} ${errors.size}"
            else -> "${I18n.translate("Импортировано заметок:")} $imported"
        }
        return imported to message
    }

    private fun normalizeZipEntryName(raw: String): String =
        raw.replace('\\', '/').trimStart('/')

    private fun isAttachmentEntry(name: String): Boolean =
        name.startsWith("attachments/") || name.contains("/attachments/")

    private fun isNoteEntry(name: String): Boolean {
        if (name.isEmpty() || name.startsWith("__MACOSX/")) return false
        if (name.substringAfterLast('/').startsWith(".")) return false
        if (isAttachmentEntry(name)) return false
        val extension = name.substringAfterLast('.', "").lowercase()
        val base = name.substringAfterLast('/')
        return extension in setOf("html", "md", "markdown", "txt", "json") &&
            !base.equals("index.html", ignoreCase = true) &&
            !base.equals("README.md", ignoreCase = true)
    }

    private fun isSafeAttachmentId(id: String): Boolean =
        id.isNotBlank() && id.matches(Regex("""[A-Za-z0-9._-]+"""))

    private fun importArchiveNote(
        workspace: String,
        name: String,
        bytes: ByteArray,
        attachmentsDir: java.io.File,
        folderCache: MutableMap<String, Int?>,
    ) {
        val extension = name.substringAfterLast('.', "").lowercase()
        var text = bytes.toString(Charsets.UTF_8)
        var frontMatter: Map<String, String> = emptyMap()
        if (extension == "md" || extension == "markdown") {
            val parsed = parseArchiveFrontMatter(text)
            frontMatter = parsed.first
            text = parsed.second
        }
        var type = when (extension) {
            "md", "markdown" -> "markdown"
            else -> "note"
        }
        if ((type == "markdown" && frontMatter["type"].equals("tasklist", ignoreCase = true))) {
            val converted = markdownTasksToJson(text)
            if (converted != null) {
                text = converted
                type = "tasklist"
            }
        } else if (type == "note") {
            val trimmed = text.trimStart()
            if (trimmed.startsWith("[")) {
                val parsedTasks = runCatching { localGson.fromJson<List<TaskItem>>(text, localTasksType) }.getOrNull()
                if (parsedTasks != null) type = "tasklist"
            }
        }
        val title = frontMatter["title"]?.takeIf { it.isNotBlank() }
            ?: extractArchiveHtmlTitle(text).takeIf {
                name.substringAfterLast('/').substringBeforeLast('.').matches(Regex("""\d+"""))
            }
            ?: archiveTitleFromName(name)
        val tags = frontMatter["tags"].orEmpty()
        val favorite = frontMatter["favorite"].equals("true", ignoreCase = true)
        val created = DiaryDates.importStamp(frontMatter["created"])
        val updated = DiaryDates.importStamp(frontMatter["updated"])
        val rawDir = name.substringBeforeLast('/', "").trim('/')
        var segments = if (rawDir.isEmpty() ||
            rawDir.equals("Uncategorized", ignoreCase = true)
        ) {
            emptyList()
        } else {
            rawDir.split('/').filter { it.isNotBlank() }
        }
        if (segments.isEmpty()) {
            val frontFolder = frontMatter["folder"]?.trim().orEmpty()
            if (frontFolder.isNotBlank() && !frontFolder.equals("Default", ignoreCase = true)) {
                segments = frontFolder.split('/').filter { it.isNotBlank() }
            }
        }
        val folderId = localStore.ensureFolderPath(workspace, segments, folderCache)
        // Local mode follows Poznote 7: an imported HTML note becomes Markdown.
        val rawContent = if (type == "note") {
            type = "markdown"
            HtmlToMarkdown.convert(archiveHtmlBody(text))
        } else {
            text
        }
        val content = localizeImportedAttachmentUrls(rawContent)
        val note = localStore.createImportedNote(
            workspace = workspace,
            type = type,
            folderId = folderId,
            heading = title,
            content = content,
            tags = tags,
            favorite = favorite,
            created = created,
            updated = updated,
        )
        Regex("""attachments/([A-Za-z0-9._-]+)""").findAll(content)
            .map { it.groupValues[1] }
            .distinct()
            .forEach { id ->
                val attachment = java.io.File(attachmentsDir, id)
                if (isSafeAttachmentId(id) && attachment.isFile) {
                    localStore.saveAttachmentFromFile(
                        noteId = note.id,
                        id = id,
                        source = attachment,
                        filename = id,
                        displayName = id,
                        mime = archiveMime(id),
                    )
                }
            }
    }

    private fun parseArchiveFrontMatter(text: String): Pair<Map<String, String>, String> {
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        if (!normalized.startsWith("---\n")) return emptyMap<String, String>() to normalized
        val end = normalized.indexOf("\n---\n", 4)
        if (end < 0) return emptyMap<String, String>() to normalized
        val header = normalized.substring(4, end)
        val body = normalized.substring(end + 5)
        val metadata = mutableMapOf<String, String>()
        val tags = mutableListOf<String>()
        var current: String? = null
        header.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            if (trimmed.startsWith("- ") && current != null) {
                val raw = trimmed.removePrefix("- ").trim()
                val value = runCatching { localGson.fromJson(raw, String::class.java) }.getOrNull() ?: raw.trim('"', '\'')
                if (current == "tags") tags += value
                return@forEach
            }
            val colon = trimmed.indexOf(':')
            if (colon <= 0) return@forEach
            val key = trimmed.substring(0, colon).trim().lowercase()
            val rawValue = trimmed.substring(colon + 1).trim()
            current = key
            if (key == "tags" && rawValue.isEmpty()) return@forEach
            val value = runCatching { localGson.fromJson(rawValue, String::class.java) }
                .getOrNull() ?: rawValue.trim('"', '\'')
            metadata[key] = value
        }
        if (tags.isNotEmpty()) metadata["tags"] = tags.joinToString(", ")
        return metadata to body.trimStart('\n')
    }

    private fun archiveTitleFromName(name: String): String {
        val base = name.substringAfterLast('/').substringBeforeLast('.')
        return base.replace(Regex("""_\d+$"""), "").ifBlank { I18n.translate("Новая заметка") }
    }

    private fun extractArchiveHtmlTitle(html: String): String? {
        if (!html.contains("<", ignoreCase = false)) return null
        val match = Regex("""(?is)<title[^>]*>(.*?)</title>""").find(html)
            ?: Regex("""(?is)<h1[^>]*>(.*?)</h1>""").find(html)
            ?: return null
        return match.groupValues[1].replace(Regex("""<[^>]+>"""), "").trim().ifBlank { null }
    }

    private fun archiveHtmlBody(html: String): String {
        val withoutStyles = html.replace(Regex("""(?is)<style[^>]*>.*?</style>"""), "")
        val body = Regex("""(?is)<body[^>]*>(.*?)</body>""").find(withoutStyles)?.groupValues?.get(1)
        return (body ?: withoutStyles).trim()
    }

    private fun archiveMime(name: String): String {
        val extension = name.substringAfterLast('.', "").lowercase()
        return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/octet-stream"
    }

    private fun localizeImportedAttachmentUrls(text: String): String {
        if (text.contains("http://poznote.local/attachments/")) return text
        val relative = Regex("""(?:\.\./|\./)*attachments/([A-Za-z0-9._-]+)""")
        val api = Regex("""/api/v1/notes/\d+/attachments/([A-Za-z0-9._-]+)""")
        val localized = relative.replace(text) { match ->
            "http://poznote.local/attachments/" + match.groupValues[1]
        }
        return api.replace(localized) { match ->
            "http://poznote.local/attachments/" + match.groupValues[1]
        }
    }

    private fun markdownTasksToJson(markdown: String): String? {
        val items = mutableListOf<TaskItem>()
        var parentIndent: Int? = null
        markdown.replace("\r\n", "\n").lines().forEach { line ->
            val match = Regex("""^(\s*)[-*+]\s+\[([ xX])]\s+(.*)$""").find(line)
            if (match == null) return@forEach
            val indent = match.groupValues[1].replace("\t", "    ").length
            var text = match.groupValues[3].trim()
            val completed = match.groupValues[2].equals("x", ignoreCase = true)
            var dueAt: String? = null
            Regex("""\s*📅\s*(\d{4}-\d{2}-\d{2})(?:[ T](\d{2}:\d{2}))?\s*$""").find(text)?.let { due ->
                dueAt = due.groupValues[1] + due.groupValues[2].takeIf { it.isNotBlank() }?.let { "T$it" }.orEmpty()
                text = text.substring(0, due.range.first).trimEnd()
            }
            val priority = when {
                text.endsWith("⭐") || text.endsWith("⏫") || text.endsWith("🔺") -> "high"
                text.endsWith("🔼") -> "medium"
                text.endsWith("🔽") || text.endsWith("⏬") -> "low"
                else -> null
            }
            if (priority != null) {
                text = text.dropLast(1).trimEnd()
                if (priority == "high") {
                    text = text.lines().joinToString("\n") {
                        it.removePrefix("**").removeSuffix("**")
                    }
                }
            }
            if (parentIndent != null && indent > parentIndent && items.isNotEmpty()) {
                val last = items.removeAt(items.lastIndex)
                items += last.copy(
                    subtasks = last.subtasks + Subtask(
                        id = java.math.BigDecimal.valueOf(System.nanoTime()),
                        text = text,
                        completed = completed,
                    ),
                )
            } else {
                parentIndent = indent
                items += TaskItem(
                    id = java.math.BigDecimal.valueOf(System.nanoTime()),
                    text = text,
                    completed = completed,
                    priority = priority,
                    important = priority == "high",
                    dueAt = dueAt,
                )
            }
        }
        return if (items.isEmpty()) null else localGson.toJson(items)
    }

    private fun localExportNoteText(note: Note, format: String, embedImages: Boolean = true): String {
        val text = when (format) {
            "json" -> localGson.toJson(note)
            "markdown" -> buildString {
                append("# ").append(note.heading).append("\n\n")
                when (note.type) {
                    "tasklist" -> localTasksFor(note.id).forEach { task ->
                        append(if (task.completed) "- [x] " else "- [ ] ").append(task.text).append("\n")
                    }
                    "markdown" -> append(note.content)
                    else -> append(Html.fromHtml(note.content, Html.FROM_HTML_MODE_LEGACY).toString().trim())
                }
            }
            else -> buildString {
                append("<!doctype html><html><head><meta charset=\"utf-8\"><title>")
                append(escapeHtml(note.heading))
                append("</title></head><body>")
                append("<h1>").append(escapeHtml(note.heading)).append("</h1>")
                when (note.type) {
                    "tasklist" -> {
                        append("<ul>")
                        localTasksFor(note.id).forEach { task ->
                            append("<li>").append(if (task.completed) "☑ " else "☐ ")
                                .append(escapeHtml(task.text)).append("</li>")
                        }
                        append("</ul>")
                    }
                    "markdown" -> append("<pre>").append(escapeHtml(note.content)).append("</pre>")
                    else -> append(note.content)
                }
                append("</body></html>")
            }
        }
        return if (format == "json") text else localizeAttachmentUrls(text, embedImages)
    }

    private fun localizeAttachmentUrls(text: String, embed: Boolean): String =
        Regex("""http://poznote\.local/attachments/([A-Za-z0-9._-]+)""").replace(text) { match ->
            val id = match.groupValues[1]
            if (!embed) {
                "attachments/$id"
            } else {
                val file = localStore.attachmentFile(id)
                if (file == null) {
                    match.value
                } else {
                    val mime = localStore.attachment(id)?.fileType ?: "application/octet-stream"
                    val encoded = android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP)
                    "data:$mime;base64,$encoded"
                }
            }
        }

    private fun escapeHtml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")


    /** Remembers the workspace for the account being used, so switching back
     *  reopens the same one instead of a default. */
    private fun rememberWorkspace(name: String?, accountKey: String? = currentAccountKey()) {
        store.lastWorkspace = name
        if (accountKey != null) store.setWorkspaceFor(accountKey, name)
    }

    private fun workspaceFor(accountKey: String?): String? =
        accountKey?.let { store.workspaceFor(it) } ?: store.lastWorkspace

    private suspend fun chooseServerWorkspace(
        client: ApiClient,
        workspaces: List<Workspace>,
        accountKey: String? = currentAccountKey(),
    ): String? {
        val last = workspaceFor(accountKey)?.takeIf { name -> workspaces.any { it.name == name } }
        if (last != null) return last
        val ordered = workspaces.map { it.name }.filterNot { name ->
            name.equals("Archives", ignoreCase = true) ||
                name.equals("Templates", ignoreCase = true) ||
                name.equals("Trash", ignoreCase = true)
        }
        for (name in ordered) {
            val hasNotes = runCatching { client.allNotes(name, "updated_desc").isNotEmpty() }
                .getOrDefault(false)
            if (hasNotes) return name
        }
        return ordered.firstOrNull() ?: workspaces.firstOrNull()?.name
    }

    private suspend fun applyServerTheme(client: ApiClient) {
        val raw = runCatching { client.settings(listOf("theme"))["theme"] }
            .getOrNull()
            ?.trim()
            ?.lowercase()
        val resolved = when {
            raw.isNullOrBlank() -> store.serverTheme
            raw == "system" -> AppTheme.SYSTEM
            else -> AppTheme.entries.firstOrNull {
                it != AppTheme.SERVER && it.name.equals(raw, ignoreCase = true)
            } ?: store.serverTheme
        }
        store.serverTheme = resolved
        _state.update { it.copy(serverTheme = resolved) }
    }

    /**
     * The account's code-block preferences, the same two settings the Poznote
     * web UI writes. They make the in-app Markdown preview match the original
     * note: line numbers and long-line wrapping.
     */
    private suspend fun applyServerCodeBlockSettings(client: ApiClient) {
        val settings = runCatching {
            client.settings(listOf("code_block_line_numbers", "code_block_word_wrap"))
        }.getOrNull() ?: return
        val lineNumbers = settingFlag(settings["code_block_line_numbers"], false)
        val wordWrap = settingFlag(settings["code_block_word_wrap"], true)
        store.codeBlockLineNumbers = lineNumbers
        store.codeBlockWordWrap = wordWrap
        _state.update { it.copy(codeBlockLineNumbers = lineNumbers, codeBlockWordWrap = wordWrap) }
    }

    private fun settingFlag(raw: String?, fallback: Boolean): Boolean =
        when (raw?.trim()?.lowercase()) {
            "1", "true", "yes", "on" -> true
            "0", "false", "no", "off" -> false
            else -> fallback
        }

    fun setCodeBlockLineNumbers(enabled: Boolean) {
        store.codeBlockLineNumbers = enabled
        _state.update { it.copy(codeBlockLineNumbers = enabled) }
        saveCodeBlockSetting("code_block_line_numbers", enabled)
    }

    fun setCodeBlockWordWrap(enabled: Boolean) {
        store.codeBlockWordWrap = enabled
        _state.update { it.copy(codeBlockWordWrap = enabled) }
        saveCodeBlockSetting("code_block_word_wrap", enabled)
    }

    private fun saveCodeBlockSetting(key: String, enabled: Boolean) {
        if (_state.value.localMode || _state.value.sharedWorkspace != null) return
        val client = mainApi ?: api ?: return
        viewModelScope.launch {
            runCatching { client.saveSetting(key, if (enabled) "1" else "0") }
        }
    }

    private fun applyServerLanguage(code: String?) {
        val normalized = I18n.normalize(code?.takeIf { it.isNotBlank() } ?: systemLanguage())
        store.serverLanguage = normalized
        _state.update { it.copy(serverLanguage = normalized) }
        if (store.languageMode != "manual") {
            I18n.setLanguage(normalized)
            _state.update { it.copy(language = normalized) }
        }
    }

    fun setAppLanguage(mode: String, code: String? = null) {
        if (mode == "manual") {
            val normalized = I18n.normalize(code)
            store.languageMode = "manual"
            store.manualLanguage = normalized
            I18n.setLanguage(normalized)
            _state.update { it.copy(languageMode = "manual", language = normalized) }
        } else {
            store.languageMode = "auto"
            store.manualLanguage = null
            val server = _state.value.serverLanguage ?: systemLanguage()
            I18n.setLanguage(server)
            _state.update { it.copy(languageMode = "auto", language = server) }
        }
    }

    fun logout() {
        cacheSyncJob?.cancel()
        cacheSyncJob = null
        if (_state.value.localMode) {
            exitLocalMode()
            return
        }
        val mode = store.languageMode
        val manual = store.manualLanguage
        val server = store.serverLanguage
        val lastServer = _state.value.lastServer.ifBlank { store.lastServer.orEmpty() }
        val lastUsername = _state.value.lastUsername.ifBlank { store.lastUsername.orEmpty() }
        val savedAccounts = store.accounts()
        store.clear()
        savedAccounts.forEach { store.saveAccount(it) }
        api = null
        mainApi = null
        store.languageMode = mode
        store.manualLanguage = manual
        store.serverLanguage = server
        store.lastServer = lastServer
        store.lastUsername = lastUsername
        val language = if (mode == "manual") I18n.normalize(manual) else systemLanguage()
        I18n.setLanguage(language)
        _state.value = AppUiState(
            restored = true,
            theme = store.theme,
            serverTheme = store.serverTheme,
            codeBlockLineNumbers = store.codeBlockLineNumbers,
            codeBlockWordWrap = store.codeBlockWordWrap,
            language = language,
            languageMode = mode,
            serverLanguage = server,
            lastServer = lastServer,
            lastUsername = lastUsername,
            seenWorkspaceShares = store.seenWorkspaceShares,
        )
        _state.update { it.copy(accounts = buildAccounts()) }
    }

    fun selectWorkspace(name: String) {
        if (_state.value.workspace == name) return
        if (_state.value.sharedWorkspace != null) {
            closeSharedWorkspace()
            return
        }
        rememberWorkspace(name)
        _state.update { it.copy(workspace = name, searchResults = null, searchQuery = "") }
        viewModelScope.launch { loadWorkspace(name, initial = false) }
    }

    /**
     * Opens a workspace another account shares with us. The scoped client uses
     * the current user's app password with X-User-ID pointing at the owner and
     * X-Poznote-Shared-Workspace naming the workspace, exactly as the server
     * documents for shared workspace access.
     */
    fun openSharedWorkspace(
        ownerId: Int,
        ownerName: String?,
        workspace: String,
        readOnly: Boolean,
        noteId: Int? = null,
    ) {
        val session = _state.value.session ?: return
        if (_state.value.localMode || workspace.isBlank()) return
        if (!_state.value.serverFeatures.sharedWorkspaceApi) return
        val effectiveReadOnly = readOnly || _state.value.sharedWorkspaces.firstOrNull {
            it.ownerId == ownerId && it.workspace == workspace
        }?.readOnly == true
        val client = ApiClient(
            session.server,
            session.username,
            session.password,
            userId = ownerId,
            sharedWorkspace = workspace,
        ).also { it.onOffline = { markOffline() } }
        api = client
        _state.update {
            it.copy(
                sharedWorkspace = SharedWorkspaceScope(ownerId, ownerName, workspace, effectiveReadOnly),
                sharedViewer = null,
                sharedViewerError = null,
                sharedViewerFallbackUrl = null,
                workspaces = listOf(Workspace(name = workspace)),
                workspace = workspace,
                folders = emptyList(),
                counts = emptyMap(),
                notes = emptyList(),
                tags = emptyList(),
                selectedNote = null,
                selectedAttachments = emptyList(),
                selectedTasks = emptyList(),
                loading = true,
                listError = null,
                searchResults = null,
                searchQuery = "",
                offline = false,
            )
        }
        viewModelScope.launch {
            loadSharedWorkspace(workspace)
            if (noteId != null) openNote(noteId)
        }
    }

    private suspend fun loadSharedWorkspace(workspace: String) {
        val client = api ?: return
        try {
            coroutineScope {
                val foldersDeferred = async { client.folders(workspace) }
                val notesDeferred = async { client.allNotes(workspace, _state.value.sortMode) }
                val tagsDeferred = async { client.tags(workspace) }
                val countsDeferred = async { runCatching { client.folderCounts(workspace) }.getOrDefault(emptyMap()) }
                val folders = foldersDeferred.await()
                val notes = notesDeferred.await()
                val tags = tagsDeferred.await()
                val counts = countsDeferred.await()
                _state.update {
                    it.copy(
                        folders = folders,
                        notes = notes,
                        tags = tags,
                        counts = counts.mapNotNull { (key, value) -> key.toIntOrNull()?.let { id -> id to value } }.toMap(),
                        loading = false,
                        listError = null,
                        offline = false,
                    )
                }
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    loading = false,
                    listError = (e as? ApiException)?.message ?: e.message,
                )
            }
        }
    }

    fun closeSharedWorkspace() {
        if (_state.value.sharedWorkspace == null) return
        val session = _state.value.session
        val normal = mainApi ?: session?.let {
            ApiClient(it.server, it.username, it.password, it.userId)
        }
        api = normal
        mainApi = normal
        _state.update {
            it.copy(
                sharedWorkspace = null,
                sharedViewer = null,
                sharedViewerError = null,
                sharedViewerFallbackUrl = null,
                selectedNote = null,
                selectedAttachments = emptyList(),
                selectedTasks = emptyList(),
                loading = true,
                listError = null,
                searchResults = null,
                searchQuery = "",
            )
        }
        if (normal == null) return
        viewModelScope.launch {
            val workspaces = runCatching { normal.workspaces() }.getOrDefault(emptyList())
            val target = workspaceFor(currentAccountKey())
                ?.takeIf { name -> workspaces.any { it.name == name } }
                ?: workspaces.firstOrNull()?.name
            _state.update { it.copy(workspaces = workspaces, workspace = target) }
            if (target != null) loadWorkspace(target, initial = true)
        }
    }

    fun openMention(mention: Mention) {
        val workspace = mention.workspace.orEmpty()
        if (!_state.value.serverFeatures.sharedWorkspaceApi || workspace.isBlank()) return
        viewModelScope.launch {
            val shared = _state.value.sharedWorkspaces.firstOrNull {
                it.ownerId == mention.ownerUserId && it.workspace == workspace
            } ?: runCatching {
                (mainApi ?: api)?.sharedWithMe()?.sharedWorkspaces
                    ?.firstOrNull { it.ownerId == mention.ownerUserId && it.workspace == workspace }
            }.getOrNull()
            openSharedWorkspace(
                ownerId = mention.ownerUserId,
                ownerName = mention.ownerUsername,
                workspace = workspace,
                readOnly = shared?.readOnly == true,
                noteId = mention.noteId,
            )
        }
    }

    fun openSharedItem(item: SharedItem) {
        val token = item.token?.takeIf { it.isNotBlank() } ?: return
        if (!_state.value.serverFeatures.sharedItemContentApi) return
        if (item.itemType.contains("folder", ignoreCase = true)) {
            openSharedFolder(token, item.folderName ?: item.name, item.ownerName, item.url)
        } else {
            openSharedNote(token, item.ownerName, item.url)
        }
    }

    fun openSharedNote(token: String, ownerName: String?, fallbackUrl: String?) {
        val client = api ?: return
        _state.update {
            it.copy(
                sharedViewerLoading = true,
                sharedViewerError = null,
                sharedViewerFallbackUrl = fallbackUrl,
                selectedNote = null,
            )
        }
        viewModelScope.launch {
            try {
                val response = client.sharedWithMeNote(token)
                val note = response.note ?: throw ApiException(404, "Shared note not found")
                _state.update {
                    it.copy(
                        sharedViewer = SharedViewer.NoteView(
                            note = note,
                            ownerName = response.ownerName ?: ownerName,
                            fallbackUrl = fallbackUrl,
                        ),
                        sharedViewerLoading = false,
                        sharedViewerError = null,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        sharedViewerLoading = false,
                        sharedViewerError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun openSharedFolder(token: String, folderName: String?, ownerName: String?, fallbackUrl: String?) {
        val client = api ?: return
        _state.update {
            it.copy(
                sharedViewerLoading = true,
                sharedViewerError = null,
                sharedViewerFallbackUrl = fallbackUrl,
                selectedNote = null,
            )
        }
        viewModelScope.launch {
            try {
                val response = client.sharedWithMeFolder(token)
                val folder = response.folder ?: Folder(name = folderName.orEmpty())
                _state.update {
                    it.copy(
                        sharedViewer = SharedViewer.FolderView(
                            folder = folder,
                            folders = response.folders,
                            notes = response.notes,
                            ownerName = response.ownerName ?: ownerName,
                            token = response.token ?: token,
                            fallbackUrl = fallbackUrl,
                        ),
                        sharedViewerLoading = false,
                        sharedViewerError = null,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        sharedViewerLoading = false,
                        sharedViewerError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun openSharedFolderNote(token: String, noteId: Int, ownerName: String?, fallbackUrl: String?) {
        val client = api ?: return
        _state.update {
            it.copy(
                sharedViewerLoading = true,
                sharedViewerError = null,
                sharedViewerFallbackUrl = fallbackUrl,
            )
        }
        viewModelScope.launch {
            try {
                val response = client.sharedWithMeFolderNote(token, noteId)
                val note = response.note ?: throw ApiException(404, "Shared note not found")
                _state.update {
                    it.copy(
                        sharedViewer = SharedViewer.NoteView(
                            note = note,
                            ownerName = response.ownerName ?: ownerName,
                            fallbackUrl = fallbackUrl,
                            folderToken = token,
                        ),
                        sharedViewerLoading = false,
                        sharedViewerError = null,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        sharedViewerLoading = false,
                        sharedViewerError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun closeSharedViewer() {
        _state.update {
            it.copy(
                sharedViewer = null,
                sharedViewerLoading = false,
                sharedViewerError = null,
                sharedViewerFallbackUrl = null,
            )
        }
    }

    fun loadWorkspaceShares(workspace: String) {
        if (_state.value.workspaceSharesLoading) return
        val client = api ?: return
        _state.update {
            it.copy(
                workspaceShareName = workspace,
                workspaceSharesLoading = true,
                workspaceSharesError = null,
            )
        }
        viewModelScope.launch {
            try {
                val shares = client.workspaceShares(workspace)
                val profiles = runCatching { client.userProfiles() }.getOrDefault(emptyList())
                _state.update {
                    it.copy(
                        workspaceShares = shares,
                        workspaceShareProfiles = profiles,
                        workspaceSharesLoading = false,
                        workspaceShareProfilesLoading = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        workspaceSharesLoading = false,
                        workspaceSharesError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun saveWorkspaceShares(workspace: String, allowedUsers: List<Int>, readOnlyUsers: List<Int>) {
        if (_state.value.workspaceSharesSaving) return
        val client = api ?: return
        _state.update { it.copy(workspaceSharesSaving = true, workspaceSharesError = null) }
        viewModelScope.launch {
            try {
                val shares = client.setWorkspaceShares(workspace, allowedUsers, readOnlyUsers)
                _state.update {
                    it.copy(
                        workspaceShares = shares,
                        workspaceSharesSaving = false,
                        workspaceSharesError = null,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        workspaceSharesSaving = false,
                        workspaceSharesError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun clearWorkspaceShares(workspace: String) {
        if (_state.value.workspaceSharesSaving) return
        val client = api ?: return
        _state.update { it.copy(workspaceSharesSaving = true, workspaceSharesError = null) }
        viewModelScope.launch {
            try {
                val shares = client.clearWorkspaceShares(workspace)
                _state.update {
                    it.copy(
                        workspaceShares = shares,
                        workspaceSharesSaving = false,
                        workspaceSharesError = null,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        workspaceSharesSaving = false,
                        workspaceSharesError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun closeWorkspaceShares() {
        _state.update {
            it.copy(
                workspaceShares = null,
                workspaceSharesError = null,
                workspaceSharesLoading = false,
                workspaceSharesSaving = false,
                workspaceShareProfiles = emptyList(),
                workspaceShareName = null,
            )
        }
    }

    private suspend fun loadWorkspace(workspace: String, initial: Boolean, silent: Boolean = false) {
        if (_state.value.localMode) {
            loadLocalWorkspace(workspace)
            return
        }
        val client = api ?: return
        if (_state.value.offline || !hasNetwork()) {
            loadCached(workspace)
            _state.update { it.copy(loading = false, offline = true) }
            return
        }
        if (!silent) _state.update { it.copy(loading = true, listError = null, offline = false) }
        try {
            coroutineScope {
                val foldersDeferred = async { client.folders(workspace) }
                val countsDeferred = async { client.folderCounts(workspace) }
                val notesDeferred = async { client.allNotes(workspace, _state.value.sortMode) }
                val tagsDeferred = async { client.tags(workspace) }
                val colorsDeferred = async { runCatching { client.tagColors() }.getOrDefault(emptyMap()) }
                val offlineDeferred = async { runCatching { client.offlineOverview(workspace) }.getOrNull() }
                val folders = foldersDeferred.await()
                val counts = countsDeferred.await()
                val notes = notesDeferred.await()
                val tags = tagsDeferred.await()
                val tagColors = colorsDeferred.await()
                val offline = offlineDeferred.await()
                withContext(Dispatchers.IO) {
                    cache.saveFolders(workspace, folders)
                    cache.saveNoteList(workspace, notes)
                    cache.saveTags(workspace, tags)
                    cache.saveTagColors(tagColors)
                }
                val numericCounts = counts.mapNotNull { (key, value) ->
                    key.toIntOrNull()?.let { it to value }
                }.toMap()
                _state.update {
                    it.copy(
                        folders = folders,
                        counts = numericCounts,
                        notes = mergeLocalNotes(workspace, notes),
                        tags = tags,
                        tagColors = tagColors,
                        offlineNoteIds = offline?.first ?: it.offlineNoteIds,
                        offlineFolderIds = offline?.second ?: it.offlineFolderIds,
                        loading = if (silent) it.loading else false,
                        listError = if (silent) it.listError else null,
                        offline = false,
                    )
                }
            }
            prefetchTemplateCatalog(client, workspace)
            if (!silent) {
                client.version().currentVersion?.let { version ->
                    store.serverVersion = version
                    val unchanged = _state.value.serverVersion == version
                    _state.update {
                        it.copy(
                            serverVersion = version,
                            serverUpdateAvailable = if (unchanged) it.serverUpdateAvailable else false,
                        )
                    }
                    checkServerUpdate(version)
                }
                runCatching { client.reminderCount() }.getOrNull()?.let { count ->
                    _state.update { it.copy(reminderUnread = count.unreadCount) }
                }
            }
        } catch (e: ApiException) {
            if (e.statusCode == 401 || e.statusCode == 403) {
                val lastServer = _state.value.lastServer
                val lastUsername = _state.value.lastUsername
                store.clear()
                store.lastServer = lastServer
                store.lastUsername = lastUsername
                _state.update { it.copy(loading = false, session = null, loginError = e.message) }
            } else if (!silent) {
                loadCached(workspace)
                _state.update { it.copy(loading = false, offline = true, listError = e.message) }
            }
        } catch (e: Exception) {
            if (!silent) {
                loadCached(workspace)
                _state.update { it.copy(loading = false, offline = true, listError = e.message ?: "Ошибка загрузки") }
            }
        }
    }

    private data class CachedWorkspaceData(
        val folders: List<Folder>,
        val notes: List<NoteSummary>,
        val tags: List<String>,
        val tagColors: Map<String, String>,
    )

    private suspend fun loadCached(workspace: String) {
        val data = withContext(Dispatchers.IO) {
            CachedWorkspaceData(
                folders = cache.loadFolders(workspace),
                notes = cache.loadNoteList(workspace),
                tags = cache.loadTags(workspace),
                tagColors = cache.loadTagColors(),
            )
        }
        val folders = data.folders
        val notes = data.notes
        val tags = data.tags
        val countByFolder = notes.mapNotNull { it.folderId }.groupingBy { it }.eachCount()
        val counts = folders.associate { folder -> folder.id to (countByFolder[folder.id] ?: 0) }
        _state.update {
            val sameWorkspaceNote = it.selectedNote?.takeIf { note -> note.workspace == workspace }
            it.copy(
                folders = folders,
                notes = mergeLocalNotes(workspace, notes),
                tags = tags,
                tagColors = data.tagColors,
                counts = counts,
                workspace = workspace,
                listError = if (_state.value.offline && notes.isEmpty() && folders.isEmpty() && tags.isEmpty()) {
                    "Для этого пространства нет сохранённых данных."
                } else {
                    it.listError
                },
                selectedNote = sameWorkspaceNote,
                selectedAttachments = if (sameWorkspaceNote != null) it.selectedAttachments else emptyList(),
                selectedTasks = if (sameWorkspaceNote != null) it.selectedTasks else emptyList(),
                selectedReminder = if (sameWorkspaceNote != null) it.selectedReminder else null,
                loading = false,
            )
        }
    }

    private fun localNoteSummaries(workspace: String): List<NoteSummary> {
        val folderNames = _state.value.folders.associate { it.id to it.name }
        return cache.listDrafts()
            .filter { it.isNew && (it.workspace ?: workspace) == workspace }
            .map { draft ->
                val stamp = DiaryDates.stampFromMillis(draft.savedAt)
                NoteSummary(
                    id = draft.noteId,
                    heading = draft.heading.ifBlank { "Без названия" },
                    type = effectiveNoteType(draft.type ?: "note"),
                    tags = draft.tags,
                    folder = draft.folderId?.let { folderNames[it] },
                    folderId = draft.folderId,
                    workspace = workspace,
                    updated = stamp,
                    created = stamp,
                )
            }
    }

    private fun mergeLocalNotes(workspace: String, notes: List<NoteSummary>): List<NoteSummary> {
        val ids = notes.map { it.id }.toSet()
        val pending = localNoteSummaries(workspace).filterNot { it.id in ids }
        return (notes + pending).sortedByDescending { it.updated ?: "" }
    }

    private var syncJob: Job? = null
    private val templatePrefetchWorkspaces = mutableSetOf<String>()

    private fun prefetchTemplateCatalog(client: ApiClient, workspace: String) {
        if (workspace.isBlank() || !templatePrefetchWorkspaces.add(workspace)) return
        viewModelScope.launch {
            val ok = runCatching {
                val templates = client.templates(workspace)
                cache.saveTemplateList(workspace, templates)
                for (template in templates) {
                    if (client.offline) break
                    val note = runCatching { client.note(template.id) }.getOrNull() ?: break
                    cache.saveTemplateNote(note)
                }
            }.isSuccess
            if (!ok) templatePrefetchWorkspaces.remove(workspace)
        }
    }

    /**
     * Pull changes made in the web UI or another device without showing the
     * loading state. Runs while the app is in the foreground.
     */
    fun syncSilently(full: Boolean = false) {
        val state = _state.value
        if (state.sharedWorkspace != null) return
        if (state.session == null || state.offline || !hasNetwork() || state.loading || state.refreshing || state.saving) return
        val workspace = state.workspace ?: return
        if (syncJob?.isActive == true) return
        syncJob = viewModelScope.launch {
            if (full) {
                loadWorkspace(workspace, initial = false, silent = true)
            } else {
                syncNoteList(workspace)
            }
        }
    }

    private suspend fun syncNoteList(workspace: String) {
        val client = api ?: return
        try {
            val notes = client.allNotes(workspace, _state.value.sortMode)
            withContext(Dispatchers.IO) { cache.saveNoteList(workspace, notes) }
            _state.update { it.copy(notes = mergeLocalNotes(workspace, notes), offline = false) }
        } catch (e: ApiException) {
            if (e.statusCode == 401 || e.statusCode == 403) {
                val lastServer = _state.value.lastServer
                val lastUsername = _state.value.lastUsername
                store.clear()
                store.lastServer = lastServer
                store.lastUsername = lastUsername
                _state.update { it.copy(session = null, loginError = e.message) }
            }
        } catch (_: Exception) {
            // Keep the cached list; the next tick or a manual refresh retries.
        }
    }

    fun refresh() {
        val workspace = _state.value.workspace ?: return
        if (_state.value.sharedWorkspace != null) {
            if (_state.value.refreshing) return
            _state.update { it.copy(refreshing = true) }
            viewModelScope.launch {
                loadSharedWorkspace(workspace)
                _state.update { it.copy(refreshing = false) }
            }
            return
        }
        if (_state.value.localMode) {
            _state.update { it.copy(refreshing = true) }
            loadLocalWorkspace(workspace)
            return
        }
        if (_state.value.refreshing) return
        if (_state.value.offline || !hasNetwork()) {
            if (!hasNetwork()) {
                viewModelScope.launch {
                    loadCached(workspace)
                    _state.update { it.copy(loading = false, refreshing = false, offline = true) }
                }
                return
            }
            // The network is back but the last request failed. Probe the server
            // once so a temporary outage does not leave the app offline.
            viewModelScope.launch {
                _state.update { it.copy(refreshing = true) }
                val client = api
                val reachable = if (client != null) {
                    client.offline = false
                    runCatching { client.version() }.isSuccess
                } else {
                    false
                }
                if (reachable) {
                    _state.update { it.copy(offline = false) }
                    loadWorkspace(workspace, initial = false)
                } else {
                    loadCached(workspace)
                    _state.update { it.copy(offline = true) }
                }
                _state.update { it.copy(refreshing = false, loading = false) }
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(refreshing = true) }
            loadWorkspace(workspace, initial = false)
            _state.update { it.copy(refreshing = false) }
        }
    }

    fun search(query: String) {
        val workspace = _state.value.workspace ?: return
        searchJob?.cancel()
        _state.update { it.copy(searchQuery = query) }
        if (query.isBlank()) {
            _state.update { it.copy(searchResults = null) }
            return
        }
        if (_state.value.localMode) {
            searchJob = viewModelScope.launch {
                val results = withContext(Dispatchers.IO) { localStore.search(workspace, query) }
                if (_state.value.searchQuery != query) return@launch
                _state.update {
                    it.copy(
                        searchResults = results,
                        listError = null,
                    )
                }
            }
            return
        }
        if (_state.value.offline || !hasNetwork()) {
            val fallback = _state.value.notes
            searchJob = viewModelScope.launch {
                val results = withContext(Dispatchers.IO) {
                    val cachedNotes = cache.loadNoteList(workspace).ifEmpty { fallback }
                    val needle = query.trim()
                    cachedNotes.asSequence()
                        .filter { summary ->
                            summary.heading.contains(needle, ignoreCase = true) ||
                                summary.tags.contains(needle, ignoreCase = true) ||
                                cache.loadNote(summary.id)?.content?.contains(needle, ignoreCase = true) == true
                        }
                        .take(200)
                        .toList()
                }
                if (_state.value.searchQuery != query) return@launch
                _state.update { it.copy(searchResults = results, listError = null) }
            }
            return
        }
        searchJob = viewModelScope.launch {
            try {
                val results = api?.searchNotes(workspace, query).orEmpty()
                if (_state.value.searchQuery != query) return@launch
                _state.update { it.copy(searchResults = results) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(listError = e.message) }
            }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _state.update { it.copy(searchResults = null, searchQuery = "") }
    }

    fun openNote(id: Int) {
        if (_state.value.localMode) {
            openLocalDbNote(id)
            return
        }
        val token = ++openNoteToken
        viewModelScope.launch {
            _state.update {
                it.copy(
                    noteLoading = true,
                    noteError = null,
                    draftNotice = false,
                    conflictMessage = null,
                    noteDirty = false,
                )
            }
            if (id < 0) {
                openLocalNote(id)
                return@launch
            }

            val cachedRaw = cache.loadNote(id)
            var cached = cachedRaw
            if (cached != null) {
                val draft = cache.loadDraft(id)
                if (draft != null && draft.savedAt > 0L && !draft.conflict) {
                    cached = cached.copy(
                        heading = draft.heading,
                        content = draft.content,
                        tags = draft.tags,
                        folderId = draft.folderId ?: cached.folderId,
                    )
                    _state.update { it.copy(draftNotice = true) }
                }
                val visible = cached
                _state.update {
                    it.copy(
                        selectedNote = visible,
                        selectedAttachments = cache.loadAttachments(id),
                        selectedTasks = emptyList(),
                        selectedReminder = null,
                        noteLoading = false,
                        noteError = if (_state.value.offline) "Показана офлайн-копия" else null,
                        saveError = null,
                        lastSavedAt = null,
                    )
                }
            }

            if (_state.value.offline || !hasNetwork()) {
                _state.update {
                    it.copy(
                        noteLoading = false,
                        noteError = if (cached == null) "Нет подключения" else "Показана офлайн-копия",
                    )
                }
                return@launch
            }

            val client = api
            if (client == null) {
                if (cached == null) {
                    _state.update { it.copy(noteLoading = false, noteError = "Нет подключения") }
                }
                return@launch
            }
            try {
                var note = client.note(id)
                runCatching { client.markNoteOpened(id) }
                cache.saveNote(note)
                val draft = cache.loadDraft(id)
                if (draft != null && draft.savedAt > 0L && !draft.conflict) {
                    note = note.copy(
                        heading = draft.heading,
                        content = draft.content,
                        tags = draft.tags,
                        folderId = draft.folderId ?: note.folderId,
                    )
                    _state.update { it.copy(draftNotice = true) }
                }
                val fetchedAttachments = runCatching { client.attachments(id) }.getOrNull()
                if (fetchedAttachments != null) cache.saveAttachments(id, fetchedAttachments)
                val attachments = fetchedAttachments ?: cache.loadAttachments(id)
                val tasks = if (note.type == "tasklist") {
                    runCatching { client.noteTasks(id) }.getOrDefault(emptyList())
                } else emptyList()
                val reminder = runCatching { client.noteReminder(id) }.getOrNull()
                _state.update { state ->
                    val current = state.selectedNote
                    when {
                        token != openNoteToken -> state
                        current != null && current.id != id -> state
                        state.noteDirty || state.saving -> {
                            // The fresh copy is already in the cache; do not
                            // overwrite text the user has started editing.
                            state.copy(noteError = null, noteLoading = false)
                        }
                        else -> state.copy(
                            selectedNote = note,
                            selectedAttachments = attachments,
                            selectedTasks = tasks,
                            selectedReminder = reminder,
                            noteLoading = false,
                            noteError = null,
                            saveError = null,
                            lastSavedAt = null,
                        )
                    }
                }
            } catch (e: Exception) {
                if (cached == null) {
                    _state.update {
                        it.copy(noteLoading = false, noteError = (e as? ApiException)?.message ?: e.message)
                    }
                } else {
                    _state.update { it.copy(noteLoading = false, noteError = "Показана офлайн-копия") }
                }
            }
        }
    }

    fun setNoteDirty(dirty: Boolean) {
        if (_state.value.noteDirty != dirty) {
            _state.update { it.copy(noteDirty = dirty) }
        }
    }

    fun scrollPositionFor(key: String): Float = noteScrollPositions[key] ?: 0f

    fun saveScrollPosition(key: String, fraction: Float) {
        noteScrollPositions[key] = fraction.coerceIn(0f, 1f)
    }

    fun taskScrollIndexFor(key: String): Int = noteTaskScrollIndices[key] ?: 0

    fun saveTaskScrollIndex(key: String, index: Int) {
        noteTaskScrollIndices[key] = index.coerceAtLeast(0)
    }

    private fun openLocalDbNote(id: Int) {
        val note = localStore.note(id)
        if (note == null) {
            _state.update { it.copy(noteLoading = false, noteError = "Локальная заметка не найдена") }
            return
        }
        val storedReminder = ReminderScheduler.stored(getApplication(), ReminderScheduler.LOCAL_SCOPE)
            .firstOrNull { it.key == "${ReminderScheduler.LOCAL_SCOPE}_note_$id" }
        val reminderIso = storedReminder?.let { DiaryDates.stampFromMillis(it.triggerAt) }
        val reminder = storedReminder?.let {
            NoteReminder(
                noteId = id,
                reminderAt = reminderIso,
                recurrence = it.recurrence,
                message = it.title,
            )
        }
        _state.update {
            it.copy(
                selectedNote = if (reminderIso != null) note.copy(reminderAt = reminderIso) else note,
                selectedAttachments = localStore.attachments(note.id),
                selectedTasks = if (note.type == "tasklist") localTasksFor(note.id) else emptyList(),
                selectedReminder = reminder,
                noteLoading = false,
                noteError = null,
                saveError = null,
                draftNotice = false,
                lastSavedAt = null,
            )
        }
    }

    private fun openLocalNote(id: Int) {
        val cached = cache.loadNote(id)
        if (cached == null) {
            _state.update { it.copy(noteLoading = false, noteError = "Локальная заметка не найдена") }
            return
        }
        val draft = cache.loadDraft(id)
        val note = if (draft != null && !draft.conflict) {
            cached.copy(
                heading = draft.heading,
                content = draft.content,
                tags = draft.tags,
                folderId = draft.folderId ?: cached.folderId,
            )
        } else {
            cached
        }
        _state.update {
            it.copy(
                selectedNote = note,
                selectedAttachments = emptyList(),
                selectedTasks = emptyList(),
                selectedReminder = null,
                noteLoading = false,
                noteError = "Локальная заметка — отправится на сервер, когда появится связь.",
                saveError = null,
                lastSavedAt = null,
            )
        }
    }

    fun closeNote() {
        openNoteToken++
        _state.update {
            it.copy(
                selectedNote = null,
                selectedAttachments = emptyList(),
                selectedTasks = emptyList(),
                selectedReminder = null,
                noteError = null,
                noteDirty = false,
            )
        }
        if (cache.listDrafts().isNotEmpty()) syncDraftsInternal(skipNoteId = null)
    }

    fun openBoard(folderId: Int) {
        _state.update { it.copy(boardFolderId = folderId) }
    }

    fun closeBoard() {
        _state.update { it.copy(boardFolderId = null) }
    }

    private fun diaryFolderIds(rootId: Int, folders: List<Folder>): Set<Int> {
        val byParent = folders.groupBy { it.parentId }
        val result = mutableSetOf<Int>()
        val queue = ArrayDeque<Int>()
        queue.add(rootId)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (!result.add(current)) continue
            byParent[current].orEmpty().forEach { queue.add(it.id) }
        }
        return result
    }

    fun loadDiarySettings() {
        if (_state.value.diaryLoading) return
        val cached = cache.loadDiarySettings()
        if (_state.value.localMode) {
            _state.update {
                it.copy(
                    diarySettings = cached ?: it.diarySettings,
                    diaryLoading = false,
                )
            }
            return
        }
        if (_state.value.offline || !hasNetwork()) {
            _state.update {
                it.copy(
                    diarySettings = cached ?: it.diarySettings,
                    diaryLoading = false,
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(diaryLoading = true) }
            try {
                val map = api?.settings(
                    listOf("diary_date_format", "diary_default_note_type", "diary_folder", "language")
                ).orEmpty()
                val settings = DiarySettings(
                    dateFormat = map["diary_date_format"]?.ifBlank { "ymd" } ?: "ymd",
                    noteType = map["diary_default_note_type"]?.ifBlank { "note" } ?: "note",
                    folderName = map["diary_folder"]?.ifBlank { "Дневник" } ?: "Дневник",
                    language = map["language"]?.ifBlank { "ru" } ?: "ru",
                )
                cache.saveDiarySettings(settings)
                _state.update { it.copy(diarySettings = settings, diaryLoading = false) }
            } catch (e: Exception) {
                if ((e as? ApiException)?.statusCode == 0) markOffline()
                _state.update {
                    it.copy(
                        diarySettings = cached ?: it.diarySettings,
                        diaryLoading = false,
                    )
                }
            }
        }
    }

    fun createDiary() {
        val workspace = _state.value.workspace ?: return
        val name = _state.value.diarySettings.folderName.ifBlank { "Дневник" }
        if (_state.value.localMode) {
            val existing = localStore.folders(workspace).any { it.name == name && it.isDiary }
            if (!existing) localStore.createFolder(workspace, name, isDiary = true)
            loadLocalWorkspace(workspace)
            return
        }
        viewModelScope.launch {
            try {
                api?.createFolder(name, workspace, parentId = null, isDiary = true)
                refresh()
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun openOrCreateDiaryEntry(diaryRootId: Int, date: LocalDate) {
        val workspace = _state.value.workspace ?: return
        val root = _state.value.folders.firstOrNull { it.id == diaryRootId } ?: return
        val ids = diaryFolderIds(diaryRootId, _state.value.folders)
        val title = DiaryDates.titleFor(date, _state.value.diarySettings)
        val existing = _state.value.notes.firstOrNull {
            it.folderId != null && it.folderId in ids && it.heading.equals(title, ignoreCase = true)
        }
        if (existing != null) {
            openNote(existing.id)
            return
        }
        if (_state.value.localMode) {
            val path = DiaryDates.entryFolderPath(root.name, date).split('/').drop(1)
            var parentId = root.id
            path.forEach { part ->
                val currentParent = parentId
                val found = localStore.folders(workspace)
                    .firstOrNull { it.parentId == currentParent && it.name.equals(part, ignoreCase = true) }
                parentId = found?.id ?: localStore.createFolder(workspace, part, currentParent)?.id ?: currentParent
            }
            val created = localStore.createNote(
                workspace = workspace,
                type = effectiveNoteType(_state.value.diarySettings.noteType),
                folderId = parentId,
                heading = title,
                content = if (_state.value.diarySettings.noteType == "tasklist") "[]" else "",
            )
            loadLocalWorkspace(workspace)
            openNote(created.id)
            return
        }
        viewModelScope.launch {
            try {
                val path = DiaryDates.entryFolderPath(root.name, date)
                val id = api?.createNote(
                    heading = title,
                    content = "",
                    tags = "",
                    folderId = null,
                    workspace = workspace,
                    type = effectiveNoteType(_state.value.diarySettings.noteType),
                    folderPath = path,
                )
                if (id != null) {
                    refresh()
                    openNote(id)
                }
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun loadReminders() {
        if (_state.value.remindersLoading) return
        if (_state.value.localMode) {
            val workspace = _state.value.workspace
            val now = System.currentTimeMillis()
            val notifications = ReminderScheduler.stored(getApplication(), ReminderScheduler.LOCAL_SCOPE).map { reminder ->
                ReminderNotification(
                    id = reminder.requestCode,
                    state = if (reminder.triggerAt <= now) "fired" else "upcoming",
                    noteId = reminder.noteId,
                    noteHeading = reminder.title,
                    workspace = workspace,
                    message = reminder.title,
                    triggerAt = DiaryDates.stampFromMillis(reminder.triggerAt),
                    recurrence = reminder.recurrence,
                    isReadValue = 0,
                    created = null,
                    taskId = reminder.key.takeIf { it.startsWith("task_") },
                )
            }
            _state.update {
                it.copy(
                    reminders = notifications,
                    reminderUnread = notifications.count { item -> item.state == "fired" && !item.isRead },
                    remindersLoading = false,
                )
            }
            return
        }
        val cached = cache.loadReminders()
        if (_state.value.offline || !hasNetwork()) {
            _state.update {
                it.copy(
                    reminders = cached,
                    reminderUnread = cached.count { !it.isRead },
                    remindersLoading = false,
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(remindersLoading = true) }
            try {
                val response = api?.reminders("all", 100)
                val notifications = response?.notifications.orEmpty()
                cache.saveReminders(notifications)
                _state.update {
                    it.copy(
                        reminders = notifications,
                        reminderUnread = response?.unreadCount ?: 0,
                        remindersLoading = false,
                    )
                }
            } catch (e: Exception) {
                if ((e as? ApiException)?.statusCode == 0) markOffline()
                _state.update {
                    it.copy(
                        reminders = cached,
                        reminderUnread = cached.count { !it.isRead },
                        remindersLoading = false,
                    )
                }
            }
        }
    }

    fun loadReminderCount() {
        if (_state.value.localMode) {
            _state.update { it.copy(reminderUnread = 0) }
            return
        }
        if (_state.value.offline || !hasNetwork()) {
            _state.update { it.copy(reminderUnread = cache.loadReminders().count { !it.isRead }) }
            return
        }
        viewModelScope.launch {
            runCatching { api?.reminderCount() }.getOrNull()?.let { count ->
                _state.update { it.copy(reminderUnread = count.unreadCount) }
            }
        }
    }

    fun markReminderRead(notificationId: Int) {
        if (_state.value.localMode) {
            _state.update { state ->
                val target = state.reminders.firstOrNull { it.id == notificationId }
                val wasUnread = target != null && !target.isRead
                state.copy(
                    reminders = state.reminders.map {
                        if (it.id == notificationId) it.copy(isReadValue = 1) else it
                    },
                    reminderUnread = (state.reminderUnread - if (wasUnread) 1 else 0).coerceAtLeast(0),
                )
            }
            return
        }
        viewModelScope.launch {
            runCatching { api?.markReminderRead(notificationId) }
            _state.update { state ->
                val target = state.reminders.firstOrNull { it.id == notificationId }
                val wasUnread = target != null && !target.isRead
                state.copy(
                    reminders = state.reminders.map {
                        if (it.id == notificationId) it.copy(isReadValue = 1) else it
                    },
                    reminderUnread = (state.reminderUnread - if (wasUnread) 1 else 0).coerceAtLeast(0),
                )
            }
        }
    }

    fun dismissReminder(notificationId: Int) {
        if (_state.value.localMode) {
            ReminderScheduler.stored(getApplication(), ReminderScheduler.LOCAL_SCOPE)
                .firstOrNull { it.requestCode == notificationId }
                ?.let { ReminderScheduler.cancelStored(getApplication(), it.key, it.requestCode) }
            _state.update { state ->
                val target = state.reminders.firstOrNull { it.id == notificationId }
                val wasUnread = target != null && !target.isRead
                state.copy(
                    reminders = state.reminders.filterNot { it.id == notificationId },
                    reminderUnread = (state.reminderUnread - if (wasUnread) 1 else 0).coerceAtLeast(0),
                )
            }
            return
        }
        viewModelScope.launch {
            runCatching { api?.dismissReminder(notificationId) }
            _state.update { state ->
                val target = state.reminders.firstOrNull { it.id == notificationId }
                val wasUnread = target != null && !target.isRead
                state.copy(
                    reminders = state.reminders.filterNot { it.id == notificationId },
                    reminderUnread = (state.reminderUnread - if (wasUnread) 1 else 0).coerceAtLeast(0),
                )
            }
        }
    }

    fun dismissAllReminders() {
        viewModelScope.launch {
            runCatching { api?.dismissAllReminders() }
            _state.update { it.copy(reminders = emptyList(), reminderUnread = 0) }
        }
    }

    fun setNoteReminder(
        noteId: Int,
        triggerAtMillis: Long,
        title: String,
        recurrence: String? = null,
        emailEnabled: Boolean = false,
    ) {
        if (_state.value.localMode) {
            val iso = DiaryDates.toIsoUtc(triggerAtMillis)
            ReminderScheduler.schedule(
                getApplication(),
                noteId = noteId,
                title = title.ifBlank { _state.value.selectedNote?.heading.orEmpty() },
                triggerAtMillis = triggerAtMillis,
                recurrence = recurrence,
                scope = ReminderScheduler.LOCAL_SCOPE,
            )
            val reminder = NoteReminder(
                noteId = noteId,
                reminderAt = iso,
                emailEnabled = emailEnabled,
                recurrence = recurrence,
                message = title,
            )
            _state.update {
                it.copy(
                    selectedReminder = reminder,
                    selectedNote = it.selectedNote?.takeIf { n -> n.id == noteId }?.copy(reminderAt = iso)
                        ?: it.selectedNote,
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                val iso = DiaryDates.toIsoUtc(triggerAtMillis)
                val reminder = api?.setNoteReminder(noteId, iso, title, recurrence, emailEnabled)
                _state.update { it.copy(selectedReminder = reminder) }
                loadReminders()
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun removeNoteReminder(noteId: Int) {
        if (_state.value.localMode) {
            ReminderScheduler.cancel(getApplication(), noteId, ReminderScheduler.LOCAL_SCOPE)
            _state.update {
                it.copy(
                    selectedReminder = null,
                    selectedNote = it.selectedNote?.takeIf { n -> n.id == noteId }?.copy(reminderAt = null)
                        ?: it.selectedNote,
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                api?.removeNoteReminder(noteId)
                _state.update { it.copy(selectedReminder = null) }
                loadReminders()
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun loadSnapshots(noteId: Int) {
        if (_state.value.localMode) {
            _state.update { it.copy(snapshotsLoading = true) }
            viewModelScope.launch {
                val data = withContext(Dispatchers.IO) {
                    localStore.snapshots(noteId) to localStore.currentContentHash(noteId)
                }
                _state.update {
                    it.copy(
                        snapshots = data.first,
                        snapshotsCurrentHash = data.second,
                        snapshotsLoading = false,
                    )
                }
            }
            return
        }
        val cached = cache.loadSnapshots(noteId)
        val cachedHash = cache.loadSnapshotsHash(noteId)
        if (_state.value.offline || !hasNetwork()) {
            _state.update {
                it.copy(
                    snapshots = cached,
                    snapshotsCurrentHash = cachedHash,
                    snapshotsLoading = false,
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(snapshotsLoading = true) }
            try {
                val response = api?.snapshots(noteId)
                val snapshots = response?.snapshots.orEmpty()
                val hash = response?.currentHash
                cache.saveSnapshots(noteId, snapshots, hash)
                _state.update {
                    it.copy(
                        snapshots = snapshots,
                        snapshotsCurrentHash = hash,
                        snapshotsLoading = false,
                    )
                }
            } catch (e: Exception) {
                if ((e as? ApiException)?.statusCode == 0) markOffline()
                _state.update {
                    it.copy(
                        snapshots = cached,
                        snapshotsCurrentHash = cachedHash,
                        snapshotsLoading = false,
                        saveError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun loadSnapshotDetail(noteId: Int, snapshotKey: String) {
        if (_state.value.localMode) {
            _state.update { it.copy(snapshotDetailLoading = true, snapshotDetail = null) }
            viewModelScope.launch {
                val snapshot = withContext(Dispatchers.IO) { localStore.snapshot(noteId, snapshotKey) }
                _state.update {
                    it.copy(
                        snapshotDetail = snapshot,
                        snapshotDetailLoading = false,
                    )
                }
            }
            return
        }
        val cached = cache.loadSnapshotDetail(noteId, snapshotKey)
        if (_state.value.offline || !hasNetwork()) {
            _state.update {
                it.copy(snapshotDetail = cached, snapshotDetailLoading = false)
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(snapshotDetailLoading = true, snapshotDetail = null) }
            try {
                val response = api?.snapshot(noteId, snapshotKey)
                val snapshot = response?.snapshot
                if (snapshot != null) cache.saveSnapshotDetail(noteId, snapshotKey, snapshot)
                _state.update {
                    it.copy(
                        snapshotDetail = snapshot,
                        snapshotDetailLoading = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        snapshotDetail = cached,
                        snapshotDetailLoading = false,
                        saveError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun clearSnapshotDetail() {
        _state.update { it.copy(snapshotDetail = null) }
    }

    fun createSnapshot(noteId: Int) {
        if (_state.value.localMode) {
            localStore.createSnapshot(noteId, manual = true)
            loadSnapshots(noteId)
            return
        }
        viewModelScope.launch {
            try {
                api?.createSnapshot(noteId)
                loadSnapshots(noteId)
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun restoreSnapshot(noteId: Int, snapshotKey: String) {
        if (_state.value.localMode) {
            val restored = localStore.restoreSnapshot(noteId, snapshotKey) ?: return
            restored.workspace?.let { loadLocalWorkspace(it) }
            closeNote()
            openNote(noteId)
            _state.update { it.copy(noteReloadKey = it.noteReloadKey + 1) }
            return
        }
        viewModelScope.launch {
            try {
                api?.restoreSnapshot(noteId, snapshotKey)
                closeNote()
                openNote(noteId)
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun deleteSnapshot(noteId: Int, snapshotKey: String) {
        if (_state.value.localMode) {
            localStore.deleteSnapshot(noteId, snapshotKey)
            loadSnapshots(noteId)
            return
        }
        viewModelScope.launch {
            try {
                api?.deleteSnapshot(noteId, snapshotKey)
                loadSnapshots(noteId)
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun loadShare(noteId: Int) {
        viewModelScope.launch {
            _state.update { it.copy(shareLoading = true, shareError = null) }
            try {
                val share = api?.noteShare(noteId)
                _state.update { it.copy(share = share, shareLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        shareLoading = false,
                        shareError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun loadShareProfiles() {
        if (_state.value.localMode) {
            _state.update {
                it.copy(
                    shareProfiles = emptyList(),
                    shareProfilesLoading = false,
                    shareProfilesError = null,
                )
            }
            return
        }
        val client = api ?: return
        if (_state.value.shareProfilesLoading) return
        viewModelScope.launch {
            _state.update { it.copy(shareProfilesLoading = true, shareProfilesError = null) }
            try {
                val currentId = _state.value.session?.userId
                val profiles = client.userProfiles()
                    .filter { it.id > 0 && it.id != currentId }
                _state.update {
                    it.copy(
                        shareProfiles = profiles,
                        shareProfilesLoading = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        shareProfiles = emptyList(),
                        shareProfilesLoading = false,
                        shareProfilesError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun createShare(noteId: Int, theme: String, indexable: Boolean, password: String, accessMode: String, customToken: String? = null) {
        viewModelScope.launch {
            _state.update { it.copy(shareSaving = true, shareError = null) }
            try {
                api?.createNoteShare(noteId, theme, indexable, password, accessMode, customToken)
                val share = api?.noteShare(noteId)
                _state.update { it.copy(share = share, shareSaving = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        shareSaving = false,
                        shareError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun updateShare(
        noteId: Int,
        indexable: Boolean? = null,
        password: String? = null,
        accessMode: String? = null,
        disabled: Boolean? = null,
        customToken: String? = null,
        allowedUsers: List<Int>? = null,
        setAllowedUsers: Boolean = false,
    ) {
        viewModelScope.launch {
            _state.update { it.copy(shareSaving = true, shareError = null) }
            try {
                api?.updateNoteShare(
                    noteId = noteId,
                    indexable = indexable,
                    password = password,
                    accessMode = accessMode,
                    disabled = disabled,
                    customToken = customToken,
                    allowedUsers = allowedUsers,
                    setAllowedUsers = setAllowedUsers,
                )
                val share = api?.noteShare(noteId)
                _state.update { it.copy(share = share, shareSaving = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        shareSaving = false,
                        shareError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun revokeShare(noteId: Int) {
        viewModelScope.launch {
            _state.update { it.copy(shareSaving = true, shareError = null) }
            try {
                api?.revokeNoteShare(noteId)
                val share = api?.noteShare(noteId)
                _state.update { it.copy(share = share, shareSaving = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        shareSaving = false,
                        shareError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun clearShare() {
        _state.update { it.copy(share = null, shareError = null, shareLoading = false, shareSaving = false) }
    }

    fun loadBacklinks(noteId: Int) {
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            _state.update { it.copy(backlinksLoading = true, backlinksError = null) }
            viewModelScope.launch {
                val matches = withContext(Dispatchers.IO) { buildLocalBacklinks(workspace, noteId) }
                _state.update {
                    it.copy(backlinks = matches, backlinksLoading = false, backlinksError = null)
                }
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(backlinksLoading = true, backlinksError = null) }
            try {
                val response = api?.backlinks(noteId, _state.value.workspace)
                _state.update {
                    it.copy(
                        backlinks = response?.backlinks.orEmpty(),
                        backlinksLoading = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        backlinksLoading = false,
                        backlinksError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    private fun buildLocalBacklinks(workspace: String, noteId: Int): List<Backlink> {
        localStore.note(noteId) ?: return emptyList()
        val summaries = localStore.notes(workspace)
        val byTitle = summaries.groupBy { SearchText.fold(it.heading.trim()) }
        val byId = summaries.associateBy { it.id }
        val byIdText = summaries.associateBy { it.id.toString() }
        val result = mutableListOf<Backlink>()
        localStore.forEachNoteContent(workspace, onlyWithLinks = true) { id, content ->
            if (id == noteId) return@forEachNoteContent
            val summary = byId[id] ?: return@forEachNoteContent
            val links = Regex("""\[\[([^\]|#]+)(?:[|#][^\]]*)?]]""").findAll(content)
                .mapNotNull { match ->
                    val raw = match.groupValues[1].trim()
                    val key = SearchText.fold(raw)
                    val resolved = byTitle[key]?.let { candidates ->
                        candidates.firstOrNull { it.heading.trim() == raw }
                            ?: candidates.maxByOrNull { it.updated ?: "" }
                    } ?: byIdText[key]
                    if (resolved?.id != noteId) return@mapNotNull null
                    val from = (match.range.first - 80).coerceAtLeast(0)
                    val to = (match.range.last + 81).coerceAtMost(content.length)
                    val alias = match.groupValues[2].trimStart('|', '#')
                    val linkText = alias.ifBlank { raw }
                    BacklinkMention(
                        text = match.value,
                        preview = SearchText.visibleText(
                            summary.type,
                            content.substring(from, to).replace(match.value, linkText),
                        ).trim().takeIf { it.isNotBlank() },
                    )
                }
                .toList()
            if (links.isNotEmpty()) {
                result += Backlink(
                    id = summary.id,
                    heading = summary.heading,
                    workspace = summary.workspace,
                    mentions = links,
                )
            }
        }
        return result
    }

    fun loadGraph() {
        val workspace = _state.value.workspace ?: return
        if (_state.value.localMode) {
            val folders = _state.value.folders
            _state.update { it.copy(graphLoading = true, graphError = null) }
            viewModelScope.launch {
                val graph = withContext(Dispatchers.IO) { buildLocalGraph(workspace, folders) }
                _state.update {
                    it.copy(
                        graph = graph,
                        graphLoading = false,
                        graphError = null,
                    )
                }
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(graphLoading = true, graphError = null) }
            try {
                val graph = api?.graph(workspace)
                _state.update { it.copy(graph = graph, graphLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        graphLoading = false,
                        graphError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    private fun buildLocalGraph(workspace: String, folders: List<Folder>): GraphResponse {
        val summaries = localStore.notes(workspace)
        val nodes = summaries.map { note ->
            GraphNode(
                id = note.id,
                title = note.heading,
                folder = note.folder,
                folderId = note.folderId,
                type = note.type,
                favorite = note.isFavorite,
                tags = note.tagList,
                icon = note.icon,
                iconColor = note.iconColor,
            )
        }
        val byTitle = summaries.groupBy { SearchText.fold(it.heading.trim()) }
        val byId = summaries.associateBy { it.id.toString() }
        val edges = buildList {
            localStore.forEachNoteContent(workspace, onlyWithLinks = true) { id, content ->
                Regex("""\[\[([^\]|#]+)(?:[|#][^\]]*)?]]""").findAll(content).forEach { match ->
                    val raw = match.groupValues[1].trim()
                    val key = SearchText.fold(raw)
                    val target = byTitle[key]?.let { candidates ->
                        candidates.firstOrNull { it.heading.trim() == raw }
                            ?: candidates.maxByOrNull { it.updated ?: "" }
                    } ?: byId[key]
                    if (target != null && target.id != id) {
                        add(GraphEdge(source = id, target = target.id))
                    }
                }
            }
        }.distinctBy { it.source to it.target }
        return GraphResponse(
            success = true,
            nodes = nodes,
            edges = edges,
            folders = folders.map { folder ->
                GraphFolder(
                    id = folder.id,
                    name = folder.name,
                    parentId = folder.parentId,
                    icon = folder.icon,
                    iconColor = folder.iconColor,
                )
            },
            total = nodes.size,
        )
    }

    fun loadSpeedDial() {
        val workspace = _state.value.workspace ?: return
        if (_state.value.localMode) {
            _state.update { it.copy(speedDialLoading = true, speedDialError = null) }
            viewModelScope.launch {
                val notes = withContext(Dispatchers.IO) {
                    localStore.notes(workspace).filter { note ->
                        note.tagList.any { it.equals(SPEED_DIAL_TAG, ignoreCase = true) }
                    }
                }
                _state.update { it.copy(speedDial = notes, speedDialLoading = false, speedDialError = null) }
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(speedDialLoading = true, speedDialError = null) }
            try {
                val notes = api?.notesByTag(workspace, SPEED_DIAL_TAG).orEmpty()
                _state.update { it.copy(speedDial = notes, speedDialLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        speedDialLoading = false,
                        speedDialError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun toggleSpeedDial(note: Note) {
        val enabled = note.tagList.none { it.equals(SPEED_DIAL_TAG, ignoreCase = true) }
        setSpeedDialTag(note.id, note.tags, enabled)
    }

    fun removeFromSpeedDial(note: NoteSummary) {
        setSpeedDialTag(note.id, note.tags, false)
    }

    fun loadMentions() {
        val client = api
        if (_state.value.localMode || client == null) {
            _state.update {
                it.copy(
                    mentions = emptyList(),
                    mentionsOpen = 0,
                    mentionsLoading = false,
                    mentionsError = null,
                )
            }
            return
        }
        if (_state.value.mentionsLoading) return
        val cached = cache.loadMentions()
        if (!hasNetwork()) {
            _state.update {
                it.copy(
                    mentions = cached,
                    mentionsOpen = cached.count { !it.handled },
                    mentionsLoading = false,
                    mentionsError = null,
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(mentionsLoading = true, mentionsError = null) }
            // A previous failure keeps the client blocked. Opening the section
            // or tapping refresh is a good moment to try the server again.
            client.offline = false
            try {
                val response = client.mentions()
                if (!response.success) {
                    throw ApiException(500, response.error ?: "Сервер не вернул упоминания")
                }
                val mentions = response.mentions
                _state.update {
                    it.copy(
                        mentions = mentions,
                        mentionsOpen = response.open,
                        mentionsLoading = false,
                        offline = false,
                    )
                }
                runCatching {
                    withContext(Dispatchers.IO) { cache.saveMentions(mentions) }
                }
            } catch (e: Exception) {
                if ((e as? ApiException)?.statusCode == 0) markOffline()
                _state.update {
                    it.copy(
                        mentions = cached,
                        mentionsOpen = cached.count { !it.handled },
                        mentionsLoading = false,
                        mentionsError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun setMentionHandled(mention: Mention, handled: Boolean) {
        viewModelScope.launch {
            try {
                api?.setMentionHandled(mention.ownerUserId, mention.noteId, handled)
                loadMentions()
            } catch (e: Exception) {
                _state.update { it.copy(mentionsError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    /**
     * Transferred notes can land in the recipient's default workspace, which
     * is not necessarily the workspace currently open. Look through every
     * workspace so "With me" finds them regardless of where the user is.
     */
    private suspend fun loadReceivedTransfers(client: ApiClient): List<NoteSummary> {
        val names = runCatching { client.workspaces().map { it.name } }.getOrDefault(emptyList())
        if (names.isEmpty()) {
            return _state.value.notes.filter { ReceivedTransfers.isFolder(it.folder) }
        }
        val result = mutableListOf<NoteSummary>()
        for (name in names) {
            val notes = runCatching { client.allNotes(name, "updated_desc") }.getOrDefault(emptyList())
            notes.filterTo(result) { ReceivedTransfers.isFolder(it.folder) }
        }
        return result.sortedByDescending { it.updated ?: "" }
    }

    /** Opens a transferred note, switching to the workspace it landed in. */
    fun openReceivedNote(note: NoteSummary) {
        val target = note.workspace?.takeIf { it.isNotBlank() }
        if (target == null || target == _state.value.workspace) {
            openNote(note.id)
            return
        }
        rememberWorkspace(target)
        _state.update {
            it.copy(
                workspace = target,
                selectedNote = null,
                loading = true,
                listError = null,
                searchResults = null,
                searchQuery = "",
            )
        }
        viewModelScope.launch {
            loadWorkspace(target, initial = false)
            openNote(note.id)
        }
    }

    /** Marks a workspace shared with this account as acknowledged in the bell. */
    fun markWorkspaceShareSeen(share: SharedWorkspace) {
        val current = _state.value.session ?: return
        val owner = share.ownerId ?: return
        val key = "${current.server}|${current.username}|$owner|${share.workspace}"
        val seen = store.seenWorkspaceShares + key
        store.seenWorkspaceShares = seen
        _state.update { it.copy(seenWorkspaceShares = seen) }
    }

    fun loadSharedWithMe() {
        val client = api
        if (_state.value.localMode || client == null) {
            _state.update {
                it.copy(
                    sharedItems = emptyList(),
                    sharedWorkspaces = emptyList(),
                    receivedNotes = emptyList(),
                    sharedLoading = false,
                    sharedError = null,
                )
            }
            return
        }
        if (_state.value.sharedLoading) return
        val cachedItems = cache.loadSharedItems()
        val cachedWorkspaces = cache.loadSharedWorkspaces()
        if (!hasNetwork()) {
            _state.update {
                it.copy(
                    sharedItems = cachedItems,
                    sharedWorkspaces = cachedWorkspaces,
                    receivedNotes = _state.value.notes.filter { ReceivedTransfers.isFolder(it.folder) },
                    sharedLoading = false,
                    sharedError = null,
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(sharedLoading = true, sharedError = null) }
            // A previous failure keeps the client blocked. Opening the section
            // or tapping refresh is a good moment to try the server again.
            client.offline = false
            try {
                val response = client.sharedWithMe()
                if (!response.success) {
                    throw ApiException(500, response.error ?: "Сервер не вернул общие заметки")
                }
                val items = response.items
                val workspaces = response.sharedWorkspaces
                val received = loadReceivedTransfers(client)
                _state.update {
                    it.copy(
                        sharedItems = items,
                        sharedWorkspaces = workspaces,
                        receivedNotes = received,
                        sharedLoading = false,
                        offline = false,
                    )
                }
                runCatching {
                    withContext(Dispatchers.IO) { cache.saveShared(items, workspaces) }
                }
            } catch (e: Exception) {
                if ((e as? ApiException)?.statusCode == 0) markOffline()
                _state.update {
                    it.copy(
                        sharedItems = cachedItems,
                        sharedWorkspaces = cachedWorkspaces,
                        receivedNotes = _state.value.notes.filter { ReceivedTransfers.isFolder(it.folder) },
                        sharedLoading = false,
                        sharedError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun loadSharedLinks() {
        val client = api
        val workspace = _state.value.workspace
        if (_state.value.localMode || client == null || workspace.isNullOrBlank()) {
            _state.update {
                it.copy(
                    linkShares = emptyList(),
                    linksWorkspace = workspace,
                    linksLoading = false,
                    linksError = null,
                    linksAuthExpired = false,
                )
            }
            return
        }
        if (_state.value.linksLoading) return
        if (!hasNetwork()) {
            _state.update {
                it.copy(
                    linkShares = emptyList(),
                    linksWorkspace = workspace,
                    linksLoading = false,
                    linksError = "Нет связи с сервером",
                    linksAuthExpired = false,
                )
            }
            return
        }
        viewModelScope.launch {
            val staleWorkspace = _state.value.linksWorkspace != workspace
            _state.update {
                it.copy(
                    linkShares = if (staleWorkspace) emptyList() else it.linkShares,
                    linksWorkspace = workspace,
                    linksLoading = true,
                    linksError = null,
                    linksAuthExpired = false,
                )
            }
            client.offline = false
            try {
                val response = client.sharedLinks(workspace)
                if (!response.success) {
                    throw ApiException(500, response.error ?: "Сервер не вернул ссылки")
                }
                val rows = buildList {
                    response.sharedNotes.forEach { link ->
                        add(
                            LinkShare(
                                itemType = "note",
                                noteId = link.noteId,
                                folderId = link.folderId,
                                title = link.heading.orEmpty(),
                                noteType = link.type,
                                workspace = link.workspace,
                                folderPath = link.folderPath,
                                token = link.token,
                                url = link.url,
                                accessMode = link.accessMode,
                                disabled = link.disabled != 0,
                                hasPassword = link.hasPassword,
                                sharedDate = link.sharedDate,
                                updated = link.updated,
                                viaFolder = link.sharedViaFolder && link.shareId == null,
                            )
                        )
                    }
                    response.sharedFolders.forEach { folder ->
                        add(
                            LinkShare(
                                itemType = "folder",
                                folderId = folder.folderId,
                                title = folder.folderName.orEmpty(),
                                workspace = folder.workspace,
                                folderPath = folder.folderPath,
                                token = folder.token,
                                url = folder.publicUrl,
                                accessMode = folder.accessMode,
                                disabled = folder.disabled != 0,
                                hasPassword = folder.hasPassword,
                                sharedDate = folder.created,
                                noteCount = folder.noteCount,
                            )
                        )
                    }
                }
                _state.update {
                    it.copy(
                        linkShares = rows,
                        linksLoading = false,
                        linksError = null,
                        linksAuthExpired = false,
                        offline = false,
                    )
                }
            } catch (e: Exception) {
                if ((e as? ApiException)?.statusCode == 0) markOffline()
                val authExpired = (e as? ApiException)?.statusCode.let { it == 401 || it == 403 }
                _state.update {
                    it.copy(
                        linksLoading = false,
                        linksError = if (authExpired) null else (e as? ApiException)?.message ?: e.message,
                        linksAuthExpired = authExpired,
                    )
                }
            }
        }
    }

    fun setLinkShareDisabled(link: LinkShare, disabled: Boolean) {
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                if (link.isFolder) {
                    client.updateFolderShare(link.folderId ?: 0, disabled = disabled)
                } else {
                    client.updateNoteShare(link.noteId ?: 0, disabled = disabled)
                }
                loadSharedLinks()
            } catch (e: Exception) {
                val authExpired = (e as? ApiException)?.statusCode.let { it == 401 || it == 403 }
                _state.update {
                    it.copy(
                        linksError = if (authExpired) null else (e as? ApiException)?.message ?: e.message,
                        linksAuthExpired = authExpired,
                    )
                }
            }
        }
    }

    fun revokeLinkShare(link: LinkShare) {
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                if (link.isFolder) {
                    client.revokeFolderShare(link.folderId ?: 0)
                } else {
                    client.revokeNoteShare(link.noteId ?: 0)
                }
                loadSharedLinks()
            } catch (e: Exception) {
                val authExpired = (e as? ApiException)?.statusCode.let { it == 401 || it == 403 }
                _state.update {
                    it.copy(
                        linksError = if (authExpired) null else (e as? ApiException)?.message ?: e.message,
                        linksAuthExpired = authExpired,
                    )
                }
            }
        }
    }

    fun dismissLinksAuthExpired() {
        _state.update { it.copy(linksAuthExpired = false) }
    }

    fun openDrafts() {
        _state.update { it.copy(draftsOpen = true, draftsMessage = null) }
        loadDrafts()
    }

    fun closeDrafts() {
        _state.update {
            it.copy(
                draftsOpen = false,
                draftsMessage = null,
                conflictDraft = null,
                conflictNote = null,
                conflictLoading = false,
            )
        }
    }

    fun loadDrafts() {
        viewModelScope.launch {
            _state.update { it.copy(draftsLoading = true) }
            val drafts = withContext(Dispatchers.IO) { cache.listDrafts() }
            _state.update { it.copy(drafts = drafts, draftsLoading = false) }
        }
    }

    fun discardDraft(noteId: Int) {
        cache.clearDraft(noteId)
        if (noteId < 0) {
            cache.clearNote(noteId)
            if (_state.value.selectedNote?.id == noteId) closeNote()
            _state.update { state -> state.copy(notes = state.notes.filterNot { it.id == noteId }) }
        }
        loadDrafts()
        _state.update { it.copy(draftsMessage = "Черновик удалён") }
    }

    fun syncDrafts() {
        syncDraftsInternal(skipNoteId = null)
    }

    private fun syncDraftsInternal(skipNoteId: Int?) {
        if (_state.value.draftsSyncing) return
        viewModelScope.launch {
            _state.update { it.copy(draftsSyncing = true, draftsMessage = null) }
            val client = api
            var synced = 0
            var merged = 0
            var conflicts = 0
            var failed = 0
            for (draft in cache.listDrafts()) {
                if (client == null) break
                if (skipNoteId != null && draft.noteId == skipNoteId) continue
                try {
                    if (draft.isNew) {
                        syncNewDraft(client, draft)
                        synced++
                        continue
                    }
                    val server = client.note(draft.noteId)
                    if (draft.version == null || server.version != draft.version) {
                        val autoMerged = tryMergeDraft(draft, server)
                        if (autoMerged != null) {
                            if (mergedDiffers(autoMerged, server)) {
                                client.updateNote(
                                    id = draft.noteId,
                                    heading = autoMerged.heading,
                                    content = autoMerged.content,
                                    tags = autoMerged.tags,
                                    folderId = autoMerged.folderId,
                                    workspace = server.workspace,
                                    ifVersion = server.version,
                                )
                            }
                            cache.clearDraft(draft.noteId)
                            merged++
                            continue
                        }
                        cache.saveDraft(draft.copy(conflict = true, lastError = null))
                        conflicts++
                        continue
                    }
                    client.updateNote(
                        id = draft.noteId,
                        heading = draft.heading,
                        content = if (server.type == "tasklist") null else draft.content,
                        tags = draft.tags,
                        folderId = draft.folderId,
                        workspace = server.workspace,
                        ifVersion = draft.version,
                    )
                    cache.clearDraft(draft.noteId)
                    synced++
                } catch (e: Exception) {
                    failed++
                    val latest = cache.loadDraft(draft.noteId) ?: draft
                    cache.saveDraft(latest.copy(lastError = (e as? ApiException)?.message ?: e.message))
                }
            }
            val message = buildString {
                if (synced > 0) append("Отправлено: $synced. ")
                if (merged > 0) append("Объединено: $merged. ")
                if (conflicts > 0) append("Конфликтов: $conflicts. ")
                if (failed > 0) append("Ошибок: $failed. ")
                if (isBlank()) append("Очередь пуста.")
            }.trim()
            _state.update {
                it.copy(
                    drafts = cache.listDrafts(),
                    draftsSyncing = false,
                    draftsMessage = message,
                )
            }
            if (synced > 0 || merged > 0) {
                _state.update { it.copy(offline = false) }
                refresh()
            }
        }
    }

    private suspend fun syncNewDraft(client: ApiClient, draft: FileCache.Draft): Int {
        val workspace = draft.workspace ?: _state.value.workspace ?: ""
        if (workspace.isBlank()) throw ApiException(400, "Не выбрано пространство")
        val id = client.createNote(
            heading = draft.heading.ifBlank { "Без названия" },
            content = draft.content,
            tags = draft.tags,
            folderId = draft.folderId,
            workspace = workspace,
            type = effectiveNoteType(draft.type ?: "note"),
        )
        val created = runCatching { client.note(id) }.getOrNull() ?: Note(
            id = id,
            heading = draft.heading,
            workspace = workspace,
            type = effectiveNoteType(draft.type ?: "note"),
            tags = draft.tags,
            folderId = draft.folderId,
            content = draft.content,
        )
        cache.saveNote(created)
        cache.clearDraft(draft.noteId)
        cache.clearNote(draft.noteId)
        if (_state.value.selectedNote?.id == draft.noteId) {
            _state.update { it.copy(selectedNote = created, noteReloadKey = it.noteReloadKey + 1) }
        }
        return id
    }

    fun openConflict(draft: FileCache.Draft) {
        _state.update {
            it.copy(
                conflictDraft = draft,
                conflictNote = null,
                conflictLoading = true,
                conflictError = null,
            )
        }
        viewModelScope.launch {
            try {
                val note = api?.note(draft.noteId)
                _state.update { it.copy(conflictNote = note, conflictLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        conflictLoading = false,
                        draftsMessage = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun syncDraft(noteId: Int) {
        val draft = cache.loadDraft(noteId) ?: return
        if (_state.value.draftsSyncing) return
        viewModelScope.launch {
            _state.update { it.copy(draftsSyncing = true, draftsMessage = null) }
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                if (draft.isNew) {
                    syncNewDraft(client, draft)
                    _state.update {
                        it.copy(
                            drafts = cache.listDrafts(),
                            draftsSyncing = false,
                            draftsMessage = "Заметка отправлена",
                            offline = false,
                        )
                    }
                    refresh()
                    return@launch
                }
                val server = client.note(noteId)
                if (draft.version == null || server.version != draft.version) {
                    val autoMerged = tryMergeDraft(draft, server)
                    if (autoMerged != null) {
                        if (mergedDiffers(autoMerged, server)) {
                            client.updateNote(
                                id = noteId,
                                heading = autoMerged.heading,
                                content = autoMerged.content,
                                tags = autoMerged.tags,
                                folderId = autoMerged.folderId,
                                workspace = server.workspace,
                                ifVersion = server.version,
                            )
                        }
                        cache.clearDraft(noteId)
                        _state.update {
                            it.copy(
                                drafts = cache.listDrafts(),
                                draftsSyncing = false,
                                draftsMessage = "Изменения объединены",
                            )
                        }
                        refresh()
                    } else {
                        val conflicted = draft.copy(conflict = true, lastError = null)
                        cache.saveDraft(conflicted)
                        _state.update {
                            it.copy(
                                drafts = cache.listDrafts(),
                                draftsSyncing = false,
                                conflictDraft = conflicted,
                                conflictNote = server,
                                conflictLoading = false,
                                conflictError = null,
                            )
                        }
                    }
                } else {
                    client.updateNote(
                        id = noteId,
                        heading = draft.heading,
                        content = if (server.type == "tasklist") null else draft.content,
                        tags = draft.tags,
                        folderId = draft.folderId,
                        workspace = server.workspace,
                        ifVersion = draft.version,
                    )
                    cache.clearDraft(noteId)
                    _state.update {
                        it.copy(
                            drafts = cache.listDrafts(),
                            draftsSyncing = false,
                            draftsMessage = "Черновик отправлен",
                        )
                    }
                    refresh()
                }
            } catch (e: Exception) {
                val latest = cache.loadDraft(noteId) ?: draft
                cache.saveDraft(latest.copy(lastError = (e as? ApiException)?.message ?: e.message))
                _state.update {
                    it.copy(
                        drafts = cache.listDrafts(),
                        draftsSyncing = false,
                        draftsMessage = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun closeConflict() {
        _state.update {
            it.copy(
                conflictDraft = null,
                conflictNote = null,
                conflictLoading = false,
                conflictError = null,
            )
        }
    }

    fun openExcalidraw(noteId: Int, workspace: String?, diagramId: String, json: String) {
        _state.update {
            it.copy(
                excalidraw = ExcalidrawSession(
                    noteId = noteId,
                    workspace = workspace ?: it.workspace,
                    diagramId = diagramId,
                    json = json,
                ),
                excalidrawSaving = false,
                excalidrawError = null,
            )
        }
    }

    fun closeExcalidraw() {
        _state.update { it.copy(excalidraw = null, excalidrawSaving = false, excalidrawError = null) }
    }

    fun clearExcalidrawError() {
        _state.update { it.copy(excalidrawError = null) }
    }

    fun saveExcalidraw(json: String, svg: String) {
        val session = _state.value.excalidraw ?: return
        if (_state.value.excalidrawSaving) return
        _state.update { it.copy(excalidrawSaving = true, excalidrawError = null) }
        if (_state.value.localMode) {
            viewModelScope.launch {
                try {
                    val note = localStore.note(session.noteId)
                        ?: throw IllegalStateException("Заметка не найдена")
                    if (note.locked) {
                        throw IllegalStateException("Заметка заблокирована")
                    }
                    val diagramId = session.diagramId.ifBlank { "excalidraw" }
                    val attachment = kotlinx.coroutines.withContext(Dispatchers.IO) {
                        localStore.saveAttachmentBytes(
                            noteId = note.id,
                            id = "excalidraw-$diagramId.svg",
                            filename = "$diagramId.svg",
                            displayName = "$diagramId.svg",
                            mime = "image/svg+xml",
                            bytes = svg.toByteArray(),
                        )
                    } ?: throw IllegalStateException("Не удалось сохранить превью схемы")
                    val previewUrl = "${LocalStore.LOCAL_SERVER_ROOT}/attachments/${attachment.id}"
                    val content = ExcalidrawParser.upsertDiagram(note.content, diagramId, json, previewUrl)
                    localStore.updateNoteContent(note.id, content)
                    val updated = localStore.note(note.id)
                    val attachments = localStore.attachments(note.id)
                    _state.update { state ->
                        val isOpen = state.selectedNote?.id == note.id
                        state.copy(
                            excalidraw = null,
                            excalidrawSaving = false,
                            excalidrawError = null,
                            selectedNote = if (isOpen) updated ?: state.selectedNote else state.selectedNote,
                            selectedAttachments = if (isOpen) attachments else state.selectedAttachments,
                            lastSavedAt = System.currentTimeMillis(),
                            saveError = null,
                            noteReloadKey = state.noteReloadKey + 1,
                        )
                    }
                    updated?.workspace?.let { loadLocalWorkspace(it) }
                } catch (e: Exception) {
                    _state.update {
                        it.copy(
                            excalidrawSaving = false,
                            excalidrawError = e.message ?: "Не удалось сохранить схему",
                        )
                    }
                }
            }
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val note = client.note(session.noteId)
                if (note.locked) {
                    throw ApiException(403, "Заметка заблокирована")
                }
                val diagramId = session.diagramId.ifBlank { "excalidraw" }
                val safeId = diagramId.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "excalidraw" }
                val file = File(getApplication<Application>().cacheDir, "excalidraw/$safeId.svg")
                file.parentFile?.mkdirs()
                file.writeBytes(svg.toByteArray(Charsets.UTF_8))
                val attachmentId = try {
                    client.uploadAttachment(session.noteId, file, "image/svg+xml")
                } finally {
                    file.delete()
                }
                val previewUrl = client.attachmentUrl(session.noteId, attachmentId)
                val content = ExcalidrawParser.upsertDiagram(note.content, diagramId, json, previewUrl)
                client.updateNote(
                    id = session.noteId,
                    heading = null,
                    content = content,
                    tags = null,
                    folderId = null,
                    workspace = note.workspace,
                    ifVersion = note.version,
                )
                val refreshed = client.note(session.noteId)
                cache.saveNote(refreshed)
                val attachments = runCatching { client.attachments(session.noteId) }.getOrDefault(emptyList())
                _state.update { state ->
                    val isOpen = state.selectedNote?.id == session.noteId
                    state.copy(
                        excalidraw = null,
                        excalidrawSaving = false,
                        excalidrawError = null,
                        selectedNote = if (isOpen) refreshed else state.selectedNote,
                        selectedAttachments = if (isOpen) attachments else state.selectedAttachments,
                    )
                }
                if (!_state.value.offline) refresh()
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        excalidrawSaving = false,
                        excalidrawError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun resolveConflict(useLocal: Boolean, merge: Boolean = false, appendLocal: Boolean = false) {
        val draft = _state.value.conflictDraft ?: return
        val server = _state.value.conflictNote
        viewModelScope.launch {
            try {
                if (merge) {
                    if (server == null) {
                        _state.update {
                            it.copy(conflictError = "Серверная версия ещё не загружена. Попробуй ещё раз.")
                        }
                        return@launch
                    }
                    val autoMerged = tryMergeDraft(draft, server)
                    if (autoMerged == null) {
                        _state.update {
                            it.copy(
                                conflictError = "Автоматическое объединение невозможно: изменения пересекаются " +
                                    "или заголовок/папка изменены с двух сторон. Выбери «Моё» или «Серверное».",
                            )
                        }
                        return@launch
                    }
                    if (mergedDiffers(autoMerged, server)) {
                        api?.updateNote(
                            id = draft.noteId,
                            heading = autoMerged.heading,
                            content = autoMerged.content,
                            tags = autoMerged.tags,
                            folderId = autoMerged.folderId,
                            workspace = server.workspace,
                            ifVersion = server.version,
                        )
                    }
                    cache.clearDraft(draft.noteId)
                    _state.update {
                        it.copy(
                            conflictDraft = null,
                            conflictNote = null,
                            conflictLoading = false,
                            conflictError = null,
                            draftsMessage = "Изменения объединены",
                        )
                    }
                    loadDrafts()
                    if (!_state.value.offline) refresh()
                    return@launch
                }

                if (useLocal) {
                    val content = if (appendLocal && server != null) {
                        if (server.content.contains(draft.content)) {
                            server.content
                        } else {
                            server.content.trimEnd() + "\n\n---\n\n" + draft.content
                        }
                    } else {
                        draft.content
                    }
                    api?.updateNote(
                        id = draft.noteId,
                        heading = draft.heading,
                        content = if (draft.type == "tasklist") null else content,
                        tags = draft.tags,
                        folderId = draft.folderId,
                        workspace = draft.workspace ?: server?.workspace,
                        ifVersion = if (appendLocal) server?.version else null,
                    )
                }
                cache.clearDraft(draft.noteId)
                _state.update {
                    it.copy(
                        conflictDraft = null,
                        conflictNote = null,
                        conflictLoading = false,
                        conflictError = null,
                        draftsMessage = if (useLocal) "Сохранено на сервере" else "Взята серверная версия",
                    )
                }
                loadDrafts()
                if (!_state.value.offline) refresh()
            } catch (e: Exception) {
                _state.update {
                    it.copy(conflictError = (e as? ApiException)?.message ?: e.message)
                }
            }
        }
    }

    private data class MergedDraftNote(
        val heading: String,
        val content: String,
        val tags: String,
        val folderId: Int?,
    )

    private fun tryMergeDraft(draft: FileCache.Draft, server: Note): MergedDraftNote? {
        if (draft.type == "tasklist" || server.type == "tasklist") return null
        val baseContent = draft.baseContent ?: return null
        val outcome = ThreeWayMerge.merge(baseContent, draft.content, server.content)
        val mergedContent = outcome.text ?: return null

        val baseHeading = draft.baseHeading ?: server.heading
        val heading = when {
            server.heading == baseHeading -> draft.heading.ifBlank { server.heading }
            draft.heading == baseHeading -> server.heading
            draft.heading == server.heading -> draft.heading
            else -> return null
        }

        val baseTags = draft.baseTags ?: server.tags
        val baseSet = tagSet(baseTags)
        val localSet = tagSet(draft.tags)
        val serverSet = tagSet(server.tags)
        val tags = when {
            localSet == baseSet -> server.tags
            serverSet == baseSet -> draft.tags
            else -> (localSet + serverSet).joinToString(", ")
        }

        val baseFolder = draft.baseFolderId ?: server.folderId
        val folderId = when {
            server.folderId == baseFolder -> draft.folderId
            draft.folderId == baseFolder -> server.folderId
            draft.folderId == server.folderId -> draft.folderId
            else -> return null
        }

        return MergedDraftNote(heading, mergedContent, tags, folderId)
    }

    private fun mergedDiffers(merged: MergedDraftNote, server: Note): Boolean =
        merged.heading != server.heading ||
            merged.content != server.content ||
            merged.tags != server.tags ||
            merged.folderId != server.folderId

    private fun tagSet(value: String): Set<String> =
        value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    private fun setSpeedDialTag(noteId: Int, currentTags: String, enabled: Boolean) {
        val tags = currentTags.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals(SPEED_DIAL_TAG, ignoreCase = true) }
        val updated = if (enabled) tags + SPEED_DIAL_TAG else tags
        val joined = updated.joinToString(", ")
        if (_state.value.localMode) {
            localStore.updateNoteTags(noteId, joined)
            _state.update { state ->
                state.copy(
                    selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.copy(tags = joined)
                        ?: state.selectedNote,
                    notes = state.notes.map { if (it.id == noteId) it.copy(tags = joined) else it },
                    speedDial = if (enabled) state.speedDial else state.speedDial.filterNot { it.id == noteId },
                    saveError = null,
                )
            }
            _state.value.workspace?.let { loadLocalWorkspace(it) }
            return
        }
        viewModelScope.launch {
            try {
                api?.updateNote(
                    id = noteId,
                    heading = null,
                    content = null,
                    tags = joined,
                    folderId = null,
                    workspace = null,
                    ifVersion = null,
                )
                _state.update { state ->
                    state.copy(
                        selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.copy(tags = joined)
                            ?: state.selectedNote,
                        notes = state.notes.map { if (it.id == noteId) it.copy(tags = joined) else it },
                        speedDial = if (enabled) state.speedDial else state.speedDial.filterNot { it.id == noteId },
                        saveError = null,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun updateNoteAppearance(
        noteId: Int,
        icon: String,
        iconColor: String?,
        color: String?,
        titleColor: String? = null,
        titleSize: Int? = null,
        contentWidth: Int? = null,
    ) {
        if (_state.value.localMode) {
            val existing = localStore.note(noteId) ?: return
            localStore.updateNoteAppearance(
                id = noteId,
                icon = icon,
                iconColor = iconColor,
                color = color,
                colorHex = color,
                titleColor = titleColor,
                titleSize = titleSize,
                contentWidth = contentWidth,
            )
            val updated = localStore.note(noteId)
            _state.update { state ->
                state.copy(
                    selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.let { current ->
                        updated?.copy(content = current.content) ?: current
                    },
                    notes = updated?.let { note ->
                        state.notes.map {
                            if (it.id == note.id) it.copy(
                                icon = note.icon,
                                iconColor = note.iconColor,
                                color = note.color,
                                colorHex = note.colorHex,
                                titleColor = note.titleColor,
                                titleSize = note.titleSize,
                                contentWidth = note.contentWidth,
                            ) else it
                        }
                    } ?: state.notes,
                )
            }
            existing.workspace?.let { loadLocalWorkspace(it) }
            return
        }
        viewModelScope.launch {
            var savedIcon: String? = null
            var savedIconColor: String? = null
            var iconSaved = false
            var savedColor: String? = null
            var savedColorHex: String? = null
            var colorSaved = false
            var styleSaved = false
            var widthSaved = false
            var error: String? = null

            try {
                savedIcon = api?.setNoteIcon(noteId, icon, iconColor) ?: icon
                savedIconColor = iconColor
                iconSaved = true
            } catch (e: Exception) {
                error = (e as? ApiException)?.message ?: e.message
            }
            try {
                val (stored, hex) = api?.setNoteColor(noteId, color) ?: (null to null)
                savedColor = stored
                savedColorHex = hex
                colorSaved = true
            } catch (e: Exception) {
                error = error ?: ((e as? ApiException)?.message ?: e.message)
            }
            try {
                api?.setNoteTitleStyle(noteId, titleColor, titleSize)
                styleSaved = true
            } catch (e: Exception) {
                error = error ?: ((e as? ApiException)?.message ?: e.message)
            }
            try {
                api?.setNoteContentWidth(noteId, contentWidth)
                widthSaved = true
            } catch (e: Exception) {
                error = error ?: ((e as? ApiException)?.message ?: e.message)
            }

            _state.update { state ->
                state.copy(
                    selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.let { current ->
                        current.copy(
                            icon = if (iconSaved) savedIcon else current.icon,
                            iconColor = if (iconSaved) savedIconColor else current.iconColor,
                            color = if (colorSaved) savedColor else current.color,
                            colorHex = if (colorSaved) savedColorHex else current.colorHex,
                            titleColor = if (styleSaved) titleColor else current.titleColor,
                            titleSize = if (styleSaved) titleSize else current.titleSize,
                            contentWidth = if (widthSaved) contentWidth else current.contentWidth,
                        )
                    },
                    notes = state.notes.map { note ->
                        if (note.id == noteId) {
                            note.copy(
                                icon = if (iconSaved) savedIcon else note.icon,
                                iconColor = if (iconSaved) savedIconColor else note.iconColor,
                                color = if (colorSaved) savedColor else note.color,
                                colorHex = if (colorSaved) savedColorHex else note.colorHex,
                                titleColor = if (styleSaved) titleColor else note.titleColor,
                                titleSize = if (styleSaved) titleSize else note.titleSize,
                                contentWidth = if (widthSaved) contentWidth else note.contentWidth,
                            )
                        } else {
                            note
                        }
                    },
                    saveError = error ?: state.saveError,
                    noteReloadKey = state.noteReloadKey + 1,
                )
            }
        }
    }

    fun applyTitleSizeToAll(size: Int?, onDone: (Int) -> Unit = {}) {
        if (_state.value.localMode) {
            localStore.setAllTitleSize(size)
            _state.value.workspace?.let { loadLocalWorkspace(it) }
            onDone(_state.value.notes.size)
            return
        }
        viewModelScope.launch {
            try {
                val updated = api?.applyTitleSizeToAll(size) ?: 0
                refresh()
                onDone(updated)
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
                onDone(0)
            }
        }
    }

    fun requestOpenNote(noteId: Int) {
        _state.update { it.copy(pendingNoteId = noteId) }
        if (_state.value.session != null && _state.value.workspace != null) {
            flushPendingNote()
        }
    }

    private fun flushPendingNote() {
        val noteId = _state.value.pendingNoteId ?: return
        _state.update { it.copy(pendingNoteId = null) }
        openNote(noteId)
    }

    fun saveNote(
        note: Note,
        heading: String,
        content: String,
        tags: String,
        folderId: Int?,
        onDone: (Boolean) -> Unit = {},
    ) {
        if (_state.value.sharedWorkspace?.readOnly == true) {
            _state.update { it.copy(saveError = I18n.translate("Это общее пространство доступно только для чтения.")) }
            onDone(false)
            return
        }
        saveJob?.cancel()
        if (_state.value.localMode) {
            val updated = localStore.updateNote(note.id, heading, content, tags, folderId)
            if (updated != null) {
                _state.update { state ->
                    val next = state.notes.map {
                        if (it.id == updated.id) {
                            it.copy(
                                heading = updated.heading,
                                tags = updated.tags,
                                folderId = updated.folderId,
                                folder = updated.folder,
                                updated = updated.updated,
                            )
                        } else {
                            it
                        }
                    }
                    state.copy(
                        selectedNote = updated,
                        notes = sortLocalNotes(next, state.sortMode),
                        tags = (state.tags + updated.tagList)
                            .distinctBy { it.lowercase() }
                            .sortedBy { it.lowercase() },
                        saving = false,
                        saveError = null,
                        lastSavedAt = System.currentTimeMillis(),
                    )
                }
            } else {
                _state.update { it.copy(saving = false, saveError = "Не удалось сохранить локальную заметку") }
            }
            onDone(updated != null)
            return
        }
        if (note.id < 0) {
            cacheDraft(note, heading, content, tags, folderId, isNew = true)
            applyLocalSavedNote(note, heading, content, tags, folderId)
            onDone(true)
            return
        }
        if (_state.value.offline || !hasNetwork()) {
            cacheDraft(note, heading, content, tags, folderId)
            applyLocalSavedNote(note, heading, content, tags, folderId)
            onDone(true)
            return
        }
        saveJob = viewModelScope.launch {
            delay(250)
            _state.update { it.copy(saving = true, saveError = null, conflictMessage = null) }
            val client = api
            if (client == null) {
                cacheDraft(note, heading, content, tags, folderId)
                _state.update { it.copy(saving = false, saveError = "Нет подключения. Черновик сохранён.") }
                onDone(false)
                return@launch
            }
            try {
                val latestVersion = _state.value.selectedNote
                    ?.takeIf { it.id == note.id }
                    ?.version
                    ?: note.version
                val result = client.updateNote(
                    id = note.id,
                    heading = heading,
                    content = if (note.type == "tasklist") null else content,
                    tags = tags,
                    folderId = folderId,
                    workspace = note.workspace,
                    ifVersion = latestVersion,
                )
                applySavedNote(note, heading, content, tags, folderId, result)
                onDone(true)
            } catch (e: ApiException) {
                cacheDraft(note, heading, content, tags, folderId, e.message)
                if (e.statusCode == 409) {
                    try {
                        val result = client.updateNote(
                            id = note.id,
                            heading = heading,
                            content = if (note.type == "tasklist") null else content,
                            tags = tags,
                            folderId = folderId,
                            workspace = note.workspace,
                            ifVersion = null,
                        )
                        applySavedNote(note, heading, content, tags, folderId, result)
                        _state.update {
                            it.copy(
                                conflictMessage = "Заметка была изменена на сервере; твоя версия сохранена поверх.",
                            )
                        }
                        onDone(true)
                    } catch (retry: Exception) {
                        _state.update { it.copy(saving = false, saveError = retry.message) }
                        onDone(false)
                    }
                } else {
                    _state.update { it.copy(saving = false, saveError = e.message) }
                    onDone(false)
                }
            } catch (e: Exception) {
                cacheDraft(note, heading, content, tags, folderId, e.message)
                _state.update { it.copy(saving = false, saveError = e.message) }
                onDone(false)
            }
        }
    }

    private fun cacheDraft(
        note: Note,
        heading: String,
        content: String,
        tags: String,
        folderId: Int?,
        error: String? = null,
        isNew: Boolean = false,
    ) {
        cache.saveDraft(
            noteId = note.id,
            heading = heading,
            content = content,
            tags = tags,
            folderId = folderId,
            version = note.version,
            workspace = note.workspace,
            type = note.type,
            baseHeading = note.heading,
            baseContent = note.content,
            baseTags = note.tags,
            baseFolderId = note.folderId,
            conflict = false,
            lastError = error,
            isNew = isNew,
        )
    }

    private fun applyLocalSavedNote(
        note: Note,
        heading: String,
        content: String,
        tags: String,
        folderId: Int?,
    ) {
        val stamp = DiaryDates.nowServerStamp()
        val folderName = _state.value.folders.firstOrNull { it.id == folderId }?.name
        val updated = note.copy(
            heading = heading,
            content = content,
            tags = tags,
            folderId = folderId,
            folder = folderName,
            updated = stamp,
        )
        cache.saveNote(updated)
        _state.update { state ->
            state.copy(
                selectedNote = state.selectedNote?.takeIf { it.id == note.id }?.let { updated } ?: state.selectedNote,
                notes = state.notes.map {
                    if (it.id == note.id) {
                        it.copy(
                            heading = heading.ifBlank { "Без названия" },
                            tags = tags,
                            folderId = folderId,
                            folder = folderName,
                            updated = stamp,
                        )
                    } else {
                        it
                    }
                },
                saving = false,
                saveError = null,
                lastSavedAt = System.currentTimeMillis(),
            )
        }
    }

    private fun applySavedNote(
        note: Note,
        heading: String,
        content: String,
        tags: String,
        folderId: Int?,
        result: UpdateNoteResult,
    ) {
        cache.clearDraft(note.id)
        val updated = note.copy(
            heading = heading,
            content = content,
            tags = tags,
            folderId = folderId,
            version = result.effectiveVersion ?: note.version,
            updated = result.effectiveUpdated ?: note.updated,
        )
        cache.saveNote(updated)
        _state.update { state ->
            state.copy(
                selectedNote = state.selectedNote?.takeIf { it.id == note.id }?.let {
                    it.copy(
                        heading = heading,
                        content = content,
                        tags = tags,
                        folderId = folderId,
                        version = result.effectiveVersion ?: it.version,
                        updated = result.effectiveUpdated ?: it.updated,
                    )
                } ?: state.selectedNote,
                notes = state.notes.map { n ->
                    if (n.id == note.id) {
                        n.copy(heading = heading, tags = tags, folderId = folderId, updated = result.effectiveUpdated ?: n.updated)
                    } else {
                        n
                    }
                },
                saving = false,
                saveError = null,
                lastSavedAt = System.currentTimeMillis(),
            )
        }
    }

    private fun effectiveNoteType(type: String): String =
        if (type == "note" && !_state.value.serverFeatures.richTextNotes) "markdown" else type

    private fun blockSharedReadOnly(): Boolean {
        if (_state.value.sharedWorkspace?.readOnly != true) return false
        _state.update { it.copy(saveError = I18n.translate("Это общее пространство доступно только для чтения.")) }
        return true
    }

    fun createNote(requestedType: String, folderId: Int?, heading: String? = null) {
        if (blockSharedReadOnly()) return
        val type = effectiveNoteType(requestedType)
        val workspace = _state.value.workspace ?: return
        val defaultHeading = heading ?: when (type) {
            "markdown" -> I18n.translate("Новая заметка")
            "tasklist" -> I18n.translate("Новый список")
            else -> I18n.translate("Новая заметка")
        }
        val content = when (type) {
            "tasklist" -> "[]"
            else -> ""
        }
        if (_state.value.localMode) {
            val note = localStore.createNote(workspace, type, folderId, defaultHeading, content)
            loadLocalWorkspace(workspace)
            openNote(note.id)
            return
        }
        val client = api
        if (client == null || _state.value.offline || !hasNetwork()) {
            createLocalNote(workspace, type, folderId, defaultHeading, content)
            return
        }
        viewModelScope.launch {
            try {
                val id = client.createNote(defaultHeading, content, "", folderId, workspace, type)
                val stamp = DiaryDates.nowServerStamp()
                val folderName = _state.value.folders.firstOrNull { it.id == folderId }?.name
                val created = Note(
                    id = id,
                    heading = defaultHeading,
                    workspace = workspace,
                    type = type,
                    folder = folderName,
                    folderId = folderId,
                    created = stamp,
                    updated = stamp,
                    content = content,
                )
                cache.saveNote(created)
                val summary = NoteSummary(
                    id = id,
                    heading = defaultHeading,
                    type = type,
                    folder = folderName,
                    folderId = folderId,
                    workspace = workspace,
                    updated = stamp,
                    created = stamp,
                )
                withContext(Dispatchers.IO) {
                    cache.saveNoteList(
                        workspace,
                        _state.value.notes.filterNot { it.id == id } + summary,
                    )
                }
                _state.update { state ->
                    state.copy(
                        notes = mergeLocalNotes(
                            workspace,
                            state.notes.filterNot { it.id == id } + summary,
                        ),
                        loading = false,
                        listError = null,
                    )
                }
                openNote(id)
                // Refresh the list in the background; the note is already open.
                runCatching {
                    val notes = client.allNotes(workspace)
                    withContext(Dispatchers.IO) { cache.saveNoteList(workspace, notes) }
                    _state.update { state -> state.copy(notes = mergeLocalNotes(workspace, notes)) }
                }
            } catch (e: ApiException) {
                if (e.statusCode == 0) {
                    markOffline()
                    createLocalNote(workspace, type, folderId, defaultHeading, content)
                } else {
                    _state.update { it.copy(loading = false, listError = e.message) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, listError = e.message) }
            }
        }
    }

    private fun createLocalNote(
        workspace: String,
        type: String,
        folderId: Int?,
        heading: String,
        content: String,
    ) {
        if (type == "tasklist") {
            val message = "Список задач нельзя создать без связи: задачи хранятся на сервере."
            _state.update {
                it.copy(
                    loading = false,
                    listError = message,
                )
            }
            showToast(message)
            return
        }
        var id = -((System.currentTimeMillis() % 2_000_000_000L).toInt()) - 1
        while (cache.loadNote(id) != null || cache.loadDraft(id) != null) {
            id -= 1
        }
        val stamp = DiaryDates.nowServerStamp()
        val folderName = _state.value.folders.firstOrNull { it.id == folderId }?.name
        val note = Note(
            id = id,
            heading = heading,
            workspace = workspace,
            type = type,
            folder = folderName,
            folderId = folderId,
            created = stamp,
            updated = stamp,
            content = content,
        )
        cache.saveNote(note)
        cache.saveDraft(
            noteId = id,
            heading = heading,
            content = content,
            tags = "",
            folderId = folderId,
            version = null,
            workspace = workspace,
            type = type,
            isNew = true,
        )
        _state.update { state ->
            val summary = NoteSummary(
                id = id,
                heading = heading,
                type = type,
                folder = folderName,
                folderId = folderId,
                workspace = workspace,
                updated = stamp,
                created = stamp,
            )
            state.copy(
                notes = mergeLocalNotes(workspace, state.notes + summary),
                loading = false,
                listError = null,
            )
        }
        openNote(id)
    }

    fun setSortMode(mode: String) {
        val normalized = com.poznote.mobile.util.NoteListSort.normalizeSort(mode)
        if (store.noteSort == normalized && _state.value.sortMode == normalized) return
        store.noteSort = normalized
        _state.update { it.copy(sortMode = normalized) }
        refresh()
    }

    fun createWorkspace(name: String, tags: String, color: String?, onDone: (Boolean) -> Unit = {}) {
        val clean = name.trim()
        if (clean.isBlank()) {
            onDone(false)
            return
        }
        if (_state.value.localMode) {
            val created = localStore.createWorkspace(clean, tags, color)
            if (created == null) {
                _state.update { it.copy(listError = "Не удалось создать пространство") }
                onDone(false)
                return
            }
            rememberWorkspace(created.name)
            _state.update {
                it.copy(
                    workspaces = localStore.workspaces(),
                    workspace = created.name,
                    searchResults = null,
                    searchQuery = "",
                    listError = null,
                )
            }
            loadLocalWorkspace(created.name)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val created = client.createWorkspace(clean, tags, color)
                val workspaces = client.workspaces()
                cache.saveWorkspaces(workspaces)
                rememberWorkspace(created)
                _state.update { it.copy(workspaces = workspaces, workspace = created, searchResults = null, searchQuery = "") }
                loadWorkspace(created, initial = false)
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun updateWorkspace(
        oldName: String,
        newName: String?,
        tags: String?,
        color: String?,
        clearColor: Boolean = false,
        onDone: (Boolean) -> Unit = {},
    ) {
        if (_state.value.localMode) {
            val updated = localStore.updateWorkspace(oldName, newName, tags, color, clearColor)
            if (updated == null) {
                _state.update { it.copy(listError = "Не удалось изменить пространство") }
                onDone(false)
                return
            }
            val selected = if (_state.value.workspace == oldName) updated.name else _state.value.workspace
            if (selected != null) rememberWorkspace(selected)
            _state.update { it.copy(workspaces = localStore.workspaces(), workspace = selected, listError = null) }
            if (selected != null) loadLocalWorkspace(selected)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val updated = client.updateWorkspace(oldName, newName, tags, color, clearColor)
                val workspaces = client.workspaces()
                cache.saveWorkspaces(workspaces)
                val selected = if (_state.value.workspace == oldName) updated else _state.value.workspace
                if (selected != null) rememberWorkspace(selected)
                _state.update { it.copy(workspaces = workspaces, workspace = selected) }
                if (selected != null) loadWorkspace(selected, initial = false)
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun deleteWorkspace(name: String, onDone: (Boolean) -> Unit = {}) {
        if (_state.value.localMode) {
            localStore.deleteWorkspace(name)
            val workspaces = localStore.workspaces()
            val next = workspaces.firstOrNull()?.name
            if (next != null) {
                rememberWorkspace(next)
                _state.update { it.copy(workspaces = workspaces, workspace = next, listError = null) }
                loadLocalWorkspace(next)
            } else {
                _state.update { it.copy(workspaces = workspaces, workspace = null, folders = emptyList(), notes = emptyList(), tags = emptyList()) }
            }
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                client.deleteWorkspace(name)
                val workspaces = client.workspaces()
                cache.saveWorkspaces(workspaces)
                val next = workspaces.firstOrNull()?.name
                if (next != null) {
                    rememberWorkspace(next)
                    _state.update { it.copy(workspaces = workspaces, workspace = next) }
                    loadWorkspace(next, initial = false)
                } else {
                    _state.update { it.copy(workspaces = workspaces, workspace = null) }
                }
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun renameFolder(folder: Folder, name: String, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            localStore.renameFolder(workspace, folder.id, name)
            loadLocalWorkspace(workspace)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                client.renameFolder(folder.id, name.trim())
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun createSubfolder(parent: Folder, name: String, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace ?: return
        if (_state.value.localMode) {
            val folder = localStore.createFolder(workspace, name, parent.id)
            if (folder == null) {
                showToast("Введите название папки")
                onDone(false)
            } else {
                loadLocalWorkspace(workspace)
                onDone(true)
            }
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                client.createFolder(name.trim(), workspace, parentId = parent.id)
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun moveFolderFiles(folder: Folder, targetFolderId: Int, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            localStore.moveFolderFiles(workspace, folder.id, targetFolderId)
            loadLocalWorkspace(workspace)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                api?.moveFolderFiles(folder.id, targetFolderId, _state.value.workspace)
                    ?: throw ApiException(400, "Нет подключения")
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun duplicateFolder(folder: Folder, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace ?: return
        if (_state.value.localMode) {
            val copy = localStore.duplicateFolder(workspace, folder.id)
            loadLocalWorkspace(workspace)
            onDone(copy != null)
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                client.duplicateFolder(folder.id, workspace)
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun moveFolder(folder: Folder, parentId: Int?, targetWorkspace: String?, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            localStore.moveFolder(workspace, folder.id, parentId, targetWorkspace)
            if (targetWorkspace != null && targetWorkspace != workspace) {
                _state.update { it.copy(workspaces = localStore.workspaces()) }
            }
            loadLocalWorkspace(workspace)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                client.moveFolder(folder.id, parentId, targetWorkspace)
                val current = _state.value.workspace
                if (current != null && targetWorkspace == null) {
                    loadWorkspace(current, initial = false)
                } else {
                    val workspaces = client.workspaces()
                    cache.saveWorkspaces(workspaces)
                    _state.update { it.copy(workspaces = workspaces) }
                    if (current != null) loadWorkspace(current, initial = false)
                }
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun setFolderColor(folder: Folder, color: String?, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            localStore.updateFolderColor(workspace, folder.id, color)
            loadLocalWorkspace(workspace)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                api?.setFolderColor(folder.id, color) ?: throw ApiException(400, "Нет подключения")
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun setFolderPinned(folder: Folder, pinned: Boolean) {
        val next = _state.value.pinnedFolders.toMutableSet()
        if (pinned) next.add(folder.id) else next.remove(folder.id)
        store.pinnedFolders = next
        _state.update { it.copy(pinnedFolders = next) }
        if (_state.value.localMode) return
        viewModelScope.launch {
            try {
                api?.setFolderPinned(folder.id, pinned) ?: throw ApiException(400, "Нет подключения")
                refresh()
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun setFolderFavorite(folder: Folder, favorite: Boolean) {
        val next = _state.value.favoriteFolders.toMutableSet()
        if (favorite) next.add(folder.id) else next.remove(folder.id)
        store.favoriteFolders = next
        _state.update { it.copy(favoriteFolders = next) }
        if (_state.value.localMode) return
        viewModelScope.launch {
            try {
                api?.setFolderFavorite(folder.id, favorite) ?: throw ApiException(400, "Нет подключения")
                refresh()
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun setFolderIcon(folder: Folder, icon: String?, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            localStore.updateFolderIcon(workspace, folder.id, icon)
            loadLocalWorkspace(workspace)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                api?.setFolderIcon(folder.id, icon) ?: throw ApiException(400, "Нет подключения")
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun moveFolderInOrder(folder: Folder, up: Boolean, onDone: (Boolean) -> Unit = {}) {
        val siblings = _state.value.folders.filter { it.parentId == folder.parentId }
        val index = siblings.indexOfFirst { it.id == folder.id }
        val target = siblings.getOrNull(if (up) index - 1 else index + 1) ?: run {
            onDone(false)
            return
        }
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            localStore.reorderFolder(workspace, folder.id, target.id, if (up) "before" else "after")
            loadLocalWorkspace(workspace)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                api?.reorderFolder(
                    folderId = folder.id,
                    targetFolderId = target.id,
                    position = if (up) "before" else "after",
                    workspace = _state.value.workspace,
                ) ?: throw ApiException(400, "Нет подключения")
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun setFolderTreeState(folderId: Int, open: Boolean) {
        viewModelScope.launch {
            runCatching { api?.setFolderTreeState(mapOf(folderId to open)) }
        }
    }

    fun setFolderOffline(folder: Folder, offline: Boolean, onDone: (Boolean) -> Unit = {}) {
        if (_state.value.localMode) {
            showToast("В локальном режиме все данные уже на устройстве")
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                api?.setFolderOffline(folder.id, offline) ?: throw ApiException(400, "Нет подключения")
                val next = _state.value.offlineFolderIds.toMutableSet()
                if (offline) next.add(folder.id) else next.remove(folder.id)
                _state.update { it.copy(offlineFolderIds = next) }
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun setNoteFavorite(note: NoteSummary, favorite: Boolean) {
        if (note.isFavorite == favorite) return
        if (_state.value.localMode) {
            localStore.setFavorite(note.id, favorite)
            note.workspace?.let { loadLocalWorkspace(it) }
            return
        }
        viewModelScope.launch {
            try {
                val result = api?.toggleFavorite(note.id) ?: throw ApiException(400, "Нет подключения")
                val value = if (result) 1 else 0
                _state.update { state ->
                    state.copy(
                        selectedNote = state.selectedNote?.takeIf { it.id == note.id }?.copy(favorite = value),
                        notes = state.notes.map { if (it.id == note.id) it.copy(favorite = value) else it },
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun setNoteTags(noteId: Int, tags: String, onDone: (Boolean) -> Unit = {}) {
        val clean = tags.trim()
        if (_state.value.localMode) {
            localStore.updateNoteTags(noteId, clean)
            _state.update { state ->
                state.copy(
                    selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.copy(tags = clean),
                    notes = state.notes.map { if (it.id == noteId) it.copy(tags = clean) else it },
                )
            }
            _state.value.workspace?.let { loadLocalWorkspace(it) }
            onDone(true)
            return
        }
        if (noteId < 0) {
            cache.loadDraft(noteId)?.let { draft ->
                cache.saveDraft(draft.copy(tags = clean, savedAt = System.currentTimeMillis()))
            }
            _state.update { state ->
                state.copy(
                    selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.copy(tags = clean),
                    notes = state.notes.map { if (it.id == noteId) it.copy(tags = clean) else it },
                )
            }
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val result = client.updateNote(
                    id = noteId,
                    heading = null,
                    content = null,
                    tags = clean,
                    folderId = null,
                    workspace = _state.value.workspace,
                    ifVersion = null,
                )
                _state.update { state ->
                    state.copy(
                        selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.let { current ->
                            current.copy(
                                tags = clean,
                                version = result.effectiveVersion ?: current.version,
                                updated = result.effectiveUpdated ?: current.updated,
                            )
                        } ?: state.selectedNote,
                        notes = state.notes.map {
                            if (it.id == noteId) it.copy(tags = clean, updated = result.effectiveUpdated ?: it.updated) else it
                        },
                        saveError = null,
                    )
                }
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun renameNote(noteId: Int, heading: String, onDone: (Boolean) -> Unit = {}) {
        val clean = heading.trim().ifBlank { "Без названия" }
        if (_state.value.localMode) {
            val unique = localStore.updateNoteHeading(noteId, clean) ?: clean
            _state.update { state ->
                state.copy(
                    selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.copy(heading = unique),
                    notes = state.notes.map { if (it.id == noteId) it.copy(heading = unique) else it },
                )
            }
            _state.value.workspace?.let { loadLocalWorkspace(it) }
            onDone(true)
            return
        }
        if (noteId < 0) {
            cache.loadDraft(noteId)?.let { draft ->
                cache.saveDraft(draft.copy(heading = clean, savedAt = System.currentTimeMillis()))
            }
            cache.loadNote(noteId)?.let { cached ->
                cache.saveNote(cached.copy(heading = clean))
            }
            _state.update { state ->
                state.copy(
                    selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.copy(heading = clean),
                    notes = state.notes.map { if (it.id == noteId) it.copy(heading = clean) else it },
                )
            }
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val result = client.updateNote(
                    id = noteId,
                    heading = clean,
                    content = null,
                    tags = null,
                    folderId = null,
                    workspace = _state.value.workspace,
                    ifVersion = null,
                )
                _state.update { state ->
                    state.copy(
                        selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.let { current ->
                            current.copy(
                                heading = clean,
                                version = result.effectiveVersion ?: current.version,
                                updated = result.effectiveUpdated ?: current.updated,
                            )
                        } ?: state.selectedNote,
                        notes = state.notes.map {
                            if (it.id == noteId) it.copy(heading = clean, updated = result.effectiveUpdated ?: it.updated) else it
                        },
                        saveError = null,
                    )
                }
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun toggleSpeedDial(note: NoteSummary) {
        val enabled = note.tagList.none { it.equals(SPEED_DIAL_TAG, ignoreCase = true) }
        setSpeedDialTag(note.id, note.tags, enabled)
    }

    fun copyNoteText(note: NoteSummary, onResult: (String?) -> Unit) {
        if (_state.value.localMode) {
            val content = localStore.note(note.id)?.content
            onResult(content?.let { clipboardText(note, it) })
            return
        }
        viewModelScope.launch {
            val content = runCatching { api?.note(note.id)?.content }.getOrNull()
                ?: cache.loadNote(note.id)?.content
            onResult(content?.let { clipboardText(note, it) })
        }
    }

    private fun clipboardText(note: NoteSummary, content: String): String =
        if (note.type == "note") {
            runCatching { Html.fromHtml(content, Html.FROM_HTML_MODE_LEGACY).toString() }.getOrDefault(content).trim()
        } else {
            content
        }

    fun setNoteOffline(noteId: Int, offline: Boolean, onDone: (Boolean) -> Unit = {}) {
        if (_state.value.localMode) {
            showToast("В локальном режиме все данные уже на устройстве")
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                api?.setNoteOffline(noteId, offline) ?: throw ApiException(400, "Нет подключения")
                val next = _state.value.offlineNoteIds.toMutableSet()
                if (offline) next.add(noteId) else next.remove(noteId)
                _state.update { it.copy(offlineNoteIds = next) }
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun loadFolderShare(folderId: Int) {
        if (_state.value.localMode) {
            _state.update {
                it.copy(
                    folderShare = null,
                    folderShareLoading = false,
                    folderShareError = "Публичные ссылки доступны только при работе с сервером Poznote.",
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(folderShare = null, folderShareLoading = true, folderShareError = null) }
            try {
                val share = api?.folderShare(folderId)
                _state.update { it.copy(folderShare = share, folderShareLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        folderShareLoading = false,
                        folderShareError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun createFolderShare(folderId: Int, theme: String, indexable: Boolean, password: String, customToken: String? = null) {
        viewModelScope.launch {
            _state.update { it.copy(folderShareSaving = true, folderShareError = null) }
            try {
                api?.createFolderShare(folderId, theme, indexable, password, customToken)
                val share = api?.folderShare(folderId)
                _state.update { it.copy(folderShare = share, folderShareSaving = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        folderShareSaving = false,
                        folderShareError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun updateFolderShare(
        folderId: Int,
        indexable: Boolean? = null,
        password: String? = null,
        customToken: String? = null,
    ) {
        viewModelScope.launch {
            _state.update { it.copy(folderShareSaving = true, folderShareError = null) }
            try {
                api?.updateFolderShare(folderId, indexable, password, customToken)
                val share = api?.folderShare(folderId)
                _state.update { it.copy(folderShare = share, folderShareSaving = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        folderShareSaving = false,
                        folderShareError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun revokeFolderShare(folderId: Int) {
        viewModelScope.launch {
            _state.update { it.copy(folderShareSaving = true, folderShareError = null) }
            try {
                api?.revokeFolderShare(folderId)
                val share = api?.folderShare(folderId)
                _state.update { it.copy(folderShare = share, folderShareSaving = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        folderShareSaving = false,
                        folderShareError = (e as? ApiException)?.message ?: e.message,
                    )
                }
            }
        }
    }

    fun clearFolderShare() {
        _state.update {
            it.copy(
                folderShare = null,
                folderShareError = null,
                folderShareLoading = false,
                folderShareSaving = false,
            )
        }
    }

    fun archiveFolder(folder: Folder, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            val ids = diaryFolderIds(folder.id, _state.value.folders)
            _state.value.notes.filter { it.folderId != null && it.folderId in ids }.forEach {
                localStore.setArchived(it.id, true)
            }
            loadLocalWorkspace(workspace)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                client.archiveFolder(folder.id)
                val workspaces = client.workspaces()
                cache.saveWorkspaces(workspaces)
                _state.update { it.copy(workspaces = workspaces) }
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun emptyFolder(folder: Folder, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            val ids = diaryFolderIds(folder.id, _state.value.folders)
            localStore.notes(workspace).filter { it.folderId != null && it.folderId in ids }
                .forEach { localStore.deleteNotePermanently(it.id) }
            loadLocalWorkspace(workspace)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                api?.emptyFolder(folder.id) ?: throw ApiException(400, "Нет подключения")
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun deleteFolder(folder: Folder, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            localStore.deleteFolder(workspace, folder.id)
            loadLocalWorkspace(workspace)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                api?.deleteFolder(folder.id) ?: throw ApiException(400, "Нет подключения")
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun renameTag(tag: String, newName: String, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            localStore.renameTag(workspace, tag, newName)
            loadLocalWorkspace(workspace)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                api?.renameTag(tag, newName.trim(), workspace) ?: throw ApiException(400, "Нет подключения")
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun deleteTag(tag: String, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace
        if (_state.value.localMode && workspace != null) {
            localStore.deleteTag(workspace, tag)
            loadLocalWorkspace(workspace)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                api?.deleteTag(tag, workspace) ?: throw ApiException(400, "Нет подключения")
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun setTagColor(tag: String, color: String?) {
        val next = _state.value.tagColors.toMutableMap()
        val key = tag.lowercase()
        if (color.isNullOrBlank()) next.remove(key) else next[key] = color
        if (_state.value.localMode) {
            cache.saveTagColors(next)
            _state.update { it.copy(tagColors = next) }
            return
        }
        viewModelScope.launch {
            try {
                api?.saveTagColors(next) ?: throw ApiException(400, "Нет подключения")
                _state.update { it.copy(tagColors = next) }
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun setNotePinned(noteId: Int, pinned: Boolean) {
        if (_state.value.localMode) {
            localStore.setPinned(noteId, pinned)
            val p = if (pinned) 1 else 0
            _state.update { state ->
                state.copy(
                    selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.copy(pinned = p),
                    notes = state.notes.map { if (it.id == noteId) it.copy(pinned = p) else it },
                )
            }
            _state.value.workspace?.let { loadLocalWorkspace(it) }
            return
        }
        viewModelScope.launch {
            try {
                api?.setNotePinned(noteId, pinned) ?: throw ApiException(400, "Нет подключения")
                _state.update { state ->
                    val p = if (pinned) 1 else 0
                    state.copy(
                        selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.copy(pinned = p),
                        notes = state.notes.map { if (it.id == noteId) it.copy(pinned = p) else it },
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    private fun localMarkdownToHtml(markdown: String): String {
        if (markdown.isBlank()) return ""
        val escaped = markdown
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        return escaped
            .split(Regex("""\n{2,}"""))
            .joinToString("") { paragraph -> "<p>" + paragraph.replace("\n", "<br>") + "</p>" }
    }

    fun convertNote(note: Note, target: String, onDone: (Boolean) -> Unit = {}) {
        if (!_state.value.localMode) {
            if (!_state.value.serverFeatures.noteConversion) {
                _state.update { it.copy(saveError = I18n.translate("Конвертация заметок недоступна на этом сервере.")) }
                onDone(false)
                return
            }
            if (target == "note" && !_state.value.serverFeatures.richTextNotes) {
                _state.update { it.copy(saveError = I18n.translate("Сервер 7.0 работает только с Markdown.")) }
                onDone(false)
                return
            }
        }
        if (_state.value.localMode) {
            val convertedContent = when {
                target == "markdown" && note.type == "note" ->
                    runCatching { Html.fromHtml(note.content, Html.FROM_HTML_MODE_LEGACY).toString() }
                        .getOrDefault(note.content)
                        .trim()
                target == "note" && note.type == "markdown" -> localMarkdownToHtml(note.content)
                else -> null
            }
            if (convertedContent != null) {
                localStore.updateNoteContent(note.id, convertedContent)
            }
            localStore.updateNoteType(note.id, target)
            val updated = localStore.note(note.id)
            if (updated != null) {
                _state.update { state ->
                    state.copy(
                        selectedNote = state.selectedNote?.takeIf { it.id == note.id }?.let { updated },
                        notes = state.notes.map {
                            if (it.id == note.id) it.copy(type = updated.type, heading = updated.heading) else it
                        },
                        noteReloadKey = state.noteReloadKey + 1,
                    )
                }
                updated.workspace?.let { loadLocalWorkspace(it) }
                onDone(true)
            } else {
                onDone(false)
            }
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val converted = client.convertNote(note.id, target)
                cache.saveNote(converted)
                _state.update { state ->
                    state.copy(
                        selectedNote = state.selectedNote?.takeIf { it.id == note.id }?.let { converted },
                        notes = state.notes.map {
                            if (it.id == note.id) it.copy(type = converted.type, heading = converted.heading, tags = converted.tags) else it
                        },
                        noteReloadKey = state.noteReloadKey + 1,
                    )
                }
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun moveNoteInOrder(note: NoteSummary, up: Boolean, onDone: (Boolean) -> Unit = {}) {
        val siblings = _state.value.notes.filter { it.folderId == note.folderId }
        val index = siblings.indexOfFirst { it.id == note.id }
        val target = siblings.getOrNull(if (up) index - 1 else index + 1) ?: run {
            onDone(false)
            return
        }
        if (_state.value.localMode) {
            localStore.reorderNote(note.id, target.id, if (up) "before" else "after")
            store.noteSort = "manual"
            _state.update { it.copy(sortMode = "manual") }
            _state.value.workspace?.let { loadLocalWorkspace(it) }
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                client.reorderNote(
                    noteId = note.id,
                    targetNoteId = target.id,
                    position = if (up) "before" else "after",
                    workspace = _state.value.workspace,
                )
                store.noteSort = "manual"
                _state.update { it.copy(sortMode = "manual") }
                refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    private fun isTemplateName(name: String): Boolean =
        SearchText.fold(name.trim()) in setOf(
            "templates", "шаблоны", "modeles", "vorlagen", "plantillas",
            "modelos", "plantilles", "sjablonen", "テンプレート", "템플릿", "模板",
        )

    fun openTemplates() {
        val workspace = _state.value.workspace.orEmpty()
        if (_state.value.localMode) {
            val templateFolderIds = _state.value.folders
                .filter { isTemplateName(it.name) }
                .map { it.id }
                .toSet()
            _state.update { it.copy(templatesOpen = true, templatesLoading = true, templatesError = null) }
            viewModelScope.launch {
                val templates = withContext(Dispatchers.IO) {
                    val fromFolders = localStore.notes(workspace)
                        .filter { it.folderId in templateFolderIds }
                    val fromWorkspaces = localStore.workspaces()
                        .map { it.name }
                        .filter { isTemplateName(it) }
                        .flatMap { localStore.notes(it) }
                    (fromFolders + fromWorkspaces)
                        .distinctBy { it.id }
                        .sortedByDescending { it.updated ?: "" }
                }
                _state.update {
                    it.copy(
                        templatesOpen = true,
                        templatesLoading = false,
                        templates = templates,
                        templatesError = if (templates.isEmpty()) {
                            "Создайте папку или пространство Templates и добавьте в них заметки-шаблоны."
                        } else {
                            null
                        },
                    )
                }
            }
            return
        }
        val cached = cache.loadTemplateList(workspace)
        val hasCachedList = cache.hasTemplateList(workspace)
        if (_state.value.offline || !hasNetwork()) {
            _state.update {
                it.copy(
                    templatesOpen = true,
                    templatesLoading = false,
                    templates = cached,
                    templatesError = if (cached.isEmpty() && !hasCachedList) {
                        "Шаблоны ещё не загружены для офлайн-режима."
                    } else {
                        null
                    },
                )
            }
            return
        }
        _state.update {
            it.copy(
                templatesOpen = true,
                templatesLoading = true,
                templates = cached,
                templatesError = null,
            )
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val templates = client.templates(workspace)
                cache.saveTemplateList(workspace, templates)
                _state.update { it.copy(templates = templates, templatesLoading = false, templatesError = null) }
                prefetchTemplateNotes(client, templates)
            } catch (e: Exception) {
                if ((e as? ApiException)?.statusCode == 0) {
                    markOffline()
                    val fallback = cache.loadTemplateList(workspace)
                    _state.update {
                        it.copy(
                            templatesLoading = false,
                            templates = fallback,
                            templatesError = if (fallback.isEmpty() && !cache.hasTemplateList(workspace)) {
                                "Шаблоны ещё не загружены для офлайн-режима."
                            } else {
                                null
                            },
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            templatesLoading = false,
                            templatesError = (e as? ApiException)?.message ?: e.message,
                        )
                    }
                }
            }
        }
    }

    private fun prefetchTemplateNotes(client: ApiClient, templates: List<NoteSummary>) {
        if (templates.isEmpty()) return
        viewModelScope.launch {
            for (template in templates) {
                if (client.offline) break
                val note = runCatching { client.note(template.id) }.getOrNull() ?: break
                cache.saveTemplateNote(note)
            }
        }
    }

    fun closeTemplates() {
        _state.update { it.copy(templatesOpen = false, templatesLoading = false, templatesError = null) }
    }

    fun createFromTemplate(template: NoteSummary, folderId: Int?, onDone: (Boolean) -> Unit = {}) {
        val workspace = _state.value.workspace ?: return
        if (_state.value.localMode) {
            val source = localStore.note(template.id)
            if (source == null) {
                _state.update { it.copy(templatesError = "Шаблон не найден") }
                onDone(false)
                return
            }
            val created = localStore.createNote(
                workspace = workspace,
                type = source.type,
                folderId = folderId,
                heading = source.heading.ifBlank { template.heading },
                content = source.content,
            )
            localStore.updateNoteTags(created.id, source.tags)
            loadLocalWorkspace(workspace)
            openNote(created.id)
            _state.update { it.copy(templatesOpen = false, templatesError = null) }
            onDone(true)
            return
        }
        val cachedSource = cache.loadTemplateNote(template.id)
        if (_state.value.offline || !hasNetwork()) {
            if (cachedSource == null) {
                _state.update { it.copy(templatesError = "Этот шаблон не сохранён для офлайн-режима.") }
                onDone(false)
            } else {
                createLocalFromTemplate(workspace, template, cachedSource, folderId, onDone)
            }
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val source = client.note(template.id)
                cache.saveTemplateNote(source)
                createServerFromTemplate(client, workspace, template, source, folderId, onDone)
            } catch (e: Exception) {
                if ((e as? ApiException)?.statusCode == 0) {
                    markOffline()
                    val fallback = cachedSource ?: cache.loadTemplateNote(template.id)
                    if (fallback != null) {
                        createLocalFromTemplate(workspace, template, fallback, folderId, onDone)
                    } else {
                        _state.update { it.copy(templatesError = "Этот шаблон не сохранён для офлайн-режима.") }
                        onDone(false)
                    }
                } else {
                    _state.update { it.copy(templatesError = (e as? ApiException)?.message ?: e.message) }
                    onDone(false)
                }
            }
        }
    }

    private suspend fun createServerFromTemplate(
        client: ApiClient,
        workspace: String,
        template: NoteSummary,
        source: Note,
        folderId: Int?,
        onDone: (Boolean) -> Unit,
    ) {
        val type = effectiveNoteType(if (source.type == "markdown") "markdown" else "note")
        val heading = source.heading.ifBlank { template.heading }
        val id = client.createNote(
            heading = heading,
            content = source.content,
            tags = "",
            folderId = folderId,
            workspace = workspace,
            type = type,
        )
        val stamp = DiaryDates.nowServerStamp()
        val folderName = _state.value.folders.firstOrNull { it.id == folderId }?.name
        val created = Note(
            id = id,
            heading = heading,
            workspace = workspace,
            type = type,
            folder = folderName,
            folderId = folderId,
            created = stamp,
            updated = stamp,
            content = source.content,
        )
        cache.saveNote(created)
        _state.update { state ->
            val summary = NoteSummary(
                id = id,
                heading = heading,
                type = type,
                folder = folderName,
                folderId = folderId,
                workspace = workspace,
                updated = stamp,
                created = stamp,
            )
            state.copy(
                notes = mergeLocalNotes(workspace, state.notes + summary),
                templatesOpen = false,
                templatesError = null,
            )
        }
        openNote(id)
        onDone(true)
    }

    private fun createLocalFromTemplate(
        workspace: String,
        template: NoteSummary,
        source: Note,
        folderId: Int?,
        onDone: (Boolean) -> Unit,
    ) {
        val type = effectiveNoteType(if (source.type == "markdown") "markdown" else "note")
        val heading = source.heading.ifBlank { template.heading }
        _state.update { it.copy(templatesOpen = false, templatesError = null) }
        createLocalNote(workspace, type, folderId, heading, source.content)
        onDone(true)
    }

    fun loadArchive() {
        if (_state.value.localMode) {
            val workspace = _state.value.workspace
            _state.update { it.copy(archiveLoading = true, archiveError = null) }
            viewModelScope.launch {
                val notes = withContext(Dispatchers.IO) {
                    workspace?.let { localStore.archiveNotes(it) }.orEmpty()
                }
                _state.update {
                    it.copy(
                        archiveNotes = notes,
                        archiveLoading = false,
                        archiveError = null,
                    )
                }
            }
            return
        }
        val cached = cache.loadNoteList("Archives")
        if (_state.value.offline || !hasNetwork()) {
            _state.update {
                it.copy(
                    archiveNotes = cached,
                    archiveLoading = false,
                    archiveError = null,
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(archiveLoading = true, archiveError = null) }
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                val notes = client.allNotes("Archives", "updated_desc")
                cache.saveNoteList("Archives", notes)
                _state.update { it.copy(archiveNotes = notes, archiveLoading = false, archiveError = null) }
            } catch (e: Exception) {
                if ((e as? ApiException)?.statusCode == 0) markOffline()
                if (e is ApiException && e.statusCode == 404) {
                    _state.update { it.copy(archiveNotes = emptyList(), archiveLoading = false, archiveError = null) }
                } else {
                    _state.update {
                        it.copy(
                            archiveNotes = cached,
                            archiveLoading = false,
                            archiveError = (e as? ApiException)?.message ?: e.message,
                        )
                    }
                }
            }
        }
    }

    fun restoreFromArchive(note: NoteSummary, targetWorkspace: String, onDone: (Boolean) -> Unit = {}) {
        if (_state.value.localMode) {
            localStore.restoreArchived(note.id, targetWorkspace)
            loadArchive()
            if (_state.value.workspace == targetWorkspace) loadLocalWorkspace(targetWorkspace)
            onDone(true)
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                client.updateNote(
                    id = note.id,
                    heading = null,
                    content = null,
                    tags = null,
                    folderId = null,
                    workspace = targetWorkspace,
                    ifVersion = null,
                )
                loadArchive()
                if (_state.value.workspace == targetWorkspace) refresh()
                onDone(true)
            } catch (e: Exception) {
                _state.update { it.copy(archiveError = (e as? ApiException)?.message ?: e.message) }
                onDone(false)
            }
        }
    }

    fun setKanbanCompleted(note: NoteSummary, completed: Boolean) {
        if (_state.value.localMode) {
            val next = _state.value.kanbanCompleted.toMutableMap()
            if (completed) next[note.id] = true else next.remove(note.id)
            store.kanbanCompleted = next.keys
            _state.update { state ->
                state.copy(
                    kanbanCompleted = next,
                    notes = state.notes.map {
                        if (it.id == note.id) it.copy(kanbanCompleted = completed) else it
                    },
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                api?.setKanbanCompleted(note.id, completed) ?: throw ApiException(400, "Нет подключения")
                val next = _state.value.kanbanCompleted.toMutableMap()
                if (completed) next[note.id] = true else next.remove(note.id)
                store.kanbanCompleted = next.keys
                _state.update { state ->
                    state.copy(
                        kanbanCompleted = next,
                        notes = state.notes.map {
                            if (it.id == note.id) it.copy(kanbanCompleted = completed) else it
                        },
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun kanbanMoveNote(noteId: Int, targetFolderId: Int, targetNoteId: Int?, position: String) {
        val note = _state.value.notes.firstOrNull { it.id == noteId } ?: return
        if (_state.value.localMode) {
            localStore.moveNote(noteId, targetFolderId)
            if (targetNoteId != null && targetNoteId != noteId) {
                localStore.reorderNote(noteId, targetNoteId, position)
            }
            _state.value.workspace?.let { loadLocalWorkspace(it) }
            return
        }
        if (noteId < 0) {
            moveNote(noteId, targetFolderId)
            return
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(400, "Нет подключения")
                if (targetNoteId != null && targetNoteId != noteId) {
                    if (note.folderId != targetFolderId) {
                        client.moveNote(noteId, targetFolderId)
                    }
                    client.reorderNote(
                        noteId = noteId,
                        targetNoteId = targetNoteId,
                        position = position,
                        workspace = _state.value.workspace,
                        scope = "kanban",
                    )
                } else if (note.folderId != targetFolderId) {
                    client.moveNote(noteId, targetFolderId)
                }
                refresh()
            } catch (e: Exception) {
                _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun duplicateNote(id: Int) {
        if (blockSharedReadOnly()) return
        if (_state.value.localMode) {
            val source = localStore.note(id) ?: return
            val workspace = source.workspace ?: _state.value.workspace ?: return
            val copy = localStore.createNote(
                workspace = workspace,
                type = source.type,
                folderId = source.folderId,
                heading = "${source.heading} ${I18n.translate("(копия)")}",
                content = source.content,
            )
            loadLocalWorkspace(workspace)
            openNote(copy.id)
            return
        }
        viewModelScope.launch {
            try {
                val newId = api?.duplicateNote(id) ?: return@launch
                refresh()
                openNote(newId)
            } catch (e: Exception) {
                _state.update { it.copy(listError = e.message) }
            }
        }
    }

    fun deleteNote(id: Int, permanent: Boolean = false) {
        if (blockSharedReadOnly()) return
        runCatching {
            ReminderScheduler.cancel(
                getApplication(),
                id,
                if (_state.value.localMode) ReminderScheduler.LOCAL_SCOPE else ReminderScheduler.SERVER_SCOPE,
            )
        }
        if (_state.value.localMode) {
            if (permanent) localStore.deleteNotePermanently(id) else localStore.setTrashed(id, true)
            if (_state.value.selectedNote?.id == id) closeNote()
            _state.value.workspace?.let { loadLocalWorkspace(it) }
            return
        }
        if (id < 0) {
            cache.clearDraft(id)
            cache.clearNote(id)
            if (_state.value.selectedNote?.id == id) closeNote()
            _state.update { state ->
                state.copy(notes = state.notes.filterNot { it.id == id })
            }
            loadDrafts()
            return
        }
        viewModelScope.launch {
            try {
                api?.deleteNote(id, permanent)
                if (_state.value.selectedNote?.id == id) closeNote()
                _state.update { state ->
                    state.copy(notes = state.notes.filterNot { it.id == id })
                }
                refresh()
            } catch (e: Exception) {
                _state.update { it.copy(listError = e.message) }
            }
        }
    }

    fun toggleFavorite(note: Note) {
        if (_state.value.localMode) {
            localStore.setFavorite(note.id, !note.isFavorite)
            note.workspace?.let { loadLocalWorkspace(it) }
            return
        }
        viewModelScope.launch {
            try {
                api?.toggleFavorite(note.id)
                val newFavorite = if (note.isFavorite) 0 else 1
                _state.update { state ->
                    state.copy(
                        selectedNote = state.selectedNote?.takeIf { it.id == note.id }?.copy(favorite = newFavorite),
                        notes = state.notes.map { if (it.id == note.id) it.copy(favorite = newFavorite) else it },
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = e.message) }
            }
        }
    }

    fun moveNote(noteId: Int, folderId: Int?) {
        if (_state.value.localMode) {
            localStore.moveNote(noteId, folderId)
            _state.value.workspace?.let { loadLocalWorkspace(it) }
            return
        }
        if (noteId < 0) {
            val draft = cache.loadDraft(noteId) ?: return
            cache.saveDraft(draft.copy(folderId = folderId, savedAt = System.currentTimeMillis()))
            val cached = cache.loadNote(noteId)
            val folderName = _state.value.folders.firstOrNull { it.id == folderId }?.name
            if (cached != null) cache.saveNote(cached.copy(folderId = folderId, folder = folderName))
            _state.update { state ->
                state.copy(
                    selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.copy(folderId = folderId, folder = folderName),
                    notes = state.notes.map {
                        if (it.id == noteId) it.copy(folderId = folderId, folder = folderName) else it
                    },
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                api?.moveNote(noteId, folderId)
                _state.update { state ->
                    state.copy(selectedNote = state.selectedNote?.takeIf { it.id == noteId }?.copy(folderId = folderId))
                }
                refresh()
            } catch (e: Exception) {
                _state.update { it.copy(saveError = e.message) }
            }
        }
    }

    fun setLocked(noteId: Int, locked: Boolean) {
        if (_state.value.localMode) {
            localStore.setLocked(noteId, locked)
            _state.update {
                it.copy(selectedNote = it.selectedNote?.takeIf { n -> n.id == noteId }?.copy(locked = locked))
            }
            return
        }
        viewModelScope.launch {
            try {
                api?.setLocked(noteId, locked)
                _state.update {
                    it.copy(selectedNote = it.selectedNote?.takeIf { n -> n.id == noteId }?.copy(locked = locked))
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = e.message) }
            }
        }
    }

    fun archiveNote(noteId: Int) {
        if (blockSharedReadOnly()) return
        if (_state.value.localMode) {
            localStore.setArchived(noteId, true)
            closeNote()
            _state.value.workspace?.let { loadLocalWorkspace(it) }
            return
        }
        viewModelScope.launch {
            try {
                api?.archiveNote(noteId)
                closeNote()
                refresh()
            } catch (e: Exception) {
                _state.update { it.copy(saveError = e.message) }
            }
        }
    }

    fun createFolder(name: String, parentId: Int? = null, isDiary: Boolean = false) {
        if (blockSharedReadOnly()) return
        val workspace = _state.value.workspace ?: return
        if (_state.value.localMode) {
            val folder = localStore.createFolder(workspace, name, parentId, isDiary)
            if (folder == null) {
                showToast("Введите название папки")
            } else {
                loadLocalWorkspace(workspace)
            }
            return
        }
        if (_state.value.offline || !hasNetwork()) {
            val message = "Папку нельзя создать без связи с сервером."
            _state.update { it.copy(listError = message) }
            showToast(message)
            return
        }
        viewModelScope.launch {
            try {
                api?.createFolder(name, workspace, parentId = parentId, isDiary = isDiary)
                refresh()
            } catch (e: Exception) {
                if ((e as? ApiException)?.statusCode == 0) {
                    markOffline()
                } else {
                    _state.update { it.copy(listError = (e as? ApiException)?.message ?: e.message) }
                }
            }
        }
    }

    fun loadTasks() {
        val workspace = _state.value.workspace
        if (_state.value.localMode) {
            if (workspace == null) {
                _state.update { it.copy(tasks = emptyList()) }
                return
            }
            viewModelScope.launch {
                val mapped = withContext(Dispatchers.IO) {
                    localStore.notesWithTasks(workspace).mapNotNull { note ->
                        val tasks = if (note.type == "tasklist") {
                            parseLocalTasksContent(note.content)
                        } else {
                            ChecklistParser.items(note.type, note.content)
                        }
                        if (tasks.isEmpty()) return@mapNotNull null
                        TaskNote(
                            id = note.id,
                            heading = note.heading,
                            folder = note.folder,
                            folderId = note.folderId,
                            folderPath = note.folder,
                            workspace = note.workspace,
                            updated = note.updated,
                            favorite = note.favorite == 1,
                            type = note.type,
                            tasks = tasks,
                        )
                    }
                }
                _state.update { it.copy(tasks = mapped) }
            }
            return
        }
        val cached = cache.loadTasks(workspace)
        if (_state.value.offline || !hasNetwork()) {
            _state.update { it.copy(tasks = cached) }
            return
        }
        viewModelScope.launch {
            try {
                val response = api?.tasks(workspace)
                val all = response?.all.orEmpty()
                withContext(Dispatchers.IO) { cache.saveTasks(workspace, all) }
                _state.update { it.copy(tasks = all) }
            } catch (e: Exception) {
                if ((e as? ApiException)?.statusCode == 0) markOffline()
                _state.update { it.copy(tasks = cached) }
            }
        }
    }

    fun toggleTask(noteId: Int, task: TaskItem) {
        if (_state.value.localMode) {
            val note = localStore.note(noteId)
            if (note?.type == "tasklist") {
                updateLocalTask(noteId, task.idText) { it.copy(completed = !it.completed) }
            } else {
                val index = task.idText.toIntOrNull()?.let { -it - 1 } ?: return
                if (localStore.toggleChecklistItem(noteId, index)) {
                    _state.value.workspace?.let { loadLocalWorkspace(it) }
                    loadTasks()
                }
            }
            return
        }
        viewModelScope.launch {
            try {
                val updated = api?.updateTask(noteId, task.idText, completed = !task.completed)
                _state.update { state ->
                    state.copy(
                        selectedTasks = state.selectedTasks.map { if (it.idText == task.idText) updated ?: it else it },
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = e.message) }
            }
        }
    }

    fun addTask(noteId: Int, text: String) {
        if (text.isBlank()) return
        if (_state.value.localMode) {
            val tasks = localTasksFor(noteId)
            saveLocalTasks(noteId, tasks + TaskItem(id = nextTaskId(tasks), text = text.trim()))
            return
        }
        viewModelScope.launch {
            try {
                val task = api?.addTask(noteId, text.trim())
                if (task != null) {
                    _state.update { it.copy(selectedTasks = it.selectedTasks + task) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = e.message) }
            }
        }
    }

    fun deleteTask(noteId: Int, task: TaskItem) {
        if (_state.value.localMode) {
            saveLocalTasks(noteId, localTasksFor(noteId).filterNot { it.idText == task.idText })
            return
        }
        viewModelScope.launch {
            try {
                api?.deleteTask(noteId, task.idText)
                _state.update { state ->
                    state.copy(selectedTasks = state.selectedTasks.filterNot { it.idText == task.idText })
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = e.message) }
            }
        }
    }

    fun setTaskPriority(noteId: Int, task: TaskItem, priority: String) {
        if (_state.value.localMode) {
            updateLocalTask(noteId, task.idText) { it.copy(priority = priority) }
            return
        }
        viewModelScope.launch {
            try {
                val updated = api?.updateTask(noteId, task.idText, priority = priority)
                _state.update { state ->
                    state.copy(
                        selectedTasks = state.selectedTasks.map { if (it.idText == task.idText) updated ?: it else it },
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = e.message) }
            }
        }
    }

    fun setTaskText(noteId: Int, task: TaskItem, text: String) {
        if (text.isBlank()) return
        if (_state.value.localMode) {
            updateLocalTask(noteId, task.idText) { it.copy(text = text.trim()) }
            return
        }
        viewModelScope.launch {
            try {
                val updated = api?.updateTask(noteId, task.idText, text = text.trim())
                _state.update { state ->
                    state.copy(
                        selectedTasks = state.selectedTasks.map { if (it.idText == task.idText) updated ?: it else it },
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun setTaskDue(noteId: Int, task: TaskItem, dueAt: String?) {
        if (_state.value.localMode) {
            updateLocalTask(noteId, task.idText) { it.copy(dueAt = dueAt) }
            return
        }
        viewModelScope.launch {
            try {
                val updated = api?.updateTask(
                    noteId,
                    task.idText,
                    dueAt = dueAt,
                    clearDue = dueAt == null,
                )
                _state.update { state ->
                    state.copy(selectedTasks = state.selectedTasks.map { if (it.idText == task.idText) updated ?: it else it })
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun addSubtask(noteId: Int, task: TaskItem, text: String) {
        if (text.isBlank()) return
        if (_state.value.localMode) {
            updateLocalTask(noteId, task.idText) { current ->
                val nextId = (current.subtasks.mapNotNull { it.id?.toLong() }.maxOrNull() ?: 0L) + 1
                current.copy(
                    subtasks = current.subtasks + Subtask(
                        id = java.math.BigDecimal.valueOf(nextId),
                        text = text.trim(),
                    ),
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                val updated = api?.addSubtask(noteId, task.idText, text.trim())
                _state.update { state ->
                    state.copy(selectedTasks = state.selectedTasks.map { if (it.idText == task.idText) updated ?: it else it })
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun toggleSubtask(noteId: Int, task: TaskItem, subtask: Subtask) {
        val subtaskId = subtask.id?.toPlainString() ?: return
        if (_state.value.localMode) {
            updateLocalTask(noteId, task.idText) { current ->
                current.copy(
                    subtasks = current.subtasks.map {
                        if (it.id?.toPlainString() == subtaskId) it.copy(completed = !it.completed) else it
                    },
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                val updated = api?.updateSubtask(noteId, task.idText, subtaskId, completed = !subtask.completed)
                _state.update { state ->
                    state.copy(selectedTasks = state.selectedTasks.map { if (it.idText == task.idText) updated ?: it else it })
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun deleteSubtask(noteId: Int, task: TaskItem, subtask: Subtask) {
        val subtaskId = subtask.id?.toPlainString() ?: return
        if (_state.value.localMode) {
            updateLocalTask(noteId, task.idText) { current ->
                current.copy(subtasks = current.subtasks.filterNot { it.id?.toPlainString() == subtaskId })
            }
            return
        }
        viewModelScope.launch {
            try {
                val updated = api?.deleteSubtask(noteId, task.idText, subtaskId)
                _state.update { state ->
                    state.copy(selectedTasks = state.selectedTasks.map { if (it.idText == task.idText) updated ?: it else it })
                }
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun setTaskReminder(
        noteId: Int,
        task: TaskItem,
        triggerAtMillis: Long,
        title: String,
        recurrence: String? = null,
        emailEnabled: Boolean = false,
    ) {
        if (_state.value.localMode) {
            val iso = DiaryDates.toIsoUtc(triggerAtMillis)
            updateLocalTask(noteId, task.idText) {
                it.copy(dueAt = iso, dueReminder = true, dueRecurrence = recurrence)
            }
            ReminderScheduler.scheduleTask(
                getApplication(),
                noteId = noteId,
                taskId = task.idText,
                title = title.ifBlank { task.text },
                triggerAtMillis = triggerAtMillis,
                recurrence = recurrence,
                scope = ReminderScheduler.LOCAL_SCOPE,
            )
            return
        }
        viewModelScope.launch {
            try {
                val iso = DiaryDates.toIsoUtc(triggerAtMillis)
                api?.setTaskReminder(noteId, task.idText, iso, title, recurrence, emailEnabled)
                    ?: throw ApiException(400, "Нет подключения")
                loadReminders()
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun removeTaskReminder(noteId: Int, task: TaskItem) {
        if (_state.value.localMode) {
            ReminderScheduler.cancelTask(
                getApplication(),
                noteId,
                task.idText,
                ReminderScheduler.LOCAL_SCOPE,
            )
            updateLocalTask(noteId, task.idText) {
                it.copy(dueAt = null, dueReminder = false, dueRecurrence = null)
            }
            return
        }
        viewModelScope.launch {
            try {
                api?.removeTaskReminder(noteId, task.idText)
                loadReminders()
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun loadTrash() {
        val workspace = _state.value.workspace
        if (_state.value.localMode) {
            viewModelScope.launch {
                val trash = withContext(Dispatchers.IO) {
                    workspace?.let { ws -> localStore.trashNotes(ws) }.orEmpty()
                }
                _state.update { it.copy(trash = trash) }
            }
            return
        }
        val cached = cache.loadTrash(workspace)
        if (_state.value.offline || !hasNetwork()) {
            _state.update { it.copy(trash = cached) }
            return
        }
        viewModelScope.launch {
            try {
                val notes = api?.trash(workspace).orEmpty()
                withContext(Dispatchers.IO) { cache.saveTrash(workspace, notes) }
                _state.update { it.copy(trash = notes) }
            } catch (e: Exception) {
                if ((e as? ApiException)?.statusCode == 0) markOffline()
                _state.update { it.copy(trash = cached) }
            }
        }
    }

    fun restoreTrashNote(id: Int) {
        if (_state.value.localMode) {
            localStore.restoreTrashed(id)
            _state.update { state -> state.copy(trash = state.trash.filterNot { it.id == id }) }
            _state.value.workspace?.let { loadLocalWorkspace(it) }
            return
        }
        viewModelScope.launch {
            try {
                api?.restoreNote(id)
                _state.update { state -> state.copy(trash = state.trash.filterNot { it.id == id }) }
                refresh()
            } catch (e: Exception) {
                _state.update { it.copy(listError = e.message) }
            }
        }
    }

    fun deleteTrashNote(id: Int) {
        if (_state.value.localMode) {
            localStore.deleteNotePermanently(id)
            _state.update { state -> state.copy(trash = state.trash.filterNot { it.id == id }) }
            return
        }
        viewModelScope.launch {
            try {
                api?.deleteTrashNote(id)
                _state.update { state -> state.copy(trash = state.trash.filterNot { it.id == id }) }
            } catch (e: Exception) {
                _state.update { it.copy(listError = e.message) }
            }
        }
    }

    fun emptyTrash() {
        if (_state.value.localMode) {
            _state.value.workspace?.let { localStore.emptyTrash(it) }
            _state.update { it.copy(trash = emptyList()) }
            return
        }
        viewModelScope.launch {
            try {
                api?.emptyTrash(_state.value.workspace)
                _state.update { it.copy(trash = emptyList()) }
            } catch (e: Exception) {
                _state.update { it.copy(listError = e.message) }
            }
        }
    }

    fun uploadAttachment(noteId: Int, file: File, mime: String, onResult: (Attachment?) -> Unit) {
        if (_state.value.localMode) {
            viewModelScope.launch {
                val attachment = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    localStore.addAttachmentFromFile(noteId, file, mime)
                }
                if (attachment == null) {
                    _state.update { it.copy(saveError = "Не удалось добавить вложение") }
                    onResult(null)
                    return@launch
                }
                val attachments = localStore.attachments(noteId)
                _state.update { it.copy(selectedAttachments = attachments, saveError = null) }
                onResult(attachment)
            }
            return
        }
        viewModelScope.launch {
            try {
                val id = api?.uploadAttachment(noteId, file, mime) ?: return@launch
                val attachments = api?.attachments(noteId).orEmpty()
                cache.saveAttachments(noteId, attachments)
                _state.update { it.copy(selectedAttachments = attachments) }
                onResult(attachments.firstOrNull { it.id == id })
            } catch (e: Exception) {
                _state.update { it.copy(saveError = e.message) }
                onResult(null)
            }
        }
    }

    fun downloadAttachment(noteId: Int, attachment: Attachment, onDone: (File?) -> Unit) {
        if (_state.value.localMode) {
            viewModelScope.launch {
                try {
                    val target = File(
                        getApplication<Application>().cacheDir,
                        "attachments/${attachment.id}_${attachment.displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")}",
                    )
                    val copied = kotlinx.coroutines.withContext(Dispatchers.IO) {
                        val source = localStore.attachmentFile(attachment.id) ?: return@withContext false
                        target.parentFile?.mkdirs()
                        source.copyTo(target, overwrite = true)
                        true
                    }
                    onDone(if (copied) target else null)
                } catch (e: Exception) {
                    _state.update { it.copy(saveError = e.message) }
                    onDone(null)
                }
            }
            return
        }
        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val cacheDir = context.cacheDir
                val target = File(
                    cacheDir,
                    "attachments/${attachment.id}_${attachment.displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")}",
                )
                val synced = MediaCache.find(cacheDir, attachment.id)
                if (_state.value.offline || !hasNetwork()) {
                    val cached = synced ?: throw ApiException(500, I18n.translate("Нет подключения"))
                    withContext(Dispatchers.IO) {
                        target.parentFile?.mkdirs()
                        cached.first.copyTo(target, overwrite = true)
                    }
                    onDone(target)
                    return@launch
                }
                try {
                    api?.downloadAttachment(noteId, attachment.id, target)
                        ?: throw ApiException(400, "Нет подключения")
                    MediaCache.save(cacheDir, attachment.id, attachment.fileType, target)
                } catch (e: Exception) {
                    val cached = MediaCache.find(cacheDir, attachment.id) ?: throw e
                    withContext(Dispatchers.IO) {
                        target.parentFile?.mkdirs()
                        cached.first.copyTo(target, overwrite = true)
                    }
                }
                onDone(target)
            } catch (e: Exception) {
                _state.update { it.copy(saveError = e.message) }
                onDone(null)
            }
        }
    }

    fun moveAttachment(noteId: Int, attachmentId: String, targetNoteId: Int) {
        if (_state.value.localMode) {
            localStore.moveAttachment(noteId, attachmentId, targetNoteId)
            refreshAttachments(noteId)
            return
        }
        viewModelScope.launch {
            try {
                api?.moveAttachment(noteId, attachmentId, targetNoteId, _state.value.workspace)
                    ?: throw ApiException(400, "Нет подключения")
                refreshAttachments(noteId)
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun deleteAttachment(noteId: Int, attachmentId: String) {
        if (_state.value.localMode) {
            localStore.deleteAttachment(noteId, attachmentId)
            refreshAttachments(noteId)
            return
        }
        viewModelScope.launch {
            try {
                api?.deleteAttachment(noteId, attachmentId) ?: throw ApiException(400, "Нет подключения")
                refreshAttachments(noteId)
            } catch (e: Exception) {
                _state.update { it.copy(saveError = (e as? ApiException)?.message ?: e.message) }
            }
        }
    }

    fun refreshAttachments(noteId: Int) {
        if (_state.value.localMode) {
            _state.update { it.copy(selectedAttachments = localStore.attachments(noteId)) }
            return
        }
        val cached = cache.loadAttachments(noteId)
        if (_state.value.offline || !hasNetwork()) {
            _state.update { it.copy(selectedAttachments = cached) }
            return
        }
        viewModelScope.launch {
            try {
                val attachments = api?.attachments(noteId).orEmpty()
                cache.saveAttachments(noteId, attachments)
                _state.update { it.copy(selectedAttachments = attachments) }
            } catch (_: Exception) {
                _state.update { it.copy(selectedAttachments = cached) }
            }
        }
    }

    fun setTheme(theme: AppTheme) {
        store.theme = theme
        _state.update { it.copy(theme = theme) }
        when {
            theme == AppTheme.SERVER -> {
                val client = api ?: return
                viewModelScope.launch { applyServerTheme(client) }
            }
            theme != AppTheme.SYSTEM -> {
                val client = api ?: return
                viewModelScope.launch {
                    runCatching { client.saveSetting("theme", theme.name.lowercase()) }
                }
            }
        }
    }

    fun setDayTheme(theme: AppTheme) {
        if (theme == AppTheme.SYSTEM) return
        store.dayTheme = theme
        _state.update { it.copy(dayTheme = theme) }
    }

    fun setNightTheme(theme: AppTheme) {
        if (theme == AppTheme.SYSTEM) return
        store.nightTheme = theme
        _state.update { it.copy(nightTheme = theme) }
    }

    fun setSystemDark(dark: Boolean) {
        if (_state.value.systemDark != dark) {
            _state.update { it.copy(systemDark = dark) }
        }
    }

    fun clearMessages() {
        _state.update { it.copy(saveError = null, conflictMessage = null, listError = null) }
    }

    fun attachmentUrl(noteId: Int, attachmentId: String): String =
        if (_state.value.localMode) {
            "${LocalStore.LOCAL_SERVER_ROOT}/attachments/$attachmentId"
        } else {
            api?.attachmentUrl(noteId, attachmentId) ?: ""
        }

    /** A local attachment as a file, for the image viewer. */
    fun localAttachmentFile(attachmentId: String): File? =
        if (_state.value.localMode) localStore.attachmentFile(attachmentId) else null

    fun serverRoot(): String = api?.serverForImages ?: ""
}
