package com.cafesmart.app.data.inventario

import android.content.Context
import com.cafesmart.app.data.gastos.GastosRepository
import com.cafesmart.app.data.gastos.RoomGastosRepository
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.MovimientosSubloteDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

// Lee de Room todo lo que movió un sublote y lo arma con armarMovimientos. Es solo de lectura: se actualiza solo
// cuando cambia una venta, un secado, un ajuste o un gasto (cada fuente es un Flow).
interface MovimientosSubloteRepository {
    /** El sublote con sus movimientos, o null si no existe. */
    fun observar(subloteId: Long): Flow<TrazabilidadSublote?>

    companion object {
        /** Versión real, sobre Room. */
        fun de(context: Context): MovimientosSubloteRepository {
            val base = AppDatabase.obtener(context)
            return RoomMovimientosSubloteRepository(
                inventario = InventoryRepository.de(context),
                dao = base.movimientosSubloteDao(),
                ajustes = AjusteSubloteRepository.de(context),
                gastos = RoomGastosRepository.obtener(context),
            )
        }
    }
}

class RoomMovimientosSubloteRepository(
    private val inventario: InventoryRepository,
    private val dao: MovimientosSubloteDao,
    private val ajustes: AjusteSubloteRepository,
    private val gastos: GastosRepository,
) : MovimientosSubloteRepository {

    override fun observar(subloteId: Long): Flow<TrazabilidadSublote?> {
        val movimientos = combine(
            dao.observarVentas(subloteId),
            dao.observarSecados(subloteId),
            ajustes.observarAjustes(subloteId),
        ) { ventas, secados, ajustesDelSublote -> Triple(ventas, secados, ajustesDelSublote) }
        val contexto = combine(
            dao.observarProductor(subloteId),
            gastos.observarGastosSublote(subloteId),
        ) { productor, gastosDelSublote -> productor to gastosDelSublote }
        return combine(inventario.observarSublote(subloteId), movimientos, contexto) { item, mov, ctx ->
            item?.let {
                TrazabilidadSublote(
                    sublote = it,
                    movimientos = armarMovimientos(
                        item = it, productor = ctx.first,
                        ventas = mov.first, secados = mov.second, ajustes = mov.third, gastos = ctx.second,
                    ),
                )
            }
        }
    }
}
