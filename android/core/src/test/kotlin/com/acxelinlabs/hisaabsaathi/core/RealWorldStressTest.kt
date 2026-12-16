package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Real-world torture test across:
 * 1. Accounting math (daily balance, advances, expenses, negative balance, contractor dues, loans)
 * 2. All 6 languages + Hinglish/Kanglish/Tenglish/Tanglish natural sentences, dates, shifts, queries, commands
 * 3. Real-world OCR receipts (Costco, Kirana, Pharmacy, Petrol, Hotel, PhonePe/GPay/Paytm, Salary slip, Blurry noise)
 * 4. Spoken TTS formatting (negative balances, zero missing translations, zero script leaks)
 */
class RealWorldStressTest {
    private val dec9 = LocalDate.of(2026, 12, 9)

    private fun extractEntries(text: String) = RuleBasedExtractor.extract(text, dec9).entries
    private fun extractQuery(text: String) = RuleBasedExtractor.extract(text, dec9).query

    @Test fun realWorldEnglishAndHinglishSentences() {
        val cases = listOf(
            // (input, expectedType, expectedPaise, expectedCategoryOrNull, expectedDayOffset)
            listOf("Today I earned 600 rupees", EntryType.WORK, 60_000L, null, 0),
            listOf("Today I spent 30 rupees", EntryType.EXPENSE, 3_000L, ExpenseCategory.OTHER, 0),
            listOf("I earned 500 from selling vegetables", EntryType.WORK, 50_000L, null, 0),
            listOf("I worked 8am to 5pm for 750 rupees", EntryType.WORK, 75_000L, null, 0),
            listOf("Earned 450 driving auto today", EntryType.WORK, 45_000L, null, 0),
            listOf("Got 800 rupees wages from Raju contractor", EntryType.WORK, 80_000L, null, 0),
            listOf("Took 300 advance from contractor", EntryType.ADVANCE, 30_000L, null, 0),
            listOf("I took loan Rs. 50 from Ramesh", EntryType.LOAN_TAKEN, 5_000L, null, 0),
            listOf("Gave 1000 loan to Suresh", EntryType.LOAN_GIVEN, 100_000L, null, 0),
            listOf("Spent 250 on petrol", EntryType.EXPENSE, 25_000L, ExpenseCategory.TRAVEL, 0),
            listOf("Paid 199 for mobile recharge", EntryType.EXPENSE, 19_900L, ExpenseCategory.PHONE, 0),
            listOf("Bought medicines for 180 rupees", EntryType.EXPENSE, 18_000L, ExpenseCategory.HEALTH, 0),
            listOf("Paid 3500 room rent", EntryType.EXPENSE, 350_000L, ExpenseCategory.RENT, 0),
            listOf("Sent 5000 home to family", EntryType.EXPENSE, 500_000L, ExpenseCategory.HOME, 0),
            listOf("Bought slippers for 220", EntryType.EXPENSE, 22_000L, ExpenseCategory.CLOTHES, 0),
            listOf("Paid 150 for mosquito net", EntryType.EXPENSE, 15_000L, ExpenseCategory.BILLS, 0),
            listOf("Electricity bill 650 rupees", EntryType.EXPENSE, 65_000L, ExpenseCategory.BILLS, 0),
            listOf("School fees 1200 rupees", EntryType.EXPENSE, 120_000L, ExpenseCategory.FAMILY, 0),
            listOf("Cycle puncture repair 50 rupees", EntryType.EXPENSE, 5_000L, ExpenseCategory.TOOLS, 0),
            listOf("I earned 500 on 5 December", EntryType.WORK, 50_000L, null, -4),
            listOf("Yesterday spent 120 on lunch", EntryType.EXPENSE, 12_000L, ExpenseCategory.FOOD, -1),
            listOf("3 days ago earned 650 rupees", EntryType.WORK, 65_000L, null, -3),
            listOf("aaj 600 rupaye kamaye", EntryType.WORK, 60_000L, null, 0),
            listOf("kal 40 rupaye auto mein kharch kiye", EntryType.EXPENSE, 4_000L, ExpenseCategory.TRAVEL, -1),
            listOf("ramesh se 500 udhar liya", EntryType.LOAN_TAKEN, 50_000L, null, 0),
            listOf("dawai 150 rupaye kharch", EntryType.EXPENSE, 15_000L, ExpenseCategory.HEALTH, 0),
        )
        val failures = ArrayList<String>()
        for (c in cases) {
            val text = c[0] as String
            val expType = c[1] as EntryType
            val expPaise = c[2] as Long
            val expCat = c[3] as ExpenseCategory?
            val expOff = c[4] as Int
            val got = extractEntries(text)
            val match = got.firstOrNull { it.type == expType && it.amountPaise == expPaise }
            if (match == null) {
                failures += "INPUT='$text' EXPECTED=($expType, $expPaise, $expCat, off=$expOff) GOT=$got"
            } else {
                if (expCat != null && match.category != expCat) {
                    failures += "CAT MISMATCH INPUT='$text' EXPECTED=$expCat GOT=${match.category} (full=$match)"
                }
                if (match.dayOffset != expOff) {
                    failures += "DATE MISMATCH INPUT='$text' EXPECTED=$expOff GOT=${match.dayOffset} (full=$match)"
                }
            }
        }
        assertTrue("English/Hinglish failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun realWorldAllSixIndianLanguages() {
        val cases = listOf(
            // Hindi
            listOf("आज मैंने 600 रुपये कमाए", EntryType.WORK, 60_000L, null, 0),
            listOf("आज मैंने 30 रुपये खर्च किए", EntryType.EXPENSE, 3_000L, ExpenseCategory.OTHER, 0),
            listOf("5 दिसंबर को 500 रुपये कमाए", EntryType.WORK, 50_000L, null, -4),
            listOf("रमेश से 50 रुपये उधार लिया", EntryType.LOAN_TAKEN, 5_000L, null, 0),
            listOf("सुरेश को 1000 रुपये उधार दिया", EntryType.LOAN_GIVEN, 100_000L, null, 0),
            listOf("राजू ठेकेदार से 300 रुपये एडवांस लिया", EntryType.ADVANCE, 30_000L, null, 0),
            listOf("सब्जी बेचकर 700 रुपये कमाए", EntryType.WORK, 70_000L, null, 0),
            listOf("चाय पर 20 रुपये खर्च किए", EntryType.EXPENSE, 2_000L, ExpenseCategory.FOOD, 0),
            // Telugu
            listOf("ఈరోజు 600 రూపాయలు సంపాదించాను", EntryType.WORK, 60_000L, null, 0),
            listOf("ఈరోజు 30 రూపాయలు ఖర్చు చేశాను", EntryType.EXPENSE, 3_000L, ExpenseCategory.OTHER, 0),
            listOf("డిసెంబర్ 4న 500 రూపాయలు సంపాదించాను", EntryType.WORK, 50_000L, null, -5),
            listOf("రమేష్ దగ్గర 50 రూపాయలు అప్పు తీసుకున్నాను", EntryType.LOAN_TAKEN, 5_000L, null, 0),
            listOf("ఆటోకు 40 రూపాయలు ఖర్చు అయింది", EntryType.EXPENSE, 4_000L, ExpenseCategory.TRAVEL, 0),
            listOf("మందులకు 250 రూపాయలు ఖర్చు", EntryType.EXPENSE, 25_000L, ExpenseCategory.HEALTH, 0),
            listOf("కూరగాయలు అమ్మి 500 రూపాయలు సంపాదించాను", EntryType.WORK, 50_000L, null, 0),
            // Kannada
            listOf("ಇವತ್ತು 600 ರೂಪಾಯಿ ಸಂಪಾದಿಸಿದೆ", EntryType.WORK, 60_000L, null, 0),
            listOf("ಇವತ್ತು 30 ರೂಪಾಯಿ ಖರ್ಚು ಮಾಡಿದೆ", EntryType.EXPENSE, 3_000L, ExpenseCategory.OTHER, 0),
            listOf("ಡಿಸೆಂಬರ್ 4 ರಂದು 500 ರೂಪಾಯಿ ಸಂಪಾದಿಸಿದೆ", EntryType.WORK, 50_000L, null, -5),
            listOf("4ನೇ ಡಿಸೆಂಬರ್ 500 ರೂಪಾಯಿ ಸಂಪಾದಿಸಿದೆ", EntryType.WORK, 50_000L, null, -5),
            listOf("ನಾನು ಡಿಸೆಂಬರ್ ನಾಲ್ಕನೇ ತಾರೀಖು ನಾನೂರು ರೂಪಾಯಿ ಸಂಪಾದಿಸಿದೆ", EntryType.WORK, 40_000L, null, -5),
            listOf("ಡಿಸೆಂಬರ್‌ನಲ್ಲಿ 4ನೇ ತಾರೀಖು 400 ರೂಪಾಯಿ ಸಂಪಾದಿಸಿದೆ", EntryType.WORK, 40_000L, null, -5),
            listOf("ನಾಲ್ಕನೇ ಡಿಸೆಂಬರ್ 400 ರೂಪಾಯಿ ಗಳಿಸಿದೆ", EntryType.WORK, 40_000L, null, -5),
            listOf("ರಮೇಶ್ ಅವರಿಂದ 50 ರೂಪಾಯಿ ಸಾಲ ತಗೊಂಡೆ", EntryType.LOAN_TAKEN, 5_000L, null, 0),
            listOf("ಬಸ್ ಚಾರ್ಜ್ 40 ರೂಪಾಯಿ ಕೊಟ್ಟೆ", EntryType.EXPENSE, 4_000L, ExpenseCategory.TRAVEL, 0),
            listOf("ಔಷಧಿಗೆ 200 ರೂಪಾಯಿ ಖರ್ಚಾಯ್ತು", EntryType.EXPENSE, 20_000L, ExpenseCategory.HEALTH, 0),
            // Tamil
            listOf("இன்று 600 ரூபாய் சம்பாதித்தேன்", EntryType.WORK, 60_000L, null, 0),
            listOf("இன்று 30 ரூபாய் செலவு செய்தேன்", EntryType.EXPENSE, 3_000L, ExpenseCategory.OTHER, 0),
            listOf("டிசம்பர் 4ஆம் தேதி 500 ரூபாய் சம்பாதித்தேன்", EntryType.WORK, 50_000L, null, -5),
            listOf("ரமேஷிடம் 50 ரூபாய் கடன் வாங்கினேன்", EntryType.LOAN_TAKEN, 5_000L, null, 0),
            listOf("பஸ்ஸுக்கு 40 ரூபாய் செலவு", EntryType.EXPENSE, 4_000L, ExpenseCategory.TRAVEL, 0),
            listOf("மருந்துக்கு 250 ரூபாய் செலவு", EntryType.EXPENSE, 25_000L, ExpenseCategory.HEALTH, 0),
            // Odia
            listOf("ଆଜି ମୁଁ 600 ଟଙ୍କା ରୋଜଗାର କଲି", EntryType.WORK, 60_000L, null, 0),
            listOf("ଆଜି ମୁଁ 30 ଟଙ୍କା ଖର୍ଚ୍ଚ କଲି", EntryType.EXPENSE, 3_000L, ExpenseCategory.OTHER, 0),
            listOf("4 ଡିସେମ୍ବର 500 ଟଙ୍କା ରୋଜଗାର କଲି", EntryType.WORK, 50_000L, null, -5),
            listOf("ରମେଶ ଠାରୁ 50 ଟଙ୍କା ଋଣ ନେଲି", EntryType.LOAN_TAKEN, 5_000L, null, 0),
            listOf("ଅଟୋ ପାଇଁ 40 ଟଙ୍କା ଖର୍ଚ୍ଚ କଲି", EntryType.EXPENSE, 4_000L, ExpenseCategory.TRAVEL, 0),
        )
        val failures = ArrayList<String>()
        for (c in cases) {
            val text = c[0] as String
            val expType = c[1] as EntryType
            val expPaise = c[2] as Long
            val expCat = c[3] as ExpenseCategory?
            val expOff = c[4] as Int
            val got = extractEntries(text)
            val match = got.firstOrNull { it.type == expType && it.amountPaise == expPaise }
            if (match == null) {
                failures += "INPUT='$text' EXPECTED=($expType, $expPaise, $expCat, off=$expOff) GOT=$got"
            } else {
                if (expCat != null && match.category != expCat) {
                    failures += "CAT MISMATCH INPUT='$text' EXPECTED=$expCat GOT=${match.category}"
                }
                if (match.dayOffset != expOff) {
                    failures += "DATE MISMATCH INPUT='$text' EXPECTED=$expOff GOT=${match.dayOffset}"
                }
            }
        }
        assertTrue("6-language failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun realWorldQuestionsAndCommands() {
        val qCases = listOf(
            "how much did I earn today?" to (QueryPeriod.DAY to QueryTopic.EARNED),
            "how much did I spend this week?" to (QueryPeriod.WEEK to QueryTopic.EXPENSE),
            "how much did I spend on food this week?" to (QueryPeriod.WEEK to QueryTopic.EXPENSE),
            "what is my balance today?" to (QueryPeriod.DAY to QueryTopic.DUE),
            "how much advance did I take this month?" to (QueryPeriod.MONTH to QueryTopic.ADVANCE),
            "how much loan did I take this month?" to (QueryPeriod.MONTH to QueryTopic.LOAN),
            "what is the minimum wage?" to (QueryPeriod.DAY to QueryTopic.MIN_WAGE),
            "इस हफ्ते कितना कमाया?" to (QueryPeriod.WEEK to QueryTopic.EARNED),
            "आज कितना खर्च हुआ?" to (QueryPeriod.DAY to QueryTopic.EXPENSE),
            "ఈ వారం ఎంత సంపాదించాను?" to (QueryPeriod.WEEK to QueryTopic.EARNED),
            "ಈ ವಾರ ಎಷ್ಟು ಖರ್ಚಾಯಿತು?" to (QueryPeriod.WEEK to QueryTopic.EXPENSE),
            "இந்த வாரம் எவ்வளவு சம்பாதிச்சேன்?" to (QueryPeriod.WEEK to QueryTopic.EARNED),
            "ଏହି ସପ୍ତାହରେ କେତେ ରୋଜଗାର ହେଲା?" to (QueryPeriod.WEEK to QueryTopic.EARNED),
        )
        val failures = ArrayList<String>()
        for ((text, expected) in qCases) {
            val q = extractQuery(text)
            if (q == null || q.period != expected.first || q.topic != expected.second) {
                failures += "QUERY='$text' EXPECTED=$expected GOT=$q"
            }
        }
        assertTrue("Query failures:\n" + failures.joinToString("\n"), failures.isEmpty())

        // Navigation commands
        assertEquals(Nav.LEDGER, Navigate.detect("open my ledger"))
        assertEquals(Nav.SUMMARY, Navigate.detect("show summary"))
        assertEquals(Nav.SETTINGS, Navigate.detect("open settings"))
        assertEquals(Nav.UNDO, Navigate.detect("undo last entry"))
        assertEquals(Nav.UPDATE_APP, Navigate.detect("update the app"))
        assertEquals(Nav.PHOTO, Navigate.detect("scan a bill"))
    }

    @Test fun realWorldOcrBillsAndReceipts() {
        val failures = ArrayList<String>()

        // 1. Real Costco Wholesale receipt (upright)
        val costco = """
            COSTCO WHOLESALE
            Frisco #1097
            11220 Dallas Parkway
            Frisco, TX 75033
            SELF-CHECKOUT
            T5 Member 112012169325
            1813892 NMVITDGUMMY 16.99
            4032 WATERMELON 7.99
            30669 BANANAS 1.49
            SUBTOTAL 205.07
            TAX 1.65
            **** TOTAL 206.72
            AMOUNT: $193.26
            REMAINING BALANCE: $0.00
        """.trimIndent()
        val cRes = ReceiptReader.read(costco, PhotoKind.BILL, dec9)
        if (cRes == null || cRes.amountPaise != 20_672L || cRes.category != ExpenseCategory.FOOD) {
            failures += "Costco upright failed: got $cRes"
        }

        // 2. Indian Kirana / Supermarket bill with GST + CGST + SGST + Grand Total
        val kirana = """
            SRI LAKSHMI SUPERMARKET
            GSTIN: 29ABCDE1234F1Z5
            Ph: 9845012345
            Bill No: 4521  Date: 04/12/2026
            Rice 5kg        320.00
            Dal 1kg         140.00
            Sub Total       460.00
            CGST 2.5%        11.50
            SGST 2.5%        11.50
            Grand Total   ₹ 483.00
            Thank you visit again
        """.trimIndent()
        val kRes = ReceiptReader.read(kirana, PhotoKind.BILL, dec9)
        if (kRes == null || kRes.amountPaise != 48_300L || kRes.category != ExpenseCategory.FOOD || kRes.dayOffset != -5) {
            failures += "Kirana bill failed: got $kRes"
        }

        // 3. Apollo Pharmacy medical bill
        val med = """
            APOLLO PHARMACY
            Date: 08-12-2026
            Paracetamol 10x1  35.00
            Syrup            145.00
            Discount          10.00
            Net Payable: Rs. 170.00
        """.trimIndent()
        val mRes = ReceiptReader.read(med, PhotoKind.BILL, dec9)
        if (mRes == null || mRes.amountPaise != 17_000L || mRes.category != ExpenseCategory.HEALTH || mRes.dayOffset != -1) {
            failures += "Pharmacy bill failed: got $mRes"
        }

        // 4. Petrol pump receipt
        val petrol = """
            INDIAN OIL CORPORATION
            Date: 09/12/2026 10:15 AM
            Product: Petrol
            Rate: 102.86
            Volume: 2.91 L
            Amount: Rs 300.00
        """.trimIndent()
        val pRes = ReceiptReader.read(petrol, PhotoKind.BILL, dec9)
        if (pRes == null || pRes.amountPaise != 30_000L || pRes.category != ExpenseCategory.TRAVEL) {
            failures += "Petrol receipt failed: got $pRes"
        }

        // 5. PhonePe UPI Paid screenshot
        val phonepe = """
            PhonePe
            Transaction Successful
            08 Dec 2026, 06:42 PM
            Paid to
            Shree Ganesh Kirana
            ₹450
            UTR: 434289102938
        """.trimIndent()
        val (uDraft, uKind) = ReceiptReader.readSharedUpi(phonepe, dec9)
        if (uKind != PhotoKind.BILL || uDraft.type != EntryType.EXPENSE || uDraft.amountPaise != 45_000L || uDraft.category != ExpenseCategory.FOOD || uDraft.dayOffset != -1) {
            failures += "PhonePe paid failed: got $uDraft ($uKind)"
        }

        // 6. GPay UPI Received wages screenshot
        val gpay = """
            Google Pay
            Payment Received
            Received from: Raju Contractor
            ₹1,500
            07 Dec 2026
            UPI Ref: 918273645511
        """.trimIndent()
        val (gDraft, gKind) = ReceiptReader.readSharedUpi(gpay, dec9)
        if (gKind != PhotoKind.SALARY || gDraft.type != EntryType.PAYMENT || gDraft.amountPaise != 150_000L || gDraft.dayOffset != -2) {
            failures += "GPay received failed: got $gDraft ($gKind)"
        }

        // 7. Salary slip: Net Pay must beat Gross Pay
        val salary = """
            MONTHLY SALARY SLIP
            Gross Salary: Rs 18,500
            PF Deduction: Rs 1,800
            Net Pay: Rs 16,700
        """.trimIndent()
        val sRes = ReceiptReader.read(salary, PhotoKind.SALARY, dec9)
        if (sRes == null || sRes.type != EntryType.PAYMENT || sRes.amountPaise != 1_670_000L) {
            failures += "Salary slip failed: got $sRes"
        }

        // 8. Mentor Screenshot 1 blurry noise -> never invent garbage merchant
        val noise = """
            poy role ok leon
            &৯ 2ao.
            phobo
            ত(প£. 9 InconR
            ন 2v८
            -१ ७ <qe7e
            24
        """.trimIndent()
        val nRes = ReceiptReader.read(noise, PhotoKind.BILL, dec9)
        if (nRes == null || Detail.decode(nRes.detail).item.isNotEmpty()) {
            failures += "Blurry noise merchant leak: got $nRes"
        }

        assertTrue("OCR failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun realWorldAccountingAndNegativeSpokenBalance() {
        // 1. Earned 700, Spent 200 -> Balance 500
        val day1 = Ledger.totals(listOf(
            Entry(1, 100, 1, EntryType.WORK, 70_000L),
            Entry(2, 100, 2, EntryType.EXPENSE, 20_000L),
        ))
        assertEquals(50_000L, day1.balancePaise)
        assertEquals(50_000L, day1.inHandPaise)

        // 2. Earned 500, Advance 200, Spent 100, no contractor named -> the advance is part of the 500 wages, not extra;
        //    an advance means an employer who has not paid the rest yet -> Still owed 300, Money in pocket 100
        val day2 = Ledger.totals(listOf(
            Entry(1, 101, 1, EntryType.WORK, 50_000L),
            Entry(2, 101, 2, EntryType.ADVANCE, 20_000L),
            Entry(3, 101, 3, EntryType.EXPENSE, 10_000L),
        ))
        assertEquals(50_000L, day2.totalIncomePaise)
        assertEquals(10_000L, day2.balancePaise)
        assertEquals(30_000L, day2.owedPaise)

        // 3. Contractor "Mark paid" zeroes out contractorDuePaise cleanly without double-counting totalIncomePaise
        val contractor = Ledger.totals(listOf(
            Entry(1, 100, 1, EntryType.WORK, 100_000L, detail = "who=Raju"),
            Entry(2, 101, 2, EntryType.PAYMENT, 100_000L, detail = "who=Raju"),
        ))
        assertEquals(0L, contractor.contractorDuePaise)
        assertEquals(100_000L, contractor.totalIncomePaise)

        // 4. Negative balance (Earned 0, Spent 200 -> -200) is spoken with an explicit localized "minus" word, never silent "-"
        val neg = Ledger.totals(listOf(Entry(1, 100, 1, EntryType.EXPENSE, 20_000L)))
        assertEquals(-20_000L, neg.balancePaise)
        for (l in Lang.entries) {
            val s = Strings(l)
            val spoken = s.daySummarySpoken(s.today, neg)
            assertTrue("Expected spoken negative balance without bare '-', got [$l]: $spoken", !spoken.contains("-200") && spoken.contains("200"))
            assertEquals("Missing keys in $l: ${s.missing}", emptySet<String>(), s.missing)
        }

        // 5. Complex full-week multi-contractor + advances + loans + negative days accounting
        val complexEntries = listOf(
            Entry(1, 100, 1, EntryType.WORK, 80_000L, detail = "who=Raju"),       // Mon: earned 800 (Raju)
            Entry(2, 100, 2, EntryType.EXPENSE, 15_000L),                          // Mon: spent 150
            Entry(3, 101, 3, EntryType.WORK, 60_000L, detail = "who=Mohan"),       // Tue: earned 600 (Mohan)
            Entry(4, 101, 4, EntryType.ADVANCE, 20_000L, detail = "who=Mohan"),    // Tue: advance 200 (Mohan) -> wages paid early
            Entry(5, 101, 5, EntryType.EXPENSE, 10_000L),                          // Tue: spent 100
            Entry(6, 102, 6, EntryType.PAYMENT, 80_000L, detail = "who=Raju"),     // Wed: Raju pays 800 -> Raju contractorDue = 0
            Entry(7, 102, 7, EntryType.EXPENSE, 25_000L),                          // Wed: spent 250
            Entry(8, 103, 8, EntryType.LOAN_TAKEN, 50_000L, detail = "who=Ramesh;loan=FRIEND"), // Thu: loan taken 500
            Entry(9, 103, 9, EntryType.LOAN_GIVEN, 10_000L, detail = "who=Suresh;loan=FRIEND"), // Thu: loan given 100
        )
        val wk = Ledger.totals(complexEntries)
        // earned = 1400, paid 800 + advance 200 = 1000 -> maxOf(1400, 1000) = 1400; still owed: Raju 0 + Mohan 400 = 400
        // Money in pocket = 1400 - expense 500 - owed 400 = 500
        assertEquals(140_000L, wk.earnedPaise)
        assertEquals(20_000L, wk.advancePaise)
        assertEquals(80_000L, wk.paidPaise)
        assertEquals(50_000L, wk.expensePaise)
        assertEquals(140_000L, wk.totalIncomePaise)
        assertEquals(50_000L, wk.balancePaise)
        assertEquals(40_000L, wk.owedPaise)
        // inHand = 500 + 500 loanTaken - 100 loanGiven = 900
        assertEquals(90_000L, wk.inHandPaise)
        // Raju contractor due = 800 - 800 = 0; Mohan contractor due = 600 - 0 paid - 200 advance = 400
        val rajuT = Ledger.totals(complexEntries.filter { Detail.decode(it.detail).contractor == "Raju" })
        val mohanT = Ledger.totals(complexEntries.filter { Detail.decode(it.detail).contractor == "Mohan" })
        assertEquals(0L, rajuT.contractorDuePaise)
        assertEquals(40_000L, mohanT.contractorDuePaise)
    }

    @Test fun simpleCompoundAndComplexVoiceCases() {
        val failures = ArrayList<String>()

        // --- SIMPLE short/terse/ASR-quirky utterances ---
        val simpleCases = listOf(
            listOf("earned 500", EntryType.WORK, 50_000L),
            listOf("spent 30", EntryType.EXPENSE, 3_000L),
            listOf("tea 20", EntryType.EXPENSE, 2_000L),
            listOf("auto 40", EntryType.EXPENSE, 4_000L),
            listOf("lunch 80", EntryType.EXPENSE, 8_000L),
            listOf("petrol 200", EntryType.EXPENSE, 20_000L),
            listOf("medicine 120", EntryType.EXPENSE, 12_000L),
            listOf("rent 3000", EntryType.EXPENSE, 300_000L),
            listOf("recharge 239", EntryType.EXPENSE, 23_900L),
            listOf("advance 300", EntryType.ADVANCE, 30_000L),
            listOf("500 rupees earned", EntryType.WORK, 50_000L),
            listOf("30 rupees spent", EntryType.EXPENSE, 3_000L),
            listOf("600 kamaye", EntryType.WORK, 60_000L),
            listOf("50 kharch", EntryType.EXPENSE, 5_000L),
            listOf("ಚಹಾ 20 ರೂಪಾಯಿ", EntryType.EXPENSE, 2_000L),
            listOf("టీ 20 రూపాయలు", EntryType.EXPENSE, 2_000L),
            listOf("டீ 20 ரூபாய்", EntryType.EXPENSE, 2_000L),
            listOf("ଚା 20 ଟଙ୍କା", EntryType.EXPENSE, 2_000L),
            listOf("आज आधा दिन काम किया", EntryType.WORK, 0L),
            listOf("today half day", EntryType.WORK, 0L),
        )
        for (c in simpleCases) {
            val text = c[0] as String
            val expType = c[1] as EntryType
            val expPaise = c[2] as Long
            val got = extractEntries(text)
            if (got.none { it.type == expType && it.amountPaise == expPaise }) {
                failures += "SIMPLE '$text' EXPECTED=($expType, $expPaise) GOT=$got"
            }
        }

        // --- COMPOUND multi-entry utterances ---
        data class ExpLine(val type: EntryType, val paise: Long, val cat: ExpenseCategory? = null, val off: Int = 0)
        val compoundCases = listOf(
            "I earned 600 and spent 200 today" to listOf(
                ExpLine(EntryType.WORK, 60_000L),
                ExpLine(EntryType.EXPENSE, 20_000L),
            ),
            "Morning tea 20, lunch 80, auto 40" to listOf(
                ExpLine(EntryType.EXPENSE, 2_000L, ExpenseCategory.FOOD),
                ExpLine(EntryType.EXPENSE, 8_000L, ExpenseCategory.FOOD),
                ExpLine(EntryType.EXPENSE, 4_000L, ExpenseCategory.TRAVEL),
            ),
            "120 pieces, rate 5 rupees, 300 advance" to listOf(
                ExpLine(EntryType.WORK, 60_000L),
                ExpLine(EntryType.ADVANCE, 30_000L),
            ),
            "Worked 8 hours at 100 per hour and spent 60 on lunch" to listOf(
                ExpLine(EntryType.WORK, 80_000L),
                ExpLine(EntryType.EXPENSE, 6_000L, ExpenseCategory.FOOD),
            ),
            "आज 700 रुपये कमाए और 150 खाने पर खर्च किए" to listOf(
                ExpLine(EntryType.WORK, 70_000L),
                ExpLine(EntryType.EXPENSE, 15_000L, ExpenseCategory.FOOD),
            ),
            "5 दिसंबर को 600 कमाए और 100 ऑटो पर खर्च किए" to listOf(
                ExpLine(EntryType.WORK, 60_000L, null, -4),
                ExpLine(EntryType.EXPENSE, 10_000L, ExpenseCategory.TRAVEL, -4),
            ),
            "ఈరోజు 600 రూపాయలు సంపాదించాను మరియు 80 రూపాయలు భోజనానికి ఖర్చు చేశాను" to listOf(
                ExpLine(EntryType.WORK, 60_000L),
                ExpLine(EntryType.EXPENSE, 8_000L, ExpenseCategory.FOOD),
            ),
            "ಇವತ್ತು 600 ರೂಪಾಯಿ ಸಂಪಾದಿಸಿದೆ ಮತ್ತು 50 ರೂಪಾಯಿ ಊಟಕ್ಕೆ ಖರ್ಚು ಮಾಡಿದೆ" to listOf(
                ExpLine(EntryType.WORK, 60_000L),
                ExpLine(EntryType.EXPENSE, 5_000L, ExpenseCategory.FOOD),
            ),
            "இன்று 600 ரூபாய் சம்பாதித்தேன் மற்றும் 60 ரூபாய் சாப்பாட்டுக்கு செலவு செய்தேன்" to listOf(
                ExpLine(EntryType.WORK, 60_000L),
                ExpLine(EntryType.EXPENSE, 6_000L, ExpenseCategory.FOOD),
            ),
            "ଆଜି 600 ଟଙ୍କା ରୋଜଗାର କଲି ଏବଂ 50 ଟଙ୍କା ଖାଇବା ପାଇଁ ଖର୍ଚ୍ଚ କଲି" to listOf(
                ExpLine(EntryType.WORK, 60_000L),
                ExpLine(EntryType.EXPENSE, 5_000L, ExpenseCategory.FOOD),
            ),
        )
        for ((text, expected) in compoundCases) {
            val got = extractEntries(text)
            for (exp in expected) {
                val ok = got.any {
                    it.type == exp.type && it.amountPaise == exp.paise &&
                        (exp.cat == null || it.category == exp.cat) &&
                        it.dayOffset == exp.off
                }
                if (!ok) failures += "COMPOUND '$text' MISSING=$exp GOT=$got"
            }
        }

        // --- COMPLEX multi-slot utterances (dates + shifts + contractors + sources + loans) ---
        run {
            val e1 = extractEntries("On 4th December I worked from 8am to 5pm for Raju contractor and earned 800 rupees")
            val w1 = e1.firstOrNull { it.type == EntryType.WORK }
            if (w1 == null || w1.amountPaise != 80_000L || w1.dayOffset != -5 || Detail.decode(w1.detail).shift != "8 AM – 5 PM" || Detail.decode(w1.detail).contractor != "Raju") {
                failures += "COMPLEX-1 shift+date+contractor failed: $e1"
            }

            val e2 = extractEntries("3 days ago I took 500 rupees loan from Ramesh")
            val l2 = e2.firstOrNull { it.type == EntryType.LOAN_TAKEN }
            if (l2 == null || l2.amountPaise != 50_000L || l2.dayOffset != -3 || Detail.decode(l2.detail).contractor != "Ramesh") {
                failures += "COMPLEX-2 date+loan+person failed: $e2"
            }

            val e3 = extractEntries("5/12/2026 earned 750 rupees from selling vegetables")
            val w3 = e3.firstOrNull { it.type == EntryType.WORK }
            if (w3 == null || w3.amountPaise != 75_000L || w3.dayOffset != -4 || Detail.decode(w3.detail).item.isBlank()) {
                failures += "COMPLEX-3 slash-date+source failed: $e3"
            }

            val e4 = extractEntries("15th November spent 1200 on school fees")
            val x4 = e4.firstOrNull { it.type == EntryType.EXPENSE }
            if (x4 == null || x4.amountPaise != 120_000L || x4.dayOffset != -24 || x4.category != ExpenseCategory.FAMILY) {
                failures += "COMPLEX-4 nov-ordinal+family failed: $e4"
            }

            val e5 = extractEntries("Last Monday earned 650 rupees")
            val w5 = e5.firstOrNull { it.type == EntryType.WORK }
            // Dec 9, 2026 is Wednesday -> last Monday is Dec 7 (-2)
            if (w5 == null || w5.amountPaise != 65_000L || w5.dayOffset != -2) {
                failures += "COMPLEX-5 weekday failed: $e5"
            }

            val e6 = extractEntries("ಡಿسمبر 4") // typo check shouldn't crash
            assertTrue(e6.size >= 0)

            val e7 = extractEntries("ಡಿಸೆಂಬರ್ 4 ರಂದು ಬೆಳಿಗ್ಗೆ 9 ರಿಂದ ಸಂಜೆ 5 ರವರೆಗೆ ಕೆಲಸ ಮಾಡಿ 700 ರೂಪಾಯಿ ಸಂಪಾದಿಸಿದೆ")
            val w7 = e7.firstOrNull { it.type == EntryType.WORK }
            if (w7 == null || w7.amountPaise != 70_000L || w7.dayOffset != -5) {
                failures += "COMPLEX-7 Kannada date+shift+work failed: $e7"
            }

            val e8 = extractEntries("డిసెంబర్ 4న రాజు కాంట్రాక్టర్ దగ్గర 300 రూపాయలు అడ్వాన్స్ తీసుకున్నాను")
            val a8 = e8.firstOrNull { it.type == EntryType.ADVANCE }
            if (a8 == null || a8.amountPaise != 30_000L || a8.dayOffset != -5) {
                failures += "COMPLEX-8 Telugu date+contractor+advance failed: $e8"
            }

            val e9 = extractEntries("டிசம்பர் 4ஆம் தேதி ரமேஷிடம் 500 ரூபாய் கடன் வாங்கினேன்")
            val l9 = e9.firstOrNull { it.type == EntryType.LOAN_TAKEN }
            if (l9 == null || l9.amountPaise != 50_000L || l9.dayOffset != -5) {
                failures += "COMPLEX-9 Tamil date+loan+person failed: $e9"
            }

            // Voice-patch edits on ReviewScreen
            val base = DraftEntry(EntryType.WORK, 50_000L, dayOffset = 0)
            val pAmt = RuleBasedExtractor.patchSingleDraft(base, "no, 550")
            if (pAmt == null || pAmt.amountPaise != 55_000L) failures += "PATCH amount failed: $pAmt"
            val pDay = RuleBasedExtractor.patchSingleDraft(base, "yesterday")
            if (pDay == null || pDay.dayOffset != -1) failures += "PATCH yesterday failed: $pDay"
            val pDate = RuleBasedExtractor.patchSingleDraft(base, "no, 4 December", dec9)
            if (pDate == null || pDate.dayOffset != -5) failures += "PATCH 4 December failed: $pDate"
            val pType = RuleBasedExtractor.patchSingleDraft(base, "make it advance")
            if (pType == null || pType.type != EntryType.ADVANCE) failures += "PATCH type failed: $pType"
        }

        // --- COMPLEX OCR bills (Devanagari, spaced digits, multi-GST, non-receipt garbage) ---
        run {
            val spacedBill = """
                BALAJI PROVISION STORE
                GSTIN 27AAFCB1234D1Z2
                Date: 05-12-2026
                Sugar 2kg          90 . 00
                Oil 5L          1, 160 . 50
                Sub Total       1, 250 . 50
                CGST 5%            62 . 50
                SGST 5%            62 . 50
                Round Off           0 . 50
                Grand Total   ₹ 1, 376 . 00
            """.trimIndent()
            val sb = ReceiptReader.read(spacedBill, PhotoKind.BILL, dec9)
            if (sb == null || sb.amountPaise != 137_600L || sb.category != ExpenseCategory.FOOD || sb.dayOffset != -4) {
                failures += "OCR spaced numbers + GST failed: $sb"
            }

            val hindiBill = """
                शिव किराना स्टोर
                दिनांक: 06/12/2026
                आटा 10 किलो     380
                दाल 2 किलो      240
                कुल राशि ₹ 620
            """.trimIndent()
            val hb = ReceiptReader.read(hindiBill, PhotoKind.BILL, dec9)
            if (hb == null || hb.amountPaise != 62_000L || hb.dayOffset != -3) {
                failures += "OCR Hindi bill failed: $hb"
            }

            val garbageNoNumbers = """
                poy role ok leon
                &৯ ao. phobo
                ত(প£. InconR
            """.trimIndent()
            val gn = ReceiptReader.read(garbageNoNumbers, PhotoKind.BILL, dec9)
            if (gn != null) {
                failures += "OCR garbage with no numbers should return null, got: $gn"
            }
        }

        // --- COMPLEX queries ---
        val complexQueries = listOf(
            "how much did I spend on food last week?" to Triple(QueryPeriod.LAST_WEEK, QueryTopic.EXPENSE, ExpenseCategory.FOOD),
            "how much did I earn last month?" to Triple(QueryPeriod.LAST_MONTH, QueryTopic.EARNED, null),
            "what did I spend yesterday?" to Triple(QueryPeriod.YESTERDAY, QueryTopic.EXPENSE, null),
            "how much does Raju owe me?" to Triple(QueryPeriod.DAY, QueryTopic.DUE, null),
            "राजू पर कितना बाकी है?" to Triple(QueryPeriod.DAY, QueryTopic.DUE, null),
            "पिछले हफ्ते कितना कमाया?" to Triple(QueryPeriod.LAST_WEEK, QueryTopic.EARNED, null),
            "कल कितना खर्च हुआ?" to Triple(QueryPeriod.YESTERDAY, QueryTopic.EXPENSE, null),
        )
        for ((qText, exp) in complexQueries) {
            val q = extractQuery(qText)
            if (q == null || q.topic != exp.second || (exp.third != null && q.category != exp.third) ||
                (qText.contains("last") || qText.contains("yesterday") || qText.contains("पिछले") || qText.contains("कल")) && q.period != exp.first
            ) {
                failures += "COMPLEX QUERY '$qText' EXPECTED=$exp GOT=$q"
            }
        }

        assertTrue("Simple/Compound/Complex failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun adversarialRealWorldEdgeCases() {
        val failures = ArrayList<String>()

        // 1. ASR quirks, fractional Hindi words, English synonyms, and spoken numbers
        val asrCases = listOf(
            listOf("I made 600 rupees today", EntryType.WORK, 60_000L, 0),
            listOf("income 750 rupees", EntryType.WORK, 75_000L, 0),
            listOf("500 salary received", EntryType.PAYMENT, 50_000L, 0),
            listOf("Rs. 50 spent on tea", EntryType.EXPENSE, 5_000L, 0),
            listOf("50/- auto", EntryType.EXPENSE, 5_000L, 0),
            listOf("fifteen hundred earned", EntryType.WORK, 150_000L, 0),
            listOf("डेढ़ सौ रुपये खर्च हुए", EntryType.EXPENSE, 15_000L, 0),
            listOf("ढाई सौ रुपये ऑटो में दिए", EntryType.EXPENSE, 25_000L, 0),
            listOf("साढ़े तीन सौ रुपये सब्जी खरीदी", EntryType.EXPENSE, 35_000L, 0),
            listOf("I did 35 pieces at 12.50 rupees each", EntryType.WORK, 43_750L, 0),
            listOf("overtime 3 hours 450 rupees", EntryType.WORK, 45_000L, 0),
            listOf("borrowed 500 from Suresh", EntryType.LOAN_TAKEN, 50_000L, 0),
            listOf("lent 300 to Mahesh", EntryType.LOAN_GIVEN, 30_000L, 0),
            listOf("repaid 500 loan", EntryType.EXPENSE, 50_000L, 0),
            listOf("bike EMI 3200 paid", EntryType.EXPENSE, 320_000L, 0),
            // Kannada, Telugu, Tamil, Hindi, Odia tricky phrasings
            listOf("ಡಿಸೆಂಬರ್ ನಾಲ್ಕು 500 ರೂಪಾಯಿ ಕೂಲಿ", EntryType.WORK, 50_000L, -5),
            listOf("ನಾಲ್ಕು ಡಿಸೆಂಬರ್ 500 ರೂಪಾಯಿ", EntryType.WORK, 50_000L, -5),
            listOf("ನಿನ್ನೆ 200 ರೂಪಾಯಿ ಖರ್ಚಾಯ್ತು", EntryType.EXPENSE, 20_000L, -1),
            listOf("ಮೊನ್ನೆ 600 ರೂಪಾಯಿ ಸಂಪಾದಿಸಿದೆ", EntryType.WORK, 60_000L, -2),
            listOf("నిన్న 500 రూపాయలు కూలి వచ్చింది", EntryType.WORK, 50_000L, -1),
            listOf("మొన్న 150 రూపాయలు ఖర్చు", EntryType.EXPENSE, 15_000L, -2),
            listOf("நேத்து 500 ரூபாய் சம்பாதித்தேன்", EntryType.WORK, 50_000L, -1),
            listOf("முந்தாநாள் 100 ரூபாய் செலவு", EntryType.EXPENSE, 10_000L, -2),
            listOf("ଗତକାଲି 500 ଟଙ୍କା ରୋଜଗାର କଲି", EntryType.WORK, 50_000L, -1),
            listOf("ପଅରଦିନ 100 ଟଙ୍କା ଖର୍ଚ୍ଚ କଲି", EntryType.EXPENSE, 10_000L, -2),
            listOf("मैंने 4 दिसंबर को 400 रुपये कमाए", EntryType.WORK, 40_000L, -5),
        )
        for (c in asrCases) {
            val text = c[0] as String
            val expType = c[1] as EntryType
            val expPaise = c[2] as Long
            val expOff = c[3] as Int
            val got = extractEntries(text)
            val m = got.firstOrNull { it.type == expType && it.amountPaise == expPaise }
            if (m == null) {
                failures += "ADV '$text' EXPECTED=($expType, $expPaise, off=$expOff) GOT=$got"
            } else if (m.dayOffset != expOff) {
                failures += "ADV DATE '$text' EXPECTED off=$expOff GOT=${m.dayOffset} ($m)"
            }
        }

        // 2. Compound date propagation: "On 4th December I earned 600, took 200 advance, and spent 50 on tea"
        run {
            val got = extractEntries("On 4th December I earned 600, took 200 advance, and spent 50 on tea")
            val w = got.firstOrNull { it.type == EntryType.WORK && it.amountPaise == 60_000L }
            val a = got.firstOrNull { it.type == EntryType.ADVANCE && it.amountPaise == 20_000L }
            val x = got.firstOrNull { it.type == EntryType.EXPENSE && it.amountPaise == 5_000L }
            if (w == null || a == null || x == null || w.dayOffset != -5 || a.dayOffset != -5 || x.dayOffset != -5) {
                failures += "ADV compound-3-entry date propagation failed: $got"
            }
        }

        // 3. Compound loan + expense: "रमेश से 500 कर्ज लिया और 50 चाय पर खर्च किया"
        run {
            val got = extractEntries("रमेश से 500 कर्ज लिया और 50 चाय पर खर्च किया")
            val l = got.firstOrNull { it.type == EntryType.LOAN_TAKEN && it.amountPaise == 50_000L }
            val x = got.firstOrNull { it.type == EntryType.EXPENSE && it.amountPaise == 5_000L && it.category == ExpenseCategory.FOOD }
            if (l == null || x == null) {
                failures += "ADV compound loan+expense failed: $got"
            }
        }

        // 4. Multilingual balance / expense queries
        val advQueries = listOf(
            "ಈ ತಿಂಗಳು ಎಷ್ಟು ಉಳಿದಿದೆ?" to (QueryPeriod.MONTH to QueryTopic.DUE),
            "ಇವತ್ತು ಎಷ್ಟು ಖರ್ಚಾಯ್ತು?" to (QueryPeriod.DAY to QueryTopic.EXPENSE),
            "ఈ నెల ఎంత ఖర్చు అయింది?" to (QueryPeriod.MONTH to QueryTopic.EXPENSE),
            "నా బ్యాలెన్స్ ఎంత?" to (QueryPeriod.WEEK to QueryTopic.DUE),
            "இந்த மாசம் எவ்வளவு செலவு?" to (QueryPeriod.MONTH to QueryTopic.EXPENSE),
            "இன்று மீதி எவ்வளவு?" to (QueryPeriod.DAY to QueryTopic.DUE),
            "मेरा बैलेंस कितना है?" to (QueryPeriod.WEEK to QueryTopic.DUE),
            "ଏହି ମାସରେ କେତେ ଖର୍ଚ୍ଚ ହେଲା?" to (QueryPeriod.MONTH to QueryTopic.EXPENSE),
        )
        for ((qt, exp) in advQueries) {
            val q = extractQuery(qt)
            if (q == null || q.period != exp.first || q.topic != exp.second) {
                failures += "ADV QUERY '$qt' EXPECTED=$exp GOT=$q"
            }
        }

        // 5. Adversarial OCR traps: Cash Tendered vs Grand Total, 200g/500ml weight traps, You Saved trap
        run {
            val restaurant = """
                ANNAPURNA HOTEL
                Date: 08/12/2026
                Meals x2           320.00
                Tea x2              80.00
                Sub Total          400.00
                CGST 2.5%           10.00
                SGST 2.5%           10.00
                Service Charge 5%   20.00
                Grand Total        440.00
                Cash Tendered      500.00
                Change              60.00
            """.trimIndent()
            val r1 = ReceiptReader.read(restaurant, PhotoKind.BILL, dec9)
            if (r1 == null || r1.amountPaise != 44_000L || r1.category != ExpenseCategory.FOOD) {
                failures += "OCR Cash Tendered trap failed: $r1"
            }

            val savingsTrap = """
                DMART SUPERMARKET
                MRP Total          500.00
                You Saved          120.00
                Net Payable        ₹380.00
            """.trimIndent()
            val r2 = ReceiptReader.read(savingsTrap, PhotoKind.BILL, dec9)
            if (r2 == null || r2.amountPaise != 38_000L || r2.category != ExpenseCategory.FOOD) {
                failures += "OCR You Saved trap failed: $r2"
            }

            val weightTrap = """
                KIRANA BAZAAR
                200g Rice           45.00
                500ml Milk          32.00
                Total               77.00
            """.trimIndent()
            val r3 = ReceiptReader.read(weightTrap, PhotoKind.BILL, dec9)
            if (r3 == null || r3.amountPaise != 7_700L) {
                failures += "OCR 200g/500ml weight trap failed: $r3"
            }
        }

        // 6. Indic digit typing in Money.parseTyped (Devanagari, Odia, Telugu, Kannada, Tamil) + exact paise math
        assertEquals(50_000L, Money.parseTyped("५००"))
        assertEquals(50_000L, Money.parseTyped("୫୦୦"))
        assertEquals(50_000L, Money.parseTyped("౫౦౦"))
        assertEquals(50_000L, Money.parseTyped("೫೦೦"))
        assertEquals(50_000L, Money.parseTyped("௫௦௦"))
        assertEquals(125_050L, Money.parseTyped("1,250.50"))
        val decMath = Ledger.totals(listOf(
            Entry(1, 100, 1, EntryType.WORK, 20_672L),
            Entry(2, 100, 2, EntryType.EXPENSE, 5_025L),
        ))
        assertEquals(15_647L, decMath.balancePaise)
        assertEquals("₹156.47", Strings(Lang.EN).rupees(decMath.balancePaise))

        assertTrue("Adversarial failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }
}
