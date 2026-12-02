package com.cafesmart.app.ui.historial

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.historial.HistorialOperacionesUiState
import com.cafesmart.app.viewmodel.historial.OperacionHistorial
import com.cafesmart.app.viewmodel.historial.PeriodoHistorial
import com.cafesmart.app.viewmodel.historial.RenglonHistorial
import com.cafesmart.app.viewmodel.historial.TipoOperacionHistorial
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** La pantalla del historial con datos fijos: lista, estado vacío y detalle. No corre en el CI (necesita emulador). */
class HistorialOperacionesScreenTest {
    @get:Rule val compose = createComposeRule()

    private val hoy = Fecha(3, 6, 2026)

    private val venta = OperacionHistorial(
        id = 1, tipo = TipoOperacionHistorial.VENTA, contacto = "Trilladora Sur", dia = hoy,
        fecha = "3 de junio de 2026", cafe = "Café verde · 12,3 kg", kg = "12,3 kg", kgValor = 12.3,
        total = "$ 246.000", totalPesos = 246_000,
        renglones = listOf(RenglonHistorial("Sublote #1 · Verde · Regular", "12,3 kg × $ 20.000", "$ 246.000")),
    )

    private fun estado(operaciones: List<OperacionHistorial>, seleccionId: Long? = null) =
        HistorialOperacionesUiState(
            cargando = false, tipo = TipoOperacionHistorial.VENTA, hoy = hoy,
            periodo = PeriodoHistorial.MES, operaciones = operaciones, seleccionId = seleccionId,
        )

    private fun montar(estado: HistorialOperacionesUiState, onAbrir: (Long) -> Unit = {}) {
        compose.setContent {
            CafesmartTheme {
                HistorialOperacionesScreen(
                    estado = estado, onBack = {}, onPeriodo = {}, onAbrir = onAbrir,
                    onCerrarDetalle = {}, onReintentar = {},
                )
            }
        }
    }

    @Test fun sinRegistrosMuestraElEstadoVacio() {
        montar(estado(emptyList()))
        compose.onNodeWithTag("historial_vacio").assertIsDisplayed()
        compose.onNodeWithText("Aún no tienes ventas registradas.").assertIsDisplayed()
    }

    @Test fun tocarUnaFilaPideAbrirSuDetalle() {
        var abierta: Long? = null
        montar(estado(listOf(venta))) { abierta = it }
        compose.onNodeWithText("Venta · Trilladora Sur").assertIsDisplayed()
        compose.onNodeWithTag("historial_item_1").performClick()
        assertEquals(1L, abierta)
    }

    @Test fun elDetalleDeUnaVentaDiceDeQueSublotesSeDescontó() {
        montar(estado(listOf(venta), seleccionId = 1))
        compose.onNodeWithTag("historial_detalle").assertIsDisplayed()
        compose.onNodeWithText("Se descontó de estos sublotes").assertIsDisplayed()
        compose.onNodeWithText("Sublote #1 · Verde · Regular").assertIsDisplayed()
    }
}
