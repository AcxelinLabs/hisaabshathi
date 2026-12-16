package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate

class SpokenDateTest {

    private val dec8 = LocalDate.of(2026, 12, 8) // Tuesday

    @Test
    fun parsesEarnedFiveHundredOnFifthOfDecember() {
        val ex = RuleBasedExtractor.extract("I earned five hundred on fifth of December", today = dec8)
        assertEquals(1, ex.entries.size)
        val e = ex.entries.single()
        assertEquals(EntryType.WORK, e.type)
        assertEquals(50_000L, e.amountPaise)
        assertEquals(-3, e.dayOffset) // Dec 5 vs Dec 8
    }

    @Test
    fun parsesNumericDayAndMonthWithoutStealingAmount() {
        val ex = RuleBasedExtractor.extract("I earned Rs 500 on 5 December", today = dec8)
        assertEquals(1, ex.entries.size)
        val e = ex.entries.single()
        assertEquals(EntryType.WORK, e.type)
        assertEquals(50_000L, e.amountPaise)
        assertEquals(-3, e.dayOffset)
    }

    @Test
    fun parsesMonthFirstAndOrdinalSuffix() {
        val ex = RuleBasedExtractor.extract("December 5th earned 600", today = dec8)
        assertEquals(1, ex.entries.size)
        assertEquals(60_000L, ex.entries.single().amountPaise)
        assertEquals(-3, ex.entries.single().dayOffset)
    }

    @Test
    fun parsesHindiMonthAndTarikh() {
        val ex1 = RuleBasedExtractor.extract("5 दिसंबर को 500 कमाया", today = dec8)
        assertEquals(1, ex1.entries.size)
        assertEquals(50_000L, ex1.entries.single().amountPaise)
        assertEquals(-3, ex1.entries.single().dayOffset)

        val ex2 = RuleBasedExtractor.extract("5 तारीख को 450 कमाया", today = dec8)
        assertEquals(1, ex2.entries.size)
        assertEquals(45_000L, ex2.entries.single().amountPaise)
        assertEquals(-3, ex2.entries.single().dayOffset)
    }

    @Test
    fun parsesDaysAgoAndLastWeekday() {
        val ex1 = RuleBasedExtractor.extract("3 days ago earned 400", today = dec8)
        assertEquals(1, ex1.entries.size)
        assertEquals(40_000L, ex1.entries.single().amountPaise)
        assertEquals(-3, ex1.entries.single().dayOffset)

        val ex2 = RuleBasedExtractor.extract("तीन दिन पहले 400 कमाया", today = dec8)
        assertEquals(1, ex2.entries.size)
        assertEquals(40_000L, ex2.entries.single().amountPaise)
        assertEquals(-3, ex2.entries.single().dayOffset)

        // Dec 8, 2026 is Tuesday -> last Monday is Dec 7 (-1)
        val ex3 = RuleBasedExtractor.extract("last Monday earned 500", today = dec8)
        assertEquals(1, ex3.entries.size)
        assertEquals(50_000L, ex3.entries.single().amountPaise)
        assertEquals(-1, ex3.entries.single().dayOffset)
    }

    @Test
    fun parsesSlashDateAndYearWrapAround() {
        val ex = RuleBasedExtractor.extract("5/12 earned 500", today = dec8)
        assertEquals(1, ex.entries.size)
        assertEquals(50_000L, ex.entries.single().amountPaise)
        assertEquals(-3, ex.entries.single().dayOffset)

        // On Jan 2, 2027 saying "28 December" resolves to Dec 28, 2026 (-5 days)
        val jan2 = LocalDate.of(2027, 1, 2)
        val wrap = RuleBasedExtractor.extract("28 December earned 500", today = jan2)
        assertEquals(-5, wrap.entries.single().dayOffset)
    }

    @Test
    fun patchSingleDraftUpdatesSpecificCalendarDate() {
        val draft = DraftEntry(EntryType.WORK, amountPaise = 50_000L, dayOffset = 0)
        val patched = RuleBasedExtractor.patchSingleDraft(draft, "no, 5 December", today = dec8)
        assertNotNull(patched)
        assertEquals(-3, patched!!.dayOffset)
        assertEquals(50_000L, patched.amountPaise)
    }

    @Test
    fun rejectsSpokenPinAsVillageNameAndDropsTwoLetterEnglishNoise() {
        assertEquals("", SpokenDetails.place("five six zero one zero"))
        assertEquals("", SpokenDetails.place("560103"))
        assertEquals("Balianta", SpokenDetails.place("I live in Balianta village"))
        val ex = RuleBasedExtractor.extract("En six hundred spent one hundred", today = dec8)
        assertEquals("", Detail.decode(ex.entries.first().detail).item)
    }
}
