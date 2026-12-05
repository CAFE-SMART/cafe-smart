package com.cafesmart.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

// Detalle de la venta: qué sublote se vendió, cuántos kg y a qué precio.
// Versión de Room de VentaSublote en data/model/Venta.kt.

/**
 * - Llave primaria compuesta (venta_id, sublote_id): un sublote aparece una sola vez por venta.
 * - Con RESTRICT no se puede borrar una venta ni un sublote que ya tengan detalle de venta.
 * - pesoKg: kg vendidos de ese sublote.
 * - precioKg: pesos enteros por kg.
 * - Costo histórico (RN-G-29, versión 6): lo que costaba ese café EN EL MOMENTO de venderlo. Así un gasto o un cambio
 *   posterior no reescribe la utilidad de una venta ya hecha (un gasto posterior se reconoce como ajuste en su fecha).
 *   - costoKgRegistrado: costo_kg del sublote al vender.
 *   - gastosRegistrados: pesos de los gastos asociados que le tocaron a estos kg al vender.
 *   - ultimoGastoId: el último gasto que ya existía; los de id mayor llegaron después (ajustes).
 *   null en las ventas guardadas antes de la versión 6: no se inventan; se calculan como antes.
 *   - kgCosto (versión 9): kg de compra que representan estos kg al vender (incluye la merma de ajustes repartida,
 *     ver data/model/CostoMerma.kt). El costo de la venta es costoKgRegistrado × kgCosto. null = pesoKg.
 *   - kgGasto (versión 10): kg sobre el peso inicial con los que se reparten los gastos. null = kgCosto.
 */
@Entity(
    tableName = "venta_sublote",
    primaryKeys = ["venta_id", "sublote_id"],
    foreignKeys = [
        ForeignKey(
            entity = VentaEntity::class,
            parentColumns = ["id"],
            childColumns = ["venta_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = SubloteEntity::class,
            parentColumns = ["id"],
            childColumns = ["sublote_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["venta_id"]),
        Index(value = ["sublote_id"]),
    ],
)
data class VentaSubloteEntity(
    @ColumnInfo(name = "venta_id") val ventaId: Long,
    @ColumnInfo(name = "sublote_id") val subloteId: Long,
    @ColumnInfo(name = "peso_kg") val pesoKg: Double,
    @ColumnInfo(name = "precio_kg") val precioKg: Long,
    @ColumnInfo(name = "costo_kg_registrado") val costoKgRegistrado: Long? = null,
    @ColumnInfo(name = "gastos_registrados") val gastosRegistrados: Long? = null,
    @ColumnInfo(name = "ultimo_gasto_id") val ultimoGastoId: Long? = null,
    @ColumnInfo(name = "kg_costo") val kgCosto: Double? = null,
    @ColumnInfo(name = "kg_gasto") val kgGasto: Double? = null,
)
