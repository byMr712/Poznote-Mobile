package com.poznote.mobile.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.poznote.mobile.ui.theme.AppTheme
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object SecretCrypto {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "poznote.session.key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val bytes = cipher.iv + encrypted
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun decrypt(value: String): String? = runCatching {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        val iv = bytes.copyOfRange(0, 12)
        val encrypted = bytes.copyOfRange(12, bytes.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }.getOrNull()
}

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("poznote.session", Context.MODE_PRIVATE)

    fun save(session: Session) {
        prefs.edit()
            .putString("server", session.server)
            .putString("username", session.username)
            .putInt("user_id", session.userId)
            .putString("secret", SecretCrypto.encrypt(session.password))
            .putString("last_server", session.server)
            .putString("last_username", session.username)
            .apply()
        saveAccount(
            SavedAccount(
                server = session.server,
                username = session.username,
                userId = session.userId,
                secret = session.password,
            ),
        )
    }

    fun accounts(): List<SavedAccount> {
        val raw = prefs.getString("accounts", null) ?: return emptyList()
        return runCatching {
            val array = org.json.JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val server = item.optString("server").trim()
                    val username = item.optString("username").trim()
                    if (server.isBlank() || username.isBlank()) continue
                    val encrypted = item.optString("secret")
                    val secret = if (encrypted.isBlank()) "" else SecretCrypto.decrypt(encrypted) ?: continue
                    add(
                        SavedAccount(
                            server = server,
                            username = username,
                            userId = item.optInt("user_id"),
                            secret = secret,
                            displayName = item.optString("display_name"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveAccount(account: SavedAccount) {
        val list = accounts().filterNot { it.key == account.key }.toMutableList()
        list.add(account)
        writeAccounts(list)
    }

    fun removeAccount(key: String) {
        writeAccounts(accounts().filterNot { it.key == key })
    }

    private fun writeAccounts(list: List<SavedAccount>) {
        val array = org.json.JSONArray()
        list.forEach { account ->
            array.put(
                org.json.JSONObject().apply {
                    put("server", account.server)
                    put("username", account.username)
                    put("user_id", account.userId)
                    put("display_name", account.displayName)
                    put("secret", if (account.secret.isBlank()) "" else SecretCrypto.encrypt(account.secret))
                },
            )
        }
        prefs.edit().putString("accounts", array.toString()).apply()
    }

    fun load(): Session? {
        val server = prefs.getString("server", null) ?: return null
        val username = prefs.getString("username", null) ?: return null
        val encrypted = prefs.getString("secret", null) ?: return null
        val password = SecretCrypto.decrypt(encrypted) ?: return null
        val userId = prefs.getInt("user_id", 0)
        if (userId <= 0) return null
        return Session(server, username, password, userId)
    }

    fun clear() {
        val autoUpdate = autoAppUpdateCheck
        val noticeVersion = lastAppUpdateNoticeVersion
        val noticeAt = lastAppUpdateNoticeAt
        val lockMode = appLockMode
        val lockTimeout = appLockTimeoutSec
        val pinSalt = appLockPinSalt
        val pinHash = appLockPinHash
        val encryptCache = encryptLocalCache
        prefs.edit().clear()
            .putBoolean("app_update_auto", autoUpdate)
            .putString("app_update_notice_version", noticeVersion)
            .putLong("app_update_notice_at", noticeAt)
            .putString("app_lock_mode", lockMode)
            .putInt("app_lock_timeout", lockTimeout)
            .putString("app_lock_pin_salt", pinSalt)
            .putString("app_lock_pin_hash", pinHash)
            .putBoolean("encrypt_local_cache", encryptCache)
            .apply()
    }

    var seenWorkspaceShares: Set<String>
        get() = prefs.getStringSet("seen_workspace_shares", emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet("seen_workspace_shares", value.toSet()).apply()

    var theme: AppTheme
        get() = AppTheme.fromName(prefs.getString("theme", null))
        set(value) = prefs.edit().putString("theme", value.name).apply()

    var dayTheme: AppTheme
        get() = AppTheme.concreteFromName(prefs.getString("day_theme", null), AppTheme.SEPIA)
        set(value) = prefs.edit().putString("day_theme", value.name).apply()

    var nightTheme: AppTheme
        get() = AppTheme.concreteFromName(prefs.getString("night_theme", null), AppTheme.BLACK)
        set(value) = prefs.edit().putString("night_theme", value.name).apply()

    /** Owner account setting: number the lines of Markdown code blocks. */
    var codeBlockLineNumbers: Boolean
        get() = prefs.getBoolean("code_block_line_numbers", false)
        set(value) = prefs.edit().putBoolean("code_block_line_numbers", value).apply()

    /** Owner account setting: wrap long lines inside Markdown code blocks. */
    var codeBlockWordWrap: Boolean
        get() = prefs.getBoolean("code_block_word_wrap", true)
        set(value) = prefs.edit().putBoolean("code_block_word_wrap", value).apply()

    var serverTheme: AppTheme
        get() = AppTheme.entries.firstOrNull {
            it != AppTheme.SERVER && it.name.equals(prefs.getString("server_theme", null), ignoreCase = true)
        } ?: AppTheme.SEPIA
        set(value) = prefs.edit().putString("server_theme", value.name).apply()

    var noteSort: String
        get() = com.poznote.mobile.util.NoteListSort.normalizeSort(prefs.getString("note_sort", null))
        set(value) = prefs.edit().putString("note_sort", com.poznote.mobile.util.NoteListSort.normalizeSort(value)).apply()

    var languageMode: String
        get() = prefs.getString("language_mode", null) ?: "auto"
        set(value) = prefs.edit().putString("language_mode", value).apply()

    var manualLanguage: String?
        get() = prefs.getString("manual_language", null)
        set(value) = prefs.edit().putString("manual_language", value).apply()

    var serverLanguage: String?
        get() = prefs.getString("server_language", null)
        set(value) = prefs.edit().putString("server_language", value).apply()

    var autoAppUpdateCheck: Boolean
        get() = prefs.getBoolean("app_update_auto", true)
        set(value) = prefs.edit().putBoolean("app_update_auto", value).apply()

    var lastAppUpdateNoticeVersion: String?
        get() = prefs.getString("app_update_notice_version", null)
        set(value) = prefs.edit().putString("app_update_notice_version", value).apply()

    var lastAppUpdateNoticeAt: Long
        get() = prefs.getLong("app_update_notice_at", 0L)
        set(value) = prefs.edit().putLong("app_update_notice_at", value).apply()

    var appLockMode: String
        get() = prefs.getString("app_lock_mode", "off") ?: "off"
        set(value) = prefs.edit().putString("app_lock_mode", value).apply()

    var appLockTimeoutSec: Int
        get() = prefs.getInt("app_lock_timeout", 30)
        set(value) = prefs.edit().putInt("app_lock_timeout", value).apply()

    var appLockPinSalt: String?
        get() = prefs.getString("app_lock_pin_salt", null)
        set(value) = prefs.edit().putString("app_lock_pin_salt", value).apply()

    var appLockPinHash: String?
        get() = prefs.getString("app_lock_pin_hash", null)
        set(value) = prefs.edit().putString("app_lock_pin_hash", value).apply()

    var encryptLocalCache: Boolean
        get() = prefs.getBoolean("encrypt_local_cache", true)
        set(value) = prefs.edit().putBoolean("encrypt_local_cache", value).apply()

    var autoSyncAllCache: Boolean
        get() = prefs.getBoolean("auto_sync_all_cache", false)
        set(value) = prefs.edit().putBoolean("auto_sync_all_cache", value).apply()

    var lastServer: String?
        get() = prefs.getString("last_server", null)
        set(value) = prefs.edit().putString("last_server", value).apply()

    var lastUsername: String?
        get() = prefs.getString("last_username", null)
        set(value) = prefs.edit().putString("last_username", value).apply()

    /** Last version reported by the server, kept so it can be shown offline. */
    var serverVersion: String?
        get() = prefs.getString("server_version", null)
        set(value) = prefs.edit().putString("server_version", value).apply()

    var kanbanCompleted: Set<Int>
        get() = prefs.getStringSet("kanban_completed", emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()
        set(value) = prefs.edit()
            .putStringSet("kanban_completed", value.map { it.toString() }.toSet())
            .apply()

    var pinnedFolders: Set<Int>
        get() = prefs.getStringSet("pinned_folders", emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()
        set(value) = prefs.edit()
            .putStringSet("pinned_folders", value.map { it.toString() }.toSet())
            .apply()

    var favoriteFolders: Set<Int>
        get() = prefs.getStringSet("favorite_folders", emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()
        set(value) = prefs.edit()
            .putStringSet("favorite_folders", value.map { it.toString() }.toSet())
            .apply()

    var lastWorkspace: String?
        get() = prefs.getString("workspace", null)
        set(value) = prefs.edit().putString("workspace", value).apply()

    /**
     * The workspace each account was last working in. Switching accounts
     * reopens that account's own workspace instead of a default one. The key
     * is "server|username", or the local account's server.
     */
    fun workspaceFor(accountKey: String): String? =
        prefs.getString("account_workspace::$accountKey", null)

    fun setWorkspaceFor(accountKey: String, workspace: String?) {
        prefs.edit().apply {
            if (workspace == null) remove("account_workspace::$accountKey")
            else putString("account_workspace::$accountKey", workspace)
        }.apply()
    }

    var localMode: Boolean
        get() = prefs.getBoolean("local_mode", false)
        set(value) = prefs.edit().putBoolean("local_mode", value).apply()
}
