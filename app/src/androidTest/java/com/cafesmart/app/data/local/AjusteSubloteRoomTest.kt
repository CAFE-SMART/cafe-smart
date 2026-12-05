package com.cafesmart.app.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cafesmart.app.data.inventario.PesoAjusteInvalidoException
import com.cafesmart.app.data.inventario.RoomAjusteSubloteRepository
import com.cafesmart.app.data.inventario.SolicitudAjuste
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Ajuste de peso y humedad con Room real en memoria: baja el peso disponible (el inicial no cambia), guarda la
// medición y el registro del ajuste en una sola transacción; un ajuste inválido no deja nada a medias.
@RunWith(AndroidJUnit4::class)
class AjusteSubloteRoomTest {
    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase

    @Before fun abrir() { db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build() }
    @After fun cerrar() { db.close() }

    private fun repositorio() = RoomAjusteSubloteRepository(db.ajusteSubloteDao(), db.subloteDao(), TransaccionRoom(db))

    private suspend fun sublote(): Long {
        val loteId = db.loteDao().insertar(LoteEntity(tipoCafe = "VERDE", calidad = "BUENA"))
        val compraId = db.compraDao().insertar(CompraEntity(fecha = 1_700_000_000_000, totalPagado = 1_000_000))
        return db.subloteDao().insertar(
            SubloteEntity(loteId = loteId, compraId = compraId, pesoInicialKg = 100.0, pesoDisponibleKg = 100.0, costoKg = 10_000, fechaIngreso = 1_700_000_000_000),
        )
    }

    @Test fun registrarBajaElDisponibleYGuardaLaMedicion() = runBlocking<Unit> {
        val id = sublote()
        repositorio().registrar(SolicitudAjuste(id, 90.5, humedadPorcentaje = 11.5, factorRendimiento = 92, motivo = "  Pesaje  "))

        val s = db.subloteDao().buscarPorId(id)!!
        assertEquals(90.5, s.pesoDisponibleKg, 0.0)
        assertEquals(100.0, s.pesoInicialKg, 0.0)
        assertEquals(11.5, s.humedadPorcentaje!!, 0.0)
        assertEquals(92, s.factorRendimiento)
        val ajuste = repositorio().observarAjustes(id).first().single()
        assertEquals(100.0, ajuste.pesoAnteriorKg, 0.0)
        assertEquals(90.5, ajuste.pesoNuevoKg, 0.0)
        assertEquals("Pesaje", ajuste.motivo)
    }

    @Test fun unPesoMayorAlDisponibleNoCambiaNada() = runBlocking<Unit> {
        val id = sublote()
        val fallo = runCatching { repositorio().registrar(SolicitudAjuste(id, 120.0, humedadPorcentaje = 11.0)) }

        assertTrue(fallo.exceptionOrNull() is PesoAjusteInvalidoException)
        val s = db.subloteDao().buscarPorId(id)!!
        assertEquals(100.0, s.pesoDisponibleKg, 0.0)
        assertNull(s.humedadPorcentaje)
        assertTrue(repositorio().observarAjustes(id).first().isEmpty())
    }
}
