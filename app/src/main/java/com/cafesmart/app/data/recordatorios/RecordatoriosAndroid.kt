package com.cafesmart.app.data.recordatorios

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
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
import kotlinx.coroutines.flow.MutableStateFlow

private const val CANAL = "recordatorio_humedad"
private const val ETIQUETA = "humedad"
private const val EXTRA_SUBLOTE = "sublote_del_aviso"

/** Sublote que pidió abrir el aviso tocado; la navegación lo consume cuando la persona ya está dentro. */
val subloteDelAviso = MutableStateFlow<Long?>(null)

fun leerSubloteDelAviso(intent: Intent) {
    val id = intent.getLongExtra(EXTRA_SUBLOTE, -1L)
    if (id > 0) subloteDelAviso.value = id
}

/** El gestor real: SharedPreferences, AlarmManager y el interruptor de Ajustes. */
fun gestorRecordatorios(context: Context): GestorRecordatorios {
    val app = context.applicationContext
    val preferencia = PreferenciaNotificacionesLocal(app)
    return GestorRecordatorios(AlmacenRecordatoriosLocal(app), AlarmasAndroid(app), preferencia::activas)
}

private class AlmacenRecordatoriosLocal(context: Context) : AlmacenRecordatorios {
    private val prefs = context.getSharedPreferences("recordatorios_humedad", Context.MODE_PRIVATE)

    override fun todos(): List<RecordatorioHumedad> = prefs.all.mapNotNull { (clave, valor) ->
        val id = clave.toLongOrNull()
        if (id != null && valor is Long) RecordatorioHumedad(id, valor) else null
    }

    override fun guardar(recordatorio: RecordatorioHumedad) {
        prefs.edit().putLong(recordatorio.subloteId.toString(), recordatorio.momento).apply()
    }

    override fun borrar(subloteId: Long) {
        prefs.edit().remove(subloteId.toString()).apply()
    }
}

private class AlarmasAndroid(private val context: Context) : AlarmasRecordatorio {
    private val alarmas = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    // El "data" distingue un sublote de otro: así cada uno tiene su propia alarma.
    private fun intencion(subloteId: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, RecordatorioHumedadReceiver::class.java)
            .setData(Uri.parse("cafesmart://humedad/$subloteId")),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    override fun programar(recordatorio: RecordatorioHumedad) {
        val alSonar = intencion(recordatorio.subloteId)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmas.canScheduleExactAlarms()) {
            alarmas.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, recordatorio.momento, alSonar)
        } else {
            // Sin permiso de alarma exacta el aviso llega igual, pero Android puede retrasarlo.
            alarmas.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, recordatorio.momento, alSonar)
        }
    }

    override fun cancelar(subloteId: Long) {
        alarmas.cancel(intencion(subloteId))
        NotificationManagerCompat.from(context).cancel(ETIQUETA, subloteId.toInt())
    }

    override fun quitarAvisos() {
        // Los recordatorios de humedad son los únicos avisos de la app.
        NotificationManagerCompat.from(context).cancelAll()
    }
}

/** Muestra el aviso. Si el sistema tiene bloqueadas las notificaciones de la app, no hace nada. */
@SuppressLint("MissingPermission")
internal fun mostrarAvisoHumedad(context: Context, subloteId: Long, sublote: String, humedad: String) {
    val avisos = NotificationManagerCompat.from(context)
    if (!avisos.areNotificationsEnabled()) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val canal = NotificationChannel(CANAL, "Recordatorios de humedad", NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }
    val abrirApp = PendingIntent.getActivity(
        context,
        subloteId.toInt(),
        Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_SUBLOTE, subloteId)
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
    avisos.notify(ETIQUETA, subloteId.toInt(), aviso)
}
