package com.acxelin.hisaabsaathi.core

/** Picks the amount out of the text recognised on a photographed bill, slip, salary slip, or shared UPI screenshot. */
object ReceiptReader {
    private val totalWords = setOf("total", "amount", "net", "payable", "कुल", "जोड़", "योग", "राशि", "टोटल", "ମୋଟ").map(Text::normalize).toSet()
    private val advanceWords = setOf("advance", "एडवांस", "अग्रिम", "खर्ची", "ଆଡଭାନ୍ସ", "ଅଗ୍ରୀମ").map(Text::normalize).toSet()
    /** On a salary slip the amount paid is the net, not the gross. */
    private val netWords = setOf("net pay", "net salary", "net amount", "take home", "in hand", "नेट", "हाथ में", "शुद्ध").map(Text::normalize).toSet()
    private val receivedPhrases = listOf(
        "received from", "paid to you", "sent you", "money received", "payment received",
        "you received", "credited", "प्राप्त", "जमा",
    )
    private val paidPhrases = listOf(
        "paid to", "sent to", "payment to", "you paid", "debited", "भुगतान",
    )
    private val rupeeAmount = Regex("""(?:₹|rs\.?|inr)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val amount = Regex("\\d{1,7}(\\.\\d{1,2})?")
    private val partyCue = Regex("""(?:paid\s+to|sent\s+to|payment\s+to|received\s+from|from)\s*:?\s*(.*)""", RegexOption.IGNORE_CASE)
    private val noiseParty = setOf(
        "you", "me", "completed", "successful", "payment successful", "transaction successful", "banking name",
        "upi", "phonepe", "google pay", "gpay", "paytm", "bhim", "verified", "paid", "received",
    )

    /** Null when no plausible amount was found. The result always needs the worker's confirmation. */
    fun read(ocrText: String): DraftEntry? = read(ocrText, null)

    /**
     * With [kind] (what the worker said the photo is) the line's type follows it; without, an
     * advance slip is told from a bill by its words.
     */
    fun read(ocrText: String, kind: PhotoKind?): DraftEntry? {
        val lines = ocrText.lines().map { Text.normalize(it).replace(Regex("(?<=\\d),(?=\\d)"), "") }
        fun numbers(line: String) = amount.findAll(line).map { it.value.toDouble() }.filter { it in 1.0..500_000.0 }.toList()

        val rupeeVal = rupeeAmount.findAll(ocrText)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .filter { it in 1.0..500_000.0 }
            .maxOrNull()
        val net = if (kind == PhotoKind.SALARY) lines.filter { l -> netWords.any { it in l } }.flatMap(::numbers).maxOrNull() else null
        val fromTotalLine = net ?: lines.filter { l -> totalWords.any { it in l } }.flatMap(::numbers).maxOrNull()
        // Otherwise the largest money-looking number (ignores long digit runs such as phone numbers / UTRs).
        val value = fromTotalLine ?: rupeeVal ?: lines.filterNot { Regex("\\d{8,}").containsMatchIn(it) }.flatMap(::numbers).maxOrNull()
            ?: return null
        val type = kind?.entryType ?: if (lines.any { l -> advanceWords.any { it in l } }) EntryType.ADVANCE else EntryType.EXPENSE
        return blank(type).copy(amountPaise = Money.rupeesToPaise(value))
    }

    /**
     * Reads a screenshot shared straight from PhonePe, GPay, Paytm, BHIM, or gallery:
     * detects received vs paid vs advance, prioritizes ₹/Rs amounts over UTR/phone digits,
     * extracts sender or payee name, and auto-categorizes expenses when the merchant/note matches.
     */
    fun readSharedUpi(ocrText: String): Pair<DraftEntry, PhotoKind> {
        val lower = ocrText.lowercase()
        val isAdvance = advanceWords.any { it in Text.normalize(ocrText) }
        val isReceived = !isAdvance && receivedPhrases.any { it in lower }
        val isPaid = !isAdvance && !isReceived && paidPhrases.any { it in lower }
        val kind = when {
            isAdvance -> PhotoKind.ADVANCE
            isReceived -> PhotoKind.SALARY
            else -> PhotoKind.BILL
        }
        val type = when {
            isAdvance -> EntryType.ADVANCE
            isReceived -> EntryType.PAYMENT
            isPaid -> EntryType.EXPENSE
            else -> EntryType.EXPENSE
        }
        val rupeeVal = rupeeAmount.findAll(ocrText)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .filter { it in 1.0..500_000.0 }
            .maxOrNull()
        val fallbackVal = read(ocrText, kind)?.amountPaise ?: 0L
        val amountPaise = rupeeVal?.let(Money::rupeesToPaise) ?: fallbackVal
        val party = extractParty(ocrText)
        val category = if (type == EntryType.EXPENSE) {
            RuleBasedExtractor.expenseCategoryIn("$party $ocrText") ?: ExpenseCategory.OTHER
        } else null
        val detail = when {
            party.isBlank() -> ""
            type == EntryType.EXPENSE -> Detail(item = party).encode()
            else -> Detail(contractor = party).encode()
        }
        return DraftEntry(
            type = type,
            amountPaise = amountPaise,
            category = category,
            detail = detail,
        ) to kind
    }

    private fun extractParty(ocrText: String): String {
        val rawLines = ocrText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        for ((idx, line) in rawLines.withIndex()) {
            val m = partyCue.find(line) ?: continue
            val inline = cleanParty(m.groupValues[1])
            if (inline.isNotEmpty()) return inline
            val next = rawLines.getOrNull(idx + 1)?.let(::cleanParty).orEmpty()
            if (next.isNotEmpty()) return next
        }
        return ""
    }

    private fun cleanParty(raw: String): String {
        val trimmed = raw.trim().trim(':', '-', '·', '.', ',')
        if (trimmed.length < 2 || '@' in trimmed) return ""
        if (trimmed.count(Char::isDigit) >= 5) return ""
        if (trimmed.lowercase() in noiseParty) return ""
        if (!trimmed.any(Char::isLetter)) return ""
        return Detail.sanitizeItem(trimmed).take(32)
    }

    /** A line of [type] with no amount yet: the worker types it when the photo cannot be read. */
    fun blank(type: EntryType) = DraftEntry(
        type = type,
        amountPaise = 0,
        category = if (type == EntryType.EXPENSE) ExpenseCategory.OTHER else null,
    )
}
