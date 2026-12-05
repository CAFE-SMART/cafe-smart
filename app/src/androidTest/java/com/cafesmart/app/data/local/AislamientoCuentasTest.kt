package com.cafesmart.app.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cafesmart.app.BuildConfig
import com.cafesmart.app.data.seed.cargarDemoSiCorresponde
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// Aislamiento por cuenta y modo demostración con bases Room reales del teléfono, pero de cuentas SINTÉTICAS
// (uid inventados): nunca abre la base de una cuenta real y borra sus archivos al terminar.
@RunWith(AndroidJUnit4::class)
class AislamientoCuentasTest {
    private val contexto = ApplicationProvider.getApplicationContext<Context>()
    private val a = "uid-sintetico-a-${System.nanoTime()}"
    private val b = "uid-sintetico-b-${System.nanoTime()}"

    @After fun limpiar() {
        listOf(a, b).forEach { uid ->
            listOf(false, true).forEach { demo ->
                val nombre = CuentaLocal.nombreDeBase(uid, demo)
                runCatching { AppDatabase.obtener(contexto, uid).close() }
                contexto.deleteDatabase(nombre)
            }
        }
    }

    private fun productor(nombre: String, documento: String) =
        ProductorEntity(nombre = nombre, documento = documento, tipoDocumento = "CC")

    @Test fun losRegistrosDeUnaCuentaNoAparecenEnOtra() = runBlocking {
        val baseA = AppDatabase.obtener(contexto, a)
        val baseB = AppDatabase.obtener(contexto, b)
        assertNotEquals(CuentaLocal.nombreDeBase(a), CuentaLocal.nombreDeBase(b))
        baseA.productorDao().insertar(productor("Productor de A", "1000001"))
        baseB.productorDao().insertar(productor("Productor de B", "2000002"))
        baseA.negocioDao().guardar(NegocioEntity(a, "Negocio A", "COMPRAVENTA", "3000000001", creadoEn = 1L))

        assertEquals(listOf("Productor de A"), baseA.productorDao().listar().map { it.nombre })
        assertEquals(listOf("Productor de B"), baseB.productorDao().listar().map { it.nombre })
        // B no ve el negocio de A, ni siquiera preguntando por el uid de A: está en otro archivo.
        assertEquals(null, baseB.negocioDao().observar(a).firstOrNull())
        // "Volver" a A (otra lectura de la misma cuenta) encuentra sus registros.
        assertEquals("Productor de A", AppDatabase.obtener(contexto, a).productorDao().listar().single().nombre)
    }

    @Test fun unaOperacionIniciadaPorUnaCuentaNoEscribeEnLaBaseDeOtra() = runBlocking {
        val anterior = CuentaLocal.uidActual
        try {
            CuentaLocal.uidActual = { a }
            val repoDeA = com.cafesmart.app.data.purchase.PurchaseRepository.de(contexto)   // ligado a la base de A
            CuentaLocal.uidActual = { b }                                                   // cambia la sesión
            repoDeA.guardarProductor(com.cafesmart.app.data.model.Productor(nombre = "Iniciado por A", documento = "3000003"))
            assertEquals(listOf("Iniciado por A"), AppDatabase.obtener(contexto, a).productorDao().listar().map { it.nombre })
            assertTrue(AppDatabase.obtener(contexto, b).productorDao().listar().isEmpty())
            // Lo que se abra ahora (sesión de B) ya es de B.
            assertTrue(com.cafesmart.app.data.purchase.PurchaseRepository.de(contexto).listarProductores().isEmpty())
        } finally { CuentaLocal.uidActual = anterior }
    }

    @Test fun sinSesionSeUsaUnaBaseVaciaPropia() {
        assertEquals("cafesmart-sin-sesion.db", CuentaLocal.nombreDeBase(null, demo = false))
        assertNotEquals(CuentaLocal.BASE_ANTERIOR_SIN_DUENO, CuentaLocal.nombreDeBase(null, demo = false))
    }

    @Test fun laDemostracionSoloCargaConLaPropiedadYEnSuPropiaBase() = runBlocking {
        cargarDemoSiCorresponde(contexto, a)
        cargarDemoSiCorresponde(contexto, a)   // reiniciar no duplica
        if (BuildConfig.DATOS_DEMO) {
            val real = baseReal(a)
            val demo = AppDatabase.obtener(contexto, a)   // en la variante demo, obtener() abre la base demo
            // Semilla de compras + ampliación (ventas, gastos y secados): el inventario resulta de esas operaciones.
            assertTrue(demo.subloteDao().listar().isNotEmpty())
            assertTrue(demo.ventaDao().listar().isNotEmpty())
            val ventas = demo.ventaDao().listar().size
            val kg = demo.subloteDao().listar().sumOf { it.pesoDisponibleKg }
            cargarDemoSiCorresponde(contexto, a)          // otra apertura: no duplica nada
            assertEquals(ventas, demo.ventaDao().listar().size)
            assertEquals(kg, demo.subloteDao().listar().sumOf { it.pesoDisponibleKg }, 0.001)
            // La base real de la cuenta y la de otra cuenta quedan vacías.
            assertTrue(real.productorDao().listar().isEmpty())
            assertTrue(AppDatabase.obtener(contexto, b).subloteDao().listar().isEmpty())
            real.close()
        } else {
            // Compilación normal: no se crea ningún dato de ejemplo.
            assertTrue(AppDatabase.obtener(contexto, a).productorDao().listar().isEmpty())
            assertTrue(AppDatabase.obtener(contexto, a).subloteDao().listar().isEmpty())
        }
    }

    /** La base REAL de [uid] aunque la variante sea de demostración (para comprobar que no se contamina). */
    private fun baseReal(uid: String): AppDatabase =
        androidx.room.Room.databaseBuilder(contexto, AppDatabase::class.java, CuentaLocal.nombreDeBase(uid, demo = false))
            .addMigrations(*MIGRACIONES).build()
}
