package com.economize.pos.feature.balance

import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.economize.pos.*
import com.economize.pos.R
import com.economize.pos.data.*
import com.economize.pos.domain.*
import com.economize.pos.domain.Period
import com.economize.pos.ui.*
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*

@Composable
fun FinanceScreen(
    b: Business,
    vm: BusinessViewModel,
    balance: Boolean,
    sell: () -> Unit,
    add: (String) -> Unit,
) {
    var period by rememberSaveable { mutableStateOf(if (balance) Period.ALL else Period.TODAY) }
    var filter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }
    var first by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var last by rememberSaveable { mutableLongStateOf(first) }
    val now by
        produceState(LocalDate.now() to ZoneId.systemDefault()) {
            while (true) {
                value = LocalDate.now() to ZoneId.systemDefault()
                delay(30_000L)
            }
        }
    val range =
        dateWindow(
            period,
            now.first,
            now.second,
            LocalDate.ofEpochDay(first),
            LocalDate.ofEpochDay(last),
        )
    val report by
        produceState<Report?>(null, b.ledger, range, now) {
            value =
                withContext(Dispatchers.Default) { report(b.ledger, range, now.first, now.second) }
        }
    val data = report ?: return
    val stats = data.indicators
    val code = b.profile.currency
    var detail by remember { mutableStateOf<Entry?>(null) }
    var lines by remember { mutableStateOf(emptyList<SaleItemEntity>()) }
    var editing by remember { mutableStateOf<FinancialMovementEntity?>(null) }
    var remove by remember { mutableStateOf<Entry?>(null) }
    val rows =
        remember(data, filter, balance) {
            if (balance) data.entries.filter { it.matches(filter) } else data.entries.take(6)
        }
    val unknown = s(R.string.incomplete_information)
    val na = s(R.string.no_denominator)
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Title(if (balance) s(R.string.financial_balance) else s(R.string.business_overview))
        }
        item {
            PeriodPicker(
                if (balance) Period.entries.toList()
                else listOf(Period.TODAY, Period.WEEK, Period.ALL),
                period,
                { period = it },
            )
        }
        if (period == Period.CUSTOM)
            item {
                Column {
                    DayPicker(LocalDate.ofEpochDay(first), s(R.string.date_from)) {
                        first = it.toEpochDay()
                        if (last < first) last = first
                    }
                    DayPicker(LocalDate.ofEpochDay(last), s(R.string.date_to)) {
                        last = it.toEpochDay()
                        if (first > last) first = last
                    }
                }
            }
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primary) {
                Column(
                    Modifier.fillMaxWidth().padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(s(R.string.cash_balance), style = MaterialTheme.typography.titleMedium)
                    Text(
                        Money.format(stats.balance, code),
                        style = MaterialTheme.typography.headlineLarge.merge(cashStyle),
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .35f)
                    )
                    Column {
                        Text(s(R.string.total_income) + "   " + Money.format(stats.income, code))
                        Text(
                            s(R.string.total_expenses) + "   " + Money.format(stats.expenses, code)
                        )
                    }
                }
            }
        }
        item {
            OutlinedCard {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    if (balance) {
                        Metric(s(R.string.sale_revenue), Money.format(stats.sales, code))
                        Metric(label("EXTRA"), Money.format(stats.extra, code))
                        Metric(s(R.string.operating_expenses), Money.format(stats.operating, code))
                        Metric(label("INVESTMENTS"), Money.format(stats.investment, code))
                        Metric(
                            s(R.string.gross_profit),
                            stats.gross?.let { Money.format(it, code) } ?: unknown,
                        )
                    }
                    Metric(
                        s(R.string.gross_margin),
                        stats.margin?.let { "$it %" } ?: if (stats.gross == null) unknown else na,
                    )
                    Metric(
                        s(R.string.estimated_operating_profit),
                        stats.estimatedProfit?.let { Money.format(it, code) } ?: unknown,
                    )
                    if (balance)
                        Metric(
                            s(R.string.estimated_roi),
                            stats.roi?.let { "$it %" }
                                ?: if (stats.estimatedProfit == null) unknown else na,
                        )
                }
            }
        }
        if (!balance)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Section(s(R.string.quick_actions))
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(sell) { Text(s(R.string.sell_menu)) }
                        OutlinedButton({ add("income") }) { Text(s(R.string.add_income)) }
                        OutlinedButton({ add("expense") }) { Text(s(R.string.record_expense)) }
                    }
                }
            }
        if (!balance && b.profile.showChart) item { DailyChart(data.days, code) }
        item { Section(if (balance) s(R.string.history) else s(R.string.recent_movements)) }
        if (balance)
            item {
                Choices(HistoryFilter.entries.toList(), filter, { filter = it }, { label(it.name) })
            }
        if (rows.isEmpty()) item { Empty(s(R.string.period_empty)) }
        items(rows, key = { it.id }) { entry ->
            val title =
                entry.movement?.concept ?: s(R.string.sale) + " · " + entry.sale!!.id.take(8)
            val category =
                entry.movement?.let { label(it.category) }
                    ?: if (entry.void) s(R.string.voided) else s(R.string.point_of_sale)
            OutlinedCard(
                onClick = {
                    if (entry.sale == null) detail = entry
                    else
                        vm.act {
                            lines = details(entry.sale.id)
                            detail = entry
                        }
                }
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (entry.void) "⊘" else if (entry.outgoing) "↘" else "↗",
                            Modifier.padding(end = 10.dp),
                            fontSize = 23.sp,
                        )
                        Column(Modifier.weight(1f)) {
                            Section(title)
                            Muted(category + " · " + dateTime(entry.date))
                        }
                    }
                    Text(
                        (if (entry.outgoing) "− " else "+ ") + Money.format(entry.amount, code),
                        color =
                            if (entry.outgoing) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMedium.merge(cashStyle),
                    )
                }
            }
        }
    }
    detail?.let { e ->
        Sheet(s(R.string.movement_detail), { detail = null }) {
            Section(e.movement?.concept ?: s(R.string.sale))
            Text(dateTime(e.date))
            Metric(s(R.string.amount), Money.format(e.amount, code))
            e.sale?.let { sale ->
                Text(if (e.void) s(R.string.sale_voided) else s(R.string.sale_recorded))
                lines.forEach { l ->
                    Text(
                        l.name +
                            " · " +
                            l.quantity +
                            " × " +
                            Money.format(l.price, code) +
                            " = " +
                            Money.format(l.subtotal, code)
                    )
                }
                if (sale.note.isNotBlank()) Text(sale.note)
                if (!e.void)
                    OutlinedButton({
                        remove = e
                        detail = null
                    }) {
                        Text(s(R.string.void_sale))
                    }
            }
            e.movement?.let { m ->
                Text(label(m.category))
                if (m.note.isNotBlank()) Text(m.note)
                Button({
                    editing = m
                    detail = null
                }) {
                    Text(s(R.string.edit_movement))
                }
                OutlinedButton({
                    remove = e
                    detail = null
                }) {
                    Text(s(R.string.delete_movement))
                }
            }
        }
    }
    editing?.let { m -> MovementForm(b, vm, m, m.type == MovementType.EXTRA) { editing = null } }
    remove?.let { e ->
        Confirm(
            if (e.sale != null) s(R.string.void_sale_question)
            else s(R.string.delete_movement_question),
            if (e.sale != null) s(R.string.void_sale_effect)
            else s(R.string.delete_movement_effect),
            if (e.sale != null) s(R.string.void_action) else s(R.string.delete),
            { remove = null },
        ) {
            vm.act(R.string.history_updated, { remove = null }) {
                if (e.sale != null) voidSale(e.sale.id) else deleteMovement(e.movement!!.id)
            }
        }
    }
}

@Composable
private fun DailyChart(days: List<DailyTotals>, code: String) {
    var selected by rememberSaveable { mutableIntStateOf(5) }
    val max = days.maxOf { maxOf(it.income, it.expenses) }.coerceAtLeast(1)
    val income = MaterialTheme.colorScheme.primary
    val expense = MaterialTheme.colorScheme.error
    OutlinedCard {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Section(s(R.string.last_six_days))
            Row {
                Text("▮ " + s(R.string.income), color = income)
                Spacer(Modifier.width(16.dp))
                Text("▮ " + s(R.string.outflows), color = expense)
            }
            Row(Modifier.fillMaxWidth()) {
                days.forEachIndexed { i, d ->
                    val desc =
                        d.day.toString() +
                            " · " +
                            s(R.string.income) +
                            " " +
                            Money.format(d.income, code) +
                            " · " +
                            s(R.string.outflows) +
                            " " +
                            Money.format(d.expenses, code)
                    Column(
                        Modifier.weight(1f)
                            .clickable { selected = i }
                            .background(
                                if (selected == i) MaterialTheme.colorScheme.surfaceContainer
                                else Color.Transparent
                            )
                            .semantics { contentDescription = desc },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Canvas(Modifier.fillMaxWidth().height(90.dp).padding(4.dp)) {
                            fun bar(value: Long, x: Float, color: Color) {
                                val ratio =
                                    BigDecimal.valueOf(value)
                                        .divide(BigDecimal.valueOf(max), 6, RoundingMode.HALF_UP)
                                        .toFloat()
                                val h = size.height * ratio
                                drawRect(
                                    color,
                                    Offset(size.width * x, size.height - h),
                                    Size(size.width * .26f, h),
                                )
                            }
                            bar(d.income, .20f, income)
                            bar(d.expenses, .54f, expense)
                        }
                        Text(
                            d.day.format(DateTimeFormatter.ofPattern("dd/MM")),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
            val d = days[selected]
            Muted(
                d.day.toString() +
                    " · ↑ " +
                    Money.format(d.income, code) +
                    " · ↓ " +
                    Money.format(d.expenses, code)
            )
        }
    }
}
