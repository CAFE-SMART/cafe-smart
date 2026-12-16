package com.cafesmart.app.ui.sale

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.swipe
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.data.sale.ItemVenta
import com.cafesmart.app.data.sale.ResultadoCliente
import com.cafesmart.app.data.sale.VentaRepository
import com.cafesmart.app.data.sale.sublotesParaVenderEjemplo
import com.cafesmart.app.ui.screens.sale.SaleStep2Flow
import com.cafesmart.app.ui.screens.sale.SaleStep3Flow
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.sale.MENSAJE_SIN_SUBLOTES_BUSQUEDA
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.viewmodel.sale.claveCantidad
import com.cafesmart.app.viewmodel.sale.clavePrecio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Mejoras de usabilidad del paso 2 de Ventas sobre el PR #71, con el ViewModel real y una lista larga:
// 30 sublotes de café seco, 101-110 calidad buena, 111-120 regular y 121-130 mala (100 kg cada uno).
// Cubre buscador, contador, total con precio inválido, salto al campo por corregir, sublote recién elegido,
// teclado abierto, pantalla girada, lista larga e ida y vuelta al paso 3.
class Paso2VentasMejorasUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private class VentasEnMemoria : VentaRepository {
        override suspend fun listarClientes(): List<Cliente> = emptyList()
        override suspend fun guardarCliente(cliente: Cliente): ResultadoCliente = ResultadoCliente.Guardado(cliente)
        override suspend fun actualizarCliente(cliente: Cliente): ResultadoCliente = ResultadoCliente.Guardado(cliente)
        override suspend fun registrarVenta(clienteId: Long?, fecha: Fecha, items: List<ItemVenta>): Long = 1L
    }

    private class InventarioEnMemoria(lotes: List<LoteConSublotes>) : InventoryRepository {
        private val flujo = MutableStateFlow(lotes)
        override fun observarLotes(): Flow<List<LoteConSublotes>> = flujo
    }

    private fun inventarioGrande(): List<LoteConSublotes> {
        val ejemplo = sublotesParaVenderEjemplo()
        return listOf(5L, 8L, 9L).mapIndexed { i, id ->
            val base = ejemplo.first { it.sublote.id == id }
            LoteConSublotes(base.lote, (1..10).map { n ->
                base.sublote.copy(id = 100L + i * 10 + n, pesoInicialKg = 100.0, pesoDisponibleKg = 100.0)
            })
        }
    }

    private lateinit var vm: SaleViewModel

    // Paso 2 con el ViewModel real; «Continuar» válido abre el paso 3 y «Editar» vuelve.
    private fun pantalla(tamano: DpSize? = null, bordeABorde: Boolean = false) {
        vm = SaleViewModel(VentasEnMemoria(), InventarioEnMemoria(inventarioGrande()))
        if (bordeABorde) compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent {
            var paso by remember { mutableIntStateOf(2) }
            val contenido: @Composable () -> Unit = {
                CafesmartTheme {
                    if (paso == 2) {
                        SaleStep2Flow(viewModel = vm, onContinuar = { paso = 3 }, onVolver = {})
                    } else {
                        SaleStep3Flow(
                            viewModel = vm, onCambiarCliente = {}, onEditarCafe = { paso = 2 },
                            onConfirmada = {}, onCancelada = {}, onVolver = {}
                        )
                    }
                }
            }
            if (tamano != null) DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(tamano)) { contenido() }
            else contenido()
        }
        compose.runOnIdle { vm.observarInventario() }
        compose.waitUntil(10_000) { vm.uiState.value.inventario.isNotEmpty() }
        compose.waitForIdle()
    }

    private fun sublote(id: Long) = vm.uiState.value.inventario.first { it.sublote.id == id }
    private fun elegir(vararg ids: Long) = compose.runOnIdle { ids.forEach { vm.alternarSublote(sublote(it)) } }
    private fun continuarBoton() = compose.onNode(hasText("Continuar") and hasClickAction())
    private fun campoDe(tag: String) =
        compose.onNode(hasSetTextAction() and (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))), useUnmergedTree = true)

    // El nodo con esa clave se ve completo dentro de la lista (no queda bajo el pie ni fuera de la vista).
    private fun assertDentroDeLaLista(tag: String) {
        val lista = compose.onNodeWithTag("venta_paso2_lista").getBoundsInRoot()
        val nodo = compose.onNodeWithTag(tag, useUnmergedTree = true).getBoundsInRoot()
        assertTrue("$tag $nodo fuera de la lista $lista", nodo.top >= lista.top - 1.dp && nodo.bottom <= lista.bottom + 1.dp)
    }

    private fun SemanticsNodeInteraction.alto() = getBoundsInRoot().let { it.bottom - it.top }

    // ---------- Buscador ----------

    @Test fun buscarFiltraYConservaLaSeleccionYElContador() {
        pantalla()
        elegir(101, 125)
        compose.runOnIdle { vm.cambiarPrecio(Calidad.BUENA, "20000") }
        compose.onNodeWithText("2 sublotes elegidos").assertIsDisplayed()

        compose.onNodeWithTag("venta_paso2_buscador").performTextInput("105")
        compose.waitForIdle()
        assertEquals(1, compose.onAllNodesWithText("Sublote ", substring = true).fetchSemanticsNodes().size)
        // Con el teclado abierto la fila puede quedar abajo: se desplaza hasta ella.
        compose.onNodeWithText("Sublote 105").performScrollTo().assertIsDisplayed()
        // Lo oculto sigue elegido y el pie no cambia (con el teclado cerrado el pie muestra otra vez el contador).
        Espresso.closeSoftKeyboard()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("2 sublotes elegidos").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("2 sublotes elegidos").assertIsDisplayed()
        compose.onNodeWithText("200 kg").assertIsDisplayed()

        compose.onNodeWithTag("venta_paso2_buscador").performTextReplacement("")
        compose.waitForIdle()
        assertTrue(vm.uiState.value.elegidos.map { it.id }.containsAll(listOf(101L, 125L)))
        campoDe(clavePrecio(Calidad.BUENA)).assertExists()
    }

    @Test fun sinCoincidenciasMuestraElMensaje() {
        pantalla()
        compose.onNodeWithTag("venta_paso2_buscador").performTextInput("999")
        compose.onNodeWithText(MENSAJE_SIN_SUBLOTES_BUSQUEDA).assertIsDisplayed()
        continuarBoton().assertIsDisplayed()
    }

    // ---------- Precio inválido (captura 11) ----------

    @Test fun precioInvalidoMuestraGuionEnElTotal() {
        pantalla()
        elegir(101)
        compose.runOnIdle { vm.cambiarPrecio(Calidad.BUENA, "50") }
        compose.onNodeWithText("Total a recibir").assertIsDisplayed()
        compose.onNodeWithText("—").assertIsDisplayed()
        compose.onNodeWithText("100 kg").assertIsDisplayed()
    }

    // ---------- Salto al campo por corregir ----------

    @Test fun continuarLlevaAlPrecioQueFaltaAlFinalDeLaLista() {
        pantalla()
        elegir(101, 130)
        compose.runOnIdle { vm.cambiarPrecio(Calidad.BUENA, "20000") }
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToIndex(0)
        continuarBoton().assertIsEnabled().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag(clavePrecio(Calidad.MALA)), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        assertDentroDeLaLista(clavePrecio(Calidad.MALA))
        compose.onNodeWithText("Escribe el precio por kg de la calidad mala.").assertIsDisplayed()
    }

    @Test fun continuarBorraLaBusquedaQueOcultaElCampoYLlegaAEl() {
        pantalla()
        elegir(101, 125)
        compose.runOnIdle { vm.cambiarPrecio(Calidad.MALA, "14000") }
        compose.onNodeWithTag("venta_paso2_buscador").performTextInput("125")
        compose.waitForIdle()
        continuarBoton().performClick()
        compose.waitForIdle()
        assertEquals("", vm.uiState.value.busquedaSublote)
        assertDentroDeLaLista(clavePrecio(Calidad.BUENA))
    }

    // ---------- Primer sublote de una calidad (captura 05) ----------

    @Test fun elPrimerSubloteDeUnaCalidadSigueALaVistaAlElegirlo() {
        pantalla()
        // Deja «Sublote 111» (primero de la calidad regular) cerca del borde de abajo de la lista: lleva su calidad
        // arriba y luego arrastra despacio (sin impulso) la lista hacia abajo.
        val lista = compose.onNodeWithTag("venta_paso2_lista")
        lista.performScrollToKey("calidad-REGULAR")
        lista.performTouchInput { swipe(Offset(centerX, top + 50f), Offset(centerX, bottom - 450f), durationMillis = 2_000) }
        compose.waitForIdle()
        compose.onNodeWithText("Sublote 111").assertIsDisplayed()
        compose.onNodeWithText("Sublote 111").performClick()
        compose.waitForIdle()
        campoDe(clavePrecio(Calidad.REGULAR)).assertExists()
        assertDentroDeLaLista(claveCantidad(111))
    }

    // ---------- Teclado abierto (captura 06) ----------

    @Test fun conElTecladoAbiertoElCampoSeVeYContinuarSigue() {
        pantalla(bordeABorde = true)
        elegir(101)
        campoDe(clavePrecio(Calidad.BUENA)).performClick()
        // Con el teclado arriba el pie deja solo el aviso y «Continuar».
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Total a recibir").fetchSemanticsNodes().isEmpty() }
        compose.waitForIdle()
        assertDentroDeLaLista(clavePrecio(Calidad.BUENA))
        continuarBoton().assertIsDisplayed()
    }

    // ---------- Pantalla girada (captura 16) ----------

    @Test fun enHorizontalElPieEsCompactoYLaListaSeUsa() {
        pantalla(tamano = DpSize(800.dp, 340.dp))
        elegir(101, 102, 103, 104)
        compose.onNodeWithText("4 sublotes · 400 kg").assertIsDisplayed()
        continuarBoton().assertIsDisplayed()
        // El pie no pasa de un tercio del alto.
        val pie = compose.onNodeWithTag("venta_paso2_pie").alto()
        assertTrue("pie de $pie", pie <= 340.dp / 3)
        compose.onNodeWithTag("venta_paso2_lista").performScrollToKey("calidad-BUENA")
        compose.onNodeWithText("Sublote 104").performScrollTo().assertIsDisplayed()
    }

    // ---------- Lista larga ----------

    @Test fun conTreintaSublotesElPieQuedaFijoYSeLlegaAlUltimo() {
        pantalla()
        compose.runOnIdle { vm.alternarTodos() }
        compose.onNodeWithText("30 sublotes elegidos").assertIsDisplayed()
        repeat(4) { compose.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp() } }
        compose.onNodeWithText("Total a recibir").assertIsDisplayed()
        continuarBoton().assertIsDisplayed()
        compose.onNodeWithTag("venta_paso2_lista").performScrollToKey("calidad-MALA")
        compose.onNodeWithText("Sublote 130").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("3.000 kg").assertIsDisplayed()
    }

    // ---------- Paso 3 y regreso ----------

    @Test fun irAlPaso3YVolverConservaLoElegido() {
        pantalla()
        elegir(101)
        compose.runOnIdle {
            vm.escribirCantidad(101, "60")
            vm.cambiarPrecio(Calidad.BUENA, "20000")
        }
        continuarBoton().performClick()
        compose.onNodeWithText("Confirma tu venta").assertIsDisplayed()
        compose.onAllNodesWithText("Editar").onFirst().performClick()
        compose.onNodeWithText("1 sublote elegido").assertIsDisplayed()
        compose.onAllNodesWithText("$ 1.200.000").onFirst().assertExists()
        assertEquals("60", vm.uiState.value.textoCantidad(101))
    }
}
