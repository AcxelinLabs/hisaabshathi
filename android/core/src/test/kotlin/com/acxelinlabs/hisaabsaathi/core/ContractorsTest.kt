package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContractorsTest {
    @Test fun extractsContractorAndSiteAcrossLanguages() {
        assertEquals("Raju", Contractors.extract("Raju contractor gave 500 advance"))
        assertEquals("Raju", Contractors.extract("contractor Raju paid 600 wages"))
        assertEquals("राजू", Contractors.extract("राजू ठेकेदार से 500 एडवांस लिया"))
        assertEquals("शर्मा", Contractors.extract("शर्मा जी ठेकेदार के यहाँ 8 घंटे काम किया"))
        assertEquals("रमेश", Contractors.extract("रमेश मिस्त्री ने 600 मजदूरी दी"))
        assertEquals("Whitefield", Contractors.extract("site Whitefield 8 hours 800"))
        assertEquals("Suresh", Contractors.extract("Suresh mestri gave 400 advance"))
        assertEquals("ରାଜୁ", Contractors.extract("ରାଜୁ ଠିକାଦାର 500 ଆଡଭାନ୍ସ ଦେଲେ"))
        assertEquals("రాజు", Contractors.extract("రాజు మేస్త్రి 500 అడ్వాన్స్ ఇచ్చారు"))
        assertEquals("ರಾಜು", Contractors.extract("ರಾಜು ಮೇಸ್ತ್ರಿ 500 ಅಡ್ವಾನ್ಸ್ ಕೊಟ್ಟರು"))
        assertEquals("ராஜு", Contractors.extract("ராஜு மேஸ்திரி 500 அட்வான்ஸ் கொடுத்தார்"))
    }

    @Test fun genericEmployerWordsReturnEmpty() {
        assertEquals("", Contractors.extract("सेठ से कितना उठाया"))
        assertEquals("", Contractors.extract("मालिक ने अभी कितना नहीं दिया"))
        assertEquals("", Contractors.extract("ठेकेदार का नंबर क्या है"))
        assertEquals("", Contractors.extract("what is the contractor's phone number"))
        assertEquals("", Contractors.extract("how much does the contractor owe me"))
        assertEquals("", Contractors.extract("my contractor gave 300 advance"))
    }

    @Test fun attachesContractorToWorkAdvancePaymentButNotFoodExpense() {
        val ex = RuleBasedExtractor.extract("Raju contractor 8 hours 600 and 200 advance and 50 tea")
        val work = ex.entries.first { it.type == EntryType.WORK }
        val adv = ex.entries.first { it.type == EntryType.ADVANCE }
        val exp = ex.entries.first { it.type == EntryType.EXPENSE }
        assertEquals("Raju", Detail.decode(work.detail).contractor)
        assertEquals("Raju", Detail.decode(adv.detail).contractor)
        assertEquals("", Detail.decode(exp.detail).contractor)
    }

    @Test fun detailRoundTripAndSanitization() {
        val code = Detail(loan = true, loanKind = LoanKind.BIKE, contractor = "Raju; = | Site").encode()
        val decoded = Detail.decode(code)
        assertTrue(decoded.loan)
        assertEquals(LoanKind.BIKE, decoded.loanKind)
        assertEquals("Raju Site", decoded.contractor)
        val updated = Detail.withContractor(code, "Sharma")
        assertEquals("Sharma", Detail.decode(updated).contractor)
        assertEquals(LoanKind.BIKE, Detail.decode(updated).loanKind)
    }

    @Test fun crossScriptMatchingAndKnownLookup() {
        assertTrue(Contractors.matches("Raju", "राजू"))
        assertTrue(Contractors.matches("Raju", "రాజు"))
        assertTrue(Contractors.matches("Raju", "ರಾಜು"))
        assertTrue(Contractors.matches("Raju", "ராஜு"))
        assertTrue(Contractors.matches("Raju", "ରାଜୁ"))
        assertFalse(Contractors.matches("Raju", "Suresh"))
        assertEquals("Raju", Contractors.findKnown("राजू का कितना बाकी है", listOf("Raju", "Suresh")))
        assertEquals("Suresh", Contractors.findKnown("How much does Suresh owe me?", listOf("Raju", "Suresh")))
    }

    @Test fun contractorQueryExtraction() {
        val q1 = (Understand.of("राजू ठेकेदार का कितना बाकी है") as Understood.Ask).query
        assertEquals(QueryTopic.DUE, q1.topic)
        assertEquals("राजू", q1.contractor)
        assertEquals(null, RuleBasedExtractor.periodIn("राजू ठेकेदार का कितना बाकी है"))

        val q2 = (Understand.of("इस हफ्ते राजू ठेकेदार से कितना एडवांस लिया") as Understood.Ask).query
        assertEquals(QueryPeriod.WEEK, q2.period)
        assertEquals(QueryTopic.ADVANCE, q2.topic)
        assertEquals("राजू", q2.contractor)
        assertEquals(QueryPeriod.WEEK, RuleBasedExtractor.periodIn("इस हफ्ते राजू ठेकेदार से कितना एडवांस लिया"))
    }

    @Test fun voiceUndoCommandAcrossLanguages() {
        for (phrase in listOf(
            "undo",
            "delete last entry",
            "अंडू",
            "पिछली एंट्री हटाओ",
            "गलत एंट्री हटा दो",
            "ଶେଷ ଏଣ୍ଟ୍ରି ହଟାଅ",
            "చివరి ఎంట్రీ తొలగించు",
            "ಕೊನೆಯ ಎಂಟ್ರಿ ಅಳಿಸಿ",
            "கடைசி என்ட்ரி நீக்கு",
        )) {
            assertEquals(phrase, Reply.Go(Nav.UNDO), Assistant.of(phrase))
        }
        // "How do I delete?" must still explain rather than immediately deleting.
        assertEquals(Reply.Explain(Feature.DELETE), Assistant.of("how do I delete an entry"))
    }

    @Test fun extractsInflectedContractorsAcrossIndicLanguages() {
        assertEquals("రాజు", Contractors.extract("రాజు మేస్త్రికి 500 అడ్వాన్స్"))
        assertEquals("", Contractors.extract("మేస్త్రికి ఎంత బాకీ"))
        assertEquals("ராஜு", Contractors.extract("ராஜு மேஸ்திரியிடம் 500 அட்வான்ஸ்"))
        assertEquals("", Contractors.extract("மேஸ்திரியிடம் எவ்வளவு பாக்கி"))
        assertEquals("ರಾಜು", Contractors.extract("ರಾಜು ಮೇಸ್ತ್ರಿಯಿಂದ 500 ಅಡ್ವಾನ್ಸ್"))
        assertEquals("", Contractors.extract("ಮೇಸ್ತ್ರಿಯಿಂದ ಎಷ್ಟು ಬಾಕಿ"))
        assertEquals("ରାଜୁ", Contractors.extract("ରାଜୁ ଠିକାଦାରଙ୍କ ପାଖରୁ 500 ଆଡଭାନ୍ସ"))
        assertEquals("", Contractors.extract("ଠିକାଦାରଙ୍କ ପାଖରୁ କେତେ ବାକି"))
        assertEquals("राजू", Contractors.extract("राजू ठेकेदारजी ने 500 दिए"))
    }

    @Test fun slmPreservesContractorAndExpenseDetailWhenOverridingRules() {
        val lowConf = RuleBasedExtractor.extract("Raju contractor 500")
        val adv = Slm.choose(lowConf, "500=advance")
        assertEquals(1, adv.entries.size)
        assertEquals(EntryType.ADVANCE, adv.entries.single().type)
        assertEquals("Raju", Detail.decode(adv.entries.single().detail).contractor)

        val mixedRules = RuleBasedExtractor.extract("Raju contractor 8 hours 600 and 50 tea")
        val mixedSlm = Slm.choose(mixedRules, "8=hours\n600=wage\n50=expense")
        val work = mixedSlm.entries.first { it.type == EntryType.WORK }
        val exp = mixedSlm.entries.first { it.type == EntryType.EXPENSE }
        assertEquals("Raju", Detail.decode(work.detail).contractor)
        assertEquals("", Detail.decode(exp.detail).contractor)
        assertTrue(Detail.decode(exp.detail).foods.contains("TEA"))
    }

    @Test fun negativeRupeesPlacesMinusSignBeforeCurrencySymbol() {
        for (lang in Lang.entries) {
            val s = Strings(lang)
            assertEquals("Lang $lang whole", "-₹150", s.rupees(-15_000))
            assertEquals("Lang $lang paise", "-₹150.50", s.rupees(-15_050))
            assertEquals("Lang $lang zero", "₹0", s.rupees(0))
        }
    }
}
