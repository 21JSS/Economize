package com.economize.pos.data

import androidx.room.*
import com.economize.pos.domain.*
import java.util.UUID
import kotlinx.serialization.Serializable

fun newId(): String = UUID.randomUUID().toString()

@Serializable
@Entity(tableName = "categories", indices = [Index("name", unique = true)])
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String = "▤",
    val position: Int = 0,
)

@Serializable
@Entity(
    tableName = "products",
    indices = [Index("categoryId")],
    foreignKeys =
        [
            ForeignKey(
                entity = CategoryEntity::class,
                parentColumns = ["id"],
                childColumns = ["categoryId"],
                onDelete = ForeignKey.SET_NULL,
            )
        ],
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val categoryId: String?,
    val price: Long,
    val cost: Long?,
    val icon: String,
    val active: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
@Entity(tableName = "sales", indices = [Index("date")])
data class SaleEntity(
    @PrimaryKey val id: String,
    val date: Long,
    override val total: Long,
    override val cost: Long?,
    val count: Int,
    override val status: SaleStatus,
    val note: String = "",
) : Receipt

@Serializable
@Entity(
    tableName = "items",
    indices = [Index("saleId"), Index("productId")],
    foreignKeys =
        [
            ForeignKey(
                entity = SaleEntity::class,
                parentColumns = ["id"],
                childColumns = ["saleId"],
                onDelete = ForeignKey.CASCADE,
            ),
            ForeignKey(
                entity = ProductEntity::class,
                parentColumns = ["id"],
                childColumns = ["productId"],
                onDelete = ForeignKey.SET_NULL,
            ),
        ],
)
data class SaleItemEntity(
    @PrimaryKey val id: String,
    val saleId: String,
    val productId: String?,
    val name: String,
    val quantity: Int,
    val price: Long,
    val cost: Long?,
    val subtotal: Long,
)

@Serializable
@Entity(tableName = "movements", indices = [Index("date")])
data class FinancialMovementEntity(
    @PrimaryKey val id: String,
    override val type: MovementType,
    val concept: String,
    override val amount: Long,
    val category: String,
    val date: Long,
    val note: String,
    val createdAt: Long,
) : CashEntry

@Serializable
@Entity(
    tableName = "cart",
    foreignKeys =
        [
            ForeignKey(
                entity = ProductEntity::class,
                parentColumns = ["id"],
                childColumns = ["productId"],
                onDelete = ForeignKey.CASCADE,
            )
        ],
)
data class CartEntry(@PrimaryKey val productId: String, val quantity: Int)

// Durable handoff between Room's transaction and the atomic DataStore file.
@Entity(tableName = "pending_profile")
data class PendingProfile(@PrimaryKey val slot: Int = 1, val json: String)

@Serializable
data class BusinessProfile(
    val name: String = "",
    val trade: String = "",
    val currency: String = "MXN",
    val symbol: String = "$",
    val seed: String = "#087F5B",
    val appearance: String = "system",
    val template: String = "blank",
    val logo: String? = null,
    val configured: Boolean = false,
    val showChart: Boolean = true,
)

@Serializable
data class Archive(
    val version: Int,
    val profile: BusinessProfile,
    val categories: List<CategoryEntity>,
    val products: List<ProductEntity>,
    val sales: List<SaleEntity>,
    val items: List<SaleItemEntity>,
    val movements: List<FinancialMovementEntity>,
    val cart: List<CartEntry>,
)

data class Ledger(
    val categories: List<CategoryEntity>,
    val products: List<ProductEntity>,
    val sales: List<SaleEntity>,
    val movements: List<FinancialMovementEntity>,
    val cart: List<CartEntry>,
) {
    val quote: Quote
        get() {
            val catalog = products.associateBy { it.id }
            return Quote(
                cart.map { row ->
                    val p = catalog.getValue(row.productId)
                    CartLine(p.id, p.name, p.price, p.cost, row.quantity)
                }
            )
        }

    val currencyLocked
        get() = products.isNotEmpty() || sales.isNotEmpty() || movements.isNotEmpty()
}
