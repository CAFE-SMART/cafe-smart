package com.cafesmart.app.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cafesmart.app.data.gastos.RoomGastosRepository
import com.cafesmart.app.data.inventario.RoomAjusteSubloteRepository
import com.cafesmart.app.data.inventario.RoomInventoryRepository
import com.cafesmart.app.data.inventario.RoomMovimientosSubloteRepository
import com.cafesmart.app.data.model.AplicaGasto
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.EstadoPago
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Gasto
import com.cafesmart.app.data.model.GastoSublote
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.model.TipoGasto
import com.cafesmart.app.data.model.TipoMovimientoSublote
import com.cafesmart.app.data.sale.ItemVenta
import com.cafesmart.app.data.sale.RoomVentaRepository
import com.cafesmart.app.data.sale.costoHistoricoRoom
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Repositorios que en la app se arman sobre Room (gastos, movimientos del sublote y el costo histórico de una venta),
// probados con las consultas SQL reales en una base en memoria: no toca los datos guardados en el teléfono.
@RunWith(AndroidJUnit4::class)
class RepositoriosSobreRoomTest {

    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val fecha = Fecha(2, 12, 2026)

    @Before fun abrir() { db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build() }

    @After fun cerrar() { alcance.cancel(); db.close() }

    // Compra de [kg] a $14.000/kg de un productor de demostración; devuelve el id del sublote.
    private suspend fun subloteComprado(kg: Double, productor: String? = "Productor Demo"): Long {
        val productorId = productor?.let {
            db.productorDao().insertar(ProductorEntity(nombre = it, documento = "DEMO${kg.toInt()}", tipoDocumento = TipoDocumento.CC.name))
        }
        val loteId = db.loteDao().buscarPorTipoYCalidad(TipoCafe.VERDE.name, Calidad.BUENA.name)?.id
            ?: db.loteDao().insertar(LoteEntity(tipoCafe = TipoCafe.VERDE.name, calidad = Calidad.BUENA.name))
        val compraId = db.compraDao().insertar(CompraEntity(productorId = productorId, fecha = fechaAMilis(fecha), totalPagado = (kg * 14_000).toLong()))
        return db.subloteDao().insertar(
            SubloteEntity(loteId = loteId, compraId = compraId, pesoInicialKg = kg, pesoDisponibleKg = kg, costoKg = 14_000, fechaIngreso = fechaAMilis(fecha)),
        )
    }

    private fun gasto(monto: Long, aplica: AplicaGasto) =
        Gasto(concepto = "Flete demo", tipo = TipoGasto.TRANSPORTE, monto = monto, fecha = fecha, estadoPago = EstadoPago.PAGADO, aplicaA = aplica)

    // ── Gastos ────────────────────────────────────────────

    @Test fun unGastoRepartidoQuedaEnLaListaYEnCadaSublote() = runBlocking {
        val a = subloteComprado(100.0)
        val b = subloteComprado(50.0, productor = null)
        val repo = RoomGastosRepository(db.gastoDao(), alcance)
        repo.guardar(gasto(90_000, AplicaGasto.SUBLOTES), listOf(GastoSublote(0, a, 60_000), GastoSublote(0, b, 30_000)))

        val lista = withTimeout(5_000) { repo.gastos.first { it.isNotEmpty() } }
        assertEquals(90_000L, lista.single().monto)
        assertEquals(60_000L, repo.observarGastosSublote(a).first().single().montoAsignado)
        assertEquals(30_000L, repo.observarGastosSublote(b).first().single().montoAsignado)
        assertEquals("2 sublotes", repo.gastosRegistrados().single().detalle)
        assertEquals(listOf(a, b), repo.observarSublotesDisponibles().first().map { it.id })
        assertNotNull(repo.buscarSublote(a))
    }

    @Test fun unRepartoAUnSubloteQueNoExisteNoGuardaNiElGasto() = runBlocking {
        val repo = RoomGastosRepository(db.gastoDao(), alcance)
        try {
            repo.guardar(gasto(10_000, AplicaGasto.SUBLOTES), listOf(GastoSublote(0, 999, 10_000)))
            fail("la llave foránea debía frenarlo")
        } catch (e: Exception) { /* SQLiteConstraintException */ }
        assertTrue(db.gastoDao().listarGastos().isEmpty())
        assertTrue(db.gastoDao().todosLosRepartos().isEmpty())
    }

    // ── Costo histórico de la venta (RN-G-29) ─────────────

    @Test fun elCostoHistoricoLeeCostoYGastosDelSublote() = runBlocking {
        val s = subloteComprado(100.0)
        val repo = RoomGastosRepository(db.gastoDao(), alcance)
        repo.guardar(gasto(50_000, AplicaGasto.SUBLOTES), listOf(GastoSublote(0, s, 50_000)))
        val gastoId = db.gastoDao().listarGastos().single().id

        val historico = costoHistoricoRoom(db)(s, 40.0)!!
        assertEquals(14_000L, historico.costoKg)
        assertEquals(gastoId, historico.ultimoGastoId)
        assertTrue("una parte de los gastos: ${historico.gastosPesos}", historico.gastosPesos in 1..50_000)
        assertNull(costoHistoricoRoom(db)(999, 1.0))
    }

    @Test fun unaVentaConCostoHistoricoLoGuardaEnElDetalle() = runBlocking {
        val s = subloteComprado(80.0)
        val ventas = RoomVentaRepository(db.clienteDao(), db.ventaDao(), db.subloteDao(), TransaccionRoom(db), costoHistoricoRoom(db))
        val ventaId = ventas.registrarVenta(null, fecha, listOf(ItemVenta(s, 30.0, 18_000)), "op-demo-room")

        val detalle = db.ventaDao().listarDetalles().single()
        assertEquals(ventaId, detalle.ventaId)
        assertEquals(14_000L, detalle.costoKgRegistrado)
        assertEquals(0L, detalle.gastosRegistrados)
        assertTrue(ventas.operacionRegistrada("op-demo-room"))
        assertEquals(50.0, db.subloteDao().listar().single().pesoDisponibleKg, 1e-9)
    }

    // ── Movimientos del sublote ───────────────────────────

    @Test fun losMovimientosUnenCompraVentaYGastoDeRoom() = runBlocking {
        val s = subloteComprado(100.0)
        val gastos = RoomGastosRepository(db.gastoDao(), alcance)
        val movimientos = RoomMovimientosSubloteRepository(
            inventario = RoomInventoryRepository(db.loteDao(), db.subloteDao(), db.costoSubloteDao().observarPendientes()),
            dao = db.movimientosSubloteDao(),
            ajustes = RoomAjusteSubloteRepository(db.ajusteSubloteDao(), db.subloteDao(), TransaccionRoom(db)),
            gastos = gastos,
        )
        RoomVentaRepository(db.clienteDao(), db.ventaDao(), db.subloteDao(), TransaccionRoom(db))
            .registrarVenta(null, fecha, listOf(ItemVenta(s, 25.0, 18_000)))
        gastos.guardar(gasto(20_000, AplicaGasto.SUBLOTES), listOf(GastoSublote(0, s, 20_000)))

        val t = withTimeout(5_000) { movimientos.observar(s).first { it != null && it.movimientos.size == 3 } }!!
        val porTipo = t.movimientos.associateBy { it.tipo }
        assertEquals("Productor Demo", porTipo.getValue(TipoMovimientoSublote.COMPRA).tercero)
        assertEquals(25.0, porTipo.getValue(TipoMovimientoSublote.VENTA).kg, 1e-9)
        assertEquals(20_000L, porTipo.getValue(TipoMovimientoSublote.GASTO).montoPesos)
        assertNull(movimientos.observar(999).first())
    }
}
