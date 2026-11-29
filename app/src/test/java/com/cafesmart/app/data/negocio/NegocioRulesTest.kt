package com.cafesmart.app.data.negocio

import com.cafesmart.app.data.local.NegocioEntity
import com.cafesmart.app.ui.auth.BusinessType
import org.junit.Assert.assertEquals
import org.junit.Test

class NegocioRulesTest {

    @Test
    fun armaElNegocioConElUidYLosDatosDelRegistro() {
        val n = negocioDesdeRegistro("u1", "Café La Esperanza", BusinessType.COOPERATIVA.name, "3001234567", 1_000L)
        assertEquals(
            NegocioEntity(
                uid = "u1", nombre = "Café La Esperanza", tipo = "COOPERATIVA", telefono = "3001234567",
                capacidadBodegaKg = 3_000.0, creadoEn = 1_000L,
            ),
            n
        )
    }

    @Test
    fun quitaLosEspaciosDelNombreYDelTelefono() {
        val n = negocioDesdeRegistro("u1", "  Café La Esperanza ", "COMPRAVENTA", " 3001234567 ", 0L)
        assertEquals("Café La Esperanza", n.nombre)
        assertEquals("3001234567", n.telefono)
    }

    // Se guarda el nombre del enum, no la etiqueta: cambiar el texto visible no rompe lo guardado.
    @Test
    fun elTipoSeGuardaComoNombreDelEnum() {
        BusinessType.entries.forEach {
            assertEquals(it.name, negocioDesdeRegistro("u1", "X", it.name, "1", 0L).tipo)
        }
    }

    // La bodega empieza en 3.000 kg y el bulto en 40,7 kg; los dos se cambian en Ajustes.
    @Test
    fun alRegistrarseLaBodegaEmpiezaEn3000YElBultoEn40Coma7() {
        val n = negocioDesdeRegistro("u1", "X", "COMPRAVENTA", "1", 0L)
        assertEquals(3_000.0, n.capacidadBodegaKg, 0.0)
        assertEquals(40.7, n.pesoBultoKg, 0.0)
    }

    // BOD-08 y BOD-09: solo se completa la capacidad que nunca se configuró.
    @Test
    fun capacidadInicialSoloParaLaBodegaSinConfigurar() {
        val sin = NegocioEntity(uid = "u1", nombre = "X", tipo = "COMPRAVENTA", telefono = "1", creadoEn = 0L)
        assertEquals(3_000.0, conCapacidadInicial(sin)!!.capacidadBodegaKg, 0.0)
        assertEquals("X", conCapacidadInicial(sin)!!.nombre)
        for (kg in listOf(5_000.0, 8_000.0, 2_500.0)) {
            assertEquals(null, conCapacidadInicial(sin.copy(capacidadBodegaKg = kg)))
        }
    }
}
