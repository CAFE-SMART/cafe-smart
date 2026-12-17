package com.cafesmart.app.viewmodel.contactos

import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.purchase.BaseFalsa
import com.cafesmart.app.purchase.RepositorioDeComprasFalso
import com.cafesmart.app.sale.InventarioDeVentasFalso
import com.cafesmart.app.sale.RepositorioDeVentasFalso
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.data.sale.ModoCliente
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// Contactos registrados · Clientes (Amelia, orden 16), con el mismo repositorio de Ventas. Casos CON-01 a CON-19 y CON-24.
@OptIn(ExperimentalCoroutinesApi::class)
class ClientesContactosTest {
    @Before fun antes() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun despues() { Dispatchers.resetMain() }

    private val trilladora = Cliente(1, "Trilladora Norte", "900111222", TipoDocumento.NIT, "3001112233")
    private val josefina = Cliente(2, "Josefina Ramírez", "1098765432", TipoDocumento.CC, "3104445566")
    private val ventas = RepositorioDeVentasFalso(listOf(trilladora, josefina))

    private fun clientes() = ContactosViewModel(RepositorioDeComprasFalso(), ventas).also { it.elegirTipo(TipoContacto.CLIENTES) }

    @Test fun con01a07_listaYBuscaPorNombreParcialMayusculasTildesYDocumento() {
        val vm = clientes()
        assertEquals(2, vm.estado.value.visibles.size)                                       // CON-01
        vm.buscar("Trilladora Norte"); assertEquals(listOf(1L), vm.estado.value.visibles.map { it.id })   // CON-02
        vm.buscar("ramí"); assertEquals(listOf(2L), vm.estado.value.visibles.map { it.id })               // CON-03
        vm.buscar("JOSEFINA"); assertEquals(listOf(2L), vm.estado.value.visibles.map { it.id })            // CON-04
        vm.buscar("ramirez"); assertEquals(listOf(2L), vm.estado.value.visibles.map { it.id })             // CON-05 (sin tilde)
        vm.buscar("900.111"); assertEquals(listOf(1L), vm.estado.value.visibles.map { it.id })            // CON-06 (con punto)
        vm.buscar("zzz"); assertTrue(vm.estado.value.visibles.isEmpty())                                   // CON-07
        assertEquals(2, vm.estado.value.delTipo.size)                                        // hay clientes: "No se encontraron"
        vm.buscar(""); assertEquals(2, vm.estado.value.visibles.size)
    }

    @Test fun con08a11_editarNombreDocumentoYTelefonoConservaElIdYElDocumentoPropio() {
        val vm = clientes()
        vm.editar(vm.estado.value.visibles.first { it.id == 2L })
        vm.guardar()                                                                          // CON-11: su propio documento no es repetido
        assertNull(vm.estado.value.errores.documento)
        vm.editar(vm.estado.value.visibles.first { it.id == 2L })
        vm.cambiarNombre("Josefina Ramírez Gómez"); vm.cambiarDocumento("1098765433"); vm.cambiarTelefono("3209998877")
        vm.guardar()
        assertEquals(Cliente(2, "Josefina Ramírez Gómez", "1098765433", TipoDocumento.CC, "3209998877"), ventas.clientes.first { it.id == 2L })
        assertEquals(2, ventas.clientes.size)                                                // no se borró ni se recreó
    }

    @Test fun con12_13_14_15_erroresPorCampoYDocumentoDeOtroCliente() {
        val vm = clientes()
        vm.editar(vm.estado.value.visibles.first { it.id == 2L })
        vm.cambiarDocumento("900111222")                                                     // el de la trilladora
        vm.guardar()
        assertEquals(MENSAJE_DOCUMENTO_REPETIDO, vm.estado.value.errores.documento)          // CON-12
        vm.cambiarDocumento("12"); vm.cambiarNombre(""); vm.cambiarTelefono("123")
        vm.guardar()
        val e = vm.estado.value.errores
        assertNotNull(e.nombre); assertNotNull(e.documento); assertNotNull(e.telefono)       // CON-13, 14 y 15
        assertEquals("Josefina Ramírez", ventas.clientes.first { it.id == 2L }.nombre)        // nada guardado
    }

    @Test fun con16_17_unErrorAlGuardarConservaLaEdicionYCancelarNoCambiaNada() {
        val vm = clientes()
        vm.editar(vm.estado.value.visibles.first { it.id == 1L })
        vm.cambiarNombre("Trilladora del Norte")
        ventas.fallarAlGuardarCliente = true
        vm.guardar()
        assertEquals("No se pudo actualizar el cliente. Inténtalo nuevamente", vm.estado.value.aviso?.mensaje)
        assertEquals(com.cafesmart.app.ui.components.TipoAviso.ERROR, vm.estado.value.aviso?.tipo)
        assertEquals("Trilladora del Norte", vm.estado.value.datos.nombre)                   // CON-16: la edición sigue abierta
        assertNotNull(vm.estado.value.enEdicion)
        vm.cancelarEdicion()                                                                  // CON-17
        assertNull(vm.estado.value.enEdicion)
        assertEquals("Trilladora Norte", ventas.clientes.first { it.id == 1L }.nombre)
    }

    @Test fun con18_unClienteEditadoSeVeActualizadoEnVentasAunqueYaEstuvieraElegido() {
        val sale = SaleViewModel(ventas, InventarioDeVentasFalso()).also { it.cargarClientes() }
        sale.elegirModo(ModoCliente.REGISTRADO); sale.elegirCliente(trilladora)
        // Se edita en Contactos (mismo repositorio de Ventas).
        val vm = clientes()
        vm.editar(vm.estado.value.visibles.first { it.id == 1L }); vm.cambiarNombre("Trilladora del Norte"); vm.guardar()
        // Al volver a Ventas se recargan los clientes: la lista y el cliente elegido traen el nombre nuevo.
        sale.cargarClientes()
        assertEquals("Trilladora del Norte", sale.uiState.value.clientes.first { it.id == 1L }.nombre)
        assertEquals("Trilladora del Norte", sale.uiState.value.cliente?.nombre)
        assertEquals(1L, sale.uiState.value.cliente?.id)
    }

    @Test fun con19_24_conRoomLasVentasSiguenLigadasYUnDuplicadoDetectadoPorLaBaseVaAlDocumento() = runBlocking {
        val base = BaseFalsa()
        val repo = base.repositorioVentas()
        val guardado = (repo.guardarCliente(Cliente(nombre = "Cliente A", documento = "800111222", tipoDocumento = TipoDocumento.NIT))
            as com.cafesmart.app.data.sale.ResultadoCliente.Guardado).cliente
        repo.guardarCliente(Cliente(nombre = "Cliente B", documento = "800333444", tipoDocumento = TipoDocumento.NIT))
        // CON-24: otro cliente con ese documento: el repositorio responde DocumentoRepetido (no una falla de la base).
        assertEquals(com.cafesmart.app.data.sale.ResultadoCliente.DocumentoRepetido,
            repo.actualizarCliente(guardado.copy(documento = "800333444")))
        // CON-19: editar conserva el id, así las ventas que lo usan siguen apuntando a él.
        repo.actualizarCliente(guardado.copy(nombre = "Cliente A editado"))
        assertEquals("Cliente A editado", base.clientes.buscarPorId(guardado.id)?.nombre)
    }
}
