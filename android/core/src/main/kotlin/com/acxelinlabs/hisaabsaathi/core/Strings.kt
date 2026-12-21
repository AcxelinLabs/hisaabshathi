package com.acxelinlabs.hisaabsaathi.core

/**
 * Every word the app shows or speaks, in Hindi, Odia and English. Kept in code (not Android
 * resources) so the spoken sentences can be unit-tested and the language can be switched
 * inside the app without touching the phone's system language.
 *
 * The Odia text is best-effort and must be reviewed by a native speaker before the pilot.
 */
class Strings(val lang: Lang) {
    /** Telugu, Kannada and Tamil text lives in the i18n tables, keyed by the English text. */
    private val extra: Map<String, String> = when (lang) {
        Lang.TE -> com.acxelinlabs.hisaabsaathi.core.i18n.Voice.teAll
        Lang.KN -> com.acxelinlabs.hisaabsaathi.core.i18n.Voice.knAll
        Lang.TA -> com.acxelinlabs.hisaabsaathi.core.i18n.Voice.taAll
        else -> emptyMap()
    }

    private fun t(hi: String, or: String, en: String): String = when (lang) {
        Lang.HI -> hi
        Lang.OR -> or
        Lang.EN -> en
        else -> extra[en] ?: en.also { missing += it }
    }

    /** Like [t] for sentences with values in them: [key] is the English text with {0}, {1}… placeholders. */
    private fun tp(hi: String, or: String, en: String, key: String, vararg args: Any): String = when (lang) {
        Lang.HI -> hi
        Lang.OR -> or
        Lang.EN -> en
        else -> {
            var out = extra[key] ?: return en.also { missing += key }
            args.forEachIndexed { i, a -> out = out.replace("{$i}", a.toString()) }
            out
        }
    }

    /** English keys that had no translation; checked by a test. */
    val missing = LinkedHashSet<String>()

    // ---- general
    val appName get() = t("हिसाब साथी", "ହିସାବ ସାଥୀ", "HisaabSaathi")
    val welcome get() = t("आपके हिसाब साथी में आपका स्वागत है", "ଆପଣଙ୍କ ହିସାବ ସାଥୀକୁ ସ୍ୱାଗତ", "Welcome to your HisaabSaathi")
    val next get() = t("आगे बढ़ें", "ଆଗକୁ ଯିବା", "Next step")
    val done get() = t("हो गया", "ହୋଇଗଲା", "Done")
    val cancel get() = t("रद्द करें", "ବାତିଲ୍", "Cancel")
    val delete get() = t("हटाएं", "ହଟାନ୍ତୁ", "Delete")
    val yes get() = t("हाँ", "ହଁ", "Yes")
    val no get() = t("नहीं", "ନା", "No")
    val share get() = t("भेजें", "ପଠାନ୍ତୁ", "Share")

    // ---- onboarding
    val chooseLanguage get() = t("अपनी भाषा चुनें", "ନିଜ ଭାଷା ବାଛନ୍ତୁ", "Choose your language")
    val voicePackTitle get() = t("आवाज़ पैक डाउनलोड करें", "ଭଏସ୍ ପ୍ୟାକ୍ ଡାଉନଲୋଡ୍ କରନ୍ତୁ", "Download the voice pack")
    val voicePackBody get() = t(
        "एक बार डाउनलोड करने के बाद ऐप बिना इंटरनेट के आपकी आवाज़ समझेगा। आपका हिसाब फोन से बाहर नहीं जाता।",
        "ଥରେ ଡାଉନଲୋଡ୍ କଲା ପରେ ଆପ୍ ବିନା ଇଣ୍ଟରନେଟ୍‌ରେ ଆପଣଙ୍କ କଥା ବୁଝିବ। ଆପଣଙ୍କ ହିସାବ ଫୋନ୍ ବାହାରକୁ ଯାଏ ନାହିଁ।",
        "After one download the app understands your voice with no internet. Your records never leave this phone.",
    )
    val voicePackReadAloud get() = t("साफ़ आवाज़ में सुनने के लिए", "ସଫା ସ୍ୱରରେ ଶୁଣିବା ପାଇଁ", "For a clear voice when reading aloud")
    val download get() = t("डाउनलोड करें", "ଡାଉନଲୋଡ୍ କରନ୍ତୁ", "Download")
    val downloading get() = t("डाउनलोड हो रहा है", "ଡାଉନଲୋଡ୍ ହେଉଛି", "Downloading")
    val installed get() = t("तैयार", "ପ୍ରସ୍ତୁତ", "Ready")
    val skipForNow get() = t("अभी नहीं", "ଏବେ ନୁହେଁ", "Not now")
    val downloadFailed get() = t("डाउनलोड नहीं हुआ। इंटरनेट देखें और फिर कोशिश करें।", "ଡାଉନଲୋଡ୍ ହେଲା ନାହିଁ। ଇଣ୍ଟରନେଟ୍ ଦେଖି ପୁଣି ଚେଷ୍ଟା କରନ୍ତୁ।", "Download failed. Check the internet and try again.")
    val start get() = t("चलिए, शुरू करें", "ଚାଲନ୍ତୁ, ଆରମ୍ଭ କରିବା", "Let's begin")

    // ---- onboarding: location, details, smart model (Odia, Telugu, Kannada, Tamil need native review)
    fun gettingVoiceReady(pct: Int) = tp("आवाज़ तैयार हो रही है… $pct%", "ସ୍ୱର ପ୍ରସ୍ତୁତ ହେଉଛି… $pct%", "Getting voice ready… $pct%", "Getting voice ready… {0}%", pct)
    val gettingVoiceWait get() = t("आपकी आवाज़ तैयार हो रही है, कृपया थोड़ा इंतज़ार करें।", "ଆପଣଙ୍କ ସ୍ୱର ପ୍ରସ୍ତୁତ ହେଉଛି, ଦୟାକରି ଟିକେ ଅପେକ୍ଷା କରନ୍ତୁ।", "Getting your voice ready, please wait a moment.")
    val voiceModuleWait get() = t("आवाज़ मॉड्यूल डाउनलोड हो रहा है। इसमें एक से दो मिनट लगेंगे। कृपया इंतज़ार करें।", "ଭଏସ୍ ମଡ୍ୟୁଲ୍ ଡାଉନଲୋଡ୍ ହେଉଛି। ଏଥିରେ ଏକ ରୁ ଦୁଇ ମିନିଟ୍ ଲାଗିବ। ଦୟାକରି ଅପେକ୍ଷା କରନ୍ତୁ।", "The voice module is being downloaded. It takes one to two minutes. Please wait.")
    fun voiceModuleWaitAgain(pct: Int): String = tp("आवाज़ मॉड्यूल अभी डाउनलोड हो रहा है, $pct% हो गया। कृपया इंतज़ार करें।", "ଭଏସ୍ ମଡ୍ୟୁଲ୍ ଏବେ ଡାଉନଲୋଡ୍ ହେଉଛି, $pct% ହୋଇଛି। ଦୟାକରି ଅପେକ୍ଷା କରନ୍ତୁ।", "The voice module is still downloading, $pct% done. Please wait.", "The voice module is still downloading, {0}% done. Please wait.", pct)
    val voiceReady get() = t("आवाज़ तैयार", "ସ୍ୱର ପ୍ରସ୍ତୁତ", "Voice ready")
    fun confirmPlace(place: String) = tp(
        "मैंने $place सुना। सही है तो हाँ बोलिए, नहीं तो फिर से बताने के लिए नहीं बोलिए।",
        "ମୁଁ $place ଶୁଣିଲି। ଠିକ୍ ଥିଲେ ହଁ କୁହନ୍ତୁ, ନଥିଲେ ପୁଣି କହିବାକୁ ନା କୁହନ୍ତୁ।",
        "I heard $place. Say yes to confirm, or no to say it again.",
        "I heard {0}. Say yes to confirm, or no to say it again.", place,
    )
    val sayAgain get() = t("कृपया फिर से बोलिए।", "ଦୟାକରି ପୁଣି କୁହନ୍ତୁ।", "Please say it again.")
    val wifiPacksTitle get() = t("अतिरिक्त आवाज़ और समझदार मॉडल Wi-Fi के इंतज़ार में हैं", "ଅତିରିକ୍ତ ସ୍ୱର ଓ ସ୍ମାର୍ଟ ମଡେଲ୍ Wi-Fi ଅପେକ୍ଷାରେ ଅଛି", "Voice and smart model waiting for Wi-Fi")
    fun wifiPacksBody(mb: Long) = tp(
        "साफ़ आवाज़ और समझदार मॉडल (करीब $mb MB) Wi-Fi के इंतज़ार में हैं। क्या अभी मोबाइल डेटा से डाउनलोड करें, या Wi-Fi का इंतज़ार करें?",
        "ସଫା ସ୍ୱର ଓ ସ୍ମାର୍ଟ ମଡେଲ୍ (ପ୍ରାୟ $mb MB) Wi-Fi ଅପେକ୍ଷାରେ ଅଛି। ଏବେ ମୋବାଇଲ୍ ଡାଟାରେ ଡାଉନଲୋଡ୍ କରିବେ, ନା Wi-Fi ଅପେକ୍ଷା କରିବେ?",
        "Your extra voice and smart model (about $mb MB) are waiting for Wi-Fi. Download now on mobile data, or wait for Wi-Fi?",
        "Your extra voice and smart model (about {0} MB) are waiting for Wi-Fi. Download now on mobile data, or wait for Wi-Fi?", mb,
    )
    val downloadNow get() = t("अभी डाउनलोड करें", "ଏବେ ଡାଉନଲୋଡ୍ କରନ୍ତୁ", "Download now")
    val waitForWifi get() = t("Wi-Fi का इंतज़ार करें", "Wi-Fi ଅପେକ୍ଷା କରନ୍ତୁ", "Wait for Wi-Fi")
    val removePerson get() = t("व्यक्ति हटाएं", "ବ୍ୟକ୍ତିଙ୍କୁ ହଟାନ୍ତୁ", "Remove person")
    fun removePersonConfirm(name: String) = tp(
        "क्या $name और उनका सारा हिसाब, फोटो और चेहरा इस फोन से हटा दें?",
        "$name ଏବଂ ତାଙ୍କର ସମସ୍ତ ହିସାବ, ଫଟୋ ଓ ମୁହଁ ଏହି ଫୋନ୍‌ରୁ ହଟାଇ ଦେବୁ କି?",
        "Delete $name and all of their records, photos and face from this phone?",
        "Delete {0} and all of their records, photos and face from this phone?", name,
    )
    val backupCurrentPersonNote get() = t("यह सिर्फ़ अभी ऐप चला रहे व्यक्ति का हिसाब बचाता और वापस लाता है।", "ଏହା କେବଳ ଏବେ ଆପ୍ ବ୍ୟବହାର କରୁଥିବା ବ୍ୟକ୍ତିଙ୍କ ହିସାବ ସେଭ୍ ଓ ଫେରାଇ ଆଣେ।", "Saves and restores only the person currently using the app.")
    val detailsTitle get() = t("आपकी जानकारी", "ଆପଣଙ୍କ ବିବରଣୀ", "Your details")
    val detailsPrivacy get() = t(
        "आपकी जानकारी इसी फोन में ताले में रहती है। कोई और इसे नहीं देख सकता। कुछ भी अपलोड नहीं होता।",
        "ଆପଣଙ୍କ ବିବରଣୀ ଏହି ଫୋନ୍‌ରେ ତାଲା ପଡ଼ି ରହେ। ଆଉ କେହି ଦେଖିପାରିବେ ନାହିଁ। କିଛି ଅପଲୋଡ୍ ହୁଏ ନାହିଁ।",
        "Your details stay on this phone, locked. Nobody else can see them. Nothing is uploaded.",
    )
    val scanAadhaar get() = t("आधार का QR कोड स्कैन करें", "ଆଧାର QR କୋଡ୍ ସ୍କାନ୍ କରନ୍ତୁ", "Scan Aadhaar QR code")
    val scanAadhaarHint get() = t(
        "यह ज़रूरी नहीं है। कैमरा अपने आधार कार्ड के QR कोड पर रखें। सिर्फ़ नाम, उम्र, राज्य, ज़िला और पिन कोड रखे जाते हैं।",
        "ଏହା ଜରୁରୀ ନୁହେଁ। କ୍ୟାମେରାକୁ ଆପଣଙ୍କ ଆଧାର କାର୍ଡର QR କୋଡ୍ ଉପରେ ଧରନ୍ତୁ। କେବଳ ନାମ, ବୟସ, ରାଜ୍ୟ, ଜିଲ୍ଲା ଓ ପିନ୍ କୋଡ୍ ରଖାଯାଏ।",
        "This is optional. Point the camera at the QR code on your Aadhaar card. Only your name, age, state, district and PIN are kept.",
    )
    val fillMyself get() = t("खुद भरूँगा", "ମୁଁ ନିଜେ ଭରିବି", "Fill it myself")
    val choosePhoto get() = t("फोटो चुनें", "ଫଟୋ ବାଛନ୍ତୁ", "Choose a photo")
    val aadhaarFailed get() = t(
        "QR कोड पढ़ा नहीं गया। कार्ड को सीधा रखकर अच्छी रोशनी में फिर कोशिश करें, या खुद भरें।",
        "QR କୋଡ୍ ପଢ଼ି ହେଲା ନାହିଁ। କାର୍ଡକୁ ସିଧା ରଖି ଭଲ ଆଲୁଅରେ ପୁଣି ଚେଷ୍ଟା କରନ୍ତୁ, କିମ୍ବା ନିଜେ ଭରନ୍ତୁ।",
        "Could not read the QR code. Hold the card flat in good light and try again, or fill it yourself.",
    )
    val checkDetails get() = t("अपनी जानकारी देखें। कुछ गलत हो तो बदलें।", "ଆପଣଙ୍କ ବିବରଣୀ ଦେଖନ୍ତୁ। କିଛି ଭୁଲ୍ ଥିଲେ ବଦଳାନ୍ତୁ।", "Check your details. Change anything that is wrong.")
    val tryAgain get() = t("फिर कोशिश करें", "ପୁଣି ଚେଷ୍ଟା କରନ୍ତୁ", "Try again")
    val qName get() = t("आपका नाम क्या है?", "ଆପଣଙ୍କ ନାମ କଣ?", "What is your name?")
    val qNameSpoken get() = t(
        "आपका नाम क्या है? बताइए, ताकि मैं आपके खर्च और बचत का हिसाब अपने आप रख सकूँ।",
        "ଆପଣଙ୍କ ନାମ କଣ? କୁହନ୍ତୁ, ଯେପରି ମୁଁ ଆପଣଙ୍କ ଖର୍ଚ୍ଚ ଓ ସଞ୍ଚୟର ହିସାବ ନିଜେ ରଖିପାରିବି।",
        "What is your name, so I can manage your expenses and savings automatically for you?",
    )
    fun confirmName(name: String) = tp(
        "मैंने $name सुना। पक्का करने के लिए हाँ बोलिए, या अपना नाम धीरे-धीरे फिर से बताने के लिए नहीं बोलिए।",
        "ମୁଁ $name ଶୁଣିଲି। ଠିକ୍ ଥିଲେ ହଁ କୁହନ୍ତୁ, କିମ୍ବା ନିଜ ନାମ ଧୀରେ ଧୀରେ ପୁଣି କହିବାକୁ ନା କୁହନ୍ତୁ।",
        "I heard $name. Say yes to confirm, or no to tell me your name again slowly.",
        "I heard {0}. Say yes to confirm, or no to tell me your name again slowly.", name,
    )
    val sayNameAgainSlowly get() = t("कृपया अपना नाम धीरे-धीरे फिर से बोलिए।", "ଦୟାକରି ଆପଣଙ୍କ ନାମ ଧୀରେ ଧୀରେ ପୁଣି କୁହନ୍ତୁ।", "Please tell me your name again slowly.")
    val sayLanguage get() = t("भाषा का नाम बोलिए या बटन दबाइए", "ଭାଷାର ନାମ କୁହନ୍ତୁ କିମ୍ବା ବଟନ୍ ଦବାନ୍ତୁ", "Say your language or press a button")
    val qAge get() = t("आपकी उम्र कितनी है?", "ଆପଣଙ୍କ ବୟସ କେତେ?", "How old are you?")
    // ---- language and place (setup and My details)
    val languageLater get() = t("भाषा आप कभी भी सेटिंग में बदल सकते हैं।", "ଭାଷା ଆପଣ ଯେକୌଣସି ସମୟରେ ସେଟିଂସ୍‌ରେ ବଦଳାଇ ପାରିବେ।", "You can change the language any time in Settings.")
    val pinHelp get() = t(
        "अपना पिन कोड लिखें या लोकेशन से भरें: राज्य और ज़िला अपने आप भर जाएंगे। या नीचे से चुनें।",
        "ଆପଣଙ୍କ ପିନ୍ କୋଡ୍ ଲେଖନ୍ତୁ କିମ୍ବା ଲୋକେସନ୍‌ରୁ ଭରନ୍ତୁ: ରାଜ୍ୟ ଓ ଜିଲ୍ଲା ନିଜେ ଭରିଯିବ। କିମ୍ବା ତଳୁ ବାଛନ୍ତୁ।",
        "Type your PIN code, or use your location: the state and district fill in by themselves. Or choose them below.",
    )
    val sayYesNoPrompt get() = t("सही है तो हाँ बोलिए, नहीं तो नहीं।", "ଠିକ୍ ଥିଲେ ହଁ କୁହନ୍ତୁ, ନଥିଲେ ନା।", "If it is right, say yes. If not, say no.")
    val orType get() = t("या यहाँ लिखें", "କିମ୍ବା ଏଠାରେ ଲେଖନ୍ତୁ", "Or type here")
    val speakNow get() = t("बोलिए", "କୁହନ୍ତୁ", "Speak now")
    val askRate get() = t("एक पीस का रेट कितना था?", "ଗୋଟିଏ ପିସ୍‌ର ରେଟ୍ କେତେ ଥିଲା?", "What was the rate for one piece?")
    fun askAmount(kind: String) = tp("$kind: कितने रुपये?", "$kind: କେତେ ଟଙ୍କା?", "$kind: how many rupees?", "{0}: how many rupees?", kind)
    fun askSpendWhere(paise: Long): String {
        val amount = spokenRupees(paise)
        return tp(
            "आपने $amount कहाँ खर्च किए?",
            "ଆପଣ $amount କେଉଁଠି ଖର୍ଚ୍ଚ କଲେ?",
            "Where did you spend $amount?",
            "Where did you spend {0}?",
            amount,
        )
    }
    fun askEarnFrom(paise: Long): String {
        val amount = spokenRupees(paise)
        return tp(
            "आपने $amount कहाँ से कमाए?",
            "ଆପଣ $amount କେଉଁଠୁ ରୋଜଗାର କଲେ?",
            "Where did you earn $amount from?",
            "Where did you earn {0} from?",
            amount,
        )
    }

    // ---- finance follow-ups (sale, work slot, loan return), loan dues and summary labels
    val saleLabel get() = t("फसल / सामान की बिक्री", "ଫସଲ / ସାମଗ୍ରୀ ବିକ୍ରି", "Sale of produce")
    val cashInHand get() = t("हाथ में नकद", "ହାତରେ ନଗଦ", "Cash in hand")
    val loanDueLabel get() = t("उधार चुकाना है", "ଋଣ ଫେରାଇବାକୁ ଅଛି", "Loan to pay back")
    val dueToday get() = t("आज चुकाना है", "ଆଜି ଦେବାକୁ ଅଛି", "Due today")
    val overdueLabel get() = t("बकाया", "ବକେୟା", "Overdue")
    fun slotName(s: WorkSlot): String = when (s) {
        WorkSlot.MORNING -> t("सुबह", "ସକାଳ", "Morning")
        WorkSlot.AFTERNOON -> t("दोपहर", "ମଧ୍ୟାହ୍ନ", "Afternoon")
        WorkSlot.EVENING -> t("शाम", "ସନ୍ଧ୍ୟା", "Evening")
        WorkSlot.NIGHT -> t("रात", "ରାତି", "Night")
        WorkSlot.OVERTIME -> t("ओवरटाइम", "ଓଭରଟାଇମ୍", "Overtime")
    }
    fun planName(p: RepayPlan): String = when (p) {
        RepayPlan.DAILY -> t("रोज़", "ପ୍ରତିଦିନ", "Daily")
        RepayPlan.WEEKLY -> t("हर हफ्ते", "ପ୍ରତି ସପ୍ତାହ", "Weekly")
        RepayPlan.MONTHLY -> t("हर महीने", "ପ୍ରତି ମାସ", "Monthly")
    }
    /** Label for a summary row; the same on Talk, Hisaab and Ledger. */
    fun kindLabel(k: FinanceKind): String = when (k) {
        FinanceKind.INCOME -> received
        FinanceKind.WAGE_DUE -> stillOwed
        FinanceKind.ADVANCE -> advance
        FinanceKind.SALE -> saleLabel
        FinanceKind.LOAN_TAKEN -> loanTakenLabel
        FinanceKind.EXPENSE -> spent
        FinanceKind.LOAN_GIVEN -> loanGivenLabel
        FinanceKind.LOAN_DUE -> loanDueLabel
        FinanceKind.CASH_IN_HAND -> cashInHand
    }
    // ---- "Check my day": each line from the top, then the loan or udhar to pay today
    val checkMyDay get() = t("आज का हिसाब जाँचें", "ଆଜିର ହିସାବ ଯାଞ୍ଚ କରନ୍ତୁ", "Check my day")
    /** "Wages received: ₹0. Is this right? Say yes or no." */
    fun checkLine(label: String, paise: Long): String { val a = spokenRupees(paise); return tp("$label: $a। क्या यह सही है? हाँ या ना बोलें।", "$label: $a। ଏହା ଠିକ୍ କି? ହଁ ବା ନା କୁହନ୍ତୁ।", "$label: $a. Is this right? Say yes or no.", "{0}: {1}. Is this right? Say yes or no.", label, a) }
    val checkDidYouPay get() = t("क्या आपने यह चुका दिया? हाँ या ना बोलें।", "ଆପଣ ଏହା ଦେଇଦେଲେ କି? ହଁ ବା ନା କୁହନ୍ତୁ।", "Did you pay it? Say yes or no.")
    val checkWhenPay get() = t("आप कब चुकाएँगे? आज बोलें, या कोई तारीख।", "ଆପଣ କେବେ ଦେବେ? ଆଜି କୁହନ୍ତୁ, ବା ଏକ ତାରିଖ।", "When will you pay? Say today, or a date.")
    fun checkPaid(cash: Long): String { val a = spokenRupees(cash); return tp("ठीक है, चुका दिया। हाथ में नकद $a।", "ଠିକ୍ ଅଛି, ଦିଆଗଲା। ହାତରେ ନଗଦ $a।", "Okay, paid. Cash in hand is $a.", "Okay, paid. Cash in hand is {0}.", a) }
    fun checkWillPay(day: java.time.LocalDate): String { val d = day.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale(lang.code))); return tp("ठीक है, आप $d को चुकाएँगे।", "ଠିକ୍ ଅଛି, ଆପଣ $d ରେ ଦେବେ।", "Okay, you will pay on $d.", "Okay, you will pay on {0}.", d) }
    val checkStaysToday get() = t("ठीक है, यह आज ही देना है।", "ଠିକ୍ ଅଛି, ଏହା ଆଜି ଦେବାକୁ ଅଛି।", "Okay, it stays due today.")
    val checkDidYouGet get() = t("क्या आपको यह मजदूरी मिल गई? हाँ या ना बोलें।", "ଆପଣ ଏହି ମଜୁରୀ ପାଇଲେ କି? ହଁ ବା ନା କୁହନ୍ତୁ।", "Did you get this wage? Say yes or no.")
    val checkWhenGet get() = t("आपको कब मिलेगी? आज बोलें, या कोई तारीख।", "ଆପଣ କେବେ ପାଇବେ? ଆଜି କୁହନ୍ତୁ, ବା ଏକ ତାରିଖ।", "When will you get it? Say today, or a date.")
    fun checkGot(cash: Long): String { val a = spokenRupees(cash); return tp("ठीक है, मिल गई। हाथ में नकद $a।", "ଠିକ୍ ଅଛି, ମିଳିଲା। ହାତରେ ନଗଦ $a।", "Okay, received. Cash in hand is $a.", "Okay, received. Cash in hand is {0}.", a) }
    fun checkWillGet(day: java.time.LocalDate): String { val d = day.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale(lang.code))); return tp("ठीक है, आपको $d को मिलेगी।", "ଠିକ୍ ଅଛି, ଆପଣ $d ରେ ପାଇବେ।", "Okay, you will get it on $d.", "Okay, you will get it on {0}.", d) }
    /** Hisaab and Ledger never read figures on their own: they ask, then say only what was asked. */
    fun askWhatToKnow(label: String): String = tp("$label के बारे में क्या जानना है? जैसे: कितना कमाया, कितना खर्च किया, कितना बाकी है।", "$label ବିଷୟରେ କଣ ଜାଣିବାକୁ ଚାହୁଁଛନ୍ତି? ଯେପରି: କେତେ ରୋଜଗାର, କେତେ ଖର୍ଚ୍ଚ, କେତେ ବାକି।", "What do you want to know about $label? For example: how much did I earn, how much did I spend, how much is due.", "What do you want to know about {0}? For example: how much did I earn, how much did I spend, how much is due.", label)
    /** Under the mic on Ledger and Hisaab: ask what you want to know (Home's caption is about recording). */
    val askMicCaption get() = t("माइक दबाइए और पूछिए, आप क्या जानना चाहते हैं", "ମାଇକ୍ ଦବାନ୍ତୁ ଓ ପଚାରନ୍ତୁ, ଆପଣ କଣ ଜାଣିବାକୁ ଚାହାଁନ୍ତି", "Press the mic and ask what you want to know")
    /** Empty Ledger: no button, the app says what to do and listens (the entry is recorded on Home). */
    val ledgerEmptySpoken get() = t("यहाँ अभी कुछ नहीं है। बीप के बाद अपनी पहली एंट्री बोलिए, जैसे: आज मैंने 600 रुपये कमाए।", "ଏଠାରେ ଏପର୍ଯ୍ୟନ୍ତ କିଛି ନାହିଁ। ବୀପ୍ ପରେ ଆପଣଙ୍କ ପ୍ରଥମ ଏଣ୍ଟ୍ରି କୁହନ୍ତୁ, ଯେପରି: ଆଜି ମୁଁ 600 ଟଙ୍କା ରୋଜଗାର କଲି।", "There is nothing here yet. After the beep, say your first entry, for example: today I earned 600 rupees.")
    val checkDone get() = t("आज के लिए बस इतना।", "ଆଜି ପାଇଁ ଏତିକି।", "That is all for today.")
    /** What of a day's wage is still unpaid: the amount less what was handed over (all of it when nothing was). */
    private fun wageLeft(d: DraftEntry): Long = (d.amountPaise - Detail.decode(d.detail).gotPaise).coerceAtLeast(0L)
    val wageDueLabel get() = t("मजदूरी लेनी है", "ମଜୁରୀ ନେବାକୁ ଅଛି", "Wages to collect")
    fun payName(p: PayState): String = when (p) {
        PayState.FULL -> t("पूरी मिली", "ପୂରା ମିଳିଲା", "Paid in full")
        PayState.PART -> t("थोड़ी मिली", "କିଛି ମିଳିଲା", "Part paid")
        PayState.LATER -> t("बाद में मिलेगी", "ପରେ ମିଳିବ", "Paid later")
    }
    /** "Collect today ₹400 from Mohan." One wage part to collect; [person] may be blank. */
    fun wageDueSpoken(paise: Long, person: String): String {
        val a = spokenRupees(paise)
        return if (person.isBlank()) tp("आज आपको $a मजदूरी लेनी है।", "ଆଜି ଆପଣ $a ମଜୁରୀ ନେବେ।", "Today you should collect $a in wages.", "Today you should collect {0} in wages.", a)
        else { val p = localizeName(person); tp("आज आपको $p से $a मजदूरी लेनी है।", "ଆଜି ଆପଣ $p ଙ୍କଠାରୁ $a ମଜୁରୀ ନେବେ।", "Today you should collect $a in wages from $p.", "Today you should collect {0} in wages from {1}.", a, p) }
    }
    /** Notification / banner lines, "Mohan · Due today – ₹400". */
    fun wageDueLines(dues: List<WageDue>): String = dues.joinToString("\n") { d ->
        val who = if (d.person.isBlank()) "" else localizeName(d.person) + " · "
        "$who${if (d.overdue) overdueLabel else dueToday} – ${rupees(d.amountPaise)}"
    }
    /** Short on-screen line for work not (fully) paid: "Part paid ₹300 · by 2026-12-20", or "" when paid in full or not said. */
    fun payLine(detailCode: String, amountPaise: Long): String {
        val d = Detail.decode(detailCode)
        val state = d.pay?.takeIf { it != PayState.FULL } ?: return ""
        val left = (amountPaise - d.gotPaise).coerceAtLeast(0L)
        return listOfNotNull(
            payName(state) + if (d.gotPaise > 0) " ${rupees(d.gotPaise)}" else "",
            d.payDay?.let { java.time.LocalDate.ofEpochDay(it).toString() },
        ).joinToString(" · ") + if (left > 0) " · ${stillDue} ${rupees(left)}" else ""
    }
    val stillDue get() = t("बाकी", "ବାକି", "Due")
    /** Notification body: one line per loan part due today or overdue, "Ramesh · Due today – ₹250". Empty when nothing is due. */
    fun loanDueLines(dues: List<LoanDue>): String = dues.joinToString("\n") { d ->
        val who = if (d.person.isBlank()) "" else localizeName(d.person) + " · "
        "$who${if (d.overdue) overdueLabel else dueToday} – ${rupees(d.amountPaise)}"
    }
    val askWorkSlot get() = t("आपने कब काम किया: सुबह, दोपहर, शाम, रात या ओवरटाइम?", "ଆପଣ କେବେ କାମ କଲେ: ସକାଳ, ମଧ୍ୟାହ୍ନ, ସନ୍ଧ୍ୟା, ରାତି ନା ଓଭରଟାଇମ୍?", "When did you work: morning, afternoon, evening, night or overtime?")
    val askWorkTimes get() = t("आपने कितने बजे से कितने बजे तक काम किया?", "ଆପଣ କେତେ ଘଣ୍ଟାରୁ କେତେ ଘଣ୍ଟା ଯାଏ କାମ କଲେ?", "From what time to what time did you work?")
    val askSaleDate get() = t("यह बिक्री किस तारीख को हुई?", "ଏହି ବିକ୍ରି କେଉଁ ତାରିଖରେ ହେଲା?", "On which date was this sale?")
    val askLoanReturn get() = t("आप इसे कब लौटाएँगे?", "ଆପଣ ଏହାକୁ କେବେ ଫେରାଇବେ?", "When will you give it back?")
    val askLoanPlan get() = t("आप रोज़, हर हफ्ते या हर महीने चुकाएँगे, और कितनी किस्तों में?", "ଆପଣ ପ୍ରତିଦିନ, ପ୍ରତି ସପ୍ତାହ ନା ପ୍ରତି ମାସ ଦେବେ, ଏବଂ କେତେ କିସ୍ତିରେ?", "Will you pay it daily, weekly or monthly, and in how many parts?")
    fun askPaymentFor(paise: Long): String { val a = spokenRupees(paise); return tp("यह $a किस काम की मजदूरी है?", "ଏହି $a କେଉଁ କାମର ମଜୁରୀ?", "Which work is this $a for?", "Which work is this {0} for?", a) }
    fun askSaleItem(paise: Long): String { val a = spokenRupees(paise); return tp("आपने $a में क्या बेचा?", "ଆପଣ $a ରେ କଣ ବିକିଲେ?", "What did you sell for $a?", "What did you sell for {0}?", a) }
    fun askAdvanceFrom(paise: Long): String { val a = spokenRupees(paise); return tp("यह $a एडवांस किसने दिया?", "ଏହି $a ଆଡଭାନ୍ସ କିଏ ଦେଲେ?", "Who gave you the $a advance?", "Who gave you the {0} advance?", a) }
    fun askLoanFrom(paise: Long): String { val a = spokenRupees(paise); return tp("यह $a उधार किसने दिया?", "ଏହି $a ଋଣ କିଏ ଦେଲେ?", "Who gave you the $a loan?", "Who gave you the {0} loan?", a) }
    fun askWorkPaid(paise: Long): String { val a = spokenRupees(paise); return tp("आपको $a हाथ में या बैंक में मिले? पूरे, थोड़े, या बाद में?", "ଆପଣ $a ହାତରେ ବା ବ୍ୟାଙ୍କରେ ପାଇଲେ? ପୂରା, କିଛି, ନା ପରେ?", "Did you get the $a, in hand or in bank? All of it, part of it, or later?", "Did you get the {0}, in hand or in bank? All of it, part of it, or later?", a) }
    fun askSaleReceived(paise: Long): String { val a = spokenRupees(paise); return tp("क्या $a हाथ में या बैंक में मिल गए? हाँ या ना बोलें।", "ଏହି $a ହାତରେ ବା ବ୍ୟାଙ୍କରେ ମିଳିଲା କି? ହଁ ବା ନା କୁହନ୍ତୁ।", "Did you receive the $a for the sale, in hand or in bank? Say yes or no.", "Did you receive the {0} for the sale, in hand or in bank? Say yes or no.", a) }
    /** Spoken corrections of a saved line (last 7 days): find it, read it back, change it only after yes. */
    val amendWhatShould get() = t("सही रकम या नाम बोलिए।", "ଠିକ୍ ଟଙ୍କା ବା ନାମ କୁହନ୍ତୁ।", "Say the right amount or name.")
    fun amendConfirm(before: String, after: String) = tp("$before को बदलकर $after करूँ? हाँ या ना बोलें।", "$before କୁ ବଦଳାଇ $after କରିବି? ହଁ ବା ନା କୁହନ୍ତୁ।", "Change $before to $after. Is this right? Say yes or no.", "Change {0} to {1}. Is this right? Say yes or no.", before, after)
    fun amendChoose(a: String, b: String) = tp("कौन सी: $a या $b?", "କେଉଁଟି: $a ନା $b?", "Which one: $a or $b?", "Which one: {0} or {1}?", a, b)
    val amendNotFound get() = t("वह एंट्री नहीं मिली। क्या नई एंट्री जोड़ूँ? हाँ या ना बोलें।", "ସେହି ଏଣ୍ଟ୍ରି ମିଳିଲା ନାହିଁ। ନୂଆ ଏଣ୍ଟ୍ରି ଯୋଡ଼ିବି? ହଁ ବା ନା କୁହନ୍ତୁ।", "I could not find that entry. Shall I add it as a new entry? Say yes or no.")
    val amendSayEntry get() = t("अब एंट्री बोलिए।", "ବର୍ତ୍ତମାନ ଏଣ୍ଟ୍ରି କୁହନ୍ତୁ।", "Say the entry now.")
    fun amendDone(after: String) = tp("ठीक किया: $after।", "ସଂଶୋଧନ ହେଲା: $after।", "Done. Now it is $after.", "Done. Now it is {0}.", after)
    val amendNothing get() = t("ठीक है, कुछ नहीं बदला।", "ଠିକ୍ ଅଛି, କିଛି ବଦଳିଲା ନାହିଁ।", "Okay, nothing was changed.")

    /** A sale not yet paid is saved as money to collect and reminded. */
    val saleToCollect get() = t("सेव कर लिया। पैसे लेने की याद दिलाऊँगा।", "ସେଭ୍ ହେଲା। ଟଙ୍କା ନେବାକୁ ମନେ ପକାଇଦେବି।", "Saved. I will remind you to collect the money.")
    val saleDueLabel get() = t("बिक्री के पैसे लेने हैं", "ବିକ୍ରିର ଟଙ୍କା ନେବାକୁ ଅଛି", "Sale money to collect")
    fun saleDueSpoken(paise: Long, person: String): String {
        val a = spokenRupees(paise)
        return if (person.isBlank()) tp("आज आपको अपनी बिक्री के $a लेने हैं।", "ଆଜି ଆପଣ ନିଜ ବିକ୍ରିର $a ନେବେ।", "Today you should collect $a for your sale.", "Today you should collect {0} for your sale.", a)
        else { val p = localizeName(person); tp("आज आपको $p से अपनी बिक्री के $a लेने हैं।", "ଆଜି ଆପଣ $p ଙ୍କଠାରୁ ନିଜ ବିକ୍ରିର $a ନେବେ।", "Today you should collect $a for your sale from $p.", "Today you should collect {0} for your sale from {1}.", a, p) }
    }
    fun saleDueLines(dues: List<SaleDue>): String = dues.joinToString("\n") { d ->
        val who = if (d.person.isBlank()) "" else localizeName(d.person) + " · "
        "$who${if (d.overdue) overdueLabel else dueToday} – ${rupees(d.amountPaise)}"
    }
    val reminderNone get() = t("आज लेने या देने के लिए कुछ नहीं है।", "ଆଜି ନେବା କି ଦେବାକୁ କିଛି ନାହିଁ।", "Nothing to collect or pay today.")
    fun askPaymentFrom(paise: Long): String { val a = spokenRupees(paise); return tp("यह $a किसने दिया?", "ଏହି $a କିଏ ଦେଲେ?", "Who paid you the $a?", "Who paid you the {0}?", a) }
    fun askLoanTo(paise: Long): String { val a = spokenRupees(paise); return tp("यह $a उधार किसे दिया?", "ଏହି $a ଋଣ କାହାକୁ ଦେଲେ?", "Who did you lend the $a to?", "Who did you lend the {0} to?", a) }
    fun askRepayTo(paise: Long): String { val a = spokenRupees(paise); return tp("यह $a किसे चुकाया?", "ଏହି $a କାହାକୁ ଫେରାଇଲେ?", "Who did you pay back the $a to?", "Who did you pay back the {0} to?", a) }
    val askPartAmount get() = t("कितने रुपये मिले?", "କେତେ ଟଙ୍କା ମିଳିଲା?", "How much did you get?")
    fun askDueFrom(paise: Long): String { val a = spokenRupees(paise); return tp("बाकी $a कौन देगा?", "ବାକି $a କିଏ ଦେବ?", "Who will pay you the $a?", "Who will pay you the {0}?", a) }
    fun askDueOn(paise: Long): String { val a = spokenRupees(paise); return tp("बाकी $a कब मिलेंगे?", "ବାକି $a କେବେ ମିଳିବ?", "When will you get the $a that is left?", "When will you get the {0} that is left?", a) }
    /** The spoken question for [ask] about [d]. */
    fun askFor(ask: Ask, d: DraftEntry): String = when (ask) {
        Ask.WORK_PAID -> askWorkPaid(d.amountPaise)
        Ask.PAYMENT_FROM -> askPaymentFrom(d.amountPaise)
        Ask.LOAN_TO -> askLoanTo(d.amountPaise)
        Ask.REPAY_TO -> askRepayTo(d.amountPaise)
        Ask.WORK_PART_AMOUNT -> askPartAmount
        Ask.WORK_DUE_FROM -> askDueFrom(wageLeft(d))
        Ask.WORK_DUE_ON -> askDueOn(wageLeft(d))
        Ask.WORK_SLOT -> askWorkSlot
        Ask.WORK_TIMES -> askWorkTimes
        Ask.PAYMENT_FOR -> askPaymentFor(d.amountPaise)
        Ask.SALE_ITEM -> askSaleItem(d.amountPaise)
        Ask.SALE_RECEIVED -> askSaleReceived(d.amountPaise)
        Ask.SALE_DATE -> askSaleDate
        Ask.ADVANCE_FROM -> askAdvanceFrom(d.amountPaise)
        Ask.LOAN_FROM -> askLoanFrom(d.amountPaise)
        Ask.LOAN_RETURN -> askLoanReturn
        Ask.LOAN_PLAN -> askLoanPlan
    }
    /** "Today you have to pay ₹500 to Ramesh." One part due; [person] may be blank. */
    fun loanDueSpoken(paise: Long, person: String): String {
        val a = spokenRupees(paise)
        return if (person.isBlank()) tp("आज आपको $a चुकाने हैं।", "ଆଜି ଆପଣଙ୍କୁ $a ଫେରାଇବାକୁ ହେବ।", "Today you have to pay back $a.", "Today you have to pay back {0}.", a)
        else { val p = localizeName(person); tp("आज आपको $p को $a चुकाने हैं।", "ଆଜି ଆପଣଙ୍କୁ $p ଙ୍କୁ $a ଦେବାକୁ ହେବ।", "Today you have to pay $a to $p.", "Today you have to pay {0} to {1}.", a, p) }
    }
    /** Short on-screen line for a work shift: "Morning · 06:00–14:00", or "" when nothing was said. */
    fun shiftLine(detailCode: String): String {
        val d = Detail.decode(detailCode)
        return listOfNotNull(
            d.slot?.let(::slotName),
            if (d.from.isNotBlank() && d.to.isNotBlank()) "${d.from}–${d.to}" else null,
        ).joinToString(" · ")
    }
    /** Short on-screen line for a loan's return plan: "Weekly × 4", or "" when none. */
    fun repayLine(detailCode: String): String {
        val d = Detail.decode(detailCode)
        return listOfNotNull(
            d.plan?.let { p -> planName(p) + if (d.installments > 0) " × ${d.installments}" else "" },
            d.dueDay?.let { java.time.LocalDate.ofEpochDay(it).toString() },
        ).joinToString(" · ")
    }

    val amountStillMissing get() = t("रकम समझ नहीं आई। नीचे लिख दीजिए, या फिर से बोलिए।", "ଟଙ୍କା ବୁଝିହେଲା ନାହିଁ। ତଳେ ଲେଖିଦିଅନ୍ତୁ, କିମ୍ବା ପୁଣି କୁହନ୍ତୁ।", "I didn't get the amount. Type it below, or say it again.")
    val sayYesNo get() = t("बोलकर हाँ या नहीं कहें", "କହି ହଁ କିମ୍ବା ନା କୁହନ୍ତୁ", "Say yes or no")
    val fillFromAadhaar get() = t("आधार कार्ड से भरें", "ଆଧାର କାର୍ଡରୁ ଭରନ୍ତୁ", "Fill from Aadhaar card")
    val noPin get() = t("पिन नहीं पता?", "ପିନ୍ ଜଣା ନାହିଁ?", "No PIN?")
    val shareCardTitle get() = t("ऐप को अपनी बोली सिखाएंगे?", "ଆପ୍‌କୁ ନିଜ କହିବା ଶୈଳୀ ଶିଖାଇବେ?", "Teach the app the way you speak?")
    val shareCardLine get() = t(
        "हाँ कहें तो आप ऐप से जो बोलते हैं, वह बिना नाम के टीम को भेजा जाएगा। सेटिंग में कभी भी बंद कर सकते हैं।",
        "ହଁ କହିଲେ, ଆପଣ ଆପ୍‌କୁ ଯାହା କୁହନ୍ତି ତାହା ନାମ ବିନା ଟିମ୍‌କୁ ପଠାଯିବ। ସେଟିଂସ୍‌ରେ ଯେକୌଣସି ସମୟରେ ବନ୍ଦ କରିପାରିବେ।",
        "If you say yes, what you say to the app is sent to the team without your name. You can stop it any time in Settings.",
    )
    // ---- spoken guides: on each screen the app says what is there and which button does what,
    // by colour and place (many workers cannot read the labels).
    val guideHome get() = t(
        "बड़ा पीला बटन दबाइए और एक बार में एक कमाई या खर्च बताइए। जैसे: आज मैंने 600 रुपये कमाए, या आज मैंने 30 रुपये खर्च किए। बिल या पर्ची की फोटो के लिए नीचे सफ़ेद बटन दबाइए।",
        "ବଡ଼ ହଳଦିଆ ବଟନ୍ ଦବାଇ ଥରକେ ଗୋଟିଏ ରୋଜଗାର ବା ଖର୍ଚ୍ଚ କୁହନ୍ତୁ। ଯେପରି: ଆଜି ମୁଁ 600 ଟଙ୍କା ରୋଜଗାର କଲି, କିମ୍ବା ଆଜି ମୁଁ 30 ଟଙ୍କା ଖର୍ଚ୍ଚ କଲି। ବିଲ୍ ବା ସ୍ଲିପ୍ ଫଟୋ ପାଇଁ ତଳେ ଧଳା ବଟନ୍ ଦବାନ୍ତୁ।",
        "Press the big yellow button and record your earnings or spending one at a time. For example: today I earned 600 rupees, or today I spent 30 rupees. For a bill photo, press the white button below.",
    )
    val guideLedger get() = t(
        "यह आपका खाता है, दिन के हिसाब से। नीचे बड़ा पीला माइक दबाइए और पूछिए, जैसे: आज मैंने कितना खर्च किया? किसी दिन को दबाकर उसकी लाइनें देखिए, और किसी लाइन को बदलने के लिए उसे दबाइए। वापस जाने के लिए सबसे नीचे पहला बटन दबाइए।",
        "ଏହା ଆପଣଙ୍କ ଖାତା, ଦିନ ଅନୁସାରେ। ତଳେ ବଡ଼ ହଳଦିଆ ମାଇକ୍ ଦବାନ୍ତୁ ଓ ପଚାରନ୍ତୁ, ଯେପରି: ଆଜି ମୁଁ କେତେ ଖର୍ଚ୍ଚ କଲି? କୌଣସି ଦିନକୁ ଦବାଇ ତାର ଧାଡ଼ି ଦେଖନ୍ତୁ, ଏବଂ କୌଣସି ଧାଡ଼ି ବଦଳାଇବାକୁ ତାକୁ ଦବାନ୍ତୁ। ଫେରିବାକୁ ସବୁଠୁ ତଳେ ପ୍ରଥମ ବଟନ୍ ଦବାନ୍ତୁ।",
        "This is your ledger, day by day. Press the big yellow mic at the bottom and ask, for example: how much did I spend today? Press a day to see its lines, and press a line to change it. To go back, press the first button at the very bottom.",
    )
    val guideSummary get() = t(
        "यह आपका कुल हिसाब है। ऊपर आज, हफ्ता, महीना या साल चुनिए। कुछ सुनने के लिए नीचे बड़ा पीला माइक दबाइए और पूछिए, जैसे: कितना बाकी है? वापस जाने के लिए सबसे नीचे पहला बटन दबाइए।",
        "ଏହା ଆପଣଙ୍କ ମୋଟ ହିସାବ। ଉପରେ ଆଜି, ସପ୍ତାହ, ମାସ ବା ବର୍ଷ ବାଛନ୍ତୁ। କିଛି ଶୁଣିବାକୁ ତଳେ ବଡ଼ ହଳଦିଆ ମାଇକ୍ ଦବାନ୍ତୁ ଓ ପଚାରନ୍ତୁ, ଯେପରି: କେତେ ବାକି ଅଛି? ଫେରିବାକୁ ସବୁଠୁ ତଳେ ପ୍ରଥମ ବଟନ୍ ଦବାନ୍ତୁ।",
        "These are your totals. At the top, choose today, week, month or year. To hear something, press the big yellow mic at the bottom and ask, for example: how much is still due? To go back, press the first button at the very bottom.",
    )
    val guideType get() = t(
        "बॉक्स में लिखिए, जैसे 120 पीस, 5 रुपये रेट। फिर नीचे पीला बटन दबाइए।",
        "ବାକ୍ସରେ ଲେଖନ୍ତୁ, ଯେପରି 120 ପିସ୍, 5 ଟଙ୍କା ଦର। ତା ପରେ ତଳେ ହଳଦିଆ ବଟନ୍ ଦବାନ୍ତୁ।",
        "Write in the box, like 120 pieces, rate 5 rupees. Then press the yellow button below.",
    )
    val guideReview get() = t(
        "ये लाइनें देखिए। सही है तो हाँ बोलिए, या नीचे हरा बटन दबाइए। गलत है तो लाल बटन दबाइए।",
        "ଏହି ଧାଡ଼ିଗୁଡ଼ିକ ଦେଖନ୍ତୁ। ଠିକ୍ ଥିଲେ ହଁ କୁହନ୍ତୁ, କିମ୍ବା ତଳେ ସବୁଜ ବଟନ୍ ଦବାନ୍ତୁ। ଭୁଲ୍ ଥିଲେ ନାଲି ବଟନ୍ ଦବାନ୍ତୁ।",
        "Check these lines. If they are right, say yes, or press the green button at the bottom. If they are wrong, press the red button.",
    )
    val guideSettings get() = t(
        "यह सेटिंग है। सबसे ऊपर भाषा बदल सकते हैं। आवाज़ भेजना बंद करने का बटन नीचे है। वापस जाने के लिए ऊपर बाईं ओर तीर दबाइए।",
        "ଏହା ସେଟିଂସ୍। ସବୁଠୁ ଉପରେ ଭାଷା ବଦଳାଇ ପାରିବେ। ସ୍ୱର ପଠାଇବା ବନ୍ଦ କରିବା ବଟନ୍ ତଳେ ଅଛି। ଫେରିବାକୁ ଉପରେ ବାମ ପଟେ ତୀର ଦବାନ୍ତୁ।",
        "These are the settings. At the top you can change the language. The switch to stop sending your voice is further down. To go back, press the arrow at the top left.",
    )
    val guideProfile get() = t(
        "यह आपकी जानकारी है। बदलने के लिए नीचे पीला बटन दबाइए। वापस जाने के लिए ऊपर बाईं ओर तीर दबाइए।",
        "ଏହା ଆପଣଙ୍କ ବିବରଣୀ। ବଦଳାଇବାକୁ ତଳେ ହଳଦିଆ ବଟନ୍ ଦବାନ୍ତୁ। ଫେରିବାକୁ ଉପରେ ବାମ ପଟେ ତୀର ଦବାନ୍ତୁ।",
        "These are your details. To change them, press the yellow button at the bottom. To go back, press the arrow at the top left.",
    )

    /** Natural spoken guide variations per screen so repeated visits sound fresh rather than robotic. */
    fun guideVariants(screen: String): List<String> = when (screen) {
        "home" -> listOf(
            guideHome,
            t(
                "कमाई, खर्च, एडवांस या उधार लिखने के लिए पीला माइक दबाइए और एक बार में एक ही हिसाब बोलिए। जैसे: आज मैंने 600 रुपये कमाए, या आज मैंने 30 रुपये खर्च किए।",
                "ରୋଜଗାର, ଖର୍ଚ୍ଚ, ଆଡଭାନ୍ସ ବା ଋଣ ଲେଖିବାକୁ ହଳଦିଆ ମାଇକ୍ ଦବାନ୍ତୁ ଆଉ ଥରକେ ଗୋଟିଏ ହିସାବ କୁହନ୍ତୁ। ଯେପରି: ଆଜି ମୁଁ 600 ଟଙ୍କା ରୋଜଗାର କଲି, କିମ୍ବା ଆଜି ମୁଁ 30 ଟଙ୍କା ଖର୍ଚ୍ଚ କଲି।",
                "Press the yellow mic button and say one entry at a time — for example: today I earned 600 rupees, or today I spent 30 rupees.",
            ),
            t(
                "बताइए, क्या लिखना है? पीला बटन दबाइए और एक बार में एक ही एंट्री बोलिए। जैसे: आज 500 रुपये कमाए, या चाय पर 20 रुपये खर्च किए।",
                "କୁହନ୍ତୁ, କଣ ଲେଖିବେ? ହଳଦିଆ ବଟନ୍ ଦବାଇ ଥରକେ ଗୋଟିଏ ହିସାବ କୁହନ୍ତୁ। ଯେପରି: ଆଜି 500 ଟଙ୍କା ରୋଜଗାର କଲି, କିମ୍ବା ଚା ପାଇଁ 20 ଟଙ୍କା ଖର୍ଚ୍ଚ କଲି।",
                "What would you like to note? Press the yellow button and say one entry at a time — like today I earned 500 rupees, or spent 20 rupees on tea.",
            ),
        )
        "ledger" -> listOf(
            guideLedger,
            t(
                "यहाँ आपका पूरा खाता तारीख के हिसाब से है। किसी भी एंट्री को दबाकर बदल या हटा सकते हैं।",
                "ଏଠାରେ ଆପଣଙ୍କ ସମ୍ପୂର୍ଣ୍ଣ ଖାତା ତାରିଖ ଅନୁସାରେ ଅଛି। ଯେକୌଣସି ଏଣ୍ଟ୍ରିକୁ ଦବାଇ ବଦଳାଇ ବା ହଟାଇ ପାରିବେ।",
                "Here is your full ledger by date. Press any entry to edit or delete it.",
            ),
            t(
                "यह आपकी खाता-बही है। ऊपर से कमाई, खर्च या उधार छांट सकते हैं, और किसी भी दिन को खोलकर देख सकते हैं।",
                "ଏହା ଆପଣଙ୍କ ଖାତା। ଉପରୁ ରୋଜଗାର, ଖର୍ଚ୍ଚ ବା ଋଣ ବାଛି ପାରିବେ, ଆଉ ଯେକୌଣସି ଦିନ ଖୋଲି ଦେଖିପାରିବେ।",
                "This is your record book. Filter by work, spending or loans at the top, and press any day to open it.",
            ),
        )
        "summary" -> listOf(
            guideSummary,
            t(
                "यहाँ आज, हफ्ते, महीने या साल की कुल कमाई, खर्च और बाकी दिखता है। नीचे से पर्ची या पीडीएफ भेज सकते हैं।",
                "ଏଠାରେ ଆଜି, ସପ୍ତାହ, ମାସ ବା ବର୍ଷର ମୋଟ ରୋଜଗାର, ଖର୍ଚ୍ଚ ଆଉ ବାକି ଦେଖାଯାଏ। ତଳୁ ସ୍ଲିପ୍ ବା ପିଡିଏଫ୍ ପଠାଇ ପାରିବେ।",
                "Here are your totals for today, this week, month or year. You can share a slip or PDF from below.",
            ),
            t(
                "यह कुल हिसाब का पन्ना है। बड़ा पीला माइक दबाकर पूछिए कि क्या सुनना है, या नीचे से किसी को पर्ची भेजिए।",
                "ଏହା ମୋଟ ହିସାବ ପୃଷ୍ଠା। ବଡ଼ ହଳଦିଆ ମାଇକ୍ ଦବାଇ କଣ ଶୁଣିବେ ପଚାରନ୍ତୁ, କିମ୍ବା ତଳୁ କାହାକୁ ସ୍ଲିପ୍ ପଠାନ୍ତୁ।",
                "This is your totals page. Press the big yellow mic and ask what you want to hear, or share your slip below.",
            ),
        )
        "type" -> listOf(
            guideType,
            t(
                "बोल नहीं सकते तो यहाँ लिख दीजिए, जैसे 500 कमाई या 80 खाना। फिर नीचे पीला बटन दबाइए।",
                "କହି ନ ପାରିଲେ ଏଠାରେ ଲେଖିଦିଅନ୍ତୁ, ଯେପରି 500 ରୋଜଗାର ବା 80 ଖାଇବା। ତା ପରେ ତଳେ ହଳଦିଆ ବଟନ୍ ଦବାନ୍ତୁ।",
                "If you cannot speak right now, type it here, like 500 earned or 80 food. Then press the yellow button.",
            ),
        )
        "review" -> listOf(
            guideReview,
            t(
                "एक बार देख लीजिए, सब सही है क्या? सही हो तो हरा बटन दबाइए या हाँ बोलिए।",
                "ଥରେ ଦେଖିନିଅନ୍ତୁ, ସବୁ ଠିକ୍ ଅଛି କି? ଠିକ୍ ଥିଲେ ସବୁଜ ବଟନ୍ ଦବାନ୍ତୁ ବା ହଁ କୁହନ୍ତୁ।",
                "Take a quick look — is everything right? Press the green button or say yes to save it.",
            ),
        )
        "settings" -> listOf(
            guideSettings,
            t(
                "यहाँ भाषा, काम का राज्य, डार्क मोड और बैकअप की सेटिंग बदल सकते हैं।",
                "ଏଠାରେ ଭାଷା, କାମର ରାଜ୍ୟ, ଡାର୍କ ମୋଡ୍ ଆଉ ବ୍ୟାକଅପ୍ ସେଟିଂସ୍ ବଦଳାଇ ପାରିବେ।",
                "Here you can change language, work state, dark mode and backup settings.",
            ),
        )
        "profile" -> listOf(
            guideProfile,
            t(
                "यहाँ आपका नाम, पता, फोटो और फेस लॉक की सेटिंग है। कुछ बदलना हो तो नीचे पीला बटन दबाइए।",
                "ଏଠାରେ ଆପଣଙ୍କ ନାମ, ଠିକଣା, ଫଟୋ ଆଉ ଫେସ୍ ଲକ୍ ସେଟିଂ ଅଛି। କିଛି ବଦଳାଇବାକୁ ତଳେ ହଳଦିଆ ବଟନ୍ ଦବାନ୍ତୁ।",
                "Here are your name, address, photo and face lock settings. Press the yellow button below to edit.",
            ),
        )
        else -> guideVariants("home")
    }

    /** Extracts a friendly short calling name ("K. Monish" -> "Monish", "Ramesh Kumar" -> "Ramesh"). */
    fun shortCallName(raw: String): String {
        val parts = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return ""
        val chosen = if (parts.size >= 2 && parts[0].trimEnd('.').length <= 2) parts[1] else parts[0]
        return localizeName(chosen.trimEnd('.'))
    }

    /** Warm, friendly Home prompts that address the worker by name without feeling pushy. */
    fun personalHomeGuides(rawName: String): List<String> {
        val who = shortCallName(rawName)
        if (who.isBlank()) return emptyList()
        return listOf(
            tp(
                "$who जी, क्या कोई हिसाब लिखना है? पीला माइक दबाइए और बताइए।",
                "$who, କିଛି ହିସାବ ଲେଖିବାକୁ ଚାହାନ୍ତି କି? ହଳଦିଆ ମାଇକ୍ ଦବାଇ କୁହନ୍ତୁ।",
                "$who, do you want to add a ledger entry? Tap the yellow mic and tell me.",
                "{0}, do you want to add a ledger entry? Tap the yellow mic and tell me.",
                who,
            ),
            tp(
                "$who जी, कमाई या खर्च लिखना हो तो पीला माइक दबाकर बोलिए।",
                "$who, ରୋଜଗାର ବା ଖର୍ଚ୍ଚ ଲେଖିବାକୁ ହେଲେ ହଳଦିଆ ମାଇକ୍ ଦବାଇ କୁହନ୍ତୁ।",
                "$who, ready to note your earnings or spending? Just press the mic.",
                "{0}, ready to note your earnings or spending? Just press the mic.",
                who,
            ),
            tp(
                "$who जी, कोई नया हिसाब जोड़ना है? जब तैयार हों, पीला माइक दबाइए।",
                "$who, ଖାତାରେ କିଛି ଯୋଡ଼ିବାକୁ ଚାହାନ୍ତି? ପ୍ରସ୍ତୁତ ହେଲେ ହଳଦିଆ ମାଇକ୍ ଦବାନ୍ତୁ।",
                "$who, would you like to note something? Press the yellow mic whenever you're ready.",
                "{0}, would you like to note something? Press the yellow mic whenever you're ready.",
                who,
            ),
        )
    }

    /** Picks a random spoken guide for [screen], avoiding [previous] when multiple variations exist. */
    fun randomGuide(
        screen: String,
        previous: String? = null,
        userName: String = "",
        personal: Boolean = false,
    ): String {
        val options = if (screen == "home" && personal) {
            personalHomeGuides(userName).ifEmpty { guideVariants(screen) }
        } else {
            guideVariants(screen)
        }
        val pool = if (previous != null && options.size > 1) options.filter { it != previous } else options
        return pool.random()
    }
    val guideNext get() = t("आगे बढ़ने के लिए नीचे पीला बटन दबाइए।", "ଆଗକୁ ଯିବାକୁ ତଳେ ହଳଦିଆ ବଟନ୍ ଦବାନ୍ତୁ।", "To go on, press the yellow button at the bottom.")

    // "Help improve" is on by default: the worker is told once, on Home, aloud.
    val noticeTitle get() = t("आपकी आवाज़ से ऐप बेहतर बनता है", "ଆପଣଙ୍କ ସ୍ୱରରୁ ଆପ୍ ଉନ୍ନତ ହୁଏ", "Your voice helps improve the app")
    val noticeLine get() = t(
        "आप ऐप से जो बोलते हैं, उसकी रिकॉर्डिंग Wi-Fi पर हिसाब साथी टीम को जाती है, ताकि ऐप बेहतर समझे। आपका नाम, फ़ोन नंबर या आधार कभी नहीं भेजा जाता। सेटिंग में कभी भी बंद कर सकते हैं।",
        "ଆପଣ ଆପ୍‌କୁ ଯାହା କୁହନ୍ତି, ତାହାର ରେକର୍ଡିଂ Wi-Fi ରେ ହିସାବ ସାଥୀ ଟିମ୍‌କୁ ଯାଏ, ଯାହାଦ୍ୱାରା ଆପ୍ ଭଲ ବୁଝିବ। ଆପଣଙ୍କ ନାମ, ଫୋନ୍ ନମ୍ବର କିମ୍ବା ଆଧାର କେବେ ପଠାଯାଏ ନାହିଁ। ସେଟିଂସ୍‌ରେ ଯେକୌଣସି ସମୟରେ ବନ୍ଦ କରିପାରିବେ।",
        "Recordings of what you say to the app go to the HisaabSaathi team over Wi-Fi, so the app understands you better. Your name, phone number or Aadhaar are never sent. You can turn this off any time in Settings.",
    )
    val noticeOk get() = t("ठीक है", "ଠିକ୍ ଅଛି", "OK")
    val noticeOff get() = t("बंद करें", "ବନ୍ଦ କରନ୍ତୁ", "Turn off")
    val readAll get() = t("पूरी बात", "ସବୁ କଥା", "Read all")
    val useLocation get() = t("मेरी लोकेशन से भरें", "ମୋ ଲୋକେସନ୍‌ରୁ ଭରନ୍ତୁ", "Use my location")
    val findingPlace get() = t("आपकी जगह ढूँढ रहे हैं…", "ଆପଣଙ୍କ ଜାଗା ଖୋଜୁଛି…", "Finding your place…")
    val locationNote get() = t(
        "आपकी लोकेशन सिर्फ़ एक बार, इसी फोन में, पिन कोड ढूँढने के लिए इस्तेमाल होती है। यह कभी सेव या भेजी नहीं जाती।",
        "ଆପଣଙ୍କ ଲୋକେସନ୍ କେବଳ ଥରେ, ଏହି ଫୋନ୍‌ରେ, ପିନ୍ କୋଡ୍ ଖୋଜିବା ପାଇଁ ବ୍ୟବହାର ହୁଏ। ଏହା କେବେ ସେଭ୍ ହୁଏ ନାହିଁ କି ପଠାଯାଏ ନାହିଁ।",
        "Your location is used once, only on this phone, to find your PIN code. It is never saved or sent.",
    )
    val locationNotFound get() = t(
        "आपकी जगह नहीं मिली। अपना पिन कोड लिखें, या नीचे राज्य और ज़िला चुनें।",
        "ଆପଣଙ୍କ ଜାଗା ମିଳିଲା ନାହିଁ। ଆପଣଙ୍କ ପିନ୍ କୋଡ୍ ଲେଖନ୍ତୁ, କିମ୍ବା ତଳେ ରାଜ୍ୟ ଓ ଜିଲ୍ଲା ବାଛନ୍ତୁ।",
        "Could not find your place. Type your PIN code, or choose your state and district below.",
    )
    val locationCheckPin get() = t(
        "आपकी लोकेशन से भरा गया: पिन कोड एक बार जाँच लें।",
        "ଆପଣଙ୍କ ଲୋକେସନ୍‌ରୁ ଭରାଗଲା: ପିନ୍ କୋଡ୍ ଥରେ ଯାଞ୍ଚ କରନ୍ତୁ।",
        "Filled in from your location: please check the PIN code.",
    )
    val pinNotFound get() = t(
        "यह पिन कोड किसी जगह का नहीं मिला। अंक जाँचें, या नीचे राज्य और ज़िला चुनें।",
        "ଏହି ପିନ୍ କୋଡ୍ କୌଣସି ଜାଗାର ମିଳିଲା ନାହିଁ। ଅଙ୍କ ଯାଞ୍ଚ କରନ୍ତୁ, କିମ୍ବା ତଳେ ରାଜ୍ୟ ଓ ଜିଲ୍ଲା ବାଛନ୍ତୁ।",
        "No place has this PIN code. Check the digits, or choose your state and district below.",
    )
    val pinBadFormat get() = t(
        "पिन कोड में 6 अंक होते हैं और यह 1 से 8 के बीच किसी अंक से शुरू होता है।",
        "ପିନ୍ କୋଡ୍‌ରେ 6ଟି ଅଙ୍କ ଥାଏ ଓ ଏହା 1ରୁ 8 ମଧ୍ୟରୁ ଏକ ଅଙ୍କରେ ଆରମ୍ଭ ହୁଏ।",
        "A PIN code has 6 digits and starts with 1 to 8.",
    )
    val pinManyDistricts get() = t(
        "यह पिन कोड एक से ज़्यादा ज़िलों में है। नीचे अपना ज़िला चुनें।",
        "ଏହି ପିନ୍ କୋଡ୍ ଏକାଧିକ ଜିଲ୍ଲାରେ ଅଛି। ତଳେ ଆପଣଙ୍କ ଜିଲ୍ଲା ବାଛନ୍ତୁ।",
        "This PIN code is in more than one district. Choose yours below.",
    )
    fun pinFound(district: String, state: String) = tp("मिल गया: $district, $state", "ମିଳିଲା: $district, $state", "Found: $district, $state", "Found: {0}, {1}", district, state)
    val stateLabel get() = t("राज्य", "ରାଜ୍ୟ", "State")
    val credits get() = t("आभार", "କୃତଜ୍ଞତା", "Credits")
    /** The wage notification's sector, in the worker's language when it is the usual "all employments". */
    /** The kinds of work the wage data uses, in the worker's language. */
    fun sectorName(sector: String): String {
        val k = sector.lowercase()
        return when {
            k == "all scheduled employments" -> t("सभी अनुसूचित रोज़गार", "ସମସ୍ତ ଅନୁସୂଚିତ ନିଯୁକ୍ତି", "All scheduled employments")
            k.endsWith("scheduled employments") -> t("ज़्यादातर अनुसूचित रोज़गार", "ଅଧିକାଂଶ ଅନୁସୂଚିତ ନିଯୁକ୍ତି", "Most scheduled employments")
            k.startsWith("construction") -> t("निर्माण काम", "ନିର୍ମାଣ କାମ", "Construction work")
            k.startsWith("factories") -> t("कारखाने, वर्कशॉप, दुकानें और क्लिनिक", "କାରଖାନା, ୱର୍କସପ୍, ଦୋକାନ ଓ କ୍ଲିନିକ୍", "Factories, workshops, shops and clinics")
            k.startsWith("shops") -> t("दुकानें और प्रतिष्ठान", "ଦୋକାନ ଓ ପ୍ରତିଷ୍ଠାନ", "Shops and establishments")
            else -> sector
        }
    }
    val noMatch get() = t("कुछ नहीं मिला", "କିଛି ମିଳିଲା ନାହିଁ", "Nothing matches")
    // Address: asked, never required. Yes → the phone's location, or a few short questions.
    val qAddress get() = t("क्या आप अपना पता बताना चाहेंगे?", "ଆପଣ ନିଜ ଠିକଣା କହିବାକୁ ଚାହିଁବେ କି?", "Would you like to tell us your address?")
    val qAddressSpoken get() = t(
        "क्या आप अपना पता बताना चाहेंगे? कृपया हाँ या नहीं बोलिए।",
        "ଆପଣ ନିଜ ଠିକଣା କହିବାକୁ ଚାହିଁବେ କି? ଦୟାକରି ହଁ କିମ୍ବା ନା କୁହନ୍ତୁ।",
        "Would you like to tell us your address? Please say yes or no.",
    )
    val addressWhy get() = t(
        "इससे हम आपके राज्य की सही मज़दूरी बता पाएंगे।",
        "ଏହା ଦ୍ୱାରା ଆମେ ଆପଣଙ୍କ ରାଜ୍ୟର ଠିକ୍ ମଜୁରି କହିପାରିବୁ।",
        "Then we can tell you the right wage for your state.",
    )
    val qLocation get() = t("क्या फ़ोन की लोकेशन से पता भर दें?", "ଫୋନ୍‌ର ଲୋକେସନ୍‌ରୁ ଠିକଣା ଭରିଦେବୁ କି?", "Shall we fill it in from your phone's location?")
    val qLocationSpoken get() = t(
        "क्या फ़ोन की लोकेशन से पता भर दें? कृपया हाँ या नहीं बोलिए।",
        "ଫୋନ୍‌ର ଲୋକେସନ୍‌ରୁ ଠିକଣା ଭରିଦେବୁ କି? ଦୟାକରି ହଁ କିମ୍ବା ନା କୁହନ୍ତୁ।",
        "Shall we fill it in from your phone's location? Please say yes or no.",
    )
    val yesUseLocation get() = t("हाँ, लोकेशन से भरें", "ହଁ, ଲୋକେସନ୍‌ରୁ ଭରନ୍ତୁ", "Yes, use my location")
    val noTellMyself get() = t("नहीं, मैं खुद बताऊँ", "ନା, ମୁଁ ନିଜେ କହିବି", "No, I'll tell you")
    val qState get() = t("आप किस राज्य में रहते हैं?", "ଆପଣ କେଉଁ ରାଜ୍ୟରେ ରହନ୍ତି?", "Which state do you live in?")
    val qDistrict get() = t("आपका ज़िला कौन सा है?", "ଆପଣଙ୍କ ଜିଲ୍ଲା କେଉଁଟି?", "Which district are you in?")
    val qVillage get() = t("आपके गाँव या शहर का नाम क्या है?", "ଆପଣଙ୍କ ଗାଁ ବା ସହରର ନାମ କଣ?", "What is the name of your village or town?")
    val villageLabel get() = t("गाँव या शहर", "ଗାଁ ବା ସହର", "Village or town")
    val qPinIfKnown get() = t(
        "पिन कोड पता हो तो बताइए। नहीं पता, तो कोई बात नहीं।",
        "ପିନ୍ କୋଡ୍ ଜାଣିଥିଲେ କୁହନ୍ତୁ। ନ ଜାଣିଲେ କିଛି ଅସୁବିଧା ନାହିଁ।",
        "If you know your PIN code, say it. If not, that's fine.",
    )
    val qPinShort get() = t("पिन कोड पता है?", "ପିନ୍ କୋଡ୍ ଜାଣିଛନ୍ତି କି?", "Do you know your PIN code?")
    val pinNotNeeded get() = t("नहीं पता, तो कोई बात नहीं।", "ନ ଜାଣିଲେ କିଛି ଅସୁବିଧା ନାହିଁ।", "If not, that's fine.")
    val dontKnow get() = t("पता नहीं", "ଜାଣିନି", "I don't know")
    fun foundPlace(place: String): String = tp("मिल गया: $place", "ମିଳିଗଲା: $place", "Found it: $place", "Found it: {0}", place)
    val placeNotFoundAsk get() = t(
        "जगह नहीं मिली। कोई बात नहीं, चलिए आपसे पूछ लेते हैं।",
        "ଜାଗା ମିଳିଲା ନାହିଁ। କିଛି ଅସୁବିଧା ନାହିଁ, ଆପଣଙ୍କୁ ପଚାରି ନେଉଛୁ।",
        "Couldn't find your place. That's fine, let's ask you instead.",
    )
    val qPin get() = t("आपका पिन कोड क्या है? इसमें 6 अंक होते हैं।", "ଆପଣଙ୍କ ପିନ୍ କୋଡ୍ କଣ? ଏଥିରେ 6ଟି ଅଙ୍କ ଥାଏ।", "What is your PIN code? It has 6 digits.")
    val skip get() = t("अभी छोड़ें", "ଏବେ ଛାଡ଼ନ୍ତୁ", "Skip for now")
    val speakAnswer get() = t("दबाएं और जवाब बोलें", "ଦବାଇ ଉତ୍ତର କୁହନ୍ତୁ", "Tap and say your answer")
    val hearAgain get() = t("फिर से सुनें", "ପୁଣି ଶୁଣନ୍ତୁ", "Hear again")
    val adultsOnly get() = t("यह ऐप 18 साल और उससे ज़्यादा उम्र के लोगों के लिए है।", "ଏହି ଆପ୍ 18 ବର୍ଷ ଓ ତାଠାରୁ ଅଧିକ ବୟସର ଲୋକଙ୍କ ପାଇଁ।", "This app is for adults, 18 years and above.")
    val pinOtherState get() = t("यह पिन कोड किसी दूसरे राज्य का लगता है। कृपया जाँच लें।", "ଏହି ପିନ୍ କୋଡ୍ ଅନ୍ୟ ରାଜ୍ୟର ପରି ଲାଗୁଛି। ଦୟାକରି ଯାଞ୍ଚ କରନ୍ତୁ।", "This PIN code looks like another state's. Please check it.")
    val pinSixDigits get() = t("6 अंक डालें", "6ଟି ଅଙ୍କ ଦିଅନ୍ତୁ", "Enter 6 digits")
    val nameLabel get() = t("नाम", "ନାମ", "Name")
    val ageLabel get() = t("उम्र", "ବୟସ", "Age")
    val districtLabel get() = t("ज़िला", "ଜିଲ୍ଲା", "District")
    val pinLabel get() = t("पिन कोड", "ପିନ୍ କୋଡ୍", "PIN code")
    val notGiven get() = t("नहीं दिया", "ଦିଆଯାଇନି", "Not given")
    val modelTitle get() = t("समझदार मॉडल (चाहें तो)", "ସ୍ମାର୍ଟ ମଡେଲ୍ (ଇଚ୍ଛାଧୀନ)", "Smart model (optional)")
    fun modelBody(mb: Long) = tp(
        "यह ऐप को अधूरी या साफ़ न सुनी बात समझने में मदद करता है। करीब $mb MB, Wi-Fi पर बेहतर। इसके बिना भी ऐप चलता है।",
        "ଏହା ଆପ୍‌କୁ ଅସ୍ପଷ୍ଟ କଥା ବୁଝିବାରେ ସାହାଯ୍ୟ କରେ। ପ୍ରାୟ $mb MB, Wi-Fi ରେ ଭଲ। ଏହା ବିନା ମଧ୍ୟ ଆପ୍ ଚାଲେ।",
        "It helps the app understand unclear sentences. About $mb MB, best on Wi-Fi. The app works without it.",
        "It helps the app understand unclear sentences. About {0} MB, best on Wi-Fi. The app works without it.", mb,
    )
    val later get() = t("बाद में", "ପରେ", "Later")
    val waitForModel get() = t(
        "कृपया रुकें: समझदार मॉडल डाउनलोड हो रहा है। पूरा होने पर आगे बढ़ें।",
        "ଦୟାକରି ଅପେକ୍ଷା କରନ୍ତୁ: ସ୍ମାର୍ଟ ମଡେଲ୍ ଡାଉନଲୋଡ୍ ହେଉଛି। ଶେଷ ହେଲେ ଆଗକୁ ଯାଆନ୍ତୁ।",
        "Please wait: the smart model is downloading. You can go on when it is done.",
    )
    val myDetails get() = t("मेरी जानकारी", "ମୋ ବିବରଣୀ", "My details")
    val changeDetails get() = t("जानकारी बदलें", "ବିବରଣୀ ବଦଳାନ୍ତୁ", "Change my details")
    val showSetupAgain get() = t("शुरुआती सेटअप फिर दिखाएं", "ଆରମ୍ଭ ସେଟଅପ୍ ପୁଣି ଦେଖାନ୍ତୁ", "Show setup again")
    val qPhoto get() = t("अपनी फोटो लें", "ଆପଣଙ୍କ ଫଟୋ ନିଅନ୍ତୁ", "Take your photo")
    val photoHint get() = t(
        "फोन को अपने चेहरे के सामने रखें और सेल्फ़ी लें। फोटो सिर्फ़ इसी फोन में रहती है।",
        "ଫୋନ୍‌କୁ ମୁହଁ ସାମ୍ନାରେ ଧରି ସେଲ୍ଫି ନିଅନ୍ତୁ। ଫଟୋ କେବଳ ଏହି ଫୋନ୍‌ରେ ରହେ।",
        "Hold the phone in front of your face and take a selfie. The photo stays only on this phone.",
    )
    val openCamera get() = t("कैमरा खोलें", "କ୍ୟାମେରା ଖୋଲନ୍ତୁ", "Open camera")
    val takeAgain get() = t("फिर से लें", "ପୁଣି ନିଅନ୍ତୁ", "Take again")
    val photoLabel get() = t("फोटो", "ଫଟୋ", "Photo")
    val profileTitle get() = t("मेरी प्रोफ़ाइल", "ମୋ ପ୍ରୋଫାଇଲ୍", "My profile")
    val cameraNeeded get() = t("स्कैन करने के लिए कैमरा की अनुमति चाहिए।", "ସ୍କାନ୍ କରିବା ପାଇଁ କ୍ୟାମେରା ଅନୁମତି ଦରକାର।", "Camera permission is needed to scan.")
    val torch get() = t("लाइट", "ଲାଇଟ୍", "Light")
    val notAadhaarQr get() = t(
        "यह आधार का QR कोड नहीं है। आधार कार्ड या पत्र पर बड़ा QR कोड स्कैन करें।",
        "ଏହା ଆଧାରର QR କୋଡ୍ ନୁହେଁ। ଆଧାର କାର୍ଡ କିମ୍ବା ଚିଠିର ବଡ଼ QR କୋଡ୍ ସ୍କାନ୍ କରନ୍ତୁ।",
        "This is not the Aadhaar QR code. Scan the big QR code on the Aadhaar card or letter.",
    )

    // ---- home
    val today get() = t("आज", "ଆଜି", "Today")
    val yesterday get() = t("कल", "ଗତକାଲି", "Yesterday")
    val dayBefore get() = t("परसों", "ପଅରଦିନ", "Day before")
    val amountInvalid get() = t("सिर्फ़ रकम लिखें, जैसे 450", "କେବଳ ଟଙ୍କା ଲେଖନ୍ତୁ, ଯେପରି 450", "Type only the amount, like 450")
    // Three kinds of money in: what the work is worth, what was taken early, and what was paid.
    // Said plainly so they are not mixed up; each line can be tapped to hear what it means.
    val earned get() = t("काम की कमाई", "କାମର ରୋଜଗାର", "Work earnings")
    val advance get() = t("एडवांस लिया", "ଆଡଭାନ୍ସ ନେଲେ", "Advance taken")
    val received get() = t("मजदूरी मिली", "ମଜୁରୀ ମିଳିଲା", "Wages received")
    // Four always-visible lines on the Talk (Home) slip, starting from ₹0 (no balance on Home).
    val homeIncome get() = t("कमाई", "ଆୟ", "Income")
    val homeExpenses get() = t("खर्च", "ଖର୍ଚ୍ଚ", "Expenses")
    val homeAdvances get() = t("एडवांस", "ଆଡଭାନ୍ସ", "Advances")
    val homeLoan get() = t("उधार / कर्ज", "ଉଧାର / ଋଣ", "Loan / Udhar")
    val explainExpenses get() = t(
        "खर्च: खाने, सफ़र, बिल या बाकी चीज़ों पर आपने जो पैसे खर्च किए।",
        "ଖର୍ଚ୍ଚ: ଖାଇବା, ଯାତ୍ରା, ବିଲ୍ ବା ଅନ୍ୟାନ୍ୟ ଜିନିଷରେ ଆପଣ ଯେତିକି ଟଙ୍କା ଖର୍ଚ୍ଚ କଲେ।",
        "Money you spent on food, travel, bills, or other things.",
    )
    val explainLoan get() = t(
        "उधार या कर्ज: दोस्तों, परिवार या किसी और से लिया या दिया गया उधार।",
        "ଉଧାର ବା ଋଣ: ସାଙ୍ଗ, ପରିବାର ବା ଅନ୍ୟ କାହାଠାରୁ ନେଇଥିବା ବା ଦେଇଥିବା ଉଧାର।",
        "Personal loans taken from or given to friends, family, or others.",
    )
    val muteSpeaker get() = t("आवाज़ बंद करें", "ସ୍ୱର ବନ୍ଦ କରନ୍ତୁ", "Mute speaker")
    val unmuteSpeaker get() = t("आवाज़ चालू करें", "ସ୍ୱର ଚାଲୁ କରନ୍ତୁ", "Unmute speaker")
    val languageChanged get() = t("भाषा हिंदी में बदल गई है।", "ଭାଷା ଓଡ଼ିଆକୁ ବଦଳିଗଲା।", "Language changed to English.")
    fun updateFoundAsk(version: String) = tp(
        "नया वर्ज़न $version उपलब्ध है। क्या अभी डाउनलोड करें? हाँ या नहीं बोलिए।",
        "ନୂଆ ଭର୍ସନ୍ $version ଆସିଛି। ଏବେ ଡାଉନଲୋଡ୍ କରିବି କି? ହଁ ବା ନା କୁହନ୍ତୁ।",
        "Version $version is available. Shall I download it now? Say yes or no.",
        "Version {0} is available. Shall I download it now? Say yes or no.",
        version,
    )
    val explainEarned get() = t(
        "काम की कमाई: आपके किए काम का पैसा, चाहे अभी मिला हो या नहीं।",
        "କାମର ରୋଜଗାର: ଆପଣ କରିଥିବା କାମର ଟଙ୍କା, ଏବେ ମିଳିଥାଉ କି ନଥାଉ।",
        "Work earnings: the money for the work you did, paid or not yet paid.",
    )
    val explainAdvance get() = t(
        "एडवांस लिया: काम का पैसा मिलने से पहले लिया गया पैसा।",
        "ଆଡଭାନ୍ସ ନେଲେ: କାମର ଟଙ୍କା ମିଳିବା ପୂର୍ବରୁ ନେଇଥିବା ଟଙ୍କା।",
        "Advance taken: money you took early, before your wages were paid.",
    )
    val explainReceived get() = t(
        "मजदूरी मिली: जो पैसा ठेकेदार ने आपको सच में हाथ में दिया।",
        "ମଜୁରୀ ମିଳିଲା: ଠିକାଦାର ଆପଣଙ୍କ ହାତରେ ପ୍ରକୃତରେ ଦେଇଥିବା ଟଙ୍କା।",
        "Wages received: the money the contractor actually put in your hand.",
    )
    val spent get() = t("खर्च", "ଖର୍ଚ୍ଚ", "Spent")
    /** Income minus spending ([Totals.balancePaise]). */
    val due get() = t("जेब में पैसे", "ପକେଟରେ ଟଙ୍କା", "Money in pocket")
    /** Work done but not paid yet, wages and advances taken off ([Totals.owedPaise]). */
    val stillOwed get() = t("अभी मिलना बाकी", "ଏବେ ମିଳିବା ବାକି", "Still owed to you")
    val allDates get() = t("सभी तारीख़ें", "ସବୁ ତାରିଖ", "All dates")
    val pickDate get() = t("तारीख़ चुनें", "ତାରିଖ ବାଛନ୍ତୁ", "Pick date")
    val fromBillPhoto get() = t("बिल / पर्ची की फोटो से", "ବିଲ୍ / ସ୍ଲିପ୍ ଫଟୋରୁ", "From bill photo")
    val tapAndSpeak get() = t("माइक दबाइए और अपनी कमाई या खर्च बताइए", "ମାଇକ୍ ଦବାନ୍ତୁ ଓ ନିଜର ରୋଜଗାର ବା ଖର୍ଚ୍ଚ କୁହନ୍ତୁ", "Press the mic and tell me your earnings or spending")
    val listening get() = t("सुन रही हूँ… बोलिए", "ଶୁଣୁଛି… କୁହନ୍ତୁ", "Listening… speak now")
    val thinking get() = t("समझ रही हूँ…", "ବୁଝୁଛି…", "Understanding…")
    val tapToStop get() = t("रोकने के लिए दबाइए", "ବନ୍ଦ କରିବାକୁ ଦବାନ୍ତୁ", "Press to stop")
    val scanBill get() = t("बिल / पर्ची की फोटो", "ବିଲ୍ / ସ୍ଲିପ୍ ଫଟୋ", "Scan bill / advance slip")
    val typeInstead get() = t("लिखकर डालें", "ଲେଖି ଦିଅନ୍ତୁ", "Type instead")
    val typeHint get() = t("जैसे: 120 पीस, 5 रुपये रेट, 300 एडवांस", "ଯେପରି: 120 ପିସ୍, 5 ଟଙ୍କା ଦର, 300 ଆଡଭାନ୍ସ", "e.g. 120 pieces, rate 5 rupees, 300 advance")
    val tabHome get() = t("होम", "ହୋମ୍", "Home")
    /** The first tab: where the worker talks to the app (a mic picture). */
    val tabTalk get() = t("बातचीत", "କଥାବାର୍ତ୍ତା", "Talk")
    val tabLedger get() = t("खाता", "ଖାତା", "Ledger")
    /** The totals tab, called hisaab in every language (a ₹ picture). */
    val tabSummary get() = t("हिसाब", "ହିସାବ", "Hisaab")
    val tabWage get() = t("मजदूरी व मदद", "ମଜୁରୀ ଓ ସାହାଯ୍ୟ", "Wage & Help")
    val micPermission get() = t("बोलकर हिसाब लिखने के लिए माइक की अनुमति दें।", "କହି ହିସାବ ଲେଖିବାକୁ ମାଇକ୍ ଅନୁମତି ଦିଅନ୍ତୁ।", "Allow the microphone to log entries by voice.")
    val notUnderstood get() = t("माफ़ कीजिए, ठीक से समझ नहीं आया। एक बार फिर बोलिए।", "କ୍ଷମା କରିବେ, ବୁଝିପାରିଲି ନାହିଁ। ଆଉ ଥରେ କୁହନ୍ତୁ।", "Sorry, I didn't catch that. Please say it once more.")
    val noSpeechEngine get() = t("आवाज़ पैक नहीं है। सेटिंग में डाउनलोड करें या लिखकर डालें।", "ଭଏସ୍ ପ୍ୟାକ୍ ନାହିଁ। ସେଟିଂରେ ଡାଉନଲୋଡ୍ କରନ୍ତୁ କିମ୍ବା ଲେଖି ଦିଅନ୍ତୁ।", "No voice pack yet. Download it in Settings, or type the entry.")

    val heardNothing get() = t("कुछ सुनाई नहीं दिया। माइक दबाकर फोन के पास बोलिए।", "କିଛି ଶୁଣାଗଲା ନାହିଁ। ମାଇକ୍ ଦବାଇ ଫୋନ୍ ପାଖରେ କୁହନ୍ତୁ।", "I didn't hear anything. Press the mic and speak close to the phone.")
    val micFailed get() = t("माइक चालू नहीं हुआ। माइक इस्तेमाल करने वाले दूसरे ऐप बंद करके फिर कोशिश करें।", "ମାଇକ୍ ଚାଲୁ ହେଲା ନାହିଁ। ମାଇକ୍ ବ୍ୟବହାର କରୁଥିବା ଅନ୍ୟ ଆପ୍ ବନ୍ଦ କରି ପୁଣି ଚେଷ୍ଟା କରନ୍ତୁ।", "The microphone did not start. Close other apps using it and try again.")
    val voiceFailed get() = t("आवाज़ समझने में दिक्कत आई। फिर से कोशिश करें या लिखकर डालें।", "ସ୍ୱର ବୁଝିବାରେ ଅସୁବିଧା ହେଲା। ପୁଣି ଚେଷ୍ଟା କରନ୍ତୁ କିମ୍ବା ଲେଖି ଦିଅନ୍ତୁ।", "Something went wrong understanding your voice. Try again, or type instead.")
    val lastProblemLabel get() = t("पिछली दिक्कत (जाँच के लिए)", "ପୂର୍ବ ଅସୁବିଧା (ଯାଞ୍ଚ ପାଇଁ)", "Last problem (for testing)")

    // ---- edit, undo, backup, downloads
    val editEntry get() = t("बदलें", "ବଦଳାନ୍ତୁ", "Change entry")
    val change get() = t("बदलें", "ବଦଳାନ୍ତୁ", "Change")
    val entryRemoved get() = t("हटा दिया", "ହଟାଗଲା", "Entry removed")
    val undo get() = t("वापस लाएं", "ଫେରାନ୍ତୁ", "Undo")
    val earlierDay get() = t("पिछला दिन", "ପୂର୍ବ ଦିନ", "Earlier day")
    val laterDay get() = t("अगला दिन", "ପର ଦିନ", "Later day")
    val backupTitle get() = t("बैकअप (हिसाब की कॉपी)", "ବ୍ୟାକଅପ୍ (ହିସାବର କପି)", "Backup")
    val backupBody get() = t(
        "फोन खो जाए या बदलें तो हिसाब भी चला जाता है। एक कॉपी सेव करें (जैसे WhatsApp पर खुद को भेजें) और नए फोन पर वापस लाएं।",
        "ଫୋନ୍ ହଜିଗଲେ କିମ୍ବା ବଦଳାଇଲେ ହିସାବ ମଧ୍ୟ ଚାଲିଯାଏ। ଗୋଟିଏ କପି ସେଭ୍ କରନ୍ତୁ (ଯେପରି WhatsApp ରେ ନିଜକୁ ପଠାନ୍ତୁ) ଏବଂ ନୂଆ ଫୋନ୍‌ରେ ଫେରାନ୍ତୁ।",
        "If this phone is lost or changed, your records go with it. Save a copy (for example, send it to yourself on WhatsApp) and restore it on the new phone.",
    )
    val saveBackup get() = t("कॉपी सेव करें", "କପି ସେଭ୍ କରନ୍ତୁ", "Save a copy")
    val restoreBackup get() = t("कॉपी से वापस लाएं", "କପିରୁ ଫେରାନ୍ତୁ", "Restore from a copy")
    fun restored(n: Int) = tp("$n हिसाब जोड़े गए", "$n ଟି ହିସାବ ଯୋଡ଼ାଗଲା", "$n records added", "{0} records added", n)
    val restoreFailed get() = t("यह हिसाब साथी की कॉपी नहीं है।", "ଏହା ହିସାବ ସାଥୀର କପି ନୁହେଁ।", "This file is not a HisaabSaathi copy.")
    fun notEnoughSpace(mb: Long) = tp(
        "फोन में जगह कम है। $mb MB खाली करके फिर कोशिश करें।", "ଫୋନ୍‌ରେ ଜାଗା କମ୍। $mb MB ଖାଲି କରି ପୁଣି ଚେଷ୍ଟା କରନ୍ତୁ।",
        "Not enough space on the phone. Free $mb MB and try again.", "Not enough space on the phone. Free {0} MB and try again.", mb,
    )
    val waitingForInternet get() = t("इंटरनेट का इंतज़ार…", "ଇଣ୍ଟରନେଟ୍ ଅପେକ୍ଷା…", "Waiting for internet…")

    // ---- help improve the app (asked at setup; changed in Settings)
    val improveTitle get() = t("ऐप को बेहतर बनाने में मदद", "ଆପ୍‌କୁ ଉନ୍ନତ କରିବାରେ ସାହାଯ୍ୟ", "Help improve the app")
    val shareTitle get() = t("हिसाब साथी को बेहतर बनाने में मदद करेंगे?", "ହିସାବ ସାଥୀକୁ ଉନ୍ନତ କରିବାରେ ସାହାଯ୍ୟ କରିବେ?", "Help improve HisaabSaathi?")
    /** The consent question, shown and read aloud at setup. Says plainly what is kept, where it goes, and how to stop. */
    val shareBody get() = t(
        "अगर आप हाँ कहें, तो जब भी आप ऐप से बोलेंगे या लिखेंगे, ऐप आपकी आवाज़, सुनी हुई बात, और जो उसने लिखा या जवाब दिया (रकम समेत) रख लेगा। यह सब Wi-Fi पर हिसाब साथी टीम को भेजा जाएगा, आपके नाम या फोन नंबर के बिना, ताकि ऐप आप जैसे लोगों की बात बेहतर समझना सीखे। आपका हिसाब इसी फोन में रहेगा। आप कभी भी सेटिंग में इसे बंद कर सकते हैं या भेजा हुआ मिटा सकते हैं। साथ ही हर हफ्ते कितनी एंट्री सेव हुईं और ऐप ने कितनी बार गलत समझा, ये सिर्फ गिनती भेजी जाएगी।",
        "ଆପଣ ହଁ କହିଲେ, ଯେତେବେଳେ ଆପଣ ଆପ୍ ସହ କଥା ହେବେ କିମ୍ବା ଲେଖିବେ, ଆପ୍ ଆପଣଙ୍କ ସ୍ୱର, ଶୁଣିଥିବା କଥା, ଏବଂ ଯାହା ଲେଖିଲା କିମ୍ବା ଉତ୍ତର ଦେଲା (ଟଙ୍କା ସହିତ) ରଖିବ। ଏସବୁ Wi-Fi ରେ ହିସାବ ସାଥୀ ଟିମ୍‌କୁ ପଠାଯିବ, ଆପଣଙ୍କ ନାମ କିମ୍ବା ଫୋନ୍ ନମ୍ବର ବିନା, ଯାହାଦ୍ୱାରା ଆପ୍ ଆପଣଙ୍କ ପରି ଲୋକଙ୍କ କଥା ଭଲ ଭାବେ ବୁଝିବା ଶିଖିବ। ଆପଣଙ୍କ ହିସାବ ଏହି ଫୋନ୍‌ରେ ରହିବ। ଆପଣ ଯେକୌଣସି ସମୟରେ ସେଟିଂସ୍‌ରେ ଏହା ବନ୍ଦ କରିପାରିବେ କିମ୍ବା ପଠାଯାଇଥିବା ଲିଭାଇ ପାରିବେ। ସହିତ ପ୍ରତି ସପ୍ତାହରେ କେତେ ଏଣ୍ଟ୍ରି ସେଭ୍ ହେଲା ଓ ଆପ୍ କେତେ ଥର ଭୁଲ ବୁଝିଲା, କେବଳ ଏହି ଗଣନା ପଠାଯିବ।",
        "If you say yes, each time you speak or type to the app, it keeps your voice, the words it heard, and what it wrote down or answered, including amounts. It sends them over Wi-Fi to the HisaabSaathi team, without your name or phone number, so the app learns to understand people like you better. Your ledger stays on this phone. You can stop this, or delete what was sent, at any time in Settings. It also sends, each week, how many entries you saved and how often the app got them wrong: numbers only.",
    )
    val shareYes get() = t("हाँ, भेजें", "ହଁ, ପଠାନ୍ତୁ", "Yes, share")
    val shareNo get() = t("नहीं, धन्यवाद", "ନା, ଧନ୍ୟବାଦ", "No, thanks")
    val listen get() = t("सुनें", "ଶୁଣନ୍ତୁ", "Listen")
    val improveBody get() = t(
        "यह चालू हो तो आप ऐप से जो कहते हैं (आपकी आवाज़, सुनी हुई बात और ऐप का जवाब) Wi-Fi पर हिसाब साथी टीम को भेजा जाता है, आपके नाम के बिना, ताकि ऐप बेहतर समझे। आपका हिसाब इसी फोन में रहता है। साथ ही हर हफ्ते की गिनती: कितनी एंट्री सेव हुईं और ऐप ने कितनी बार गलत समझा।",
        "ଏହା ଚାଲୁ ଥିଲେ, ଆପଣ ଆପ୍‌କୁ ଯାହା କୁହନ୍ତି (ଆପଣଙ୍କ ସ୍ୱର, ଶୁଣିଥିବା କଥା ଓ ଆପ୍‌ର ଉତ୍ତର) Wi-Fi ରେ ହିସାବ ସାଥୀ ଟିମ୍‌କୁ ପଠାଯାଏ, ଆପଣଙ୍କ ନାମ ବିନା, ଯାହାଦ୍ୱାରା ଆପ୍ ଭଲ ବୁଝିବ। ଆପଣଙ୍କ ହିସାବ ଏହି ଫୋନ୍‌ରେ ରହେ। ସହିତ ପ୍ରତି ସପ୍ତାହର ଗଣନା: କେତେ ଏଣ୍ଟ୍ରି ସେଭ୍ ହେଲା ଓ ଆପ୍ କେତେ ଥର ଭୁଲ ବୁଝିଲା।",
        "When this is on, what you say to the app (your voice, the words it heard and its answer) is sent over Wi-Fi to the HisaabSaathi team, without your name, so it learns to understand better. Your ledger stays on this phone. Also, each week, how many entries you saved and how often the app got them wrong (numbers only).",
    )
    val shareSwitch get() = t("मेरी आवाज़ और सवाल भेजें", "ମୋ ସ୍ୱର ଓ ପ୍ରଶ୍ନ ପଠାନ୍ତୁ", "Share my voice and questions")
    fun shareWaiting(n: Int) = tp("$n भेजने बाकी", "$n ଟି ପଠାଇବା ବାକି", "$n waiting to be sent", "{0} waiting to be sent", n)
    fun shareSent(n: Int) = tp("अब तक $n भेजे", "ଏ ପର୍ଯ୍ୟନ୍ତ $n ଟି ପଠାଯାଇଛି", "$n sent so far", "{0} sent so far", n)
    val sendNow get() = t("अभी भेजें", "ଏବେ ପଠାନ୍ତୁ", "Send now")
    val sendingNow get() = t("भेज रहे हैं…", "ପଠାଯାଉଛି…", "Sending…")
    val sentNow get() = t("भेज दिया गया।", "ପଠାଗଲା।", "Sent.")
    val sendFailed get() = t(
        "अभी नहीं भेजा जा सका। इंटरनेट मिलने पर अपने आप भेजेंगे।",
        "ଏବେ ପଠାଇ ହେଲା ନାହିଁ। ଇଣ୍ଟରନେଟ୍ ମିଳିଲେ ଆପେ ପଠାଯିବ।",
        "Could not send now. Will try again when online.",
    )
    val copiedToClipboard get() = t("कॉपी हो गया", "କପି ହେଲା", "Copied")
    val erasedAllDone get() = t("सारा हिसाब मिटा दिया गया।", "ସବୁ ହିସାବ ଲିଭାଗଲା।", "All records erased.")
    val deleteShared get() = t("फोन पर बाकी रिकॉर्डिंग हटाएं", "ଫୋନ୍‌ରେ ବାକି ରେକର୍ଡିଂ ହଟାନ୍ତୁ", "Clear waiting recordings")
    val deleteSharedQ get() = t(
        "इस फोन पर भेजने के लिए बाकी रिकॉर्डिंग हटा दें? पहले भेजी जा चुकी रिकॉर्डिंग नहीं हटेंगी।",
        "ଏହି ଫୋନ୍‌ରେ ପଠାଇବାକୁ ବାକି ଥିବା ରେକର୍ଡିଂ ହଟାଇବେ କି? ଆଗରୁ ପଠାଯାଇଥିବା ରେକର୍ଡିଂ ହଟିବ ନାହିଁ।",
        "Clear recordings waiting on this phone? Already uploaded recordings will not be deleted.",
    )
    val deleteSharedDone get() = t("फोन पर बाकी रिकॉर्डिंग हटा दी गईं।", "ଫୋନ୍‌ରେ ବାକି ଥିବା ରେକର୍ଡିଂ ହଟାଇ ଦିଆଗଲା।", "Waiting recordings cleared from this phone.")
    fun voicePackDownloading(pct: Int): String = tp("आवाज़ पैक अभी डाउनलोड हो रहा है ($pct%)। थोड़ा रुकिए, या लिखकर डालें।", "ଭଏସ୍ ପ୍ୟାକ୍ ଏବେ ଡାଉନଲୋଡ୍ ହେଉଛି ($pct%)। ଟିକେ ଅପେକ୍ଷା କରନ୍ତୁ, କିମ୍ବା ଲେଖି ଦିଅନ୍ତୁ।", "The voice pack is still downloading ($pct%). Please wait, or type instead.", "The voice pack is still downloading ({0}%). Please wait, or type instead.", pct)

    // ---- confirm
    val youSaid get() = t("आपने कहा", "ଆପଣ କହିଲେ", "You said")
    val isThisRight get() = t("क्या यह सही है?", "ଏହା ଠିକ୍ କି?", "Is this right?")
    val pleaseCheck get() = t("कृपया ध्यान से देखें", "ଦୟାକରି ଭଲଭାବେ ଦେଖନ୍ତୁ", "Please check carefully")
    val save get() = t("सही है, सेव करें", "ଠିକ୍ ଅଛି, ସେଭ୍ କରନ୍ତୁ", "Correct, save")
    val fixByVoice get() = t("गलत है, फिर बोलें", "ଭୁଲ୍ ଅଛି, ପୁଣି କୁହନ୍ତୁ", "Wrong, say it again")
    val saved get() = t("हिसाब में लिख लिया", "ହିସାବରେ ଲେଖିଦେଲୁ", "Written in your ledger")
    val playAgain get() = t("फिर सुनें", "ପୁଣି ଶୁଣନ୍ତୁ", "Play again")
    val amountLabel get() = t("रकम (₹)", "ରାଶି (₹)", "Amount (₹)")

    // ---- ledger / reports
    val noEntries get() = t("अभी कुछ नहीं लिखा है", "ଏବେ କିଛି ଲେଖାଯାଇନି", "Nothing written down yet")
    val deleteEntryQ get() = t("यह लाइन हटा दें?", "ଏହି ଧାଡ଼ି ହଟାଇଦେବେ?", "Remove this line?")
    val readAloud get() = t("हिसाब सुनाएं", "ହିସାବ ଶୁଣାନ୍ତୁ", "Read aloud")
    val exportPdf get() = t("PDF बनाएं / भेजें", "PDF ତିଆରି / ପଠାନ୍ତୁ", "Export PDF / share")
    val savingsGoal get() = t("बचत का लक्ष्य", "ସଞ୍ଚୟ ଲକ୍ଷ୍ୟ", "Savings goal")
    val setGoal get() = t("लक्ष्य तय करें", "ଲକ୍ଷ୍ୟ ଠିକ୍ କରନ୍ତୁ", "Set a goal")
    val goalMonthly get() = t("हर महीने कितना बचाना है? (₹)", "ପ୍ରତି ମାସ କେତେ ସଞ୍ଚୟ କରିବେ? (₹)", "How much to save each month? (₹)")
    val daysWorked get() = t("काम के दिन", "କାମ ଦିନ", "Days worked")
    val inHand get() = t("हाथ में बचा", "ହାତରେ ବଳିଲା", "Left in hand")
    fun periodName(p: QueryPeriod): String = when (p) {
        QueryPeriod.DAY -> t("आज", "ଆଜି", "Today")
        QueryPeriod.WEEK -> t("हफ्ता", "ସପ୍ତାହ", "Week")
        QueryPeriod.MONTH -> t("महीना", "ମାସ", "Month")
        QueryPeriod.YEAR -> t("साल", "ବର୍ଷ", "Year")
        QueryPeriod.YESTERDAY -> yesterday
        QueryPeriod.LAST_WEEK -> t("पिछला हफ्ता", "ଗତ ସପ୍ତାହ", "Last week")
        QueryPeriod.LAST_MONTH -> t("पिछला महीना", "ଗତ ମାସ", "Last month")
    }

    // ---- wage & help
    val minWageTitle get() = t("सरकारी न्यूनतम मजदूरी", "ସରକାରୀ ସର୍ବନିମ୍ନ ମଜୁରୀ", "Official minimum wage")
    val centralRates get() = t("केंद्र सरकार की दरें (इस राज्य की दरें अभी ऐप में नहीं हैं)", "କେନ୍ଦ୍ର ସରକାରଙ୍କ ଦର (ଏହି ରାଜ୍ୟର ଦର ଏବେ ଆପ୍‌ରେ ନାହିଁ)", "Central government rates (this state's rates are not in the app yet)")
    val perDay get() = t("प्रति दिन", "ପ୍ରତି ଦିନ", "per day")
    val effectiveFrom get() = t("लागू", "ଲାଗୁ", "Effective")
    val source get() = t("स्रोत", "ଉତ୍ସ", "Source")
    val yourAverage get() = t("आपकी औसत रोज़ की कमाई (पिछले 30 दिन)", "ଆପଣଙ୍କ ହାରାହାରି ଦୈନିକ ରୋଜଗାର (ଗତ 30 ଦିନ)", "Your average daily earning (last 30 days)")
    val wageDataNote get() = t(
        "ये दरें पुरानी हो सकती हैं। अपने श्रम कार्यालय या यूनियन से पक्का करें।",
        "ଏହି ଦର ପୁରୁଣା ହୋଇଥାଇପାରେ। ନିଜ ଶ୍ରମ କାର୍ଯ୍ୟାଳୟ କିମ୍ବା ୟୁନିଅନ୍‌ରୁ ନିଶ୍ଚିତ କରନ୍ତୁ।",
        "These rates may be out of date. Confirm with your labour office or union.",
    )
    val photoWhat get() = t("यह किस चीज़ की फोटो है?", "ଏହା କାହାର ଫଟୋ?", "What is this a photo of?")
    fun photoKindName(k: PhotoKind): String = when (k) {
        PhotoKind.BILL -> t("बिल या रसीद", "ବିଲ୍ ବା ରସିଦ", "Bill or receipt")
        PhotoKind.ADVANCE -> t("एडवांस की पर्ची", "ଆଡଭାନ୍ସ ସ୍ଲିପ୍", "Advance slip")
        PhotoKind.LOAN -> t("उधार / लोन का कागज़", "ଋଣ / ଲୋନ୍ କାଗଜ", "Loan paper")
        PhotoKind.SALARY -> t("वेतन / मजदूरी की पर्ची", "ଦରମା / ମଜୁରୀ ସ୍ଲିପ୍", "Salary or wage slip")
        PhotoKind.BANK -> t("बैंक स्टेटमेंट या पासबुक", "ବ୍ୟାଙ୍କ ଷ୍ଟେଟମେଣ୍ଟ ବା ପାସବୁକ୍", "Bank statement or passbook")
        PhotoKind.OTHER -> t("कोई और कागज़", "ଅନ୍ୟ କାଗଜ", "Other paper")
    }
    val photosTitle get() = t("फोटो और कागज़", "ଫଟୋ ଓ କାଗଜ", "Photos and papers")
    val photoKept get() = t("फोटो आपके कागज़ों में रख ली गई।", "ଫଟୋ ଆପଣଙ୍କ କାଗଜ ସହିତ ରଖାଗଲା।", "Photo kept with your papers.")
    val photoNoAmount get() = t("रकम पढ़ी नहीं जा सकी। कृपया लिख दें।", "ଟଙ୍କା ପଢ଼ି ହେଲା ନାହିଁ। ଦୟାକରି ଲେଖନ୍ତୁ।", "I could not read the amount. Please type it.")
    val viewPhoto get() = t("फोटो देखें", "ଫଟୋ ଦେଖନ୍ତୁ", "See photo")
    val deletePhotoQ get() = t("यह फोटो हटाएं?", "ଏହି ଫଟୋ ହଟାଇବେ?", "Delete this photo?")
    val addPhoto get() = t("फोटो लें", "ଫଟୋ ନିଅନ୍ତୁ", "Take a photo")
    val fromGallery get() = t("गैलरी से चुनें", "ଗ୍ୟାଲେରୀରୁ ବାଛନ୍ତୁ", "From gallery")
    val photosEmpty get() = t("बिल, पर्ची, पासबुक की फोटो यहाँ दिखेंगी।", "ବିଲ୍, ସ୍ଲିପ୍, ପାସବୁକ୍‌ର ଫଟୋ ଏଠାରେ ଦେଖାଯିବ।", "Photos of bills, slips and passbooks show here.")
    val outsideCities get() = t("छोटे शहरों और गाँवों की दरें", "ଛୋଟ ସହର ଓ ଗାଁର ଦର", "Rates for small towns and villages")
    fun cityRate(skill: String, paise: Long): String = rupees(paise).let {
        tp("बड़े शहरों में $skill काम की न्यूनतम मजदूरी ज़्यादा है: $it प्रति दिन।", "ବଡ଼ ସହରରେ $skill କାମର ସର୍ବନିମ୍ନ ମଜୁରୀ ଅଧିକ: ଦିନକୁ $it।",
            "In big cities the minimum for $skill work is higher: $it a day.", "In big cities the minimum for {0} work is higher: {1} a day.", skill, it)
    }
    val wageNotChecked get() = t("ये आंकड़े अभी सरकारी सूचना से मिलाए नहीं गए हैं।", "ଏହି ଅଙ୍କ ଏବେ ସରକାରୀ ବିଜ୍ଞପ୍ତି ସହ ମିଳାଯାଇ ନାହିଁ।", "These figures are not yet checked against the government notice.")
    val validUntil get() = t("कब तक", "କେବେ ପର୍ଯ୍ୟନ୍ତ", "Valid until")
    val notEnoughData get() = t("तुलना के लिए पहले कुछ दिन का काम दर्ज करें।", "ତୁଳନା ପାଇଁ ଆଗେ କିଛି ଦିନର କାମ ଲେଖନ୍ତୁ।", "Log a few days of work to compare.")
    val evidenceTitle get() = t("सबूत फ़ाइल", "ପ୍ରମାଣ ଫାଇଲ୍", "Evidence pack")
    val evidenceBody get() = t(
        "यूनियन, श्रम कार्यालय या बैंक के लिए आपका पूरा रिकॉर्ड। आप भेजेंगे तभी जाएगा।",
        "ୟୁନିଅନ୍, ଶ୍ରମ କାର୍ଯ୍ୟାଳୟ କିମ୍ବା ବ୍ୟାଙ୍କ ପାଇଁ ଆପଣଙ୍କ ସମ୍ପୂର୍ଣ୍ଣ ରେକର୍ଡ। ଆପଣ ପଠାଇଲେ ହିଁ ଯିବ।",
        "Your full record for a union, labour office or bank. It only leaves the phone when you send it.",
    )
    val exportEvidence get() = t("सबूत फ़ाइल बनाएं", "ପ୍ରମାଣ ଫାଇଲ୍ ତିଆରି କରନ୍ତୁ", "Create evidence pack")
    val recordIntact get() = t("रिकॉर्ड से छेड़छाड़ नहीं हुई", "ରେକର୍ଡରେ କୌଣସି ଛେଡ଼ଛାଡ଼ ହୋଇନାହିଁ", "Record has not been altered")
    val recordBroken get() = t("रिकॉर्ड में बदलाव मिला", "ରେକର୍ଡରେ ପରିବର୍ତ୍ତନ ମିଳିଲା", "Record shows a change")
    val atOrAbove get() = t("आपकी कमाई न्यूनतम मजदूरी के बराबर या ज़्यादा है।", "ଆପଣଙ୍କ ରୋଜଗାର ସର୍ବନିମ୍ନ ମଜୁରୀ ସହ ସମାନ କିମ୍ବା ଅଧିକ।", "Your earning is at or above the minimum wage.")

    // ---- settings / privacy
    val settings get() = t("सेटिंग", "ସେଟିଂ", "Settings")
    val language get() = t("भाषा", "ଭାଷା", "Language")
    val workState get() = t("काम का राज्य", "କାମର ରାଜ୍ୟ", "Work state")
    val reminders get() = t("रोज़ सुबह 7:55, दोपहर 3 और शाम 5:05 बजे याद दिलाएं", "ପ୍ରତିଦିନ ସକାଳ 7:55, ଅପରାହ୍ନ 3 ଓ ସନ୍ଧ୍ୟା 5:05ରେ ମନେ ପକାନ୍ତୁ", "Remind me daily at 7:55 AM, 3 PM and 5:05 PM")
    val moreSettings get() = t("और विकल्प", "ଆହୁରି ବିକଳ୍ପ", "More options")
    val speechPackTitle get() = t("आपकी आवाज़ समझने के लिए", "ଆପଣଙ୍କ ସ୍ୱର ବୁଝିବା ପାଇଁ", "To understand your voice")
    val modelPacks get() = t("ऑफ़लाइन पैक", "ଅଫ୍‌ଲାଇନ୍ ପ୍ୟାକ୍", "Offline packs")
    val smartPack get() = t("समझदार मॉडल: अधूरी बात भी समझने के लिए", "ସ୍ମାର୍ଟ ମଡେଲ୍: ଅଧା କଥା ବି ବୁଝିବା ପାଇଁ", "Smart model: understands sentences the app is unsure about")
    val addFromPhone get() = t("फोन से मॉडल फ़ाइल जोड़ें", "ଫୋନ୍‌ରୁ ମଡେଲ୍ ଫାଇଲ୍ ଯୋଡ଼ନ୍ତୁ", "Add model file from phone")
    val privacyTitle get() = t("आपका डेटा, आपके पास", "ଆପଣଙ୍କ ଡାଟା, ଆପଣଙ୍କ ପାଖରେ", "Your data stays with you")
    val privacyBody get() = t(
        "• आपका हिसाब इसी फोन में ताले (एन्क्रिप्शन) में रहता है।\n• आवाज़ फोन में ही समझी जाती है। ऐप को बेहतर बनाने के लिए आप ऐप से जो बोलते हैं उसकी रिकॉर्डिंग Wi-Fi पर टीम को जाती है; आपका नाम, फ़ोन नंबर या आधार कभी नहीं। इसे सेटिंग में बंद कर सकते हैं।\n• ठेकेदार या कंपनी आपका हिसाब नहीं देख सकते।\n• आप जब चाहें सब कुछ मिटा सकते हैं।",
        "• ଆପଣଙ୍କ ହିସାବ ଏହି ଫୋନ୍‌ରେ ତାଲା (ଏନକ୍ରିପ୍ସନ୍) ଭିତରେ ରହେ।\n• ସ୍ୱର ଫୋନ୍‌ରେ ହିଁ ବୁଝାଯାଏ। ଆପ୍ ଉନ୍ନତି ପାଇଁ ଆପଣ ଆପ୍‌କୁ ଯାହା କୁହନ୍ତି ତାହାର ରେକର୍ଡିଂ Wi-Fi ରେ ଟିମ୍‌କୁ ଯାଏ; ଆପଣଙ୍କ ନାମ, ଫୋନ୍ ନମ୍ବର କିମ୍ବା ଆଧାର କେବେ ନୁହେଁ। ସେଟିଂସ୍‌ରେ ଏହା ବନ୍ଦ କରିପାରିବେ।\n• ଠିକାଦାର କିମ୍ବା କମ୍ପାନୀ ଆପଣଙ୍କ ହିସାବ ଦେଖିପାରିବେ ନାହିଁ।\n• ଆପଣ ଚାହିଁଲେ ସବୁ ଲିଭାଇ ପାରିବେ।",
        "• Your records are kept encrypted on this phone only.\n• Your voice is understood on the phone. To improve the app, recordings of what you say to it go to the team over Wi-Fi; never your name, phone number or Aadhaar. You can turn this off in Settings.\n• No contractor or company can see your records.\n• You can erase everything whenever you want.",
    )
    val eraseAll get() = t("सारा हिसाब मिटाएं", "ସବୁ ହିସାବ ଲିଭାନ୍ତୁ", "Erase all records")
    val eraseAllQ get() = t("सारा हिसाब हमेशा के लिए मिट जाएगा। पक्का?", "ସବୁ ହିସାବ ସବୁଦିନ ପାଇଁ ଲିଭିଯିବ। ନିଶ୍ଚିତ?", "All records will be erased for ever. Are you sure?")

    // ---- reminders
    val reminderTitle get() = t("आज का हिसाब लिखा?", "ଆଜିର ହିସାବ ଲେଖିଲେ?", "Logged today's work?")
    val reminderBody get() = t("दबाएं और बोलकर काम, एडवांस या खर्च दर्ज करें।", "ଦବାଇ କହି କାମ, ଆଡଭାନ୍ସ କିମ୍ବା ଖର୍ଚ୍ଚ ଲେଖନ୍ତୁ।", "Tap and say your work, advance or expense.")


    // ---- simple questions and greetings
    val chatName get() = t("मैं हिसाब साथी हूँ। मैं आपकी कमाई, एडवांस और खर्च का हिसाब रखती हूँ।", "ମୁଁ ହିସାବ ସାଥୀ। ମୁଁ ଆପଣଙ୍କ ରୋଜଗାର, ଆଡଭାନ୍ସ ଓ ଖର୍ଚ୍ଚର ହିସାବ ରଖେ।", "I am HisaabSaathi. I keep track of your earnings, advances and expenses.")
    val chatGreeting get() = t("नमस्ते! अपनी कमाई, एडवांस, कर्ज या खर्च बताइए।", "ନମସ୍କାର! ନିଜର ରୋଜଗାର, ଆଡଭାନ୍ସ, ଋଣ କିମ୍ବା ଖର୍ଚ୍ଚ କୁହନ୍ତୁ।", "Hello! Tell me your earnings, advance, loan or expense.")
    val chatHelp get() = t("माइक दबाइए और बोलिए: कितना कमाया, कितना एडवांस या कर्ज लिया-दिया, या कितना खर्च हुआ। जैसे: 120 पीस, 5 रुपये रेट, 300 एडवांस। आप पूछ भी सकते हैं: इस हफ्ते कितना कमाया?", "ମାଇକ୍ ଦବାଇ କୁହନ୍ତୁ: କେତେ ରୋଜଗାର କଲେ, କେତେ ଆଡଭାନ୍ସ ବା ଋଣ ନେଲେ-ଦେଲେ, କିମ୍ବା କେତେ ଖର୍ଚ୍ଚ ହେଲା। ଯେପରି: 120 ପିସ୍, 5 ଟଙ୍କା ଦର, 300 ଆଡଭାନ୍ସ। ଆପଣ ପଚାରି ପାରିବେ: ଏହି ସପ୍ତାହରେ କେତେ ରୋଜଗାର ହେଲା?", "Tap the mic and say how much you worked, what advance you took, or what you spent. For example: 120 pieces, rate 5 rupees, 300 advance. You can also ask: how much did I earn this week?")
    val chatThanks get() = t("आपका स्वागत है।", "ଆପଣଙ୍କୁ ସ୍ୱାଗତ।", "You are welcome.")
    val chatHowAreYou get() = t("मैं ठीक हूँ। चलिए हिसाब लिखें?", "ମୁଁ ଭଲ ଅଛି। ଚାଲନ୍ତୁ ହିସାବ ଲେଖିବା?", "I am fine. Shall we note your records?")
    val chatMaker get() = t("मुझे Acxelin Labs ने मजदूर भाई-बहनों के लिए बनाया है।", "ମୋତେ Acxelin Labs ଶ୍ରମିକ ଭାଇ-ଭଉଣୀଙ୍କ ପାଇଁ ତିଆରି କରିଛି।", "Acxelin Labs made me for working people.")
    val chatPrivacy get() = t(
        "आपका हिसाब सिर्फ़ इसी फोन में ताले में रहता है। ठेकेदार या कंपनी इसे नहीं देख सकते। ऐप सुधारने के लिए आपकी कही बात की रिकॉर्डिंग हिसाब साथी टीम को जाती है, आपके नाम या फ़ोन नंबर के बिना। सेटिंग में इसे बंद कर सकते हैं।",
        "ଆପଣଙ୍କ ହିସାବ କେବଳ ଏହି ଫୋନ୍‌ରେ ତାଲା ଭିତରେ ରହେ। ଠିକାଦାର କିମ୍ବା କମ୍ପାନୀ ଦେଖିପାରିବେ ନାହିଁ। ଆପ୍ ଉନ୍ନତି ପାଇଁ ଆପଣଙ୍କ କଥାର ରେକର୍ଡିଂ ହିସାବ ସାଥୀ ଟିମ୍‌କୁ ଯାଏ, ଆପଣଙ୍କ ନାମ କିମ୍ବା ଫୋନ୍ ନମ୍ବର ବିନା। ସେଟିଂସ୍‌ରେ ଏହା ବନ୍ଦ କରିପାରିବେ।",
        "Your records stay locked on this phone only. No contractor or company can see them. To improve the app, recordings of what you say to it go to the HisaabSaathi team, without your name or phone number. You can turn this off in Settings.",
    )
    val chatBye get() = t("ठीक है, फिर मिलेंगे।", "ଠିକ୍ ଅଛି, ପୁଣି ଦେଖା ହେବ।", "All right, see you again.")
    val chatFallback get() = t("माफ़ कीजिए, यह मैं नहीं समझ पाई। मैं काम, एडवांस और खर्च का हिसाब रखती हूँ। ऐसे बोलिए: 500 रुपये मजदूरी मिली।", "ଏହା ମୁଁ ବୁଝିଲି ନାହିଁ। ମୁଁ କାମ, ଆଡଭାନ୍ସ ଓ ଖର୍ଚ୍ଚର ହିସାବ ରଖେ। ଏପରି କୁହନ୍ତୁ: 500 ଟଙ୍କା ମଜୁରୀ ମିଳିଲା।", "I did not understand that. I keep track of work, advances and expenses. Say it like this: got 500 rupees wages.")
    fun chatDate(date: String): String = tp("आज $date है।", "ଆଜି $date।", "Today is $date.", "Today is {0}.", date)

    fun chat(c: Chat, date: String): String = when (c) {
        Chat.MAKER -> chatMaker
        Chat.HOW_ARE_YOU -> chatHowAreYou
        Chat.NAME -> chatName
        Chat.PRIVACY -> chatPrivacy
        Chat.DATE -> chatDate(date)
        Chat.THANKS -> chatThanks
        Chat.BYE -> chatBye
        Chat.HELP -> chatHelp
        Chat.GREETING -> chatGreeting
    }

    // ---- formatting
    fun rupees(paise: Long): String =
        if (paise < 0) "-₹" + Money.formatGrouped(-paise) else "₹" + Money.formatGrouped(paise)

    private fun spokenRupees(paise: Long): String {
        if (paise < 0L) {
            val abs = Money.format(-paise)
            return tp("माइनस $abs रुपये", "ମାଇନସ୍ $abs ଟଙ୍କା", "minus $abs rupees", "minus {0} rupees", abs)
        }
        return tp("${Money.format(paise)} रुपये", "${Money.format(paise)} ଟଙ୍କା", "${Money.format(paise)} rupees", "{0} rupees", Money.format(paise))
    }

    private fun num(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else v.toString()

    val loanTakenLabel get() = t("उधार / कर्ज लिया", "ଋଣ ନେଲି", "Loan taken")
    val loanGivenLabel get() = t("उधार / कर्ज दिया", "ଋଣ ଦେଲି", "Loan given")
    val loansSectionTitle get() = t("उधार व कर्ज", "ଋଣ ଓ ଧାର", "Loans")
    val loanPersonLabel get() = t("व्यक्ति / दोस्त का नाम", "ବ୍ୟକ୍ତି / ସାଙ୍ଗଙ୍କ ନାମ", "Person / friend")

    fun typeName(type: EntryType): String = when (type) {
        EntryType.WORK -> t("काम", "କାମ", "Work")
        EntryType.ADVANCE -> advance
        EntryType.PAYMENT -> t("मजदूरी मिली", "ମଜୁରୀ ମିଳିଲା", "Wages received")
        EntryType.EXPENSE -> spent
        EntryType.LOAN_TAKEN -> loanTakenLabel
        EntryType.LOAN_GIVEN -> loanGivenLabel
        EntryType.SALE -> saleLabel
    }

    fun categoryName(c: ExpenseCategory): String = when (c) {
        ExpenseCategory.FOOD -> t("खाना", "ଖାଇବା", "Food")
        ExpenseCategory.TRAVEL -> t("आना-जाना", "ଯିବା-ଆସିବା", "Travel")
        ExpenseCategory.CLOTHES -> t("कपड़े", "ପୋଷାକ", "Clothes")
        ExpenseCategory.BILLS -> t("बिल व घर का सामान", "ବିଲ୍ ଓ ଘର ସାମଗ୍ରୀ", "Bills & household")
        ExpenseCategory.RENT -> t("किराया", "ଘରଭଡ଼ା", "Rent")
        ExpenseCategory.PHONE -> t("मोबाइल", "ମୋବାଇଲ୍", "Phone")
        ExpenseCategory.HEALTH -> t("दवा", "ଔଷଧ", "Health")
        ExpenseCategory.HOME -> t("घर भेजा", "ଘରକୁ ପଠାଇଲି", "Sent home")
        ExpenseCategory.FAMILY -> t("परिवार व पढ़ाई", "ପରିବାର ଓ ପାଠପଢ଼ା", "Family & school")
        ExpenseCategory.TOOLS -> t("औज़ार व मरम्मत", "ଯନ୍ତ୍ରପାତି ଓ ମରାମତି", "Tools & repair")
        ExpenseCategory.LOAN -> t("लोन की किस्त", "ଋଣ କିସ୍ତି", "Loan repayment")
        ExpenseCategory.OTHER -> t("अन्य", "ଅନ୍ୟ", "Other")
    }

    fun mealName(m: Meal): String = when (m) {
        Meal.BREAKFAST -> t("नाश्ता", "ଜଳଖିଆ", "Breakfast")
        Meal.LUNCH -> t("दोपहर का खाना", "ମଧ୍ୟାହ୍ନ ଭୋଜନ", "Lunch")
        Meal.SNACK -> t("शाम का नाश्ता", "ସନ୍ଧ୍ୟା ଜଳଖିଆ", "Evening snack")
        Meal.DINNER -> t("रात का खाना", "ରାତି ଖାଇବା", "Dinner")
    }

    private fun loanKindName(k: LoanKind): String = when (k) {
        LoanKind.CAR -> t("कार", "କାର", "Car")
        LoanKind.BIKE -> t("बाइक", "ବାଇକ୍", "Bike")
        LoanKind.PHONE -> t("फोन", "ଫୋନ୍", "Phone")
        LoanKind.HOUSE -> t("घर", "ଘର", "House")
        LoanKind.GOLD -> t("गोल्ड", "ସୁନା", "Gold")
        LoanKind.TRACTOR -> t("ट्रैक्टर", "ଟ୍ରାକ୍ଟର", "Tractor")
        LoanKind.GROUP -> t("समूह", "ଗୋଷ୍ଠୀ", "Group")
        LoanKind.FRIEND -> t("दोस्त", "ସାଙ୍ଗ", "Friend")
    }

    /** "बाइक लोन", "Gold loan"; "लोन" when it was not said what for. */
    fun loanName(k: LoanKind?): String =
        if (k == null) t("लोन", "ଋଣ", "Loan")
        else loanKindName(k).let { n -> tp("$n लोन", "$n ଋଣ", "$n loan", "{0} loan", n) }

    /** Translates known spending items and transliterates freeform items into [lang]. */
    fun localizeItem(raw: String): String = Items.localizeItem(raw, lang)

    /** Transliterates a person / contractor / site name into [lang]'s script when written in another script. */
    fun localizeName(raw: String): String = ScriptTranslit.convert(raw.trim(), lang)

    /** The short line under an entry: "समोसा, चाय · नाश्ता", "बाइक लोन", "राजू", "Shirt"; "" when nothing was said. */
    fun describe(detailCode: String): String {
        val d = Detail.decode(detailCode)
        val parts = ArrayList<String>()
        if (d.shift.isNotEmpty()) parts += d.shift
        if (d.contractor.isNotEmpty()) parts += localizeName(d.contractor)
        if (d.foods.isNotEmpty()) parts += d.foods.joinToString(", ") { Items.foodName(it, lang) }
        d.meal?.let { parts += mealName(it) }
        if (d.loan) parts += loanName(d.loanKind)
        if (d.item.isNotEmpty()) parts += localizeItem(d.item)
        return parts.joinToString(" · ")
    }

    /** Work units plus optional contractor/site name on a work line. */
    fun workSummaryDetail(hours: Double?, pieces: Int?, ratePaise: Long?, detailCode: String): String =
        listOf(workDetail(hours, pieces, ratePaise), describe(detailCode)).filter { it.isNotEmpty() }.joinToString(" · ")

    val contractorLabel get() = t("ठेकेदार / साइट", "ଠିକାଦାର / ସାଇଟ୍", "Contractor / site")
    val shareSlip get() = t("पर्ची भेजें (फोटो)", "ସ୍ଲିପ୍ ପଠାନ୍ତୁ (ଫଟୋ)", "Share slip (image)")
    val byContractor get() = t("ठेकेदार के हिसाब से बाकी", "ଠିକାଦାର ଅନୁସାରେ ବାକି", "Due by contractor")
    val slipPreviewTitle get() = t("पर्ची देखें", "ସ୍ଲିପ୍ ଦେଖନ୍ତୁ", "Slip preview")
    val updateAvailableTitle get() = t("नया वर्ज़न आ गया है", "ନୂଆ ଭର୍ସନ୍ ଆସିଛି", "New version available")
    fun updateAvailableBody(version: String) = tp(
        "हिसाब साथी का नया वर्ज़न $version तैयार है। अपडेट करने के लिए बटन दबाइए।",
        "ହିସାବ ସାଥୀର ନୂଆ ଭର୍ସନ୍ $version ପ୍ରସ୍ତୁତ। ଅପଡେଟ୍ କରିବାକୁ ବଟନ୍ ଦବାନ୍ତୁ।",
        "A newer version of HisaabSaathi ($version) is available. Tap to update.",
        "A newer version of HisaabSaathi ({0}) is available. Tap to update.", version,
    )
    val updateNow get() = t("अपडेट करें", "ଅପଡେଟ୍ କରନ୍ତୁ", "Update now")
    val updateAvailableSpoken get() = t(
        "हिसाब साथी का नया वर्ज़न आ गया है। होम स्क्रीन पर हरा अपडेट करें बटन दबाइए, या बोलिए ऐप अपडेट करो।",
        "ହିସାବ ସାଥୀର ନୂଆ ଭର୍ସନ୍ ଆସିଛି। ହୋମ୍ ସ୍କ୍ରିନ୍‌ରେ ସବୁଜ ଅପଡେଟ୍ କରନ୍ତୁ ବଟନ୍ ଦବାନ୍ତୁ, କିମ୍ବା କୁହନ୍ତୁ ଆପ୍ ଅପଡେଟ୍ କର।",
        "A new version of HisaabSaathi is available. Press the green Update now button on the home screen, or say update the app.",
    )
    val downloadingUpdate get() = t("नया वर्ज़न डाउनलोड हो रहा है।", "ନୂଆ ଭର୍ସନ୍ ଡାଉନଲୋଡ୍ ହେଉଛି।", "Downloading the new version.")
    val alreadyUpToDate get() = t("आपका ऐप पहले से ही नया वर्ज़न है।", "ଆପଣଙ୍କ ଆପ୍ ପୂର୍ବରୁ ନୂଆ ଭର୍ସନ୍ ଅଛି।", "Your app is already up to date.")
    val sayYesNoShort get() = t("हाँ या नहीं बोलिए।", "ହଁ କିମ୍ବା ନା କୁହନ୍ତୁ।", "Please say yes or no.")
    fun undoneLast(kind: String, amount: String) = tp(
        "पिछली एंट्री हटा दी: $kind $amount। वापस लाने के लिए फिर से अंडू बोलिए।",
        "ଶେଷ ଏଣ୍ଟ୍ରି ହଟାଇ ଦିଆଗଲା: $kind $amount। ଫେରାଇ ଆଣିବାକୁ ପୁଣି ଅଣ୍ଡୁ କୁହନ୍ତୁ।",
        "Removed last entry: $kind $amount. Say undo again to restore it.",
        "Removed last entry: {0} {1}. Say undo again to restore it.", kind, amount,
    )
    fun restoredLast(kind: String, amount: String) = tp(
        "एंट्री वापस आ गई: $kind $amount।",
        "ଏଣ୍ଟ୍ରି ଫେରିଆସିଲା: $kind $amount।",
        "Restored entry: $kind $amount.",
        "Restored entry: {0} {1}.", kind, amount,
    )
    val nothingToUndo get() = t("हटाने के लिए कोई एंट्री नहीं है।", "ହଟାଇବା ପାଇଁ କୌଣସି ଏଣ୍ଟ୍ରି ନାହିଁ।", "There is no entry to undo.")
    fun noContractorEntries(who: String) = tp(
        "$who का अभी कोई हिसाब नहीं मिला।",
        "$who ଙ୍କର ଏବେ କୌଣସି ହିସାବ ମିଳିଲା ନାହିଁ।",
        "No records found for $who yet.",
        "No records found for {0} yet.", who,
    )
    private fun withContractorSpoken(who: String) = tp("$who के साथ। ", "$who ସହିତ। ", "With $who. ", "With {0}. ", who)
    private fun fromPersonSpoken(who: String) = tp("$who से। ", "$who ଠାରୁ। ", "From $who. ", "From {0}. ", who)
    private fun toPersonSpoken(who: String) = tp("$who को। ", "$who କୁ। ", "To $who. ", "To {0}. ", who)

    fun skillName(skill: String): String = when (skill.lowercase()) {
        "unskilled" -> t("अकुशल", "ଅଣକୁଶଳୀ", "Unskilled")
        "semi-skilled" -> t("अर्ध-कुशल", "ଅର୍ଦ୍ଧ-କୁଶଳୀ", "Semi-skilled")
        "skilled" -> t("कुशल", "କୁଶଳୀ", "Skilled")
        "highly skilled" -> t("अति कुशल", "ଅତି କୁଶଳୀ", "Highly skilled")
        else -> skill
    }

    private fun piecesText(n: Int) = tp("$n पीस", "$n ପିସ୍", "$n pieces", "{0} pieces", n)
    private fun hoursText(h: Double) = tp("${num(h)} घंटे", "${num(h)} ଘଣ୍ଟା", "${num(h)} hours", "{0} hours", num(h))

    /** "120 पीस × ₹5, 8 घंटे" — the detail line under a work entry. */
    fun workDetail(hours: Double?, pieces: Int?, ratePaise: Long?): String {
        val parts = ArrayList<String>()
        if (pieces != null) parts += if (ratePaise != null) "${piecesText(pieces)} × ${rupees(ratePaise)}" else piecesText(pieces)
        if (hours != null) parts += if (pieces == null && ratePaise != null) "${hoursText(hours)} × ${rupees(ratePaise)}" else hoursText(hours)
        return parts.joinToString(", ")
    }

    /** What the phone says before the worker confirms. */
    fun readback(entries: List<DraftEntry>): String {
        val sb = StringBuilder()
        // The wage received that pairs with the day's work just asked about is the same money: said once.
        val repeated = FinanceSummary.pairedDraftIndices(entries)
        for ((idx, e) in entries.withIndex()) {
            if (idx in repeated) continue
            when (e.type) {
                EntryType.WORK -> {
                    e.hours?.let { sb.append(tp("${num(it)} घंटे काम। ", "${num(it)} ଘଣ୍ଟା କାମ। ", "${num(it)} hours of work. ", "{0} hours of work. ", num(it))) }
                    e.pieces?.let { sb.append(tp("$it पीस। ", "$it ପିସ୍। ", "$it pieces. ", "{0} pieces. ", it)) }
                    e.ratePaise?.let { sb.append(tp("रेट ${spokenRupees(it)}। ", "ଦର ${spokenRupees(it)}। ", "Rate ${spokenRupees(it)}. ", "Rate {0}. ", spokenRupees(it))) }
                    if (e.amountPaise > 0) {
                        val a = spokenRupees(e.amountPaise)
                        val src = Detail.decode(e.detail).item.takeIf { it.isNotEmpty() }?.let(::localizeItem)
                        if (src != null) sb.append(tp("कमाई $a, $src। ", "ରୋଜଗାର $a, $src। ", "Earned $a, $src. ", "Earned {0}, {1}. ", a, src))
                        else sb.append(tp("कमाई $a। ", "ରୋଜଗାର $a। ", "Earned $a. ", "Earned {0}. ", a))
                    }
                    Detail.decode(e.detail).contractor.takeIf { it.isNotEmpty() }?.let { sb.append(withContractorSpoken(localizeName(it))) }
                    Detail.decode(e.detail).let { dd ->
                        if (dd.pay == PayState.LATER || dd.pay == PayState.PART) {
                            val left = spokenRupees((e.amountPaise - dd.gotPaise).coerceAtLeast(0L))
                            sb.append(tp("बाकी $left। ", "ବାକି $left। ", "Still due $left. ", "Still due {0}. ", left))
                        }
                    }
                }
                EntryType.ADVANCE -> spokenRupees(e.amountPaise).let { a ->
                    val d = Detail.decode(e.detail)
                    val loan = d.takeIf { it.loan }
                    if (loan != null) loanName(loan.loanKind).let { n -> sb.append(tp("$n लिया $a। ", "$n ନେଲେ $a। ", "$n taken $a. ", "{0} taken {1}. ", n, a)) }
                    else sb.append(tp("एडवांस लिया $a। ", "ଆଡଭାନ୍ସ ନେଲେ $a। ", "Advance taken $a. ", "Advance taken {0}. ", a))
                    d.contractor.takeIf { it.isNotEmpty() }?.let { sb.append(withContractorSpoken(localizeName(it))) }
                }
                EntryType.PAYMENT -> spokenRupees(e.amountPaise).let { a ->
                    sb.append(tp("मजदूरी मिली $a। ", "ମଜୁରୀ ମିଳିଲା $a। ", "Wages received $a. ", "Wages received {0}. ", a))
                    Detail.decode(e.detail).contractor.takeIf { it.isNotEmpty() }?.let { sb.append(withContractorSpoken(localizeName(it))) }
                }
                EntryType.LOAN_TAKEN -> spokenRupees(e.amountPaise).let { a ->
                    val d = Detail.decode(e.detail)
                    val n = loanName(d.loanKind)
                    sb.append(tp("$n लिया $a। ", "$n ନେଲେ $a। ", "$n taken $a. ", "{0} taken {1}. ", n, a))
                    d.contractor.takeIf { it.isNotEmpty() }?.let { sb.append(fromPersonSpoken(localizeName(it))) }
                }
                EntryType.LOAN_GIVEN -> spokenRupees(e.amountPaise).let { a ->
                    val d = Detail.decode(e.detail)
                    val n = loanName(d.loanKind)
                    sb.append(tp("$n दिया $a। ", "$n ଦେଲେ $a। ", "$n given $a. ", "{0} given {1}. ", n, a))
                    d.contractor.takeIf { it.isNotEmpty() }?.let { sb.append(toPersonSpoken(localizeName(it))) }
                }
                EntryType.SALE -> spokenRupees(e.amountPaise).let { a ->
                    sb.append(tp("बिक्री $a। ", "ବିକ୍ରି $a। ", "Sale $a. ", "Sale {0}. ", a))
                    Detail.decode(e.detail).item.takeIf { it.isNotEmpty() }?.let { sb.append(localizeItem(it)).append(if (lang == Lang.HI || lang == Lang.OR) "। " else ". ") }
                }
                EntryType.EXPENSE -> {
                    // What was said is clearer than the group: "समोसा, चाय पर खर्च", "बाइक लोन की किस्त".
                    val d = Detail.decode(e.detail)
                    val c = when {
                        d.loan -> loanName(d.loanKind).let { n -> tp("$n की किस्त", "$n କିସ୍ତି", "$n repayment", "{0} repayment", n) }
                        d.foods.isNotEmpty() -> describe(e.detail)
                        d.meal != null -> mealName(d.meal)
                        d.item.isNotEmpty() -> localizeItem(d.item)
                        else -> categoryName(e.category ?: ExpenseCategory.OTHER)
                    }
                    val a = spokenRupees(e.amountPaise)
                    sb.append(tp("$c पर खर्च $a। ", "$c ପାଇଁ ଖର୍ଚ୍ଚ $a। ", "Spent $a on $c. ", "Spent {0} on {1}. ", a, c))
                }
            }
            if (e.dayOffset != 0) {
                val whenDay = when (e.dayOffset) {
                    -1 -> yesterday
                    -2 -> dayBefore
                    else -> java.time.LocalDate.now().plusDays(e.dayOffset.toLong())
                        .format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.forLanguageTag("${lang.code}-IN")))
                }
                sb.append("$whenDay। ".takeIf { lang == Lang.HI || lang == Lang.OR } ?: "$whenDay. ")
            }
        }
        sb.append(isThisRight)
        return sb.toString()
    }

    fun spokenPeriod(p: QueryPeriod): String = when (p) {
        QueryPeriod.DAY -> t("आज", "ଆଜି", "Today")
        QueryPeriod.WEEK -> t("इस हफ्ते", "ଏହି ସପ୍ତାହରେ", "This week")
        QueryPeriod.MONTH -> t("इस महीने", "ଏହି ମାସରେ", "This month")
        QueryPeriod.YEAR -> t("इस साल", "ଏହି ବର୍ଷ", "This year")
        QueryPeriod.YESTERDAY -> yesterday
        QueryPeriod.LAST_WEEK -> t("पिछले हफ्ते", "ଗତ ସପ୍ତାହରେ", "Last week")
        QueryPeriod.LAST_MONTH -> t("पिछले महीने", "ଗତ ମାସରେ", "Last month")
    }

    /** The spoken report for a period. */
    fun summary(period: QueryPeriod, s: Totals): String {
        val p = spokenPeriod(period)
        val e = spokenRupees(s.earnedPaise); val a = spokenRupees(s.advancePaise); val r = spokenRupees(s.paidPaise)
        val x = spokenRupees(s.expensePaise); val d = spokenRupees(s.duePaise)
        return tp(
            "$p आपने $e कमाए। एडवांस लिया $a। मजदूरी मिली $r। खर्च किया $x। जेब में पैसे $d।",
            "$p ଆପଣ $e ରୋଜଗାର କଲେ। ଆଡଭାନ୍ସ ନେଲେ $a। ମଜୁରୀ ମିଳିଲା $r। ଖର୍ଚ୍ଚ କଲେ $x। ପକେଟରେ ଟଙ୍କା $d।",
            "$p you earned $e. Advance taken $a. Wages received $r. Spent $x. Money in pocket $d.",
            "{0} you earned {1}. Advance taken {2}. Wages received {3}. Spent {4}. Money in pocket {5}.",
            p, e, a, r, x, d,
        ) + stillOwedSpoken(s)
    }

    /** " Still owed to you ₹X." when work is not fully paid yet (wages and advances taken off), else "". */
    private fun stillOwedSpoken(s: Totals): String {
        if (s.owedPaise <= 0L) return ""
        val o = spokenRupees(s.owedPaise)
        return " " + tp("अभी मिलना बाकी $o।", "ଏବେ ମିଳିବା ବାକି $o।", "Still owed to you $o.", "Still owed to you {0}.", o)
    }

    /** Spoken summary for one selected calendar day on Home or Ledger. */
    fun daySummarySpoken(dayLabel: String, s: Totals): String {
        val hasAny = s.earnedPaise > 0L || s.paidPaise > 0L || s.advancePaise > 0L ||
            s.expensePaise > 0L || s.loanTakenPaise > 0L || s.loanGivenPaise > 0L || s.salePaise > 0L || s.loanDuePaise > 0L
        if (!hasAny) {
            return tp(
                "$dayLabel को कोई हिसाब दर्ज नहीं है।",
                "$dayLabel ରେ କୌଣସି ହିସାବ ଲେଖାଯାଇ ନାହିଁ।",
                "On $dayLabel, nothing was recorded.",
                "On {0}, nothing was recorded.",
                dayLabel,
            )
        }
        val parts = ArrayList<String>()
        if (s.earnedPaise > 0L) spokenRupees(s.earnedPaise).let { parts += tp("कमाई $it।", "ରୋଜଗାର $it।", "Earned $it.", "Earned {0}.", it) }
        if (s.paidPaise > 0L) spokenRupees(s.paidPaise).let { parts += tp("मजदूरी मिली $it।", "ମଜୁରୀ ମିଳିଲା $it।", "Received $it.", "Received {0}.", it) }
        if (s.advancePaise > 0L) spokenRupees(s.advancePaise).let { parts += tp("एडवांस लिया $it।", "ଆଡଭାନ୍ସ ନେଲେ $it।", "Advance $it.", "Advance {0}.", it) }
        if (s.expensePaise > 0L) spokenRupees(s.expensePaise).let { parts += tp("खर्च किया $it।", "ଖର୍ଚ୍ଚ କଲେ $it।", "Spent $it.", "Spent {0}.", it) }
        if (s.loanTakenPaise > 0L) spokenRupees(s.loanTakenPaise).let { parts += tp("कर्ज लिया $it।", "ଋଣ ନେଲେ $it।", "Loan taken $it.", "Loan taken {0}.", it) }
        if (s.loanGivenPaise > 0L) spokenRupees(s.loanGivenPaise).let { parts += tp("कर्ज दिया $it।", "ଋଣ ଦେଲେ $it।", "Loan given $it.", "Loan given {0}.", it) }
        if (s.salePaise > 0L) spokenRupees(s.salePaise).let { parts += tp("बिक्री $it। ", "ବିକ୍ରି $it। ", "Sale $it. ", "Sale {0}. ", it).trim() }
        if (s.loanDuePaise > 0L) spokenRupees(s.loanDuePaise).let { parts += tp("उधार चुकाना है $it।", "ଋଣ ଫେରାଇବାକୁ ଅଛି $it।", "Loan to pay back $it.", "Loan to pay back {0}.", it) }
        spokenRupees(s.cashInHandPaise).let { parts += tp("हाथ में नकद $it।", "ହାତରେ ନଗଦ $it।", "Cash in hand $it.", "Cash in hand {0}.", it) }
        return "$dayLabel: ${parts.joinToString(" ")}"
    }

    /** The spoken answer to a voice question. */
    fun answer(q: Query, s: Totals, dayLabel: String? = null): String {
        val p = dayLabel ?: spokenPeriod(q.period)
        return when (q.topic) {
            QueryTopic.ALL, QueryTopic.MIN_WAGE -> if (dayLabel != null) daySummarySpoken(dayLabel, s) else summary(q.period, s)
            QueryTopic.EARNED -> spokenRupees(s.earnedPaise).let { tp("$p आपने $it कमाए।", "$p ଆପଣ $it ରୋଜଗାର କଲେ।", "$p you earned $it.", "{0} you earned {1}.", p, it) }
            QueryTopic.ADVANCE -> spokenRupees(s.advancePaise).let { tp("$p आपने $it एडवांस लिया।", "$p ଆପଣ $it ଆଡଭାନ୍ସ ନେଲେ।", "$p you took $it in advances.", "{0} you took {1} in advances.", p, it) }
            QueryTopic.EXPENSE -> spokenRupees(s.expensePaise).let { tp("$p आपने $it खर्च किए।", "$p ଆପଣ $it ଖର୍ଚ୍ଚ କଲେ।", "$p you spent $it.", "{0} you spent {1}.", p, it) }
            // "Balance?" and "how much is still owed?" both land here: say what is in pocket, then what is still owed.
            QueryTopic.DUE -> spokenRupees(s.duePaise).let {
                tp("$p आपकी जेब में $it हैं।", "$p ଆପଣଙ୍କ ପକେଟରେ $it ଅଛି।", "$p you have $it in your pocket.", "{0} you have {1} in your pocket.", p, it)
            } + stillOwedSpoken(s)
            QueryTopic.LOAN -> {
                val taken = spokenRupees(s.loanTakenPaise)
                val given = spokenRupees(s.loanGivenPaise)
                tp(
                    "$p आपने $taken कर्ज लिया और $given कर्ज दिया।",
                    "$p ଆପଣ $taken ଋଣ ନେଲେ ଏବଂ $given ଋଣ ଦେଲେ।",
                    "$p loan taken $taken, loan given $given.",
                    "{0} loan taken {1}, loan given {2}.",
                    p, taken, given,
                )
            }
        }
    }

    /** Spoken answer when asking about a single expense category ("How much on food this week?"). */
    fun categoryExpenseAnswer(period: QueryPeriod, category: ExpenseCategory, paise: Long): String {
        val p = spokenPeriod(period)
        val amt = spokenRupees(paise)
        val cat = categoryName(category)
        return tp(
            "$p आपने $cat पर $amt खर्च किए।",
            "$p ଆପଣ $cat ପାଇଁ $amt ଖର୍ଚ୍ଚ କଲେ।",
            "$p you spent $amt on $cat.",
            "{0} you spent {1} on {2}.", p, amt, cat,
        )
    }

    /** The spoken answer filtered to one contractor/site or loan person (all-time when [period] is null). */
    fun contractorAnswer(who: String, period: QueryPeriod?, topic: QueryTopic, s: Totals): String {
        if (period != null) return "$who: ${answer(Query(period, topic, who), s)}"
        val onlyLoans = s.earnedPaise == 0L && s.advancePaise == 0L && s.paidPaise == 0L && (s.loanTakenPaise > 0L || s.loanGivenPaise > 0L)
        if (topic == QueryTopic.LOAN || onlyLoans) {
            val taken = spokenRupees(s.loanTakenPaise)
            val given = spokenRupees(s.loanGivenPaise)
            return tp(
                "$who के साथ: कर्ज लिया $taken, कर्ज दिया $given।",
                "$who ସହିତ: ଋଣ ନେଲି $taken, ଋଣ ଦେଲି $given।",
                "With $who: loan taken $taken, loan given $given.",
                "With {0}: loan taken {1}, loan given {2}.", who, taken, given,
            )
        }
        val e = spokenRupees(s.earnedPaise); val a = spokenRupees(s.advancePaise)
        val r = spokenRupees(s.paidPaise); val d = spokenRupees(s.owedPaise)
        return when (topic) {
            QueryTopic.DUE -> tp(
                "$who का कुल बाकी $d है।",
                "$who ପାଖରେ ମୋଟ ବାକି $d ଅଛି।",
                "For $who, $d is still due to you.",
                "For {0}, {1} is still due to you.", who, d,
            )
            QueryTopic.EARNED -> tp(
                "$who के साथ आपने कुल $e कमाए।",
                "$who ସହିତ ଆପଣ ମୋଟ $e ରୋଜଗାର କଲେ।",
                "With $who, you earned $e in total.",
                "With {0}, you earned {1} in total.", who, e,
            )
            QueryTopic.ADVANCE -> tp(
                "$who से आपने कुल $a एडवांस लिया।",
                "$who ଠାରୁ ଆପଣ ମୋଟ $a ଆଡଭାନ୍ସ ନେଲେ।",
                "From $who, you took $a in advances.",
                "From {0}, you took {1} in advances.", who, a,
            )
            else -> tp(
                "$who के साथ: कमाई $e। एडवांस $a। मिला $r। बाकी $d।",
                "$who ସହିତ: ରୋଜଗାର $e। ଆଡଭାନ୍ସ $a। ମିଳିଲା $r। ବାକି $d।",
                "With $who: earned $e. Advance $a. Received $r. Still due $d.",
                "With {0}: earned {1}. Advance {2}. Received {3}. Still due {4}.", who, e, a, r, d,
            )
        }
    }

    fun minWageSpoken(rate: WageRate): String {
        val amount = spokenRupees(Money.rupeesToPaise(rate.dailyRupees))
        val skill = skillName(rate.skill)
        return tp(
            "$skill काम की सरकारी न्यूनतम मजदूरी $amount प्रति दिन है।",
            "$skill କାମର ସରକାରୀ ସର୍ବନିମ୍ନ ମଜୁରୀ ଦିନକୁ $amount।",
            "The official minimum wage for $skill work is $amount per day.",
            "The official minimum wage for {0} work is {1} per day.", skill, amount,
        )
    }

    fun shortfall(paise: Long): String = rupees(paise).let {
        tp(
            "आपको न्यूनतम मजदूरी से रोज़ $it कम मिल रहा है।",
            "ଆପଣଙ୍କୁ ସର୍ବନିମ୍ନ ମଜୁରୀଠାରୁ ଦିନକୁ $it କମ୍ ମିଳୁଛି।",
            "You are getting $it a day less than the minimum wage.",
            "You are getting {0} a day less than the minimum wage.", it,
        )
    }

    fun goalProgress(savedPaise: Long, goalPaise: Long): String = tp(
        "इस महीने ${rupees(savedPaise)} बचे, लक्ष्य ${rupees(goalPaise)}",
        "ଏହି ମାସ ${rupees(savedPaise)} ବଳିଲା, ଲକ୍ଷ୍ୟ ${rupees(goalPaise)}",
        "${rupees(savedPaise)} left this month, goal ${rupees(goalPaise)}",
        "{0} left this month, goal {1}", rupees(savedPaise), rupees(goalPaise),
    )

    /** Advice for irregular income: how much to put aside per working day left this month. */
    fun goalAdvice(perDayPaise: Long): String = rupees(perDayPaise).let {
        tp(
            "लक्ष्य के लिए हर काम के दिन $it अलग रखें।",
            "ଲକ୍ଷ୍ୟ ପାଇଁ ପ୍ରତି କାମ ଦିନ $it ଅଲଗା ରଖନ୍ତୁ।",
            "To reach your goal, put aside $it on each working day.",
            "To reach your goal, put aside {0} on each working day.", it,
        )
    }
    val goalReached get() = t("शाबाश! इस महीने का लक्ष्य पूरा।", "ସାବାସ୍! ଏହି ମାସର ଲକ୍ଷ୍ୟ ପୂରା ହେଲା।", "Well done! This month's goal is reached.")

    // ---- voice commands, "how do I…", and the offer of the four main actions. The app speaks
    // as a woman: Hindi first-person verbs are feminine (रही हूँ, दूँगी); the others do not mark it.
    // (Odia, Telugu, Kannada and Tamil need native review.)

    /** Said when going somewhere by voice. */
    fun going(to: Nav): String = when (to) {
        Nav.HOME -> t("जी, होम पर चलते हैं।", "ହଉ, ହୋମକୁ ଯିବା।", "All right, going to Home.")
        Nav.ADD_ENTRY -> t("जी, बताइए: अपनी कमाई, एडवांस, कर्ज या खर्च।", "କୁହନ୍ତୁ: ନିଜର ରୋଜଗାର, ଆଡଭାନ୍ସ, ଋଣ ବା ଖର୍ଚ୍ଚ।", "Please tell me your earnings, advance, loan or spending.")
        Nav.ADD_INCOME -> t("जी, बताइए: कितने पैसे मिले, और किस काम के?", "କୁହନ୍ତୁ: କେତେ ଟଙ୍କା ମିଳିଲା, କେଉଁ କାମ ପାଇଁ?", "Please tell me how much money you got, and for what.")
        Nav.LEDGER -> t("आपका खाता खोल रही हूँ।", "ଆପଣଙ୍କ ଖାତା ଖୋଲୁଛି।", "Opening your ledger.")
        Nav.TODAY -> t("यह रहा आज का हिसाब।", "ଏହା ଆଜିର ହିସାବ।", "Here is today's account.")
        Nav.SUMMARY -> t("आपका कुल हिसाब खोल रही हूँ।", "ଆପଣଙ୍କ ମୋଟ ହିସାବ ଖୋଲୁଛି।", "Opening your totals.")
        Nav.SETTINGS -> t("सेटिंग खोल रही हूँ।", "ସେଟିଂସ୍ ଖୋଲୁଛି।", "Opening settings.")
        Nav.PROFILE -> t("आपकी जानकारी खोल रही हूँ।", "ଆପଣଙ୍କ ବିବରଣୀ ଖୋଲୁଛି।", "Opening your details.")
        Nav.PHOTO -> t("चलिए, फोटो लेते हैं।", "ଚାଲନ୍ତୁ, ଫଟୋ ଉଠାଇବା।", "All right, let's take a photo.")
        Nav.TYPE -> t("लिखने का डिब्बा खोल रही हूँ।", "ଲେଖିବା ବାକ୍ସ ଖୋଲୁଛି।", "Opening the box to type in.")
        Nav.SWITCH_PERSON -> t("देखते हैं, अभी फोन कौन चला रहा है।", "ଦେଖିବା, ଏବେ ଫୋନ କିଏ ଚଳାଉଛନ୍ତି।", "Let's see who is using the phone.")
        Nav.ADD_PERSON -> t("चलिए, नया व्यक्ति जोड़ते हैं। हर व्यक्ति का अपना अलग हिसाब रहेगा।", "ଚାଲନ୍ତୁ, ନୂଆ ବ୍ୟକ୍ତି ଯୋଡ଼ିବା। ପ୍ରତ୍ୟେକଙ୍କ ନିଜ ଅଲଗା ହିସାବ ରହିବ।", "Let's add a new person. Each person gets their own account.")
        Nav.UNDO -> t("पिछली एंट्री हटा रही हूँ।", "ଶେଷ ଏଣ୍ଟ୍ରି ହଟାଉଛି।", "Undoing the last entry.")
        Nav.UPDATE_APP -> t("नया वर्ज़न देख रही हूँ।", "ନୂଆ ଭର୍ସନ୍ ଯାଞ୍ଚ କରୁଛି।", "Checking for a new version.")
        Nav.CHECK_UPDATE -> t("देख रही हूँ कि नया अपडेट आया है या नहीं।", "ନୂଆ ଅପଡେଟ୍ ଆସିଛି କି ନାହିଁ ଯାଞ୍ଚ କରୁଛି।", "Checking if a new update is available.")
        Nav.DARK_MODE_ON -> t("डार्क मोड चालू कर दिया।", "ଡାର୍କ ମୋଡ୍ ଚାଲୁ କଲି।", "Dark mode turned on.")
        Nav.DARK_MODE_OFF -> t("लाइट मोड चालू कर दिया।", "ଲାଇଟ୍ ମୋଡ୍ ଚାଲୁ କଲି।", "Light mode turned on.")
        Nav.REMINDERS_ON -> t("रोज़ के रिमाइंडर चालू कर दिए।", "ଦୈନିକ ରିମାଇଣ୍ଡର ଚାଲୁ କଲି।", "Daily reminders turned on.")
        Nav.REMINDERS_OFF -> t("रोज़ के रिमाइंडर बंद कर दिए।", "ଦୈନିକ ରିମାଇଣ୍ଡର ବନ୍ଦ କଲି।", "Daily reminders turned off.")
        Nav.SHARE_PDF -> t("आपकी PDF रिपोर्ट तैयार कर रही हूँ।", "ଆପଣଙ୍କ PDF ରିପୋର୍ଟ ପ୍ରସ୍ତୁତ କରୁଛି।", "Preparing your PDF report.")
        Nav.SHARE_SLIP -> t("आपकी हिसाब पर्ची तैयार कर रही हूँ।", "ଆପଣଙ୍କ ହିସାବ ସ୍ଲିପ୍ ପ୍ରସ୍ତୁତ କରୁଛି।", "Preparing your account slip.")
        Nav.BACKUP -> t("आपके हिसाब की बैकअप कॉपी सेव कर रही हूँ।", "ଆପଣଙ୍କ ହିସାବର ବ୍ୟାକଅପ୍ କପି ସେଭ୍ କରୁଛି।", "Saving a backup copy of your records.")
        Nav.SEND_NOW -> t("रुकी हुई रिकॉर्डिंग अभी भेज रही हूँ।", "ଅପେକ୍ଷାରେ ଥିବା ରେକର୍ଡିଂ ଏବେ ପଠାଉଛି।", "Sending waiting recordings now.")
        Nav.MUTE -> t("स्पीकर म्यूट कर दिया।", "ସ୍ପୀକର୍ ମ୍ୟୁଟ୍ କଲି।", "Speaker muted.")
        Nav.UNMUTE -> t("स्पीकर चालू कर दिया।", "ସ୍ପୀକର୍ ଚାଲୁ କଲି।", "Speaker turned on.")
        Nav.FACE_ENROLL -> t("आपका चेहरा याद रखने के लिए प्रोफाइल खोल रही हूँ।", "ଆପଣଙ୍କ ମୁହଁ ମନେ ରଖିବା ପାଇଁ ପ୍ରୋଫାଇଲ୍ ଖୋଲୁଛି।", "Opening profile to remember your face.")
        Nav.FACE_FORGET -> t("आपका सेव किया चेहरा हटा रही हूँ।", "ଆପଣଙ୍କ ସେଭ୍ ହୋଇଥିବା ମୁହଁ ହଟାଉଛି।", "Deleting your saved face.")
        Nav.SHARE_ON -> t("आवाज़ भेजना चालू कर दिया।", "ସ୍ୱର ପଠାଇବା ଚାଲୁ କଲି।", "Voice sharing turned on.")
        Nav.SHARE_OFF -> t("आवाज़ भेजना बंद कर दिया।", "ସ୍ୱର ପଠାଇବା ବନ୍ଦ କଲି।", "Voice sharing turned off.")
        Nav.READ_RECENT -> t("आपकी हाल की एंट्री पढ़ रही हूँ।", "ଆପଣଙ୍କ ଶେଷ ଏଣ୍ଟ୍ରିଗୁଡ଼ିକ ପଢ଼ୁଛି।", "Reading your recent entries.")
        Nav.READ_PROFILE -> t("आपकी प्रोफाइल की जानकारी पढ़ रही हूँ।", "ଆପଣଙ୍କ ପ୍ରୋଫାଇଲ୍ ବିବରଣୀ ପଢ଼ୁଛି।", "Reading your profile details.")
        Nav.APP_VERSION -> t("ऐप का वर्ज़न देख रही हूँ।", "ଆପ୍ ଭର୍ସନ୍ ଯାଞ୍ଚ କରୁଛି।", "Checking app version.")
        Nav.ERASE_ALL_ASK -> t("क्या आप वाकई अपना सारा हिसाब मिटाना चाहते हैं? हाँ या नहीं बोलिए।", "ଆପଣ ସତରେ ସବୁ ହିସାବ ଲିଭାଇବାକୁ ଚାହାନ୍ତି କି? ହଁ ବା ନା କୁହନ୍ତୁ।", "Are you sure you want to erase all your records? Say yes or no.")
    }

    fun nameChanged(name: String) = tp(
        "नाम बदलकर $name कर दिया।",
        "ନାମ ବଦଳାଇ $name କଲି।",
        "Name updated to $name.",
        "Name updated to {0}.",
        name,
    )
    fun stateChanged(state: String) = tp(
        "काम का राज्य $state कर दिया।",
        "କାମର ରାଜ୍ୟ $state କଲି।",
        "Work state updated to $state.",
        "Work state updated to {0}.",
        state,
    )
    fun editedLast(summary: String) = tp(
        "पिछली एंट्री बदल दी: $summary।",
        "ଶେଷ ଏଣ୍ଟ୍ରି ବଦଳାଇ ଦିଆଗଲା: $summary।",
        "Updated last entry to $summary.",
        "Updated last entry to {0}.",
        summary,
    )
    val cannotEditLast get() = t(
        "पिछली एंट्री बदली नहीं जा सकी। कृपया खाते में जाकर बदलें।",
        "ଶେଷ ଏଣ୍ଟ୍ରି ବଦଳାଇ ହେଲା ନାହିଁ। ଦୟାକରି ଖାତାରେ ଯାଇ ବଦଳାନ୍ତୁ।",
        "Could not update the last entry. Please edit it in the ledger.",
    )
    fun deleteMatchAsk(summary: String) = tp(
        "क्या $summary को हटा दें? हाँ या नहीं बोलिए।",
        "$summary କୁ ହଟାଇ ଦେବୁ କି? ହଁ ବା ନା କୁହନ୍ତୁ।",
        "Delete $summary? Say yes or no.",
        "Delete {0}? Say yes or no.",
        summary,
    )
    val noMatchingEntry get() = t(
        "ऐसी कोई एंट्री नहीं मिली।",
        "ଏପରି କୌଣସି ଏଣ୍ଟ୍ରି ମିଳିଲା ନାହିଁ।",
        "I could not find a matching entry.",
    )
    val recentEntriesHeader get() = t("आपकी हाल की एंट्री:", "ଆପଣଙ୍କ ଶେଷ ଏଣ୍ଟ୍ରି:", "Your recent entries:")
    val noEntriesYet get() = t("अभी कोई एंट्री नहीं है।", "ଏବେ କୌଣସି ଏଣ୍ଟ୍ରି ନାହିଁ।", "You have no entries yet.")
    fun profileSummary(name: String, state: String, count: Int) = tp(
        "नाम: $name। राज्य: $state। कुल एंट्री: $count।",
        "ନାମ: $name। ରାଜ୍ୟ: $state। ମୋଟ ଏଣ୍ଟ୍ରି: $count।",
        "Name: $name. State: $state. Total entries: $count.",
        "Name: {0}. State: {1}. Total entries: {2}.",
        name, state, count,
    )
    fun appVersionSpoken(ver: String) = tp(
        "हिसाब साथी वर्ज़न $ver।",
        "ହିସାବ ସାଥୀ ଭର୍ସନ୍ $ver।",
        "HisaabSaathi version $ver.",
        "HisaabSaathi version {0}.",
        ver,
    )
    fun filterLedgerSpoken(label: String) = tp(
        "खाते में $label दिखा रही हूँ।",
        "ଖାତାରେ $label ଦେଖାଉଛି।",
        "Showing $label in your ledger.",
        "Showing {0} in your ledger.",
        label,
    )

    /** How to do something with the app, in one or two short sentences. */
    fun explain(f: Feature): String = when (f) {
        Feature.ADD_ENTRY -> t("होम पर बड़ा पीला बटन दबाकर बोलिए, जैसे: 300 रुपये एडवांस।", "ହୋମରେ ବଡ଼ ହଳଦିଆ ବଟନ୍ ଦବାଇ କୁହନ୍ତୁ, ଯେପରି: 300 ଟଙ୍କା ଆଡଭାନ୍ସ।", "Press the big yellow button on Home and say it, like: 300 rupees advance.")
        Feature.ADD_INCOME -> t("बड़ा पीला बटन दबाकर बोलिए कितना मिला, जैसे: 500 रुपये मजदूरी मिली।", "ବଡ଼ ହଳଦିଆ ବଟନ୍ ଦବାଇ କୁହନ୍ତୁ କେତେ ମିଳିଲା, ଯେପରି: 500 ଟଙ୍କା ମଜୁରୀ ମିଳିଲା।", "Press the big yellow button and say what you got, like: got 500 rupees wages.")
        Feature.LEDGER -> t("आपके खाते में हर दिन की हर एंट्री है। यह सबसे नीचे दूसरा बटन है।", "ଆପଣଙ୍କ ଖାତାରେ ପ୍ରତିଦିନର ପ୍ରତି ଏଣ୍ଟ୍ରି ଅଛି। ଏହା ସବୁଠୁ ତଳେ ଦ୍ୱିତୀୟ ବଟନ୍।", "Your ledger has every line, day by day. It is the second button at the bottom.")
        Feature.TODAY -> t("बस पूछिए: आज का हिसाब क्या है? मैं बता दूँगी।", "କେବଳ ପଚାରନ୍ତୁ: ଆଜିର ହିସାବ କଣ? ମୁଁ କହିଦେବି।", "Just ask: what is today's account? I will tell you.")
        Feature.SUMMARY -> t("आज, हफ्ते, महीने या साल का कुल हिसाब सबसे नीचे तीसरे बटन में है। आप मुझसे पूछ भी सकते हैं।", "ଆଜି, ସପ୍ତାହ, ମାସ ବା ବର୍ଷର ମୋଟ ହିସାବ ସବୁଠୁ ତଳେ ତୃତୀୟ ବଟନ୍‌ରେ ଅଛି। ଆପଣ ମୋତେ ପଚାରି ମଧ୍ୟ ପାରିବେ।", "Your totals for the day, week, month or year are on the third button at the bottom. You can also just ask me.")
        Feature.PHOTO -> t("होम पर पीले बटन के नीचे सफ़ेद फोटो बटन दबाइए, कागज़ किस चीज़ का है चुनिए, और फोटो लीजिए।", "ହୋମରେ ହଳଦିଆ ବଟନ୍ ତଳେ ଧଳା ଫଟୋ ବଟନ୍ ଦବାନ୍ତୁ, କାଗଜଟି କଣ ବାଛନ୍ତୁ, ଆଉ ଫଟୋ ଉଠାନ୍ତୁ।", "On Home, press the white photo button under the yellow one, choose what the paper is, and take the photo.")
        Feature.EDIT -> t("खाते में दिन दबाइए, फिर उस एंट्री को दबाकर बदलिए।", "ଖାତାରେ ଦିନଟି ଦବାନ୍ତୁ, ତା'ପରେ ଏଣ୍ଟ୍ରିଟି ଦବାଇ ବଦଳାନ୍ତୁ।", "In your ledger, press the day, then press the line and change it.")
        Feature.DELETE -> t("खाते में दिन दबाइए, फिर एंट्री दबाकर हटाइए। कुछ सेकंड तक वापस भी ला सकते हैं।", "ଖାତାରେ ଦିନଟି ଦବାନ୍ତୁ, ତା'ପରେ ଏଣ୍ଟ୍ରିଟି ଦବାଇ ହଟାନ୍ତୁ। କିଛି ସେକେଣ୍ଡ ଭିତରେ ଫେରାଇ ଆଣିପାରିବେ।", "In your ledger, press the day, then press the line and delete it. For a few seconds you can bring it back.")
        Feature.REPORT -> t("कुल हिसाब वाले पेज पर PDF बटन से आपके हिसाब की PDF बनती है, जिसे आप भेज सकते हैं।", "ମୋଟ ହିସାବ ପୃଷ୍ଠାରେ PDF ବଟନ୍‌ରୁ ଆପଣଙ୍କ ହିସାବର PDF ତିଆରି ହୁଏ, ଯାହା ଆପଣ ପଠାଇ ପାରିବେ।", "On the totals page, the PDF button makes a PDF of your account that you can send.")
        Feature.BACKUP -> t("सेटिंग में कॉपी सेव कीजिए। नए फोन में वहीं से वापस लाइए।", "ସେଟିଂସ୍‌ରେ କପି ସେଭ୍ କରନ୍ତୁ। ନୂଆ ଫୋନରେ ସେଠାରୁ ଫେରାଇ ଆଣନ୍ତୁ।", "In Settings, save a copy. On a new phone, bring it back from there.")
        Feature.LANGUAGE -> t("भाषा आप सेटिंग में सबसे ऊपर बदल सकते हैं।", "ଭାଷା ଆପଣ ସେଟିଂସ୍‌ରେ ସବୁଠୁ ଉପରେ ବଦଳାଇ ପାରିବେ।", "You can change the language at the top of Settings.")
        Feature.REMINDER -> t("सुबह 7:55, दोपहर 3 और शाम 5:05 बजे की याद सेटिंग में चालू या बंद कर सकते हैं।", "ସକାଳ 7:55, ଅପରାହ୍ନ 3 ଓ ସନ୍ଧ୍ୟା 5:05 ର ମନେପକାଇବା ସେଟିଂସ୍‌ରେ ଚାଲୁ ବା ବନ୍ଦ କରିପାରିବେ।", "The 7:55 AM, 3 PM and 5:05 PM reminders can be turned on or off in Settings.")
        Feature.MIN_WAGE -> t("बस पूछिए: न्यूनतम मजदूरी कितनी है? मैं आपके राज्य का रेट बता दूँगी।", "କେବଳ ପଚାରନ୍ତୁ: ସର୍ବନିମ୍ନ ମଜୁରୀ କେତେ? ମୁଁ ଆପଣଙ୍କ ରାଜ୍ୟର ରେଟ୍ କହିଦେବି।", "Just ask me: what is the minimum wage? I will tell you your state's rate.")
        Feature.PERSONS -> t("इस फोन पर हर व्यक्ति का अपना अलग हिसाब हो सकता है। प्रोफाइल पेज पर व्यक्ति जोड़िए; फिर ऐप खुलते ही पूछेगा कि फोन कौन चला रहा है।", "ଏହି ଫୋନରେ ପ୍ରତ୍ୟେକ ବ୍ୟକ୍ତିଙ୍କ ନିଜ ଅଲଗା ହିସାବ ରହିପାରେ। ପ୍ରୋଫାଇଲ ପୃଷ୍ଠାରେ ବ୍ୟକ୍ତି ଯୋଡ଼ନ୍ତୁ; ତା'ପରେ ଆପ୍ ଖୋଲିଲେ ପଚାରିବ ଫୋନ କିଏ ଚଳାଉଛନ୍ତି।", "Each person can have their own account on this phone. Add a person on the profile page; then the app asks who is using the phone when it opens.")
        Feature.FACE -> t("आप हाँ कहें तो ऐप आपका चेहरा सिर्फ़ इसी फोन में याद रखता है, और आपके देखते ही आपका अपना हिसाब खोलता है। प्रोफाइल पेज पर चेहरा मिटा भी सकते हैं।", "ଆପଣ ହଁ କହିଲେ ଆପ୍ ଆପଣଙ୍କ ମୁହଁ କେବଳ ଏହି ଫୋନରେ ମନେ ରଖେ, ଆଉ ଆପଣ ଦେଖିଲେ ଆପଣଙ୍କ ନିଜ ହିସାବ ଖୋଲେ। ପ୍ରୋଫାଇଲ ପୃଷ୍ଠାରେ ମୁହଁ ହଟାଇ ମଧ୍ୟ ପାରିବେ।", "If you say yes, the app remembers your face, only on this phone, and opens your own account when you look at it. You can delete your face on the profile page.")
        Feature.TYPE -> t("होम पर सबसे नीचे 'लिखकर डालें' दबाइए, लिखिए, और पीला बटन दबाइए।", "ହୋମରେ ସବୁଠୁ ତଳେ 'ଲେଖି ଦିଅନ୍ତୁ' ଦବାନ୍ତୁ, ଲେଖନ୍ତୁ, ଆଉ ହଳଦିଆ ବଟନ୍ ଦବାନ୍ତୁ।", "On Home, press 'Type instead' at the bottom, write it, and press the yellow button.")
    }

    val shallIOpen get() = t("क्या मैं इसे खोल दूँ? हाँ या नहीं बोलिए।", "ମୁଁ ଏହା ଖୋଲିଦେବି କି? ହଁ ବା ନା କୁହନ୍ତୁ।", "Shall I open it? Please say yes or no.")
    val okay get() = t("ठीक है।", "ଠିକ୍ ଅଛି।", "All right.")
    val notAvailable get() = t("माफ़ कीजिए, यह सुविधा अभी ऐप में नहीं है।", "କ୍ଷମା କରିବେ, ଏହି ସୁବିଧା ଏବେ ଆପ୍‌ରେ ନାହିଁ।", "Sorry, this is not available in the app yet.")
    val notUnderstoodSorry get() = t("माफ़ कीजिए, मैं यह समझ नहीं पाई।", "କ୍ଷମା କରିବେ, ମୁଁ ଏହା ବୁଝିପାରିଲି ନାହିଁ।", "Sorry, I did not understand that.")
    val offerFour get() = t(
        "क्या आप हिसाब जोड़ना चाहेंगे, इनकम जोड़ना चाहेंगे, खाता देखना चाहेंगे, या आज का हिसाब सुनना चाहेंगे?",
        "ଆପଣ ହିସାବ ଯୋଡ଼ିବେ, ଆୟ ଯୋଡ଼ିବେ, ଖାତା ଦେଖିବେ, ନା ଆଜିର ହିସାବ ଶୁଣିବେ?",
        "Would you like to add hisaab, add income, see your ledger, or hear today's summary?",
    )

    // ---- persons on one phone, and opening one's own account by face (only on this phone)
    val whoTitle get() = t("फोन कौन चला रहा है?", "ଫୋନ କିଏ ଚଳାଉଛନ୍ତି?", "Who is using the phone?")
    val whoLook get() = t("नमस्ते! कृपया फोन की तरफ़ देखिए।", "ନମସ୍କାର! ଦୟାକରି ଫୋନ ଆଡ଼କୁ ଦେଖନ୍ତୁ।", "Namaste! Please look at the phone.")
    val whoSayName get() = t("कृपया अपना नाम बोलिए, या अपनी तस्वीर दबाइए।", "ଦୟାକରି ନିଜ ନାମ କୁହନ୍ତୁ, କିମ୍ବା ନିଜ ଫଟୋ ଦବାନ୍ତୁ।", "Please say your name, or press your picture.")
    val faceNotSure get() = t("मैं आपका चेहरा साफ़ नहीं देख पाई।", "ମୁଁ ଆପଣଙ୍କ ମୁହଁ ସଫା ଦେଖିପାରିଲି ନାହିଁ।", "I could not see your face clearly.")
    val faceLockTitle get() = t("हिसाब साथी खोलें", "ହିସାବ ସାଥୀ ଖୋଲନ୍ତୁ", "Unlock HisaabSaathi")
    val faceNotMatched get() = t(
        "चेहरा नहीं मिला। कृपया रोशनी में कैमरे की तरफ़ देखकर फिर कोशिश करें।",
        "ମୁହଁ ମିଳିଲା ନାହିଁ। ଦୟାକରି ଆଲୁଅରେ କ୍ୟାମେରା ଆଡ଼କୁ ଦେଖି ପୁଣି ଚେଷ୍ଟା କରନ୍ତୁ।",
        "Face did not match. Look at the camera in good light and try again.",
    )
    val tryFaceAgain get() = t("चेहरा फिर से दिखाएं", "ପୁଣି ମୁହଁ ଦେଖାନ୍ତୁ", "Try face again")
    val unlockWithPhoneLock get() = t("फोन के PIN / फिंगरप्रिंट से खोलें", "ଫୋନ୍ PIN / ଫିଙ୍ଗରପ୍ରିଣ୍ଟରେ ଖୋଲନ୍ତୁ", "Unlock with phone PIN / fingerprint")
    fun faceLockedTapHint(name: String) = tp(
        "$name का खाता चेहरे से सुरक्षित है। खोलने के लिए कैमरे की तरफ़ देखिए।",
        "$name ଙ୍କ ଖାତା ମୁହଁରେ ସୁରକ୍ଷିତ। ଖୋଲିବାକୁ କ୍ୟାମେରା ଆଡ଼କୁ ଦେଖନ୍ତୁ।",
        "$name's account is protected by face lock. Look at the camera to unlock.",
        "{0}'s account is protected by face lock. Look at the camera to unlock.",
        name,
    )
    /** The face being saved is already someone else's on this phone: one person, one face. */
    fun faceAlreadyKnown(name: String) = tp(
        "यह चेहरा पहले से $name के नाम से सेव है। क्या आप $name हैं?",
        "ଏହି ମୁହଁ ପୂର୍ବରୁ $name ନାମରେ ସେଭ ଅଛି। ଆପଣ କଣ $name?",
        "This face is already saved as $name. Are you $name?",
        "This face is already saved as {0}. Are you {0}?",
        name,
    )
    val faceDupNotSaved get() = t(
        "ठीक है। गलत खाता न खुले, इसलिए यह चेहरा सेव नहीं किया। अपना नाम बोलकर खाता खोलें।",
        "ଠିକ ଅଛି। ଭୁଲ ଖାତା ନ ଖୋଲିବା ପାଇଁ ଏହି ମୁହଁ ସେଭ କରାଗଲା ନାହିଁ। ନିଜ ନାମ କହି ଖାତା ଖୋଲନ୍ତୁ।",
        "Okay. This face was not saved, so the wrong khata does not open. Say your name to open your khata.",
    )
    fun faceEnrollStep(done: Int, total: Int) = tp(
        "चेहरा देख रहे हैं… $done/$total",
        "ମୁହଁ ଦେଖୁଛି… $done/$total",
        "Scanning face… $done/$total",
        "Scanning face… {0}/{1}",
        done, total,
    )
    val nameNotFound get() = t("यह नाम नहीं मिला। कृपया अपनी तस्वीर दबाइए।", "ଏହି ନାମ ମିଳିଲା ନାହିଁ। ଦୟାକରି ନିଜ ଫଟୋ ଦବାନ୍ତୁ।", "I did not find that name. Please press your picture.")
    fun welcomePerson(name: String) = tp("नमस्ते, $name जी। आपका हिसाब खोल रही हूँ।", "ନମସ୍କାର, $name। ଆପଣଙ୍କ ହିସାବ ଖୋଲୁଛି।", "Namaste, $name. Opening your account.", "Namaste, {0}. Opening your account.", name)
    fun isItYou(name: String) = tp("क्या आप $name हैं? हाँ या नहीं बोलिए।", "ଆପଣ କଣ $name? ହଁ ବା ନା କୁହନ୍ତୁ।", "Are you $name? Please say yes or no.", "Are you {0}? Please say yes or no.", name)
    val faceTitle get() = t("चेहरा याद रखें?", "ମୁହଁ ମନେ ରଖିବ କି?", "Remember your face?")
    val faceAsk get() = t(
        "क्या ऐप आपका चेहरा याद रखे? तब फोन की तरफ़ देखते ही आपका अपना हिसाब खुलेगा। आपका चेहरा सिर्फ़ इसी फोन में रहेगा; कोई फोटो न रखी जाएगी, न भेजी जाएगी। हाँ या नहीं बोलिए।",
        "ଆପ୍ ଆପଣଙ୍କ ମୁହଁ ମନେ ରଖିବ କି? ତେବେ ଫୋନ ଆଡ଼କୁ ଦେଖିଲେ ଆପଣଙ୍କ ନିଜ ହିସାବ ଖୋଲିବ। ଆପଣଙ୍କ ମୁହଁ କେବଳ ଏହି ଫୋନରେ ରହିବ; କୌଣସି ଫଟୋ ରଖାଯିବ ନାହିଁ କି ପଠାଯିବ ନାହିଁ। ହଁ ବା ନା କୁହନ୍ତୁ।",
        "Shall the app remember your face? Then your own account opens when you look at the phone. Your face stays only on this phone; no photo is kept or sent. Please say yes or no.",
    )
    val faceLimits get() = t(
        "यह ताला नहीं है: आपके जैसा दिखने वाला कोई, या आपकी फोटो, भी इसे खोल सकती है।",
        "ଏହା ତାଲା ନୁହେଁ: ଆପଣଙ୍କ ଭଳି ଦେଖାଯାଉଥିବା କେହି, କିମ୍ବା ଆପଣଙ୍କ ଫଟୋ, ମଧ୍ୟ ଏହା ଖୋଲିପାରେ।",
        "This is not a lock: someone who looks like you, or a photo of you, may also open it.",
    )
    val faceLook get() = t("कृपया फोन की तरफ़ देखिए, और चेहरा गोले में रखिए, रोशनी में।", "ଦୟାକରି ଫୋନ ଆଡ଼କୁ ଦେଖନ୍ତୁ, ଆଉ ମୁହଁ ଗୋଲ ଭିତରେ ରଖନ୍ତୁ, ଆଲୁଅରେ।", "Please look at the phone and keep your face in the circle, in good light.")
    val facePictureOk get() = t("क्या यह फोटो ठीक है? हाँ या ना बोलें।", "ଏହି ଫଟୋ ଠିକ୍ କି? ହଁ ବା ନା କୁହନ୍ତୁ।", "Is this picture okay? Say yes or no.")
    val faceAgain get() = t("ठीक है, फिर से लेते हैं। फोन की तरफ़ देखिए।", "ଠିକ୍ ଅଛି, ପୁଣି ନେବା। ଫୋନ ଆଡ଼କୁ ଦେଖନ୍ତୁ।", "Okay, let us take it again. Look at the phone.")
    val faceSaved get() = t("हो गया। मैं आपका चेहरा सिर्फ़ इसी फोन में याद रखूँगी।", "ହୋଇଗଲା। ମୁଁ ଆପଣଙ୍କ ମୁହଁ କେବଳ ଏହି ଫୋନରେ ମନେ ରଖିବି।", "Done. I will remember your face, only on this phone.")
    val faceFailed get() = t("मैं आपका चेहरा ठीक से नहीं देख पाई। बाद में प्रोफाइल पेज पर फिर कोशिश कर सकते हैं।", "ମୁଁ ଆପଣଙ୍କ ମୁହଁ ଠିକ୍ ଦେଖିପାରିଲି ନାହିଁ। ପରେ ପ୍ରୋଫାଇଲ ପୃଷ୍ଠାରେ ପୁଣି ଚେଷ୍ଟା କରିପାରିବେ।", "I could not see your face well. You can try again later on the profile page.")
    val faceForgotten get() = t("आपका चेहरा इस फोन से मिटा दिया गया।", "ଆପଣଙ୍କ ମୁହଁ ଏହି ଫୋନରୁ ହଟାଇ ଦିଆଗଲା।", "Your face has been deleted from this phone.")
    val faceGettingReady get() = t("चेहरा पहचानने की तैयारी हो रही है। इसके लिए एक बार इंटरनेट चाहिए।", "ମୁହଁ ଚିହ୍ନିବା ପ୍ରସ୍ତୁତ ହେଉଛି। ଏଥିପାଇଁ ଥରେ ଇଣ୍ଟରନେଟ୍ ଦରକାର।", "Getting face recognition ready. It needs the internet once.")
    val forgetFace get() = t("मेरा चेहरा मिटाएं", "ମୋ ମୁହଁ ହଟାନ୍ତୁ", "Delete my face")
    val rememberFace get() = t("मेरा चेहरा याद रखें", "ମୋ ମୁହଁ ମନେ ରଖନ୍ତୁ", "Remember my face")
    val switchPerson get() = t("व्यक्ति बदलें", "ବ୍ୟକ୍ତି ବଦଳାନ୍ତୁ", "Change person")
    val addPerson get() = t("व्यक्ति जोड़ें", "ବ୍ୟକ୍ତି ଯୋଡ଼ନ୍ତୁ", "Add a person")
    val sayCommand get() = t("बोलकर कहीं भी जाइए", "କହି ଯେକୌଣସି ଜାଗାକୁ ଯାଆନ୍ତୁ", "Say where to go")
    val sameAsYesterday get() = t("कल जैसा ही", "ଗତକାଲି ଭଳି", "Same as yesterday")
    val markPaid get() = t("मिल गया", "ମିଳିଗଲା", "Mark paid")
    val sendOnWhatsApp get() = t("WhatsApp पर भेजें", "WhatsApp ରେ ପଠାନ୍ତୁ", "Send on WhatsApp")
    val filterAll get() = t("सब", "ସବୁ", "All")
    val noMatchingEntries get() = t("इस फ़िल्टर में कोई हिसाब नहीं है।", "ଏହି ଫିଲ୍ଟରରେ କୌଣସି ହିସାବ ନାହିଁ।", "No entries match this filter.")
    val trySayingTitle get() = t("बोलकर देखें:", "କହି ଦେଖନ୍ତୁ:", "Try saying:")
    val darkModeLabel get() = t("डार्क मोड (रात के लिए)", "ଡାର୍କ ମୋଡ୍ (ରାତି ପାଇଁ)", "Dark mode (for night)")
    val aboutProjectTitle get() = t("हिसाब साथी के बारे में", "ହିସାବ ସାଥୀ ବିଷୟରେ", "About HisaabSaathi")
    val developedByLine get() = t(
        "ओपन-सोर्स प्रोजेक्ट · निर्माण एवं रखरखाव: Acxelin Labs, CA, USA",
        "ଓପନ୍-ସୋର୍ସ ପ୍ରୋଜେକ୍ଟ · ନିର୍ମାତା ଓ ପରିଚାଳନା: Acxelin Labs, CA, USA",
        "Developed & maintained open-source project: Acxelin Labs, CA, USA",
    )
    val contactLabel get() = t("संपर्क", "ଯୋଗାଯୋଗ", "Contact")
    val websiteLabel get() = t("वेबसाइट", "ୱେବସାଇଟ୍", "Website")
    val spendingBreakdown get() = t("कहाँ खर्च हुआ", "କେଉଁଠି ଖର୍ଚ୍ଚ ହେଲା", "Where money went")
    val earningsBreakdown get() = t("कमाई कहाँ से हुई", "ରୋଜଗାର କେଉଁଠୁ ହେଲା", "Earnings breakdown")
    val workSourceLabel get() = t("कमाई का काम (जैसे सब्ज़ी बेचना)", "ରୋଜଗାରର କାମ (ଯେପରି ପରିବା ବିକ୍ରି)", "What was it from? (e.g. Selling vegetables)")
    val itemLabel get() = t("किस चीज़ पर? (जैसे शर्ट, गैस)", "କଣ ପାଇଁ? (ଯେପରି ଶାର୍ଟ, ଗ୍ୟାସ୍)", "What for? (e.g. shirt, gas)")
    val searchLedgerHint get() = t("खोजें (जैसे चाय, शर्ट, राजू)", "ଖୋଜନ୍ତୁ (ଯେପରି ଚା, ଶାର୍ଟ, ରାଜୁ)", "Search (e.g. tea, shirt, Raju)")
    val quickRepeatTitle get() = t("अक्सर होने वाले खर्च", "ବାରମ୍ବାର ଖର୍ଚ୍ଚ", "Frequent expenses")

    /** Curated single-entry voice examples rotated on Home whenever the worker returns to it. */
    val trySayingExamples: List<String> get() = listOf(
        t("आज मैंने 600 रुपये कमाए", "ଆଜି ମୁଁ 600 ଟଙ୍କା ରୋଜଗାର କଲି", "Today I earned 600 rupees"),
        t("आज मैंने 30 रुपये खर्च किए", "ଆଜି ମୁଁ 30 ଟଙ୍କା ଖର୍ଚ୍ଚ କଲି", "Today I spent 30 rupees"),
        t("सब्ज़ी बेचकर 500 रुपये कमाए", "ପରିବା ବିକି 500 ଟଙ୍କା ରୋଜଗାର କଲି", "Earned 500 rupees from selling vegetables"),
        t("ऑटो पर 40 रुपये खर्च किए", "ଅଟୋ ପାଇଁ 40 ଟଙ୍କା ଖର୍ଚ୍ଚ କଲି", "Spent 40 rupees on auto"),
        t("रमेश से 500 रुपये उधार लिया", "ରମେଶ ଠାରୁ 500 ଟଙ୍କା ଋଣ ନେଲି", "I took 500 rupees loan from Ramesh"),
        t("शाम 5 से 10 बजे तक काम किया, 500 रुपये मिले", "ସନ୍ଧ୍ୟା 5 ରୁ 10 ଟା କାମ କଲି, 500 ଟଙ୍କା", "Worked 5 PM to 10 PM for 500 rupees"),
    )
}

/** Yes/no words for confirming by voice. */
object Confirm {
    private fun extraWords(role: String): Set<String> =
        listOf(com.acxelinlabs.hisaabsaathi.core.i18n.Te.keywords, com.acxelinlabs.hisaabsaathi.core.i18n.Kn.keywords, com.acxelinlabs.hisaabsaathi.core.i18n.Ta.keywords)
            .mapNotNull { it[role] }.flatMap { it.split(' ') }.filter { it.isNotBlank() }.map(Text::normalize).toSet()

    private val yes = setOf(
        "हां", "हाँ", "हाँजी", "हांजी", "जी", "सही", "ठीक", "बिल्कुल", "अच्छा", "ओके", "करेक्ट",
        "haan", "han", "haanji", "yes", "yeah", "yep", "yup", "sahi", "theek", "thik", "ok", "okay", "correct", "right", "sure",
        "ହଁ", "ହଉ", "ଆଜ୍ଞା", "ଠିକ୍", "ଠିକ", "ଓକେ", "ସଠିକ୍",
    ).map(Text::normalize).toSet() + extraWords("yes")
    private val no = setOf(
        "नहीं", "नही", "नहींजी", "गलत", "ना", "नो", "रॉन्ग",
        "nahi", "nahin", "no", "nope", "nah", "galat", "wrong", "cancel", "incorrect",
        "ନା", "ନାହିଁ", "ନାହି", "ନାଇଁ", "ଭୁଲ୍", "ଭୁଲ",
    ).map(Text::normalize).toSet() + extraWords("no")

    /** true = yes, false = no, null = neither. "No" wins when both are said. */
    fun parse(transcript: String): Boolean? {
        val tokens = Text.tokens(transcript)
        return when {
            tokens.any { it in no } -> false
            tokens.any { it in yes } -> true
            else -> null
        }
    }
}
