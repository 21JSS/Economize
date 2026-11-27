package com.economize.pos.feature.catalog

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*
import com.economize.pos.*
import com.economize.pos.R
import com.economize.pos.data.*
import com.economize.pos.domain.*
import com.economize.pos.ui.*

@Composable
fun CatalogScreen(b: Business, vm: BusinessViewModel) {
    val ledger = b.ledger
    val code = b.profile.currency
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    var active by rememberSaveable { mutableIntStateOf(0) }
    var edit by rememberSaveable { mutableStateOf<String?>(null) }
    var categories by rememberSaveable { mutableStateOf(false) }
    var deletion by remember { mutableStateOf<ProductEntity?>(null) }
    val rows =
        remember(ledger.products, query, group, active) {
            ledger.products.filter {
                it.name.contains(query.trim(), true) &&
                    (group == null || group == it.categoryId) &&
                    (active == 0 || it.active == (active == 1))
            }
        }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Title(s(R.string.product_catalog)) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ edit = "" }) { Text(s(R.string.new_product)) }
                OutlinedButton({ categories = true }) { Text(s(R.string.categories)) }
            }
        }
        item { Field(query, { query = it }, s(R.string.search_by_name)) }
        item { CategoryFilter(ledger.categories, group) { group = it } }
        item {
            Choices(listOf(0, 1, 2), active, { active = it }) {
                listOf(
                    s(R.string.all_items),
                    s(R.string.active_products),
                    s(R.string.inactive_products),
                )[it]
            }
        }
        if (rows.isEmpty()) item { Empty(s(R.string.catalog_empty)) }
        items(rows, key = { it.id }) { p ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.icon, Modifier.padding(end = 10.dp), fontSize = 26.sp)
                        Column(Modifier.weight(1f)) {
                            Section(p.name)
                            Muted(
                                ledger.categories.find { it.id == p.categoryId }?.name
                                    ?: s(R.string.uncategorized)
                            )
                        }
                        Text(
                            if (p.active) s(R.string.active) else s(R.string.paused),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Metric(s(R.string.price), Money.format(p.price, code))
                    Muted(
                        s(R.string.unit_cost) +
                            " · " +
                            (p.cost?.let { Money.format(it, code) } ?: s(R.string.unrecorded))
                    )
                    Muted(
                        s(R.string.unit_profit) +
                            " · " +
                            (Money.unitProfit(p.price, p.cost)?.let { Money.format(it, code) }
                                ?: s(R.string.incomplete_information))
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        TextButton({ edit = p.id }) { Text(s(R.string.edit)) }
                        TextButton({
                            vm.act {
                                product(
                                    p.copy(
                                        active = !p.active,
                                        updatedAt = System.currentTimeMillis(),
                                    )
                                )
                            }
                        }) {
                            Text(if (p.active) s(R.string.pause) else s(R.string.activate))
                        }
                        TextButton({ deletion = p }) { Text(s(R.string.delete)) }
                    }
                }
            }
        }
    }
    edit?.let { key -> ProductForm(ledger.products.find { it.id == key }, b, vm) { edit = null } }
    if (categories) CategoryManager(ledger.categories, vm) { categories = false }
    deletion?.let { p ->
        Confirm(
            s(R.string.delete_product_question),
            p.name + " · " + s(R.string.product_history_preserved),
            s(R.string.delete),
            { deletion = null },
        ) {
            vm.act(R.string.product_deleted, { deletion = null }) { deleteProduct(p.id) }
        }
    }
}

@Composable
private fun ProductForm(
    p: ProductEntity?,
    b: Business,
    vm: BusinessViewModel,
    dismiss: () -> Unit,
) {
    val id = rememberSaveable { p?.id ?: newId() }
    var name by rememberSaveable { mutableStateOf(p?.name.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(p?.description.orEmpty()) }
    var price by rememberSaveable { mutableStateOf(p?.price?.let(Money::edit).orEmpty()) }
    var cost by rememberSaveable { mutableStateOf(p?.cost?.let(Money::edit).orEmpty()) }
    var group by rememberSaveable { mutableStateOf(p?.categoryId) }
    var icon by rememberSaveable { mutableStateOf(p?.icon ?: productIcons.first()) }
    var active by rememberSaveable { mutableStateOf(p?.active ?: true) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val parsedPrice = Money.parse(price)
    val parsedCost = Money.parse(cost, true)
    Sheet(if (p == null) s(R.string.new_product) else s(R.string.edit_product), dismiss) {
        Field(
            name,
            { name = it.take(120) },
            s(R.string.product_name),
            error = if (attempted && name.isBlank()) s(R.string.name_required) else null,
        )
        Field(
            description,
            { description = it.take(2000) },
            s(R.string.optional_description),
            multi = true,
        )
        Section(s(R.string.category))
        Choices(listOf(null) + b.ledger.categories.map { it.id }, group, { group = it }) { k ->
            b.ledger.categories.find { it.id == k }?.name ?: s(R.string.uncategorized)
        }
        Field(
            price,
            { price = it },
            s(R.string.sale_price),
            true,
            if ((attempted || price.isNotEmpty()) && parsedPrice == null)
                s(R.string.positive_amount_required)
            else null,
        )
        Field(
            cost,
            { cost = it },
            s(R.string.optional_unit_cost),
            true,
            if (cost.isNotBlank() && parsedCost == null) s(R.string.valid_cost_required) else null,
        )
        Money.unitProfit(parsedPrice, parsedCost)?.let {
            Metric(s(R.string.unit_profit), Money.format(it, b.profile.currency))
        }
        Section(s(R.string.icon))
        Choices(productIcons, icon, { icon = it }, { it })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s(R.string.product_active), Modifier.weight(1f))
            Switch(active, { active = it })
        }
        Button(
            {
                attempted = true
                if (
                    name.isNotBlank() &&
                        parsedPrice != null &&
                        (cost.isBlank() || parsedCost != null)
                ) {
                    val now = System.currentTimeMillis()
                    val row =
                        ProductEntity(
                            id,
                            name.trim(),
                            description.trim(),
                            group,
                            parsedPrice,
                            parsedCost,
                            icon,
                            active,
                            p?.createdAt ?: now,
                            now,
                        )
                    vm.act(R.string.product_saved, dismiss) { product(row) }
                }
            },
            Modifier.fillMaxWidth(),
        ) {
            Text(s(R.string.save_product))
        }
    }
}

@Composable
private fun CategoryManager(
    groups: List<CategoryEntity>,
    vm: BusinessViewModel,
    dismiss: () -> Unit,
) {
    var id by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var icon by rememberSaveable { mutableStateOf("▤") }
    var remove by remember { mutableStateOf<CategoryEntity?>(null) }
    val duplicate = groups.any { it.id != id && it.name.equals(name.trim(), true) }
    Sheet(s(R.string.categories), dismiss) {
        groups.forEach { row ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(row.icon + "  " + row.name, Modifier.weight(1f))
                TextButton({
                    id = row.id
                    name = row.name
                    icon = row.icon
                }) {
                    Text(s(R.string.edit))
                }
                TextButton({ remove = row }) { Text(s(R.string.delete)) }
            }
        }
        Section(if (id == null) s(R.string.new_category) else s(R.string.edit_category))
        Field(
            name,
            { name = it.take(100) },
            s(R.string.category_name),
            error = if (duplicate) s(R.string.name_taken) else null,
        )
        Choices(listOf("▤") + productIcons, icon, { icon = it }, { it })
        Button(
            {
                val row =
                    CategoryEntity(
                        id ?: newId(),
                        name.trim(),
                        icon,
                        groups.find { it.id == id }?.position ?: groups.size,
                    )
                vm.act(
                    R.string.category_saved,
                    {
                        name = ""
                        id = null
                        icon = "▤"
                    },
                ) {
                    category(row)
                }
            },
            enabled = name.isNotBlank() && !duplicate,
        ) {
            Text(s(R.string.save_category))
        }
        remove?.let { row ->
            Confirm(
                s(R.string.delete_category_question),
                row.name + " · " + s(R.string.category_removal_effect),
                s(R.string.delete),
                { remove = null },
            ) {
                vm.act(
                    done = {
                        remove = null
                        if (id == row.id) {
                            id = null
                            name = ""
                        }
                    }
                ) {
                    deleteCategory(row.id)
                }
            }
        }
    }
}
