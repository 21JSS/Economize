package com.economize.pos.data

import com.economize.pos.domain.*

val expenseGroups =
    linkedMapOf(
        "supplies" to MovementType.SUPPLIES,
        "packaging" to MovementType.SUPPLIES,
        "operation" to MovementType.OPERATING,
        "equipment" to MovementType.EQUIPMENT,
        "services" to MovementType.OPERATING,
        "transport" to MovementType.OPERATING,
        "investment" to MovementType.EQUIPMENT,
        "other" to MovementType.OTHER,
    )
val incomeGroups = listOf("extra", "direct", "order", "other_income")
val templates = listOf("blank", "coffee", "tacos", "restaurant", "boutique")
val appearances = listOf("system", "light", "dark")
val productIcons = listOf("▦", "☕", "🌮", "🥗", "🥤", "🍞", "👕", "🛍", "🍰", "🍽")

private fun validId(value: String) = value.isNotBlank() && value.length <= 128

fun validate(profile: BusinessProfile) {
    require(profile.name.isNotBlank() && profile.name.length <= 100 && profile.trade.length <= 140)
    require(
        profile.currency in currencySymbols && profile.symbol == currencySymbols[profile.currency]
    )
    require(
        profile.seed.matches(Regex("#[0-9a-fA-F]{6}")) &&
            profile.template in templates &&
            profile.appearance in appearances
    )
    require(profile.configured)
}

fun validate(c: CategoryEntity) {
    require(
        validId(c.id) &&
            c.name.isNotBlank() &&
            c.name.length <= 100 &&
            c.icon.length <= 16 &&
            c.position >= 0
    )
}

fun validate(p: ProductEntity) {
    require(
        validId(p.id) &&
            p.name.isNotBlank() &&
            p.name.length <= 120 &&
            p.description.length <= 2000 &&
            p.icon.length <= 16
    )
    require(p.price in 1..Money.MAX_INPUT && (p.cost == null || p.cost in 0..Money.MAX_INPUT))
    require(p.updatedAt >= p.createdAt)
}

fun validate(m: FinancialMovementEntity) {
    require(
        validId(m.id) &&
            m.concept.isNotBlank() &&
            m.concept.length <= 140 &&
            m.note.length <= 2000 &&
            m.amount in 1..Money.MAX_INPUT
    )
    require(
        if (m.type == MovementType.EXTRA) m.category in incomeGroups
        else expenseGroups[m.category] == m.type
    )
}

private fun <T> ids(rows: List<T>, get: (T) -> String) =
    rows.map(get).toSet().also { require(it.size == rows.size && it.all(::validId)) }

fun validateArchive(a: Archive) {
    require(a.version == 1)
    validate(a.profile)
    val categories = ids(a.categories) { it.id }
    val products = ids(a.products) { it.id }
    val sales = ids(a.sales) { it.id }
    ids(a.movements) { it.id }
    ids(a.items) { it.id }
    ids(a.cart) { it.productId }
    require(a.categories.map { it.name }.distinct().size == categories.size)
    a.categories.forEach(::validate)
    a.products.forEach {
        validate(it)
        require(it.categoryId == null || it.categoryId in categories)
    }
    a.movements.forEach(::validate)
    a.items.forEach {
        require(it.saleId in sales && (it.productId == null || it.productId in products))
        require(it.name.isNotBlank() && it.name.length <= 120)
    }
    val bySale = a.items.groupBy { it.saleId }
    a.sales.forEach { sale ->
        val rows = bySale[sale.id].orEmpty()
        require(rows.isNotEmpty() && sale.note.length <= 2000)
        val q =
            Quote(
                rows.map { row ->
                    CartLine(row.id, row.name, row.price, row.cost, row.quantity).also {
                        require(it.subtotal == row.subtotal)
                    }
                }
            )
        require(q.total == sale.total && q.cost == sale.cost && q.count == sale.count)
    }
    val active = a.products.filter { it.active }.map { it.id }.toSet()
    require(a.cart.all { it.productId in active && it.quantity in 1..9999 })
    Ledger(a.categories, a.products, a.sales, a.movements, a.cart).quote
    summarize(a.sales, a.movements)
}
