package com.acxelinlabs.hisaabsaathi.core

/** Script-level clean-up shared by the number reader and the keyword matcher. */
object Text {
    private const val NUKTA_DEVA = '़'
    private const val NUKTA_ODIA = '଼'

    fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        for (c in java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFC)) {
            when {
                c == NUKTA_DEVA || c == NUKTA_ODIA -> {}
                c in '०'..'९' -> sb.append('0' + (c - '०'))
                c in '୦'..'୯' -> sb.append('0' + (c - '୦'))
                c in '౦'..'౯' -> sb.append('0' + (c - '౦'))
                c in '೦'..'೯' -> sb.append('0' + (c - '೦'))
                c in '௦'..'௯' -> sb.append('0' + (c - '௦'))
                c == 'ँ' -> sb.append('ं')
                c == 'ଁ' -> sb.append('ଂ')
                c == '₹' -> sb.append(" rs ")
                c == '‌' || c == '‍' -> {}
                // Speech models sometimes write two vowel signs in a row ("అయిదుొందల"):
                // keep the second. A vowel sign right after a vowel letter ("ଆାଠ") is dropped.
                isVowelSign(c) && sb.isNotEmpty() && isVowelSign(sb.last()) -> sb.setCharAt(sb.length - 1, shortVowel[c] ?: c)
                isVowelSign(c) && sb.isNotEmpty() && isVowelLetter(sb.last()) -> {}
                c in viramas && sb.isNotEmpty() && sb.last() == c -> {} // doubled virama ("செவன்்டி")
                // Long and short vowel signs are often confused by speech recognition.
                else -> sb.append(shortVowel[c] ?: c.lowercaseChar())
            }
        }
        return sb.toString().replace(finalVirama, "")
    }

    /** Dependent vowel signs (matras) of the five Indian scripts the app reads. */
    private fun isVowelSign(c: Char): Boolean =
        c in 'ा'..'ौ' || c in 'ା'..'ୌ' || c in 'ా'..'ౌ' || c in 'ಾ'..'ೌ' || c in 'ா'..'ௌ'

    private const val viramas = "्୍్್்"

    private fun isVowelLetter(c: Char): Boolean =
        c in 'अ'..'औ' || c in 'ଅ'..'ଔ' || c in 'అ'..'ఔ' || c in 'ಅ'..'ಔ' || c in 'அ'..'ஔ'

    private val shortVowel: Map<Char, Char> = mapOf(
        'ी' to 'ि', 'ू' to 'ु', 'ई' to 'इ', 'ऊ' to 'उ', // Devanagari
        'ୀ' to 'ି', 'ୂ' to 'ୁ', 'ଈ' to 'ଇ', 'ଊ' to 'ଉ', // Odia
        'ీ' to 'ి', 'ూ' to 'ు', 'ఈ' to 'ఇ', 'ఊ' to 'ఉ', // Telugu
        'ೀ' to 'ಿ', 'ೂ' to 'ು', 'ಈ' to 'ಇ', 'ಊ' to 'ಉ', // Kannada
        'ீ' to 'ி', 'ூ' to 'ு', 'ஈ' to 'இ', 'ஊ' to 'உ', // Tamil
    )

    /** A virama at the end of a word is written inconsistently ("ହଜାର୍" / "ହଜାର"). */
    private val finalVirama = Regex("[\\u094D\\u0B4D\\u0C4D\\u0CCD\\u0BCD](?=[\\s,.;:!?।॥()\"'/|\\-]|$)")

    private val thousands = Regex("(?<=\\d),(?=\\d{2,3}(\\D|$))")
    private val looseDot = Regex("(?<!\\d)\\.|\\.(?!\\d)")
    private val abbrDot = Regex("\\b(rs|inr|mr|mrs|ms|dr|st)\\.", RegexOption.IGNORE_CASE)
    private val clausePunct = Regex("[,;।॥\\n]+|(?<!\\d)\\.(?!\\d)")
    private val splitter = Regex("[\\s,;:!?।॥()\"“”‘’/|\\-]+")
    private val digitWord = Regex("(?<=\\d)(?=[^\\d.])|(?<=[^\\d.])(?=\\d)")
    private const val BREAK_MARK = "\u0007"

    /** Lower-cased, digit-normalized words; "1,200" becomes "1200", "rs.300" becomes "rs", "300". */
    fun tokens(input: String): List<String> =
        normalize(input)
            .replace(thousands, "")
            .replace(looseDot, " ")
            .replace(digitWord, " ")
            .split(splitter)
            .map { it.trim('.', '\'') }
            .filter { it.isNotEmpty() }

    /**
     * Same tokens as [tokens], plus the token indices where clause punctuation (`,`, `;`, `।`,
     * `॥`, newline, or sentence-ending `.`) appeared right before that token. Thousands commas
     * (`1,200`), decimals (`12.50`), and abbreviations (`Rs. 300`) are NOT breaks.
     */
    fun tokensWithBreaks(input: String): Pair<List<String>, Set<Int>> {
        val marked = normalize(input)
            .replace(thousands, "")
            .replace(abbrDot, "$1 ")
            .replace(clausePunct, " $BREAK_MARK ")
            .replace(digitWord, " ")
        val out = ArrayList<String>()
        val breaks = HashSet<Int>()
        var sawBreak = false
        for (raw in marked.split(splitter)) {
            if (raw == BREAK_MARK) {
                if (out.isNotEmpty()) sawBreak = true
                continue
            }
            val cleaned = raw.trim('.', '\'')
            if (cleaned.isEmpty()) continue
            if (sawBreak) {
                breaks += out.size
                sawBreak = false
            }
            out += cleaned
        }
        return out to breaks
    }
}
