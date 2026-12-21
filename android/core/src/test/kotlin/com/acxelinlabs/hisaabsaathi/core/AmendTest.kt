package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class AmendTest {
    private val today = LocalDate.of(2026, 1, 10)
    private val t = today.toEpochDay()
    private fun e(id: Long, day: Long, type: EntryType, rupees: Long, detail: String = "") =
        Entry(id = id, epochDay = day, createdAtMs = id, type = type, amountPaise = rupees * 100, detail = detail)

    @Test fun detectsCorrectionsNotEntries() {
        val a = Amend.detect("change the 30 rupees tea to 300", today)!!
        assertEquals(3000L, a.oldPaise); assertEquals(30000L, a.newPaise); assertTrue("tea" in a.words)
        val b = Amend.detect("it was 500 not 50 wrong", today)!!
        assertEquals(5000L, b.oldPaise); assertEquals(50000L, b.newPaise)
        val c = Amend.detect("बदलो 30 को 300", today)!!
        assertEquals(30000L, c.newPaise)
        assertEquals(null, Amend.detect("today I earned 600 rupees", today))
        assertEquals(null, Amend.detect("how to change an entry", today))
        assertEquals(null, Amend.detect("change my language", today)) // no amount and no entry named
        assertEquals(-1, Amend.detect("change yesterday's 30 to 40", today)!!.dayOffset)
    }

    @Test fun findsTheRightLineOrAsks() {
        val all = listOf(
            e(1, t - 2, EntryType.EXPENSE, 30, "item=Tea"), e(2, t - 1, EntryType.EXPENSE, 50, "item=Auto"),
            e(3, t, EntryType.SALE, 30, "item=Milk"), e(4, t - 9, EntryType.EXPENSE, 70, "item=Old"),
        )
        // The amount finds it; the same amount twice asks which, newest first.
        assertTrue((Amend.find(all, AmendRequest(5000, 6000, emptyList(), null), t) as Amend.Match.Found).entry.id == 2L)
        assertEquals(listOf(3L, 1L), (Amend.find(all, AmendRequest(3000, 4000, emptyList(), null), t) as Amend.Match.Choose).entries.map { it.id })
        assertEquals(1L, ((Amend.find(all, AmendRequest(3000, 4000, listOf("tea"), null), t)) as Amend.Match.Found).entry.id)
        // Older than 7 days, or an amount that is not there: not found, so the app asks before adding.
        assertEquals(Amend.Match.None, Amend.find(all, AmendRequest(7000, 8000, emptyList(), null), t))
        assertEquals(Amend.Match.None, Amend.find(all, AmendRequest(9900, 100, emptyList(), null), t))
        // "change it to 300" is the newest line.
        assertEquals(3L, (Amend.find(all, AmendRequest(null, 30000, emptyList(), null), t) as Amend.Match.Found).entry.id)
    }

    @Test fun correctingWorkMovesItsWage() {
        val work = e(1, t, EntryType.WORK, 500, "who=Mohan;pay=FULL")
        val wage = e(2, t, EntryType.PAYMENT, 500, "who=Mohan")
        val out = Amend.changes(listOf(work, wage), work, 60000)
        assertEquals(listOf(60000L, 60000L), out.map { it.amountPaise })
        val item = Amend.changes(listOf(work), e(5, t, EntryType.EXPENSE, 30, "item=Tea"), null, newItem = "Auto")
        assertEquals("Auto", Detail.decode(item.single().detail).item)
        assertEquals(60000L, Amend.answer("six hundred")?.paise); assertEquals("Chai", Amend.answer("Chai")?.item)
    }

    @Test fun spokenLinesExistInAllLanguages() {
        for (l in Lang.entries) assertEquals("$l", emptySet<String>(), Strings(l).let {
            it.amendWhatShould; it.amendConfirm("a", "b"); it.amendChoose("a", "b"); it.amendNotFound; it.amendSayEntry; it.amendDone("a"); it.amendNothing; it.missing.toSet()
        })
    }

    @Test fun assistantRoutesCorrections() {
        assertTrue(Assistant.of("change the 30 rupees tea to 300") is Reply.Amend)
        assertTrue(Assistant.of("change last entry to 600") is Reply.EditLastEntry)
        assertFalse(Assistant.of("today I earned 600 rupees") is Reply.Amend)
        assertFalse(Assistant.of("change my language to Telugu") is Reply.Amend)
    }
}
