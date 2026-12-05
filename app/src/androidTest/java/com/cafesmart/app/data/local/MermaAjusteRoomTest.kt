package com.cafesmart.app.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cafesmart.app.data.finanzas.PeriodoFinanciero
import com.cafesmart.app.data.finanzas.ResumenFinanciero
import com.cafesmart.app.data.finanzas.ajustesDeGastos
import com.cafesmart.app.data.finanzas.resumirPeriodo
import com.cafesmart.app.data.finanzas.ventasRegistradas
import com.cafesmart.app.data.inventario.PesoAjusteInvalidoException
import com.cafesmart.app.data.inventario.RoomAjusteSubloteRepository
import com.cafesmart.app.data.inventario.RoomInventoryRepository
import com.cafesmart.app.data.inventario.SolicitudAjuste
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.TipoAjuste
import com.cafesmart.app.data.sale.ItemVenta
import com.cafesmart.app.data.sale.RoomVentaRepository
import com.cafesmart.app.data.sale.costoHistoricoRoom
import com.cafesmart.app.data.secado.EnvioASecar
import com.cafesmart.app.data.secado.RoomSecadoRepository
import com.cafesmart.app.viewmodel.inventory.armarDetalle
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Merma de los ajustes de peso con Room real (tarjeta #87, PR #58; ampliación de reglas del 5 dic 2026): compra →
// ajuste → venta (o secado) → Resumen, con los repositorios de la app. Valores esperados calculados a mano.
// Compra base: 100 kg de café verde a $ 10.000 = $ 1.000.000; venta a $ 12.000 por kg.
@RunWith(AndroidJUnit4::class)
class MermaAjusteRoomTest {
    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private val dia1 = Fecha(1, 12, 2026)
    private val dia3 = Fecha(3, 12, 2026)

    @Before fun abrir() { db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build() }
    @After fun cerrar() { db.close() }

    private fun ajustes(base: AppDatabase = db) =
        RoomAjusteSubloteRepository(base.ajusteSubloteDao(), base.subloteDao(), TransaccionRoom(base))
    private fun ventas(base: AppDatabase = db) =
        RoomVentaRepository(base.clienteDao(), base.ventaDao(), base.subloteDao(), TransaccionRoom(base), costoHistoricoRoom(base))
    private fun secados() = RoomSecadoRepository(
        db.secadoDao(), db.subloteDao(), db.loteDao(), TransaccionRoom(db),
        kgCostoPendiente = db.costoSubloteDao()::pendiente, kgGastoPendiente = db.costoSubloteDao()::pendienteDeGasto,
    )
    private fun inventario(base: AppDatabase = db) =
        RoomInventoryRepository(base.loteDao(), base.subloteDao(), base.costoSubloteDao().observarPendientes())

    private suspend fun comprar(kg: Double = 100.0, costo: Long = 10_000, base: AppDatabase = db, tipo: String = "VERDE"): Long {
        // Un lote por tipo y calidad (índice único): el segundo sublote verde/buena va al mismo lote.
        val loteId = base.loteDao().listar().firstOrNull { it.tipoCafe == tipo && it.calidad == "BUENA" }?.id
            ?: base.loteDao().insertar(LoteEntity(tipoCafe = tipo, calidad = "BUENA"))
        val compraId = base.compraDao().insertar(CompraEntity(fecha = fechaAMilis(dia1), totalPagado = Math.round(kg * costo)))
        return base.subloteDao().insertar(
            SubloteEntity(loteId = loteId, compraId = compraId, pesoInicialKg = kg, pesoDisponibleKg = kg, costoKg = costo, fechaIngreso = fechaAMilis(dia1)),
        )
    }

    private suspend fun ajustar(id: Long, kg: Double, tipo: TipoAjuste = TipoAjuste.MERMA) = ajustes().registrar(SolicitudAjuste(id, kg, tipo = tipo))
    private suspend fun vender(id: Long, kg: Double, precio: Long = 12_000) = ventas().registrarVenta(null, dia3, listOf(ItemVenta(id, kg, precio)))

    private suspend fun gastoDelSublote(subloteId: Long, monto: Long) = db.gastoDao().guardarConReparto(
        GastoEntity(concepto = "Transporte", tipo = "TRANSPORTE", monto = monto, fecha = fechaAMilis(dia3), estadoPago = "PAGADO", aplicaA = "SUBLOTES"),
        listOf(GastoSubloteEntity(0, subloteId, monto)),
    )

    // Lo mismo que lee el Resumen financiero (OrigenFinancieroRoom): ventas y ajustes de gastos de Room.
    private suspend fun resumen(base: AppDatabase = db): ResumenFinanciero {
        val ventas = ventasRegistradas(
            base.ventaDao().listar(), base.ventaDao().listarDetalles(), base.subloteDao().listar(), base.loteDao().listar(),
            base.clienteDao().listar(), base.gastoDao().todosLosRepartos(), base.secadoDao().listarFinalizados(), base.gastoDao().listarGastos(),
        )
        val ajustesGastos = ajustesDeGastos(
            base.ventaDao().listarDetalles(), base.subloteDao().listar(), base.gastoDao().todosLosRepartos(),
            base.secadoDao().listarFinalizados(), base.gastoDao().listarGastos(),
        )
        return resumirPeriodo(PeriodoFinanciero.SEMANA, Fecha(5, 12, 2026), ventas = ventas, ajustes = ajustesGastos)
    }

    @Test fun e1_sinMerma_comoAntes() = runBlocking<Unit> {
        val id = comprar()
        vender(id, 100.0)
        val r = resumen()
        assertEquals(1_000_000L, r.costoCafe)
        assertEquals(200_000L, r.utilidad)
        assertNull(db.costoSubloteDao().pendiente(id))   // sin ajustes no hay nada que repartir
    }

    @Test fun e2_mermaYVentaCompleta_utilidad80Mil() = runBlocking<Unit> {
        val id = comprar()
        ajustar(id, 90.0)
        assertEquals(100.0, db.costoSubloteDao().pendiente(id)!!, 1e-9)
        vender(id, 90.0)
        val r = resumen()
        assertEquals(1_080_000L, r.ingresos)
        assertEquals(1_000_000L, r.costoCafe)
        assertEquals(80_000L, r.utilidad)
        val d = db.ventaDao().listarDetalles().single()
        assertEquals(10_000L, d.costoKgRegistrado)   // se conserva el precio de compra original
        assertEquals(100.0, d.kgCosto!!, 1e-9)
    }

    @Test fun e3_e18_ventaParcial_yLoQueQuedaValeLoPendiente() = runBlocking<Unit> {
        val id = comprar()
        ajustar(id, 90.0)
        val antes = inventario().observarSublote(id).first()!!
        assertEquals(1_000_000L, antes.sublote.valorEnBodega)   // 90 kg con el costo de 100 kg
        assertEquals("Con ajustes $ 11.111", armarDetalle(antes).costoConMerma)
        assertEquals("$ 10.000", armarDetalle(antes).precioPorKg)
        vender(id, 45.0)
        assertEquals(40_000L, resumen().utilidad)   // 540.000 − 500.000
        assertEquals(500_000L, inventario().observarSublote(id).first()!!.sublote.valorEnBodega)
    }

    @Test fun e4_tresVentasParciales_sinPerderPesos() = runBlocking<Unit> {
        val id = comprar()
        ajustar(id, 90.0)
        vender(id, 30.0); vender(id, 30.0); vender(id, 30.0)
        val r = resumen()
        assertEquals(1_000_000L, r.costoCafe)
        assertEquals(80_000L, r.utilidad)
    }

    @Test fun e5_ajustesConsecutivos() = runBlocking<Unit> {
        val id = comprar()
        ajustar(id, 90.0)
        ajustar(id, 81.0)
        vender(id, 81.0)
        val r = resumen()
        assertEquals(972_000L, r.ingresos)   // 81 × 12.000
        assertEquals(1_000_000L, r.costoCafe)
        assertEquals(-28_000L, r.utilidad)
    }

    @Test fun e7_mermaDespuesDeVentaParcial_noCambiaLaVentaConfirmada() = runBlocking<Unit> {
        val id = comprar()
        vender(id, 50.0)
        val primera = resumen().utilidad
        assertEquals(100_000L, primera)   // 600.000 − 500.000
        ajustar(id, 40.0)
        assertEquals(primera, resumen().utilidad)   // el ajuste no reescribe la venta ya hecha
        vender(id, 40.0)
        val r = resumen()
        assertEquals(1_000_000L, r.costoCafe)
        assertEquals(80_000L, r.utilidad)   // 1.080.000 − 1.000.000
    }

    @Test fun e8_e13_gastosDelSublote_seReconocenUnaSolaVezYCompletos() = runBlocking<Unit> {
        val id = comprar()
        gastoDelSublote(id, 50_000)
        ajustar(id, 90.0)
        vender(id, 45.0)
        assertEquals(25_000L, db.ventaDao().listarDetalles().single().gastosRegistrados)   // 50 kg de compra de 100
        vender(id, 45.0)
        val r = resumen()
        assertEquals(50_000L, r.gastos)
        assertEquals(30_000L, r.utilidad)   // 1.080.000 − 1.000.000 − 50.000
    }

    @Test fun e8b_gastoPosteriorALaVenta_seAjustaCompleto() = runBlocking<Unit> {
        val id = comprar()
        ajustar(id, 90.0)
        vender(id, 90.0)
        gastoDelSublote(id, 50_000)
        val r = resumen()
        assertEquals(50_000L, r.ajustesGastos)
        assertEquals(30_000L, r.utilidad)
    }

    @Test fun e11_subloteAgotado_noSePuedeAjustar() = runBlocking<Unit> {
        val id = comprar()
        ajustar(id, 90.0)
        vender(id, 90.0)
        val fallo = runCatching { ajustar(id, 1.0) }.exceptionOrNull()
        assertTrue(fallo is PesoAjusteInvalidoException)
        assertEquals(80_000L, resumen().utilidad)
    }

    @Test fun e12_variosSublotes_cadaUnoConSuCosto() = runBlocking<Unit> {
        val a = comprar()
        val b = comprar(50.0, 8_000)
        ajustar(a, 90.0)
        ventas().registrarVenta(null, dia3, listOf(ItemVenta(a, 90.0, 12_000), ItemVenta(b, 50.0, 12_000)))
        val r = resumen()
        assertEquals(1_400_000L, r.costoCafe)   // 1.000.000 + 400.000
        assertEquals(280_000L, r.utilidad)      // 1.680.000 − 1.400.000
    }

    @Test fun e16_correccionConPago_versusSinPago() = runBlocking<Unit> {
        val conPago = comprar()
        ajustar(conPago, 90.0, TipoAjuste.CORRECCION_CON_PAGO)
        vender(conPago, 90.0)
        assertEquals(180_000L, resumen().utilidad)   // los 10 kg nunca se pagaron: 1.080.000 − 900.000

        val sinPago = comprar()
        ajustar(sinPago, 90.0, TipoAjuste.CORRECCION)
        vender(sinPago, 90.0)
        assertEquals(180_000L + 80_000L, resumen().utilidad)   // lo pagado no cambió: como la merma
        val tipos = ajustes().observarAjustes(sinPago).first().map { it.tipo }
        assertEquals(listOf(TipoAjuste.CORRECCION), tipos)
    }

    @Test fun e19_correccionConPagoDespuesDeMerma_cuadraConLoPagado() = runBlocking<Unit> {
        val id = comprar()
        ajustar(id, 90.0)                                   // merma: lo pagado no cambia
        ajustar(id, 80.0, TipoAjuste.CORRECCION_CON_PAGO)   // 10 kg anotados de más: se pagaron $ 900.000
        assertEquals(900_000L, inventario().observarSublote(id).first()!!.sublote.valorEnBodega)
        vender(id, 80.0)
        assertEquals(900_000L, resumen().costoCafe)
    }

    @Test fun e20_correccionConPago_losGastosYaPagadosSiguenCompletos() = runBlocking<Unit> {
        val id = comprar()
        gastoDelSublote(id, 50_000)
        ajustar(id, 90.0, TipoAjuste.CORRECCION_CON_PAGO)
        vender(id, 90.0)
        assertEquals(50_000L, db.ventaDao().listarDetalles().single().gastosRegistrados)
        assertEquals(130_000L, resumen().utilidad)   // 1.080.000 − 900.000 − 50.000
    }

    @Test fun e21_gastoPosteriorALaVentaTrasCorreccionConPago_seAjustaCompleto() = runBlocking<Unit> {
        val id = comprar()
        ajustar(id, 90.0, TipoAjuste.CORRECCION_CON_PAGO)
        vender(id, 90.0)
        gastoDelSublote(id, 50_000)
        val r = resumen()
        assertEquals(50_000L, r.ajustesGastos)
        assertEquals(130_000L, r.utilidad)
    }

    @Test fun e22_correccionConPagoEntreDosVentas_noCambiaLaPrimeraYNoPierdeGastos() = runBlocking<Unit> {
        val id = comprar()
        gastoDelSublote(id, 50_000)
        vender(id, 50.0)
        ajustar(id, 40.0, TipoAjuste.CORRECCION_CON_PAGO)
        gastoDelSublote(id, 10_000)                          // llega entre las dos ventas
        vender(id, 40.0)
        val ventas = db.ventaDao().listarDetalles().sortedBy { it.ventaId }
        assertEquals(listOf(25_000L, 30_000L), ventas.map { it.gastosRegistrados })   // la primera queda como se hizo
        val r = resumen()
        assertEquals(900_000L, r.costoCafe)
        assertEquals(120_000L, r.utilidad)   // 1.080.000 − 900.000 − 60.000
    }

    @Test fun e23_secadoTrasCorreccionConPago_llevaElCostoPagadoYTodoElGasto() = runBlocking<Unit> {
        val id = comprar()
        gastoDelSublote(id, 50_000)
        ajustar(id, 90.0, TipoAjuste.CORRECCION_CON_PAGO)
        val secado = secados().iniciarSecado(dia1, listOf(EnvioASecar(id, 90.0)))
        val fin = secados().finalizarSecado(secado.id, dia3, mapOf(Calidad.BUENA to 72.0), null)
        assertEquals(12_500L, fin.resultantes.single().costoKg)   // 900.000 / 72 kg secos
        vender(fin.resultantes.single().id, 72.0, 15_000)
        val r = resumen()
        assertEquals(900_000L, r.costoCafe)
        assertEquals(130_000L, r.utilidad)   // 1.080.000 − 900.000 − 50.000
    }

    @Test fun e17_decimales() = runBlocking<Unit> {
        val id = comprar(40.7, 9_999)
        ajustar(id, 37.3)
        vender(id, 20.0); vender(id, 17.3)
        val r = resumen()
        assertEquals(447_600L, r.ingresos)
        assertEquals(406_959L, r.costoCafe)   // 40,7 × 9.999 = 406.959,3
        assertEquals(40_641L, r.utilidad)
    }

    @Test fun secadoDespuesDeMerma_elCafeSecoLlevaElCostoDeLoPerdido() = runBlocking<Unit> {
        val id = comprar()
        ajustar(id, 90.0)
        val secado = secados().iniciarSecado(dia1, listOf(EnvioASecar(id, 90.0)))
        assertEquals(100.0, db.secadoDao().listarEnCurso().single().envios.single().kgCosto!!, 1e-9)
        val fin = secados().finalizarSecado(secado.id, dia3, mapOf(Calidad.BUENA to 80.0), null)
        // 100 kg de compra × 10.000 / 80 kg secos = 12.500 por kg seco.
        assertEquals(12_500L, fin.resultantes.single().costoKg)
        val seco = fin.resultantes.single().id
        vender(seco, 80.0, 15_000)
        val r = resumen()
        assertEquals(1_000_000L, r.costoCafe)
        assertEquals(200_000L, r.utilidad)   // 1.200.000 − 1.000.000
    }

    @Test fun secadoCanceladoDespuesDeUnAjuste_noCuentaDosVeces() = runBlocking<Unit> {
        val id = comprar()
        val secado = secados().iniciarSecado(dia1, listOf(EnvioASecar(id, 50.0)))
        ajustar(id, 40.0)   // de los 50 que quedaron se pierden 10: 50 kg de compra en 40 kg
        secados().cancelarSecado(secado.id)   // vuelven 50 kg (50 kg de compra)
        assertEquals(90.0, db.subloteDao().buscarPorId(id)!!.pesoDisponibleKg, 1e-9)
        assertEquals(100.0, db.costoSubloteDao().pendiente(id)!!, 1e-9)
        vender(id, 90.0)
        assertEquals(1_000_000L, resumen().costoCafe)
    }

    @Test fun e14_persisteAlCerrarYAbrirLaBase() = runBlocking<Unit> {
        val nombre = "merma-ajuste-prueba.db"
        contexto.deleteDatabase(nombre)
        try {
            var archivo = Room.databaseBuilder(contexto, AppDatabase::class.java, nombre).addMigrations(*MIGRACIONES).build()
            val id = comprar(base = archivo)
            ajustes(archivo).registrar(SolicitudAjuste(id, 90.0))
            archivo.close()
            archivo = Room.databaseBuilder(contexto, AppDatabase::class.java, nombre).addMigrations(*MIGRACIONES).build()
            assertEquals(1_000_000L, inventario(archivo).observarSublote(id).first()!!.sublote.valorEnBodega)
            ventas(archivo).registrarVenta(null, dia3, listOf(ItemVenta(id, 90.0, 12_000)))
            assertEquals(80_000L, resumen(archivo).utilidad)
            archivo.close()
        } finally {
            contexto.deleteDatabase(nombre)
        }
    }

    @Test fun e15_laMermaDeUnaCuentaNoTocaOtra() = runBlocking<Unit> {
        val otra = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build()
        try {
            val mio = comprar()
            val suyo = comprar(base = otra)
            assertEquals(mio, suyo)   // mismo id en las dos bases
            ajustar(mio, 90.0)
            assertNull(otra.costoSubloteDao().pendiente(suyo))
            assertEquals(1_000_000L, inventario(otra).observarSublote(suyo).first()!!.sublote.valorEnBodega)
            ventas(otra).registrarVenta(null, dia3, listOf(ItemVenta(suyo, 90.0, 12_000)))
            assertEquals(180_000L, resumen(otra).utilidad)   // 1.080.000 − 900.000: en esa cuenta no hubo merma
        } finally {
            otra.close()
        }
    }
}
