package com.acxelinlabs.hisaabsaathi.core

/**
 * Extracts spoken work time ranges across all 6 languages — e.g.:
 * - "from 8pm to 9pm", "5pm to 10pm", "8:30 am to 12:30 pm", "5 to 10 pm", "from five pm to ten pm"
 * - "सुबह 9 बजे से शाम 5 बजे तक", "5 बजे से 10 बजे तक"
 * - "ఉదయం 9 నుండి సాయంత్రం 5 వరకు", "ಬೆಳಿಗ್ಗೆ 9 ರಿಂದ ಸಂಜೆ 5 ವರೆಗೆ", "காலை 9 மணி முதல் மாலை 5 மணி வரை", "ସକାଳ 9 ରୁ 5 ପର୍ଯ୍ୟନ୍ତ"
 *
 * Returns the clean display label ("5 PM – 10 PM"), computed shift hours (5.0), and [cleanedTranscript]
 * with the time-range phrase removed so clock numbers ("5", "10") are never mistaken for rupees.
 */
object SpokenShift {
    data class Match(
        val label: String,
        val hours: Double,
        val cleanedTranscript: String,
    )

    private val wordHour = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "एक" to 1, "दो" to 2, "तीन" to 3, "चार" to 4, "पांच" to 5, "पाँच" to 5, "छह" to 6, "छ" to 6,
        "सात" to 7, "आठ" to 8, "नौ" to 9, "दस" to 10, "ग्यारह" to 11, "बारह" to 12,
    )

    private val amWords = setOf(
        "am", "a.m.", "a.m", "morning", "सुबह", "सवेरे", "ସକାଳ", "ఉదయం", "పొద్దున", "ಬೆಳಿಗ್ಗೆ", "ಬೆಳಗ್ಗೆ", "காலை",
    )
    private val pmWords = setOf(
        "pm", "p.m.", "p.m", "afternoon", "evening", "night",
        "दोपहर", "शाम", "रात", "ଅପରାହ୍ନ", "ସନ୍ଧ୍ୟା", "ରାତି",
        "మధ్యాహ్నం", "సాయంత్రం", "రాత్రి", "ಮಧ್ಯಾಹ್ನ", "ಸಂಜೆ", "ರಾತ್ರಿ",
        "மதியம்", "மாலை", "இரவு",
    )

    // Pattern 1: Explicit AM/PM English/Hinglish time ranges ("from 8pm to 9pm", "5 to 10 pm", "8:30 a.m. - 12:30 p.m.", "between 5pm and 10pm")
    private val amPmRange = Regex(
        """(?i)(?:\b(?:from|between)\s+)?(\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)?\s*(?:to|till|until|and|-|–|—)\s*(\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)\b""",
    )

    // Pattern 2: Spoken English word hours with AM/PM ("from five pm to ten pm", "eight to nine pm")
    private val wordHourAlt = wordHour.keys.filter { it.all { c -> c in 'a'..'z' } }.joinToString("|")
    private val wordAmPmRange = Regex(
        """(?i)(?:\b(?:from|between)\s+)?\b($wordHourAlt)\b\s*(a\.?m\.?|p\.?m\.?)?\s*(?:to|till|until|and|-|–)\s*\b($wordHourAlt)\b\s*(a\.?m\.?|p\.?m\.?)\b""",
    )

    // Pattern 3: Multilingual clock-word ranges (Hindi "सुबह 9 बजे से शाम 5 बजे तक", Telugu "ఉదయం 9 నుండి 5 వరకు", Kannada "9 ರಿಂದ 5 ವರೆಗೆ", Tamil "9 மணி முதல் 5 மணி வரை", Odia "9 ରୁ 5 ପର୍ଯ୍ୟନ୍ତ")
    private val periodAlt = (amWords + pmWords).filterNot { '.' in it || it == "am" || it == "pm" }.joinToString("|") { Regex.escape(it) }
    private val indicRange = Regex(
        """(?i)(?:($periodAlt)\s+)?(\d{1,2})(?::(\d{2}))?\s*(?:बजे|baje|टा|ଟା|ଟାରୁ|గంటల|గంటలకు|ಗಂಟೆ|ಗಂಟೆಯ|மணி|o'clock)?\s*(?:से|se|रु|ରୁ|నుండి|నుంచి|ರಿಂದ|முதல்|லிருந்து)\s*(?:($periodAlt)\s+)?(\d{1,2})(?::(\d{2}))?\s*(?:बजे|baje|टा|ଟା|గంటల|గంటలకు|ಗಂಟೆ|மணி|o'clock)?(?:\s*(?:तक|tak|ପର୍ଯ୍ୟନ୍ତ|వరకు|ವರೆಗೆ|வரை))?""",
    )

    fun extract(transcript: String): Match? {
        // 1. Numeric AM/PM ("from 8pm to 9pm", "5pm to 10pm", "5 to 10 pm", "8:30 am to 12:30 pm")
        amPmRange.find(transcript)?.let { m ->
            val h1 = m.groupValues[1].toIntOrNull() ?: return@let
            val min1 = m.groupValues[2].toIntOrNull() ?: 0
            val mer1 = normalizeMeridiem(m.groupValues[3])
            val h2 = m.groupValues[4].toIntOrNull() ?: return@let
            val min2 = m.groupValues[5].toIntOrNull() ?: 0
            val mer2 = normalizeMeridiem(m.groupValues[6]) ?: return@let
            val res = buildMatch(h1, min1, mer1 ?: inferFirstMeridiem(h1, h2, mer2), h2, min2, mer2, transcript, m.range)
            if (res != null) return res
        }

        // 2. Spoken English number words with AM/PM ("from five pm to ten pm", "eight to nine pm")
        wordAmPmRange.find(transcript)?.let { m ->
            val h1 = wordHour[m.groupValues[1].lowercase()] ?: return@let
            val mer1 = normalizeMeridiem(m.groupValues[2])
            val h2 = wordHour[m.groupValues[3].lowercase()] ?: return@let
            val mer2 = normalizeMeridiem(m.groupValues[4]) ?: return@let
            val res = buildMatch(h1, 0, mer1 ?: inferFirstMeridiem(h1, h2, mer2), h2, 0, mer2, transcript, m.range)
            if (res != null) return res
        }

        // 3. Indic / multilingual clock ranges ("सुबह 9 बजे से शाम 5 बजे तक", "ఉదయం 9 నుండి సాయంత్రం 5 వరకు")
        indicRange.find(transcript)?.let { m ->
            val raw = m.value
            // Require at least one time/period/clock word so plain numeric spans aren't falsely captured.
            val hasClockCue = listOf("बजे", "baje", "ଟା", "గంట", "ಗಂಟೆ", "மணி", "o'clock").any { it in raw.lowercase() } ||
                m.groupValues[1].isNotEmpty() || m.groupValues[4].isNotEmpty()
            if (!hasClockCue) return@let
            val p1 = m.groupValues[1].lowercase().trim()
            val h1 = m.groupValues[2].toIntOrNull() ?: return@let
            val min1 = m.groupValues[3].toIntOrNull() ?: 0
            val p2 = m.groupValues[4].lowercase().trim()
            val h2 = m.groupValues[5].toIntOrNull() ?: return@let
            val min2 = m.groupValues[6].toIntOrNull() ?: 0
            val mer1 = when {
                p1 in amWords -> "AM"
                p1 in pmWords -> "PM"
                else -> null
            }
            val mer2 = when {
                p2 in amWords -> "AM"
                p2 in pmWords -> "PM"
                else -> null
            }
            val res = buildMatch(h1, min1, mer1, h2, min2, mer2, transcript, m.range)
            if (res != null) return res
        }

        return null
    }

    private fun normalizeMeridiem(raw: String): String? = when (raw.lowercase().replace(".", "").trim()) {
        "am" -> "AM"
        "pm" -> "PM"
        else -> null
    }

    /** For "5 to 10 pm" -> 5 PM to 10 PM; for "9 to 5 pm" -> 9 AM to 5 PM. */
    private fun inferFirstMeridiem(h1: Int, h2: Int, mer2: String): String =
        if (h1 < h2 || (h1 == 12 && h2 != 12)) mer2 else if (mer2 == "PM") "AM" else "PM"

    private fun buildMatch(
        h1: Int,
        min1: Int,
        mer1: String?,
        h2: Int,
        min2: Int,
        mer2: String?,
        transcript: String,
        range: IntRange,
    ): Match? {
        if (h1 !in 1..12 || h2 !in 1..12 || min1 !in 0..59 || min2 !in 0..59) return null
        val startMin: Int
        val endMin: Int
        if (mer1 != null && mer2 != null) {
            startMin = to24Min(h1, min1, mer1)
            val rawEnd = to24Min(h2, min2, mer2)
            endMin = if (rawEnd > startMin) rawEnd else rawEnd + 24 * 60
        } else {
            startMin = (h1 % 12) * 60 + min1
            val rawEnd = (h2 % 12) * 60 + min2
            endMin = if (rawEnd > startMin) rawEnd else rawEnd + 12 * 60
        }
        val diffMin = endMin - startMin
        if (diffMin < 30 || diffMin > 18 * 60) return null
        val hours = kotlin.math.round((diffMin / 60.0) * 100.0) / 100.0
        val label = "${formatClock(h1, min1, mer1)} – ${formatClock(h2, min2, mer2)}"
        val cleaned = (transcript.substring(0, range.first) + " " + transcript.substring(range.last + 1))
            .replace(Regex("\\s+"), " ").trim()
        return Match(label = label, hours = hours, cleanedTranscript = cleaned)
    }

    private fun to24Min(h12: Int, min: Int, mer: String): Int {
        val h24 = when {
            mer == "AM" && h12 == 12 -> 0
            mer == "PM" && h12 == 12 -> 12
            mer == "PM" -> h12 + 12
            else -> h12
        }
        return h24 * 60 + min
    }

    private fun formatClock(h: Int, min: Int, mer: String?): String {
        val hm = if (min == 0) "$h" else "%d:%02d".format(h, min)
        return if (mer != null) "$hm $mer" else hm
    }
}
