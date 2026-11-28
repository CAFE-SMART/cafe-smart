package com.cafesmart.app.ui.inventory

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Lote
import com.cafesmart.app.data.model.Sublote
import com.cafesmart.app.data.model.SubloteConLote
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.inventory.DetalleSubloteUiState
import com.cafesmart.app.viewmodel.inventory.armarDetalle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Inventario → Sublotes del grupo → Detalles. En el Xiaomi (letra 1,1) "Fecha de compra" se partía en
// "Fecha / de / comp / ra" porque el valor "3 de noviembre de 2026" tomaba casi todo el ancho, y "$ 200.000"
// se partía en "$" y "200.000". Se comprueba con letra 1,0 a 2,0 y en 320 dp que ninguna palabra se corte, que
// los importes queden en una línea y que se pueda bajar hasta los datos de calidad sin que los tape el pie.
class DetalleSubloteDisenoTest {
    @get:Rule val compose = createComposeRule()

    private val sublote = SubloteConLote(
        Sublote(id = 12, loteId = 1, compraId = 3, pesoInicialKg = 1_000.0, pesoDisponibleKg = 120.5, costoKg = 14_000,
            fechaIngreso = Fecha(3, 11, 2026)),
        Lote(id = 1, tipoCafe = TipoCafe.SECO, calidad = Calidad.REGULAR),
    )
    private val detalle = armarDetalle(sublote, hoy = Fecha(28, 11, 2026))

    private fun abrir(escala: Float, ancho: Dp = 375.dp, alto: Dp = 780.dp, d: com.cafesmart.app.viewmodel.inventory.DetalleSublote = detalle) {
        compose.setContent {
            val densidad = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(densidad.density, escala)) {
                CafesmartTheme {
                    Box(Modifier.width(ancho).height(alto)) {
                        DetalleSubloteScreen(DetalleSubloteUiState(cargando = false, detalle = d), {}, {}, null)
                    }
                }
            }
        }
    }

    /** Disposición de cada nodo con ese texto ("Precio por kg" está en el resumen y en la lista). */
    private fun disposiciones(texto: String): List<TextLayoutResult> {
        val nodos = compose.onAllNodesWithText(texto, useUnmergedTree = true)
        val n = nodos.fetchSemanticsNodes().size
        assertTrue("No se encontró «$texto»", n > 0)
        return (0 until n).map { i ->
            val r = mutableListOf<TextLayoutResult>()
            nodos[i].performScrollTo().fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(r)
            r.single()
        }
    }

    /** Ningún salto de línea en mitad de una palabra ("comp / ra") y sin puntos suspensivos. */
    private fun sinPalabrasCortadas(texto: String, contexto: String) {
        for (t in disposiciones(texto)) for (linea in 0 until t.lineCount - 1) {
            val fin = t.getLineEnd(linea)
            val corte = texto[fin - 1] == ' ' || texto.getOrNull(fin) == ' '
            assertTrue("«$texto» se parte en mitad de una palabra ($contexto)", corte)
        }
        for (t in disposiciones(texto)) assertFalse("«$texto» tiene puntos suspensivos ($contexto)", t.isLineEllipsized(t.lineCount - 1))
    }

    private fun enUnaLinea(texto: String, contexto: String) =
        disposiciones(texto).forEach { assertEquals("«$texto» ocupa más de una línea ($contexto)", 1, it.lineCount) }

    private fun comprobar(escala: Float, ancho: Dp = 375.dp) {
        abrir(escala, ancho)
        val contexto = "letra $escala, $ancho"
        // INV-V02, INV-V03: etiqueta y fecha completas.
        assertEquals("Fecha de compra", detalle.etiquetaFecha)
        assertEquals("3 de noviembre de 2026", detalle.fecha)
        for (etiqueta in listOf("Fecha de compra", "Tiempo en bodega", "Precio por kg", "Peso inicial", "Peso actual", "Tipo de café")) {
            sinPalabrasCortadas(etiqueta, contexto)
        }
        sinPalabrasCortadas(detalle.fecha, contexto)
        // INV-V04: importes sin partir.
        enUnaLinea(detalle.valorEnBodega, contexto)
        enUnaLinea(detalle.pesoInicial, contexto)
        // INV-V09, INV-V10 e INV-V12: se llega hasta el factor y queda por encima del pie con "Ver gastos".
        compose.onNodeWithTag("detalle_sublote_humedad_ayuda").performScrollTo().assertTextContains("Sin dato", substring = true)
        compose.onNodeWithTag("detalle_sublote_factor_ayuda").performScrollTo().assertIsDisplayed()
            .assertTextContains("Sin dato", substring = true)
        val factor = compose.onNodeWithTag("detalle_sublote_factor_ayuda").fetchSemanticsNode().boundsInRoot
        val pie = compose.onNodeWithTag("detalle_sublote_ver_gastos").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("El pie tapa los datos de calidad ($contexto)", factor.bottom <= pie.top)
    }

    @Test fun letraNormal() = comprobar(1.0f)                     // INV-V06 base
    @Test fun letraDelTelefono() = comprobar(1.1f)                // INV-V06
    @Test fun letraGrande() = comprobar(1.5f)                     // INV-V07
    @Test fun letraMaxima() = comprobar(2.0f)                     // INV-V08
    @Test fun pantallaPequena() = comprobar(1.1f, ancho = 320.dp) // INV-V05

    // En el Xiaomi (375 dp, letra 1,1) un valor de millones no cabe en tres columnas: Peso y Precio quedan arriba y
    // Valor total debajo, sin apilar las tres y sin partir ningún importe.
    @Test fun resumenEnDosFilasEnElAnchoDelTelefono() {
        abrir(1.1f, ancho = 375.dp)
        compose.onNodeWithTag("detalle_sublote_metricas_dos_filas").assertExists()
        compose.onNodeWithTag("detalle_sublote_metricas_apiladas").assertDoesNotExist()
        enUnaLinea(detalle.valorEnBodega, "letra 1,1, 375 dp")
        enUnaLinea(detalle.precioPorKg, "letra 1,1, 375 dp")
    }

    // Con importes cortos, en el ancho del Xiaomi y letra 1,0, se conservan las tres columnas del Figma.
    @Test fun resumenEnTresColumnasConImportesCortos() {
        val corto = armarDetalle(
            SubloteConLote(sublote.sublote.copy(pesoInicialKg = 50.0, pesoDisponibleKg = 50.0, costoKg = 1_000), sublote.lote),
            hoy = Fecha(28, 11, 2026),
        )
        abrir(1.0f, ancho = 411.dp, d = corto)
        compose.onNodeWithTag("detalle_sublote_metricas_dos_filas").assertDoesNotExist()
        compose.onNodeWithTag("detalle_sublote_metricas_apiladas").assertDoesNotExist()
        enUnaLinea(corto.valorEnBodega, "letra 1,0, 411 dp, importes cortos")
    }
}
