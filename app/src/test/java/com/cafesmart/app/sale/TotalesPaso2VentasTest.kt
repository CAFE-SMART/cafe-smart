package com.cafesmart.app.sale

import com.cafesmart.app.viewmodel.sale.ClavePrecio
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.sale.SubloteElegido
import com.cafesmart.app.data.sale.sublotesParaVenderEjemplo
import com.cafesmart.app.viewmodel.sale.SaleUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TotalesPaso2VentasTest {
    private val inventario = sublotesParaVenderEjemplo()
    private val sublote = inventario.first { it.sublote.id == 5L }

    private fun estado(kg: Double, escrito: String) = SaleUiState(
        inventario = inventario,
        elegidos = listOf(SubloteElegido(sublote, kg)),
        textosCantidad = mapOf(5L to escrito),
        precios = mapOf(ClavePrecio(TipoCafe.SECO, Calidad.BUENA) to "20000"),
    )

    private fun SaleUiState.grupoBuena() = grupos.first { it.calidad == Calidad.BUENA }

    @Test fun ventaParcialMuestraTotalesSubtotalYLoQueQueda() {
        val estado = estado(150.0, "150")
        assertEquals("150 kg", estado.totalKgPaso2Texto)
        assertEquals("$ 3.000.000", estado.totalARecibirPaso2Texto)
        assertEquals("$ 3.000.000", estado.grupoBuena().subtotalTexto)
        assertEquals("Quedan 50 kg", estado.grupoBuena().sublotes.first { it.elegido }.quedanTexto)
    }

    // Al escribir "250" con 200 disponibles, el último valor válido fue 25: no se debe mostrar.
    @Test fun cantidadMayorALaDisponibleOcultaLosTotales() {
        val estado = estado(25.0, "250")
        assertEquals("—", estado.totalKgPaso2Texto)
        assertEquals("—", estado.totalARecibirPaso2Texto)
        assertNull(estado.grupoBuena().subtotalTexto)
        assertEquals(0, estado.indiceGrupoPorCorregir)
    }

    @Test fun cantidadVaciaOcultaLosTotales() {
        assertEquals("—", estado(2.0, "").totalKgPaso2Texto)
    }
}
