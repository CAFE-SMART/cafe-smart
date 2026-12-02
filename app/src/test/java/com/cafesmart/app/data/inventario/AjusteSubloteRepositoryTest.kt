package com.cafesmart.app.data.inventario

import com.cafesmart.app.data.local.AjusteSubloteDao
import com.cafesmart.app.data.local.AjusteSubloteEntity
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.local.Transaccion
import com.cafesmart.app.data.purchase.SubloteDaoFalso
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// El ajuste baja el peso disponible, guarda humedad y factor, y deja el registro; si la regla falla no cambia nada.
class AjusteSubloteRepositoryTest {

    private class AjusteDaoFalso : AjusteSubloteDao {
        val filas = MutableStateFlow(listOf<AjusteSubloteEntity>())
        override suspend fun insertar(ajuste: AjusteSubloteEntity): Long {
            val id = filas.value.size + 1L
            filas.value = filas.value + ajuste.copy(id = id)
            return id
        }
        override fun observarPorSublote(subloteId: Long): Flow<List<AjusteSubloteEntity>> =
            filas.map { l -> l.filter { it.subloteId == subloteId }.sortedByDescending { it.fecha } }
    }

    private val sublotes = SubloteDaoFalso()
    private val ajustes = AjusteDaoFalso()
    private val transaccion = object : Transaccion {
        override suspend fun <T> ejecutar(bloque: suspend () -> T): T = bloque()
    }
    private val repositorio = RoomAjusteSubloteRepository(ajustes, sublotes, transaccion, ahoraMillis = { 1_000L })

    private suspend fun sublote120(): Long = sublotes.insertar(
        SubloteEntity(loteId = 1, compraId = 1, pesoInicialKg = 120.0, pesoDisponibleKg = 120.0, costoKg = 14_000, fechaIngreso = 0L),
    )
    private fun fila(id: Long) = sublotes.filas.first { it.id == id }

    @Test fun ajusteValido_bajaElPesoYGuardaElRegistro() = runTest {
        val id = sublote120()
        repositorio.registrar(SolicitudAjuste(id, 115.0, humedadPorcentaje = 12.0, factorRendimiento = 95, motivo = "  secado "))
        assertEquals(115.0, fila(id).pesoDisponibleKg, 1e-9)
        assertEquals(12.0, fila(id).humedadPorcentaje!!, 1e-9)
        assertEquals(95, fila(id).factorRendimiento)
        val registro = ajustes.filas.value.single()
        assertEquals(120.0, registro.pesoAnteriorKg, 1e-9)
        assertEquals(115.0, registro.pesoNuevoKg, 1e-9)
        assertEquals("secado", registro.motivo)
        assertEquals(1_000L, registro.fecha)
    }

    @Test fun pesoMayorQueElDisponible_falla_yNoCambiaNada() = runTest {
        val id = sublote120()
        val error = runCatching { repositorio.registrar(SolicitudAjuste(id, 120.5, humedadPorcentaje = 12.0)) }.exceptionOrNull()
        assertTrue(error is PesoAjusteInvalidoException)
        assertEquals(120.0, fila(id).pesoDisponibleKg, 1e-9)
        assertNull(fila(id).humedadPorcentaje)
        assertTrue(ajustes.filas.value.isEmpty())
    }

    @Test fun pesoCero_falla() = runTest {
        val id = sublote120()
        val error = runCatching { repositorio.registrar(SolicitudAjuste(id, 0.0)) }.exceptionOrNull()
        assertTrue(error is PesoAjusteInvalidoException)
        assertTrue(ajustes.filas.value.isEmpty())
    }

    @Test fun humedadFueraDeRango_falla_yNoCambiaNada() = runTest {
        val id = sublote120()
        for (humedad in listOf(7.9, 15.1)) {
            val error = runCatching { repositorio.registrar(SolicitudAjuste(id, 115.0, humedadPorcentaje = humedad)) }.exceptionOrNull()
            assertTrue(error is IllegalArgumentException)
        }
        assertEquals(120.0, fila(id).pesoDisponibleKg, 1e-9)
        assertTrue(ajustes.filas.value.isEmpty())
    }

    @Test fun soloHumedad_conElMismoPeso_registraLaMedicionConMermaCero() = runTest {
        val id = sublote120()
        repositorio.registrar(SolicitudAjuste(id, 120.0, humedadPorcentaje = 11.5))
        assertEquals(120.0, fila(id).pesoDisponibleKg, 1e-9)
        assertEquals(11.5, fila(id).humedadPorcentaje!!, 1e-9)
        assertEquals(1, ajustes.filas.value.size)
    }

    @Test fun sinHumedadNiFactor_conservaLosQueHabia() = runTest {
        val id = sublote120()
        repositorio.registrar(SolicitudAjuste(id, 118.0, humedadPorcentaje = 10.0, factorRendimiento = 90))
        repositorio.registrar(SolicitudAjuste(id, 117.0))
        assertEquals(10.0, fila(id).humedadPorcentaje!!, 1e-9)
        assertEquals(90, fila(id).factorRendimiento)
        assertEquals(117.0, fila(id).pesoDisponibleKg, 1e-9)
    }

    @Test fun subloteInexistente_falla() = runTest {
        val error = runCatching { repositorio.registrar(SolicitudAjuste(99, 5.0)) }.exceptionOrNull()
        assertTrue(error is SubloteInexistenteException)
    }

    @Test fun observarAjustes_devuelveElMasRecientePrimero() = runTest {
        val id = sublote120()
        val rep2 = RoomAjusteSubloteRepository(ajustes, sublotes, transaccion, ahoraMillis = { 2_000L })
        repositorio.registrar(SolicitudAjuste(id, 118.0))
        rep2.registrar(SolicitudAjuste(id, 116.0))
        assertEquals(listOf(116.0, 118.0), repositorio.observarAjustes(id).first().map { it.pesoNuevoKg })
    }
}
