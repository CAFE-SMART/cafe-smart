package com.cafesmart.app.data.negocio

import com.cafesmart.app.data.local.NegocioEntity
import com.cafesmart.app.ui.auth.BusinessType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

// Registro del negocio y bodega inicial (EMP y BOD): se guarda lo escrito al crear la cuenta, con 3.000 kg; si falla,
// queda pendiente y se completa sin duplicar; nunca se pisa una capacidad ya configurada ni otra cuenta.
class RegistroNegocioTest {

    private class Negocios : NegocioRepository {
        val datos = MutableStateFlow<Map<String, NegocioEntity>>(emptyMap())
        var fallar = false
        var guardados = 0
        override suspend fun guardar(negocio: NegocioEntity) {
            if (fallar) throw IllegalStateException("fallo simulado")
            guardados++
            datos.value = datos.value + (negocio.uid to negocio)
        }
        override fun observar(uid: String): Flow<NegocioEntity?> = datos.map { it[uid] }
    }

    private class Pendientes : AlmacenNegocioPendiente {
        val datos = mutableMapOf<String, NegocioPendiente>()
        override fun guardar(uid: String, pendiente: NegocioPendiente) { datos[uid] = pendiente }
        override fun leer(uid: String) = datos[uid]
        override fun borrar(uid: String) { datos.remove(uid) }
    }

    private val negocios = Negocios()
    private val pendientes = Pendientes()
    private val compraventa = NegocioPendiente("Café La Esperanza", BusinessType.COMPRAVENTA.name, "3001234567")

    @Test fun emp01_bod01_registroGuardaElNegocioConBodegaDe3000() = runBlocking {
        registrarNegocio("u1", compraventa, negocios, pendientes, 10L)
        val n = negocios.datos.value.getValue("u1")
        assertEquals("Café La Esperanza", n.nombre)
        assertEquals("COMPRAVENTA", n.tipo)
        assertEquals("3001234567", n.telefono)
        assertEquals(3_000.0, n.capacidadBodegaKg, 0.0)
        assertNull(pendientes.leer("u1"))
    }

    @Test fun emp02_cooperativa() = runBlocking {
        registrarNegocio("u2", NegocioPendiente("Cooperativa Andina", BusinessType.COOPERATIVA.name, "3109876543"), negocios, pendientes, 1L)
        assertEquals("COOPERATIVA", negocios.datos.value.getValue("u2").tipo)
    }

    @Test fun emp11_emp12_falloConservaPendienteYReintentarNoDuplica() = runBlocking {
        negocios.fallar = true
        try { registrarNegocio("u1", compraventa, negocios, pendientes, 1L); fail("debía fallar") } catch (_: IllegalStateException) { }
        assertNull(negocios.datos.value["u1"])
        assertEquals(compraventa, pendientes.leer("u1"))
        negocios.fallar = false
        registrarNegocio("u1", compraventa, negocios, pendientes, 2L)
        registrarNegocio("u1", compraventa, negocios, pendientes, 3L)          // otro reintento: no lo pisa
        assertEquals(1, negocios.datos.value.size)
        assertEquals(2L, negocios.datos.value.getValue("u1").creadoEn)
    }

    @Test fun emp11_alIniciarSesionSeCompletaElRegistroPendiente() = runBlocking {
        pendientes.guardar("u1", compraventa)
        val n = asegurarNegocio("u1", negocios, pendientes, 5L)
        assertEquals("Café La Esperanza", n?.nombre)
        assertEquals(3_000.0, n!!.capacidadBodegaKg, 0.0)
        assertNull(pendientes.leer("u1"))
    }

    @Test fun bod08_cuentaExistenteSinCapacidadRecibe3000UnaVez() = runBlocking {
        negocios.guardar(NegocioEntity("u1", "Viejo", "COMPRAVENTA", "300", creadoEn = 1L))   // capacidad 0
        asegurarNegocio("u1", negocios, pendientes, 2L)
        assertEquals(3_000.0, negocios.datos.value.getValue("u1").capacidadBodegaKg, 0.0)
        assertEquals("Viejo", negocios.datos.value.getValue("u1").nombre)
        val antes = negocios.guardados
        repeat(3) { asegurarNegocio("u1", negocios, pendientes, 3L) }                          // BOD-15
        assertEquals(antes, negocios.guardados)
    }

    @Test fun bod09_capacidadConfiguradaNoSeSobrescribe() = runBlocking {
        for (kg in listOf(5_000.0, 8_000.0, 2_500.0)) {
            negocios.guardar(NegocioEntity("u1", "N", "COMPRAVENTA", "300", capacidadBodegaKg = kg, creadoEn = 1L))
            asegurarNegocio("u1", negocios, pendientes, 2L)
            assertEquals(kg, negocios.datos.value.getValue("u1").capacidadBodegaKg, 0.0)
        }
    }

    @Test fun emp06_lasEdicionesDeAjustesNoSePisanConUnPendienteViejo() = runBlocking {
        negocios.guardar(NegocioEntity("u1", "Nombre editado en Ajustes", "COOPERATIVA", "311", capacidadBodegaKg = 4_000.0, creadoEn = 1L))
        pendientes.guardar("u1", compraventa)
        asegurarNegocio("u1", negocios, pendientes, 2L)
        assertEquals("Nombre editado en Ajustes", negocios.datos.value.getValue("u1").nombre)
        assertNull(pendientes.leer("u1"))
    }

    @Test fun emp10_bod10_cadaCuentaConLoSuyoYSinInventarNegocio() = runBlocking {
        registrarNegocio("u1", compraventa, negocios, pendientes, 1L)
        // Otra cuenta sin datos de registro: no se inventa un negocio ni se copia el de u1.
        assertNull(asegurarNegocio("u2", negocios, pendientes, 2L))
        assertNull(negocios.datos.value["u2"])
        assertNotNull(negocios.datos.value["u1"])
    }

    // BOD-13: con la bodega inicial de 3.000 kg y 600 kg guardados, la ocupación es 20 % y quedan 2.400 kg.
    @Test fun bod13_ocupacionCon600KgSobre3000() {
        val o = com.cafesmart.app.viewmodel.inventory.calcularOcupacionBodega(600.0, CAPACIDAD_BODEGA_PREDETERMINADA_KG)
        assertEquals(20.0, o.porcentaje, 1e-9)
        assertEquals(com.cafesmart.app.viewmodel.inventory.EstadoBodega.NORMAL, o.estado)
        assertEquals(2_400.0, CAPACIDAD_BODEGA_PREDETERMINADA_KG - 600.0, 0.0)
    }
}
