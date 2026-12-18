package com.acxelinlabs.hisaabsaathi.core

import java.time.LocalDate

/** One loan/udhar part the worker still has to pay back: [person] on [dayDue] (epoch day). */
data class LoanDue(
    val person: String, val dayDue: Long, val amountPaise: Long, val overdue: Boolean,
    /** The loan entry this part belongs to, and the day it was first due (before any "I will pay later"), to move it. */
    val loanId: Long = 0L, val origDay: Long = dayDue,
)

/**
 * Loan and udhar taken (`LOAN_TAKEN`) can carry a return plan in its [Detail]: last date (`due=`), how
 * often (`plan=`) and in how many parts (`inst=`). Each part falls due on a date; repayments the worker
 * saved (`EXPENSE` with [ExpenseCategory.LOAN]) settle the oldest parts of that person first.
 * Pure functions, no clock: the caller says which days to look at.
 */
object Loans {
    private class Part(val person: String, val key: String, val day: Long, var left: Long, val loanId: Long, val origDay: Long)

    /** The scheduled parts of one loan: (epochDay, paise), a part the worker postponed on its new day. Empty when the loan has no return plan. */
    fun installments(e: Entry): List<Pair<Long, Long>> {
        val moved = Detail.decode(e.detail).deferred.toMap()
        return planned(e).map { (day, paise) -> (moved[day] ?: day) to paise }
    }

    /** The loan with its part first due on [origDay] moved to [newDay] ("I will pay on Friday"). Unchanged when [newDay] is not later. */
    fun deferred(e: Entry, origDay: Long, newDay: Long): Entry {
        if (newDay <= origDay) return e
        val d = Detail.decode(e.detail)
        val kept = d.deferred.filter { it.first != origDay }
        return e.copy(detail = d.copy(deferred = kept + (origDay to newDay)).encode())
    }

    private fun planned(e: Entry): List<Pair<Long, Long>> {
        if (e.type != EntryType.LOAN_TAKEN || e.amountPaise <= 0) return emptyList()
        val d = Detail.decode(e.detail)
        val start = LocalDate.ofEpochDay(e.epochDay)
        val plan = d.plan
        val days: List<Long> = when {
            plan == null -> listOfNotNull(d.dueDay)
            else -> {
                val n = when {
                    d.installments > 0 -> d.installments
                    d.dueDay != null -> stepsUntil(start, LocalDate.ofEpochDay(d.dueDay), plan).coerceAtLeast(1)
                    else -> 1
                }
                (1..n).map { k ->
                    when (plan) {
                        RepayPlan.DAILY -> start.plusDays(k.toLong())
                        RepayPlan.WEEKLY -> start.plusWeeks(k.toLong())
                        RepayPlan.MONTHLY -> start.plusMonths(k.toLong())
                    }.toEpochDay()
                }
            }
        }
        if (days.isEmpty()) return emptyList()
        val each = e.amountPaise / days.size
        return days.mapIndexed { i, day -> day to if (i == days.lastIndex) e.amountPaise - each * i else each }
    }

    private fun stepsUntil(start: LocalDate, end: LocalDate, plan: RepayPlan): Int {
        if (!end.isAfter(start)) return 1
        return when (plan) {
            RepayPlan.DAILY -> java.time.temporal.ChronoUnit.DAYS.between(start, end)
            RepayPlan.WEEKLY -> (java.time.temporal.ChronoUnit.DAYS.between(start, end) + 6) / 7
            RepayPlan.MONTHLY -> java.time.temporal.ChronoUnit.MONTHS.between(start, end).let {
                if (start.plusMonths(it).isBefore(end)) it + 1 else it
            }
        }.toInt()
    }

    private fun personOf(e: Entry): String = Detail.decode(e.detail).contractor.ifBlank { e.party }

    private fun keyOf(person: String): String = if (person.isBlank()) "" else NameSound.key(person).ifEmpty { Text.normalize(person) }

    /**
     * Parts not yet paid back that fall due on or before the end of [range], oldest first. Parts due before
     * the range start are flagged [LoanDue.overdue] (still payable). [all] must hold every entry, not only
     * those inside [range], because a loan is usually taken before the day it is paid.
     */
    fun dues(all: Collection<Entry>, range: LongRange): List<LoanDue> {
        val parts = all.filter { it.type == EntryType.LOAN_TAKEN }.flatMap { e ->
            val who = personOf(e)
            val moved = Detail.decode(e.detail).deferred.toMap()
            planned(e).map { (orig, paise) -> Part(who, keyOf(who), moved[orig] ?: orig, paise, e.id, orig) }
        }.sortedBy { it.day }
        if (parts.isEmpty()) return emptyList()
        val repaid = all.filter { it.type == EntryType.EXPENSE && it.category == ExpenseCategory.LOAN && it.epochDay <= range.last }
        // Named repayments settle that person's oldest parts; unnamed ones settle the oldest of anyone's.
        for ((key, list) in repaid.groupBy { keyOf(personOf(it)) }.filterKeys { it.isNotEmpty() }) {
            settle(parts.filter { it.key == key }, list.sumOf { it.amountPaise })
        }
        settle(parts, repaid.filter { keyOf(personOf(it)).isEmpty() }.sumOf { it.amountPaise })
        return parts.filter { it.left > 0 && it.day <= range.last }
            .map { LoanDue(it.person, it.day, it.left, overdue = it.day < range.first, loanId = it.loanId, origDay = it.origDay) }
    }

    private fun settle(parts: List<Part>, paise: Long) {
        var rest = paise
        for (p in parts) {
            if (rest <= 0) return
            val take = minOf(rest, p.left)
            p.left -= take; rest -= take
        }
    }

    /** What is still payable in [range]: the sum of [dues]. */
    fun duePaise(all: Collection<Entry>, range: LongRange): Long = dues(all, range).sumOf { it.amountPaise }
}
