package com.poznote.mobile.util

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Shared sorting, tree-view, and date-grouping rules matching Poznote 7.8.0. */
object NoteListSort {
    val validSortModes = setOf(
        "updated_desc",
        "updated_folders_desc",
        "created_desc",
        "heading_asc",
        "manual",
    )

    val validTreeViews = setOf("folders", "notes", "dates")

    fun normalizeSort(mode: String?): String {
        val raw = mode?.trim()?.lowercase().orEmpty()
        return when (raw) {
            "type_asc", "type", "name" -> "heading_asc"
            in validSortModes -> raw
            else -> "updated_desc"
        }
    }

    fun normalizeTreeView(view: String?): String {
        val raw = view?.trim()?.lowercase().orEmpty()
        return if (raw in validTreeViews) raw else "folders"
    }

    fun effectiveSortForView(view: String, sortMode: String): String {
        val v = normalizeTreeView(view)
        val s = normalizeSort(sortMode)
        return when (v) {
            "notes" -> if (s == "manual" || s == "updated_folders_desc") "updated_desc" else s
            "dates" -> if (s == "created_desc") "created_desc" else "updated_desc"
            else -> s
        }
    }

    /** Latest note update per folder, propagated up to ancestors (cycle-safe). */
    fun folderLatestUpdates(
        parentById: Map<Int, Int?>,
        directLatestByFolder: Map<Int, String>,
    ): Map<Int, String> {
        val result = mutableMapOf<Int, String>()
        directLatestByFolder.forEach { (folderId, stamp) ->
            if (stamp.isBlank()) return@forEach
            var current: Int? = folderId
            val visited = mutableSetOf<Int>()
            while (current != null && visited.add(current)) {
                val prev = result[current]
                if (prev == null || stamp > prev) {
                    result[current] = stamp
                }
                current = parentById[current]
            }
        }
        return result
    }

    fun dateGroupKey(
        stamp: String?,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val instant = DiaryDates.parseServerInstant(stamp) ?: return "1970-01"
        val date = instant.atZone(zone).toLocalDate()
        val diff = ChronoUnit.DAYS.between(date, today)
        return when {
            diff <= 0 -> "today"
            diff == 1L -> "yesterday"
            diff <= 6L -> "week"
            else -> "%04d-%02d".format(date.year, date.monthValue)
        }
    }

    fun dateGroupLabel(key: String, locale: Locale = Locale("ru")): String {
        val ru = locale.language.lowercase().startsWith("ru")
        return when (key) {
            "today" -> if (ru) "Сегодня" else "Today"
            "yesterday" -> if (ru) "Вчера" else "Yesterday"
            "week" -> if (ru) "Последние 7 дней" else "Last 7 days"
            else -> runCatching {
                val ym = YearMonth.parse(key)
                val formatter = DateTimeFormatter.ofPattern("LLLL yyyy", locale)
                ym.atDay(1).format(formatter).replaceFirstChar { it.titlecase(locale) }
            }.getOrDefault(key)
        }
    }
}
