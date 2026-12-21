package com.acxelinlabs.hisaabsaathi.core

/**
 * A spoken correction of a line already saved: "change the 30 rupee tea to 300", "it was 500 not 50", "milk sale was wrong".
 * [oldPaise] finds the line, [newPaise] is what it should be; either may be missing (the app then asks). [words] are the other
 * words said, used to find the line by item, person or kind of money. [dayOffset] is a day said ("yesterday" = -1).
 */
data class AmendRequest(val oldPaise: Long?, val newPaise: Long?, val words: List<String>, val dayOffset: Int?)

/** Finding, describing and changing a saved line from speech. Pure functions; the app speaks, listens and saves. */
object Amend {
    /** Corrections reach back this many days, today included. */
    const val DAYS = 7

    private val marker = Phrases(
        "change|changed|correct|correction|wrong|mistake|mistaken|update|edit|fix|instead|actually|badlo|badal|galat|galti|sudhar",
        "बदल|सुधार|गलत|गलती|जगह|दरअसल|असल में",
        "ବଦଳ|ଭୁଲ|ସଂଶୋଧ|ବଦଳାଅ",
        "మార్చ|తప్పు|సరిదిద్ద|బదులు",
        "ಬದಲ|ತಪ್ಪು|ಸರಿಪಡ|ಬದಲು",
        "மாற்ற|மாத்த|தவறு|திருத்|பதிலாக",
    )
    private val negator = setOf("not", "नहीं", "नही", "ନୁହେଁ", "ନୁହଁ", "కాదు", "ಅಲ್ಲ", "இல்லை").map(Text::normalize).toSet()
    private val entryWord = Phrases(
        "entry|entries|record|line|item|sale|expense|income|loan|advance|wage|wages|work",
        "एंट्री|रकम|खर्च|कमाई|बिक्री|उधार|मजदूरी|काम",
        "ଏଣ୍ଟ୍ରି|ଖର୍ଚ୍ଚ|ରୋଜଗାର|ବିକ୍ରି|ଋଣ|ମଜୁରୀ|କାମ",
        "ఎంట్రీ|ఖర్చు|ఆదాయం|అమ్మకం|అప్పు|కూలి|పని",
        "ನಮೂದು|ಖರ್ಚು|ಆದಾಯ|ಮಾರಾಟ|ಸಾಲ|ಕೂಲಿ|ಕೆಲಸ",
        "பதிவு|செலவு|வருமானம்|விற்பனை|கடன்|கூலி|வேலை",
    )
    private val question = Phrases("कैसे|kaise|how do|how can|how to|କିପରି|ఎలా|ಹೇಗೆ|எப்படி")
    private val stop = setOf(
        "the", "a", "an", "of", "to", "it", "my", "is", "was", "that", "this", "one", "rs", "rupees", "rupee", "make", "set", "in", "for", "from", "and", "i", "me",
        "रुपये", "रुपए", "रुपया", "को", "का", "की", "के", "था", "थी", "है", "कर", "दो", "में", "से", "वह", "यह",
    ).map(Text::normalize).toSet()

    /** The correction in [text], or null when it is something else (a new entry, a question). Needs a change word and an amount or a named entry. */
    fun detect(text: String, today: java.time.LocalDate = java.time.LocalDate.now()): AmendRequest? {
        val tokens = Text.tokens(text)
        if (tokens.isEmpty() || tokens.size > 24) return null
        val j = " " + tokens.joinToString(" ") + " "
        if (question.hit(j) || !marker.hit(j)) return null
        val expanded = NumberWords.expand(tokens)
        val nums = NumberWords.parse(expanded).filterIsInstance<NumberWords.Num>().filter { it.value > 0 && it.value < 1e8 }
        if (nums.isEmpty() && !entryWord.hit(j)) return null
        var oldP: Long? = null
        var newP: Long? = null
        when {
            nums.size >= 2 -> {
                val first = Money.rupeesToPaise(nums.first().value)
                val last = Money.rupeesToPaise(nums.last().value)
                // "it was 500 not 50": a "not" between the two amounts puts the right one first.
                val neg = expanded.indices.firstOrNull { expanded[it] in negator }
                if (neg != null && neg > nums.first().start && neg < nums.last().start) { newP = first; oldP = last } else { oldP = first; newP = last }
            }
            nums.size == 1 -> newP = Money.rupeesToPaise(nums.single().value)
        }
        val numberIdx = nums.flatMap { it.start until it.end }.toSet()
        val dayOffset = FollowUp.pastOffsetIn(text.replace(Regex("['’]s\\b"), ""), today)
        val words = expanded.filterIndexed { i, w -> i !in numberIdx && w !in stop && w !in negator && w.length >= 2 && !w.all(Char::isDigit) && !marker.hit(" $w ") }
        return AmendRequest(oldP, newP, words, dayOffset)
    }

    sealed interface Match {
        data class Found(val entry: Entry) : Match
        data class Choose(val entries: List<Entry>) : Match
        data object None : Match
    }

    private fun typeOfWord(w: String): EntryType? = when (w) {
        "expense", "spent", "खर्च", "ଖର୍ଚ୍ଚ", "ఖర్చు", "ಖರ್ಚು", "செலவு" -> EntryType.EXPENSE
        "advance", "एडवांस", "ଆଡଭାନ୍ସ", "అడ్వాన్స్", "ಅಡ್ವಾನ್ಸ್", "அட்வான்ஸ்" -> EntryType.ADVANCE
        "sale", "sold", "बिक्री", "ବିକ୍ରି", "అమ్మకం", "ಮಾರಾಟ", "விற்பனை" -> EntryType.SALE
        "loan", "udhar", "उधार", "ଋଣ", "అప్పు", "ಸಾಲ", "கடன்" -> EntryType.LOAN_TAKEN
        "work", "wage", "wages", "income", "earned", "कमाई", "मजदूरी", "కూలి", "ಕೂಲಿ", "கூலி", "ମଜୁରୀ" -> EntryType.WORK
        else -> null
    }

    /** The saved line the worker means, from the last [DAYS] days: by the old amount, item, person, kind of money and day said; "it" alone means the newest. */
    fun find(all: List<Entry>, req: AmendRequest, today: Long): Match {
        val pool = FinanceSummary.displayEntries(all)
            .filter { it.epochDay in (today - DAYS + 1)..today && it.amountPaise > 0 && it.id > 0 }
            .sortedWith(compareByDescending<Entry> { it.epochDay }.thenByDescending { it.createdAtMs })
        if (pool.isEmpty()) return Match.None
        val words = req.words.map(Text::normalize)
        if (req.oldPaise == null && words.isEmpty() && req.dayOffset == null) return Match.Found(pool.first())
        val scored = pool.map { e ->
            val d = Detail.decode(e.detail)
            var score = 0
            if (req.oldPaise != null && e.amountPaise == req.oldPaise) score += 10
            req.dayOffset?.let { score += if (e.epochDay == today + it) 3 else -3 }
            val labels = (d.item + " " + d.work).trim().split(' ').map(Text::normalize).filter { it.length >= 2 }
            if (words.any { w -> labels.any { it == w || (w.length >= 4 && (it.startsWith(w) || w.startsWith(it))) } }) score += 4
            if (d.contractor.isNotBlank() && words.any { Contractors.matches(it, d.contractor) }) score += 4
            val wanted = words.mapNotNull { typeOfWord(it) }.toSet()
            if (wanted.isNotEmpty() && (e.type in wanted || (EntryType.LOAN_TAKEN in wanted && e.type == EntryType.LOAN_GIVEN) || (EntryType.WORK in wanted && e.type == EntryType.PAYMENT))) score += 2
            e to score
        }
        // A said old amount must match; without one, some word or day must.
        val minScore = if (req.oldPaise != null) 10 else 2
        val top = scored.maxOf { it.second }
        if (top < minScore) return Match.None
        val best = scored.filter { it.second == top }.map { it.first }
        return if (best.size == 1) Match.Found(best.single()) else Match.Choose(best.take(3))
    }

    /** Short label of a line for the read-back: kind, amount, item or person. */
    fun summary(e: Entry, s: Strings): String {
        val d = Detail.decode(e.detail)
        val label = d.item.ifBlank { d.work }.takeIf { it.isNotBlank() }?.let(s::localizeItem)
        val who = d.contractor.takeIf { it.isNotBlank() }?.let(s::localizeName)
        return listOfNotNull(s.typeName(e.type), s.rupees(e.amountPaise), label, who).joinToString(" ")
    }

    /**
     * The saved lines to replace so [target] says [newPaise] / [newItem] / [newWho]. The wage received that was saved together with a
     * day's work follows it (the same money), so the totals stay right.
     */
    fun changes(all: List<Entry>, target: Entry, newPaise: Long?, newItem: String? = null, newWho: String? = null): List<Entry> {
        val td = Detail.decode(target.detail)
        var detail = td
        if (!newItem.isNullOrBlank()) detail = detail.copy(item = Detail.sanitizeItem(newItem))
        if (!newWho.isNullOrBlank()) detail = detail.copy(contractor = Contractors.sanitize(newWho))
        val amount = newPaise?.takeIf { it > 0 } ?: target.amountPaise
        if (detail.pay != null && amount < detail.gotPaise) detail = detail.copy(gotPaise = amount)
        val out = arrayListOf(target.copy(amountPaise = amount, detail = detail.encode()))
        if (target.type == EntryType.WORK && td.pay != null && amount != target.amountPaise) {
            val want = if (td.pay == PayState.FULL) target.amountPaise else td.gotPaise
            val pay = all.firstOrNull {
                it.type == EntryType.PAYMENT && it.id != target.id && it.epochDay == target.epochDay && it.amountPaise == want && want > 0 &&
                    Detail.decode(it.detail).contractor.trim().lowercase() == td.contractor.trim().lowercase()
            }
            if (pay != null) out += pay.copy(amountPaise = if (td.pay == PayState.FULL) amount else minOf(pay.amountPaise, amount))
        }
        return out
    }

    /** What the worker said after "what should it be?": an amount, or else a person or an item name. */
    data class Answer(val paise: Long?, val item: String?, val who: String?)

    fun answer(text: String): Answer? {
        val n = RuleBasedExtractor.numbersIn(text).firstOrNull { it > 0 }
        if (n != null) return Answer(Money.rupeesToPaise(n), null, null)
        if (Confirm.parse(text) != null) return null
        val who = Contractors.extract(text)
        if (who.isNotBlank()) return Answer(null, null, who)
        val words = Text.tokens(text).filter { it !in stop && it.length >= 2 }
        return if (words.isEmpty()) null else Answer(null, Detail.sanitizeItem(text), null)
    }
}
