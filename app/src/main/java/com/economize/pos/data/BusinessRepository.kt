package com.economize.pos.data

import androidx.room.withTransaction
import com.economize.pos.domain.*
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

data class Business(val profile: BusinessProfile, val ledger: Ledger)

interface BusinessRepository {
    val changes: Flow<Business>

    suspend fun profile(profile: BusinessProfile)

    suspend fun category(row: CategoryEntity)

    suspend fun product(row: ProductEntity)

    suspend fun movement(row: FinancialMovementEntity)

    suspend fun deleteProduct(id: String)

    suspend fun deleteCategory(id: String)

    suspend fun deleteMovement(id: String)

    suspend fun quantity(id: String, delta: Int?)

    suspend fun emptyCart()

    suspend fun checkout(expected: Quote, receiptId: String)

    suspend fun voidSale(id: String)

    suspend fun details(id: String): List<SaleItemEntity>

    suspend fun archive(): Archive

    suspend fun restore(archive: Archive)
}

@Singleton
class LocalBusiness
@Inject
constructor(private val db: StoreDatabase, private val preferences: ProfileStore) :
    BusinessRepository {
    private val dao = db.store()
    private val gate = Mutex()

    private suspend fun recover() {
        dao.pending()?.let {
            preferences.write(Json.decodeFromString(it.json))
            dao.clearPending()
        }
    }

    private suspend fun <T> access(action: suspend () -> T): T =
        withContext(Dispatchers.IO) {
            gate.withLock {
                recover()
                action()
            }
        }

    override val changes: Flow<Business> =
        flow {
                var previous: Business? = null
                db.invalidationTracker
                    .createFlow(
                        "categories",
                        "products",
                        "sales",
                        "movements",
                        "cart",
                        "pending_profile",
                    )
                    .collect { changed ->
                        val last = previous
                        val snapshot = access {
                            val profile =
                                if (last == null || "pending_profile" in changed)
                                    preferences.profile.first()
                                else last.profile
                            val ledger =
                                db.withTransaction {
                                    val old = last?.ledger
                                    Ledger(
                                        if (old == null || "categories" in changed) dao.categories()
                                        else old.categories,
                                        if (
                                            old == null ||
                                                "products" in changed ||
                                                "cart" in changed
                                        )
                                            dao.products()
                                        else old.products,
                                        if (old == null || "sales" in changed) dao.sales()
                                        else old.sales,
                                        if (old == null || "movements" in changed) dao.movements()
                                        else old.movements,
                                        if (
                                            old == null ||
                                                "cart" in changed ||
                                                "products" in changed
                                        )
                                            dao.cart()
                                        else old.cart,
                                    )
                                }
                            Business(profile, ledger)
                        }
                        previous = snapshot
                        emit(snapshot)
                    }
            }
            .distinctUntilChanged()

    override suspend fun profile(profile: BusinessProfile) = access {
        validate(profile)
        val previous = preferences.profile.first()
        db.withTransaction {
            if (profile.currency != previous.currency) require(!dao.hasAmounts())
            if (previous.template != profile.template || !previous.configured)
                seed(profile.template)
            dao.save(PendingProfile(json = Json.encodeToString(profile)))
        }
        recover()
    }

    private suspend fun seed(template: String) {
        val examples =
            when (template) {
                "coffee" ->
                    listOf(Triple("Café", "Americano", "☕"), Triple("Panadería", "Croissant", "🍞"))
                "tacos" ->
                    listOf(
                        Triple("Tacos", "Taco al pastor", "🌮"),
                        Triple("Bebidas", "Agua fresca", "🥤"),
                    )
                "restaurant" ->
                    listOf(
                        Triple("Platos", "Ensalada de la casa", "🥗"),
                        Triple("Postres", "Pastel del día", "🍰"),
                    )
                "boutique" ->
                    listOf(
                        Triple("Ropa", "Camiseta básica", "👕"),
                        Triple("Accesorios", "Bolsa de tela", "🛍"),
                    )
                else -> emptyList()
            }
        val now = System.currentTimeMillis()
        examples.forEachIndexed { i, (group, name, icon) ->
            val category =
                dao.categories().find { it.name == group }
                    ?: CategoryEntity(newId(), group, icon, dao.categories().size).also {
                        dao.save(it)
                    }
            val id = "template-$template-$i"
            if (dao.products().none { it.id == id })
                dao.save(
                    ProductEntity(
                        id,
                        name,
                        "",
                        category.id,
                        if (i == 0) 3500 else 2500,
                        null,
                        icon,
                        true,
                        now,
                        now,
                    )
                )
        }
    }

    override suspend fun category(row: CategoryEntity) = access {
        validate(row)
        dao.save(row)
    }

    override suspend fun product(row: ProductEntity) = access {
        validate(row)
        db.withTransaction {
            dao.save(row)
            if (!row.active) dao.dropCart(row.id)
        }
    }

    override suspend fun movement(row: FinancialMovementEntity) = access {
        validate(row)
        dao.save(row)
    }

    override suspend fun deleteProduct(id: String) = access { dao.deleteProduct(id) }

    override suspend fun deleteCategory(id: String) = access { dao.deleteCategory(id) }

    override suspend fun deleteMovement(id: String) = access { dao.deleteMovement(id) }

    override suspend fun quantity(id: String, delta: Int?) = access {
        db.withTransaction {
            require(dao.active(id) == true)
            val old = dao.quantity(id) ?: 0
            val count = if (delta == null) 0 else Math.addExact(old, delta)
            require(count <= 9999)
            if (count < 1) dao.dropCart(id) else dao.save(CartEntry(id, count))
        }
    }

    override suspend fun emptyCart() = access { dao.clearCart() }

    override suspend fun checkout(expected: Quote, receiptId: String) = access {
        db.withTransaction {
            val q = Quote(dao.cartLines())
            require(q.lines.isNotEmpty() && q == expected)
            val sale =
                SaleEntity(
                    receiptId,
                    System.currentTimeMillis(),
                    q.total,
                    q.cost,
                    q.count,
                    SaleStatus.RECORDED,
                )
            dao.insert(sale)
            dao.insertItems(
                q.lines.map {
                    SaleItemEntity(
                        newId(),
                        sale.id,
                        it.id,
                        it.name,
                        it.quantity,
                        it.price,
                        it.cost,
                        it.subtotal,
                    )
                }
            )
            dao.clearCart()
        }
    }

    override suspend fun voidSale(id: String) = access { require(dao.voidSale(id) == 1) }

    override suspend fun details(id: String) = access { dao.saleItems(id) }

    override suspend fun archive() = access {
        val profile = preferences.profile.first()
        db.withTransaction {
            Archive(
                1,
                profile,
                dao.categories(),
                dao.products(),
                dao.sales(),
                dao.items(),
                dao.movements(),
                dao.cart(),
            )
        }
    }

    override suspend fun restore(archive: Archive) = access {
        validateArchive(archive)
        archive.profile.logo?.let { Logo.decode(it).recycle() }
        db.withTransaction {
            dao.clearSales()
            dao.clearMovements()
            dao.clearProducts()
            dao.clearCategories()
            archive.categories.forEach { dao.save(it) }
            archive.products.forEach { dao.save(it) }
            archive.sales.forEach { dao.insert(it) }
            dao.insertItems(archive.items)
            archive.movements.forEach { dao.save(it) }
            archive.cart.forEach { dao.save(it) }
            dao.save(PendingProfile(json = Json.encodeToString(archive.profile)))
        }
        recover()
    }
}
