package com.cafesmart.app.ui.settings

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
import androidx.compose.ui.unit.dp
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.settings.PerfilUsuario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class AtajosAjustesUiTest {
    @get:Rule val compose = createComposeRule()

    // Con la letra máxima y una pantalla pequeña, las etiquetas de los atajos se encogen: no parten palabras.
    @Test fun etiquetasDeLosAtajosNoParten() {
        compose.setContent {
            val densidad = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(densidad.density, 2.0f)) {
                CafesmartTheme {
                    Box(Modifier.width(320.dp)) {
                        SettingsScreen(
                            perfil = PerfilUsuario(), mostrarConfirmacion = false, onBack = {},
                            onInformacionEmpresa = {}, onResumenFinanciero = {}, onPedirCerrarSesion = {},
                            onCancelarCierre = {}, onConfirmarCierre = {},
                        )
                    }
                }
            }
        }
        for (texto in listOf("Registrar\ngasto", "Iniciar\nsecado", "Ver\ngastos", "Ver\nsecados")) {
            val resultados = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(texto, useUnmergedTree = true)
                .fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(resultados)
            val layout = resultados.single()
            assertEquals("«$texto» parte una palabra", 2, layout.lineCount)
            assertFalse("«$texto» se corta", layout.didOverflowWidth)
        }
    }
}
