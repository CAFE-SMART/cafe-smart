package com.cafesmart.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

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

    /** Cuántas ventas tiene registradas el cliente (para no borrar a quien tiene historial). */
    @Query("SELECT COUNT(*) FROM venta WHERE cliente_id = :clienteId")
    suspend fun contarDelCliente(clienteId: Long): Int
}
