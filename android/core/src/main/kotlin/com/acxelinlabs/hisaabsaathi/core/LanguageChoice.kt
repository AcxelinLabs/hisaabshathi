package com.acxelinlabs.hisaabsaathi.core

/**
 * Understands a worker's spoken language choice on the first screen — either the language's name
 * (in its own script, Hindi, or English) or its button number (1 to 6, as digits or spoken words).
 */
object LanguageChoice {
    private val patterns: List<Pair<Lang, List<String>>> = listOf(
        Lang.HI to listOf("hindi", "हिन्दी", "हिंदी", "हिन्दि", "हिनदी", "হিন্দী", "ହିନ୍ଦୀ", "హిందీ", "ಹಿಂದಿ", "இந்தி", "1", "1st", "first", "one", "ek", "एक", "पहला", "पहिला", "ପ୍ରଥମ", "ఒకటి", "ಒಂದು", "ஒன்று"),
        Lang.OR to listOf("odia", "oriya", "odiya", "ओड़िया", "ओडिया", "उड़िया", "उडिया", "ଓଡ଼ିଆ", "ଓଡିଆ", "ఒడియా", "ಒಡಿಯಾ", "ஒடியா", "2", "2nd", "second", "two", "do", "दो", "दूसरा", "ଦୁଇ", "ଦ୍ୱିତୀୟ", "రెండు", "ಎರಡು", "இரண்டு"),
        Lang.TE to listOf("telugu", "telgu", "तेलुगु", "तेलुगू", "तेलगु", "ତେଲୁଗୁ", "తెలుగు", "ತೆಲುಗು", "தெலுங்கு", "3", "3rd", "third", "three", "teen", "तीन", "तीसरा", "ତିନି", "మూడు", "ಮೂರು", "மூன்று"),
        Lang.KN to listOf("kannada", "kanada", "कन्नड़", "कन्नड", "कन्नडा", "କନ୍ନଡ଼", "କନ୍ନଡ", "కన్నడ", "ಕನ್ನಡ", "கன்னடம்", "4", "4th", "fourth", "four", "char", "चार", "चौथा", "ଚାରି", "నాలుగు", "ನಾಲ್ಕು", "நான்கு"),
        Lang.TA to listOf("tamil", "तमिल", "तामिल", "ତାମିଲ", "తమిళం", "తమిళ", "ತಮಿಳು", "தமிழ்", "5", "5th", "fifth", "five", "panch", "paanch", "पांच", "पाँच", "पांचवा", "ପାଞ୍ଚ", "ఐదు", "ಐದು", "ஐந்து"),
        Lang.EN to listOf("english", "inglish", "angrezi", "angreji", "अंग्रेजी", "अंग्रेज़ी", "इंग्लिश", "ଇଂରାଜୀ", "ଇଂଲିଶ", "ఇంగ్లీష్", "ఆంగ్లం", "ಇಂಗ್ಲಿಷ್", "ಆಂಗ್ಲ", "ஆங்கிலம்", "இங்கிலீஷ்", "6", "6th", "sixth", "six", "chhe", "che", "छह", "छे", "छठा", "ଛଅ", "ఆరు", "ಆರು", "ஆறு"),
    )

    fun parse(text: String): Lang? {
        parseNameOnly(text)?.let { return it }
        val raw = text.trim().lowercase()
        if (raw.isEmpty()) return null
        val tokens = raw.split(Regex("[\\s,।.?!/\\-]+")).filter { it.isNotEmpty() }.toSet()
        for ((lang, words) in patterns) {
            if (words.any { w -> w in tokens }) return lang
        }
        return null
    }

    /** Matches ONLY explicit language names (never bare numbers like "1" or "two"). */
    fun parseNameOnly(text: String): Lang? {
        val raw = text.trim().lowercase()
        if (raw.isEmpty()) return null
        val tokens = raw.split(Regex("[\\s,।.?!/\\-]+")).filter { it.isNotEmpty() }.toSet()
        for ((lang, words) in patterns) {
            if (words.takeWhile { it.none(Char::isDigit) && it !in numberWords }.any { w -> w in tokens || raw.contains(w) }) {
                return lang
            }
        }
        return null
    }

    private val numberWords = setOf(
        "first", "one", "ek", "एक", "पहला", "पहिला", "ପ୍ରଥମ", "ఒకటి", "ಒಂದು", "ஒன்று",
        "second", "two", "do", "दो", "दूसरा", "ଦୁଇ", "ଦ୍ୱିତୀୟ", "రెండు", "ಎರಡು", "இரண்டு",
        "third", "three", "teen", "तीन", "तीसरा", "ତିନି", "మూడు", "ಮೂರು", "மூன்று",
        "fourth", "four", "char", "चार", "चौथा", "ଚାରି", "నాలుగు", "ನಾಲ್ಕು", "நான்கு",
        "fifth", "five", "panch", "paanch", "पांच", "पाँच", "पांचवा", "ପାଞ୍ଚ", "ఐదు", "ಐದು", "ஐந்து",
        "sixth", "six", "chhe", "che", "छह", "छे", "छठा", "ଛଅ", "ఆరు", "ಆರು", "ஆறு",
    )
}
