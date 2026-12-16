package com.acxelinlabs.hisaabsaathi.core

/**
 * Extracts an optional contractor, employer or work-site name from a spoken or typed line
 * ("Raju contractor gave 500 advance", "राजू ठेकेदार के यहाँ 8 घंटे काम किया", "Suresh mestri
 * paid 400", "site Whitefield 8 hours") and matches contractor names across scripts using
 * [NameSound] so a worker can later ask "How much does Raju owe me?" or "राजू का कितना बाकी है?".
 *
 * Strictly conservative: generic phrases like "मालिक ने नहीं दिया" or "the contractor owes me"
 * return "" so no stopword or verb ever becomes a fake name.
 */
object Contractors {
    private val roles: Set<String> = (
        "ठेकेदार ठेकेदारजी मिस्त्री मेस्त्री सेठ सेठजी मालिक मुंशी मुनीम साहब जमादार मेट सुपरवाइजर साइट " +
            "thekedar contractor mestri maistry mistri malik seth owner boss supervisor employer site " +
            "ଠିକାଦାର ମାଲିକ ସର୍ଦ୍ଦାର ସାହୁକାର ମୁନସି ମେଟ ସାଇଟ୍ ସାଇଟ " +
            "మేస్త్రి మేస్త్రీ కాంట్రాక్టర్ ఓనర్ యజమాని గుత్తేదారు సేట్ సైట్ " +
            "ಮೇಸ್ತ್ರಿ ಮೇಸ್ತ್ರೀ ಕಂಟ್ರಾಕ್ಟರ್ ಕಾಂಟ್ರಾಕ್ಟರ್ ಮಾಲೀಕ ಮಾಲಿಕ ಓನರ್ ಸಾಹುಕಾರ ಧಣಿ ಸೈಟ್ " +
            "மேஸ்திரி கான்ட்ராக்டர் காண்ட்ராக்டர் முதலாளி ஓனர் சேட்டு கங்காணி சைட்"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /** Long Indic contractor/employer stems matched as prefixes so inflected forms (మేస్త్రికి, மேஸ்திரியிடம், ಮೇಸ್ತ್ರಿಯಿಂದ, ଠିକାଦାରଙ୍କ) match too. */
    private val rolePrefixes: List<String> = listOf(
        "ठेकेदार", "मिस्त्री", "मेस्त्री", "सुपरवाइजर",
        "ଠିକାଦାର",
        "మేస్త్రి", "మేస్త్రీ", "కాంట్రాక్టర్", "గుత్తేదారు",
        "ಮೇಸ್ತ್ರಿ", "ಮೇಸ್ತ್ರೀ", "ಕಂಟ್ರಾಕ್ಟರ್", "ಕಾಂಟ್ರಾಕ್ಟರ್",
        "மேஸ்திரி", "கான்ட்ராக்டர்", "காண்ட்ராக்டர்", "முதலாளி",
    ).map(Text::normalize)

    private fun isRole(norm: String): Boolean = norm in roles || rolePrefixes.any { norm.startsWith(it) }
    /** Honorifics that may sit between a person's name and their role ("शर्मा जी ठेकेदार", "Raju bhai contractor"). */
    private val honorifics: Set<String> = (
        "जी भाई भैया सर बाबू साहेब ji bhai bhaiya sir babu sahab garu anna " +
            "ବାବୁ ଭାଇ గారు అన్నా ಅವರು ಅಣ್ಣಾ அவர் அண்ணா"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /** Words that must never be mistaken for a contractor or site name. */
    private val stopwords: Set<String> = (
        "the a an my our his her their your this that these those from to at by with on in for of " +
            "give gave gives given paid pay pays paying take took taken borrow borrowed borrowing lend lent lending loaned owe owes owed " +
            "friend friends relative neighbour neighbor brother sister uncle aunt coworker colleague buddy " +
            "दोस्त मित्र यार साथी पड़ोसी रिश्तेदार चाचा मामा भैया " +
            "ସାଙ୍ଗ ବନ୍ଧୁ ପଡ଼ୋଶୀ " +
            "ఫ్రెండ్ స్నేహితుడు స్నేహితునికి స్నేహితుడికి మిత్రుడు " +
            "ಫ್ರೆಂಡ್ ಸ್ನೇಹಿತ ಸ್ನೇಹಿತನಿಗೆ ಗೆಳೆಯ " +
            "நண்பர் நண்பன் நண்பருக்கு நண்பர்கிட்ட ஃப்ரெண்ட் ப்ரெண்ட் " +
            "work worked working day days hour hours hrs hr piece pieces pcs rate per rupee rupees rs inr " +
            "advance advances wage wages salary earned earn earning spent spend expense expenses received got get " +
            "due balance pending total summary account ledger hisaab hisab amount money cash " +
            "and then or today yesterday tomorrow week month year last next new old big small some other another " +
            "still also just only much many how what where when who did does do is am are was were have has had " +
            "not dont didn't phone number mobile house home address name please tell show me i we you he she they " +
            "मेरा मेरी मेरे मैंने मैं मुझे हम हमने हमारा उनका उसका इस उस यह ये वो वह यहाँ वहाँ पास " +
            "से ने को का की के में पर पे और फिर तथा भी तो ही अभी तक पूरा पूरी सारा कुल सब " +
            "दिया दिए दी दे देना देंगे दियाहै लिया लिए ली ले लेना किया किए काम घंटे घंटा घंटों पीस रेट दर भाव " +
            "रुपये रुपया रुपए पैसा पैसे रकम एडवांस अडवांस उधार पेशगी मजदूरी दिहाड़ी वेतन पगार कमाई खर्च खर्चा " +
            "बाकी बकाया फंसा रुका आज कल परसों हफ्ते हफ्ता महीने महीना साल पिछले नया नई नए पुराना बड़ा छोटे " +
            "नंबर फोन मोबाइल घर पता नाम कितना कितनी कितने क्या कहाँ कब कौन नहीं नही मिला मिली मिले बताओ दिखाओ " +
            "mera meri mere maine mujhe hum is us ye wo se ne ko ka ki ke mein par pe aur phir " +
            "diya diye di liya liye li kiya kaam ghante ghanta rupaye rupay paisa paise advance udhar " +
            "majdoori majduri dihadi kamaya kamai kharch kharcha baki baaki aaj kal parso hafte hafta mahine saal " +
            "kitna kitni kitne kya kahan nahi nahin mila mili batao dikhao number ghar naam " +
            "ମୋ ମୋର ମୁଁ ମୋତେ ଆମ ତାଙ୍କ ସେ ଏହି ଠାରୁ ପାଖରୁ ପାଖରେ ର ରେ କୁ କାମ ଦେଲେ ଦେଲା ନେଲି ନେଇଛି କଲି " +
            "ଟଙ୍କା ପଇସା ଆଡଭାନ୍ସ ଦାଦନ ମଜୁରୀ ମଜୁରି ରୋଜଗାର ଖର୍ଚ୍ଚ ବାକି ବକେୟା ଆଜି କାଲି ଗତକାଲି ସପ୍ତାହ ମାସ ବର୍ଷ " +
            "କେତେ କଣ ନାହିଁ ମିଳିଲା କୁହ ଦେଖାଅ ନମ୍ବର ଫୋନ ଘର ନାମ " +
            "నా నాకు నేను మా ఆ ఈ దగ్గర నుంచి నుండి కి కు లో పని ఇచ్చారు ఇచ్చాడు తీసుకున్నా తీసుకున్నాను చేశాను " +
            "రూపాయలు డబ్బు డబ్బులు అడ్వాన్స్ అప్పు కూలి జీతం సంపాదన ఖర్చు బాకీ బకాయి ఈరోజు ఇవాళ వారం నెల సంవత్సరం " +
            "ఎంత ఏంటి లేదు వచ్చింది చెప్పు చూపించు నంబర్ ఫోన్ ఇల్లు పేరు " +
            "ನನ್ನ ನನಗೆ ನಾನು ನಮ್ಮ ಆ ಈ ಹತ್ತಿರ ಇಂದ ಗೆ ಲ್ಲಿ ಕೆಲಸ ಕೊಟ್ಟರು ಕೊಟ್ಟ ತಗೊಂಡೆ ಮಾಡಿದೆ " +
            "ರೂಪಾಯಿ ದುಡ್ಡು ಹಣ ಅಡ್ವಾನ್ಸ್ ಮುಂಗಡ ಕೂಲಿ ಸಂಬಳ ಸಂಪಾದನೆ ಖರ್ಚು ಬಾಕಿ ಇವತ್ತು ಇಂದು ವಾರ ತಿಂಗಳು ವರ್ಷ " +
            "ಎಷ್ಟು ಏನು ಇಲ್ಲ ಸಿಕ್ತು ಹೇಳು ತೋರಿಸು ನಂಬರ್ ಫೋನ್ ಮನೆ ಹೆಸರು " +
            "என் எனக்கு நான் எங்க அந்த இந்த கிட்ட இருந்து க்கு ல வேலை கொடுத்தார் குடுத்தார் வாங்கினேன் செஞ்சேன் " +
            "ரூபாய் ரூபா பணம் காசு அட்வான்ஸ் முன்பணம் கூலி சம்பளம் வருமானம் செலவு பாக்கி இன்னைக்கு இன்று வாரம் மாதம் வருடம் " +
            "எவ்வளவு எவ்ளோ என்ன இல்ல கிடைச்சுது சொல்லு காட்டு நம்பர் போன் வீடு பெயர் " +
            // Days, "daily", and "said/told": ordinary words that sound like short names (रविवार ~ Ravi, రోజు ~ Raju).
            "monday tuesday wednesday thursday friday saturday sunday daily somvar mangalvar budhvar guruvar shukravar shanivar ravivar itwar roj roz rojana " +
            "said says say told tells asked bola boli bole kaha kahe kehta " +
            "सोमवार मंगलवार बुधवार गुरुवार बृहस्पतिवार शुक्रवार शनिवार रविवार इतवार रोज रोज़ रोजाना रोज़ाना दिन बोला बोली बोले कहा कहे कहता कहती बताया " +
            "ସୋମବାର ମଙ୍ଗଳବାର ବୁଧବାର ଗୁରୁବାର ଶୁକ୍ରବାର ଶନିବାର ରବିବାର ଦିନ ରୋଜ କହିଲେ କହିଲା " +
            "సోమవారం మంగళవారం బుధవారం గురువారం శుక్రవారం శనివారం ఆదివారం రోజు రోజూ రోజుకు ప్రతిరోజు చెప్పాడు చెప్పారు " +
            "ಸೋಮವಾರ ಮಂಗಳವಾರ ಬುಧವಾರ ಗುರುವಾರ ಶುಕ್ರವಾರ ಶನಿವಾರ ಭಾನುವಾರ ದಿನ ದಿನಾ ಪ್ರತಿದಿನ ಹೇಳಿದರು ಹೇಳಿದ " +
            "திங்கள் செவ்வாய் புதன் வியாழன் வெள்ளி சனி ஞாயிறு நாள் தினம் தினமும் சொன்னார் சொன்னான்"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    private val rawSplitter = Regex("""[\s,;।|/?!]+""")
    private val trimPunct = Regex("""^['"“”‘’()\-:.]+|['"“”‘’()\-:.]+$""")

    /** Strips Detail-reserved characters and trims length so encoding is always safe. */
    fun sanitize(name: String): String =
        name.replace(';', ' ').replace('|', ' ').replace('=', ' ')
            .replace(Regex("\\s+"), " ").trim().take(40)

    private fun cleanRaw(token: String): String =
        token.replace(trimPunct, "").removeSuffix("'s").removeSuffix("’s").trim()

    private fun isCandidate(raw: String, norm: String): Boolean {
        if (norm.codePointCount(0, norm.length) < 2) return false
        if (norm.any(Char::isDigit)) return false
        if (isRole(norm) || norm in stopwords || norm in honorifics) return false
        if (norm in QuestionWords.filler.exact || norm in QuestionWords.howMuch.exact || norm in QuestionWords.request.exact) return false
        if (norm in QuestionWords.due.exact || norm in QuestionWords.advance.exact || norm in QuestionWords.earned.exact || norm in QuestionWords.spent.exact) return false
        if (NumberWords.numbersIn(norm).isNotEmpty()) return false
        if (Items.food(norm) != null || Items.meal(norm) != null || Items.isLoan(norm) || Items.isRepay(norm)) return false
        return sanitize(raw).isNotEmpty()
    }

    /**
     * Extracts a contractor or site name anchored next to a role word ("Raju contractor",
     * "राजू ठेकेदार", "contractor Raju", "site Whitefield"). Returns "" when no clear name is present.
     */
    fun extract(transcript: String): String {
        val rawTokens = transcript.trim().split(rawSplitter).map(::cleanRaw).filter { it.isNotEmpty() }
        if (rawTokens.size < 2) return ""
        val normTokens = rawTokens.map(Text::normalize)
        for (i in normTokens.indices) {
            if (!isRole(normTokens[i])) continue
            // Prefer the name right before the role ("Raju contractor", "शर्मा जी ठेकेदार").
            var before = i - 1
            if (before >= 1 && normTokens[before] in honorifics) before--
            if (before >= 0 && isCandidate(rawTokens[before], normTokens[before])) {
                return sanitize(rawTokens[before])
            }
            // Otherwise accept a name right after the role ("contractor Raju", "site Whitefield").
            val after = i + 1
            if (after < normTokens.size && isCandidate(rawTokens[after], normTokens[after])) {
                return sanitize(rawTokens[after])
            }
        }
        return ""
    }

    private val friendRoles: Set<String> = (
        "friend friends dost yaar mitra sathi colleague coworker neighbour neighbor relative " +
            "दोस्त मित्र यार साथी पड़ोसी रिश्तेदार " +
            "ସାଙ୍ଗ ବନ୍ଧୁ " +
            "ఫ్రెండ్ స్నేహితుడు స్నేహితునికి స్నేహితుడికి మిత్రుడు " +
            "ಫ್ರೆಂಡ್ ಸ್ನೇಹಿತ ಸ್ನೇಹಿತನಿಗೆ ಗೆಳೆಯ " +
            "நண்பர் நண்பன் நண்பருக்கு நண்பர்கிட்ட ஃப்ரெண்ட் ப்ரெண்ட்"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    private val loanPostpositions: Set<String> = (
        "से को ଠାରୁ ପାଖରୁ ପାଖରେ କୁ దగ్గర నుంచి నుండి కి కు ಹತ್ತಿರ ಹತ್ರ ಇಂದ ಗೆ கிட்ட இருந்து க்கு"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    private val attachedLoanSuffixes: List<String> = listOf(
        // Tamil dative / locative
        "ுக்கு", "க்கு", "கிட்ட", "விடம்", "ிடம்",
        // Kannada dative / ablative
        "ನಿಗೆ", "ರಿಗೆ", "ಗೆ", "ಹತ್ತಿರ", "ಹತ್ರ", "ಇಂದ",
        // Telugu dative
        "కి", "కు", "గారికి", "దగ్గర",
        // Odia dative
        "କୁ", "ଙ୍କୁ",
    ).map(Text::normalize)

    private fun stripAttachedPersonSuffix(raw: String, norm: String): Pair<String, String>? {
        for (suf in attachedLoanSuffixes) {
            if (norm.length > suf.length + 1 && norm.endsWith(suf)) {
                var rStem = raw.dropLast(suf.length).trimEnd('\u200C', '\u200D', ' ')
                // Tamil consonant + உக்கு sandhi (e.g. சுரேஷுக்கு -> சுரேஷ்): restore the pulli virama.
                if (suf.startsWith("\u0BC1") && rStem.isNotEmpty() && rStem.last() in '\u0B95'..'\u0BB9') {
                    rStem += '\u0BCD'
                }
                val nStem = Text.normalize(rStem)
                if (isCandidate(rStem, nStem)) return rStem to nStem
            }
        }
        return null
    }

    /**
     * Extracts the person named in a loan utterance ("took 2000 loan from Raju", "lent 500 to my
     * friend Suresh", "राजू से 2000 उधार लिया", "सुरेश को 1000 उधार दिया", "సురేష్ కి 1000 అప్పు ఇచ్చాను",
     * "ರಮೇಶ್ ಹತ್ತಿರ 2000 ಸಾಲ ತಗೊಂಡೆ", "சுரேஷுக்கு 1000 கடன் கொடுத்தேன்", "ସୁରେଶକୁ 1000 କରଜ ଦେଲି").
     */
    fun extractLoanPerson(transcript: String): String {
        extract(transcript).takeIf { it.isNotEmpty() }?.let { return it }
        val rawTokens = transcript.trim().split(rawSplitter).map(::cleanRaw).filter { it.isNotEmpty() }
        if (rawTokens.size < 2) return ""
        val normTokens = rawTokens.map(Text::normalize)

        // 1. Anchored next to a friend/relation word ("friend Suresh", "दोस्त रवि", "रवि दोस्त").
        for (i in normTokens.indices) {
            if (normTokens[i] !in friendRoles) continue
            val after = i + 1
            if (after < normTokens.size && isCandidate(rawTokens[after], normTokens[after])) {
                return sanitize(rawTokens[after])
            }
            var before = i - 1
            if (before >= 1 && normTokens[before] in honorifics) before--
            if (before >= 0 && isCandidate(rawTokens[before], normTokens[before])) {
                return sanitize(rawTokens[before])
            }
        }

        // 2. English "from <Name>" / "to <Name>" (skipping optional "my"/"a"/"friend").
        for (i in normTokens.indices) {
            if (normTokens[i] != "from" && normTokens[i] != "to") continue
            var j = i + 1
            while (j < normTokens.size && (normTokens[j] in setOf("my", "a", "the", "our") || normTokens[j] in friendRoles)) j++
            if (j < normTokens.size && isCandidate(rawTokens[j], normTokens[j])) {
                return sanitize(rawTokens[j])
            }
        }

        // 3. Indic postposition right after name ("राजू से", "सुरेश को", "రమేష్ దగ్గర", "ರಮೇಶ್ ಹತ್ತಿರ", "ரமேஷ் கிட்ட").
        for (i in 1 until normTokens.size) {
            if (normTokens[i] !in loanPostpositions) continue
            var before = i - 1
            if (before >= 1 && normTokens[before] in honorifics) before--
            if (before >= 0 && isCandidate(rawTokens[before], normTokens[before])) {
                return sanitize(rawTokens[before])
            }
        }

        // 4. Attached Indic dative suffix on a name ("సురేష్‌కి", "సುರೇಶ್‌ಗೆ", "சுரேஷுக்கு", "ସୁରେଶକୁ").
        for (i in normTokens.indices) {
            stripAttachedPersonSuffix(rawTokens[i], normTokens[i])?.let { (stem, _) ->
                return sanitize(stem)
            }
        }
        return ""
    }

    /** True when [a] and [b] refer to the same contractor/site, even across Indian scripts and Latin. */
    fun matches(a: String, b: String): Boolean {
        val na = Text.normalize(sanitize(a))
        val nb = Text.normalize(sanitize(b))
        if (na.isEmpty() || nb.isEmpty()) return false
        if (na == nb) return true
        // One written as the start of the other ("Raju" / "Rajuko"), never inside it ("Ram" is not "Vikram").
        if (na.length >= 3 && nb.length >= 3 && (na.startsWith(nb) || nb.startsWith(na))) return true
        val ka = NameSound.key(na)
        val kb = NameSound.key(nb)
        if (ka.isEmpty() || kb.isEmpty()) return false
        val allowed = if (minOf(ka.length, kb.length) <= 3) 0 else 1
        if (Fuzzy.distance(ka, kb, allowed + 1) > allowed) return false
        // A one- or two-consonant outline is shared by many words (रोज and Raju are both "rs"):
        // the first vowel must agree too (Raju, राजू, రాజు: "a"; रोज, రోజు: "o").
        if (minOf(ka.length, kb.length) <= 2) {
            val va = NameSound.firstVowel(na)
            val vb = NameSound.firstVowel(nb)
            if (va != null && vb != null && va != vb) return false
        }
        return true
    }

    /**
     * Finds a known contractor name (already saved in the ledger) mentioned anywhere in [transcript],
     * even if the worker didn't repeat the word "contractor" ("How much does Raju owe me?").
     * Returns "" if none or ambiguous.
     */
    fun findKnown(transcript: String, known: Collection<String>): String {
        val distinct = known.map(::sanitize).filter { it.isNotEmpty() }.distinctBy { NameSound.key(it).ifEmpty { Text.normalize(it) } }
        if (distinct.isEmpty()) return ""
        val rawTokens = transcript.trim().split(rawSplitter).map(::cleanRaw).filter { it.isNotEmpty() }
        val candidates = rawTokens.filter { r -> isCandidate(r, Text.normalize(r)) }
        if (candidates.isEmpty()) return ""
        val hits = distinct.filter { k -> candidates.any { tok -> matches(tok, k) } }
        return hits.singleOrNull().orEmpty()
    }
}
