package com.poznote.mobile.data

import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

data class UserProfile(
    val id: Int = 0,
    val username: String = "",
    val email: String = "",
    @SerializedName("first_name") val firstName: String? = null,
    @SerializedName("last_name") val lastName: String? = null,
    @SerializedName("display_name") val displayName: String? = null,
    val language: String? = null,
    @SerializedName("is_admin") val isAdmin: Boolean = false,
    val active: Boolean = true,
)

/** A name in the public account directory, as used by the transfer dialog. */
data class DirectoryProfile(
    val id: Int = 0,
    val username: String = "",
)

data class TransferRecipient(
    val id: Int? = null,
    val username: String = "",
)

data class TransferResult(
    val success: Boolean = false,
    val mode: String? = null,
    val kind: String? = null,
    val delivery: String? = null,
    val recipient: TransferRecipient? = null,
    val workspace: String? = null,
    val folder: String? = null,
    val notes: Int = 0,
    val folders: Int = 0,
    @SerializedName("skipped_shortcuts") val skippedShortcuts: Int = 0,
    @SerializedName("original_trashed") val originalTrashed: Boolean = false,
    @SerializedName("trashed_note_ids") val trashedNoteIds: List<Int> = emptyList(),
    val warning: String? = null,
    val error: String? = null,
    val code: String? = null,
)

data class Workspace(
    val name: String = "",
    val created: String? = null,
    val tags: List<String> = emptyList(),
    val color: String? = null,
    @SerializedName("color_hex") val colorHex: String? = null,
)

data class Folder(
    val id: Int = 0,
    val name: String = "",
    val workspace: String? = null,
    @SerializedName("parent_id") val parentId: Int? = null,
    val icon: String? = null,
    @SerializedName("icon_color") val iconColor: String? = null,
    @SerializedName("title_color") val titleColor: String? = null,
    val color: String? = null,
    @SerializedName("color_hex") val colorHex: String? = null,
    @SerializedName("display_order") val displayOrder: Int = 0,
    @SerializedName("is_diary") val isDiary: Boolean = false,
    val favorite: Int = 0,
    val pinned: Int = 0,
    val path: String? = null,
)

data class NoteSummary(
    val id: Int = 0,
    val heading: String = "",
    val type: String = "note",
    @field:JsonAdapter(value = NullToEmptyStringAdapter::class, nullSafe = false) val tags: String = "",
    val folder: String? = null,
    @SerializedName("folder_id") val folderId: Int? = null,
    val workspace: String? = null,
    val updated: String? = null,
    val created: String? = null,
    val favorite: Int = 0,
    val pinned: Int = 0,
    val icon: String? = null,
    @SerializedName("icon_color") val iconColor: String? = null,
    val color: String? = null,
    @SerializedName("color_hex") val colorHex: String? = null,
    @SerializedName("content_width") val contentWidth: Int? = null,
    @SerializedName("title_color") val titleColor: String? = null,
    @SerializedName("title_size") val titleSize: Int? = null,
    @SerializedName("display_order") val displayOrder: Int = 0,
    @SerializedName("dashboard_order") val dashboardOrder: Int = 0,
    @SerializedName("kanban_completed") val kanbanCompleted: Boolean = false,
    @SerializedName("kanban_completed_at") val kanbanCompletedAt: String? = null,
) {
    val isFavorite: Boolean get() = favorite == 1
    val tagList: List<String>
        get() = (tags as String?).orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
}

data class Note(
    val id: Int = 0,
    val heading: String = "",
    val workspace: String? = null,
    val type: String = "note",
    @field:JsonAdapter(value = NullToEmptyStringAdapter::class, nullSafe = false) val tags: String = "",
    val folder: String? = null,
    @SerializedName("folder_id") val folderId: Int? = null,
    val favorite: Int = 0,
    val pinned: Int = 0,
    @SerializedName("linked_note_id") val linkedNoteId: Int? = null,
    val icon: String? = null,
    @SerializedName("icon_color") val iconColor: String? = null,
    val color: String? = null,
    @SerializedName("color_hex") val colorHex: String? = null,
    val created: String? = null,
    val updated: String? = null,
    val version: String? = null,
    @SerializedName("reminder_at") val reminderAt: String? = null,
    @SerializedName("content_width") val contentWidth: Int? = null,
    @SerializedName("title_color") val titleColor: String? = null,
    @SerializedName("title_size") val titleSize: Int? = null,
    @SerializedName("display_order") val displayOrder: Int = 0,
    @SerializedName("dashboard_order") val dashboardOrder: Int = 0,
    @SerializedName("kanban_completed") val kanbanCompleted: Boolean = false,
    @SerializedName("kanban_completed_at") val kanbanCompletedAt: String? = null,
    val locked: Boolean = false,
    @SerializedName("state_hash") val stateHash: String? = null,
    val content: String = "",
    val attachments: List<Attachment> = emptyList(),
) {
    val isFavorite: Boolean get() = favorite == 1
    val tagList: List<String>
        get() = (tags as String?).orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val wordCount: Int
        get() {
            val plain = content
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("[#*_`>\\[\\]()!-]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            return if (plain.isEmpty()) 0 else plain.split(' ').size
        }
}

data class Subtask(
    val id: BigDecimal? = null,
    val text: String = "",
    val completed: Boolean = false,
)

data class TaskItem(
    val id: BigDecimal? = null,
    val text: String = "",
    val completed: Boolean = false,
    @SerializedName("important") val important: Boolean = false,
    val priority: String? = null,
    @SerializedName("dueAt") val dueAt: String? = null,
    @SerializedName("dueReminder") val dueReminder: Boolean = false,
    @SerializedName("dueRecurrence") val dueRecurrence: String? = null,
    val subtasks: List<Subtask> = emptyList(),
) {
    val idText: String get() = id?.toPlainString() ?: ""
}

data class TaskNote(
    val id: Int = 0,
    val heading: String = "",
    val folder: String? = null,
    @SerializedName("folder_id") val folderId: Int? = null,
    @SerializedName("folder_path") val folderPath: String? = null,
    val workspace: String? = null,
    val updated: String? = null,
    val favorite: Boolean = false,
    val type: String? = null,
    val tasks: List<TaskItem> = emptyList(),
)

data class NoteReminder(
    @SerializedName("note_id") val noteId: Int = 0,
    @SerializedName("reminder_at") val reminderAt: String? = null,
    @SerializedName("email_enabled") val emailEnabled: Boolean = false,
    val recurrence: String? = null,
    val message: String? = null,
)

data class ReminderNotification(
    val id: Int = 0,
    val state: String = "fired",
    @SerializedName("note_id") val noteId: Int? = null,
    @SerializedName("note_heading") val noteHeading: String? = null,
    val workspace: String? = null,
    val message: String? = null,
    @SerializedName("trigger_at") val triggerAt: String? = null,
    val recurrence: String? = null,
    @SerializedName("is_read") val isReadValue: Int = 0,
    val created: String? = null,
    @SerializedName("task_id") val taskId: String? = null,
) {
    val isRead: Boolean get() = isReadValue == 1
    val displayTitle: String
        get() = message?.takeIf { it.isNotBlank() }
            ?: noteHeading?.takeIf { it.isNotBlank() }
            ?: "Напоминание"
}

data class RemindersResponse(
    val success: Boolean = false,
    val notifications: List<ReminderNotification> = emptyList(),
    @SerializedName("unread_count") val unreadCount: Int = 0,
    @SerializedName("total_count") val totalCount: Int = 0,
    @SerializedName("upcoming_count") val upcomingCount: Int = 0,
    val scope: String? = null,
    val limit: Int = 0,
    val error: String? = null,
)

data class ReminderCountResponse(
    val success: Boolean = false,
    @SerializedName("unread_count") val unreadCount: Int = 0,
    @SerializedName("total_count") val totalCount: Int = 0,
    val error: String? = null,
)

data class Snapshot(
    @SerializedName("snapshot_key") val snapshotKey: String = "",
    val date: String? = null,
    val heading: String? = null,
    val tags: String? = null,
    val type: String = "note",
    val manual: Boolean = false,
    val origin: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("content_hash") val contentHash: String? = null,
    val size: Int = 0,
    val content: String? = null,
    val html: String? = null,
)

data class BacklinkMention(
    val text: String? = null,
    val preview: String? = null,
    val label: String? = null,
)

data class Backlink(
    val id: Int = 0,
    val heading: String = "",
    val workspace: String? = null,
    val mentions: List<BacklinkMention> = emptyList(),
)

data class BacklinksResponse(
    val success: Boolean = false,
    val backlinks: List<Backlink> = emptyList(),
    val count: Int = 0,
    val error: String? = null,
)

data class GraphNode(
    val id: Int = 0,
    val title: String = "",
    val folder: String? = null,
    @SerializedName("folder_id") val folderId: Int? = null,
    val type: String = "note",
    val favorite: Boolean = false,
    val tags: List<String> = emptyList(),
    val icon: String? = null,
    @SerializedName("icon_color") val iconColor: String? = null,
)

data class GraphEdge(
    val source: Int = 0,
    val target: Int = 0,
)

data class GraphFolder(
    val id: Int = 0,
    val name: String = "",
    @SerializedName("parent_id") val parentId: Int? = null,
    val icon: String? = null,
    @SerializedName("icon_color") val iconColor: String? = null,
)

data class GraphResponse(
    val success: Boolean = false,
    val nodes: List<GraphNode> = emptyList(),
    val edges: List<GraphEdge> = emptyList(),
    val folders: List<GraphFolder> = emptyList(),
    val total: Int = 0,
    val error: String? = null,
)

data class Mention(
    @SerializedName("owner_user_id") val ownerUserId: Int = 0,
    @SerializedName("owner_username") val ownerUsername: String? = null,
    val workspace: String? = null,
    @SerializedName("note_id") val noteId: Int = 0,
    val title: String = "",
    val type: String = "note",
    val excerpt: String? = null,
    val count: Int = 0,
    val handled: Boolean = false,
    val updated: String? = null,
    @SerializedName("updated_by") val updatedBy: String? = null,
)

data class MentionsResponse(
    val success: Boolean = false,
    val open: Int = 0,
    val mentions: List<Mention> = emptyList(),
    val error: String? = null,
)

data class MentionHandledResponse(
    val success: Boolean = false,
    val handled: Boolean = false,
    val open: Int = 0,
    val error: String? = null,
)

data class SharedItem(
    @SerializedName("_type") val itemType: String = "",
    @SerializedName("note_id") val noteId: Int? = null,
    @SerializedName("folder_id") val folderId: Int? = null,
    val token: String? = null,
    val heading: String? = null,
    val name: String? = null,
    @SerializedName("note_type") val noteType: String? = null,
    @SerializedName("folder_name") val folderName: String? = null,
    val workspace: String? = null,
    @SerializedName("owner_id") val ownerId: Int? = null,
    @SerializedName("owner_name") val ownerName: String? = null,
    val url: String? = null,
)

data class SharedWorkspace(
    val workspace: String = "",
    @SerializedName("owner_id") val ownerId: Int? = null,
    @SerializedName("owner_name") val ownerName: String? = null,
    @SerializedName("read_only")
    @JsonAdapter(FlexibleBooleanAdapter::class)
    val readOnly: Boolean = false,
)

data class SharedWithMeResponse(
    val success: Boolean = false,
    val items: List<SharedItem> = emptyList(),
    @SerializedName("shared_workspaces") val sharedWorkspaces: List<SharedWorkspace> = emptyList(),
    val error: String? = null,
)

data class SharedNoteResponse(
    val success: Boolean = false,
    @SerializedName("owner_id") val ownerId: Int? = null,
    @SerializedName("owner_name") val ownerName: String? = null,
    val token: String? = null,
    @SerializedName("access_mode") val accessMode: String? = null,
    val note: Note? = null,
    val error: String? = null,
)

data class SharedFolderResponse(
    val success: Boolean = false,
    @SerializedName("owner_id") val ownerId: Int? = null,
    @SerializedName("owner_name") val ownerName: String? = null,
    val token: String? = null,
    @SerializedName("access_mode") val accessMode: String? = null,
    val folder: Folder? = null,
    val folders: List<Folder> = emptyList(),
    val notes: List<NoteSummary> = emptyList(),
    val error: String? = null,
)

data class WorkspaceShareUser(
    val id: Int = 0,
    val username: String = "",
    @SerializedName("display_name") val displayName: String? = null,
    @SerializedName("read_only") val readOnly: Boolean = false,
)

data class WorkspaceSharesResponse(
    val success: Boolean = false,
    val workspace: String? = null,
    val shared: Boolean = false,
    @SerializedName("allowed_users") val allowedUsers: List<Int> = emptyList(),
    @SerializedName("read_only_users") val readOnlyUsers: List<Int> = emptyList(),
    val users: List<WorkspaceShareUser> = emptyList(),
    val error: String? = null,
)

data class SharedNoteLink(
    @SerializedName("share_id") val shareId: Int? = null,
    @SerializedName("note_id") val noteId: Int? = null,
    @SerializedName("folder_id") val folderId: Int? = null,
    val token: String? = null,
    val heading: String? = null,
    val type: String? = null,
    val workspace: String? = null,
    @SerializedName("access_mode") val accessMode: String? = null,
    val disabled: Int = 0,
    @SerializedName("hasPassword")
    @JsonAdapter(FlexibleBooleanAdapter::class)
    val hasPassword: Boolean = false,
    @SerializedName("shared_date") val sharedDate: String? = null,
    val updated: String? = null,
    @SerializedName("folder_path") val folderPath: String? = null,
    @SerializedName("shared_via_folder") val sharedViaFolder: Boolean = false,
    val url: String? = null,
)

data class SharedFolderLink(
    val id: Int? = null,
    @SerializedName("folder_id") val folderId: Int? = null,
    @SerializedName("parent_id") val parentId: Int? = null,
    val token: String? = null,
    @SerializedName("folder_name") val folderName: String? = null,
    val workspace: String? = null,
    @SerializedName("access_mode") val accessMode: String? = null,
    val disabled: Int = 0,
    @JsonAdapter(FlexibleBooleanAdapter::class)
    val password: Boolean = false,
    @SerializedName("created") val created: String? = null,
    @SerializedName("folder_path") val folderPath: String? = null,
    @SerializedName("public_url") val publicUrl: String? = null,
    @SerializedName("note_count") val noteCount: Int = 0,
) {
    val hasPassword: Boolean get() = password
}

data class SharedLinksResponse(
    val success: Boolean = false,
    @SerializedName("shared_notes") val sharedNotes: List<SharedNoteLink> = emptyList(),
    @SerializedName("shared_folders") val sharedFolders: List<SharedFolderLink> = emptyList(),
    val error: String? = null,
)

/** One row of the "Links" tab: a note or folder share created in this workspace. */
data class LinkShare(
    val itemType: String = "note",
    val noteId: Int? = null,
    val folderId: Int? = null,
    val title: String = "",
    val noteType: String? = null,
    val workspace: String? = null,
    val folderPath: String? = null,
    val token: String? = null,
    val url: String? = null,
    val accessMode: String? = null,
    val disabled: Boolean = false,
    val hasPassword: Boolean = false,
    val sharedDate: String? = null,
    val updated: String? = null,
    val noteCount: Int = 0,
    val viaFolder: Boolean = false,
) {
    val key: String get() = "$itemType:${noteId ?: folderId ?: title}"
    val isFolder: Boolean get() = itemType == "folder"
}

data class SnapshotsResponse(
    val success: Boolean = false,
    @SerializedName("empty_new_note") val emptyNewNote: Boolean = false,
    @SerializedName("current_hash") val currentHash: String? = null,
    @SerializedName("current_heading") val currentHeading: String? = null,
    @SerializedName("current_tags") val currentTags: String? = null,
    val snapshots: List<Snapshot> = emptyList(),
    val error: String? = null,
)

data class SnapshotResponse(
    val success: Boolean = false,
    val exists: Boolean = false,
    val snapshot: Snapshot? = null,
    val error: String? = null,
)

data class NoteAppearanceResult(
    val success: Boolean = false,
    val icon: String? = null,
    @SerializedName("icon_color") val iconColor: String? = null,
    val color: String? = null,
    @SerializedName("color_hex") val colorHex: String? = null,
    val error: String? = null,
)

data class ShareState(
    val success: Boolean = false,
    val public: Boolean = false,
    val url: String? = null,
    @SerializedName("url_query") val urlQuery: String? = null,
    @SerializedName("url_workspace") val urlWorkspace: String? = null,
    val indexable: Int = 0,
    @SerializedName("hasPassword")
    @JsonAdapter(FlexibleBooleanAdapter::class)
    val hasPassword: Boolean = false,
    @SerializedName("passwordValue") val passwordValue: String? = null,
    @SerializedName("noteType") val noteType: String = "note",
    @SerializedName("accessMode") val accessMode: String = "read_only",
    val workspace: String? = null,
    @SerializedName("allowed_users") val allowedUsers: List<Int>? = null,
    val disabled: Int = 0,
    @SerializedName("sharedViaFolder") val sharedViaFolder: com.google.gson.JsonElement? = null,
    @SerializedName("folderPasswordExempt") val folderPasswordExempt: Boolean = false,
    val revoked: Boolean = false,
    val error: String? = null,
)

data class DiarySettings(
    val dateFormat: String = "ymd",
    val noteType: String = "note",
    val folderName: String = "Дневник",
    val language: String = "ru",
)

data class SettingsResponse(
    val success: Boolean = false,
    val settings: Map<String, String> = emptyMap(),
    val error: String? = null,
)

data class Attachment(
    val id: String = "",
    val filename: String = "",
    @SerializedName("original_filename") val originalFilename: String? = null,
    @SerializedName("file_size") val fileSize: Long = 0,
    @SerializedName("file_type") val fileType: String? = null,
    @SerializedName("uploaded_at") val uploadedAt: String? = null,
    val url: String? = null,
) {
    val displayName: String get() = originalFilename?.takeIf { it.isNotBlank() } ?: filename
    val isImage: Boolean
        get() = (fileType ?: "").startsWith("image/") ||
            displayName.lowercase().matches(Regex(".*\\.(png|jpe?g|gif|webp|bmp|svg)$"))
    /** A draw.io diagram: the server's own viewer draws it (Poznote 7.2). */
    val isDrawio: Boolean
        get() = displayName.lowercase().matches(Regex(".*\\.(drawio|dio)$"))
}

data class TrashNote(
    val id: Int = 0,
    val heading: String = "",
    val type: String = "note",
    @field:JsonAdapter(value = NullToEmptyStringAdapter::class, nullSafe = false) val tags: String = "",
    val folder: String? = null,
    @SerializedName("folder_id") val folderId: Int? = null,
    val workspace: String? = null,
    val updated: String? = null,
    val created: String? = null,
    val icon: String? = null,
    @SerializedName("icon_color") val iconColor: String? = null,
)

data class CreateNoteResult(
    val success: Boolean = false,
    val id: Int? = null,
    @SerializedName("note_id") val noteId: Int? = null,
    val heading: String? = null,
    val error: String? = null,
) {
    val createdId: Int? get() = noteId ?: id
}

data class UpdateNoteInfo(
    val id: Int = 0,
    val heading: String? = null,
    val version: String? = null,
    val updated: String? = null,
    @SerializedName("updated_display") val updatedDisplay: String? = null,
    val locked: Boolean = false,
)

data class UpdateNoteResult(
    val success: Boolean = false,
    val version: String? = null,
    val updated: String? = null,
    @SerializedName("updated_display") val updatedDisplay: String? = null,
    val error: String? = null,
    val note: UpdateNoteInfo? = null,
) {
    val effectiveVersion: String? get() = version ?: note?.version
    val effectiveUpdated: String? get() = updated ?: note?.updated
}

data class ShareResult(
    val success: Boolean = false,
    val token: String? = null,
    val url: String? = null,
    @SerializedName("share_url") val shareUrl: String? = null,
    val error: String? = null,
)

data class Session(
    val server: String,
    val username: String,
    val password: String,
    val userId: Int,
)

const val LOCAL_ACCOUNT_SERVER = "local://poznote"

/** A server account saved on the device, or the on-device local account. */
data class SavedAccount(
    val server: String,
    val username: String,
    val userId: Int,
    val secret: String,
    val displayName: String = "",
) {
    val isLocal: Boolean get() = server == LOCAL_ACCOUNT_SERVER
    val key: String get() = if (isLocal) LOCAL_ACCOUNT_SERVER else "$server|$username"
    val title: String get() = displayName.ifBlank {
        if (isLocal) "Локально" else username.ifBlank { server }
    }
}

data class FolderCounts(
    val counts: Map<String, Int> = emptyMap(),
)

data class NotesPage(
    val notes: List<NoteSummary> = emptyList(),
    val results: List<NoteSummary> = emptyList(),
    val total: Int = 0,
    @SerializedName("has_more") val hasMore: Boolean = false,
    val count: Int = 0,
    val offset: Int = 0,
    val limit: Int = 0,
)

data class NoteResponse(
    val success: Boolean = false,
    val note: Note? = null,
    val error: String? = null,
)

data class AttachmentListResponse(
    val success: Boolean = false,
    val attachments: List<Attachment> = emptyList(),
    val entry: String? = null,
    val error: String? = null,
)

data class UploadAttachmentResponse(
    val success: Boolean = false,
    @SerializedName("attachment_id") val attachmentId: String? = null,
    val filename: String? = null,
    val message: String? = null,
    val error: String? = null,
)

data class TasksResponse(
    val success: Boolean = false,
    val notes: List<TaskNote> = emptyList(),
    val checklists: List<TaskNote> = emptyList(),
    val error: String? = null,
) {
    val all: List<TaskNote> get() = notes + checklists
}

data class NoteTasksResponse(
    val success: Boolean = false,
    @SerializedName("note_id") val noteId: Int = 0,
    val heading: String? = null,
    val tasks: List<TaskItem> = emptyList(),
    val error: String? = null,
)

data class TaskActionResponse(
    val success: Boolean = false,
    val task: TaskItem? = null,
    @SerializedName("next_task") val nextTask: TaskItem? = null,
    val error: String? = null,
)

data class WorkspacesResponse(
    val success: Boolean = false,
    val workspaces: List<Workspace> = emptyList(),
    val username: String? = null,
    val error: String? = null,
)

data class FoldersResponse(
    val success: Boolean = false,
    val folders: List<Folder> = emptyList(),
    val error: String? = null,
)

data class TrashResponse(
    val success: Boolean = false,
    val notes: List<TrashNote> = emptyList(),
    val error: String? = null,
)

data class TagsResponse(
    val success: Boolean = false,
    val tags: List<String> = emptyList(),
    val error: String? = null,
)

data class VersionResponse(
    val success: Boolean = false,
    @SerializedName("current_version") val currentVersion: String? = null,
    @SerializedName("latest_version") val latestVersion: String? = null,
    val error: String? = null,
)

data class SimpleResponse(
    val success: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    @SerializedName("new_heading") val newHeading: String? = null,
)

data class BackupFile(
    val filename: String = "",
    val size: Long = 0,
    @SerializedName("size_mb") val sizeMb: Double = 0.0,
    @SerializedName("created_at") val createdAt: String? = null,
)

data class AppPasswordEntry(
    val id: Int = 0,
    val label: String = "",
    val hint: String = "",
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("last_used_at") val lastUsedAt: String? = null,
    @SerializedName("expires_at") val expiresAt: String? = null,
    val expired: Boolean = false,
)

data class AppPasswordsResponse(
    val success: Boolean = false,
    @SerializedName("app_passwords") val appPasswords: List<AppPasswordEntry> = emptyList(),
    val count: Int = 0,
    @SerializedName("active_count") val activeCount: Int = 0,
    val limit: Int = 0,
    val error: String? = null,
)

data class CreatedAppPassword(
    val success: Boolean = false,
    @SerializedName("app_password") val appPassword: AppPasswordEntry? = null,
    val secret: String? = null,
    val error: String? = null,
)

data class GitSyncStatus(
    val success: Boolean = false,
    val enabled: Boolean = false,
    val provider: String? = null,
    val repo: String? = null,
    val branch: String? = null,
    val lastSync: String? = null,
    val message: String? = null,
    val error: String? = null,
)
