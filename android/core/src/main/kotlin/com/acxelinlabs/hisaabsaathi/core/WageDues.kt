package com.acxelinlabs.hisaabsaathi.core

/** Wages the worker still has to collect from [person] (blank: an employer who was not named), expected on [dayDue] (epoch day). */
data class WageDue(val person: String, val dayDue: Long, val amountPaise: Long, val overdue: Boolean, val workId: Long = 0L)

/**
 * Days of work that were not paid in full (`pay=PART` or `pay=LATER`) carry the day the rest is expected (`payon=`).
 * Money received settles the oldest work of that person first; wages received with no name beyond the unnamed work they
 * pay for settle the oldest of anyone's. Pure functions, no clock: the caller says which days to look at.
 */
object WageDues {
    private class Part(val person: String, val key: String, val work: Entry, val day: Long, var left: Long)

    private fun keyOf(person: String): String = if (person.isBlank()) "" else NameSound.key(person).ifEmpty { Text.normalize(person) }
    private fun isUnpaidFlag(d: Detail) = d.pay == PayState.PART || d.pay == PayState.LATER

    /**
     * Wage parts not yet collected that are expected on or before the end of [range], oldest first. Parts expected before the
     * range start are flagged [WageDue.overdue]. [all] must hold every entry, because a wage is usually earned before the day it is due.
     */
    fun dues(all: Collection<Entry>, range: LongRange): List<WageDue> {
        val known = all.filter { it.epochDay <= range.last && (it.type == EntryType.WORK || it.type == EntryType.PAYMENT || it.type == EntryType.ADVANCE) }
        val decoded = known.associateWith { Detail.decode(it.detail) }
        // Unnamed work that is unpaid in part or all is one unnamed employer; the rest of unnamed work was paid in hand.
        fun personOf(e: Entry): String = decoded.getValue(e).contractor
        val parts = known.filter { it.type == EntryType.WORK && it.amountPaise > 0 }
            .filter { personOf(it).isNotBlank() || isUnpaidFlag(decoded.getValue(it)) }
            .sortedWith(compareBy<Entry> { it.epochDay }.thenBy { it.createdAtMs })
            .map { e ->
                val dec = decoded.getValue(e)
                val named = dec.contractor
                Part(named, if (named.isBlank()) "\u0000unpaid" else keyOf(named), e, dec.payDay ?: (e.epochDay + 1), e.amountPaise)
            }
        if (parts.isEmpty()) return emptyList()
        // Money received (wages paid, advances) settles that person's oldest work; the named work settles by its own contractor.
        val received = known.filter { it.type != EntryType.WORK && it.amountPaise > 0 }
        val byKey = HashMap<String, Long>()
        var unnamedFree = 0L
        for (e in received) {
            val dec = decoded.getValue(e)
            when {
                dec.contractor.isNotBlank() -> byKey.merge(keyOf(dec.contractor), e.amountPaise, Long::plus)
                e.type == EntryType.PAYMENT && isUnpaidFlag(dec) -> byKey.merge("\u0000unpaid", e.amountPaise, Long::plus)
                else -> unnamedFree += e.amountPaise
            }
        }
        for ((key, paise) in byKey) settle(parts.filter { it.key == key }, paise)
        // Unnamed money beyond the unnamed work it pays for settles the oldest debt of anyone: that work was paid in hand.
        val paidInHand = known.filter { it.type == EntryType.WORK && personOf(it).isBlank() && !isUnpaidFlag(decoded.getValue(it)) }.sumOf { it.amountPaise }
        settle(parts, maxOf(0L, unnamedFree - paidInHand))
        return parts.filter { it.left > 0 && it.day <= range.last }
            .map { WageDue(it.person, it.day, it.left, overdue = it.day < range.first, workId = it.work.id) }
            .sortedBy { it.dayDue }
    }

    private fun settle(parts: List<Part>, paise: Long) {
        var rest = paise
        for (p in parts) {
            if (rest <= 0) return
            val take = minOf(rest, p.left)
            p.left -= take; rest -= take
        }
    }

    /** What is still to collect in [range]: the sum of [dues]. */
    fun duePaise(all: Collection<Entry>, range: LongRange): Long = dues(all, range).sumOf { it.amountPaise }
}
