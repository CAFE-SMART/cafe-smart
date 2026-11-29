package com.cafesmart.app.viewmodel.contactos

import androidx.lifecycle.SavedStateHandle
import com.cafesmart.app.data.borradores.AlmacenBorradoresMemoria
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.borradores.TipoOperacion
import com.cafesmart.app.data.borradores.claveBorrador
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.Productor
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.purchase.NuevoProductor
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// Recuperar el formulario de Contactos sin guardar (crear o modificar productor o cliente): mismo mecanismo que
// Compras y Ventas. Se recupera al volver a abrir la app o tras cerrar el proceso; nunca se guarda solo.
@OptIn(ExperimentalCoroutinesApi::class)
class ContactosBorradorTest {
    @Before fun antes() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun despues() { Dispatchers.resetMain() }

    private val compras = RepositorioDeComprasFalso(listOf(Productor(nombre = "José Pérez Ruiz", documento = "1234567")))
    private val ventas = RepositorioDeVentasFalso(listOf(Cliente(1, "Trilladora Norte", "900111222", TipoDocumento.NIT)))
    private val telefono = AlmacenBorradoresMemoria()
    private val clave = claveBorrador(TipoOperacion.CONTACTO, "cuentaA")

    /** Un ViewModel nuevo, como al volver a abrir Contactos (mismo teléfono = mismo almacén). */
    private fun abrir(estado: SavedStateHandle? = null, claveCuenta: String = clave) =
        ContactosViewModel(compras, ventas, BorradorDeOperacion(telefono, claveCuenta, estado))

    @Test fun sinCambiosNoGuardaNada() {
        val vm = abrir()
        vm.agregarProductor()
        assertNull(telefono.leer(clave))
        vm.editar(vm.estado.value.visibles.first())
        assertNull(telefono.leer(clave))
    }

    @Test fun productorNuevoSeRecuperaConAviso() {
        val vm = abrir()
        vm.agregarProductor(); vm.cambiarDocumento("7654321"); vm.cambiarNombre("Ana María Ruiz"); vm.cambiarTelefono("3001112233")
        assertNotNull(telefono.leer(clave))
        val otraVez = abrir().estado.value                                     // la app se cerró y se volvió a abrir
        assertTrue(otraVez.creando)
        assertEquals(TipoContacto.PRODUCTORES, otraVez.tipo)
        assertEquals(NuevoProductor(TipoDocumento.CC, "7654321", "Ana María Ruiz", "3001112233"), otraVez.datos)
        assertEquals("Recuperamos tu productor sin guardar.", otraVez.aviso?.mensaje)
        assertEquals(TipoAviso.EXITO, otraVez.aviso?.tipo)
        assertEquals(1, compras.productores.size)                              // no se guardó solo
    }

    @Test fun clienteNuevoSeRecuperaEnSuPestana() {
        val vm = abrir()
        vm.elegirTipo(TipoContacto.CLIENTES)
        vm.agregarProductor(); vm.cambiarTipoDocumento(TipoDocumento.NIT); vm.cambiarDocumento("900222333"); vm.cambiarNombre("Trilladora Sur")
        val otraVez = abrir().estado.value
        assertEquals(TipoContacto.CLIENTES, otraVez.tipo)
        assertTrue(otraVez.creando)
        assertEquals("Trilladora Sur", otraVez.datos.nombre)
        assertEquals(TipoDocumento.NIT, otraVez.datos.tipo)
        assertEquals("Recuperamos tu cliente sin guardar.", otraVez.aviso?.mensaje)
        assertEquals(1, ventas.clientes.size)
    }

    @Test fun edicionDeProductorYDeClienteSeRecuperaSobreElMismoContacto() {
        val vm = abrir()
        val jose = vm.estado.value.visibles.first()
        vm.editar(jose); vm.cambiarNombre("José Pérez Gil")
        val otraVez = abrir().estado.value
        assertEquals(jose, otraVez.enEdicion)
        assertFalse(otraVez.creando)
        assertEquals("José Pérez Gil", otraVez.datos.nombre)
        assertEquals("José Pérez Ruiz", compras.productores.first().nombre)    // original sin tocar

        val c = abrir().also { it.cancelarEdicion() }
        c.elegirTipo(TipoContacto.CLIENTES)
        c.editar(c.estado.value.visibles.first()); c.cambiarTelefono("3205550099")
        val cliente = abrir().estado.value
        assertEquals(1L, cliente.enEdicion?.id)
        assertEquals("3205550099", cliente.datos.telefono)
        assertEquals("Recuperamos tu cliente sin guardar.", cliente.aviso?.mensaje)
    }

    @Test fun siAndroidCierraElProcesoSeRecuperaDesdeSavedStateHandle() {
        val estado = SavedStateHandle()
        val vm = abrir(estado)
        vm.agregarProductor(); vm.cambiarNombre("Luz Marina")
        telefono.borrar(clave)                                                  // solo queda lo que guardó Android
        val restaurado = SavedStateHandle(estado.keys().associateWith { estado.get<Any>(it) })
        assertEquals("Luz Marina", abrir(restaurado).estado.value.datos.nombre)
    }

    @Test fun descartarBorraElBorrador() {
        val vm = abrir()
        vm.agregarProductor(); vm.cambiarNombre("Para descartar")
        vm.cancelarEdicion()                                                    // lo que hace «Descartar»
        assertNull(telefono.leer(clave))
        assertNull(abrir().estado.value.aviso)
    }

    @Test fun guardarBienBorraElBorradorYGuardarMalLoConserva() {
        val vm = abrir()
        vm.agregarProductor(); vm.cambiarDocumento("7654321"); vm.cambiarNombre("Ana María Ruiz")
        compras.fallarAlGuardarProductor = true
        vm.guardar()
        assertNotNull(telefono.leer(clave))                                     // error: el progreso sigue
        compras.fallarAlGuardarProductor = false
        vm.guardar(); vm.guardar()                                              // doble toque
        assertNull(telefono.leer(clave))
        assertEquals(2, compras.productores.size)                               // una sola vez
        assertNull(abrir().estado.value.aviso)
    }

    @Test fun siElContactoYaNoExisteNoSeAplicaAOtro() {
        val vm = abrir()
        vm.editar(vm.estado.value.visibles.first()); vm.cambiarNombre("José Cambiado")
        compras.productores.clear()                                             // se eliminó en otra pantalla
        val otraVez = abrir().estado.value
        assertNull(otraVez.enEdicion)
        assertFalse(otraVez.creando)
        assertEquals(TipoAviso.ERROR, otraVez.aviso?.tipo)
        assertNull(telefono.leer(clave))
    }

    @Test fun cadaCuentaTieneSuBorrador() {
        val vm = abrir()
        vm.agregarProductor(); vm.cambiarNombre("Solo cuenta A")
        val otra = abrir(claveCuenta = claveBorrador(TipoOperacion.CONTACTO, "cuentaB")).estado.value
        assertFalse(otra.creando)
        assertNull(otra.aviso)
        assertNotNull(telefono.leer(clave))
        // Demostración y real tampoco se mezclan.
        assertFalse(claveBorrador(TipoOperacion.CONTACTO, "cuentaA", demo = true) == clave)
    }

    @Test fun codificarConservaSeparadoresYTextoDanadoSeIgnora() {
        val b = BorradorContacto(TipoContacto.CLIENTES, 7, NuevoProductor(TipoDocumento.NIT, "900", "A|B %C", "3"))
        assertEquals(b, decodificarBorradorContacto(b.codificar()))
        assertNull(decodificarBorradorContacto("basura"))
        assertNull(decodificarBorradorContacto("v9|x"))
    }
}
