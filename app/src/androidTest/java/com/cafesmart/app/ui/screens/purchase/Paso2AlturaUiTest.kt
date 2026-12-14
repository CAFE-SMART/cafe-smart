package com.cafesmart.app.ui.screens.purchase

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.purchase.CafeFormulario
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.purchase.PurchaseUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Mide en dp el alto del paso 2 de Compras con datos fijos, para comparar antes y después de la optimización visual
// (docs/validacion/compras-paso2/03-implementacion.md). Los valores se escriben en logcat con la etiqueta
// "MedidaPaso2". La prueba solo falla si algo no se dibuja; no fija alturas para no atar el diseño a un número.
class Paso2AlturaUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val cafeCompleto1 = CafeFormulario(tipoCafe = "Verde", calidad = Calidad.BUENA, peso = "12.5", precio = "15000")
    private val cafeCompleto2 = CafeFormulario(tipoCafe = "Trillado", calidad = Calidad.MALA, peso = "8", precio = "9000")

    private fun medir(caso: String, estado: PurchaseUiState, tamano: DpSize, letra: Float) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(tamano) then DeviceConfigurationOverride.FontScale(letra)) {
                CafesmartTheme {
                    PurchaseStep2Screen(
                        estado = estado,
                        onTipoCafeChange = { _, _ -> }, onCalidadChange = { _, _ -> }, onPesoChange = { _, _ -> },
                        onPrecioChange = { _, _ -> }, onQuitarCafe = {}, onAbrirCafe = {}, onAgregarCafe = {},
                        onFechaChange = {}, onContinuar = {}, onBack = {}
                    )
                }
            }
        }
        compose.waitForIdle()
        fun alto(tag: String): Dp? = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
            .firstOrNull()?.let { compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot().height }
        fun abajo(tag: String): Dp? = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()
            .firstOrNull()?.let { compose.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot().bottom }
        val encabezado = alto("compra_paso2_encabezado")!!
        val contenido = alto("compra_paso2_contenido")!!
        val pie = alto("compra_paso2_pie")!!
        val visible = tamano.height - pie
        val partes = listOf("compra_tira_1", "compra_tarjeta_1", "compra_tarjeta_2", "compra_agregar", "compra_fecha")
            .mapNotNull { t -> alto(t)?.let { "$t=${redondo(it)}" } }
        // Campos que se ven completos al abrir la pantalla, sin desplazar (su borde inferior queda sobre el pie).
        val aLaVista = listOf("compra_tipo_Trillado", "compra_calidad_Mala", "compra_peso_1", "compra_precio_1",
            "compra_peso_2", "compra_precio_2", "compra_agregar", "compra_fecha")
            .filter { t -> abajo(t)?.let { it <= visible } == true }
        val linea = "$caso | pantalla=${tamano.width.value.toInt()}x${tamano.height.value.toInt()} letra=$letra | " +
            "encabezado=${redondo(encabezado)} contenido=${redondo(contenido)} total_desplazable=${redondo(encabezado + contenido)} " +
            "pie=${redondo(pie)} alto_visible=${redondo(visible)} desplazamiento=${redondo(encabezado + contenido - visible)} | " +
            partes.joinToString(" ") + " | a_la_vista=" + aLaVista.joinToString(",")
        Log.i("MedidaPaso2", linea)
        assertTrue(contenido > 0.dp && pie > 0.dp)
    }

    private fun redondo(d: Dp) = String.format(java.util.Locale.ROOT, "%.1f", d.value)

    @Test fun unCafeVacio390() =
        medir("1_cafe_vacio", PurchaseUiState(paso = 2, cafes = listOf(CafeFormulario())), DpSize(390.dp, 844.dp), 1f)

    @Test fun dosCafes390() =
        medir("2_cafes", PurchaseUiState(paso = 2, cafes = listOf(cafeCompleto1, cafeCompleto2), cafeAbierto = 1), DpSize(390.dp, 844.dp), 1f)

    @Test fun unCafeVacio320LetraGrande() =
        medir("1_cafe_vacio_pequena", PurchaseUiState(paso = 2, cafes = listOf(CafeFormulario())), DpSize(320.dp, 568.dp), 1.3f)

    @Test fun dosCafes320LetraGrande() =
        medir("2_cafes_pequena", PurchaseUiState(paso = 2, cafes = listOf(cafeCompleto1, cafeCompleto2), cafeAbierto = 1), DpSize(320.dp, 568.dp), 1.3f)
}
