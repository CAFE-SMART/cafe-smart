package com.cafesmart.app.sale

import com.cafesmart.app.data.borradores.AlmacenBorradoresMemoria
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.borradores.TipoOperacion
import com.cafesmart.app.data.borradores.claveBorrador
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.data.sale.VentaRepository
import com.cafesmart.app.data.sale.clientesDeEjemplo
import com.cafesmart.app.viewmodel.sale.MENSAJE_ERROR_CARGAR_CLIENTES
import com.cafesmart.app.viewmodel.sale.MENSAJE_ERROR_GUARDAR_CLIENTE
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.viewmodel.sale.decodificarBorradorVenta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Casos de error y de recuperación de SaleViewModel que no tenían prueba: la lista de clientes que no carga,
// modificar un cliente con una copia desactualizada o con la base sin responder, y un borrador cuya venta ya
// se había guardado (RN-G-35).
class SaleViewModelErroresTest {

    @get:Rule val principal = PrincipalDeVentasRule()

    private val carlos = clientesDeEjemplo[1]

    @Test fun siLosClientesNoCarganSeAvisaYLaVentaSinRegistrarSigue() {
        val repo = RepositorioDeVentasFalso(clientesDeEjemplo).apply { fallarAlListar = true }
        val vm = viewModelDeVentasDePrueba(repo)
        assertEquals(MENSAJE_ERROR_CARGAR_CLIENTES, vm.uiState.value.errorCliente)
        assertTrue(vm.uiState.value.clientes.isEmpty())

        vm.elegirModo(ModoCliente.SIN_REGISTRAR)
        vm.elegir(5)
        assertEquals(listOf(5L), vm.uiState.value.elegidos.map { it.id })
    }

    @Test fun modificarConUnaCopiaDesactualizadaRecargaYMuestraElDocumentoRepetido() {
        val repo = RepositorioDeVentasFalso(clientesDeEjemplo)
        val vm = viewModelDeVentasDePrueba(repo)
        // Otro lugar (Contactos) guardó un cliente con ese documento después de cargar la lista.
        repo.clientes += Cliente(id = 99, nombre = "Cliente Demo Nuevo", documento = "11223344")

        vm.editarCliente(carlos)
        vm.cambiarDocumentoEdicion("11223344")
        assertTrue(vm.uiState.value.guardarEdicionHabilitado)
        vm.guardarEdicion()

        val estado = vm.uiState.value
        assertEquals(1, repo.intentosDeActualizarCliente)
        assertNotNull("la hoja sigue abierta", estado.clienteEnEdicion)
        assertNotNull("al recargar ya se ve el documento repetido", estado.edicionDocumentoError)
        assertTrue(estado.clientes.any { it.id == 99L })
        assertFalse(estado.guardandoCliente)
        assertEquals(carlos.documento, repo.clientes.first { it.nombre == carlos.nombre }.documento)
    }

    @Test fun siModificarFallaLaHojaQuedaAbiertaConLoEscritoYSeAvisa() {
        val repo = RepositorioDeVentasFalso(clientesDeEjemplo)
        val vm = viewModelDeVentasDePrueba(repo)
        vm.editarCliente(carlos)
        vm.cambiarNombreEdicion("Carlos Mejía Demo")
        repo.fallarAlGuardarCliente = true
        vm.guardarEdicion()

        val estado = vm.uiState.value
        assertEquals(MENSAJE_ERROR_GUARDAR_CLIENTE, estado.errorCliente)
        assertEquals(carlos, estado.clienteEnEdicion)
        assertEquals("Carlos Mejía Demo", estado.datosEdicion.nombre)
        assertFalse(estado.guardandoCliente)
    }

    @Test fun unBorradorDeUnaVentaYaGuardadaSeDescartaAlAbrir() {
        val carlos = Cliente(id = 7, nombre = "Carlos Mejía", documento = "16780012")
        val repo = RepositorioDeVentasFalso(listOf(carlos))
        val inventario = InventarioDeVentasFalso()
        repo.inventario = inventario
        val telefono = AlmacenBorradoresMemoria()
        val clave = claveBorrador(TipoOperacion.VENTA, "cuentaDemo")

        SaleViewModel(repo, inventario, BorradorDeOperacion(telefono, clave)).apply {
            cargarClientes(); observarInventario()
            elegirModo(ModoCliente.REGISTRADO); elegirCliente(carlos); estaEnPaso(2)
            elegir(5); escribirCantidad(5, "150"); cambiarPrecio(Calidad.BUENA, "20000")
        }
        val operacion = decodificarBorradorVenta(telefono.guardados[clave])!!.operacionId
        assertNotNull(operacion)

        // La app se cerró justo después de confirmar: Room ya tiene esa operación.
        val yaGuardada = object : VentaRepository by repo {
            override suspend fun operacionRegistrada(operacionId: String) = operacionId == operacion
        }
        val vm = SaleViewModel(yaGuardada, inventario, BorradorDeOperacion(telefono, clave)).apply {
            cargarClientes(); observarInventario()
        }

        val estado = vm.uiState.value
        assertNull(estado.cliente)
        assertTrue(estado.elegidos.isEmpty())
        assertNull(estado.avisoRecuperacion)
        assertNull(telefono.guardados[clave])
    }

    @Test fun losAvisosDeRecuperacionSePuedenCerrar() {
        val vm = viewModelDeVentasDePrueba()
        vm.pasoRecuperadoAbierto()
        vm.ocultarAvisoRecuperacion()
        assertNull(vm.uiState.value.irAPaso)
        assertNull(vm.uiState.value.avisoRecuperacion)
    }
}
