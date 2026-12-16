package com.cafesmart.app.purchase

import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.purchase.ModoProductor
import com.cafesmart.app.viewmodel.limites.LimitesVigentes
import com.cafesmart.app.viewmodel.purchase.MENSAJE_PESO
import com.cafesmart.app.viewmodel.purchase.MENSAJE_PRECIO
import com.cafesmart.app.viewmodel.purchase.PurchaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// Paso 2 de Compras con el ViewModel: "Continuar" pasa de bloqueado a habilitado.
// Los minimos y maximos se leen de LimitesVigentes: no se escriben a mano.
@OptIn(ExperimentalCoroutinesApi::class)
class Paso2BloqueoViewModelTest {

    @Before fun preparar() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun limpiar() { Dispatchers.resetMain() }

    private val limites get() = LimitesVigentes.actuales

    private fun enPaso2() = viewModelDePrueba().also {
        it.elegirModo(ModoProductor.SIN_REGISTRAR)
        it.continuarPaso1()
    }

    private fun PurchaseViewModel.escribir(peso: String, precio: String) {
        cambiarTipoCafe(0, "Verde")
        cambiarCalidad(0, Calidad.BUENA)
        cambiarPeso(0, peso)
        cambiarPrecio(0, precio)
    }

    private fun PurchaseViewModel.tarjeta() = uiState.value.cafesEnPantalla.single()

    private fun PurchaseViewModel.assertBloqueado() {
        assertFalse(uiState.value.cafesListos)
        assertNotNull(uiState.value.mensajePendientePaso2)
        continuarPaso2()
        assertEquals(2, uiState.value.paso)
    }

    private fun PurchaseViewModel.assertContinua() {
        assertTrue(uiState.value.cafesListos)
        assertNull(uiState.value.mensajePendientePaso2)
        continuarPaso2()
        assertEquals(3, uiState.value.paso)
    }

    // Normal: cada dato que se completa acerca a Continuar; con el ultimo se habilita.
    @Test fun completarTipoCalidadPesoYPrecioHabilitaContinuar() {
        val vm = enPaso2()
        vm.cambiarTipoCafe(0, "Verde"); vm.assertBloqueado()
        vm.cambiarCalidad(0, Calidad.BUENA); vm.assertBloqueado()
        vm.cambiarPeso(0, "25"); vm.assertBloqueado()
        vm.cambiarPrecio(0, "14000")

        vm.assertContinua()
    }

    // Limite: justo en el minimo y justo en el maximo, de peso y de precio.
    @Test fun enElMinimoYEnElMaximoContinua() {
        listOf(
            limites.pesoMinimoKg to limites.precioKgMinimoCop,
            limites.pesoMaximoKg to limites.precioKgMaximoCop,
        ).forEach { (peso, precio) ->
            val vm = enPaso2()
            vm.escribir("$peso", "$precio")

            assertNull(vm.tarjeta().errorPeso)
            assertNull(vm.tarjeta().errorPrecioAlSalir)
            vm.assertContinua()
        }
    }

    // Error: tarjeta vacia, peso por debajo del minimo y precio por debajo del minimo.
    @Test fun vaciaOPorDebajoDelMinimoNoContinua() {
        enPaso2().assertBloqueado()

        val pesoBajo = enPaso2()
        pesoBajo.escribir("${limites.pesoMinimoKg - 1},5", "${limites.precioKgMinimoCop}")
        assertEquals(MENSAJE_PESO, pesoBajo.tarjeta().errorPeso)
        pesoBajo.assertBloqueado()

        val precioBajo = enPaso2()
        precioBajo.escribir("${limites.pesoMinimoKg}", "${limites.precioKgMinimoCop - 1}")
        assertEquals(MENSAJE_PRECIO, precioBajo.tarjeta().errorPrecioAlSalir)
        precioBajo.assertBloqueado()
    }
}
