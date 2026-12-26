package com.poznote.mobile.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class NoteListSortTest {
    @Test
    fun normalizeSortHandlesRemovedAndLegacyValues() {
        assertEquals("heading_asc", NoteListSort.normalizeSort("type_asc"))
        assertEquals("heading_asc", NoteListSort.normalizeSort("type"))
        assertEquals("heading_asc", NoteListSort.normalizeSort("name"))
        assertEquals("updated_folders_desc", NoteListSort.normalizeSort("updated_folders_desc"))
        assertEquals("manual", NoteListSort.normalizeSort("manual"))
        assertEquals("updated_desc", NoteListSort.normalizeSort("unknown_mode"))
        assertEquals("updated_desc", NoteListSort.normalizeSort(null))
    }

    @Test
    fun normalizeAndFallbackTreeViewSort() {
        assertEquals("folders", NoteListSort.normalizeTreeView(null))
        assertEquals("folders", NoteListSort.normalizeTreeView("notes'><script>"))
        assertEquals("dates", NoteListSort.normalizeTreeView("dates"))

        assertEquals("manual", NoteListSort.effectiveSortForView("folders", "manual"))
        assertEquals("updated_desc", NoteListSort.effectiveSortForView("notes", "manual"))
        assertEquals("updated_desc", NoteListSort.effectiveSortForView("notes", "updated_folders_desc"))
        assertEquals("heading_asc", NoteListSort.effectiveSortForView("notes", "heading_asc"))
        assertEquals("updated_desc", NoteListSort.effectiveSortForView("dates", "heading_asc"))
        assertEquals("created_desc", NoteListSort.effectiveSortForView("dates", "created_desc"))
    }

    @Test
    fun folderLatestUpdatesPropagatesAndBreaksCycles() {
        val latest = NoteListSort.folderLatestUpdates(
            parentById = mapOf(1 to null, 2 to 1, 3 to null, 4 to null, 5 to 6, 6 to 5),
            directLatestByFolder = mapOf(
                2 to "2026-05-01 10:00:00",
                1 to "2026-01-01 10:00:00",
                3 to "2026-04-01 10:00:00",
                5 to "2026-01-01 10:00:00",
            ),
        )
        assertEquals("2026-05-01 10:00:00", latest[1])
        assertEquals("2026-01-01 10:00:00", latest[6])
        assertFalse(latest.containsKey(4))
    }

    @Test
    fun dateGroupKeysAndLabelsMatchUpstreamRules() {
        val today = LocalDate.of(2026, 12, 23)
        val utc = ZoneOffset.UTC
        assertEquals("today", NoteListSort.dateGroupKey("2026-12-23 00:00:00", today, utc))
        assertEquals("today", NoteListSort.dateGroupKey("2026-12-24 08:00:00", today, utc))
        assertEquals("yesterday", NoteListSort.dateGroupKey("2026-12-22 23:59:59", today, utc))
        assertEquals("week", NoteListSort.dateGroupKey("2026-12-17 00:00:00", today, utc))
        assertEquals("2026-12", NoteListSort.dateGroupKey("2026-12-16 23:59:59", today, utc))
        assertEquals("2025-12", NoteListSort.dateGroupKey("2025-12-23 12:00:00", today, utc))
        assertEquals("1970-01", NoteListSort.dateGroupKey("not a date", today, utc))

        assertEquals("Today", NoteListSort.dateGroupLabel("today", Locale.ENGLISH))
        assertEquals("Сегодня", NoteListSort.dateGroupLabel("today", Locale("ru")))
        assertEquals("December 2026", NoteListSort.dateGroupLabel("2026-12", Locale.ENGLISH))
    }
}
