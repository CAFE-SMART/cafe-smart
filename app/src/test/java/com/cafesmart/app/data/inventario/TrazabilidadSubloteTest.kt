package com.cafesmart.app.data.inventario

import com.cafesmart.app.data.gastos.GastoDelSublote
import com.cafesmart.app.data.local.SecadoEnvioFila
import com.cafesmart.app.data.local.VentaMovimientoFila
import com.cafesmart.app.data.model.AjusteSublote
import com.cafesmart.app.data.model.AplicaGasto
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.EstadoPago
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Gasto
import com.cafesmart.app.data.model.Lote
import com.cafesmart.app.data.model.Sublote
import com.cafesmart.app.data.model.SubloteConLote
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.TipoGasto
import com.cafesmart.app.data.model.TipoMovimientoSublote
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

// Armado de "Movimientos del sublote" (RF-G-26) sin Room: orden, estados de secado, ajustes de solo humedad,
// agrupación por día y la regla "lo que salió = peso inicial − disponible".
class TrazabilidadSubloteTest {

    private val compra = Fecha(1, 6, 2026)
    private val utc = TimeZone.getTimeZone("UTC")
    private val colombia = TimeZone.getTimeZone("America/Bogota")

    private fun item(inicial: Double = 120.0, disponible: Double = 75.0, secadoId: Long? = null) = SubloteConLote(
        Sublote(
            id = 1, loteId = 1, compraId = if (secadoId == null) 1 else null, secadoId = secadoId,
            pesoInicialKg = inicial, pesoDisponibleKg = disponible, costoKg = 14_000, fechaIngreso = compra,
        ),
        Lote(1, TipoCafe.VERDE, Calidad.REGULAR),
    )

    private fun dia(d: Int, m: Int = 6) = fechaAMilis(Fecha(d, m, 2026))
    private fun venta(d: Int, kg: Double, cliente: String? = "Exportadora del Sur") =
        VentaMovimientoFila(dia(d), kg, 20_000, cliente)
    private fun secado(d: Int, kg: Double, estado: String = "FINALIZADO") = SecadoEnvioFila(dia(d), kg, estado)
    private fun ajuste(millis: Long, antes: Double, despues: Double, humedad: Double? = null) =
        AjusteSublote(subloteId = 1, pesoAnteriorKg = antes, pesoNuevoKg = despues, humedadPorcentaje = humedad, fechaMillis = millis)
    private fun gasto(d: Int, monto: Long = 45_000) = GastoDelSublote(
        Gasto(1, "Flete", "", TipoGasto.TRANSPORTE, monto, Fecha(d, 6, 2026), EstadoPago.PAGADO, AplicaGasto.SUBLOTES),
        subloteId = 1, montoAsignado = monto,
    )

    private fun armar(
        item: SubloteConLote = item(),
        ventas: List<VentaMovimientoFila> = emptyList(),
        secados: List<SecadoEnvioFila> = emptyList(),
        ajustes: List<AjusteSublote> = emptyList(),
        gastos: List<GastoDelSublote> = emptyList(),
    ) = armarMovimientos(item, "Carlos Mejía", ventas, secados, ajustes, gastos, utc)

    @Test fun compraVentaAjusteYSecadoSalenDelMasRecienteAlMasAntiguo() {
        val r = armar(
            ventas = listOf(venta(3, 10.0)),
            secados = listOf(secado(4, 20.0)),
            ajustes = listOf(ajuste(dia(2) + 3_600_000, 5.0, 4.0)),
        )
        assertEquals(
            listOf(TipoMovimientoSublote.SECADO, TipoMovimientoSublote.VENTA, TipoMovimientoSublote.AJUSTE_PESO, TipoMovimientoSublote.COMPRA),
            r.map { it.tipo },
        )
    }

    @Test fun laCompraLlevaProductorPrecioYKgIniciales() {
        val origen = armar().single()
        assertTrue(origen.esOrigen)
        assertEquals("Carlos Mejía", origen.tercero)
        assertEquals(14_000L, origen.precioKg)
        assertEquals(120.0, origen.kg, 0.0)
    }

    @Test fun unSubloteDeSecadoTieneComoOrigenElSecadoSinProductor() {
        val origen = armar(item(secadoId = 9)).single()
        assertEquals(TipoMovimientoSublote.SECADO, origen.tipo)
        assertTrue(origen.esOrigen)
        assertEquals(null, origen.tercero)
    }

    @Test fun conElMismoDiaElOrigenQuedaAlFinal() {
        val r = armar(ventas = listOf(venta(1, 10.0)))
        assertEquals(listOf(TipoMovimientoSublote.VENTA, TipoMovimientoSublote.COMPRA), r.map { it.tipo })
    }

    @Test fun unSecadoCanceladoNoAparecePeroUnoEnCursoSi() {
        val r = armar(secados = listOf(secado(3, 20.0, "CANCELADO"), secado(4, 10.0, "EN_CURSO")))
        val secados = r.filter { it.tipo == TipoMovimientoSublote.SECADO }
        assertEquals(1, secados.size)
        assertTrue(secados.single().enCurso)
    }

    @Test fun unAjusteDeSoloHumedadNoEsUnMovimientoDePeso() {
        val r = armar(ajustes = listOf(ajuste(dia(2), 100.0, 100.0, humedad = 12.0)))
        assertEquals(listOf(TipoMovimientoSublote.COMPRA), r.map { it.tipo })
    }

    @Test fun unAjusteMuestraLaMermaYSuMotivo() {
        val r = armar(ajustes = listOf(ajuste(dia(2), 100.0, 95.0).copy(motivo = "al secar")))
        val a = r.first { it.tipo == TipoMovimientoSublote.AJUSTE_PESO }
        assertEquals(5.0, a.kg, 0.0001)
        assertEquals("al secar", a.nota)
    }

    @Test fun unMotivoSinLetrasNiNumerosNoSeMuestra() {
        val r = armar(ajustes = listOf(ajuste(dia(2), 100.0, 98.0).copy(motivo = " . ")))
        assertEquals(null, r.first { it.tipo == TipoMovimientoSublote.AJUSTE_PESO }.nota)
    }

    @Test fun elAjusteSeAgrupaEnElDiaLocalDelCelular() {
        // 00:30 UTC del 3 de junio = 19:30 del 2 de junio en Colombia.
        val instante = dia(3) + 30 * 60_000L
        val local = armarMovimientos(item(), null, emptyList(), emptyList(), listOf(ajuste(instante, 10.0, 9.0)), emptyList(), colombia)
        assertEquals(Fecha(2, 6, 2026), local.first { it.tipo == TipoMovimientoSublote.AJUSTE_PESO }.fecha)
        val enUtc = armar(ajustes = listOf(ajuste(instante, 10.0, 9.0)))
        assertEquals(Fecha(3, 6, 2026), enUtc.first { it.tipo == TipoMovimientoSublote.AJUSTE_PESO }.fecha)
    }

    @Test fun enElMismoDiaElAjusteSeOrdenaPorLaHoraLocalComoLasVentas() {
        // Ajuste a las 14:00 de Colombia (19:00 UTC) y venta a las 18:00: las ventas guardan el día más la hora local.
        val venta = VentaMovimientoFila(dia(2) + 18 * 3_600_000L, 5.0, 20_000, "María")
        val r = armarMovimientos(
            item(), null, listOf(venta), emptyList(),
            listOf(ajuste(dia(2) + 19 * 3_600_000L, 10.0, 9.0)), emptyList(), colombia,
        )
        assertEquals(
            listOf(TipoMovimientoSublote.VENTA, TipoMovimientoSublote.AJUSTE_PESO, TipoMovimientoSublote.COMPRA),
            r.map { it.tipo },
        )
    }

    @Test fun ventaSinClienteQuedaSinTercero() {
        val v = armar(ventas = listOf(venta(3, 10.0, cliente = null))).first { it.tipo == TipoMovimientoSublote.VENTA }
        assertEquals(null, v.tercero)
    }

    @Test fun losGastosEntranConSuMontoYNoMuevenPeso() {
        val g = armar(gastos = listOf(gasto(2))).first { it.tipo == TipoMovimientoSublote.GASTO }
        assertEquals(45_000L, g.montoPesos)
        assertEquals("Transporte", g.nota)
        assertFalse(g.muevePeso)
    }

    @Test fun ignoraMovimientosDePesoConKgCeroONegativo() {
        val r = armar(ventas = listOf(venta(3, 0.0)), secados = listOf(secado(4, -1.0)))
        assertEquals(listOf(TipoMovimientoSublote.COMPRA), r.map { it.tipo })
    }

    @Test fun agrupaPorDiaConservandoElOrden() {
        val r = armar(ventas = listOf(venta(3, 10.0), venta(3, 5.0)), ajustes = listOf(ajuste(dia(2), 9.0, 8.0)))
        val grupos = agruparPorDia(r)
        assertEquals(listOf(Fecha(3, 6, 2026), Fecha(2, 6, 2026), Fecha(1, 6, 2026)), grupos.map { it.fecha })
        assertEquals(2, grupos[0].movimientos.size)
    }

    // ── RF-G-26: la suma de los movimientos coincide con peso inicial − disponible ──
    @Test fun elResumenCuadraConLaRegla() {
        // 120 entraron; salen 40 (venta) + 5 (ajuste) = 45; quedan 75.
        val sublote = item(inicial = 120.0, disponible = 75.0)
        val r = armar(sublote, ventas = listOf(venta(3, 40.0)), ajustes = listOf(ajuste(dia(2), 80.0, 75.0)))
        val resumen = resumenMovimientos(sublote, r)
        assertEquals(120.0, resumen.entroKg, 0.0001)
        assertEquals(45.0, resumen.salioKg, 0.0001)
        assertEquals(75.0, resumen.quedaKg, 0.0001)
        assertTrue(resumen.cuadra)
    }

    @Test fun avisaCuandoLosMovimientosNoSumanElPesoDelSublote() {
        val sublote = item(inicial = 120.0, disponible = 75.0)
        val r = armar(sublote, ventas = listOf(venta(3, 40.0))) // faltan 5 kg sin movimiento
        assertFalse(resumenMovimientos(sublote, r).cuadra)
    }

    @Test fun losGastosNoRompenLaRegla() {
        val sublote = item(inicial = 100.0, disponible = 60.0)
        val r = armar(sublote, ventas = listOf(venta(3, 40.0)), gastos = listOf(gasto(2)))
        assertTrue(resumenMovimientos(sublote, r).cuadra)
    }

    @Test fun unSecadoEnCursoCuentaComoSalida() {
        val sublote = item(inicial = 100.0, disponible = 70.0)
        val r = armar(sublote, secados = listOf(secado(3, 30.0, "EN_CURSO")))
        assertTrue(resumenMovimientos(sublote, r).cuadra)
    }

    @Test fun elRuidoDeDecimalesNoDaFalsaAlarma() {
        val sublote = item(inicial = 1.0, disponible = 0.7)
        val r = armar(sublote, ventas = listOf(venta(3, 0.1), venta(3, 0.2)))
        assertTrue(resumenMovimientos(sublote, r).cuadra)
    }
}
