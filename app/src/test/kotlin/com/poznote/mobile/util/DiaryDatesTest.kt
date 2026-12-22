package com.poznote.mobile.util

import com.poznote.mobile.data.DiarySettings
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryDatesTest {
    private val date = LocalDate.of(2026, 12, 2)

    @Test
    fun formatsTitlesForEverySupportedLayout() {
        assertEquals("2026-12-02", DiaryDates.titleFor(date, DiarySettings(dateFormat = "ymd")))
        assertEquals("02/12/2026", DiaryDates.titleFor(date, DiarySettings(dateFormat = "dmy_slash")))
        assertEquals("12/02/2026", DiaryDates.titleFor(date, DiarySettings(dateFormat = "mdy_slash")))
        assertEquals("02.12.2026", DiaryDates.titleFor(date, DiarySettings(dateFormat = "dmy_dot")))
        assertEquals("2026/12/02", DiaryDates.titleFor(date, DiarySettings(dateFormat = "ymd_slash")))
    }

    @Test
    fun parsesCommonTitles() {
        assertEquals(date, DiaryDates.parseTitle("2026-12-02"))
        assertEquals(date, DiaryDates.parseTitle("02.12.2026"))
        assertEquals(date, DiaryDates.parseTitle("02/12/2026"))
        assertEquals(date, DiaryDates.parseTitle("2026/12/02"))
        assertNull(DiaryDates.parseTitle(""))
        assertNull(DiaryDates.parseTitle("not a date"))
    }

    @Test
    fun parsesServerTimestampsAsUtc() {
        val instant = DiaryDates.parseServerInstant("2026-12-02 20:30:00")
        assertEquals(2026, instant?.atOffset(ZoneOffset.UTC)?.year)
        assertEquals(12, instant?.atOffset(ZoneOffset.UTC)?.monthValue)
        assertEquals(2, instant?.atOffset(ZoneOffset.UTC)?.dayOfMonth)
        assertEquals(20, instant?.atOffset(ZoneOffset.UTC)?.hour)
        assertNull(DiaryDates.parseServerInstant(null))
        assertNull(DiaryDates.parseServerInstant("   "))
    }

    @Test
    fun acceptsIsoAndOffsetTimestamps() {
        assertEquals(
            DiaryDates.parseServerInstant("2026-12-02T20:30:00Z"),
            DiaryDates.parseServerInstant("2026-12-02T20:30:00+00:00"),
        )
        assertTrue(DiaryDates.parseServerInstant("2026-12-02") != null)
    }

    @Test
    fun millisStampRoundTripsThroughServerFormat() {
        val instant = DiaryDates.parseServerInstant(
            DiaryDates.stampFromMillis(1_800_000_000_000L),
        )
        assertEquals(1_800_000_000_000L, instant?.toEpochMilli())
    }

    @Test
    fun formatsRelativeDiaryLabels() {
        assertEquals("вчера", DiaryDates.relativeLabel(date.minusDays(1), date, "ru"))
        assertEquals("сегодня", DiaryDates.relativeLabel(date, date, "ru"))
        assertEquals("завтра", DiaryDates.relativeLabel(date.plusDays(1), date, "ru"))
        assertEquals("yesterday", DiaryDates.relativeLabel(date.minusDays(1), date, "en"))
        assertEquals("tomorrow", DiaryDates.relativeLabel(date.plusDays(1), date, "en"))
        assertEquals("2027-01-15", DiaryDates.relativeLabel(LocalDate.of(2027, 1, 15), date, "en"))
    }

    @Test
    fun formatsMonthFolderLabels() {
        assertEquals("12 (Декабрь)", DiaryDates.displayMonthFolder("12", "ru"))
        assertEquals("12 (December)", DiaryDates.displayMonthFolder("12", "en"))
        assertEquals("01 (Janvier)", DiaryDates.displayMonthFolder("01", "fr"))
        assertEquals("My Folder", DiaryDates.displayMonthFolder("My Folder", "en"))
        assertEquals("13", DiaryDates.displayMonthFolder("13", "en"))
    }
}
