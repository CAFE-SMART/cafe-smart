package com.cafesmart.app.data.historial

import android.content.Context
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.CompraEntity
import com.cafesmart.app.data.local.LoteEntity
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.local.TransaccionRoom
import com.cafesmart.app.data.local.VentaEntity
import com.cafesmart.app.data.local.VentaSubloteEntity

// Lectura de las compras y ventas guardadas, con lo necesario para armar sus listas. Solo lee: no cambia el esquema.

/** Una sola "foto" de las tablas que usa el historial. */
data class DatosHistorial(
    val compras: List<CompraEntity> = emptyList(),
    val ventas: List<VentaEntity> = emptyList(),
    val detallesVenta: List<VentaSubloteEntity> = emptyList(),
    val sublotes: List<SubloteEntity> = emptyList(),
    val lotes: List<LoteEntity> = emptyList(),
    val productores: Map<Long, String> = emptyMap(), // id -> nombre
    val clientes: Map<Long, String> = emptyMap(),    // id -> nombre
)

/** Interfaz para probar con JUnit sin Room. */
fun interface HistorialOperacionesRepository {
    suspend fun leer(): DatosHistorial

    companion object {
        /** Versión real: todo se lee en una transacción para que las listas sean consistentes. */
        fun de(context: Context): HistorialOperacionesRepository {
            val base = AppDatabase.obtener(context)
            val transaccion = TransaccionRoom(base)
            return HistorialOperacionesRepository {
                transaccion.ejecutar {
                    DatosHistorial(
                        compras = base.compraDao().listar(),
                        ventas = base.ventaDao().listar(),
                        detallesVenta = base.ventaDao().listarDetalles(),
                        sublotes = base.subloteDao().listar(),
                        lotes = base.loteDao().listar(),
                        productores = base.productorDao().listar().associate { it.id to it.nombre },
                        clientes = base.clienteDao().listar().associate { it.id to it.nombre },
                    )
                }
            }
        }
    }
}
