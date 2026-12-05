package com.cafesmart.app.viewmodel.recordatorios

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordatorioHumedadTest {

    private class Almacen : AlmacenRecordatorios {
        val datos = mutableMapOf<Long, Long>()
        override fun todos() = datos.map { RecordatorioHumedad(it.key, it.value) }
        override fun guardar(recordatorio: RecordatorioHumedad) {
            datos[recordatorio.subloteId] = recordatorio.momento
        }
        override fun borrar(subloteId: Long) {
            datos.remove(subloteId)
        }
    }

    private class Alarmas : AlarmasRecordatorio {
        val puestas = mutableMapOf<Long, Long>()
        var avisosQuitados = false
        override fun programar(recordatorio: RecordatorioHumedad) {
            puestas[recordatorio.subloteId] = recordatorio.momento
        }
        override fun cancelar(subloteId: Long) {
            puestas.remove(subloteId)
        }
        override fun quitarAvisos() {
            avisosQuitados = true
        }
    }

    private val almacen = Almacen()
    private val alarmas = Alarmas()
    private var activas = true
    private var ahora = 1_000L
    private val gestor = GestorRecordatorios(almacen, alarmas, { activas }, { ahora })

    @Test
    fun programaYReemplazaElDelMismoSublote() {
        assertTrue(gestor.programar(1, 2_000))
        assertTrue(gestor.programar(1, 3_000))
        assertEquals(mapOf(1L to 3_000L), alarmas.puestas)
        assertEquals(3_000L, gestor.pendiente(1)?.momento)
    }

    @Test
    fun noProgramaEnElPasadoNiEnElInstanteActual() {
        assertFalse(gestor.programar(1, 999))
        assertFalse(gestor.programar(1, 1_000))
        assertTrue(alarmas.puestas.isEmpty())
    }

    @Test
    fun apagadoNoPrograma() {
        activas = false
        assertFalse(gestor.programar(1, 2_000))
        assertNull(gestor.pendiente(1))
    }

    @Test
    fun apagarCancelaYQuitaLosAvisos() {
        gestor.programar(1, 2_000)
        gestor.programar(2, 3_000)
        activas = false
        gestor.alCambiarInterruptor(false)
        assertTrue(alarmas.puestas.isEmpty())
        assertTrue(alarmas.avisosQuitados)
    }

    @Test
    fun encenderRecuperaSoloLoQueNoHaVencido() {
        gestor.programar(1, 2_000)
        gestor.programar(2, 5_000)
        gestor.alCambiarInterruptor(false)
        ahora = 3_000
        gestor.alCambiarInterruptor(true)
        assertEquals(mapOf(2L to 5_000L), alarmas.puestas)
        assertNull(gestor.pendiente(1))
    }

    @Test
    fun trasReiniciarVuelveAPonerTambienLoVencido() {
        gestor.programar(1, 2_000)
        alarmas.puestas.clear()
        ahora = 3_000
        gestor.reprogramar()
        assertEquals(mapOf(1L to 2_000L), alarmas.puestas)
    }

    @Test
    fun cadaAvisoSeMuestraUnaSolaVez() {
        gestor.programar(1, 2_000)
        assertTrue(gestor.consumir(1))
        assertFalse(gestor.consumir(1))
    }

    @Test
    fun quitarEliminaElPendiente() {
        gestor.programar(1, 2_000)
        gestor.quitar(1)
        assertNull(gestor.pendiente(1))
        assertTrue(alarmas.puestas.isEmpty())
    }

    @Test
    fun elTextoUsaLaHumedadRealOAvisaQueNoHay() {
        assertEquals("Última humedad: 12,5 %", textoHumedadAviso(12.5))
        assertEquals("Última humedad: 12 %", textoHumedadAviso(12.0))
        assertEquals("Sin humedad registrada", textoHumedadAviso(null))
    }

    @Test
    fun elSubloteSeIdentificaConTipoYCalidad() {
        assertEquals("Sublote #2 · Verde, calidad regular", textoSublote(2, "Verde", "Regular"))
        assertEquals("Sublote #2", textoSublote(2, null, null))
    }

    private fun momento(dia: Int, hora: Int) = Calendar.getInstance().apply {
        clear()
        set(2026, Calendar.DECEMBER, dia, hora, 0)
    }.timeInMillis

    @Test
    fun losAtajosUsanLaHoraElegida() {
        assertEquals(momento(4, 8), momentoAtajo(momento(3, 16), 1, 8, 0))
        assertEquals(momento(10, 17), momentoAtajo(momento(3, 6), 7, 17, 0))
    }

    @Test
    fun reconoceHoyYManana() {
        assertEquals("Hoy", diaCercano(momento(3, 8), momento(3, 23)))
        assertEquals("Mañana", diaCercano(momento(3, 23), momento(4, 1)))
        assertNull(diaCercano(momento(3, 8), momento(5, 8)))
    }

    // ── Aislamiento por cuenta (tarjeta #98, corrección del PR #60) ──

    @Test fun cadaCuentaTieneSuClaveYUnaSinSesionNoSeConfunde() {
        assertEquals("uidA|12", claveRecordatorio(claveCuenta("uidA"), 12))
        assertEquals("sin_sesion", claveCuenta(null))
        assertEquals("sin_sesion", claveCuenta(" "))
        assertNull(uidDeCuenta(claveCuenta(null)))
        assertEquals("uidA", uidDeCuenta(claveCuenta("uidA")))
    }

    @Test fun laClaveSeLeeYUnaDeOtroFormatoSeIgnora() {
        assertEquals("uidA" to 12L, leerClave("uidA|12"))
        assertNull(leerClave("12"))          // versión anterior, sin cuenta
        assertNull(leerClave("|12"))
        assertNull(leerClave("uidA|doce"))
    }

    @Test fun elMismoNumeroDeSubloteEnDosCuentasSonRecordatoriosDistintos() {
        assertFalse(claveRecordatorio("uidA", 3) == claveRecordatorio("uidB", 3))
        assertFalse(etiquetaAviso("uidA") == etiquetaAviso("uidB"))
    }

    @Test fun elAvisoSoloSaleEnLaSesionDeSuCuenta() {
        assertTrue(avisoEsDeLaSesion("uidA", "uidA"))
        assertFalse(avisoEsDeLaSesion("uidA", "uidB"))
        assertFalse(avisoEsDeLaSesion("uidA", null))
    }

    @Test fun unAvisoQueNoSalioPorOtraCuentaSaleAlVolverSuCuenta() {
        // Quedó pendiente (no se consumió); al entrar la cuenta, reprogramar lo vuelve a poner y sale enseguida.
        val almacen = object : AlmacenRecordatorios {
            val datos = mutableMapOf(3L to 1_000L)
            override fun todos() = datos.map { RecordatorioHumedad(it.key, it.value) }
            override fun guardar(recordatorio: RecordatorioHumedad) { datos[recordatorio.subloteId] = recordatorio.momento }
            override fun borrar(subloteId: Long) { datos.remove(subloteId) }
        }
        val programados = mutableListOf<RecordatorioHumedad>()
        val alarmas = object : AlarmasRecordatorio {
            override fun programar(recordatorio: RecordatorioHumedad) { programados += recordatorio }
            override fun cancelar(subloteId: Long) {}
            override fun quitarAvisos() {}
        }
        GestorRecordatorios(almacen, alarmas, { true }, { 5_000L }).reprogramar()
        assertEquals(listOf(RecordatorioHumedad(3, 1_000L)), programados)
    }
}
