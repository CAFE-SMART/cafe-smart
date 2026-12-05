package com.cafesmart.app.ui.components

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextRange
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.MAX_CARACTERES_BUSQUEDA
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Límite silencioso de 100 caracteres de la barra común de búsqueda. */
@OptIn(ExperimentalTestApi::class)
class BarraBusquedaUiTest {
    @get:Rule val compose = createComposeRule()

    private val texto = mutableStateOf("")
    private var avisos = 0

    private fun montar() {
        compose.setContent {
            CafesmartTheme {
                BarraBusqueda(
                    valor = texto.value,
                    onValueChange = { texto.value = it; avisos++ },
                    placeholder = "Buscar",
                    onLimpiar = { texto.value = "" },
                    modifier = Modifier.testTag("barra")
                )
            }
        }
    }

    private val barra get() = compose.onNodeWithTag("barra")

    @Test fun L01_escribirMasDeCienNoEntraNiAvisa() {
        montar()
        barra.performTextInput("a")
        compose.runOnIdle { assertEquals("a", texto.value) }
        barra.performTextInput("a".repeat(98))
        compose.runOnIdle { assertEquals(99, texto.value.length) }
        barra.performTextInput("a")
        compose.runOnIdle { assertEquals(MAX_CARACTERES_BUSQUEDA, texto.value.length) }
        val antes = compose.runOnIdle { avisos }
        // Mantener la tecla: diez intentos más no cambian el texto ni vuelven a avisar.
        repeat(10) { barra.performTextInput("a") }
        compose.runOnIdle {
            assertEquals(MAX_CARACTERES_BUSQUEDA, texto.value.length)
            assertEquals(antes, avisos)
        }
    }

    @Test fun L02_pegarMilCaracteresDejaCien() {
        montar()
        barra.performTextReplacement("b".repeat(1_000))
        compose.runOnIdle { assertEquals("b".repeat(MAX_CARACTERES_BUSQUEDA), texto.value) }
    }

    @Test fun L03_borrarYReemplazarSeleccionEnElLimite() {
        montar()
        barra.performTextReplacement("c".repeat(1_000))
        barra.performKeyInput { pressKey(Key.Backspace) }
        compose.runOnIdle { assertEquals(99, texto.value.length) }
        barra.performTextInput("d")
        compose.runOnIdle { assertEquals("c".repeat(99) + "d", texto.value) }
        // Seleccionar las 5 primeras y escribir encima.
        barra.performTextInputSelection(TextRange(0, 5))
        barra.performTextInput("Jose")
        compose.runOnIdle { assertEquals("Jose" + "c".repeat(94) + "d", texto.value) }
    }

    @Test fun L04_laXLimpiaDesdeElLimite() {
        montar()
        barra.performTextReplacement("e".repeat(1_000))
        compose.onNodeWithContentDescription("Limpiar búsqueda").performClick()
        compose.runOnIdle { assertEquals("", texto.value) }
    }
}
