package com.acxelinlabs.hisaabsaathi.core

/**
 * Localised Indian state, union territory, major district/city names and phonetic Latin → Indic
 * transliteration for both on-screen display and the offline Indic Tiny TTS voices (whose
 * vocabularies contain only native-script characters and would otherwise skip English words).
 *
 * Canonical English names remain stored in [Profile] and [PinDirectory] so lookups, wage-pack
 * matching and backups stay language-independent; [display] converts them for the worker's
 * chosen language and [transliterateLatin] converts any Latin words inside text before Indic TTS.
 */
object PlaceNames {
    // Order inside every value list: [HI, OR, TE, KN, TA] (matches Lang.ordinal 0..4).
    private val states: Map<String, List<String>> = mapOf(
        "andaman and nicobar islands" to listOf("अंडमान और निकोबार द्वीप समूह", "ଆଣ୍ଡାମାନ ଓ ନିକୋବର ଦ୍ୱୀପପୁଞ୍ଜ", "అండమాన్ మరియు నికోబార్ దీవులు", "ಅಂಡಮಾನ್ ಮತ್ತು ನಿಕೋಬಾರ್ ದ್ವೀಪಗಳು", "அந்தமான் மற்றும் நிக்கோபார் தீவுகள்"),
        "andhra pradesh" to listOf("आंध्र प्रदेश", "ଆନ୍ଧ୍ର ପ୍ରଦେଶ", "ఆంధ్రప్రదేశ్", "ಆಂಧ್ರಪ್ರದೇಶ", "ஆந்திரப் பிரதேசம்"),
        "arunachal pradesh" to listOf("अरुणाचल प्रदेश", "ଅରୁଣାଚଳ ପ୍ରଦେଶ", "అరుణాచల్ ప్రదేశ్", "ಅರುಣಾಚಲ ಪ್ರದೇಶ", "அருணாச்சலப் பிரதேசம்"),
        "assam" to listOf("असम", "ଆସାମ", "అస్సాం", "ಅಸ್ಸಾಂ", "அசாம்"),
        "bihar" to listOf("बिहार", "ବିହାର", "బీహార్", "ಬಿಹಾರ", "பீகார்"),
        "chandigarh" to listOf("चंडीगढ़", "ଚଣ୍ଡିଗଡ଼", "చండీగఢ్", "ಚಂಡೀಗಢ", "சண்டிகர்"),
        "chhattisgarh" to listOf("छत्तीसगढ़", "ଛତିଶଗଡ଼", "ఛత్తీస్‌గఢ్", "ಛತ್ತೀಸ್‌ಗಢ", "சத்தீஸ்கர்"),
        "dadra and nagar haveli and daman and diu" to listOf("दादरा और नगर हवेली तथा दमन और दीव", "ଦାଦ୍ରା ଓ ନଗର ହାବେଳି ଏବଂ ଦମନ ଓ ଦିଉ", "దాద్రా నగర్ హవేలీ మరియు దమన్ దియు", "ದಾದ್ರಾ ಮತ್ತು ನಗರ ಹವೇಲಿ ಹಾಗೂ ದಮನ್ ಮತ್ತು ದಿಯು", "தாத்ரா நாகர் ஹவேலி மற்றும் தாமன் தியூ"),
        "delhi" to listOf("दिल्ली", "ଦିଲ୍ଲୀ", "ఢిల్లీ", "ದೆಹಲಿ", "டெல்லி"),
        "goa" to listOf("गोवा", "ଗୋଆ", "గోవా", "ಗೋವಾ", "கோவா"),
        "gujarat" to listOf("गुजरात", "ଗୁଜରାଟ", "గుజరాత్", "ಗುಜರಾತ್", "குஜராத்"),
        "haryana" to listOf("हरियाणा", "ହରିୟାଣା", "హర్యానా", "ಹರಿಯಾಣ", "ஹரியானா"),
        "himachal pradesh" to listOf("हिमाचल प्रदेश", "ହିମାଚଳ ପ୍ରଦେଶ", "హిమాచల్ ప్రదేశ్", "ಹಿಮಾಚಲ ಪ್ರದೇಶ", "இமாச்சலப் பிரதேசம்"),
        "jammu and kashmir" to listOf("जम्मू और कश्मीर", "ଜମ୍ମୁ ଓ କାଶ୍ମୀର", "జమ్మూ కాశ్మీర్", "ಜಮ್ಮು ಮತ್ತು ಕಾಶ್ಮೀರ", "ஜம்மு காஷ்மீர்"),
        "jharkhand" to listOf("झारखंड", "ଝାଡ଼ଖଣ୍ଡ", "జార్ఖండ్", "ಜಾರ್ಖಂಡ್", "ஜார்க்கண்ட்"),
        "karnataka" to listOf("कर्नाटक", "କର୍ଣ୍ଣାଟକ", "కర్ణాటక", "ಕರ್ನಾಟಕ", "கர்நாடகா"),
        "kerala" to listOf("केरल", "କେରଳ", "కేరళ", "ಕೇರಳ", "கேரளா"),
        "ladakh" to listOf("लद्दाख", "ଲଦାଖ", "లడఖ్", "ಲಡಾಖ್", "லடாக்"),
        "lakshadweep" to listOf("लक्षद्वीप", "ଲାକ୍ଷାଦ୍ୱୀପ", "లక్షద్వీప్", "ಲಕ್ಷದ್ವೀಪ", "லட்சத்தீவு"),
        "madhya pradesh" to listOf("मध्य प्रदेश", "ମଧ୍ୟ ପ୍ରଦେଶ", "మధ్యప్రదేశ్", "ಮಧ್ಯಪ್ರದೇಶ", "மத்தியப் பிரதேசம்"),
        "maharashtra" to listOf("महाराष्ट्र", "ମହାରାଷ୍ଟ୍ର", "మహారాష్ట్ర", "ಮಹಾರಾಷ್ಟ್ರ", "மகாராஷ்டிரா"),
        "manipur" to listOf("मणिपुर", "ମଣିପୁର", "మణిపూర్", "ಮಣಿಪುರ", "மணிப்பூர்"),
        "meghalaya" to listOf("मेघालय", "ମେଘାଳୟ", "మేఘాలయ", "ಮೇಘಾಲಯ", "மேகாலயா"),
        "mizoram" to listOf("मिज़ोरम", "ମିଜୋରାମ", "మిజోరం", "ಮಿಜೋರಾಂ", "மிசோரம்"),
        "nagaland" to listOf("नागालैंड", "ନାଗାଲାଣ୍ଡ", "నాగాలాండ్", "ನಾಗಾಲ್ಯಾಂಡ್", "நாகாலாந்து"),
        "odisha" to listOf("ओडिशा", "ଓଡ଼ିଶା", "ఒడిశా", "ಒಡಿಶಾ", "ஒடிசா"),
        "puducherry" to listOf("पुदुच्चेरी", "ପୁଡୁଚେରୀ", "పుదుచ్చేరి", "ಪುದುಚೇರಿ", "புதுச்சேரி"),
        "punjab" to listOf("पंजाब", "ପଞ୍ଜାବ", "పంజాబ్", "ಪಂಜಾಬ್", "பஞ்சாப்"),
        "rajasthan" to listOf("राजस्थान", "ରାଜସ୍ଥାନ", "రాజస్థాన్", "ರಾಜಸ್ಥಾನ", "ராஜஸ்தான்"),
        "sikkim" to listOf("सिक्किम", "ସିକ୍କିମ", "సిక్కిం", "ಸಿಕ್ಕಿಂ", "சிக்கிம்"),
        "tamil nadu" to listOf("तमिलनाडु", "ତାମିଲନାଡୁ", "తమిళనాడు", "ತಮಿಳುನಾಡು", "தமிழ்நாடு"),
        "telangana" to listOf("तेलंगाना", "ତେଲେଙ୍ଗାନା", "తెలంగాణ", "ತೆಲಂಗಾಣ", "தெலங்கானா"),
        "tripura" to listOf("त्रिपुरा", "ତ୍ରିପୁରା", "త్రిపుర", "ತ್ರಿಪುರಾ", "திரிபுரா"),
        "uttar pradesh" to listOf("उत्तर प्रदेश", "ଉତ୍ତର ପ୍ରଦେଶ", "ఉత్తరప్రదేశ్", "ಉತ್ತರಪ್ರದೇಶ", "உத்தரப் பிரதேசம்"),
        "uttarakhand" to listOf("उत्तराखंड", "ଉତ୍ତରାଖଣ୍ଡ", "ఉత్తరాఖండ్", "ಉತ್ತರಾಖಂಡ", "உத்தராகண்ட்"),
        "west bengal" to listOf("पश्चिम बंगाल", "ପଶ୍ଚିମବଙ୍ଗ", "పశ్చిమ బెంగాల్", "ಪಶ್ಚಿಮ ಬಂಗಾಳ", "மேற்கு வங்காளம்"),
    )

    /** Curated spellings for major Indian cities/districts and common app terms where phonetic guessing can drift. */
    private val places: Map<String, List<String>> = mapOf(
        // Telangana & Andhra Pradesh
        "hyderabad" to listOf("हैदराबाद", "ହାଇଦ୍ରାବାଦ", "హైదరాబాద్", "ಹೈದರಾಬಾದ್", "ஹைதராபாத்"),
        "secunderabad" to listOf("सिकंदराबाद", "ସିକନ୍ଦରାବାଦ", "సికింద్రాబాద్", "ಸಿಕಂದರಾಬಾದ್", "சிகந்தராபாத்"),
        "rangareddy" to listOf("रंगारेड्डी", "ରଙ୍ଗାରେଡ୍ଡୀ", "రంగారెడ్డి", "ರಂಗಾರೆಡ್ಡಿ", "ரங்காரெட்டி"),
        "medchal" to listOf("मेडचल", "ମେଡଚଲ", "మేడ్చల్", "ಮೇಡ್ಚಲ್", "மேட்சல்"),
        "malkajgiri" to listOf("मलकाजगिरी", "ମଲକାଜଗିରି", "మల్కాజిగిరి", "ಮಲ್ಕಾಜ್‌ಗಿರಿ", "மல்காஜ்கிரி"),
        "warangal" to listOf("वारंगल", "ୱାରଙ୍ଗଲ", "వరంగల్", "ವರಂಗಲ್", "வாரங்கல்"),
        "karimnagar" to listOf("करीमनगर", "କରିମନଗର", "కరీంనగర్", "ಕರೀಂನಗರ", "கரீம்நகர்"),
        "nizamabad" to listOf("निज़ामाबाद", "ନିଜାମାବାଦ", "నిజామాబాద్", "ನಿಜಾಮಾಬಾದ್", "நிஜாமாபாத்"),
        "khammam" to listOf("खम्मम", "ଖମ୍ମମ", "ఖమ్మం", "ಖಮ್ಮಂ", "கம்மம்"),
        "nalgonda" to listOf("नलगोंडा", "ନଲଗୋଣ୍ଡା", "నల్గొండ", "ನಲ್ಗೊಂಡ", "நல்கொண்டா"),
        "visakhapatnam" to listOf("विशाखापत्तनम", "ବିଶାଖାପାଟଣା", "విశాఖపట్నం", "ವಿಶಾಖಪಟ್ಟಣಂ", "விசாகப்பட்டினம்"),
        "vijayawada" to listOf("विजयवाड़ा", "ବିଜୟୱାଡ଼ା", "విజయవాడ", "ವಿಜಯವಾಡ", "விஜயவாடா"),
        "tirupati" to listOf("तिरुपति", "ତିରୁପତି", "తిరుపతి", "ತಿರುಪತಿ", "திருப்பதி"),
        "guntur" to listOf("गुंटूर", "ଗୁଣ୍ଟୁର", "గుంటూరు", "ಗುಂಟೂರು", "குண்டூர்"),
        "nellore" to listOf("नेल्लोर", "ନେଲ୍ଲୋର", "నెల్లూరు", "ನೆಲ್ಲೂರು", "நெல்லூர்"),
        "kurnool" to listOf("कुरनूल", "କୁର୍ନୁଲ", "కర్నూలు", "ಕರ್ನೂಲ್", "கர்னூல்"),
        "anantapur" to listOf("अनंतपुर", "ଅନନ୍ତପୁର", "అనంతపురం", "ಅನಂತಪುರ", "அனந்தபூர்"),
        "kadapa" to listOf("कडपा", "କଡ଼ପା", "కడప", "ಕಡಪ", "கடப்பா"),
        "chittoor" to listOf("चित्तूर", "ଚିତ୍ତୁର", "చిత్తూరు", "ಚಿತ್ತೂರು", "சித்தூர்"),
        "kakinada" to listOf("काकीनाडा", "କାକିନାଡ଼ା", "కాకినాడ", "ಕಾಕಿನಾಡ", "காக்கிநாடா"),
        // Odisha
        "khordha" to listOf("खोरधा", "ଖୋର୍ଦ୍ଧା", "ఖోర్ధా", "ಖೋರ್ಧಾ", "கோர்தா"),
        "bhubaneswar" to listOf("भुवनेश्वर", "ଭୁବନେଶ୍ୱର", "భువనేశ్వర్", "ಭುವನೇಶ್ವರ", "புவனேஸ்வர்"),
        "cuttack" to listOf("कटक", "କଟକ", "కటక్", "ಕಟಕ್", "கட்டாக்"),
        "puri" to listOf("पुरी", "ପୁରୀ", "పురి", "ಪುರಿ", "புரி"),
        "ganjam" to listOf("गंजम", "ଗଞ୍ଜାମ", "గంజాం", "ಗಂಜಾಂ", "கஞ்சாம்"),
        "sundargarh" to listOf("सुंदरगढ़", "ସୁନ୍ଦରଗଡ଼", "సుందర్‌గఢ్", "ಸುಂದರ್‌ಗಢ", "சுந்தர்கர்"),
        "sambalpur" to listOf("संबलपुर", "ସମ୍ବଲପୁର", "సంబల్‌పూర్", "ಸಂಬಲ್ಪುರ", "சம்பல்பூர்"),
        "balasore" to listOf("बालासोर", "ବାଲେଶ୍ୱର", "బాలాసోర్", "ಬಾಲಸೋರ್", "பாலசோர்"),
        "mayurbhanj" to listOf("मयूरभंज", "ମୟୂରଭଞ୍ଜ", "మయూర్‌భంజ్", "ಮಯೂರ್‌ಭಂಜ್", "மயூர்பஞ்ச்"),
        "rourkela" to listOf("राउरकेला", "ରାଉରକେଲା", "రౌర్కెలా", "ರೌರ್ಕೆಲಾ", "ரூர்கேலா"),
        // Karnataka
        "bengaluru" to listOf("बेंगलुरु", "ବେଙ୍ଗାଲୁରୁ", "బెంగళూరు", "ಬೆಂಗಳೂರು", "பெங்களூரு"),
        "bangalore" to listOf("बेंगलुरु", "ବେଙ୍ଗାଲୁରୁ", "బెంగళూరు", "ಬೆಂಗಳೂರು", "பெங்களூரு"),
        "mysuru" to listOf("मैसूरु", "ମୈସୂରୁ", "మైసూరు", "ಮೈಸೂರು", "மைசூரு"),
        "mangaluru" to listOf("मंगलुरु", "ମାଙ୍ଗାଲୁରୁ", "మంగళూరు", "ಮಂಗಳೂರು", "மங்களூரு"),
        "belagavi" to listOf("बेलगावी", "ବେଲଗାଭି", "బెళగావి", "ಬೆಳಗಾವಿ", "பெலகாவி"),
        "dharwad" to listOf("धारवाड़", "ଧାରୱାଡ଼", "ధార్వాడ్", "ಧಾರವಾಡ", "தார்வாட்"),
        "kalaburagi" to listOf("कलबुर्गी", "କଲବୁର୍ଗୀ", "కలబురిగి", "ಕಲಬುರಗಿ", "கலபுர்கி"),
        "ballari" to listOf("बल्लारी", "ବଲ୍ଲାରୀ", "బళ్ళారి", "ಬಳ್ಳಾರಿ", "பல்லாரி"),
        "udupi" to listOf("उडुपी", "ଉଡୁପି", "ఉడుపి", "ಉಡುಪಿ", "உடுப்பி"),
        "tumakuru" to listOf("तुमकुरु", "ତୁମକୁରୁ", "తుమకూరు", "ತುಮಕೂರು", "துமக்கூரு"),
        "shivamogga" to listOf("शिवमोग्गा", "ଶିବମୋଗ୍ଗା", "శివమొగ్గ", "ಶಿವಮೊಗ್ಗ", "சிவமொக்கா"),
        // Tamil Nadu
        "chennai" to listOf("चेन्नई", "ଚେନ୍ନାଇ", "చెన్నై", "ಚೆನ್ನೈ", "சென்னை"),
        "coimbatore" to listOf("कोयंबटूर", "କୋଏମ୍ବାଟୁର", "కోయంబత్తూర్", "ಕೊಯಮತ್ತೂರು", "கோயம்புத்தூர்"),
        "madurai" to listOf("मदुरै", "ମଦୁରାଇ", "మధురై", "ಮಧುರೈ", "மதுரை"),
        "tiruchirappalli" to listOf("तिरुचिरापल्ली", "ତିରୁଚିରାପଲ୍ଲୀ", "తిరుచిరాపల్లి", "ತಿರುಚಿರಾಪಳ್ಳಿ", "திருச்சிராப்பள்ளி"),
        "salem" to listOf("सेलम", "ସେଲମ", "సేలం", "ಸೇಲಂ", "சேலம்"),
        "tirunelveli" to listOf("तिरुनेलवेली", "ତିରୁନେଲଭେଲି", "తిరునెల్వేలి", "ತಿರುನೆಲ್ವೇಲಿ", "திருநெல்வேலி"),
        "vellore" to listOf("वेल्लोर", "ଭେଲୋର", "వెల్లూరు", "ವೆಲ್ಲೂರು", "வேலூர்"),
        "erode" to listOf("इरोड", "ଇରୋଡ", "ఈరోడ్", "ಈರೋಡ್", "ஈரோடு"),
        "thanjavur" to listOf("तंजावुर", "ତାଞ୍ଜାଭୁର", "తంజావూరు", "ತಂಜಾವೂರು", "தஞ்சாவூர்"),
        "kanchipuram" to listOf("कांचीपुरम", "କାଞ୍ଚିପୁରମ", "కాంచీపురం", "ಕಾಂಚೀಪುರಂ", "காஞ்சிபுரம்"),
        // Major Indian metros & districts
        "mumbai" to listOf("मुंबई", "ମୁମ୍ବାଇ", "ముంబై", "ಮುಂಬೈ", "மும்பை"),
        "pune" to listOf("पुणे", "ପୁଣେ", "పుణె", "ಪುಣೆ", "புனே"),
        "nagpur" to listOf("नागपुर", "ନାଗପୁର", "నాగ్‌పూర్", "ನಾಗ್ಪುರ", "நாக்பூர்"),
        "thane" to listOf("ठाणे", "ଠାଣେ", "ఠాణె", "ಠಾಣೆ", "தானே"),
        "nashik" to listOf("नासिक", "ନାସିକ", "నాసిక్", "ನಾಸಿಕ್", "நாசிக்"),
        "kolkata" to listOf("कोलकाता", "କୋଲକାତା", "కోల్‌కతా", "ಕೋಲ್ಕತ್ತಾ", "கொல்கத்தா"),
        "howrah" to listOf("हावड़ा", "ହାୱଡ଼ା", "హౌరా", "ಹೌರಾ", "ஹவுரா"),
        "ahmedabad" to listOf("अहमदाबाद", "ଅହମଦାବାଦ", "అహ్మదాబాద్", "ಅಹಮದಾಬಾದ್", "அகமதாபாத்"),
        "surat" to listOf("सूरत", "ସୁରଟ", "సూరత్", "ಸೂರತ್", "சூரத்"),
        "vadodara" to listOf("वडोदरा", "ଭଦୋଦରା", "వడోదర", "ವಡೋದರಾ", "வடோதரா"),
        "jaipur" to listOf("जयपुर", "ଜୟପୁର", "జైపూర్", "ಜೈಪುರ", "ஜெய்ப்பூர்"),
        "jodhpur" to listOf("जोधपुर", "ଯୋଧପୁର", "జోధ్‌పూర్", "ಜೋಧ್‌ಪುರ", "ஜோத்பூர்"),
        "udaipur" to listOf("उदयपुर", "ଉଦୟପୁର", "ఉదయ్‌పూర్", "ಉದಯಪುರ", "உதய்பூர்"),
        "lucknow" to listOf("लखनऊ", "ଲକ୍ଷ୍ନୌ", "లక్నో", "ಲಕ್ನೋ", "லக்னோ"),
        "kanpur" to listOf("कानपुर", "କାନପୁର", "కాన్పూర్", "ಕಾನ್ಪುರ", "கான்பூர்"),
        "varanasi" to listOf("वाराणसी", "ବାରାଣସୀ", "వారణాసి", "ವಾರಣಾಸಿ", "வாரணாசி"),
        "prayagraj" to listOf("प्रयागराज", "ପ୍ରୟାଗରାଜ", "ప్రయాగ్‌రాజ్", "ಪ್ರಯಾಗ್‌ರಾಜ್", "பிரயாக்ராஜ்"),
        "agra" to listOf("आगरा", "ଆଗ୍ରା", "ఆగ్రా", "ಆಗ್ರಾ", "ஆக்ரா"),
        "noida" to listOf("नोएडा", "ନୋଏଡ଼ା", "నోయిడా", "ನೋಯ್ಡಾ", "நொய்டா"),
        "gurugram" to listOf("गुरुग्राम", "ଗୁରୁଗ୍ରାମ", "గురుగ్రామ్", "ಗುರುಗ್ರಾಮ", "குருகிராம்"),
        "faridabad" to listOf("फरीदाबाद", "ଫରିଦାବାଦ", "ఫరీదాబాద్", "ಫರಿದಾಬಾದ್", "பரிதாபாத்"),
        "ghaziabad" to listOf("गाज़ियाबाद", "ଗାଜିଆବାଦ", "గాజియాబాద్", "ಗಾಜಿಯಾಬಾದ್", "காசியாபாத்"),
        "patna" to listOf("पटना", "ପାଟନା", "పాట్నా", "ಪಾಟ್ನಾ", "பாட்னா"),
        "ranchi" to listOf("रांची", "ରାଞ୍ଚି", "రాంచీ", "ರಾಂಚಿ", "ராஞ்சி"),
        "jamshedpur" to listOf("जमशेदपुर", "ଜାମସେଦପୁର", "జంషెడ్‌పూర్", "ಜಮ್ಷೆಡ್‌ಪುರ", "ஜாம்ஷெட்பூர்"),
        "bhopal" to listOf("भोपाल", "ଭୋପାଳ", "భోపాల్", "ಭೋಪಾಲ್", "போபால்"),
        "indore" to listOf("इंदौर", "ଇନ୍ଦୋର", "ఇండోర్", "ಇಂದೋರ್", "இந்தூர்"),
        "raipur" to listOf("रायपुर", "ରାୟପୁର", "రాయ్‌పూర్", "ರಾಯಪುರ", "ராய்ப்பூர்"),
        "guwahati" to listOf("गुवाहाटी", "ଗୁଆହାଟୀ", "గువాహటి", "ಗುವಾಹಟಿ", "குவஹாத்தி"),
        "kochi" to listOf("कोच्चि", "କୋଚି", "కొచ్చి", "ಕೊಚ್ಚಿ", "கொச்சி"),
        "thiruvananthapuram" to listOf("तिरुवनंतपुरम", "ତିରୁଅନନ୍ତପୁରମ", "తిరువనంతపురం", "ತಿರುವನಂತಪುರಂ", "திருவனந்தபுரம்"),
        "amritsar" to listOf("अमृतसर", "ଅମୃତସର", "అమృత్‌సర్", "ಅಮೃತಸರ", "அமிர்தசரஸ்"),
        "ludhiana" to listOf("लुधियाना", "ଲୁଧିଆନା", "లూధియానా", "ಲೂಧಿಯಾನ", "லூதியானா"),
        "dehradun" to listOf("देहरादून", "ଡେରାଡୁନ", "డెహ్రాడూన్", "ಡೆಹ್ರಾಡೂನ್", "டேராடூன்"),
        "shimla" to listOf("शिमला", "ଶିମଲା", "సిమ్లా", "ಶಿಮ್ಲಾ", "சிம்லா"),
        "srinagar" to listOf("श्रीनगर", "ଶ୍ରୀନଗର", "శ్రీనగర్", "ಶ್ರೀನಗರ", "ஸ்ரீநகர்"),
        "jammu" to listOf("जम्मू", "ଜମ୍ମୁ", "జమ్మూ", "ಜಮ್ಮು", "ஜம்மு"),
        "panaji" to listOf("पणजी", "ପଣଜୀ", "పనాజీ", "ಪಣಜಿ", "பனாஜி"),
        // Direction/type modifiers inside district names ("Bengaluru Urban", "East Godavari", "North Goa")
        "urban" to listOf("शहरी", "ସହରୀ", "అర్బన్", "ನಗರ", "நகர்ப்புறம்"),
        "rural" to listOf("ग्रामीण", "ଗ୍ରାମୀଣ", "రూరల్", "ಗ್ರಾಮೀಣ", "கிராமப்புறம்"),
        "north" to listOf("उत्तर", "ଉତ୍ତର", "ఉత్తర", "ಉತ್ತರ", "வடக்கு"),
        "south" to listOf("दक्षिण", "ଦକ୍ଷିଣ", "దక్షిణ", "ದಕ್ಷಿಣ", "தெற்கு"),
        "east" to listOf("पूर्व", "ପୂର୍ବ", "తూర్పు", "ಪೂರ್ವ", "கிழக்கு"),
        "west" to listOf("पश्चिम", "ପଶ୍ଚିମ", "పశ్చిమ", "ಪಶ್ಚಿಮ", "மேற்கு"),
        "central" to listOf("मध्य", "ମଧ୍ୟ", "సెంట్రల్", "ಕೇಂದ್ರ", "மத்திய"),
        "new" to listOf("नई", "ନୂଆ", "న్యూ", "ನವ", "புது"),
        // Common technical/app words that appear inside Indic sentences spoken by TinyTts
        "wi-fi" to listOf("वाईफ़ाई", "ୱାଇଫାଇ", "వైఫై", "ವೈಫೈ", "வைஃபை"),
        "wifi" to listOf("वाईफ़ाई", "ୱାଇଫାଇ", "వైఫై", "ವೈಫೈ", "வைஃபை"),
        "pdf" to listOf("पीडीएफ", "ପିଡିଏଫ", "పిడిఎఫ్", "ಪಿಡಿಎಫ್", "பிடிஎஃப்"),
        "qr" to listOf("क्यूआर", "କ୍ୟୁଆର", "క్యూఆర్", "ಕ್ಯೂಆರ್", "கியூஆர்"),
        "pin" to listOf("पिन", "ପିନ୍", "పిన్", "ಪಿನ್", "பின்"),
        "mb" to listOf("एमबी", "ଏମବି", "ఎంబీ", "ಎಂಬಿ", "எம்பி"),
        "whatsapp" to listOf("व्हाट्सऐप", "ହ୍ୱାଟ୍ସଆପ", "వాట్సాప్", "ವಾಟ್ಸಾಪ್", "வாட்ஸ்அப்"),
        "aadhaar" to listOf("आधार", "ଆଧାର", "ఆధార్", "ಆಧಾರ್", "ஆதார்"),
        "hisaabsaathi" to listOf("हिसाब साथी", "ହିସାବ ସାଥୀ", "హిసాబ్ సాథీ", "ಹಿಸಾಬ್ ಸಾಥಿ", "ஹிசாப் சாத்தி"),
        "hisaab" to listOf("हिसाब", "ହିସାବ", "హిసాబ్", "ಹಿಸಾಬ್", "ஹிசாப்"),
        "saathi" to listOf("साथी", "ସାଥୀ", "సాథీ", "ಸಾಥಿ", "சாத்தி"),
    )

    private fun pick(entry: List<String>?, lang: Lang): String? =
        entry?.getOrNull(lang.ordinal)

    /** Finds a canonical English Indian state name mentioned anywhere in [text] (in any of the 6 scripts). */
    fun findState(text: String): String? {
        val norm = " " + Text.tokens(text).joinToString(" ") + " "
        if (norm.isBlank()) return null
        for ((engKey, localized) in states) {
            val engNorm = Text.tokens(engKey).joinToString(" ")
            if (" $engNorm " in norm) {
                return engKey.split(' ').joinToString(" ") { w ->
                    if (w == "and") w else w.replaceFirstChar { it.uppercaseChar() }
                }
            }
            for (loc in localized) {
                val locNorm = Text.tokens(loc).joinToString(" ")
                if (locNorm.isNotEmpty() && " $locNorm " in norm) {
                    return engKey.split(' ').joinToString(" ") { w ->
                        if (w == "and") w else w.replaceFirstChar { it.uppercaseChar() }
                    }
                }
            }
        }
        return null
    }

    /**
     * Converts a canonical place name (state, district, or village/city) into [lang]'s script for
     * display and speech. Text already in [lang]'s script passes through unchanged; text in another
     * script is translated (for known states/places) or transliterated cleanly via [ScriptTranslit].
     */
    fun display(name: String, lang: Lang): String {
        val raw = name.trim()
        if (raw.isEmpty()) return raw
        if (lang == Lang.EN) return if (ScriptTranslit.isTargetScript(raw, Lang.EN)) raw else ScriptTranslit.convert(raw, Lang.EN)
        if (!hasLatin(raw)) return if (ScriptTranslit.isTargetScript(raw, lang)) raw else ScriptTranslit.convert(raw, lang)
        // Strip English alternate spelling in parentheses ("Khordha (Khurda)" -> "Khordha") for Indic display.
        val clean = raw.substringBefore('(').trim().ifEmpty { raw }
        val key = clean.lowercase()
        pick(states[key], lang)?.let { return it }
        pick(places[key], lang)?.let { return it }
        return transliterateLatin(clean, lang)
    }

    /**
     * Formats [village], [district] and [state] for display or speech in [lang]: converts [village]
     * into [lang]'s script when written in another script, localises [district] and [state] from
     * [PinDirectory], and drops cross-script duplicates ("हैदराबाद, Hyderabad, Telangana" → "हैदराबाद, तेलंगाना").
     */
    fun joinPlace(lang: Lang, village: String = "", district: String = "", state: String = ""): String =
        listOf(
            ScriptTranslit.convert(village.trim(), lang),
            display(district.substringBefore('(').trim(), lang),
            display(state.trim(), lang),
        ).filter { it.isNotEmpty() }
            .distinctBy { PlaceMatch.sound(Translit.latin(it)).ifEmpty { it.lowercase() } }
            .joinToString(", ")

    /**
     * Converts any Latin-script words inside [text] into [lang]'s native script so offline Indic
     * Tiny TTS voices can pronounce states, districts, cities, names, and tech words instead of
     * dropping them. Returns [text] unchanged for English or pure-Indic strings.
     */
    fun transliterateLatin(text: String, lang: Lang): String {
        if (lang == Lang.EN || !hasLatin(text)) return text
        // Match runs of Latin letters (including internal hyphens/spaces for multi-word states/cities).
        return latinRun.replace(text) { m -> convertLatinRun(m.value, lang) }
    }

    private val latinRun = Regex("""[A-Za-z]+(?:[\s\-'][A-Za-z]+)*""")

    private fun hasLatin(s: String): Boolean = s.any { it in 'A'..'Z' || it in 'a'..'z' }

    private fun convertLatinRun(run: String, lang: Lang): String {
        val lower = run.lowercase()
        pick(states[lower], lang)?.let { return it }
        pick(places[lower], lang)?.let { return it }
        // Split by spaces/hyphens while checking 2-word/3-word state names (e.g. "in Andhra Pradesh").
        val tokens = Regex("""[A-Za-z']+|\s+|-""").findAll(run).map { it.value }.toList()
        val out = StringBuilder()
        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i]
            if (!hasLatin(tok)) {
                out.append(tok); i++; continue
            }
            // Check 3-word and 2-word state/place phrases first (e.g. "Andhra Pradesh", "Wi-Fi", "Jammu and Kashmir").
            var matched: String? = null
            var advance = 1
            for (span in intArrayOf(5, 3)) { // 3 words with 2 separators = 5 tokens; 2 words with 1 separator = 3 tokens
                if (i + span <= tokens.size) {
                    val phrase = tokens.subList(i, i + span).joinToString("").lowercase()
                    val hit = pick(states[phrase], lang) ?: pick(places[phrase], lang)
                    if (hit != null) { matched = hit; advance = span; break }
                }
            }
            if (matched != null) {
                out.append(matched)
                i += advance
                continue
            }
            val wLow = tok.lowercase()
            out.append(pick(states[wLow], lang) ?: pick(places[wLow], lang) ?: latinWordToScript(tok, lang))
            i++
        }
        return out.toString()
    }

    // ---- Rule-based phonetic Latin -> Indic script converter (HI, OR, TE, KN, TA)

    private data class Script(
        val base: Int,
        val isTamil: Boolean = false,
        val hasShortEO: Boolean = false,
        val finalVirama: Boolean = false,
        val anusvara: Char,
    )

    private fun scriptOf(lang: Lang): Script = when (lang) {
        Lang.HI -> Script(0x0900, isTamil = false, hasShortEO = false, finalVirama = false, anusvara = '\u0902')
        Lang.OR -> Script(0x0B00, isTamil = false, hasShortEO = false, finalVirama = false, anusvara = '\u0B02')
        Lang.TE -> Script(0x0C00, isTamil = false, hasShortEO = true, finalVirama = true, anusvara = '\u0C02')
        Lang.KN -> Script(0x0C80, isTamil = false, hasShortEO = true, finalVirama = true, anusvara = '\u0C82')
        Lang.TA -> Script(0x0B80, isTamil = true, hasShortEO = true, finalVirama = true, anusvara = '\u0BA9')
        Lang.EN -> Script(0x0900, anusvara = '\u0902')
    }

    // Letter names for all-caps acronyms like "NTR", "YSR", "SBI"
    private val letterNames: Map<Char, String> = mapOf(
        'A' to "e", 'B' to "bee", 'C' to "see", 'D' to "dee", 'E' to "ee", 'F' to "ef", 'G' to "jee",
        'H' to "ech", 'I' to "ai", 'J' to "je", 'K' to "ke", 'L' to "el", 'M' to "em", 'N' to "en",
        'O' to "o", 'P' to "pee", 'Q' to "kyu", 'R' to "aar", 'S' to "es", 'T' to "tee", 'U' to "yu",
        'V' to "vee", 'W' to "dablu", 'X' to "eks", 'Y' to "vai", 'Z' to "zed",
    )

    private fun latinWordToScript(raw: String, lang: Lang): String {
        val clean = raw.replace("'", "")
        if (clean.isEmpty()) return ""
        // Short all-caps acronyms with no vowels or <= 3 caps ("NTR", "YSR", "UPI") -> spell out letter by letter.
        if (clean.length in 2..4 && clean.all { it in 'A'..'Z' } && clean.none { it in "AEIOU" }) {
            return clean.map { ch -> latinPhonetic(letterNames[ch] ?: ch.lowercase(), lang) }.joinToString(" ")
        }
        return latinPhonetic(clean.lowercase(), lang)
    }

    private fun latinPhonetic(w: String, lang: Lang): String {
        val sc = scriptOf(lang)
        val b = sc.base
        val virama = (b + 0x4D).toChar()
        fun indVowel(v: String): String = when (v) {
            "aa" -> (b + 0x06).toChar().toString()
            "a" -> (b + 0x05).toChar().toString()
            "ii", "ee" -> (b + 0x08).toChar().toString()
            "i" -> (b + 0x07).toChar().toString()
            "uu", "oo" -> (b + 0x0A).toChar().toString()
            "u" -> (b + 0x09).toChar().toString()
            "ai" -> (b + 0x10).toChar().toString()
            "au", "ou" -> (b + 0x14).toChar().toString()
            "e" -> (b + if (sc.hasShortEO) 0x0F else 0x0F).toChar().toString()
            "o" -> (b + if (sc.hasShortEO) 0x13 else 0x13).toChar().toString()
            else -> (b + 0x05).toChar().toString()
        }
        fun matra(v: String): String = when (v) {
            "a" -> ""
            "aa" -> (b + 0x3E).toChar().toString()
            "i" -> (b + 0x3F).toChar().toString()
            "ii", "ee" -> (b + 0x40).toChar().toString()
            "u" -> (b + 0x41).toChar().toString()
            "uu", "oo" -> (b + 0x42).toChar().toString()
            "e" -> (b + 0x47).toChar().toString()
            "ai" -> (b + 0x48).toChar().toString()
            "o" -> (b + 0x4B).toChar().toString()
            "au", "ou" -> (b + 0x4C).toChar().toString()
            else -> ""
        }
        fun cons(c: String): Char = if (sc.isTamil) {
            when (c) {
                "k", "kh", "g", "gh", "q", "c" -> '\u0B95' // க
                "ch", "chh" -> '\u0B9A' // ச
                "j", "jh", "z" -> '\u0B9C' // ஜ
                "ng" -> '\u0B99' // ங
                "ny" -> '\u0B9E' // ஞ
                "t", "d" -> '\u0B9F' // ட
                "th", "dh" -> '\u0BA4' // த
                "n" -> '\u0BA8' // ந
                "p", "ph", "b", "bh", "f" -> '\u0BAA' // ப
                "m" -> '\u0BAE' // ம
                "y" -> '\u0BAF' // ய
                "r" -> '\u0BB0' // ர
                "l" -> '\u0BB2' // ல
                "v", "w" -> '\u0BB5' // வ
                "sh" -> '\u0BB7' // ஷ
                "s" -> '\u0BB8' // ஸ
                "h" -> '\u0BB9' // ஹ
                else -> '\u0B95'
            }
        } else {
            val off = when (c) {
                "k", "q", "c" -> 0x15
                "kh" -> 0x16
                "g" -> 0x17
                "gh" -> 0x18
                "ng" -> 0x19
                "ch" -> 0x1A
                "chh" -> 0x1B
                "j", "z" -> 0x1C
                "jh" -> 0x1D
                "ny" -> 0x1E
                "t" -> 0x1F
                "th" -> 0x25
                "d" -> 0x26
                "dh" -> 0x27
                "n" -> 0x28
                "p" -> 0x2A
                "ph", "f" -> 0x2B
                "b" -> 0x2C
                "bh" -> 0x2D
                "m" -> 0x2E
                "y" -> 0x2F
                "r" -> 0x30
                "l" -> 0x32
                "v", "w" -> 0x35
                "sh" -> 0x36
                "s" -> 0x38
                "h" -> 0x39
                else -> 0x15
            }
            (b + off).toChar()
        }

        // Pre-normalize common English patterns into clean phonetic spelling
        var s = w.replace("ck", "k").replace("qu", "kv").replace("wh", "v").replace("x", "ks")
        if (s.endsWith("pur")) s = s.dropLast(3) + "pur"
        if (s.endsWith("bad")) s = s.dropLast(3) + "baad"
        if (s.endsWith("nagar")) s = s // natural

        val sb = StringBuilder()
        var i = 0
        fun matchVowel(pos: Int): Pair<String, Int>? {
            if (pos >= s.length) return null
            val two = if (pos + 2 <= s.length) s.substring(pos, pos + 2) else ""
            return when (two) {
                "aa", "ee", "ii", "oo", "uu", "ai", "au", "ou" -> two to 2
                "ei" -> "ai" to 2
                "ea" -> "ee" to 2
                "ie" -> "ee" to 2
                "oa" -> "o" to 2
                else -> when (s[pos]) {
                    'a' -> "a" to 1
                    'e' -> "e" to 1
                    'i' -> "i" to 1
                    'o' -> "o" to 1
                    'u' -> "u" to 1
                    'y' -> if (pos > 0 && s[pos - 1] !in "aeiou") "i" to 1 else null
                    else -> null
                }
            }
        }
        fun matchCons(pos: Int): Pair<String, Int>? {
            if (pos >= s.length) return null
            if (pos + 3 <= s.length && s.substring(pos, pos + 3) == "chh") return "chh" to 3
            val two = if (pos + 2 <= s.length) s.substring(pos, pos + 2) else ""
            if (two in setOf("kh", "gh", "ch", "jh", "th", "dh", "ph", "bh", "sh", "ng", "ny")) return two to 2
            val c = s[pos]
            if (c !in 'a'..'z' || c in "aeiou") return null
            // c before e/i -> s, otherwise k
            if (c == 'c' && pos + 1 < s.length && s[pos + 1] in "ei") return "s" to 1
            return c.toString() to 1
        }

        while (i < s.length) {
            val v = matchVowel(i)
            if (v != null) {
                sb.append(indVowel(v.first))
                i += v.second
                continue
            }
            val c = matchCons(i)
            if (c != null) {
                // Soften nasal n before consonant into anusvara in HI/OR/TE/KN
                val nextPos = i + c.second
                val nextV = matchVowel(nextPos)
                if (c.first == "n" && nextV == null && !sc.isTamil && nextPos < s.length && sb.isNotEmpty()) {
                    sb.append(sc.anusvara)
                    i = nextPos
                    continue
                }
                sb.append(cons(c.first))
                if (nextV != null) {
                    // Word-final silent English 'e' after consonant in multi-syllable words ("Whitefield" already has d, "Pune" -> keep e!)
                    sb.append(matra(nextV.first))
                    i = nextPos + nextV.second
                } else if (nextPos < s.length) {
                    // Consonant cluster -> virama
                    sb.append(virama)
                    i = nextPos
                } else {
                    // Word-final consonant
                    if (sc.finalVirama) sb.append(virama)
                    i = nextPos
                }
                continue
            }
            i++
        }
        return sb.toString()
    }
}
