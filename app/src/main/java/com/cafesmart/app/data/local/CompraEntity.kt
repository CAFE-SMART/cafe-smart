package com.cafesmart.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Operación de compra (Compra 1 → N Sublote). Versión de Room de data/model/Compra.kt.

/**
 * - productorId: null = compra "Sin registrar" (no hay productor ficticio). Si hay productor, no se
 *   puede borrar mientras tenga compras (RESTRICT) para no perder el historial.
 * - fecha: milisegundos en UTC a medianoche. Se convierte con fechaAMilis / milisAFecha.
 * - totalPagado: pesos enteros, "foto" de lo pagado al confirmar (no cambia si se edita un sublote).
 */
@Entity(
    tableName = "compra",
    foreignKeys = [
        ForeignKey(
            entity = ProductorEntity::class,
            parentColumns = ["id"],
            childColumns = ["productor_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    // operacion_id único (RN-G-35): la misma compra confirmada dos veces (app interrumpida) no se guarda dos veces.
    indices = [Index(value = ["productor_id"]), Index(value = ["operacion_id"], unique = true)],
)
data class CompraEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "productor_id") val productorId: Long? = null,
    val fecha: Long,
    @ColumnInfo(name = "total_pagado") val totalPagado: Long,
    // Identificador único de la operación, creado en el teléfono al empezar el borrador (versión 7). null en las
    // compras anteriores.
    @ColumnInfo(name = "operacion_id") val operacionId: String? = null,
)
