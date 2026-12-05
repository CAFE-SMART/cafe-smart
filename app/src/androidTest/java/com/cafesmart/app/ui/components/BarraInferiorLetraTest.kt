package com.cafesmart.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cafesmart.app.ui.theme.CafesmartTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

// Barra inferior: con letra 2,0 "Compras" se cortaba. Ninguna etiqueta debe desbordar su espacio a lo ancho.
class BarraInferiorLetraTest {
    @get:Rule val compose = createComposeRule()

    private val etiquetas = listOf("Inicio", "Compras", "Ventas", "Ajustes")

    private fun comprobar(escala: Float, ancho: Dp = 375.dp) {
        val pulsadas = mutableListOf<String>()
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, escala)) {
                CafesmartTheme {
                    Box(Modifier.width(ancho)) { AppBottomBar(selectedRoute = "inicio", onNavigate = { pulsadas += it }) }
                }
            }
        }
        for (etiqueta in etiquetas) {
            val r = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(etiqueta, useUnmergedTree = true)
                .fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(r)
            val t = r.single()
            assertFalse("«$etiqueta» se corta con letra $escala en $ancho", t.didOverflowWidth || t.isLineEllipsized(0))
        }
        // Las rutas no cambian.
        compose.onNodeWithText("Compras", useUnmergedTree = true).performClick()
        compose.runOnIdle { assertEquals(listOf("compras"), pulsadas) }
    }

    @Test fun letraNormal() = comprobar(1.0f)
    @Test fun letraDelTelefono() = comprobar(1.1f)
    @Test fun letraGrande() = comprobar(1.5f)
    @Test fun letraMaxima() = comprobar(2.0f)
    @Test fun letraMaximaEnPantallaPequena() = comprobar(2.0f, ancho = 320.dp)
}
