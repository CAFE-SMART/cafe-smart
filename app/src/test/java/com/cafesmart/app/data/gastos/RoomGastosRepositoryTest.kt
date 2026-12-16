package com.cafesmart.app.data.gastos

import com.cafesmart.app.data.local.GastoDao
import com.cafesmart.app.data.local.GastoDelSubloteFila
import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.GastoSubloteEntity
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.model.AplicaGasto
import com.cafesmart.app.data.model.EstadoPago
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Gasto
import com.cafesmart.app.data.model.GastoSublote
import com.cafesmart.app.data.model.TipoGasto
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

// RoomGastosRepository con un GastoDao falso en memoria: validaciones antes de guardar, el reparto amarrado al id
// definitivo, la lista observable y las lecturas que usan el Resumen y el Historial. Las consultas SQL reales
// se prueban en androidTest (GastosRoomTest).
class RoomGastosRepositoryTest {

    private class GastoDaoFalso : GastoDao() {
        val gastos = MutableStateFlow<List<GastoEntity>>(emptyList())
        val repartos = MutableStateFlow<List<GastoSubloteEntity>>(emptyList())
        val sublotes = MutableStateFlow<List<SubloteEntity>>(emptyList())
        private var siguienteId = 1L

        override suspend fun insertar(gasto: GastoEntity): Long {
            val id = siguienteId++
            gastos.value = gastos.value + gasto.copy(id = id)
            return id
        }
        override suspend fun insertarReparto(filas: List<GastoSubloteEntity>) {
            filas.forEach { f -> check(sublotes.value.any { it.id == f.subloteId }) { "FOREIGN KEY sublote ${f.subloteId}" } }
            repartos.value = repartos.value + filas
        }
        private fun ordenados(l: List<GastoEntity>) = l.sortedWith(compareByDescending<GastoEntity> { it.fecha }.thenByDescending { it.id })
        override fun observarGastos(): Flow<List<GastoEntity>> = gastos.map { ordenados(it) }
        override suspend fun listarGastos() = ordenados(gastos.value)
        override suspend fun todosLosRepartos() = repartos.value
        override suspend fun repartoDe(gastoId: Long) = repartos.value.filter { it.gastoId == gastoId }.sortedBy { it.subloteId }
        override fun observarDelSublote(subloteId: Long): Flow<List<GastoDelSubloteFila>> = repartos.map { rs ->
            rs.filter { it.subloteId == subloteId }.map { r -> GastoDelSubloteFila(gastos.value.first { it.id == r.gastoId }, r.subloteId, r.montoAsignado) }
        }
        override fun observarSublotesConExistencia(minimoKg: Double): Flow<List<SubloteEntity>> =
            sublotes.map { l -> l.filter { it.pesoDisponibleKg > minimoKg }.sortedBy { it.id } }
        override suspend fun buscarSublote(id: Long) = sublotes.value.firstOrNull { it.id == id }
    }

    private val fecha = Fecha(dia = 5, mes = 12, anio = 2026)
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val dao = GastoDaoFalso()
    private val repositorio = RoomGastosRepository(dao, alcance)

    @After fun cerrar() = alcance.cancel()

    private fun sublote(id: Long, kg: Double) =
        SubloteEntity(id = id, loteId = 1, pesoInicialKg = 100.0, pesoDisponibleKg = kg, costoKg = 8_000, fechaIngreso = fechaAMilis(fecha))

    private fun gasto(monto: Long, aplica: AplicaGasto = AplicaGasto.GENERAL, secadoId: Long? = null, concepto: String = "Transporte demo") =
        Gasto(id = 0, concepto = concepto, tipo = TipoGasto.TRANSPORTE, monto = monto, fecha = fecha,
            estadoPago = EstadoPago.PAGADO, aplicaA = aplica, secadoId = secadoId)

    @Test fun unGastoGeneralSeGuardaSinRepartoYApareceEnLaLista() = runBlocking {
        repositorio.guardar(gasto(50_000), emptyList())
        val lista = withTimeout(2_000) { repositorio.gastos.first { it.isNotEmpty() } }
        assertEquals(50_000L, lista.single().monto)
        assertEquals(fecha, lista.single().fecha)
        assertTrue(dao.repartos.value.isEmpty())
    }

    @Test fun elRepartoSeAmarraAlIdQueAsignaLaBase() = runBlocking {
        dao.sublotes.value = listOf(sublote(7, 40.0), sublote(8, 60.0))
        dao.insertar(GastoEntity(concepto = "Previo", tipo = "OTROS", monto = 1, fecha = 0, estadoPago = "PAGADO", aplicaA = "GENERAL"))
        repositorio.guardar(gasto(100_000, AplicaGasto.SUBLOTES), listOf(GastoSublote(0, 7, 40_000), GastoSublote(0, 8, 60_000)))

        assertEquals(listOf(2L, 2L), dao.repartos.value.map { it.gastoId })
        assertEquals(listOf(40_000L, 60_000L), dao.repartoDe(2).map { it.montoAsignado })
    }

    @Test fun unRepartoQueNoSumaElMontoNoGuardaNada() = runBlocking {
        dao.sublotes.value = listOf(sublote(7, 40.0))
        try {
            repositorio.guardar(gasto(100_000, AplicaGasto.SUBLOTES), listOf(GastoSublote(0, 7, 90_000)))
            fail("el reparto no suma el monto")
        } catch (e: IllegalArgumentException) {
            assertEquals("El reparto no cumple las reglas del gasto.", e.message)
        }
        assertTrue(dao.gastos.value.isEmpty())
    }

    @Test fun unGastoGeneralConRepartoSeRechaza() = runBlocking {
        try {
            repositorio.guardar(gasto(10_000), listOf(GastoSublote(0, 7, 10_000)))
            fail("un gasto general no lleva reparto")
        } catch (e: IllegalArgumentException) { /* esperado */ }
        assertTrue(dao.gastos.value.isEmpty())
    }

    @Test fun unSubloteRepetidoEnElRepartoSeRechaza() = runBlocking {
        dao.sublotes.value = listOf(sublote(7, 40.0))
        try {
            repositorio.guardar(gasto(20_000, AplicaGasto.SUBLOTES), listOf(GastoSublote(0, 7, 10_000), GastoSublote(0, 7, 10_000)))
            fail("sublote repetido")
        } catch (e: IllegalArgumentException) {
            assertEquals("Un sublote no puede repetirse en el reparto.", e.message)
        }
        assertTrue(dao.gastos.value.isEmpty())
    }

    @Test fun losGastosDeUnSubloteTraenSoloSuParte() = runBlocking {
        dao.sublotes.value = listOf(sublote(7, 40.0), sublote(8, 60.0))
        repositorio.guardar(gasto(100_000, AplicaGasto.SUBLOTES), listOf(GastoSublote(0, 7, 40_000), GastoSublote(0, 8, 60_000)))

        val delSiete = repositorio.observarGastosSublote(7).first()
        assertEquals(1, delSiete.size)
        assertEquals(40_000L, delSiete.single().montoAsignado)
        assertEquals(100_000L, delSiete.single().gasto.monto)
        // Se guarda el día de la operación más la hora en que se registró: sigue siendo el mismo día.
        val instante = delSiete.single().instanteMillis!!
        assertTrue(instante >= fechaAMilis(fecha) && instante < fechaAMilis(fecha) + 86_400_000L)
        assertTrue(repositorio.observarGastosSublote(99).first().isEmpty())
    }

    @Test fun soloSeOfrecenSublotesConCafeYSeBuscaAunqueEsteAgotado() = runBlocking {
        dao.sublotes.value = listOf(sublote(1, 0.0), sublote(2, 0.0004), sublote(3, 0.001), sublote(4, 25.0))
        assertEquals(listOf(3L, 4L), repositorio.observarSublotesDisponibles().first().map { it.id })
        assertEquals(1L, repositorio.buscarSublote(1)!!.id)
        assertNull(repositorio.buscarSublote(42))
    }

    @Test fun gastosRegistradosIncluyeCadaGastoConSusSublotes() = runBlocking {
        dao.sublotes.value = listOf(sublote(7, 40.0), sublote(8, 60.0))
        repositorio.guardar(gasto(30_000, concepto = "General demo"), emptyList())
        repositorio.guardar(gasto(100_000, AplicaGasto.SUBLOTES, concepto = "Sublotes demo"),
            listOf(GastoSublote(0, 7, 40_000), GastoSublote(0, 8, 60_000)))
        repositorio.guardar(gasto(15_000, AplicaGasto.SECADO, secadoId = 3, concepto = "Secado demo"), emptyList())

        val registrados = repositorio.gastosRegistrados()
        assertEquals(3, registrados.size)
        assertEquals(145_000L, registrados.sumOf { it.montoPesos })
        assertEquals(listOf(true, false, false), listOf("General demo", "Sublotes demo", "Secado demo").map { c -> registrados.first { it.concepto == c }.general })
    }
}
