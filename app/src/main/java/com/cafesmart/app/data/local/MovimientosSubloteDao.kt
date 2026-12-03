package com.cafesmart.app.data.local

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

// Consultas de solo lectura para "Movimientos del sublote" (RF-G-26). Van en su propio DAO para no tocar los de
// Venta, Secado y Compra, y no cambian el esquema: no suben la versión de la base ni piden migración.

/** Una venta que tocó un sublote: fecha, kg, precio por kg y nombre del cliente (null = venta "Sin registrar"). */
data class VentaMovimientoFila(
    val fecha: Long,
    val pesoKg: Double,
    val precioKg: Long,
    val cliente: String?,
)

/** Los kg que un sublote envió a un secado, con la fecha de inicio y el estado del secado (nombre de EstadoSecado). */
data class SecadoEnvioFila(
    val fecha: Long,
    val pesoEnviadoKg: Double,
    val estado: String,
)

@Dao
interface MovimientosSubloteDao {
    /** Las ventas de un sublote, de la más reciente a la más antigua; emite de nuevo cuando cambia alguna tabla. */
    @Query(
        "SELECT v.fecha AS fecha, vs.peso_kg AS pesoKg, vs.precio_kg AS precioKg, c.nombre AS cliente " +
            "FROM venta_sublote vs INNER JOIN venta v ON v.id = vs.venta_id " +
            "LEFT JOIN cliente c ON c.id = v.cliente_id " +
            "WHERE vs.sublote_id = :subloteId ORDER BY v.fecha DESC, v.id DESC",
    )
    fun observarVentas(subloteId: Long): Flow<List<VentaMovimientoFila>>

    /**
     * Los envíos de un sublote a secado, del más reciente al más antiguo. Un secado CANCELADO no sale:
     * al cancelar se devuelve el café, así que ya no movió nada.
     */
    @Query(
        "SELECT s.fecha_inicio AS fecha, ss.peso_enviado_kg AS pesoEnviadoKg, s.estado AS estado " +
            "FROM secado_sublote ss INNER JOIN secado s ON s.id = ss.secado_id " +
            "WHERE ss.sublote_id = :subloteId AND s.estado != 'CANCELADO' " +
            "ORDER BY s.fecha_inicio DESC, s.id DESC",
    )
    fun observarSecados(subloteId: Long): Flow<List<SecadoEnvioFila>>

    /** El nombre del productor de la compra de la que nació el sublote; null si fue "Sin registrar" o nació de un secado. */
    @Query(
        "SELECT p.nombre FROM sublote s INNER JOIN compra c ON c.id = s.compra_id " +
            "LEFT JOIN productor p ON p.id = c.productor_id WHERE s.id = :subloteId LIMIT 1",
    )
    fun observarProductor(subloteId: Long): Flow<String?>
}
