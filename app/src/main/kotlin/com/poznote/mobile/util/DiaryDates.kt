package com.poznote.mobile.util

import com.poznote.mobile.data.DiarySettings
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object DiaryDates {
    private val ymd = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val dmySlash = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val mdySlash = DateTimeFormatter.ofPattern("MM/dd/yyyy")
    private val dmyDot = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val ymdSlash = DateTimeFormatter.ofPattern("yyyy/MM/dd")
    private val serverStamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val displayStamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val displayDay = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    private val parseFormatters = listOf(
        ymd, dmySlash, mdySlash, dmyDot, ymdSlash,
        DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru")),
        DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale("ru")),
        DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale("ru")),
        DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH),
    )

    fun titleFor(date: LocalDate, settings: DiarySettings): String = when (settings.dateFormat) {
        "dmy_slash" -> date.format(dmySlash)
        "mdy_slash" -> date.format(mdySlash)
        "dmy_dot" -> date.format(dmyDot)
        "ymd_slash" -> date.format(ymdSlash)
        "long" -> date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", languageLocale(settings.language)))
        else -> date.format(ymd)
    }

    fun parseTitle(title: String): LocalDate? {
        val clean = title.trim()
        if (clean.isEmpty()) return null
        for (formatter in parseFormatters) {
            runCatching { return LocalDate.parse(clean, formatter) }
        }
        return null
    }

    fun displayDate(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru")))

    fun displayDateShort(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))

    /** Relative label for a diary link counted from the source entry's date (Poznote 7.5). */
    fun relativeLabel(target: LocalDate, reference: LocalDate, language: String = "ru"): String {
        val diff = java.time.temporal.ChronoUnit.DAYS.between(reference, target).toInt()
        val ru = language.lowercase().startsWith("ru")
        return when {
            diff == -1 -> if (ru) "вчера" else "yesterday"
            diff == 0 -> if (ru) "сегодня" else "today"
            diff == 1 -> if (ru) "завтра" else "tomorrow"
            diff in 2..6 -> target.format(DateTimeFormatter.ofPattern("EEEE", languageLocale(language)))
            diff in 7..13 -> {
                val dayName = target.format(DateTimeFormatter.ofPattern("EEEE", languageLocale(language)))
                if (ru) "следующий $dayName" else "next $dayName"
            }
            else -> target.format(ymd)
        }
    }

    fun serverDate(value: String?): LocalDate? =
        parseServerInstant(value)?.atZone(ZoneId.systemDefault())?.toLocalDate()

    /** Current time in the same UTC `yyyy-MM-dd HH:mm:ss` format the API returns. */
    fun nowServerStamp(): String =
        Instant.now().atOffset(ZoneOffset.UTC).format(serverStamp)

    /** A saved draft's local epoch time as an API-shaped UTC timestamp. */
    fun stampFromMillis(millis: Long): String =
        Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).format(serverStamp)

    /**
     * Parses the API's timestamps. They are UTC and usually have no zone
     * suffix ("2026-12-01 04:58:12"); ISO values from local drafts are accepted
     * too, as are offsets and fractions of a second.
     */
    fun parseServerInstant(value: String?): Instant? {
        val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { Instant.parse(raw) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(raw).toInstant() }.getOrNull()
            ?: runCatching {
                LocalDateTime.parse(raw.replace(' ', 'T')).toInstant(ZoneOffset.UTC)
            }.getOrNull()
            ?: runCatching {
                LocalDate.parse(raw.take(10), ymd).atStartOfDay().toInstant(ZoneOffset.UTC)
            }.getOrNull()
    }

    fun displayDateTime(value: String?): String? {
        val instant = parseServerInstant(value) ?: return value
        return instant.atZone(ZoneId.systemDefault()).format(displayStamp)
    }

    fun displayDate(value: String?): String? {
        val instant = parseServerInstant(value) ?: return value?.take(10)
        return instant.atZone(ZoneId.systemDefault()).format(displayDay)
    }

    fun exportStamp(value: String?): String? {
        val instant = parseServerInstant(value) ?: return value
        return instant.atZone(ZoneId.systemDefault()).format(serverStamp)
    }

    fun importStamp(value: String?): String? {
        val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching {
            LocalDateTime.parse(raw, serverStamp)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .atOffset(ZoneOffset.UTC)
                .format(serverStamp)
        }.getOrElse { raw }
    }

    fun toIsoUtc(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).toString()

    fun parseReminderMillis(value: String?): Long? {
        val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { Instant.parse(raw).toEpochMilli() }
            .recoverCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
            .recoverCatching {
                LocalDateTime.parse(raw.replace(' ', 'T'), DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"))
                    .toInstant(ZoneOffset.UTC).toEpochMilli()
            }
            .getOrNull()
    }

    fun formatReminderTime(value: String?): String {
        val millis = parseReminderMillis(value) ?: return value ?: ""
        return Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
    }

    fun formatReminderTime(millis: Long): String =
        Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))

    fun entryFolderPath(rootName: String, date: LocalDate): String =
        "$rootName/${date.year}/${"%02d".format(date.monthValue)}"

    /** Visual label for two-digit diary month folders (e.g. "12" -> "12 (Декабрь)"). */
    fun displayMonthFolder(name: String, language: String): String {
        val trimmed = name.trim()
        val month = if (trimmed.length == 2 && trimmed.all { it.isDigit() }) trimmed.toIntOrNull() else null
        if (month == null || month !in 1..12) return name
        val locale = Locale.forLanguageTag(language)
        val label = java.time.Month.of(month)
            .getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, locale)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        return "$trimmed ($label)"
    }

    fun languageLocale(language: String): Locale = when (language.lowercase().substringBefore('-')) {
        "ru" -> Locale("ru")
        "uk" -> Locale("uk")
        "de" -> Locale.GERMAN
        "fr" -> Locale.FRENCH
        "es" -> Locale.forLanguageTag("es")
        "pt" -> Locale.forLanguageTag("pt")
        "it" -> Locale.ITALIAN
        else -> Locale.ENGLISH
    }
}
