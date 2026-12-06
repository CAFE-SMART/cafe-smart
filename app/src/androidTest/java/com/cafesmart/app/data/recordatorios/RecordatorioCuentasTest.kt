package com.cafesmart.app.data.recordatorios

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.CompraEntity
import com.cafesmart.app.data.local.CuentaLocal
import com.cafesmart.app.data.local.LoteEntity
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.session.PreferenciaNotificacionesLocal
import com.cafesmart.app.viewmodel.recordatorios.claveCuenta
import com.cafesmart.app.viewmodel.recordatorios.etiquetaAviso
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Recordatorio de humedad por cuenta (tarjeta #98, corrección del PR #60), con Room, AlarmManager y avisos reales.
// Cuentas SINTÉTICAS (uid inventados): sus bases, recordatorios y avisos se borran al terminar.
@RunWith(AndroidJUnit4::class)
class RecordatorioCuentasTest {
    private val contexto = ApplicationProvider.getApplicationContext<Context>()
    private val a = "uid-recordatorio-a-${System.nanoTime()}"
    private val b = "uid-recordatorio-b-${System.nanoTime()}"
    private val sesionAnterior = uidSesionDelTelefono
    private val manana = System.currentTimeMillis() + 86_400_000L
    private val avisos get() = contexto.getSystemService(NotificationManager::class.java)

    @Before fun antes() {
        // Permiso de avisos para el paquete que se prueba (variante de QA), como lo daría la persona.
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(contexto.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        // El sublote #1 existe en las dos cuentas, con datos distintos: el número solo no identifica nada.
        runBlocking {
            sublote(a, "VERDE", "BUENA", disponible = 100.0)
            sublote(b, "SECO", "MALA", disponible = 50.0)
        }
        listOf(a, b).forEach { PreferenciaNotificacionesLocal(contexto, it).guardar(true) }
    }

    @After fun limpiar() {
        uidSesionDelTelefono = sesionAnterior
        listOf(a, b).forEach { uid ->
            listOf(1L, 99L).forEach { gestorRecordatorios(contexto, uid).quitar(it) }   // no deja alarmas sueltas
            avisos.activeNotifications.filter { it.tag == etiquetaAviso(claveCuenta(uid)) }.forEach { avisos.cancel(it.tag, it.id) }
            contexto.getSharedPreferences("ajustes", Context.MODE_PRIVATE).edit().remove("notificaciones_activas:$uid").commit()
            // quitar() borra con apply(), que es asíncrono: al terminar la corrida el proceso se cierra y el borrado
            // podía perderse (quedaba "uid-recordatorio-b-…|1" en el teléfono). commit() lo escribe antes de seguir.
            val recordatorios = contexto.getSharedPreferences("recordatorios_humedad", Context.MODE_PRIVATE)
            recordatorios.edit().apply { recordatorios.all.keys.filter { it.startsWith("$uid|") }.forEach(::remove) }.commit()
            runCatching { AppDatabase.obtener(contexto, uid).close() }
            contexto.deleteDatabase(CuentaLocal.nombreDeBase(uid))
        }
    }

    private suspend fun sublote(uid: String, tipo: String, calidad: String, disponible: Double): Long {
        val base = AppDatabase.obtener(contexto, uid)
        val lote = base.loteDao().insertar(LoteEntity(tipoCafe = tipo, calidad = calidad))
        val compra = base.compraDao().insertar(CompraEntity(fecha = 0L, totalPagado = 1_000_000))
        return base.subloteDao().insertar(
            SubloteEntity(loteId = lote, compraId = compra, pesoInicialKg = 100.0, pesoDisponibleKg = disponible, costoKg = 10_000, fechaIngreso = 0L),
        )
    }

    private fun alarmaDe(uid: String): PendingIntent? = PendingIntent.getBroadcast(
        contexto, 0,
        Intent(contexto, RecordatorioHumedadReceiver::class.java).setData(uriRecordatorio(claveCuenta(uid), 1)),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun avisoDe(uid: String) = avisos.activeNotifications.firstOrNull { it.tag == etiquetaAviso(claveCuenta(uid)) && it.id == 1 }

    // Publicar o quitar un aviso es asíncrono en el sistema: se espera hasta 5 s.
    private fun esperar(condicion: () -> Boolean): Boolean {
        val limite = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < limite) { if (condicion()) return true; Thread.sleep(100) }
        return condicion()
    }
    private fun hayAviso(uid: String) = esperar { avisoDe(uid) != null }
    private fun sinAviso(uid: String) = esperar { avisoDe(uid) == null }

    // Lo que pasa al reiniciar el teléfono: el recordatorio sigue guardado, pero Android borró la alarma.
    private fun perderAlarmaComoAlReiniciar(uid: String) {
        val alarma = requireNotNull(alarmaDe(uid))
        contexto.getSystemService(AlarmManager::class.java).cancel(alarma)
        alarma.cancel()
        assertNull(alarmaDe(uid))
        assertNotNull(gestorRecordatorios(contexto, uid).pendiente(1))
    }

    // El receptor de reinicio y actualización repone las alarmas de todas las cuentas. Se llama directo porque
    // BOOT_COMPLETED es un aviso protegido: que el sistema lo entregue depende del teléfono (autoarranque, batería).
    @Test fun alReiniciarElReceptorReponeLasAlarmasDeCadaCuenta() {
        assertTrue(gestorRecordatorios(contexto, a).programar(1, manana))
        assertTrue(gestorRecordatorios(contexto, b).programar(1, manana))
        perderAlarmaComoAlReiniciar(a)
        perderAlarmaComoAlReiniciar(b)

        ReprogramarRecordatoriosReceiver().onReceive(contexto, Intent(Intent.ACTION_BOOT_COMPLETED))

        assertNotNull(alarmaDe(a))
        assertNotNull(alarmaDe(b))
    }

    @Test fun alActualizarLaAppTambienSeReponenYOtroAvisoNoHaceNada() {
        assertTrue(gestorRecordatorios(contexto, a).programar(1, manana))
        perderAlarmaComoAlReiniciar(a)

        ReprogramarRecordatoriosReceiver().onReceive(contexto, Intent(Intent.ACTION_TIME_CHANGED))
        assertNull(alarmaDe(a))

        ReprogramarRecordatoriosReceiver().onReceive(contexto, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
        assertNotNull(alarmaDe(a))
    }

    @Test fun conLosAvisosApagadosNoSeReponeLaAlarma() {
        assertTrue(gestorRecordatorios(contexto, a).programar(1, manana))
        perderAlarmaComoAlReiniciar(a)
        PreferenciaNotificacionesLocal(contexto, a).guardar(false)

        ReprogramarRecordatoriosReceiver().onReceive(contexto, Intent(Intent.ACTION_BOOT_COMPLETED))

        assertNull(alarmaDe(a))
        // El recordatorio se conserva: si vuelve a encender los avisos, se repone.
        assertNotNull(gestorRecordatorios(contexto, a).pendiente(1))
    }

    @Test fun cadaCuentaGuardaYProgramaSuPropioRecordatorio() {
        assertTrue(gestorRecordatorios(contexto, a).programar(1, manana))
        assertNull(gestorRecordatorios(contexto, b).pendiente(1))
        assertNotNull(alarmaDe(a))
        assertNull(alarmaDe(b))
        assertTrue(cuentasConRecordatorios(contexto).contains(claveCuenta(a)))
        // Quitarlo en A cancela su alarma.
        gestorRecordatorios(contexto, a).quitar(1)
        assertNull(alarmaDe(a))
    }

    @Test fun elAvisoLeeLaBaseDeSuCuentaYNoLaDeLaSesion() = runBlocking {
        uidSesionDelTelefono = { b }
        gestorRecordatorios(contexto, b).programar(1, manana)
        assertTrue(procesarRecordatorio(contexto, claveCuenta(b), 1))
        assertTrue(hayAviso(b))
        val texto = avisoDe(b)!!.notification.extras.getCharSequence("android.text").toString()
        assertEquals("Sublote #1 · Seco, calidad mala", texto)
        // Se consumió: ya no está pendiente.
        assertNull(gestorRecordatorios(contexto, b).pendiente(1))
    }

    @Test fun conOtraCuentaEnElTelefonoNoSaleYQuedaPendiente() {
        uidSesionDelTelefono = { a }
        gestorRecordatorios(contexto, b).programar(1, manana)
        RecordatorioHumedadReceiver().onReceive(contexto, Intent().setData(uriRecordatorio(claveCuenta(b), 1)))
        Thread.sleep(1_000)
        assertNull(avisoDe(b))
        assertNotNull(gestorRecordatorios(contexto, b).pendiente(1))
    }

    @Test fun apagarElInterruptorQuitaSoloLosAvisosDeEsaCuenta() = runBlocking {
        gestorRecordatorios(contexto, a).programar(1, manana)
        gestorRecordatorios(contexto, b).programar(1, manana)
        procesarRecordatorio(contexto, claveCuenta(a), 1)
        procesarRecordatorio(contexto, claveCuenta(b), 1)
        assertTrue(hayAviso(a))
        assertTrue(hayAviso(b))
        gestorRecordatorios(contexto, a).alCambiarInterruptor(false)
        assertTrue(sinAviso(a))
        assertNotNull(avisoDe(b))
    }

    @Test fun unSubloteSinCafeOBorradoNoAvisa() = runBlocking {
        assertEquals(1, AppDatabase.obtener(contexto, a).subloteDao().descontar(1, 100.0))   // agotado
        gestorRecordatorios(contexto, a).programar(1, manana)
        assertFalse(procesarRecordatorio(contexto, claveCuenta(a), 1))
        Thread.sleep(500)
        assertNull(avisoDe(a))
        // Un sublote que no existe en la cuenta tampoco.
        gestorRecordatorios(contexto, a).programar(99, manana)
        assertFalse(procesarRecordatorio(contexto, claveCuenta(a), 99))
        assertNull(gestorRecordatorios(contexto, a).pendiente(99))
    }

    @Test fun conElInterruptorApagadoNoSeProgramaNiSale() = runBlocking {
        gestorRecordatorios(contexto, a).programar(1, manana)
        PreferenciaNotificacionesLocal(contexto, a).guardar(false)
        assertFalse(gestorRecordatorios(contexto, a).programar(1, manana + 1))
        assertFalse(procesarRecordatorio(contexto, claveCuenta(a), 1))
        Thread.sleep(500)
        assertNull(avisoDe(a))
    }

    @Test fun alSonarLaAlarmaQuienEscuchaSeEnteraYYaNoHayPendiente() = runBlocking {
        // La tarjeta del detalle escucha así: con la pantalla abierta pasa sola a "Sin recordatorio".
        uidSesionDelTelefono = { a }
        gestorRecordatorios(contexto, a).programar(1, manana)
        val cambios = java.util.concurrent.atomic.AtomicInteger()
        val dejar = escucharRecordatorios(contexto) { cambios.incrementAndGet() }
        try {
            assertTrue(procesarRecordatorio(contexto, claveCuenta(a), 1))
            assertTrue(esperar { cambios.get() > 0 })
            assertNull(gestorRecordatorios(contexto, a).pendiente(1))
        } finally {
            dejar()
        }
        // Después de dejar de escuchar ya no llegan avisos.
        val antes = cambios.get()
        gestorRecordatorios(contexto, a).programar(1, manana)
        Thread.sleep(500)
        assertEquals(antes, cambios.get())
    }

    @Test fun laAlarmaUsaElAlarmManagerConLaCuentaEnLaDireccion() {
        gestorRecordatorios(contexto, a).programar(1, manana)
        val alarmas = contexto.getSystemService(AlarmManager::class.java)
        assertNotNull(alarmas)
        assertEquals("cafesmart://humedad/${claveCuenta(a)}/1", uriRecordatorio(claveCuenta(a), 1).toString())
    }
}
