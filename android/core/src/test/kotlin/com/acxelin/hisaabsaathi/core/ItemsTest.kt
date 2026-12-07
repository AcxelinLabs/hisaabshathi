package com.acxelin.hisaabsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Food said with an amount is noted with its meal; loans with what they were for. */
class ItemsTest {
    private fun lines(text: String) = RuleBasedExtractor.extract(text).entries
    private fun one(text: String) = lines(text).single()

    @Test fun foodAndMealInEveryLanguage() {
        val said = mapOf(
            "नाश्ते में समोसा और चाय 30 रुपये" to "food=SAMOSA,TEA;meal=BREAKFAST",
            "ଜଳଖିଆରେ ଚା ସିଙ୍ଗଡ଼ା 25 ଟଙ୍କା" to "food=TEA,SAMOSA;meal=BREAKFAST",
            "టిఫిన్ ఇడ్లీ వడ 40 రూపాయలు" to "food=IDLI,VADA;meal=BREAKFAST",
            "ಮಧ್ಯಾಹ್ನ ಊಟ ಅನ್ನ ಸಾರು 60 ರೂಪಾಯಿ" to "food=RICE;meal=LUNCH",
            "இரவு பரோட்டா 50 ரூபாய்" to "food=PARATHA;meal=DINNER",
            "dinner biryani 120 rupees" to "food=BIRYANI;meal=DINNER",
        )
        val wrong = said.mapNotNull { (text, want) ->
            val e = lines(text).singleOrNull()
            val got = e?.let { "${it.type}/${it.category}/${it.detail}" }
            if (e != null && e.type == EntryType.EXPENSE && e.category == ExpenseCategory.FOOD && e.detail == want) null else "$text → $got"
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test fun eachFoodGoesWithItsAmount() {
        val l = lines("चाय 10 रुपये समोसा 20 रुपये")
        assertEquals(listOf(1_000L, 2_000L), l.map { it.amountPaise })
        assertEquals(listOf("food=TEA", "food=SAMOSA"), l.map { it.detail })
    }

    @Test fun loansTakenAndRepaid() {
        one("बाइक लोन की किस्त 2000 रुपये").let {
            assertEquals(EntryType.EXPENSE, it.type); assertEquals(ExpenseCategory.LOAN, it.category); assertEquals("loan=BIKE", it.detail)
        }
        one("car loan emi 5000").let { assertEquals(ExpenseCategory.LOAN, it.category); assertEquals("loan=CAR", it.detail) }
        one("गोल्ड लोन लिया 10000").let { assertEquals(EntryType.ADVANCE, it.type); assertEquals("loan=GOLD", it.detail) }
        one("ମୋବାଇଲ୍ କିସ୍ତି 1500 ଟଙ୍କା").let { assertEquals(ExpenseCategory.LOAN, it.category); assertEquals("loan=PHONE", it.detail) }
    }

    @Test fun shownInTheWorkersLanguage() {
        assertEquals("समोसा, चाय · नाश्ता", Strings(Lang.HI).describe("food=SAMOSA,TEA;meal=BREAKFAST"))
        assertEquals("Bike loan", Strings(Lang.EN).describe("loan=BIKE"))
        assertEquals("ಬೈಕ್ ಸಾಲ", Strings(Lang.KN).describe("loan=BIKE"))
        assertTrue(Strings(Lang.HI).readback(lines("बाइक की किस्त 2000 रुपये")).startsWith("बाइक लोन की किस्त पर खर्च"))
        for (l in Lang.entries) {
            val s = Strings(l)
            s.describe("food=SAMOSA;meal=LUNCH;loan=GROUP"); s.describe("loan=")
            assertEquals("$l: ${s.missing}", emptySet<String>(), s.missing)
        }
    }

    @Test fun plainSpendingAndUniversalItems() {
        one("बस टिकट 40 रुपये").let {
            assertEquals(ExpenseCategory.TRAVEL, it.category)
            assertEquals("बस टिकट", Detail.decode(it.detail).item)
        }
        one("300 एडवांस लिया").let { assertEquals(EntryType.ADVANCE, it.type); assertEquals("", it.detail) }
        one("bought shirt 400").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(ExpenseCategory.CLOTHES, it.category)
            assertEquals("Shirt", Detail.decode(it.detail).item)
        }
        one("gas cylinder 900").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(ExpenseCategory.BILLS, it.category)
            assertEquals("Gas cylinder", Detail.decode(it.detail).item)
        }
        one("bought umbrella 180").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(ExpenseCategory.OTHER, it.category)
            assertEquals("Umbrella", Detail.decode(it.detail).item)
        }
        one("school fees 600").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(ExpenseCategory.FAMILY, it.category)
        }
        one("cycle puncture 50").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(ExpenseCategory.TOOLS, it.category)
        }
    }

    @Test fun snacksMultiClauseAndMeals() {
        one("evening pani puri 50").let {
            assertEquals(ExpenseCategory.FOOD, it.category)
            val d = Detail.decode(it.detail)
            assertEquals(listOf("CHAAT"), d.foods)
            assertEquals(Meal.SNACK, d.meal)
        }
        val multi = lines("morning tea 20, lunch 80, shirt 400")
        assertEquals(3, multi.size)
        assertEquals(ExpenseCategory.FOOD, multi[0].category)
        assertEquals("food=TEA;meal=BREAKFAST", multi[0].detail)
        assertEquals(ExpenseCategory.FOOD, multi[1].category)
        assertEquals("meal=LUNCH", multi[1].detail)
        assertEquals(ExpenseCategory.CLOTHES, multi[2].category)
        assertEquals("Shirt", Detail.decode(multi[2].detail).item)
    }

    @Test fun categorySpendingQuestionsAndVoicePatch() {
        val qClothes = RuleBasedExtractor.extract("what is my spending on clothes?").query
        assertEquals(QueryTopic.EXPENSE, qClothes?.topic)
        assertEquals(ExpenseCategory.CLOTHES, qClothes?.category)

        val qFood = RuleBasedExtractor.extract("how much did I spend on food this week?").query
        assertEquals(QueryPeriod.WEEK, qFood?.period)
        assertEquals(QueryTopic.EXPENSE, qFood?.topic)
        assertEquals(ExpenseCategory.FOOD, qFood?.category)

        val qHindi = RuleBasedExtractor.extract("इस महीने कपड़ों पर कितना खर्च हुआ?").query
        assertEquals(QueryPeriod.MONTH, qHindi?.period)
        assertEquals(QueryTopic.EXPENSE, qHindi?.topic)
        assertEquals(ExpenseCategory.CLOTHES, qHindi?.category)

        val base = DraftEntry(EntryType.EXPENSE, 40_000L, category = ExpenseCategory.OTHER, dayOffset = 0)
        assertEquals(55_000L, RuleBasedExtractor.patchSingleDraft(base, "no, 550")?.amountPaise)
        assertEquals(-1, RuleBasedExtractor.patchSingleDraft(base, "yesterday")?.dayOffset)
        assertEquals(EntryType.ADVANCE, RuleBasedExtractor.patchSingleDraft(base, "no, advance")?.type)
        assertEquals(ExpenseCategory.CLOTHES, RuleBasedExtractor.patchSingleDraft(base, "clothes")?.category)
        assertEquals(null, RuleBasedExtractor.patchSingleDraft(base, "no"))
    }

    @Test fun halfDayOvertimeAndSharedUpiScreenshots() {
        // Half-day (with and without explicit amount)
        one("today half day").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(4.0, it.hours!!, 0.01)
            assertEquals(0L, it.amountPaise)
        }
        one("कल आधा दिन 300 रुपये").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(-1, it.dayOffset)
            assertEquals(4.0, it.hours!!, 0.01)
            assertEquals(30_000L, it.amountPaise)
        }
        // Overtime summed with base shift
        one("8 hours work 600 and 2 hours overtime 200").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(10.0, it.hours!!, 0.01)
            assertEquals(80_000L, it.amountPaise)
        }
        one("2 hours overtime 150").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(2.0, it.hours!!, 0.01)
            assertEquals(15_000L, it.amountPaise)
        }

        // Shared UPI screenshot: received from contractor (ignores 12-digit UTR)
        val gpayReceived = """
            Google Pay
            Received from
            Raju Contractor
            ₹1,500
            Completed · 7 Dec 2026
            UPI transaction ID: 432198765432
        """.trimIndent()
        val (recDraft, recKind) = ReceiptReader.readSharedUpi(gpayReceived)
        assertEquals(EntryType.PAYMENT, recDraft.type)
        assertEquals(PhotoKind.SALARY, recKind)
        assertEquals(150_000L, recDraft.amountPaise)
        assertEquals("Raju Contractor", Detail.decode(recDraft.detail).contractor)

        // Shared UPI screenshot: paid to merchant (auto-categorized)
        val phonePePaid = """
            PhonePe
            Transaction Successful
            Paid to
            Sharma Medical Pharmacy
            ₹340
            UTR 987654321098
        """.trimIndent()
        val (paidDraft, paidKind) = ReceiptReader.readSharedUpi(phonePePaid)
        assertEquals(EntryType.EXPENSE, paidDraft.type)
        assertEquals(PhotoKind.BILL, paidKind)
        assertEquals(ExpenseCategory.HEALTH, paidDraft.category)
        assertEquals(34_000L, paidDraft.amountPaise)
        assertEquals("Sharma Medical Pharmacy", Detail.decode(paidDraft.detail).item)

        // Shared UPI screenshot: advance
        val paytmAdvance = """
            Paytm
            Paid to you
            ₹500
            Note: Site advance
            From Ramesh
        """.trimIndent()
        val (advDraft, advKind) = ReceiptReader.readSharedUpi(paytmAdvance)
        assertEquals(EntryType.ADVANCE, advDraft.type)
        assertEquals(PhotoKind.ADVANCE, advKind)
        assertEquals(50_000L, advDraft.amountPaise)
        assertEquals("Ramesh", Detail.decode(advDraft.detail).contractor)
    }

    @Test fun allNewStringsPresentInEveryLanguage() {
        for (l in Lang.entries) {
            val s = Strings(l)
            ExpenseCategory.entries.forEach { s.categoryName(it) }
            Meal.entries.forEach { s.mealName(it) }
            s.categoryExpenseAnswer(QueryPeriod.WEEK, ExpenseCategory.CLOTHES, 40_000L)
            s.spendingBreakdown; s.itemLabel; s.searchLedgerHint; s.quickRepeatTitle
            assertTrue(s.trySayingExamples.size >= 6)
            assertEquals("$l missing: ${s.missing}", emptySet<String>(), s.missing)
        }
    }
}
