package com.cafesmart.app.data.finanzas

import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.GastoSubloteEntity
import com.cafesmart.app.data.local.LoteEntity
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.local.VentaEntity
import com.cafesmart.app.data.local.VentaSubloteEntity
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import org.junit.Assert.assertEquals
import org.junit.Test

// Merma de ajustes en el Resumen (tarjeta #87, PR #58), con funciones puras. Los kg de compra de cada venta son los que
// guarda la venta en Room (kg_costo); aquí van escritos a mano. Valores esperados calculados a mano.
// Compra: 100 kg a $ 10.000 = $ 1.000.000. Venta a $ 12.000 por kg.
class MermaAjusteFinanzasTest {
    private val hoy = Fecha(5, 12, 2026)
    private val lote = LoteEntity(id = 1, tipoCafe = "VERDE", calidad = "BUENA")
    private fun sublote(id: Long = 1, inicial: Double = 100.0, disponible: Double = 0.0, costo: Long = 10_000) =
        SubloteEntity(id = id, loteId = 1, compraId = 1, pesoInicialKg = inicial, pesoDisponibleKg = disponible, costoKg = costo, fechaIngreso = fechaAMilis(hoy))
    private fun venta(id: Long) = VentaEntity(id = id, fecha = fechaAMilis(hoy), totalRecibido = 0)
    private fun detalle(venta: Long, kg: Double, kgCosto: Double?, sub: Long = 1, costo: Long = 10_000, gastos: Long? = 0, precio: Long = 12_000) =
        VentaSubloteEntity(venta, sub, kg, precio, costoKgRegistrado = costo, gastosRegistrados = gastos, ultimoGastoId = 0, kgCosto = kgCosto)

    private fun resumen(
        detalles: List<VentaSubloteEntity>,
        sublotes: List<SubloteEntity> = listOf(sublote()),
        generales: List<GastoRegistrado> = emptyList(),
    ): ResumenFinanciero {
        val ventas = ventasRegistradas(detalles.map { venta(it.ventaId) }.distinct(), detalles, sublotes, listOf(lote), emptyList(), emptyList())
        return resumirPeriodo(PeriodoFinanciero.HOY, hoy, ventas = ventas, gastos = generales)
    }

    @Test fun e1_compraYVentaCompletaSinMerma() {
        val r = resumen(listOf(detalle(1, 100.0, 100.0)))
        assertEquals(1_200_000L, r.ingresos)
        assertEquals(1_000_000L, r.costoCafe)
        assertEquals(200_000L, r.utilidad)
    }

    @Test fun e1b_ventasViejasSinKgDeCompraNoCambian() {
        val r = resumen(listOf(detalle(1, 100.0, null)))
        assertEquals(200_000L, r.utilidad)
    }

    @Test fun e2_mermaYVentaCompletaDanLaUtilidadReal() {
        // Ajuste 100 → 90 y venta de los 90: los 90 kg llevan los 100 kg de compra.
        val r = resumen(listOf(detalle(1, 90.0, 100.0)))
        assertEquals(1_080_000L, r.ingresos)
        assertEquals(1_000_000L, r.costoCafe)
        assertEquals(80_000L, r.utilidad)
    }

    @Test fun e3_mermaYVentaParcial() {
        // 45 de 90 kg = 50 kg de compra = $ 500.000. Ingreso 45 × 12.000 = 540.000.
        val r = resumen(listOf(detalle(1, 45.0, 50.0)))
        assertEquals(540_000L, r.ingresos)
        assertEquals(500_000L, r.costoCafe)
        assertEquals(40_000L, r.utilidad)
    }

    @Test fun e4_variasVentasParcialesNoPierdenNiSumanPesos() {
        // 3 ventas de 30 kg tras bajar a 90: cada una 33,33 kg de compra; en total exactamente $ 1.000.000.
        val tercio = 100.0 / 3
        val r = resumen(listOf(detalle(1, 30.0, tercio), detalle(2, 30.0, tercio), detalle(3, 30.0, 100.0 - 2 * tercio)))
        assertEquals(1_080_000L, r.ingresos)
        assertEquals(1_000_000L, r.costoCafe)
        assertEquals(80_000L, r.utilidad)
    }

    @Test fun e7_mermaDespuesDeUnaVentaParcialNoCambiaLaVentaAnterior() {
        // Venta 1: 50 kg sin merma (50 kg de compra) = $ 500.000. Luego 50 → 40 kg; venta 2 de 40 kg = 50 kg de compra.
        val r = resumen(listOf(detalle(1, 50.0, 50.0), detalle(2, 40.0, 50.0)))
        assertEquals(1_080_000L, r.ingresos)
        assertEquals(1_000_000L, r.costoCafe)
        assertEquals(80_000L, r.utilidad)
        // La primera venta sola sigue igual que antes del ajuste: 600.000 − 500.000.
        assertEquals(100_000L, resumen(listOf(detalle(1, 50.0, 50.0))).utilidad)
    }

    @Test fun e8_gastosDelSubloteGuardadosAlVenderNoSeDuplican() {
        // Gasto de $ 50.000 del sublote (sobre 100 kg). Al vender 90 kg con merma se reconocen los 100 kg de compra:
        // $ 50.000 completos, guardados en la venta. 1.080.000 − 1.000.000 − 50.000 = 30.000.
        val r = resumen(listOf(detalle(1, 90.0, 100.0, gastos = 50_000)))
        assertEquals(50_000L, r.gastos)
        assertEquals(30_000L, r.utilidad)
    }

    @Test fun e8b_unGastoPosteriorALaVentaSeReconoceCompletoComoAjuste() {
        // Venta de los 90 kg con merma (100 kg de compra) y luego un gasto de $ 50.000 del sublote: ajuste de $ 50.000
        // (100 kg de compra de 100), no de $ 45.000 (90 de 100).
        val gasto = GastoEntity(id = 7, concepto = "Transporte", tipo = "TRANSPORTE", monto = 50_000, fecha = fechaAMilis(hoy), estadoPago = "PAGADO", aplicaA = "SUBLOTES")
        val ajustes = ajustesDeGastos(
            listOf(detalle(1, 90.0, 100.0)), listOf(sublote()), listOf(GastoSubloteEntity(7, 1, 50_000)), emptyList(), listOf(gasto),
        )
        assertEquals(50_000.0, ajustes.sumOf { it.montoPesos }, 1e-6)
    }

    @Test fun e9_e10_gastosGeneralesYMermaJuntos() {
        // Merma + gasto general de $ 20.000: 80.000 − 20.000 = 60.000. El general resta una sola vez.
        val r = resumen(listOf(detalle(1, 90.0, 100.0)), generales = listOf(GastoRegistrado(hoy, 20_000, general = true)))
        assertEquals(20_000L, r.gastosGenerales)
        assertEquals(60_000L, r.utilidad)
    }

    @Test fun e12_variosSublotesConCostosDistintos() {
        // A: 100 kg a $ 10.000, baja a 90, se venden 90 (100 kg de compra) → costo 1.000.000.
        // B: 50 kg a $ 8.000, sin ajustes, se venden 50 → costo 400.000. Ingreso (90 + 50) × 12.000 = 1.680.000.
        val subs = listOf(sublote(1), sublote(2, inicial = 50.0, costo = 8_000))
        val r = resumen(listOf(detalle(1, 90.0, 100.0, sub = 1), detalle(1, 50.0, 50.0, sub = 2, costo = 8_000)), subs)
        assertEquals(1_680_000L, r.ingresos)
        assertEquals(1_400_000L, r.costoCafe)
        assertEquals(280_000L, r.utilidad)
    }

    @Test fun e16_correccionConPagoNoRepartePeroLaCorreccionSinPagoSi() {
        // Con pago corregido los 10 kg nunca se pagaron: 90 kg = 90 kg de compra → 1.080.000 − 900.000 = 180.000.
        assertEquals(180_000L, resumen(listOf(detalle(1, 90.0, 90.0))).utilidad)
        // Sin cambio de pago lo pagado sigue: igual que la merma → 80.000.
        assertEquals(80_000L, resumen(listOf(detalle(1, 90.0, 100.0))).utilidad)
    }

    @Test fun e11b_casiTodoSePierde_elCostoNoDesapareceNiDaGanancia() {
        // El peso nuevo debe ser > 0 (regla del equipo): no hay "pérdida total". 100 kg bajan a 0,5 kg y se venden:
        // los 0,5 kg llevan los 100 kg de compra. 0,5 × 12.000 = 6.000 − 1.000.000 = −994.000.
        val r = resumen(listOf(detalle(1, 0.5, 100.0)))
        assertEquals(6_000L, r.ingresos)
        assertEquals(1_000_000L, r.costoCafe)
        assertEquals(-994_000L, r.utilidad)
    }

    @Test fun e17_decimalesYRedondeo() {
        // 40,7 kg a $ 9.999 bajan a 37,3 kg; se venden 20 y 17,3 kg a $ 12.000. Costo total 40,7 × 9.999 = 406.959,3
        // → 406.959 pesos. Ingreso 37,3 × 12.000 = 447.600. Utilidad 447.600 − 406.959 = 40.641.
        val sub = sublote(inicial = 40.7, costo = 9_999)
        val k1 = 20.0 * 40.7 / 37.3
        val r = resumen(listOf(detalle(1, 20.0, k1, costo = 9_999), detalle(2, 17.3, 40.7 - k1, costo = 9_999)), listOf(sub))
        assertEquals(447_600L, r.ingresos)
        assertEquals(406_959L, r.costoCafe)
        assertEquals(40_641L, r.utilidad)
    }

    @Test fun elRedondeoSeRepartePorSubloteEnOrdenDeVenta() {
        val tercio = 100.0 / 3
        val costos = costosConMerma(listOf(detalle(3, 30.0, 100.0 - 2 * tercio), detalle(1, 30.0, tercio), detalle(2, 30.0, tercio)))
        assertEquals(333_333.0, costos[1L to 1L]!!, 0.0)
        assertEquals(333_334.0, costos[2L to 1L]!!, 0.0)
        assertEquals(333_333.0, costos[3L to 1L]!!, 0.0)
        // Una venta sin merma no entra (su costo no cambia).
        assertEquals(emptyMap<Pair<Long, Long>, Double>(), costosConMerma(listOf(detalle(1, 30.0, 30.0))))
    }

    @Test fun conCorreccionConPagoElGastoSeReparteConSusPropiosKg() {
        val sub = sublote(disponible = 90.0)
        // 10 kg corregidos: los 90 que quedan cuestan 90 kg de compra, pero llevan todo el gasto (100 kg de gasto).
        val r = registroHistorico(sub, 90.0, mapOf(1L to mapOf(7L to 50_000.0)), 7, kgCosto = 90.0, kgGasto = 100.0)
        assertEquals(50_000L, r.gastosPesos)
        assertEquals(90.0, r.kgCosto!!, 0.0)
        assertEquals(100.0, r.kgGasto!!, 0.0)
    }

    @Test fun registroHistoricoReparteLosGastosSobreLosKgDeCompra() {
        val sub = sublote(disponible = 90.0)
        val contribuciones = mapOf(1L to mapOf(7L to 50_000.0))
        // 45 kg tras la merma = 50 kg de compra = la mitad de $ 50.000.
        val r = registroHistorico(sub, 45.0, contribuciones, 7, kgVendidosAntes = 0.0, kgCosto = 50.0)
        assertEquals(25_000L, r.gastosPesos)
        assertEquals(50.0, r.kgCosto!!, 0.0)
        // La segunda mitad completa los $ 50.000.
        assertEquals(25_000L, registroHistorico(sub, 45.0, contribuciones, 7, kgVendidosAntes = 50.0, kgCosto = 50.0).gastosPesos)
    }
}
