package com.cafesmart.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.home.HomeUiState
import com.cafesmart.app.viewmodel.inventory.resumirInventario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

// Las etiquetas del resumen del día se leen completas con la letra del teléfono aumentada y en pantallas pequeñas.
// En un Xiaomi, con letra 1,5 o con pantalla de 320 dp, "Kg comprados" se cortaba como "Kg compra…".
class HomeIndicadoresLetraGrandeTest {
    @get:Rule val compose = createComposeRule()

    // Las dos etiquetas largas de la segunda fila; "Compras" y "Ventas" caben de sobra.
    private val etiquetas = listOf("Kg comprados", "Kg vendidos")

    // unaLinea: con la letra normal o la ampliada a 1,1 cada etiqueta cabe en una línea. Antes "Kg comprados"
    // bajaba a dos líneas junto al ícono y su tarjeta quedaba más alta que la de "Kg vendidos".
    private fun comprobarSinCorte(escala: Float, anchoPantalla: Dp = 375.dp, unaLinea: Boolean = false) {
        compose.setContent {
            val densidad = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(densidad.density, escala)) {
                CafesmartTheme {
                    Box(Modifier.width(anchoPantalla)) {
                        HomeScreen(estado = HomeUiState(resumirInventario(emptyList(), 0.0), hoy = Fecha(28, 11, 2026)))
                    }
                }
            }
        }
        for (etiqueta in etiquetas) {
            val resultados = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(etiqueta, useUnmergedTree = true)
                .fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(resultados)
            // El defecto era el texto recortado con puntos suspensivos ("Kg compra…"). hasVisualOverflow no
            // sirve aquí: también se activa por el interlineado ajustado (13 sp) aunque no se corte nada.
            val texto = resultados.single()
            assertFalse(
                "«$etiqueta» se corta con letra $escala y pantalla de $anchoPantalla",
                texto.isLineEllipsized(texto.lineCount - 1)
            )
            if (unaLinea) assertEquals("«$etiqueta» con letra $escala y pantalla de $anchoPantalla", 1, texto.lineCount)
        }
    }

    @Test fun letraNormal() = comprobarSinCorte(1.0f, unaLinea = true)

    @Test fun letraDelTelefonoDeLaUsuaria() = comprobarSinCorte(1.1f, unaLinea = true)

    @Test fun letraGrande() = comprobarSinCorte(1.5f)

    @Test fun letraMaxima() = comprobarSinCorte(2.0f)

    @Test fun pantallaPequena() = comprobarSinCorte(1.0f, anchoPantalla = 320.dp, unaLinea = true)

    @Test fun pantallaPequenaConLaLetraDeLaUsuaria() = comprobarSinCorte(1.1f, anchoPantalla = 320.dp, unaLinea = true)
}
