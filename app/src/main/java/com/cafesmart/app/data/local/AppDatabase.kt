package com.cafesmart.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// Base de datos local de la app. Tiene Negocio, Productor, Compra, Lote, Sublote, Gasto, GastoSublote,
// Cliente, Venta, VentaSublote, Secado, SecadoSublote y AjusteSublote.
// Las demás entidades se agregan aquí mismo, en la lista entities, con su DAO abstracto.
// Al agregar entidades o cambiar columnas hay que subir version y escribir su migración en Migraciones.kt
// (nunca se borra la base para subir de versión).

@Database(
    entities = [
        NegocioEntity::class,
        ProductorEntity::class,
        CompraEntity::class,
        LoteEntity::class,
        SubloteEntity::class,
        GastoEntity::class,
        GastoSubloteEntity::class,
        SecadoEntity::class,
        SecadoSubloteEntity::class,
        ClienteEntity::class,
        VentaEntity::class,
        VentaSubloteEntity::class,
        AjusteSubloteEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun negocioDao(): NegocioDao
    abstract fun productorDao(): ProductorDao
    abstract fun compraDao(): CompraDao
    abstract fun loteDao(): LoteDao
    abstract fun subloteDao(): SubloteDao
    abstract fun gastoDao(): GastoDao
    abstract fun secadoDao(): SecadoDao
    abstract fun clienteDao(): ClienteDao
    abstract fun ventaDao(): VentaDao
    abstract fun ajusteSubloteDao(): AjusteSubloteDao
    abstract fun movimientosSubloteDao(): MovimientosSubloteDao

    companion object {
        private const val NOMBRE = "cafesmart.db"

        @Volatile
        private var instancia: AppDatabase? = null

        /** Una sola instancia para toda la app (abrir la base es costoso). */
        fun obtener(context: Context): AppDatabase =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NOMBRE)
                    .addMigrations(*MIGRACIONES)
                    .build()
                    .also { instancia = it }
            }
    }
}
