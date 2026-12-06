package com.cafesmart.app.ui.screens.purchase

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.cafesmart.app.ui.theme.CafesmartTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

// El buscador de productores y clientes (Compras y Ventas) tiene la X de las demás búsquedas:
// borra el texto y vuelve a mostrar la lista completa. Antes solo se podía borrar letra por letra.
class BuscadorPersonasLimpiarUiTest {
    @get:Rule val compose = createComposeRule()

    private val personas = listOf("Ana Gómez", "Luis Pérez")

    @Test fun laXBorraLaBusquedaYDevuelveLaListaCompleta() {
        val busqueda = mutableStateOf("")
        compose.setContent {
            CafesmartTheme {
                BuscadorPersonas(
                    busqueda = busqueda.value,
                    titulo = "Productores",
                    mensajeListaVacia = null,
                    hayMas = false,
                    textoVerMas = "Ver más",
                    onBusquedaChange = { busqueda.value = it },
                    onVerMas = {},
                    placeholder = "Buscar productor",
                ) {
                    personas.filter { it.contains(busqueda.value, ignoreCase = true) }.forEach { Text(it) }
                }
            }
        }
        // Sin texto no hay X.
        compose.onAllNodesWithContentDescription("Limpiar búsqueda").assertCountEquals(0)

        compose.onNodeWithText("Buscar productor").performTextInput("ana")
        compose.onNodeWithText("Luis Pérez").assertDoesNotExist()

        compose.onNodeWithContentDescription("Limpiar búsqueda").performClick()
        assertEquals("", busqueda.value)
        compose.onNodeWithText("Ana Gómez").assertExists()
        compose.onNodeWithText("Luis Pérez").assertExists()
        compose.onAllNodesWithContentDescription("Limpiar búsqueda").assertCountEquals(0)
    }
}
