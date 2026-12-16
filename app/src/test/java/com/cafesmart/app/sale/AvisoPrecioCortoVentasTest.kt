package com.cafesmart.app.sale

import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.viewmodel.purchase.MENSAJE_PRECIO
import com.cafesmart.app.viewmodel.sale.MENSAJE_REVISA_CAMPOS_PASO2
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// En el paso 2 el precio que falta no se marca hasta salir del campo o pulsar "Continuar".
// Sublotes de ejemplo: 5 (calidad buena, 200 kg) y 8 (calidad regular).
class AvisoPrecioCortoVentasTest {

    @get:Rule val principal = PrincipalDeVentasRule()

    private fun SaleViewModel.errorDe(calidad: Calidad) = uiState.value.grupos.first { it.calidad == calidad }.precio!!.error

    @Test
    fun alElegirUnSublote_elCampoSeVeNormalYContinuarEstaActivo() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5) }
        assertNull(vm.errorDe(Calidad.BUENA))
        assertNull(vm.uiState.value.mensajePendientePaso2)
        assertTrue(vm.uiState.value.botonContinuarPaso2Activo)
    }

    @Test
    fun sinSubloteElegido_continuarSigueApagado() {
        val vm = viewModelDeVentasDePrueba()
        assertFalse(vm.uiState.value.botonContinuarPaso2Activo)
        assertFalse(vm.intentarContinuarPaso2())
    }

    @Test
    fun alPulsarContinuar_marcaCadaCalidadSinPrecio() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5, 8) }
        assertFalse(vm.intentarContinuarPaso2())
        assertEquals("Escribe el precio por kg de la calidad buena.", vm.errorDe(Calidad.BUENA))
        assertEquals("Escribe el precio por kg de la calidad regular.", vm.errorDe(Calidad.REGULAR))
        assertEquals(MENSAJE_REVISA_CAMPOS_PASO2, vm.uiState.value.mensajePendientePaso2)
    }

    @Test
    fun alSalirDelCampoVacio_seMarcaSoloEseCampoSinAvisoAbajo() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5, 8) }
        vm.salirDePrecio(Calidad.BUENA)
        assertEquals("Escribe el precio por kg de la calidad buena.", vm.errorDe(Calidad.BUENA))
        assertNull(vm.errorDe(Calidad.REGULAR))
        assertNull(vm.uiState.value.mensajePendientePaso2)
    }

    @Test
    fun precioCorto_seMarcaAlPulsarContinuar() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5)
            cambiarPrecio(Calidad.BUENA, "500")
        }
        assertNull(vm.errorDe(Calidad.BUENA))
        assertFalse(vm.intentarContinuarPaso2())
        assertEquals(MENSAJE_PRECIO, vm.errorDe(Calidad.BUENA))
    }

    @Test
    fun conPrecioValido_continuarAvanzaSinAvisos() {
        val vm = viewModelDeVentasDePrueba().apply {
            elegir(5)
            cambiarPrecio(Calidad.BUENA, "5000")
        }
        assertTrue(vm.intentarContinuarPaso2())
        assertNull(vm.uiState.value.mensajePendientePaso2)
    }

    @Test
    fun alQuitarElSublote_elCampoVuelveASalirNormal() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5) }
        vm.intentarContinuarPaso2()
        vm.elegir(5)
        vm.elegir(5)
        assertNull(vm.errorDe(Calidad.BUENA))
        assertNull(vm.uiState.value.mensajePendientePaso2)
    }
}
