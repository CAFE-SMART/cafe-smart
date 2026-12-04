package com.cafesmart.app.data.recordatorios

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.viewmodel.recordatorios.textoHumedadAviso
import com.cafesmart.app.viewmodel.recordatorios.textoSublote
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Lo llama la alarma, aunque la app esté cerrada. Lee la humedad que tenga el sublote en ese momento. */
class RecordatorioHumedadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.data?.lastPathSegment?.toLongOrNull() ?: return
        val app = context.applicationContext
        val resultado = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val base = AppDatabase.obtener(app)
                val sublote = base.subloteDao().buscarPorId(id)
                val lote = sublote?.let { base.loteDao().buscarPorId(it.loteId) }
                // Se consume después de leer: si apagaron el interruptor entretanto, no sale nada.
                val mostrar = gestorRecordatorios(app).consumir(id)
                // Un sublote que ya no existe o sin café no necesita revisión.
                if (mostrar && sublote != null && sublote.pesoDisponibleKg > 0.0005) {
                    val tipo = TipoCafe.entries.firstOrNull { it.name == lote?.tipoCafe }?.etiqueta
                    val calidad = Calidad.entries.firstOrNull { it.name == lote?.calidad }?.etiqueta
                    mostrarAvisoHumedad(app, id, textoSublote(id, tipo, calidad), textoHumedadAviso(sublote.humedadPorcentaje))
                }
            } finally {
                resultado.finish()
            }
        }
    }
}

/** Vuelve a poner las alarmas tras reiniciar, actualizar la app o cambiar el permiso de alarma exacta. */
class ReprogramarRecordatoriosReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val esperadas = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
        if (intent.action in esperadas) gestorRecordatorios(context).reprogramar()
    }
}
