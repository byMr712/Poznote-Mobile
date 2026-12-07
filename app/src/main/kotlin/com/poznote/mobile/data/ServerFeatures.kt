package com.poznote.mobile.data

import com.poznote.mobile.AppUiState

/**
 * What the connected Poznote server can do.
 *
 * Poznote 7 turns every text note into Markdown and removes the note conversion
 * endpoints. The shared-workspace API arrives with the first 7.x release that
 * has the X-Poznote-Shared-Workspace header; the 7.0.0 beta predates it, so a
 * beta is treated as a legacy server for these additions.
 */
data class ServerFeatures(
    val major: Int?,
    val version: String?,
    val richTextNotes: Boolean,
    val noteConversion: Boolean,
    val sharedWorkspaceApi: Boolean,
    val workspaceSharesApi: Boolean,
    val sharedItemContentApi: Boolean,
    val kanbanFields: Boolean,
    /** Poznote 7.0.2 deletes a workspace for good instead of moving its notes. */
    val workspaceDeletePermanent: Boolean,
) {
    val defaultNoteType: String get() = if (richTextNotes) "note" else "markdown"

    companion object {
        /**
         * Local mode follows Poznote 7: every text note is Markdown, there is
         * nothing to convert to HTML, and account-scoped server features stay
         * off. Kanban completion remains local, so it is not a server field.
         */
        val local: ServerFeatures = ServerFeatures(
            major = 7,
            version = null,
            richTextNotes = false,
            noteConversion = false,
            sharedWorkspaceApi = false,
            workspaceSharesApi = false,
            sharedItemContentApi = false,
            kanbanFields = false,
            workspaceDeletePermanent = true,
        )

        fun from(version: String?): ServerFeatures {
            val text = version?.trim().orEmpty()
            val parsed = Regex("""^v?(\d+)(?:\.(\d+))?(?:\.(\d+))?""").find(text)
            val major = parsed?.groupValues?.get(1)?.toIntOrNull()
            val minor = parsed?.groupValues?.get(2)?.toIntOrNull() ?: 0
            val patch = parsed?.groupValues?.get(3)?.toIntOrNull() ?: 0
            val beta = text.contains("beta", ignoreCase = true)
            val modern = major != null && major >= 7 && !beta
            val workspaceDeletePermanent = modern &&
                (major > 7 || (major == 7 && (minor > 0 || patch >= 2)))
            return ServerFeatures(
                major = major,
                version = text.takeIf { it.isNotBlank() },
                richTextNotes = major == null || major < 7,
                noteConversion = major == null || major < 7,
                sharedWorkspaceApi = modern,
                workspaceSharesApi = modern,
                sharedItemContentApi = modern,
                kanbanFields = modern,
                workspaceDeletePermanent = workspaceDeletePermanent,
            )
        }
    }
}

val AppUiState.serverFeatures: ServerFeatures
    get() = if (localMode) ServerFeatures.local else ServerFeatures.from(serverVersion)
