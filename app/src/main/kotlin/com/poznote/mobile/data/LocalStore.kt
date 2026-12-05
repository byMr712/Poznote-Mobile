package com.poznote.mobile.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.poznote.mobile.i18n.I18n
import com.poznote.mobile.util.ChecklistParser
import com.poznote.mobile.util.DiaryDates
import com.poznote.mobile.util.SearchText
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/**
 * Self-contained local storage for the offline version. It deliberately keeps
 * the same shapes as the Poznote API models so the existing screens can render
 * local notes without a server.
 */
class LocalStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    "poznote-local.db",
    null,
    DB_VERSION,
) {
    private val appContext = context.applicationContext

    init {
        // WAL keeps list reads from blocking autosave writes and removes most
        // of the per-save fsync stall on local notes.
        setWriteAheadLoggingEnabled(true)
    }

    /**
     * Only the columns needed to render a note row. The note body can be
     * megabytes, so list queries must never select it.
     */
    private val summaryColumns = """
        n.id, n.heading, n.type, n.tags, n.folder_id, n.workspace,
        n.updated, n.created, n.favorite, n.pinned, n.icon, n.icon_color,
        n.color, n.color_hex, n.content_width, n.title_color, n.title_size,
        n.display_order
    """.trimIndent()

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        // Keep the working set in the OS page cache: text search scans note
        // bodies, and mapped pages avoid a syscall per 4 KB on large archives.
        db.rawQuery("PRAGMA mmap_size=67108864", null).use { it.moveToFirst() }
        db.rawQuery("PRAGMA cache_size=-8192", null).use { it.moveToFirst() }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE workspaces (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE,
                tags TEXT NOT NULL DEFAULT '',
                color TEXT,
                color_hex TEXT,
                display_order INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE folders (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                workspace TEXT NOT NULL,
                parent_id INTEGER,
                name TEXT NOT NULL,
                icon TEXT,
                icon_color TEXT,
                title_color TEXT,
                color TEXT,
                color_hex TEXT,
                display_order INTEGER NOT NULL DEFAULT 0,
                is_diary INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                workspace TEXT NOT NULL,
                folder_id INTEGER,
                type TEXT NOT NULL DEFAULT 'note',
                heading TEXT NOT NULL DEFAULT '',
                heading_key TEXT NOT NULL DEFAULT '',
                content TEXT NOT NULL DEFAULT '',
                tags TEXT NOT NULL DEFAULT '',
                icon TEXT,
                icon_color TEXT,
                color TEXT,
                color_hex TEXT,
                title_color TEXT,
                title_size INTEGER,
                content_width INTEGER,
                favorite INTEGER NOT NULL DEFAULT 0,
                pinned INTEGER NOT NULL DEFAULT 0,
                display_order INTEGER NOT NULL DEFAULT 0,
                created TEXT NOT NULL,
                updated TEXT NOT NULL,
                archived INTEGER NOT NULL DEFAULT 0,
                trashed INTEGER NOT NULL DEFAULT 0,
                trashed_at TEXT,
                locked INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_notes_workspace ON notes(workspace, archived)")
        db.execSQL("CREATE INDEX idx_notes_ws_folder ON notes(workspace, folder_id)")
        db.execSQL("CREATE INDEX idx_notes_heading_key ON notes(workspace, folder_id, heading_key)")
        db.execSQL(
            """
            CREATE INDEX idx_notes_list_cover ON notes(
                workspace, archived, trashed, updated DESC, id DESC, heading, type, tags,
                folder_id, created, favorite, pinned, icon, icon_color, color, color_hex,
                content_width, title_color, title_size, display_order
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_folders_workspace ON folders(workspace)")
        createAttachmentsTable(db)
        createSnapshotsTable(db)
    }

    private fun createAttachmentsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE attachments (
                id TEXT PRIMARY KEY,
                note_id INTEGER NOT NULL,
                filename TEXT NOT NULL,
                original_filename TEXT,
                file_type TEXT,
                file_size INTEGER NOT NULL DEFAULT 0,
                uploaded_at TEXT NOT NULL,
                file_path TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_attachments_note ON attachments(note_id)")
    }

    private fun createSnapshotsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE snapshots (
                snapshot_key TEXT PRIMARY KEY,
                note_id INTEGER NOT NULL,
                heading TEXT,
                tags TEXT,
                type TEXT,
                content TEXT,
                created_at TEXT NOT NULL,
                created_ms INTEGER NOT NULL DEFAULT 0,
                manual INTEGER NOT NULL DEFAULT 0,
                origin TEXT,
                content_hash TEXT,
                size INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_snapshots_note ON snapshots(note_id, created_ms)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) convertRichTextNotesToMarkdown(db)
    }

    /**
     * Local mode now follows Poznote 7: every text note is Markdown. Notes and
     * versions saved by the old rich-text editor are converted once, so an
     * existing local account opens with the same model as a 7.x server.
     */
    private fun convertRichTextNotesToMarkdown(db: SQLiteDatabase) {
        val notes = mutableListOf<Pair<Int, String>>()
        db.rawQuery("SELECT id, content FROM notes WHERE type IN ('note', 'html')", null).use { cursor ->
            while (cursor.moveToNext()) {
                notes.add(cursor.getInt(0) to cursor.getString(1).orEmpty())
            }
        }
        notes.forEach { (id, html) ->
            db.execSQL(
                "UPDATE notes SET type = 'markdown', content = ? WHERE id = ?",
                arrayOf<Any?>(HtmlToMarkdown.convert(html), id),
            )
        }

        val snapshots = mutableListOf<Pair<String, String>>()
        db.rawQuery(
            "SELECT snapshot_key, content FROM snapshots WHERE type IN ('note', 'html')",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                snapshots.add(cursor.getString(0) to cursor.getString(1).orEmpty())
            }
        }
        snapshots.forEach { (key, html) ->
            db.execSQL(
                "UPDATE snapshots SET type = 'markdown', content = ? WHERE snapshot_key = ?",
                arrayOf<Any?>(HtmlToMarkdown.convert(html), key),
            )
        }
    }

    fun <T> transaction(block: () -> T): T {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val result = block()
            db.setTransactionSuccessful()
            return result
        } finally {
            db.endTransaction()
        }
    }

    fun ensureDefaultWorkspace(): Workspace {
        val existing = workspaces()
        if (existing.isNotEmpty()) return existing.first()
        writableDatabase.insertOrThrow(
            "workspaces",
            null,
            ContentValues().apply {
                put("name", I18n.translate("Мои заметки"))
                put("tags", "")
                put("display_order", 0)
            },
        )
        return workspaces().first()
    }

    fun workspaces(): List<Workspace> = readableDatabase.query(
        "workspaces",
        null,
        null,
        null,
        null,
        null,
        "display_order, id",
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    Workspace(
                        name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                        created = null,
                        tags = splitTags(cursor.getString(cursor.getColumnIndexOrThrow("tags"))),
                        color = cursor.getString(cursor.getColumnIndexOrThrow("color")),
                        colorHex = cursor.getString(cursor.getColumnIndexOrThrow("color_hex")),
                    ),
                )
            }
        }
    }

    fun createWorkspace(
        name: String,
        tags: String = "",
        color: String? = null,
    ): Workspace? {
        val clean = name.trim()
        if (clean.isBlank()) return null
        return runCatching {
            writableDatabase.insertOrThrow(
                "workspaces",
                null,
                ContentValues().apply {
                    put("name", clean)
                    put("tags", tags.trim())
                    if (!color.isNullOrBlank()) {
                        put("color", color)
                        put("color_hex", color)
                    }
                    put("display_order", nextOrder("workspaces"))
                },
            )
            workspaces().firstOrNull { it.name == clean }
        }.getOrNull()
    }

    fun updateWorkspace(
        oldName: String,
        newName: String?,
        tags: String?,
        color: String?,
        clearColor: Boolean,
    ): Workspace? = runCatching {
        val clean = newName?.trim()?.takeIf { it.isNotEmpty() } ?: oldName
        val db = writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put("name", clean)
                if (tags != null) put("tags", tags.trim())
                if (clearColor) {
                    putNull("color")
                    putNull("color_hex")
                } else if (color != null) {
                    put("color", color)
                    put("color_hex", color)
                }
            }
            db.update("workspaces", values, "name = ?", arrayOf(oldName))
            if (clean != oldName) {
                db.update(
                    "folders",
                    ContentValues().apply { put("workspace", clean) },
                    "workspace = ?",
                    arrayOf(oldName),
                )
                db.update(
                    "notes",
                    ContentValues().apply { put("workspace", clean) },
                    "workspace = ?",
                    arrayOf(oldName),
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        workspaces().firstOrNull { it.name == clean }
    }.getOrNull()

    fun deleteWorkspace(name: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("notes", "workspace = ?", arrayOf(name))
            db.delete("folders", "workspace = ?", arrayOf(name))
            db.delete("workspaces", "name = ?", arrayOf(name))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun folders(workspace: String): List<Folder> = readableDatabase.query(
        "folders",
        null,
        "workspace = ?",
        arrayOf(workspace),
        null,
        null,
        "display_order, id",
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    Folder(
                        id = cursor.getInt(cursor.getColumnIndexOrThrow("id")),
                        name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                        parentId = cursor.getIntOrNull("parent_id"),
                        icon = cursor.getString(cursor.getColumnIndexOrThrow("icon")),
                        iconColor = cursor.getString(cursor.getColumnIndexOrThrow("icon_color")),
                        titleColor = cursor.getString(cursor.getColumnIndexOrThrow("title_color")),
                        color = cursor.getString(cursor.getColumnIndexOrThrow("color")),
                        colorHex = cursor.getString(cursor.getColumnIndexOrThrow("color_hex")),
                        displayOrder = cursor.getInt(cursor.getColumnIndexOrThrow("display_order")),
                        isDiary = cursor.getInt(cursor.getColumnIndexOrThrow("is_diary")) == 1,
                    ),
                )
            }
        }
    }

    fun createFolder(
        workspace: String,
        name: String,
        parentId: Int? = null,
        isDiary: Boolean = false,
    ): Folder? {
        val clean = name.trim()
        if (clean.isBlank()) return null
        val id = writableDatabase.insertOrThrow(
            "folders",
            null,
            ContentValues().apply {
                put("workspace", workspace)
                put("name", clean)
                if (parentId != null) put("parent_id", parentId) else putNull("parent_id")
                put("display_order", nextOrder("folders", workspace, parentId))
                put("is_diary", if (isDiary) 1 else 0)
            },
        )
        return folders(workspace).firstOrNull { it.id == id.toInt() }
    }

    fun ensureFolderPath(
        workspace: String,
        segments: List<String>,
        cache: MutableMap<String, Int?>? = null,
    ): Int? {
        if (segments.isEmpty()) return null
        // Load once per call and keep the list up to date as folders are created.
        val all = folders(workspace).toMutableList()
        var parentId: Int? = null
        val pathKey = StringBuilder()
        for (segment in segments) {
            val name = segment.trim()
            if (name.isEmpty()) continue
            pathKey.append('/').append(name.lowercase())
            val key = pathKey.toString()
            if (cache != null && cache.containsKey(key)) {
                parentId = cache[key]
                continue
            }
            val existing = all.firstOrNull {
                it.parentId == parentId && it.name.equals(name, ignoreCase = true)
            }
            val id = existing?.id
                ?: createFolder(workspace, name, parentId)?.also { all += it }?.id
                ?: return parentId
            cache?.put(key, id)
            parentId = id
        }
        return parentId
    }

    fun createImportedNote(
        workspace: String,
        type: String,
        folderId: Int?,
        heading: String,
        content: String,
        tags: String,
        favorite: Boolean,
        created: String?,
        updated: String?,
    ): Note {
        val now = DiaryDates.nowServerStamp()
        val headingToSave = uniqueHeading(workspace, folderId, heading)
        val id = writableDatabase.insertOrThrow(
            "notes",
            null,
            ContentValues().apply {
                put("workspace", workspace)
                if (folderId != null) put("folder_id", folderId) else putNull("folder_id")
                put("type", type)
                put("heading", headingToSave)
                put("heading_key", headingKey(headingToSave))
                put("content", content)
                put("tags", tags.trim())
                put("favorite", if (favorite) 1 else 0)
                put("created", created?.takeIf { it.isNotBlank() } ?: now)
                put("updated", updated?.takeIf { it.isNotBlank() } ?: now)
                put("display_order", nextOrder("notes", workspace, folderId))
            },
        )
        return note(id.toInt()) ?: throw IllegalStateException("Imported note was not saved")
    }

    fun renameFolder(workspace: String, id: Int, name: String) {
        writableDatabase.update(
            "folders",
            ContentValues().apply { put("name", name.trim()) },
            "id = ? AND workspace = ?",
            arrayOf(id.toString(), workspace),
        )
    }

    fun deleteFolder(workspace: String, id: Int) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val folder = folders(workspace).firstOrNull { it.id == id }
            val parentId = folder?.parentId
            db.update(
                "folders",
                ContentValues().apply { if (parentId != null) put("parent_id", parentId) else putNull("parent_id") },
                "parent_id = ? AND workspace = ?",
                arrayOf(id.toString(), workspace),
            )
            db.update(
                "notes",
                ContentValues().apply { if (parentId != null) put("folder_id", parentId) else putNull("folder_id") },
                "folder_id = ? AND workspace = ?",
                arrayOf(id.toString(), workspace),
            )
            db.delete("folders", "id = ? AND workspace = ?", arrayOf(id.toString(), workspace))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun updateFolderIcon(workspace: String, id: Int, icon: String?) {
        writableDatabase.update(
            "folders",
            ContentValues().apply { if (icon.isNullOrBlank()) putNull("icon") else put("icon", icon) },
            "id = ? AND workspace = ?",
            arrayOf(id.toString(), workspace),
        )
    }

    fun updateFolderColor(workspace: String, id: Int, color: String?) {
        writableDatabase.update(
            "folders",
            ContentValues().apply {
                if (color.isNullOrBlank()) {
                    putNull("color")
                    putNull("color_hex")
                } else {
                    put("color", color)
                    put("color_hex", color)
                }
            },
            "id = ? AND workspace = ?",
            arrayOf(id.toString(), workspace),
        )
    }

    fun moveFolder(workspace: String, id: Int, parentId: Int?, targetWorkspace: String?) {
        writableDatabase.update(
            "folders",
            ContentValues().apply {
                if (parentId != null) put("parent_id", parentId) else putNull("parent_id")
                if (!targetWorkspace.isNullOrBlank()) put("workspace", targetWorkspace)
            },
            "id = ? AND workspace = ?",
            arrayOf(id.toString(), workspace),
        )
    }

    fun moveFolderFiles(workspace: String, folderId: Int, targetFolderId: Int?) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            // Keep the notes themselves, only move them to the target folder.
            val notes = notes(workspace)
                .filter { it.folderId == folderId }
            notes.forEach { summary ->
                val unique = uniqueHeading(
                    workspace = workspace,
                    folderId = targetFolderId,
                    heading = summary.heading,
                    excludeId = summary.id,
                )
                db.update(
                    "notes",
                    ContentValues().apply {
                        put("heading", unique)
                        put("heading_key", headingKey(unique))
                        if (targetFolderId != null) put("folder_id", targetFolderId) else putNull("folder_id")
                    },
                    "id = ?",
                    arrayOf(summary.id.toString()),
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun notes(workspace: String, sortMode: String = "updated_desc"): List<NoteSummary> {
        val order = when (sortMode) {
            "created_desc" -> "n.created DESC, n.id DESC"
            "name" -> "n.heading COLLATE NOCASE ASC, n.id ASC"
            "type" -> "n.type ASC, n.heading COLLATE NOCASE ASC"
            "manual" -> "n.display_order ASC, n.id ASC"
            else -> "n.updated DESC, n.id DESC"
        }
        return readableDatabase.rawQuery(
            """
            SELECT $summaryColumns, f.name AS folder_name
            FROM notes n
            LEFT JOIN folders f ON f.id = n.folder_id
            WHERE n.workspace = ? AND n.archived = 0 AND n.trashed = 0
            ORDER BY $order
            """.trimIndent(),
            arrayOf(workspace),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursor.toSummary())
                }
            }
        }
    }

    /**
     * One grouped query instead of scanning the whole note list once per folder.
     */
    fun folderCounts(workspace: String): Map<Int, Int> = readableDatabase.rawQuery(
        """
        SELECT folder_id, COUNT(*)
        FROM notes INDEXED BY idx_notes_list_cover
        WHERE workspace = ? AND archived = 0 AND trashed = 0 AND folder_id IS NOT NULL
        GROUP BY folder_id
        """.trimIndent(),
        arrayOf(workspace),
    ).use { cursor ->
        buildMap {
            while (cursor.moveToNext()) put(cursor.getInt(0), cursor.getInt(1))
        }
    }

    fun forEachNoteContent(
        workspace: String,
        onlyWithLinks: Boolean = false,
        block: (id: Int, content: String) -> Unit,
    ) {
        val linkFilter = if (onlyWithLinks) " AND instr(content, '[[') > 0" else ""
        readableDatabase.rawQuery(
            """
            SELECT id, content FROM notes
            WHERE workspace = ? AND archived = 0 AND trashed = 0$linkFilter
            """.trimIndent(),
            arrayOf(workspace),
        ).use { cursor ->
            while (cursor.moveToNext()) block(cursor.getInt(0), cursor.getString(1))
        }
    }

    fun note(id: Int): Note? = readableDatabase.rawQuery(
        """
        SELECT n.*, f.name AS folder_name
        FROM notes n
        LEFT JOIN folders f ON f.id = n.folder_id
        WHERE n.id = ?
        """.trimIndent(),
        arrayOf(id.toString()),
    ).use { cursor ->
        if (!cursor.moveToFirst()) null else cursor.toNote()
    }

    private fun uniqueHeading(
        workspace: String,
        folderId: Int?,
        heading: String,
        excludeId: Int? = null,
    ): String {
        val base = heading.trim().ifBlank { I18n.translate("Без названия") }
        var candidate = base
        var index = 1
        while (headingExists(workspace, folderId, candidate, excludeId)) {
            candidate = "$base ($index)"
            index++
        }
        return candidate
    }

    private fun headingKey(heading: String): String = SearchText.fold(heading.trim())

    private fun headingExists(
        workspace: String,
        folderId: Int?,
        heading: String,
        excludeId: Int?,
    ): Boolean {
        val folderArg = (folderId ?: -1).toString()
        return readableDatabase.rawQuery(
            """
            SELECT 1 FROM notes
            WHERE workspace = ? AND trashed = 0 AND heading_key = ? AND id != ?
              AND COALESCE(folder_id, -1) = CAST(? AS INTEGER)
            LIMIT 1
            """.trimIndent(),
            arrayOf(
                workspace,
                headingKey(heading),
                (excludeId ?: -1).toString(),
                folderArg,
            ),
        ).use { it.moveToFirst() }
    }

    fun createNote(
        workspace: String,
        type: String,
        folderId: Int?,
        heading: String,
        content: String,
    ): Note {
        val stamp = DiaryDates.nowServerStamp()
        val headingToSave = uniqueHeading(workspace, folderId, heading)
        val values = ContentValues().apply {
            put("workspace", workspace)
            if (folderId != null) put("folder_id", folderId) else putNull("folder_id")
            put("type", type)
            put("heading", headingToSave)
            put("heading_key", headingKey(headingToSave))
            put("content", content)
            put("tags", "")
            put("created", stamp)
            put("updated", stamp)
            put("display_order", nextOrder("notes", workspace, folderId))
        }
        val id = writableDatabase.insertOrThrow("notes", null, values)
        return note(id.toInt()) ?: throw IllegalStateException("Local note was not saved")
    }

    fun updateNote(
        id: Int,
        heading: String,
        content: String,
        tags: String,
        folderId: Int?,
    ): Note? {
        val current = note(id) ?: return null
        snapshotIfDue(current)
        val unique = if (
            folderId == current.folderId &&
            SearchText.fold(heading.trim()) == SearchText.fold(current.heading.trim())
        ) {
            heading
        } else {
            uniqueHeading(current.workspace.orEmpty(), folderId, heading, excludeId = id)
        }
        writableDatabase.update(
            "notes",
            ContentValues().apply {
                put("heading", unique)
                put("heading_key", headingKey(unique))
                put("content", content)
                put("tags", tags.trim())
                if (folderId != null) put("folder_id", folderId) else putNull("folder_id")
                put("updated", DiaryDates.nowServerStamp())
            },
            "id = ?",
            arrayOf(id.toString()),
        )
        return note(id)
    }

    fun updateNoteAppearance(
        id: Int,
        icon: String?,
        iconColor: String?,
        color: String?,
        colorHex: String?,
        titleColor: String?,
        titleSize: Int?,
        contentWidth: Int?,
    ) {
        writableDatabase.update(
            "notes",
            ContentValues().apply {
                if (icon.isNullOrBlank()) putNull("icon") else put("icon", icon)
                if (iconColor.isNullOrBlank()) putNull("icon_color") else put("icon_color", iconColor)
                if (color.isNullOrBlank()) putNull("color") else put("color", color)
                if (colorHex.isNullOrBlank()) putNull("color_hex") else put("color_hex", colorHex)
                if (titleColor.isNullOrBlank()) putNull("title_color") else put("title_color", titleColor)
                if (titleSize != null) put("title_size", titleSize) else putNull("title_size")
                if (contentWidth != null) put("content_width", contentWidth) else putNull("content_width")
                put("updated", DiaryDates.nowServerStamp())
            },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun updateNoteType(id: Int, type: String) {
        writableDatabase.update(
            "notes",
            ContentValues().apply {
                put("type", type)
                if (type == "tasklist") put("content", "[]")
                put("updated", DiaryDates.nowServerStamp())
            },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun setAllTitleSize(size: Int?) {
        writableDatabase.update(
            "notes",
            ContentValues().apply { if (size != null) put("title_size", size) else putNull("title_size") },
            null,
            null,
        )
    }

    fun setLocked(id: Int, locked: Boolean) {
        writableDatabase.update(
            "notes",
            ContentValues().apply { put("locked", if (locked) 1 else 0) },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun updateNoteTags(id: Int, tags: String) {
        writableDatabase.update(
            "notes",
            ContentValues().apply { put("tags", tags.trim()) },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun updateNoteHeading(id: Int, heading: String): String? {
        val current = note(id) ?: return null
        val unique = uniqueHeading(current.workspace.orEmpty(), current.folderId, heading, excludeId = id)
        writableDatabase.update(
            "notes",
            ContentValues().apply {
                put("heading", unique)
                put("heading_key", headingKey(unique))
                put("updated", DiaryDates.nowServerStamp())
            },
            "id = ?",
            arrayOf(id.toString()),
        )
        return unique
    }

    fun updateNoteContent(id: Int, content: String) {
        writableDatabase.update(
            "notes",
            ContentValues().apply {
                put("content", content)
                put("updated", DiaryDates.nowServerStamp())
            },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun setFavorite(id: Int, favorite: Boolean) {
        writableDatabase.update(
            "notes",
            ContentValues().apply {
                put("favorite", if (favorite) 1 else 0)
                put("updated", DiaryDates.nowServerStamp())
            },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun setPinned(id: Int, pinned: Boolean) {
        writableDatabase.update(
            "notes",
            ContentValues().apply {
                put("pinned", if (pinned) 1 else 0)
                put("updated", DiaryDates.nowServerStamp())
            },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun setArchived(id: Int, archived: Boolean) {
        writableDatabase.update(
            "notes",
            ContentValues().apply {
                put("archived", if (archived) 1 else 0)
                if (archived) put("trashed", 0)
                put("updated", DiaryDates.nowServerStamp())
            },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun setTrashed(id: Int, trashed: Boolean) {
        val current = note(id) ?: return
        val values = ContentValues().apply {
            put("trashed", if (trashed) 1 else 0)
            if (trashed) {
                put("trashed_at", DiaryDates.nowServerStamp())
                put("archived", 0)
            } else {
                putNull("trashed_at")
                val unique = uniqueHeading(
                    workspace = current.workspace.orEmpty(),
                    folderId = current.folderId,
                    heading = current.heading,
                    excludeId = id,
                )
                put("heading", unique)
                put("heading_key", headingKey(unique))
            }
            put("updated", DiaryDates.nowServerStamp())
        }
        writableDatabase.update(
            "notes",
            values,
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun restoreArchived(id: Int, targetWorkspace: String) {
        val current = note(id) ?: return
        val unique = uniqueHeading(
            workspace = targetWorkspace,
            folderId = current.folderId,
            heading = current.heading,
            excludeId = id,
        )
        writableDatabase.update(
            "notes",
            ContentValues().apply {
                put("archived", 0)
                put("workspace", targetWorkspace)
                put("heading", unique)
                put("heading_key", headingKey(unique))
                put("updated", DiaryDates.nowServerStamp())
            },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun archiveNotes(workspace: String): List<NoteSummary> = readableDatabase.rawQuery(
        """
        SELECT $summaryColumns, f.name AS folder_name
        FROM notes n
        LEFT JOIN folders f ON f.id = n.folder_id
        WHERE n.workspace = ? AND n.archived = 1 AND n.trashed = 0
        ORDER BY n.updated DESC, n.id DESC
        """.trimIndent(),
        arrayOf(workspace),
    ).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.toSummary()) }
    }

    fun trashNotes(workspace: String): List<TrashNote> = readableDatabase.rawQuery(
        """
        SELECT n.id, n.heading, n.type, n.tags, n.folder_id, n.workspace,
               n.updated, n.created, n.icon, n.icon_color, f.name AS folder_name
        FROM notes n
        LEFT JOIN folders f ON f.id = n.folder_id
        WHERE n.workspace = ? AND n.trashed = 1
        ORDER BY n.trashed_at DESC, n.id DESC
        """.trimIndent(),
        arrayOf(workspace),
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    TrashNote(
                        id = cursor.getInt(cursor.getColumnIndexOrThrow("id")),
                        heading = cursor.getString(cursor.getColumnIndexOrThrow("heading")),
                        type = cursor.getString(cursor.getColumnIndexOrThrow("type")),
                        tags = cursor.getString(cursor.getColumnIndexOrThrow("tags")),
                        folder = cursor.getStringOrNull("folder_name"),
                        folderId = cursor.getIntOrNull("folder_id"),
                        workspace = cursor.getString(cursor.getColumnIndexOrThrow("workspace")),
                        updated = cursor.getString(cursor.getColumnIndexOrThrow("updated")),
                        created = cursor.getString(cursor.getColumnIndexOrThrow("created")),
                        icon = cursor.getStringOrNull("icon"),
                        iconColor = cursor.getStringOrNull("icon_color"),
                    ),
                )
            }
        }
    }

    fun emptyTrash(workspace: String) {
        writableDatabase.delete("notes", "workspace = ? AND trashed = 1", arrayOf(workspace))
    }

    fun restoreTrashed(id: Int) {
        setTrashed(id, false)
    }

    fun deleteNotePermanently(id: Int) {
        writableDatabase.delete("notes", "id = ?", arrayOf(id.toString()))
    }

    fun renameTag(workspace: String, oldName: String, newName: String) {
        updateTags(workspace) { tags ->
            tags.map { if (it.equals(oldName, ignoreCase = true)) newName.trim() else it }
                .filter { it.isNotBlank() }
        }
    }

    fun deleteTag(workspace: String, tag: String) {
        updateTags(workspace) { tags -> tags.filterNot { it.equals(tag, ignoreCase = true) } }
    }

    private fun updateTags(workspace: String, transform: (List<String>) -> List<String>) {
        val rows = readableDatabase.query(
            "notes INDEXED BY idx_notes_list_cover",
            arrayOf("id", "tags"),
            "workspace = ?",
            arrayOf(workspace),
            null,
            null,
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursor.getInt(0) to splitTags(cursor.getString(1)))
                }
            }
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            rows.forEach { (id, current) ->
                val next = transform(current)
                if (next != current) {
                    db.update(
                        "notes",
                        ContentValues().apply { put("tags", next.joinToString(", ")) },
                        "id = ?",
                        arrayOf(id.toString()),
                    )
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun tasklistNotes(workspace: String): List<Note> = readableDatabase.rawQuery(
        """
        SELECT n.*, f.name AS folder_name
        FROM notes n
        LEFT JOIN folders f ON f.id = n.folder_id
        WHERE n.workspace = ? AND n.type = 'tasklist' AND n.archived = 0 AND n.trashed = 0
        ORDER BY n.updated DESC, n.id DESC
        """.trimIndent(),
        arrayOf(workspace),
    ).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.toNote()) }
    }

    /**
     * Task-list notes plus ordinary notes whose body contains checkboxes.
     */
    fun notesWithTasks(workspace: String): List<Note> = readableDatabase.rawQuery(
        """
        SELECT n.*, f.name AS folder_name
        FROM notes n
        LEFT JOIN folders f ON f.id = n.folder_id
        WHERE n.workspace = ? AND n.archived = 0 AND n.trashed = 0
          AND (
            n.type = 'tasklist'
            OR instr(n.content, '[ ]') > 0
            OR instr(n.content, '[x]') > 0
            OR instr(n.content, '[X]') > 0
            OR instr(lower(n.content), '<input') > 0
          )
        ORDER BY n.updated DESC, n.id DESC
        """.trimIndent(),
        arrayOf(workspace),
    ).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.toNote()) }
    }

    fun toggleChecklistItem(noteId: Int, taskIndex: Int): Boolean {
        val current = note(noteId) ?: return false
        val next = ChecklistParser.toggle(current.type, current.content, taskIndex)
        if (next == current.content) return false
        updateNoteContent(noteId, next)
        return true
    }

    fun duplicateFolder(workspace: String, folderId: Int): Folder? {
        val source = folders(workspace).firstOrNull { it.id == folderId } ?: return null
        val copy = createFolder(workspace, "${source.name} ${I18n.translate("(копия)")}", source.parentId, source.isDiary) ?: return null
        updateFolderIcon(workspace, copy.id, source.icon)
        updateFolderColor(workspace, copy.id, source.color ?: source.colorHex)
        notes(workspace)
            .filter { it.folderId == folderId }
            .forEach { summary ->
                val note = note(summary.id) ?: return@forEach
                val created = createNote(workspace, note.type, copy.id, note.heading, note.content)
                writableDatabase.update(
                    "notes",
                    ContentValues().apply {
                        put("tags", note.tags)
                        put("icon", note.icon)
                        put("icon_color", note.iconColor)
                        put("color", note.color)
                        put("color_hex", note.colorHex)
                        put("title_color", note.titleColor)
                        put("title_size", note.titleSize)
                        put("content_width", note.contentWidth)
                    },
                    "id = ?",
                    arrayOf(created.id.toString()),
                )
            }
        return copy
    }

    fun reorderFolder(workspace: String, folderId: Int, targetId: Int, position: String) {
        val siblings = folders(workspace).filter { it.parentId == folders(workspace).firstOrNull { f -> f.id == folderId }?.parentId }
        val source = siblings.firstOrNull { it.id == folderId } ?: return
        val target = siblings.firstOrNull { it.id == targetId } ?: return
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.update(
                "folders",
                ContentValues().apply { put("display_order", target.displayOrder) },
                "id = ? AND workspace = ?",
                arrayOf(source.id.toString(), workspace),
            )
            db.update(
                "folders",
                ContentValues().apply { put("display_order", source.displayOrder) },
                "id = ? AND workspace = ?",
                arrayOf(target.id.toString(), workspace),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun reorderNote(noteId: Int, targetNoteId: Int, position: String) {
        val source = note(noteId) ?: return
        val target = note(targetNoteId) ?: return
        writableDatabase.update(
            "notes",
            ContentValues().apply { put("display_order", target.displayOrder) },
            "id = ?",
            arrayOf(source.id.toString()),
        )
        writableDatabase.update(
            "notes",
            ContentValues().apply { put("display_order", source.displayOrder) },
            "id = ?",
            arrayOf(target.id.toString()),
        )
    }

    fun moveNote(id: Int, folderId: Int?) {
        val current = note(id) ?: return
        val unique = if (folderId == current.folderId) {
            current.heading
        } else {
            uniqueHeading(current.workspace.orEmpty(), folderId, current.heading, excludeId = id)
        }
        writableDatabase.update(
            "notes",
            ContentValues().apply {
                put("heading", unique)
                put("heading_key", headingKey(unique))
                if (folderId != null) put("folder_id", folderId) else putNull("folder_id")
                put("updated", DiaryDates.nowServerStamp())
            },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun deleteNote(id: Int) {
        writableDatabase.delete("notes", "id = ?", arrayOf(id.toString()))
    }

    fun tags(workspace: String): List<String> {
        val seen = linkedSetOf<String>()
        readableDatabase.query(
            "notes INDEXED BY idx_notes_list_cover",
            arrayOf("tags"),
            "workspace = ?",
            arrayOf(workspace),
            null,
            null,
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                seen += splitTags(cursor.getString(0))
            }
        }
        return seen.sortedBy { it.lowercase() }
    }

    fun search(workspace: String, query: String): List<NoteSummary> {
        val terms = SearchText.terms(query)
        if (terms.isEmpty()) return emptyList()
        return readableDatabase.rawQuery(
            """
            SELECT $summaryColumns, n.content, f.name AS folder_name
            FROM notes n
            LEFT JOIN folders f ON f.id = n.folder_id
            WHERE n.workspace = ? AND n.archived = 0 AND n.trashed = 0
            ORDER BY n.updated DESC, n.id DESC
            """.trimIndent(),
            arrayOf(workspace),
        ).use { cursor ->
            val contentIndex = cursor.getColumnIndexOrThrow("content")
            buildList {
                while (cursor.moveToNext() && size < 200) {
                    val summary = cursor.toSummary()
                    val haystack = SearchText.haystack(
                        summary.type,
                        summary.heading,
                        summary.tags,
                        cursor.getString(contentIndex).orEmpty(),
                    )
                    if (SearchText.matches(haystack, query)) add(summary)
                }
            }
        }
    }

    fun attachments(noteId: Int): List<Attachment> = readableDatabase.query(
        "attachments",
        null,
        "note_id = ?",
        arrayOf(noteId.toString()),
        null,
        null,
        "uploaded_at, rowid",
    ).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.toAttachment()) }
    }

    fun attachment(id: String): Attachment? = readableDatabase.query(
        "attachments",
        null,
        "id = ?",
        arrayOf(id),
        null,
        null,
        null,
        "1",
    ).use { cursor ->
        if (!cursor.moveToFirst()) null else cursor.toAttachment()
    }

    fun attachmentFile(id: String): File? {
        val relative = readableDatabase.query(
            "attachments",
            arrayOf("file_path"),
            "id = ?",
            arrayOf(id),
            null,
            null,
            null,
            "1",
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: return null
        return File(appContext.filesDir, relative).takeIf { it.isFile }
    }

    fun addAttachmentFromFile(noteId: Int, source: File, mime: String): Attachment? = runCatching {
        val displayName = source.name.ifBlank { "file" }
        val safe = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
        val id = "${UUID.randomUUID().toString().replace("-", "")}_$safe"
        val target = File(attachmentsRoot(), id)
        source.copyTo(target, overwrite = true)
        insertAttachment(
            id = id,
            noteId = noteId,
            filename = displayName,
            originalFilename = displayName,
            fileType = mime,
            fileSize = target.length(),
            filePath = "attachments/$id",
        )
    }.getOrNull()

    fun saveAttachmentBytes(
        noteId: Int,
        id: String,
        filename: String,
        displayName: String,
        mime: String,
        bytes: ByteArray,
    ): Attachment? = runCatching {
        val safeId = id.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(attachmentsRoot(), safeId)
        target.writeBytes(bytes)
        insertAttachment(
            id = safeId,
            noteId = noteId,
            filename = filename,
            originalFilename = displayName,
            fileType = mime,
            fileSize = target.length(),
            filePath = "attachments/$safeId",
        )
    }.getOrNull()

    fun saveAttachmentFromFile(
        noteId: Int,
        id: String,
        source: File,
        filename: String,
        displayName: String,
        mime: String,
    ): Attachment? = runCatching {
        val safeId = id.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(attachmentsRoot(), safeId)
        source.copyTo(target, overwrite = true)
        insertAttachment(
            id = safeId,
            noteId = noteId,
            filename = filename,
            originalFilename = displayName,
            fileType = mime,
            fileSize = target.length(),
            filePath = "attachments/$safeId",
        )
    }.getOrNull()

    fun attachmentsDirectory(): File = attachmentsRoot()

    fun replaceAttachmentsFromDirectory(source: File) {
        val root = attachmentsRoot()
        root.parentFile?.mkdirs()
        val old = File(root.parentFile, "${root.name}.old-${System.currentTimeMillis()}")
        var moved = false
        if (root.exists()) {
            if (!root.renameTo(old)) throw java.io.IOException("Не удалось подготовить папку вложений")
            moved = true
        }
        try {
            if (source.isDirectory) {
                source.listFiles()?.forEach { child ->
                    child.copyRecursively(File(root, child.name), overwrite = true)
                }
            }
            root.mkdirs()
            if (moved) old.deleteRecursively()
        } catch (error: Throwable) {
            root.deleteRecursively()
            if (moved && old.exists()) old.renameTo(root)
            throw error
        }
    }

    fun backupCounts(): Map<String, Int> = listOf(
        "workspaces",
        "folders",
        "notes",
        "attachments",
        "snapshots",
    ).associateWith { table ->
        readableDatabase.rawQuery("SELECT COUNT(*) FROM \"$table\"", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    fun forEachNoteForBackup(block: (Note, archived: Boolean, trashed: Boolean) -> Unit) {
        readableDatabase.rawQuery(
            """
            SELECT n.*, f.name AS folder_name
            FROM notes n
            LEFT JOIN folders f ON f.id = n.folder_id
            ORDER BY n.id
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                block(
                    cursor.toNote(),
                    cursor.getInt(cursor.getColumnIndexOrThrow("archived")) == 1,
                    cursor.getInt(cursor.getColumnIndexOrThrow("trashed")) == 1,
                )
            }
        }
    }

    fun forEachAttachmentForBackup(block: (Attachment) -> Unit) {
        readableDatabase.query(
            "attachments",
            null,
            null,
            null,
            null,
            null,
            "note_id, uploaded_at, rowid",
        ).use { cursor ->
            while (cursor.moveToNext()) block(cursor.toAttachment())
        }
    }

    /**
     * Writes a consistent, standalone copy of every local table. The original
     * backup keeps a SQL dump, but a real SQLite copy is safer to restore:
     * every row, including revisions and trashed notes, is present.
     */
    fun exportDatabaseSnapshot(target: File) {
        target.parentFile?.mkdirs()
        target.delete()
        val db = writableDatabase
        var attached = false
        try {
            db.execSQL("ATTACH DATABASE ? AS backup", arrayOf(target.absolutePath))
            attached = true
            db.beginTransaction()
            try {
                tableNames(db, "main").forEach { table ->
                    db.execSQL(
                        "CREATE TABLE backup.\"${escapeSqlName(table)}\" AS " +
                            "SELECT * FROM main.\"${escapeSqlName(table)}\"",
                    )
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } catch (_: Throwable) {
            target.delete()
        } finally {
            if (attached) runCatching { db.execSQL("DETACH DATABASE backup") }
        }
        if (!target.isFile || target.length() == 0L) {
            // Old Android SQLite builds can reject writing to an attached
            // database inside a transaction. Checkpoint WAL and copy the file
            // instead; this backup is only read by the same app.
            target.delete()
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
            val source = appContext.getDatabasePath("poznote-local.db")
            if (!source.isFile) throw java.io.IOException("Локальная база не найдена")
            source.copyTo(target, overwrite = true)
        }
    }

    fun validateDatabaseSnapshot(source: File) {
        if (!source.isFile || source.length() == 0L) {
            throw IllegalArgumentException("Файл базы резервной копии отсутствует")
        }
        val db = SQLiteDatabase.openDatabase(
            source.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY,
        )
        try {
            val check = db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else ""
            }
            if (!check.equals("ok", ignoreCase = true)) {
                throw IllegalArgumentException("Повреждённая база в резервной копии")
            }
            val required = setOf("workspaces", "folders", "notes", "attachments", "snapshots")
            val present = tableNames(db, "main").toSet()
            if (!present.containsAll(required)) {
                throw IllegalArgumentException("В резервной копии нет обязательных таблиц")
            }
        } finally {
            db.close()
        }
    }

    fun restoreDatabaseSnapshot(source: File) {
        validateDatabaseSnapshot(source)
        val db = writableDatabase
        db.execSQL("ATTACH DATABASE ? AS backup", arrayOf(source.absolutePath))
        try {
            val mainTables = tableNames(db, "main")
            val backupTables = tableNames(db, "backup").toSet()
            db.beginTransaction()
            try {
                mainTables.forEach { table ->
                    db.execSQL("DELETE FROM main.\"${escapeSqlName(table)}\"")
                }
                mainTables.forEach { table ->
                    if (table !in backupTables) return@forEach
                    val mainColumns = columnNames(db, "main", table)
                    val backupColumns = columnNames(db, "backup", table).toSet()
                    val common = mainColumns.filter { it in backupColumns }
                    if (common.isEmpty()) return@forEach
                    val columns = common.joinToString(", ") { "\"${escapeSqlName(it)}\"" }
                    db.execSQL(
                        "INSERT INTO main.\"${escapeSqlName(table)}\" ($columns) " +
                            "SELECT $columns FROM backup.\"${escapeSqlName(table)}\"",
                    )
                }
                runCatching { db.execSQL("DELETE FROM main.sqlite_sequence") }
                // A backup made before the Markdown-only model can still hold
                // rich-text notes; convert them as a 7.x restore does.
                convertRichTextNotesToMarkdown(db)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } finally {
            runCatching { db.execSQL("DETACH DATABASE backup") }
        }
    }

    private fun tableNames(db: SQLiteDatabase, schema: String): List<String> =
        db.rawQuery(
            "SELECT name FROM $schema.sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'",
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.getString(0))
            }
        }

    private fun columnNames(db: SQLiteDatabase, schema: String, table: String): List<String> =
        db.rawQuery(
            "PRAGMA $schema.table_info(\"${escapeSqlName(table)}\")",
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.getString(cursor.getColumnIndexOrThrow("name")))
            }
        }

    private fun escapeSqlName(value: String): String = value.replace("\"", "\"\"")

    fun deleteAttachment(noteId: Int, id: String) {
        attachmentFile(id)?.delete()
        writableDatabase.delete(
            "attachments",
            "id = ? AND note_id = ?",
            arrayOf(id, noteId.toString()),
        )
    }

    fun moveAttachment(noteId: Int, id: String, targetNoteId: Int) {
        writableDatabase.update(
            "attachments",
            ContentValues().apply { put("note_id", targetNoteId) },
            "id = ? AND note_id = ?",
            arrayOf(id, noteId.toString()),
        )
    }

    private fun attachmentsRoot(): File =
        File(appContext.filesDir, "attachments").apply { mkdirs() }

    private fun insertAttachment(
        id: String,
        noteId: Int,
        filename: String,
        originalFilename: String?,
        fileType: String?,
        fileSize: Long,
        filePath: String,
    ): Attachment {
        writableDatabase.insertWithOnConflict(
            "attachments",
            null,
            ContentValues().apply {
                put("id", id)
                put("note_id", noteId)
                put("filename", filename)
                put("original_filename", originalFilename)
                put("file_type", fileType)
                put("file_size", fileSize)
                put("uploaded_at", DiaryDates.nowServerStamp())
                put("file_path", filePath)
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
        return Attachment(
            id = id,
            filename = filename,
            originalFilename = originalFilename,
            fileSize = fileSize,
            fileType = fileType,
            uploadedAt = DiaryDates.nowServerStamp(),
        )
    }

    private fun android.database.Cursor.toAttachment(): Attachment = Attachment(
        id = getString(getColumnIndexOrThrow("id")),
        filename = getString(getColumnIndexOrThrow("filename")),
        originalFilename = getStringOrNull("original_filename"),
        fileSize = getLong(getColumnIndexOrThrow("file_size")),
        fileType = getStringOrNull("file_type"),
        uploadedAt = getStringOrNull("uploaded_at"),
    )

    fun snapshots(noteId: Int): List<Snapshot> = readableDatabase.query(
        "snapshots",
        null,
        "note_id = ?",
        arrayOf(noteId.toString()),
        null,
        null,
        "created_ms DESC, rowid DESC",
    ).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.toSnapshot()) }
    }

    fun snapshot(noteId: Int, snapshotKey: String): Snapshot? = readableDatabase.query(
        "snapshots",
        null,
        "note_id = ? AND snapshot_key = ?",
        arrayOf(noteId.toString(), snapshotKey),
        null,
        null,
        null,
        "1",
    ).use { cursor ->
        if (!cursor.moveToFirst()) null else cursor.toSnapshot()
    }

    fun createSnapshot(noteId: Int, manual: Boolean = true): Snapshot? {
        val current = note(noteId) ?: return null
        insertSnapshot(current, manual)
        return snapshots(noteId).firstOrNull()
    }

    fun deleteSnapshot(noteId: Int, snapshotKey: String) {
        writableDatabase.delete(
            "snapshots",
            "note_id = ? AND snapshot_key = ?",
            arrayOf(noteId.toString(), snapshotKey),
        )
    }

    fun restoreSnapshot(noteId: Int, snapshotKey: String): Note? {
        val saved = snapshot(noteId, snapshotKey) ?: return null
        val current = note(noteId)
        if (current != null) snapshotIfDue(current)
        val heading = if (current == null) {
            saved.heading.orEmpty()
        } else {
            uniqueHeading(
                workspace = current.workspace.orEmpty(),
                folderId = current.folderId,
                heading = saved.heading.orEmpty(),
                excludeId = noteId,
            )
        }
        writableDatabase.update(
            "notes",
            ContentValues().apply {
                put("heading", heading)
                put("heading_key", headingKey(heading))
                put("content", saved.content.orEmpty())
                put("tags", saved.tags.orEmpty())
                put("type", saved.type.ifBlank { "note" })
                if (saved.type == "tasklist") put("content", saved.content.orEmpty())
                put("updated", DiaryDates.nowServerStamp())
            },
            "id = ?",
            arrayOf(noteId.toString()),
        )
        return note(noteId)
    }

    fun currentContentHash(noteId: Int): String? =
        note(noteId)?.content?.let { hashContent(it) }

    private fun snapshotIfDue(current: Note) {
        val latest = readableDatabase.query(
            "snapshots",
            arrayOf("created_ms", "content_hash"),
            "note_id = ?",
            arrayOf(current.id.toString()),
            null,
            null,
            "created_ms DESC, rowid DESC",
            "1",
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) to cursor.getString(1) else null
        }
        val hash = hashContent(current.content)
        if (latest != null && (latest.second == hash || System.currentTimeMillis() - latest.first < 60_000L)) {
            return
        }
        insertSnapshot(current, manual = false)
    }

    private fun insertSnapshot(current: Note, manual: Boolean) {
        val now = System.currentTimeMillis()
        val hash = hashContent(current.content)
        writableDatabase.insertWithOnConflict(
            "snapshots",
            null,
            ContentValues().apply {
                put("snapshot_key", UUID.randomUUID().toString())
                put("note_id", current.id)
                put("heading", current.heading)
                put("tags", current.tags)
                put("type", current.type)
                put("content", current.content)
                put("created_at", DiaryDates.nowServerStamp())
                put("created_ms", now)
                put("manual", if (manual) 1 else 0)
                put("origin", if (manual) "manual" else "local")
                put("content_hash", hash)
                put("size", current.content.toByteArray().size)
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
        writableDatabase.execSQL(
            """
            DELETE FROM snapshots
            WHERE note_id = ? AND snapshot_key NOT IN (
                SELECT snapshot_key FROM snapshots
                WHERE note_id = ?
                ORDER BY created_ms DESC, rowid DESC
                LIMIT 100
            )
            """.trimIndent(),
            arrayOf(current.id.toString(), current.id.toString()),
        )
    }

    private fun android.database.Cursor.toSnapshot(): Snapshot {
        val created = getStringOrNull("created_at")
        val display = DiaryDates.displayDateTime(created)
        return Snapshot(
            snapshotKey = getString(getColumnIndexOrThrow("snapshot_key")),
            date = display,
            heading = getStringOrNull("heading"),
            tags = getStringOrNull("tags"),
            type = getStringOrNull("type") ?: "note",
            manual = getInt(getColumnIndexOrThrow("manual")) == 1,
            origin = getStringOrNull("origin"),
            createdAt = display,
            contentHash = getStringOrNull("content_hash"),
            size = getInt(getColumnIndexOrThrow("size")),
            content = getStringOrNull("content"),
        )
    }

    private fun hashContent(content: String): String = MessageDigest.getInstance("SHA-256")
        .digest(content.toByteArray())
        .joinToString("") { "%02x".format(it) }

    private fun nextOrder(table: String, workspace: String? = null, parentId: Int? = null): Int {
        val selection: String?
        val args: Array<String>?
        if (workspace == null) {
            selection = null
            args = null
        } else {
            val parentColumn = if (table == "folders") "parent_id" else "folder_id"
            selection = buildString {
                append("workspace = ?")
                if (parentId != null) append(" AND $parentColumn = ?")
            }
            args = if (parentId != null) arrayOf(workspace, parentId.toString()) else arrayOf(workspace)
        }
        readableDatabase.query(
            table,
            arrayOf("MAX(display_order)"),
            selection,
            args,
            null,
            null,
            null,
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) + 1 else 1
        }
    }

    private fun android.database.Cursor.getStringOrNull(name: String): String? {
        val index = getColumnIndexOrThrow(name)
        return if (isNull(index)) null else getString(index)
    }

    private fun android.database.Cursor.getIntOrNull(name: String): Int? {
        val index = getColumnIndexOrThrow(name)
        return if (isNull(index)) null else getInt(index)
    }

    private fun android.database.Cursor.toSummary(): NoteSummary {
        val folderId = getIntOrNull("folder_id")
        return NoteSummary(
            id = getInt(getColumnIndexOrThrow("id")),
            heading = getString(getColumnIndexOrThrow("heading")),
            type = getString(getColumnIndexOrThrow("type")),
            tags = getString(getColumnIndexOrThrow("tags")),
            folder = getStringOrNull("folder_name"),
            folderId = folderId,
            workspace = getString(getColumnIndexOrThrow("workspace")),
            updated = getString(getColumnIndexOrThrow("updated")),
            created = getString(getColumnIndexOrThrow("created")),
            favorite = getInt(getColumnIndexOrThrow("favorite")),
            pinned = getInt(getColumnIndexOrThrow("pinned")),
            icon = getStringOrNull("icon"),
            iconColor = getStringOrNull("icon_color"),
            color = getStringOrNull("color"),
            colorHex = getStringOrNull("color_hex"),
            contentWidth = getIntOrNull("content_width"),
            titleColor = getStringOrNull("title_color"),
            titleSize = getIntOrNull("title_size"),
            displayOrder = getInt(getColumnIndexOrThrow("display_order")),
        )
    }

    private fun android.database.Cursor.toNote(): Note {
        val folderId = getIntOrNull("folder_id")
        return Note(
            id = getInt(getColumnIndexOrThrow("id")),
            heading = getString(getColumnIndexOrThrow("heading")),
            workspace = getString(getColumnIndexOrThrow("workspace")),
            type = getString(getColumnIndexOrThrow("type")),
            tags = getString(getColumnIndexOrThrow("tags")),
            folder = getStringOrNull("folder_name"),
            folderId = folderId,
            favorite = getInt(getColumnIndexOrThrow("favorite")),
            pinned = getInt(getColumnIndexOrThrow("pinned")),
            icon = getStringOrNull("icon"),
            iconColor = getStringOrNull("icon_color"),
            color = getStringOrNull("color"),
            colorHex = getStringOrNull("color_hex"),
            created = getString(getColumnIndexOrThrow("created")),
            updated = getString(getColumnIndexOrThrow("updated")),
            contentWidth = getIntOrNull("content_width"),
            titleColor = getStringOrNull("title_color"),
            titleSize = getIntOrNull("title_size"),
            displayOrder = getInt(getColumnIndexOrThrow("display_order")),
            locked = getInt(getColumnIndexOrThrow("locked")) == 1,
            content = getString(getColumnIndexOrThrow("content")),
        )
    }

    private fun splitTags(value: String?): List<String> =
        value.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }

    companion object {
        const val LOCAL_SERVER_ROOT = "http://poznote.local"
        private const val DB_VERSION = 2
    }
}
