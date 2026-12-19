package com.acxelinlabs.hisaabsaathi.core

/** Colour meaning shared by every screen. The app maps each to a palette colour. */
enum class Tone { GREEN, RED, INDIGO }

/**
 * Every kind of money line the worker sees. One place decides its label, sign and colour so the same
 * kind looks the same on Talk, Hisaab and Ledger.
 */
enum class FinanceKind(val tone: Tone, val sign: String) {
    // The order workers see on every tab (Talk, Hisaab, Ledger): money in, then money out, then what must be paid, then cash in hand.
    /** One "Wages received" line everywhere: a day's work and a wage paid are the same money, recorded once (advances have their own line). */
    INCOME(Tone.GREEN, "+ "),
    LOAN_TAKEN(Tone.INDIGO, ""),
    ADVANCE(Tone.GREEN, "+ "),
    SALE(Tone.GREEN, "+ "),
    EXPENSE(Tone.RED, "– "),
    LOAN_GIVEN(Tone.RED, "– "),
    LOAN_DUE(Tone.RED, "– "),
    /** Wages earned but not yet received (shown on Talk only when there are some; cash in hand does not include them). */
    WAGE_DUE(Tone.RED, ""),
    CASH_IN_HAND(Tone.GREEN, "");

    companion object {
        fun of(type: EntryType): FinanceKind = when (type) {
            EntryType.WORK, EntryType.PAYMENT -> INCOME
            EntryType.ADVANCE -> ADVANCE
            EntryType.SALE -> SALE
            EntryType.LOAN_TAKEN -> LOAN_TAKEN
            EntryType.LOAN_GIVEN -> LOAN_GIVEN
            EntryType.EXPENSE -> EXPENSE
        }
    }
}

/** One line of the summary strip: [kind] and its amount in paise (never negative; the sign comes from [kind]). */
data class SummaryRow(val kind: FinanceKind, val paise: Long) {
    /** Cash in hand turns red when it is below zero; everything else keeps its kind's colour. */
    val tone: Tone get() = if (kind == FinanceKind.CASH_IN_HAND && paise < 0) Tone.RED else kind.tone
    val sign: String get() = if (kind == FinanceKind.CASH_IN_HAND) (if (paise < 0) "– " else "+ ") else kind.sign
}

object FinanceSummary {
    /**
     * The summary strip for [t], in the order workers see it on every tab: wages received, loan taken, advance, sale,
     * expenses, loan given, loan part due, then cash in hand last. Zero rows are left out unless [includeZero] (Talk shows
     * them so a new day starts at 0); loan given and wages still owed (when [showOwed]) are shown only when there is some. Cash in hand is always present.
     */
    fun rows(t: Totals, includeZero: Boolean = false, showOwed: Boolean = false): List<SummaryRow> {
        val all = listOf(
            SummaryRow(FinanceKind.INCOME, maxOf(t.earnedPaise, t.paidPaise)),
            SummaryRow(FinanceKind.LOAN_TAKEN, t.loanTakenPaise),
            SummaryRow(FinanceKind.ADVANCE, t.advancePaise),
            SummaryRow(FinanceKind.SALE, t.salePaise),
            SummaryRow(FinanceKind.EXPENSE, t.expensePaise),
            SummaryRow(FinanceKind.LOAN_GIVEN, t.loanGivenPaise),
            SummaryRow(FinanceKind.LOAN_DUE, t.loanDuePaise),
            SummaryRow(FinanceKind.WAGE_DUE, if (showOwed) t.owedPaise else 0L),
        ).filter { it.paise != 0L || (includeZero && it.kind != FinanceKind.LOAN_GIVEN && it.kind != FinanceKind.WAGE_DUE) }
        return all + SummaryRow(FinanceKind.CASH_IN_HAND, t.cashInHandPaise)
    }

    /** The entries of each kind, newest first inside each kind, for the Hisaab "each item" lists. Empty kinds are left out. */
    fun groups(entries: Collection<Entry>): Map<FinanceKind, List<Entry>> =
        entries.groupBy { FinanceKind.of(it.type) }
            .mapValues { (_, list) -> list.sortedWith(compareByDescending<Entry> { it.epochDay }.thenByDescending { it.createdAtMs }) }
            .toSortedMap(compareBy { it.ordinal })

    /**
     * The lines to show a worker (Hisaab lists, Ledger day). A day's work that was asked about ("did you get it?") is saved
     * as the work plus a wage received for the same contractor and day: that is one money, so only the work line is shown
     * (it says how much was paid). Totals still use every entry; this is only for listing.
     */
    fun displayEntries(entries: List<Entry>): List<Entry> {
        val hidden = HashSet<Long>()
        val works = entries.filter { it.type == EntryType.WORK && Detail.decode(it.detail).pay != null && it.amountPaise > 0 }
        for (w in works) {
            val who = Detail.decode(w.detail).contractor.trim().lowercase()
            val pair = entries.firstOrNull {
                it.type == EntryType.PAYMENT && it.id !in hidden && it.epochDay == w.epochDay && it.amountPaise in 1..w.amountPaise &&
                    Detail.decode(it.detail).contractor.trim().lowercase() == who
            }
            if (pair != null) hidden += pair.id
        }
        // An unpaid sale whose money was collected later is shown once, as the collection.
        val settled = entries.mapNotNull { e -> Detail.decode(e.detail).settles.takeIf { it > 0 } }.toSet()
        for (e in entries) if (e.type == EntryType.SALE && e.id in settled && Detail.decode(e.detail).pay == PayState.LATER) hidden += e.id
        return entries.filter { it.id !in hidden || it.id == 0L }
    }

    /** Indices of drafts on the Review screen that repeat another line: the wage received that pairs with the day's work just asked about. */
    fun pairedDraftIndices(drafts: List<DraftEntry>): Set<Int> {
        val hidden = HashSet<Int>()
        drafts.forEachIndexed { wi, w ->
            val wd = Detail.decode(w.detail)
            if (w.type != EntryType.WORK || wd.pay == null || w.amountPaise <= 0) return@forEachIndexed
            val pi = drafts.indices.firstOrNull { i ->
                i !in hidden && drafts[i].type == EntryType.PAYMENT && drafts[i].dayOffset == w.dayOffset && drafts[i].amountPaise in 1..w.amountPaise &&
                    Detail.decode(drafts[i].detail).contractor.trim().lowercase() == wd.contractor.trim().lowercase()
            }
            if (pi != null) hidden += pi
        }
        return hidden
    }

    /** The loan parts payable on [day] exactly (not overdue), for the "pay today" banner. */
    fun dueOn(all: Collection<Entry>, day: Long): List<LoanDue> = Loans.dues(all, day..day).filter { it.dayDue == day }
}
