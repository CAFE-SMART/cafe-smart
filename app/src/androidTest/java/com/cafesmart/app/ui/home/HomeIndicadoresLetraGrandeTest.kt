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
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.viewmodel.home.ComprasDelDia
import com.cafesmart.app.viewmodel.home.SubloteInicio
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.home.HomeUiState
import com.cafesmart.app.viewmodel.inventory.resumirInventario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class HomeIndicadoresLetraGrandeTest {
    @get:Rule val compose = createComposeRule()

    private val textos = listOf("Compré", "Vendí", "Gasté", "5.000 kg", "12345,5 kg", "$ 1.250.000")

    private fun comprobarSinCorte(escala: Float, anchoPantalla: Dp = 375.dp) {
        compose.setContent {
            val densidad = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(densidad.density, escala)) {
                CafesmartTheme {
                    Box(Modifier.width(anchoPantalla)) {
                        HomeScreen(estado = HomeUiState(
                            resumirInventario(emptyList(), 10_000.0), tieneCompras = true, cargando = false,
                            delDia = ComprasDelDia(6, 5_000.0, 1), kgVendidos = 12_345.5,
                            gastosDeHoy = 1_250_000,
                        ))
                    }
                }
            }
        }
        for (texto in textos) comprobarTexto(texto, "Inicio con letra $escala y pantalla de $anchoPantalla")
    }

    @Test fun letraNormal() = comprobarSinCorte(1.0f)

    @Test fun letraDelTelefonoDeLaUsuaria() = comprobarSinCorte(1.1f)

    @Test fun letraGrande() = comprobarSinCorte(1.5f)

    @Test fun letraMaximaEnPantallaPequena() = comprobarSinCorte(2.0f, anchoPantalla = 320.dp)

    @Test fun pantallaPequena() = comprobarSinCorte(1.0f, anchoPantalla = 320.dp)

    @Test fun pantallaPequenaConLaLetraDeLaUsuaria() = comprobarSinCorte(1.1f, anchoPantalla = 320.dp)

    // Fila de "Café más antiguo" con el peor caso: letra máxima, pantalla pequeña y textos largos.
    @Test fun filaDeSubloteConLetraMaxima() {
        compose.setContent {
            val densidad = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(densidad.density, 2.0f)) {
                CafesmartTheme {
                    Box(Modifier.width(288.dp)) {
                        FilaSublote(SubloteInicio(128, TipoCafe.TRILLADO, Calidad.REGULAR, 365, 12_345.5), onClick = {})
                    }
                }
            }
        }
        for (texto in listOf("#128", "12345,5 kg", "Hace 365 días", "Trillado", "Regular")) {
            comprobarTexto(texto, "la fila del sublote")
        }
    }

    private fun comprobarTexto(texto: String, donde: String) {
        val resultados = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(texto, useUnmergedTree = true)
            .fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(resultados)
        val layout = resultados.single()
        assertFalse("«$texto» se corta en $donde", layout.didOverflowWidth)
        assertFalse("«$texto» se elide en $donde", layout.isLineEllipsized(0))
        assertEquals(1, layout.lineCount)
    }
}
