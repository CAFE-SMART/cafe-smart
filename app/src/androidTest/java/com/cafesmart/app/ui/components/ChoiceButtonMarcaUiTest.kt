package com.cafesmart.app.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.cafesmart.app.ui.theme.CafesmartTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

// CP-16: el chulo de ChoiceButton es opcional y apagado por defecto. Las pantallas que no lo piden
// (Nuevo productor, Ajuste de sublote, Secado paso 5) se siguen viendo igual: sin chulo y con 48 dp de alto.
class ChoiceButtonMarcaUiTest {
    @get:Rule val compose = createComposeRule()

    private fun marcasEn(tag: String) =
        compose.onAllNodes(hasTestTag("marca_seleccionado") and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
            .fetchSemanticsNodes().size

    @Test fun sinParametro_noDibujaChuloNiCambiaElAlto() {
        compose.setContent {
            CafesmartTheme {
                Row {
                    ChoiceButton("Cédula", selected = true, onClick = {}, modifier = Modifier.testTag("a"))
                    ChoiceButton("No", true, {}, Modifier.testTag("b"))
                    ChoiceButton("Pérdida física", true, {}, Modifier.testTag("c"), textoLargo = true)
                }
            }
        }
        assertEquals(0, marcasEn("a"))
        assertEquals(0, marcasEn("b"))
        assertEquals(0, marcasEn("c"))
        compose.onNodeWithTag("a").assertIsSelected().assertHeightIsEqualTo(48.dp)
        compose.onNodeWithTag("b").assertHeightIsEqualTo(48.dp)
    }

    @Test fun conMarca_soloLaOpcionElegidaLlevaChulo() {
        compose.setContent {
            CafesmartTheme {
                Row {
                    ChoiceButton("Verde", selected = true, onClick = {}, modifier = Modifier.testTag("si"), conMarca = true)
                    ChoiceButton("Seco", selected = false, onClick = {}, modifier = Modifier.testTag("no"), conMarca = true)
                }
            }
        }
        assertEquals(1, marcasEn("si"))
        assertEquals(0, marcasEn("no"))
        compose.onNodeWithTag("si").assertHeightIsEqualTo(48.dp)
    }
}
