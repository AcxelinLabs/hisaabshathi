package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanguageChoiceTest {
    @Test fun recognizesLanguageNamesInAllScriptsAndEnglish() {
        assertEquals(Lang.HI, LanguageChoice.parse("Hindi"))
        assertEquals(Lang.HI, LanguageChoice.parse("हिंदी बोलना है"))
        assertEquals(Lang.OR, LanguageChoice.parse("Odia"))
        assertEquals(Lang.OR, LanguageChoice.parse("ଓଡ଼ିଆ"))
        assertEquals(Lang.TE, LanguageChoice.parse("Telugu"))
        assertEquals(Lang.TE, LanguageChoice.parse("తెలుగు"))
        assertEquals(Lang.KN, LanguageChoice.parse("Kannada"))
        assertEquals(Lang.KN, LanguageChoice.parse("ಕನ್ನಡ"))
        assertEquals(Lang.TA, LanguageChoice.parse("Tamil"))
        assertEquals(Lang.TA, LanguageChoice.parse("தமிழ்"))
        assertEquals(Lang.EN, LanguageChoice.parse("English please"))
        assertEquals(Lang.EN, LanguageChoice.parse("इंग्लिश"))
    }

    @Test fun recognizesSpokenAndDigitButtonNumbers() {
        assertEquals(Lang.HI, LanguageChoice.parse("1"))
        assertEquals(Lang.HI, LanguageChoice.parse("एक"))
        assertEquals(Lang.OR, LanguageChoice.parse("2"))
        assertEquals(Lang.TE, LanguageChoice.parse("3"))
        assertEquals(Lang.KN, LanguageChoice.parse("four"))
        assertEquals(Lang.TA, LanguageChoice.parse("पांच"))
        assertEquals(Lang.EN, LanguageChoice.parse("six"))
        assertEquals(Lang.EN, LanguageChoice.parse("6"))
    }

    @Test fun unknownTextReturnsNull() {
        assertNull(LanguageChoice.parse(""))
        assertNull(LanguageChoice.parse("hello namaste"))
    }
}
