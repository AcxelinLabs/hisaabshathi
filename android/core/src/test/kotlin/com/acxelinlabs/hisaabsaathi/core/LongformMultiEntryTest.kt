package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LongformMultiEntryTest {
    private val today = LocalDate.of(2026, 12, 10)
    private fun ex(s: String) = RuleBasedExtractor.extract(s, today)
    private fun rs(n: Int) = n * 100L

    @Test fun englishUserExactSentenceWithAndWithoutCommas() {
        val inputs = listOf(
            "i worked for 2000, drank chai for 20, and 40 rupess is other expenses",
            "i worked for 2000 drank chai for 20 and 40 rupess is other expenses",
            "I worked for 2000 rupees, drank chai for 20 rupees, and 40 rupees is other expenses",
        )
        for (input in inputs) {
            val e = ex(input)
            assertEquals("Expected 3 entries for: $input -> ${e.entries}", 3, e.entries.size)
            val work = e.entries.first { it.type == EntryType.WORK }
            assertEquals("Work amount for: $input", rs(2000), work.amountPaise)
            val chai = e.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.FOOD }
            assertEquals("Chai amount for: $input", rs(20), chai.amountPaise)
            assertTrue("Chai detail for: $input -> ${chai.detail}", Detail.decode(chai.detail).foods.contains("TEA"))
            val other = e.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.OTHER }
            assertEquals("Other amount for: $input", rs(40), other.amountPaise)
            assertEquals("Clean empty item label for other expenses in: $input", "", Detail.decode(other.detail).item)
        }
    }

    @Test fun englishLongformFourAndFiveEntries() {
        val e4 = ex("I earned 1200 rupees, spent 20 on tea, 80 on lunch, 50 on auto, and 40 rupees misc expenses")
        assertEquals("Expected 5 entries: ${e4.entries}", 5, e4.entries.size)
        assertEquals(rs(1200), e4.entries.first { it.type == EntryType.WORK }.amountPaise)
        val foodAmounts = e4.entries.filter { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.FOOD }.map { it.amountPaise }
        assertEquals(listOf(rs(20), rs(80)), foodAmounts)
        assertEquals(rs(50), e4.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.TRAVEL }.amountPaise)
        assertEquals(rs(40), e4.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.OTHER }.amountPaise)

        // No cross-clause leakage from earning source into food expense
        val noLeak = ex("earned 600 from selling vegetables, drank chai for 20")
        assertEquals(2, noLeak.entries.size)
        assertEquals(rs(600), noLeak.entries[0].amountPaise)
        assertEquals(EntryType.WORK, noLeak.entries[0].type)
        val chaiFoods = Detail.decode(noLeak.entries[1].detail).foods
        assertEquals(listOf("TEA"), chaiFoods)

        // Unpunctuated shorthand list
        val shortList = ex("tea 20 lunch 80 auto 50")
        assertEquals(3, shortList.entries.size)
        assertEquals(ExpenseCategory.FOOD, shortList.entries[0].category)
        assertEquals(rs(20), shortList.entries[0].amountPaise)
        assertEquals(ExpenseCategory.FOOD, shortList.entries[1].category)
        assertEquals(rs(80), shortList.entries[1].amountPaise)
        assertEquals(ExpenseCategory.TRAVEL, shortList.entries[2].category)
        assertEquals(rs(50), shortList.entries[2].amountPaise)

        // Mixed dates in one compound sentence
        val mixedDays = ex("yesterday worked for 600 and today drank chai for 20")
        assertEquals(2, mixedDays.entries.size)
        assertEquals(-1, mixedDays.entries.first { it.type == EntryType.WORK }.dayOffset)
        assertEquals(0, mixedDays.entries.first { it.type == EntryType.EXPENSE }.dayOffset)
    }

    @Test fun teluguLongformMultiEntry() {
        val inputs = listOf(
            "ఈరోజు 2000 పని చేశాను, 20 రూపాయల టీ తాగాను, ఇంకా 40 రూపాయలు వేరే ఖర్చులు",
            "ఈరోజు 2000 పని చేశాను 20 రూపాయల టీ తాగాను 40 రూపాయలు వేరే ఖర్చులు",
            "2000 పని చేశాను టీ 20 మిగతా ఖర్చులు 40",
        )
        for (input in inputs) {
            val e = ex(input)
            assertEquals("Telugu 3 entries for: $input -> ${e.entries}", 3, e.entries.size)
            assertEquals(rs(2000), e.entries.first { it.type == EntryType.WORK }.amountPaise)
            assertEquals(rs(20), e.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.FOOD }.amountPaise)
            assertEquals(rs(40), e.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.OTHER }.amountPaise)
        }

        // 4-item Telugu without punctuation
        val e4 = ex("2000 పని చేశాను టీ 20 ఆటో 50 మిగతా ఖర్చులు 40")
        assertEquals("Telugu 4 entries -> ${e4.entries}", 4, e4.entries.size)
        assertEquals(rs(2000), e4.entries.first { it.type == EntryType.WORK }.amountPaise)
        assertEquals(rs(20), e4.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.FOOD }.amountPaise)
        assertEquals(rs(50), e4.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.TRAVEL }.amountPaise)
        assertEquals(rs(40), e4.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.OTHER }.amountPaise)

        // Reverse order: expense BEFORE work in Telugu without commas
        val rev = ex("20 రూపాయలు టీ తాగాను 2000 రూపాయలు పని చేశాను")
        assertEquals("Telugu reverse order -> ${rev.entries}", 2, rev.entries.size)
        assertEquals(rs(2000), rev.entries.first { it.type == EntryType.WORK }.amountPaise)
        assertEquals(rs(20), rev.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.FOOD }.amountPaise)
    }

    @Test fun odiaLongformMultiEntry() {
        val inputs = listOf(
            "ଆଜି 2000 ଟଙ୍କା କାମ କଲି, 20 ଟଙ୍କା ଚା ପିଇଲି, ଆଉ 40 ଟଙ୍କା ଅନ୍ୟ ଖର୍ଚ୍ଚ",
            "ଆଜି 2000 ଟଙ୍କା କାମ କଲି 20 ଟଙ୍କା ଚା ପିଇଲି 40 ଟଙ୍କା ଅନ୍ୟ ଖର୍ଚ୍ଚ",
            "2000 କାମ କଲି ଚା 20 ଅନ୍ୟ ଖର୍ଚ୍ଚ 40",
        )
        for (input in inputs) {
            val e = ex(input)
            assertEquals("Odia 3 entries for: $input -> ${e.entries}", 3, e.entries.size)
            assertEquals(rs(2000), e.entries.first { it.type == EntryType.WORK }.amountPaise)
            assertEquals(rs(20), e.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.FOOD }.amountPaise)
            assertEquals(rs(40), e.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.OTHER }.amountPaise)
        }

        val e4 = ex("ଆଜି 2000 ଟଙ୍କା କାମ କଲି 20 ଟଙ୍କା ଚା ପିଇଲି 50 ଟଙ୍କା ଅଟୋ ଆଉ 40 ଟଙ୍କା ଅନ୍ୟ ଖର୍ଚ୍ଚ")
        assertEquals("Odia 4 entries -> ${e4.entries}", 4, e4.entries.size)
        assertEquals(rs(2000), e4.entries.first { it.type == EntryType.WORK }.amountPaise)
        assertEquals(rs(20), e4.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.FOOD }.amountPaise)
        assertEquals(rs(50), e4.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.TRAVEL }.amountPaise)
        assertEquals(rs(40), e4.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.OTHER }.amountPaise)
    }

    @Test fun hindiAndHinglishLongformMultiEntry() {
        val inputs = listOf(
            "मैंने 2000 का काम किया, 20 की चाय पी, और 40 रुपये अन्य खर्च",
            "2000 काम किया 20 चाय पी और 40 अन्य खर्चा",
            "2000 kaam kiya 20 chai pi aur 40 baki kharcha",
        )
        for (input in inputs) {
            val e = ex(input)
            assertEquals("Hindi 3 entries for: $input -> ${e.entries}", 3, e.entries.size)
            assertEquals(rs(2000), e.entries.first { it.type == EntryType.WORK }.amountPaise)
            assertEquals(rs(20), e.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.FOOD }.amountPaise)
            assertEquals(rs(40), e.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.OTHER }.amountPaise)
        }

        val e4 = ex("आज 1500 काम किया 20 की चाय पी 100 का पेट्रोल डलवाया और 50 अन्य खर्च")
        assertEquals("Hindi 4 entries -> ${e4.entries}", 4, e4.entries.size)
        assertEquals(rs(1500), e4.entries.first { it.type == EntryType.WORK }.amountPaise)
        assertEquals(rs(20), e4.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.FOOD }.amountPaise)
        assertEquals(rs(100), e4.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.TRAVEL }.amountPaise)
        assertEquals(rs(50), e4.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.OTHER }.amountPaise)
    }

    @Test fun kannadaAndTamilLongformMultiEntry() {
        val knInputs = listOf(
            "ಇವತ್ತು 2000 ಕೆಲಸ ಮಾಡಿದೆ, 20 ರೂಪಾಯಿ ಟೀ ಕುಡಿದೆ, ಮತ್ತು 40 ರೂಪಾಯಿ ಬೇರೆ ಖರ್ಚು",
            "2000 ಕೆಲಸ ಮಾಡಿದೆ 20 ರೂಪಾಯಿ ಟೀ ಕುಡಿದೆ 40 ರೂಪಾಯಿ ಬೇರೆ ಖರ್ಚು",
        )
        for (input in knInputs) {
            val e = ex(input)
            assertEquals("Kannada 3 entries for: $input -> ${e.entries}", 3, e.entries.size)
            assertEquals(rs(2000), e.entries.first { it.type == EntryType.WORK }.amountPaise)
            assertEquals(rs(20), e.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.FOOD }.amountPaise)
            assertEquals(rs(40), e.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.OTHER }.amountPaise)
        }

        val taInputs = listOf(
            "இன்னைக்கு 2000 வேலை செஞ்சேன், 20 ரூபா டீ குடிச்சேன், அப்புறம் 40 ரூபா மத்த செலவு",
            "2000 வேலை செஞ்சேன் 20 ரூபா டீ குடிச்சேன் 40 ரூபா மத்த செலவு",
        )
        for (input in taInputs) {
            val e = ex(input)
            assertEquals("Tamil 3 entries for: $input -> ${e.entries}", 3, e.entries.size)
            assertEquals(rs(2000), e.entries.first { it.type == EntryType.WORK }.amountPaise)
            assertEquals(rs(20), e.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.FOOD }.amountPaise)
            assertEquals(rs(40), e.entries.first { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.OTHER }.amountPaise)
        }
    }

    @Test fun slmPreservesDistinctExpenseCategories() {
        val transcript = "worked for 2000, drank chai for 20, auto 50, and 40 rupees other expenses"
        val modelOutput = "2000=wage\n20=expense\n50=expense\n40=expense"
        val parsed = Slm.parse(modelOutput, transcript)!!
        assertEquals(4, parsed.size)
        assertEquals(EntryType.WORK, parsed[0].type)
        assertEquals(ExpenseCategory.FOOD, parsed[1].category)
        assertEquals(ExpenseCategory.TRAVEL, parsed[2].category)
        assertEquals(ExpenseCategory.OTHER, parsed[3].category)
    }

    @Test fun personalHomeGuidesAllSixLanguages() {
        for (lang in Lang.entries) {
            val s = Strings(lang)
            val guides = s.personalHomeGuides("K. Monish")
            assertEquals("Expected 3 personal guides for $lang", 3, guides.size)
            assertTrue("Missing translations for $lang: ${s.missing}", s.missing.isEmpty())
            val expectedName = s.shortCallName("K. Monish")
            assertTrue("Expected short name to drop initial K., got '$expectedName'", expectedName.isNotBlank() && !expectedName.startsWith("K"))
            for (g in guides) {
                assertTrue("Guide should include name '$expectedName' in $lang: $g", g.contains(expectedName))
            }
            // Blank name falls back cleanly to standard guide
            val fallback = s.randomGuide("home", userName = "", personal = true)
            assertTrue(fallback.isNotBlank())
        }
        assertEquals("Monish", Strings(Lang.EN).shortCallName("Monish"))
        assertEquals("Ramesh", Strings(Lang.EN).shortCallName("Ramesh Kumar"))
        assertEquals("Monish", Strings(Lang.EN).shortCallName("K. Monish"))
    }

    @Test fun ranjanNaturalDateAndOrderSentences() {
        // Ranjan Dec 11 08:34: "I spent 10 rupees on fifth December." (must be EXPENSE ₹10 on 5 Dec, NEVER a query!)
        val dec11 = LocalDate.of(2026, 12, 11)
        val cases = listOf(
            "I spent 10 rupees on fifth December.",
            "On fifth December I spent 10 rupees",
            "5 December spent 10 rupees",
            "spent 10 rupees on 5th December",
        )
        for (c in cases) {
            val e = RuleBasedExtractor.extract(c, dec11)
            assertEquals("Should NOT be a query: $c", null, e.query)
            assertEquals("Expected 1 expense entry for '$c' -> ${e.entries}", 1, e.entries.size)
            assertEquals(EntryType.EXPENSE, e.entries[0].type)
            assertEquals(rs(10), e.entries[0].amountPaise)
            assertEquals(-6, e.entries[0].dayOffset)
        }
    }
}
