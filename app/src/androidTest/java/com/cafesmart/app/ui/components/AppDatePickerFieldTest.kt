package com.cafesmart.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.ui.theme.CafesmartTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/**
 * Contrato del campo común: sin modelos de gastos, compras ni reglas de negocio. Desde la unificación abre
 * CalendarioCafeSmart (el calendario de Compras y Ventas) en vez del nativo de Android; el contrato es el mismo.
 */
class AppDatePickerFieldTest {
    @get:Rule val compose = createComposeRule()
    private val fecha = mutableStateOf(Fecha(5, 11, 2026))
    private val revision = mutableIntStateOf(0)
    private val visible = mutableStateOf(true)
    private val enabled = mutableStateOf(true)
    private var avisos = 0
    private var versionNotificada = -1

    private fun montar(error: String? = null, fechaMaxima: Fecha? = null) {
        compose.setContent {
            val version = revision.intValue
            CafesmartTheme {
                Box(Modifier.fillMaxWidth().padding(20.dp)) {
                    if (visible.value) AppDatePickerField(
                        label = "Fecha de operación", fecha = fecha.value,
                        onFechaChange = { fecha.value = it; avisos++; versionNotificada = version },
                        formato = { String.format(Locale.ROOT, "%02d/%02d/%04d", it.dia, it.mes, it.anio) },
                        enabled = enabled.value, error = error, fechaMaxima = fechaMaxima
                    )
                }
            }
        }
    }

    private fun abrir() { compose.onNodeWithContentDescription("Seleccionar fecha").performClick() }
    private fun elegir(dia: Int) { compose.onNode(diaDelCalendario(dia)).performClick() }
    private fun aceptar() = compose.onNodeWithTag("calendario_aceptar")
    private fun cancelar() = compose.onNodeWithTag("calendario_cancelar")

    @Test fun C01_fechaInicialYConfirmacion() {
        montar(); abrir()
        compose.onNode(diaDelCalendario(5) and isSelected()).assertExists()
        elegir(6); aceptar().performClick()
        compose.onNodeWithText("06/11/2026").assertIsDisplayed()
        compose.runOnIdle { assertEquals(Fecha(6, 11, 2026), fecha.value); assertEquals(1, avisos) }
    }

    @Test fun C02_cancelarNoNotificaNiModifica() {
        montar(); abrir(); elegir(9); cancelar().performClick()
        compose.onNodeWithText("05/11/2026").assertIsDisplayed()
        compose.runOnIdle { assertEquals(Fecha(5, 11, 2026), fecha.value); assertEquals(0, avisos) }
    }

    @Test fun C03_recomposicionConDialogoAbierto() {
        montar(); abrir(); elegir(7)
        compose.runOnIdle { revision.intValue++ }
        // Una sola ventana y la selección no se reinicia.
        compose.onAllNodesWithTag("calendario_aceptar").assertCountEquals(1)
        compose.onNode(diaDelCalendario(7) and isSelected()).assertExists()
        aceptar().performClick()
        compose.runOnIdle { assertEquals(1, avisos); assertEquals(1, versionNotificada) }
    }

    @Test fun C04_deshabilitadoYMensajeAccesible() {
        enabled.value = false; montar("Fecha no permitida por el formulario")
        val campo = compose.onNodeWithContentDescription("Seleccionar fecha")
        campo.assertIsNotEnabled()
        campo.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        campo.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "05/11/2026"))
        campo.assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Fecha no permitida por el formulario"))
        compose.onNodeWithText("Fecha no permitida por el formulario").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, avisos) }
    }

    @Test fun C05_retirarCampoCierraVentana() {
        montar(); abrir(); compose.runOnIdle { visible.value = false }
        compose.waitForIdle()
        aceptar().assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, avisos) }
    }

    @Test fun C06_areaTactilYAperturasSucesivas() {
        montar()
        compose.onNodeWithContentDescription("Seleccionar fecha").assertHeightIsAtLeast(48.dp)
        repeat(2) { abrir(); aceptar().assertIsDisplayed(); cancelar().performClick() }
        compose.runOnIdle { assertEquals(0, avisos); assertEquals(Fecha(5, 11, 2026), fecha.value) }
    }

    @Test fun C07_sinFechasFuturasLosDiasDespuesDelMaximoNoSeEligen() {
        montar(fechaMaxima = Fecha(10, 11, 2026)); abrir()
        compose.onNode(diaDelCalendario(10)).assertIsEnabled()
        compose.onNode(diaDelCalendario(11)).assertIsNotEnabled()
        cancelar().performClick()
    }
}

/**
 * Un día del calendario de Material: botón cuyo texto o descripción trae ese número de día ("jueves, 6 de noviembre
 * de 2026"). El año se quita antes de buscar para que "2026" no cuente como día 6, y un número pegado a "/" no
 * cuenta, para que el campo "05/11/2026" no pase por el día 11.
 */
fun diaDelCalendario(dia: Int): SemanticsMatcher = SemanticsMatcher("día $dia del calendario") { nodo ->
    val textos = (nodo.config.getOrElse(SemanticsProperties.Text) { emptyList() }.map { it.text } +
        nodo.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }).joinToString(" ")
    nodo.config.getOrNull(SemanticsProperties.Role) == Role.Button &&
        Regex("(^|[^\\d/])$dia([^\\d/]|$)").containsMatchIn(textos.replace(Regex("\\d{4}"), " "))
}
