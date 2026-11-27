package com.economize.pos.data

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Dao
interface StoreDao {
    @Query("SELECT * FROM categories ORDER BY position, name")
    suspend fun categories(): List<CategoryEntity>

    @Query("SELECT * FROM products ORDER BY name COLLATE NOCASE, id")
    suspend fun products(): List<ProductEntity>

    @Query("SELECT * FROM sales ORDER BY date DESC, id") suspend fun sales(): List<SaleEntity>

    @Query("SELECT * FROM movements ORDER BY date DESC, id")
    suspend fun movements(): List<FinancialMovementEntity>

    @Query("SELECT * FROM cart ORDER BY productId") suspend fun cart(): List<CartEntry>

    @Query("SELECT active FROM products WHERE id=:id") suspend fun active(id: String): Boolean?

    @Query("SELECT quantity FROM cart WHERE productId=:id") suspend fun quantity(id: String): Int?

    @Query(
        "SELECT p.id, p.name, p.price, p.cost, c.quantity FROM cart c JOIN products p ON c.productId=p.id ORDER BY p.id"
    )
    suspend fun cartLines(): List<com.economize.pos.domain.CartLine>

    @Query(
        "SELECT EXISTS(SELECT id FROM products) OR EXISTS(SELECT id FROM sales) OR EXISTS(SELECT id FROM movements)"
    )
    suspend fun hasAmounts(): Boolean

    @Query("SELECT * FROM items ORDER BY saleId, id") suspend fun items(): List<SaleItemEntity>

    @Query("SELECT * FROM items WHERE saleId=:id ORDER BY name")
    suspend fun saleItems(id: String): List<SaleItemEntity>

    @Query("SELECT * FROM pending_profile WHERE slot=1") suspend fun pending(): PendingProfile?

    @Upsert suspend fun save(row: CategoryEntity)

    @Upsert suspend fun save(row: ProductEntity)

    @Upsert suspend fun save(row: FinancialMovementEntity)

    @Upsert suspend fun save(row: CartEntry)

    @Upsert suspend fun save(row: PendingProfile)

    @Insert suspend fun insert(row: SaleEntity)

    @Insert suspend fun insertItems(rows: List<SaleItemEntity>)

    @Query("DELETE FROM products WHERE id=:id") suspend fun deleteProduct(id: String)

    @Query("DELETE FROM categories WHERE id=:id") suspend fun deleteCategory(id: String)

    @Query("DELETE FROM movements WHERE id=:id") suspend fun deleteMovement(id: String)

    @Query("DELETE FROM cart WHERE productId=:id") suspend fun dropCart(id: String)

    @Query("DELETE FROM cart") suspend fun clearCart()

    @Query("UPDATE sales SET status='VOID' WHERE id=:id AND status='RECORDED'")
    suspend fun voidSale(id: String): Int

    @Query("DELETE FROM pending_profile") suspend fun clearPending()

    @Query("DELETE FROM sales") suspend fun clearSales()

    @Query("DELETE FROM products") suspend fun clearProducts()

    @Query("DELETE FROM categories") suspend fun clearCategories()

    @Query("DELETE FROM movements") suspend fun clearMovements()

    @Transaction
    suspend fun ledger() = Ledger(categories(), products(), sales(), movements(), cart())
}

@Database(
    entities =
        [
            CategoryEntity::class,
            ProductEntity::class,
            SaleEntity::class,
            SaleItemEntity::class,
            FinancialMovementEntity::class,
            CartEntry::class,
            PendingProfile::class,
        ],
    version = 2,
    exportSchema = true,
)
abstract class StoreDatabase : RoomDatabase() {
    abstract fun store(): StoreDao

    companion object {
        val FROM_1 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS pending_profile (slot INTEGER NOT NULL, json TEXT NOT NULL, PRIMARY KEY(slot))"
                    )
                }
            }
    }
}
