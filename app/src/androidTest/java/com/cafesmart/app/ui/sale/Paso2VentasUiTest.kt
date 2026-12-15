package com.cafesmart.app.ui.sale

import com.cafesmart.app.viewmodel.sale.ClavePrecio
import com.cafesmart.app.viewmodel.sale.ModoVenta
import com.cafesmart.app.data.model.TipoCafe
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.sale.SubloteElegido
import com.cafesmart.app.data.sale.sublotesParaVenderEjemplo
import com.cafesmart.app.ui.screens.sale.SaleStep2Screen
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.sale.SaleUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

// Paso 2 de Ventas, propuesta final de Figma («Ventas / Paso 2 / Propuesta final», Opción C «Precio primero»).
// La pantalla recibe el estado ya calculado, como lo hace el ViewModel, y las acciones solo se cuentan: así la
// prueba no depende de Room. Sublotes de ejemplo (café seco): 5 y 6 buena, 8 regular, 9 mala (521 kg en total).
class Paso2VentasUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val inventario = sublotesParaVenderEjemplo()
    private fun sublote(id: Long) = inventario.first { it.sublote.id == id }

    private var estado by mutableStateOf(SaleUiState(inventario = inventario))
    private var continuar = 0
    private var alternarTodos = 0
    private val modos = mutableListOf<Pair<ModoVenta, Boolean>>()
    private val alternados = mutableListOf<Long>()

    private fun conTodoElegido() {
        estado = SaleUiState(
            inventario = inventario,
            elegidos = listOf(5L, 6L, 8L, 9L).map { SubloteElegido(sublote(it), sublote(it).sublote.pesoDisponibleKg) },
            precios = mapOf(ClavePrecio(TipoCafe.SECO, Calidad.BUENA) to "20000", ClavePrecio(TipoCafe.SECO, Calidad.REGULAR) to "18000", ClavePrecio(TipoCafe.SECO, Calidad.MALA) to "14000"),
        )
    }

    private fun pantalla(tamano: DpSize? = null, letra: Float = 1f) {
        compose.setContent {
            val config = if (tamano != null) DeviceConfigurationOverride.ForcedSize(tamano) then DeviceConfigurationOverride.FontScale(letra)
            else DeviceConfigurationOverride.FontScale(letra)
            DeviceConfigurationOverride(config) {
                CafesmartTheme {
                    SaleStep2Screen(
                        estado = estado,
                        onTipoCafeChange = {},
                        onAlternarTodos = { alternarTodos++ },
                        onAlternarSublote = { alternados += it.sublote.id },
                        onCantidadChange = { _, _ -> },
                        onPrecioChange = { _, _ -> },
                        onContinuar = { continuar++ },
                        onBack = {},
                        onModoVentaChange = { modo, conservar -> modos += (modo to conservar) }
                    )
                }
            }
        }
    }

    private fun continuarBoton() = compose.onNode(hasText("Continuar") and hasClickAction())

    // ---------- Pie fijo ----------

    // El problema original: total y «Continuar» quedaban al final de la lista y había que desplazarse para verlos.
    @Test fun elPieSeVeSinDesplazarConTodoElegido() {
        conTodoElegido()
        pantalla()
        compose.onNodeWithText("Total a vender").assertIsDisplayed()
        compose.onNodeWithText("521 kg").assertIsDisplayed()
        compose.onNodeWithText("Total a recibir").assertIsDisplayed()
        compose.onNodeWithText("$ 9.694.000").assertIsDisplayed()
        continuarBoton().assertIsDisplayed()
    }

    @Test fun elPieSigueVisibleAlDesplazarLaLista() {
        conTodoElegido()
        pantalla()
        compose.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp() }
        compose.onNodeWithText("Total a recibir").assertIsDisplayed()
        continuarBoton().assertIsDisplayed()
    }

    @Test fun continuarLlamaALaAccion() {
        conTodoElegido()
        pantalla()
        continuarBoton().performClick()
        assertEquals(1, continuar)
    }

    @Test fun sinSublotesElPieAvisaYContinuarSigueApagado() {
        pantalla()
        compose.onNodeWithText("Elige al menos un sublote para continuar.").assertIsDisplayed()
        continuarBoton().assertIsNotEnabled()
    }

    // ---------- Cantidad en la misma fila ----------

    @Test fun elCampoDeCantidadSoloApareceEnLosSublotesElegidos() {
        pantalla()
        compose.onAllNodesWithText("Cantidad a vender").assertCountEquals(0)

        estado = SaleUiState(inventario = inventario, elegidos = listOf(SubloteElegido(sublote(5), 200.0)))
        compose.waitForIdle()
        compose.onAllNodesWithText("Cantidad a vender").assertCountEquals(1)
    }

    @Test fun quedanKgSaleSoloAlVenderUnaParte() {
        estado = SaleUiState(
            inventario = inventario,
            elegidos = listOf(SubloteElegido(sublote(5), 150.0)),
            textosCantidad = mapOf(5L to "150"),
            precios = mapOf(ClavePrecio(TipoCafe.SECO, Calidad.BUENA) to "20000"),
        )
        pantalla()
        compose.onNodeWithText("Quedan 50 kg").assertExists()
        // Subtotal de la calidad junto a su nombre: 150 kg x $ 20.000.
        // Sale dos veces: en el subtotal de la calidad y en «Total a recibir» del pie.
        compose.onAllNodesWithText("$ 3.000.000").assertCountEquals(2)
    }

    @Test fun cantidadMayorALaDisponibleMuestraElErrorYTotalesEnGuion() {
        estado = SaleUiState(
            inventario = inventario,
            elegidos = listOf(SubloteElegido(sublote(5), 25.0)),
            textosCantidad = mapOf(5L to "250"),
            precios = mapOf(ClavePrecio(TipoCafe.SECO, Calidad.BUENA) to "20000"),
        )
        pantalla()
        compose.onNodeWithText("Debe ser menor o igual a 200 kg.").assertExists()
        // Total a vender y Total a recibir.
        compose.onAllNodesWithText("—").assertCountEquals(2)
    }

    // ---------- Precio primero ----------

    @Test fun elPrecioDeLaCalidadAparecePendienteTrasPulsarContinuar() {
        estado = SaleUiState(
            inventario = inventario,
            elegidos = listOf(SubloteElegido(sublote(5), 200.0)),
            preciosVisitados = setOf(ClavePrecio(TipoCafe.SECO, Calidad.BUENA)),
            intentoContinuarPaso2 = true,
        )
        pantalla()
        compose.onNodeWithText("Precio por kg").assertExists()
        compose.onNodeWithText("Escribe el precio por kg de la calidad buena.").assertExists()
        compose.onNodeWithText("Por favor, revisa los campos que faltan por llenar.").assertIsDisplayed()
    }

    @Test fun elCostoPromedioSeDiceEnPalabrasClaras() {
        estado = SaleUiState(inventario = inventario, elegidos = listOf(SubloteElegido(sublote(5), 200.0)))
        pantalla()
        // La pantalla pone un espacio duro (\u00A0) entre «$» y la cifra para que no se parta la línea.
        compose.onNodeWithText("Te costó en promedio $\u00A021.000 por kg.").assertExists()
    }

    // ---------- Acciones ----------

    @Test fun tocarUnSubloteLoMarca() {
        pantalla()
        compose.onNodeWithText("Sublote 5").performScrollTo().performClick()
        assertEquals(listOf(5L), alternados)
    }

    @Test fun seleccionarTodoLlamaALaAccion() {
        pantalla()
        compose.onNodeWithText("Seleccionar todo").performClick()
        assertEquals(1, alternarTodos)
    }

    // ---------- Letra grande y pantalla angosta ----------

    @Test fun conLetraGrandeElPieSigueVisible() {
        conTodoElegido()
        pantalla(letra = 2f)
        compose.onNodeWithText("Total a recibir").assertIsDisplayed()
        continuarBoton().assertIsDisplayed()
    }

    @Test fun en320dpElPieYElBotonSeVen() {
        conTodoElegido()
        pantalla(tamano = DpSize(320.dp, 640.dp))
        compose.onNodeWithText("Total a vender").assertIsDisplayed()
        continuarBoton().assertIsDisplayed()
    }

    // ---------- Venta parcial / total y varios tipos ----------

    @Test fun elSelectorDeVentaLlamaALaAccion() {
        pantalla()
        compose.onNodeWithText("Venta total").performClick()
        assertEquals(listOf(ModoVenta.TOTAL to false), modos)
    }

    @Test fun enVentaTotalSeMuestraUnPrecioPorTipoYCalidad() {
        estado = SaleUiState(inventario = inventario)
            .copy(
                modoVenta = ModoVenta.TOTAL,
                elegidos = inventario.map { SubloteElegido(it, it.sublote.pesoDisponibleKg) },
            )
        pantalla()
        compose.onNodeWithText("Quitar o cambiar sublotes").assertIsDisplayed()
        compose.onNodeWithText("Café verde · calidad buena").assertExists()
    }

    @Test fun laPestanaMuestraCuantosSublotesHayElegidos() {
        estado = SaleUiState(inventario = inventario, elegidos = listOf(SubloteElegido(sublote(5), 100.0)))
        pantalla()
        compose.onNodeWithText("Seco (1)").assertExists()
    }
}
