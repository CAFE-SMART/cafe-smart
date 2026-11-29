package com.cafesmart.app.ui.inventory

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.inventory.InventoryUiState
import com.cafesmart.app.viewmodel.inventory.resumirInventario
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

// BOD-19: un negocio nuevo sin café ve su bodega (0 kg de 3.000 kg, 0 %) junto al estado vacío, no solo la ilustración.
class InventarioVacioBodegaTest {
    @get:Rule val compose = createComposeRule()

    @Test fun inventarioVacioMuestraLaCapacidad() {
        var ajustar = 0
        compose.setContent {
            CafesmartTheme {
                InventoryScreen(
                    estado = InventoryUiState(resumirInventario(emptyList(), 3_000.0)),
                    onTipoClick = {}, onOrdenChange = {}, onAjustarBodega = { ajustar++ },
                    onRegistrarCompra = {}, onNavegar = {},
                )
            }
        }
        compose.onNodeWithText("Aún no tienes café en inventario").assertIsDisplayed()
        compose.onNodeWithText("de 3.000 kg", substring = true).assertIsDisplayed()
        compose.onNodeWithText("0 kg").assertIsDisplayed()
        compose.onNodeWithText("Ajustar bodega", substring = true).performClick()
        assertEquals(1, ajustar)
        // El botón no queda aplastado por la tarjeta de la bodega: se ve con su texto y al menos 48 dp de alto.
        val boton = compose.onNodeWithText("Registrar compra").performScrollTo().assertIsDisplayed().fetchSemanticsNode()
        assertTrue("«Registrar compra» quedó aplastado", boton.size.height >= with(compose.density) { 48.dp.roundToPx() } - 1)
    }
}
