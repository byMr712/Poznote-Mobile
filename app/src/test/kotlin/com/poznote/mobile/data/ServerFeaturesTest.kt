package com.poznote.mobile.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerFeaturesTest {
    @Test
    fun poznote6KeepsRichTextAndConversion() {
        val features = ServerFeatures.from("6.163.0")
        assertTrue(features.richTextNotes)
        assertTrue(features.noteConversion)
        assertFalse(features.sharedWorkspaceApi)
        assertFalse(features.workspaceSharesApi)
        assertFalse(features.sharedItemContentApi)
    }

    @Test
    fun poznote7RemovesRichTextAndAddsSharedApi() {
        val features = ServerFeatures.from("7.0.0")
        assertFalse(features.richTextNotes)
        assertFalse(features.noteConversion)
        assertTrue(features.sharedWorkspaceApi)
        assertTrue(features.workspaceSharesApi)
        assertTrue(features.sharedItemContentApi)
        assertTrue(features.kanbanFields)
        assertTrue(features.defaultNoteType == "markdown")
    }

    @Test
    fun beta7DoesNotPromiseTheNewSharedApiYet() {
        val features = ServerFeatures.from("7.0.0-beta")
        assertFalse(features.richTextNotes)
        assertFalse(features.sharedWorkspaceApi)
        assertFalse(features.workspaceSharesApi)
        assertFalse(features.sharedItemContentApi)
    }

    @Test
    fun unknownVersionUsesTheLegacySafeMode() {
        val features = ServerFeatures.from(null)
        assertTrue(features.richTextNotes)
        assertTrue(features.noteConversion)
        assertFalse(features.sharedWorkspaceApi)
        assertTrue(features.defaultNoteType == "note")
    }

    @Test
    fun localModeFollowsPoznote7WithoutServerApis() {
        val features = ServerFeatures.local
        assertFalse(features.richTextNotes)
        assertFalse(features.noteConversion)
        assertEquals("markdown", features.defaultNoteType)
        assertFalse(features.sharedWorkspaceApi)
        assertFalse(features.workspaceSharesApi)
        assertFalse(features.sharedItemContentApi)
        assertFalse(features.kanbanFields)
    }
}
