package com.cafesmart.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Un ajuste de peso y/o una medición de humedad de un sublote (pantalla "Ajustar sublote").
 * Guarda el peso antes y después: la merma del ajuste es pesoAnteriorKg - pesoNuevoKg (0 si solo se midió humedad).
 * Movimientos del sublote lee esta tabla. humedad y factor son null si no se midieron en ese ajuste.
 * fecha: milisegundos UTC (igual que las demás fechas guardadas).
 */
@Entity(
    tableName = "ajuste_sublote",
    foreignKeys = [
        ForeignKey(
            entity = SubloteEntity::class,
            parentColumns = ["id"],
            childColumns = ["sublote_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["sublote_id"])],
)
data class AjusteSubloteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "sublote_id") val subloteId: Long,
    @ColumnInfo(name = "peso_anterior_kg") val pesoAnteriorKg: Double,
    @ColumnInfo(name = "peso_nuevo_kg") val pesoNuevoKg: Double,
    @ColumnInfo(name = "humedad_porcentaje") val humedadPorcentaje: Double? = null,
    @ColumnInfo(name = "factor_rendimiento") val factorRendimiento: Int? = null,
    val motivo: String? = null,
    val fecha: Long,
)
