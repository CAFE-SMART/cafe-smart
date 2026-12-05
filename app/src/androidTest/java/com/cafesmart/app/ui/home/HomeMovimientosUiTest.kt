package com.cafesmart.app.ui.home

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.cafesmart.app.data.finanzas.MovimientoFinanciero
import com.cafesmart.app.data.finanzas.TipoMovimiento
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.home.AVISO_SIN_MOVIMIENTOS_HOY
import com.cafesmart.app.viewmodel.home.HomeUiState
import com.cafesmart.app.viewmodel.home.TEXTO_SIN_MOVIMIENTOS
import com.cafesmart.app.viewmodel.home.TITULO_SIN_MOVIMIENTOS
import com.cafesmart.app.viewmodel.inventory.resumirInventario
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

// "Movimientos recientes" en Inicio: cada estado se ve distinto y nunca con datos de ejemplo.
class HomeMovimientosUiTest {
    @get:Rule val compose = createComposeRule()
    private val hoy = Fecha(28, 11, 2026)
    private val ayer = Fecha(27, 11, 2026)

    private fun compra(n: Int, fecha: Fecha) =
        MovimientoFinanciero(TipoMovimiento.COMPRA, fecha, "Compra · Productor $n", "Café verde · $n kg", -1000L * n)

    private fun base(cargando: Boolean = false, error: String? = null, movimientos: List<MovimientoFinanciero> = emptyList()) =
        HomeUiState(resumirInventario(emptyList(), 0.0), movimientos = movimientos, cargando = cargando, error = error, hoy = hoy)

    private fun mostrar(estado: HomeUiState, onReintentar: () -> Unit = {}) {
        compose.setContent { CafesmartTheme { HomeScreen(estado = estado, onReintentar = onReintentar) } }
        compose.onNodeWithTag("inicio_lista").performScrollToNode(hasTestTag("inicio_movimientos"))
    }

    @Test fun muestraMovimientosRealesYSenalaVentasNoConectadas() {
        mostrar(base(movimientos = listOf(MovimientoFinanciero(TipoMovimiento.COMPRA, hoy, "Compra · Sin registrar", "Café verde · 12 kg", -168000))))
        compose.onNodeWithText("Compra · Sin registrar").assertIsDisplayed()
        compose.onNodeWithText("Café verde · 12 kg · 28/11/2026").assertExists()
        compose.onNodeWithText("Las ventas aparecerán cuando estén conectadas.").assertExists()
        compose.onNodeWithTag("movimientos_ninguno_hoy").assertDoesNotExist()
    }

    @Test fun baseVaciaMuestraElEstadoVacioConSuExplicacion() {
        mostrar(base())
        compose.onNodeWithText(TITULO_SIN_MOVIMIENTOS).assertExists()
        compose.onNodeWithText(TEXTO_SIN_MOVIMIENTOS).assertExists()
        compose.onAllNodesWithTag("movimiento_inicio").assertCountEquals(0)
    }

    @Test fun sinMovimientosDeHoyAvisaYSigueMostrandoLosAnteriores() {
        mostrar(base(movimientos = listOf(compra(1, ayer), compra(2, ayer))))
        compose.onNodeWithText(AVISO_SIN_MOVIMIENTOS_HOY).assertExists()
        compose.onAllNodesWithTag("movimiento_inicio").assertCountEquals(2)
    }

    @Test fun unoDosTresYCuatroMovimientosMuestranComoMaximoTres() {
        var estado by mutableStateOf(base())
        compose.setContent { CafesmartTheme { HomeScreen(estado = estado) } }
        for ((cuantos, esperados) in listOf(1 to 1, 2 to 2, 3 to 3, 4 to 3)) {
            compose.runOnIdle { estado = base(movimientos = (1..cuantos).map { compra(it, hoy) }) }
            compose.onNodeWithTag("inicio_lista").performScrollToNode(hasTestTag("inicio_movimientos"))
            compose.onAllNodesWithTag("movimiento_inicio").assertCountEquals(esperados)
        }
    }

    @Test fun cargandoNoSeConfundeConVacio() {
        mostrar(base(cargando = true))
        compose.onNodeWithTag("movimientos_cargando").assertExists()
        compose.onNodeWithText(TITULO_SIN_MOVIMIENTOS).assertDoesNotExist()
    }

    @Test fun conErrorSeMuestraElMensajeYReintentar() {
        var reintentos = 0
        mostrar(base(error = "No se pudo cargar Inicio."), onReintentar = { reintentos++ })
        compose.onNodeWithTag("movimientos_reintentar").performClick()
        compose.onNodeWithText(TITULO_SIN_MOVIMIENTOS).assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, reintentos) }
    }
}
