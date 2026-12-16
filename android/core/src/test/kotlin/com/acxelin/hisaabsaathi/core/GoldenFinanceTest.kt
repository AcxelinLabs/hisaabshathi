package com.acxelin.hisaabsaathi.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.roundToLong

/**
 * Golden tests: every expected number in the JSON files in `resources/golden` was worked out by hand from the
 * cash-in-hand rule, never copied from the code's output. A failure names the scenario and period.
 */
class GoldenFinanceTest {
    private fun load(name: String): JsonObject =
        Json.parseToJsonElement(javaClass.getResourceAsStream("/golden/$name")!!.readBytes().toString(Charsets.UTF_8)).jsonObject

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.content.orEmpty()
    private fun JsonObject.int(k: String, d: Int = 0) = this[k]?.jsonPrimitive?.int ?: d
    private fun paise(r: Double) = (r * 100).roundToLong()

    private fun entry(o: JsonObject, today: LocalDate, n: Int): Entry {
        val day = today.plusDays(o.int("day").toLong())
        val detail = o.str("detail").replace(Regex("\\{d\\+(\\d+)}")) { today.plusDays(it.groupValues[1].toLong()).toEpochDay().toString() }
        return Entry(
            id = n.toLong(), epochDay = day.toEpochDay(), createdAtMs = n.toLong(),
            type = EntryType.valueOf(o.str("type")), amountPaise = paise(o["rupees"]!!.jsonPrimitive.double),
            category = o.str("category").takeIf { it.isNotEmpty() }?.let { ExpenseCategory.valueOf(it) },
            detail = detail,
        )
    }

    /** "DAY" or "WEEK@+7": the period containing today plus that many days. */
    private fun rangeOf(spec: String, today: LocalDate): LongRange {
        val period = QueryPeriod.valueOf(spec.substringBefore('@'))
        val shift = spec.substringAfter('@', "+0").toLong()
        return Ledger.range(period, today.plusDays(shift))
    }

    @Test fun financeScenarios() {
        val g = load("finance.json")
        val today = LocalDate.parse(g.str("today"))
        for (sc in g["scenarios"]!!.jsonArray.map { it.jsonObject }) {
            val all = sc["entries"]!!.jsonArray.mapIndexed { i, e -> entry(e.jsonObject, today, i + 1) }
            for ((spec, exp) in sc["expect"]!!.jsonObject) {
                val range = rangeOf(spec, today)
                val t = Ledger.totals(all.filter { it.epochDay in range }, all, range)
                val at = "[${sc.str("name")}] $spec"
                val actual = mapOf(
                    "earned" to t.earnedPaise, "received" to t.paidPaise, "advance" to t.advancePaise, "sale" to t.salePaise,
                    "loanTaken" to t.loanTakenPaise, "expense" to t.expensePaise, "loanGiven" to t.loanGivenPaise,
                    "loanDue" to t.loanDuePaise, "cash" to t.cashInHandPaise, "owed" to t.owedPaise,
                )
                for ((field, v) in exp.jsonObject) assertEquals("$at $field", paise(v.jsonPrimitive.double), actual.getValue(field))
            }
            for ((off, expected) in sc["dueOn"]!!.jsonObject) {
                val day = today.plusDays(off.toLong()).toEpochDay()
                val got = FinanceSummary.dueOn(all, day).map { it.person to it.amountPaise }
                val want = expected.jsonArray.map { it.jsonArray[0].jsonPrimitive.content to paise(it.jsonArray[1].jsonPrimitive.double) }
                assertEquals("[${sc.str("name")}] dueOn $off", want, got)
            }
        }
    }

    @Test fun loanInstallments() {
        val g = load("finance.json")
        val today = LocalDate.parse(g.str("today"))
        for (c in g["installments"]!!.jsonArray.map { it.jsonObject }) {
            val e = entry(
                JsonObject(mapOf("type" to JsonPrimitive("LOAN_TAKEN"), "day" to c["day"]!!, "rupees" to c["rupees"]!!, "detail" to c["detail"]!!)), today, 1,
            )
            val want = c["parts"]!!.jsonArray.map { it.jsonArray[0].jsonPrimitive.int.toLong() + today.toEpochDay() to paise(it.jsonArray[1].jsonPrimitive.double) }
            assertEquals("[${c.str("name")}]", want, Loans.installments(e))
            assertEquals("[${c.str("name")}] parts add up to the loan", if (want.isEmpty()) 0L else e.amountPaise, want.sumOf { it.second })
        }
    }

    @Test fun summaryRowsHaveOneColourPerKindEverywhere() {
        val all = listOf(
            Entry(epochDay = 1, createdAtMs = 1, type = EntryType.WORK, amountPaise = 60000),
            Entry(epochDay = 1, createdAtMs = 2, type = EntryType.SALE, amountPaise = 200000, detail = "item=Wheat"),
            Entry(epochDay = 1, createdAtMs = 3, type = EntryType.EXPENSE, amountPaise = 9000),
            Entry(epochDay = 1, createdAtMs = 4, type = EntryType.LOAN_TAKEN, amountPaise = 100000, detail = "loan=;who=Ramesh"),
        )
        val rows = FinanceSummary.rows(Ledger.totals(all))
        assertEquals(listOf("EARNED", "SALE", "LOAN_TAKEN", "EXPENSE", "CASH_IN_HAND"), rows.map { it.kind.name })
        val tone = rows.associate { it.kind to it.tone }
        assertEquals(Tone.GREEN, tone[FinanceKind.EARNED]); assertEquals(Tone.GREEN, tone[FinanceKind.SALE])
        assertEquals(Tone.RED, tone[FinanceKind.EXPENSE]); assertEquals(Tone.INDIGO, tone[FinanceKind.LOAN_TAKEN])
        // The ledger line of an entry takes its colour from the same kind as its summary row.
        for (e in all) assertEquals(tone[FinanceKind.of(e.type)], FinanceKind.of(e.type).tone)
        // 600 earned in hand + 2000 sale + 1000 loan - 90 spent
        assertEquals(351000L, rows.last().paise)
        assertEquals("+ ", rows.last().sign)
        assertEquals(Tone.RED, SummaryRow(FinanceKind.CASH_IN_HAND, -1).tone)
        assertEquals("– ", SummaryRow(FinanceKind.CASH_IN_HAND, -1).sign)
        // Hisaab shows every kind even when zero; Talk hides the zero ones.
        assertEquals(9, FinanceSummary.rows(Totals(), includeZero = true).size)
        // Talk folds earned and received into one Income line: max(earned, received), advances stay on their own line.
        val talk = FinanceSummary.rows(Totals(earnedPaise = 60000, paidPaise = 70000, advancePaise = 30000), combineIncome = true)
        assertEquals(listOf(FinanceKind.INCOME, FinanceKind.ADVANCE, FinanceKind.CASH_IN_HAND), talk.map { it.kind })
        assertEquals(70000L, talk.first().paise)
        assertEquals(listOf(FinanceKind.CASH_IN_HAND), FinanceSummary.rows(Totals()).map { it.kind })
    }

    @Test fun groupsListEachKindNewestFirst() {
        val a = Entry(epochDay = 1, createdAtMs = 1, type = EntryType.EXPENSE, amountPaise = 100)
        val b = Entry(epochDay = 2, createdAtMs = 2, type = EntryType.EXPENSE, amountPaise = 200)
        val c = Entry(epochDay = 1, createdAtMs = 3, type = EntryType.SALE, amountPaise = 300)
        val groups = FinanceSummary.groups(listOf(a, b, c))
        assertEquals(listOf(FinanceKind.SALE, FinanceKind.EXPENSE), groups.keys.toList())
        assertEquals(listOf(b, a), groups.getValue(FinanceKind.EXPENSE))
    }

    @Test fun followUpQuestionsAndAnswers() {
        val g = load("followup.json")
        val today = LocalDate.parse(g.str("today"))
        for (c in g["pending"]!!.jsonArray.map { it.jsonObject }) {
            val d = DraftEntry(EntryType.valueOf(c.str("type")), paise(c["rupees"]!!.jsonPrimitive.double), detail = c.str("detail"), dayOffset = c.int("dayOffset"))
            assertEquals("[${c.str("name")}]", c["ask"]!!.jsonArray.map { it.jsonPrimitive.content }, FollowUp.pending(d).map { it.name })
        }
        for (c in g["answers"]!!.jsonArray.map { it.jsonObject }) {
            val d = DraftEntry(EntryType.valueOf(c.str("type")), 60000, detail = c.str("detail"))
            val out = FollowUp.apply(d, Ask.valueOf(c.str("ask")), c.str("heard"), today)
            val want = c.str("expectDetail").replace(Regex("@\\+(\\d+)")) { today.plusDays(it.groupValues[1].toLong()).toEpochDay().toString() }
            assertEquals("[${c.str("name")}] detail", want, out.detail)
            assertEquals("[${c.str("name")}] dayOffset", c.int("expectDayOffset"), out.dayOffset)
        }
        for (c in g["expand"]!!.jsonArray.map { it.jsonObject }) {
            val d = DraftEntry(EntryType.WORK, paise(c["rupees"]!!.jsonPrimitive.double), detail = c.str("detail"), dayOffset = c.int("dayOffset"))
            val got = FollowUp.expand(d).map { listOf(it.type.name, it.amountPaise / 100, it.detail, it.dayOffset) }
            val want = c["expect"]!!.jsonArray.map { e -> e.jsonArray.let { listOf(it[0].jsonPrimitive.content, it[1].jsonPrimitive.int.toLong(), it[2].jsonPrimitive.content, it[3].jsonPrimitive.int) } }
            assertEquals("[${c.str("name")}]", want, got)
        }
        for (c in g["sales"]!!.jsonArray.map { it.jsonObject }) {
            val d = DraftEntry(EntryType.WORK, paise(c["rupees"]!!.jsonPrimitive.double), hours = c["hours"]?.jsonPrimitive?.double)
            val out = FollowUp.reclassifySale(d, c.str("heard"))
            assertEquals("[${c.str("heard")}]", c.str("expectType"), out.type.name)
            if (c.str("expectItem").isNotEmpty()) assertEquals(c.str("expectItem"), Detail.decode(out.detail).item)
        }
    }

    @Test fun everyFollowUpQuestionIsSpokenInAllSixLanguages() {
        val draft = DraftEntry(EntryType.WORK, 60000)
        for (lang in Lang.entries) {
            val s = Strings(lang)
            for (ask in Ask.entries) assertTrue("$lang $ask", s.askFor(ask, draft).isNotBlank())
            assertTrue("$lang due with person", s.loanDueSpoken(25000, "Ramesh").isNotBlank())
            assertTrue("$lang due without person", s.loanDueSpoken(25000, "").isNotBlank())
            for (k in FinanceKind.entries) assertTrue("$lang $k", s.kindLabel(k).isNotBlank())
            for (sl in WorkSlot.entries) assertTrue(s.slotName(sl).isNotBlank())
            for (p in RepayPlan.entries) assertTrue(s.planName(p).isNotBlank())
            assertTrue(s.readback(listOf(DraftEntry(EntryType.SALE, 500000, detail = "item=Wheat"))).isNotBlank())
            assertTrue(s.shiftLine("slot=MORNING;from=06:00;to=14:00").contains("06:00"))
            assertTrue(s.repayLine("plan=WEEKLY;inst=4").contains("4"))
            // No placeholder may leak into a spoken line.
            for (line in listOf(s.loanDueSpoken(25000, "Ramesh"), s.askPaymentFor(50000), s.askSaleItem(50000), s.askLoanFrom(100000), s.askAdvanceFrom(30000))) {
                assertTrue("$lang leaked a placeholder: $line", !line.contains("{0}") && !line.contains("{1}"))
            }
            assertEquals("$lang missing: ${s.missing}", emptySet<String>(), s.missing.toSet())
        }
    }

    @Test fun daySummaryIsSpokenWithSaleLoanDueAndCashInHand() {
        // wage 500 + advance 300 + loan 1000 + sale 2000 - expense 200 - loan part due 250 = 3350
        val t = Totals(paidPaise = 50000, advancePaise = 30000, salePaise = 200000, loanTakenPaise = 100000, expensePaise = 20000, loanDuePaise = 25000)
        assertEquals(335000L, t.cashInHandPaise)
        val en = Strings(Lang.EN).let { it.daySummarySpoken(it.today, t) }
        assertTrue(en, en.contains("Sale") && en.contains("Loan to pay back") && en.contains("Cash in hand"))
        assertTrue(en, Regex("3,?350").containsMatchIn(en) || en.contains("three thousand"))
        for (lang in Lang.entries) {
            val s = Strings(lang)
            val spoken = s.daySummarySpoken(s.today, t)
            assertTrue("$lang leaked a placeholder: $spoken", !spoken.contains("{0}"))
            assertEquals("$lang missing: ${s.missing}", emptySet<String>(), s.missing.toSet())
        }
    }

    @Test fun loanDueNotificationTextIsOneLinePerPartInEveryLanguage() {
        val today = LocalDate.parse("2026-12-16").toEpochDay()
        val loan = Entry(epochDay = today - 3, createdAtMs = 1, type = EntryType.LOAN_TAKEN, amountPaise = 60000, detail = "loan=;who=Ramesh;plan=DAILY;inst=3")
        // parts due -2 (overdue), -1 (overdue), today: 200 each
        val dues = Loans.dues(listOf(loan), today..today)
        assertEquals(listOf(true, true, false), dues.map { it.overdue })
        for (lang in Lang.entries) {
            val s = Strings(lang)
            val lines = s.loanDueLines(dues).lines()
            assertEquals("$lang", 3, lines.size)
            assertTrue("$lang overdue label", lines[0].contains(s.overdueLabel) && lines[2].contains(s.dueToday))
            assertTrue("$lang amount", lines.all { it.contains("200") })
            assertEquals("$lang missing: ${s.missing}", emptySet<String>(), s.missing.toSet())
        }
        assertEquals("", Strings(Lang.EN).loanDueLines(emptyList()))
        // Unpaid parts keep showing as overdue, so the worker keeps being reminded until they pay.
        assertEquals(3, Loans.dues(listOf(loan), (today + 5)..(today + 5)).size)
        // Silent (empty list = no notification): everything repaid, or every part still in the future.
        val repaid = Entry(epochDay = today - 1, createdAtMs = 2, type = EntryType.EXPENSE, amountPaise = 60000, category = ExpenseCategory.LOAN, detail = "loan=;who=Ramesh")
        assertTrue(Loans.dues(listOf(loan, repaid), today..today).isEmpty())
        val future = loan.copy(epochDay = today)
        assertTrue(Loans.dues(listOf(future), today..today).isEmpty())
    }
}
