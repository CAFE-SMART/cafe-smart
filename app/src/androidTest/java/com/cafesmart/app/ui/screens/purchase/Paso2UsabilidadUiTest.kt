package com.cafesmart.app.ui.screens.purchase

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.purchase.CafeFormulario
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.purchase.AVISO_FALTA_CALIDAD
import com.cafesmart.app.viewmodel.purchase.AVISO_TARJETA_VACIA
import com.cafesmart.app.viewmodel.purchase.AYUDA_CALIDAD
import com.cafesmart.app.viewmodel.purchase.AYUDA_TIPO_CAFE
import com.cafesmart.app.viewmodel.purchase.LEYENDA_OBLIGATORIO
import com.cafesmart.app.viewmodel.purchase.PurchaseUiState
import com.cafesmart.app.viewmodel.purchase.limpiarPeso
import com.cafesmart.app.viewmodel.purchase.limpiarPrecio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

// Mejora de usabilidad del paso 2 de Compras (Figma 4499:1900). Casos CP-01 a CP-10 y CP-15 del plan de pruebas
// (docs/validacion/compras-paso2/01-diagnostico-y-propuesta.md §8). La pantalla recibe el estado como lo hace el
// ViewModel; las acciones lo cambian aqui mismo para no depender de Room.
class Paso2UsabilidadUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var estado by mutableStateOf(PurchaseUiState(paso = 2, cafes = listOf(CafeFormulario())))
    private var continuar = 0

    private fun cafe() = estado.cafes[0]
    private fun cambiar(nuevo: CafeFormulario) { estado = estado.copy(cafes = listOf(nuevo)) }

    private fun pantalla(tamano: DpSize? = null, letra: Float = 1f) {
        compose.setContent {
            val config = if (tamano != null) DeviceConfigurationOverride.ForcedSize(tamano) then DeviceConfigurationOverride.FontScale(letra)
            else DeviceConfigurationOverride.FontScale(letra)
            DeviceConfigurationOverride(config) {
                CafesmartTheme {
                    PurchaseStep2Screen(
                        estado = estado,
                        onTipoCafeChange = { _, t -> cambiar(cafe().copy(tipoCafe = t)) },
                        onCalidadChange = { _, c -> cambiar(cafe().copy(calidad = c)) },
                        onPesoChange = { _, t -> cambiar(cafe().copy(peso = limpiarPeso(t))) },
                        onPrecioChange = { _, t -> cambiar(cafe().copy(precio = limpiarPrecio(t))) },
                        onQuitarCafe = {}, onAbrirCafe = {}, onAgregarCafe = {}, onFechaChange = {},
                        onContinuar = { continuar++ }, onBack = {}
                    )
                }
            }
        }
    }

    private fun tipo(nombre: String) = compose.onNodeWithTag("compra_tipo_$nombre")
    private fun calidad(nombre: String) = compose.onNodeWithTag("compra_calidad_$nombre")
    private fun continuarBoton() = compose.onNode(hasText("Continuar") and hasClickAction())
    private fun marcasDentro(tag: String) =
        compose.onAllNodes(hasTestTag("marca_seleccionado") and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)

    // CP-01, CP-02, CP-03 y CP-06
    @Test fun cargaConAyudasLeyendaYAvisoDeTarjetaVacia() {
        pantalla()
        compose.onNodeWithText(AYUDA_TIPO_CAFE).assertIsDisplayed()
        compose.onNodeWithText(AYUDA_CALIDAD).assertIsDisplayed()
        compose.onNodeWithText(LEYENDA_OBLIGATORIO).assertIsDisplayed()
        compose.onNodeWithText(AVISO_TARJETA_VACIA).assertIsDisplayed()
        continuarBoton().assertIsDisplayed().assertIsNotEnabled()
        // Los totales estan en el pie, fijos abajo, con el teclado cerrado.
        compose.onNodeWithTag("compra_paso2_totales").assertIsDisplayed()
    }

    // CP-04 y CP-09: la opcion elegida lleva chulo; al cambiar solo queda la nueva. Pasilla no tiene descripcion.
    @Test fun elegirYCambiarTipoDeCafe() {
        pantalla()
        tipo("Verde").performClick()
        tipo("Verde").assertIsSelected()
        assertEquals(1, marcasDentro("compra_tipo_Verde").fetchSemanticsNodes().size)
        compose.onNodeWithText("Verde: café que aún requiere secado.").assertIsDisplayed()

        tipo("Seco").performClick()
        tipo("Seco").assertIsSelected()
        tipo("Verde").assertIsNotSelected()
        assertEquals(0, marcasDentro("compra_tipo_Verde").fetchSemanticsNodes().size)
        compose.onNodeWithText("Seco: café que ya pasó por el proceso de secado.").assertIsDisplayed()

        tipo("Pasilla").performClick()
        compose.onNodeWithTag("compra_descripcion_tipo").assertDoesNotExist()
        assertEquals("Pasilla", cafe().tipoCafe)
        // El aviso del pie pasa al siguiente dato que falta.
        compose.onNodeWithText(AVISO_FALTA_CALIDAD).assertIsDisplayed()
    }

    // CP-05 y CP-09
    @Test fun elegirYCambiarCalidad() {
        pantalla()
        calidad("Buena").performClick()
        calidad("Buena").assertIsSelected()
        assertEquals(1, marcasDentro("compra_calidad_Buena").fetchSemanticsNodes().size)
        calidad("Mala").performClick()
        calidad("Mala").assertIsSelected()
        calidad("Buena").assertIsNotSelected()
        assertEquals(Calidad.MALA, cafe().calidad)
    }

    // CP-07: con todo completo, Continuar se habilita y avanza.
    @Test fun formularioCompletoHabilitaContinuar() {
        pantalla()
        tipo("Verde").performClick()
        calidad("Buena").performClick()
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("compra_peso_1"))).performScrollTo().performTextInput("25")
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("compra_precio_1"))).performScrollTo().performTextInput("14000")
        compose.waitForIdle()
        continuarBoton().assertIsEnabled().performClick()
        assertEquals(1, continuar)
        assertEquals("25", cafe().peso)
        assertEquals("14000", cafe().precio)
    }

    // CP-15: TalkBack anuncia los obligatorios, el rol de boton de opcion y el encabezado.
    @Test fun semanticaParaTalkBack() {
        pantalla()
        compose.onNode(hasContentDescription("Tipo de café, obligatorio")).assertExists()
        compose.onNode(hasContentDescription("Calidad, obligatorio")).assertExists()
        compose.onNode(hasContentDescription("Peso (kg), obligatorio")).assertExists()
        compose.onNode(hasContentDescription("Precio por kg, obligatorio")).assertExists()
        compose.onNode(hasContentDescription("Los campos con asterisco son obligatorios")).assertExists()
        val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        tipo("Verde").assert(radio)
        calidad("Regular").assert(radio)
        compose.onNode(hasText("Café 1") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertExists()
    }

    // CP-10: 320 x 568 dp con letra al 130 %: todo se alcanza desplazando y Continuar sigue a la vista.
    @Test fun pantallaPequenaConLetraGrande() {
        pantalla(tamano = DpSize(320.dp, 568.dp), letra = 1.3f)
        continuarBoton().assertIsDisplayed()
        listOf("Verde", "Seco", "Pasilla", "Trillado").forEach { tipo(it).performScrollTo().assertIsDisplayed() }
        listOf("Buena", "Regular", "Mala").forEach { calidad(it).performScrollTo().assertIsDisplayed() }
        compose.onNodeWithTag("compra_peso_1").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("compra_precio_1").performScrollTo().assertIsDisplayed()
        continuarBoton().assertIsDisplayed()
    }

    // Pantalla baja para su letra (letra al 200 %, o teléfono girado) y aviso de bodega: el aviso y los totales
    // pasan al final del contenido para que no tapen el formulario.
    @Test fun letraAl200ConAvisoDeBodegaNoTapaElFormulario() = formularioVisibleConAviso(DpSize(360.dp, 564.dp), 2f)

    @Test fun apaisadoConAvisoDeBodegaNoTapaElFormulario() = formularioVisibleConAviso(DpSize(800.dp, 284.dp), 1f)

    private fun formularioVisibleConAviso(tamano: DpSize, letra: Float) {
        estado = estado.copy(capacidadKg = 1000.0, kgOcupados = 950.0)
        cambiar(CafeFormulario(tipoCafe = "Verde", calidad = Calidad.BUENA, peso = "100", precio = "15000"))
        pantalla(tamano = tamano, letra = letra)
        tipo("Verde").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("compra_peso_1").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("compra_paso2_totales").performScrollTo().assertIsDisplayed()
        continuarBoton().assertIsDisplayed()
        // El pie fijo ocupa menos de la mitad de la pantalla.
        val pie = compose.onNodeWithTag("compra_paso2_pie").getUnclippedBoundsInRoot()
        assertTrue(pie.height < tamano.height / 2)
    }

    // Teclado: al abrirse se ocultan los totales y el campo con foco sigue visible; al cerrarse vuelven los totales
    // y lo escrito se conserva. Si el dispositivo no muestra teclado en pantalla (p. ej. teclado fisico en el
    // emulador), la prueba se omite y se revisa a mano (CP-10).
    @Test fun tecladoOcultaYRestauraLosTotales() {
        cambiar(CafeFormulario(tipoCafe = "Verde", calidad = Calidad.BUENA))
        pantalla()
        val peso = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("compra_peso_1")))
        peso.performScrollTo().performClick()
        val ventana = compose.activity.window
        compose.runOnUiThread { WindowCompat.getInsetsController(ventana, ventana.decorView).show(WindowInsetsCompat.Type.ime()) }
        val salio = runCatching {
            compose.waitUntil(5_000) { compose.onAllNodesWithTagSinMerge("compra_paso2_totales").isEmpty() }
        }.isSuccess
        assumeTrue("Sin teclado en pantalla, o pantalla baja: ahí los totales van en el contenido", salio)

        peso.performTextInput("25")
        peso.assertIsDisplayed()
        continuarBoton().assertIsDisplayed()

        compose.runOnUiThread { WindowCompat.getInsetsController(ventana, ventana.decorView).hide(WindowInsetsCompat.Type.ime()) }
        compose.waitUntil(5_000) { compose.onAllNodesWithTagSinMerge("compra_paso2_totales").isNotEmpty() }
        compose.onNodeWithTag("compra_paso2_totales").assertIsDisplayed()
        compose.onNodeWithText("25 kg", substring = true).assertIsDisplayed()
        assertEquals("25", cafe().peso)
    }

    private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onAllNodesWithTagSinMerge(tag: String) =
        onAllNodes(hasTestTag(tag)).fetchSemanticsNodes()
}
