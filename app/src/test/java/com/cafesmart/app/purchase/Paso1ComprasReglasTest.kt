package com.cafesmart.app.purchase

import com.cafesmart.app.data.purchase.ModoProductor
import com.cafesmart.app.data.purchase.productorSinRegistrar
import com.cafesmart.app.data.purchase.productoresDeEjemplo
import com.cafesmart.app.viewmodel.purchase.mensajePendientePaso1
import com.cafesmart.app.viewmodel.purchase.puedeContinuarPaso1
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// Paso 1 de Compras: el boton "Continuar" y el mensaje de encima dicen lo mismo.
@OptIn(ExperimentalCoroutinesApi::class)
class Paso1ComprasReglasTest {

    @Before fun preparar() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun limpiar() { Dispatchers.resetMain() }

    // Normal: con productor elegido (o sin registrar) se puede continuar y no hay mensaje.
    @Test fun conProductorElegidoOSinRegistrarContinuaSinMensaje() {
        val elegido = productoresDeEjemplo.first()

        assertTrue(puedeContinuarPaso1(ModoProductor.REGISTRADO, elegido))
        assertNull(mensajePendientePaso1(ModoProductor.REGISTRADO, elegido))
        assertTrue(puedeContinuarPaso1(ModoProductor.SIN_REGISTRAR, null))
        assertNull(mensajePendientePaso1(ModoProductor.SIN_REGISTRAR, null))
    }

    // Limite: todavia no se eligio ninguna opcion.
    @Test fun sinOpcionPideElegirUna() {
        assertFalse(puedeContinuarPaso1(null, null))
        assertEquals("Por favor, selecciona una opción para continuar el proceso.", mensajePendientePaso1(null, null))
    }

    // Error: "Registrado" sin elegir a nadie.
    @Test fun registradoSinElegirPideElegirUnProductor() {
        assertFalse(puedeContinuarPaso1(ModoProductor.REGISTRADO, null))
        assertEquals("Elige un productor de la lista.", mensajePendientePaso1(ModoProductor.REGISTRADO, null))
    }

    // Los siguientes usan el ViewModel: lo que dicen las reglas es lo que pasa al tocar "Continuar".
    @Test fun sinOpcionNoAvanzaAunqueYaHayaUnProductorElegido() {
        val vm = viewModelDePrueba()
        vm.elegirProductor(vm.uiState.value.productores.first())
        vm.continuarPaso1()

        assertFalse(vm.uiState.value.continuarPaso1Habilitado)
        assertEquals(1, vm.uiState.value.paso)
    }

    @Test fun registradoAvanzaSoloDespuesDeElegirYLlevaEseProductor() {
        val vm = viewModelDePrueba()
        vm.elegirModo(ModoProductor.REGISTRADO)
        vm.continuarPaso1()
        assertEquals(1, vm.uiState.value.paso)

        val elegido = vm.uiState.value.productores.last()
        vm.elegirProductor(elegido)
        vm.continuarPaso1()

        assertEquals(2, vm.uiState.value.paso)
        assertEquals(elegido, vm.uiState.value.productorDeLaCompra)
    }

    @Test fun sinRegistrarNoUsaElProductorQueSeHabiaElegido() {
        val vm = viewModelDePrueba()
        vm.elegirModo(ModoProductor.REGISTRADO)
        vm.elegirProductor(vm.uiState.value.productores.first())
        vm.elegirModo(ModoProductor.SIN_REGISTRAR)
        vm.continuarPaso1()

        assertEquals(2, vm.uiState.value.paso)
        assertEquals(productorSinRegistrar, vm.uiState.value.productorDeLaCompra)
    }
}
