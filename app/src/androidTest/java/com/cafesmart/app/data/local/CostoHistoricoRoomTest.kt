package com.cafesmart.app.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cafesmart.app.data.finanzas.AjusteGasto
import com.cafesmart.app.data.finanzas.ajustesDeGastos
import com.cafesmart.app.data.finanzas.ventasRegistradas
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.sale.ItemVenta
import com.cafesmart.app.data.sale.RoomVentaRepository
import com.cafesmart.app.data.sale.costoHistoricoRoom
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Costo histórico de las ventas (RN-G-29 y RN-G-30) con Room real en memoria (versión 6): al vender se guarda el
// costo y los gastos de ese momento; un gasto posterior no cambia la venta y queda como ajuste en su fecha.
@RunWith(AndroidJUnit4::class)
class CostoHistoricoRoomTest {
    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private val dia27 = Fecha(27, 11, 2026)
    private val dia28 = Fecha(28, 11, 2026)

    @Before fun abrir() { db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build() }
    @After fun cerrar() { db.close() }

    private suspend fun gastoDelSublote(subloteId: Long, monto: Long, fecha: Fecha) = db.gastoDao().guardarConReparto(
        GastoEntity(concepto = "Transporte", tipo = "TRANSPORTE", monto = monto, fecha = fechaAMilis(fecha), estadoPago = "PAGADO", aplicaA = "SUBLOTES"),
        listOf(GastoSubloteEntity(0, subloteId, monto)),
    )

    @Test fun laVentaGuardaSuCostoYUnGastoPosteriorQuedaComoAjuste() = runBlocking<Unit> {
        val loteId = db.loteDao().insertar(LoteEntity(tipoCafe = "VERDE", calidad = "BUENA"))
        val compraId = db.compraDao().insertar(CompraEntity(fecha = fechaAMilis(dia27), totalPagado = 1_000_000))
        val sub = db.subloteDao().insertar(
            SubloteEntity(loteId = loteId, compraId = compraId, pesoInicialKg = 100.0, pesoDisponibleKg = 100.0, costoKg = 10_000, fechaIngreso = fechaAMilis(dia27)),
        )
        gastoDelSublote(sub, 50_000, dia27)
        val repo = RoomVentaRepository(db.clienteDao(), db.ventaDao(), db.subloteDao(), TransaccionRoom(db), costoHistoricoRoom(db))

        repo.registrarVenta(null, dia27, listOf(ItemVenta(sub, 30.0, 20_000)))
        val detalle = db.ventaDao().listarDetalles().single()
        assertEquals(10_000L, detalle.costoKgRegistrado)
        assertEquals(15_000L, detalle.gastosRegistrados)   // 30 de 100 kg de $50.000

        // Llega otro gasto al sublote al día siguiente: la venta guardada no cambia.
        gastoDelSublote(sub, 20_000, dia28)
        val v = ventasRegistradas(
            db.ventaDao().listar(), db.ventaDao().listarDetalles(), db.subloteDao().listar(), db.loteDao().listar(),
            db.clienteDao().listar(), db.gastoDao().todosLosRepartos(), db.secadoDao().listarFinalizados(), db.gastoDao().listarGastos(),
        ).single()
        assertEquals(15_000.0, v.gastos, 0.0)
        assertEquals(10_000.0, v.precioCompraKg, 0.0)
        // La parte de lo ya vendido (30 % de $20.000) es un ajuste del día 28.
        val ajustes = ajustesDeGastos(
            db.ventaDao().listarDetalles(), db.subloteDao().listar(), db.gastoDao().todosLosRepartos(),
            db.secadoDao().listarFinalizados(), db.gastoDao().listarGastos(),
        )
        assertEquals(listOf(AjusteGasto(dia28, 6_000.0)), ajustes)
    }
}
