package com.cafesmart.app.viewmodel.contactos

import com.cafesmart.app.data.model.Productor
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.purchase.NuevoProductor
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.purchase.RepositorioDeComprasFalso
import com.cafesmart.app.sale.RepositorioDeVentasFalso
import kotlinx.coroutines.Dispatchers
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

// Contactos registrados (ciclo 3, orden 16): buscar y editar productores con el repositorio de Compras (sin pantalla).
class ContactosTest {
    @Before fun antes() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun despues() { Dispatchers.resetMain() }

    private val ana = Productor(nombre = "José Pérez Ruiz", documento = "1234567", telefono = "3001234567")
    private val finca = Productor(nombre = "Finca El Mirador", documento = "900123456", tipoDocumento = TipoDocumento.NIT)
    private val luz = Productor(nombre = "Luz Marina Valencia", documento = "66789012")
    private val repo = RepositorioDeComprasFalso(listOf(ana, finca, luz))
    private val lista get() = repo.productores.toList()

    @Test fun buscaPorNombreSinTildesNiMayusculas() {
        assertEquals(listOf("José Pérez Ruiz"), buscarContactos(lista, "  jose   PEREZ ").map { it.nombre })
        assertEquals(listOf("Finca El Mirador"), buscarContactos(lista, "mirador").map { it.nombre })
        assertEquals(3, buscarContactos(lista, "").size)
        assertTrue(buscarContactos(lista, "nadie").isEmpty())
    }

    @Test fun buscaPorDocumentoConOSinPuntos() {
        assertEquals(listOf("Finca El Mirador"), buscarContactos(lista, "900.123").map { it.nombre })
        assertEquals(listOf("Luz Marina Valencia"), buscarContactos(lista, "6678").map { it.nombre })
        // Un texto con letras no se toma como documento.
        assertTrue(buscarContactos(lista, "12a").isEmpty())
    }

    @Test fun normalizaElTexto() = assertEquals("jose perez", normalizarBusqueda("  JOSÉ   Pérez "))

    @Test fun suPropioDocumentoNoEsRepetidoPeroElDeOtroSi() {
        val id = lista[0].id
        assertNull(validarContacto(id, NuevoProductor(TipoDocumento.CC, "1234567", "José Pérez Ruiz", ""), lista).documento)
        assertEquals(MENSAJE_DOCUMENTO_REPETIDO,
            validarContacto(id, NuevoProductor(TipoDocumento.CC, "66789012", "José Pérez Ruiz", ""), lista).documento)
    }

    @Test fun camposInvalidosConErrorPorCampo() {
        val e = validarContacto(lista[0].id, NuevoProductor(TipoDocumento.CC, "123", "José", "123"), lista)
        assertEquals("Ingresa el nombre y el apellido del productor.", e.nombre)
        assertEquals("La cédula debe tener entre 6 y 10 números.", e.documento)
        assertEquals("El celular debe tener 10 números y empezar por 3.", e.telefono)
        assertTrue(e.hayErrores)
    }

    // CON-V13 y CON-V14: el mensaje habla del contacto que se registra, no de quien usa la app.
    @Test fun mensajesDelNombreSegunElContacto() {
        val vacio = NuevoProductor(TipoDocumento.CC, "", "", "")
        assertEquals("Ingresa el nombre del productor.", validarContacto(-1, vacio, lista).nombre)
        assertEquals("Ingresa el nombre del cliente.", validarContacto(-1, vacio, lista, esCliente = true).nombre)
        assertEquals("Ingresa el documento del cliente, solo números.", validarContacto(-1, vacio, lista, esCliente = true).documento)
        assertEquals("Ingresa el nombre y el apellido del cliente.",
            validarContacto(-1, NuevoProductor(TipoDocumento.CC, "", "Ana", ""), lista, esCliente = true).nombre)
        assertEquals("Ingresa el nombre de la empresa.",
            validarContacto(-1, NuevoProductor(TipoDocumento.NIT, "", "", ""), lista).nombre)
        // Las reglas no cambian: un nombre válido sigue sin error.
        assertNull(validarContacto(-1, NuevoProductor(TipoDocumento.CC, "", "Ana Ruiz", ""), lista).nombre)
    }

    // CON-V09 y CON-V10: cantidad real, en singular o plural.
    @Test fun mensajeDeEliminacionBloqueadaEnSingularYPlural() {
        assertEquals("Este productor tiene 1 compra registrada. Su historial está protegido.", mensajeNoSeElimina(1, esCliente = false))
        assertEquals("Este productor tiene 2 compras registradas. Su historial está protegido.", mensajeNoSeElimina(2, esCliente = false))
        assertEquals("Este cliente tiene 1 venta registrada. Su historial está protegido.", mensajeNoSeElimina(1, esCliente = true))
        assertEquals("Este cliente tiene 3 ventas registradas. Su historial está protegido.", mensajeNoSeElimina(3, esCliente = true))
    }

    @Test fun editarGuardaEnElRepositorioYConservaElId() {
        val vm = ContactosViewModel(repo)
        val original = vm.estado.value.productores[0]
        vm.editar(original)
        vm.cambiarNombre("José Pérez Gómez"); vm.cambiarTelefono("3109876543")
        vm.guardar()
        val guardado = repo.productores.first { it.id == original.id }
        assertEquals("José Pérez Gómez", guardado.nombre)
        assertEquals("3109876543", guardado.telefono)
        assertNull(vm.estado.value.enEdicion)
        assertEquals("José Pérez Gómez", vm.estado.value.productores.first { it.id == original.id }.nombre)
    }

    @Test fun conErroresNoGuarda() {
        val vm = ContactosViewModel(repo)
        val original = vm.estado.value.productores[0]
        vm.editar(original); vm.cambiarDocumento("66789012") // documento de Luz
        vm.guardar()
        assertEquals(MENSAJE_DOCUMENTO_REPETIDO, vm.estado.value.errores.documento)
        assertEquals(original, repo.productores.first { it.id == original.id })
    }

    @Test fun losClientesTodaviaNoEstanDisponibles() {
        val vm = ContactosViewModel(repo)
        vm.elegirTipo(TipoContacto.CLIENTES)
        assertFalse(vm.estado.value.clientesDisponibles)
        assertTrue(vm.estado.value.visibles.isEmpty())
    }

    @Test fun agregarProductorGuardaYLoIncluyeEnLaLista() {
        val vm = ContactosViewModel(repo)
        vm.agregarProductor()
        vm.cambiarNombre("Ana María Gómez")
        vm.cambiarDocumento("9876543")
        vm.cambiarTelefono("3109876543")
        vm.guardar()
        val guardado = repo.productores.single { it.documento == "9876543" }
        assertEquals("Ana María Gómez", guardado.nombre)
        assertTrue(vm.estado.value.productores.any { it.id == guardado.id })
        assertFalse(vm.estado.value.creando)
    }

    @Test fun agregarConDocumentoExistenteNoCreaOtroProductor() {
        val vm = ContactosViewModel(repo)
        val cantidad = repo.productores.size
        vm.agregarProductor()
        vm.cambiarNombre("Ana María Gómez")
        vm.cambiarDocumento("66789012")
        vm.guardar()
        assertEquals(cantidad, repo.productores.size)
        assertEquals(MENSAJE_DOCUMENTO_REPETIDO, vm.estado.value.errores.documento)
        assertTrue(vm.estado.value.creando)
    }

    // ── Clientes (Ventas en Room, PR #43) ──
    private val ventas = RepositorioDeVentasFalso(listOf(Cliente(1, "Trilladora Norte", "900111222", TipoDocumento.NIT)))

    @Test fun conVentasConectadasLosClientesSeListanYSeBuscan() {
        val vm = ContactosViewModel(repo, ventas)
        vm.elegirTipo(TipoContacto.CLIENTES)
        assertTrue(vm.estado.value.clientesDisponibles)
        assertEquals(listOf("Trilladora Norte"), vm.estado.value.visibles.map { it.nombre })
        vm.buscar("trilla")
        assertEquals(1, vm.estado.value.visibles.size)
        vm.buscar("nadie")
        assertTrue(vm.estado.value.visibles.isEmpty())
    }

    @Test fun agregarClienteLoGuardaEnVentasYNoEnProductores() {
        val vm = ContactosViewModel(repo, ventas)
        val productores = repo.productores.size
        vm.elegirTipo(TipoContacto.CLIENTES)
        vm.agregarProductor()
        vm.cambiarNombre("Café Exportador")
        vm.cambiarDocumento("1112223334")
        vm.guardar()
        assertEquals(2, ventas.clientes.size)
        assertEquals(productores, repo.productores.size)
        assertEquals("Café Exportador", vm.estado.value.visibles.first().nombre)
    }

    @Test fun clienteConDocumentoRepetidoNoSeGuarda() {
        val vm = ContactosViewModel(repo, ventas)
        vm.elegirTipo(TipoContacto.CLIENTES)
        vm.agregarProductor()
        vm.cambiarTipoDocumento(TipoDocumento.NIT)
        vm.cambiarNombre("Otra Trilladora")
        vm.cambiarDocumento("900111222")
        vm.guardar()
        assertEquals(1, ventas.clientes.size)
        assertEquals(MENSAJE_DOCUMENTO_REPETIDO, vm.estado.value.errores.documento)
    }

    @Test fun editarClienteConservaSuId() {
        val vm = ContactosViewModel(repo, ventas)
        vm.elegirTipo(TipoContacto.CLIENTES)
        vm.editar(vm.estado.value.visibles.single())
        vm.cambiarNombre("Trilladora del Norte")
        vm.guardar()
        assertEquals(Cliente(1, "Trilladora del Norte", "900111222", TipoDocumento.NIT), ventas.clientes.single())
    }

    // ── Eliminar (integración QA): con confirmación y sin borrar contactos con historial ──
    @Test fun cancelarNoEliminaYConfirmarEliminaAlProductorSinCompras() {
        val vm = ContactosViewModel(repo)
        vm.editar(vm.estado.value.visibles.first { it.nombre == luz.nombre })
        vm.pedirEliminar()
        assertEquals(luz.nombre, vm.estado.value.porEliminar?.nombre)
        vm.cancelarEliminar()
        assertNull(vm.estado.value.porEliminar)
        assertEquals(3, repo.productores.size)
        vm.pedirEliminar(); vm.confirmarEliminar()
        assertEquals(2, repo.productores.size)
        assertTrue(vm.estado.value.productores.none { it.nombre == luz.nombre })
        assertNull(vm.estado.value.enEdicion)
    }

    @Test fun productorConComprasNoSeEliminaYSeExplica() {
        val id = repo.productores.first { it.nombre == ana.nombre }.id
        repo.compras += RepositorioDeComprasFalso.CompraGuardada(id, com.cafesmart.app.data.model.Fecha(27, 11, 2026), emptyList())
        val vm = ContactosViewModel(repo)
        vm.editar(vm.estado.value.visibles.first { it.id == id })
        vm.pedirEliminar(); vm.confirmarEliminar()
        assertEquals(3, repo.productores.size)
        assertEquals(1, repo.compras.size)
        assertEquals(mensajeNoSeElimina(1, esCliente = false), vm.estado.value.avisoEliminar)
    }

    @Test fun clienteConVentasNoSeEliminaYSinVentasSi() {
        ventas.clientes += Cliente(2, "Cliente Ficticio", "8009999", TipoDocumento.CC)
        ventas.ventas += RepositorioDeVentasFalso.VentaGuardada(1, com.cafesmart.app.data.model.Fecha(27, 11, 2026), emptyList())
        val vm = ContactosViewModel(repo, ventas)
        vm.elegirTipo(TipoContacto.CLIENTES)
        vm.editar(vm.estado.value.visibles.first { it.id == 1L })
        vm.pedirEliminar(); vm.confirmarEliminar()
        assertEquals(2, ventas.clientes.size)
        assertEquals(mensajeNoSeElimina(1, esCliente = true), vm.estado.value.avisoEliminar)
        vm.ocultarAvisoEliminar()
        vm.editar(vm.estado.value.visibles.first { it.id == 2L })
        vm.pedirEliminar(); vm.confirmarEliminar()
        assertEquals(listOf(1L), ventas.clientes.map { it.id })
        assertEquals(1, ventas.ventas.size)
    }

    @Test fun laBusquedaSeQuedaEnCienCaracteresYSigueBuscando() {
        val vm = ContactosViewModel(repo, ventas)
        vm.elegirTipo(TipoContacto.CLIENTES)
        vm.buscar("t".repeat(1_000))
        assertEquals(100, vm.estado.value.busqueda.length)
        assertTrue(vm.estado.value.visibles.isEmpty())
        // Documento y nombre compuesto, después de llegar al límite.
        vm.buscar("900111")
        assertEquals(listOf("Trilladora Norte"), vm.estado.value.visibles.map { it.nombre })
        vm.buscar("trilladora norte")
        assertEquals(1, vm.estado.value.visibles.size)
    }
}
