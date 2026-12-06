package com.cafesmart.app.data.recordatorios

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.cafesmart.app.MainActivity
import com.cafesmart.app.R
import com.cafesmart.app.data.session.PreferenciaNotificacionesLocal
import com.cafesmart.app.viewmodel.recordatorios.AlarmasRecordatorio
import com.cafesmart.app.viewmodel.recordatorios.AlmacenRecordatorios
import com.cafesmart.app.viewmodel.recordatorios.GestorRecordatorios
import com.cafesmart.app.viewmodel.recordatorios.RecordatorioHumedad
import com.cafesmart.app.viewmodel.recordatorios.TITULO_RECORDATORIO
import com.cafesmart.app.viewmodel.recordatorios.claveCuenta
import com.cafesmart.app.viewmodel.recordatorios.claveRecordatorio
import com.cafesmart.app.viewmodel.recordatorios.etiquetaAviso
import com.cafesmart.app.viewmodel.recordatorios.leerClave
import kotlinx.coroutines.flow.MutableStateFlow

private const val CANAL = "recordatorio_humedad"
private const val EXTRA_SUBLOTE = "sublote_del_aviso"
private const val EXTRA_CUENTA = "cuenta_del_aviso"
private const val PREFERENCIAS = "recordatorios_humedad"

// Aislamiento por cuenta (CuentaLocal): cada uid de Firebase tiene sus recordatorios, su alarma, su aviso en la
// barra y su base Room. El sublote #3 de una cuenta no es el #3 de otra.

/** Aviso tocado: el sublote y la cuenta dueña. La navegación lo consume cuando esa cuenta ya está dentro. */
data class AvisoTocado(val cuenta: String, val subloteId: Long)

val subloteDelAviso = MutableStateFlow<AvisoTocado?>(null)

fun leerSubloteDelAviso(intent: Intent) {
    val id = intent.getLongExtra(EXTRA_SUBLOTE, -1L)
    val cuenta = intent.getStringExtra(EXTRA_CUENTA) ?: return
    if (id > 0) subloteDelAviso.value = AvisoTocado(cuenta, id)
}

/**
 * true si Android deja poner la alarma a la hora exacta. Desde Android 12 es un permiso ("Alarmas y recordatorios")
 * que la persona puede dar o quitar; en una instalación nueva con Android 14 o superior viene apagado.
 */
fun puedeAlarmaExacta(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

/** El gestor real de la cuenta [uid]: SharedPreferences, AlarmManager y su interruptor de Ajustes. */
fun gestorRecordatorios(context: Context, uid: String?): GestorRecordatorios {
    val app = context.applicationContext
    val cuenta = claveCuenta(uid)
    val preferencia = PreferenciaNotificacionesLocal(app, uid)
    return GestorRecordatorios(AlmacenRecordatoriosLocal(app, cuenta), AlarmasAndroid(app, cuenta), preferencia::activas)
}

/** Cuentas con recordatorios guardados (para reponer sus alarmas tras reiniciar o actualizar la app). */
internal fun cuentasConRecordatorios(context: Context): Set<String> =
    context.applicationContext.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).all.keys
        .mapNotNull { leerClave(it)?.first }.toSet()

/**
 * Avisa cuando cambia algún recordatorio guardado (por ejemplo, cuando la alarma lo consume con la pantalla abierta).
 * Devuelve la función que deja de escuchar. Android guarda el listener con referencia débil: quien llama debe
 * conservar la función devuelta mientras escuche.
 */
fun escucharRecordatorios(context: Context, alCambiar: () -> Unit): () -> Unit {
    val prefs = context.applicationContext.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE)
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> alCambiar() }
    prefs.registerOnSharedPreferenceChangeListener(listener)
    return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
}

private class AlmacenRecordatoriosLocal(context: Context, private val cuenta: String) : AlmacenRecordatorios {
    private val prefs = context.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE)

    override fun todos(): List<RecordatorioHumedad> = prefs.all.mapNotNull { (clave, valor) ->
        val (dueno, id) = leerClave(clave) ?: return@mapNotNull null
        if (dueno == cuenta && valor is Long) RecordatorioHumedad(id, valor) else null
    }

    override fun guardar(recordatorio: RecordatorioHumedad) {
        prefs.edit().putLong(claveRecordatorio(cuenta, recordatorio.subloteId), recordatorio.momento).apply()
    }

    override fun borrar(subloteId: Long) {
        prefs.edit().remove(claveRecordatorio(cuenta, subloteId)).apply()
    }
}

private class AlarmasAndroid(private val context: Context, private val cuenta: String) : AlarmasRecordatorio {
    private val alarmas = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    // El "data" distingue cuenta y sublote: así cada uno tiene su propia alarma.
    private fun intencion(subloteId: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, RecordatorioHumedadReceiver::class.java).setData(uriRecordatorio(cuenta, subloteId)),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    override fun programar(recordatorio: RecordatorioHumedad) {
        val alSonar = intencion(recordatorio.subloteId)
        if (puedeAlarmaExacta(context)) {
            alarmas.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, recordatorio.momento, alSonar)
        } else {
            // Sin permiso de alarma exacta el aviso llega igual, pero Android puede retrasarlo.
            alarmas.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, recordatorio.momento, alSonar)
        }
    }

    override fun cancelar(subloteId: Long) {
        // También se cancela el PendingIntent: así no queda nada de este recordatorio en el sistema.
        intencion(subloteId).let { alarmas.cancel(it); it.cancel() }
        NotificationManagerCompat.from(context).cancel(etiquetaAviso(cuenta), subloteId.toInt())
    }

    override fun quitarAvisos() {
        // Solo los avisos de humedad de esta cuenta; nunca los de otra ni otros avisos de la app (antes: cancelAll).
        val etiqueta = etiquetaAviso(cuenta)
        val avisos = context.getSystemService(NotificationManager::class.java)
        avisos.activeNotifications.filter { it.tag == etiqueta }.forEach { avisos.cancel(it.tag, it.id) }
    }
}

/** Muestra el aviso. Si el sistema tiene bloqueadas las notificaciones de la app, no hace nada. */
@SuppressLint("MissingPermission")
internal fun mostrarAvisoHumedad(context: Context, cuenta: String, subloteId: Long, sublote: String, humedad: String) {
    val avisos = NotificationManagerCompat.from(context)
    if (!avisos.areNotificationsEnabled()) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val canal = NotificationChannel(CANAL, "Recordatorios de humedad", NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }
    val abrirApp = PendingIntent.getActivity(
        context,
        "$cuenta/$subloteId".hashCode(),
        Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_SUBLOTE, subloteId)
            .putExtra(EXTRA_CUENTA, cuenta)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val aviso = NotificationCompat.Builder(context, CANAL)
        .setSmallIcon(R.drawable.ic_notificacion_humedad)
        .setColor(0xFF1C4ED8.toInt()) // Primary de la paleta
        .setContentTitle(TITULO_RECORDATORIO)
        .setContentText(sublote)
        .setStyle(NotificationCompat.BigTextStyle().bigText("$sublote\n$humedad"))
        .setContentIntent(abrirApp)
        .setAutoCancel(true)
        .build()
    avisos.notify(etiquetaAviso(cuenta), subloteId.toInt(), aviso)
}

/** cafesmart://humedad/<cuenta>/<sublote>: lo lee el receptor de la alarma. */
internal fun uriRecordatorio(cuenta: String, subloteId: Long): Uri =
    Uri.Builder().scheme("cafesmart").authority("humedad").appendPath(cuenta).appendPath(subloteId.toString()).build()
