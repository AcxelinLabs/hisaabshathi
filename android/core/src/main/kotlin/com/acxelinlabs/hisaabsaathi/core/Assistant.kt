package com.acxelinlabs.hisaabsaathi.core

/**
 * Where the worker can ask the app to go, by voice, from any screen. [ADD_ENTRY] and
 * [ADD_INCOME] go to Home and ask for the line; [TODAY] shows the totals and says today's.
 */
enum class Nav {
    HOME, ADD_ENTRY, ADD_INCOME, LEDGER, TODAY, SUMMARY, SETTINGS, PROFILE, PHOTO, TYPE,
    SWITCH_PERSON, ADD_PERSON, UNDO, UPDATE_APP, CHECK_UPDATE,
    DARK_MODE_ON, DARK_MODE_OFF, REMINDERS_ON, REMINDERS_OFF,
    SHARE_PDF, SHARE_SLIP, BACKUP, SEND_NOW,
    MUTE, UNMUTE, FACE_ENROLL, FACE_FORGET, SHARE_ON, SHARE_OFF,
    READ_RECENT, READ_PROFILE, APP_VERSION, ERASE_ALL_ASK,
}

/** What the app can do, for "how do I…?" questions. [go] is where "shall I open it?" leads. */
enum class Feature(val go: Nav?) {
    ADD_ENTRY(Nav.ADD_ENTRY), ADD_INCOME(Nav.ADD_INCOME), LEDGER(Nav.LEDGER), TODAY(Nav.TODAY), SUMMARY(Nav.SUMMARY),
    PHOTO(Nav.PHOTO), EDIT(Nav.LEDGER), DELETE(Nav.LEDGER), REPORT(Nav.SUMMARY), BACKUP(Nav.SETTINGS),
    LANGUAGE(Nav.SETTINGS), REMINDER(Nav.SETTINGS), MIN_WAGE(null), PERSONS(Nav.PROFILE), FACE(Nav.PROFILE), TYPE(Nav.TYPE),
}

/** What the app does with one utterance, before (or instead of) the ledger rules. */
sealed interface Reply {
    /** "Open the ledger": go there. */
    data class Go(val to: Nav) : Reply

    /** "Change the 30 rupee tea to 300", "it was 500 not 50": correct a saved line of the last 7 days, after reading it back. */
    data class Amend(val request: AmendRequest) : Reply

    /** "Change my language to Telugu": switch app language right away. */
    data class SetLanguage(val lang: Lang) : Reply

    /** "Change my name to Monish": update the active profile's name right away. */
    data class SetName(val name: String) : Reply

    /** "Change my state to Karnataka": update the active work state right away. */
    data class SetState(val state: String) : Reply

    /** "Show only my expenses" / "show my loans": open Ledger filtered to [type] (null = All). */
    data class FilterLedger(val type: EntryType?) : Reply

    /** "Change last entry to 600" / "make last entry yesterday": patch the latest saved entry. */
    data class EditLastEntry(val patchText: String) : Reply

    /** "Delete my tea expense" / "delete the 500 entry": find matching entry & confirm deletion. */
    data class DeleteMatching(val queryText: String) : Reply

    /** "How do I add income?": how, then "shall I open it?". */
    data class Explain(val feature: Feature) : Reply

    /** Asked for something the app does not have: say so politely and offer the four main actions. */
    data object NotAvailable : Reply

    /** Not understood at all: say so politely and offer the four main actions. */
    data object NotUnderstood : Reply

    /** An entry, a ledger question or small talk, as before. */
    data class Ledger(val understood: Understood) : Reply
}

/**
 * Word lists for commands and "how do I" questions, in Hindi (Devanagari and Latin letters),
 * Odia, Telugu, Kannada, Tamil and English. Indian-script words match as stems (any ending, but
 * from the start of a word, so "कुल" is not found inside "चुटकुला"); Latin words match whole, so
 * "hi" is never found inside "this". Kept apart from the ledger's
 * own word lists so nothing here can change how an amount is read.
 */
internal class Phrases(vararg words: String) {
    /** Latin words match whole words; Indian-script ones as word starts (inflections), unless written with a trailing "=". */
    private val list = words.flatMap { it.split('|') }.map { it.trim() }.filter { it.isNotEmpty() && it != "=" }
        .map { w -> if (w.endsWith('=')) Text.normalize(w.dropLast(1)) to true else Text.normalize(w) to false }
    private val singleWords: Set<String> = list.map { it.first }.filter { ' ' !in it && it.codePointCount(0, it.length) >= 5 }.toSet()

    fun hit(joined: String): Boolean = list.any { (p, whole) ->
        if (whole || p.all { it.code < 128 }) " $p " in joined else " $p" in joined
    }

    /** ASR-resilient match: exact phrase match OR 1-edit fuzzy match on tokens >= 5 chars ("setings", "ladger", "summery"). */
    fun hitFuzzy(joined: String, tokens: List<String>): Boolean =
        hit(joined) || (singleWords.isNotEmpty() && tokens.any { t ->
            t.codePointCount(0, t.length) >= 5 && Fuzzy.matches(t, singleWords)
        })
}

object Navigate {
    /** "open", "show", "go to", "take me to": a screen is wanted. Not "tell" (that is answered aloud). */
    private val openVerb = Phrases(
        "खोल|दिखा|दिखाइ|ले चल|चलो|चलिए|जाओ|जाइए|जाना|देखना|देखनी|देखूं|देखूँ|देखें|देखो|khol|kholo|dikhao|dikha|chalo|jao|dekhna|dekho",
        "open|show|go to|go|take me|view|display|see",
        "ଖୋଲ|ଦେଖା|ଯାଅ|ଚାଲ|ଦେଖିବ|ନେଇଚାଲ",
        "తెరు|తెరువ|తెరవ|చూపి|చూపు|వెళ్ళ|వెళ్ల|చూడాల|చూస్త",
        "ತೆರೆ|ತೋರಿಸ|ಹೋಗ|ನೋಡಬೇಕ|ನೋಡ್ತೀ",
        "திற|காட்டு|காட்டுங்க|காமி|போ=|போங்க|பாக்கணும்|பார்க்கணும்|பாக்கணு",
    )

    /** "add", "write", "note down": a new line is wanted. */
    private val addVerb = Phrases(
        "जोड़|जोड|लिख|दर्ज|डाल|नोट|jod|jodo|likh|likho|darj|daal",
        "add|write|note|record|enter|put",
        "ଯୋଡ|ଲେଖ|ଦର୍ଜ|ଲେଖିବ",
        "చేర్చ|రాయ|రాస్త|నమోదు|యాడ్",
        "ಸೇರಿಸ|ಬರೆ|ಬರೀ|ದಾಖಲ|ಆಡ್",
        "சேர்|எழுது|பதிவு|ஆட்|போடு",
    )

    private val newWord = Phrases("नया|नई|नए|naya|nayi|new|ନୂଆ|ନୂତନ|కొత్త|ಹೊಸ|புது|புதிய")

    private val entryWord = Phrases(
        "हिसाब|एंट्री|काम|खर्च|खर्चा|hisaab|hisab|entry|kaam|kharcha",
        "entry|entries|line|record|work|expense|spending",
        "ହିସାବ|ଏଣ୍ଟ୍ରି|କାମ|ଖର୍ଚ୍ଚ",
        "లెక్క|ఎంట్రీ|పని|ఖర్చు",
        "ಲೆಕ್ಕ|ಎಂಟ್ರಿ|ಕೆಲಸ|ಖರ್ಚು",
        "கணக்கு|என்ட்ரி|வேலை|செலவு",
    )

    private val incomeWord = Phrases(
        "इनकम|कमाई|आमदनी|आय=|income|kamai|kamaai|aamdani|earning|earnings|salary|wage income",
        "ଆୟ|ରୋଜଗାର|ଇନକମ",
        "ఆదాయం|ఆదాయ|సంపాదన|ఇన్కమ్|ఇన్‌కమ్",
        "ಆದಾಯ|ಸಂಪಾದನೆ|ಇನ್ಕಮ್|ಇನ್‌ಕಮ್",
        "வருமானம்|வருமான|சம்பாத்திய|இன்கம்",
    )

    /** The ledger screen (the list of lines), not the totals. */
    private val ledgerWord = Phrases(
        "खाता|खाताबही|लेजर|बही|सारी एंट्री|एंट्रियां|एंट्रियाँ|लिस्ट|khata|ledger|bahi",
        "ledger|entries|records|list|account book|history|passbook",
        "ଖାତା|ଲେଜର|ତାଲିକା",
        "ఖాతా|లెడ్జర్|పద్దు|జాబితా",
        "ಖಾತೆ|ಲೆಡ್ಜರ್|ಪಟ್ಟಿ",
        "லெட்ஜர்|கணக்கு புத்தக|பதிவுகள்|பட்டியல்",
    )

    private val summaryWord = Phrases(
        "कुल हिसाब|टोटल|सारांश|समरी|सम्मरी|summary|total|totals|hisaab page|hisab page|hisaab tab|hisab tab|hisaab screen|report page|totals page",
        "ମୋଟ ହିସାବ|ସାରାଂଶ|ସମ୍ମରି|ଟୋଟାଲ",
        "మొత్తం లెక్క|సారాంశం|సమ్మరీ|టోటల్|హిసాబ్",
        "ಒಟ್ಟು ಲೆಕ್ಕ|ಸಾರಾಂಶ|ಸಮ್ಮರಿ|ಟೋಟಲ್|ಹಿಸಾಬ್",
        "மொத்த கணக்கு|சுருக்கம்|சம்மரி|டோட்டல்|ஹிசாப்",
    )

    private val todayWord = Phrases("आज|aaj|today|today's|todays|ଆଜି|ఈరోజు|ఈ రోజు|ఇవాళ|ఇవ్వాళ|ಇವತ್ತು|ಇಂದು|ಇವತ್ತಿನ|இன்னைக்கு|இன்று|இன்றைய")

    private val hisaabWord = Phrases("हिसाब|hisaab|hisab|ହିସାବ|లెక్క|ಲೆಕ್ಕ|கணக்கு")

    private val settingsWord = Phrases("सेटिंग|सेटिंग्स|setting|settings|preferences|options|ସେଟିଂ|ସେଟିଙ୍ଗ|సెట్టింగ్|సెట్టింగ్స్|ಸೆಟ್ಟಿಂಗ್|செட்டிங்|செட்டிங்ஸ்")

    private val profileWord = Phrases(
        "प्रोफाइल|प्रोफ़ाइल|मेरी जानकारी|मेरा विवरण|profile|my details|my account|my profile",
        "ପ୍ରୋଫାଇଲ|ମୋ ବିବରଣୀ",
        "ప్రొఫైల్|నా వివరాలు",
        "ಪ್ರೊಫೈಲ್|ನನ್ನ ವಿವರ",
        "ப்ரொஃபைல்|புரொபைல்|ப்ரொபைல்|என் விவரம்|என்னோட விவரம்",
    )

    private val homeWord = Phrases(
        "होम|मुख्य पेज|पहला पेज|शुरू का पेज|बातचीत|home|home page|main page|start page|talk page|talk screen|talk tab|open talk|go to talk|show talk|baatchit|batchit",
        "ହୋମ|ମୂଳ ପୃଷ୍ଠା|କଥାବାର୍ତ୍ତା",
        "హోమ్|హోం|మొదటి పేజీ",
        "ಹೋಮ್|ಮುಖ್ಯ ಪುಟ",
        "ஹோம்|முதல் பக்கம்|முகப்பு",
    )

    private val photoWord = Phrases("फोटो|फ़ोटो|तस्वीर|कैमरा|गैलरी|photo|picture|scan|bill|camera|gallery|receipt|ଫଟୋ|କ୍ୟାମେରା|ఫోటో|కెమెరా|ಫೋಟೋ|ಫೋಟೊ|ಕ್ಯಾಮೆರಾ|போட்டோ|ஃபோட்டோ|கேமரா")
    private val photoVerb = Phrases(
        "खींच|ले लो|लेना|लो|खिंच|अपलोड|lo|khicho|kheencho",
        "take|click|scan|capture|upload",
        "ଉଠା|ନିଅ|ନେବ",
        "తీయ|తీస్త|తీసు",
        "ತೆಗೆ|ಕ್ಲಿಕ್",
        "எடு|புடி|பிடி|க்ளிக்",
    )

    private val typeWord = Phrases(
        "टाइप|लिखकर|लिख कर|कीबोर्ड|type|typing|keyboard",
        "ଟାଇପ|ଲେଖିକି",
        "టైప్|రాసి",
        "ಟೈಪ್|ಬರೆದು",
        "டைப்|எழுதி",
    )

    private val personWord = Phrases(
        "व्यक्ति|आदमी|यूजर|यूज़र|सदस्य|person|user|member|aadmi|vyakti",
        "ବ୍ୟକ୍ତି|ୟୁଜର|ଲୋକ",
        "వ్యక్తి|యూజర్|మనిషి|సభ్యు",
        "ವ್ಯಕ್ತಿ|ಯೂಸರ್|ಸದಸ್ಯ",
        "நபர்|யூசர்|ஆள்|உறுப்பினர்",
    )
    /** "Tell me": the worker wants the answer said aloud, not a screen opened. */
    private val tellVerb = Phrases(
        "बताओ|बताइए|बताइये|बता दो|बता दे|batao|bata do|bataiye|tell|say",
        "କୁହ|କହିବ|କୁହନ୍ତୁ",
        "చెప్పు|చెప్పండి",
        "ಹೇಳು|ಹೇಳಿ",
        "சொல்லு|சொல்லுங்க|சொல்லுங்கள்",
    )
    private val changeVerb = Phrases(
        "बदल|badal|badlo|change|switch",
        "ବଦଳ|ବଦଳା",
        "మార్చ|మారు|మార్చు",
        "ಬದಲ|ಬದಲಾಯಿಸ",
        "மாத்த|மாற்ற|மாறு",
    )

    private val undoPhrase = Phrases(
        "अंडू|अनडू|पिछली एंट्री हटा|पिछला हिसाब हटा|आखिरी एंट्री हटा|गलत एंट्री हटा|गलत हो गया हटा|आखिरी हटा|पिछला हटा",
        "undo|delete last|remove last|cancel last|erase last|pichli entry hata|pichla hisaab hata",
        "ଅଣ୍ଡୁ|ଶେଷ ଏଣ୍ଟ୍ରି ହଟା|ପୂର୍ବ ଏଣ୍ଟ୍ରି ହଟା|ଭୁଲ ଏଣ୍ଟ୍ରି ହଟା|ଶେଷ ହିସାବ ହଟା",
        "అండూ|చివరి ఎంట్రీ తొలగ|చివరి లెక్క తొలగ|తప్పు ఎంట్రీ తొలగ",
        "ಅಂಡೂ|ಕೊನೆಯ ಎಂಟ್ರಿ ಅಳಿಸ|ಕೊನೆಯ ಲೆಕ್ಕ ಅಳಿಸ|ತಪ್ಪು ಎಂಟ್ರಿ ಅಳಿಸ",
        "அன்டூ|கடைசி என்ட்ரி நீக்க|கடைசி கணக்கு நீக்க|தவறான என்ட்ரி நீக்க",
    )

    private val updatePhrase = Phrases(
        "ऐप अपडेट|एप अपडेट|अपडेट करो|अपडेट करें|अपडेट कर|नया वर्जन|नया वर्ज़न|हिसाब साथी अपडेट|update karo|app update",
        "update app|update the app|app update|update hisaab|update hisaabsaathi|download update|download the update|download new version|upgrade app|upgrade the app",
        "ଆପ୍ ଅପଡେଟ୍|ଆପ୍ ଅପଡେଟ|ଅପଡେଟ୍ କର|ନୂଆ ଭର୍ସନ୍",
        "యాప్ అప్‌డేట్|యాప్ అప్డేట్|అప్‌డేట్ చేయి|అప్డేట్ చేయి|అప్డేట్ చేయండి|కొత్త వెర్షన్",
        "ಆ್ಯಪ್ ಅಪ್‌ಡೇಟ್|ಆ್ಯಪ್ ಅಪ್ಡೇಟ್|ಅಪ್‌ಡೇಟ್ ಮಾಡಿ|ಅಪ್ಡೇಟ್ ಮಾಡಿ|ಹೊಸ ವರ್ಷನ್",
        "ஆப் அப்டேட்|அப்டேட் பண்ணு|அப்டேட் செய்|புதிய வெர்ஷன்",
    )

    private val checkUpdatePhrase = Phrases(
        "नया अपडेट|अपडेट आया|अपडेट है क्या|अपडेट चेक|naya update|update aaya|update hai kya",
        "new update|any update|update available|check update|check for update|check for updates|is there an update|latest version",
        "ନୂଆ ଅପଡେଟ୍|ନୂଆ ଅପଡେଟ|ଅପଡେଟ୍ ଅଛି|ଅପଡେଟ ଅଛି",
        "కొత్త అప్‌డేట్|కొత్త అప్డేట్|అప్‌డేట్ ఉందా|అప్డేట్ ఉందా|అప్డేట్ వచ్చిందా",
        "ಹೊಸ ಅಪ್‌ಡೇಟ್|ಹೊಸ ಅಪ್ಡೇಟ್|ಅಪ್‌ಡೇಟ್ ಇದೆಯಾ|ಅಪ್ಡೇಟ್ ಇದೆಯಾ|ಅಪ್ಡೇಟ್ ಬಂದಿದೆಯಾ",
        "புதிய அப்டேட்|புது அப்டேட்|அப்டேட் இருக்கா|அப்டேட் வந்துச்சா",
    )

    private val darkModeWord = Phrases(
        "डार्क मोड|काला थीम|dark mode|dark theme|night mode|ഡാർക്ക്|ଡାର୍କ ମୋଡ୍|ଡାର୍କ ମୋଡ|డార్క్ మోడ్|ಡಾರ್ಕ್ ಮೋಡ್|டார்க் மோட்",
    )
    private val lightModeWord = Phrases(
        "लाइट मोड|सफेद थीम|light mode|light theme|day mode|ଲାଇଟ୍ ମୋଡ୍|ଲାଇଟ ମୋଡ|లైట్ మోడ్|ಲೈಟ್ ಮೋಡ್|லைட் மோட்",
    )
    private val turnOnWord = Phrases(
        "चालू|ऑन|लगाओ|लगा दो|शुरू|on|enable|turn on|switch on|activate|start|ଅନ୍|ଚାଲୁ|ఆన్|చేయి|ಆನ್|ಚಾಲು|ஆன்|போடு",
    )
    private val turnOffWord = Phrases(
        "बंद|ऑफ|हटाओ|रोको|off|disable|turn off|switch off|stop|mute|ବନ୍ଦ|ଅଫ୍|ఆఫ్|ఆపు|ಬಂದ್|ಆಫ್|ஆஃப்|நிறுத்து|பந்த்",
    )
    private val reminderWord = Phrases(
        "रिमाइंडर|याद दिला|अलार्म|reminder|reminders|alarm|ରିମାଇଣ୍ଡର|రిమైండర్|ರಿಮೈಂಡರ್|ரிமைண்டர்",
    )
    private val pdfWord = Phrases(
        "पीडीएफ|रिपोर्ट|pdf|report|ପିଡିଏଫ୍|ପିଡିଏଫ|పిడిఎఫ్|ಪಿಡಿಎಫ್|பிடிஎஃப்",
    )
    private val slipWord = Phrases(
        "पर्ची|स्लिप|slip|receipt|ସ୍ଲିପ୍|ସ୍ଲିପ|స్లిప్|ಸ್ಲಿಪ್|ஸ்லிப்",
    )
    private val shareActionVerb = Phrases(
        "भेजो|भेज|शेयर|डाउनलोड|बनाओ|निकालो|share|send|export|download|generate|make|create|ପଠା|ସେୟାର|పంపు|షేర్|ಕಳುಹಿಸ|ಶೇರ್|அனுப்பு|ஷேர்",
    )
    private val backupWord = Phrases(
        "बैकअप|कॉपी सेव|backup|back up|save a copy|save copy|ବ୍ୟାକଅପ|బ్యాకప్|ಬ್ಯಾಕಪ್|பேக்கப்",
    )
    private val sendNowPhrase = Phrases(
        "अभी भेजो|रिकॉर्डिंग भेजो|send now|upload now|upload recordings|sync recordings|ଏବେ ପଠାଅ|ఇప్పుడే పంపు|ಈಗ ಕಳುಹಿಸಿ|இப்போது அனுப்பு",
    )
    private val langCue = Phrases(
        "भाषा|बोली|बदल|बोलो|कर दो|करो|में करो|language|change|switch|set|speak|talk|use|convert|translate|ଭାଷା|ବଦଳ|କର|భాష|మార్చ|మాట్లాడ|ಭಾಷೆ|ಬದಲ|ಮಾತನಾಡ|மொழி|மாத்த|மாற்ற|பேசு",
    )

    /**
     * Detects a direct voice request to switch the app's language ("I want to change my language
     * to Telugu", "switch to Hindi", "తెలుగులోకి మార్చు", "தமிழ் மாத்து"). Returns null when an
     * amount was spoken or no explicit language name is present.
     */
    fun detectLanguage(utterance: String): Lang? {
        val tokens = Text.tokens(utterance)
        if (tokens.isEmpty() || tokens.any { t -> t.any(Char::isDigit) } || NumberWords.numbersIn(utterance).isNotEmpty()) return null
        val target = LanguageChoice.parseNameOnly(utterance) ?: return null
        val j = " " + tokens.joinToString(" ") + " "
        if (langCue.hit(j) || tokens.size <= 2) return target
        return null
    }

    /** Detects a live update-availability check ("is a new update available?", "नया अपडेट आया है क्या?"). */
    fun detectCheckUpdate(utterance: String): Boolean {
        val tokens = Text.tokens(utterance)
        if (tokens.isEmpty() || tokens.size > 10 || tokens.any { t -> t.any(Char::isDigit) } || NumberWords.numbersIn(utterance).isNotEmpty()) return false
        val j = " " + tokens.joinToString(" ") + " "
        return checkUpdatePhrase.hit(j)
    }

    private val pageWord = Phrases("page|screen|tab|menu|section|पेज|स्क्रीन|पन्ना|ପୃଷ୍ଠା|పేజీ|ಪುಟ|பக்கம்")
    private val mutePhrase = Phrases(
        "म्यूट|चुप|बोलना बंद|आवाज़ बंद|आवाज बंद|mute|be quiet|quiet|stop talking|stop speaking|silence|shutup|shut up|chup|awaaz band|aawaz band",
        "ମ୍ୟୁଟ୍|ଚୁପ୍|ସ୍ୱର ବନ୍ଦ",
        "మ్యూట్|మాట్లాడటం ఆపు|సైలెంట్",
        "ಮ್ಯೂಟ್|ಮಾತನಾಡಬೇಡ|ಸೈಲೆಂಟ್",
        "மியூட்|பேசாத|அமைதி",
    )
    private val unmutePhrase = Phrases(
        "अनम्यूट|आवाज़ चालू|आवाज चालू|बोलो|unmute|turn on sound|turn on speaker|speak again|awaaz chalu",
        "ଅନମ୍ୟୁଟ୍|ସ୍ୱର ଚାଲୁ",
        "అన్‌మ్యూట్|స్పీకర్ ఆన్",
        "ಅನ್‌ಮ್ಯೂಟ್|ಸ್ಪೀಕರ್ ಆನ್",
        "அன்மியூட்|ஸ்பீக்கர் ஆன்",
    )
    private val faceWord = Phrases("चेहरा|चेहरे|फेस|face|face lock|ମୁହଁ|ముఖం|ಮುಖ|முகம்")
    private val shareVoiceWord = Phrases("आवाज़ भेज|रिकॉर्डिंग भेज|voice sharing|help improve|improve app|share voice|share recordings")
    private val versionPhrase = Phrases("version|ver|वर्ज़न|वर्जन|ଭର୍ସନ୍|వెర్షన్|ವರ್ಷನ್|வெர்ஷன்")
    private val recentPhrase = Phrases(
        "पिछली एंट्री पढ़|आज की एंट्री पढ़|मेरी एंट्री पढ़|हाल की एंट्री|read my entries|read last entries|read recent|recent entries|last entries|tell me my recent|tell me my last|show recent entries|what did i enter|what did i record",
        "ଶେଷ ଏଣ୍ଟ୍ରି ପଢ଼|ଆଜିର ଏଣ୍ଟ୍ରି",
        "చివరి ఎంట్రీలు చదువు|ఈరోజు ఎంట్రీలు",
        "ಕೊನೆಯ ಎಂಟ್ರಿ ಓದು|ಇವತ್ತಿನ ಎಂಟ್ರಿ",
        "கடைசி பதிவு படி|இன்றைய பதிவுகள்",
    )
    private val readProfilePhrase = Phrases(
        "मेरा नाम क्या|मेरा राज्य क्या|मेरी जानकारी बता|what is my name|who am i|what is my state|what is my language|tell me my profile|read my profile",
        "ମୋ ନାମ କଣ|ମୋ ରାଜ୍ୟ କଣ",
        "నా పేరు ఏమిటి|నా రాష్ట్రం ఏమిటి",
        "ನನ್ನ ಹೆಸರು ಏನು|ನನ್ನ ರಾಜ್ಯ ಏನು",
        "என் பெயர் என்ன|என் மாநிலம் என்ன",
    )
    private val eraseAllPhrase = Phrases(
        "सारा हिसाब मिटा|सब कुछ मिटा|सभी एंट्री हटा|सारा डेटा हटा|erase all|delete all entries|delete all records|delete everything|clear all entries|clear my ledger|reset ledger",
        "ସବୁ ହିସାବ ହଟା|ସବୁ ଏଣ୍ଟ୍ରି ଡିଲିଟ",
        "అన్ని ఎంట్రీలు తొలగ|అంతా తుడిచ|ఖాతా మొత్తం తొలగ",
        "ಎಲ್ಲಾ ಎಂಟ್ರಿ ಅಳಿಸ|ಎಲ್ಲವನ್ನೂ ಅಳಿಸ",
        "எல்லா பதிவையும் அழி|எல்லா கணக்கையும் அழி",
    )
    private val deleteVerb = Phrases("हटा|मिटा|डिलीट|delete|remove|erase|ହଟା|ଡିଲିଟ|తొలగ|డిలీట్|ಅಳಿಸ|ಡಿಲೀಟ್|அழி|நீக்க|டெலீட்")
    private val editLastCue = Phrases(
        "पिछली एंट्री|पिछला हिसाब|आखिरी एंट्री|लास्ट एंट्री|last entry|last record|previous entry|that entry|pichli entry|aakhiri entry",
        "ଶେଷ ଏଣ୍ଟ୍ରି|ପୂର୍ବ ଏଣ୍ଟ୍ରି",
        "చివరి ఎంట్రీ|లాస్ట్ ఎంట్రీ",
        "ಕೊನೆಯ ಎಂಟ್ರಿ|ಲಾಸ್ಟ್ ಎಂಟ್ರಿ",
        "கடைசி என்ட்ரி|கடைசி பதிவு",
    )
    private val editVerb = Phrases("बदल|अपडेट|सही कर|ठीक कर|कर दो|करें|change|edit|update|fix|make|set|badal|badlo|ବଦଳ|మార్చ|ఎడిట్|ಬದಲ|ಎಡಿಟ್|மாத்த|மாற்ற|எடிட்")
    private val stateWord = Phrases("राज्य|स्टेट|state|work state|ରାଜ୍ୟ|రాష్ట్రం|రాష్ట్రాన్ని|ರಾಜ್ಯ|மாநிலம்")

    /**
     * Detects voice commands that intentionally contain a number or entry reference:
     * - "change last entry to 600" / "make last entry yesterday" -> [Reply.EditLastEntry]
     * - "delete the 500 entry" / "delete my tea expense" -> [Reply.DeleteMatching]
     */
    fun detectEditOrDelete(utterance: String): Reply? {
        val tokens = Text.tokens(utterance)
        if (tokens.isEmpty() || tokens.size > 14) return null
        val j = " " + tokens.joinToString(" ") + " "
        // Never hijack "how do I edit/delete..." questions
        if (Phrases("कैसे|kaise|how do|how can|how to|କିପରି|ఎలా|ಹೇಗೆ|எப்படி").hit(j)) return null
        if (eraseAllPhrase.hit(j)) return Reply.Go(Nav.ERASE_ALL_ASK)
        if ((undoPhrase.hit(j) || (deleteVerb.hit(j) && editLastCue.hit(j))) && tokens.size <= 7) return Reply.Go(Nav.UNDO)
        // Edit last entry ("change last entry to 600", "make the last entry advance", "पिछली एंट्री 600 कर दो")
        if (editLastCue.hit(j) && editVerb.hit(j) && !deleteVerb.hit(j)) {
            return Reply.EditLastEntry(utterance)
        }
        // Delete a specific entry ("delete my tea expense", "delete the 500 entry", "चाय की एंट्री हटाओ")
        if (deleteVerb.hit(j) && (entryWord.hit(j) || Phrases("tea|chai|food|auto|bus|lunch|breakfast|dinner|advance|loan|wage|income|चाय|खाना|सब्जी|ऑटो|एडवांस|उधार|టీ|ఆటో|అప్పు|అడ్వాన్స్|ଚା|ଅଟୋ|ಟೀ|டீ").hit(j) || NumberWords.numbersIn(utterance).isNotEmpty())) {
            if (!editLastCue.hit(j)) return Reply.DeleteMatching(utterance)
        }
        return null
    }

    /** Detects "change my name to Monish" / "set my name to Ramesh" / "मेरा नाम मोनीष कर दो". */
    fun detectSetName(utterance: String): String? {
        val tokens = Text.tokens(utterance)
        if (tokens.isEmpty() || tokens.size > 10 || tokens.any { it.any(Char::isDigit) }) return null
        val j = " " + tokens.joinToString(" ") + " "
        if (readProfilePhrase.hit(j) || Phrases("कैसे|kaise|how|what|क्या|कण|ఏమిటి|ಏನು|என்ன").hit(j)) return null
        val patterns = listOf(
            Regex("""(?:change|set|update|rename)\s+(?:my\s+)?name\s+(?:to|as)\s+([\p{L}][\p{L}\p{M} .]{1,28})$""", RegexOption.IGNORE_CASE),
            Regex("""(?:my\s+name\s+is)\s+([\p{L}][\p{L}\p{M} .]{1,28})$""", RegexOption.IGNORE_CASE),
            Regex("""मेरा\s+नाम\s+(.{2,30}?)\s+(?:कर|रख|बदल|लिख|सेट)"""),
            Regex("""నా\s+పేరు\s+(.{2,30}?)\s+(?:పెట్ట|మార్చ|చేయ)"""),
            Regex("""ନୂଆ\s+ନାମ\s+(.{2,30}?)\s+(?:ରଖ|କର)|ମୋ\s+ନାମ\s+(.{2,30}?)\s+(?:ରଖ|କର|ବଦଳ)"""),
            Regex("""ನನ್ನ\s+ಹೆಸರು\s+(.{2,30}?)\s+(?:ಇಡು|ಬದಲ|ಮಾಡ)"""),
            Regex("""என்\s+பெயர்\s+(.{2,30}?)\s+(?:வை|மாத்த|மாற்ற)"""),
        )
        for (p in patterns) {
            val m = p.find(utterance.trim()) ?: continue
            val raw = (1 until m.groupValues.size).firstNotNullOfOrNull { idx -> m.groupValues[idx].trim().takeIf { it.isNotEmpty() } } ?: continue
            val clean = raw.trim('.', ',', '?', '!').trim()
            if (clean.length in 2..30) return clean
        }
        return null
    }

    /** Detects "change my state to Karnataka" / "set work state to Telangana". */
    fun detectSetState(utterance: String): String? {
        val tokens = Text.tokens(utterance)
        if (tokens.isEmpty() || tokens.size > 10 || tokens.any { it.any(Char::isDigit) }) return null
        val j = " " + tokens.joinToString(" ") + " "
        if (Phrases("कैसे|kaise|how|what|minimum|न्यूनतम|కనీస|ಕನಿಷ್ಠ|குறைந்தபட்ச").hit(j)) return null
        if (!stateWord.hit(j) && !changeVerb.hit(j)) return null
        return PlaceNames.findState(utterance)
    }

    /** Detects "show my expenses" / "show only loans" / "show my advances" to open Ledger filtered. */
    fun detectLedgerFilter(utterance: String): EntryType? {
        val tokens = Text.tokens(utterance)
        if (tokens.isEmpty() || tokens.size > 8 || tokens.any { it.any(Char::isDigit) } || NumberWords.numbersIn(utterance).isNotEmpty()) return null
        val j = " " + tokens.joinToString(" ") + " "
        if (!openVerb.hit(j) || tellVerb.hit(j)) return null
        if (Phrases("कितना|कितनी|कितने|how much|how many|कैसे|how|କେତେ|ఎంత|ಎಷ್ಟು|எவ்வளவு").hit(j)) return null
        // Period-scoped questions ("show my expenses this week") should answer totals aloud unless explicitly asking for ledger/list/filter.
        if (RuleBasedExtractor.periodIn(utterance) != null && !ledgerWord.hitFuzzy(j, tokens) && !Phrases("only|filter|सिर्फ|केवल|మాత్రమే|ಮಾತ್ರ|மட்டும்").hit(j)) return null
        return when {
            Phrases("expense|expenses|spending|खर्च|खर्चे|ଖର୍ଚ୍ଚ|ఖర్చు|ఖర్చులు|ಖರ್ಚು|செலவு").hit(j) && !summaryWord.hit(j) -> EntryType.EXPENSE
            Phrases("advance|advances|एडवांस|ଆଡଭାନ୍ସ|అడ్వాన్స్|ಅಡ್ವಾನ್ಸ್|அட்வான்ஸ்").hit(j) -> EntryType.ADVANCE
            Phrases("loan|loans|udhar|उधार|कर्ज|ଋଣ|అప్పు|ಸಾಲ|கடன்").hit(j) -> EntryType.LOAN_TAKEN
            else -> null
        }
    }

    /**
     * A command to go somewhere, or null. Never when an amount was said ("add income 500" is a
     * line to confirm, not a command), and "tell me my account" stays a question answered aloud.
     */
    fun detect(utterance: String): Nav? {
        val tokens = Text.tokens(utterance)
        if (tokens.isEmpty() || tokens.any { t -> t.any(Char::isDigit) } || NumberWords.numbersIn(utterance).isNotEmpty()) return null
        val j = " " + tokens.joinToString(" ") + " "
        val short = tokens.size <= 4
        val open = openVerb.hit(j) || pageWord.hit(j)
        val add = addVerb.hit(j)
        // Universal controls: update check/download, mute/unmute, dark mode, reminders, face lock, voice sharing, recent/profile/version
        if (checkUpdatePhrase.hit(j) && tokens.size <= 10) return Nav.CHECK_UPDATE
        if (updatePhrase.hitFuzzy(j, tokens) && tokens.size <= 8) return Nav.UPDATE_APP
        if (mutePhrase.hit(j) && tokens.size <= 6) return Nav.MUTE
        if (unmutePhrase.hit(j) && tokens.size <= 6) return Nav.UNMUTE
        if (sendNowPhrase.hit(j) && tokens.size <= 6) return Nav.SEND_NOW
        if (eraseAllPhrase.hit(j) && tokens.size <= 8) return Nav.ERASE_ALL_ASK
        if (readProfilePhrase.hit(j) && tokens.size <= 8) return Nav.READ_PROFILE
        if (recentPhrase.hit(j) && tokens.size <= 8) return Nav.READ_RECENT
        if (versionPhrase.hit(j) && tokens.size <= 8 && !updatePhrase.hit(j)) return Nav.APP_VERSION
        if (darkModeWord.hit(j) && tokens.size <= 8) return if (turnOffWord.hit(j)) Nav.DARK_MODE_OFF else Nav.DARK_MODE_ON
        if (lightModeWord.hit(j) && tokens.size <= 8) return if (turnOffWord.hit(j)) Nav.DARK_MODE_ON else Nav.DARK_MODE_OFF
        if (reminderWord.hitFuzzy(j, tokens) && tokens.size <= 8) {
            if (turnOffWord.hit(j)) return Nav.REMINDERS_OFF
            if (turnOnWord.hit(j)) return Nav.REMINDERS_ON
        }
        if (shareVoiceWord.hit(j) && tokens.size <= 8) {
            if (turnOffWord.hit(j)) return Nav.SHARE_OFF
            if (turnOnWord.hit(j)) return Nav.SHARE_ON
        }
        if (faceWord.hit(j) && tokens.size <= 8) {
            if (deleteVerb.hit(j) || turnOffWord.hit(j) || Phrases("forget|भूल|हटा").hit(j)) return Nav.FACE_FORGET
            if (turnOnWord.hit(j) || add || open || Phrases("remember|set|setup|enroll|याद|लगा").hit(j)) return Nav.FACE_ENROLL
        }
        if (tellVerb.hit(j)) return null
        return when {
            // A short command only: inside a longer sentence these words describe something else.
            undoPhrase.hit(j) && tokens.size <= 6 -> Nav.UNDO
            pdfWord.hit(j) && shareActionVerb.hit(j) && tokens.size <= 9 -> Nav.SHARE_PDF
            slipWord.hit(j) && shareActionVerb.hit(j) && tokens.size <= 9 -> Nav.SHARE_SLIP
            backupWord.hitFuzzy(j, tokens) && (open || add || shareActionVerb.hit(j) || short || Phrases("ले|कर|take|make|do|save").hit(j)) && tokens.size <= 8 -> Nav.BACKUP
            personWord.hit(j) && (newWord.hit(j) || add) -> Nav.ADD_PERSON
            personWord.hit(j) && changeVerb.hit(j) -> Nav.SWITCH_PERSON
            settingsWord.hitFuzzy(j, tokens) && (open || short || tokens.size <= 6) -> Nav.SETTINGS
            profileWord.hitFuzzy(j, tokens) && (open || short || tokens.size <= 6) -> Nav.PROFILE
            photoWord.hit(j) && (photoVerb.hit(j) || add || open) -> Nav.PHOTO
            typeWord.hit(j) && (open || add || short || Phrases("करना|करूं|करूँ|karna|want|chahta|chahti").hit(j)) -> Nav.TYPE
            incomeWord.hit(j) && (add || newWord.hit(j)) -> Nav.ADD_INCOME
            entryWord.hit(j) && (add || newWord.hit(j)) && !ledgerWord.hitFuzzy(j, tokens) -> Nav.ADD_ENTRY
            todayWord.hit(j) && (summaryWord.hitFuzzy(j, tokens) || hisaabWord.hit(j)) && (open || short) -> Nav.TODAY
            (summaryWord.hitFuzzy(j, tokens) || (hisaabWord.hit(j) && open && !add && !newWord.hit(j))) && (open || short || tokens.size <= 6) -> Nav.SUMMARY
            ledgerWord.hitFuzzy(j, tokens) && (open || short || tokens.size <= 6) -> Nav.LEDGER
            homeWord.hit(j) && (open || short || tokens.size <= 6) -> Nav.HOME
            else -> null
        }
    }

    /**
     * The worker's answer to "would you like to add hisaab, add income, see your ledger, or hear
     * today's summary?": here a word alone is enough ("income", "khata", "aaj ka").
     */
    fun choice(utterance: String): Nav? {
        // The offer says "hear today's summary": "summary" alone means today's.
        detect(utterance)?.let { return if (it == Nav.SUMMARY) Nav.TODAY else it }
        val tokens = Text.tokens(utterance)
        if (tokens.isEmpty()) return null
        val j = " " + tokens.joinToString(" ") + " "
        return when {
            incomeWord.hit(j) -> Nav.ADD_INCOME
            todayWord.hit(j) || summaryWord.hit(j) -> Nav.TODAY
            ledgerWord.hit(j) -> Nav.LEDGER
            hisaabWord.hit(j) || entryWord.hit(j) || addVerb.hit(j) -> Nav.ADD_ENTRY
            else -> null
        }
    }
}

object Help {
    /** "How", "can I", "where is", "is there": the worker is asking about the app itself. */
    private val howTo = Phrases(
        "कैसे|कहाँ|कहां|क्या मैं|सकता|सकती|सकते|होता है|हो सकता|मिलेगा|है क्या|kaise|kahan|kya main|sakta|sakti|sakte|ho sakta",
        "how|can i|could i|is there|where|help me|possible|option|feature|able to|do you have",
        "କିପରି|କେମିତି|ପାରିବି|ପାରିବେ|ପାରିବ|କେଉଁଠି|ଅଛି କି",
        "ఎలా|గలనా|గలరా|చేయొచ్చా|ఎక్కడ|ఉందా|వీలవుతుందా",
        "ಹೇಗೆ|ಹೆಂಗೆ|ಬಹುದಾ|ಎಲ್ಲಿ|ಇದೆಯಾ|ಸಾಧ್ಯ|ಆಗುತ್ತಾ",
        "எப்படி|முடியுமா|எங்க|எங்கே|இருக்கா|இருக்குதா|ஆகுமா",
    )

    /** "How much", "how many": a question about the records, never about the app. */
    private val howMuch = Phrases(
        "कितना|कितनी|कितने|kitna|kitni|kitne|how much|how many",
        "କେତେ", "ఎంత|ఎన్ని", "ಎಷ್ಟು", "எவ்வளவு|எவ்ளோ|எத்தனை",
    )

    /** First match wins: the more particular features come before the general ones. */
    private val features: List<Pair<Feature, Phrases>> = listOf(
        Feature.FACE to Phrases("चेहरा|चेहरे|फेस|face|ମୁହଁ|ଚେହେରା|ముఖం|ముఖ|ಮುಖ|முகம்|முகத்த"),
        Feature.PERSONS to Phrases(
            "दूसरा व्यक्ति|दूसरे व्यक्ति|दूसरा आदमी|परिवार|घर वाले|नया व्यक्ति|व्यक्ति|यूजर|another person|other person|family|user|person|members",
            "ବ୍ୟକ୍ତି|ପରିବାର|ୟୁଜର", "వ్యక్తి|కుటుంబ|యూజర్", "ವ್ಯಕ್ತಿ|ಕುಟುಂಬ|ಯೂಸರ್", "நபர்|குடும்ப|யூசர்",
        ),
        Feature.LANGUAGE to Phrases("भाषा|बोली|language|ଭାଷା|భాష|ಭಾಷೆ|மொழி|பாஷை"),
        Feature.REMINDER to Phrases("याद दिला|रिमाइंडर|अलार्म|reminder|remind|alarm|notification|ମନେ ପକା|ରିମାଇଣ୍ଡର|గుర్తు చే|రిమైండర్|ನೆನಪಿಸ|ರಿಮೈಂಡರ್|நினைவூட்ட|ரிமைண்டர்"),
        Feature.BACKUP to Phrases("बैकअप|कॉपी|नया फोन|नए फोन|ट्रांसफर|backup|back up|copy|new phone|transfer|ବ୍ୟାକଅପ|ନୂଆ ଫୋନ|బ్యాకప్|కొత్త ఫోన్|ಬ್ಯಾಕಪ್|ಹೊಸ ಫೋನ್|பேக்கப்|புது போன்|புதிய போன்"),
        Feature.REPORT to Phrases(
            "रिपोर्ट|पीडीएफ|प्रिंट|ठेकेदार को|मालिक को|भेजना|भेजूं|भेजूँ|सबूत|report|pdf|print|send|share|proof|evidence",
            "ରିପୋର୍ଟ|ପଠା|ପ୍ରମାଣ", "రిపోర్ట్|పంప|రుజువు|సాక్ష్య", "ರಿಪೋರ್ಟ್|ಕಳುಹಿಸ|ಕಳಿಸ|ಸಾಕ್ಷ್ಯ|ಪುರಾವೆ", "ரிப்போர்ட்|அனுப்ப|ஆதாரம்",
        ),
        Feature.MIN_WAGE to Phrases("न्यूनतम|सरकारी रेट|सरकारी मजदूरी|minimum wage|minimum|ସର୍ବନିମ୍ନ|కనీస వేతన|కనీస|ಕನಿಷ್ಠ|குறைந்தபட்ச"),
        Feature.PHOTO to Phrases("फोटो|फ़ोटो|बिल=|बिलों|बिल्स|पर्ची|स्कैन|photo|bill|slip|scan|receipt|ଫଟୋ|ବିଲ=|ఫోటో|బిల్లు|ಫೋಟೋ|ಬಿಲ್|போட்டோ|பில்|ரசீது"),
        Feature.DELETE to Phrases("हटा|मिटा|डिलीट|delete|remove|erase|ହଟା|ଡିଲିଟ|తొలగ|డిలీట్|ಅಳಿಸ|ಡಿಲೀಟ್|அழி|நீக்க|டெலீட்"),
        Feature.EDIT to Phrases(
            "बदल|सुधार|गलत|ठीक कर|एडिट|edit|change|correct|mistake|wrong|fix",
            "ବଦଳ|ସୁଧାର|ଭୁଲ", "మార్చ|సరిచేయ|తప్పు|ఎడిట్", "ಬದಲ|ಸರಿಪಡಿಸ|ತಪ್ಪು|ಎಡಿಟ್", "மாத்த|மாற்ற|சரி பண்ண|தப்பு|தவறு|எடிட்",
        ),
        Feature.TYPE to Phrases("टाइप|लिखकर|कीबोर्ड|type|typing|keyboard|ଟାଇପ|టైప్|ಟೈಪ್|டைப்"),
        Feature.ADD_INCOME to Phrases(
            "इनकम|कमाई|आमदनी|मजदूरी मिली|पैसे मिले|income|earning|salary|wage",
            "ଆୟ|ରୋଜଗାର|ମଜୁରୀ", "ఆదాయ|సంపాదన|కూలీ డబ్బు", "ಆದಾಯ|ಸಂಪಾದನೆ|ಕೂಲಿ", "வருமான|சம்பாத்திய|கூலி",
        ),
        Feature.TODAY to Phrases("आज का|आज की|today|ଆଜିର|ఈరోజు|ఇవాళ|ಇವತ್ತಿನ|ಇಂದಿನ|இன்னைக்கு|இன்றைய"),
        Feature.SUMMARY to Phrases("कुल|टोटल|हफ्ते|महीने|summary|total|week|month|ମୋଟ|ସପ୍ତାହ|ମାସ|మొత్తం|వారం|నెల|ಒಟ್ಟು|ವಾರ|ತಿಂಗಳ|மொத்த|வாரம்|மாசம்|மாதம்"),
        Feature.LEDGER to Phrases("खाता|लेजर|पुरानी एंट्री|ledger|entries|records|history|old entries|ଖାତା|ఖాతా|పాత|ಖಾತೆ|ಹಳೆಯ|லெட்ஜர்|பழைய"),
        Feature.ADD_ENTRY to Phrases(
            "हिसाब|एंट्री|काम|खर्च|एडवांस|लिखूं|लिखूँ|जोड़ूं|जोड़ूँ|hisaab|entry|kaam|kharcha|advance|add|write|record|expense|work",
            "ହିସାବ|କାମ|ଖର୍ଚ୍ଚ|ଆଡଭାନ୍ସ", "లెక్క|పని|ఖర్చు|అడ్వాన్స్", "ಲೆಕ್ಕ|ಕೆಲಸ|ಖರ್ಚು|ಅಡ್ವಾನ್ಸ್", "கணக்கு|வேலை|செலவு|அட்வான்ஸ்",
        ),
    )

    /**
     * Things workers may ask for that the app does not do: paying, sending money, loans, jobs,
     * calls, weather, recharge. Named so the app can say plainly "this is not available".
     */
    private val elsewhere = Phrases(
        "यूपीआई|पेमेंट करो|पैसे भेज|पैसा भेज|पैसे ट्रांसफर|पैसा ट्रांसफर|बैंक ट्रांसफर|लोन चाहिए|कर्ज चाहिए|नौकरी|काम ढूंढ|काम दिला|रिचार्ज|मौसम|फोन लगा|कॉल कर|गाना|वीडियो|व्हाट्सएप",
        "upi|pay money|send money|transfer money|money transfer|bank transfer|apply loan|get a loan|loan apply|job|jobs|find work|recharge|weather|call|song|music|video|whatsapp|movie|news",
        "ୟୁପିଆଇ|ଟଙ୍କା ପଠା|ଚାକିରି|ରିଚାର୍ଜ|ପାଣିପାଗ|ଫୋନ କର|ଗୀତ",
        "యూపీఐ|డబ్బు పంప|ఉద్యోగ|రీఛార్జ్|వాతావరణ|ఫోన్ చేయ|కాల్ చేయ|పాట",
        "ಯುಪಿಐ|ಹಣ ಕಳುಹಿಸ|ದುಡ್ಡು ಕಳಿಸ|ಉದ್ಯೋಗ|ಕೆಲಸ ಹುಡುಕ|ರೀಚಾರ್ಜ್|ಹವಾಮಾನ|ಫೋನ್ ಮಾಡ|ಕಾಲ್ ಮಾಡ|ಹಾಡು",
        "யுபிஐ|பணம் அனுப்ப|காசு அனுப்ப|வேலை தேட|ரீசார்ஜ்|வானிலை|போன் பண்ண|கால் பண்ண|பாட்டு|பாடல்",
    )

    private fun joined(text: String): String? = Text.tokens(text).takeIf { it.isNotEmpty() }?.let { " " + it.joinToString(" ") + " " }

    /** Only "how": "where did my money go" or "can someone else see it" are not about using the app. */
    private val strongHow = Phrases(
        "कैसे|kaise|how do|how can|how to|how does|how will",
        "କିପରି", "ఎలా", "ಹೇಗೆ|ಹೆಂಗೆ", "எப்படி",
    )

    /** Features named by words that also fill ledger questions ("hisaab", "week", "khata"). */
    private val recordWords = setOf(Feature.ADD_ENTRY, Feature.TODAY, Feature.SUMMARY, Feature.LEDGER, Feature.MIN_WAGE)

    /**
     * "How do I…" about a feature the app has: the feature, else null. When the ledger rules
     * already understood the line ([ruled]), only a plain "how" about a feature that is not a
     * ledger word counts, so "where did my money go this week" is still answered from the records.
     */
    fun howTo(text: String, ruled: Boolean = false): Feature? {
        val j = joined(text) ?: return null
        if (!howTo.hit(j) || howMuch.hit(j) || elsewhere.hit(j)) return null
        if (ruled && !strongHow.hit(j)) return null
        val f = features.firstOrNull { (_, p) -> p.hit(j) }?.first ?: return null
        return if (ruled && f in recordWords) null else f
    }

    /** A feature named anywhere in [text] (used once the rules found nothing else in it). */
    fun feature(text: String): Feature? {
        val j = joined(text) ?: return null
        if (elsewhere.hit(j)) return null
        return features.firstOrNull { (_, p) -> p.hit(j) }?.first
    }

    /** Names something the app does not have (paying, jobs, weather…). */
    fun elsewhere(text: String): Boolean = joined(text)?.let { elsewhere.hit(it) } ?: false

    /** Asks whether the app can do something ("can I…", "how do I…", "is there…"). */
    fun asksAboutApp(text: String): Boolean = joined(text)?.let { howTo.hit(it) && !howMuch.hit(it) } ?: false
}

/**
 * The order in which the app makes sense of what the worker said: a command to go somewhere, a
 * "how do I" question about the app, then the ledger rules ([Understand]); what is left is a
 * feature named some other way, something the app does not have, or not understood. In each
 * last case the app offers its four main actions instead of leaving the worker stuck.
 */
object Assistant {
    fun of(text: String): Reply {
        // Edit/delete commands can legitimately contain numbers ("change last entry to 600", "delete 500 entry").
        Navigate.detectEditOrDelete(text)?.let { return it }
        val hasAmount = NumberWords.numbersIn(text).isNotEmpty()
        // Direct instant actions: language switch, name/state update, live update check, filtered ledger view.
        if (!hasAmount) {
            Navigate.detectLanguage(text)?.let { return Reply.SetLanguage(it) }
            Navigate.detectSetName(text)?.let { return Reply.SetName(it) }
            Navigate.detectSetState(text)?.let { return Reply.SetState(it) }
            if (Navigate.detectCheckUpdate(text)) return Reply.Go(Nav.CHECK_UPDATE)
            Navigate.detectLedgerFilter(text)?.let { return Reply.FilterLedger(it) }
        }
        // A correction of a saved line ("change the tea to 300", "it was 500 not 50") is read back and confirmed before anything changes.
        com.acxelinlabs.hisaabsaathi.core.Amend.detect(text)?.let { return Reply.Amend(it) }
        val u = Understand.of(text)
        val open = u is Understood.Unknown || (u is Understood.Talk && u.chat == Chat.HELP)
        // "How do I add income?" is explained first (then "shall I open it?"), not just done.
        if (!hasAmount) Help.howTo(text, ruled = !open)?.let { return Reply.Explain(it) }
        Navigate.detect(text)?.let { return Reply.Go(it) }
        if (!open) return Reply.Ledger(u)
        if (Help.elsewhere(text)) return Reply.NotAvailable
        Help.feature(text)?.let { if (u is Understood.Unknown || it != Feature.ADD_ENTRY) return Reply.Explain(it) }
        if (u is Understood.Talk) return Reply.Ledger(u)
        return if (Help.asksAboutApp(text)) Reply.NotAvailable else Reply.NotUnderstood
    }
}
