package com.cafesmart.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SubloteDao {
    /** Inserta y devuelve el id que asignó Room. Falla si rompe una regla de la tabla (unicidad o llave foránea). */
    @Insert
    suspend fun insertar(sublote: SubloteEntity): Long

    /** Todas las filas, de la más antigua a la más nueva. */
    @Query("SELECT * FROM sublote ORDER BY id")
    suspend fun listar(): List<SubloteEntity>

    /** La fila con ese id, o null si no existe. */
    @Query("SELECT * FROM sublote WHERE id = :id LIMIT 1")
    suspend fun buscarPorId(id: Long): SubloteEntity?

    /** Todos los sublotes (también los agotados); emite de nuevo cada vez que la tabla cambia. */
    @Query("SELECT * FROM sublote ORDER BY id")
    fun observarTodos(): Flow<List<SubloteEntity>>

    /**
     * Resta kg al peso disponible del sublote y devuelve cuántas filas cambió (0 o 1).
     * 0 significa que no alcanzaba el café: el repositorio debe fallar para deshacer la transacción.
     *
     * Los kg son Double y restar decimales deja ruido (0.1 + 0.2 no es exacto 0.3). Por eso el resultado
     * se redondea a 3 decimales, que es la precisión del peso en la app. Por la misma razón se permite
     * 0.0005 de tolerancia (EPSILON_KG del modelo): si faltan menos de 0.0005 kg, es ruido y no falta café.
     * MAX(0.0, ...) evita que quede un valor negativo.
     */
    @Query(
        "UPDATE sublote SET peso_disponible_kg = MAX(0.0, ROUND(peso_disponible_kg - :kg, 3)) " +
            "WHERE id = :id AND peso_disponible_kg >= :kg - 0.0005",
    )
    suspend fun descontar(id: Long, kg: Double): Int

    /**
     * Suma kg al peso disponible del sublote (por ejemplo, al cancelar un secado) y devuelve cuántas filas
     * cambió (0 o 1). 0 significa que el sublote no existe.
     *
     * Igual que [descontar], el resultado se redondea a 3 decimales. MIN(peso_inicial_kg, ...) evita que el
     * sublote quede con más café del que entró, algo que la data class Sublote no acepta.
     */
    @Query(
        "UPDATE sublote SET peso_disponible_kg = MIN(peso_inicial_kg, ROUND(peso_disponible_kg + :kg, 3)) " +
            "WHERE id = :id",
    )
    suspend fun devolver(id: Long, kg: Double): Int

    /**
     * Ajuste de peso: deja el peso disponible en [nuevoKg] y devuelve cuántas filas cambió (0 o 1).
     * 0 significa que el sublote no existe, que [nuevoKg] no es mayor a 0 o que supera el peso disponible
     * (con la misma tolerancia de 0.0005 kg de [descontar]): el repositorio debe fallar para deshacer la transacción.
     * Así un ajuste nunca puede subir el peso, aunque otra venta haya bajado el disponible mientras se escribía.
     */
    @Query(
        "UPDATE sublote SET peso_disponible_kg = MIN(peso_disponible_kg, ROUND(:nuevoKg, 3)) " +
            "WHERE id = :id AND :nuevoKg > 0 AND :nuevoKg <= peso_disponible_kg + 0.0005",
    )
    suspend fun ajustarPeso(id: Long, nuevoKg: Double): Int

    /**
     * Guarda la humedad y el factor de rendimiento medidos. Un valor null conserva el que ya había
     * (los dos campos son opcionales en el formulario). Devuelve cuántas filas cambió (0 o 1).
     */
    @Query(
        "UPDATE sublote SET humedad_porcentaje = COALESCE(:humedad, humedad_porcentaje), " +
            "factor_rendimiento = COALESCE(:factor, factor_rendimiento) WHERE id = :id",
    )
    suspend fun actualizarCalidad(id: Long, humedad: Double?, factor: Int?): Int
}
