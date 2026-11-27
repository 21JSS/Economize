package com.economize.pos.feature.sales

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.economize.pos.*
import com.economize.pos.R
import com.economize.pos.data.*
import com.economize.pos.domain.*
import com.economize.pos.ui.*

@Composable
fun SalesScreen(b: Business, vm: BusinessViewModel, income: () -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var cart by rememberSaveable { mutableStateOf(false) }
    var clear by rememberSaveable { mutableStateOf(false) }
    var checkout by remember { mutableStateOf<Quote?>(null) }
    val ledger = b.ledger
    val code = b.profile.currency
    val quote = remember(ledger) { ledger.quote }
    val quantities = remember(ledger.cart) { ledger.cart.associate { it.productId to it.quantity } }
    val products =
        remember(ledger.products, search, category) {
            ledger.products.filter {
                it.active &&
                    it.name.contains(search.trim(), true) &&
                    (category == null || category == it.categoryId)
            }
        }
    Column(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            GridCells.Adaptive(145.dp),
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { Title(s(R.string.point_of_sale)) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Field(search, { search = it }, s(R.string.search_product))
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                CategoryFilter(ledger.categories, category) { category = it }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                TextButton(income) { Text(s(R.string.record_extra_income)) }
            }
            if (products.isEmpty())
                item(span = { GridItemSpan(maxLineSpan) }) { Empty(s(R.string.pos_empty)) }
            items(products, key = { it.id }) { p ->
                val count = quantities[p.id] ?: 0
                OutlinedCard(
                    onClick = { vm.changeQuantity(p.id, 1) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(p.icon, Modifier.padding(9.dp), fontSize = 24.sp)
                        }
                        Section(p.name)
                        Text(
                            Money.format(p.price, code),
                            style = MaterialTheme.typography.bodyMedium.merge(cashStyle),
                        )
                        if (count > 0)
                            Stepper(
                                count,
                                p.name,
                                { vm.changeQuantity(p.id, -1) },
                                { vm.changeQuantity(p.id, 1) },
                            )
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.primaryContainer, tonalElevation = 4.dp) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f).clickable { cart = true }.heightIn(min = 48.dp)) {
                    Text(
                        s(R.string.cart) + " · " + quote.count,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        Money.format(quote.total, code),
                        style = MaterialTheme.typography.titleMedium.merge(cashStyle),
                    )
                }
                Button({ checkout = quote }, enabled = quote.count > 0) {
                    Text(s(R.string.charge_sale))
                }
            }
        }
    }
    if (cart)
        Sheet(s(R.string.cart), { cart = false }) {
            if (quote.count == 0) Empty(s(R.string.cart_empty))
            quote.lines.forEach { l ->
                Column {
                    Section(l.name)
                    Muted(
                        Money.format(l.price, code) +
                            " × " +
                            l.quantity +
                            " = " +
                            Money.format(l.subtotal, code)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Stepper(
                            l.quantity,
                            l.name,
                            { vm.changeQuantity(l.id, -1) },
                            { vm.changeQuantity(l.id, 1) },
                        )
                        TextButton({ vm.changeQuantity(l.id, null) }) { Text(s(R.string.remove)) }
                    }
                }
            }
            if (quote.count > 0) {
                Metric(s(R.string.total), Money.format(quote.total, code))
                OutlinedButton({ clear = true }) { Text(s(R.string.clear_cart)) }
                Button({
                    cart = false
                    checkout = quote
                }) {
                    Text(s(R.string.charge_sale))
                }
            }
        }
    if (clear)
        Confirm(
            s(R.string.clear_cart_question),
            s(R.string.clear_cart_effect),
            s(R.string.clear),
            { clear = false },
        ) {
            vm.act(done = { clear = false }) { emptyCart() }
        }
    checkout?.let { q ->
        val receiptId = remember(q) { newId() }
        Sheet(s(R.string.sale_summary), { checkout = null }) {
            q.lines.forEach { l ->
                Section(l.name)
                Muted(
                    "${l.quantity} × ${Money.format(l.price, code)} · ${Money.format(l.subtotal, code)}"
                )
            }
            HorizontalDivider()
            Metric(s(R.string.item_count), q.count.toString())
            Metric(s(R.string.amount_due), Money.format(q.total, code))
            Button(
                { vm.act(R.string.sale_recorded, { checkout = null }) { checkout(q, receiptId) } },
                Modifier.fillMaxWidth(),
            ) {
                Text(s(R.string.confirm_charge))
            }
        }
    }
}

@Composable
private fun Stepper(count: Int, name: String, minus: () -> Unit, plus: () -> Unit) {
    val less = s(R.string.decrease_quantity) + " · " + name
    val more = s(R.string.increase_quantity) + " · " + name
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(minus, Modifier.semantics { contentDescription = less }) {
            Text("−", fontSize = 22.sp)
        }
        Text(count.toString(), style = MaterialTheme.typography.titleMedium)
        IconButton(plus, Modifier.semantics { contentDescription = more }) {
            Icon(Icons.Default.Add, null)
        }
    }
}
