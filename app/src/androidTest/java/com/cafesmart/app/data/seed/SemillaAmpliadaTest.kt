package com.cafesmart.app.data.seed

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cafesmart.app.data.finanzas.PeriodoFinanciero
import com.cafesmart.app.data.gastos.RoomGastosRepository
import com.cafesmart.app.data.inventario.RoomAjusteSubloteRepository
import com.cafesmart.app.data.inventario.SolicitudAjuste
import com.cafesmart.app.data.inventario.RoomInventoryRepository
import com.cafesmart.app.data.inventario.RoomMovimientosSubloteRepository
import com.cafesmart.app.data.inventario.resumenMovimientos
import com.cafesmart.app.data.finanzas.ajustesDeGastos
import com.cafesmart.app.data.finanzas.mermasRegistradas
import com.cafesmart.app.data.finanzas.resumirPeriodo
import com.cafesmart.app.data.finanzas.ventasRegistradas
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.ProductorEntity
import com.cafesmart.app.data.local.TransaccionRoom
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.viewmodel.purchase.milisAFecha
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Datos de ejemplo ampliados (Amelia, orden 24) sobre Room real en memoria: ventas, gastos y secados coherentes,
// sin duplicar y sin tocar una base real. Casos SEED-03 a SEED-07, SEED-10 a SEED-15, SEED-17, SEED-19 y SEED-20.
@RunWith(AndroidJUnit4::class)
class SemillaAmpliadaTest {
    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private val hoy = Fecha(28, 11, 2026)

    @Before fun abrir() { db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build() }
    @After fun cerrar() { db.close() }

    private fun cargar() = runBlocking { sembrarDatosDeEjemplo(db); ampliarDatosDeEjemplo(db, hoy) }

    private fun inventario() =
        RoomInventoryRepository(db.loteDao(), db.subloteDao(), db.costoSubloteDao().observarPendientes())

    private suspend fun valorEnBodega(): Map<Long, Long> =
        inventario().observarLotes().first().flatMap { it.sublotes }.associate { it.id to it.valorEnBodega }

    private suspend fun tiposDeAjuste(): List<String> =
        db.subloteDao().listar().flatMap { db.ajusteSubloteDao().observarPorSublote(it.id).first() }.map { it.tipo }

    // Los ajustes que explican la semilla salen con su costo: la demostración conserva sus cifras en pesos.
    @Test fun losAjustesDeEjemploNoCambianElValorEnBodega() = runBlocking<Unit> {
        cargar()
        val antes = valorEnBodega()
        assertTrue(explicarKilosDeLaSemilla(db))
        assertEquals(antes, valorEnBodega())
        assertEquals(setOf("CORRECCION_CON_PAGO"), tiposDeAjuste().toSet())
        assertFalse(corregirAjustesDeLaSemilla(db))     // una demo nueva no tiene nada que corregir
    }

    @Test fun unaDemoQueLosGuardoComoPerdidaRecuperaSusCifras() = runBlocking<Unit> {
        cargar()
        val antes = valorEnBodega()
        explicarKilosDeLaSemilla(db)
        // Como los dejaba la versión anterior de la semilla.
        db.openHelper.writableDatabase.execSQL("UPDATE ajuste_sublote SET tipo = 'MERMA', kg_costo = 0")
        assertNotEquals(antes, valorEnBodega())
        // Una pérdida anotada a mano en la demostración, aunque use el mismo texto, no se toca.
        val propio = db.subloteDao().listar().first { it.pesoDisponibleKg > 10 }
        RoomAjusteSubloteRepository(db.ajusteSubloteDao(), db.subloteDao(), TransaccionRoom(db))
            .registrar(SolicitudAjuste(propio.id, propio.pesoDisponibleKg - 1, motivo = MOTIVO_AJUSTE_SEMILLA))

        assertTrue(corregirAjustesDeLaSemilla(db))

        assertEquals(antes, valorEnBodega())            // la pérdida propia reparte su costo: el valor no cambia
        assertEquals(1, tiposDeAjuste().count { it == "MERMA" })
        assertEquals("MERMA", db.ajusteSubloteDao().observarPorSublote(propio.id).first().first().tipo)
        assertFalse(corregirAjustesDeLaSemilla(db))     // repetir no cambia nada
    }

    // Movimientos del sublote (RF-G-26): en la demostración ningún sublote puede quedar con kg sin explicar.
    @Test fun conLosAjustesDeEjemploTodosLosSublotesCuadranEnMovimientos() = runBlocking<Unit> {
        cargar()
        val antes = db.subloteDao().listar()
        assertTrue(explicarKilosDeLaSemilla(db))
        assertEquals(antes, db.subloteDao().listar())   // el inventario no cambia
        val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val movimientos = RoomMovimientosSubloteRepository(
            inventario(), db.movimientosSubloteDao(),
            RoomAjusteSubloteRepository(db.ajusteSubloteDao(), db.subloteDao(), TransaccionRoom(db)),
            RoomGastosRepository(db.gastoDao(), alcance),
        )
        val noCuadran = antes.filter { s ->
            val t = movimientos.observar(s.id).first()!!
            !resumenMovimientos(t.sublote, t.movimientos).cuadra
        }.map { it.id }
        alcance.cancel()
        assertEquals(emptyList<Long>(), noCuadran)
        assertFalse(explicarKilosDeLaSemilla(db))       // repetir no duplica
    }

    @Test fun cargaVentasGastosYSecadosCoherentesYUnaSolaVez() = runBlocking {
        assertTrue(cargar())
        // SEED-04 a 06: ventas, gastos (con su reparto exacto) y secados.
        assertEquals(3, db.clienteDao().listar().size)
        assertEquals(7, db.ventaDao().listar().size)
        assertEquals(7, db.gastoDao().listarGastos().size)
        assertEquals(1, db.secadoDao().listarFinalizados().size)
        assertEquals(1, db.secadoDao().listarEnCurso().size)
        val repartos = db.gastoDao().todosLosRepartos().groupBy { it.gastoId }
        db.gastoDao().listarGastos().filter { it.aplicaA == "SUBLOTES" }.forEach { g ->
            assertEquals(g.monto, repartos.getValue(g.id).sumOf { it.montoAsignado })
        }
        // Secado: lo seco no supera lo enviado y es mayor que 0.
        val fin = db.secadoDao().listarFinalizados().single()
        val secos = db.secadoDao().resultantesDe(fin.secado.id).sumOf { it.pesoInicialKg }
        assertTrue(secos > 0 && secos <= fin.envios.sumOf { it.pesoEnviadoKg })
        // SEED-07: inventario sin kg negativos e integridad de llaves.
        assertTrue(db.subloteDao().listar().all { it.pesoDisponibleKg >= 0.0 && it.pesoDisponibleKg <= it.pesoInicialKg + 1e-9 })
        db.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
        // SEED-03 / SEED-17: volver a cargar no duplica nada.
        assertFalse(ampliarDatosDeEjemplo(db, hoy))
        assertFalse(sembrarDatosDeEjemplo(db))
        assertEquals(7, db.ventaDao().listar().size)
        assertEquals(7, db.gastoDao().listarGastos().size)
    }

    @Test fun lasFechasPermitenHoySemanaYMesesAnterioresYLosCalculosCuadran() = runBlocking {
        cargar()
        val sublotes = db.subloteDao().listar()
        val v = ventasRegistradas(
            db.ventaDao().listar(), db.ventaDao().listarDetalles(), sublotes, db.loteDao().listar(), db.clienteDao().listar(),
            db.gastoDao().todosLosRepartos(), db.secadoDao().listarFinalizados(), db.gastoDao().listarGastos(),
        )
        val fechas = db.ventaDao().listar().map { milisAFecha(it.fecha) }.toSet()
        assertTrue(hoy in fechas)                                       // SEED-11
        assertTrue(fechas.any { it.mes != hoy.mes })                    // SEED-15: meses anteriores
        val hoyR = resumirPeriodo(PeriodoFinanciero.HOY, hoy, v, gastos = emptyList(),
            mermas = mermasRegistradas(db.secadoDao().listarFinalizados(), sublotes),
            ajustes = ajustesDeGastos(db.ventaDao().listarDetalles(), sublotes, db.gastoDao().todosLosRepartos(), db.secadoDao().listarFinalizados(), db.gastoDao().listarGastos()))
        val semana = resumirPeriodo(PeriodoFinanciero.SEMANA, hoy, v)
        assertEquals(2, hoyR.ventas)                                    // dos ventas hoy (una de dos sublotes)
        assertTrue(semana.ingresos > hoyR.ingresos)                     // SEED-12: la semana trae más
        assertEquals(hoyR.ingresos - hoyR.costoVenta, hoyR.utilidad)    // SEED-10/19: el detalle reproduce la utilidad
        // Utilidades positivas, cero y negativas entre las ventas de ejemplo.
        val utilidades = v.map { (it.kgVendidos * it.precioVentaKg - it.kgVendidos * it.precioCompraKg - it.gastos) }
        assertTrue(utilidades.any { it > 0 }); assertTrue(utilidades.any { it < 0 })
        assertTrue(utilidades.any { kotlin.math.abs(it) < 0.5 })
        // SEED-19: la merma del secado de ejemplo (200 kg → 160 kg) es de 40 kg.
        assertEquals(40.0, mermasRegistradas(db.secadoDao().listarFinalizados(), sublotes).sumOf { it.kg }, 0.001)
        // SEED-13: varias categorías de gasto.
        assertTrue(db.gastoDao().listarGastos().map { it.tipo }.toSet().size >= 4)
    }

    @Test fun unaBaseConRegistrosRealesNoSeToca() = runBlocking {
        // SEED-20: sin la semilla de compras de ejemplo (por ejemplo, una base real), la ampliación no hace nada.
        db.productorDao().insertar(ProductorEntity(nombre = "Productor real", documento = "71234567", tipoDocumento = "CC"))
        assertFalse(ampliarDatosDeEjemplo(db, hoy))
        assertEquals(1, db.productorDao().listar().size)
        assertTrue(db.ventaDao().listar().isEmpty())
        assertTrue(db.gastoDao().listarGastos().isEmpty())
    }

    // Versión 3: datos de calidad (humedad) en dos sublotes secos, dentro del rango 8–15 %, una sola vez.
    @Test fun completaLaHumedadDeDosSublotesSecosUnaSolaVez() = runBlocking {
        cargar()
        assertTrue(completarDatosDeCalidad(db))
        val conHumedad = db.subloteDao().listar().filter { it.humedadPorcentaje != null }
        assertEquals(2, conHumedad.size)
        assertTrue(conHumedad.all { it.humedadPorcentaje!! in 8.0..15.0 && it.pesoDisponibleKg > 0.0 })
        // Uno viene de un secado y conserva el factor del secado (dentro de 70–140); el otro es comprado.
        val delSecado = conHumedad.single { it.secadoId != null }
        assertTrue(delSecado.factorRendimiento!! in 70..140)
        assertTrue(conHumedad.any { it.compraId != null })
        db.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
        // Idempotente: no agrega ni cambia nada la segunda vez.
        assertFalse(completarDatosDeCalidad(db))
        assertEquals(2, db.subloteDao().listar().count { it.humedadPorcentaje != null })
    }

    @Test fun losDatosDeCalidadNoTocanUnaBaseReal() = runBlocking {
        db.productorDao().insertar(ProductorEntity(nombre = "Productor real", documento = "71234567", tipoDocumento = "CC"))
        assertFalse(completarDatosDeCalidad(db))
    }
}
