package com.cafesmart.app.viewmodel.recordatorios

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

// El pendiente solo se consume cuando el aviso de verdad se puede mostrar.
class RecordatorioPendienteTest {

    private val datos = mutableMapOf<Long, Long>()
    private val almacen = object : AlmacenRecordatorios {
        override fun todos() = datos.map { RecordatorioHumedad(it.key, it.value) }
        override fun guardar(recordatorio: RecordatorioHumedad) { datos[recordatorio.subloteId] = recordatorio.momento }
        override fun borrar(subloteId: Long) { datos.remove(subloteId) }
    }
    private val alarmas = object : AlarmasRecordatorio {
        override fun programar(recordatorio: RecordatorioHumedad) {}
        override fun cancelar(subloteId: Long) {}
        override fun quitarAvisos() {}
    }
    private var activas = true
    private val gestor = GestorRecordatorios(almacen, alarmas, { activas }, { 1_000L })

    @Test
    fun conElInterruptorApagadoConsumirConservaElPendiente() {
        gestor.programar(1, 2_000)
        activas = false
        assertFalse(gestor.consumir(1))
        assertNotNull(gestor.pendiente(1))
        activas = true
        assertEquals(2_000L, gestor.pendiente(1)?.momento)
        assertTrue(gestor.consumir(1))
        assertEquals(null, gestor.pendiente(1))
    }

    @Test
    fun conLasNotificacionesBloqueadasConsumirConservaElPendiente() {
        gestor.programar(1, 2_000)
        assertFalse(gestor.consumir(1, puedeMostrar = false))
        assertEquals(2_000L, gestor.pendiente(1)?.momento)
        // Cuando ya se pueden mostrar, sale una sola vez.
        assertTrue(gestor.consumir(1, puedeMostrar = true))
        assertFalse(gestor.consumir(1, puedeMostrar = true))
    }
}
