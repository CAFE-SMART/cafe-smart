package com.cafesmart.app.ui.inventory

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.cafesmart.app.data.inventario.TrazabilidadSublote
import com.cafesmart.app.data.inventario.armarMovimientos
import com.cafesmart.app.data.local.VentaMovimientoFila
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Lote
import com.cafesmart.app.data.model.Sublote
import com.cafesmart.app.data.model.SubloteConLote
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.sample.CAPACIDAD_EJEMPLO_KG
import com.cafesmart.app.data.sample.lotesEjemplo
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.inventory.InventoryUiState
import com.cafesmart.app.viewmodel.inventory.MovimientosSubloteUiState
import com.cafesmart.app.viewmodel.inventory.OrdenInventario
import com.cafesmart.app.viewmodel.inventory.armarUiMovimientos
import com.cafesmart.app.viewmodel.inventory.resumirInventario
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.TimeZone

// Pantallas de Inventario que no tenían prueba de interfaz: «Sublotes» de un grupo, «Movimientos del sublote» y
// el listado por calidades de un tipo de café. Usan los datos de demostración de la app (lotesEjemplo).
class PantallasInventarioUiTest {

    @get:Rule val compose = createComposeRule()

    // La lista vertical (LazyColumn); los filtros horizontales también se desplazan, pero no por índice.
    private fun lista() = compose.onAllNodes(hasScrollToNodeAction()).onFirst()

    private val estado = InventoryUiState(resumen = resumirInventario(lotesEjemplo(), CAPACIDAD_EJEMPLO_KG), lotes = lotesEjemplo())

    // ── Sublotes de un grupo ──────────────────────────────

    @Test fun elGrupoMuestraSusSublotesYAbreElDetalle() {
        var abierto = -1L
        var orden: OrdenInventario? = null
        var atras = false
        compose.setContent {
            CafesmartTheme {
                SublotesGrupoScreen(estado, loteId = 2, onBack = { atras = true }, onOrdenChange = { orden = it }, onSubloteClick = { abierto = it })
            }
        }
        compose.onNodeWithText("Café verde").assertIsDisplayed()
        lista().performScrollToNode(hasText("Sublotes (2)"))
        compose.onNodeWithText("Sublotes (2)").assertIsDisplayed()

        compose.onNodeWithText("${OrdenInventario.MAS_RECIENTE.etiqueta} primero", substring = true).performClick()
        assertEquals(OrdenInventario.MAS_ANTIGUO, orden)

        lista().performScrollToNode(hasText("Sublote #3"))
        compose.onNodeWithText("Sublote #3").performClick()
        assertEquals(3L, abierto)

        compose.onNodeWithText("Sublotes").assertIsDisplayed()
        compose.onNode(hasContentDescription("Volver")).performClick()
        assertTrue(atras)
    }

    @Test fun unGrupoSinCafeMuestraElMensajeVacio() {
        compose.setContent {
            CafesmartTheme { SublotesGrupoScreen(estado, loteId = 999, onBack = {}, onOrdenChange = {}, onSubloteClick = {}) }
        }
        compose.onNodeWithTag("inventario_sublotes_vacio").assertIsDisplayed()
    }

    // ── Movimientos del sublote ───────────────────────────

    @Test fun losMovimientosMuestranResumenYFilas() {
        val item = SubloteConLote(
            Sublote(id = 3, loteId = 2, compraId = 1, pesoInicialKg = 100.0, pesoDisponibleKg = 80.0, costoKg = 13_500, fechaIngreso = Fecha(28, 10, 2026)),
            Lote(2, TipoCafe.VERDE, Calidad.REGULAR),
        )
        val venta = VentaMovimientoFila(fechaAMilis(Fecha(30, 10, 2026)), 20.0, 18_000, "Cliente Demo")
        val ui = armarUiMovimientos(
            TrazabilidadSublote(item, armarMovimientos(item, "Productor Demo", listOf(venta), emptyList(), emptyList(), emptyList(), TimeZone.getTimeZone("UTC"))),
            hoy = Fecha(30, 10, 2026),
        )
        compose.setContent { CafesmartTheme { MovimientosSubloteScreen(ui, onBack = {}) } }

        compose.onNodeWithText("Movimientos del sublote").assertIsDisplayed()
        compose.onNodeWithText("Sublote #3").assertIsDisplayed()
        // Esta pantalla es una Column con scroll: performScrollTo sobre cada fila.
        compose.onNodeWithText("Venta · Cliente Demo").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Compra · Productor Demo").performScrollTo().assertIsDisplayed()
    }

    @Test fun unSubloteQueNoExisteAvisaYCargandoNoRompe() {
        var estadoUi by mutableStateOf(MovimientosSubloteUiState())
        compose.setContent { CafesmartTheme { MovimientosSubloteScreen(estadoUi, onBack = {}) } }
        compose.onNodeWithText("Movimientos del sublote").assertIsDisplayed()
        estadoUi = MovimientosSubloteUiState(cargando = false, noEncontrado = true)
        compose.waitForIdle()
        compose.onNodeWithTag("movimientos_no_encontrado").assertIsDisplayed()
    }

    // ── Calidades de un tipo de café ──────────────────────

    @Test fun lasCalidadesDelTipoAbrenSuGrupoYPermitenIniciarSecado() {
        var calidad = -1L
        var secado = false
        compose.setContent {
            CafesmartTheme {
                CalidadesTipoScreen(
                    estado = estado, tipo = TipoCafe.VERDE,
                    onTodosClick = {}, onTipoClick = {}, onCalidadClick = { calidad = it }, onIniciarSecado = { secado = true },
                    onOrdenChange = {}, onAjustarBodega = {}, onNavegar = {},
                )
            }
        }
        // "Inventario" está en el título y en la barra inferior.
        compose.onAllNodesWithText("Inventario").onFirst().assertIsDisplayed()
        lista().performScrollToNode(hasText("Calidad regular"))
        compose.onNodeWithText("Calidad regular").performClick()
        assertEquals(2L, calidad)
        lista().performScrollToNode(hasText("Iniciar secado"))
        compose.onNodeWithText("Iniciar secado").performClick()
        assertTrue(secado)
    }
}
