package com.cafesmart.app.data.inventario

import android.content.Context
import com.cafesmart.app.data.local.AjusteSubloteDao
import com.cafesmart.app.data.local.AjusteSubloteEntity
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.SubloteDao
import com.cafesmart.app.data.local.Transaccion
import com.cafesmart.app.data.local.TransaccionRoom
import com.cafesmart.app.data.model.AjusteSublote
import com.cafesmart.app.data.model.FACTOR_RENDIMIENTO_MAX
import com.cafesmart.app.data.model.FACTOR_RENDIMIENTO_MIN
import com.cafesmart.app.data.model.HUMEDAD_MAX_PORCENTAJE
import com.cafesmart.app.data.model.HUMEDAD_MIN_PORCENTAJE
import com.cafesmart.app.data.model.TipoAjuste
import com.cafesmart.app.data.model.kgDeCompraQueSalen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// Ajustes de peso y mediciones de humedad del sublote (tarjeta "Ajuste de peso y humedad del sublote").
// Es una interfaz para probar con JUnit sin Room (DAOs falsos), igual que SecadoRepository.

/** Lo que se registra desde "Ajustar sublote". Humedad y factor son opcionales (null = no se midió). */
data class SolicitudAjuste(
    val subloteId: Long,
    val pesoNuevoKg: Double,
    val humedadPorcentaje: Double? = null,
    val factorRendimiento: Int? = null,
    val motivo: String? = null,
    // Pérdida física (merma) o corrección de registro; define cómo se trata el costo (ver data/model/CostoMerma.kt).
    val tipo: TipoAjuste = TipoAjuste.MERMA,
)

/** El sublote no existe. */
class SubloteInexistenteException(val subloteId: Long) : Exception("No existe el sublote $subloteId")

/** El peso nuevo no es mayor a 0 o supera el peso disponible: un ajuste solo puede bajar el peso. */
class PesoAjusteInvalidoException(val disponibleKg: Double) :
    Exception("El peso nuevo debe ser mayor a 0 y no superar $disponibleKg kg")

interface AjusteSubloteRepository {
    /**
     * Registra el ajuste en una sola transacción: baja el peso disponible, guarda la humedad y el factor (si vienen)
     * y escribe el registro del ajuste. Si algo falla no queda nada a medias. El inventario y el detalle se
     * actualizan solos porque leen Room con Flow.
     * @throws SubloteInexistenteException si el sublote no existe.
     * @throws PesoAjusteInvalidoException si el peso es <= 0 o mayor al disponible.
     * @throws IllegalArgumentException si la humedad o el factor están fuera de rango.
     */
    suspend fun registrar(solicitud: SolicitudAjuste)

    /** Los ajustes de un sublote, del más reciente al más antiguo (para Movimientos del sublote). */
    fun observarAjustes(subloteId: Long): Flow<List<AjusteSublote>>

    companion object {
        /** Versión real, sobre Room. */
        fun de(context: Context): AjusteSubloteRepository {
            val base = AppDatabase.obtener(context)
            return RoomAjusteSubloteRepository(
                ajusteDao = base.ajusteSubloteDao(),
                subloteDao = base.subloteDao(),
                transaccion = TransaccionRoom(base),
                kgCostoPendiente = base.costoSubloteDao()::pendiente,
            )
        }
    }
}

class RoomAjusteSubloteRepository(
    private val ajusteDao: AjusteSubloteDao,
    private val subloteDao: SubloteDao,
    private val transaccion: Transaccion,
    private val ahoraMillis: () -> Long = System::currentTimeMillis,
    // Kg de compra pendientes del sublote (null = sin ajustes previos que bajen el peso). En pruebas sin Room: null.
    private val kgCostoPendiente: suspend (Long) -> Double? = { null },
) : AjusteSubloteRepository {

    override suspend fun registrar(solicitud: SolicitudAjuste) {
        // Se revisa antes de abrir la transacción: son reglas que no dependen de la base.
        solicitud.humedadPorcentaje?.let {
            require(it in HUMEDAD_MIN_PORCENTAJE..HUMEDAD_MAX_PORCENTAJE) {
                "humedad debe estar entre $HUMEDAD_MIN_PORCENTAJE y $HUMEDAD_MAX_PORCENTAJE"
            }
        }
        solicitud.factorRendimiento?.let {
            require(it in FACTOR_RENDIMIENTO_MIN..FACTOR_RENDIMIENTO_MAX) {
                "factor de rendimiento debe estar entre $FACTOR_RENDIMIENTO_MIN y $FACTOR_RENDIMIENTO_MAX"
            }
        }
        transaccion.ejecutar {
            val sublote = subloteDao.buscarPorId(solicitud.subloteId)
                ?: throw SubloteInexistenteException(solicitud.subloteId)
            val pesoNuevo = Math.round(solicitud.pesoNuevoKg * 1000.0) / 1000.0
            // Se calcula antes de bajar el peso: con la corrección de pago salen los kg de compra al costo vigente.
            val kgQueSalen = kgDeCompraQueSalen(
                solicitud.tipo, sublote.pesoDisponibleKg, pesoNuevo, kgCostoPendiente(solicitud.subloteId),
            )
            // El UPDATE es condicional: si el peso supera el disponible (o es <= 0) no cambia ninguna fila.
            if (subloteDao.ajustarPeso(solicitud.subloteId, solicitud.pesoNuevoKg) == 0) {
                throw PesoAjusteInvalidoException(sublote.pesoDisponibleKg)
            }
            if (solicitud.humedadPorcentaje != null || solicitud.factorRendimiento != null) {
                subloteDao.actualizarCalidad(solicitud.subloteId, solicitud.humedadPorcentaje, solicitud.factorRendimiento)
            }
            ajusteDao.insertar(
                AjusteSubloteEntity(
                    subloteId = solicitud.subloteId,
                    pesoAnteriorKg = sublote.pesoDisponibleKg,
                    pesoNuevoKg = pesoNuevo,
                    humedadPorcentaje = solicitud.humedadPorcentaje,
                    factorRendimiento = solicitud.factorRendimiento,
                    motivo = solicitud.motivo?.trim()?.takeIf { it.isNotEmpty() },
                    fecha = ahoraMillis(),
                    tipo = solicitud.tipo.name,
                    kgCosto = kgQueSalen,
                ),
            )
        }
    }

    override fun observarAjustes(subloteId: Long): Flow<List<AjusteSublote>> =
        ajusteDao.observarPorSublote(subloteId).map { filas ->
            filas.map {
                AjusteSublote(
                    id = it.id,
                    subloteId = it.subloteId,
                    pesoAnteriorKg = it.pesoAnteriorKg,
                    pesoNuevoKg = it.pesoNuevoKg,
                    humedadPorcentaje = it.humedadPorcentaje,
                    factorRendimiento = it.factorRendimiento,
                    motivo = it.motivo,
                    fechaMillis = it.fecha,
                    tipo = TipoAjuste.deTexto(it.tipo),
                    kgCosto = it.kgCosto,
                )
            }
        }
}
