package com.economize.pos

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.economize.pos.data.*
import com.economize.pos.ui.BusinessApp
import com.economize.pos.feature.sales.playSaleTone
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class BusinessFlowTest {
    @get:Rule val ui = createComposeRule()
    private lateinit var f: StoreFixture
    private val saleConfirmations = AtomicInteger()

    @Before
    fun setup() {
        f = StoreFixture()
    }

    @After
    fun teardown() {
        f.close()
    }

    private fun start() {
        val model = BusinessViewModel(f.repo, BusinessFiles(f.context))
        ui.setContent {
            BusinessApp(model) { context ->
                saleConfirmations.incrementAndGet()
                playSaleTone(context)
            }
        }
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        try {
            ui.waitUntil(20000) { ui.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError(
                "Missing ${matcher.description}\n${ui.onRoot().printToString()}",
                timeout,
            )
        }
    }

    private fun tap(text: String) {
        val match = hasText(text) and hasClickAction() and isEnabled()
        waitFor(match)
        ui.onAllNodes(match).onFirst().performClick()
    }

    private fun field(label: String, value: String) {
        val match = hasText(label) and hasSetTextAction()
        waitFor(match)
        ui.onNode(match).performScrollTo().performTextReplacement(value)
    }

    private fun sheetButton(label: String) {
        val m = hasText(label) and hasClickAction()
        waitFor(m)
        ui.onNode(m).performScrollTo().performClick()
    }

    @Test
    fun onboardingAndCustomizationPersist() {
        start()
        field("Nombre del negocio", "Mercado Central")
        tap("Abrir mi negocio")
        waitFor(hasText("Resumen del negocio"))
        ui.onNodeWithContentDescription("Personalizar").performClick()
        field("Nombre del negocio", "Mercado del Sur")
        ui.onNodeWithText("Vista previa").performScrollTo()
        val dark = ui.onNodeWithText("Oscuro")
        dark.assertIsDisplayed().performClick()
        dark.assertIsSelected()
        tap("Guardar cambios")
        waitFor(hasText("Resumen del negocio"))
        val profile = runBlocking { f.repo.archive().profile }
        assertEquals("Mercado del Sur", profile.name)
        assertEquals("dark", profile.appearance)
    }

    @Test
    fun createProductNavigateAndCharge() {
        runBlocking { f.repo.profile(f.profile) }
        start()
        tap("Menú")
        tap("Nuevo producto")
        field("Nombre del producto", "Pan de nuez")
        field("Precio de venta", "25.50")
        field("Costo unitario opcional", "12")
        sheetButton("Guardar producto")
        waitFor(hasText("Pan de nuez"))
        tap("Vender")
        tap("Pan de nuez")
        waitFor(hasText("Carrito · 1"))
        tap("Inicio")
        waitFor(hasText("Resumen del negocio"))
        ui.onNodeWithContentDescription("Nuevo registro").performClick()
        tap("Nueva venta")
        waitFor(hasText("Carrito · 1"))
        tap("Cobrar venta")
        assertEquals(0, saleConfirmations.get())
        sheetButton("Confirmar cobro")
        ui.waitUntil(10000) { runBlocking { f.db.store().sales().size == 1 } }
        val sale = runBlocking { f.db.store().sales().single() }
        assertEquals(2550L, sale.total)
        assertEquals(1200L, sale.cost)
        tap("Balance")
        waitFor(hasText("Balance financiero"))
        ui.waitUntil(10000) { saleConfirmations.get() == 1 }
    }

    @Test
    fun manualIncomeAndExpenseUpdateCash() {
        runBlocking { f.repo.profile(f.profile) }
        start()
        fun record(income: Boolean) {
            waitFor(hasContentDescription("Nuevo registro"))
            ui.onNodeWithContentDescription("Nuevo registro").performClick()
            tap(if (income) "Agregar ingreso" else "Registrar gasto o inversión")
            field("Concepto", if (income) "Pedido" else "Luz")
            field("Importe · MXN", if (income) "100" else "30")
            sheetButton("Guardar movimiento")
            ui.waitUntil(10000) {
                runBlocking { f.db.store().movements().size == if (income) 1 else 2 }
            }
            ui.waitUntil(10000) {
                ui.onAllNodesWithText("Guardar movimiento").fetchSemanticsNodes().isEmpty()
            }
        }
        record(true)
        record(false)
        val a = runBlocking { f.repo.archive() }
        assertEquals(7000L, com.economize.pos.domain.summarize(a.sales, a.movements).balance)
    }
}
