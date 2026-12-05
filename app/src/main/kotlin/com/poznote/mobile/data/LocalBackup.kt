package com.poznote.mobile.data

import android.content.Context
import com.poznote.mobile.BuildConfig
import com.poznote.mobile.notifications.ReminderScheduler
import com.poznote.mobile.ui.theme.AppTheme
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Complete local backup and restore.
 *
 * The archive follows the same idea as Poznote's complete backup: a database,
 * note files, attachments and a browsable index. Extra local-only settings and
 * reminders live in local-settings.json, and the raw SQLite copy is used by
 * the app for a true replace-everything restore.
 */
class LocalBackup(
    private val context: Context,
    private val store: LocalStore,
    private val session: SessionStore,
    private val cache: FileCache,
) {
    data class Stats(
        val workspaces: Int = 0,
        val folders: Int = 0,
        val notes: Int = 0,
        val attachments: Int = 0,
        val snapshots: Int = 0,
    )

    companion object {
        const val FORMAT = "poznote-mobile-local-backup"
        const val VERSION = 1
        const val MANIFEST = "local-backup.json"
        const val SETTINGS = "local-settings.json"
        const val DATABASE = "database/poznote_local.db"

        fun isFullBackup(file: File): Boolean = runCatching {
            ZipFile(file).use { zip ->
                val entry = zip.getEntry(MANIFEST) ?: return@use false
                val text = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                JSONObject(text).optString("format") == FORMAT
            }
        }.getOrDefault(false)
    }

    fun export(target: File) {
        target.parentFile?.mkdirs()
        target.delete()
        val timestamp = System.currentTimeMillis()
        val dbFile = File(context.cacheDir, "backups/backup-$timestamp.db")
        dbFile.parentFile?.mkdirs()
        try {
            store.exportDatabaseSnapshot(dbFile)
            val counts = store.backupCounts()
            val indexRows = mutableListOf<IndexRow>()
            val folderMaps = mutableMapOf<String, Map<Int, Folder>>()
            store.workspaces().forEach { workspace ->
                folderMaps[workspace.name] = store.folders(workspace.name).associateBy { it.id }
            }

            ZipOutputStream(BufferedOutputStream(target.outputStream())).use { zip ->
                addText(
                    zip,
                    MANIFEST,
                    JSONObject().apply {
                        put("format", FORMAT)
                        put("version", VERSION)
                        put("created_at", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date()))
                        put("app", "PozNote Mobile")
                        put("app_version", BuildConfig.VERSION_NAME)
                        put(
                            "counts",
                            JSONObject().apply {
                                put("workspaces", counts["workspaces"] ?: 0)
                                put("folders", counts["folders"] ?: 0)
                                put("notes", counts["notes"] ?: 0)
                                put("attachments", counts["attachments"] ?: 0)
                                put("snapshots", counts["snapshots"] ?: 0)
                            },
                        )
                    }.toString(2),
                )
                addFile(zip, DATABASE, dbFile)

                store.forEachNoteForBackup { note, archived, trashed ->
                    val extension = when (note.type) {
                        "markdown" -> "md"
                        "tasklist" -> "json"
                        else -> "html"
                    }
                    val content = if (extension == "html" || extension == "md") {
                        localizeAttachmentUrls(note.content)
                    } else {
                        note.content
                    }
                    addText(zip, "entries/${note.id}.$extension", content)
                    val workspace = note.workspace.orEmpty().ifBlank { "Default" }
                    val folders = folderMaps[workspace].orEmpty()
                    indexRows += IndexRow(
                        id = note.id,
                        heading = note.heading,
                        workspace = workspace,
                        folder = folderPath(folders, note.folderId),
                        extension = extension,
                        tags = note.tags,
                        archived = archived,
                        trashed = trashed,
                    )
                }

                val addedAttachments = mutableSetOf<String>()
                store.forEachAttachmentForBackup { attachment ->
                    if (!addedAttachments.add(attachment.id)) return@forEachAttachmentForBackup
                    val file = store.attachmentFile(attachment.id) ?: return@forEachAttachmentForBackup
                    if (file.isFile) addFile(zip, "attachments/${attachment.id}", file)
                }

                addText(zip, SETTINGS, settingsJson().toString(2))
                addText(zip, "index.html", indexHtml(indexRows, counts))
                addText(
                    zip,
                    "README.txt",
                    """
                    PozNote Mobile — полная локальная резервная копия
                    
                    Содержимое:
                    - database/poznote_local.db — все пространства, папки, заметки,
                      архив, корзина и история версий;
                    - entries/ — заметки в виде отдельных файлов;
                    - attachments/ — вложения;
                    - local-settings.json — тема, язык, сортировка, избранные папки,
                      Kanban и локальные напоминания;
                    - index.html — оглавление для чтения без приложения.
                    
                    Восстанавливать через «Настройки → Данные → Восстановить из копии».
                    """.trimIndent(),
                )
            }
        } finally {
            dbFile.delete()
        }
    }

    fun restore(file: File): Stats {
        val tempRoot = File(context.cacheDir, "restores/${System.currentTimeMillis()}")
            .apply { mkdirs() }
        val attachmentsDir = File(tempRoot, "attachments").apply { mkdirs() }
        var manifest: JSONObject? = null
        var settings: JSONObject? = null
        var dbFile: File? = null
        try {
            ZipInputStream(file.inputStream().buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }
                    val name = entry.name.replace('\\', '/').trimStart('/')
                    when {
                        name == MANIFEST -> {
                            val text = zip.readBytes().toString(Charsets.UTF_8)
                            manifest = JSONObject(text)
                        }
                        name == SETTINGS -> {
                            settings = JSONObject(zip.readBytes().toString(Charsets.UTF_8))
                        }
                        name == DATABASE -> {
                            val target = File(tempRoot, "backup.db")
                            target.outputStream().buffered().use { output -> zip.copyTo(output) }
                            dbFile = target
                        }
                        name.startsWith("attachments/") &&
                            !name.endsWith("poznote_attachments_metadata.json") -> {
                            val fileName = name.substringAfterLast('/')
                            if (fileName.isNotBlank() && fileName != "." && fileName != "..") {
                                File(attachmentsDir, fileName).outputStream().buffered().use { output ->
                                    zip.copyTo(output)
                                }
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }

            val info = manifest ?: throw IllegalArgumentException("В архиве нет манифеста резервной копии")
            if (info.optString("format") != FORMAT) {
                throw IllegalArgumentException("Неизвестный формат резервной копии")
            }
            val database = dbFile ?: throw IllegalArgumentException("В архиве нет базы данных")
            store.validateDatabaseSnapshot(database)
            store.restoreDatabaseSnapshot(database)
            store.replaceAttachmentsFromDirectory(attachmentsDir)
            settings?.let(::applySettings)
            ReminderScheduler.rescheduleStored(context)

            val counts = info.optJSONObject("counts")
            return Stats(
                workspaces = counts?.optInt("workspaces") ?: 0,
                folders = counts?.optInt("folders") ?: 0,
                notes = counts?.optInt("notes") ?: 0,
                attachments = counts?.optInt("attachments") ?: 0,
                snapshots = counts?.optInt("snapshots") ?: 0,
            )
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    private data class IndexRow(
        val id: Int,
        val heading: String,
        val workspace: String,
        val folder: String,
        val extension: String,
        val tags: String,
        val archived: Boolean,
        val trashed: Boolean,
    )

    private fun settingsJson(): JSONObject = JSONObject().apply {
        put("theme", session.theme.name)
        put("day_theme", session.dayTheme.name)
        put("night_theme", session.nightTheme.name)
        put("server_theme", session.serverTheme.name)
        put("code_block_line_numbers", session.codeBlockLineNumbers)
        put("code_block_word_wrap", session.codeBlockWordWrap)
        put("note_sort", session.noteSort)
        put("language_mode", session.languageMode)
        put("manual_language", session.manualLanguage ?: JSONObject.NULL)
        put("server_language", session.serverLanguage ?: JSONObject.NULL)
        put("app_update_auto", session.autoAppUpdateCheck)
        put("app_update_notice_version", session.lastAppUpdateNoticeVersion ?: JSONObject.NULL)
        put("app_update_notice_at", session.lastAppUpdateNoticeAt)
        put("last_workspace", session.lastWorkspace ?: JSONObject.NULL)
        put("kanban_completed", JSONArray(session.kanbanCompleted.toList()))
        put("pinned_folders", JSONArray(session.pinnedFolders.toList()))
        put("favorite_folders", JSONArray(session.favoriteFolders.toList()))
        put("tag_colors", JSONObject(cache.loadTagColors()))
        val reminderPrefs = context.getSharedPreferences("poznote.reminders", Context.MODE_PRIVATE)
        val reminders = JSONObject()
        reminderPrefs.all.forEach { (key, value) ->
            if (key.startsWith("local_") && value is String) reminders.put(key, value)
        }
        put("reminders", reminders)
    }

    private fun applySettings(obj: JSONObject) {
        session.theme = AppTheme.fromName(obj.optString("theme"))
        session.dayTheme = AppTheme.concreteFromName(obj.optString("day_theme"), AppTheme.SEPIA)
        session.nightTheme = AppTheme.concreteFromName(obj.optString("night_theme"), AppTheme.BLACK)
        session.serverTheme = AppTheme.concreteFromName(obj.optString("server_theme"), AppTheme.SEPIA)
        session.codeBlockLineNumbers = obj.optBoolean("code_block_line_numbers", false)
        session.codeBlockWordWrap = obj.optBoolean("code_block_word_wrap", true)
        obj.optString("note_sort").takeIf { it.isNotBlank() }?.let { session.noteSort = it }
        obj.optString("language_mode").takeIf { it.isNotBlank() }?.let { session.languageMode = it }
        session.manualLanguage = obj.optString("manual_language")
            .takeIf { it.isNotBlank() && it != "null" }
        session.serverLanguage = obj.optString("server_language")
            .takeIf { it.isNotBlank() && it != "null" }
        session.autoAppUpdateCheck = obj.optBoolean("app_update_auto", true)
        session.lastAppUpdateNoticeVersion = obj.optString("app_update_notice_version")
            .takeIf { it.isNotBlank() && it != "null" }
        session.lastAppUpdateNoticeAt = obj.optLong("app_update_notice_at", 0L)
        session.lastWorkspace = obj.optString("last_workspace")
            .takeIf { it.isNotBlank() && it != "null" }
        session.kanbanCompleted = obj.optJSONArray("kanban_completed").toIntSet()
        session.pinnedFolders = obj.optJSONArray("pinned_folders").toIntSet()
        session.favoriteFolders = obj.optJSONArray("favorite_folders").toIntSet()

        val colors = mutableMapOf<String, String>()
        obj.optJSONObject("tag_colors")?.let { tagColors ->
            tagColors.keys().forEach { key ->
                colors[key] = tagColors.optString(key)
            }
        }
        cache.saveTagColors(colors)

        val prefs = context.getSharedPreferences("poznote.reminders", Context.MODE_PRIVATE)
        val edit = prefs.edit()
        prefs.all.keys.filter { it.startsWith("local_") }.forEach(edit::remove)
        obj.optJSONObject("reminders")?.let { reminders ->
            reminders.keys().forEach { key ->
                if (key.startsWith("local_")) {
                    edit.putString(key, reminders.optString(key))
                }
            }
        }
        edit.apply()
    }

    private fun JSONArray?.toIntSet(): Set<Int> {
        if (this == null) return emptySet()
        return buildSet {
            for (index in 0 until length()) {
                optInt(index).takeIf { it > 0 }?.let(::add)
            }
        }
    }

    private fun folderPath(folders: Map<Int, Folder>, folderId: Int?): String {
        if (folderId == null) return "Без папки"
        val parts = mutableListOf<String>()
        var current = folders[folderId]
        var guard = 0
        while (current != null && guard < 64) {
            parts.add(0, current.name)
            current = current.parentId?.let(folders::get)
            guard++
        }
        return parts.joinToString("/").ifBlank { "Без папки" }
    }

    private fun indexHtml(rows: List<IndexRow>, counts: Map<String, Int>): String {
        val builder = StringBuilder()
        builder.append("<!doctype html><html><head><meta charset=\"utf-8\">")
        builder.append("<title>PozNote Mobile backup</title>")
        builder.append("<style>body{font-family:Arial,sans-serif;max-width:900px;margin:24px auto;padding:0 16px;color:#333}")
        builder.append("h1{font-size:24px}h2{margin-top:28px}h3{color:#28a745;margin-top:18px;margin-bottom:6px}")
        builder.append("ul{list-style:none;padding-left:0}li{margin:5px 0}a{color:#007db8;text-decoration:none}")
        builder.append("a:hover{text-decoration:underline}.muted{color:#777;font-size:12px}.trash{color:#a33}</style>")
        builder.append("</head><body><h1>PozNote Mobile — резервная копия</h1>")
        builder.append("<p class=\"muted\">Заметок: ${counts["notes"] ?: 0}, папок: ${counts["folders"] ?: 0}, ")
        builder.append("пространств: ${counts["workspaces"] ?: 0}, вложений: ${counts["attachments"] ?: 0}, ")
        builder.append("версий: ${counts["snapshots"] ?: 0}</p>")
        var workspace = ""
        var folder = ""
        rows.sortedWith(compareBy({ it.workspace }, { it.folder }, { it.heading.lowercase() })).forEach { row ->
            if (workspace != row.workspace) {
                if (workspace.isNotEmpty()) builder.append("</ul>")
                workspace = row.workspace
                builder.append("<h2>").append(escape(workspace)).append("</h2><ul>")
                folder = ""
            }
            if (folder != row.folder) {
                if (folder.isNotEmpty()) builder.append("</ul>")
                folder = row.folder
                builder.append("<h3>").append(escape(folder)).append("</h3><ul>")
            }
            builder.append("<li><a href=\"entries/").append(row.id).append('.').append(row.extension)
                .append("\">").append(escape(row.heading.ifBlank { "Без названия" })).append("</a>")
            if (row.tags.isNotBlank()) builder.append(" <span class=\"muted\">").append(escape(row.tags)).append("</span>")
            if (row.archived) builder.append(" <span class=\"muted\">[архив]</span>")
            if (row.trashed) builder.append(" <span class=\"trash\">[корзина]</span>")
            builder.append("</li>")
        }
        if (folder.isNotEmpty()) builder.append("</ul>")
        if (workspace.isNotEmpty()) builder.append("</ul>")
        builder.append("</body></html>")
        return builder.toString()
    }

    private fun localizeAttachmentUrls(text: String): String {
        val local = Regex("""https?://poznote\.local/attachments/([A-Za-z0-9._-]+)""")
        return local.replace(text) { match -> "../attachments/${match.groupValues[1]}" }
    }

    private fun escape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun addText(zip: ZipOutputStream, name: String, text: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun addFile(zip: ZipOutputStream, name: String, file: File) {
        zip.putNextEntry(ZipEntry(name))
        file.inputStream().buffered().use { input -> input.copyTo(zip) }
        zip.closeEntry()
    }
}
