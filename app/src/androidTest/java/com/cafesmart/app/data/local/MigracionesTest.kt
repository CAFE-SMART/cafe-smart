package com.cafesmart.app.data.local

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Migración 3 → 4 con una base de prueba (nunca la de la app): se arma la base vieja con el mismo SQL
// que generaba Room en esa versión, se le ponen compras, sublotes y gastos ficticios y se abre con la versión
// actual. Room valida que el esquema final sea idéntico al de las entidades; si no, la prueba falla.
@RunWith(AndroidJUnit4::class)
class MigracionesTest {

    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext
    private val nombre = "migraciones-prueba-${System.nanoTime()}.db"

    // Cada prueba borra solo su propia base temporal (con su -wal/-shm/-journal), así no se acumulan en la app.
    @After fun borrarBaseTemporal() { contexto.deleteDatabase(nombre) }


    private val esquemaV3 = listOf(
        "CREATE TABLE IF NOT EXISTS `negocio` (`uid` TEXT NOT NULL, `nombre` TEXT NOT NULL, `tipo` TEXT NOT NULL, `telefono` TEXT NOT NULL, `capacidad_bodega_kg` REAL NOT NULL, `peso_bulto_kg` REAL NOT NULL, `creado_en` INTEGER NOT NULL, PRIMARY KEY(`uid`))",
        "CREATE TABLE IF NOT EXISTS `productor` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nombre` TEXT NOT NULL, `documento` TEXT NOT NULL, `tipo_documento` TEXT NOT NULL, `telefono` TEXT NOT NULL)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_productor_documento` ON `productor` (`documento`)",
        "CREATE TABLE IF NOT EXISTS `compra` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `productor_id` INTEGER, `fecha` INTEGER NOT NULL, `total_pagado` INTEGER NOT NULL, FOREIGN KEY(`productor_id`) REFERENCES `productor`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
        "CREATE INDEX IF NOT EXISTS `index_compra_productor_id` ON `compra` (`productor_id`)",
        "CREATE TABLE IF NOT EXISTS `lote` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `tipo_cafe` TEXT NOT NULL, `calidad` TEXT NOT NULL)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_lote_tipo_cafe_calidad` ON `lote` (`tipo_cafe`, `calidad`)",
        "CREATE TABLE IF NOT EXISTS `sublote` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `lote_id` INTEGER NOT NULL, `compra_id` INTEGER, `secado_id` INTEGER, `peso_inicial_kg` REAL NOT NULL, `peso_disponible_kg` REAL NOT NULL, `costo_kg` INTEGER NOT NULL, `fecha_ingreso` INTEGER NOT NULL, `humedad_porcentaje` REAL, `factor_rendimiento` INTEGER, FOREIGN KEY(`lote_id`) REFERENCES `lote`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`compra_id`) REFERENCES `compra`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
        "CREATE INDEX IF NOT EXISTS `index_sublote_lote_id` ON `sublote` (`lote_id`)",
        "CREATE INDEX IF NOT EXISTS `index_sublote_compra_id` ON `sublote` (`compra_id`)",
        "CREATE INDEX IF NOT EXISTS `index_sublote_secado_id` ON `sublote` (`secado_id`)",
        "CREATE TABLE IF NOT EXISTS `gasto` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `concepto` TEXT NOT NULL, `descripcion` TEXT NOT NULL, `tipo` TEXT NOT NULL, `monto` INTEGER NOT NULL, `fecha` INTEGER NOT NULL, `estado_pago` TEXT NOT NULL, `aplica_a` TEXT NOT NULL, `secado_id` INTEGER)",
        "CREATE INDEX IF NOT EXISTS `index_gasto_secado_id` ON `gasto` (`secado_id`)",
        "CREATE TABLE IF NOT EXISTS `gasto_sublote` (`gasto_id` INTEGER NOT NULL, `sublote_id` INTEGER NOT NULL, `monto_asignado` INTEGER NOT NULL, PRIMARY KEY(`gasto_id`, `sublote_id`), FOREIGN KEY(`gasto_id`) REFERENCES `gasto`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`sublote_id`) REFERENCES `sublote`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
        "CREATE INDEX IF NOT EXISTS `index_gasto_sublote_sublote_id` ON `gasto_sublote` (`sublote_id`)",
        "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
    )

    // Datos ficticios de una instalación con la versión 3: 834 kg en dos sublotes, una compra y un gasto repartido.
    private fun datosV3(db: SQLiteDatabase) {
        db.execSQL("INSERT INTO negocio VALUES ('uid-qa', 'Negocio QA', 'COMPRAVENTA', '3000000000', 5000.0, 40.7, 1700000000000)")
        db.execSQL("INSERT INTO productor (id, nombre, documento, tipo_documento, telefono) VALUES (1, 'Productor QA', '1000000001', 'CC', '')")
        db.execSQL("INSERT INTO compra (id, productor_id, fecha, total_pagado) VALUES (1, 1, 1700000000000, 11676000)")
        db.execSQL("INSERT INTO lote (id, tipo_cafe, calidad) VALUES (1, 'VERDE', 'BUENA'), (2, 'PERGAMINO', 'BUENA')")
        db.execSQL("INSERT INTO sublote (id, lote_id, compra_id, peso_inicial_kg, peso_disponible_kg, costo_kg, fecha_ingreso, humedad_porcentaje, factor_rendimiento) VALUES (1, 1, 1, 500.0, 500.0, 14000, 1700000000000, 52.0, NULL), (2, 2, 1, 334.0, 334.0, 14000, 1700000000000, NULL, 92)")
        db.execSQL("INSERT INTO gasto (id, concepto, descripcion, tipo, monto, fecha, estado_pago, aplica_a, secado_id) VALUES (1, 'Transporte', '', 'TRANSPORTE', 120000, 1700000000000, 'PAGADO', 'SUBLOTES', NULL)")
        db.execSQL("INSERT INTO gasto_sublote (gasto_id, sublote_id, monto_asignado) VALUES (1, 1, 72000), (1, 2, 48000)")
    }

    private fun crearBase(version: Int, extra: (SQLiteDatabase) -> Unit = {}) {
        val db = SQLiteDatabase.openOrCreateDatabase(contexto.getDatabasePath(nombre).apply { parentFile?.mkdirs() }, null)
        esquemaV3.forEach(db::execSQL)
        datosV3(db)
        extra(db)
        db.version = version
        db.close()
    }

    private fun abrirActual() = Room.databaseBuilder(contexto, AppDatabase::class.java, nombre)
        .addMigrations(*MIGRACIONES)
        .allowMainThreadQueries()
        .build()

    private fun comprobarDatosV3(db: AppDatabase) = runBlocking {
        assertEquals(1, db.productorDao().listar().size)
        assertEquals(1, db.compraDao().listar().size)
        assertEquals(2, db.loteDao().listar().size)
        val kg = db.subloteDao().listar().sumOf { it.pesoDisponibleKg }
        assertEquals(834.0, kg, 0.0)
        assertEquals(1, db.gastoDao().listarGastos().size)
        // Integridad: ninguna llave foránea rota y PRAGMA integrity_check en ok.
        db.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
        db.openHelper.writableDatabase.query("PRAGMA integrity_check").use { it.moveToFirst(); assertEquals("ok", it.getString(0)) }
        db.openHelper.writableDatabase.query("SELECT COUNT(*) FROM gasto_sublote").use { it.moveToFirst(); assertEquals(2, it.getInt(0)) }
    }

    // Tablas que agrega la versión 4 (mismo SQL que MIGRACION_3_4).
    private fun tablasV4(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `cliente` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nombre` TEXT NOT NULL, `documento` TEXT NOT NULL, `tipo_documento` TEXT NOT NULL, `telefono` TEXT NOT NULL)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_cliente_documento` ON `cliente` (`documento`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `venta` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `cliente_id` INTEGER, `fecha` INTEGER NOT NULL, `total_recibido` INTEGER NOT NULL, FOREIGN KEY(`cliente_id`) REFERENCES `cliente`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_venta_cliente_id` ON `venta` (`cliente_id`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `venta_sublote` (`venta_id` INTEGER NOT NULL, `sublote_id` INTEGER NOT NULL, `peso_kg` REAL NOT NULL, `precio_kg` INTEGER NOT NULL, PRIMARY KEY(`venta_id`, `sublote_id`), FOREIGN KEY(`venta_id`) REFERENCES `venta`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`sublote_id`) REFERENCES `sublote`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_venta_sublote_venta_id` ON `venta_sublote` (`venta_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_venta_sublote_sublote_id` ON `venta_sublote` (`sublote_id`)")
    }

    // Una instalación v4 con ventas: un cliente, una venta de los dos sublotes (que además tienen gasto repartido).
    private fun ventasV4(db: SQLiteDatabase) {
        tablasV4(db)
        db.execSQL("INSERT INTO cliente (id, nombre, documento, tipo_documento, telefono) VALUES (1, 'Cliente QA', '900000001', 'NIT', '')")
        db.execSQL("INSERT INTO venta (id, cliente_id, fecha, total_recibido) VALUES (1, 1, 1700000100000, 600000)")
        db.execSQL("INSERT INTO venta_sublote (venta_id, sublote_id, peso_kg, precio_kg) VALUES (1, 1, 20.0, 15000), (1, 2, 20.0, 15000)")
        db.execSQL("UPDATE sublote SET peso_disponible_kg = peso_disponible_kg - 20.0")
    }

    private fun contar(db: AppDatabase, sql: String): Int =
        db.openHelper.readableDatabase.query(sql).use { it.moveToFirst(); it.getInt(0) }

    // La base actual (v10) llevada a como era la v8: ajuste_sublote sin tipo ni kg_costo, y venta_sublote y
    // secado_sublote sin kg_costo (se reconstruyen con su SQL de la v8, con los mismos datos).
    private fun aVersion8(db: SQLiteDatabase) {
        db.execSQL("PRAGMA foreign_keys = OFF")
        db.execSQL("DROP TABLE ajuste_sublote")
        db.execSQL("CREATE TABLE IF NOT EXISTS `ajuste_sublote` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sublote_id` INTEGER NOT NULL, `peso_anterior_kg` REAL NOT NULL, `peso_nuevo_kg` REAL NOT NULL, `humedad_porcentaje` REAL, `factor_rendimiento` INTEGER, `motivo` TEXT, `fecha` INTEGER NOT NULL, FOREIGN KEY(`sublote_id`) REFERENCES `sublote`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_ajuste_sublote_sublote_id` ON `ajuste_sublote` (`sublote_id`)")
        db.execSQL("CREATE TABLE `_vs8` (`venta_id` INTEGER NOT NULL, `sublote_id` INTEGER NOT NULL, `peso_kg` REAL NOT NULL, `precio_kg` INTEGER NOT NULL, `costo_kg_registrado` INTEGER, `gastos_registrados` INTEGER, `ultimo_gasto_id` INTEGER, PRIMARY KEY(`venta_id`, `sublote_id`), FOREIGN KEY(`venta_id`) REFERENCES `venta`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`sublote_id`) REFERENCES `sublote`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
        db.execSQL("INSERT INTO `_vs8` SELECT `venta_id`, `sublote_id`, `peso_kg`, `precio_kg`, `costo_kg_registrado`, `gastos_registrados`, `ultimo_gasto_id` FROM `venta_sublote`")
        db.execSQL("DROP TABLE `venta_sublote`")
        db.execSQL("ALTER TABLE `_vs8` RENAME TO `venta_sublote`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_venta_sublote_venta_id` ON `venta_sublote` (`venta_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_venta_sublote_sublote_id` ON `venta_sublote` (`sublote_id`)")
        db.execSQL("CREATE TABLE `_ss8` (`secado_id` INTEGER NOT NULL, `sublote_id` INTEGER NOT NULL, `peso_enviado_kg` REAL NOT NULL, PRIMARY KEY(`secado_id`, `sublote_id`), FOREIGN KEY(`secado_id`) REFERENCES `secado`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`sublote_id`) REFERENCES `sublote`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )")
        db.execSQL("INSERT INTO `_ss8` SELECT `secado_id`, `sublote_id`, `peso_enviado_kg` FROM `secado_sublote`")
        db.execSQL("DROP TABLE `secado_sublote`")
        db.execSQL("ALTER TABLE `_ss8` RENAME TO `secado_sublote`")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_secado_sublote_sublote_id` ON `secado_sublote` (`sublote_id`)")
        db.version = 8
    }

    // Un teléfono que ya tenía la merma de ajustes (v9) solo recibe kg_gasto, vacío: sus ventas quedan igual.
    @Test
    fun de9a10AgregaLosKgDeGastoSinCambiarDatos() {
        crearBase(4, ::ventasV4)
        abrirActual().apply { openHelper.writableDatabase }.close()
        SQLiteDatabase.openDatabase(contexto.getDatabasePath(nombre).path, null, SQLiteDatabase.OPEN_READWRITE).use {
            aVersion8(it)
            it.execSQL("ALTER TABLE `ajuste_sublote` ADD COLUMN `tipo` TEXT NOT NULL DEFAULT 'MERMA'")
            it.execSQL("ALTER TABLE `ajuste_sublote` ADD COLUMN `kg_costo` REAL NOT NULL DEFAULT 0")
            it.execSQL("ALTER TABLE `venta_sublote` ADD COLUMN `kg_costo` REAL")
            it.execSQL("ALTER TABLE `secado_sublote` ADD COLUMN `kg_costo` REAL")
            it.execSQL("UPDATE venta_sublote SET kg_costo = peso_kg")
            it.version = 9
        }
        val db = abrirActual()
        try {
            assertEquals(10, db.openHelper.readableDatabase.version)
            assertEquals(2, contar(db, "SELECT COUNT(*) FROM venta_sublote WHERE kg_gasto IS NULL AND kg_costo = peso_kg"))
            assertEquals(794.0, runBlocking { db.subloteDao().listar() }.sumOf { it.pesoDisponibleKg }, 0.0)
        } finally {
            db.close()
        }
    }

    // Un teléfono con la versión 8 (#58 sin la merma de ajustes) recibe las columnas nuevas: sus ajustes quedan como
    // pérdida física sin kg de compra que salgan, y sus ventas sin kg_costo (= sus kg): no cambia ningún costo.
    @Test
    fun de8a9AgregaElTipoYLosKgDeCompraSinCambiarDatos() {
        crearBase(4, ::ventasV4)
        abrirActual().apply { openHelper.writableDatabase }.close()
        SQLiteDatabase.openDatabase(contexto.getDatabasePath(nombre).path, null, SQLiteDatabase.OPEN_READWRITE).use {
            aVersion8(it)
            it.execSQL("INSERT INTO ajuste_sublote (sublote_id, peso_anterior_kg, peso_nuevo_kg, motivo, fecha) VALUES (1, 100.0, 95.0, 'Pesaje', 1700000400000)")
        }
        val db = abrirActual()
        try {
            assertEquals(10, db.openHelper.readableDatabase.version)
            assertEquals(1, contar(db, "SELECT COUNT(*) FROM ajuste_sublote WHERE tipo = 'MERMA' AND kg_costo = 0"))
            assertEquals(2, contar(db, "SELECT COUNT(*) FROM venta_sublote WHERE kg_costo IS NULL"))
            assertEquals(794.0, runBlocking { db.subloteDao().listar() }.sumOf { it.pesoDisponibleKg }, 0.0)
        } finally {
            db.close()
        }
    }

    // Un teléfono con la versión 7 (main) recibe la tabla de ajustes (7→8) y las columnas de la merma (8→9); sus datos
    // quedan igual. La base v7 es la v8 sin ajuste_sublote.
    @Test
    fun de7a8SoloAgregaLaTablaDeAjustes() {
        crearBase(4, ::ventasV4)
        abrirActual().apply { openHelper.writableDatabase }.close()
        SQLiteDatabase.openDatabase(contexto.getDatabasePath(nombre).path, null, SQLiteDatabase.OPEN_READWRITE).use {
            aVersion8(it)
            it.execSQL("DROP TABLE ajuste_sublote")
            it.version = 7
        }
        val db = abrirActual()
        try {
            assertEquals(10, db.openHelper.readableDatabase.version)
            assertEquals(0, contar(db, "SELECT COUNT(*) FROM ajuste_sublote"))
            assertEquals(2, contar(db, "SELECT COUNT(*) FROM venta_sublote"))
            assertEquals(794.0, runBlocking { db.subloteDao().listar() }.sumOf { it.pesoDisponibleKg }, 0.0)
        } finally {
            db.close()
        }
    }

    @Test
    fun de4a5ConservaVentasGastosYSublotesConSusIds() = runBlocking<Unit> {
        crearBase(4, ::ventasV4)
        val db = abrirActual()
        try {
            assertEquals(10, db.openHelper.readableDatabase.version)   // 4→5, 5→6 (costo histórico), 6→7 (operación), 7→8 (ajustes) 8→9 (merma de ajustes) y 9→10 (kg de gasto)
            assertEquals(1, db.productorDao().listar().size)
            assertEquals(1, db.compraDao().listar().size)
            assertEquals(listOf(1L, 2L), db.subloteDao().listar().map { it.id })
            assertEquals(794.0, db.subloteDao().listar().sumOf { it.pesoDisponibleKg }, 0.0)
            assertEquals(1, contar(db, "SELECT COUNT(*) FROM cliente"))
            assertEquals(1, contar(db, "SELECT COUNT(*) FROM venta"))
            assertEquals(2, contar(db, "SELECT COUNT(*) FROM venta_sublote"))
            assertEquals(2, contar(db, "SELECT COUNT(*) FROM gasto_sublote"))
            assertEquals(120000, contar(db, "SELECT SUM(monto_asignado) FROM gasto_sublote"))
            assertEquals(0, contar(db, "SELECT COUNT(*) FROM migracion_5_secado_huerfano"))
            assertEquals(0, contar(db, "SELECT COUNT(*) FROM ajuste_sublote"))   // 7 → 8: tabla nueva y vacía
            // 5 → 6: las ventas que ya existían quedan sin costo histórico (NULL): no se inventa.
            assertEquals(2, contar(db, "SELECT COUNT(*) FROM venta_sublote WHERE costo_kg_registrado IS NULL AND gastos_registrados IS NULL AND ultimo_gasto_id IS NULL"))
            assertEquals(30000, contar(db, "SELECT SUM(peso_kg * precio_kg) FROM venta_sublote") / 20)
            // 6 → 7: compras y ventas anteriores sin identificador de operación (NULL); el índice único no los mezcla.
            assertEquals(1, contar(db, "SELECT COUNT(*) FROM compra WHERE operacion_id IS NULL"))
            assertEquals(1, contar(db, "SELECT COUNT(*) FROM venta WHERE operacion_id IS NULL"))
            val w = db.openHelper.writableDatabase
            w.execSQL("UPDATE venta SET operacion_id = 'op-unica' WHERE id = 1")
            w.execSQL("INSERT INTO venta (id, cliente_id, fecha, total_recibido, operacion_id) VALUES (2, NULL, 1700000400000, 1, NULL)")
            val repetida = runCatching {
                w.execSQL("INSERT INTO venta (id, cliente_id, fecha, total_recibido, operacion_id) VALUES (3, NULL, 1700000400000, 1, 'op-unica')")
            }.isFailure
            assertTrue(repetida)
            db.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
            db.openHelper.writableDatabase.query("PRAGMA integrity_check").use { it.moveToFirst(); assertEquals("ok", it.getString(0)) }
            // La llave nueva funciona: un sublote seco que apunta a un secado real se guarda; uno a un secado
            // inexistente no.
            val sql = db.openHelper.writableDatabase
            sql.execSQL("INSERT INTO secado (id, fecha_inicio, fecha_fin, estado, factor_rendimiento) VALUES (1, 1700000200000, 1700000300000, 'FINALIZADO', 92)")
            sql.execSQL("INSERT INTO sublote (lote_id, secado_id, peso_inicial_kg, peso_disponible_kg, costo_kg, fecha_ingreso) VALUES (1, 1, 80.0, 80.0, 17500, 1700000300000)")
            val rechazado = runCatching {
                sql.execSQL("INSERT INTO sublote (lote_id, secado_id, peso_inicial_kg, peso_disponible_kg, costo_kg, fecha_ingreso) VALUES (1, 99, 1.0, 1.0, 1, 1)")
            }.isFailure
            assertTrue(rechazado)
        } finally { db.close() }
    }

    @Test
    fun referenciaASecadoInexistenteSeRespaldaYNoSeInventaUnSecado() = runBlocking<Unit> {
        crearBase(4) {
            ventasV4(it)
            it.execSQL("UPDATE sublote SET secado_id = 7 WHERE id = 2")
            it.execSQL("UPDATE gasto SET secado_id = 7 WHERE id = 1")
        }
        val db = abrirActual()
        try {
            assertEquals(0, contar(db, "SELECT COUNT(*) FROM secado"))
            assertEquals(2, contar(db, "SELECT COUNT(*) FROM migracion_5_secado_huerfano WHERE secado_id = 7"))
            assertEquals(1, contar(db, "SELECT COUNT(*) FROM migracion_5_secado_huerfano WHERE tabla = 'sublote' AND fila_id = 2"))
            assertEquals(0, contar(db, "SELECT COUNT(*) FROM sublote WHERE secado_id IS NOT NULL"))
            // Lo demás del sublote y del gasto no cambia.
            assertEquals(2, db.subloteDao().listar().size)
            assertEquals(120000, contar(db, "SELECT monto FROM gasto WHERE id = 1"))
            assertEquals(2, contar(db, "SELECT COUNT(*) FROM venta_sublote"))
            db.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
        } finally { db.close() }
    }

    @Test
    fun de3a5EncadenaLasDosMigracionesYAdmiteVentas() {
        crearBase(3)
        val db = abrirActual()
        try {
            comprobarDatosV3(db)
            assertEquals(10, db.openHelper.readableDatabase.version)   // 4→5, 5→6 (costo histórico), 6→7 (operación), 7→8 (ajustes) 8→9 (merma de ajustes) y 9→10 (kg de gasto)
            val sql = db.openHelper.writableDatabase
            sql.execSQL("INSERT INTO cliente (id, nombre, documento, tipo_documento, telefono) VALUES (1, 'Cliente QA', '900000001', 'NIT', '')")
            sql.execSQL("INSERT INTO venta (id, cliente_id, fecha, total_recibido) VALUES (1, 1, 1700000100000, 300000)")
            sql.execSQL("INSERT INTO venta_sublote (venta_id, sublote_id, peso_kg, precio_kg) VALUES (1, 2, 20.0, 15000)")
            sql.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
            sql.query("SELECT COUNT(*) FROM venta_sublote").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        } finally { db.close() }
    }
}
