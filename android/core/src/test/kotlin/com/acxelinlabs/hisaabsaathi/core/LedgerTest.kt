package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LedgerTest {
    private val day = LocalDate.of(2026, 11, 18) // a Wednesday
    private fun e(type: EntryType, rupees: Long, d: LocalDate = day, hours: Double? = null, pieces: Int? = null, who: String = "") =
        Entry(
            epochDay = d.toEpochDay(), createdAtMs = 1, type = type, amountPaise = rupees * 100, hours = hours, pieces = pieces,
            detail = if (who.isEmpty()) "" else "who=$who",
        )

    @Test fun totalsAndDue() {
        val t = Ledger.totals(
            listOf(
                e(EntryType.WORK, 600, hours = 8.0, pieces = 120),
                e(EntryType.WORK, 500, day.minusDays(1)),
                e(EntryType.ADVANCE, 300),
                e(EntryType.PAYMENT, 200),
                e(EntryType.EXPENSE, 80),
            ),
        )
        assertEquals(110000, t.earnedPaise)
        // No contractor named, but an unnamed advance was taken: the work is for an employer who has not paid yet.
        // Income = max(earned 1100, paid 200 + advance 300) = 1100; owed = 1100 - 500 = 600; pocket = 200 + 300 - 80 = 420
        assertEquals(110000, t.totalIncomePaise)
        assertEquals(60000, t.owedPaise)
        assertEquals(42000, t.duePaise)
        assertEquals(42000, t.balancePaise)
        assertEquals(42000, t.inHandPaise)
        assertEquals(2, t.daysWorked)
        assertEquals(55000, t.avgDailyEarnedPaise)
        assertEquals(120, t.pieces)
    }

    @Test fun earnedMinusExpensesAndAdvanceIsNotExtraIncome() {
        // Earned 700, spent 200 -> balance 500
        val t1 = Ledger.totals(listOf(e(EntryType.WORK, 700), e(EntryType.EXPENSE, 200)))
        assertEquals(50_000L, t1.balancePaise)
        assertEquals(50_000L, t1.duePaise)

        // Earned 700, advance 300 (wages paid early, not extra; employer owes 400), spent 200 -> pocket 100
        val t2 = Ledger.totals(listOf(e(EntryType.WORK, 700), e(EntryType.ADVANCE, 300), e(EntryType.EXPENSE, 200)))
        assertEquals(70_000L, t2.totalIncomePaise)
        assertEquals(40_000L, t2.owedPaise)
        assertEquals(10_000L, t2.balancePaise)
        assertEquals(10_000L, t2.duePaise)
    }

    @Test fun moneyInPocketIsCashActuallyHeld() {
        // Untagged "earned 600", spent 90 -> owed 0, pocket 510
        val cash = Ledger.totals(listOf(e(EntryType.WORK, 600), e(EntryType.EXPENSE, 90)))
        assertEquals(0L, cash.owedPaise)
        assertEquals(51_000L, cash.balancePaise)

        // Mohan: work 700, advance 300, nothing paid -> income 700, owed 400, pocket 300
        val partly = Ledger.totals(listOf(e(EntryType.WORK, 700, who = "Mohan"), e(EntryType.ADVANCE, 300, who = "Mohan")))
        assertEquals(70_000L, partly.totalIncomePaise)
        assertEquals(40_000L, partly.owedPaise)
        assertEquals(30_000L, partly.balancePaise)
        assertEquals(40_000L, partly.contractorDuePaise)

        // Mohan: work 700, advance 300, paid 400 -> owed 0, pocket 700
        val paidUp = Ledger.totals(
            listOf(e(EntryType.WORK, 700, who = "Mohan"), e(EntryType.ADVANCE, 300, who = "Mohan"), e(EntryType.PAYMENT, 400, who = "Mohan")),
        )
        assertEquals(0L, paidUp.owedPaise)
        assertEquals(70_000L, paidUp.balancePaise)
        assertEquals(0L, paidUp.contractorDuePaise)

        // Advance 200 only -> pocket 200
        val onlyAdvance = Ledger.totals(listOf(e(EntryType.ADVANCE, 200)))
        assertEquals(20_000L, onlyAdvance.totalIncomePaise)
        assertEquals(0L, onlyAdvance.owedPaise)
        assertEquals(20_000L, onlyAdvance.balancePaise)

        // Untagged earned 500, advance 200, spent 100 -> income 500, owed 300, pocket 100 (the advance means an employer)
        val untagged = Ledger.totals(listOf(e(EntryType.WORK, 500), e(EntryType.ADVANCE, 200), e(EntryType.EXPENSE, 100)))
        assertEquals(50_000L, untagged.totalIncomePaise)
        assertEquals(30_000L, untagged.owedPaise)
        assertEquals(10_000L, untagged.balancePaise)
        assertEquals(10_000L, untagged.inHandPaise)

        // Decided promo case, no contractor named: 8 hours, 120 pieces at 5 (600), took 300 advance, spent 90
        // -> owed 300, pocket 210
        val raju = Ledger.totals(listOf(e(EntryType.WORK, 600, hours = 8.0, pieces = 120), e(EntryType.ADVANCE, 300), e(EntryType.EXPENSE, 90)))
        assertEquals(60_000L, raju.totalIncomePaise)
        assertEquals(30_000L, raju.owedPaise)
        assertEquals(21_000L, raju.balancePaise)

        // Promo example. Mohan: work 600, advance 300, spent 90 -> owed 300, pocket 210
        val promo = Ledger.totals(listOf(e(EntryType.WORK, 600, who = "Mohan"), e(EntryType.ADVANCE, 300, who = "Mohan"), e(EntryType.EXPENSE, 90)))
        assertEquals(30_000L, promo.owedPaise)
        assertEquals(21_000L, promo.balancePaise)

        // A overpaid (work 500, paid 600); B work 400, nothing paid -> owed 400, not 300
        val two = Ledger.totals(
            listOf(e(EntryType.WORK, 500, who = "Ajay"), e(EntryType.PAYMENT, 600, who = "Ajay"), e(EntryType.WORK, 400, who = "Bablu")),
        )
        assertEquals(40_000L, two.owedPaise)
        // Cash actually held: Ajay paid 600, nothing from Bablu -> pocket 600
        assertEquals(60_000L, two.balancePaise)

        // Raju work 500 (named) + "received 500" with no name -> the unnamed money settles Raju: owed 0, pocket 500
        val settled = Ledger.totals(listOf(e(EntryType.WORK, 500, who = "Raju"), e(EntryType.PAYMENT, 500)))
        assertEquals(0L, settled.owedPaise)
        assertEquals(50_000L, settled.balancePaise)
    }

    @Test fun spokenAnswersSayPocketAndStillOwed() {
        val t = Ledger.totals(listOf(e(EntryType.WORK, 700, who = "Mohan"), e(EntryType.ADVANCE, 300, who = "Mohan")))
        val en = Strings(Lang.EN)
        assertEquals("Today you have 300 rupees in your pocket. Still owed to you 400 rupees.".lowercase(), en.answer(Query(QueryPeriod.DAY, QueryTopic.DUE), t).lowercase())
        // Untagged cash earning: nothing about "still owed" is said.
        val cash = Ledger.totals(listOf(e(EntryType.WORK, 600)))
        assertTrue(!en.answer(Query(QueryPeriod.DAY, QueryTopic.DUE), cash).contains("owed"))
        for (l in Lang.entries) {
            val s = Strings(l)
            val a = s.answer(Query(QueryPeriod.WEEK, QueryTopic.DUE), t)
            assertTrue("$l: $a", "300" in a && "400" in a)
            assertTrue("$l: ${s.summary(QueryPeriod.WEEK, t)}", "400" in s.summary(QueryPeriod.WEEK, t))
            s.stillOwed
            assertEquals("$l missing: ${s.missing}", emptySet<String>(), s.missing)
        }
    }

    @Test fun ranges() {
        assertEquals(LocalDate.of(2026, 11, 16).toEpochDay()..LocalDate.of(2026, 11, 22).toEpochDay(), Ledger.range(QueryPeriod.WEEK, day))
        assertEquals(LocalDate.of(2026, 11, 1).toEpochDay()..LocalDate.of(2026, 11, 30).toEpochDay(), Ledger.range(QueryPeriod.MONTH, day))
        assertEquals(LocalDate.of(2026, 1, 1).toEpochDay()..LocalDate.of(2026, 12, 31).toEpochDay(), Ledger.range(QueryPeriod.YEAR, day))
    }

    @Test fun hashChainDetectsTampering() {
        var prev = HashChain.GENESIS
        val chain = listOf(e(EntryType.WORK, 600), e(EntryType.ADVANCE, 300), e(EntryType.EXPENSE, 80)).map {
            HashChain.seal(prev, it).also { s -> prev = s.hash }
        }
        assertEquals(-1, HashChain.firstBroken(chain))
        val edited = chain.toMutableList().also { it[1] = it[1].copy(amountPaise = 100) }
        assertEquals(1, HashChain.firstBroken(edited))
        assertEquals(1, HashChain.firstBroken(chain.filterIndexed { i, _ -> i != 1 }))
    }

    @Test fun moneyFormat() {
        assertEquals("600", Money.format(60000))
        assertEquals("12.50", Money.format(1250))
        assertEquals("-300", Money.format(-30000))
        assertEquals("1,20,000", Money.formatGrouped(12000000))
        assertEquals("12,345.50", Money.formatGrouped(1234550))
        assertEquals("999", Money.formatGrouped(99900))
        assertEquals("-1,000", Money.formatGrouped(-100000))
    }
}

class SlmTest {
    private val said = "आज आठ घंटे काम किया एक सौ बीस पीस पांच रुपये रेट तीन सौ एडवांस लिया"

    @Test fun promptListsTheSpokenNumbers() {
        val p = Slm.prompt(said)!!
        assertTrue(p, "in order: 8, 120, 5, 300" in p && p.trimEnd().endsWith("300="))
        assertNull(Slm.prompt("नमस्ते"))
    }

    @Test fun buildsEntriesFromLabelsAndDoesTheMaths() {
        val out = Slm.parse("8=hours\n120 = pieces\n5=rate\n300=advance", said)!!
        assertEquals(DraftEntry(EntryType.WORK, 60000, hours = 8.0, pieces = 120, ratePaise = 500), out[0])
        assertEquals(DraftEntry(EntryType.ADVANCE, 30000), out[1])
    }

    @Test fun rejectsAnswersThatDoNotMatchWhatWasSaid() {
        assertNull(Slm.parse("8=hours\n120=pieces\n5=rate\n3000=advance", said)) // invented number
        assertNull(Slm.parse("8=hours\n120=pieces\n5=rate", said))                 // one missing
        assertNull(Slm.parse("8=hours\n120=pieces\n5=rate\n300=loan", said))       // unknown label
        assertNull(Slm.parse("I cannot help with that", said))
    }

    @Test fun expenseKeepsTheCategoryFromTheWords() {
        val out = Slm.parse("80=expense", "सब्जी पर अस्सी रुपये खर्च किए")!!
        assertEquals(DraftEntry(EntryType.EXPENSE, 8000, category = ExpenseCategory.FOOD, detail = "food=SABZI"), out.single())
    }

    @Test fun chooseKeepsRulesWhenModelFails() {
        val rules = RuleBasedExtractor.extract("पांच सौ")
        assertTrue(Slm.needed(rules))
        assertEquals(rules, Slm.choose(rules, "nonsense"))
        val better = Slm.choose(rules, "500=advance")
        assertEquals(EntryType.ADVANCE, better.entries.single().type)
        assertTrue(!Slm.needed(RuleBasedExtractor.extract(said)))
    }

    @Test fun chatRepliesAreShortened() {
        assertEquals("Delhi is the capital. It is big.", Slm.cleanChat("Delhi is the capital. It is big. It has many people.\nMore."))
        assertNull(Slm.cleanChat("  "))
        assertNull(Slm.cleanChat(null))
    }
}

class WagesTest {
    @Test fun parseAndCompare() {
        val pack = Wages.parse(
            """{"version":1,"updated":"2024-10-01","rates":[
            {"region":"CENTRAL","sector":"Construction","skill":"Unskilled","dailyRupees":783,"effectiveFrom":"2024-10-01","source":"x"},
            {"region":"CENTRAL","sector":"Construction","skill":"Skilled","dailyRupees":954,"effectiveFrom":"2024-10-01","source":"x"}]}""",
        )
        val rates = Wages.forRegion(pack, "Odisha")
        assertEquals(2, rates.size)
        val floor = Wages.floor(rates)!!
        assertEquals(783.0, floor.dailyRupees, 0.0)
        assertEquals(18300, Wages.shortfallPaise(60000, floor))
    }
}

class ReceiptReaderTest {
    @Test fun totalLineWins() {
        val d = ReceiptReader.read("Sri Ganesh Stores\nPh 9876543210\nRice 2kg 120.00\nDal 95.00\nTOTAL 215.00\nThank you")!!
        assertEquals(EntryType.EXPENSE, d.type)
        assertEquals(21500, d.amountPaise)
    }

    @Test fun advanceSlip() {
        val d = ReceiptReader.read("एडवांस पर्ची\nनाम: रमेश\nराशि ₹ 1,500\nदिनांक 12/11/2026")!!
        assertEquals(EntryType.ADVANCE, d.type)
        assertEquals(150000, d.amountPaise)
    }

    @Test fun largestAmountWhenNoTotal() {
        assertEquals(34000, ReceiptReader.read("Bus ticket\n9876543210\n340")!!.amountPaise)
        assertNull(ReceiptReader.read("no numbers here"))
    }
}

class StringsTest {
    @Test fun readbackAndSummaryInEachLanguage() {
        val drafts = RuleBasedExtractor.extract("120 piece, 5 rupaye rate, 300 advance").entries
        for (lang in Lang.entries) {
            val s = Strings(lang)
            val text = s.readback(drafts)
            assertTrue(text, "120" in text && "600" in text && "300" in text)
            val sum = s.summary(QueryPeriod.WEEK, Totals(earnedPaise = 360000, advancePaise = 90000, owedPaise = 270000, taggedEarnedPaise = 360000, taggedReceivedPaise = 90000, taggedAdvancePaise = 90000))
            // Advance 900 is wages paid early (all from a named contractor): still owed 2700, pocket = 900 received.
            assertTrue(sum, "3600" in sum && "2700" in sum && "4500" !in sum)
        }
        assertEquals("120 pieces × ₹5, 8 hours", Strings(Lang.EN).workDetail(8.0, 120, 500))
    }

    @Test fun confirmWords() {
        assertEquals(true, Confirm.parse("हाँ सही है"))
        assertEquals(false, Confirm.parse("नहीं गलत है"))
        assertEquals(true, Confirm.parse("ହଁ"))
        assertNull(Confirm.parse("पांच सौ"))
    }
}
