package com.acxelinlabs.hisaabsaathi.core

/** Money from a sale the worker has still to collect from [person] (blank: buyer not named), expected on [dayDue] (epoch day). */
data class SaleDue(val person: String, val item: String, val dayDue: Long, val amountPaise: Long, val overdue: Boolean, val saleId: Long)

/**
 * A sale whose money has not come is saved as a SALE with `pay=LATER` (buyer in `who=`, expected day in `payon=`). It is not
 * income or cash until collected; collecting it saves a SALE with `settles=<id>` on the day the money came.
 * Pure functions, no clock.
 */
object SaleDues {
    /** Unpaid sales expected on or before the end of [range], oldest first; ones expected before the range start are overdue. */
    fun dues(all: Collection<Entry>, range: LongRange): List<SaleDue> {
        val settled = all.mapNotNull { Detail.decode(it.detail).settles.takeIf { id -> id > 0 } }.toSet()
        return all.filter { it.type == EntryType.SALE && it.amountPaise > 0 && it.id !in settled && it.epochDay <= range.last }
            .mapNotNull { e ->
                val d = Detail.decode(e.detail)
                if (d.pay != PayState.LATER) return@mapNotNull null
                val day = d.payDay ?: (e.epochDay + 1)
                if (day > range.last) null else SaleDue(d.contractor, d.item, day, e.amountPaise, day < range.first, e.id)
            }
            .sortedBy { it.dayDue }
    }

    /** The entry that records the money coming in, today, for [due]. */
    fun collected(due: SaleDue, sale: Entry): DraftEntry =
        DraftEntry(EntryType.SALE, due.amountPaise, detail = Detail(contractor = due.person, item = Detail.decode(sale.detail).item, settles = sale.id).encode())
}
