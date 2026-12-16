package com.cafesmart.app.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cafesmart.app.data.finanzas.AlmacenClaveFinancieraLocal
import com.cafesmart.app.data.finanzas.ClaveGuardada
import com.cafesmart.app.data.limites.AlmacenLimitesPreferencias
import com.cafesmart.app.data.negocio.AlmacenNegocioPendiente
import com.cafesmart.app.data.negocio.NegocioPendiente
import com.cafesmart.app.data.session.PreferenciaSesionLocal
import com.cafesmart.app.data.session.recordarTrasIngresar
import com.cafesmart.app.viewmodel.limites.LimitesDeEntrada
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Lo que la app guarda en SharedPreferences, con Android real: límites de entrada por cuenta, el negocio pendiente de
// guardar, «Recordar mi cuenta» y la clave financiera. Usa cuentas de prueba («qa-cobertura-…») que se borran al
// final; las preferencias de sesión, que no van por cuenta, se restauran como estaban.
@RunWith(AndroidJUnit4::class)
class PersistenciaLocalTest {

    private val contexto: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val uidA = "qa-cobertura-A"
    private val uidB = "qa-cobertura.B/raro"
    private val sesion = contexto.getSharedPreferences("sesion", Context.MODE_PRIVATE)
    private lateinit var sesionAntes: Map<String, *>

    @Before fun guardarSesion() { sesionAntes = HashMap(sesion.all) }

    @After fun limpiar() {
        AlmacenLimitesPreferencias(contexto, uidA).borrar()
        AlmacenLimitesPreferencias(contexto, uidB).borrar()
        AlmacenNegocioPendiente.de(contexto).borrar(uidA)
        AlmacenClaveFinancieraLocal(contexto).apply { borrar(uidA); guardarFallos(uidA, emptyList()) }
        contexto.getSharedPreferences("finanzas", Context.MODE_PRIVATE).edit().remove("$uidA.fallos").commit()
        sesion.edit().clear().apply {
            sesionAntes.forEach { (k, v) ->
                when (v) { is Boolean -> putBoolean(k, v); is String -> putString(k, v) }
            }
        }.commit()
    }

    // ── Límites de entrada ────────────────────────────────

    @Test fun sinLimitesGuardadosSeLeeNull() {
        assertNull(AlmacenLimitesPreferencias(contexto, uidA).leer())
    }

    @Test fun losLimitesSeGuardanPorCuentaYSobrevivenAOtraInstancia() {
        val propios = LimitesDeEntrada(pesoMinimoKg = 2, pesoMaximoKg = 900, precioKgMinimoCop = 500, precioKgMaximoCop = 90_000,
            gastoMinimoCop = 1_000, gastoMaximoCop = 5_000_000)
        AlmacenLimitesPreferencias(contexto, uidA).guardar(propios)

        assertEquals(propios, AlmacenLimitesPreferencias(contexto, uidA).leer())
        // Otra cuenta (y un uid con caracteres raros) no ve esos límites.
        assertNull(AlmacenLimitesPreferencias(contexto, uidB).leer())
    }

    @Test fun borrarVuelveALosPredeterminados() {
        val almacen = AlmacenLimitesPreferencias(contexto, uidA)
        almacen.guardar(LimitesDeEntrada.PREDETERMINADOS)
        almacen.borrar()
        assertNull(almacen.leer())
    }

    @Test fun unLimiteDanadoSeIgnoraEnVezDeTumbarLaApp() {
        val prefs = contexto.getSharedPreferences("limites_de_entrada_$uidA", Context.MODE_PRIVATE)
        // Mínimo mayor que el máximo: LimitesDeEntrada lo rechaza al crearse.
        prefs.edit().putInt("peso_min_kg", 500).putInt("peso_max_kg", 10).putInt("precio_kg_min_cop", 1)
            .putInt("precio_kg_max_cop", 2).putLong("gasto_min_cop", 1).putLong("gasto_max_cop", 2).commit()
        assertNull(AlmacenLimitesPreferencias(contexto, uidA).leer())
    }

    @Test fun sinSesionSeUsaUnArchivoPropio() {
        val sinSesion = AlmacenLimitesPreferencias(contexto, null)
        val antes = sinSesion.leer()
        assertEquals(antes, AlmacenLimitesPreferencias(contexto, null).leer())
    }

    // ── Negocio pendiente ─────────────────────────────────

    @Test fun elNegocioPendienteSeGuardaLeeYBorraPorCuenta() {
        val almacen = AlmacenNegocioPendiente.de(contexto)
        assertNull(almacen.leer(uidA))
        almacen.guardar(uidA, NegocioPendiente("Negocio Demo", "COOPERATIVA", "3000000000"))
        assertEquals(NegocioPendiente("Negocio Demo", "COOPERATIVA", "3000000000"), almacen.leer(uidA))
        assertNull(almacen.leer(uidB))
        almacen.borrar(uidA)
        assertNull(almacen.leer(uidA))
    }

    // ── Recordar mi cuenta ────────────────────────────────

    @Test fun recordarCuentaGuardaElCorreoYDesmarcarLoBorra() {
        val pref = PreferenciaSesionLocal(contexto)
        sesion.edit().clear().commit()
        assertTrue("sin dato vale true, como la casilla", pref.recordar())
        assertEquals("", pref.correoRecordado())

        recordarTrasIngresar(pref, recordar = true, correo = "  demo@cafesmart.test ")
        assertTrue(pref.recordar())
        assertEquals("demo@cafesmart.test", PreferenciaSesionLocal(contexto).correoRecordado())

        // Con Google el correo puede llegar vacío: se conserva el anterior.
        recordarTrasIngresar(pref, recordar = true, correo = "")
        assertEquals("demo@cafesmart.test", pref.correoRecordado())

        recordarTrasIngresar(pref, recordar = false, correo = "demo@cafesmart.test")
        assertFalse(pref.recordar())
        assertEquals("", pref.correoRecordado())
    }

    // ── Clave financiera ──────────────────────────────────

    @Test fun laClaveFinancieraSeGuardaSinLaClaveYSeBorra() {
        val almacen = AlmacenClaveFinancieraLocal(contexto)
        assertNull(almacen.leer(uidA))
        val clave = ClaveGuardada("PBKDF2WithHmacSHA256", 1_000, "c2FsLWRlbW8=", "aGFzaC1kZW1v")
        almacen.guardar(uidA, clave)
        assertEquals(clave, AlmacenClaveFinancieraLocal(contexto).leer(uidA))
        almacen.borrar(uidA)
        assertNull(almacen.leer(uidA))
    }

    @Test fun losFallosRecientesSobrevivenYUnDatoDanadoSeDescarta() {
        val almacen = AlmacenClaveFinancieraLocal(contexto)
        assertTrue(almacen.leerFallos(uidA).isEmpty())
        almacen.guardarFallos(uidA, listOf(1_000L, 2_000L))
        assertEquals(listOf(1_000L, 2_000L), AlmacenClaveFinancieraLocal(contexto).leerFallos(uidA))
        contexto.getSharedPreferences("finanzas", Context.MODE_PRIVATE).edit().putString("$uidA.fallos", "5,x,7").commit()
        assertEquals(listOf(5L, 7L), almacen.leerFallos(uidA))
    }
}
