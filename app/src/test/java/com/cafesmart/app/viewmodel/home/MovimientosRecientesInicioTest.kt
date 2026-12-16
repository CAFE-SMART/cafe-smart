package com.cafesmart.app.viewmodel.home

import com.cafesmart.app.data.finanzas.CompraRegistrada
import com.cafesmart.app.data.finanzas.TipoMovimiento
import com.cafesmart.app.data.local.VentaInicioFila
import com.cafesmart.app.data.model.Fecha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// "Movimientos de hoy" en Inicio: se ven los MOVIMIENTOS_EN_INICIO mas recientes (HomeScreen hace el take).
class MovimientosRecientesInicioTest {

    private val dia = Fecha(28, 11, 2026)

    private fun compra(productor: String, instante: Long) = CompraRegistrada(dia, 1_000, productor, instante = instante)

    private fun venta(id: Long, instante: Long, cliente: String) =
        VentaInicioFila(id, instante, cliente, 2_000L, 10.0, "SECO")

    private fun enInicio(compras: List<CompraRegistrada> = emptyList(), ventas: List<VentaInicioFila> = emptyList()) =
        movimientosDelDia(compras, ventas, emptyList()).take(MOVIMIENTOS_EN_INICIO)

    @Test fun inicioMuestraDosMovimientos() {
        assertEquals(2, MOVIMIENTOS_EN_INICIO)
    }

    @Test fun sinMovimientosNoMuestraNinguno() {
        assertTrue(enInicio().isEmpty())
    }

    @Test fun conUnoMuestraEseUno() {
        assertEquals(listOf("Ana"), enInicio(compras = listOf(compra("Ana", 1))).map { it.titulo })
    }

    @Test fun conExactamenteDosLosMuestraDelMasRecienteAlMasAntiguo() {
        val compras = listOf(compra("Antigua", 1), compra("Reciente", 2))

        assertEquals(listOf("Reciente", "Antigua"), enInicio(compras = compras).map { it.titulo })
    }

    @Test fun conTresOMasSalenSoloLosDosMasRecientesAunqueLleguenDesordenados() {
        val compras = listOf(compra("C2", 2), compra("C4", 4), compra("C1", 1), compra("C3", 3))

        assertEquals(listOf("C4", "C3"), enInicio(compras = compras).map { it.titulo })
    }

    @Test fun comprasYVentasCompitenPorLaHoraYNoPorElTipo() {
        val compras = listOf(compra("Compra 10", 10), compra("Compra 30", 30))
        val ventas = listOf(venta(1, 20, "Venta 20"), venta(2, 40, "Venta 40"))

        val movimientos = enInicio(compras, ventas)

        assertEquals(listOf("Venta 40", "Compra 30"), movimientos.map { it.titulo })
        assertEquals(listOf(TipoMovimiento.VENTA, TipoMovimiento.COMPRA), movimientos.map { it.tipo })
    }

    // Una venta de varios sublotes ocupa un solo puesto.
    @Test fun unaVentaConDosSublotesCuentaComoUnSoloMovimiento() {
        val ventas = listOf(venta(1, 20, "Trilladora"), venta(1, 20, "Trilladora"))

        val movimientos = enInicio(listOf(compra("Ana", 10)), ventas)

        assertEquals(listOf("Trilladora", "Ana"), movimientos.map { it.titulo })
        assertEquals("2 sublotes · 20 kg", movimientos.first().detalle)
    }
}
