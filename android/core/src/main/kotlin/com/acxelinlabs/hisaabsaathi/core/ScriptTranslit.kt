package com.acxelinlabs.hisaabsaathi.core

/**
 * Offline cross-script transliteration across all six app languages:
 * Hindi (Devanagari), Odia, Telugu, Kannada, Tamil, and English (Latin).
 *
 * Used when the worker switches language during setup or settings so their name or village
 * stays preserved in the new language's script (e.g., "रंजन" ↔ "Ranjan" ↔ "రంజన్" ↔ "ರಂಜನ್")
 * instead of being deleted or left in a different script.
 */
object ScriptTranslit {

    private enum class Script(val base: Int) {
        HI(0x0900),
        OR(0x0B00),
        TA(0x0B80),
        TE(0x0C00),
        KN(0x0C80),
        EN(0),
    }

    private fun scriptOf(lang: Lang): Script = when (lang) {
        Lang.HI -> Script.HI
        Lang.OR -> Script.OR
        Lang.TA -> Script.TA
        Lang.TE -> Script.TE
        Lang.KN -> Script.KN
        Lang.EN -> Script.EN
    }

    private fun isIndicDigit(cp: Int): Boolean =
        cp in 0x0966..0x096F || cp in 0x0B66..0x0B6F || cp in 0x0BE6..0x0BEF ||
            cp in 0x0C66..0x0C6F || cp in 0x0CE6..0x0CEF

    private fun detectCharScript(ch: Char): Script? {
        val cp = ch.code
        if (isIndicDigit(cp)) return null
        return when {
            cp in 0x0900..0x097F -> Script.HI
            cp in 0x0B00..0x0B7F -> Script.OR
            cp in 0x0B80..0x0BFF -> Script.TA
            cp in 0x0C00..0x0C7F -> Script.TE
            cp in 0x0C80..0x0CFF -> Script.KN
            ch in 'A'..'Z' || ch in 'a'..'z' -> Script.EN
            else -> null
        }
    }

    /** True when every letter in [text] already belongs to [target]'s script (or [text] has no letters). */
    fun isTargetScript(text: String, target: Lang): Boolean {
        val targetScript = scriptOf(target)
        for (ch in text) {
            val sc = detectCharScript(ch) ?: continue
            if (sc != targetScript) return false
        }
        return true
    }

    /**
     * Converts any words written in another supported script into [target]'s script.
     * Words already in [target]'s script, numbers, spaces, and punctuation are preserved as-is.
     */
    fun convert(text: String, target: Lang): String {
        if (text.isBlank()) return text
        val targetScript = scriptOf(target)
        val out = StringBuilder(text.length + 8)
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            val sc = detectCharScript(ch)
            if (sc == null) {
                out.append(normalizeDigit(ch))
                i++
                continue
            }
            var j = i + 1
            while (j < text.length) {
                val nextSc = detectCharScript(text[j])
                // Keep ZWNJ/ZWJ attached to Indic runs.
                if (nextSc == sc || (sc != Script.EN && (text[j] == '\u200C' || text[j] == '\u200D'))) j++
                else break
            }
            val token = text.substring(i, j)
            val converted = when {
                sc == targetScript -> token
                targetScript == Script.EN -> indicToLatin(token, sc)
                sc == Script.EN -> PlaceNames.transliterateLatin(token, target)
                else -> indicToIndic(token, sc, targetScript)
            }
            out.append(converted)
            i = j
        }
        return out.toString()
    }

    private fun normalizeDigit(ch: Char): Char {
        val cp = ch.code
        return when {
            cp in 0x0966..0x096F -> ('0'.code + (cp - 0x0966)).toChar()
            cp in 0x0B66..0x0B6F -> ('0'.code + (cp - 0x0B66)).toChar()
            cp in 0x0BE6..0x0BEF -> ('0'.code + (cp - 0x0BE6)).toChar()
            cp in 0x0C66..0x0C6F -> ('0'.code + (cp - 0x0C66)).toChar()
            cp in 0x0CE6..0x0CEF -> ('0'.code + (cp - 0x0CE6)).toChar()
            else -> ch
        }
    }

    // ---- Indic -> Latin (Title Case, Indian-English phonetic spelling)

    private val LABIAL_OFFSETS = setOf(0x2A, 0x2B, 0x2C, 0x2D, 0x2E) // p, ph, b, bh, m

    private fun indicToLatin(raw: String, sc: Script): String {
        val token = raw.replace("\u200C", "").replace("\u200D", "")
        if (token.isEmpty()) return ""
        val b = sc.base
        val sb = StringBuilder(token.length * 2)
        var i = 0
        var prevWasVirama = false
        while (i < token.length) {
            val cp = token[i].code
            val off = cp - b
            if (off !in 0..0x7F) {
                sb.append(token[i])
                prevWasVirama = false
                i++
                continue
            }

            // Common Indic conjuncts: क्ष -> ksh, ज्ञ -> gy (Devanagari/Odia/Telugu/Kannada)
            if (i + 2 < token.length && token[i + 1].code - b == 0x4D) {
                val c1 = off
                val c2 = token[i + 2].code - b
                val special = when {
                    c1 == 0x15 && c2 == 0x37 -> "ksh"
                    c1 == 0x1C && c2 == 0x1E && (sc == Script.HI || sc == Script.OR) -> "gy"
                    else -> null
                }
                if (special != null) {
                    sb.append(special)
                    i += 3
                    // Handle following matra/virama/inherent 'a' for the conjunct
                    val nextOff = if (i < token.length) token[i].code - b else -1
                    when {
                        nextOff == 0x4D -> { prevWasVirama = true; i++ }
                        isMatra(nextOff) -> { sb.append(matraToLatin(nextOff)); prevWasVirama = false; i++ }
                        i < token.length -> { sb.append('a'); prevWasVirama = false }
                        else -> { sb.append('a'); prevWasVirama = false }
                    }
                    continue
                }
            }

            when {
                // Independent vowels
                off in 0x05..0x14 -> {
                    sb.append(indVowelToLatin(off))
                    prevWasVirama = false
                    i++
                }
                // Consonants
                isConsonant(off) -> {
                    var nextIdx = i + 1
                    var nukta = false
                    if (nextIdx < token.length && token[nextIdx].code - b == 0x3C) {
                        nukta = true
                        nextIdx++
                    }
                    sb.append(consonantToLatin(off, nukta, sc, voiced = sc == Script.TA && i > 0 && !prevWasVirama))
                    val nextOff = if (nextIdx < token.length) token[nextIdx].code - b else -1
                    when {
                        nextOff == 0x4D -> {
                            // Virama / pulli: suppress inherent vowel
                            prevWasVirama = true
                            i = nextIdx + 1
                        }
                        isMatra(nextOff) -> {
                            sb.append(matraToLatin(nextOff))
                            prevWasVirama = false
                            i = nextIdx + 1
                        }
                        else -> {
                            // Inherent 'a': drop word-final schwa on non-clustered multi-char words
                            val atWordEnd = nextIdx >= token.length
                            val keepSchwa = !atWordEnd || prevWasVirama || sb.length <= 2
                            if (keepSchwa) sb.append('a')
                            prevWasVirama = false
                            i = nextIdx
                        }
                    }
                }
                // Anusvara / Chandrabindu
                off == 0x01 || off == 0x02 -> {
                    val nextOff = if (i + 1 < token.length) token[i + 1].code - b else -1
                    val nasal = when {
                        nextOff in LABIAL_OFFSETS -> "m"
                        nextOff < 0 && (sc == Script.TE || sc == Script.KN) -> "m"
                        else -> "n"
                    }
                    sb.append(nasal)
                    prevWasVirama = false
                    i++
                }
                // Visarga
                off == 0x03 -> {
                    sb.append('h')
                    prevWasVirama = false
                    i++
                }
                // Nukta or stray virama/matra
                off == 0x3C || off == 0x4D -> {
                    i++
                }
                isMatra(off) -> {
                    sb.append(matraToLatin(off))
                    prevWasVirama = false
                    i++
                }
                // Pre-composed Devanagari nukta consonants (U+0958..U+095F)
                off in 0x58..0x5F && sc == Script.HI -> {
                    val mapped = when (off) {
                        0x58 -> "q"
                        0x59 -> "kh"
                        0x5A -> "gh"
                        0x5B -> "z"
                        0x5C -> "d"
                        0x5D -> "dh"
                        0x5E -> "f"
                        else -> "y"
                    }
                    sb.append(mapped)
                    val nextIdx = i + 1
                    val nextOff = if (nextIdx < token.length) token[nextIdx].code - b else -1
                    when {
                        nextOff == 0x4D -> { prevWasVirama = true; i = nextIdx + 1 }
                        isMatra(nextOff) -> { sb.append(matraToLatin(nextOff)); prevWasVirama = false; i = nextIdx + 1 }
                        else -> {
                            if (nextIdx < token.length || prevWasVirama) sb.append('a')
                            prevWasVirama = false
                            i = nextIdx
                        }
                    }
                }
                else -> {
                    prevWasVirama = false
                    i++
                }
            }
        }
        val res = sb.toString()
        return if (res.isEmpty()) "" else res.replaceFirstChar { it.uppercaseChar() }
    }

    private fun isConsonant(off: Int): Boolean = off in 0x15..0x39
    private fun isMatra(off: Int): Boolean = off in 0x3E..0x4C

    private fun indVowelToLatin(off: Int): String = when (off) {
        0x05 -> "a"
        0x06 -> "a"
        0x07 -> "i"
        0x08 -> "i"
        0x09 -> "u"
        0x0A -> "u"
        0x0B -> "ri"
        0x0E, 0x0F -> "e"
        0x10 -> "ai"
        0x12, 0x13 -> "o"
        0x14 -> "au"
        else -> "a"
    }

    private fun matraToLatin(off: Int): String = when (off) {
        0x3E -> "a"
        0x3F -> "i"
        0x40 -> "i"
        0x41 -> "u"
        0x42 -> "u"
        0x43 -> "ri"
        0x46, 0x47 -> "e"
        0x48 -> "ai"
        0x4A, 0x4B -> "o"
        0x4C -> "au"
        else -> ""
    }

    private fun consonantToLatin(off: Int, nukta: Boolean, sc: Script, voiced: Boolean = false): String {
        if (nukta) {
            return when (off) {
                0x15 -> "q"
                0x16 -> "kh"
                0x17 -> "gh"
                0x1C -> "z"
                0x21 -> "d"
                0x22 -> "dh"
                0x2B -> "f"
                else -> consonantToLatin(off, false, sc, voiced)
            }
        }
        return when (off) {
            0x15 -> if (voiced) "g" else "k"
            0x16 -> "kh"
            0x17 -> "g"
            0x18 -> "gh"
            0x19 -> "ng"
            0x1A -> if (sc == Script.TA) "s" else "ch"
            0x1B -> "chh"
            0x1C -> "j"
            0x1D -> "jh"
            0x1E -> "ny"
            0x1F -> if (voiced) "d" else "t"
            0x20 -> "th"
            0x21 -> "d"
            0x22 -> "dh"
            0x23 -> "n"
            0x24 -> if (voiced) "d" else "t"
            0x25 -> "th"
            0x26 -> "d"
            0x27 -> "dh"
            0x28, 0x29 -> "n"
            0x2A -> if (voiced) "b" else "p"
            0x2B -> "ph"
            0x2C -> "b"
            0x2D -> "bh"
            0x2E -> "m"
            0x2F -> "y"
            0x30, 0x31 -> "r"
            0x32, 0x33 -> "l"
            0x34 -> "zh"
            0x35 -> "v"
            0x36, 0x37 -> "sh"
            0x38 -> "s"
            0x39 -> "h"
            else -> ""
        }
    }

    // ---- Indic -> Indic (Direct Brahmic offset mapping with Tamil folding & final-virama handling)

    private fun indicToIndic(raw: String, src: Script, dst: Script): String {
        val token = raw.replace("\u200C", "").replace("\u200D", "")
        if (token.isEmpty()) return ""
        val sb = StringBuilder(token.length + 2)
        val srcBase = src.base
        val dstBase = dst.base
        val dstVirama = (dstBase + 0x4D).toChar()
        val dstHasShortEO = dst == Script.TE || dst == Script.KN || dst == Script.TA
        val dstFinalVirama = dst == Script.TE || dst == Script.KN || dst == Script.TA
        val srcFinalVirama = src == Script.TE || src == Script.KN || src == Script.TA

        var i = 0
        while (i < token.length) {
            val off = token[i].code - srcBase
            if (off !in 0..0x7F) {
                sb.append(token[i])
                i++
                continue
            }
            // Skip nukta marks cleanly in target scripts that don't use them
            if (off == 0x3C) { i++; continue }

            // Handle Tamil nasal folding for anusvara (0x02) & chandrabindu (0x01)
            if (off == 0x01 || off == 0x02) {
                if (dst == Script.TA) {
                    val nextOff = if (i + 1 < token.length) token[i + 1].code - srcBase else -1
                    val nasal = when {
                        nextOff in LABIAL_OFFSETS -> '\u0BAE' // ம
                        nextOff in 0x15..0x19 -> '\u0B99'     // ங
                        nextOff in 0x1A..0x1E -> '\u0B9E'     // ஞ
                        nextOff in 0x1F..0x23 -> '\u0BA3'     // ண
                        else -> '\u0BA9'                      // ன
                    }
                    sb.append(nasal).append(dstVirama)
                } else {
                    sb.append((dstBase + 0x02).toChar())
                }
                i++
                continue
            }

            // Drop trailing virama when moving from TE/KN/TA into HI/OR (e.g., "రంజన్" -> "रंजन")
            if (off == 0x4D && i == token.lastIndex && srcFinalVirama && !dstFinalVirama) {
                i++
                continue
            }

            // Map short/long e and o across scripts that lack short variants (HI/OR)
            val mappedOff = when (off) {
                0x0E -> if (dstHasShortEO) 0x0E else 0x0F
                0x12 -> if (dstHasShortEO) 0x12 else 0x13
                0x46 -> if (dstHasShortEO) 0x46 else 0x47
                0x4A -> if (dstHasShortEO) 0x4A else 0x4B
                0x29 -> if (dst == Script.TA) 0x29 else 0x28
                0x31 -> if (dst == Script.TA || dst == Script.TE || dst == Script.KN) 0x31 else 0x30
                0x34 -> if (dst == Script.TA) 0x34 else 0x32
                0x0B -> if (dst == Script.TA) -1 else 0x0B
                0x43 -> if (dst == Script.TA) -1 else 0x43
                else -> off
            }

            if (mappedOff == -1 && dst == Script.TA) {
                // ऋ / ृ in Tamil -> ரி
                sb.append('\u0BB0').append('\u0BBF')
                i++
                continue
            }

            val chOut = if (dst == Script.TA && isConsonant(mappedOff)) {
                foldToTamilConsonant(mappedOff)
            } else {
                (dstBase + mappedOff).toChar()
            }
            sb.append(chOut)

            // Add word-final virama when moving from HI/OR into TE/KN/TA on a bare final consonant
            val isLastBareConsonant = i == token.lastIndex && isConsonant(off)
            if (isLastBareConsonant && !srcFinalVirama && dstFinalVirama && token.length > 1) {
                sb.append(dstVirama)
            }
            i++
        }
        return sb.toString()
    }

    private fun foldToTamilConsonant(off: Int): Char = when (off) {
        0x15, 0x16, 0x17, 0x18 -> '\u0B95' // க
        0x19 -> '\u0B99'                   // ங
        0x1A, 0x1B -> '\u0B9A'             // ச
        0x1C, 0x1D -> '\u0B9C'             // ஜ
        0x1E -> '\u0B9E'                   // ஞ
        0x1F, 0x20, 0x21, 0x22 -> '\u0B9F' // ட
        0x23 -> '\u0BA3'                   // ண
        0x24, 0x25, 0x26, 0x27 -> '\u0BA4' // த
        0x28 -> '\u0BA8'                   // ந
        0x29 -> '\u0BA9'                   // ன
        0x2A, 0x2B, 0x2C, 0x2D -> '\u0BAA' // ப
        0x2E -> '\u0BAE'                   // ம
        0x2F -> '\u0BAF'                   // ய
        0x30 -> '\u0BB0'                   // ர
        0x31 -> '\u0BB1'                   // ற
        0x32 -> '\u0BB2'                   // ல
        0x33 -> '\u0BB3'                   // ள
        0x34 -> '\u0BB4'                   // ழ
        0x35 -> '\u0BB5'                   // வ
        0x36 -> '\u0BB6'                   // ஶ
        0x37 -> '\u0BB7'                   // ஷ
        0x38 -> '\u0BB8'                   // ஸ
        0x39 -> '\u0BB9'                   // ஹ
        else -> '\u0B95'
    }
}
