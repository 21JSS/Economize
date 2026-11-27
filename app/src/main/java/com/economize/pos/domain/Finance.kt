package com.economize.pos.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

val currencySymbols =
    mapOf("MXN" to "$", "USD" to "$", "EUR" to "€", "PEN" to "S/", "GTQ" to "Q", "CRC" to "₡")

object Money {
    const val MAX_INPUT = 999_999_999_99L

    fun parse(text: String, allowZero: Boolean = false): Long? {
        val value = text.trim().replace(',', '.')
        if (!Regex("""\d{1,9}(\.\d{1,2})?""").matches(value)) return null
        return value.toBigDecimal().movePointRight(2).longValueExact().takeIf {
            it in (if (allowZero) 0L else 1L)..MAX_INPUT
        }
    }

    fun edit(value: Long) = BigDecimal.valueOf(value, 2).toPlainString()

    fun format(value: Long, code: String): String {
        val format =
            NumberFormat.getNumberInstance(Locale.getDefault()).apply {
                minimumFractionDigits = 2
                maximumFractionDigits = 2
            }
        return "${currencySymbols.getValue(code)}${format.format(BigDecimal.valueOf(value, 2))} $code"
    }

    fun unitProfit(price: Long?, cost: Long?) =
        if (price != null && cost != null) price - cost else null
}

enum class MovementType {
    EXTRA,
    OPERATING,
    SUPPLIES,
    EQUIPMENT,
    OTHER,
}

enum class SaleStatus {
    RECORDED,
    VOID,
}

interface Receipt {
    val total: Long
    val cost: Long?
    val status: SaleStatus
}

interface CashEntry {
    val amount: Long
    val type: MovementType
}

data class Indicators(
    val sales: Long,
    val extra: Long,
    val expenses: Long,
    val operating: Long,
    val investment: Long,
    val income: Long,
    val balance: Long,
    val gross: Long?,
    val margin: BigDecimal?,
    val estimatedProfit: Long?,
    val roi: BigDecimal?,
)

fun percentage(numerator: Long?, denominator: Long): BigDecimal? =
    if (numerator == null || denominator == 0L) null
    else
        BigDecimal.valueOf(numerator)
            .movePointRight(2)
            .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP)

fun summarize(receipts: List<Receipt>, movements: List<CashEntry>): Indicators {
    val active = receipts.filter { it.status == SaleStatus.RECORDED }
    val sales = active.fold(0L) { sum, sale -> Math.addExact(sum, sale.total) }
    fun sum(types: Collection<MovementType>) =
        movements.filter { it.type in types }.fold(0L) { s, m -> Math.addExact(s, m.amount) }
    val extra = sum(listOf(MovementType.EXTRA))
    val expenses = sum(MovementType.entries - MovementType.EXTRA)
    val operating = sum(listOf(MovementType.OPERATING))
    val investment = sum(listOf(MovementType.EQUIPMENT))
    val income = Math.addExact(sales, extra)
    val gross =
        if (active.any { it.cost == null }) null
        else sales - active.fold(0L) { s, r -> Math.addExact(s, requireNotNull(r.cost)) }
    val profit = gross?.let { Math.subtractExact(Math.addExact(it, extra), operating) }
    return Indicators(
        sales,
        extra,
        expenses,
        operating,
        investment,
        income,
        income - expenses,
        gross,
        percentage(gross, sales),
        profit,
        percentage(profit, investment),
    )
}

enum class Period {
    TODAY,
    WEEK,
    MONTH,
    ALL,
    CUSTOM,
}

data class DateWindow(val start: Long, val endExclusive: Long) {
    operator fun contains(timestamp: Long) = timestamp >= start && timestamp < endExclusive
}

fun dateWindow(
    period: Period,
    today: LocalDate,
    zone: ZoneId,
    from: LocalDate = today,
    to: LocalDate = today,
): DateWindow {
    if (period == Period.ALL) return DateWindow(Long.MIN_VALUE, Long.MAX_VALUE)
    val first =
        when (period) {
            Period.WEEK -> today.minusDays(6)
            Period.MONTH -> today.withDayOfMonth(1)
            Period.CUSTOM -> from
            else -> today
        }
    val last =
        when (period) {
            Period.CUSTOM -> to
            Period.MONTH -> today.withDayOfMonth(today.lengthOfMonth())
            else -> today
        }
    require(!first.isAfter(last))
    return DateWindow(
        first.atStartOfDay(zone).toInstant().toEpochMilli(),
        last.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
    )
}

fun localDate(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

data class CartLine(
    val id: String,
    val name: String,
    val price: Long,
    val cost: Long?,
    val quantity: Int,
) {
    init {
        require(
            quantity in 1..9999 &&
                price in 1..Money.MAX_INPUT &&
                (cost == null || cost in 0..Money.MAX_INPUT)
        )
    }

    val subtotal: Long
        get() = Math.multiplyExact(price, quantity.toLong())
}

data class Quote(val lines: List<CartLine>) {
    val count = lines.fold(0) { n, l -> Math.addExact(n, l.quantity) }
    val total = lines.fold(0L) { n, l -> Math.addExact(n, l.subtotal) }
    val cost =
        if (lines.any { it.cost == null }) null
        else
            lines.fold(0L) { n, l ->
                Math.addExact(n, Math.multiplyExact(requireNotNull(l.cost), l.quantity.toLong()))
            }
}
