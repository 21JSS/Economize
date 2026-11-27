package com.economize.pos

import com.economize.pos.data.*
import com.economize.pos.domain.*
import com.economize.pos.domain.Period
import com.economize.pos.feature.balance.report
import java.math.BigDecimal
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class FinanceTest {
    private fun sale(
        total: Long = 10000,
        cost: Long? = 4000,
        status: SaleStatus = SaleStatus.RECORDED,
    ) = SaleEntity("s", 0, total, cost, 1, status)

    private fun move(type: MovementType, amount: Long) =
        FinancialMovementEntity("m", type, "test", amount, "extra", 0, "", 0)

    @Test
    fun cashAndProfitMeasureDifferentThings() {
        val s =
            summarize(
                listOf(sale()),
                listOf(
                    move(MovementType.EXTRA, 1000),
                    move(MovementType.OPERATING, 2000),
                    move(MovementType.SUPPLIES, 4500),
                    move(MovementType.EQUIPMENT, 10000),
                    move(MovementType.OTHER, 1000),
                ),
            )
        assertEquals(11000L, s.income)
        assertEquals(17500L, s.expenses)
        assertEquals(-6500L, s.balance)
        assertEquals(6000L, s.gross)
        assertEquals(5000L, s.estimatedProfit)
        assertEquals(BigDecimal("60.00"), s.margin)
        assertEquals(BigDecimal("50.00"), s.roi)
    }

    @Test
    fun unknownCostSuppressesProfitOnly() {
        val s = summarize(listOf(sale(cost = null)), listOf(move(MovementType.EXTRA, 600)))
        assertEquals(10600L, s.balance)
        assertNull(s.gross)
        assertNull(s.margin)
        assertNull(s.estimatedProfit)
        assertNull(s.roi)
    }

    @Test
    fun voidSaleHasNoFinancialImpact() {
        val s =
            summarize(
                listOf(sale(cost = null, status = SaleStatus.VOID), sale(cost = 0)),
                emptyList(),
            )
        assertEquals(10000L, s.balance)
        assertEquals(10000L, s.gross)
        assertNull(s.roi)
    }

    @Test
    fun emptyPeriodAndLossAreDefined() {
        val s = summarize(emptyList(), emptyList())
        assertEquals(0L, s.balance)
        assertEquals(0L, s.estimatedProfit)
        assertNull(s.margin)
        assertNull(s.roi)
        assertEquals(BigDecimal("-33.33"), percentage(-1, 3))
        assertEquals(-4000L, summarize(listOf(sale(cost = 14000)), emptyList()).gross)
    }

    @Test
    fun moneyIsExactWithTwoDecimals() {
        assertEquals(10L, Money.parse("0,10"))
        assertEquals(1L, Money.parse("0.01"))
        assertEquals("1.09", Money.edit(109))
        listOf("0", "-1", "NaN", "1e3", "1.005", "9999999999", "").forEach {
            assertNull(Money.parse(it))
        }
        assertEquals(0L, Money.parse("0", true))
        assertTrue(Money.format(150, "MXN").contains("MXN"))
        assertNull(Money.unitProfit(150, null))
        assertEquals(-25L, Money.unitProfit(100, 125))
    }

    @Test
    fun calendarUsesLocalMidnightEvenAcrossDst() {
        val day = LocalDate.of(2025, 3, 9)
        val zone = ZoneId.of("America/New_York")
        val window = dateWindow(Period.TODAY, day, zone)
        assertEquals(23 * 3600000L, window.endExclusive - window.start)
        assertTrue(window.start in window)
        assertFalse(window.endExclusive in window)
        assertTrue(
            day.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli() in
                dateWindow(Period.WEEK, day, zone)
        )
        assertFalse(
            day.minusDays(7).atStartOfDay(zone).toInstant().toEpochMilli() in
                dateWindow(Period.WEEK, day, zone)
        )
        assertTrue(
            day.withDayOfMonth(31).atStartOfDay(zone).toInstant().toEpochMilli() in
                dateWindow(Period.MONTH, day, zone)
        )
        assertThrows(IllegalArgumentException::class.java) {
            dateWindow(Period.CUSTOM, day, zone, day, day.minusDays(1))
        }
    }

    @Test
    fun cartFreezesAmountsAndHandlesUnknownCost() {
        val a = CartLine("a", "A", 33, 10, 3)
        val b = CartLine("b", "B", 100, null, 2)
        val q = Quote(listOf(a, b))
        assertEquals(5, q.count)
        assertEquals(299L, q.total)
        assertNull(q.cost)
        assertEquals(30L, Quote(listOf(a)).cost)
        assertThrows(IllegalArgumentException::class.java) { a.copy(quantity = 10000) }
        assertThrows(IllegalArgumentException::class.java) { a.copy(quantity = 0) }
    }

    @Test
    fun validationRejectsInvalidFormsAndCurrency() {
        val p = BusinessProfile(name = "Demo", configured = true)
        validate(p)
        assertThrows(IllegalArgumentException::class.java) { validate(p.copy(seed = "#GGGGGG")) }
        assertThrows(IllegalArgumentException::class.java) { validate(p.copy(currency = "EUR")) }
        assertThrows(IllegalArgumentException::class.java) { validate(p.copy(name = "  ")) }
        assertThrows(IllegalArgumentException::class.java) {
            validate(move(MovementType.OPERATING, 10))
        }
        assertThrows(IllegalArgumentException::class.java) {
            validate(move(MovementType.EXTRA, -1))
        }
    }

    @Test
    fun chartAndHistoryRespectDifferentTimeWindows() {
        val day = LocalDate.of(2025, 6, 1)
        val zone = ZoneId.of("UTC")
        val sale =
            sale().copy(date = day.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
        val ledger = Ledger(emptyList(), emptyList(), listOf(sale), emptyList(), emptyList())
        val r = report(ledger, dateWindow(Period.TODAY, day, zone), day, zone)
        assertTrue(r.entries.isEmpty())
        assertEquals(0L, r.indicators.balance)
        assertEquals(6, r.days.size)
        assertEquals(10000L, r.days[4].income)
    }
}
