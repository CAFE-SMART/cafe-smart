package com.cafesmart.app.viewmodel.inventory

import com.cafesmart.app.data.inventario.TrazabilidadSublote
import com.cafesmart.app.data.inventario.armarMovimientos
import com.cafesmart.app.data.local.VentaMovimientoFila
import com.cafesmart.app.data.model.AjusteSublote
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Lote
import com.cafesmart.app.data.model.Sublote
import com.cafesmart.app.data.model.SubloteConLote
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

// Los textos de "Movimientos del sublote": lo mismo que el Figma (Hoy / Ayer, "Venta · cliente", "− 40 kg", ...).
class MovimientosSubloteUiTest {

    private val hoy = Fecha(3, 6, 2026)
    private val utc = TimeZone.getTimeZone("UTC")

    private fun trazabilidad(
        ventas: List<VentaMovimientoFila> = emptyList(),
        ajustes: List<AjusteSublote> = emptyList(),
        disponible: Double = 75.0,
    ): TrazabilidadSublote {
        val item = SubloteConLote(
            Sublote(
                id = 1, loteId = 1, compraId = 1, pesoInicialKg = 120.0, pesoDisponibleKg = disponible,
                costoKg = 14_000, fechaIngreso = Fecha(1, 6, 2026),
            ),
            Lote(1, TipoCafe.VERDE, Calidad.REGULAR),
        )
        return TrazabilidadSublote(item, armarMovimientos(item, "Carlos Mejía", ventas, emptyList(), ajustes, emptyList(), utc))
    }

    private val venta = VentaMovimientoFila(fechaAMilis(Fecha(3, 6, 2026)), 40.0, 20_000, "Exportadora del Sur S.A.")
    private val merma = AjusteSublote(
        subloteId = 1, pesoAnteriorKg = 80.0, pesoNuevoKg = 75.0, motivo = "al secar",
        fechaMillis = fechaAMilis(Fecha(2, 6, 2026)),
    )

    @Test fun elEncabezadoYElResumenCoincidenConElFigma() {
        val ui = armarUiMovimientos(trazabilidad(listOf(venta), listOf(merma)), hoy)
        assertEquals("Sublote #1", ui.codigo)
        assertEquals("Café verde · Comprado el 1 de junio de 2026", ui.tipoYFecha)
        assertEquals("Regular", ui.calidad)
        assertEquals("120 kg", ui.resumen!!.entro)
        assertEquals("45 kg", ui.resumen!!.salio)
        assertEquals("75 kg", ui.resumen!!.queda)
        assertTrue(ui.resumen!!.cuadra)
    }

    @Test fun laNotaDeEntradaDependeDeSiElCafeSeComproOSalioDeUnSecado() {
        val comprado = trazabilidad()
        assertEquals("al comprarlo", armarUiMovimientos(comprado, hoy).resumen!!.notaEntrada)
        val seco = comprado.copy(
            sublote = comprado.sublote.copy(sublote = comprado.sublote.sublote.copy(compraId = null, secadoId = 7)),
        )
        assertEquals("al secarlo", armarUiMovimientos(seco, hoy).resumen!!.notaEntrada)
    }

    @Test fun losGruposTienenHoyAyerYLaFecha() {
        val ui = armarUiMovimientos(trazabilidad(listOf(venta), listOf(merma)), hoy)
        assertEquals(
            listOf("Hoy · 3 de junio de 2026", "Ayer · 2 de junio de 2026", "1 de junio de 2026"),
            ui.grupos.map { it.etiqueta },
        )
    }

    @Test fun losTextosDeCadaFila() {
        val ui = armarUiMovimientos(trazabilidad(listOf(venta), listOf(merma)), hoy)
        val v = ui.grupos[0].filas.single()
        assertEquals("Venta · Exportadora del Sur S.A.", v.titulo)
        assertEquals("Salieron 40 kg a $ 20.000 por kg", v.subtitulo)
        assertEquals("− 40 kg", v.valor)
        val a = ui.grupos[1].filas.single()
        assertEquals("Ajuste de peso", a.titulo)
        assertEquals("Se perdieron 5 kg · al secar", a.subtitulo)
        assertEquals("− 5 kg", a.valor)
        val c = ui.grupos[2].filas.single()
        assertEquals("Compra · Carlos Mejía", c.titulo)
        assertEquals("Entraron 120 kg a $ 14.000 por kg", c.subtitulo)
        assertEquals("+ 120 kg", c.valor)
        assertTrue(c.entra)
    }

    @Test fun unAjusteSinMotivoNoDejaUnPuntoSuelto() {
        val sinMotivo = merma.copy(motivo = ".")
        val fila = armarUiMovimientos(trazabilidad(ajustes = listOf(sinMotivo), disponible = 118.0), hoy)
            .grupos.first { g -> g.filas.any { it.titulo == "Ajuste de peso" } }.filas.first()
        assertEquals("Se perdieron 5 kg", fila.subtitulo)
    }

    @Test fun unaVentaSinClienteDiceSinRegistrar() {
        val sin = venta.copy(cliente = null)
        val fila = armarUiMovimientos(trazabilidad(listOf(sin), disponible = 80.0), hoy).grupos[0].filas.single()
        assertEquals("Venta · Sin registrar", fila.titulo)
    }

    @Test fun sinVentasSecadosNiAjustesMuestraElMensajeVacio() {
        val ui = armarUiMovimientos(trazabilidad(disponible = 120.0), hoy)
        assertTrue(ui.sinMovimientos)
        assertEquals(1, ui.grupos.sumOf { it.filas.size }) // la entrada sigue visible
    }

    @Test fun conMovimientosNoMuestraElMensajeVacio() {
        assertFalse(armarUiMovimientos(trazabilidad(listOf(venta), listOf(merma)), hoy).sinMovimientos)
    }

    @Test fun avisaSiLosMovimientosNoSumanElPeso() {
        assertFalse(armarUiMovimientos(trazabilidad(listOf(venta), disponible = 75.0), hoy).resumen!!.cuadra)
    }
}
