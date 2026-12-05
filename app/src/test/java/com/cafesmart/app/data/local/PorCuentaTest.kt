package com.cafesmart.app.data.local

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

// PorCuenta entrega el valor de la cuenta con sesión; CuentaLocal nombra una base distinta por cuenta.
class PorCuentaTest {
    @After fun restaurar() { CuentaLocal.uidActual = { null } }

    @Test fun cadaCuentaTieneSuValorYAlVolverEsElMismo() {
        var uid: String? = "A"
        CuentaLocal.uidActual = { uid }
        val repo = PorCuenta { Any() }
        val deA = repo.actual()
        uid = "B"
        val deB = repo.actual()
        assertNotSame(deA, deB)
        uid = "A"
        assertSame(deA, repo.actual())
    }

    @Test fun nombresDeBasePorCuentaYModo() {
        assertEquals("cafesmart-abc.db", CuentaLocal.nombreDeBase("abc", demo = false))
        assertEquals("cafesmart-demo-abc.db", CuentaLocal.nombreDeBase("abc", demo = true))
        assertEquals("cafesmart-sin-sesion.db", CuentaLocal.nombreDeBase(null, demo = false))
        assertEquals("cafesmart-a_b.db", CuentaLocal.nombreDeBase("a/b", demo = false))   // nunca sale de la carpeta
    }
}
