package com.cafesmart.app.purchase

import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.viewmodel.purchase.PurchaseUiState
import com.cafesmart.app.viewmodel.purchase.fechaDeHoy
import com.cafesmart.app.viewmodel.purchase.formatoFechaCorta
import com.cafesmart.app.viewmodel.purchase.formatoFechaLarga
import org.junit.Assert.assertEquals
import org.junit.Test

// Fecha compacta de la tarjeta "Fecha de compra" del paso 2 de Compras ("Hoy, 12 dic. 2026").
class FechaCortaTest {
    private val hoy = Fecha(12, 12, 2026)

    @Test fun hoyLlevaElPrefijo() {
        assertEquals("Hoy, 12 dic. 2026", formatoFechaCorta(hoy, hoy))
    }

    @Test fun otroDiaSinPrefijo() {
        assertEquals("2 jun. 2026", formatoFechaCorta(Fecha(2, 6, 2026), hoy))
        assertEquals("31 ene. 2027", formatoFechaCorta(Fecha(31, 1, 2027), hoy))
    }

    @Test fun losDoceMesesEnEspanolDeColombia() {
        val esperados = listOf("ene.", "feb.", "mar.", "abr.", "may.", "jun.", "jul.", "ago.", "sept.", "oct.", "nov.", "dic.")
        esperados.forEachIndexed { i, mes ->
            assertEquals("1 $mes 2026", formatoFechaCorta(Fecha(1, i + 1, 2026), hoy))
        }
    }

    // La fecha larga (paso 3 y TalkBack) no cambia.
    @Test fun laFechaLargaSigueIgual() {
        assertEquals("Hoy, 12 de diciembre de 2026", formatoFechaLarga(hoy, hoy))
        val estado = PurchaseUiState(paso = 2, fecha = fechaDeHoy())
        assertEquals(formatoFechaCorta(fechaDeHoy(), fechaDeHoy()), estado.fechaTextoCorto)
        assertEquals(formatoFechaLarga(fechaDeHoy(), fechaDeHoy()), estado.fechaTexto)
    }
}
