package com.acxelinlabs.hisaabsaathi.core

/** Which meal some food was for, when the worker says so. */
enum class Meal { BREAKFAST, LUNCH, SNACK, DINNER }

/** What a loan was for or with whom, when the worker says so ("bike loan", "गोल्ड लोन", "friend loan"). */
/** When in the day a shift was worked. [OVERTIME] is extra hours after the normal shift. */
enum class WorkSlot { MORNING, AFTERNOON, EVENING, NIGHT, OVERTIME }

/** How much of a day's wage was handed over: all of it, a part now and the rest later, or none yet. */
enum class PayState { FULL, PART, LATER }

/** How often a loan or udhar is paid back. */
enum class RepayPlan { DAILY, WEEKLY, MONTHLY }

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
    /** Freeform short item label for any expense or earning source ("item=Shirt", "item=Selling vegetables"). */
    val item: String = "",
    /** Work shift time window when spoken ("shift=5 PM–10 PM"). Purely descriptive for Ledger/PDF. */
    val shift: String = "",
    /** Part of the day worked ("slot=MORNING"). */
    val slot: WorkSlot? = null,
    /** Start and end clock time of the shift, 24-hour "HH:mm" ("from=06:00;to=14:00"). */
    val from: String = "",
    val to: String = "",
    /** Kind of work done ("work=Masonry"), or the work a wage was received against. */
    val work: String = "",
    /** Loan or udhar return: last date to pay back as an epoch day, how often, and in how many parts. */
    val dueDay: Long? = null,
    val plan: RepayPlan? = null,
    val installments: Int = 0,
    /** For work (and its part payment): "pay=FULL|PART|LATER". Null when not asked or said. */
    val pay: PayState? = null,
    /** For unpaid work: the day (epoch day) the worker expects the rest, "payon=". */
    val payDay: Long? = null,
    /** For work paid in part: how much was handed over now, "got=" (paise). */
    val gotPaise: Long = 0,
    /** For a loan with a plan: parts the worker said they will pay on another day, "defer=originalDay-newDay,..." (epoch days). */
    val deferred: List<Pair<Long, Long>> = emptyList(),
    /** For a sale money was collected on later: the id of the unpaid sale it settles, "settles=". */
    val settles: Long = 0,
) {
    val isEmpty get() = foods.isEmpty() && meal == null && !loan && contractor.isBlank() && item.isBlank() && shift.isBlank() &&
        slot == null && from.isBlank() && to.isBlank() && work.isBlank() && dueDay == null && plan == null && installments == 0 &&
        pay == null && payDay == null && gotPaise == 0L && deferred.isEmpty() && settles == 0L

    fun encode(): String = listOfNotNull(
        foods.takeIf { it.isNotEmpty() }?.joinToString(",", prefix = "food="),
        meal?.let { "meal=${it.name}" },
        if (loan) "loan=${loanKind?.name.orEmpty()}" else null,
        Contractors.sanitize(contractor).takeIf { it.isNotEmpty() }?.let { "who=$it" },
        sanitizeItem(item).takeIf { it.isNotEmpty() }?.let { "item=$it" },
        sanitizeItem(shift).takeIf { it.isNotEmpty() }?.let { "shift=$it" },
        slot?.let { "slot=${it.name}" },
        cleanClock(from).takeIf { it.isNotEmpty() }?.let { "from=$it" },
        cleanClock(to).takeIf { it.isNotEmpty() }?.let { "to=$it" },
        sanitizeItem(work).takeIf { it.isNotEmpty() }?.let { "work=$it" },
        dueDay?.let { "due=$it" },
        plan?.let { "plan=${it.name}" },
        installments.takeIf { it > 0 }?.let { "inst=$it" },
        pay?.let { "pay=${it.name}" },
        payDay?.let { "payon=$it" },
        gotPaise.takeIf { it > 0 }?.let { "got=$it" },
        deferred.takeIf { it.isNotEmpty() }?.joinToString(",", prefix = "defer=") { "${it.first}-${it.second}" },
        settles.takeIf { it > 0 }?.let { "settles=$it" },
    ).joinToString(";")

    companion object {
        /** "6:5" / "06:05" / "6.05" -> "06:05"; anything that is not a valid 24-hour time -> "". */
        fun cleanClock(raw: String): String {
            val m = Regex("^\\s*(\\d{1,2})[:.](\\d{1,2})\\s*$").find(raw) ?: return ""
            val h = m.groupValues[1].toInt(); val min = m.groupValues[2].toInt()
            return if (h in 0..23 && min in 0..59) "%02d:%02d".format(h, min) else ""
        }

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
                shift = sanitizeItem(parts["shift"].orEmpty()),
                slot = parts["slot"]?.let { k -> WorkSlot.entries.firstOrNull { it.name == k } },
                from = cleanClock(parts["from"].orEmpty()),
                to = cleanClock(parts["to"].orEmpty()),
                work = sanitizeItem(parts["work"].orEmpty()),
                dueDay = parts["due"]?.toLongOrNull(),
                plan = parts["plan"]?.let { k -> RepayPlan.entries.firstOrNull { it.name == k } },
                installments = parts["inst"]?.toIntOrNull()?.coerceIn(0, 1200) ?: 0,
                pay = parts["pay"]?.let { k -> PayState.entries.firstOrNull { it.name == k } },
                payDay = parts["payon"]?.toLongOrNull(),
                gotPaise = parts["got"]?.toLongOrNull()?.coerceAtLeast(0) ?: 0,
                settles = parts["settles"]?.toLongOrNull()?.coerceAtLeast(0) ?: 0,
                deferred = parts["defer"].orEmpty().split(',').mapNotNull { p ->
                    val (a, b) = p.split('-').takeIf { it.size == 2 } ?: return@mapNotNull null
                    (a.toLongOrNull() ?: return@mapNotNull null) to (b.toLongOrNull() ?: return@mapNotNull null)
                },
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

    /**
     * Common non-food spending items in all six languages (hi, or, te, kn, ta, en) so switching
     * app language translates saved items ("రిఛార్జ్" ↔ "Recharge" ↔ "रिचार्ज") instead of
     * leaving them in the script they were originally spoken in.
     */
    private class CommonItem(val names: List<String>, val said: String = "")

    private val commonItems = listOf(
        // Phone & internet
        CommonItem(listOf("रिचार्ज", "ରିଚାର୍ଜ", "రిఛార్జ్", "ರೀಚಾರ್ಜ್", "ரீசார்ஜ்", "Recharge"), "recharge topup top-up रीचार्ज రిచార్జ్ ରିଚାର୍ଜ୍ data datapack netpack नेटपैक डेटा"),
        CommonItem(listOf("सिम", "ସିମ୍", "సిమ్", "ಸಿಮ್", "சிம்", "SIM"), "sim"),
        CommonItem(listOf("फोन बिल", "ଫୋନ୍ ବିଲ୍", "ఫోన్ బిల్లు", "ಫೋನ್ ಬಿಲ್", "போன் பில்", "Phone bill"), "phonebill mobilebill"),
        CommonItem(listOf("चार्जर", "ଚାର୍ଜର୍", "చార్జర్", "ಚಾರ್ಜರ್", "சார்ஜர்", "Charger"), "charger"),
        CommonItem(listOf("ईयरफोन", "ଇୟରଫୋନ୍", "ఇయర్‌ఫోన్స్", "ಇಯರ್‌ಫೋನ್", "இயர்போன்", "Earphones"), "earphone earphones headphones हेडफोन"),
        CommonItem(listOf("मोबाइल रिपेयर", "ମୋବାଇଲ୍ ମରାମତି", "మొబైల్ రిపేర్", "ಮೊಬೈಲ್ ರಿಪೇರಿ", "மொபைல் ரிப்பேர்", "Mobile repair"), "mobilerepair screenrepair"),
        CommonItem(listOf("वाईफाई", "ୱାଇଫାଇ", "వైఫై", "ವೈಫೈ", "வைபை", "WiFi"), "wifi broadband इंटरनेट internet"),
        // Travel
        CommonItem(listOf("बस टिकट", "ବସ୍ ଟିକେଟ୍", "బస్ టికెట్", "ಬಸ್ ಟಿಕೆಟ್", "பஸ் டிக்கெட்", "Bus ticket"), "busticket busfare"),
        CommonItem(listOf("ट्रेन टिकट", "ଟ୍ରେନ୍ ଟିକେଟ୍", "రైలు టికెట్", "ರೈಲು ಟಿಕೆಟ್", "ரயில் டிக்கெட்", "Train ticket"), "trainticket railticket"),
        CommonItem(listOf("टिकट", "ଟିକେଟ୍", "టికెట్", "ಟಿಕೆಟ್", "டிக்கெட்", "Ticket"), "ticket tickets"),
        CommonItem(listOf("ऑटो", "ଅଟୋ", "ఆటో", "ಆಟೋ", "ஆட்டோ", "Auto"), "auto rickshaw ऑटो रिक्शा రిక్షా"),
        CommonItem(listOf("बस", "ବସ୍", "బస్", "ಬಸ್", "பஸ்", "Bus"), "bus బస్సు ಬಸ್ಸು"),
        CommonItem(listOf("ट्रेन", "ଟ୍ରେନ୍", "రైలు", "ರೈಲು", "ரயில்", "Train"), "train rail रेल ట్రైన్"),
        CommonItem(listOf("मेट्रो", "ମେଟ୍ରୋ", "మెట్రో", "ಮೆಟ್ರೋ", "மெட்ரோ", "Metro"), "metro"),
        CommonItem(listOf("टैक्सी", "ଟ୍ୟାକ୍ସି", "టాక్సీ", "ಟ್ಯಾಕ್ಸಿ", "டாக்ஸி", "Taxi"), "taxi cab ola uber"),
        CommonItem(listOf("पेट्रोल", "ପେଟ୍ରୋଲ୍", "పెట్రోల్", "ಪೆಟ್ರೋಲ್", "பெட்ரோல்", "Petrol"), "petrol fuel"),
        CommonItem(listOf("डीज़ल", "ଡିଜେଲ୍", "డీజిల్", "ಡೀಸೆಲ್", "டீசல்", "Diesel"), "diesel डीजल"),
        CommonItem(listOf("पंक्चर", "ପଙ୍କଚର୍", "పంక్చర్", "ಪಂಕ್ಚರ್", "பஞ்சர்", "Puncture"), "puncture puncher पंचर टायर tyre"),
        // Rent & utilities
        CommonItem(listOf("कमरा किराया", "ଘର ଭଡ଼ା", "గది అద్దె", "ರೂಮ್ ಬಾಡಿಗೆ", "அறை வாடகை", "Room rent"), "roomrent houserent rent किराया అద్దె ಬಾಡಿಗೆ வாடகை"),
        CommonItem(listOf("बिजली बिल", "ବିଜୁଳି ବିଲ୍", "కరెంట్ బిల్లు", "ಕರೆಂಟ್ ಬಿಲ್", "மின் கட்டணம்", "Electricity bill"), "electricity electricitybill powerbill currentbill बिजली కరెంట్ కరెంటు ಕರೆಂಟ್ கரண்ட்"),
        CommonItem(listOf("गैस सिलेंडर", "ଗ୍ୟାସ୍ ସିଲିଣ୍ଡର୍", "గ్యాస్ సిలిండర్", "ಗ್ಯಾಸ್ ಸಿಲಿಂಡರ್", "கேஸ் சிலிண்டர்", "Gas cylinder"), "gas cylinder gascylinder गैस सिलेंडर గ్యాస్ సిలిండర్ ಗ್ಯಾಸ್ கேஸ்"),
        CommonItem(listOf("पानी बिल", "ପାଣି ବିଲ୍", "నీటి బిల్లు", "ನೀರಿನ ಬಿಲ್", "தண்ணீர் பில்", "Water bill"), "waterbill"),
        // Health
        CommonItem(listOf("दवा", "ଔଷଧ", "మందులు", "ಔಷಧಿ", "மருந்து", "Medicine"), "medicine medicines dawai दवाई दवाइयां medical मेडिकल మందు మెడిసిన్ ಮೆಡಿಸಿನ್ மெடிசின்"),
        CommonItem(listOf("डॉक्टर", "ଡାକ୍ତର", "డాక్టర్", "ಡಾಕ್ಟರ್", "டாக்டர்", "Doctor"), "doctor clinic क्लिनिक డాక్టరు"),
        CommonItem(listOf("अस्पताल", "ଡାକ୍ତରଖାନା", "ఆసుపత్రి", "ಆಸ್ಪತ್ರೆ", "மருத்துவமனை", "Hospital"), "hospital హాస్పిటల్ ஹாஸ்பிடல்"),
        CommonItem(listOf("गोली", "ବଟିକା", "మాత్రలు", "ಮಾತ್ರೆ", "மாத்திரை", "Tablets"), "tablet tablets pills गोलियां"),
        CommonItem(listOf("इंजेक्शन", "ଇଞ୍ଜେକ୍ସନ୍", "ఇంజెక్షన్", "ಇಂಜೆಕ್ಷನ್", "ஊசி", "Injection"), "injection"),
        CommonItem(listOf("जांच", "ପରୀକ୍ଷା", "పరీక్ష", "ಪರೀಕ್ಷೆ", "பரிசோதனை", "Medical test"), "bloodtest xray scan labtest"),
        // Clothes & personal care
        CommonItem(listOf("कपड़े", "ଲୁଗା", "బట్టలు", "ಬಟ್ಟೆ", "துணி", "Clothes"), "clothes cloth kapde kapda कपड़ा"),
        CommonItem(listOf("शर्ट", "ସାର୍ଟ", "షర్ట్", "ಶರ್ಟ್", "சட்டை", "Shirt"), "shirt tshirt t-shirt टीशर्ट"),
        CommonItem(listOf("पैंट", "ପ୍ୟାଣ୍ଟ", "ప్యాంట్", "ಪ್ಯಾಂಟ್", "பேண்ட்", "Pants"), "pant pants jeans जींस trousers"),
        CommonItem(listOf("साड़ी", "ଶାଢ଼ି", "చీర", "ಸೀರೆ", "புடவை", "Saree"), "saree sari"),
        CommonItem(listOf("चप्पल", "ଚପଲ", "చెప్పులు", "ಚಪ್ಪಲಿ", "செருப்பு", "Slippers"), "slipper slippers chappal sandals सैंडल"),
        CommonItem(listOf("जूते", "ଜୋତା", "బూట్లు", "ಶೂ", "ஷூ", "Shoes"), "shoe shoes joota जूता boots"),
        CommonItem(listOf("छाता", "ଛତା", "గొడుగు", "ಛತ್ರಿ", "குடை", "Umbrella"), "umbrella chhata raincoat रेनकोट"),
        CommonItem(listOf("बैग", "ବ୍ୟାଗ୍", "బ్యాగ్", "ಬ್ಯಾಗ್", "பை", "Bag"), "bag thaila थैला"),
        CommonItem(listOf("बाल कटवाना", "ଚୁଟି କଟା", "కటింగ్", "ಕಟಿಂಗ್", "முடி வெட்டு", "Haircut"), "haircut barber salon nai नाई shaving सेविंग షేవింగ్"),
        CommonItem(listOf("साबुन", "ସାବୁନ", "సబ్బు", "ಸಾಬೂನು", "சோப்பு", "Soap"), "soap sabun"),
        CommonItem(listOf("शैम्पू", "ଶ୍ୟାମ୍ପୁ", "షాంపూ", "ಶಾಂಪೂ", "ஷாம்பூ", "Shampoo"), "shampoo"),
        CommonItem(listOf("टूथपेस्ट", "ଟୁଥପେଷ୍ଟ", "పేస్ట్", "ಪೇಸ್ಟ್", "பற்பசை", "Toothpaste"), "toothpaste paste brush टूथब्रश"),
        CommonItem(listOf("सर्फ़", "ସର୍ଫ", "సర్ఫ్", "ಸರ್ಫ್", "சர்ஃப்", "Detergent"), "detergent surf washingpowder सर्फ"),
        CommonItem(listOf("सिलाई", "ସିଲାଇ", "కుట్టు", "ಹೊಲಿಗೆ", "தையல்", "Tailoring"), "tailor tailoring silai"),
        CommonItem(listOf("धोबी", "ଧୋବା", "ఇస్త్రీ", "ಇಸ್ತ್ರಿ", "சலவை", "Laundry"), "laundry ironing dhobi press"),
        CommonItem(listOf("शॉपिंग", "ସପିଂ", "షాపింగ్", "ಶಾப்பிಂಗ್", "ஷாப்பிங்", "Shopping"), "shopping"),
        // Family & education
        CommonItem(listOf("स्कूल फीस", "ସ୍କୁଲ୍ ଫିସ୍", "స్కూల్ ఫీజు", "ಸ್ಕೂಲ್ ಫೀಸ್", "பள்ளி கட்டணம்", "School fees"), "schoolfees schoolfee fees fee फीस ఫీజు ಫೀಸ್"),
        CommonItem(listOf("किताबें", "ବହି", "పుస్తకాలు", "ಪುಸ್ತಕಗಳು", "புத்தகங்கள்", "Books"), "book books किताब పుస్తకం ಪುಸ್ತಕ புத்தகம்"),
        CommonItem(listOf("कॉपी", "ଖାତା", "నోట్‌బుక్", "ನೋಟ್‌ಬುಕ್", "நோட்டு", "Notebook"), "notebook copy"),
        CommonItem(listOf("पेन", "କଲମ", "పెన్ను", "ಪೆನ್", "பேனா", "Pen"), "pen pencil पेंसिल"),
        CommonItem(listOf("ट्यूशन", "ଟ୍ୟୁସନ୍", "ట్యూషన్", "ಟ್ಯೂಷನ್", "டியூஷன்", "Tuition"), "tuition coaching"),
        CommonItem(listOf("खिलौना", "ଖେଳନା", "బొమ్మ", "ಆಟಿಕೆ", "பொம்மை", "Toy"), "toy toys खिलौने"),
        CommonItem(listOf("उपहार", "ଉପହାର", "గిఫ్ట్", "ಗಿಫ್ಟ್", "பரிசு", "Gift"), "gift present"),
        CommonItem(listOf("पूजा", "ପୂଜା", "పూజ", "ಪೂಜೆ", "பூஜை", "Puja"), "puja pooja temple मंदिर గుడి దేవాలయం ದೇವಸ್ಥಾನ கோவில்"),
        // Tools & household
        CommonItem(listOf("औज़ार", "ଯନ୍ତ୍ରପାତି", "పనిముట్లు", "ಉಪಕರಣಗಳು", "கருவிகள்", "Tools"), "tool tools औजार"),
        CommonItem(listOf("मरम्मत", "ମରାମତି", "రిపేర్", "ರಿಪೇರಿ", "ரிப்பேர்", "Repair"), "repair servicing service सर्विसिंग"),
        CommonItem(listOf("हार्डवेयर", "ହାର୍ଡୱେୟାର୍", "హార్డ్‌వేర్", "ಹಾರ್ಡ್‌ವೇರ್", "ஹார்டுவேர்", "Hardware"), "hardware"),
        CommonItem(listOf("बल्ब", "ବଲ୍ବ", "బల్బ్", "ಬಲ್ಬ್", "பல்ப்", "Bulb"), "bulb light led tube"),
        CommonItem(listOf("ताला", "ତାଲା", "తాళం", "ಬೀಗ", "பூட்டு", "Lock"), "lock key चाबी"),
        CommonItem(listOf("बाल्टी", "ବାଲଟି", "బకెట్", "ಬಕೆಟ್", "வாளಿ", "Bucket"), "bucket balti mug मग"),
        CommonItem(listOf("बर्तन", "ବାସନ", "గిన్నెలు", "ಪಾತ್ರೆಗಳು", "பாத்திரங்கள்", "Utensils"), "utensils vessel bartan"),
        CommonItem(listOf("पेंट", "ରଙ୍ଗ", "పెయింట్", "ಪೇಂಟ್", "பெயிண்ட்", "Paint"), "paint"),
        CommonItem(listOf("सीमेंट", "ସିମେଣ୍ଟ", "సిమెంట్", "ಸಿಮೆಂಟ್", "சிமெண்ட்", "Cement"), "cement"),
        CommonItem(listOf("तार", "ତାର", "వైర్", "ವೈರ್", "வயர்", "Wire"), "wire cable केबल"),
        CommonItem(listOf("हेलमेट", "ହେଲମେଟ୍", "హెల్మెట్", "ಹೆಲ್ಮೆಟ್", "ஹெல்மெட்", "Helmet"), "helmet"),
        CommonItem(listOf("दस्ताने", "ଗ୍ଲୋଭ୍ସ", "గ్లౌజులు", "ಗ್ಲೌಸ್", "கையுறை", "Gloves"), "gloves"),
        // Dining / general
        CommonItem(listOf("खाना", "ଖାଇବା", "భోజనం", "ಊಟ", "சாப்பாடு", "Food"), "food meal khana bhojanam oota saapadu होटल hotel"),
        // Common earning / vending / gig sources (for Ledger & Summary earnings breakdown across all 6 languages)
        CommonItem(listOf("सब्ज़ी बेचना", "ପରିବା ବିକ୍ରି", "కూరగాయల అమ్మకం", "ತರಕಾರಿ ಮಾರಾಟ", "காய்கறி விற்பனை", "Selling vegetables"), "sellingvegetables soldvegetables सब्जीबेचकर सब्जियां बेचना కూరగాయలుఅమ్మి ತರಕಾರಿಮಾರಿ காய்கறிவிற்று"),
        CommonItem(listOf("फल बेचना", "ଫଳ ବିକ୍ରି", "పండ్ల అమ్మకం", "ಹಣ್ಣು ಮಾರಾಟ", "பழம் விற்பனை", "Selling fruits"), "sellingfruits soldfruits फलबेचकर"),
        CommonItem(listOf("फूल बेचना", "ଫୁଲ ବିକ୍ରି", "పూల అమ్మకం", "ಹೂವು ಮಾರಾಟ", "பூ விற்பனை", "Selling flowers"), "sellingflowers soldflowers फूलबेचकर flowers फूल"),
        CommonItem(listOf("दूध बेचना", "କ୍ଷୀର ବିକ୍ରି", "పాల అమ్మకం", "ಹಾಲು ಮಾರಾಟ", "பால் விற்பனை", "Selling milk"), "sellingmilk soldmilk दूधबेचकर"),
        CommonItem(listOf("मछली बेचना", "ମାଛ ବିକ୍ରି", "చేపల అమ్మకం", "ಮೀನು ಮಾರಾಟ", "மீன் விற்பனை", "Selling fish"), "sellingfish soldfish मछलीबेचकर"),
        CommonItem(listOf("चाय बेचना", "ଚା ବିକ୍ରି", "టీ అమ్మకం", "ಟೀ ಮಾರಾಟ", "டீ விற்பனை", "Selling tea"), "sellingtea soldtea चायबेचकर"),
        CommonItem(listOf("ऑटो चलाना", "ଅଟୋ ଚଳାଇବା", "ఆటో నడపడం", "ಆಟೋ ಓಡಿಸುವುದು", "ஆட்டோ ஓட்டுதல்", "Driving auto"), "drivingauto autochalakar ऑटोचलाकर"),
        CommonItem(listOf("डिलीवरी", "ଡେଲିଭରୀ", "డెలివరీ", "ಡೆಲಿವರಿ", "டெலிவரி", "Delivery"), "delivery deliveries डिलिवरी"),
        CommonItem(listOf("पेंटिंग", "ପେଣ୍ଟିଂ", "పెయింటింగ్", "ಪೇಂಟಿಂಗ್", "பெயிண்டிங்", "Painting"), "painting painter पेंटर"),
        CommonItem(listOf("प्लंबिंग", "ପ୍ଲମ୍ବିଂ", "ప్లంబింగ్", "ಪ್ಲಂಬಿಂಗ್", "பிளம்பிங்", "Plumbing"), "plumbing plumber प्लंबर"),
        CommonItem(listOf("बिजली का काम", "ବିଜୁଳି କାମ", "ఎలక్ట్రికల్ పని", "ಎಲೆಕ್ಟ್ರಿಕಲ್ ಕೆಲಸ", "எலக்ட்ரிக்கல் வேலை", "Electrical work"), "electrical electrician वायरिंग wiring"),
        CommonItem(listOf("बढ़ई का काम", "ବଢ଼େଇ କାମ", "వడ్రంగి పని", "ಬಡಗಿ ಕೆಲಸ", "தச்சு வேலை", "Carpentry"), "carpentry carpenter बढ़ाई"),
        CommonItem(listOf("सफ़ाई", "ସଫେଇ", "శుభ్రం చేయడం", "ಸ್ವಚ್ಛತೆ", "சுத்தம் செய்தல்", "Cleaning"), "cleaning सफाई"),
        CommonItem(listOf("खाना बनाना", "ରୋଷେଇ", "వంట పని", "ಅಡುಗೆ ಕೆಲಸ", "சமையல் வேலை", "Cooking"), "cooking cook रसोई"),
        CommonItem(listOf("खेती", "ଚାଷ", "వ్యవసాయం", "ಕೃಷಿ", "விவசாயம்", "Farming"), "farming agriculture फसल"),
        CommonItem(listOf("दुकान की बिक्री", "ଦୋକାନ ବିକ୍ରି", "దుకాణం అమ్మకం", "ಅಂಗಡಿ ಮಾರಾಟ", "கடை விற்பனை", "Shop sales"), "shopsales shop बिक्री"),
        CommonItem(listOf("बिक्री", "ବିକ୍ରି", "అమ్మకం", "ಮಾರಾಟ", "விற்பனை", "Selling"), "selling sold sell बेचकर बेचा बेचे बेची అమ్మి ಮಾರಿ விற்று ବିକି"),
        CommonItem(listOf("कमीशन", "କମିଶନ୍", "కమిషన్", "ಕಮಿಷನ್", "கமிஷன்", "Commission"), "commission"),
        CommonItem(listOf("टिप", "ଟିପ୍", "టిప్", "ಟಿಪ್", "டிப்", "Tips"), "tip tips"),
        CommonItem(listOf("बोनस", "ବୋନସ୍", "బోనస్", "ಬೋನಸ್", "போனஸ்", "Bonus"), "bonus"),
    )

    private val commonItemLookup: Map<String, CommonItem> = buildMap {
        for (item in commonItems) {
            for (name in item.names) {
                put(Text.normalize(name), item)
                if (' ' in name) put(Text.normalize(name.replace(" ", "")), item)
            }
            for (w in item.said.split(' ').filter { it.isNotBlank() }) {
                putIfAbsent(Text.normalize(w), item)
            }
        }
    }

    /**
     * Renders a saved freeform expense item in [lang]: translates known spending items and foods
     * across all 6 languages ("రిఛార్జ్" ↔ "Recharge" ↔ "रिचार्ज"), keeps tokens already written
     * in [lang]'s script intact, and transliterates any remaining foreign-script tokens so no
     * stale script leaks after switching languages.
     */
    fun localizeItem(raw: String, lang: Lang): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val normFull = Text.normalize(trimmed)
        commonItemLookup[normFull]?.let { return it.names[lang.ordinal] }
        commonItemLookup[normFull.replace(" ", "")]?.let { return it.names[lang.ordinal] }
        foodWords[normFull]?.let { return foodName(it, lang) }
        foodPairs[normFull.replace(" ", "")]?.let { return foodName(it, lang) }
        if (ScriptTranslit.isTargetScript(trimmed, lang)) return trimmed
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return words.mapIndexed { idx, w ->
            if (ScriptTranslit.isTargetScript(w, lang)) {
                w
            } else {
                val nw = Text.normalize(w)
                val translated = commonItemLookup[nw]?.names?.get(lang.ordinal)
                    ?: foodWords[nw]?.let { foodName(it, lang) }
                    ?: ScriptTranslit.convert(w, lang)
                if (idx > 0 && lang == Lang.EN && translated.isNotEmpty() && translated[0] in 'A'..'Z' && translated.drop(1).all { it !in 'A'..'Z' }) {
                    translated.replaceFirstChar { it.lowercaseChar() }
                } else translated
            }
        }.joinToString(" ")
    }
}
