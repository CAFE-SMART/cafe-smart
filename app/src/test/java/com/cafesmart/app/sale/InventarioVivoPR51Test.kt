package com.cafesmart.app.sale

import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.viewmodel.purchase.formatoKg
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.viewmodel.sale.CargaSubloteVenta
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class InventarioVivoPR51Test {
    @get:Rule val principal = PrincipalDeVentasRule()

    @Test fun elResumenMuestraLaCantidadDisponibleActual() {
        val inventario = InventarioDeVentasFalso()
        val vm = viewModelDeVentasDePrueba(inventario = inventario)
        vm.preseleccionarSublote(5L)
        vm.elegirModo(ModoCliente.SIN_REGISTRAR)
        vm.cambiarPrecio(Calidad.BUENA, "20000")
        val cantidadOriginal = vm.uiState.value.elegidos.single().cantidadKg
        assertTrue(vm.uiState.value.puedeConfirmar)
        val kgActual = cantidadOriginal / 2

        inventario.lotes.value = inventario.lotes.value.map { lote ->
            lote.copy(sublotes = lote.sublotes.map {
                if (it.id == 5L) it.copy(pesoDisponibleKg = kgActual) else it
            })
        }

        assertEquals(kgActual, vm.uiState.value.inventario.single { it.sublote.id == 5L }.sublote.pesoDisponibleKg, 0.0)
        assertEquals(formatoKg(kgActual), vm.uiState.value.ventaDesdeSublote?.disponibleTexto)
        assertEquals(cantidadOriginal, vm.uiState.value.elegidos.single().cantidadKg, 0.0)
        assertFalse(vm.uiState.value.puedeConfirmar)
        assertTrue(vm.uiState.value.avisoCambioSaldo.orEmpty().contains(formatoKg(kgActual)))

        vm.escribirCantidad(5L, "75")
        assertTrue(vm.uiState.value.puedeConfirmar)
    }

    @Test fun noSePuedeContinuarAntesDeResolverElSubloteFijo() {
        val espera = CompletableDeferred<Unit>()
        val inventario = object : InventoryRepository {
            override fun observarLotes() = flow<List<LoteConSublotes>> {
                espera.await()
                emit(lotesParaVenderEjemplo())
            }
        }
        val vm = SaleViewModel(RepositorioDeVentasFalso(), inventario)
        try {
            vm.elegirModo(ModoCliente.SIN_REGISTRAR)
            vm.preseleccionarSublote(5L)
            assertEquals(5L, vm.uiState.value.subloteDeInventarioId)
            assertFalse(vm.uiState.value.continuarPaso1Habilitado)
        } finally {
            espera.complete(Unit)
        }
    }

    @Test fun restauraElIdYRecuperaLaConsultaSinCambiarAlFlujoGeneral() {
        var consultas = 0
        val datos = InventarioDeVentasFalso()
        val inventario = object : InventoryRepository {
            override fun observarLotes() = flow {
                if (++consultas == 1) throw IllegalStateException("lectura interrumpida")
                emitAll(datos.lotes)
            }
        }
        val vm = SaleViewModel(RepositorioDeVentasFalso(), inventario, subloteInicialId = 5L)
        vm.elegirModo(ModoCliente.SIN_REGISTRAR)
        assertEquals(CargaSubloteVenta.CARGANDO, vm.uiState.value.cargaSublote)
        vm.observarInventario()
        assertEquals(CargaSubloteVenta.ERROR, vm.uiState.value.cargaSublote)
        assertFalse(vm.uiState.value.continuarPaso1Habilitado)
        vm.reintentarSublote()
        assertEquals(5L, vm.uiState.value.elegidos.single().id)
        assertTrue(vm.uiState.value.continuarPaso1Habilitado)

        vm.reiniciarVenta()
        assertEquals(CargaSubloteVenta.GENERAL, vm.uiState.value.cargaSublote)
        assertEquals(null, vm.uiState.value.subloteDeInventarioId)
    }

    @Test fun guardadoBloqueaEdicionesYDobleConfirmacionYPermiteReintentar() {
        val repositorio = RepositorioDeVentasFalso()
        val espera = CompletableDeferred<Unit>()
        repositorio.esperarAlRegistrar = espera
        repositorio.fallarAlRegistrar = true
        val vm = viewModelDeVentasDePrueba(repositorio)
        vm.preseleccionarSublote(5L)
        val cliente = Cliente(id = 1, nombre = "Cliente QA", documento = "123456789")
        vm.elegirCliente(cliente)
        vm.elegirModo(ModoCliente.REGISTRADO)
        vm.escribirCantidad(5L, "50")
        vm.cambiarPrecio(Calidad.BUENA, "15000")
        vm.confirmarVenta()
        val guardando = vm.uiState.value
        assertTrue(guardando.guardando)
        vm.elegirCliente(cliente.copy(id = 2))
        vm.escribirCantidad(5L, "20")
        vm.cambiarPrecio(Calidad.BUENA, "20000")
        vm.cambiarFecha(0L)
        vm.reiniciarVenta()
        vm.confirmarVenta()
        assertEquals(guardando, vm.uiState.value)
        assertEquals(1, repositorio.intentosDeRegistrar)

        espera.complete(Unit)
        assertFalse(vm.uiState.value.guardando)
        assertTrue(vm.uiState.value.errorAlGuardar != null)
        assertEquals("50", vm.uiState.value.textosCantidad[5L])
        assertEquals(cliente, vm.uiState.value.cliente)
        repositorio.fallarAlRegistrar = false
        vm.confirmarVenta()
        assertEquals(50.0, repositorio.ventas.single().items.single().pesoKg, 0.0)
        assertEquals(1L, repositorio.ventas.single().clienteId)
    }
}
