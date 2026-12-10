package com.cafesmart.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.finanzas.TipoMovimiento
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.home.HomeUiState
import com.cafesmart.app.viewmodel.home.MovimientoHoy
import com.cafesmart.app.viewmodel.home.SubloteInicio
import com.cafesmart.app.viewmodel.inventory.resumirInventario
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeMovimientosUiTest {
    @get:Rule val compose = createComposeRule()

    private val estado = HomeUiState(resumirInventario(emptyList(), 5_000.0), cargando = false)
    private val movimientos = listOf(
        MovimientoHoy(TipoMovimiento.GASTO, "Transporte", "Flete de bodega", 25_000, 30),
        MovimientoHoy(TipoMovimiento.COMPRA, "Sin registrar", "Café seco · 200 kg", 2_800_000, 20),
        MovimientoHoy(TipoMovimiento.VENTA, "María", "Café verde · 5 kg", 50_000, 10),
    )
    private val cafe = listOf(
        SubloteInicio(2, TipoCafe.VERDE, Calidad.REGULAR, 1, 120.0),
        SubloteInicio(1, TipoCafe.SECO, Calidad.BUENA, 0, 200.0),
        SubloteInicio(3, TipoCafe.TRILLADO, Calidad.MALA, 0, 23.0),
    )

    @Test fun inicioMuestraSoloDosMovimientosYDosSublotesSinScroll() {
        compose.setContent {
            CafesmartTheme {
                // El viewport excluye las barras del sistema, como el contenido que recibe Home desde MainActivity.
                Box(Modifier.size(390.dp, 766.dp).consumeWindowInsets(WindowInsets.systemBars)) {
                    HomeScreen(estado.copy(tieneCompras = true, movimientos = movimientos, sublotesAntiguos = cafe))
                }
            }
        }
        compose.onNodeWithText("Gasto").assertIsDisplayed()
        compose.onNodeWithText("Flete de bodega").assertIsDisplayed()
        compose.onNodeWithText("Café seco · 200 kg").assertIsDisplayed()
        compose.onNodeWithText("Café verde · 5 kg").assertDoesNotExist()
        compose.onAllNodesWithTag("movimiento_inicio").assertCountEquals(2)
        compose.onNodeWithTag("inicio_sublote_2").assertIsDisplayed()
        compose.onNodeWithTag("inicio_sublote_1").assertIsDisplayed()
        compose.onNodeWithTag("inicio_sublote_3").assertDoesNotExist()
        val ultimo = compose.onNodeWithTag("inicio_sublote_1")
        val posicion = ultimo.fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithTag("inicio_lista").performTouchInput { swipeUp() }
        assertEquals(posicion, ultimo.fetchSemanticsNode().boundsInRoot.top, 0.5f)
    }

    @Test fun compraHistoricaSinMovimientosDeHoyMuestraResumenYSuEstadoVacio() {
        compose.setContent { CafesmartTheme { HomeScreen(estado.copy(tieneCompras = true)) } }
        compose.onNodeWithText("Sin movimientos hoy").assertIsDisplayed()
        compose.onNodeWithText("Registra tu primera compra").assertDoesNotExist()
    }

    @Test fun cuentaVaciaAbreLaPrimeraCompra() {
        var compras = 0
        compose.setContent {
            CafesmartTheme { HomeScreen(estado, onRegistrarCompra = { compras++ }) }
        }
        compose.onNodeWithText("Registra tu primera compra").assertIsDisplayed()
        compose.onNodeWithText("Registrar compra").performClick()
        compose.onNodeWithText("Salir").assertIsDisplayed()
        compose.onNodeWithText("Inventario").assertIsDisplayed()
        compose.onNodeWithText("Resumen de hoy").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, compras) }
    }

    @Test fun cargaNoMuestraElEstadoVacio() {
        compose.setContent { CafesmartTheme { HomeScreen(estado.copy(cargando = true)) } }
        compose.onNodeWithTag("inicio_cargando").assertExists()
        compose.onNodeWithText("Registra tu primera compra").assertDoesNotExist()
    }

    @Test fun errorTieneReintentoYNoMuestraElEstadoVacio() {
        var reintentos = 0
        compose.setContent {
            CafesmartTheme { HomeScreen(estado.copy(error = "No se pudo cargar Inicio."), onReintentar = { reintentos++ }) }
        }
        compose.onNodeWithText("No se pudo cargar Inicio.").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").performClick()
        compose.onNodeWithText("Registra tu primera compra").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, reintentos) }
    }

    @Test fun hoyAgrupaSinLimiteYMuestraLosEstadosVaciosSinBarraInferior() {
        val compras = (1..4).map { MovimientoHoy(TipoMovimiento.COMPRA, "Productor $it", "Café seco · $it kg", 15_000, it.toLong()) }
        compose.setContent {
            CafesmartTheme {
                HoyScreen(estado.copy(movimientos = compras.asReversed()), onBack = {}, onReintentar = {})
            }
        }
        compose.onNodeWithText("Hoy").assertIsDisplayed()
        compose.onNodeWithText("Productor 4").assertIsDisplayed()
        compose.onNodeWithTag("hoy_lista").performScrollToNode(hasText("Productor 1"))
        compose.onNodeWithText("Productor 1").assertIsDisplayed()
        compose.onNodeWithTag("hoy_lista").performScrollToNode(hasText("Sin gastos hoy"))
        compose.onNodeWithText("Sin ventas hoy").assertIsDisplayed()
        compose.onNodeWithText("Sin gastos hoy").assertIsDisplayed()
        compose.onNodeWithText("Inventario").assertDoesNotExist()
        compose.onNodeWithText("Utilidad", substring = true).assertDoesNotExist()
    }

    @Test fun cafeMasAntiguoMuestraElTercerSubloteYLoAbre() {
        var elegido = 0L
        compose.setContent {
            CafesmartTheme {
                CafeAntiguoScreen(estado.copy(sublotesAntiguos = cafe), {}, {}) { elegido = it }
            }
        }
        compose.onNodeWithText("Del más antiguo al más reciente").assertIsDisplayed()
        compose.onNodeWithTag("inicio_sublote_3").performClick()
        compose.runOnIdle { assertEquals(3L, elegido) }
    }

    @Test fun cafeMasAntiguoConservaElMensajeSinExistencias() {
        compose.setContent { CafesmartTheme { CafeAntiguoScreen(estado, {}, {}, {}) } }
        compose.onNodeWithText("Aún no tienes café en inventario").assertIsDisplayed()
    }
}
