package com.cafesmart.app.data.finanzas

import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.GastoSubloteEntity
import com.cafesmart.app.data.local.VentaEntity
import com.cafesmart.app.data.local.VentaSubloteEntity
import com.cafesmart.app.data.model.AplicaGasto
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Lote
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.data.model.Sublote
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

// Las ventas del Resumen y el Historial financiero sin base de datos: ventasRegistradas es una función pura.
class VentasRegistradasTest {

    private val hoy = Fecha(10, 11, 2026)
    private val ayer = Fecha(9, 11, 2026)
    private val ingreso = Fecha(1, 11, 2026)

    // Lote 1 = café seco bueno con el sublote 1 (25 kg, $ 14.000/kg) y el 2 (100 kg, $ 20.000/kg); lote 2 = café verde
    // con el sublote 3 (80 kg), que nació del secado 7.
    private val lotes = listOf(
        LoteConSublotes(
            Lote(1, TipoCafe.SECO, Calidad.BUENA),
            listOf(
                Sublote(1, loteId = 1, compraId = 1, pesoInicialKg = 25.0, pesoDisponibleKg = 15.0, costoKg = 14_000, fechaIngreso = ingreso),
                Sublote(2, loteId = 1, compraId = 2, pesoInicialKg = 100.0, pesoDisponibleKg = 0.0, costoKg = 20_000, fechaIngreso = ingreso),
            ),
        ),
        LoteConSublotes(
            Lote(2, TipoCafe.VERDE, Calidad.REGULAR),
            listOf(Sublote(3, loteId = 2, secadoId = 7, pesoInicialKg = 80.0, pesoDisponibleKg = 80.0, costoKg = 15_000, fechaIngreso = ingreso)),
        ),
    )

    private fun venta(id: Long, fecha: Fecha, clienteId: Long? = null) =
        VentaEntity(id = id, clienteId = clienteId, fecha = fechaAMilis(fecha), totalRecibido = 0)

    private fun fila(ventaId: Long, subloteId: Long, kg: Double, precio: Long) = VentaSubloteEntity(ventaId, subloteId, kg, precio)

    private fun gasto(id: Long, monto: Long, aplicaA: AplicaGasto, secadoId: Long? = null) = GastoEntity(
        id = id, concepto = "Transporte", tipo = "TRANSPORTE", monto = monto, fecha = fechaAMilis(hoy),
        estadoPago = "PAGADO", aplicaA = aplicaA.name, secadoId = secadoId,
    )

    private fun armar(
        ventas: List<VentaEntity>,
        detalle: List<VentaSubloteEntity>,
        clientes: Map<Long, String> = emptyMap(),
        gastos: List<GastoEntity> = emptyList(),
        repartos: List<GastoSubloteEntity> = emptyList(),
        conLotes: List<LoteConSublotes> = lotes,
    ) = ventasRegistradas(ventas, detalle, conLotes, clientes, gastos, repartos)

    // ── Una VentaRegistrada por sublote ────────────────────

    @Test fun laVentaTraeFechaKgPreciosClienteYDetalle() {
        val v = armar(listOf(venta(1, hoy, clienteId = 4)), listOf(fila(1, 1, 10.0, 20_000)), clientes = mapOf(4L to "Exportadora del Sur")).single()
        assertEquals(hoy, v.fecha)
        assertEquals(10.0, v.kgVendidos, 0.0)
        assertEquals(20_000.0, v.precioVentaKg, 0.0)
        assertEquals(14_000.0, v.precioCompraKg, 0.0)   // el costo del sublote del que salió el café
        assertEquals("Exportadora del Sur", v.cliente)
        assertEquals("Café seco · 10 kg", v.detalle)
    }

    @Test fun sinClienteDiceSinRegistrar_yUnClienteQueNoSeEncuentraNoSeInventa() {
        val sin = armar(listOf(venta(1, hoy)), listOf(fila(1, 1, 10.0, 20_000))).single()
        assertEquals("Sin registrar", sin.cliente)
        val perdido = armar(listOf(venta(1, hoy, clienteId = 99)), listOf(fila(1, 1, 10.0, 20_000))).single()
        assertEquals("Cliente no disponible", perdido.cliente)
    }

    @Test fun unaVentaDeVariosSublotesDaUnaFilaPorSublote() {
        val ventas = armar(listOf(venta(1, hoy)), listOf(fila(1, 1, 10.0, 20_000), fila(1, 3, 40.0, 26_000)))
        assertEquals(listOf("Café seco · 10 kg", "Café verde · 40 kg"), ventas.map { it.detalle })
        assertEquals(listOf(14_000.0, 15_000.0), ventas.map { it.precioCompraKg })
    }

    @Test fun unSubloteVendidoPorCompletoSigueSiendoElOrigenDeSuVenta() {
        // El sublote 2 ya no tiene café (0 kg disponibles) y su venta se sigue viendo.
        val v = armar(listOf(venta(1, hoy)), listOf(fila(1, 2, 100.0, 26_000))).single()
        assertEquals(20_000.0, v.precioCompraKg, 0.0)
        assertEquals("Café seco · 100 kg", v.detalle)
    }

    @Test fun lasMasRecientesVanPrimero_yKgConDecimalesSeEscribenConComa() {
        val ventas = armar(listOf(venta(1, ayer), venta(2, hoy)), listOf(fila(1, 1, 10.0, 20_000), fila(2, 1, 2.5, 20_000)))
        assertEquals(listOf(hoy, ayer), ventas.map { it.fecha })
        assertEquals("Café seco · 2,5 kg", ventas.first().detalle)
    }

    @Test fun unaVentaConUnSubloteQueNoExisteFallaEnVozAlta() {
        try {
            armar(listOf(venta(1, hoy)), listOf(fila(1, 99, 10.0, 20_000)))
            fail("debía lanzar IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("99"))
        }
    }

    // ── Gastos asociados ───────────────────────────────────

    @Test fun losGastosRepartidosAlSubloteSeProrratean() {
        // Al sublote 1 (25 kg) le tocan $ 30.000 de un gasto y $ 20.000 de otro; se venden 10 kg = 40 %.
        val gastos = listOf(gasto(1, 30_000, AplicaGasto.SUBLOTES), gasto(2, 20_000, AplicaGasto.SUBLOTES))
        val repartos = listOf(GastoSubloteEntity(1, 1, 30_000), GastoSubloteEntity(2, 1, 20_000))
        val v = armar(listOf(venta(1, hoy)), listOf(fila(1, 1, 10.0, 20_000)), gastos = gastos, repartos = repartos).single()
        assertEquals(20_000.0, v.gastos, 0.0)
    }

    @Test fun vendiendoTodoElSubloteSeCarganTodosSusGastos() {
        val v = armar(
            listOf(venta(1, hoy)), listOf(fila(1, 1, 25.0, 20_000)),
            gastos = listOf(gasto(1, 50_000, AplicaGasto.SUBLOTES)), repartos = listOf(GastoSubloteEntity(1, 1, 50_000)),
        ).single()
        assertEquals(50_000.0, v.gastos, 0.0)
    }

    @Test fun losGastosDeSuSecadoCuentanUnaSolaVez_aunqueTenganReparto() {
        // El sublote 3 nació del secado 7: un gasto de secado de $ 40.000 (también repartido a ese sublote) y uno de otro secado.
        val gastos = listOf(gasto(1, 40_000, AplicaGasto.SECADO, secadoId = 7), gasto(2, 99_000, AplicaGasto.SECADO, secadoId = 8))
        val repartos = listOf(GastoSubloteEntity(1, 3, 40_000))
        val v = armar(listOf(venta(1, hoy)), listOf(fila(1, 3, 40.0, 26_000)), gastos = gastos, repartos = repartos).single()
        // 40 de 80 kg = 50 % de $ 40.000, sin sumar dos veces el reparto ni el otro secado.
        assertEquals(20_000.0, v.gastos, 0.0)
    }

    // Un secado (el 20) que dejó dos sublotes: 100 kg de calidad buena (sublote 10) y 50 kg de regular (sublote 11).
    private val lotesDeUnSecado = listOf(
        LoteConSublotes(
            Lote(3, TipoCafe.SECO, Calidad.BUENA),
            listOf(Sublote(10, loteId = 3, secadoId = 20, pesoInicialKg = 100.0, pesoDisponibleKg = 100.0, costoKg = 15_000, fechaIngreso = ingreso)),
        ),
        LoteConSublotes(
            Lote(4, TipoCafe.SECO, Calidad.REGULAR),
            listOf(Sublote(11, loteId = 4, secadoId = 20, pesoInicialKg = 50.0, pesoDisponibleKg = 50.0, costoKg = 15_000, fechaIngreso = ingreso)),
        ),
    )

    @Test fun unSecadoConVariosSublotesRepartePorKgSuGasto_yEntreTodosSumaUnaSolaVez() {
        // El secado 20 gastó $ 40.000. Se vende todo lo que dejó: el gasto no cuenta completo en cada sublote.
        val v = armar(
            listOf(venta(1, hoy)), listOf(fila(1, 10, 100.0, 20_000), fila(1, 11, 50.0, 20_000)),
            gastos = listOf(gasto(1, 40_000, AplicaGasto.SECADO, secadoId = 20)), conLotes = lotesDeUnSecado,
        )
        assertEquals(26_666.667, v[0].gastos, 0.001)   // 100 de 150 kg
        assertEquals(13_333.333, v[1].gastos, 0.001)   // 50 de 150 kg
        assertEquals(40_000.0, v.sumOf { it.gastos }, 0.001)
    }

    @Test fun elGastoDelSecadoSeRepartePorKgInicialesYDespuesPorLoVendido() {
        // Del sublote 10 (100 de los 150 kg del secado) se vende la mitad: $ 40.000 x 100/150 x 50/100.
        val v = armar(
            listOf(venta(1, hoy)), listOf(fila(1, 10, 50.0, 20_000)),
            gastos = listOf(gasto(1, 40_000, AplicaGasto.SECADO, secadoId = 20)), conLotes = lotesDeUnSecado,
        ).single()
        assertEquals(13_333.333, v.gastos, 0.001)
    }

    @Test fun unSubloteQueNoNacioDeUnSecadoNoRecibeGastosDeSecado() {
        val v = armar(
            listOf(venta(1, hoy)), listOf(fila(1, 1, 10.0, 20_000)),
            gastos = listOf(gasto(1, 40_000, AplicaGasto.SECADO, secadoId = 20)), conLotes = lotes + lotesDeUnSecado,
        ).single()
        assertEquals(0.0, v.gastos, 0.0)
    }

    @Test fun laParteDelSecadoVaDeCeroAUno_yConUnSoloSubloteLeTocaTodo() {
        assertEquals(1.0, parteDelSecado(80.0, 80.0), 0.0)
        assertEquals(0.5, parteDelSecado(50.0, 100.0), 0.0)
        assertEquals(1.0, parteDelSecado(150.0, 100.0), 0.0)
        assertEquals(1.0, parteDelSecado(50.0, 0.0), 0.0)
    }

    @Test fun losGastosGeneralesNoSeCarganAUnaVenta() {
        val v = armar(listOf(venta(1, hoy)), listOf(fila(1, 1, 10.0, 20_000)), gastos = listOf(gasto(1, 80_000, AplicaGasto.GENERAL))).single()
        assertEquals(0.0, v.gastos, 0.0)
    }

    @Test fun losGastosDeOtroSubloteNoCuentan() {
        val v = armar(
            listOf(venta(1, hoy)), listOf(fila(1, 1, 10.0, 20_000)),
            gastos = listOf(gasto(1, 50_000, AplicaGasto.SUBLOTES)), repartos = listOf(GastoSubloteEntity(1, 99, 50_000)),
        ).single()
        assertEquals(0.0, v.gastos, 0.0)
    }

    @Test fun losGastosNuncaPasanDelCienPorCiento() {
        assertEquals(10_000.0, gastosDeLoVendido(10_000.0, 30.0, 20.0), 0.0)
        assertEquals(0.0, gastosDeLoVendido(10_000.0, 10.0, 0.0), 0.0)
        assertEquals(0.0, gastosDeLoVendido(0.0, 10.0, 20.0), 0.0)
    }

    // ── Resumen e Historial con las ventas ─────────────────

    private fun origen(ventas: List<VentaRegistrada>, compras: List<CompraRegistrada> = emptyList()) = object : OrigenFinanciero {
        override suspend fun ventas() = ventas
        override suspend fun compras() = compras
    }

    private fun conVentaYCompraDeAyer(): FinanzasLocal {
        val ventas = armar(
            listOf(venta(1, ayer)), listOf(fila(1, 1, 10.0, 20_000)),
            gastos = listOf(gasto(1, 50_000, AplicaGasto.SUBLOTES)), repartos = listOf(GastoSubloteEntity(1, 1, 50_000)),
        )
        val compra = CompraRegistrada(fecha = ayer, totalPesos = 350_000, productor = "Carlos Mejía", detalle = "Café verde · 25 kg")
        return FinanzasLocal(origen(ventas, listOf(compra))) { hoy }
    }

    @Test fun unaVentaYUnaCompraDeAyerNoCuentanEnHoyPeroSiEnEstaSemana() = runBlocking {
        val finanzas = conVentaYCompraDeAyer()

        val deHoy = finanzas.resumen(PeriodoFinanciero.HOY)
        assertEquals(0, deHoy.ventas)
        assertEquals(0, deHoy.compras)
        assertEquals(0L, deHoy.ingresos)

        val semana = finanzas.resumen(PeriodoFinanciero.SEMANA)
        assertEquals(1, semana.ventas)
        assertEquals(200_000L, semana.ingresos)        // 10 kg x $ 20.000
        assertEquals(140_000L, semana.costoCafe)       // 10 kg x $ 14.000
        assertEquals(20_000L, semana.gastos)           // 40 % de $ 50.000
        assertEquals(160_000L, semana.costoVenta)      // café + gastos asociados
        assertEquals(40_000L, semana.utilidad)         // 200.000 - 140.000 - 20.000
        assertEquals(1, semana.compras)
        assertEquals(350_000L, semana.comprasPesos)    // se haya vendido o no
        assertTrue(semana.ventasDisponibles)
    }

    @Test fun elHistorialMuestraLaVentaConSuClienteYDetalle_yElFiltroLaSepara() = runBlocking {
        val ventas = armar(listOf(venta(1, hoy, clienteId = 4)), listOf(fila(1, 1, 10.0, 20_000)), clientes = mapOf(4L to "Exportadora del Sur"))
        val compra = CompraRegistrada(fecha = hoy, totalPesos = 350_000, productor = "Carlos Mejía", detalle = "Café verde · 25 kg")
        val movimientos = FinanzasLocal(origen(ventas, listOf(compra))) { hoy }.movimientos()

        val laVenta = movimientos.single { it.tipo == TipoMovimiento.VENTA }
        assertEquals("Venta · Exportadora del Sur", laVenta.titulo)
        assertEquals("Café seco · 10 kg", laVenta.detalle)
        assertEquals(200_000L, laVenta.montoPesos)
        assertEquals(2, movimientos.size)
        assertEquals(listOf(laVenta), movimientos.filter { it.tipo == TipoMovimiento.VENTA })
    }
}
