package com.acxelinlabs.hisaabsaathi.core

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
        one("गोल्ड लोन लिया 10000").let { assertEquals(EntryType.LOAN_TAKEN, it.type); assertEquals("loan=GOLD", it.detail) }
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
            assertEquals(ExpenseCategory.CLOTHES, it.category)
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

    @Test fun generalisedSpendingSentencesInAllSixLanguages() {
        // English: "paid ... for <item>", "<N> for <item>", "<item> cost <N>" — never mistaken for wages received!
        one("paid 200 for mosquito net").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(20_000L, it.amountPaise)
            assertTrue(Detail.decode(it.detail).item.lowercase().contains("mosquito"))
        }
        one("wall clock cost 350").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(ExpenseCategory.OTHER, it.category)
            assertEquals(35_000L, it.amountPaise)
            assertEquals("Wall clock", Detail.decode(it.detail).item)
        }
        one("150 for duplicate key").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(15_000L, it.amountPaise)
        }
        one("gave 120 for haircut").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(ExpenseCategory.FAMILY, it.category)
            assertEquals("Haircut", Detail.decode(it.detail).item)
        }
        // Contractor paying wages STILL stays PAYMENT!
        one("Raju contractor paid 500").let {
            assertEquals(EntryType.PAYMENT, it.type)
            assertEquals(50_000L, it.amountPaise)
        }
        // Hindi, Odia, Telugu, Kannada, Tamil generalised spending sentences
        one("मैंने मच्छरदानी के लिए 250 दिए").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(25_000L, it.amountPaise)
            assertEquals(Text.normalize("मच्छरदानी"), Detail.decode(it.detail).item)
        }
        one("200 का थैला लिया").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(20_000L, it.amountPaise)
            assertEquals("थैला", Detail.decode(it.detail).item)
        }
        one("ଛତା ପାଇଁ 200 ଦେଲି").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(ExpenseCategory.CLOTHES, it.category)
            assertEquals(20_000L, it.amountPaise)
        }
        one("గొడుగుకు 200 ఇచ్చాను").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(20_000L, it.amountPaise)
        }
        one("ಛತ್ರಿಗೆ 200 ಕೊಟ್ಟೆ").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(20_000L, it.amountPaise)
        }
        one("குடைக்கு 200 கொடுத்தேன்").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(20_000L, it.amountPaise)
        }
        one("செருப்பு 250 வாங்கினேன்").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(ExpenseCategory.CLOTHES, it.category)
            assertEquals(25_000L, it.amountPaise)
        }
    }

    @Test fun loansTakenAndGivenToFriendsAcrossLanguages() {
        // Loans taken (borrowed)
        one("took 2000 loan from Raju").let {
            assertEquals(EntryType.LOAN_TAKEN, it.type)
            assertEquals(200_000L, it.amountPaise)
            assertEquals("Raju", Detail.decode(it.detail).contractor)
        }
        one("borrowed 500 from my friend Suresh").let {
            assertEquals(EntryType.LOAN_TAKEN, it.type)
            assertEquals(50_000L, it.amountPaise)
            val d = Detail.decode(it.detail)
            assertEquals(LoanKind.FRIEND, d.loanKind)
            assertEquals("Suresh", d.contractor)
        }
        one("राजू से 2000 उधार लिया").let {
            assertEquals(EntryType.LOAN_TAKEN, it.type)
            assertEquals(200_000L, it.amountPaise)
            assertEquals("राजू", Detail.decode(it.detail).contractor)
        }
        one("ରମେଶ ଠାରୁ 2000 କରଜ ନେଲି").let {
            assertEquals(EntryType.LOAN_TAKEN, it.type)
            assertEquals(200_000L, it.amountPaise)
            assertEquals("ରମେଶ", Detail.decode(it.detail).contractor)
        }
        one("రమేష్ దగ్గర 2000 అప్పు తీసుకున్నాను").let {
            assertEquals(EntryType.LOAN_TAKEN, it.type)
            assertEquals(200_000L, it.amountPaise)
            assertEquals("రమేష్", Detail.decode(it.detail).contractor)
        }
        one("ರಮೇಶ್ ಹತ್ತಿರ 2000 ಸಾಲ ತಗೊಂಡೆ").let {
            assertEquals(EntryType.LOAN_TAKEN, it.type)
            assertEquals(200_000L, it.amountPaise)
            assertEquals("ರಮೇಶ್", Detail.decode(it.detail).contractor)
        }
        one("ரமேஷ் கிட்ட 2000 கடன் வாங்கினேன்").let {
            assertEquals(EntryType.LOAN_TAKEN, it.type)
            assertEquals(200_000L, it.amountPaise)
            assertEquals("ரமேஷ்", Detail.decode(it.detail).contractor)
        }

        // Loans given (lent)
        one("lent 500 to my friend Ravi").let {
            assertEquals(EntryType.LOAN_GIVEN, it.type)
            assertEquals(50_000L, it.amountPaise)
            val d = Detail.decode(it.detail)
            assertEquals(LoanKind.FRIEND, d.loanKind)
            assertEquals("Ravi", d.contractor)
        }
        one("gave 1000 loan to Suresh").let {
            assertEquals(EntryType.LOAN_GIVEN, it.type)
            assertEquals(100_000L, it.amountPaise)
            assertEquals("Suresh", Detail.decode(it.detail).contractor)
        }
        one("सुरेश को 1000 उधार दिया").let {
            assertEquals(EntryType.LOAN_GIVEN, it.type)
            assertEquals(100_000L, it.amountPaise)
            assertEquals("सुरेश", Detail.decode(it.detail).contractor)
        }
        one("ସୁରେଶକୁ 1000 କରଜ ଦେଲି").let {
            assertEquals(EntryType.LOAN_GIVEN, it.type)
            assertEquals(100_000L, it.amountPaise)
            assertEquals("ସୁରେଶ", Detail.decode(it.detail).contractor)
        }
        one("సురేష్ కి 1000 అప్పు ఇచ్చాను").let {
            assertEquals(EntryType.LOAN_GIVEN, it.type)
            assertEquals(100_000L, it.amountPaise)
            assertEquals("సురేష్", Detail.decode(it.detail).contractor)
        }
        one("ಸುರೇಶ್ ಗೆ 1000 ಸಾಲ ಕೊಟ್ಟೆ").let {
            assertEquals(EntryType.LOAN_GIVEN, it.type)
            assertEquals(100_000L, it.amountPaise)
            assertEquals("ಸುರೇಶ್", Detail.decode(it.detail).contractor)
        }
        one("சுரேஷுக்கு 1000 கடன் கொடுத்தேன்").let {
            assertEquals(EntryType.LOAN_GIVEN, it.type)
            assertEquals(100_000L, it.amountPaise)
            assertEquals("சுரேஷ்", Detail.decode(it.detail).contractor)
        }

        // Ledger accounting: personal loans do NOT distort daily balance, and DO update cash in hand.
        val t = Ledger.totals(
            listOf(
                Entry(1, 100, 1, EntryType.WORK, 300_000L),
                Entry(2, 100, 2, EntryType.LOAN_TAKEN, 200_000L),
                Entry(3, 100, 3, EntryType.LOAN_GIVEN, 50_000L),
            ),
        )
        assertEquals(300_000L, t.duePaise)
        assertEquals(200_000L, t.loanTakenPaise)
        assertEquals(50_000L, t.loanGivenPaise)
        assertEquals(450_000L, t.inHandPaise)

        // Loan voice queries
        assertEquals(QueryTopic.LOAN, RuleBasedExtractor.extract("how much loan did I take this month?").query?.topic)
        assertEquals(QueryTopic.LOAN, RuleBasedExtractor.extract("इस महीने कितना उधार दिया?").query?.topic)
    }

    @Test fun allNewStringsPresentInEveryLanguage() {
        for (l in Lang.entries) {
            val s = Strings(l)
            EntryType.entries.forEach { s.typeName(it) }
            ExpenseCategory.entries.forEach { s.categoryName(it) }
            Meal.entries.forEach { s.mealName(it) }
            LoanKind.entries.forEach { s.loanName(it) }
            s.categoryExpenseAnswer(QueryPeriod.WEEK, ExpenseCategory.CLOTHES, 40_000L)
            s.answer(Query(QueryPeriod.MONTH, QueryTopic.LOAN), Totals(loanTakenPaise = 200_000L, loanGivenPaise = 50_000L))
            s.contractorAnswer("Raju", null, QueryTopic.LOAN, Totals(loanTakenPaise = 200_000L, loanGivenPaise = 50_000L))
            s.readback(listOf(DraftEntry(EntryType.LOAN_TAKEN, 200_000L, detail = "who=Raju;loan=FRIEND")))
            s.readback(listOf(DraftEntry(EntryType.LOAN_GIVEN, 50_000L, detail = "who=Suresh;loan=FRIEND")))
            s.tapAndSpeak; s.guideHome; s.loansSectionTitle; s.loanPersonLabel
            s.faceLockTitle; s.faceNotMatched; s.tryFaceAgain; s.unlockWithPhoneLock
            s.faceLockedTapHint("Raju"); s.faceEnrollStep(1, 3); s.fromGallery
            s.downloadingUpdate; s.alreadyUpToDate; s.going(Nav.UPDATE_APP); s.updateAvailableSpoken
            s.earningsBreakdown; s.workSourceLabel
            s.readback(listOf(DraftEntry(EntryType.WORK, 60_000L, detail = "item=Selling vegetables")))
            assertEquals(Nav.UPDATE_APP, Navigate.detect("update the app"))
            assertEquals(Nav.UPDATE_APP, Navigate.detect("ऐप अपडेट करो"))
            assertEquals(Nav.UPDATE_APP, Navigate.detect("యాప్ అప్డేట్ చేయండి"))
            assertEquals(Nav.UPDATE_APP, Navigate.detect("ಆ್ಯಪ್ ಅಪ್ಡೇಟ್ ಮಾಡಿ"))
            assertEquals(Nav.UPDATE_APP, Navigate.detect("ஆப் அப்டேட் பண்ணு"))
            assertEquals(Nav.UPDATE_APP, Navigate.detect("ଆପ୍ ଅପଡେଟ୍ କର"))
            for (scr in listOf("home", "ledger", "summary", "type", "review", "settings", "profile")) {
                val vs = s.guideVariants(scr)
                assertTrue("$l $scr variants", vs.size >= 2)
                assertTrue(s.randomGuide(scr, vs.first()) != vs.first())
            }
            // Workers cannot read: every page speaks, and the empty Ledger says what to do aloud.
            assertTrue("$l ledger guide", s.guideLedger.isNotBlank() && s.guideSummary.isNotBlank() && s.ledgerEmptySpoken.isNotBlank())
            s.spendingBreakdown; s.itemLabel; s.searchLedgerHint; s.quickRepeatTitle
            s.due; s.stillOwed; s.allDates; s.pickDate; s.fromBillPhoto
            s.deleteShared; s.deleteSharedQ; s.deleteSharedDone
            s.askSpendWhere(3_000L); s.askEarnFrom(60_000L)
            s.summary(QueryPeriod.DAY, Totals(earnedPaise = 70_000L, expensePaise = 20_000L))
            s.answer(Query(QueryPeriod.DAY, QueryTopic.DUE), Totals(earnedPaise = 70_000L, expensePaise = 20_000L))
            s.daySummarySpoken(s.today, Totals())
            s.daySummarySpoken(s.today, Totals(earnedPaise = 70_000L, advancePaise = 10_000L, paidPaise = 50_000L, expensePaise = 20_000L, loanTakenPaise = 5_000L, loanGivenPaise = 2_000L))
            assertTrue(s.trySayingExamples.size >= 6)
            assertTrue("Home examples should not contain questions: ${s.trySayingExamples}", s.trySayingExamples.none { it.contains("?") })
            assertEquals("$l missing: ${s.missing}", emptySet<String>(), s.missing)
        }
    }

    @Test fun crossLanguageConversionRemovesForeignScriptAcrossAllSixLanguages() {
        // Known item ("రిఛార్జ్") translates cleanly into all 6 languages
        assertEquals("Recharge", Strings(Lang.EN).describe("item=రిఛార్జ్"))
        assertEquals("रिचार्ज", Strings(Lang.HI).describe("item=రిఛార్జ్"))
        assertEquals("ରିଚାର୍ଜ", Strings(Lang.OR).describe("item=రిఛార్జ్"))
        assertEquals("రిఛార్జ్", Strings(Lang.TE).describe("item=రిఛార్జ్"))
        assertEquals("ರೀಚಾರ್ಜ್", Strings(Lang.KN).describe("item=రిఛార్జ్"))
        assertEquals("ரீசார்ஜ்", Strings(Lang.TA).describe("item=రిఛార్జ్"))

        // Reverse direction: English "Recharge" / "Slippers" / "Petrol" translate cleanly into Telugu, Hindi, Kannada, Tamil, Odia
        assertEquals("రిఛార్జ్", Strings(Lang.TE).describe("item=Recharge"))
        assertEquals("चप्पल", Strings(Lang.HI).describe("item=Slippers"))
        assertEquals("పెట్రోల్", Strings(Lang.TE).describe("item=Petrol"))
        assertEquals("மருந்து", Strings(Lang.TA).describe("item=Medicine"))
        assertEquals("ಬಸ್ ಟಿಕೆಟ್", Strings(Lang.KN).describe("item=Bus ticket"))
        assertEquals("ଗ୍ୟାସ୍ ସିଲିଣ୍ଡର୍", Strings(Lang.OR).describe("item=Gas cylinder"))

        // Freeform legacy Telugu item ("రోజు పెట్టాను") and person ("రాజు") never leak Telugu glyphs in English or Hindi
        for (target in listOf(Lang.EN, Lang.HI, Lang.OR, Lang.KN, Lang.TA)) {
            val describedItem = Strings(target).describe("item=రోజు పెట్టాను")
            assertTrue("Expected target script $target, got: $describedItem", ScriptTranslit.isTargetScript(describedItem, target))
            val describedWho = Strings(target).describe("who=రాజు")
            assertTrue("Expected target script $target, got: $describedWho", ScriptTranslit.isTargetScript(describedWho, target))
        }

        // Telugu day/verb filler ("ఈ రోజు 100 పెట్టాను") must NOT leak "రోజు పెట్టాను" into item label
        one("ఈ రోజు 100 పెట్టాను").let {
            assertEquals(EntryType.EXPENSE, it.type)
            assertEquals(10_000L, it.amountPaise)
            assertEquals("", Detail.decode(it.detail).item)
        }

        // Profile line converts Indic name & village cleanly when switching to English or Hindi
        val profile = Profile(name = "అబ్దుల్", village = "బాలానగర్", district = "Hyderabad", state = "Telangana", pin = "500037")
        val enLine = profile.line(Lang.EN)
        assertTrue("Profile EN line leaked non-Latin script: $enLine", ScriptTranslit.isTargetScript(enLine, Lang.EN))
        val hiLine = profile.line(Lang.HI)
        assertTrue("Profile HI line leaked non-Devanagari script: $hiLine", ScriptTranslit.isTargetScript(hiLine, Lang.HI))
    }

    @Test fun upgradedReceiptReaderHandlesIndianBillsDatesAndUpiScreenshots() {
        val today = java.time.LocalDate.of(2026, 12, 9)

        // 1. Indian GST pharmacy bill: picks Grand Total over Sub Total/CGST/SGST/qty/GSTIN/phone, detects HEALTH + merchant + date
        val pharmacyBill = """
            TAX INVOICE
            APOLLO PHARMACY
            GSTIN: 36AAACA1234A1Z5
            Ph: 9876543210  PIN: 500037
            Date: 07-12-2026  Time: 10:34
            Paracetamol 10x5  50.00
            Cough Syrup       120.00
            Sub Total         170.00
            CGST 9%            15.30
            SGST 9%            15.30
            Grand Total      ₹200.60
            Thank you!
        """.trimIndent()
        val med = ReceiptReader.read(pharmacyBill, PhotoKind.BILL, today)!!
        assertEquals(EntryType.EXPENSE, med.type)
        assertEquals(20_060L, med.amountPaise)
        assertEquals(ExpenseCategory.HEALTH, med.category)
        assertEquals(-2, med.dayOffset)
        assertEquals("APOLLO PHARMACY", Detail.decode(med.detail).item)

        // 2. Multi-line Grand Total with OCR space inside grouped rupees ("₹4, 009.50")
        val clothingBill = """
            Ninetine Shopping
            08/12/2026
            Shirt   2,000.00
            Jeans   2,009.50
            Grand Total
            ₹4, 009.50
        """.trimIndent()
        val clothes = ReceiptReader.read(clothingBill, PhotoKind.BILL, today)!!
        assertEquals(400_950L, clothes.amountPaise)
        assertEquals(ExpenseCategory.CLOTHES, clothes.category)
        assertEquals(-1, clothes.dayOffset)
        assertEquals("Ninetine Shopping", Detail.decode(clothes.detail).item)

        // 3. UPI screenshot picked from Gallery under Bill: extracts payee, ignores 12-digit UTR, detects FOOD + date
        val upiShot = """
            PhonePe
            Transaction Successful
            06 Dec 2026, 08:15 PM
            Paid to
            Swiggy
            ₹245
            UTR: 432198765432
        """.trimIndent()
        val upi = ReceiptReader.read(upiShot, PhotoKind.BILL, today)!!
        assertEquals(EntryType.EXPENSE, upi.type)
        assertEquals(24_500L, upi.amountPaise)
        assertEquals(ExpenseCategory.FOOD, upi.category)
        assertEquals(-3, upi.dayOffset)
        assertEquals("Swiggy", Detail.decode(upi.detail).item)

        // 4. Plain handwritten slip does not turn "Total 250" into an item label
        val simple = ReceiptReader.read("Total 250", PhotoKind.BILL, today)!!
        assertEquals(25_000L, simple.amountPaise)
        assertEquals("", Detail.decode(simple.detail).item)
    }

    @Test fun worldwideLocationAndEarningSourcesAcrossAllSixLanguages() {
        // Worldwide postal / ZIP codes & place extraction
        assertTrue(Pin.validPostal("560103"))
        assertTrue(Pin.validPostal("94107"))
        assertTrue(Pin.validPostal("SW1A 1AA"))
        assertTrue(Pin.validPostal("M5V 3L9"))
        assertTrue(Pin.validPostal("2000"))
        assertEquals("94107", SpokenDetails.postal("94107"))
        assertEquals("SW1A 1AA", SpokenDetails.postal("SW1A 1AA"))
        assertEquals("California", SpokenDetails.place("I live in California"))

        // Earning sources across all 6 languages: recorded as WORK (never EXPENSE), with descriptive source preserved
        one("I've earned 600 rupees from selling vegetables").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(60_000L, it.amountPaise)
            val src = Detail.decode(it.detail).item
            assertEquals("Selling vegetables", src)
            assertEquals("सब्ज़ी बेचना", Strings(Lang.HI).describe(it.detail))
            assertEquals("కూరగాయల అమ్మకం", Strings(Lang.TE).describe(it.detail))
        }
        one("sold milk for 400").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(40_000L, it.amountPaise)
            assertTrue(Detail.decode(it.detail).item.isNotEmpty())
        }
        one("सब्जी बेचकर 600 कमाए").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(60_000L, it.amountPaise)
            assertTrue(Detail.decode(it.detail).item.isNotEmpty())
        }
        one("ऑटो चलाकर 700 कमाए").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(70_000L, it.amountPaise)
            assertTrue(Detail.decode(it.detail).item.isNotEmpty())
        }
        one("కూరగాయలు అమ్మి 600 సంపాదించాను").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(60_000L, it.amountPaise)
            assertTrue(Detail.decode(it.detail).item.isNotEmpty())
        }
        one("ತರಕಾರಿ ಮಾರಿ 600 ಸಂಪಾದಿಸಿದೆ").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(60_000L, it.amountPaise)
            assertTrue(Detail.decode(it.detail).item.isNotEmpty())
        }
        one("காய்கறி விற்று 600 சம்பாதிச்சேன்").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(60_000L, it.amountPaise)
            assertTrue(Detail.decode(it.detail).item.isNotEmpty())
        }
        one("ପରିବା ବିକି 600 ରୋଜଗାର କଲି").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(60_000L, it.amountPaise)
            assertTrue(Detail.decode(it.detail).item.isNotEmpty())
        }

        // Source metadata never distorts ledger accounting totals
        val plainTotals = Ledger.totals(listOf(Entry(1, 100, 1, EntryType.WORK, 60_000L)))
        val sourcedTotals = Ledger.totals(listOf(Entry(1, 100, 1, EntryType.WORK, 60_000L, detail = "item=Selling vegetables")))
        assertEquals(plainTotals, sourcedTotals)

        // Work shift time ranges across natural spoken phrasings & languages
        one("I worked from 8pm to 9pm for 600 rupees today").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(60_000L, it.amountPaise)
            assertEquals(1.0, it.hours!!, 0.01)
            assertEquals("8 PM – 9 PM", Detail.decode(it.detail).shift)
            assertTrue(Strings(Lang.EN).workSummaryDetail(it.hours, it.pieces, it.ratePaise, it.detail).contains("8 PM – 9 PM"))
        }
        one("I have earned 500 rupees from 5pm to 10pm").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(50_000L, it.amountPaise)
            assertEquals(5.0, it.hours!!, 0.01)
            assertEquals("5 PM – 10 PM", Detail.decode(it.detail).shift)
        }
        one("worked from 5 to 10 pm earned 500").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(50_000L, it.amountPaise)
            assertEquals(5.0, it.hours!!, 0.01)
            assertEquals("5 PM – 10 PM", Detail.decode(it.detail).shift)
        }
        one("from five pm to ten pm earned 500").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(50_000L, it.amountPaise)
            assertEquals(5.0, it.hours!!, 0.01)
            assertEquals("5 PM – 10 PM", Detail.decode(it.detail).shift)
        }
        one("सुबह 9 बजे से शाम 5 बजे तक काम किया 600 रुपये").let {
            assertEquals(EntryType.WORK, it.type)
            assertEquals(60_000L, it.amountPaise)
            assertEquals(8.0, it.hours!!, 0.01)
            assertEquals("9 AM – 5 PM", Detail.decode(it.detail).shift)
        }
    }

    @Test fun kannadaAndIndicDatesAndDigitsCapturedAccurately() {
        val dec9 = java.time.LocalDate.of(2026, 12, 9)
        fun offset(s: String): Int? = SpokenDate.extract(s, Text.tokens(s), dec9)?.dayOffset
        assertEquals(-5, offset("ಡಿಸೆಂಬರ್ 4 ರಂದು 500 ರೂಪಾಯಿ ಸಂಪಾದಿಸಿದೆ"))
        assertEquals(-5, offset("ಡಿಸೆಂಬರ್ ೪ ರಂದು 500 ರೂಪಾಯಿ ಸಂಪಾದಿಸಿದೆ"))
        assertEquals(-5, offset("4ನೇ ಡಿಸೆಂಬರ್ 500 ರೂಪಾಯಿ ಸಂಪಾದಿಸಿದೆ"))
        assertEquals(-5, offset("ಡಿಸೆಂಬರ್ 4ನೇ ತಾರೀಖು 500 ರೂಪಾಯಿ"))
        assertEquals(-5, offset("ಡಿಸೆಂಬರ್ ನಾಲ್ಕನೇ ತಾರೀಖು 500 ರೂಪಾಯಿ"))
        assertEquals(-5, offset("ಡಿಸೆಂಬರ್ 4ರಂದು 500 ರೂಪಾಯಿ"))
        assertEquals(-5, offset("ಡಿಸೆಂಬರ್ ತಿಂಗಳ 4ನೇ ತಾರೀಖು 500 ರೂಪಾಯಿ"))
        assertEquals(-5, offset("ನಾಲ್ಕನೇ ಡಿಸೆಂಬರ್ 500 ರೂಪಾಯಿ"))
        assertEquals(-4, offset("5th December I earned 500 rupees"))
    }

    @Test fun ocrRejectsGibberishMerchantAndPopulatesStructuredEntryFields() {
        // Mentor screenshot 1: blurry/noisy non-receipt OCR must NOT set merchant to "poy role ok leon".
        val noisy = """
            poy role ok leon
            &৯ 2ao.
            phobo
            ত(প£. 9 InconR
            ন 2v८
            Total 24
        """.trimIndent()
        val parsed = ReceiptReader.read(noisy, PhotoKind.BILL)
        assertTrue(parsed != null)
        assertEquals(2_400L, parsed!!.amountPaise)
        assertEquals("", Detail.decode(parsed.detail).item)

        // Ledger.fromDraft populates dedicated party, reason, and recordedTime columns.
        val entry = Ledger.fromDraft(
            DraftEntry(EntryType.LOAN_TAKEN, 5_000L, detail = "who=Ramesh;loan=FRIEND"),
            today = java.time.LocalDate.of(2026, 12, 9),
            nowMs = 1_796_810_000_000L,
            note = "I took loan Rs. 50 from Ramesh",
            source = "voice",
        )
        assertEquals("Ramesh", entry.party)
        assertEquals("Friend", entry.reason)
        assertTrue(entry.recordedTime.isNotBlank())
    }
}
