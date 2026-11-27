package com.economize.pos.feature.balance

import com.economize.pos.data.*
import com.economize.pos.domain.*
import java.time.LocalDate
import java.time.ZoneId

enum class HistoryFilter {
    ALL,
    SALES,
    EXTRA,
    EXPENSES,
    INVESTMENTS,
}

data class Entry(val sale: SaleEntity? = null, val movement: FinancialMovementEntity? = null) {
    val id
        get() = sale?.let { "sale:" + it.id } ?: "move:" + movement!!.id

    val date
        get() = sale?.date ?: movement!!.date

    val amount
        get() = sale?.total ?: movement!!.amount

    val outgoing
        get() = movement != null && movement.type != MovementType.EXTRA

    val void
        get() = sale?.status == SaleStatus.VOID

    fun matches(filter: HistoryFilter) =
        when (filter) {
            HistoryFilter.ALL -> true
            HistoryFilter.SALES -> sale != null
            HistoryFilter.EXTRA -> movement?.type == MovementType.EXTRA
            HistoryFilter.INVESTMENTS -> movement?.type == MovementType.EQUIPMENT
            HistoryFilter.EXPENSES -> outgoing && movement?.type != MovementType.EQUIPMENT
        }
}

data class DailyTotals(val day: LocalDate, val income: Long, val expenses: Long)

data class Report(
    val indicators: Indicators,
    val entries: List<Entry>,
    val days: List<DailyTotals>,
)

fun report(ledger: Ledger, window: DateWindow, today: LocalDate, zone: ZoneId): Report {
    val sales = ledger.sales.filter { it.date in window }
    val manual = ledger.movements.filter { it.date in window }
    val entries =
        (sales.map { Entry(sale = it) } + manual.map { Entry(movement = it) }).sortedByDescending {
            it.date
        }
    val days =
        (5 downTo 0).map { back ->
            val day = today.minusDays(back.toLong())
            val range = dateWindow(Period.TODAY, day, zone)
            val totals =
                summarize(
                    ledger.sales.filter { it.date in range },
                    ledger.movements.filter { it.date in range },
                )
            DailyTotals(day, totals.income, totals.expenses)
        }
    return Report(summarize(sales, manual), entries, days)
}
