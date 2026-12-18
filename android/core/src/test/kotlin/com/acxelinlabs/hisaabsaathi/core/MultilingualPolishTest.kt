package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Verifies real-world colloquialisms, unique regional words, spoken calendar dates/weekdays,
 * and yes/no confirmations across all six languages (HI, OR, TE, KN, TA, EN).
 */
class MultilingualPolishTest {
    private val dec8 = LocalDate.of(2026, 12, 8) // Tuesday

    @Test
    fun odiaColloquialWordsAndDates() {
        // "5 December" + Odia hajira (daily wage)
        val w = RuleBasedExtractor.extract("5 ଡିସେମ୍ବରରେ 500 ହାଜିରା ମିଳିଲା", today = dec8)
        assertEquals(2, w.entries.size) // work + payment received
        assertEquals(EntryType.WORK, w.entries[0].type)
        assertEquals(50_000L, w.entries[0].amountPaise)
        assertEquals(-3, w.entries[0].dayOffset)

        // Dadan (advance)
        val adv = RuleBasedExtractor.extract("ଦାଦନ 2000 ନେଲି", today = dec8)
        assertEquals(EntryType.ADVANCE, adv.entries.single().type)
        assertEquals(200_000L, adv.entries.single().amountPaise)

        // Pakhala (iconic Odia rice meal) + "3 days ago" (୩ ଦିନ ତଳେ)
        val food = RuleBasedExtractor.extract("3 ଦିନ ତଳେ ପଖାଳ 80 ଖରଚ ହେଲା", today = dec8)
        assertEquals(EntryType.EXPENSE, food.entries.single().type)
        assertEquals(ExpenseCategory.FOOD, food.entries.single().category)
        assertEquals(8_000L, food.entries.single().amountPaise)
        assertEquals(-3, food.entries.single().dayOffset)
    }

    @Test
    fun teluguColloquialWordsAndDates() {
        // "December 5th" (డిసెంబర్ 5న) + rojukooli
        val w = RuleBasedExtractor.extract("డిసెంబర్ 5న 500 రోజుకూలి వచ్చింది", today = dec8)
        assertEquals(EntryType.WORK, w.entries[0].type)
        assertEquals(50_000L, w.entries[0].amountPaise)
        assertEquals(-3, w.entries[0].dayOffset)

        // Paying electricity bill ("కరెంట్ బిల్ 500 కట్టాను")
        val bill = RuleBasedExtractor.extract("కరెంట్ బిల్ 500 కట్టాను", today = dec8)
        assertEquals(EntryType.EXPENSE, bill.entries.single().type)
        assertEquals(ExpenseCategory.BILLS, bill.entries.single().category)
        assertEquals(50_000L, bill.entries.single().amountPaise)

        // Punugulu snack
        val snack = RuleBasedExtractor.extract("పునుగులు 40 పెట్టాను", today = dec8)
        assertEquals(EntryType.EXPENSE, snack.entries.single().type)
        assertEquals(ExpenseCategory.FOOD, snack.entries.single().category)
        assertEquals(4_000L, snack.entries.single().amountPaise)
    }

    @Test
    fun kannadaColloquialWordsAndDates() {
        // "last Monday" (ಕಳೆದ ಸೋಮವಾರ) + earned
        val w = RuleBasedExtractor.extract("ಕಳೆದ ಸೋಮವಾರ 600 ದುಡಿದೆ", today = dec8)
        assertEquals(EntryType.WORK, w.entries.single().type)
        assertEquals(60_000L, w.entries.single().amountPaise)
        assertEquals(-1, w.entries.single().dayOffset)

        // "ಡಿಸೆಂಬರ್ 5 ರಂದು" + petrol refill ("ಪೆಟ್ರೋಲ್ 200 ಹಾಕಿಸಿದೆ")
        val petrol = RuleBasedExtractor.extract("ಡಿಸೆಂಬರ್ 5 ರಂದು ಪೆಟ್ರೋಲ್ 200 ಹಾಕಿಸಿದೆ", today = dec8)
        assertEquals(EntryType.EXPENSE, petrol.entries.single().type)
        assertEquals(ExpenseCategory.TRAVEL, petrol.entries.single().category)
        assertEquals(20_000L, petrol.entries.single().amountPaise)
        assertEquals(-3, petrol.entries.single().dayOffset)

        // Ragi mudde
        val food = RuleBasedExtractor.extract("ರಾಗಿ ಮುದ್ದೆ 90 ಕೊಟ್ಟೆ", today = dec8)
        assertEquals(EntryType.EXPENSE, food.entries.single().type)
        assertEquals(ExpenseCategory.FOOD, food.entries.single().category)
    }

    @Test
    fun tamilColloquialWordsAndDates() {
        // "டிசம்பர் 5ஆம் தேதி" + daily wage
        val w = RuleBasedExtractor.extract("டிசம்பர் 5ஆம் தேதி 500 தினக்கூலி கிடைச்சது", today = dec8)
        assertEquals(EntryType.WORK, w.entries[0].type)
        assertEquals(50_000L, w.entries[0].amountPaise)
        assertEquals(-3, w.entries[0].dayOffset)

        // "கடந்த திங்கள்" (last Monday)
        val mon = RuleBasedExtractor.extract("கடந்த திங்கள் 650 சம்பாதிச்சேன்", today = dec8)
        assertEquals(EntryType.WORK, mon.entries.single().type)
        assertEquals(-1, mon.entries.single().dayOffset)

        // EB bill paid + petrol filled ("ஈபி பில் 500 கட்டுனேன்", "பெட்ரோல் 200 போட்டேன்")
        val eb = RuleBasedExtractor.extract("ஈபி பில் 500 கட்டுனேன்", today = dec8)
        assertEquals(EntryType.EXPENSE, eb.entries.single().type)
        assertEquals(ExpenseCategory.BILLS, eb.entries.single().category)

        val petrol = RuleBasedExtractor.extract("பெட்ரோல் 200 போட்டேன்", today = dec8)
        assertEquals(EntryType.EXPENSE, petrol.entries.single().type)
        assertEquals(ExpenseCategory.TRAVEL, petrol.entries.single().category)
    }

    @Test
    fun hindiColloquialVerbsAndConfirmationsAcrossAllLanguages() {
        val petrol = RuleBasedExtractor.extract("पेट्रोल 200 डलवाया", today = dec8)
        assertEquals(EntryType.EXPENSE, petrol.entries.single().type)
        assertEquals(ExpenseCategory.TRAVEL, petrol.entries.single().category)
        assertEquals(20_000L, petrol.entries.single().amountPaise)

        val bill = RuleBasedExtractor.extract("बिजली बिल 600 भरा", today = dec8)
        assertEquals(EntryType.EXPENSE, bill.entries.single().type)
        assertEquals(ExpenseCategory.BILLS, bill.entries.single().category)

        // Colloquial confirmations across all 6 languages
        for (y in listOf("yeah", "okay", "correct", "right", "हाँजी", "ओके", "ହଉ", "ଆଜ୍ଞା", "అవునండి", "ಹೌದ್ರಿ", "ஆமாங்க", "சரிங்க")) {
            assertTrue("Expected true for '$y'", Confirm.parse(y) == true)
        }
        for (n in listOf("nope", "nah", "cancel", "नो", "ନାଇଁ", "వద్దండి", "ಬೇಡ್ರಿ", "வேணாங்க")) {
            assertFalse("Expected false for '$n'", Confirm.parse(n) != false)
        }
    }
}
