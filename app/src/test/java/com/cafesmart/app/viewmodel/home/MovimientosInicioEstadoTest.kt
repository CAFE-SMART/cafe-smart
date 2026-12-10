package com.cafesmart.app.viewmodel.home

import com.cafesmart.app.data.finanzas.CompraRegistrada
import com.cafesmart.app.data.finanzas.TipoMovimiento
import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.VentaInicioFila
import com.cafesmart.app.data.model.Fecha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MovimientosInicioEstadoTest {
    private val dia = Fecha(28, 11, 2026)

    @Test fun unaVentaUsaElImporteGuardadoAunqueTengaVariosSublotes() {
        val filas = listOf(
            VentaInicioFila(7, 9, "Trilladora", 960_000L, 20.0, "SECO"),
            VentaInicioFila(7, 9, "Trilladora", 960_000L, 30.0, "VERDE"),
        )
        assertEquals(
            MovimientoHoy(TipoMovimiento.VENTA, "Trilladora", "2 sublotes · 50 kg", 960_000L, 9),
            movimientosDelDia(emptyList(), filas, emptyList()).single(),
        )
    }

    @Test fun comprasVentasYGastosSeIntercalanPorHoraSinPerderFilas() {
        val compras = listOf(CompraRegistrada(dia, 1_000, "Andrés", instante = 4), CompraRegistrada(dia, 2_000, instante = 2))
        val ventas = listOf(VentaInicioFila(1, 5, null, 30_000L, 10.0, "TRILLADO"))
        val gastos = listOf(GastoEntity(1, "Flete", tipo = "TRANSPORTE", monto = 15_000, fecha = 3,
            estadoPago = "PAGADO", aplicaA = "GENERAL"))

        val movimientos = movimientosDelDia(compras, ventas, gastos)
        assertEquals(listOf(5L, 4L, 3L, 2L), movimientos.map { it.instante })
        assertEquals(listOf("Sin registrar", "Andrés", "Transporte", "Sin registrar"), movimientos.map { it.titulo })
        assertEquals("Café trillado · 10 kg", movimientos.first().detalle)
        assertEquals("Flete", movimientos[2].detalle)
        assertTrue(movimientos.all { it.montoPesos > 0 })
    }
}
