package com.cafesmart.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Kg de compra que aún no se reconocen como costo en un sublote con ajustes de peso (ver data/model/CostoMerma.kt). */
data class KgCostoPendienteFila(
    @ColumnInfo(name = "sublote_id") val subloteId: Long,
    @ColumnInfo(name = "kg_costo_pendiente") val kgCostoPendiente: Double,
)

// Solo lectura. Sale de los datos guardados (no se guarda). Solo devuelve sublotes con algún ajuste que bajó el peso:
// los demás no cambian (su pendiente es su disponible).
private const val SOLO_CON_AJUSTES =
    "FROM sublote s WHERE EXISTS (SELECT 1 FROM ajuste_sublote a2 WHERE a2.sublote_id = s.id " +
        "AND a2.peso_nuevo_kg < a2.peso_anterior_kg)"

// Costo: peso inicial − kg de compra vendidos − enviados a secados no cancelados − sacados por correcciones con pago.
private const val CONSULTA_PENDIENTE =
    "SELECT s.id AS sublote_id, s.peso_inicial_kg " +
        "- COALESCE((SELECT SUM(COALESCE(vs.kg_costo, vs.peso_kg)) FROM venta_sublote vs WHERE vs.sublote_id = s.id), 0) " +
        "- COALESCE((SELECT SUM(COALESCE(ss.kg_costo, ss.peso_enviado_kg)) FROM secado_sublote ss " +
        "INNER JOIN secado se ON se.id = ss.secado_id WHERE ss.sublote_id = s.id AND se.estado <> 'CANCELADO'), 0) " +
        "- COALESCE((SELECT SUM(a.kg_costo) FROM ajuste_sublote a WHERE a.sublote_id = s.id), 0) AS kg_costo_pendiente " +
        SOLO_CON_AJUSTES

// Gastos: lo mismo con los kg de gasto y sin restar las correcciones (los gastos ya se pagaron). Una venta o un envío
// sin kg_gasto (anterior a la versión 10) se contó con sus kg de compra.
private const val CONSULTA_PENDIENTE_DE_GASTO =
    "SELECT s.id AS sublote_id, s.peso_inicial_kg " +
        "- COALESCE((SELECT SUM(COALESCE(vs.kg_gasto, vs.kg_costo, vs.peso_kg)) FROM venta_sublote vs " +
        "WHERE vs.sublote_id = s.id), 0) " +
        "- COALESCE((SELECT SUM(COALESCE(ss.kg_gasto, ss.kg_costo, ss.peso_enviado_kg)) FROM secado_sublote ss " +
        "INNER JOIN secado se ON se.id = ss.secado_id WHERE ss.sublote_id = s.id AND se.estado <> 'CANCELADO'), 0) " +
        "AS kg_gasto_pendiente " +
        SOLO_CON_AJUSTES

@Dao
interface CostoSubloteDao {
    /** Kg de compra pendientes de cada sublote con ajustes; emite de nuevo cuando cambian ventas, secados o ajustes. */
    @Query(CONSULTA_PENDIENTE)
    fun observarPendientes(): Flow<List<KgCostoPendienteFila>>

    /** Kg de compra pendientes del sublote [id], o null si no tiene ajustes que bajen el peso. */
    @Query("SELECT kg_costo_pendiente FROM ($CONSULTA_PENDIENTE) WHERE sublote_id = :id")
    suspend fun pendiente(id: Long): Double?

    /** Kg de gasto pendientes del sublote [id], o null si no tiene ajustes que bajen el peso. */
    @Query("SELECT kg_gasto_pendiente FROM ($CONSULTA_PENDIENTE_DE_GASTO) WHERE sublote_id = :id")
    suspend fun pendienteDeGasto(id: Long): Double?
}
