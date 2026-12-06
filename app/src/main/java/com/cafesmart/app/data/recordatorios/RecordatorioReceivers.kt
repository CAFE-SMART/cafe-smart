package com.cafesmart.app.data.recordatorios

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.session.FirebaseSessionGateway
import com.cafesmart.app.viewmodel.recordatorios.avisoEsDeLaSesion
import com.cafesmart.app.viewmodel.recordatorios.textoHumedadAviso
import com.cafesmart.app.viewmodel.recordatorios.uidDeCuenta
import com.cafesmart.app.viewmodel.recordatorios.textoSublote
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** uid con sesión en el teléfono (Firebase guarda la sesión aunque la app esté cerrada). Las pruebas lo cambian. */
@Volatile
internal var uidSesionDelTelefono: () -> String? = { runCatching { FirebaseSessionGateway.usuarioActual()?.uid }.getOrNull() }

/**
 * Lo llama la alarma, aunque la app esté cerrada. Lee la humedad que tenga el sublote en ese momento, en la base
 * de la cuenta dueña del recordatorio (no en la de la sesión: con la app cerrada esa sería la de "sin sesión").
 */
class RecordatorioHumedadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val partes = intent.data?.pathSegments ?: return
        if (partes.size != 2) return
        val cuenta = partes[0]
        val id = partes[1].toLongOrNull() ?: return
        val app = context.applicationContext
        // Con otra cuenta en el teléfono no se muestra: queda pendiente y sale cuando su cuenta vuelva a entrar.
        if (!avisoEsDeLaSesion(cuenta, uidSesionDelTelefono())) return
        val resultado = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                procesarRecordatorio(app, cuenta, id)
            } finally {
                resultado.finish()
            }
        }
    }
}

/** Lo que hace la alarma de [cuenta] para el sublote [id]. true si mostró el aviso. */
internal suspend fun procesarRecordatorio(app: Context, cuenta: String, id: Long): Boolean {
    val uid = uidDeCuenta(cuenta)
    val base = AppDatabase.obtener(app, uid)
    val sublote = base.subloteDao().buscarPorId(id)
    val lote = sublote?.let { base.loteDao().buscarPorId(it.loteId) }
    // Se consume después de leer: si apagaron el interruptor entretanto, no sale nada.
    // Con las notificaciones bloqueadas por el teléfono el pendiente se conserva (no se pierde en silencio).
    val mostrar = gestorRecordatorios(app, uid).consumir(id, NotificationManagerCompat.from(app).areNotificationsEnabled())
    // Un sublote que ya no existe o sin café no necesita revisión.
    if (!mostrar || sublote == null || sublote.pesoDisponibleKg <= 0.0005) return false
    val tipo = TipoCafe.entries.firstOrNull { it.name == lote?.tipoCafe }?.etiqueta
    val calidad = Calidad.entries.firstOrNull { it.name == lote?.calidad }?.etiqueta
    mostrarAvisoHumedad(app, cuenta, id, textoSublote(id, tipo, calidad), textoHumedadAviso(sublote.humedadPorcentaje))
    return true
}

/** Vuelve a poner las alarmas tras reiniciar, actualizar la app o cambiar el permiso de alarma exacta. */
class ReprogramarRecordatoriosReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val esperadas = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
        if (intent.action !in esperadas) return
        // Las alarmas de todas las cuentas: cada una con su propio interruptor de Ajustes.
        cuentasConRecordatorios(context).forEach { gestorRecordatorios(context, uidDeCuenta(it)).reprogramar() }
    }
}
