package com.cafesmart.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Operación de venta (Venta 1 → N VentaSublote). Versión de Room de data/model/Venta.kt.

/**
 * - clienteId: null = venta "Sin registrar" (no hay cliente ficticio). Si hay cliente, no se
 *   puede borrar mientras tenga ventas (RESTRICT) para no perder el historial.
 * - fecha: milisegundos en UTC a medianoche. Se convierte con fechaAMilis / milisAFecha.
 * - totalRecibido: pesos enteros, "foto" de lo recibido al confirmar.
 */
@Entity(
    tableName = "venta",
    foreignKeys = [
        ForeignKey(
            entity = ClienteEntity::class,
            parentColumns = ["id"],
            childColumns = ["cliente_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    // operacion_id único (RN-G-35): la misma venta confirmada dos veces (app interrumpida) no se guarda dos veces.
    indices = [Index(value = ["cliente_id"]), Index(value = ["operacion_id"], unique = true)],
)
data class VentaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "cliente_id") val clienteId: Long? = null,
    val fecha: Long,
    @ColumnInfo(name = "total_recibido") val totalRecibido: Long,
    // Identificador único de la operación (versión 7). null en las ventas anteriores.
    @ColumnInfo(name = "operacion_id") val operacionId: String? = null,
)
