package com.economize.pos

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.economize.pos.data.*
import com.economize.pos.domain.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import org.junit.*
import org.junit.Assert.*

class StoreFixture {
    val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val file = File(context.cacheDir, "test-${newId()}.preferences_pb")
    val store = ProfileStore(PreferenceDataStoreFactory.create(scope = scope) { file })
    val db = Room.inMemoryDatabaseBuilder(context, StoreDatabase::class.java).build()
    val repo = LocalBusiness(db, store)
    val profile = BusinessProfile(name = "Tienda", configured = true)
    val product = ProductEntity("p", "Café", "", "g", 5500, 2200, "☕", true, 1, 1)

    suspend fun seed() {
        repo.profile(profile)
        repo.category(CategoryEntity("g", "Bebidas"))
        repo.product(product)
    }

    fun close() {
        db.close()
        scope.cancel()
        file.delete()
    }
}

class StoreIntegrationTest {
    private lateinit var f: StoreFixture

    @Before
    fun setup() {
        f = StoreFixture()
    }

    @After
    fun teardown() {
        f.close()
    }

    @Test
    fun saleAndHistorySurviveCatalogChanges() = runBlocking {
        f.seed()
        f.repo.quantity("p", 2)
        val quote = f.db.store().ledger().quote
        f.repo.checkout(quote, "sale")
        assertTrue(f.db.store().cart().isEmpty())
        f.repo.product(f.product.copy(price = 6000, updatedAt = 2))
        f.repo.deleteCategory("g")
        assertNull(f.db.store().products().single().categoryId)
        f.repo.deleteProduct("p")
        val line = f.repo.details("sale").single()
        assertNull(line.productId)
        assertEquals(5500L, line.price)
        assertEquals("Café", line.name)
        f.repo.voidSale("sale")
        assertEquals(SaleStatus.VOID, f.db.store().sales().single().status)
        assertEquals(0L, summarize(f.db.store().sales(), emptyList()).balance)
    }

    @Test
    fun failedOrRepeatedCheckoutPreservesCartAndPreventsDuplicates() = runBlocking {
        f.seed()
        f.repo.quantity("p", 1)
        val quote = f.db.store().ledger().quote
        f.repo.product(f.product.copy(price = 4400))
        assertTrue(runCatching { f.repo.checkout(quote, "old") }.isFailure)
        assertEquals(1, f.db.store().cart().single().quantity)
        val current = f.db.store().ledger().quote
        val attempts =
            List(2) {
                    async(Dispatchers.IO) {
                        runCatching { f.repo.checkout(current, "same") }.isSuccess
                    }
                }
                .awaitAll()
        assertEquals(1, attempts.count { it })
        assertEquals(1, f.db.store().items().size)
        f.repo.quantity("p", 1)
        assertTrue(runCatching { f.repo.checkout(current, "same") }.isFailure)
        assertEquals(1, f.db.store().cart().size)
        f.repo.product(f.product.copy(active = false))
        assertTrue(f.db.store().cart().isEmpty())
    }

    @Test
    fun backupRoundTripValidatesAndRestoresEverything() = runBlocking {
        f.seed()
        f.repo.quantity("p", 2)
        f.repo.checkout(f.db.store().ledger().quote, "s")
        f.repo.movement(
            FinancialMovementEntity("m", MovementType.OPERATING, "Luz", 400, "services", 10, "", 10)
        )
        f.repo.quantity("p", 1)
        val before = f.repo.archive()
        val files = BusinessFiles(f.context)
        val file = File.createTempFile("respaldo", ".json", f.context.cacheDir)
        try {
            files.write(Uri.fromFile(file), before, false)
            val parsed = files.read(Uri.fromFile(file))
            assertEquals(before, parsed)
            f.repo.deleteMovement("m")
            f.repo.deleteProduct("p")
            f.repo.restore(parsed)
            assertEquals(before, f.repo.archive())
            for (bad in
                listOf(
                    parsed.copy(version = 9),
                    parsed.copy(items = emptyList()),
                    parsed.copy(categories = emptyList()),
                    parsed.copy(movements = parsed.movements + parsed.movements),
                )) {
                assertTrue(runCatching { f.repo.restore(bad) }.isFailure)
                assertEquals(before, f.repo.archive())
            }
            files.write(Uri.fromFile(file), before, true)
            assertTrue(file.readText().contains("MXN"))
            assertTrue(file.readText().contains("110.00"))
        } finally {
            file.delete()
        }
    }

    @Test
    fun failedLineInsertRollsBackSaleAndDraft() = runBlocking {
        f.seed()
        f.repo.quantity("p", 2)
        val original = f.repo.archive()
        f.db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER reject_item BEFORE INSERT ON items BEGIN SELECT RAISE(ABORT, 'test'); END"
        )
        val attempt = runCatching { f.repo.checkout(f.db.store().ledger().quote, "rejected") }
        assertTrue(attempt.isFailure)
        assertEquals(original, f.repo.archive())
    }

    @Test
    fun interruptedProfileWriteIsRecoveredOnReopening() = runBlocking {
        f.seed()
        val changed = f.profile.copy(name = "Reabierto", appearance = "dark")
        f.db.store().save(PendingProfile(json = Json.encodeToString(changed)))
        val reopened = LocalBusiness(f.db, f.store)
        assertEquals(changed, reopened.changes.first().profile)
        assertNull(f.db.store().pending())
        assertEquals(changed, f.store.profile.first())
        assertTrue(runCatching { reopened.profile(changed.copy(currency = "USD")) }.isFailure)
        assertEquals(changed, reopened.archive().profile)
    }

    @Test
    fun additiveTemplatesAndMovementCrud() = runBlocking {
        f.seed()
        f.repo.profile(f.profile.copy(template = "coffee"))
        assertTrue(f.db.store().products().contains(f.product))
        assertEquals(3, f.db.store().products().size)
        assertTrue(f.db.store().sales().isEmpty())
        val movement =
            FinancialMovementEntity("m", MovementType.EXTRA, "Pedido", 5000, "order", 10, "", 10)
        f.repo.movement(movement)
        f.repo.movement(movement.copy(amount = 5100))
        assertEquals(5100L, f.db.store().movements().single().amount)
        f.repo.deleteMovement("m")
        assertTrue(f.db.store().movements().isEmpty())
    }

    @Test
    fun photoCopySurvivesSourceDeletionAndBackup() = runBlocking {
        val image =
            android.graphics.Bitmap.createBitmap(
                1400,
                800,
                android.graphics.Bitmap.Config.ARGB_8888,
            )
        image.eraseColor(android.graphics.Color.GREEN)
        val file = File.createTempFile("logo", ".png", f.context.cacheDir)
        try {
            file.outputStream().use {
                assertTrue(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
            }
            val copy = BusinessFiles(f.context).logo(Uri.fromFile(file))
            file.delete()
            f.repo.profile(f.profile.copy(logo = copy))
            val archive = Json.decodeFromString<Archive>(Json.encodeToString(f.repo.archive()))
            f.repo.profile(f.profile)
            f.repo.restore(archive)
            val decoded = Logo.decode(requireNotNull(f.store.profile.first().logo))
            assertTrue(decoded.width in 1..512 && decoded.height in 1..512)
            assertEquals(android.graphics.Color.GREEN, decoded.getPixel(0, 0))
            decoded.recycle()
        } finally {
            image.recycle()
            file.delete()
        }
    }

    @Test
    fun migrationPreservesExistingCatalog() = runBlocking {
        val name = "test-${newId()}.db"
        fun open() =
            Room.databaseBuilder(f.context, StoreDatabase::class.java, name)
                .addMigrations(StoreDatabase.FROM_1)
                .build()
        try {
            val original = open()
            original.store().save(CategoryEntity("g", "Existente"))
            original.openHelper.writableDatabase.execSQL("DROP TABLE pending_profile")
            original.openHelper.writableDatabase.version = 1
            original.close()
            val upgraded = open()
            try {
                assertEquals("Existente", upgraded.store().categories().single().name)
                assertNull(upgraded.store().pending())
            } finally {
                upgraded.close()
            }
        } finally {
            f.context.deleteDatabase(name)
        }
    }
}
