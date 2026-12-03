package com.cafesmart.app.viewmodel.recordatorios

import java.util.Calendar

// Reglas del recordatorio de humedad, sin Android para probarlas sin emulador.
// Es solo informativo: no cambia el sublote ni decide nada por la persona.

/** Un aviso pendiente: a lo sumo uno por sublote. [momento] en milisegundos desde 1970. */
data class RecordatorioHumedad(val subloteId: Long, val momento: Long)

const val TITULO_RECORDATORIO = "Revisa la humedad"
const val ERROR_MOMENTO_PASADO = "Elige una fecha y hora que todavía no hayan pasado."

/** "Sublote #12 · Verde, calidad regular". Sin los datos del lote queda solo el número. */
fun textoSublote(subloteId: Long, tipo: String?, calidad: String?): String =
    if (tipo == null || calidad == null) "Sublote #$subloteId"
    else "Sublote #$subloteId · $tipo, calidad ${calidad.lowercase()}"

/** Segunda línea del aviso. Sin medición lo dice, no inventa un valor. */
fun textoHumedadAviso(humedad: Double?): String {
    if (humedad == null) return "Sin humedad registrada"
    val numero = if (humedad % 1.0 == 0.0) humedad.toLong().toString() else humedad.toString().replace('.', ',')
    return "Última humedad: $numero %"
}

/** Plazos de los atajos, en días. La hora la elige la persona. */
val DIAS_ATAJO = listOf(1, 3, 7)

/** El día que queda [dias] después de hoy, a la hora elegida. */
fun momentoAtajo(ahora: Long, dias: Int, hora: Int, minuto: Int): Long = Calendar.getInstance().apply {
    timeInMillis = ahora
    add(Calendar.DAY_OF_MONTH, dias)
    set(Calendar.HOUR_OF_DAY, hora)
    set(Calendar.MINUTE, minuto)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** Lo que muestran los selectores al abrirse: una hora adelante, para no caer en el pasado. */
fun momentoSugerido(ahora: Long): Long = ahora + 60 * 60 * 1000L

/** "Hoy" o "Mañana"; null para cualquier otro día (la pantalla muestra la fecha). */
fun diaCercano(ahora: Long, momento: Long): String? {
    val dia = Calendar.getInstance().apply { timeInMillis = momento }
    val referencia = Calendar.getInstance().apply { timeInMillis = ahora }
    fun mismoDia() = dia.get(Calendar.YEAR) == referencia.get(Calendar.YEAR) &&
        dia.get(Calendar.DAY_OF_YEAR) == referencia.get(Calendar.DAY_OF_YEAR)
    if (mismoDia()) return "Hoy"
    referencia.add(Calendar.DAY_OF_MONTH, 1)
    return if (mismoDia()) "Mañana" else null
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
