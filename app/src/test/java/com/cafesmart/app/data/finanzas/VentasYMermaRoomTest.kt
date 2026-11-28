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
        // 200 kg enviados, 100,5 kg secos: 99,5 kg (49,75 %). Los sublotes enviados no están en la lista: sin costo, $0.
        assertEquals(listOf(MermaRegistrada(hoy, 99.5, pesos = 0.0, porcentaje = 49.75)), mermasRegistradas(listOf(fin, curso), secos))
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

    @Test fun unGastoGeneralRestaEnSuPeriodoSinRepartirseYUnoDeSubloteSoloAlVender() {
        // RN-G-28: los gastos operativos generales restan en el periodo de su fecha; no se reparten entre sublotes.
        val r = resumirPeriodo(
            PeriodoFinanciero.HOY, hoy, ventas = vender(Triple(11L, 40.0, 12_000L)),
            gastos = listOf(GastoRegistrado(hoy, 50_000, "Transporte"), GastoRegistrado(hoy, 30_000, "Servicios", general = true)),
        )
        assertEquals(20_000L, r.gastos)          // la parte del transporte de los 40 kg vendidos
        assertEquals(30_000L, r.gastosGenerales)
        assertEquals(80_000L, r.gastosPeriodo)   // informativo: todos los gastos del día, cada uno una vez
        assertEquals(480_000L - 400_000L - 20_000L - 30_000L, r.utilidad)
        // La suma del detalle reproduce la ganancia (RF-G-59).
        assertEquals(r.ingresos - r.costoVenta, r.utilidad)
    }

    // ── Casos integrales (fase final) ──────────────────────────────────────────────────────────────────────────
    // 100 kg verdes a $10.000 + $50.000 de transporte → secado → 80 kg secos a $12.500 → venta a $20.000/kg.
    private val verde100 = SubloteEntity(id = 21, loteId = 2, pesoInicialKg = 100.0, pesoDisponibleKg = 0.0, costoKg = 10_000, fechaIngreso = milis)
    private val seco80 = SubloteEntity(id = 22, loteId = 1, secadoId = 9, pesoInicialKg = 80.0, pesoDisponibleKg = 80.0, costoKg = 12_500, fechaIngreso = milis)
    private val secado100 = SecadoConEnviosFila(SecadoEntity(9, milis, milis, "FINALIZADO", 80), listOf(SecadoSubloteEntity(9, 21, 100.0)))
    private val transporte21 = GastoEntity(1, "Transporte", "", "TRANSPORTE", 50_000, milis, "PAGADO", "SUBLOTES")
    private val reparto21 = GastoSubloteEntity(1, 21, 50_000)
    private val lotes = listOf(lote, LoteEntity(2, "VERDE", "BUENA"), LoteEntity(3, "SECO", "MALA"))

    /** Guarda cada venta con su costo histórico, como hace RoomVentaRepository al vender. */
    private fun conHistorico(kgs: List<Double>, gastos: List<GastoEntity>, repartos: List<GastoSubloteEntity>): List<VentaSubloteEntity> {
        val contrib = contribucionesDeGastos(listOf(verde100, seco80), repartos, listOf(secado100), gastos)
        val ultimo = gastos.maxOf { it.id }
        return kgs.mapIndexed { i, kg ->
            val h = registroHistorico(seco80, kg, contrib, ultimo)
            VentaSubloteEntity(i + 1L, 22, kg, 20_000, h.costoKg, h.gastosPesos, h.ultimoGastoId)
        }
    }

    private fun resumen(
        detalles: List<VentaSubloteEntity>,
        gastos: List<GastoEntity>,
        repartos: List<GastoSubloteEntity>,
        generales: List<GastoRegistrado> = emptyList(),
    ): ResumenFinanciero {
        val ventas = detalles.map { VentaEntity(it.ventaId, null, milis, 0) }.distinctBy { it.id }
        val sublotes = listOf(verde100, seco80)
        return resumirPeriodo(
            PeriodoFinanciero.HOY, hoy,
            ventas = ventasRegistradas(ventas, detalles, sublotes, lotes, emptyList(), repartos, listOf(secado100), gastos),
            gastos = generales,
            mermas = mermasRegistradas(listOf(secado100), sublotes),
            ajustes = ajustesDeGastos(detalles, sublotes, repartos, listOf(secado100), gastos),
        )
    }

    @Test fun caso1_flujoCompletoDa550MilYMermaDe20KgValorada() {
        val r = resumen(conHistorico(listOf(80.0), listOf(transporte21), listOf(reparto21)), listOf(transporte21), listOf(reparto21))
        assertEquals(1_600_000L, r.ingresos); assertEquals(1_000_000L, r.costoCafe)
        assertEquals(50_000L, r.gastos); assertEquals(550_000L, r.utilidad)
        assertEquals(20.0, r.mermaKg, 0.0)
        assertEquals(200_000L, r.mermaPesos)                  // 20 kg × $10.000 (RN-G-26), informativo
        assertEquals(r.ingresos - r.costoVenta, r.utilidad)   // la merma no se descuenta otra vez
    }

    @Test fun caso2_venderEn30Y50EsIgualQueVenderLos80DeUnaVez() {
        val juntas = resumen(conHistorico(listOf(80.0), listOf(transporte21), listOf(reparto21)), listOf(transporte21), listOf(reparto21))
        val partes = resumen(conHistorico(listOf(30.0, 50.0), listOf(transporte21), listOf(reparto21)), listOf(transporte21), listOf(reparto21))
        assertEquals(juntas.ingresos, partes.ingresos); assertEquals(juntas.costoCafe, partes.costoCafe)
        assertEquals(juntas.gastos, partes.gastos); assertEquals(juntas.utilidad, partes.utilidad)
        assertEquals(550_000L, partes.utilidad)
    }

    @Test fun caso3_unGastoGeneralDe100MilDeja450Mil() {
        val r = resumen(
            conHistorico(listOf(80.0), listOf(transporte21), listOf(reparto21)), listOf(transporte21), listOf(reparto21),
            generales = listOf(GastoRegistrado(hoy, 100_000, "Arriendo", general = true)),
        )
        assertEquals(450_000L, r.utilidad)
        assertEquals(50_000L, r.gastos)                // el general no se reparte al café vendido
        assertEquals(100_000L, r.gastosGenerales)
    }

    @Test fun caso4_unGastoPosteriorNoCambiaLaVentaYQuedaComoAjusteEnSuFecha() {
        val detalles = conHistorico(listOf(80.0), listOf(transporte21), listOf(reparto21))   // venta del día 27
        val manana = Fecha(28, 11, 2026)
        val cargue = GastoEntity(2, "Cargue", "", "CARGUE", 20_000, fechaAMilis(manana), "PAGADO", "SUBLOTES")
        val gastos = listOf(transporte21, cargue)
        val repartos = listOf(reparto21, GastoSubloteEntity(2, 21, 20_000))
        // La venta conserva lo que costaba al venderla.
        val v = ventasRegistradas(
            listOf(VentaEntity(1, null, milis, 0)), detalles, listOf(verde100, seco80), lotes, emptyList(), repartos, listOf(secado100), gastos,
        ).single()
        assertEquals(12_500.0, v.precioCompraKg, 0.0); assertEquals(50_000.0, v.gastos, 0.0)
        // El cargue llegó después: es un ajuste del día 28, no del 27.
        val ajustes = ajustesDeGastos(detalles, listOf(verde100, seco80), repartos, listOf(secado100), gastos)
        assertEquals(listOf(AjusteGasto(manana, 20_000.0)), ajustes)
        val dia27 = resumirPeriodo(PeriodoFinanciero.HOY, hoy, ventas = listOf(v), ajustes = ajustes)
        val dia28 = resumirPeriodo(PeriodoFinanciero.HOY, manana, ventas = listOf(v), ajustes = ajustes)
        assertEquals(550_000L, dia27.utilidad)
        assertEquals(20_000L, dia28.ajustesGastos); assertEquals(-20_000L, dia28.utilidad)
    }

    @Test fun caso5_secadoParcialConVariasCalidadesConservaTodoElGasto() {
        // 100 kg verdes con $50.000; se secan 60 kg → 30 kg buena + 10 kg mala; quedan 40 kg verdes.
        val c = contribucionesDeGastos(
            listOf(verde, secoBuena, secoMala), listOf(GastoSubloteEntity(1, 11, 50_000)), listOf(secadoParcial), listOf(transporte),
        )
        val total = c.getValue(11).values.sum() * 40 / 100 + c.getValue(12).values.sum() + c.getValue(13).values.sum()
        assertEquals(50_000.0, total, 1e-6)   // 20.000 en el verde que quedó + 30.000 en los secos
        val m = mermasRegistradas(listOf(secadoParcial), listOf(verde, secoBuena, secoMala)).single()
        assertEquals(20.0, m.kg, 0.0); assertEquals(33.3, m.porcentaje, 0.1); assertEquals(200_000.0, m.pesos, 0.0)
    }

    @Test fun caso6_unSecadoCanceladoNoTieneMermaNiPasaGastos() {
        val cancelado = SecadoConEnviosFila(SecadoEntity(5, milis, null, "CANCELADO"), listOf(SecadoSubloteEntity(5, 11, 60.0)))
        assertTrue(mermasRegistradas(listOf(cancelado), listOf(verde)).isEmpty())
        // Sin sublotes secos, el gasto sigue completo en el verde.
        val c = contribucionesDeGastos(listOf(verde), listOf(GastoSubloteEntity(1, 11, 50_000)), listOf(cancelado), listOf(transporte))
        assertEquals(50_000.0, c.getValue(11).values.sum(), 0.0)
    }

    @Test fun unaVentaAnteriorSinRegistroHistoricoSeCalculaComoAntesYNoGeneraAjustes() {
        val antigua = VentaSubloteEntity(1, 22, 80.0, 20_000)   // guardada antes de la versión 6
        val gastos = listOf(transporte21)
        val repartos = listOf(reparto21)
        val v = ventasRegistradas(
            listOf(VentaEntity(1, null, milis, 0)), listOf(antigua), listOf(verde100, seco80), lotes, emptyList(), repartos, listOf(secado100), gastos,
        ).single()
        assertEquals(12_500.0, v.precioCompraKg, 0.0); assertEquals(50_000.0, v.gastos, 1e-6)
        assertTrue(ajustesDeGastos(listOf(antigua), listOf(verde100, seco80), repartos, listOf(secado100), gastos).isEmpty())
    }

    @Test fun repartirUnGastoEntreTresVentasNoPierdeNiSumaPesos() {
        val sub = SubloteEntity(id = 31, loteId = 2, pesoInicialKg = 30.0, pesoDisponibleKg = 30.0, costoKg = 10_000, fechaIngreso = milis)
        val contrib = contribucionesDeGastos(listOf(sub), listOf(GastoSubloteEntity(1, 31, 50_000)), emptyList(), listOf(transporte))
        var antes = 0.0
        val gastos = (1..3).map { registroHistorico(sub, 10.0, contrib, 1, antes).gastosPesos.also { antes += 10.0 } }
        assertEquals(listOf(16_667L, 16_666L, 16_667L), gastos)
        assertEquals(50_000L, gastos.sum())
    }

    @Test fun lasVentasSinCostoHistoricoSeMarcanYSeCuentanEnElResumen() {
        val antigua = VentaSubloteEntity(1, 22, 30.0, 20_000)
        val nueva = conHistorico(listOf(50.0), listOf(transporte21), listOf(reparto21)).single().copy(ventaId = 2)
        val v = ventasRegistradas(
            listOf(VentaEntity(1, null, milis, 0), VentaEntity(2, null, milis, 0)), listOf(antigua, nueva),
            listOf(verde100, seco80), lotes, emptyList(), listOf(reparto21), listOf(secado100), listOf(transporte21),
        )
        assertEquals(listOf(true, false), v.map { it.costoHistorico })   // la más nueva (id 2) primero
        assertEquals(1, resumirVentas(v, PeriodoFinanciero.HOY, hoy).ventasSinCostoHistorico)
    }
}
