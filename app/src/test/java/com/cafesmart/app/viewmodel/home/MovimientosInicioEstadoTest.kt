package com.cafesmart.app.viewmodel.home

import com.cafesmart.app.data.finanzas.CompraRegistrada
import com.cafesmart.app.data.finanzas.VentaRegistrada
import com.cafesmart.app.data.model.Fecha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Estado de "Movimientos recientes" en Inicio: carga, error, vacío y lista (máximo 3, el más reciente primero).
class MovimientosInicioEstadoTest {
    private val hoy = Fecha(28, 11, 2026)
    private val ayer = Fecha(27, 11, 2026)

    private fun compra(n: Int, fecha: Fecha = ayer) = CompraRegistrada(fecha, 1_000, "C$n", instante = n.toLong())
    private fun venta(n: Int, fecha: Fecha = ayer) = VentaRegistrada(fecha, 1.0, 20_000.0, 10_000.0, 0.0, "V$n", instante = n.toLong())

    private fun estado(compras: List<CompraRegistrada>, ventas: List<VentaRegistrada> = emptyList()) =
        estadoMovimientosInicio(false, null, movimientosRecientes(compras, ventas), hoy)

    @Test fun baseVaciaDiceQueNoHayMovimientosRecientes() {
        assertEquals(EstadoMovimientosInicio.Vacio, estado(emptyList()))
        assertEquals("No hay movimientos recientes", TITULO_SIN_MOVIMIENTOS)
        assertTrue(TEXTO_SIN_MOVIMIENTOS.contains("Aquí aparecerán"))
    }

    @Test fun mientrasCargaOConErrorNoSeDiceQueEstaVacio() {
        assertEquals(EstadoMovimientosInicio.Cargando, estadoMovimientosInicio(true, null, emptyList(), hoy))
        // El error gana a la carga: se muestra el mensaje y "Reintentar".
        assertEquals(EstadoMovimientosInicio.Error("Falló"), estadoMovimientosInicio(true, "Falló", emptyList(), hoy))
        assertEquals(EstadoMovimientosInicio.Error("Falló"), estadoMovimientosInicio(false, "Falló", emptyList(), hoy))
    }

    @Test fun unoDosYTresMovimientosSeMuestranTodosDelMasRecienteAlMasAntiguo() {
        for (n in 1..3) {
            val e = estado((1..n).map { compra(it) }) as EstadoMovimientosInicio.Lista
            assertEquals(n, e.movimientos.size)
            assertEquals((n downTo 1).map { "Compra · C$it" }, e.movimientos.map { it.titulo })
        }
    }

    @Test fun conMasDeTresSoloLosTresMasRecientesMezclandoComprasYVentas() {
        val e = estado(listOf(compra(1), compra(4)), listOf(venta(2), venta(5), venta(3))) as EstadoMovimientosInicio.Lista
        assertEquals(listOf("Venta · V5", "Compra · C4", "Venta · V3"), e.movimientos.map { it.titulo })
    }

    @Test fun sinMovimientosDeHoySeAvisaSinOcultarLosAnteriores() {
        val e = estado(listOf(compra(1, ayer), compra(2, ayer))) as EstadoMovimientosInicio.Lista
        assertTrue(e.ningunoHoy)
        assertEquals(2, e.movimientos.size)
        assertEquals("No hay movimientos registrados hoy", AVISO_SIN_MOVIMIENTOS_HOY)
        // Con uno de hoy, no hay aviso.
        assertFalse((estado(listOf(compra(1, ayer), compra(2, hoy))) as EstadoMovimientosInicio.Lista).ningunoHoy)
    }

    @Test fun unaVentaDeVariosSublotesEsUnSoloMovimiento() {
        val partes = listOf(
            VentaRegistrada(hoy, 20.0, 15_000.0, 10_000.0, 0.0, "Trilladora", "Café seco · 20 kg", instante = 9, ventaId = 7),
            VentaRegistrada(hoy, 30.0, 22_000.0, 10_000.0, 0.0, "Trilladora", "Café seco · 30 kg", instante = 9, ventaId = 7),
        )
        val e = estadoMovimientosInicio(false, null, movimientosRecientes(emptyList(), partes), hoy) as EstadoMovimientosInicio.Lista
        val m = e.movimientos.single()
        assertEquals("Venta · Trilladora", m.titulo)
        assertEquals("2 sublotes · 50 kg", m.detalle)
        assertEquals(300_000L + 660_000L, m.montoPesos)
    }
}
