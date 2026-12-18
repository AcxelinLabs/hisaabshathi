package com.acxelinlabs.hisaabsaathi.core

import com.acxelinlabs.hisaabsaathi.core.NumberWords.Num
import com.acxelinlabs.hisaabsaathi.core.NumberWords.Tok
import com.acxelinlabs.hisaabsaathi.core.NumberWords.Word
import com.acxelinlabs.hisaabsaathi.core.i18n.Kn
import com.acxelinlabs.hisaabsaathi.core.i18n.Ta
import com.acxelinlabs.hisaabsaathi.core.i18n.Te
import kotlin.math.abs

/**
 * Turns a transcript into draft ledger entries with plain rules: find the numbers, look at
 * the words around each one, decide what it is. Works in Hindi, Odia, English and Hindi
 * typed in Latin letters, with no model, so it runs on any phone and is the fallback (and
 * the checker) for the language model.
 */
object RuleBasedExtractor {

    private fun words(vararg w: String): Keywords =
        Keywords(w.flatMap { it.split(' ') }.filter { it.isNotBlank() }.map { Text.normalize(it) }.toSet())

    /** Telugu, Kannada and Tamil words for a role, from the i18n tables. */
    private fun kw(role: String): Keywords =
        words(*listOf(Te.keywords, Kn.keywords, Ta.keywords).mapNotNull { it[role] }.toTypedArray())

    private val hours = words(
        "घंटे घंटा घंटों घण्टे घण्टा ghante ghanta ghanto hour hours hrs hr ଘଣ୍ଟା ଘଂଟା ଘଣ୍ଟେ",
    ) + kw("hours")
    private val pieces = words(
        "पीस पीसेस पिस नग दाना दाने अदद piece pieces pcs pis peece ପିସ୍ ପିସ ଖଣ୍ଡ ଗୋଟା ପିସି",
    ) + kw("pieces")
    private val money = words(
        "रुपये रुपया रुपए रुपय रुपयों रूपये रूपया रूपए rupaye rupay rupaya rupees rupee rupess rupes rupies rupya rupiya rupiye rs inr ଟଙ୍କା ଟଂକା ଟଙ୍କାର taka tanka",
    ) + kw("money")
    private val rate = words("रेट दर भाव हिसाब प्रति rate per bhav dar ଦର ରେଟ୍ ରେଟ ହିସାବ ପ୍ରତି") + kw("rate")
    private val atWords = setOf("at", "@")
    private val advance = words(
        "एडवांस अडवांस एडवान्स एडवांस्ड पेशगी पेसगी खर्ची बयाना अग्रिम advance peshgi kharchi bayana " +
            "ଆଡଭାନ୍ସ ଆଡ୍ଭାନ୍ସ ଆଭାଂସ ଆଡଭାଂସ ଆଡ୍ଭାଂସ ଆଭାନ୍ସ ଏଡଭାନ୍ସ ଦାଦନ ଦାଦନି ଅଗ୍ରୀମ ଅଗ୍ରିମ ଆଗୁଆ ବଇନା",
    ) + kw("advance")
    private val expense = words(
        "खर्च खर्चा खर्चे खरीदा खरीदी खरीदे भरा भरी डलवाया डलवाई करवाया कटवाया पी पिया पीया खाया खाई खाए " +
            "kharch kharcha kharida kharidi dalwaya karwaya pi piya khaya khayi " +
            "spent spend bought buy purchase purchased expense expenses recharged refilled ordered billed charged cost drank drink ate eat " +
            "ଖର୍ଚ୍ଚ ଖର୍ଚ ଖରଚ କିଣିଲି କିଣିଲା କିଣିଲେ କିଣିଛି ଭରିଲି ଲାଗିଲା ପିଇଲି ପିଇଲା ଖାଇଲି ଖାଇଲା",
    ) + kw("expense")
    private val wage = words(
        "मजदूरी मजूरी दिहाड़ी दिहाडी हाजिरी हाज़िरी बत्ता भत्ता वेतन तनख्वाह पगार कमाया कमाई कमाए कमाये ठेका " +
            "majdoori mazdoori majduri dihadi dihari hajiri haziri batta bhatta wage wages " +
            "salary earned earn earning earnings income kamaya kamai kamaye " +
            "ମଜୁରୀ ମଜୁରି ହାଜିରା ଦରମା ରୋଜଗାର ରୋଜଗାରକଲି ବେତନ ପାରିଶ୍ରମିକ କମେଇଲି କମାଇଲି କମେଇଛି କମାଇଛି ଆୟ ଆମଦାନୀ ଠିକା",
    ) + kw("wage")
    private val received = words(
        "मिला मिली मिले पेमेंट भुगतान mila mili mile received got get paid payment " +
            "ମିଳିଲା ମିଳିଲେ ମିଳିଛି ପାଇଲି ଦେଲେ ଦେଲା ଆସିଲା ପେମେଣ୍ଟ",
    ) + kw("received")
    private val workContext = words(
        "काम किया शिफ्ट kaam work worked shift କାମ କାମକଲି କାମକରି ଶିଫ୍ଟ " +
            "ओवरटाइम ओटी overtime ot ଓଭରଟାଇମ ଓଟି ఓవర్టైమ్ ఓటీ ಓವರ್‌ಟೈಮ್ ಓಟಿ ஓவர்டைம் ஓடி",
    ) + kw("workContext")
    private val overtimeWords = words("ओवरटाइम ओटी overtime ot ଓଭରଟାଇମ ଓଟି ఓవర్టైమ్ ఓటీ ಓವರ್‌ಟೈಮ್ ಓಟಿ ஓவர்டைம் ஓடி")
    private val halfDaySingle = words("halfday हाफडे हाफ़डे ଅଧାଦିନ సగంరోజు ಅರ್ಧದಿನ அரைநாள்")
    private val halfDayPairs = setOf(
        "half" to "day", "आधा" to "दिन", "आधे" to "दिन", "हाफ" to "डे", "हाफ़" to "डे",
        "aadha" to "din", "adha" to "din", "ଅଧା" to "ଦିନ", "హాఫ్" to "డే", "సగం" to "రోజు",
        "ಹಾಫ್" to "ಡೇ", "ಅರ್ಧ" to "ದಿನ", "ஹாஃப்" to "டே", "அரை" to "நாள்",
    ).map { (a, b) -> Text.normalize(a) to Text.normalize(b) }.toSet()

    private fun hasHalfDay(tokens: List<String>): Boolean =
        tokens.any { it in halfDaySingle } ||
            tokens.zipWithNext().any { (a, b) -> (a to b) in halfDayPairs }

    private fun hasOvertime(tokens: List<String>): Boolean =
        tokens.any { it in overtimeWords } ||
            tokens.zipWithNext().any { (a, b) ->
                (a == "over" && b == "time") || (a == "ओवर" && b == "टाइम") || (a == "ଓଭର" && b == "ଟାଇମ") ||
                    (a == "ఓవర్" && b == "టైం") || (a == "ಓವರ್" && b == "ಟೈಮ್") || (a == "ஓவர்" && b == "டைம்")
            }
    private val separators = words("और फिर तथा एवं and then plus aur phir fir ଆଉ ଏବଂ ଓ ତାପରେ ପୁଣି") + kw("separators")

    /** Words signalling a generic / miscellaneous expense ("other expenses", "వేరే ఖర్చులు", "ଅନ୍ୟ ଖର୍ଚ୍ଚ"). */
    private val otherExpenseHints: Set<String> = (
        "other others misc miscellaneous extra अन्य इतर फुटकर " +
            "ଅନ୍ୟ ଅନ୍ୟାନ୍ୟ ଫୁଟକର " +
            "ఇతర వేరే మిగతా మిగిలిన ఇతరత్రా ఇతరే " +
            "ಇತರ ಬೇರೆ ಉಳಿದ " +
            "மற்ற மத்த வேற வேறு இதர"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /** Finite verbs that terminate an SOV clause (Hindi/Hinglish, Odia, Telugu, Kannada, Tamil). */
    private val sovClauseEndVerbs: Set<String> = (
        "किया किए कमाया कमाए कमाये पी पिया पीया खाया खाई खाए दिया दिए दी लिया ली मिला मिली मिले खरीदा खरीदी भरा भरी डलवाया करवाया कटवाया भेजा भेजे गया गए गई लगा लगे लगी " +
            "kiya kiye kamaya kamaye pi piya khaya khayi diya diye liya mila mili kharida bhara bheja gaya laga " +
            "କଲି କଲା କଲେ କରିଛି କମେଇଲି କମାଇଲି କମେଇଛି କମାଇଛି ପିଇଲି ପିଇଲା ଖାଇଲି ଖାଇଲା ଦେଲି ଦେଲା ଦେଲେ ଦେଇଛି ନେଲି ନେଲା ମିଳିଲା ମିଳିଲେ ମିଳିଛି ପାଇଲି କିଣିଲି କିଣିଲା କିଣିଛି ଭରିଲି ଲାଗିଲା ପଠାଇଲି ପଠେଇଲି ହେଲା ଗଲା " +
            "చేశాను చేశా చేశాం చేసాను చేసిన పనిచేశాను పనిచేశా పనిచేశాం పనిచేసాను సంపాదించాను సంపాదించా సంపాదించాం తాగాను తాగా తాగాం తిన్నాను తిన్నా తిన్నాం ఇచ్చాను ఇచ్చా ఇచ్చాం ఇచ్చాడు ఇచ్చారు ఇచ్చింది పెట్టాను పెట్టా పెట్టాం కట్టాను కట్టా కట్టాం కొన్నాను కొన్నా కొన్నాం కొనుక్కున్నాను తీసుకున్నాను తీసుకున్నా వచ్చింది వచ్చాయి అందింది ముట్టింది దొరికింది అయింది అయ్యింది ఖర్చయింది ఖర్చైంది ఖర్చయ్యింది ఖర్చుపెట్టాను ఖర్చుచేశాను పంపాను పంపా పంపించాను పోయింది పోయాయి " +
            "ಮಾಡಿದೆ ಮಾಡಿದ್ದೀನಿ ದುಡಿದೆ ದುಡಿದಿದ್ದೀನಿ ಸಂಪಾದಿಸಿದೆ ಗಳಿಸಿದೆ ಕುಡಿದೆ ತಿಂದೆ ಕೊಟ್ಟೆ ಕೊಟ್ಟರು ಕೊಟ್ರು ಕೊಟ್ಟಿದ್ದಾರೆ ತಗೊಂಡೆ ತೆಗೆದುಕೊಂಡೆ ಕೊಂಡೆ ಕೊಂಡುಕೊಂಡೆ ಖರೀದಿಸಿದೆ ಕಟ್ಟಿದೆ ಹಾಕಿಸಿದೆ ಸಿಕ್ತು ಸಿಕ್ಕಿತು ಸಿಕ್ಕಿದೆ ಬಂತು ಬಂದಿದೆ ಆಯ್ತು ಆಯಿತು ಖರ್ಚಾಯ್ತು ಖರ್ಚಾಯಿತು ಖರ್ಚಾಗಿದೆ ಕಳಿಸಿದೆ ಕಳುಹಿಸಿದೆ ಹೋಯ್ತು " +
            "செஞ்சேன் செய்தேன் வேலைசெஞ்சேன் வேலைசெய்தேன் சம்பாதிச்சேன் சம்பாதித்தேன் சம்பாரிச்சேன் குடிச்சேன் குடித்தேன் சாப்பிட்டேன் சாப்டேன் கொடுத்தேன் குடுத்தேன் கொடுத்தார் கொடுத்தாங்க தந்தார் வாங்கினேன் வாங்குனேன் வாங்கிட்டேன் வாங்கியாச்சு கிடைச்சது கிடைத்தது கிடைச்சுது வந்துச்சு வந்தது செலவாச்சு செலவானது செலவாயிடுச்சு செலவழிச்சேன் செலவழித்தேன் கட்டினேன் கட்டுனேன் போட்டேன் போட்டுட்டேன் அனுப்பினேன் அனுப்புனேன் அனுப்பிட்டேன் ஆச்சு போச்சு"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /** Auxiliary words that can immediately follow an SOV finite verb at the end of a clause. */
    private val sovAuxVerbs: Set<String> = (
        "था थी थे है हैं हूं हूँ ଅଛି ଥିଲା ଥିଲେ అయింది అయ్యింది ఉంది ಇದೆ ಇತ್ತು ಆಯ್ತು இருக்கு ஆச்சு"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /** English verbs that start a new SVO clause when spoken after a previous amount. */
    private val svoClauseStartVerbs: Set<String> = (
        "worked earned made got received drank drink ate eat had spent spend bought buy purchased paid pay gave give took take lent borrowed sent recharged ordered refilled"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /** English past participles that can trail a number as its own label ("500 earned", "300 received"). */
    private val englishTrailingParticiples: Set<String> = setOf(
        "earned", "worked", "received", "paid", "spent", "taken", "given",
    )

    private val categories: List<Pair<ExpenseCategory, Set<String>>> = listOf(
        ExpenseCategory.FOOD to words(
            "खाना खाने सब्जी राशन चाय नाश्ता नाश्ते दूध चावल आटा दाल लंच डिनर स्नैक्स टिफिन होटल ढाबा कैंटीन मेस बेकरी घी मक्खन तेल चीनी नमक मसाला फल मिठाई पान बीड़ी सिगरेट गुटखा तंबाकू " +
                "khana sabzi sabji ration kirana grocery groceries chai nashta breakfast lunch dinner snack snacks tiffin food milk rice dal atta flour sugar oil ghee butter curd egg meat chicken fish mutton fruit fruits vegetables hotel dhaba canteen mess bakery sweets mithai paan tobacco gutkha beedi cigarette water juice icecream " +
                "ଖାଇବା ପରିବା ଚାଉଳ ଚା ଜଳଖିଆ ଡାଲି କ୍ଷୀର ରାସନ ସ୍ନାକ୍ସ ତେଲ ଚିନି ଅଟା ଘିଅ ମାଛ ମାଂସ ଅଣ୍ଡା ପାନ",
        ) + kw("food"),
        ExpenseCategory.TRAVEL to words(
            "बस ऑटो टिकट पेट्रोल डीजल सीएनजी भाड़ा रिक्शा ईरिक्शा ट्रेन मेट्रो कैब टैक्सी टेम्पो पास टोल पार्किंग सफर यात्रा फ्यूल " +
                "bus auto ticket petrol diesel cng fuel bhada fare pass fastag train metro cab taxi rickshaw erickshaw tempo rapido uber ola toll parking travel commute transport ferry boat van jeep " +
                "ବସ୍ ବସ ଅଟୋ ଟୋଟୋ ଇରିକ୍ସା ଟିକେଟ୍ ଟିକେଟ ଭଡ଼ା ପେଟ୍ରୋଲ ଡିଜେଲ ଟ୍ରେନ୍ ଗାଡ଼ି ପାସ୍ ଟ୍ୟାକ୍ସି",
        ) + kw("travel"),
        ExpenseCategory.CLOTHES to words(
            "कपड़ा कपड़े कपड़ों शर्ट टीशर्ट पैंट जींस कुर्ता कुर्ती पायजामा साड़ी ब्लाउज दुपट्टा सूट लुंगी धोती गमछा तौलिया चादर कंबल तकिया स्वेटर जैकेट कोट रेनकोट छाता चप्पल जूता जूते सैंडल मोजे बेल्ट टोपी बैग पर्स घड़ी चश्मा सिलाई दर्जी धोबी प्रेस इस्त्री " +
                "clothes cloth clothing dress shirt tshirt pant pants trouser trousers jeans shorts vest underwear socks cap hat belt kurta kurti pajama saree sari blouse dupatta shawl sweater jacket coat raincoat umbrella chhata towel gamcha bedsheet chadar blanket kambal pillow curtain shoe shoes slipper slippers chappal sandal sandals footwear tailor stitching laundry dhobi ironing press dryclean bag backpack purse wallet watch spectacles chashma " +
                "ପୋଷାକ ଲୁଗା ଲୁଗାପଟା ଜାମା ଶାର୍ଟ ପ୍ୟାଣ୍ଟ ଶାଢ଼ୀ ଗାମୁଛା ଚପଲ ଜୋତା ଛତା କମ୍ବଳ ବ୍ୟାଗ୍ ସିଲାଇ ଦରଜୀ ଧୋବା",
        ) + kw("clothes"),
        ExpenseCategory.BILLS to words(
            "बिजली बिल गैस सिलेंडर पानी टैंकर वाईफाई केबल डिश साबुन सर्फ डिटर्जेंट शैंपू क्रीम लोशन टूथपेस्ट ब्रश रेजर ब्लेड पैड मच्छर कॉइल माचिस मोमबत्ती बल्ब ट्यूबलाइट पंखा कूलर हीटर बैटरी टॉर्च ताला चाबी बर्तन कुकर बाल्टी मग बोतल झाड़ू पोछा चटाई गद्दा रस्सी कूड़ा मेंटेनेंस कोयला लकड़ी मिट्टीतेल " +
                "electricity bijli current power eb gas cylinder lpg stove kerosene firewood coal bill bills wifi broadband cable dth dish soap sabun detergent surf shampoo cream lotion powder toothpaste toothbrush brush razor blade sanitary pads mosquito coil matchbox machis candle mombatti bulb led tubelight fan cooler heater battery cell torch lock tala key chabi bucket balti mug bottle utensils bartan cooker plate glass broom jhadu mop pocha mat chatai mattress gadda rope rassi tanker maintenance garbage " +
                "ବିଦ୍ୟୁତ୍ ବିଜୁଳି କରେଣ୍ଟ ବିଲ୍ ବିଲ ଗ୍ୟାସ୍ ସିଲିଣ୍ଡର ପାଣି ସାବୁନ ସର୍ଫ ଶ୍ୟାମ୍ପୁ ବଲ୍ବ ପଙ୍ଖା ବାଲ୍ଟି ବାସନ ଝାଡ଼ୁ ମହମବତୀ ଦିଆସିଲି",
        ) + kw("bills"),
        ExpenseCategory.RENT to words(
            "किराया किराये रूम कमरा मकान क्वार्टर हॉस्टल पीजी डिपॉजिट kiraya rent room hostel pg quarter flat deposit accommodation ଘରଭଡ଼ା ରୁମ୍",
        ) + kw("rent"),
        ExpenseCategory.PHONE to words(
            "रिचार्ज टॉपअप पैक प्लान मोबाइल फोन सिम डेटा इंटरनेट चार्जर केबल ईयरफोन हेडफोन कवर टेम्पर्ड ग्लास पावरबैंक मेमोरी ज़ेरॉक्स फोटोकॉपी प्रिंटआउट प्रिंट लेमिनेशन जियो एयरटेल बीएसएनएल " +
                "recharge topup talktime netpack datapack mobile phone smartphone sim data internet charger cable adapter earphone earphones headphone earbuds neckband screenguard tempered powerbank pendrive memorycard xerox photocopy printout lamination cyber jio airtel vi vodafone bsnl " +
                "ରିଚାର୍ଜ ମୋବାଇଲ୍ ମୋବାଇଲ ଫୋନ୍ ଡାଟା ଚାର୍ଜର ସିମ୍ ଇୟରଫୋନ୍ ଜେରକ୍ସ ପ୍ରିଣ୍ଟ",
        ) + kw("phone"),
        ExpenseCategory.HEALTH to words(
            "दवा दवाई दवाइयां गोली टेबलेट कैप्सूल सिरप मलहम पट्टी रुई इंजेक्शन टीका ग्लूकोज डॉक्टर अस्पताल क्लिनिक मेडिकल केमिस्ट जांच टेस्ट एक्सरे स्कैन इलाज उपचार ऑपरेशन एम्बुलेंस " +
                "dawa dawai medicine medicines tablet tablets capsule syrup ointment balm bandage cotton injection vaccine drip glucose ors doctor hospital clinic pharmacy chemist medical checkup consultation lab pathology bloodtest xray scan ultrasound dentist dental eye operation surgery ambulance ilaj upchar " +
                "ଔଷଧ ବଟିକା ସିରପ୍ ଇଞ୍ଜେକ୍ସନ୍ ଡାକ୍ତର ଡାକ୍ତରଖାନା ହସ୍ପିଟାଲ କ୍ଲିନିକ୍ ମେଡିସିନ୍ ମେଡିକାଲ ଚିକିତ୍ସା ପରୀକ୍ଷା",
        ) + kw("health"),
        ExpenseCategory.HOME to words(
            "भेजा भेजे भेजी भिजवाया मनीऑर्डर ट्रांसफर bheja bheje sent transfer transferred remit remittance moneyorder ପଠାଇଲି ପଠେଇଲି ଘରକୁ ଗାଁକୁ",
        ) + kw("home"),
        ExpenseCategory.FAMILY to words(
            "स्कूल कॉलेज फीस ट्यूशन कोचिंग एडमिशन किताब कॉपी पेन पेंसिल यूनिफॉर्म बच्चे बच्चों बच्चा डायपर खिलौना बाल कटवाए कटिंग नाई सैलून शेविंग दाढ़ी पूजा मंदिर मस्जिद चर्च प्रसाद फूल अगरबत्ती धूप दिया त्योहार दिवाली होली पटाखे शादी गिफ्ट तोहफा जन्मदिन सिनेमा मेला चंदा दान जुर्माना चालान स्टाम्प फॉर्म आधार फोटो " +
                "school college tuition coaching fee fees admission exam book books notebook copy pen pencil uniform stationery kids child children son daughter baby diaper toy toys haircut cutting shave shaving beard trim barber salon parlour puja pooja temple mandir prasad flowers agarbatti dhoop diya festival crackers gift wedding shadi marriage birthday movie cinema fair mela charity donation chanda fine challan penalty stamp notary form aadhaar passport photo " +
                "ସ୍କୁଲ୍ ସ୍କୁଲ କଲେଜ ଫିସ୍ ଟ୍ୟୁସନ ବହି ଖାତା କଲମ ପିଲା ଚୁଟି ସେଲୁନ୍ ପୂଜା ମନ୍ଦିର ଫୁଲ ଧୂପ ପର୍ବ ବାହାଘର ଉପହାର ସିନେମା ଜରିମାନା",
        ) + kw("family"),
        ExpenseCategory.TOOLS to words(
            "औज़ार औजार हथौड़ा पाना प्लास पेचकस छेनी आरी कुल्हाड़ी फावड़ा बेलचा करनी तसला फीता रस्सी तार कील पेंच बोल्ट पेंट पुट्टी सीमेंट पाइप नल स्विच सॉकेट प्लग टेप फेविकोल वेल्डिंग ग्राइंडर ड्रिल सीढ़ी हेलमेट दस्ताने बूट मास्क चश्मा साइकिल पंक्चर ट्यूब टायर मोबिल ऑयल चेन ब्रेक हेडलाइट बैटरी हॉर्न धुलाई सर्विसिंग रिपेयर मरम्मत मिस्त्री प्लंबर इलेक्ट्रिशियन बढ़ई हार्डवेयर " +
                "tool tools hammer wrench spanner pliers screwdriver chisel saw spade shovel trowel tape wire nail screw bolt nut paint putty cement pipe tap switch socket plug glue fevicol weld welding grinder drill ladder helmet gloves boots mask goggles cycle bicycle puncture tube tyre tire mobil engine chain brake headlight mirror horn wash washing service servicing repair maintenance mechanic mistri plumber electrician carpenter hardware spare " +
                "ଯନ୍ତ୍ରପାତି ଯନ୍ତ୍ର ହାତୁଡ଼ି ପାନା ତାର କଣ୍ଟା ପେଣ୍ଟ ସିମେଣ୍ଟ ହେଲମେଟ ଗ୍ଲୋଭ୍ସ ସାଇକେଲ ପଙ୍କଚର ମରାମତି ରିପେୟାର ମିସ୍ତ୍ରୀ ପ୍ଲମ୍ବର ଇଲେକ୍ଟ୍ରିସିଆନ୍ ଟାୟାର ଟ୍ୟୁବ୍ ସର୍ଭିସିଂ",
        ) + kw("tools"),
    )
    private val categoryWords: Map<String, ExpenseCategory> =
        categories.flatMap { (c, ws) -> ws.map { it to c } }.toMap()

    private val yesterday = words("कल kal yesterday ଗତକାଲି କାଲି") + kw("yesterday")
    private val dayBefore = words("परसों parso ପଅରଦିନ ପହରଦିନ") + kw("dayBefore")

    private val questionWords = words(
        "कितना कितनी कितने कितनी kitna kitni kitne how what बताओ batao କେତେ କେତେଟା",
    ) + kw("question")
    private val periodWords: List<Pair<QueryPeriod, Set<String>>> = listOf(
        QueryPeriod.DAY to words("आज aaj today ଆଜି") + kw("day"),
        QueryPeriod.WEEK to words("हफ्ते हफ्ता सप्ताह hafte hafta week ସପ୍ତାହ ସପ୍ତାହରେ") + kw("week"),
        QueryPeriod.MONTH to words("महीने महीना माह mahine mahina month ମାସ ମାସରେ") + kw("month"),
        QueryPeriod.YEAR to words("साल वर्ष saal year ବର୍ଷ ବର୍ଷରେ") + kw("year"),
    )
    private val dueWords = words("बाकी बकाया बैलेंस बचा बची बचत baaki baki bacha bachi bachat due balance leftover remaining ବାକି ବକେୟା ବଳିଲା ବଳକା") + kw("due")
    private val minWageWords = words("न्यूनतम minimum ସର୍ବନିମ୍ନ") + kw("minWage")

    /** Selling / vending / side-income words that mean earning money, never spending even beside food/goods words. */
    private val sellingVerbs: Set<String> = (
        "sell sold selling sale sales profit profits commission tips tip bonus " +
            "बेचा बेचे बेची बेचकर बेचके बेचने बिक्री मुनाफा लाभ कमीशन बोनस टिप becha bechkar bechke bikri " +
            "ବିକି ବିକିଲି ବିକ୍ରି ବିକ୍ରୟ ଲାଭ " +
            "అమ్మి అమ్మాను అమ్మా అమ్మగా అమ్మకం లాభం " +
            "ಮಾರಿ ಮಾರಿದೆ ಮಾರಾಟ ಲಾಭ " +
            "விற்று விற்றேன் வித்தேன் விற்பனை லாபம்"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    private enum class Kind { ADVANCE, EXPENSE, WAGE, RECEIVED, LOAN_TAKEN, LOAN_GIVEN }

    private fun kindOf(word: String): Kind? = when {
        // "bike loan liya" is borrowing; "lent to friend" is lending; "loan ki kisht" (repaying) is spending.
        Items.isRepay(word) -> Kind.EXPENSE
        Items.isLendOnly(word) -> Kind.LOAN_GIVEN
        Items.isBorrowOnly(word) -> Kind.LOAN_TAKEN
        Items.isLoan(word) -> Kind.LOAN_TAKEN
        word in sellingVerbs -> Kind.WAGE
        Items.food(word) != null -> Kind.EXPENSE
        else -> kindOfWord(word)
    }

    private fun kindOfWord(word: String): Kind? = when (word) {
        in advance -> Kind.ADVANCE
        in expense -> Kind.EXPENSE
        else -> if (categoryOf(word) != null) Kind.EXPENSE else kindOfRest(word)
    }

    private fun categoryOf(word: String): ExpenseCategory? = when {
        word in otherExpenseHints -> null
        Items.isRepay(word) || Items.isLoan(word) -> ExpenseCategory.LOAN
        Items.food(word) != null -> ExpenseCategory.FOOD
        else -> categoryWords[word] ?: categories.firstOrNull { (_, ws) -> word in ws }?.first
    }

    private fun kindOfRest(word: String): Kind? = when (word) {
        in wage -> Kind.WAGE
        in received -> Kind.RECEIVED
        else -> null
    }

    /** The transcript's words, with numbers split off the money, hours and pieces words they are written onto. */
    fun tokensOf(transcript: String): List<String> =
        NumberWords.expand(Text.tokens(transcript)) { it in money || it in hours || it in pieces }

    private fun tokensOfWithBreaks(transcript: String): Pair<List<String>, Set<Int>> {
        val (base, baseBreaks) = Text.tokensWithBreaks(transcript)
        val glue: (String) -> Boolean = { it in money || it in hours || it in pieces }
        if (baseBreaks.isEmpty()) return NumberWords.expand(base, glue) to emptySet()
        val out = ArrayList<String>(base.size)
        val outBreaks = HashSet<Int>()
        var start = 0
        for (b in baseBreaks.sorted()) {
            if (b > start) out += NumberWords.expand(base.subList(start, b), glue)
            if (out.isNotEmpty()) outBreaks += out.size
            start = b
        }
        if (start < base.size) out += NumberWords.expand(base.subList(start, base.size), glue)
        return out to outBreaks
    }

    /** Every number spoken in [transcript], read exactly as [extract] reads it. */
    fun numbersIn(transcript: String): List<Double> =
        NumberWords.parse(tokensOf(transcript)).filterIsInstance<NumberWords.Num>().map { it.value }

    fun extract(transcript: String, today: java.time.LocalDate = java.time.LocalDate.now()): Extraction {
        val shiftMatch = SpokenShift.extract(transcript)
        val workingTranscript = shiftMatch?.cleanedTranscript ?: transcript
        val (rawTokens, rawBreaks) = tokensOfWithBreaks(workingTranscript)
        val rawToks = NumberWords.parse(rawTokens)
        if (shiftMatch == null) {
            query(transcript, rawTokens, rawToks)?.let { return Extraction(transcript, query = it) }
        }

        val dateMatch = SpokenDate.extract(workingTranscript, rawTokens, today)
        // Remove date-phrase tokens before money/number extraction so "5 December" or "3 days ago"
        // never turns "5" or "3" into a rupee amount, while preserving punctuation break positions.
        val tokens: List<String>
        val filteredBreaks: Set<Int>
        if (dateMatch != null && dateMatch.claimed.isNotEmpty()) {
            val outT = ArrayList<String>(rawTokens.size)
            val outB = HashSet<Int>()
            var carryBreak = false
            for (idx in rawTokens.indices) {
                if (idx in rawBreaks) carryBreak = true
                if (idx in dateMatch.claimed) continue
                if (carryBreak && outT.isNotEmpty()) outB += outT.size
                carryBreak = false
                outT += rawTokens[idx]
            }
            tokens = outT
            filteredBreaks = outB
        } else {
            tokens = rawTokens
            filteredBreaks = rawBreaks
        }
        val toks = NumberWords.parse(tokens)
        val punctBefore = toks.indices.filterTo(HashSet()) { idx -> toks[idx].start in filteredBreaks }
        val clauseOf = computeClauses(toks, punctBefore)
        val wordSet = tokens.toSet()

        val dayOffset = when {
            dateMatch != null -> dateMatch.dayOffset
            wordSet.any { it in dayBefore } -> -2
            wordSet.any { it in yesterday } -> -1
            else -> 0
        }
        val hasMultipleClauses = clauseOf.isNotEmpty() && clauseOf.last() > 0
        val explicitTodayWords = setOf(
            "today", "आज", "aaj", "ଆଜି", "ఈరోజు", "ఇవాళ", "ఇవ్వాళ", "ఈవేళ", "నేడు",
            "ఇవತ್ತು", "ಇವತ್ತು", "ಈವತ್ತು", "ಇಂದು", "இன்று", "இன்னைக்கு", "இன்னிக்கு", "இன்றைக்கு",
        ).map(Text::normalize).toSet()
        fun dayOffsetForClause(tokIdx: Int): Int {
            if (!hasMultipleClauses) return dayOffset
            val c = clauseOf[tokIdx]
            var hasYest = false; var hasDayBefore = false; var hasToday = false
            for (k in toks.indices) {
                if (clauseOf[k] != c) continue
                val w = (toks[k] as? Word)?.text ?: continue
                if (w in dayBefore.exact) hasDayBefore = true
                else if (w in yesterday.exact) hasYest = true
                else if (w in explicitTodayWords) hasToday = true
            }
            return when {
                hasDayBefore -> -2
                hasYest -> -1
                hasToday -> 0
                else -> dayOffset
            }
        }

        val halfDay = hasHalfDay(tokens)
        val overtime = hasOvertime(tokens)
        var hoursValue: Double? = null
        var piecesValue: Int? = null
        var rateValue: Double? = null
        val amounts = ArrayList<Int>() // indices into toks of money amounts

        var lowConfidence = false
        val claimedRateWords = HashSet<Int>()
        for ((i, tok) in toks.withIndex()) {
            if (tok !is Num) continue
            val next = (toks.getOrNull(i + 1) as? Word)?.text
            val next2 = (toks.getOrNull(i + 2) as? Word)?.text
            val prev = (toks.getOrNull(i - 1) as? Word)?.text
            val prev2 = (toks.getOrNull(i - 2) as? Word)?.text
            // "5 रुपये रेट": the rate word belongs to the number before it, so a number after
            // it ("रेट 100 एडवांस") is not also a rate.
            val rateWordAfter = when {
                next in rate -> i + 1
                next in money && next2 in rate -> i + 2
                else -> -1
            }
            if (rateWordAfter >= 0 && rateValue == null) claimedRateWords += rateWordAfter
            val isRate = rateWordAfter >= 0 || (prev in rate && (i - 1) !in claimedRateWords) ||
                prev in atWords || (prev in money && prev2 in atWords) ||
                (next in money && (next2 in pieces || next2 in hours || isPerWord(next2)))
            when {
                next in hours && (hoursValue == null || overtime) -> hoursValue = (hoursValue ?: 0.0) + tok.value
                next in pieces && piecesValue == null -> piecesValue = tok.value.toInt()
                isRate && rateValue == null -> rateValue = tok.value
                else -> amounts += i
            }
        }
        if (shiftMatch != null && hoursValue == null) hoursValue = shiftMatch.hours
        if (halfDay && hoursValue == null) hoursValue = 4.0

        val entries = ArrayList<DraftEntry>()
        var earned: Double? = null
        var earnedIdx: Int? = null
        val extraWorks = ArrayList<Pair<Int, Double>>() // additional distinct earning clauses in one utterance
        val paid = ArrayList<Pair<Int, Double>>()
        val hasWorkContext = hoursValue != null || piecesValue != null || halfDay || overtime || wordSet.any { it in workContext }

        if (rateValue != null) {
            val p = piecesValue
            val h = hoursValue
            if (p != null) earned = p * rateValue else if (h != null) earned = h * rateValue
            // Implausible for one day's work: almost certainly a misheard number.
            if (rateValue > 2000 || (earned ?: 0.0) > 20000) lowConfidence = true
        }

        val lineAt = LinkedHashMap<Int, Int>() // amount's token index → its place in entries
        for (i in amounts) {
            val value = (toks[i] as Num).value
            val cDay = dayOffsetForClause(i)
            val kinds = kindsNear(toks, i, clauseOf)
            val near = window(toks, i, clauseOf)
            val nearOvertime = overtime && near.any { (w, _) -> w in overtimeWords || w == "time" || w == "टाइम" }
            val clauseHasWork = near.any { (w, _) -> w in workContext }
            when {
                Kind.LOAN_GIVEN in kinds -> { lineAt[i] = entries.size; entries += DraftEntry(
                    EntryType.LOAN_GIVEN, Money.rupeesToPaise(value), dayOffset = cDay,
                ) }
                Kind.LOAN_TAKEN in kinds -> { lineAt[i] = entries.size; entries += DraftEntry(
                    EntryType.LOAN_TAKEN, Money.rupeesToPaise(value), dayOffset = cDay,
                ) }
                Kind.ADVANCE in kinds -> { lineAt[i] = entries.size; entries += DraftEntry(
                    EntryType.ADVANCE, Money.rupeesToPaise(value), dayOffset = cDay,
                ) }
                Kind.EXPENSE in kinds -> { lineAt[i] = entries.size; entries += DraftEntry(
                    EntryType.EXPENSE, Money.rupeesToPaise(value),
                    category = categoryNear(toks, i, clauseOf) ?: ExpenseCategory.OTHER, dayOffset = cDay,
                ) }
                Kind.WAGE in kinds -> {
                    when {
                        earned == null -> { earned = value; earnedIdx = i }
                        nearOvertime -> earned = earned + value
                        rateValue != null && abs(value - earned) < 0.01 -> { /* repeated pieces*rate total */ }
                        else -> extraWorks += i to value
                    }
                    if (Kind.RECEIVED in kinds) paid += i to value
                }
                Kind.RECEIVED in kinds -> paid += i to value
                nearOvertime -> { earned = (earned ?: 0.0) + value; if (earnedIdx == null) earnedIdx = i }
                !clauseHasWork && isSpendingSentence(toks, i, clauseOf) -> {
                    lineAt[i] = entries.size
                    entries += DraftEntry(
                        EntryType.EXPENSE, Money.rupeesToPaise(value),
                        category = categoryNear(toks, i, clauseOf) ?: ExpenseCategory.OTHER, dayOffset = cDay,
                    )
                }
                earned == null && hasWorkContext -> { earned = value; earnedIdx = i }
                else -> {
                    // "एक चुटकुला सुनाओ": a lone small number with no rupee word is just a word.
                    val saysMoney = (toks.getOrNull(i + 1) as? Word)?.text in money || (toks.getOrNull(i - 1) as? Word)?.text in money
                    if (value < 10 && !saysMoney) continue
                    // A bare amount: most often the day's wage. Ask the worker to check.
                    if (earned == null) { earned = value; earnedIdx = i }
                    lowConfidence = true
                }
            }
        }

        val loanPerson = if (entries.any { it.type == EntryType.LOAN_TAKEN || it.type == EntryType.LOAN_GIVEN || (it.type == EntryType.EXPENSE && it.category == ExpenseCategory.LOAN) }) {
            Contractors.extractLoanPerson(transcript)
        } else ""

        for ((i, code) in details(toks, lineAt.mapValues { entries[it.value] }, clauseOf, loanPerson)) {
            val at = lineAt.getValue(i)
            entries[at] = entries[at].copy(detail = code)
        }

        val contractor = Contractors.extract(workingTranscript)
        val eIdx = earnedIdx
        val workSource = if (earned != null && eIdx != null) {
            extractWorkSource(toks, eIdx, contractor, clauseOf)
        } else ""
        if (earned != null || hoursValue != null || piecesValue != null) {
            entries.add(
                0,
                DraftEntry(
                    type = EntryType.WORK,
                    amountPaise = Money.rupeesToPaise(earned ?: 0.0),
                    hours = hoursValue,
                    pieces = piecesValue,
                    ratePaise = rateValue?.let(Money::rupeesToPaise),
                    dayOffset = eIdx?.let(::dayOffsetForClause) ?: dayOffset,
                    detail = Detail(contractor = contractor, item = workSource, shift = shiftMatch?.label.orEmpty()).encode(),
                ),
            )
            if (earned == null) lowConfidence = true
        }
        var insertAt = if (earned != null || hoursValue != null || piecesValue != null) 1 else 0
        for ((wIdx, wVal) in extraWorks) {
            val src = extractWorkSource(toks, wIdx, contractor, clauseOf)
            entries.add(
                insertAt++,
                DraftEntry(
                    type = EntryType.WORK,
                    amountPaise = Money.rupeesToPaise(wVal),
                    dayOffset = dayOffsetForClause(wIdx),
                    detail = Detail(contractor = contractor, item = src).encode(),
                ),
            )
        }
        for ((pIdx, p) in paid) entries += DraftEntry(
            EntryType.PAYMENT, Money.rupeesToPaise(p), dayOffset = dayOffsetForClause(pIdx),
            detail = if (contractor.isNotEmpty()) Detail(contractor = contractor).encode() else "",
        )
        if (contractor.isNotEmpty()) {
            for (idx in entries.indices) {
                val e = entries[idx]
                if (e.type == EntryType.ADVANCE) {
                    entries[idx] = e.copy(detail = Detail.withContractor(e.detail, contractor))
                }
            }
        }

        return Extraction(transcript, entries = entries, lowConfidence = lowConfidence).sane()
    }

    private fun isPerWord(w: String?): Boolean = w != null && (w == "के" || w == "ke" || w == "per" || w == "ପ୍ରତି")

    private fun isClauseAnchor(w: String): Boolean =
        kindOf(w) != null || w in workContext || w in otherExpenseHints

    /**
     * Assigns each token in [toks] a clause id so multi-entry utterances ("I worked for 2000,
     * drank chai for 20, and 40 rupees is other expenses" — with or without commas, in English,
     * Hindi, Odia, Telugu, Kannada, or Tamil) never leak words from one item's clause onto another.
     * Single-number utterances stay one clause ("30 for chai and samosa" keeps both foods).
     */
    private fun computeClauses(toks: List<Tok>, punctBefore: Set<Int>): IntArray {
        val clauses = IntArray(toks.size)
        val nums = toks.indices.filter { toks[it] is Num }
        if (nums.size <= 1) return clauses

        val splits = ArrayList<Int>(nums.size - 1)
        var prevSplit = 0
        for (idx in 0 until nums.size - 1) {
            val a = nums[idx]
            val b = nums[idx + 1]
            val leftHasAnchor = (prevSplit until a).any { k ->
                val w = (toks[k] as? Word)?.text
                w != null && w !in separators && isClauseAnchor(w)
            }
            val split = findClauseSplit(toks, a, b, prevSplit, leftHasAnchor, punctBefore)
            splits += split
            prevSplit = split
        }

        var c = 0
        var sIdx = 0
        for (k in toks.indices) {
            while (sIdx < splits.size && k >= splits[sIdx]) {
                c++
                sIdx++
            }
            clauses[k] = c
        }
        return clauses
    }

    private fun findClauseSplit(
        toks: List<Tok>,
        a: Int,
        b: Int,
        prevSplit: Int,
        leftHasAnchor: Boolean,
        punctBefore: Set<Int>,
    ): Int {
        val puncts = ((a + 1)..b).filter { it in punctBefore }
        val sep = ((a + 1) until b).firstOrNull { (toks[it] as? Word)?.text in separators }

        // 1. Explicit punctuation & separators. If a comma follows a food-and-food pair
        //    ("20 chai and samosa, 50 auto"), prefer the comma so both foods stay on 20.
        if (sep != null) {
            val punctAfterSep = puncts.firstOrNull { it > sep }
            if (punctAfterSep != null) {
                val beforeSep = (toks.getOrNull(sep - 1) as? Word)?.text
                val afterSep = (toks.getOrNull(sep + 1) as? Word)?.text
                if (beforeSep != null && afterSep != null &&
                    Items.food(beforeSep) != null && Items.food(afterSep) != null
                ) {
                    return punctAfterSep
                }
            }
            // Skip any consecutive separators ("and then")
            var after = sep + 1
            while (after < b && (toks[after] as? Word)?.text in separators) after++
            return after
        }
        if (puncts.isNotEmpty()) {
            return when {
                puncts.size == 1 -> puncts[0]
                leftHasAnchor -> puncts.first()
                else -> puncts.last()
            }
        }

        // 2. Unpunctuated SOV clause-ending verb in (a+1 .. b-1): the verb finishes a's clause.
        var sovEnd = -1
        for (k in (a + 1) until b) {
            val w = (toks[k] as? Word)?.text ?: continue
            if (w in sovClauseEndVerbs) {
                var end = k
                while (end + 1 < b) {
                    val nxt = (toks[end + 1] as? Word)?.text ?: break
                    if (nxt in sovClauseEndVerbs || nxt in sovAuxVerbs) end++ else break
                }
                sovEnd = end
                break
            }
        }
        if (sovEnd >= 0) return sovEnd + 1

        // 3. Unpunctuated SVO clause-starting verb in English ("worked for 2000 drank chai for 20").
        val afterMoney = if ((toks.getOrNull(a + 1) as? Word)?.text in money) a + 2 else a + 1
        for (k in afterMoney until b) {
            val w = (toks[k] as? Word)?.text ?: continue
            if (w !in svoClauseStartVerbs) continue
            // If a had no label on its left and starts with a trailing participle ("500 earned ..."),
            // keep that participle with a unless it directly governs b ("500 rupees spent 20 on chai").
            if (!leftHasAnchor && k == afterMoney && w in englishTrailingParticiples) {
                val nextTok = toks.getOrNull(k + 1)
                val bHasRight = (b + 1 < toks.size) && (toks[b + 1] is Word)
                val governsB = (nextTok is Num && k + 1 == b && bHasRight && w in setOf("spent", "paid"))
                if (!governsB) continue
            }
            val prevW = if (k - 1 > a) (toks[k - 1] as? Word)?.text else null
            return if (prevW == "i" || prevW == "we") k - 1 else k
        }

        // 4. Unpunctuated shorthand lists ("tea 20 lunch 80 auto 50" vs "500 wage 20 tea").
        if (leftHasAnchor) return minOf(afterMoney, b)
        val anchors = (afterMoney until b).filter { k ->
            val w = (toks[k] as? Word)?.text
            w != null && isClauseAnchor(w)
        }
        if (anchors.size >= 2) return anchors[1]
        if (anchors.size == 1) {
            val k = anchors[0]
            val nextNum = ((b + 1) until toks.size).firstOrNull { toks[it] is Num } ?: toks.size
            val bHasRightAnchor = ((b + 1) until nextNum).any { j ->
                val w = (toks[j] as? Word)?.text
                w != null && w !in separators && isClauseAnchor(w)
            }
            if (bHasRightAnchor) return b
            if (k > afterMoney) return k
            val anchorWord = (toks[k] as? Word)?.text
            val isFoodOrCat = anchorWord != null &&
                categoryOf(anchorWord) != null &&
                anchorWord !in wage && anchorWord !in advance && anchorWord !in received
            return if (isFoodOrCat) k else b
        }
        return b
    }

    /** Words in amount [i]'s own clause (never leaking across clause boundaries), with distance. */
    private fun window(toks: List<Tok>, i: Int, clauseOf: IntArray): List<Pair<String, Int>> {
        val c = clauseOf[i]
        val out = ArrayList<Pair<String, Int>>()
        var j = i + 1
        while (j < toks.size && clauseOf[j] == c) {
            val t = toks[j] as? Word ?: break
            if (t.text !in separators) out += t.text to (j - i)
            j++
        }
        j = i - 1
        while (j >= 0 && clauseOf[j] == c) {
            val t = toks[j] as? Word ?: break
            if (t.text !in separators) out += t.text to (i - j) + 1
            j--
        }
        return out
    }

    /** Prepositions / postpositions that introduce a spending object ("200 for umbrella", "छाते के लिए 200 दिए"). */
    private val spendingPreps: Set<String> = (
        "for on towards लिए लिये का की के में पर को liye ka ki ke me par ko ପାଇଁ ରେ కి కు కోసం ಗೆ ಗಾಗಿ க்கு கு க்காக"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /** Everyday giving/cost/purchase verbs that turn "<item> <prep> <amount> <verb>" into spending. */
    private val spendingActionVerbs: Set<String> = (
        "gave give paid pay cost charged billed ordered bought buy purchased " +
            "दिया दिए दी लगा लगे लगी भरा भरी कटा कटे गया गए गई लिया ली liye diya diye laga lage bhara kata gaya liya " +
            "ଦେଲି ଦେଇଛି ଲାଗିଲା ଭରିଲି ଗଲା କିଣିଲି " +
            "ఇచ్చాను ఇచ్చా పెట్టాను కట్టాను అయింది అయ్యింది పోయింది కొన్నాను కొన్నా " +
            "ಕೊಟ್ಟೆ ಕಟ್ಟಿದೆ ಆಯ್ತು ಆಯಿತು ಹೋಯ್ತು ಕೊಂಡೆ ಖರೀದಿಸಿದೆ " +
            "கொடுத்தேன் குடுத்தேன் கட்டினேன் ஆச்சு போச்சு வாங்கினேன் வாங்குனேன்"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /** Words indicating the employer/contractor paid the worker ("contractor paid 500", "got paid 500"). */
    private val employerPaidHints: Set<String> = (
        "got was me employer contractor boss owner seth malik thekedar mestri mistri " +
            "ठेकेदार मालिक सेठ मिस्त्री मेस्त्री ଠିକାଦାର ମାଲିକ మేస్త్రి కాంట్రాక్టర్ ಮೇಸ್ತ್ರಿ ಕಂಟ್ರಾಕ್ಟರ್ மேஸ்திரி கான்ட்ராக்டர் முதலாளி"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /**
     * Generalised sentence-formation detector for spending on arbitrary items not in any fixed
     * dictionary ("200 for umbrella", "wall clock cost 350", "छाते के लिए 200 दिए", "200 का थैला लिया",
     * "గొడుగుకు 200 ఇచ్చాను", "ಛತ್ರಿಗೆ 200 ಕೊಟ್ಟೆ", "குடைக்கு 200 கொடுத்தேன்", "ଛତା ପାଇଁ 200 ଦେଲି").
     */
    private fun isSpendingSentence(toks: List<Tok>, i: Int, clauseOf: IntArray): Boolean {
        val near = window(toks, i, clauseOf).map { it.first }
        if (near.any { it in employerPaidHints || it in wage || it in advance || it in workContext || Items.isLoan(it) }) return false
        val label = extractItemLabel(toks, i, clauseOf)
        if (label.isEmpty()) return false
        val hasPrep = near.any { w ->
            w in spendingPreps ||
                w.endsWith("కి") || w.endsWith("కు") ||
                w.endsWith("ಗೆ") || w.endsWith("ಕ್ಕೆ") ||
                w.endsWith("க்கு") || w.endsWith("க்காக") ||
                w.endsWith("କୁ")
        }
        val hasVerb = near.any { it in spendingActionVerbs }
        // Either "<amount> for/on <item>" (English preposition + item), or "<item> cost <amount>",
        // or Indic "<item> <postposition> <amount> <spending verb>" / "<item> <amount> <purchase verb>".
        val hasDirectEnglishPrep = near.any { it == "for" || it == "on" || it == "towards" }
        val hasStrongCostOrBuy = near.any { it in setOf("cost", "charged", "billed", "ordered", "bought", "purchased") }
        return hasDirectEnglishPrep || hasStrongCostOrBuy || (hasPrep && hasVerb)
    }

    private fun kindsNear(toks: List<Tok>, i: Int, clauseOf: IntArray): Set<Kind> {
        val near = window(toks, i, clauseOf)
        val nearWords = near.map { it.first }
        val hits = near.mapNotNull { (w, d) -> kindOf(w)?.let { it to d } }
        val hasOtherHint = nearWords.any { it in otherExpenseHints }
        val hasWorkWord = nearWords.any { it in workContext }
        val gaveMe = nearWords.contains("me") && nearWords.any { it == "gave" || it == "paid" || it == "sent" || it == "transferred" }

        if (hits.isEmpty()) {
            return when {
                gaveMe -> setOf(Kind.RECEIVED)
                hasOtherHint && nearWords.any { it in money || it in expense } -> setOf(Kind.EXPENSE)
                hasWorkWord && !hasOtherHint -> setOf(Kind.WAGE)
                else -> emptySet()
            }
        }
        val nearest = hits.minOf { it.second }
        val primary = hits.filter { it.second == nearest }.map { it.first }.toMutableSet()
        // "मजदूरी मिली": wage and received belong together even when not equally near.
        val all = hits.map { it.first }.toSet()

        // 1. Loan repayment ("bike loan ki kisht", "राजू का उधार चुकाया") is spending.
        if (nearWords.any { Items.isRepay(it) }) return setOf(Kind.EXPENSE)

        // 2. Employer advance ("contractor se advance liya", "300 एडवांस लिया") stays ADVANCE.
        if (Kind.ADVANCE in all) return setOf(Kind.ADVANCE)

        // 3. Personal / friend / bank loans: distinguish loan given (lent) vs loan taken (borrowed).
        if (Kind.LOAN_GIVEN in all || Kind.LOAN_TAKEN in all) {
            val isLend = nearWords.any { Items.isLendOnly(it) } ||
                (nearWords.any { Items.isLoanGiveVerb(it) } &&
                    nearWords.none { Items.isLoanTakeVerb(it) } &&
                    nearWords.none { it in employerPaidHints })
            return setOf(if (isLend) Kind.LOAN_GIVEN else Kind.LOAN_TAKEN)
        }

        // 4. Disambiguate English "paid" ("paid 200 for umbrella" = EXPENSE; "contractor paid 500" / "got paid 500" = RECEIVED),
        //    "X gave me 500" (= RECEIVED), and Tamil "வாங்கினேன்" ("குடை 200 வாங்கினேன்" = EXPENSE; "சம்பளம் 1500 வாங்கினேன்" = RECEIVED).
        if (gaveMe && Kind.EXPENSE !in all && Kind.ADVANCE !in all) {
            return setOf(Kind.RECEIVED)
        }
        if (Kind.RECEIVED in all && Kind.WAGE !in all && nearWords.none { it in employerPaidHints }) {
            val hasPaidOrTamilBuy = nearWords.any { it == "paid" || it == "வாங்கினேன்" || it == "வாங்குனேன்" || it == "வாங்கிட்டேன்" }
            if (hasPaidOrTamilBuy && (Kind.EXPENSE in all || isSpendingSentence(toks, i, clauseOf))) {
                return setOf(Kind.EXPENSE)
            }
        }

        // 5. Earning / selling ("earned 600 from selling vegetables", "sold milk for 400", "सब्जी बेचकर 600 कमाए"):
        //    goods/food/travel nouns inside an earning clause name the income source, not an expense.
        if (Kind.WAGE in all && nearWords.none { it in expense }) {
            return if (Kind.RECEIVED in all) setOf(Kind.WAGE, Kind.RECEIVED) else setOf(Kind.WAGE)
        }

        // 6. Clause-local work context ("I worked for 2000", "2000 పని చేశాను", "2000 ଟଙ୍କା କାମ କଲି"):
        //    when work words sit in this amount's own clause with no expense/loan/advance, it is WAGE.
        if (hasWorkWord && Kind.EXPENSE !in all && !hasOtherHint) {
            return if (Kind.RECEIVED in all) setOf(Kind.WAGE, Kind.RECEIVED) else setOf(Kind.WAGE)
        }

        if (primary.any { it == Kind.WAGE || it == Kind.RECEIVED }) {
            if (Kind.WAGE in all) primary += Kind.WAGE
            if (Kind.RECEIVED in all) primary += Kind.RECEIVED
        }
        if (Kind.EXPENSE in all && Kind.WAGE !in all) return setOf(Kind.EXPENSE)
        return primary
    }

    private fun categoryNear(toks: List<Tok>, i: Int, clauseOf: IntArray): ExpenseCategory? {
        val near = window(toks, i, clauseOf)
        // A loan word anywhere beside the amount decides: "bike ki kisht" is a loan, not travel.
        if (near.any { (w, _) -> Items.isRepay(w) || Items.isLoan(w) }) return ExpenseCategory.LOAN
        // In label-first multi-item utterances ("morning tea 20, lunch 80, shirt 400"), prefer a
        // category in this amount's own clause before borrowing anything else.
        val own = clauseTokens(toks, i, clauseOf).reversed().firstNotNullOfOrNull { pos ->
            (toks[pos] as? Word)?.text?.let(::categoryOf)
        }
        if (own != null) return own
        if (near.any { (w, _) -> w in otherExpenseHints }) return ExpenseCategory.OTHER
        return near.mapNotNull { (w, d) -> categoryOf(w)?.let { it to d } }.minByOrNull { it.second }?.first
    }

    /** Generic words stripped when capturing a freeform spoken item label ("bought shirt 400" -> "Shirt"). */
    private val itemStopWords: Set<String> = (
        "for on of a an the my me i we you he she they to in at with from by towards about around worth total just only also some new one two " +
            "is are was were be been it this that other others misc miscellaneous extra remaining general " +
            "day days today yesterday tomorrow paid pay paying spend spent spending bought buy buying purchase purchased gave give giving given " +
            "drank drink drinking ate eat eating " +
            "put putted made make did do cost costs charged billed ordered went gone used had got took take " +
            "price expense expenses rs inr rupee rupees rupess rupes rupies rupya rupiya rupiye taka money cash amount bill item thing stuff " +
            "आज कल परसों दिन रोज रोज़ में पर पे के का की को से ने एक मैंने मेरा मेरे मेरी यह ये वह वो लिए लिये लिया ली दिया दी दिए किया की किए कर करा हुआ हुई हुए लगा लगे लगी भरा भरी कटा कटे गया गए गई डाला डाले देना लेना वाला वाली वाले खर्च खर्चा रुपये रुपए रुपया पैसे पैसा था थी थे है हैं बाकी अन्य इतर फुटकर पी पिया पीया खाया खाई खाए " +
            "kharch kharcha kharida kharidi liya diya diye kiya hua laga lage bhara kata gaya aaj kal parso din roz ke ka ki ko me par se ne ek maine mera mere liye baki anya pi piya khaya khayi " +
            "ଆଜି କାଲି ଗତକାଲି ପଅରଦିନ ଦିନ ରୋଜ ପାଇଁ ରେ ର କୁ ଟଙ୍କା ପଇସା ଖର୍ଚ୍ଚ ଖର୍ଚ କିଣିଲି ଦେଲି ଦେଇଛି ନେଲି ଭରିଲି ଲାଗିଲା ଗଲା ହେଲା କଲି କରିଛି ହୋଇଛି ଥିଲା ଅଛି ଅନ୍ୟ ଅନ୍ୟାନ୍ୟ ଫୁଟକର ପିଇଲି ପିଇଲା ଖାଇଲି ଖାଇଲା " +
            "ఈరోజు ఈ రోజు రోజుకు రోజుకి ఇవాళ ఇవాళ్టి నిన్న మొన్న కోసం కి కు లో నా నేను మా మేము ఖర్చు ఖర్చులు ఖర్చుపెట్టాను ఖర్చుచేశాను కొన్నాను కొన్నా ఇచ్చాను ఇచ్చా ఇచ్చాం ఇచ్చేసాను పెట్టాను పెట్టా పెట్టాము పెట్టను పెట్టిన కట్టాను కట్టా కట్టాము చేశాను చేసాను చేశా చేశాము వాడాను వాడా తీసుకున్నాను తీసుకున్నా రూపాయలు రూపాయి డబ్బు డబ్బులు అయింది అయ్యింది అయిన పోయింది నుండి నుంచి వరకు మొత్తం కలిపి ఇతర వేరే మిగతా మిగిలిన ఇతరత్రా ఇతరే తాగాను తాగా తాగాం తిన్నాను తిన్నా తిన్నాం " +
            "ಇವತ್ತು ಈ ದಿನ ದಿನಕ್ಕೆ ನಿನ್ನೆ ಮೊನ್ನೆ ಗೆ ಗಾಗಿ ನಾನು ನಮ್ಮ ಖರ್ಚು ಕೊಂಡೆ ಖರೀದಿಸಿದೆ ಕೊಟ್ಟೆ ಕೊಟ್ಟಿದ್ದೀನಿ ಕಟ್ಟಿದೆ ಕಟ್ಟಿದ್ದೀನಿ ಮಾಡಿದೆ ಮಾಡಿದ್ದೀನಿ ಹಾಕಿದೆ ತಗೊಂಡೆ ರೂಪಾಯಿ ದುಡ್ಡು ಹಣ ಆಯ್ತು ಆಯಿತು ಹೋಯ್ತು ಇದೆ ಇತ್ತು ಇತರ ಬೇರೆ ಉಳಿದ ಕುಡಿದೆ ಕುಡಿದ ತಿಂದೆ ತಿಂದ " +
            "இன்று இன்னைக்கு இன்னிக்கு நாள் தினம் நேத்து முந்தாநாள் க்கு கு க்காக ல நான் என் செலவு செலவாச்சு வாங்கினேன் வாங்குனேன் வாங்கிட்டேன் கொடுத்தேன் குடுத்தேன் கட்டினேன் பண்ணினேன் பண்ணேன் செஞ்சேன் செய்தேன் போட்டேன் ரூபாய் ரூபா காசு பணம் ஆச்சு ஆயிடுச்சு போச்சு மற்ற மத்த வேற வேறு இதர குடிச்சேன் குடித்தேன் சாப்பிட்டேன் சாப்டேன்"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /**
     * The foods, meal, loan, or freeform expense item said with each amount ([lines]: token index
     * of the amount → its line). Food and meal words stay strictly inside their own clause so
     * "earned 500 selling vegetables, drank chai for 20" never leaks "vegetables" onto 20.
     */
    private fun details(
        toks: List<Tok>,
        lines: Map<Int, DraftEntry>,
        clauseOf: IntArray,
        loanPerson: String = "",
    ): Map<Int, String> {
        if (lines.isEmpty()) return emptyMap()
        val foods = HashMap<Int, LinkedHashSet<String>>()
        val meals = HashMap<Int, Meal>()
        fun nearestInClause(p: Int, among: Collection<Int>): Int? {
            val c = clauseOf[p]
            val sameClause = among.filter { clauseOf[it] == c }
            if (sameClause.isEmpty()) return null
            return sameClause.minWithOrNull(compareBy<Int>({ kotlin.math.abs(it - p) }, { if (it > p) 0 else 1 }))
        }
        val foodLines = lines.filterValues { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.FOOD }.keys
        var p = 0
        while (p < toks.size) {
            val w = (toks[p] as? Word)?.text
            if (w == null) { p++; continue }
            val next = (toks.getOrNull(p + 1) as? Word)?.text
            val pairFood = if (next != null && clauseOf[p + 1] == clauseOf[p]) Items.foodPair(w, next) else null
            if (pairFood != null) {
                nearestInClause(p, foodLines)?.let { foods.getOrPut(it) { LinkedHashSet() } += pairFood }
                p += 2
                continue
            }
            Items.food(w)?.let { f -> nearestInClause(p, foodLines)?.let { foods.getOrPut(it) { LinkedHashSet() } += f } }
            Items.meal(w)?.let { m -> nearestInClause(p, foodLines)?.let { meals.putIfAbsent(it, m) } }
            p++
        }
        val loanLineCount = lines.values.count {
            it.type == EntryType.LOAN_TAKEN || it.type == EntryType.LOAN_GIVEN || it.category == ExpenseCategory.LOAN
        }
        return lines.mapValues { (i, d) ->
            val near = window(toks, i, clauseOf)
            val isLoan = d.type == EntryType.LOAN_TAKEN || d.type == EntryType.LOAN_GIVEN ||
                d.category == ExpenseCategory.LOAN || (d.type == EntryType.ADVANCE && near.any { (w, _) -> Items.isLoan(w) })
            val lineFoods = foods[i]?.toList().orEmpty()
            val lineMeal = meals[i]
            val itemLabel = if (d.type == EntryType.EXPENSE && !isLoan && lineFoods.isEmpty() && lineMeal == null) {
                extractItemLabel(toks, i, clauseOf)
            } else ""
            val clauseLoanPerson = if (isLoan) {
                if (loanLineCount > 1) {
                    val cText = clauseTokens(toks, i, clauseOf).mapNotNull { (toks[it] as? Word)?.text }.joinToString(" ")
                    val found = Contractors.extractLoanPerson(cText)
                    if (found.isNotEmpty()) {
                        if (found[0] in 'a'..'z') found[0].uppercaseChar() + found.substring(1) else found
                    } else loanPerson
                } else {
                    loanPerson
                }
            } else ""
            Detail(
                foods = lineFoods,
                meal = lineMeal,
                loan = isLoan,
                loanKind = if (isLoan) near.sortedBy { it.second }.firstNotNullOfOrNull { (w, _) -> Items.loanKind(w) } else null,
                contractor = clauseLoanPerson,
                item = itemLabel,
            ).encode()
        }.filterValues { it.isNotEmpty() }
    }

    /** Token positions belonging to amount [i]'s own clause (excluding separators). */
    private fun clauseTokens(toks: List<Tok>, i: Int, clauseOf: IntArray): List<Int> {
        val c = clauseOf[i]
        val out = ArrayList<Int>()
        for (k in toks.indices) {
            if (clauseOf[k] != c) continue
            val w = (toks[k] as? Word)?.text ?: continue
            if (w !in separators) out += k
        }
        return out
    }

    /**
     * Captures a clean 1–3 word spoken item label from amount [i]'s local clause ("bought umbrella 180"
     * -> "Umbrella", "gas cylinder 900" -> "Gas cylinder", "चप्पल 200" -> "चप्पल").
     */
    private fun extractItemLabel(toks: List<Tok>, i: Int, clauseOf: IntArray): String {
        val meaningful = clauseTokens(toks, i, clauseOf)
            .mapNotNull { (toks[it] as? Word)?.text }
            .filter { w ->
                (if (w.all { it in 'a'..'z' }) w.length >= 3 || w in setOf("tv", "ac") else w.length >= 2) &&
                    w !in itemStopWords &&
                    w !in money &&
                    w !in expense &&
                    w !in otherExpenseHints &&
                    w !in yesterday &&
                    w !in dayBefore &&
                    w !in separators &&
                    w !in workContext &&
                    w !in wage &&
                    w !in received &&
                    w !in advance &&
                    !w.all(Char::isDigit)
            }
            .distinct()
            .take(3)
        if (meaningful.isEmpty()) return ""
        val joined = meaningful.joinToString(" ")
        val first = joined[0]
        return if (first in 'a'..'z') first.uppercaseChar() + joined.substring(1) else joined
    }

    /** Extra filler words stripped when capturing an earning source ("earned 600 from selling vegetables" -> "Selling vegetables"). */
    private val workSourceStopWords: Set<String> = (
        "i've ive have has had am was were been will would can could doing done work worked working job jobs shift full half overtime " +
            "from by through via doing made make making earn earned earning earnings income wage wages salary pay paid payment " +
            "got get getting received receive receiving came come " +
            "कमाया कमाए कमाई कमाकर कमाने आमदनी मजदूरी मज़दूरी काम किया करके करना मिला मिले मिली आया आए आई से द्वारा पर में को का की के लिए " +
            "ରୋଜଗାର କଲି କାମ କରି ମିଳିଲା ରୁ ଠାରୁ " +
            "సంపాదించాను సంపాదించా సంపాదన పని చేశాను చేసి వచ్చింది నుండి నుంచి ద్వారా తో " +
            "ಸಂಪಾದಿಸಿದೆ ಸಂಪಾದನೆ ಕೆಲಸ ಮಾಡಿದೆ ಮಾಡಿ ಬಂತು ಸಿಕ್ತು ಇಂದ ನಿಂದ ಮೂಲಕ " +
            "சம்பாதிச்சேன் சம்பாதித்தேன் வருமானம் வேலை செஞ்சேன் செய்து கிடைச்சது வந்துச்சு இருந்து மூலம்"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /**
     * Captures a short, clean earning source from the earned amount's clause ("earned 600 from
     * selling vegetables" -> "Selling vegetables", "ऑटो चलाकर 700 कमाए" -> "ऑटो चलाकर"), returning
     * "" for ordinary wage entries ("worked 8 hours earned 600"). Purely descriptive — never alters totals.
     */
    private fun extractWorkSource(toks: List<Tok>, i: Int, contractor: String, clauseOf: IntArray): String {
        val contractorWords = Text.tokens(contractor).map(Text::normalize).toSet()
        val meaningful = clauseTokens(toks, i, clauseOf)
            .mapNotNull { (toks[it] as? Word)?.text }
            .filter { w ->
                (if (w.all { it in 'a'..'z' }) w.length >= 3 else w.length >= 2) &&
                    w !in itemStopWords &&
                    w !in workSourceStopWords &&
                    w !in money &&
                    w !in hours &&
                    w !in pieces &&
                    w !in rate &&
                    w !in wage &&
                    w !in received &&
                    w !in workContext &&
                    w !in yesterday &&
                    w !in dayBefore &&
                    w !in separators &&
                    w !in employerPaidHints &&
                    w !in contractorWords &&
                    !w.all(Char::isDigit)
            }
            .distinct()
            .take(4)
        if (meaningful.isEmpty()) return ""
        val joined = meaningful.joinToString(" ")
        val first = joined[0]
        return if (first in 'a'..'z') first.uppercaseChar() + joined.substring(1) else joined
    }

    private val lastWeek = QueryPeriod.LAST_WEEK
    private val periodSets: List<Pair<QueryPeriod, Keywords>> = listOf(
        QueryPeriod.DAY to (QuestionWords.day + periodWords[0].second),
        QueryPeriod.WEEK to (QuestionWords.week + periodWords[1].second),
        QueryPeriod.MONTH to (QuestionWords.month + periodWords[2].second),
        QueryPeriod.YEAR to (QuestionWords.year + periodWords[3].second),
    )
    private val yesterdayAsked = QuestionWords.yesterday + yesterday

    /** The period a question names: "this week", "इस मंथ का", "ଗଲା ସପ୍ତାହ", "நேத்து"; null when none. */
    private fun periodOf(tokens: List<String>): QueryPeriod? {
        for ((i, t) in tokens.withIndex()) {
            // Exact, or one letter off for a long word: short ones ("இந்த", this) are too close to other words.
            val long = t.codePointCount(0, t.length) >= 6
            val p = periodSets.firstOrNull { (_, ws) -> t in ws.exact || (long && t in ws) }?.first ?: continue
            // "last week", "पिछले महीने": the word right before decides.
            val last = i > 0 && tokens[i - 1] in QuestionWords.last
            return when {
                last && p == QueryPeriod.WEEK -> lastWeek
                last && p == QueryPeriod.MONTH -> QueryPeriod.LAST_MONTH
                else -> p
            }
        }
        return if (tokens.any { it in yesterdayAsked.exact }) QueryPeriod.YESTERDAY else null
    }

    /** The period explicitly named in [transcript], or null when none was spoken. */
    fun periodIn(transcript: String): QueryPeriod? =
        periodOf(tokensOf(transcript).map { it.removeSuffix("'s") })

    /**
     * A question about the worker's records: its period and topic, or null when the
     * utterance is not one. Clear topic words ("pending", "took from the contractor", "where
     * did the money go") decide the topic; looser clues (a category such as "phone", "got",
     * "work") count only together with a real question word, so "मेरा फोन चार्ज नहीं हो रहा"
     * or "where is the hospital" never become ledger questions.
     */
    private fun query(transcript: String, rawTokens: List<String>, toks: List<Tok>): Query? {
        val q = QuestionWords
        val tokens = rawTokens.map { it.removeSuffix("'s") }
        // Short words must match exactly: one letter turns "कितने" (how many) into "किसने" (who),
        // "बकाया" (dues) into "बनाया" (made), "ఎన్ని" (how many) into "అన్ని" (all).
        fun hasExactish(k: Keywords) = tokens.any { t -> t in k.exact || k.hasStem(t) || (t.codePointCount(0, t.length) >= 6 && t in k) }

        if (hasExactish(minWageWords) || hasExactish(q.minimum)) return Query(QueryPeriod.DAY, QueryTopic.MIN_WAGE)
        // "how much" with amounts in it is an entry, not a question.
        if (toks.any { it is Num && abs(it.value) > 1.0 }) return null

        val strongAsk = hasExactish(q.howMuch) || hasExactish(questionWords) || hasExactish(q.request)
        val weakAsk = hasExactish(q.weakAsk)
        val ledgerNoun = hasExactish(q.ledger)
        val period = periodOf(tokens)
        val employer = hasExactish(q.employer)
        val money = hasExactish(q.moneyNoun)
        // "last" before a week or month ("ଗଲା ସପ୍ତାହ", "போன மாசம்") is not "went" (ଗଲା) or "phone" (போன்).
        val lastBeforePeriod = tokens.indices.filter { i ->
            tokens[i] in q.last.exact && tokens.getOrNull(i + 1)?.let { n -> periodSets.any { (_, ws) -> n in ws.exact } } == true
        }.toSet()
        val went = tokens.withIndex().any { (i, t) ->
            i !in lastBeforePeriod && (t in q.went.exact || (t.codePointCount(0, t.length) >= 6 && t in q.went))
        }
        val english = tokens.joinToString(" ")
        // "did I get my full wages", "पूरा पैसा मिला क्या", "முழு கூலி கிடைச்சுதா": a yes/no
        // question about whether anything is still owed.
        val fullyPaid = hasExactish(q.full) && hasExactish(q.got) && !hasExactish(q.howMuch) && !ledgerNoun

        val hasLoanWord = tokens.any { Items.isLoan(it) }
        val explicit: QueryTopic? = when {
            hasLoanWord && !hasExactish(q.employer) && !hasExactish(advance) -> QueryTopic.LOAN
            hasExactish(dueWords) || hasExactish(q.due) || tokens.any { it in q.dueExact } || fullyPaid || (employer && hasExactish(q.not)) ||
                (employer && "pay me" in english) || "have to get" in english -> QueryTopic.DUE
            hasExactish(advance) || hasExactish(q.advance) || (employer && hasExactish(q.took)) -> QueryTopic.ADVANCE
            hasExactish(expense) || hasExactish(q.spent) || (went && money) -> QueryTopic.EXPENSE
            hasExactish(wage) || hasExactish(q.earned) || (money && hasExactish(q.made)) -> QueryTopic.EARNED
            else -> null
        }
        val quantity = tokens.any { t -> t in q.howMuch.exact && t !in q.what.exact }
        val askedCategory: ExpenseCategory? = tokens.withIndex().firstNotNullOfOrNull { (i, t) ->
            if (i in lastBeforePeriod) null
            else when {
                Items.food(t) != null -> ExpenseCategory.FOOD
                Items.isRepay(t) || Items.isLoan(t) -> ExpenseCategory.LOAN
                else -> categories.firstOrNull { (_, ws) ->
                    t in ((ws as? Keywords)?.exact ?: ws) || (t.codePointCount(0, t.length) >= 6 && t in ws)
                }?.first
            }
        }
        val category = askedCategory != null
        val implied: QueryTopic? = when {
            explicit != null || !strongAsk -> null
            // A thing bought counts only with money or spending in the sentence: "ट्रेन कितने बजे है" asks the time.
            // ... and only when it asks "how much", not "what": "ଆଜି ଖାଇବାକୁ କଣ ଅଛି" asks what there is to eat.
            // "ट्रेन कितने बजे है" asks the time.
            (hasExactish(q.spendingThings) || category || went) && (money || went || quantity) &&
                tokens.none { it in q.clock.exact || it in q.price.exact } -> QueryTopic.EXPENSE
            hasExactish(q.got) || hasExactish(q.work) || hasExactish(workContext) -> QueryTopic.EARNED
            else -> null
        }
        // A guessed topic (from "work", "came", a thing bought) needs "how much" to be about
        // something the app knows: in "आज कितने लोग काम पर आए", "ఎంత మంది", "எத்தனை பேர்" it
        // counts people, not money. The word right after "how much" says what is counted.
        val known: (String) -> Boolean = { t ->
            t in Keywords.known || t in q.filler.exact || periodSets.any { (_, ws) -> t in ws.exact } || t in yesterdayAsked.exact ||
                listOf(q.earned, q.spent, q.advance, q.due, q.got, q.went, q.moneyNoun, q.spendingThings).any { it.hasStem(t) }
        }
        val counted = tokens.withIndex().firstOrNull { (_, t) -> t in q.howMuch.exact }?.let { (i, _) -> tokens.getOrNull(i + 1) }
        if (implied != null && counted != null && !known(counted)) return null
        val topic = explicit ?: implied ?: QueryTopic.ALL
        // Is it a question at all? "how much", "tell me"; "where"/"did" with a ledger topic;
        // "this week's earnings please" (a period and a topic); "my balance".
        val exactBalanceWords = setOf(
            "balance", "due", "baki", "baaki", "bakaya",
            "बाकी", "बकाया", "बाकि", "शेष", "ବାକି", "బాకీ", "బ్యాలెన్స్", "ಬಾಕಿ", "ಬ್ಯಾಲೆನ್ಸ್", "பாக்கி", "பேலன்ஸ்",
        )
        val shortDirectBalance = tokens.size <= 4 && tokens.any { it in exactBalanceWords } && !tokens.any { it in setOf("add", "enter", "write", "record") }
        val asks = strongAsk || fullyPaid || shortDirectBalance || (weakAsk && explicit != null) || (period != null && (explicit != null || ledgerNoun))
        // "सरकारी रेट क्या है", "what is the government rate": the official minimum wage.
        if (hasExactish(q.government) && (strongAsk || weakAsk)) return Query(QueryPeriod.DAY, QueryTopic.MIN_WAGE)
        if (!asks) return null
        if (topic == QueryTopic.ALL) {
            // "What is your name?", "आज बारिश होगी क्या": asking, but nothing about the records.
            if (!ledgerNoun && !(strongAsk && period != null)) return null
            // "how hot is it today", "आज कितनी गर्मी है": every word but the period, "how much"
            // and fillers must be about the records, or it asks about something else.
            if (!ledgerNoun && !tokens.all { t ->
                    t in q.filler.exact || t in q.howMuch.exact || t in questionWords.exact || t in q.request.exact ||
                        t in q.last.exact || t in q.moneyNoun.exact || t in q.got.exact || t in q.full.exact ||
                        t in yesterdayAsked.exact || periodSets.any { (_, ws) -> t in ws.exact }
                }
            ) return null
            // "मेरा हिसाब कोई और देख सकता है क्या" is about privacy, not a request for the account.
            if (!strongAsk && period == null) return null
        }
        val contractor = Contractors.extract(transcript).ifEmpty {
            if (topic == QueryTopic.LOAN) Contractors.extractLoanPerson(transcript) else ""
        }
        return Query(period ?: QueryPeriod.WEEK, topic, contractor, category = if (topic == QueryTopic.EXPENSE) askedCategory else null)
    }

    /**
     * Voice-patch a single draft on the Review screen ("no, 550", "make it 450", "yesterday",
     * "no, advance", "clothes") without discarding the whole draft. Returns null if the utterance
     * is a plain yes/no or doesn't clearly specify a change.
     */
    fun patchSingleDraft(draft: DraftEntry, transcript: String, today: java.time.LocalDate = java.time.LocalDate.now()): DraftEntry? {
        val rawTokens = tokensOf(transcript)
        if (rawTokens.isEmpty()) return null
        val dateMatch = SpokenDate.extract(transcript, rawTokens, today)
        val tokens = if (dateMatch != null && dateMatch.claimed.isNotEmpty()) {
            rawTokens.filterIndexed { idx, _ -> idx !in dateMatch.claimed }
        } else rawTokens
        val toks = NumberWords.parse(tokens)
        val wordSet = tokens.toSet()
        var updated = draft
        var changed = false

        // 1. Day patch ("5 December", "3 days ago", "yesterday", "day before", "today")
        when {
            dateMatch != null -> if (updated.dayOffset != dateMatch.dayOffset) { updated = updated.copy(dayOffset = dateMatch.dayOffset); changed = true }
            wordSet.any { it in dayBefore } -> if (updated.dayOffset != -2) { updated = updated.copy(dayOffset = -2); changed = true }
            wordSet.any { it in yesterday } -> if (updated.dayOffset != -1) { updated = updated.copy(dayOffset = -1); changed = true }
            wordSet.any { it in periodWords[0].second } -> if (updated.dayOffset != 0) { updated = updated.copy(dayOffset = 0); changed = true }
        }

        // 2. Single clear amount patch ("no, 550", "make it 450")
        val nums = toks.filterIsInstance<Num>().map { it.value }.filter { it > 0.0 && Money.rupeesToPaise(it) in 1..Money.MAX_PAISE }
        if (nums.size == 1) {
            val paise = Money.rupeesToPaise(nums.single())
            if (paise != updated.amountPaise) {
                updated = updated.copy(amountPaise = paise)
                changed = true
            }
        }

        // 3. Entry type / expense category patch ("advance", "expense", "work", "received", "clothes")
        val askedCat = tokens.firstNotNullOfOrNull { categoryOf(it) }
        when {
            wordSet.any { it in advance } -> if (updated.type != EntryType.ADVANCE) {
                updated = updated.copy(type = EntryType.ADVANCE, category = null); changed = true
            }
            wordSet.any { it in received } && !wordSet.any { it in wage } -> if (updated.type != EntryType.PAYMENT) {
                updated = updated.copy(type = EntryType.PAYMENT, category = null); changed = true
            }
            wordSet.any { it in wage } || wordSet.any { it in workContext } -> if (updated.type != EntryType.WORK) {
                updated = updated.copy(type = EntryType.WORK, category = null); changed = true
            }
            askedCat != null -> if (updated.type != EntryType.EXPENSE || updated.category != askedCat) {
                updated = updated.copy(type = EntryType.EXPENSE, category = askedCat); changed = true
            }
            wordSet.any { it in expense } -> if (updated.type != EntryType.EXPENSE) {
                updated = updated.copy(type = EntryType.EXPENSE, category = updated.category ?: ExpenseCategory.OTHER); changed = true
            }
        }

        return updated.takeIf { changed }
    }

    /** Classifies any short merchant or note text into an [ExpenseCategory], or null if generic. */
    fun expenseCategoryIn(text: String): ExpenseCategory? =
        tokensOf(text).firstNotNullOfOrNull { categoryOf(it) }
}
