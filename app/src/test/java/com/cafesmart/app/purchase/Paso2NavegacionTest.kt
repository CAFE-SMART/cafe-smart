package com.cafesmart.app.purchase

import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.purchase.ModoProductor
import com.cafesmart.app.viewmodel.purchase.AVISO_TARJETA_VACIA
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// Paso 2 de Compras con el ViewModel real: CP-08 (ir al paso 1 y volver sin perder datos), CP-13 (dos cafés)
// y la descripción del tipo que la pantalla muestra.
@OptIn(ExperimentalCoroutinesApi::class)
class Paso2NavegacionTest {

    @Before fun preparar() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun limpiar() { Dispatchers.resetMain() }

    private fun enPaso2() = viewModelDePrueba().also {
        it.elegirModo(ModoProductor.SIN_REGISTRAR)
        it.continuarPaso1()
    }

    @Test fun alEntrar_avisaQueFaltanLosObligatorios() {
        val vm = enPaso2()
        assertEquals(2, vm.uiState.value.paso)
        assertEquals(AVISO_TARJETA_VACIA, vm.uiState.value.mensajePendientePaso2)
        assertNull(vm.uiState.value.mensajeAgregarCafe)
    }

    @Test fun irAlPaso1YVolver_conservaLoEscrito() {
        val vm = enPaso2()
        vm.cambiarTipoCafe(0, "Seco")
        vm.cambiarCalidad(0, Calidad.REGULAR)
        vm.cambiarPeso(0, "12,5")
        vm.cambiarPrecio(0, "14000")
        val antes = vm.uiState.value.cafes

        vm.volverAlPaso1()
        assertEquals(1, vm.uiState.value.paso)
        vm.continuarPaso1()

        assertEquals(2, vm.uiState.value.paso)
        assertEquals(antes, vm.uiState.value.cafes)
        assertEquals("12,5", vm.uiState.value.cafesEnPantalla[0].peso)
        assertEquals("14.000", vm.uiState.value.cafesEnPantalla[0].precio)
    }

    @Test fun descripcionDelTipo_soloParaVerdeYSeco() {
        val vm = enPaso2()
        assertNull(vm.uiState.value.cafesEnPantalla[0].descripcionTipo)
        vm.cambiarTipoCafe(0, "Verde")
        assertEquals("Verde: café que aún requiere secado.", vm.uiState.value.cafesEnPantalla[0].descripcionTipo)
        vm.cambiarTipoCafe(0, "Trillado")
        assertNull(vm.uiState.value.cafesEnPantalla[0].descripcionTipo)
    }

    @Test fun dosCafes_completosAvanzanAlPaso3() {
        val vm = enPaso2()
        vm.cambiarTipoCafe(0, "Verde"); vm.cambiarCalidad(0, Calidad.BUENA); vm.cambiarPeso(0, "25"); vm.cambiarPrecio(0, "14000")
        vm.agregarCafe()
        assertEquals("Café 2: $AVISO_TARJETA_VACIA", vm.uiState.value.mensajePendientePaso2)
        vm.cambiarTipoCafe(1, "Seco"); vm.cambiarCalidad(1, Calidad.MALA); vm.cambiarPeso(1, "10"); vm.cambiarPrecio(1, "10000")
        assertTrue(vm.uiState.value.cafesListos)
        assertEquals("35 kg", vm.uiState.value.totalKgTexto)
        assertEquals("$ 450.000", vm.uiState.value.totalEstimadoTexto)
        vm.continuarPaso2()
        assertEquals(3, vm.uiState.value.paso)
    }
}
