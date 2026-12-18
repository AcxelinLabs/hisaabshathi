package com.acxelinlabs.hisaabsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptTranslitTest {

    @Test
    fun hindiToEnglishNames() {
        assertEquals("Ranjan", ScriptTranslit.convert("रंजन", Lang.EN))
        assertEquals("Ranjan Kumar", ScriptTranslit.convert("रंजन कुमार", Lang.EN))
        assertEquals("Raju", ScriptTranslit.convert("राजू", Lang.EN))
        assertEquals("Sunita Devi", ScriptTranslit.convert("सुनीता देवी", Lang.EN))
        assertEquals("Santosh", ScriptTranslit.convert("संतोष", Lang.EN))
        assertEquals("Amit", ScriptTranslit.convert("अमित", Lang.EN))
        assertEquals("Priya", ScriptTranslit.convert("प्रिया", Lang.EN))
        assertEquals("Lakshmi", ScriptTranslit.convert("लक्ष्मी", Lang.EN))
        assertEquals("Sampat", ScriptTranslit.convert("संपत", Lang.EN))
    }

    @Test
    fun englishToHindiAndBack() {
        val hi = ScriptTranslit.convert("Ranjan", Lang.HI)
        assertEquals("रंजन", hi)
        assertEquals("Ranjan", ScriptTranslit.convert(hi, Lang.EN))
    }

    @Test
    fun otherIndicScriptsToEnglish() {
        assertEquals("Ranjan", ScriptTranslit.convert("రంజన్", Lang.EN))
        assertEquals("Ranjan", ScriptTranslit.convert("ರಂಜನ್", Lang.EN))
        assertEquals("Ranjan", ScriptTranslit.convert("ରଂଜନ", Lang.EN))
        assertEquals("Murugan", ScriptTranslit.convert("முருகன்", Lang.EN))
    }

    @Test
    fun hindiToOtherIndicScripts() {
        assertEquals("రంజన్", ScriptTranslit.convert("रंजन", Lang.TE))
        assertEquals("ರಂಜನ್", ScriptTranslit.convert("रंजन", Lang.KN))
        assertEquals("ରଂଜନ", ScriptTranslit.convert("रंजन", Lang.OR))
        val ta = ScriptTranslit.convert("रंजन", Lang.TA)
        assertTrue("Expected Tamil characters, got $ta", ta.any { it.code in 0x0B80..0x0BFF })
    }

    @Test
    fun preservesTargetScriptAndPunctuation() {
        assertEquals("Ranjan", ScriptTranslit.convert("Ranjan", Lang.EN))
        assertEquals("रंजन", ScriptTranslit.convert("रंजन", Lang.HI))
        assertEquals("", ScriptTranslit.convert("", Lang.EN))
        assertEquals("Ranjan 42", ScriptTranslit.convert("रंजन ४२", Lang.EN))
    }
}
