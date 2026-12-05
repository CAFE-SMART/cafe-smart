package com.cafesmart.app.viewmodel.contactos

import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Productor
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.purchase.RepositorioDeComprasFalso
import com.cafesmart.app.sale.RepositorioDeVentasFalso
import com.cafesmart.app.ui.components.TipoAviso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

// Avisos de Contactos (CON-M01 a CON-M12): verde solo cuando Room confirmó la operación; rojo sin cerrar el
// formulario ni perder lo escrito; el diálogo de eliminación bloqueada se conserva.
@OptIn(ExperimentalCoroutinesApi::class)
class ContactosAvisosTest {
    @Before fun antes() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun despues() { Dispatchers.resetMain() }

    private val compras = RepositorioDeComprasFalso(listOf(Productor(nombre = "José Pérez Ruiz", documento = "1234567")))
    private val ventas = RepositorioDeVentasFalso().apply {
        clientes += Cliente(1, "Trilladora Norte", "900111222", TipoDocumento.NIT)
    }

    private fun vm(clientes: Boolean = false) = ContactosViewModel(compras, ventas).also {
        if (clientes) it.elegirTipo(TipoContacto.CLIENTES)
    }

    private fun ContactosViewModel.llenar(nombre: String, documento: String) {
        cambiarNombre(nombre); cambiarDocumento(documento)
    }

    @Test fun conM02_crearProductorAvisaAlGuardarEnRoom() {
        val vm = vm()
        vm.agregarProductor(); vm.llenar("Ana María Ruiz", "7654321"); vm.guardar()
        assertEquals("Productor creado correctamente", vm.estado.value.aviso?.mensaje)
        assertEquals(TipoAviso.EXITO, vm.estado.value.aviso?.tipo)
        assertEquals(2, compras.productores.size)
        assertNull(vm.estado.value.enEdicion); assertEquals(false, vm.estado.value.creando)
        vm.ocultarAviso()
        assertNull(vm.estado.value.aviso)                                     // CON-M13: consumido, no vuelve
    }

    @Test fun conM01_crearCliente() {
        val vm = vm(clientes = true)
        vm.agregarProductor(); vm.llenar("Lucía Gómez", "5554443"); vm.guardar()
        assertEquals("Cliente creado correctamente", vm.estado.value.aviso?.mensaje)
        assertEquals(2, ventas.clientes.size)
    }

    @Test fun conM03_conM04_actualizar() {
        val vm = vm()
        vm.editar(vm.estado.value.visibles.first()); vm.cambiarNombre("José Pérez Gil"); vm.guardar()
        assertEquals("Productor actualizado correctamente", vm.estado.value.aviso?.mensaje)
        val c = vm(clientes = true)
        c.editar(c.estado.value.visibles.first()); c.cambiarNombre("Trilladora del Norte"); c.guardar()
        assertEquals("Cliente actualizado correctamente", c.estado.value.aviso?.mensaje)
    }

    @Test fun conM05_conM06_eliminarSinHistorial() {
        val vm = vm()
        vm.editar(vm.estado.value.visibles.first()); vm.pedirEliminar(); vm.confirmarEliminar()
        assertEquals("Productor eliminado correctamente", vm.estado.value.aviso?.mensaje)
        assertEquals(0, compras.productores.size)
        val c = vm(clientes = true)
        c.editar(c.estado.value.visibles.first()); c.pedirEliminar(); c.confirmarEliminar()
        assertEquals("Cliente eliminado correctamente", c.estado.value.aviso?.mensaje)
        assertEquals(0, ventas.clientes.size)
    }

    @Test fun conM07_errorAlCrearConservaElFormulario() {
        compras.fallarAlGuardarProductor = true
        val vm = vm()
        vm.agregarProductor(); vm.llenar("Ana María Ruiz", "7654321"); vm.guardar()
        assertEquals("No se pudo crear el productor. Inténtalo nuevamente", vm.estado.value.aviso?.mensaje)
        assertEquals(TipoAviso.ERROR, vm.estado.value.aviso?.tipo)
        assertEquals(true, vm.estado.value.creando)
        assertEquals("Ana María Ruiz", vm.estado.value.datos.nombre)
        // Reintentar con los mismos datos funciona y da un solo aviso verde.
        compras.fallarAlGuardarProductor = false
        vm.guardar()
        assertEquals("Productor creado correctamente", vm.estado.value.aviso?.mensaje)
        assertEquals(2, compras.productores.size)
    }

    @Test fun conM08_errorAlActualizarConservaLosDatos() {
        compras.fallarAlGuardarProductor = true
        val vm = vm()
        vm.editar(vm.estado.value.visibles.first()); vm.cambiarNombre("José Pérez Gil"); vm.guardar()
        assertEquals("No se pudo actualizar el productor. Inténtalo nuevamente", vm.estado.value.aviso?.mensaje)
        assertNotNull(vm.estado.value.enEdicion)
        assertEquals("José Pérez Gil", vm.estado.value.datos.nombre)
        assertEquals("José Pérez Ruiz", compras.productores.first().nombre)
    }

    @Test fun conM09_errorAlEliminarConservaElContacto() {
        compras.fallarAlEliminar = true
        val vm = vm()
        vm.editar(vm.estado.value.visibles.first()); vm.pedirEliminar(); vm.confirmarEliminar()
        assertEquals("No se pudo eliminar el productor", vm.estado.value.aviso?.mensaje)
        assertEquals(TipoAviso.ERROR, vm.estado.value.aviso?.tipo)
        assertEquals(1, vm.estado.value.productores.size)
        assertNotNull(vm.estado.value.enEdicion)
        assertNull(vm.estado.value.avisoEliminar)
    }

    @Test fun conM10_documentoRepetidoEsErrorPorCampoSinAviso() {
        val vm = vm()
        vm.agregarProductor(); vm.llenar("Ana María Ruiz", "1234567"); vm.guardar()
        assertEquals(MENSAJE_DOCUMENTO_REPETIDO, vm.estado.value.errores.documento)
        assertNull(vm.estado.value.aviso)
    }

    @Test fun conM11_conHistorialSigueElDialogoDeBloqueo() {
        compras.compras += RepositorioDeComprasFalso.CompraGuardada(1, Fecha(27, 11, 2026), emptyList())
        val vm = vm()
        vm.editar(vm.estado.value.visibles.first()); vm.pedirEliminar(); vm.confirmarEliminar()
        assertEquals(mensajeNoSeElimina(1, esCliente = false), vm.estado.value.avisoEliminar)
        assertNull(vm.estado.value.aviso)
    }

    @Test fun conM12_dobleToqueEnGuardarHaceUnaSolaOperacion() {
        val vm = vm()
        vm.agregarProductor(); vm.llenar("Ana María Ruiz", "7654321")
        vm.guardar(); vm.guardar()
        assertEquals(2, compras.productores.size)
        assertEquals("Productor creado correctamente", vm.estado.value.aviso?.mensaje)
    }
}
