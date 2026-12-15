package com.acxelin.hisaabsaathi.core

/** Colour meaning shared by every screen. The app maps each to a palette colour. */
enum class Tone { GREEN, RED, INDIGO }

/**
 * Every kind of money line the worker sees. One place decides its label, sign and colour so the same
 * kind looks the same on Talk, Hisaab and Ledger.
 */
enum class FinanceKind(val tone: Tone, val sign: String) {
    /** Talk's single "Income" line: work earned or wages received, whichever is more (advances have their own line). */
    INCOME(Tone.GREEN, "+ "),
    EARNED(Tone.GREEN, "+ "),
    RECEIVED(Tone.GREEN, "+ "),
    ADVANCE(Tone.GREEN, "+ "),
    SALE(Tone.GREEN, "+ "),
    LOAN_TAKEN(Tone.INDIGO, ""),
    EXPENSE(Tone.RED, "– "),
    LOAN_GIVEN(Tone.RED, "– "),
    LOAN_DUE(Tone.RED, "– "),
    CASH_IN_HAND(Tone.GREEN, "");

    companion object {
        fun of(type: EntryType): FinanceKind = when (type) {
            EntryType.WORK -> EARNED
            EntryType.PAYMENT -> RECEIVED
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
     * The summary strip for [t], in the order workers see it on every tab: income kinds, then money going out,
     * then cash in hand last. Zero rows are left out unless [includeZero]. [combineIncome] folds earned and received
     * into one "Income" line, as Talk shows it.
     * Cash in hand is always present.
     */
    fun rows(t: Totals, includeZero: Boolean = false, combineIncome: Boolean = false): List<SummaryRow> {
        val income = if (combineIncome) listOf(SummaryRow(FinanceKind.INCOME, maxOf(t.earnedPaise, t.paidPaise)))
        else listOf(SummaryRow(FinanceKind.EARNED, t.earnedPaise), SummaryRow(FinanceKind.RECEIVED, t.paidPaise))
        val all = (income + listOf(
            SummaryRow(FinanceKind.ADVANCE, t.advancePaise),
            SummaryRow(FinanceKind.SALE, t.salePaise),
            SummaryRow(FinanceKind.LOAN_TAKEN, t.loanTakenPaise),
            SummaryRow(FinanceKind.EXPENSE, t.expensePaise),
            SummaryRow(FinanceKind.LOAN_GIVEN, t.loanGivenPaise),
            SummaryRow(FinanceKind.LOAN_DUE, t.loanDuePaise),
        )).filter { includeZero || it.paise != 0L }
        return all + SummaryRow(FinanceKind.CASH_IN_HAND, t.cashInHandPaise)
    }

    /** The entries of each kind, newest first inside each kind, for the Hisaab "each item" lists. Empty kinds are left out. */
    fun groups(entries: Collection<Entry>): Map<FinanceKind, List<Entry>> =
        entries.groupBy { FinanceKind.of(it.type) }
            .mapValues { (_, list) -> list.sortedWith(compareByDescending<Entry> { it.epochDay }.thenByDescending { it.createdAtMs }) }
            .toSortedMap(compareBy { it.ordinal })

    /** The loan parts payable on [day] exactly (not overdue), for the "pay today" banner. */
    fun dueOn(all: Collection<Entry>, day: Long): List<LoanDue> = Loans.dues(all, day..day).filter { it.dayDue == day }
}
