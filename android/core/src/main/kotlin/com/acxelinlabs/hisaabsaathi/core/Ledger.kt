package com.acxelinlabs.hisaabsaathi.core

import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** A saved ledger line, independent of the database. */
data class Entry(
    val id: Long = 0,
    val epochDay: Long,
    val createdAtMs: Long,
    val type: EntryType,
    val amountPaise: Long,
    val hours: Double? = null,
    val pieces: Int? = null,
    val ratePaise: Long? = null,
    val category: ExpenseCategory? = null,
    /** What the worker said, or "scan"/"manual". Kept as evidence. */
    val note: String = "",
    val source: String = "voice",
    val attachment: String? = null,
    val prevHash: String = "",
    val hash: String = "",
    /** Food, meal, loan, item, shift, or party as a [Detail] code; "" if none. */
    val detail: String = "",
    /** Person/employer/lender/borrower captured separately in the DB ("Raju", "Ramesh"). */
    val party: String = "",
    /** Where money was spent or where earnings came from ("Selling vegetables", "Tea", "Bus ticket"). */
    val reason: String = "",
    /** Captured time or shift label ("10:52 AM" or "5 PM – 10 PM") alongside [createdAtMs]. */
    val recordedTime: String = "",
)

data class Totals(
    val earnedPaise: Long = 0,
    val advancePaise: Long = 0,
    val paidPaise: Long = 0,
    val expensePaise: Long = 0,
    val hours: Double = 0.0,
    val pieces: Int = 0,
    val daysWorked: Int = 0,
    val loanTakenPaise: Long = 0,
    val loanGivenPaise: Long = 0,
    /**
     * "Still owed to you": for each named contractor (who=), max(0, earned − paid − advance), added up
     * so one contractor paying ahead never cancels another's debt; then less any money received with
     * no name on it ([untaggedSurplusPaise]), never below zero. Work with no contractor named counts as
     * already paid in hand, unless an unnamed advance was taken in the period ([unnamedEmployer]): then
     * the unnamed work is for an employer who has not paid yet and its unpaid part is owed too.
     * Filled by [Ledger.totals].
     */
    val owedPaise: Long = 0,
    /** Part of [earnedPaise] from work with a contractor named (who=). Filled by [Ledger.totals]. */
    val taggedEarnedPaise: Long = 0,
    /** Part of [paidPaise] + [advancePaise] with a contractor named (who=). Filled by [Ledger.totals]. */
    val taggedReceivedPaise: Long = 0,
    /** Part of [advancePaise] with a contractor named (who=). Filled by [Ledger.totals]. */
    val taggedAdvancePaise: Long = 0,
    /** Money from selling farm produce, grain or material ([EntryType.SALE]). */
    val salePaise: Long = 0,
    /** Loan/udhar parts still to pay back that fall due by the end of the period; see [Loans.dues]. Filled by the 3-argument [Ledger.totals]. */
    val loanDuePaise: Long = 0,
) {
    /**
     * Total income. An advance is wages paid early, not extra income, so it counts only as money
     * received: income is the work's worth, or what was handed over (wages + advances) if that is more.
     */
    val totalIncomePaise: Long get() = maxOf(earnedPaise, paidPaise + advancePaise)

    private val untaggedEarnedPaise: Long get() = earnedPaise - taggedEarnedPaise
    private val untaggedReceivedPaise: Long get() = paidPaise + advancePaise - taggedReceivedPaise

    /**
     * An advance with no contractor named means the unnamed work is for an employer who has not paid
     * yet, so that work is owed rather than counted as paid in hand.
     */
    val unnamedEmployer: Boolean get() = advancePaise - taggedAdvancePaise > 0L

    /** Unnamed work not covered by unnamed wages or advances, never below zero. */
    val unnamedUnpaidPaise: Long get() = maxOf(0L, untaggedEarnedPaise - untaggedReceivedPaise)

    /** Money received with no contractor named beyond the unnamed work it pays for; it can settle named debts. */
    val untaggedSurplusPaise: Long get() = maxOf(0L, untaggedReceivedPaise - untaggedEarnedPaise)

    /**
     * "Money in pocket": cash actually held = all wages and advances received, plus unnamed work no
     * unnamed payment covers (counted as paid in hand, unless [unnamedEmployer]), MINUS expenses.
     */
    val balancePaise: Long get() =
        paidPaise + advancePaise + (if (unnamedEmployer) 0L else unnamedUnpaidPaise) - expensePaise

    /** Same as [balancePaise] ("Money in pocket"). */
    val duePaise: Long get() = balancePaise

    /**
     * Work not yet paid for by one contractor/employer: earned minus wages and advances received.
     * Negative when they have handed over more than the work is worth; zeroes out on "Mark paid".
     */
    val contractorDuePaise: Long get() = earnedPaise - paidPaise - advancePaise

    /** Cash in hand: net balance plus personal loans taken minus personal loans given. */
    val inHandPaise: Long get() = balancePaise + loanTakenPaise - loanGivenPaise

    /**
     * Cash in hand for a period: (wages received + advances + loans taken + sales) − (all expenses + loan parts due),
     * counting unnamed work as paid in hand as [balancePaise] does, and less money lent out.
     */
    val cashInHandPaise: Long get() = inHandPaise + salePaise - loanDuePaise

    val avgDailyEarnedPaise: Long get() = if (daysWorked == 0) 0 else earnedPaise / daysWorked
}

object Ledger {
    fun totals(entries: Collection<Entry>): Totals {
        var earned = 0L; var advance = 0L; var paid = 0L; var expense = 0L
        var loanTaken = 0L; var loanGiven = 0L; var sale = 0L
        var hours = 0.0; var pieces = 0
        val workDays = HashSet<Long>()
        // Per named contractor: earned − paid − advance (same name grouping as the export slip).
        val dueByContractor = HashMap<String, Long>()
        var taggedEarned = 0L; var taggedReceived = 0L; var taggedAdvance = 0L
        for (e in entries) {
            val sign = when (e.type) {
                EntryType.WORK -> 1L
                EntryType.ADVANCE, EntryType.PAYMENT -> -1L
                else -> 0L
            }
            if (sign != 0L) {
                val dec = Detail.decode(e.detail)
                val who = dec.contractor
                // Work still unpaid (in part or all) with no employer named is owed to one unnamed employer, and the part
                // already received against it (pay=PART) belongs to the same debt; it is not cash in hand until collected.
                val unpaidUnnamed = who.isBlank() && dec.pay in setOf(PayState.PART, PayState.LATER) &&
                    (e.type == EntryType.WORK || e.type == EntryType.PAYMENT)
                if (who.isNotBlank() || unpaidUnnamed) {
                    val key = if (unpaidUnnamed) "\u0000unpaid" else NameSound.key(who).ifEmpty { Text.normalize(who) }
                    dueByContractor[key] = (dueByContractor[key] ?: 0L) + sign * e.amountPaise
                    if (sign > 0) taggedEarned += e.amountPaise else taggedReceived += e.amountPaise
                    if (e.type == EntryType.ADVANCE) taggedAdvance += e.amountPaise
                }
            }
            when (e.type) {
                EntryType.WORK -> {
                    earned += e.amountPaise
                    hours += e.hours ?: 0.0
                    pieces += e.pieces ?: 0
                    workDays += e.epochDay
                }
                EntryType.ADVANCE -> advance += e.amountPaise
                EntryType.PAYMENT -> paid += e.amountPaise
                EntryType.EXPENSE -> expense += e.amountPaise
                EntryType.LOAN_TAKEN -> loanTaken += e.amountPaise
                EntryType.LOAN_GIVEN -> loanGiven += e.amountPaise
                // A sale still to be collected (pay=LATER) is money owed to the worker, not cash yet.
                EntryType.SALE -> if (Detail.decode(e.detail).pay != PayState.LATER) sale += e.amountPaise
            }
        }
        val base = Totals(
            earned, advance, paid, expense, hours, pieces, workDays.size, loanTaken, loanGiven,
            taggedEarnedPaise = taggedEarned, taggedReceivedPaise = taggedReceived, taggedAdvancePaise = taggedAdvance,
            salePaise = sale,
        )
        // With an unnamed advance, the unnamed work counts as one more employer who has not paid yet.
        val unnamedOwed = if (base.unnamedEmployer) base.unnamedUnpaidPaise else 0L
        val owed = maxOf(0L, dueByContractor.values.sumOf { maxOf(0L, it) } + unnamedOwed - base.untaggedSurplusPaise)
        return base.copy(owedPaise = owed)
    }

    /**
     * [totals] of [inPeriod] plus the loan parts still payable by the end of [range], found from [all] entries.
     * [inPeriod] must be the entries of [range]; [all] is everything saved.
     */
    fun totals(inPeriod: Collection<Entry>, all: Collection<Entry>, range: LongRange): Totals =
        totals(inPeriod).copy(loanDuePaise = Loans.duePaise(all, range))

    /** Inclusive epoch-day range of the period containing [today]. Weeks start on Monday. */
    fun range(period: QueryPeriod, today: LocalDate): LongRange {
        val (from, to) = when (period) {
            QueryPeriod.DAY -> today to today
            QueryPeriod.WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { it to it.plusDays(6) }
            QueryPeriod.MONTH -> today.withDayOfMonth(1) to today.with(TemporalAdjusters.lastDayOfMonth())
            QueryPeriod.YEAR -> today.withDayOfYear(1) to today.with(TemporalAdjusters.lastDayOfYear())
            QueryPeriod.YESTERDAY -> today.minusDays(1) to today.minusDays(1)
            QueryPeriod.LAST_WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1).let { it to it.plusDays(6) }
            QueryPeriod.LAST_MONTH -> today.minusMonths(1).let { it.withDayOfMonth(1) to it.with(TemporalAdjusters.lastDayOfMonth()) }
        }
        return from.toEpochDay()..to.toEpochDay()
    }

    fun fromDraft(d: DraftEntry, today: LocalDate, nowMs: Long, note: String, source: String, attachment: String? = null): Entry {
        val decoded = Detail.decode(d.detail)
        val reasonText = listOfNotNull(
            decoded.item.takeIf { it.isNotBlank() },
            decoded.foods.takeIf { it.isNotEmpty() }?.joinToString(", ") { Items.foodName(it, Lang.EN) },
            decoded.meal?.name?.lowercase()?.replaceFirstChar { it.uppercaseChar() },
            if (decoded.loan) decoded.loanKind?.name?.lowercase()?.replaceFirstChar { it.uppercaseChar() } ?: "Loan" else null,
        ).joinToString(" · ").ifBlank {
            if (d.type == EntryType.EXPENSE) d.category?.name?.lowercase()?.replaceFirstChar { it.uppercaseChar() }.orEmpty() else ""
        }
        val clockTime = java.time.Instant.ofEpochMilli(nowMs)
            .atZone(java.time.ZoneId.systemDefault())
            .format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.ENGLISH))
        val timeText = decoded.shift.ifBlank { clockTime }
        return Entry(
            epochDay = today.plusDays(d.dayOffset.toLong()).toEpochDay(),
            createdAtMs = nowMs,
            type = d.type,
            amountPaise = d.amountPaise,
            hours = d.hours,
            pieces = d.pieces,
            ratePaise = d.ratePaise,
            category = d.category,
            note = note,
            source = source,
            attachment = attachment,
            detail = d.detail,
            party = decoded.contractor,
            reason = reasonText,
            recordedTime = timeText,
        )
    }
}

/**
 * Each entry's hash covers its content and the previous entry's hash, so editing or
 * removing an old line breaks every hash after it. This makes an exported record
 * tamper-evident; it does not prove the entry was true when it was made.
 */
object HashChain {
    const val GENESIS = "0000000000000000000000000000000000000000000000000000000000000000"

    fun canonical(e: Entry): String = listOf(
        e.epochDay, e.createdAtMs, e.type.name, e.amountPaise, e.hours ?: "", e.pieces ?: "",
        e.ratePaise ?: "", e.category?.name ?: "", e.source, e.note.replace('|', ' '),
    ).joinToString("|") + if (e.detail.isEmpty()) "" else "|" + e.detail.replace('|', ' ') // lines made before details hash as before

    fun hash(prevHash: String, e: Entry): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest("$prevHash|${canonical(e)}".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun seal(prevHash: String, e: Entry): Entry = e.copy(prevHash = prevHash, hash = hash(prevHash, e))

    /** Index of the first broken entry (oldest first), or -1 if the chain is intact. */
    fun firstBroken(entriesOldestFirst: List<Entry>): Int {
        var prev = GENESIS
        for ((i, e) in entriesOldestFirst.withIndex()) {
            if (e.prevHash != prev || e.hash != hash(prev, e)) return i
            prev = e.hash
        }
        return -1
    }
}
