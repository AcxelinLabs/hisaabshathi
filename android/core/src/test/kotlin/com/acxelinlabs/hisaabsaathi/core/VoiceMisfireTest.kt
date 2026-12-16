package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ordinary sentences that must not be taken as a command, a feature or a contractor's name. */
class VoiceMisfireTest {
    @Test fun everydayWordsAreNotAContractor() {
        val raju = listOf("Raju")
        assertEquals("", Contractors.findKnown("ఈ రోజు ఎంత సంపాదించాను", raju)) // "how much did I earn today"
        assertEquals("", Contractors.findKnown("रोज कितना मिलता है", raju)) // "how much do I get daily"
        assertEquals("", Contractors.findKnown("रविवार को कितना कमाया", listOf("रवि"))) // "on Sunday"
        assertFalse(Contractors.matches("Ram", "Vikram"))
        assertFalse(Contractors.matches("Raju", "రోజు"))
        assertFalse(Contractors.matches("Raju", "रोज"))
        // Still the same person across scripts and with a case ending.
        assertTrue(Contractors.matches("Raju", "राजू"))
        assertTrue(Contractors.matches("Raju", "రాజు"))
        assertTrue(Contractors.matches("Ravi", "रवि"))
        assertTrue(Contractors.matches("Raju", "Rajuko"))
        assertEquals("Raju", Contractors.findKnown("రాజు ఎంత బాకీ", raju))
    }

    @Test fun aVerbIsNotAContractorName() {
        assertEquals("", Contractors.extract("boss said 300 advance"))
        assertEquals("", Contractors.extract("मालिक बोला 300 एडवांस"))
    }

    @Test fun firstVowelAcrossScripts() {
        assertEquals('a', NameSound.firstVowel("Raju"))
        assertEquals('a', NameSound.firstVowel("राजू"))
        assertEquals('a', NameSound.firstVowel("रवि"))
        assertEquals('o', NameSound.firstVowel("రోజు"))
        assertEquals('o', NameSound.firstVowel("रोज"))
        assertEquals('a', NameSound.firstVowel("श्याम"))
        assertEquals('i', NameSound.firstVowel("Reena"))
    }

    @Test fun cameIsNotIncome() {
        assertNotEquals(Nav.ADD_INCOME, Navigate.detect("नया काम आया")) // "new work came"
        assertNotEquals(Nav.ADD_INCOME, Navigate.choice("समझ आया")) // "understood"
        assertEquals(Nav.ADD_INCOME, Navigate.detect("आय जोड़ो"))
    }

    @Test fun buildingIsNotABill() {
        assertNotEquals(Feature.PHOTO, Help.howTo("बिल्डिंग का काम कैसे लिखूं"))
        assertEquals(Feature.PHOTO, Help.howTo("बिल की फोटो कैसे लूं"))
    }

    @Test fun tamilPutIsNotGo() {
        assertNotEquals(Nav.TODAY, Navigate.detect("இன்னைக்கு கணக்கு போடு"))
        assertEquals(Nav.HOME, Navigate.detect("ஹோம் போ"))
    }

    @Test fun takingAnAdvanceBackIsNotUndo() {
        assertNotEquals(Nav.UNDO, Navigate.detect("ठेकेदार बोला एडवांस वापस लो"))
        assertNotEquals(Nav.UNDO, Navigate.detect("wapas lo"))
        assertNotEquals(Nav.UNDO, Navigate.detect("take back the extra cement bags"))
        assertEquals(Nav.UNDO, Navigate.detect("undo"))
    }

    @Test fun movingToANewPhoneIsBackup() {
        assertEquals(Reply.Explain(Feature.BACKUP), Assistant.of("how do I transfer to a new phone"))
        assertEquals(Reply.Explain(Feature.BACKUP), Assistant.of("नए फोन में ट्रांसफर कैसे करें"))
        assertTrue(Help.elsewhere("how do I transfer money"))
    }
}
