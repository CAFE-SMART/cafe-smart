package com.cafesmart.app.ui.inventory

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Lote
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.data.model.Sublote
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.inventory.InventoryUiState
import com.cafesmart.app.viewmodel.inventory.resumirInventario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Inventario vacío (INV-01 a INV-07): sin café no se ve la tarjeta "Total en bodega" (decisión de la usuaria); con
// café sí, y desaparece otra vez cuando se vende todo. "Registrar compra" nunca queda aplastado.
class InventarioVacioBodegaTest {
    @get:Rule val compose = createComposeRule()

    private val conCafe = listOf(
        LoteConSublotes(
            Lote(1, TipoCafe.VERDE, Calidad.BUENA),
            listOf(Sublote(id = 1, loteId = 1, compraId = 1, pesoInicialKg = 600.0, pesoDisponibleKg = 600.0, costoKg = 14_000, fechaIngreso = Fecha(28, 11, 2026))),
        )
    )
    private val vendidoTodo = listOf(LoteConSublotes(conCafe[0].lote, listOf(conCafe[0].sublotes[0].copy(pesoDisponibleKg = 0.0))))

    private fun botonCompleto() {
        val boton = compose.onNodeWithText("Registrar compra").performScrollTo().assertIsDisplayed().fetchSemanticsNode()
        assertTrue("«Registrar compra» quedó aplastado", boton.size.height >= with(compose.density) { 48.dp.roundToPx() } - 1)
    }

    // INV-01, INV-02, INV-03, INV-04, INV-05 e INV-07.
    @Test fun tarjetaSoloConCafeYBotonFuncional() {
        var lotes by mutableStateOf(emptyList<LoteConSublotes>())
        var compras = 0
        compose.setContent {
            CafesmartTheme {
                InventoryScreen(
                    estado = InventoryUiState(resumirInventario(lotes, 3_000.0)),
                    onTipoClick = {}, onOrdenChange = {}, onAjustarBodega = {},
                    onRegistrarCompra = { compras++ }, onNavegar = {},
                )
            }
        }
        compose.onNodeWithText("Aún no tienes café en inventario").assertIsDisplayed()
        compose.onNodeWithText("Total en bodega").assertDoesNotExist()
        compose.onNodeWithText("de 3.000 kg", substring = true).assertDoesNotExist()
        botonCompleto()
        compose.onNodeWithText("Registrar compra").performClick()
        assertEquals(1, compras)

        lotes = conCafe
        compose.onNodeWithText("Total en bodega").assertIsDisplayed()
        compose.onNodeWithText("de 3.000 kg", substring = true).assertIsDisplayed()   // la capacidad se conserva
        compose.onNodeWithText("Aún no tienes café en inventario").assertDoesNotExist()

        lotes = vendidoTodo
        compose.onNodeWithText("Aún no tienes café en inventario").assertIsDisplayed()
        compose.onNodeWithText("Total en bodega").assertDoesNotExist()
    }

    // INV-06: letra 2,0 en una pantalla de 320 x 568 dp: el botón se alcanza desplazando y se ve completo.
    @Test fun letraMaximaYPantallaPequena() {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, 2f)) {
                CafesmartTheme {
                    Box(Modifier.width(320.dp).height(568.dp)) {
                        InventoryScreen(
                            estado = InventoryUiState(resumirInventario(emptyList(), 3_000.0)),
                            onTipoClick = {}, onOrdenChange = {}, onAjustarBodega = {},
                            onRegistrarCompra = {}, onNavegar = {},
                        )
                    }
                }
            }
        }
        botonCompleto()
        compose.onNodeWithText("Aún no tienes café en inventario").performScrollTo().assertIsDisplayed()
    }

    // PR #52 con el inventario vacío: si todo el café está secándose, «Café secando» sigue visible y lleva a
    // Secados en curso; sin secados no aparece. «Registrar compra» y la ausencia de la tarjeta no cambian.
    @Test fun todoSecandoConservaElAccesoASecados() {
        var secando by mutableStateOf(true)
        var aSecados = 0
        compose.setContent {
            CafesmartTheme {
                InventoryScreen(
                    estado = InventoryUiState(resumirInventario(vendidoTodo, 3_000.0)),
                    onTipoClick = {}, onOrdenChange = {}, onAjustarBodega = {},
                    onRegistrarCompra = {}, onNavegar = {},
                    onSecadoClick = { aSecados++ }, haySecadosEnCurso = secando,
                )
            }
        }
        compose.onNodeWithText("Aún no tienes café en inventario").assertIsDisplayed()
        compose.onNodeWithText("Total en bodega").assertDoesNotExist()
        compose.onNodeWithText("Café secando").assertIsDisplayed().performClick()
        assertEquals(1, aSecados)
        botonCompleto()
        secando = false
        compose.onNodeWithText("Café secando").assertDoesNotExist()
        botonCompleto()
    }
}
