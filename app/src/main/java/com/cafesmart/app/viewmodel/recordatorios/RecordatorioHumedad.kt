package com.cafesmart.app.viewmodel.recordatorios

// Reglas del recordatorio de humedad, sin Android para probarlas sin emulador.
// Es solo informativo: no cambia el sublote ni decide nada por la persona.

/** Un aviso pendiente: a lo sumo uno por sublote. [momento] en milisegundos desde 1970. */
data class RecordatorioHumedad(val subloteId: Long, val momento: Long)

const val TITULO_RECORDATORIO = "Revisa la humedad"
const val ERROR_MOMENTO_PASADO = "Elige una fecha y hora que todavía no hayan pasado."

/** "Sublote #12 · última humedad registrada: 12,5 %". Sin medición lo dice, no inventa un valor. */
fun textoRecordatorio(subloteId: Long, humedad: Double?): String {
    if (humedad == null) return "Sublote #$subloteId · todavía sin humedad registrada"
    val numero = if (humedad % 1.0 == 0.0) humedad.toLong().toString() else humedad.toString().replace('.', ',')
    return "Sublote #$subloteId · última humedad registrada: $numero %"
}

/** Dónde se guardan los pendientes (sobreviven a cerrar la app y a reiniciar el teléfono). */
interface AlmacenRecordatorios {
    fun todos(): List<RecordatorioHumedad>
    fun guardar(recordatorio: RecordatorioHumedad)
    fun borrar(subloteId: Long)
}

/** Quien pone y quita las alarmas y los avisos del sistema. */
interface AlarmasRecordatorio {
    fun programar(recordatorio: RecordatorioHumedad)
    fun cancelar(subloteId: Long)
    /** Quita de la barra los avisos que ya hayan llegado. */
    fun quitarAvisos()
}

class GestorRecordatorios(
    private val almacen: AlmacenRecordatorios,
    private val alarmas: AlarmasRecordatorio,
    private val activas: () -> Boolean,
    private val ahora: () -> Long = System::currentTimeMillis,
) {
    fun pendiente(subloteId: Long): RecordatorioHumedad? = almacen.todos().firstOrNull { it.subloteId == subloteId }

    /** Programa o reemplaza el aviso del sublote. false si está apagado o el momento ya pasó. */
    fun programar(subloteId: Long, momento: Long): Boolean {
        if (!activas() || momento <= ahora()) return false
        val nuevo = RecordatorioHumedad(subloteId, momento)
        almacen.guardar(nuevo)
        alarmas.programar(nuevo)
        return true
    }

    fun quitar(subloteId: Long) {
        almacen.borrar(subloteId)
        alarmas.cancelar(subloteId)
    }

    /** Interruptor de Ajustes. Apagar conserva lo pendiente; al encender vuelve lo que aún no ha vencido. */
    fun alCambiarInterruptor(encendido: Boolean) {
        if (!encendido) {
            almacen.todos().forEach { alarmas.cancelar(it.subloteId) }
            alarmas.quitarAvisos()
            return
        }
        almacen.todos().forEach {
            if (it.momento > ahora()) alarmas.programar(it) else almacen.borrar(it.subloteId)
        }
    }

    /** Tras reiniciar o actualizar la app se pierden las alarmas. Un aviso vencido mientras tanto sale enseguida. */
    fun reprogramar() {
        if (activas()) almacen.todos().forEach(alarmas::programar)
    }

    /** Sonó la alarma: saca el pendiente y dice si todavía se debe mostrar. */
    fun consumir(subloteId: Long): Boolean {
        if (pendiente(subloteId) == null) return false
        almacen.borrar(subloteId)
        return activas()
    }
}
