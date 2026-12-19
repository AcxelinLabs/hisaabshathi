package com.acxelinlabs.hisaabsaathi.core

import java.time.LocalDate

/** What the app still needs to know about an entry. Each one is asked once by voice and never blocks. */
enum class Ask {
    /** Who paid a wage received. */
    PAYMENT_FROM,
    /** Who a loan was lent to. */
    LOAN_TO,
    /** Who a loan or udhar part was paid back to. */
    REPAY_TO,
    /** Was the day's wage paid in full, in part, or later? */
    WORK_PAID,
    /** How much of it was handed over (when only a part). */
    WORK_PART_AMOUNT,
    /** Who will pay the rest. */
    WORK_DUE_FROM,
    /** When the rest will be paid. */
    WORK_DUE_ON,
    /** Which part of the day the shift was (morning … overtime). */
    WORK_SLOT,
    /** From what time to what time. */
    WORK_TIMES,
    /** Which work this wage was received against. */
    PAYMENT_FOR,
    /** Was the money for the sale received (in hand or bank)? A sale not yet paid is not recorded. */
    SALE_RECEIVED,
    /** What was sold. */
    SALE_ITEM,
    /** On which date the sale was. */
    SALE_DATE,
    /** Who gave the advance. */
    ADVANCE_FROM,
    /** Who the loan or udhar is from. */
    LOAN_FROM,
    /** When it will be given back. */
    LOAN_RETURN,
    /** Daily, weekly or monthly, and in how many parts. */
    LOAN_PLAN,
}

/**
 * Decides which questions to ask for a spoken entry and turns each answer into a better entry.
 * Pure text in, entry out: speaking and listening live in the app.
 */
object FollowUp {
    /** Never ask more than this per entry: a tired worker should not be quizzed. */
    const val MAX_QUESTIONS = 4

    /** Words a farm worker uses for what they sell: produce, grain and materials. */
    private val produceWords = (
        "wheat rice paddy maize corn millet bajra jowar ragi pulses dal lentil mustard sugarcane cotton potato onion tomato vegetables fruits " +
            "milk eggs hay straw bricks sand wood timber scrap " +
            "गेहूं गेहूँ चावल धान मक्का बाजरा ज्वार दाल सरसों गन्ना कपास आलू प्याज टमाटर सब्जी सब्ज़ी फल दूध अंडे भूसा ईंट रेत लकड़ी कबाड़ " +
            "ଧାନ ଚାଉଳ ଗହମ ମକା ପନିପରିବା ଆଳୁ ପିଆଜ ଦୁଧ ଅଣ୍ଡା ଇଟା ବାଲି କାଠ " +
            "గోధుమ వరి బియ్యం మొక్కజొన్న ఆలుగడ్డ ఉల్లి టమాటా కూరగాయలు పాలు గుడ్లు ఇటుకలు ఇసుక కలప " +
            "ಗೋಧಿ ಭತ್ತ ಅಕ್ಕಿ ಜೋಳ ಆಲೂಗಡ್ಡೆ ಈರುಳ್ಳಿ ಟೊಮೆಟೊ ತರಕಾರಿ ಹಾಲು ಮೊಟ್ಟೆ ಇಟ್ಟಿಗೆ ಮರಳು ಮರ " +
            "கோதுமை நெல் அரிசி மக்காச்சோளம் உருளைக்கிழங்கு வெங்காயம் தக்காளி காய்கறி பால் முட்டை செங்கல் மணல் மரம்"
        ).split(' ').map { Text.normalize(it) }.toSet()

    private val sellWords = (
        "sold sell selling sale बेचा बेचे बेची बेचकर बिक्री becha bikri ବିକିଲି ବିକ୍ରି ବିକିଲେ అమ్మాను అమ్మకం అమ్మిన ಮಾರಿದೆ ಮಾರಾಟ ಮಾರಿದ விற்றேன் விற்பனை விற்ற"
        ).split(' ').map { Text.normalize(it) }.toSet()

    private val earnWords = (
        "earned earn earning कमाए कमाया कमाई ରୋଜଗାର ସମ୍ପାଦନ సంపాదించాను సంపాదన ಗಳಿಸಿದೆ சம்பாதித்தேன் சம்பாத்தியம்"
        ).split(' ').map { Text.normalize(it) }.toSet()

    /**
     * "sold wheat for 5000" / "गेहूं बेचा 5000" is a sale of produce. A spoken earning that says "earned … from
     * selling vegetables" stays plain earnings (it names the earning), as does anything with hours or pieces.
     */
    fun reclassifySale(d: DraftEntry, transcript: String): DraftEntry {
        if (d.type != EntryType.WORK || d.hours != null || d.pieces != null || d.amountPaise <= 0) return d
        val toks = Text.tokens(transcript).map { Text.normalize(it) }
        if (toks.none { it in sellWords } || toks.any { it in earnWords } || toks.none { it in produceWords }) return d
        val thing = toks.firstOrNull { it in produceWords }.orEmpty()
        val dec = Detail.decode(d.detail)
        val item = dec.item.ifBlank { Detail.sanitizeItem(thing).replaceFirstChar { it.uppercaseChar() } }
        return d.copy(type = EntryType.SALE, category = null, ratePaise = null, detail = dec.copy(item = item).encode())
    }

    /** The questions still open for [d], most useful first. The caller asks at most [MAX_QUESTIONS] and calls this again after each answer. */
    fun pending(d: DraftEntry): List<Ask> {
        if (d.amountPaise <= 0 && d.type != EntryType.WORK) return emptyList()
        val dec = Detail.decode(d.detail)
        val out = ArrayList<Ask>()
        when (d.type) {
            EntryType.WORK -> {
                // The money questions come first: was the wage paid, how much, who owes the rest and by when.
                if (d.amountPaise > 0) {
                    if (dec.pay == null) out += Ask.WORK_PAID
                    if (dec.pay == PayState.PART && dec.gotPaise <= 0) out += Ask.WORK_PART_AMOUNT
                    if (dec.pay == PayState.PART || dec.pay == PayState.LATER) {
                        if (dec.contractor.isBlank()) out += Ask.WORK_DUE_FROM
                        if (dec.payDay == null) out += Ask.WORK_DUE_ON
                    }
                }
                if (dec.slot == null && dec.from.isBlank() && dec.shift.isBlank()) out += Ask.WORK_SLOT
                if (dec.from.isBlank() || dec.to.isBlank()) out += Ask.WORK_TIMES
            }
            EntryType.PAYMENT -> {
                if (dec.contractor.isBlank()) out += Ask.PAYMENT_FROM
                if (dec.work.isBlank() && dec.item.isBlank()) out += Ask.PAYMENT_FOR
            }
            EntryType.LOAN_GIVEN -> if (dec.contractor.isBlank()) out += Ask.LOAN_TO
            EntryType.EXPENSE -> if (d.category == ExpenseCategory.LOAN && dec.contractor.isBlank()) out += Ask.REPAY_TO
            EntryType.SALE -> {
                if (dec.pay == null) out += Ask.SALE_RECEIVED
                // Money not received yet is kept as money to collect: who will pay and when.
                if (dec.pay == PayState.LATER) {
                    if (dec.contractor.isBlank()) out += Ask.WORK_DUE_FROM
                    if (dec.payDay == null) out += Ask.WORK_DUE_ON
                }
                if (dec.item.isBlank()) out += Ask.SALE_ITEM
                if (d.dayOffset == 0) out += Ask.SALE_DATE
            }
            EntryType.ADVANCE -> if (dec.contractor.isBlank() && !dec.loan) out += Ask.ADVANCE_FROM
            EntryType.LOAN_TAKEN -> {
                if (dec.contractor.isBlank()) out += Ask.LOAN_FROM
                if (dec.dueDay == null && dec.plan == null) out += Ask.LOAN_RETURN
                if (dec.plan == null) out += Ask.LOAN_PLAN
            }
            else -> {}
        }
        return out
    }

    /**
     * Folds the worker's spoken [heard] answer to [ask] into [d]. Returns [d] unchanged when the answer
     * says nothing usable (silence, "yes", noise) so the caller can simply carry on.
     */
    fun apply(d: DraftEntry, ask: Ask, heard: String, today: LocalDate = LocalDate.now()): DraftEntry {
        val text = heard.trim()
        if (text.isEmpty()) return d
        val dec = Detail.decode(d.detail)
        return when (ask) {
            Ask.WORK_PAID -> payIn(text, d.amountPaise)?.let { (state, got) ->
                d.copy(detail = dec.copy(pay = state, gotPaise = if (state == PayState.PART) got else 0L).encode())
            } ?: d
            Ask.WORK_PART_AMOUNT -> NumberWords.numbersIn(text).firstOrNull { it > 0 }?.let { Money.rupeesToPaise(it) }
                ?.takeIf { it in 1 until d.amountPaise }
                ?.let { d.copy(detail = dec.copy(gotPaise = it).encode()) } ?: d
            Ask.WORK_DUE_ON -> dueDayIn(text, today)?.let { d.copy(detail = dec.copy(payDay = it.toEpochDay()).encode()) } ?: d
            Ask.WORK_SLOT -> slotIn(text)?.let { d.copy(detail = dec.copy(slot = it).encode()) } ?: d
            Ask.WORK_TIMES -> timesIn(text, dec.slot)?.let { (f, t) ->
                d.copy(detail = dec.copy(from = f, to = t, slot = dec.slot ?: slotOfStart(f)).encode())
            } ?: d
            Ask.PAYMENT_FOR -> label(text)?.let { d.copy(detail = dec.copy(work = it).encode()) } ?: d
            Ask.SALE_RECEIVED -> Confirm.parse(text)?.let { d.copy(detail = dec.copy(pay = if (it) PayState.FULL else PayState.LATER).encode()) } ?: d
            Ask.SALE_ITEM -> label(text)?.let { d.copy(detail = dec.copy(item = it).encode()) } ?: d
            Ask.SALE_DATE -> pastOffsetIn(text, today)?.let { d.copy(dayOffset = it) } ?: d
            Ask.ADVANCE_FROM, Ask.LOAN_FROM, Ask.WORK_DUE_FROM, Ask.PAYMENT_FROM, Ask.LOAN_TO, Ask.REPAY_TO -> {
                val who = Contractors.extract(text).ifBlank { Contractors.sanitize(label(text).orEmpty()) }
                if (who.isBlank()) d else d.copy(detail = dec.copy(contractor = who).encode())
            }
            Ask.LOAN_RETURN -> futureDayIn(text, today)?.let {
                d.copy(detail = dec.copy(dueDay = it.toEpochDay()).encode())
            } ?: planIn(text)?.let { d.copy(detail = dec.copy(plan = it.first, installments = it.second).encode()) } ?: d
            Ask.LOAN_PLAN -> planIn(text)?.let { d.copy(detail = dec.copy(plan = it.first, installments = it.second).encode()) } ?: d
        }
    }

    /** A short label from free speech, or null when it is only a yes/no or has no letters. */
    private fun label(text: String): String? {
        if (Confirm.parse(text) != null) return null
        val s = Detail.sanitizeItem(text)
        return s.takeIf { s.any(Char::isLetter) }?.replaceFirstChar { it.uppercaseChar() }
    }

    private fun words(s: String): Set<String> = s.split(' ').filter { it.isNotEmpty() }.map { Text.normalize(it) }.toSet()

    private val todayWords = words("today aaj आज ଆଜି ఈరోజు ಇಂದು இன்று")
    private val yesterdayWords = words("yesterday kal कल ଗତକାଲି କାଲି నిన్న ನಿನ್ನೆ நேற்று")
    private val dayBeforeWords = words("परसों parson ପରଶି నిన్నమొన్న ಮೊನ್ನೆ நேற்றுமுன்தினம்")
    private val tomorrowWords = words("tomorrow kal कल ଆସନ୍ତାକାଲି ଭୋର ରେପ రేపు ನಾಳೆ நாளை")
    private val dayAfterWords = words("परसों parson ପରଶି ఎల్లుండి ನಾಡಿದ್ದು நாளைமறுநாள்")
    private val dayUnits = words("day days din दिन ଦିନ రోజు రోజులు ದಿನ ದಿನಗಳು நாள் நாட்கள்")
    private val weekUnits = words("week weeks hafta hafte हफ्ता हफ्ते सप्ताह ସପ୍ତାହ వారం వారాలు ವಾರ ವಾರಗಳು வாரம் வாரங்கள்")
    private val monthUnits = words("month months mahina mahine महीना महीने ମାସ నెల నెలలు ತಿಂಗಳು ತಿಂಗಳ மாதம் மாதங்கள்")
    private val agoWords = words("ago pehle पहले ପୂର୍ବରୁ క్రితం ಹಿಂದೆ முன்")

    /**
     * Days back from [today] for a past date said by voice: "today", "yesterday", "day before", "3 days ago",
     * or an explicit date ("5 December"). Null when nothing usable was said. Never in the future.
     */
    fun pastOffsetIn(text: String, today: LocalDate): Int? {
        val toks = Text.tokens(text).map { Text.normalize(it) }
        if (toks.any { it in agoWords }) {
            val n = NumberWords.numbersIn(text).firstOrNull { it >= 1 && it <= 366 && it == Math.floor(it) }?.toInt()
            if (n != null) return -n
        }
        if (toks.any { it in dayBeforeWords }) return -2
        if (toks.any { it in yesterdayWords }) return -1
        if (toks.any { it in todayWords }) return 0
        return SpokenDate.extract(text, Text.tokens(text), today)?.dayOffset?.takeIf { it <= 0 }
    }

    /**
     * A date after [today] said by voice, for when a loan is given back: "tomorrow", "in 10 days", "after 2 weeks",
     * "next month", "5 January". Null when nothing usable was said. "कल" means tomorrow here, because a loan is
     * never returned in the past.
     */
    fun futureDayIn(text: String, today: LocalDate): LocalDate? {
        val toks = Text.tokens(text).map { Text.normalize(it) }
        val n = NumberWords.numbersIn(text).firstOrNull { it >= 1 && it <= 1200 && it == Math.floor(it) }?.toInt()
        val units = when {
            toks.any { it in monthUnits } -> "m"
            toks.any { it in weekUnits } -> "w"
            toks.any { it in dayUnits } -> "d"
            else -> ""
        }
        if (units.isNotEmpty()) {
            val k = (n ?: 1).toLong()
            return when (units) { "m" -> today.plusMonths(k); "w" -> today.plusWeeks(k); else -> today.plusDays(k) }
        }
        if (toks.any { it in dayAfterWords }) return today.plusDays(2)
        if (toks.any { it in tomorrowWords }) return today.plusDays(1)
        // An explicit day and month: SpokenDate only looks back, so ask it from a year ahead and take the first occurrence after today.
        val ahead = today.plusYears(1)
        val back = SpokenDate.extract(text, Text.tokens(text), ahead)?.dayOffset ?: return null
        val d = ahead.plusDays(back.toLong())
        return listOf(d.minusYears(1), d).firstOrNull { it.isAfter(today) }
    }

    private val laterWords = words(
        "later baad bad due pending unpaid not no nahi nahin nahi nhi बाद बाकी बकाया नहीं नही नहि ନାହିଁ ବାକି ବକେୟା ପରେ ଅବଶିଷ୍ଟ " +
            "లేదు రాలేదు బాకీ తర్వాత ఇంకా ಇಲ್ಲ ಬಾಕಿ ನಂತರ ಇನ್ನೂ இல்லை பாக்கி பிறகு இன்னும் வரவில்லை கிடைக்கவில்லை",
    )
    private val partWords = words(
        "part partial partly some half little kuch kuchh thoda aadha adha कुछ थोड़ा थोड़े आधा आधे अधूरा ଅଂଶ କିଛି ଅଧା ଟିକିଏ " +
            "కొంత కొద్దిగా సగం ಸ್ವಲ್ಪ ಸ್ವಲ್ಪವೇ ಅರ್ಧ கொஞ்சம் பாதி சிறிது",
    )
    /** "All", "full", "whole": the whole wage. With a no it means only part ("not all"). */
    private val fullWords = words(
        "full all whole complete poora pura sara sab sabhi पूरा पूरे सारा सारे सब सभी ସବୁ ସମସ୍ତ ପୂରା మొత్తం పూర్తి అంతా ಪೂರ್ಣ ಎಲ್ಲಾ முழு எல்லாம்",
    )
    /** "Got it", "received": money in hand. With a no it means none yet ("did not get"). */
    private val gotWords = words(
        "received got paid mila mile mil milgaya cash मिला मिले मिल मिली मिलगया नकद ମିଳିଲା ମିଳିଗଲା ପାଇଲି వచ్చాయి వచ్చింది అందాయి ಸಿಕ್ಕಿತು ಸಿಕ್ಕಿದೆ ಬಂತು கிடைத்தது வந்தது",
    )

    /**
     * What the worker said about being paid for a day's work worth [totalPaise]: all of it, part of it (and how much, when
     * a number was said), or later. A number below the wage means part, "all", "full" or "mila" means full, "later",
     * "no" or "baaki" means later. "Not all" (full and no) is part. Null when nothing usable was said.
     */
    fun payIn(text: String, totalPaise: Long): Pair<PayState, Long>? {
        val toks = Text.tokens(text).map { Text.normalize(it) }
        val said = NumberWords.numbersIn(text).firstOrNull { it > 0 }?.let { Money.rupeesToPaise(it) }
        if (said != null && said >= totalPaise) return PayState.FULL to 0L
        if (said != null) return PayState.PART to said
        val later = toks.any { it in laterWords }
        val full = toks.any { it in fullWords }
        val got = toks.any { it in gotWords }
        if (toks.any { it in partWords } || (later && full)) return PayState.PART to 0L
        if (later) return PayState.LATER to 0L
        if (full || got) return PayState.FULL to 0L
        return Confirm.parse(text)?.let { if (it) PayState.FULL to 0L else PayState.LATER to 0L }
    }

    /** The day the rest of a wage will be paid: "today", "tomorrow", "in 3 days", "next week", "5 January". Null when nothing usable was said. */
    fun dueDayIn(text: String, today: LocalDate): LocalDate? {
        val toks = Text.tokens(text).map { Text.normalize(it) }
        if (toks.any { it in todayWords } && toks.none { it in tomorrowWords || it in dayAfterWords }) return today
        return futureDayIn(text, today)
    }

    /**
     * What gets saved for a spoken earning once it has been asked about: the work, plus the wage received now (all of it,
     * or the part that was handed over), written as a wage payment on the same day for the same contractor. Work still
     * unpaid with no date said is expected the next day. Nothing else changes.
     */
    fun expand(d: DraftEntry, today: LocalDate = LocalDate.now()): List<DraftEntry> {
        // A sale whose money has not come is saved as money to collect (not income, not cash) and expected the next day unless a date was said.
        if (d.type == EntryType.SALE) {
            val sd = Detail.decode(d.detail)
            if (sd.pay != PayState.LATER || sd.payDay != null) return listOf(d)
            val day = today.plusDays(d.dayOffset.toLong())
            return listOf(d.copy(detail = sd.copy(payDay = day.plusDays(1).toEpochDay()).encode()))
        }
        if (d.type != EntryType.WORK || d.amountPaise <= 0) return listOf(d)
        val dec = Detail.decode(d.detail)
        val state = dec.pay ?: return listOf(d)
        val day = today.plusDays(d.dayOffset.toLong())
        val work = if (state == PayState.FULL || dec.payDay != null) d
            else d.copy(detail = dec.copy(payDay = day.plusDays(1).toEpochDay()).encode())
        val got = when (state) {
            PayState.FULL -> d.amountPaise
            PayState.PART -> dec.gotPaise.coerceAtMost(d.amountPaise)
            PayState.LATER -> 0L
        }
        if (got <= 0L) return listOf(work.let { if (state == PayState.PART) it.copy(detail = Detail.decode(it.detail).copy(pay = PayState.LATER).encode()) else it })
        val label = dec.work.ifBlank { dec.item }
        // A part payment carries pay=PART so an unnamed one stays with the unnamed unpaid work it belongs to.
        val payDetail = Detail(contractor = dec.contractor, work = label, pay = if (state == PayState.PART) PayState.PART else null).encode()
        val payment = DraftEntry(type = EntryType.PAYMENT, amountPaise = got, dayOffset = d.dayOffset, detail = payDetail)
        return listOf(work, payment)
    }

    private val slotWords: Map<WorkSlot, String> = mapOf(
        WorkSlot.MORNING to "morning subah subha सुबह सवेरे सवेरा ସକାଳ ఉదయం ಬೆಳಿಗ್ಗೆ ಬೆಳಗ್ಗೆ காலை",
        WorkSlot.AFTERNOON to "afternoon dopahar दोपहर दुपहर ମଧ୍ୟାହ୍ନ ଅପରାହ୍ନ ଦିନ మధ్యాహ్నం ಮಧ್ಯಾಹ್ನ மதியம்",
        WorkSlot.EVENING to "evening shaam sham शाम ସନ୍ଧ୍ୟା ସଂଧ୍ୟା సాయంత్రం ಸಂಜೆ மாலை",
        WorkSlot.NIGHT to "night raat रात ରାତି రాత్రి ರಾತ್ರಿ இரவு",
        WorkSlot.OVERTIME to "overtime ओवरटाइम ओवर ଓଭରଟାଇମ ଓଭରଟାଇମ୍ ఓవర్‌టైమ్ ఓవర్టైమ్ ಓವರ್‌ಟೈಮ್ ಓವರ್ಟೈಮ್ ஓவர்டைம்",
    ).mapValues { it.value }

    private val slotKeys: List<Pair<WorkSlot, Set<String>>> by lazy {
        slotWords.map { (k, v) -> k to v.split(' ').map { Text.normalize(it) }.toSet() }
    }

    /** Overtime wins over a plain time of day ("evening overtime"). */
    fun slotIn(text: String): WorkSlot? {
        val toks = Text.tokens(text).map { Text.normalize(it) }.toSet()
        val joined = Text.normalize(text).replace(" ", "")
        if ("overtime" in joined) return WorkSlot.OVERTIME
        return slotKeys.firstOrNull { (_, words) -> words.any { it in toks } }?.first
    }

    private fun slotOfStart(from: String): WorkSlot {
        val h = from.substringBefore(':').toIntOrNull() ?: return WorkSlot.MORNING
        return when (h) { in 4..11 -> WorkSlot.MORNING; in 12..15 -> WorkSlot.AFTERNOON; in 16..19 -> WorkSlot.EVENING; else -> WorkSlot.NIGHT }
    }

    private val clockRe = Regex("(\\d{1,2})[:.](\\d{2})")

    /**
     * "6 to 2", "6:30 से 2:30", "5 pm to 10 pm" -> ("06:00", "14:00"). With only whole hours the end time is the
     * next time that clock face shows after the start; the slot decides whether a small start hour is pm.
     */
    fun timesIn(text: String, slot: WorkSlot? = null): Pair<String, String>? {
        val raw = clockRe.findAll(text).map { it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt() }.toList()
        val mins = if (raw.size >= 2) raw else {
            val nums = NumberWords.numbersIn(text).filter { it >= 0 && it <= 24 && it == Math.floor(it) }.map { it.toInt() * 60 }
            if (nums.size >= 2) nums else return null
        }
        var a = mins[0]; var b = mins[1]
        val pm = Regex("\\b(pm|p\\.m)\\b", RegexOption.IGNORE_CASE).containsMatchIn(text) || slot in setOf(WorkSlot.AFTERNOON, WorkSlot.EVENING, WorkSlot.NIGHT)
        if (a < 12 * 60 && pm && a >= 1 * 60 && !(slot == WorkSlot.NIGHT && a < 4 * 60)) a += 12 * 60
        if (a >= 24 * 60 || b > 24 * 60) return null
        if (b <= a) { if (b + 12 * 60 > a && b < 12 * 60) b += 12 * 60 }
        fun f(m: Int) = "%02d:%02d".format((m / 60) % 24, m % 60)
        return f(a) to f(b)
    }

    private val planWords: List<Pair<RepayPlan, Set<String>>> by lazy {
        listOf(
            RepayPlan.DAILY to "daily everyday roz rozana रोज रोज़ रोजाना हर दिन ପ୍ରତିଦିନ ରୋଜ ప్రతిరోజు రోజూ ಪ್ರತಿದಿನ ಪ್ರತಿ ದಿನ தினமும் தினசரி",
            RepayPlan.WEEKLY to "weekly hafta haftawar हफ्ता हफ्ते साप्ताहिक हर हफ्ते ପ୍ରତି ସପ୍ତାହ ସପ୍ତାହ ప్రతివారం వారం ಪ್ರತಿವಾರ ವಾರ ವಾರಕ್ಕೆ வாராந்திர வாரம் வாரந்தோறும்",
            RepayPlan.MONTHLY to "monthly month mahina mahine महीना महीने मासिक हर महीने ପ୍ରତି ମାସ ମାସିକ ମାସ ప్రతినెల నెల నెలకు ಪ್ರತಿ ತಿಂಗಳು ತಿಂಗಳು மாதம் மாதாந்திர மாதந்தோறும",
        ).map { (k, v) -> k to v.split(' ').map { Text.normalize(it) }.toSet() }
    }

    /** "weekly in 4 parts" -> (WEEKLY, 4). No count said means one part per period is not guessed: it returns 0 parts for the caller to ask. */
    fun planIn(text: String): Pair<RepayPlan, Int>? {
        val toks = Text.tokens(text).map { Text.normalize(it) }.toSet()
        val plan = planWords.firstOrNull { (_, w) -> w.any { it in toks } }?.first ?: return null
        val n = NumberWords.numbersIn(text).firstOrNull { it >= 1 && it <= 1200 && it == Math.floor(it) }?.toInt() ?: 0
        return plan to n
    }
}
