package com.cafesmart.app.data.finanzas

import com.cafesmart.app.data.local.ClienteEntity
import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.GastoSubloteEntity
import com.cafesmart.app.data.local.LoteEntity
import com.cafesmart.app.data.local.SecadoConEnviosFila
import com.cafesmart.app.data.local.SecadoEntity
import com.cafesmart.app.data.local.SecadoSubloteEntity
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.local.VentaEntity
import com.cafesmart.app.data.local.VentaSubloteEntity
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Ventas y merma de Room convertidas para el Resumen financiero (integración QA de #43, #46 y #48).
class VentasYMermaRoomTest {
    private val hoy = Fecha(27, 11, 2026)
    private val milis = fechaAMilis(hoy)
    private val lote = LoteEntity(1, "SECO", "BUENA")
    private val sublote = SubloteEntity(id = 7, loteId = 1, pesoInicialKg = 100.0, pesoDisponibleKg = 100.0, costoKg = 10_000, fechaIngreso = milis)

    @Test fun ventaParcialCuentaLaParteProporcionalDeLosGastosDelSublote() {
        val v = ventasRegistradas(
            ventas = listOf(VentaEntity(1, 5, milis, 600_000)),
            detalles = listOf(VentaSubloteEntity(1, 7, 40.0, 15_000)),
            sublotes = listOf(sublote), lotes = listOf(lote),
            clientes = listOf(ClienteEntity(5, "Trilladora Norte", "900111222", "NIT", "")),
            repartos = listOf(GastoSubloteEntity(1, 7, 50_000)),
        ).single()
        assertEquals(hoy, v.fecha)
        assertEquals(10_000.0, v.precioCompraKg, 0.0)
        assertEquals(20_000.0, v.gastos, 0.0)          // 40 de 100 kg → 40 % de $50.000
        assertEquals("Trilladora Norte", v.cliente)
        assertEquals("Café seco · 40 kg", v.detalle)
        // Utilidad: 40 × 15.000 − 40 × 10.000 − 20.000 = 180.000
        val r = resumirVentas(listOf(v), PeriodoFinanciero.HOY, hoy)
        assertEquals(600_000L, r.ingresos); assertEquals(180_000L, r.utilidad)
    }

    @Test fun venderTodoElSubloteEnDosVentasSumaElGastoUnaSolaVez() {
        val v = ventasRegistradas(
            listOf(VentaEntity(1, null, milis, 0), VentaEntity(2, null, milis, 0)),
            listOf(VentaSubloteEntity(1, 7, 40.0, 15_000), VentaSubloteEntity(2, 7, 60.0, 15_000)),
            listOf(sublote), listOf(lote), emptyList(), listOf(GastoSubloteEntity(1, 7, 50_000)),
        )
        assertEquals(50_000.0, v.sumOf { it.gastos }, 1e-9)
        assertTrue(v.all { it.cliente == "Sin registrar" })
    }

    @Test fun mermaEsEnviadoMenosSecoSoloDeSecadosFinalizados() {
        val fin = SecadoConEnviosFila(SecadoEntity(3, milis, milis, "FINALIZADO", 92), listOf(SecadoSubloteEntity(3, 1, 120.0), SecadoSubloteEntity(3, 2, 80.0)))
        val curso = SecadoConEnviosFila(SecadoEntity(4, milis, null, "EN_CURSO"), listOf(SecadoSubloteEntity(4, 1, 50.0)))
        val secos = listOf(
            SubloteEntity(id = 9, loteId = 1, secadoId = 3, pesoInicialKg = 90.5, pesoDisponibleKg = 90.5, costoKg = 1, fechaIngreso = milis),
            SubloteEntity(id = 10, loteId = 2, secadoId = 3, pesoInicialKg = 10.0, pesoDisponibleKg = 10.0, costoKg = 1, fechaIngreso = milis),
        )
        assertEquals(listOf(MermaRegistrada(hoy, 99.5)), mermasRegistradas(listOf(fin, curso), secos))
    }

    // Recorrido del Xiaomi: 100 kg verdes a $10.000 con $50.000 de transporte → secado → 80 kg secos a $12.500,
    // vendidos en dos ventas (30 y 50 kg) a $20.000. La utilidad descuenta el transporte una sola vez.
    @Test fun elTransporteDelCafeVerdePasaAlSecoYRestaUnaSolaVez() {
        val verde = SubloteEntity(id = 11, loteId = 2, pesoInicialKg = 100.0, pesoDisponibleKg = 0.0, costoKg = 10_000, fechaIngreso = milis)
        val seco = SubloteEntity(id = 12, loteId = 1, secadoId = 5, pesoInicialKg = 80.0, pesoDisponibleKg = 0.0, costoKg = 12_500, fechaIngreso = milis)
        val secado = SecadoConEnviosFila(SecadoEntity(5, milis, milis, "FINALIZADO", 80), listOf(SecadoSubloteEntity(5, 11, 100.0)))
        val v = ventasRegistradas(
            listOf(VentaEntity(1, null, milis, 600_000), VentaEntity(2, null, milis, 1_000_000)),
            listOf(VentaSubloteEntity(1, 12, 30.0, 20_000), VentaSubloteEntity(2, 12, 50.0, 20_000)),
            listOf(verde, seco), listOf(lote, LoteEntity(2, "VERDE", "BUENA")), emptyList(),
            repartos = listOf(GastoSubloteEntity(1, 11, 50_000)),
            secados = listOf(secado),
            gastos = listOf(GastoEntity(1, "Transporte", "", "TRANSPORTE", 50_000, milis, "PAGADO", "SUBLOTES")),
        )
        val r = resumirVentas(v, PeriodoFinanciero.HOY, hoy)
        assertEquals(1_600_000L, r.ingresos)
        assertEquals(1_000_000L, r.costoCafe)
        assertEquals(50_000L, r.gastos)
        assertEquals(550_000L, r.utilidad)
    }

    @Test fun soloPasaAlSecoLaParteEnviadaYElGastoDelSecadoSeReparteEntreLosSecos() {
        val verde = SubloteEntity(id = 11, loteId = 2, pesoInicialKg = 100.0, pesoDisponibleKg = 40.0, costoKg = 10_000, fechaIngreso = milis)
        val secoA = SubloteEntity(id = 12, loteId = 1, secadoId = 5, pesoInicialKg = 30.0, pesoDisponibleKg = 30.0, costoKg = 1, fechaIngreso = milis)
        val secoB = SubloteEntity(id = 13, loteId = 3, secadoId = 5, pesoInicialKg = 10.0, pesoDisponibleKg = 10.0, costoKg = 1, fechaIngreso = milis)
        val secado = SecadoConEnviosFila(SecadoEntity(5, milis, milis, "FINALIZADO", 80), listOf(SecadoSubloteEntity(5, 11, 60.0)))
        val g = gastosAcumulados(
            listOf(verde, secoA, secoB), listOf(GastoSubloteEntity(1, 11, 50_000)), listOf(secado),
            listOf(GastoEntity(2, "Secado", "", "SECADO", 20_000, milis, "PAGADO", "SECADO", secadoId = 5)),
        )
        assertEquals(50_000.0, g.getValue(11), 1e-9)          // el verde conserva su gasto completo (sobre 100 kg)
        // Heredado: 50.000 × 60/100 + 20.000 = 50.000, repartido 30:10 entre los secos.
        assertEquals(37_500.0, g.getValue(12), 1e-9)
        assertEquals(12_500.0, g.getValue(13), 1e-9)
        // Lo que queda del verde (40 kg) lleva 20.000; lo enviado (60 kg) pasó al seco: 30.000 + 20.000 del secado.
        assertEquals(50_000.0 * 40 / 100 + g.getValue(12) + g.getValue(13), 70_000.0, 1e-9)
    }

    // ── Casos pendientes de RN-G-28 (ronda 3) ──
    // 100 kg verdes a $10.000 con $50.000 de transporte; se secan 60 kg → 30 kg buena + 10 kg mala a $15.000/kg.
    private val verde = SubloteEntity(id = 11, loteId = 2, pesoInicialKg = 100.0, pesoDisponibleKg = 40.0, costoKg = 10_000, fechaIngreso = milis)
    private val secoBuena = SubloteEntity(id = 12, loteId = 1, secadoId = 5, pesoInicialKg = 30.0, pesoDisponibleKg = 30.0, costoKg = 15_000, fechaIngreso = milis)
    private val secoMala = SubloteEntity(id = 13, loteId = 3, secadoId = 5, pesoInicialKg = 10.0, pesoDisponibleKg = 10.0, costoKg = 15_000, fechaIngreso = milis)
    private val secadoParcial = SecadoConEnviosFila(SecadoEntity(5, milis, milis, "FINALIZADO", 80), listOf(SecadoSubloteEntity(5, 11, 60.0)))
    private val transporte = GastoEntity(1, "Transporte", "", "TRANSPORTE", 50_000, milis, "PAGADO", "SUBLOTES")

    private fun vender(vararg filas: Triple<Long, Double, Long>) = ventasRegistradas(
        filas.mapIndexed { i, _ -> VentaEntity(i + 1L, null, milis, 0) },
        filas.mapIndexed { i, f -> VentaSubloteEntity(i + 1L, f.first, f.second, f.third) },
        listOf(verde, secoBuena, secoMala), listOf(lote, LoteEntity(2, "VERDE", "BUENA"), LoteEntity(3, "SECO", "MALA")),
        emptyList(), listOf(GastoSubloteEntity(1, 11, 50_000)), listOf(secadoParcial), listOf(transporte),
    )

    @Test fun ventaParcialDelSecoDeUnSecadoParcialConVariasCalidades() {
        // 20 de los 30 kg de buena: gastos = 50.000 × 60/100 × 30/40 × 20/30 = 15.000.
        val r = resumirVentas(vender(Triple(12L, 20.0, 20_000L)), PeriodoFinanciero.HOY, hoy)
        assertEquals(400_000L, r.ingresos); assertEquals(300_000L, r.costoCafe)
        assertEquals(15_000L, r.gastos); assertEquals(85_000L, r.utilidad)
    }

    @Test fun venderTodoLoQueSalioDelSublote_elGastoSeCuentaUnaSolaVez() {
        // Verde que no se secó (40 kg) + los dos secos: suman exactamente el transporte, ni más ni menos.
        val v = vender(Triple(11L, 40.0, 12_000L), Triple(12L, 30.0, 20_000L), Triple(13L, 10.0, 18_000L))
        assertEquals(50_000.0, v.sumOf { it.gastos }, 1e-6)
        val r = resumirVentas(v, PeriodoFinanciero.HOY, hoy)
        // Costo histórico: el verde a 10.000 y el seco a 15.000 (no se recalculan).
        assertEquals(40 * 10_000L + 40 * 15_000L, r.costoCafe)
        assertEquals(480_000L + 600_000L + 180_000L - 1_000_000L - 50_000L, r.utilidad)
    }

    @Test fun unGastoRepartidoEnVariosSublotesSeCuentaUnaVezAlVenderlos() {
        val a = SubloteEntity(id = 21, loteId = 2, pesoInicialKg = 60.0, pesoDisponibleKg = 0.0, costoKg = 10_000, fechaIngreso = milis)
        val b = SubloteEntity(id = 22, loteId = 2, pesoInicialKg = 30.0, pesoDisponibleKg = 0.0, costoKg = 10_000, fechaIngreso = milis)
        val v = ventasRegistradas(
            listOf(VentaEntity(1, null, milis, 0)),
            listOf(VentaSubloteEntity(1, 21, 60.0, 12_000), VentaSubloteEntity(1, 22, 30.0, 12_000)),
            listOf(a, b), listOf(LoteEntity(2, "VERDE", "BUENA")), emptyList(),
            listOf(GastoSubloteEntity(7, 21, 60_000), GastoSubloteEntity(7, 22, 30_000)),
        )
        assertEquals(90_000.0, v.sumOf { it.gastos }, 1e-9)
    }

    @Test fun losGastosGeneralesQuedanEnGastosDelPeriodoYNoEnLaUtilidad() {
        // Regla vigente mientras el equipo decide si RN-G-28 descuenta también los gastos generales del periodo.
        val r = resumirPeriodo(
            PeriodoFinanciero.HOY, hoy, ventas = vender(Triple(11L, 40.0, 12_000L)),
            gastos = listOf(GastoRegistrado(hoy, 50_000, "Transporte"), GastoRegistrado(hoy, 30_000, "Servicios")),
        )
        assertEquals(20_000L, r.gastos)          // solo la parte del transporte de los 40 kg vendidos
        assertEquals(80_000L, r.gastosPeriodo)   // todos los gastos del día, cada uno una vez
        assertEquals(480_000L - 400_000L - 20_000L, r.utilidad)
    }
}
