package com.poznote.mobile.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TableToolsTest {
    private val table = TableData(
        rows = listOf(listOf("A", "B"), listOf("1", "2")),
        alignments = listOf("", ""),
    )

    @Test
    fun editingATableKeepsItsColumnWidthsAndBlockId() {
        val source = "<!-- col-widths: 120,auto -->\n| A | B |\n| --- | --- |\n| 1 | 2 |\n^tbl1"
        val result = MarkdownTableTools.replaceAt(source, 1, 0, table)
        assertTrue(result != null)
        assertTrue(result!!.contains("<!-- col-widths: 120,auto -->"))
        assertTrue(result.contains("^tbl1"))
    }

    @Test
    fun deletingATableRemovesTheWidthsAndTheBlockId() {
        val source = "before\n<!-- col-widths: 120,auto -->\n| A | B |\n| --- | --- |\n| 1 | 2 |\n^tbl1\nafter"
        val result = MarkdownTableTools.removeAt(source, 2, 0)
        assertEquals("before\nafter", result)
        assertFalse(result!!.contains("col-widths"))
        assertFalse(result.contains("^tbl1"))
    }
}
