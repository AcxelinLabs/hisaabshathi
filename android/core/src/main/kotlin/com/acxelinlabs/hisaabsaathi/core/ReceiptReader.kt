package com.acxelinlabs.hisaabsaathi.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Picks the payable amount, merchant/party name, expense category, and receipt date out of text
 * recognised on a photographed or gallery-uploaded bill, advance slip, salary slip, or UPI screenshot.
 */
object ReceiptReader {
    /** Strongest final-total labels on Indian printed/handwritten bills (always beat subtotal & tax). */
    private val grandTotalWords = setOf(
        "grand total", "net payable", "net total", "total payable", "amount payable",
        "bill amount", "bill total", "final total", "final amount", "total amount",
        "to pay", "total due", "balance due", "pay amount", "paid amount", "amount paid",
        "कुल राशि", "कुल देय", "कुल रकम", "देय राशि", "मोट रकम", "ଗ୍ରାଣ୍ଡ ଟୋଟାଲ",
        "గ్రాండ్ టోటల్", "మొత్తం చెల్లించాలి", "ಗ್ರ್ಯಾಂಡ್ ಟೋಟಲ್", "மொத்த தொகை",
    ).map(Text::normalize).toSet()

    /** Standard total labels (used when no grand-total line is present, excluding subtotals/tax/qty). */
    private val totalWords = setOf(
        "total", "payable", "कुल", "जोड़", "योग", "राशि", "टोटल", "ମୋଟ",
        "మొత్తం", "టోటల్", "ಒಟ್ಟು", "ಟೋಟಲ್", "மொத்தம்", "டோட்டல்",
    ).map(Text::normalize).toSet()

    /** Lines that mention "total" or numbers but are NOT the final payable amount. */
    private val nonFinalTotalCues = setOf(
        "sub total", "subtotal", "sub-total", "total qty", "total quantity", "total items",
        "total pcs", "total units", "total tax", "total gst", "cgst", "sgst", "igst", "utgst",
        "total discount", "discount", "total savings", "you saved", "savings",
        "round off", "rounding", "change", "cash tendered", "tendered", "mrp total",
    )

    /** Secondary payment/amount cues if no total line was detected. */
    private val secondaryAmountWords = setOf(
        "amount", "net", "paid", "cash", "upi", "card", "subtotal", "sub total",
    ).map(Text::normalize).toSet()

    /** Lines holding IDs, contact info, tax codes, or metadata — never treat their digits as rupees. */
    private val metadataLineCues = setOf(
        "gstin", "gst no", "gst#", "fssai", "cin ", "pan ", "phone", "ph:", "mob", "mobile",
        "tel:", "helpline", "toll free", "customer care", "pin ", "pincode", "pin:",
        "invoice no", "inv no", "bill no", "receipt no", "order id", "order no",
        "utr", "txn id", "transaction id", "ref no", "reference", "upi ref", "rrn",
        "hsn", "sac", "batch", "mfg", "exp ", "card no", "a/c", "account no", "ifsc",
    )

    private val advanceWords = setOf(
        "advance", "एडवांस", "अग्रिम", "खर्ची", "ଆଡଭାନ୍ସ", "ଅଗ୍ରୀମ",
        "అడ్వాన్స్", "ಅಡ್ವಾನ್ಸ್", "அட்வான்ஸ்",
    ).map(Text::normalize).toSet()

    /** On a salary slip the amount paid is the net, not the gross. */
    private val netWords = setOf(
        "net pay", "net salary", "net payable", "net amount", "take home", "in hand",
        "नेट", "हाथ में", "शुद्ध", "నెట్", "ನೆಟ್", "நெட்",
    ).map(Text::normalize).toSet()

    private val receivedPhrases = listOf(
        "received from", "paid to you", "sent you", "money received", "payment received",
        "you received", "credited", "प्राप्त", "जमा",
    )
    private val paidPhrases = listOf(
        "paid to", "sent to", "payment to", "you paid", "debited", "भुगतान",
    )
    private val upiCues = listOf(
        "phonepe", "google pay", "gpay", "paytm", "bhim", "upi transaction", "upi id",
        "utr", "paid to", "received from", "sent to", "payment successful", "transaction successful",
        "debited from", "credited to", "powered by upi",
    )

    private val rupeeAmount = Regex(
        """(?:₹|\$|rs\.?|inr|रु\.?|रुपये|రూ\.?|ರೂ\.?|ரூ\.?|ଟଙ୍କା)\s*([\d][\d,\s]{0,10}(?:\.\d{1,2})?)""",
        RegexOption.IGNORE_CASE,
    )
    private val decimalAmount = Regex("""\b(\d{1,6}\.\d{2})\b""")
    private val plainAmount = Regex("""\b(\d{1,6}(?:\.\d{1,2})?)\b""")

    private val dateNumeric = Regex("""\b(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{2,4})\b""")
    private val dateIso = Regex("""\b(20\d{2})[/.\-](\d{1,2})[/.\-](\d{1,2})\b""")
    private val dateNamed = Regex(
        """\b(\d{1,2})\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*[\s,]+(\d{2,4})\b""",
        RegexOption.IGNORE_CASE,
    )
    private val dateMonthFirst = Regex(
        """\b(jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\s+(\d{1,2})[\s,]+(\d{2,4})\b""",
        RegexOption.IGNORE_CASE,
    )
    private val timePattern = Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\s*(?:am|pm)?\b""", RegexOption.IGNORE_CASE)
    private val percentPattern = Regex("""\b\d+(?:\.\d+)?\s*%""")
    private val qtyTimesRate = Regex("""\b\d+\s*[x×*]\s*\d+(?:\.\d{1,2})?\b""", RegexOption.IGNORE_CASE)

    private val partyCue = Regex("""(?:paid\s+to|sent\s+to|payment\s+to|received\s+from|from)\s*:?\s*(.*)""", RegexOption.IGNORE_CASE)
    private val noiseParty = setOf(
        "you", "me", "completed", "successful", "payment successful", "transaction successful", "banking name",
        "upi", "phonepe", "google pay", "gpay", "paytm", "bhim", "verified", "paid", "received",
    )
    private val noiseMerchantHeaders = setOf(
        "tax invoice", "retail invoice", "invoice", "cash memo", "cash bill", "bill", "receipt",
        "estimate", "quotation", "welcome", "thank you", "thanks", "original", "duplicate",
        "customer copy", "merchant copy", "gst invoice", "bill of supply", "pay slip", "payslip",
        "salary slip", "wage slip", "payment receipt", "transaction receipt",
    )

    /** Extra merchant/bill keywords beyond speech vocabulary for better auto-categorization on receipts. */
    private val receiptCategoryHints: List<Pair<ExpenseCategory, List<String>>> = listOf(
        ExpenseCategory.HEALTH to listOf(
            "pharmacy", "pharmac", "chemist", "medical", "apollo", "medplus", "1mg", "pharmeasy",
            "diagnostics", "pathology", "lab", "clinic", "hospital", "nursing home", "dental", "optical",
        ),
        ExpenseCategory.FOOD to listOf(
            "supermarket", "super market", "hypermarket", "dmart", "d-mart", "reliance fresh", "reliance smart",
            "costco", "walmart", "wholesale", "kroger", "aldi", "trader joe", "whole foods",
            "more ", "spencer", "kirana", "provisions", "provision", "grocery", "groceries", "bazaar", "mart",
            "bakery", "sweets", "restaurant", "hotel", "cafe", "coffee", "tiffin", "mess", "canteen", "dhaba",
            "biryani", "dairy", "fruits", "vegetables", "swiggy", "zomato", "blinkit", "zepto", "bigbasket",
        ),
        ExpenseCategory.TRAVEL to listOf(
            "petrol", "diesel", "fuel", "indian oil", "iocl", "bharat petroleum", "bpcl", "hpcl", "hindustan petroleum",
            "filling station", "service station", "travels", "irctc", "railway", "metro", "apsrtc", "tsrtc", "ksrtc",
            "bmtc", "tnstc", "osrtc", "uber", "ola", "rapido", "toll", "parking", "fastag",
        ),
        ExpenseCategory.CLOTHES to listOf(
            "garments", "textiles", "silks", "sarees", "fashion", "apparels", "clothing", "cloth",
            "trends", "zudio", "max ", "pantaloons", "westside", "footwear", "bata", "relaxo", "shoes", "shopping",
        ),
        ExpenseCategory.PHONE to listOf(
            "airtel", "jio", "vodafone", "vi ", "bsnl", "recharge", "telecom", "mobile", "mobiles", "communications",
        ),
        ExpenseCategory.BILLS to listOf(
            "indane", "hp gas", "bharat gas", "lpg", "electricity", "power", "bescom", "tsspdcl", "tgnpdcl",
            "apsdpcl", "tangedco", "tpcodl", "mseb", "water board", "broadband", "fibernet", "act ", "hathway",
        ),
        ExpenseCategory.TOOLS to listOf(
            "hardware", "electricals", "electrical", "plumbing", "sanitary", "paints", "asian paints",
            "cement", "timber", "plywood", "steels", "tools", "tyre", "tyres", "auto works", "motors", "garage", "spares",
        ),
        ExpenseCategory.FAMILY to listOf(
            "school", "college", "academy", "tuition", "books", "stationery", "uniform", "salon", "barber",
        ),
    )

    /** True when the OCR text looks like a PhonePe / GPay / Paytm / BHIM UPI screenshot. */
    fun isUpiScreenshot(ocrText: String): Boolean {
        val lower = ocrText.lowercase()
        return upiCues.any { it in lower }
    }

    /** Null when no plausible amount was found. The result always needs the worker's confirmation. */
    fun read(ocrText: String): DraftEntry? = read(ocrText, null)

    /**
     * With [kind] (what the worker said the photo is) the line's type follows it; without, an
     * advance slip is told from a bill by its words. Extracts amount, receipt date ([dayOffset]),
     * merchant/party name, and expense category automatically.
     */
    fun read(ocrText: String, kind: PhotoKind?, today: LocalDate = LocalDate.now()): DraftEntry? {
        if (ocrText.isBlank()) return null
        val rawLines = ocrText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val cleanedLines = rawLines.map(::cleanLineForAmounts)
        val normLines = rawLines.map { Text.normalize(it) }

        val value = extractAmount(rawLines, cleanedLines, normLines, kind) ?: return null
        val type = kind?.entryType ?: if (normLines.any { l -> advanceWords.any { it in l } }) EntryType.ADVANCE else EntryType.EXPENSE
        val dayOffset = extractDateOffset(ocrText, today)
        val upi = isUpiScreenshot(ocrText)
        val party = if (upi) extractParty(ocrText) else ""
        val merchant = party.ifEmpty { extractMerchant(rawLines) }

        val category = if (type == EntryType.EXPENSE) {
            detectCategory(merchant, ocrText)
        } else null

        val detail = when {
            merchant.isBlank() -> ""
            type == EntryType.EXPENSE -> Detail(item = merchant).encode()
            else -> Detail(contractor = merchant).encode()
        }
        return DraftEntry(
            type = type,
            amountPaise = Money.rupeesToPaise(value),
            category = category,
            dayOffset = dayOffset,
            detail = detail,
        )
    }

    /**
     * Reads a screenshot shared straight from PhonePe, GPay, Paytm, BHIM, or gallery:
     * detects received vs paid vs advance, prioritizes ₹/Rs amounts over UTR/phone digits,
     * extracts sender or payee name, date, and auto-categorizes expenses when the merchant/note matches.
     */
    fun readSharedUpi(ocrText: String, today: LocalDate = LocalDate.now()): Pair<DraftEntry, PhotoKind> {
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
        val rupeeVal = rupeeAmountsIn(ocrText).maxOrNull()
        val fallback = read(ocrText, kind, today)
        val amountPaise = rupeeVal?.let(Money::rupeesToPaise) ?: fallback?.amountPaise ?: 0L
        val party = extractParty(ocrText).ifEmpty {
            if (!isUpiScreenshot(ocrText)) extractMerchant(ocrText.lines().map { it.trim() }.filter { it.isNotEmpty() }) else ""
        }
        val category = if (type == EntryType.EXPENSE) detectCategory(party, ocrText) else null
        val detail = when {
            party.isBlank() -> ""
            type == EntryType.EXPENSE -> Detail(item = party).encode()
            else -> Detail(contractor = party).encode()
        }
        val dayOffset = extractDateOffset(ocrText, today)
        return DraftEntry(
            type = type,
            amountPaise = amountPaise,
            category = category,
            dayOffset = dayOffset,
            detail = detail,
        ) to kind
    }

    /** Cleans dates, times, percentages, and spaced commas/decimals from a line before parsing amounts. */
    private fun cleanLineForAmounts(raw: String): String {
        var s = raw
        // Fix OCR spaces inside Indian/standard grouped numbers: "4, 009" -> "4009", "450 . 50" -> "450.50"
        s = s.replace(Regex("""(?<=\d)\s*,\s*(?=\d{2,3}\b)"""), "")
        s = s.replace(Regex("""(?<=\d)\s*\.\s*(?=\d{2}\b)"""), ".")
        // Remove dates, times, percentages, and 8+ digit IDs/phones so they are never read as rupees.
        s = dateNumeric.replace(s, " ")
        s = dateIso.replace(s, " ")
        s = dateNamed.replace(s, " ")
        s = dateMonthFirst.replace(s, " ")
        s = timePattern.replace(s, " ")
        s = percentPattern.replace(s, " ")
        s = Regex("""\b\d{8,}\b""").replace(s, " ")
        return s
    }

    private fun isMetadataLine(rawLower: String): Boolean =
        metadataLineCues.any { it in rawLower } ||
            // Standalone 6-digit Indian PIN code next to address / city words
            (Regex("""\b[1-8]\d{5}\b""").containsMatchIn(rawLower) &&
                !rawLower.contains("₹") && !rawLower.contains("rs") &&
                !rawLower.contains("total") && !rawLower.contains("net") && !rawLower.contains("pay"))

    private fun numbersIn(cleanedLine: String, preferLast: Boolean = false): List<Double> {
        val noQty = qtyTimesRate.replace(cleanedLine, " ")
        val rupeeHits = rupeeAmountsIn(noQty)
        if (rupeeHits.isNotEmpty()) return rupeeHits
        val decHits = decimalAmount.findAll(noQty)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .filter { it in 1.0..500_000.0 }
            .toList()
        if (decHits.isNotEmpty()) return decHits
        val plain = plainAmount.findAll(noQty)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .filter { it in 1.0..500_000.0 }
            .toList()
        return if (preferLast && plain.size > 1) listOf(plain.last()) else plain
    }

    private fun rupeeAmountsIn(text: String): List<Double> =
        rupeeAmount.findAll(text)
            .mapNotNull { m ->
                m.groupValues[1].replace(",", "").replace(" ", "").toDoubleOrNull()
            }
            .filter { it in 1.0..500_000.0 }
            .toList()

    /** Picks the rightmost/final amount on line [idx], or from [idx + 1] when the label stands alone. */
    private fun amountAtOrAfter(idx: Int, rawLines: List<String>, cleanedLines: List<String>): Double? {
        val onSame = numbersIn(cleanedLines[idx], preferLast = true)
        if (onSame.isNotEmpty()) return onSame.last()
        val nextIdx = idx + 1
        if (nextIdx < cleanedLines.size && !isMetadataLine(rawLines[nextIdx].lowercase())) {
            val nextNorm = Text.normalize(rawLines[nextIdx])
            // Only borrow next line if it doesn't start a different labelled section (e.g., Tax / Discount)
            if (nonFinalTotalCues.none { it in rawLines[nextIdx].lowercase() } &&
                !nextNorm.contains("tax") && !nextNorm.contains("gst")
            ) {
                val onNext = numbersIn(cleanedLines[nextIdx], preferLast = true)
                if (onNext.size == 1) return onNext.single()
            }
        }
        return null
    }

    private fun extractAmount(
        rawLines: List<String>,
        cleanedLines: List<String>,
        normLines: List<String>,
        kind: PhotoKind?,
    ): Double? {
        // 1. Salary slips: Net Pay / Take Home beats Gross Pay.
        if (kind == PhotoKind.SALARY) {
            val netHits = normLines.indices
                .filter { i -> netWords.any { it in normLines[i] } }
                .mapNotNull { i -> amountAtOrAfter(i, rawLines, cleanedLines) }
            if (netHits.isNotEmpty()) return netHits.last()
        }

        // 2. Grand Total / Net Payable / Bill Amount / Final Amount (always wins over Sub Total & GST).
        val grandHits = normLines.indices
            .filter { i ->
                val low = rawLines[i].lowercase()
                !isMetadataLine(low) && nonFinalTotalCues.none { it in low } &&
                    grandTotalWords.any { it in normLines[i] }
            }
            .mapNotNull { i -> amountAtOrAfter(i, rawLines, cleanedLines) }
        if (grandHits.isNotEmpty()) return grandHits.last()

        // 3. Plain "Total" lines (excluding Sub Total, Total Qty, Total Tax, Discount, Change).
        val totalHits = normLines.indices
            .filter { i ->
                val low = rawLines[i].lowercase()
                !isMetadataLine(low) && nonFinalTotalCues.none { it in low } &&
                    totalWords.any { it in normLines[i] }
            }
            .mapNotNull { i -> amountAtOrAfter(i, rawLines, cleanedLines) }
        if (totalHits.isNotEmpty()) return totalHits.last()

        // 4. Secondary payable/amount/cash/UPI lines.
        val secondaryHits = normLines.indices
            .filter { i ->
                val low = rawLines[i].lowercase()
                !isMetadataLine(low) &&
                    !low.contains("tax") && !low.contains("gst") &&
                    !low.contains("discount") && !low.contains("change") && !low.contains("saved") &&
                    secondaryAmountWords.any { it in normLines[i] }
            }
            .mapNotNull { i -> amountAtOrAfter(i, rawLines, cleanedLines) }
        if (secondaryHits.isNotEmpty()) return secondaryHits.maxOrNull()

        // 5. Explicit ₹ / Rs. / INR amount anywhere on non-metadata lines.
        val rupeeHits = rawLines.indices
            .filter { i -> !isMetadataLine(rawLines[i].lowercase()) && !rawLines[i].lowercase().contains("saved") }
            .flatMap { i -> rupeeAmountsIn(cleanedLines[i]) }
        if (rupeeHits.isNotEmpty()) return rupeeHits.maxOrNull()

        // 6. Clean fallback: largest plausible money amount on non-metadata lines (preferring decimal amounts).
        val nonMetaLines = rawLines.indices.filter { i ->
            val low = rawLines[i].lowercase()
            !isMetadataLine(low) && !Regex("""\d{8,}""").containsMatchIn(rawLines[i])
        }
        val decimals = nonMetaLines.flatMap { i ->
            decimalAmount.findAll(cleanedLines[i]).mapNotNull { it.groupValues[1].toDoubleOrNull() }
                .filter { it in 1.0..500_000.0 }.toList()
        }
        if (decimals.isNotEmpty()) return decimals.maxOrNull()

        return nonMetaLines.flatMap { i -> numbersIn(cleanedLines[i]) }.maxOrNull()
    }

    /** Extracts a printed receipt date (within the past 365 days, not in the future) as a dayOffset from [today]. */
    internal fun extractDateOffset(ocrText: String, today: LocalDate = LocalDate.now()): Int {
        val candidates = ArrayList<LocalDate>()

        for (m in dateIso.findAll(ocrText)) {
            val y = m.groupValues[1].toIntOrNull() ?: continue
            val mo = m.groupValues[2].toIntOrNull() ?: continue
            val d = m.groupValues[3].toIntOrNull() ?: continue
            runCatching { LocalDate.of(y, mo, d) }.getOrNull()?.let { candidates += it }
        }
        for (m in dateNumeric.findAll(ocrText)) {
            val a = m.groupValues[1].toIntOrNull() ?: continue
            val b = m.groupValues[2].toIntOrNull() ?: continue
            val rawY = m.groupValues[3].toIntOrNull() ?: continue
            val y = if (rawY < 100) 2000 + rawY else rawY
            if (y !in 2020..2035) continue
            // Indian bills use dd/MM/yyyy; fall back to MM/dd/yyyy only when b > 12.
            val date = if (b in 1..12) runCatching { LocalDate.of(y, b, a) }.getOrNull()
            else if (a in 1..12) runCatching { LocalDate.of(y, a, b) }.getOrNull()
            else null
            date?.let { candidates += it }
        }
        for (m in dateNamed.findAll(ocrText)) {
            val d = m.groupValues[1].toIntOrNull() ?: continue
            val mo = monthNum(m.groupValues[2]) ?: continue
            val rawY = m.groupValues[3].toIntOrNull() ?: continue
            val y = if (rawY < 100) 2000 + rawY else rawY
            runCatching { LocalDate.of(y, mo, d) }.getOrNull()?.let { candidates += it }
        }
        for (m in dateMonthFirst.findAll(ocrText)) {
            val mo = monthNum(m.groupValues[1]) ?: continue
            val d = m.groupValues[2].toIntOrNull() ?: continue
            val rawY = m.groupValues[3].toIntOrNull() ?: continue
            val y = if (rawY < 100) 2000 + rawY else rawY
            runCatching { LocalDate.of(y, mo, d) }.getOrNull()?.let { candidates += it }
        }

        val valid = candidates.firstOrNull { d ->
            val diff = ChronoUnit.DAYS.between(today, d)
            diff in -365L..0L
        } ?: return 0
        return ChronoUnit.DAYS.between(today, valid).toInt()
    }

    private fun monthNum(abbr: String): Int? = when (abbr.lowercase(Locale.US).take(3)) {
        "jan" -> 1; "feb" -> 2; "mar" -> 3; "apr" -> 4; "may" -> 5; "jun" -> 6
        "jul" -> 7; "aug" -> 8; "sep" -> 9; "oct" -> 10; "nov" -> 11; "dec" -> 12
        else -> null
    }

    private fun detectCategory(merchant: String, ocrText: String): ExpenseCategory {
        val combined = "$merchant $ocrText".lowercase()
        for ((cat, hints) in receiptCategoryHints) {
            if (hints.any { it in combined }) return cat
        }
        // Only run broad spoken-word matching on the clean merchant/party name — never on raw receipt
        // boilerplate like "Bill No", "Customer Copy", "Remaining Balance", or "Net Payable".
        return if (merchant.isNotBlank()) RuleBasedExtractor.expenseCategoryIn(merchant) ?: ExpenseCategory.OTHER
        else ExpenseCategory.OTHER
    }

    /** Picks a clean shop / merchant / employer header from the top lines of a receipt or slip. */
    private fun extractMerchant(rawLines: List<String>): String {
        val skipMerchantWords = listOf(
            "total", "subtotal", "sub-total", "amount", "payable", "net pay", "gross", "deduction",
            "advance", "paid", "received", "balance", "cash", "upi", "change", "discount", "gst",
            "cgst", "sgst", "tax", "qty", "rate", "mrp", "price", "date", "time", "item", "description",
            "particular", "sl no", "sr no", "thank", "visit again", "rs.", "rs ", "inr", "₹",
            "self-checkout", "self checkout", "member",
            "कुल", "राशि", "टोटल", "एडवांस", "మొత్తం", "ಒಟ್ಟು", "மொத்தம்",
        )
        // If the whole OCR output is mostly symbol/mixed-script gibberish (e.g. a non-receipt
        // blurry photo), do not guess a random merchant name from the noise.
        val whole = rawLines.joinToString(" ")
        val nonSpace = whole.count { !it.isWhitespace() }.coerceAtLeast(1)
        val noiseChars = whole.count { it in setOf('&', '£', '<', '>', '{', '}', '[', ']', '~', '^', '\\', '|', '!', '?', '(', ')') }
        if (noiseChars.toDouble() / nonSpace > 0.08) return ""

        for (line in rawLines.take(5)) {
            val trimmed = line.trim().trim('*', '-', '=', '_', ':', '·', '.', ',')
            if (trimmed.length < 3) continue
            if (!isPlausibleMerchant(trimmed)) continue
            val low = trimmed.lowercase()
            if (low in noiseMerchantHeaders) continue
            if (isMetadataLine(low)) continue
            if (skipMerchantWords.any { it in low }) continue
            // Skip lines ending with a price or containing digits like "Tea 20" / "Rice 150.00"
            if (trimmed.any(Char::isDigit)) continue
            if (trimmed.count(Char::isLetter) < 3) continue
            if ('@' in trimmed || "www." in low || "http" in low) continue
            // Skip lines that look like pure address lines ("Main Road, Sector 4")
            if (listOf("road", "street", "lane", "nagar", "colony", "floor", "sector", "opp ", "near ").any { it in low } &&
                trimmed.length > 26
            ) continue
            return Detail.sanitizeItem(trimmed).take(32)
        }
        return ""
    }

    /** Rejects OCR gibberish such as "poy role ok leon", "phobo", symbol soup, or mixed Latin+Indic noise. */
    private fun isPlausibleMerchant(line: String): Boolean {
        if (line.any { it in setOf('&', '£', '<', '>', '{', '}', '[', ']', '~', '^', '\\', '|', '!', '?', ';', '(', ')', '/', '$', '%', '#') }) {
            return false
        }
        val hasLatin = line.any { it in 'a'..'z' || it in 'A'..'Z' }
        val hasIndic = line.any { it.code in 0x0900..0x0D7F }
        if (hasLatin && hasIndic) return false
        val words = line.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty() || words.size > 6) return false
        if (hasLatin) {
            // Real receipt headers are Title Case or UPPERCASE ("COSTCO WHOLESALE", "Sri Lakshmi Medicals").
            // All-lowercase strings ("poy role ok leon", "phobo") are almost always blurry OCR noise.
            val hasUpper = line.any { it in 'A'..'Z' }
            if (!hasUpper) return false
            if (words.count { it.length <= 2 } * 2 >= words.size && words.size >= 2) return false
        }
        return true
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
