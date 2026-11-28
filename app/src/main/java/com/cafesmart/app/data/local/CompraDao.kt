package com.cafesmart.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CompraDao {
    /** Inserta y devuelve el id que asignó Room. Falla si rompe una regla de la tabla (unicidad o llave foránea). */
    @Insert
    suspend fun insertar(compra: CompraEntity): Long

    /** Todas las filas, de la más antigua a la más nueva. */
    @Query("SELECT * FROM compra ORDER BY id")
    suspend fun listar(): List<CompraEntity>

    /** La fila con ese id, o null si no existe. */
    @Query("SELECT * FROM compra WHERE id = :id LIMIT 1")
    suspend fun buscarPorId(id: Long): CompraEntity?

    /** Todas las filas, y otra vez cada vez que cambia la tabla (Inicio cuenta las compras y productores del día). */
    @Query("SELECT * FROM compra ORDER BY id")
    fun observarTodas(): Flow<List<CompraEntity>>

    /** Cuántas compras tiene registradas el productor (para no borrar a quien tiene historial). */
    @Query("SELECT COUNT(*) FROM compra WHERE productor_id = :productorId")
    suspend fun contarDelProductor(productorId: Long): Int

    /** Id de la compra ya guardada con ese identificador de operación, o null si no existe. */
    @Query("SELECT id FROM compra WHERE operacion_id = :operacionId LIMIT 1")
    suspend fun idPorOperacion(operacionId: String): Long?
}
