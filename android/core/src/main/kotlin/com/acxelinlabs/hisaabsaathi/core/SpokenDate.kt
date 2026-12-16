package com.acxelinlabs.hisaabsaathi.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Parses spoken calendar dates ("5 December", "fifth of December", "December 5th", "5 दिसंबर",
 * "5 तारीख", "3 days ago", "तीन दिन पहले", "last Monday", "5/12") across all six app languages.
 *
 * Returns both the resolved [dayOffset] relative to [today] (<= 0) and the exact token indices
 * [claimed] belonging to the date phrase so the extractor never mistakes day numbers ("5" in
 * "5 December" or "3" in "3 days ago") for rupee amounts.
 */
object SpokenDate {
    data class Match(val dayOffset: Int, val claimed: Set<Int>)

    private val months: Map<String, Int> = buildMap {
        fun add(m: Int, vararg names: String) { for (n in names) put(Text.normalize(n), m) }
        add(1, "jan", "january", "जनवरी", "janwari", "janavari", "ଜାନୁଆରୀ", "ଜାନୁୟାରୀ", "జనవరి", "ಜನವರಿ", "ஜனவரி")
        add(2, "feb", "february", "फरवरी", "फ़रवरी", "farwari", "february", "ଫେବୃଆରୀ", "ఫిబ్రవరి", "ఫెబ్రవరి", "ಫೆಬ್ರವರಿ", "ಫೆಬ್ರುವರಿ", "பிப்ரவரி")
        add(3, "mar", "march", "मार्च", "ମାର୍ଚ୍ଚ", "మార్చి", "మార్చ్", "ಮಾರ್ಚ್", "ಮಾರ್ಚ", "மார்ச்")
        add(4, "apr", "april", "अप्रैल", "अप्रेल", "ଅପ୍ରେଲ", "ଏପ୍ରିଲ", "ఏప్రిల్", "ಏಪ್ರಿಲ್", "ಏಪ್ರಿಲ", "ஏப்ரல்")
        add(5, "may", "मई", "ମେ", "మే", "ಮೇ", "மே")
        add(6, "jun", "june", "जून", "ଜୁନ", "ଜୁନ୍", "జూన్", "ಜೂನ್", "ಜೂನ", "ஜூன்")
        add(7, "jul", "july", "जुलाई", "ଜୁଲାଇ", "జులై", "జూలై", "ಜುಲೈ", "ಜೂಲೈ", "ஜூலை")
        add(8, "aug", "august", "अगस्त", "ଅଗଷ୍ଟ", "ఆగస్టు", "ఆగస్ట్", "ಆಗಸ್ಟ್", "ಆಗಸ್ಟ", "ஆகஸ்ட்")
        add(9, "sep", "sept", "september", "सितंबर", "सितम्बर", "ସେପ୍ଟେମ୍ବର", "సెప్టెంబర్", "ಸೆಪ್ಟೆಂಬರ್", "ಸೆಪ್ಟೆಂಬರ", "செப்டம்பர்")
        add(10, "oct", "october", "अक्टूबर", "अक्तूबर", "ଅକ୍ଟୋବର", "అక్టోబర్", "ಅಕ್ಟೋಬರ್", "ಅಕ್ಟೋಬರ", "அக்டோபர்")
        add(11, "nov", "november", "नवंबर", "नवम्बर", "ନଭେମ୍ବର", "నవంబర్", "ನವೆಂಬರ್", "ನವೆಂಬರ", "நவம்பர்")
        add(12, "dec", "december", "दिसंबर", "दिसम्बर", "ଡିସେମ୍ବର", "డిసెంబర్", "ಡಿಸೆಂಬರ್", "ಡಿಸೆಂಬರ", "ಡೆಸೆಂಬರ್", "ಡಿಸೆಂ", "டிசம்பர்")
    }

    private val ordinals: Map<String, Int> = mapOf(
        "first" to 1, "1st" to 1, "पहली" to 1, "पहला" to 1, "pehli" to 1, "pehla" to 1,
        "ಒಂದನೇ" to 1, "ಒಂದನೆ" to 1, "ಒಂದನೆಯ" to 1, "ಮೊದಲ" to 1, "ಮೊದಲನೇ" to 1, "మొదటి" to 1, "ఒకటవ" to 1,
        "second" to 2, "2nd" to 2, "दूसरी" to 2, "दूसरा" to 2, "doosri" to 2, "dusri" to 2,
        "ಎರಡನೇ" to 2, "ಎರಡನೆ" to 2, "ಎರಡನೆಯ" to 2, "రెండవ" to 2, "రెండో" to 2,
        "third" to 3, "3rd" to 3, "तीसरी" to 3, "तीसरा" to 3, "teesri" to 3, "tisri" to 3,
        "ಮೂರನೇ" to 3, "ಮೂರನೆ" to 3, "ಮೂರನೆಯ" to 3, "మూడవ" to 3, "మూడో" to 3,
        "fourth" to 4, "4th" to 4, "चौथी" to 4, "चौथा" to 4, "chauthi" to 4,
        "ನಾಲ್ಕನೇ" to 4, "ನಾಲ್ಕನೆ" to 4, "ನಾಲ್ಕನೆಯ" to 4, "ನಾಲ್ಕರಂದು" to 4, "ನಾಕನೇ" to 4, "నాలుగవ" to 4, "నాలుగో" to 4,
        "fifth" to 5, "5th" to 5, "पांचवीं" to 5, "पाँचवीं" to 5, "पांचवी" to 5, "panchvi" to 5,
        "ಐದನೇ" to 5, "ಐದನೆ" to 5, "ಐದನೆಯ" to 5, "ಐದರಂದು" to 5, "ఐదవ" to 5, "ఐదో" to 5,
        "sixth" to 6, "6th" to 6, "छठी" to 6, "छटी" to 6, "chhati" to 6,
        "ಆರನೇ" to 6, "ಆರನೆ" to 6, "ಆರನೆಯ" to 6, "ఆరవ" to 6, "ఆరో" to 6,
        "seventh" to 7, "7th" to 7, "सातवीं" to 7, "सातवी" to 7, "satvi" to 7,
        "ಏಳನೇ" to 7, "ಏಳನೆ" to 7, "ಏಳನೆಯ" to 7, "ఏడవ" to 7, "ఏడో" to 7,
        "eighth" to 8, "8th" to 8, "आठवीं" to 8, "आठवी" to 8,
        "ಎಂಟನೇ" to 8, "ಎಂಟನೆ" to 8, "ಎಂಟನೆಯ" to 8, "ఎనిమిదవ" to 8, "ఎనిమిదో" to 8,
        "ninth" to 9, "9th" to 9, "नौवीं" to 9, "नौवी" to 9,
        "ಒಂಬತ್ತನೇ" to 9, "ಒಂಬತ್ತನೆ" to 9, "తొమ్మిదవ" to 9, "తొమ్మిదో" to 9,
        "tenth" to 10, "10th" to 10, "दसवीं" to 10, "दसवी" to 10,
        "ಹತ್ತನೇ" to 10, "ಹತ್ತನೆ" to 10, "పదవ" to 10, "పదో" to 10,
        "eleventh" to 11, "11th" to 11, "ಹನ್ನೊಂದನೇ" to 11,
        "twelfth" to 12, "12th" to 12, "ಹನ್ನೆರಡನೇ" to 12,
        "thirteenth" to 13, "13th" to 13, "ಹದಿಮೂರನೇ" to 13,
        "fourteenth" to 14, "14th" to 14, "ಹದಿನಾಲ್ಕನೇ" to 14,
        "fifteenth" to 15, "15th" to 15, "ಹದಿನೈದನೇ" to 15,
        "sixteenth" to 16, "16th" to 16, "ಹದಿನಾರನೇ" to 16,
        "seventeenth" to 17, "17th" to 17, "ಹದಿನೇಳನೇ" to 17,
        "eighteenth" to 18, "18th" to 18, "ಹದಿನೆಂಟನೇ" to 18,
        "nineteenth" to 19, "19th" to 19, "ಹತ್ತೊಂಬತ್ತನೇ" to 19,
        "twentieth" to 20, "20th" to 20, "ಇಪ್ಪತ್ತನೇ" to 20,
        "21st" to 21, "22nd" to 22, "23rd" to 23, "24th" to 24, "25th" to 25,
        "26th" to 26, "27th" to 27, "28th" to 28, "29th" to 29, "thirtieth" to 30, "30th" to 30, "31st" to 31,
        "ಮೂವತ್ತನೇ" to 30, "ಮೂವತ್ತೊಂದನೇ" to 31,
    ).mapKeys { (k, _) -> Text.normalize(k) }

    private val tensWords = mapOf("twenty" to 20, "thirty" to 30)

    private val tarikhWords = setOf(
        "तारीख", "तारिख", "तारीक", "tarikh", "tareekh", "tarik", "date",
        "ତାରିଖ", "ତାରିଖରେ", "తేదీ", "తేది", "తేదీన", "ತಾರೀಖು", "ತಾರೀಖಿನ", "ತಾರೀಖಿನಂದು", "ದಿನಾಂಕ", "ದಿನಾಂಕದಂದು",
        "தேதி", "தேதியில்",
    ).map(Text::normalize).toSet()

    private val dayUnitWords = setOf(
        "day", "days", "दिन", "दिनों", "din", "dino",
        "ଦିନ", "ଦିନର", "రోజు", "రోజులు", "రోజుల", "ದಿನ", "ದಿನಗಳ", "ದಿನದ",
        "நாள்", "நாட்கள்", "நாட்களுக்கு", "நாளைக்கு", "நாளுக்கு",
    ).map(Text::normalize).toSet()

    private val agoWords = setOf(
        "ago", "back", "before", "earlier", "पहले", "pehle", "pahle",
        "ପୂର୍ବେ", "ଆଗରୁ", "ତଳେ", "క్రితం", "క్రిందట", "ముందు", "ముందే",
        "ಹಿಂದೆ", "ಮುಂಚೆ", "முன்பு", "முன்னாடி", "முன்",
    ).map(Text::normalize).toSet()

    /**
     * Connectors and split ordinal suffixes that may sit between a day number and a month/tarikh word
     * (Text.tokens splits "4ನೇ" -> ["4", "ನೇ"] and "5th" -> ["5", "th"]).
     */
    private val connectors = setOf(
        "of", "the", "on", "st", "nd", "rd", "th",
        "को", "का", "की", "ke", "ko", "ki", "in", "वां", "वीं", "वें", "वा", "वी",
        "ରେ", "ର", "ତମ",
        "న", "వ", "నాడు", "రోజున", "రోజు",
        "ರಂದು", "ದಿನ", "ನೇ", "ನೆ", "ನೆಯ", "ನೇಯ", "ರ", "ಕ್ಕೆ", "ತಿಂಗಳ", "ತಿಂಗಳು", "ತಿಂಗಳಿನ",
        "ஆம்", "ஆவது", "ம்", "அன்று", "அன்னைக்கு",
    ).map(Text::normalize).toSet()

    private val monthConnectors = setOf(
        "the", "of", "ತಿಂಗಳ", "ತಿಂಗಳು", "ತಿಂಗಳಿನ", "నెల", "மாதம்", "महीने", "माह", "ମାସ", "ମାସର",
    ).map(Text::normalize).toSet()

    private val weekdays: Map<String, DayOfWeek> = mapOf(
        "monday" to DayOfWeek.MONDAY, "mon" to DayOfWeek.MONDAY,
        "सोमवार" to DayOfWeek.MONDAY, "somwar" to DayOfWeek.MONDAY, "somvar" to DayOfWeek.MONDAY,
        "ସୋମବାର" to DayOfWeek.MONDAY, "సోమవారం" to DayOfWeek.MONDAY, "ಸೋಮವಾರ" to DayOfWeek.MONDAY,
        "திங்கள்" to DayOfWeek.MONDAY, "திங்கள்கிழமை" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY, "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY,
        "मंगलवार" to DayOfWeek.TUESDAY, "mangalwar" to DayOfWeek.TUESDAY,
        "ମଙ୍ଗଳବାର" to DayOfWeek.TUESDAY, "మంగళవారం" to DayOfWeek.TUESDAY, "ಮಂಗಳವಾರ" to DayOfWeek.TUESDAY,
        "செவ்வாய்" to DayOfWeek.TUESDAY, "செவ்வாய்க்கிழமை" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY, "wed" to DayOfWeek.WEDNESDAY,
        "बुधवार" to DayOfWeek.WEDNESDAY, "budhwar" to DayOfWeek.WEDNESDAY,
        "ବୁଧବାର" to DayOfWeek.WEDNESDAY, "బుధవారం" to DayOfWeek.WEDNESDAY, "ಬುಧವಾರ" to DayOfWeek.WEDNESDAY,
        "புதன்" to DayOfWeek.WEDNESDAY, "புதன்கிழமை" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY, "thu" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY,
        "गुरुवार" to DayOfWeek.THURSDAY, "बृहस्पतिवार" to DayOfWeek.THURSDAY, "veerwar" to DayOfWeek.THURSDAY,
        "ଗୁରୁବାର" to DayOfWeek.THURSDAY, "గురువారం" to DayOfWeek.THURSDAY, "ಗುರುವಾರ" to DayOfWeek.THURSDAY,
        "வியாழன்" to DayOfWeek.THURSDAY, "வியாழக்கிழமை" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY, "fri" to DayOfWeek.FRIDAY,
        "शुक्रवार" to DayOfWeek.FRIDAY, "shukrawar" to DayOfWeek.FRIDAY,
        "ଶୁକ୍ରବାର" to DayOfWeek.FRIDAY, "శుక్రవారం" to DayOfWeek.FRIDAY, "ಶುಕ್ರವಾರ" to DayOfWeek.FRIDAY,
        "வெள்ளி" to DayOfWeek.FRIDAY, "வெள்ளிக்கிழமை" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY, "sat" to DayOfWeek.SATURDAY,
        "शनिवार" to DayOfWeek.SATURDAY, "shaniwar" to DayOfWeek.SATURDAY,
        "ଶନିବାର" to DayOfWeek.SATURDAY, "శనివారం" to DayOfWeek.SATURDAY, "ಶನಿವಾರ" to DayOfWeek.SATURDAY,
        "சனி" to DayOfWeek.SATURDAY, "சனிக்கிழமை" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY, "sun" to DayOfWeek.SUNDAY,
        "रविवार" to DayOfWeek.SUNDAY, "इतवार" to DayOfWeek.SUNDAY, "raviwar" to DayOfWeek.SUNDAY, "itwar" to DayOfWeek.SUNDAY,
        "ରବିବାର" to DayOfWeek.SUNDAY, "ఆదివారం" to DayOfWeek.SUNDAY, "ಭಾನುವಾರ" to DayOfWeek.SUNDAY, "ರವಿವಾರ" to DayOfWeek.SUNDAY,
        "ஞாயிறு" to DayOfWeek.SUNDAY, "ஞாயிற்றுக்கிழமை" to DayOfWeek.SUNDAY,
    ).mapKeys { (k, _) -> Text.normalize(k) }

    private val lastWords = setOf(
        "last", "previous", "past", "on",
        "पिछले", "पिछला", "pichle", "pichhle",
        "ଗଲା", "ଗତ", "gata",
        "పోయిన", "గత",
        "ಹೋದ", "ಕಳೆದ", "ಹಿಂದಿನ",
        "போன", "கடந்த",
    ).map(Text::normalize).toSet()

    private val datePostpositions = setOf(
        "st", "nd", "rd", "th",
        "को", "ko", "वां", "वीं", "वें",
        "ରେ", "ଦିନ", "ତମ",
        "న", "వ", "నాడు", "రోజున", "రోజు",
        "ರಂದು", "ದಿನ", "ದಿನದಂದು", "ನೇ", "ನೆ", "ನೆಯ", "ನೇಯ", "ಕ್ಕೆ", "ರ",
        "அன்று", "அன்னைக்கு", "ஆம்", "ஆவது", "ம்",
    ).map(Text::normalize).toSet()

    private val slashDateRe = Regex("^(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?$")

    /**
     * Parses a spoken date from [tokens] (lowercased, punctuation stripped as from [RuleBasedExtractor.tokensOf])
     * and raw [transcript] (for slash/dash dates like `5/12` or `05-12-2026`).
     */
    fun extract(transcript: String, tokens: List<String>, today: LocalDate = LocalDate.now()): Match? {
        if (tokens.isEmpty()) return null

        // 0. Numeric slash/dash date in raw transcript ("5/12", "05-12-2026").
        for (rawTok in transcript.trim().split(Regex("\\s+"))) {
            val clean = rawTok.trim('.', ',', '?', '!', '।')
            val m = slashDateRe.matchEntire(clean) ?: continue
            val d = m.groupValues[1].toIntOrNull() ?: continue
            val mo = m.groupValues[2].toIntOrNull() ?: continue
            val yrRaw = m.groupValues[3].toIntOrNull()
            val yr = when {
                yrRaw == null -> null
                yrRaw < 100 -> 2000 + yrRaw
                else -> yrRaw
            }
            val off = resolveOffset(d, mo, yr, today) ?: continue
            // Claim matching numeric tokens in tokenized stream (Text.tokens splits 5/12 into "5", "12").
            val claimed = HashSet<Int>()
            for (i in 0 until tokens.size - 1) {
                if (tokens[i].toIntOrNull() == d && tokens[i + 1].toIntOrNull() == mo) {
                    claimed += i; claimed += i + 1
                    if (yrRaw != null && i + 2 < tokens.size && tokens[i + 2].toIntOrNull() == yrRaw) claimed += i + 2
                    break
                }
            }
            return Match(off, claimed)
        }

        // 1. "<day> [of] <month> [<year>]" or "<month> [the] <day> [<year>]"
        for (i in tokens.indices) {
            val month = monthOf(tokens[i]) ?: continue
            // 1a. Look BEFORE month: "<day> [of] <month>" (e.g. "fifth of december", "5 december", "twenty fifth of december")
            val before = parseDayBefore(tokens, i)
            if (before != null) {
                val (day, indices) = before
                val yearInfo = parseYearAfter(tokens, i + 1)
                val off = resolveOffset(day, month, yearInfo?.first, today)
                if (off != null) {
                    val claimed = HashSet<Int>(indices)
                    claimed += i
                    if (yearInfo != null) claimed += yearInfo.second
                    // Also claim optional leading "on" / trailing postposition ("को", "ରେ", "న", "ರಂದು", "அன்று")
                    val firstIdx = indices.min()
                    if (firstIdx > 0 && tokens[firstIdx - 1] in setOf("on", "the")) claimed += firstIdx - 1
                    if (i + 1 < tokens.size && tokens[i + 1] in datePostpositions) claimed += i + 1
                    return Match(off, claimed)
                }
            }
            // 1b. Look AFTER month: "<month> [the] <day> [<year>]" (e.g. "december 5", "డిసెంబర్ 5న", "డిసెంబర్ 5వ తేదీ", "டிசம்பர் 5ஆம் தேதி")
            val after = parseDayAfter(tokens, i + 1)
            if (after != null) {
                val (day, indices) = after
                var afterEnd = indices.max() + 1
                val claimed = HashSet<Int>(indices)
                claimed += i
                // Claim trailing date postpositions or "తేదీ" / "தேதி" / "ತಾರೀಖು" right after "<month> <day>"
                while (afterEnd < tokens.size && (tokens[afterEnd] in datePostpositions || tokens[afterEnd] in tarikhWords)) {
                    claimed += afterEnd
                    afterEnd++
                }
                val yearInfo = parseYearAfter(tokens, afterEnd)
                val off = resolveOffset(day, month, yearInfo?.first, today)
                if (off != null) {
                    if (yearInfo != null) claimed += yearInfo.second
                    if (i > 0 && tokens[i - 1] == "on") claimed += i - 1
                    return Match(off, claimed)
                }
            }
        }

        // 2. "<day> तारीख / tarikh / తేదీ / ತಾರೀಖು / தேதி"
        for (i in tokens.indices) {
            if (tokens[i] !in tarikhWords) continue
            val before = parseDayBefore(tokens, i) ?: continue
            val (day, indices) = before
            val off = resolveDayOfMonthOffset(day, today) ?: continue
            val claimed = HashSet<Int>(indices)
            claimed += i
            if (i + 1 < tokens.size && tokens[i + 1] in datePostpositions) claimed += i + 1
            return Match(off, claimed)
        }

        // 3. "<N> days ago" / "<N> दिन पहले" / "<N> ଦିନ ତଳେ" / "<N> రోజుల క్రితం" / "<N> ದಿನಗಳ ಹಿಂದೆ" / "<N> நாட்களுக்கு முன்பு"
        for (i in tokens.indices) {
            if (tokens[i] !in dayUnitWords) continue
            val hasAgo = (i + 1 < tokens.size && tokens[i + 1] in agoWords) ||
                (i + 2 < tokens.size && tokens[i + 2] in agoWords)
            if (!hasAgo) continue
            val before = parseSmallNumberBefore(tokens, i, max = 365) ?: continue
            val (n, indices) = before
            if (n !in 1..365) continue
            val claimed = HashSet<Int>(indices)
            claimed += i
            if (i + 1 < tokens.size && tokens[i + 1] in agoWords) claimed += i + 1
            else if (i + 2 < tokens.size && tokens[i + 2] in agoWords) { claimed += i + 1; claimed += i + 2 }
            return Match(-n, claimed)
        }

        // 4. Weekday ("last Monday", "सोमवार को", "ଗତ ସୋମବାର", "గత సోమవారం", "ಕಳೆದ ಸೋಮವಾರ", "கடந்த திங்கள்")
        for (i in tokens.indices) {
            val dow = weekdayOf(tokens[i]) ?: continue
            val hasMarker = (i > 0 && tokens[i - 1] in lastWords) ||
                (i + 1 < tokens.size && tokens[i + 1] in datePostpositions) ||
                tokens[i].endsWith("ରେ") || tokens[i].endsWith("న")
            if (!hasMarker) continue
            var diff = today.dayOfWeek.value - dow.value
            if (diff <= 0) diff += 7
            val claimed = HashSet<Int>()
            claimed += i
            if (i > 0 && tokens[i - 1] in lastWords) claimed += i - 1
            if (i + 1 < tokens.size && tokens[i + 1] in datePostpositions) claimed += i + 1
            return Match(-diff, claimed)
        }

        return null
    }

    private fun parseDayBefore(tokens: List<String>, monthIdx: Int): Pair<Int, Set<Int>>? {
        var idx = monthIdx - 1
        val consumed = HashSet<Int>()
        // Skip optional "of" / "the" / "तारीख" right before month ("fifth of December", "5 तारीख दिसंबर")
        while (idx >= 0 && (tokens[idx] in connectors || tokens[idx] in tarikhWords)) {
            consumed += idx
            idx--
        }
        if (idx < 0) return null
        val single = parseDayToken(tokens[idx])
        if (single != null) {
            // Check two-word compound ordinal like "twenty fifth" / "thirty first"
            if (single in 1..9 && idx > 0) {
                val tens = tensWords[tokens[idx - 1]]
                if (tens != null && tens + single <= 31) {
                    consumed += idx; consumed += idx - 1
                    return (tens + single) to consumed
                }
            }
            consumed += idx
            return single to consumed
        }
        return null
    }

    private fun parseDayAfter(tokens: List<String>, startIdx: Int): Pair<Int, Set<Int>>? {
        var idx = startIdx
        val consumed = HashSet<Int>()
        while (idx < tokens.size && tokens[idx] in monthConnectors) {
            consumed += idx
            idx++
        }
        if (idx >= tokens.size) return null
        // Check two-word compound like "twenty fifth"
        val tens = tensWords[tokens[idx]]
        if (tens != null && idx + 1 < tokens.size) {
            val unit = parseDayToken(tokens[idx + 1])
            if (unit != null && unit in 1..9 && tens + unit <= 31) {
                consumed += idx; consumed += idx + 1
                return (tens + unit) to consumed
            }
        }
        val single = parseDayToken(tokens[idx]) ?: return null
        consumed += idx
        return single to consumed
    }

    private fun parseSmallNumberBefore(tokens: List<String>, unitIdx: Int, max: Int): Pair<Int, Set<Int>>? {
        val idx = unitIdx - 1
        if (idx < 0) return null
        val n = parseNumberToken(tokens[idx]) ?: return null
        if (n !in 1..max) return null
        return n to setOf(idx)
    }

    private fun parseYearAfter(tokens: List<String>, idx: Int): Pair<Int, Int>? {
        if (idx >= tokens.size) return null
        val y = tokens[idx].toIntOrNull() ?: return null
        return if (y in 2020..2035) y to idx else null
    }

    private fun parseDayToken(tok: String): Int? {
        ordinals[tok]?.let { return it }
        val n = parseNumberToken(tok) ?: return null
        return n.takeIf { it in 1..31 }
    }

    private val monthSuffixes = listOf(
        "ನಲ್ಲಿ", "ರಲ್ಲಿ", "ರಂದು", "ಗೆ", "ಕ್ಕೆ", "ದ", "ನ",
        "లో", "న", "ରେ", "இல்",
    ).map(Text::normalize)

    private fun stripTrailingVirama(s: String): String =
        s.trimEnd('\u094D', '\u0B4D', '\u0C4D', '\u0CCD', '\u0BCD')

    private fun monthOf(tok: String): Int? {
        months[tok]?.let { return it }
        for (suf in monthSuffixes) {
            if (tok.length > suf.length && tok.endsWith(suf)) {
                val stem = stripTrailingVirama(tok.dropLast(suf.length))
                months[stem]?.let { return it }
            }
        }
        return null
    }

    private fun weekdayOf(tok: String): DayOfWeek? =
        weekdays[tok]
            ?: weekdays[tok.removeSuffix("ରେ")]
            ?: weekdays[tok.removeSuffix("న")]
            ?: weekdays[tok.removeSuffix("నాడు")]
            ?: weekdays[tok.removeSuffix("ರಂದು")]

    private val ordinalSuffixes = listOf(
        "ರಂದು", "ನೆಯ", "ನೇಯ", "ಕ್ಕೆ", "ನೇ", "ನೆ", "ರ",
        "ஆவது", "ஆம்", "ம்",
        "st", "nd", "rd", "th",
        "वां", "वीं", "वें", "वा", "वी",
        "ତମ", "ରେ",
        "వ", "న",
    ).map(Text::normalize)

    private fun parseNumberToken(tok: String): Int? {
        tok.toIntOrNull()?.let { return it }
        // Strip English or Indic ordinal/case suffixes ("5th", "5వ", "5న", "5ನೇ", "4ರಂದು", "ನಾಲ್ಕನೇ", "5ஆம்", "5ம்", "5वां")
        for (suf in ordinalSuffixes) {
            if (tok.length > suf.length && tok.endsWith(suf)) {
                val stem = tok.dropLast(suf.length)
                stem.toIntOrNull()?.let { return it }
                for (candidate in listOf(stem, stem + "ು", stem + "ు")) {
                    val parsedStem = NumberWords.parse(listOf(candidate)).singleOrNull() as? NumberWords.Num
                    if (parsedStem != null && parsedStem.value == parsedStem.value.toInt().toDouble() && parsedStem.value > 0) {
                        return parsedStem.value.toInt()
                    }
                }
            }
        }
        val parsed = NumberWords.parse(listOf(tok))
        val num = parsed.singleOrNull() as? NumberWords.Num ?: return null
        val iv = num.value.toInt()
        return if (num.value == iv.toDouble() && iv > 0) iv else null
    }

    private fun resolveOffset(day: Int, month: Int, explicitYear: Int?, today: LocalDate): Int? {
        if (month !in 1..12 || day !in 1..31) return null
        val candidate = if (explicitYear != null) {
            runCatching { LocalDate.of(explicitYear, month, day) }.getOrNull() ?: return null
        } else {
            val thisYear = runCatching { LocalDate.of(today.year, month, day) }.getOrNull()
            if (thisYear != null && !thisYear.isAfter(today)) {
                thisYear
            } else {
                // Date is later in the calendar year than today (e.g. saying "28 December" on Jan 2): use last year.
                runCatching { LocalDate.of(today.year - 1, month, day) }.getOrNull() ?: return null
            }
        }
        val diff = ChronoUnit.DAYS.between(today, candidate).toInt()
        return if (diff in -365..0) diff else null
    }

    private fun resolveDayOfMonthOffset(day: Int, today: LocalDate): Int? {
        if (day !in 1..31) return null
        val thisMonth = if (day <= today.dayOfMonth) {
            runCatching { LocalDate.of(today.year, today.monthValue, day) }.getOrNull()
        } else null
        val date = thisMonth ?: run {
            val prev = today.minusMonths(1)
            runCatching { LocalDate.of(prev.year, prev.monthValue, day.coerceAtMost(prev.lengthOfMonth())) }.getOrNull()
        } ?: return null
        val diff = ChronoUnit.DAYS.between(today, date).toInt()
        return if (diff in -365..0) diff else null
    }
}
