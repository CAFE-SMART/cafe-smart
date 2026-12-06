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
    version = 10,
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
    abstract fun costoSubloteDao(): CostoSubloteDao

    companion object {
        // Una instancia por archivo (abrir la base es costoso). Cada cuenta tiene su archivo: ver CuentaLocal.
        private val instancias = HashMap<String, AppDatabase>()

        /** Base de la cuenta con sesión iniciada (o la de "sin sesión", vacía). */
        fun obtener(context: Context): AppDatabase = obtener(context, CuentaLocal.uidActual())

        /** Base de la cuenta [uid]: solo sus registros. Nunca abre la base de otra cuenta. */
        fun obtener(context: Context, uid: String?): AppDatabase {
            val nombre = CuentaLocal.nombreDeBase(uid)
            return synchronized(instancias) {
                instancias.getOrPut(nombre) {
                    Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, nombre)
                        .addMigrations(*MIGRACIONES)
                        .build()
                }
            }
        }
    }
}
