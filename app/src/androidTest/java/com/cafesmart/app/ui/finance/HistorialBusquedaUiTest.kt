package com.cafesmart.app.ui.finance

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.finanzas.CompraRegistrada
import com.cafesmart.app.data.finanzas.FiltroMovimiento
import com.cafesmart.app.data.finanzas.GastoRegistrado
import com.cafesmart.app.data.finanzas.armarMovimientos
import com.cafesmart.app.data.finanzas.textoBuscable
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.finance.HistorialUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** «Buscar movimiento»: la barra, la X, el estado sin coincidencias y el historial vacío (sin Room). */
class HistorialBusquedaUiTest {
    @get:Rule val compose = createComposeRule()

    private val hoy = Fecha(30, 11, 2026)
    private val movimientos = armarMovimientos(
        ventas = emptyList(),
        compras = listOf(CompraRegistrada(hoy, 280_000, productor = "José Martínez", detalle = "Café verde · 20 kg")),
        gastos = listOf(GastoRegistrado(hoy, 15_000, concepto = "Flete", detalle = "Gasto general")),
    )

    private fun montar(inicial: HistorialUiState) {
        val estado = mutableStateOf(inicial)
        compose.setContent {
            CafesmartTheme {
                HistorialFinancieroScreen(
                    estado = estado.value, onBack = {}, onVerMas = {}, onReintentar = {},
                    onFiltro = { estado.value = estado.value.copy(filtro = it) },
                    onBuscar = { estado.value = estado.value.copy(busqueda = it) },
                )
            }
        }
    }

    private fun conDatos() = HistorialUiState(hoy = hoy, cargando = false, movimientos = movimientos, textos = movimientos.map(::textoBuscable))

    @Test fun B01_buscaYLaXLimpia() {
        montar(conDatos())
        compose.onNodeWithText("Buscar movimiento").assertIsDisplayed()
        compose.onNodeWithTag("historial_buscar").performTextInput("jose")
        compose.onNodeWithText("Compra · José Martínez").assertIsDisplayed()
        compose.onAllNodesWithText("Gasto · Flete").assertCountEquals(0)
        // Se ve de 40 dp; Material extiende el área táctil a 48 dp.
        val x = compose.onNodeWithContentDescription("Limpiar búsqueda")
        val alto = with(compose.density) { x.fetchSemanticsNode().touchBoundsInRoot.height.toDp() }
        assertTrue("Área táctil de la X: $alto", alto >= 47.5.dp)
        x.performClick()
        compose.onNodeWithText("Gasto · Flete").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Limpiar búsqueda").assertCountEquals(0)
    }

    @Test fun B02_sinCoincidenciasConFiltro() {
        montar(conDatos().copy(filtro = FiltroMovimiento.GASTOS))
        compose.onNodeWithTag("historial_buscar").performTextInput("jose")
        compose.onNodeWithText("No encontramos movimientos").assertIsDisplayed()
        compose.onNodeWithText("Intenta buscar con otras palabras").assertIsDisplayed()
    }

    @Test fun B03_historialVacioNoDiceSinCoincidencias() {
        montar(HistorialUiState(hoy = hoy, cargando = false))
        compose.onNodeWithTag("historial_buscar").performTextInput("jose")
        compose.onAllNodesWithText("No encontramos movimientos").assertCountEquals(0)
        compose.onNodeWithText("Todavía no hay movimientos", substring = true).assertIsDisplayed()
    }
}
