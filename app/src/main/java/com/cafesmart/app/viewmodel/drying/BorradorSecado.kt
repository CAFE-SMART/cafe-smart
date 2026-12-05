package com.cafesmart.app.viewmodel.drying

import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.SecadoConDetalle
import com.cafesmart.app.data.model.SubloteConLote
import com.cafesmart.app.data.sale.SubloteElegido
import com.cafesmart.app.data.model.EstadoPago
import com.cafesmart.app.data.model.TipoGasto
import kotlin.math.abs

// Recuperar un secado interrumpido: lo mismo que BorradorCompra y BorradorVenta, para Secado. Funciones puras, sin
// Android, para probarlas con JUnit. Se guardan con BorradorDeOperacion (SavedStateHandle + preferencias, por cuenta
// y separando la demostración). Un borrador NO es un secado: iniciar y finalizar solo lo hacen los repositorios.

const val AVISO_SECADO_RECUPERADO = "Recuperamos tu secado sin terminar"
const val AVISO_FINALIZACION_RECUPERADA = "Recuperamos tu finalización de secado"
const val AVISO_SECADO_CAMBIO_INVENTARIO = "Algunos sublotes cambiaron desde que empezaste: revisa el café antes de continuar."
const val AVISO_SECADO_INICIADO = "Proceso de secado guardado correctamente"
const val AVISO_SECADO_FINALIZADO = "Secado finalizado correctamente"
const val AVISO_GASTO_SECADO_REGISTRADO = "Gasto registrado correctamente"

// ---------------- Inicio (pasos 1 y 2) ----------------

/** Lo que se recuerda de un secado que se está armando: sublotes (id → kg), fecha de inicio y paso. */
data class BorradorInicioSecado(
    val paso: Int,
    val elegidos: List<Pair<Long, Double>>,
    val fechaInicio: Fecha,
) {
    companion object {
        /** null si no hay nada que recordar (sin sublotes), o si el secado ya se está guardando o se guardó. */
        fun de(estado: SecadoUiState): BorradorInicioSecado? {
            if (estado.secadoIniciado || estado.iniciando || estado.elegidos.isEmpty()) return null
            return BorradorInicioSecado(estado.paso.coerceIn(1, 2), estado.elegidos.map { it.id to it.cantidadKg }, estado.fechaInicio)
        }
    }

    /** Resultado de recuperar: el estado, el paso al que se puede volver y el aviso que se muestra. */
    data class Recuperado(val estado: SecadoUiState, val paso: Int, val aviso: String)

    /**
     * Pone el borrador sobre [base] (que ya trae el inventario de Room de hoy):
     * - los sublotes que ya no están o no son verdes se quitan;
     * - si a un sublote le queda menos café que lo pedido, se manda lo que queda;
     * - si algo cambió, se vuelve al paso 1 para revisarlo. Nunca se inicia solo.
     * La fecha de inicio se conserva tal cual.
     */
    fun aplicar(base: SecadoUiState): Recuperado {
        val verdes = sublotesParaSecar(base.inventario).associateBy { it.sublote.id }
        var cambio = false
        val validos = elegidos.mapNotNull { (id, kg) ->
            val item = verdes[id]
            if (item == null) { cambio = true; return@mapNotNull null }
            val disponible = item.sublote.pesoDisponibleKg
            if (kg > disponible + 1e-9) { cambio = true; SubloteElegido(item, disponible) } else SubloteElegido(item, kg)
        }
        val estado = base.copy(elegidos = validos, fechaInicio = fechaInicio)
        val paso = if (cambio || !cafeListoParaSecar(validos)) 1 else paso.coerceIn(1, 2)
        return Recuperado(estado.copy(paso = paso), paso, if (cambio) AVISO_SECADO_CAMBIO_INVENTARIO else AVISO_SECADO_RECUPERADO)
    }

    /**
     * true si un secado en curso ya tiene exactamente estos envíos y esta fecha: se guardó y la app se cerró antes de
     * borrar el borrador. Así no se ofrece iniciarlo otra vez (sin agregar columnas a Room).
     */
    fun yaIniciadoEn(enCurso: List<SecadoConDetalle>): Boolean = enCurso.any { s ->
        s.secado.fechaInicio == fechaInicio && s.enviados.size == elegidos.size &&
            elegidos.all { (id, kg) -> s.enviados.any { it.envio.subloteId == id && abs(it.envio.pesoEnviadoKg - kg) < 1e-6 } }
    }

    fun codificar(): String = listOf(
        "s1", paso.toString(),
        elegidos.joinToString(";") { (id, kg) -> "$id,$kg" },
        fechaTexto(fechaInicio),
    ).joinToString("|")
}

/** Lee un borrador de inicio. Si el texto está dañado o es de otra versión devuelve null (no tumba la app). */
fun decodificarBorradorInicioSecado(texto: String?): BorradorInicioSecado? = runCatching {
    val p = texto!!.split("|")
    require(p.size == 4 && p[0] == "s1")
    val elegidos = if (p[2].isEmpty()) emptyList() else p[2].split(";").map {
        val (id, kg) = it.split(",").also { c -> require(c.size == 2) }
        id.toLong() to kg.toDouble()
    }
    require(elegidos.isNotEmpty())
    BorradorInicioSecado(p[1].toInt(), elegidos, fechaDesdeTexto(p[3]))
}.getOrNull()

/** El borrador de inicio sigue sirviendo con este inventario (para avisar solo si de verdad hay algo que recuperar). */
fun BorradorInicioSecado.tieneSublotesEn(inventario: List<SubloteConLote>): Boolean {
    val verdes = sublotesParaSecar(inventario).map { it.sublote.id }.toSet()
    return elegidos.any { it.first in verdes }
}

// ---------------- Finalización (pasos 5 y 7) ----------------

/** En qué va la finalización: llenando el paso 5, o ya finalizada en Room y con el gasto del paso 7 pendiente. */
enum class FaseFinSecado { FORMULARIO, GASTO }

/** Lo que se lleva escrito en el gasto del secado (paso 7). El secado y la categoría los pone el flujo. */
data class GastoSecadoBorrador(
    val concepto: String = "",
    val descripcion: String = "",
    val monto: String = "",
    val fecha: Fecha? = null,
    val tipo: TipoGasto? = null,
    val estado: EstadoPago? = null,
)

/** La finalización de UN secado de Room ([secadoId]) a medio hacer. */
data class BorradorFinSecado(
    val secadoId: Long,
    val fase: FaseFinSecado,
    val kilosBuena: String,
    val kilosRegular: String,
    val kilosMala: String,
    val factorTexto: String,
    val fechaFin: Fecha,
    val huboGastos: Boolean,
    val gasto: GastoSecadoBorrador? = null,
) {
    companion object {
        /**
         * null si no hay nada que recordar: paso 5 sin tocar, guardándose, proceso terminado, o finalizado sin gastos.
         * Con el secado ya finalizado y "Sí" en gastos queda la fase GASTO hasta que el gasto se registre o se salga.
         */
        fun de(estado: FinalizarSecadoUiState, secadoId: Long): BorradorFinSecado? {
            if (secadoId < 0 || estado.terminado) return null
            val base = BorradorFinSecado(
                secadoId, FaseFinSecado.FORMULARIO, estado.kilosBuena, estado.kilosRegular, estado.kilosMala,
                estado.factorTexto, estado.fechaFin, estado.huboGastos,
            )
            if (estado.resultado != null) {
                return if (estado.huboGastos) base.copy(fase = FaseFinSecado.GASTO, gasto = estado.gastoPendiente ?: GastoSecadoBorrador()) else null
            }
            if (estado.bloqueado || estado.secado == null) return null
            val sinTocar = estado.kilosBuena.isEmpty() && estado.kilosRegular.isEmpty() && estado.kilosMala.isEmpty() &&
                estado.factorTexto.isEmpty() && estado.fechaFin == estado.hoy && !estado.huboGastos
            return if (sinTocar) null else base
        }
    }

    fun codificar(): String = listOf(
        "f1", secadoId.toString(), fase.name,
        escaparSecado(kilosBuena), escaparSecado(kilosRegular), escaparSecado(kilosMala), escaparSecado(factorTexto),
        fechaTexto(fechaFin), huboGastos.toString(),
        escaparSecado(gasto?.concepto.orEmpty()), escaparSecado(gasto?.descripcion.orEmpty()), escaparSecado(gasto?.monto.orEmpty()),
        gasto?.fecha?.let(::fechaTexto).orEmpty(), gasto?.tipo?.name.orEmpty(), gasto?.estado?.name.orEmpty(),
    ).joinToString("|")
}

/** Lee un borrador de finalización. Si está dañado o es de otra versión devuelve null. */
fun decodificarBorradorFinSecado(texto: String?): BorradorFinSecado? = runCatching {
    val p = texto!!.split("|")
    require(p.size == 15 && p[0] == "f1")
    val fase = FaseFinSecado.valueOf(p[2])
    BorradorFinSecado(
        secadoId = p[1].toLong(),
        fase = fase,
        kilosBuena = desescaparSecado(p[3]),
        kilosRegular = desescaparSecado(p[4]),
        kilosMala = desescaparSecado(p[5]),
        factorTexto = desescaparSecado(p[6]),
        fechaFin = fechaDesdeTexto(p[7]),
        huboGastos = p[8].toBooleanStrict(),
        gasto = if (fase == FaseFinSecado.GASTO) GastoSecadoBorrador(
            concepto = desescaparSecado(p[9]),
            descripcion = desescaparSecado(p[10]),
            monto = desescaparSecado(p[11]),
            fecha = p[12].ifEmpty { null }?.let(::fechaDesdeTexto),
            tipo = p[13].ifEmpty { null }?.let { TipoGasto.valueOf(it) },
            estado = p[14].ifEmpty { null }?.let { EstadoPago.valueOf(it) },
        ) else null,
    )
}.getOrNull()

// "3-6-2026": solo números, sin zona horaria (Fecha es día, mes y año; no se pasa a milisegundos para guardarla).
private fun fechaTexto(f: Fecha) = "${f.dia}-${f.mes}-${f.anio}"
private fun fechaDesdeTexto(t: String): Fecha {
    val (dia, mes, anio) = t.split("-").map { it.toInt() }
    return Fecha(dia, mes, anio)
}

// Los separadores del formato (|) y el % se escriben como %7C y %25 dentro de cada campo.
private fun escaparSecado(t: String) = t.replace("%", "%25").replace("|", "%7C")
private fun desescaparSecado(t: String) = t.replace("%7C", "|").replace("%25", "%")
