package com.cafesmart.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AjusteSubloteDao {
    /** Inserta y devuelve el id que asignó Room. Falla si el sublote no existe (llave foránea). */
    @Insert
    suspend fun insertar(ajuste: AjusteSubloteEntity): Long

    /** Los ajustes de un sublote, del más reciente al más antiguo; emite de nuevo cuando la tabla cambia. */
    @Query("SELECT * FROM ajuste_sublote WHERE sublote_id = :subloteId ORDER BY fecha DESC, id DESC")
    fun observarPorSublote(subloteId: Long): Flow<List<AjusteSubloteEntity>>
}
