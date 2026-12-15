package com.cafesmart.app.ui.sale

import com.cafesmart.app.viewmodel.sale.ClavePrecio
import com.cafesmart.app.data.model.TipoCafe
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.data.sale.SubloteElegido
import com.cafesmart.app.data.sale.sublotesParaVenderEjemplo
import com.cafesmart.app.ui.screens.sale.SaleStep2DesdeSubloteScreen
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.sale.CargaSubloteVenta
import com.cafesmart.app.viewmodel.sale.SaleUiState
import org.junit.Rule
import org.junit.Test

class VentaSubloteGuardandoUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun guardandoDeshabilitaClienteFechaYCancelar() {
        val base = SaleUiState()
        val sublote = sublotesParaVenderEjemplo().first { it.sublote.id == 5L }
        val estado = base.copy(
            modo = ModoCliente.SIN_REGISTRAR,
            subloteDeInventarioId = sublote.sublote.id,
            cargaSublote = CargaSubloteVenta.DISPONIBLE,
            elegidos = listOf(SubloteElegido(sublote, 100.0)),
            precios = mapOf(ClavePrecio(TipoCafe.SECO, Calidad.BUENA) to "15000"),
            guardando = true,
        )
        lateinit var volver: () -> Unit
        compose.setContent {
            val dispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
            SideEffect { volver = dispatcher::onBackPressed }
            CafesmartTheme {
                SaleStep2DesdeSubloteScreen(
                    estado = estado,
                    venta = checkNotNull(estado.ventaDesdeSublote),
                    onCambiarCliente = { error("No se puede cambiar el cliente") },
                    onFechaChange = { error("No se puede cambiar la fecha") },
                    onCantidadChange = { error("No se puede cambiar la cantidad") },
                    onPrecioChange = { error("No se puede cambiar el precio") },
                    onConfirmar = { error("No se puede confirmar dos veces") },
                    onDescartarError = {},
                    onCancelarVenta = { error("No se puede cancelar el guardado") },
                    onBack = { error("No se puede salir mientras se guarda") },
                )
            }
        }
        compose.onAllNodesWithText("Cambiar")[0].assertIsNotEnabled()
        compose.onAllNodesWithText("Cambiar")[1].assertIsNotEnabled()
        compose.runOnIdle { volver() }
        compose.onNodeWithText("Cancelar").assertIsNotEnabled()
    }
}
