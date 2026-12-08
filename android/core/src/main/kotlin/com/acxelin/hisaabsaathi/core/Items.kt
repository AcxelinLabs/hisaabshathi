package com.acxelin.hisaabsaathi.core

/** Which meal some food was for, when the worker says so. */
enum class Meal { BREAKFAST, LUNCH, SNACK, DINNER }

/** What a loan was for or with whom, when the worker says so ("bike loan", "गोल्ड लोन", "friend loan"). */
enum class LoanKind { CAR, BIKE, PHONE, HOUSE, GOLD, TRACTOR, GROUP, FRIEND }

/**
 * The small things said with an amount that make a line easy to recognise later: the food
 * ("समोसा, चाय"), the meal ("नाश्ता"), what a loan was for ("बाइक"), or any short expense
 * label ("Shirt", "Gas cylinder", "चप्पल"). Kept on the line as a short code
 * ("food=SAMOSA,TEA;meal=BREAKFAST", "loan=BIKE", "item=Shirt") and shown in the worker's language.
 */
data class Detail(
    val foods: List<String> = emptyList(),
    val meal: Meal? = null,
    /** True for any loan; [loanKind] says what for, when that was said. */
    val loan: Boolean = false,
    val loanKind: LoanKind? = null,
    /** Contractor, employer or site name, when spoken or entered ("who=Raju"). */
    val contractor: String = "",
    /** Freeform short item label for any expense not covered by [foods]/[loan] ("item=Shirt"). */
    val item: String = "",
) {
    val isEmpty get() = foods.isEmpty() && meal == null && !loan && contractor.isBlank() && item.isBlank()

    fun encode(): String = listOfNotNull(
        foods.takeIf { it.isNotEmpty() }?.joinToString(",", prefix = "food="),
        meal?.let { "meal=${it.name}" },
        if (loan) "loan=${loanKind?.name.orEmpty()}" else null,
        Contractors.sanitize(contractor).takeIf { it.isNotEmpty() }?.let { "who=$it" },
        sanitizeItem(item).takeIf { it.isNotEmpty() }?.let { "item=$it" },
    ).joinToString(";")

    companion object {
        fun sanitizeItem(raw: String): String =
            raw.replace(';', ' ').replace('=', ' ').replace('\n', ' ').replace('\r', ' ')
                .replace(Regex("\\s+"), " ").trim().take(40)

        fun decode(code: String): Detail {
            if (code.isBlank()) return Detail()
            val parts = code.split(';').associate { it.substringBefore('=') to it.substringAfter('=', "") }
            return Detail(
                foods = parts["food"]?.split(',')?.filter { it in Items.foodKeys }.orEmpty(),
                meal = parts["meal"]?.let { m -> Meal.entries.firstOrNull { it.name == m } },
                loan = "loan" in parts,
                loanKind = parts["loan"]?.let { k -> LoanKind.entries.firstOrNull { it.name == k } },
                contractor = Contractors.sanitize(parts["who"].orEmpty()),
                item = sanitizeItem(parts["item"].orEmpty()),
            )
        }

        /** Updates only the contractor/site field inside an existing encoded [Detail] string. */
        fun withContractor(code: String, contractor: String): String =
            decode(code).copy(contractor = Contractors.sanitize(contractor)).encode()

        /** Updates only the freeform item label inside an existing encoded [Detail] string. */
        fun withItem(code: String, item: String): String =
            decode(code).copy(item = sanitizeItem(item)).encode()
    }
}

object Items {
    /** One food: its name in hi, or, te, kn, ta, en (the [Lang] order), and other ways people say it. */
    private class Food(val key: String, val names: List<String>, val said: String = "")

    private val foods = listOf(
        Food("TEA", listOf("चाय", "ଚା", "టీ", "ಟೀ", "டீ", "Tea"), "chai chay tea चाय ఛాయ్ చాయ్ ಚಹಾ ಚಾ தேநீர் டீ"),
        Food("COFFEE", listOf("कॉफ़ी", "କଫି", "కాఫీ", "ಕಾಫಿ", "காபி", "Coffee"), "coffee kafi kaafi कॉफी"),
        Food("SAMOSA", listOf("समोसा", "ସିଙ୍ଗଡ଼ା", "సమోసా", "ಸಮೋಸ", "சமோசா", "Samosa"), "samosa samose samosas समोसे ସମୋସା ସିଙ୍ଗଡା ಸಮೋಸಾ"),
        Food("PAKODA", listOf("पकौड़ा", "ପକୋଡ଼ି", "బజ్జీ", "ಬಜ್ಜಿ", "பஜ்ஜி", "Pakoda"), "pakoda pakora pakode pakore पकौड़े पकोड़ा पकोड़े पकौडा bajji bhajji bonda బోండా బొండాలు ಬೋಂಡಾ போண்டா punugulu పునుగులు ପକୋଡି పకోడీ ಪಕೋಡ பக்கோடா"),
        Food("VADA", listOf("वड़ा", "ବରା", "వడ", "ವಡೆ", "வடை", "Vada"), "vada vade wada vadai वडा वड़े ବରା ବଡ଼ା ଦହିବରା dahibara వడలు"),
        Food("IDLI", listOf("इडली", "ଇଡ଼ଲି", "ఇడ్లీ", "ಇಡ್ಲಿ", "இட்லி", "Idli"), "idli idly ଇଡଲି"),
        Food("DOSA", listOf("डोसा", "ଦୋସା", "దోశ", "ದೋಸೆ", "தோசை", "Dosa"), "dosa dosai dose दोसा దోస మసాలాదోశ ಮಸಾಲೆದೋಸೆ"),
        Food("UPMA", listOf("उपमा", "ଉପମା", "ఉప్మా", "ಉಪ್ಪಿಟ್ಟು", "உப்புமா", "Upma"), "upma uppittu uggani ఉగ్గాని"),
        Food("POHA", listOf("पोहा", "ଚୁଡ଼ା", "అటుకులు", "ಅವಲಕ್ಕಿ", "அவல்", "Poha"), "poha chuda chura ଚୁଡା ମୁଢ଼ି mudhi avalakki atukulu aval"),
        Food("PARATHA", listOf("पराठा", "ପରଟା", "పరోటా", "ಪರೋಟ", "பரோட்டா", "Paratha"), "paratha parantha parotta parota पराँठा पराठे परांठा ପରୋଟା ಪರೋಟಾ கொத்துபரோட்டா kulcha कुलचा"),
        Food("ROTI", listOf("रोटी", "ରୁଟି", "చపాతీ", "ಚಪಾತಿ", "சப்பாத்தி", "Roti"), "roti rotis chapati chapathi chapatti रोटियां चपाती ରୋଟି ರೊಟ್ಟಿ రొట్టె ரொட்டி ರಾಗಿಮುದ್ದೆ ಮುದ್ದೆ mudde"),
        Food("PURI", listOf("पूड़ी", "ପୁରି", "పూరీ", "ಪೂರಿ", "பூரி", "Puri"), "puri poori पूरी पूड़ियां ପୁରୀ"),
        Food("RICE", listOf("चावल", "ଭାତ", "అన్నం", "ಅನ್ನ", "சாதம்", "Rice"), "chawal chaval bhaat bhat rice भात ପଖାଳ pakhala పులిహోర pulihora చిత్రాన్న ಚಿತ್ರಾನ್ನ chitranna ಪುಳಿಯೋಗರೆ ಬಿಸಿಬೇಳೆಬಾತ್ ಅನ್ನ சோறு புளியோதரை"),
        Food("DAL", listOf("दाल", "ଡାଲି", "పప్పు", "ಬೇಳೆ", "பருப்பு", "Dal"), "dhal sambar సాంబార్ ಸಾಂಬಾರ್ சாம்பார் ఘుఘుని ଘୁଗୁନି ghuguni"),
        Food("SABZI", listOf("सब्ज़ी", "ତରକାରି", "కూరగాయలు", "ತರಕಾರಿ", "காய்கறி", "Vegetables"), "sabzi sabji सब्जी सब्जियां tarkari ତରକାରୀ ପରିବା ଆଳୁଦମ aloodum vegetables vegetable ಪಲ್ಯ"),
        Food("THALI", listOf("थाली", "ଥାଳି", "మీల్స్", "ಊಟದ ತಟ್ಟೆ", "மீல்ஸ்", "Meal plate"), "thali meals मील्स ଥାଳୀ"),
        Food("BIRYANI", listOf("बिरयानी", "ବିରିୟାନି", "బిర్యానీ", "ಬಿರಿಯಾನಿ", "பிரியாணி", "Biryani"), "biryani biriyani pulao पुलाव"),
        Food("KHICHDI", listOf("खिचड़ी", "ଖେଚୁଡ଼ି", "కిచిడీ", "ಕಿಚಡಿ", "கிச்சடி", "Khichdi"), "khichdi khichri ଖେଚୁଡି litti लिट्टी chokha चोखा misal मिसल"),
        Food("EGG", listOf("अंडा", "ଅଣ୍ଡା", "గుడ్డు", "ಮೊಟ್ಟೆ", "முட்டை", "Egg"), "anda ande egg eggs अंडे omelette omelet ऑमलेट आमलेट గుడ్లు"),
        Food("CHICKEN", listOf("चिकन", "ଚିକେନ୍", "చికెన్", "ಚಿಕನ್", "சிக்கன்", "Chicken"), "chicken murga मुर्गा ଚିକେନ"),
        Food("FISH", listOf("मछली", "ମାଛ", "చేప", "ಮೀನು", "மீன்", "Fish"), "machhli machli fish macha చేపలు"),
        Food("MUTTON", listOf("मटन", "ମଟନ୍", "మటన్", "ಮಟನ್", "மட்டன்", "Mutton"), "mutton gosht गोश्त ମାଂସ ମଟନ"),
        Food("BISCUIT", listOf("बिस्कुट", "ବିସ୍କୁଟ୍", "బిస్కెట్", "ಬಿಸ್ಕತ್", "பிஸ்கட்", "Biscuits"), "biscuit biscuits biskut ବିସ୍କୁଟ"),
        Food("BREAD", listOf("ब्रेड", "ପାଉଁରୁଟି", "బ్రెడ్", "ಬ್ರೆಡ್", "பிரெட்", "Bread"), "bread pav पाव bun बन"),
        Food("MILK", listOf("दूध", "କ୍ଷୀର", "పాలు", "ಹಾಲು", "பால்", "Milk"), "doodh dudh milk"),
        Food("FRUIT", listOf("फल", "ଫଳ", "పండ్లు", "ಹಣ್ಣು", "பழம்", "Fruit"), "phal fruit fruits kela केला केले banana bananas କଦଳୀ అరటి ಬಾಳೆಹಣ್ಣು வாழைப்பழம்"),
        Food("SWEETS", listOf("मिठाई", "ମିଠା", "స్వీట్", "ಸಿಹಿ", "இனிப்பு", "Sweets"), "mithai sweet sweets jalebi जलेबी laddu लड्डू ଲଡୁ ରସଗୋଲା ପିଠା pitha లడ్డు ಲಾಡು லட்டு"),
        Food("NAMKEEN", listOf("नमकीन", "ମିକ୍ସଚର୍", "మిక్చర్", "ಮಿಕ್ಸ್ಚರ್", "மிக்சர்", "Namkeen"), "namkeen mixture bhujia भुजिया ମିକ୍ସଚର chips चिप्स చిప్స్ ಚಿಪ್ಸ್ சிப்ஸ் sundal சுண்டல்"),
        Food("COLDDRINK", listOf("कोल्ड ड्रिंक", "କୋଲ୍ଡ ଡ୍ରିଙ୍କ୍", "కూల్ డ్రింక్", "ಕೂಲ್ ಡ್ರಿಂಕ್", "கூல் டிரிங்க்", "Cold drink"), "colddrink cooldrink soda सोडा pepsi coke sprite"),
        Food("CHAAT", listOf("चाट", "ଗୁପ୍‌ଚୁପ୍", "పానీ పూరీ", "ಪಾನಿಪುರಿ", "பானி பூரி", "Chaat"), "chaat chat golgappa गोलगप्पा पानीपुरी panipuri gupchup puchka bhel भेल bhelpuri సేవ్ పూరి"),
        Food("KACHORI", listOf("कचौड़ी", "କଚୋଡ଼ି", "కచోరీ", "ಕಚೋರಿ", "கச்சோரி", "Kachori"), "kachori kachauri कचौरी bhature भटूरे chole छोले"),
        Food("PAVBHAJI", listOf("पाव भाजी", "ପାଓ ଭାଜି", "పావ్ భాజీ", "ಪಾವ್ ಭಾಜಿ", "பாவ் பாஜி", "Pav bhaji"), "pavbhaji vadapav वड़ापाव"),
        Food("MOMOS", listOf("मोमोज़", "ମୋମୋ", "మోమోస్", "ಮೊಮೊಸ್", "மோமோஸ்", "Momos"), "momo momos मोमो मोमोज chowmein चाउमीन noodles नूडल्स maggi मैगी roll रोल"),
        Food("PONGAL", listOf("पोंगल", "ପୋଙ୍ଗଲ", "పొంగల్", "ಪೊಂಗಲ್", "பொங்கல்", "Pongal"), "pongal uttapam उत्तपम ఊతప్పం ಉತ್ತಪ್ಪம் ஊத்தப்பம் appam అప్పం ಆಪ್ಪಂ ஆப்பம் pesarattu పెసరట్టు"),
        Food("PANEER", listOf("पनीर", "ପନିର୍", "పనీర్", "ಪನೀರ್", "பனீர்", "Paneer"), "paneer dahi दही curd పెరుగు ಮೊಸರು தயிர் lassi लस्सी chaas छाछ buttermilk మజ్జిగ ಮಜ್ಜಿಗೆ மோர்"),
        Food("WATER", listOf("पानी", "ପାଣି", "నీళ్ళు", "ನೀರು", "தண்ணீர்", "Water"), "water paani pani bisleri bottle बोतल వాటర్ బాటిల్ నీరు"),
        Food("JUICE", listOf("जूस", "ଜୁସ୍", "జ్యూస్", "ಜ್ಯೂಸ್", "ஜூஸ்", "Juice"), "juice sharbat शरबत shikanji शिकंजी ganna गन्ना sugarcane nariyal नारियल coconut కొబ్బరి ఎళనీరు ಇಳನೀರು இளநீர்"),
        Food("ICECREAM", listOf("आइसक्रीम", "ଆଇସ୍‌କ୍ରିମ୍", "ఐస్ క్రీమ్", "ಐಸ್ ಕ್ರೀಮ್", "ஐஸ்கிரீம்", "Ice cream"), "icecream kulfi कुल्फी falooda फालूदा cake केक chocolate चॉकलेट"),
        Food("PAAN", listOf("पान", "ପାନ", "పాన్", "ಪಾನ್", "பான்", "Paan"), "paan pan supari सुपारी gutkha गुटखा gutka beedi बीड़ी bidi cigarette सिगरेट tobacco तंबाकू tamaku khaini खैनी zarda जर्दा"),
        Food("GROCERY", listOf("राशन", "ରାସନ", "కిరాణా", "ದಿನಸಿ", "மளிகை", "Groceries"), "grocery groceries kirana किराना ration atta आटा maida मैदा suji सूजी rava रवा besan बेसन sugar चीनी cheeni oil तेल tel ghee घी butter मक्खन salt नमक namak masala मसाला ginger अदरक garlic लहसुन chilli मिर्च onion प्याज pyaz potato आलू aloo tomato टमाटर tamatar ଆଳୁ ପିଆଜ ତେଲ ଅଟା ଚିନି ଘିଅ ମସଲା ఉల్లిపాయలు బంగాళదుంప టమాటా నూనె పిండి చక్కెర నెయ్యి మసాలా ಈರುಳ್ಳಿ ಆಲೂಗಡ್ಡೆ ಟೊಮೆಟೊ ಎಣ್ಣೆ ಹಿಟ್ಟು ಸಕ್ಕರೆ ತುಪ್ಪ ಮಸಾಲೆ வெங்காயம் உருளைக்கிழங்கு தக்காளி எண்ணெய் மாவு சர்க்கரை நெய் மசாலா"),
    )
    val foodKeys: Set<String> = foods.map { it.key }.toSet()

    private fun table(pairs: List<Pair<String, String>>): Map<String, String> =
        pairs.flatMap { (key, words) -> words.split(' ').filter { it.isNotBlank() }.map { Text.normalize(it) to key } }.toMap()

    private val foodWords: Map<String, String> = table(foods.map { f -> f.key to (f.names.joinToString(" ") + " " + f.said) })
    /** Multi-word foods ("cold drink", "pani puri", "pav bhaji", "vada pav", "chole bhature"). */
    private val foodPairs: Map<String, String> = foods.flatMap { f -> f.names.filter { ' ' in it }.map { Text.normalize(it.replace(" ", "")) to f.key } }.toMap() +
        mapOf(
            "colddrink" to "COLDDRINK", "cooldrink" to "COLDDRINK",
            "panipuri" to "CHAAT", "पानीपूरी" to "CHAAT", "पानीपुरी" to "CHAAT", "dahipuri" to "CHAAT", "bhelpuri" to "CHAAT",
            "pavbhaji" to "PAVBHAJI", "पावभाजी" to "PAVBHAJI", "vadapav" to "PAVBHAJI", "वड़ापाव" to "PAVBHAJI", "बड़ापाव" to "PAVBHAJI",
            "cholebhature" to "KACHORI", "छोलेभटूरे" to "KACHORI",
            "waterbottle" to "WATER", "पानीबोतल" to "WATER", "coconutwater" to "JUICE", "नारियलपानी" to "JUICE",
            "ragimudde" to "ROTI", "ರಾಗಿಮುದ್ದೆ" to "ROTI", "bisibelebath" to "RICE", "ಬಿಸಿಬೇಳೆಬಾತ್" to "RICE",
            "kothuparotta" to "PARATHA", "கொத்துபரோட்டா" to "PARATHA", "filtercoffee" to "COFFEE", "பில்டர்காபி" to "COFFEE", "ಫಿಲ್ಟರ್ಕಾಫಿ" to "COFFEE",
            "icecream" to "ICECREAM", "आइसक्रीम" to "ICECREAM", "ఐస్క్రీమ్" to "ICECREAM", "ಐಸ್ಕ್ರೀಮ್" to "ICECREAM",
        )

    private val mealWords: Map<String, String> = table(listOf(
        Meal.BREAKFAST.name to "नाश्ता नाश्ते नास्ता सुबह सवेरे nashta nasta naashta subah savere breakfast morning ଜଳଖିଆ ଜଳଖିଆରେ ସକାଳ ସକାଳର tiffin tifin टिफिन టిఫిన్ అల్పాహారం ఉదయం పొద్దున ತಿಂಡಿ ಉಪಾಹಾರ ಬೆಳಿಗ್ಗೆ ಬೆಳಗ್ಗೆ டிபன் டிஃபன் சிற்றுண்டி காலை காலையில",
        Meal.LUNCH.name to "दोपहर dopahar dophar lunch afternoon लंच ମଧ୍ୟାହ୍ନ ମଧ୍ୟାହ୍ନରେ ଦ୍ୱିପହର ଦିପହର మధ్యాహ్నం మధ్యాహ్న ಮಧ್ಯಾಹ್ನ ಮಧ್ಯಾಹ್ನದ மதியம் மதிய",
        Meal.SNACK.name to "शाम स्नैक्स shaam sham snack snacks evening ସନ୍ଧ୍ୟା ସଂଧ୍ୟା ସ୍ନାକ୍ସ సాయంత్రం స్నాక్స్ సంజె ಸಂಜೆ ಸ್ನ್ಯಾಕ್ಸ್ மாலை சாயங்காலம் ஸ்நாக்ஸ்",
        Meal.DINNER.name to "रात रात्रि raat dinner night डिनर ରାତି ରାତିର ରାତିରେ రాత్రి ರಾತ್ರಿ ರಾತ್ರಿಯ இரவு ராத்திரி",
    ))

    private val loanWords: Set<String> = (
        "लोन loan loans कर्ज कर्ज़ कर्जा karz karza qarz उधार उधारी udhar udhaar udhari हाथउधार hathudhar " +
            "borrow borrowed borrowing lent lend lending loaned " +
            "ଋଣ ଲୋନ୍ ଲୋନ କରଜ ଧାର ହାତଉଧାର ଉଧାର " +
            "అప్పు అప్పుగా అప్పులు లోన్ చేబదులు బదులు " +
            "ಸಾಲ ಸಾಲವಾಗಿ ಸಾಲಗಳು ಲೋನ್ ಕೈಸಾಲ " +
            "கடன் கடனா கடனாக லோன் கைமாத்து கைமாத்தா"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /** Words that unambiguously mean giving a loan (lending) even without saying "loan". */
    private val lendOnlyWords: Set<String> = "lent lend lending loaned".split(' ').map(Text::normalize).toSet()

    /** Words that unambiguously mean taking a loan (borrowing) even without saying "loan". */
    private val borrowOnlyWords: Set<String> = "borrow borrowed borrowing".split(' ').map(Text::normalize).toSet()

    /** Direction verbs paired with a loan word to tell "loan given" from "loan taken". */
    private val loanGiveVerbs: Set<String> = (
        "lent lend lending loaned gave give given giving " +
            "दिया दिए दी दे देना देदिया देदिए diya diye de " +
            "ଦେଲି ଦେଇଛି ଦେଇଥିଲି ଦେବା " +
            "ఇచ్చాను ఇచ్చా ఇచ్చాం ఇచ్చిన ఇచ్చింది " +
            "ಕೊಟ್ಟೆ ಕೊಟ್ಟಿದ್ದೀನಿ ಕೊಟ್ಟಿದ್ದೇನೆ ಕೊಟ್ಟ ಕೊಟ್ವಿ " +
            "கொடுத்தேன் குடுத்தேன் கொடுத்துட்டேன் குடுத்துட்டேன் தந்தேன்"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    private val loanTakeVerbs: Set<String> = (
        "borrow borrowed borrowing took take taken taking got received " +
            "लिया लिए ली लिये ले लेना उठाया उठाए उठाई liya liye uthaya " +
            "ନେଲି ନେଇଛି ନେଇଥିଲି ଉଠାଇଲି " +
            "తీసుకున్నాను తీసుకున్నా తీసుకున్నాం తీసుకున్న తెచ్చాను తెచ్చా " +
            "ತಗೊಂಡೆ ತಗೊಂಡಿದ್ದೀನಿ ತಗೊಂಡಿದ್ದೇನೆ ತೆಗೆದುಕೊಂಡೆ ಇಸ್ಕೊಂಡೆ ತಗೊಂಡ " +
            "வாங்கினேன் வாங்குனேன் வாங்கிட்டேன் வாங்கியிருக்கேன்"
        ).split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    /** Paying a loan back, rather than taking one: the line is spending, not borrowing. */
    private val repayWords: Set<String> = ("किस्त किश्त किस्तें kist kisht qist emi ईएमआई installment instalment चुकाया चुकाई चुकाए chukaya chukai " +
        "repaid repay वापस लौटाये लौटाया लौटाई wapas lautaya returned " +
        "ମାସିକିସ୍ତି କିସ୍ତି ଶୁଝିଲି ଫେରାଇଲି కిస్తీ వాయిదా ఈఎంఐ తిరిగి " +
        "ಕಂತು ಇಎಂಐ ತೀರಿಸಿದೆ ಮರುಪಾವತಿ தவணை இஎம்ஐ திருப்பி அடைத்தேன் அடைச்சேன்")
        .split(' ').filter { it.isNotBlank() }.map(Text::normalize).toSet()

    private val loanKindWords: Map<String, String> = table(listOf(
        LoanKind.CAR.name to "car कार କାର కారు ಕಾರು கார்",
        LoanKind.BIKE.name to "bike बाइक motorcycle scooter scooty स्कूटर स्कूटी मोटरसाइकिल ବାଇକ୍ ବାଇକ ସ୍କୁଟି బైక్ ಬೈಕ್ பைக் ஸ்கூட்டி",
        LoanKind.PHONE.name to "phone फोन फ़ोन mobile मोबाइल ଫୋନ୍ ମୋବାଇଲ୍ ఫోన్ మొబైల్ ಫೋನ್ ಮೊಬೈಲ್ போன் மொபைல்",
        LoanKind.HOUSE.name to "house home ghar घर मकान makan ଘର ఇల్లు ఇంటి ಮನೆ வீடு வீட்டு",
        LoanKind.GOLD.name to "gold गोल्ड सोना सोने ସୁନା ଗୋଲ୍ଡ బంగారం గోల్డ్ ಚಿನ್ನ ಚಿನ್ನದ ಗೋಲ್ಡ್ தங்கம் நகை",
        LoanKind.TRACTOR.name to "tractor ट्रैक्टर ଟ୍ରାକ୍ଟର ట్రాక్టర్ ಟ್ರ್ಯಾಕ್ಟರ್ டிராக்டர்",
        LoanKind.GROUP.name to "group shg समूह ସମୂହ ଗୋଷ୍ଠୀ సంఘం ಸಂಘ ಸಂಘದ குழு",
        LoanKind.FRIEND.name to "friend friends dost yaar mitra sathi दोस्त मित्र यार साथी पड़ोसी रिश्तेदार ସାଙ୍ଗ ବନ୍ଧୁ ఫ్రెండ్ స్నేహితుడు స్నేహితునికి స్నేహితుడికి మిత్రుడు ಫ್ರೆಂಡ್ ಸ್ನೇಹಿತ ಸ್ನೇಹಿತನಿಗೆ ಗೆಳೆಯ நண்பர் நண்பன் நண்பருக்கு நண்பர்கிட்ட ஃப்ரெண்ட் ப்ரெண்ட்",
    ))

    fun food(word: String): String? = foodWords[word]
    fun foodPair(a: String, b: String): String? = foodPairs[a + b]
    fun meal(word: String): Meal? = mealWords[word]?.let(Meal::valueOf)
    fun isLoan(word: String): Boolean = word in loanWords
    fun isLendOnly(word: String): Boolean = word in lendOnlyWords
    fun isBorrowOnly(word: String): Boolean = word in borrowOnlyWords
    fun isLoanGiveVerb(word: String): Boolean = word in loanGiveVerbs
    fun isLoanTakeVerb(word: String): Boolean = word in loanTakeVerbs
    fun isRepay(word: String): Boolean = word in repayWords
    fun loanKind(word: String): LoanKind? = loanKindWords[word]?.let(LoanKind::valueOf)

    /** Every word that names a food: for telling food spending from other spending. */
    val foodWordSet: Set<String> get() = foodWords.keys

    fun foodName(key: String, lang: Lang): String = foods.firstOrNull { it.key == key }?.names?.get(lang.ordinal) ?: key
}
