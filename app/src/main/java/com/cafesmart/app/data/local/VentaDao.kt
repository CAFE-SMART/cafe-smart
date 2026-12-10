package com.cafesmart.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class VentaInicioFila(
    val ventaId: Long,
    val fecha: Long,
    val cliente: String?,
    val total: Long,
    val pesoKg: Double,
    val tipoCafe: String,
)

@Dao
interface VentaDao {
    /** Inserta y devuelve el id que asignó Room. Falla si rompe una regla de la tabla (llave foránea). */
    @Insert
    suspend fun insertar(venta: VentaEntity): Long

    /** Inserta un renglón del detalle (un sublote vendido). Falla si repite (venta, sublote) o rompe una llave foránea. */
    @Insert
    suspend fun insertarDetalle(item: VentaSubloteEntity)

    /** Todas las ventas, de la más antigua a la más nueva. */
    @Query("SELECT * FROM venta ORDER BY id")
    suspend fun listar(): List<VentaEntity>

    /** Todos los renglones vendidos (sublote, kg y precio), para el Resumen financiero y el Inicio. */
    @Query("SELECT * FROM venta_sublote ORDER BY venta_id")
    suspend fun listarDetalles(): List<VentaSubloteEntity>

    @Query("""
        SELECT venta.id AS ventaId, venta.fecha, cliente.nombre AS cliente,
               venta.total_recibido AS total, detalle.peso_kg AS pesoKg, lote.tipo_cafe AS tipoCafe
        FROM venta
        JOIN venta_sublote AS detalle ON detalle.venta_id = venta.id
        JOIN sublote ON sublote.id = detalle.sublote_id
        JOIN lote ON lote.id = sublote.lote_id
        LEFT JOIN cliente ON cliente.id = venta.cliente_id
        ORDER BY venta.fecha DESC, venta.id DESC, detalle.sublote_id
    """)
    fun observarParaInicio(): Flow<List<VentaInicioFila>>

    /** Cuántas ventas tiene registradas el cliente (para no borrar a quien tiene historial). */
    @Query("SELECT COUNT(*) FROM venta WHERE cliente_id = :clienteId")
    suspend fun contarDelCliente(clienteId: Long): Int

    /** Id de la venta ya guardada con ese identificador de operación, o null si no existe. */
    @Query("SELECT id FROM venta WHERE operacion_id = :operacionId LIMIT 1")
    suspend fun idPorOperacion(operacionId: String): Long?
}
