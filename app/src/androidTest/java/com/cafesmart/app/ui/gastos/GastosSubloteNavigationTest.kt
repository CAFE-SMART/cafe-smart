package com.cafesmart.app.ui.gastos

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.cafesmart.app.data.gastos.DemoGastosRepository
import com.cafesmart.app.data.model.*
import com.cafesmart.app.navigation.AppNavHost
import com.cafesmart.app.navigation.Routes
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.gastos.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import androidx.test.core.app.ApplicationProvider
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.CompraEntity
import com.cafesmart.app.data.local.CuentaLocal
import com.cafesmart.app.data.local.LoteEntity
import com.cafesmart.app.data.local.SubloteEntity

/**
 * Recorre AppNavHost real; los datos sintéticos se inyectan exclusivamente en pruebas.
 * El Detalle del sublote (#42) lee el sublote de Room y solo ofrece "Ver gastos" si existe: por eso cada prueba
 * crea los sublotes 1 y 2 en la base de una cuenta SINTÉTICA aislada (CuentaLocal), que se borra al terminar.
 */
class GastosSubloteNavigationTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var nav: NavHostController
    private val repo = DemoGastosRepository()
    private val contexto = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val uidPrueba = "uid-prueba-gastos-nav-${System.nanoTime()}"
    private val cuentaAnterior = CuentaLocal.uidActual

    @Before fun crearSublotesEnRoom() = runBlocking {
        CuentaLocal.uidActual = { uidPrueba }
        val db = AppDatabase.obtener(contexto, uidPrueba)
        val lote = db.loteDao().insertar(LoteEntity(tipoCafe = TipoCafe.VERDE.name, calidad = Calidad.BUENA.name))
        val compra = db.compraDao().insertar(CompraEntity(fecha = 1_700_000_000_000L, totalPagado = 2_800_000))
        listOf(1L, 2L).forEach { id ->
            db.subloteDao().insertar(SubloteEntity(id = id, loteId = lote, compraId = compra, pesoInicialKg = 100.0,
                pesoDisponibleKg = 100.0, costoKg = 14_000, fechaIngreso = 1_700_000_000_000L))
        }
    }

    @After fun borrarBaseSintetica() {
        CuentaLocal.uidActual = cuentaAnterior
        runCatching { AppDatabase.obtener(contexto, uidPrueba).close() }
        contexto.deleteDatabase(CuentaLocal.nombreDeBase(uidPrueba))
    }

    /** Abre Inicio y luego el Detalle real del sublote [batchId]. */
    private fun abrirDetalle(batchId: String) {
        compose.setContent {
            nav = rememberNavController()
            CafesmartTheme { Scaffold { AppNavHost(Modifier.padding(it), nav) } }
            LaunchedEffect(Unit) {
                nav.currentBackStackEntryFlow.first()
                nav.navigate(Routes.HOME) { popUpTo(Routes.SPLASH) { inclusive = true } }
            }
        }
        compose.onNodeWithText("Registrar gasto").assertExists()
        compose.runOnIdle {
            val factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = GastosViewModel(repo) as T
            }
            ViewModelProvider(nav.getBackStackEntry(Routes.HOME), factory)[GastosViewModel::class.java]
            nav.navigate(Routes.inventoryDetail(batchId))
        }
    }

    /** Detalle real → botón "Ver gastos" (el que usa la persona) → Gastos del sublote. */
    private fun abrir(batchId: String) {
        abrirDetalle(batchId)
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("detalle_sublote_ver_gastos").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("detalle_sublote_ver_gastos").performClick()
        compose.runOnIdle { assertEquals(Routes.INVENTORY_BATCH_EXPENSES, nav.currentDestination?.route) }
    }

    @Test fun vacioYVolverConservanElDetalleYBatchId() {
        abrir("2")
        compose.onNodeWithText("Este sublote todavía no tiene gastos registrados.").assertIsDisplayed()
        compose.onNodeWithTag("gastos_sublote_total").assertTextEquals(dineroGasto(0))
        compose.runOnIdle { assertEquals("2", nav.currentBackStackEntry?.arguments?.getString(Routes.ARG_BATCH_ID)) }
        compose.onNodeWithContentDescription("Volver").performClick()
        compose.runOnIdle {
            assertEquals(Routes.INVENTORY_DETAIL, nav.currentDestination?.route)
            assertEquals("2", nav.currentBackStackEntry?.arguments?.getString(Routes.ARG_BATCH_ID))
        }
    }

    @Test fun repartoFiltraYActualizaLaPantallaAbierta() {
        val gasto = Gasto(1, "Transporte compartido", "Entrega de prueba", TipoGasto.TRANSPORTE,
            50000, Fecha(9, 11, 2026), EstadoPago.PAGADO, AplicaGasto.SUBLOTES)
        runBlocking {
            repo.guardar(gasto, listOf(GastoSublote(1, 1, 30000), GastoSublote(1, 2, 20000)))
            repo.guardar(gasto.copy(id = 2, concepto = "Solo otro sublote"), listOf(GastoSublote(2, 2, 50000)))
        }
        abrir("1")
        compose.onNodeWithText("Transporte compartido").assertIsDisplayed()
        compose.onNodeWithText("Solo otro sublote").assertDoesNotExist()
        // La fila (diseño del Figma, tarea 16) muestra solo lo asignado a ESTE sublote, sin el prefijo "Valor
        // asignado:" del diseño anterior: $30.000 de los $50.000 del gasto, nunca el monto global.
        val lista = compose.onNodeWithTag("gastos_sublote_lista")
        lista.performScrollToNode(hasTestTag("gastos_sublote_fila_1"))
        compose.onNode(hasText(dineroGasto(30000)) and hasAnyAncestor(hasTestTag("gastos_sublote_fila_1"))).assertIsDisplayed()
        compose.onNode(hasText(dineroGasto(50000)) and hasAnyAncestor(hasTestTag("gastos_sublote_fila_1"))).assertDoesNotExist()
        lista.performScrollToNode(hasTestTag("gastos_sublote_total"))
        compose.onNodeWithTag("gastos_sublote_total").assertTextEquals(dineroGasto(30000))
        runBlocking { repo.guardar(gasto.copy(id = 3, concepto = "Segundo gasto", monto = 7000), listOf(GastoSublote(3, 1, 7000))) }
        lista.performScrollToNode(hasTestTag("gastos_sublote_total"))
        compose.onNodeWithTag("gastos_sublote_total").assertTextEquals(dineroGasto(37000))
        lista.performScrollToNode(hasText("Segundo gasto"))
        compose.onNodeWithText("Segundo gasto").assertIsDisplayed()
        compose.runOnIdle { nav.popBackStack(); nav.navigate(Routes.inventoryBatchExpenses("2")) }
        compose.onNodeWithTag("gastos_sublote_total").assertTextEquals(dineroGasto(70000))
        compose.onNodeWithText("Segundo gasto").assertDoesNotExist()
    }

    @Test fun identificadorInvalidoMuestraMensajeYPermiteVolver() {
        // Con un id inválido el Detalle real dice que no encontró el sublote y NO ofrece "Ver gastos".
        abrirDetalle("invalido")
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("detalle_sublote_no_encontrado").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("detalle_sublote_ver_gastos").assertDoesNotExist()
        // Si la ruta de gastos llega con ese id (por ejemplo, un enlace directo), la pantalla lo explica.
        compose.runOnIdle { nav.navigate(Routes.inventoryBatchExpenses("invalido")) }
        compose.onNodeWithText("El identificador del sublote no es válido.").assertIsDisplayed()
        // Verifica el botón real de la pantalla y su callback a Navigation. La inyección
        // de KEYCODE_BACK con Espresso exige una raíz con foco; no es lo que prueba este caso.
        compose.onNodeWithContentDescription("Volver").assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(Routes.INVENTORY_DETAIL, nav.currentDestination?.route)
            assertEquals("invalido", nav.currentBackStackEntry?.arguments?.getString(Routes.ARG_BATCH_ID))
        }
        compose.onNodeWithTag("detalle_sublote_no_encontrado").assertIsDisplayed()
    }

    @Test fun errorPermiteReintentar() {
        var reintentos = 0
        compose.setContent { CafesmartTheme {
            GastosSubloteScreen(GastosSubloteUiState(error = "Consulta fallida", recuperable = true), {}, { reintentos++ })
        } }
        compose.onNodeWithText("Consulta fallida").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").performClick()
        compose.runOnIdle { assertEquals(1, reintentos) }
    }
}
