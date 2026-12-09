package com.cafesmart.app.sale

import androidx.lifecycle.SavedStateHandle
import com.cafesmart.app.data.borradores.AlmacenBorradoresMemoria
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.borradores.TipoOperacion
import com.cafesmart.app.data.borradores.claveBorrador
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.purchase.BaseFalsa
import com.cafesmart.app.data.purchase.CafeValidado
import com.cafesmart.app.data.sale.ItemVenta
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.viewmodel.sale.AVISO_BORRADOR_CANTIDAD
import com.cafesmart.app.viewmodel.sale.AVISO_BORRADOR_CLIENTE
import com.cafesmart.app.viewmodel.sale.AVISO_BORRADOR_RECUPERADO
import com.cafesmart.app.viewmodel.sale.BorradorVenta
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.viewmodel.sale.decodificarBorradorVenta
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Recuperar una venta interrumpida (Amelia, orden 21). Casos BOR-08 a BOR-13, BOR-15 y BOR-16 del plan de pruebas.
// "Abrir" un ViewModel nuevo con el mismo almacén equivale a cerrar la app y volver a abrirla.
class RecuperarVentaTest {
    @get:Rule val principal = PrincipalDeVentasRule()

    private val carlos = Cliente(id = 7, nombre = "Carlos Mejía", documento = "16780012")
    private val repositorio = RepositorioDeVentasFalso(listOf(carlos))
    private val inventario = InventarioDeVentasFalso()
    private val telefono = AlmacenBorradoresMemoria()
    private val clave = claveBorrador(TipoOperacion.VENTA, "cuentaA")

    private fun abrir(estadoGuardado: SavedStateHandle? = null, claveCuenta: String = clave): SaleViewModel {
        if (repositorio.inventario == null) repositorio.inventario = inventario
        return SaleViewModel(repositorio, inventario, BorradorDeOperacion(telefono, claveCuenta, estadoGuardado)).also {
            it.cargarClientes(); it.observarInventario()
        }
    }

    // Venta a medio hacer: Carlos, 150 kg del sublote 5 a $20.000, en el paso [paso].
    private fun SaleViewModel.ventaAMedias(paso: Int = 2) = apply {
        elegirModo(ModoCliente.REGISTRADO); elegirCliente(carlos); estaEnPaso(2)
        elegir(5); escribirCantidad(5, "150"); cambiarPrecio(Calidad.BUENA, "20000")
        estaEnPaso(paso)
    }

    @Test fun bor09_formularioSinTocarNoGuardaYAlEscribirSeGuardaElProgreso() {
        val vm = abrir()
        assertNull(telefono.guardados[clave])
        vm.ventaAMedias()
        val guardado = decodificarBorradorVenta(telefono.guardados[clave])!!
        assertEquals(2, guardado.paso)
        assertEquals(listOf(5L to 150.0), guardado.elegidos)
        assertEquals(carlos.id, guardado.clienteId)
    }

    @Test fun bor10_alVolverAAbrirRecuperaClienteCafePrecioYPaso() {
        abrir().ventaAMedias(paso = 3)
        val vm = abrir()                                    // la app se cerró y se volvió a abrir
        val e = vm.uiState.value
        assertEquals(carlos, e.cliente)
        assertEquals(listOf(5L), e.elegidos.map { it.id })
        assertEquals(150.0, e.elegidos.single().cantidadKg, 0.0)
        assertEquals("20000", e.precios[Calidad.BUENA])
        assertEquals(3, e.irAPaso)                          // todo sigue válido: vuelve al paso 3
        assertEquals(AVISO_BORRADOR_RECUPERADO, e.avisoRecuperacion)
        assertFalse(e.ventaRegistrada)                      // nunca se confirma sola
        assertTrue(repositorio.ventas.isEmpty())
    }

    @Test fun bor10_siAndroidCierraElProcesoRecuperaDesdeSavedStateHandle() {
        val estado = SavedStateHandle()
        abrir(estado).ventaAMedias()
        telefono.guardados.clear()                          // aunque el almacén no lo tuviera, SavedStateHandle sí
        assertEquals(listOf(5L), abrir(estado).uiState.value.elegidos.map { it.id })
    }

    @Test fun bor11_alConfirmarSeBorraElBorrador() {
        val vm = abrir().ventaAMedias(paso = 3)
        vm.confirmarVenta()
        assertTrue(vm.uiState.value.ventaRegistrada)
        assertNull(telefono.guardados[clave])
        assertEquals(1, repositorio.ventas.size)
    }

    @Test fun bor12_alCancelarSeBorraElBorrador() {
        val vm = abrir().ventaAMedias()
        vm.cancelarVenta()
        assertNull(telefono.guardados[clave])
        assertNull(abrir().uiState.value.irAPaso)
    }

    @Test fun bor08_siGuardarFallaElBorradorSeConserva() {
        val vm = abrir().ventaAMedias(paso = 3)
        repositorio.fallarAlRegistrar = true
        vm.confirmarVenta()
        assertNotNull(vm.uiState.value.errorAlGuardar)
        assertNotNull(telefono.guardados[clave])
    }

    @Test fun bor13_otraCuentaNoRecuperaElBorrador() {
        abrir().ventaAMedias()
        val otra = abrir(claveCuenta = claveBorrador(TipoOperacion.VENTA, "cuentaB"))
        assertTrue(otra.uiState.value.elegidos.isEmpty())
        assertNull(otra.uiState.value.cliente)
        // Y el de la demostración es otro borrador distinto del real de la misma cuenta.
        assertTrue(claveBorrador(TipoOperacion.VENTA, "cuentaA", demo = true) != clave)
    }

    @Test fun bor15_siYaNoHayCafeSuficientePideCorregirLaCantidad() {
        abrir().ventaAMedias(paso = 3)
        // Mientras tanto se vendió parte del sublote 5: quedan 100 kg.
        inventario.lotes.value = inventario.lotes.value.map { g ->
            g.copy(sublotes = g.sublotes.map { if (it.id == 5L) it.copy(pesoDisponibleKg = 100.0) else it })
        }
        val e = abrir().uiState.value
        assertEquals(2, e.irAPaso)                          // vuelve al paso 2 para corregir, no al 3
        assertTrue(e.avisoRecuperacion!!.contains(AVISO_BORRADOR_CANTIDAD))
        assertNotNull(e.errorDeCantidad(5))
        assertFalse(e.puedeConfirmar)
    }

    // Deja sin café los sublotes [ids], como si se hubieran vendido mientras la venta estaba sin terminar.
    private fun agotar(vararg ids: Long) {
        inventario.lotes.value = inventario.lotes.value.map { g ->
            g.copy(sublotes = g.sublotes.map { if (it.id in ids) it.copy(pesoDisponibleKg = 0.0) else it })
        }
    }

    @Test fun conElSubloteAgotadoElBorradorSeDescartaYLaVentaEmpiezaLimpia() {
        abrir().ventaAMedias(paso = 3)
        val operacionAnterior = decodificarBorradorVenta(telefono.guardados[clave])!!.operacionId
        agotar(5L)
        val vm = abrir()
        val e = vm.uiState.value
        assertNull(e.avisoRecuperacion)
        assertNull(e.irAPaso)
        assertNull(e.modo)
        assertNull(e.cliente)
        assertTrue(e.elegidos.isEmpty())
        assertTrue(e.precios.isEmpty())
        assertNull(telefono.guardados[clave])
        // La venta nueva es otra operación.
        vm.elegirModo(ModoCliente.SIN_REGISTRAR)
        assertTrue(decodificarBorradorVenta(telefono.guardados[clave])!!.operacionId != operacionAnterior)
    }

    @Test fun conUnoAgotadoYOtroConCafeSoloSeQuitaElAgotadoSinAvisoRojo() {
        abrir().ventaAMedias().apply { elegir(8); cambiarPrecio(Calidad.REGULAR, "15000"); estaEnPaso(3) }
        agotar(5L)
        val e = abrir().uiState.value
        assertEquals(listOf(8L), e.elegidos.map { it.id })
        assertEquals(carlos, e.cliente)
        assertEquals(mapOf(Calidad.REGULAR to "15000"), e.precios)
        assertEquals(AVISO_BORRADOR_RECUPERADO, e.avisoRecuperacion)
        assertEquals(2, e.irAPaso)                          // cambió lo elegido: se revisa antes de confirmar
        assertTrue(e.puedeContinuar)
        assertEquals(listOf(8L), decodificarBorradorVenta(telefono.guardados[clave])!!.elegidos.map { it.first })
    }

    @Test fun sinSublotesAgotadosElBorradorSeRecuperaIgual() {
        abrir().ventaAMedias().apply { elegir(8); cambiarPrecio(Calidad.REGULAR, "15000"); estaEnPaso(3) }
        val guardado = telefono.guardados[clave]
        val e = abrir().uiState.value
        assertEquals(listOf(5L, 8L), e.elegidos.map { it.id })
        assertEquals(mapOf(Calidad.BUENA to "20000", Calidad.REGULAR to "15000"), e.precios)
        assertEquals(3, e.irAPaso)
        assertEquals(AVISO_BORRADOR_RECUPERADO, e.avisoRecuperacion)
        assertEquals(guardado, telefono.guardados[clave])
    }

    @Test fun siElClienteYaNoExisteVuelveAlPaso1() {
        abrir().ventaAMedias(paso = 3)
        repositorio.clientes.clear()
        val e = abrir().uiState.value
        assertNull(e.cliente)
        assertNull(e.irAPaso)                               // se queda en el paso 1
        assertTrue(e.avisoRecuperacion!!.contains(AVISO_BORRADOR_CLIENTE))
    }

    @Test fun textoDanadoSeIgnoraYCodificarConservaSeparadores() {
        assertNull(decodificarBorradorVenta("v9|basura"))
        val b = BorradorVenta(2, ModoCliente.NUEVO, null, com.cafesmart.app.data.sale.NuevoCliente(nombre = "Ana | Ruiz; S.A., 50%"),
            com.cafesmart.app.data.model.TipoCafe.SECO, listOf(5L to 12.5), mapOf(5L to "12,5"), mapOf(Calidad.BUENA to "20000"),
            Fecha(28, 11, 2026), "op-1")
        assertEquals(b, decodificarBorradorVenta(b.codificar()))
    }

    // BOR-16: la app se interrumpe justo después de confirmar (la venta quedó en Room pero el borrador no se borró).
    // Al confirmar otra vez con el mismo identificador de operación no se guarda otra venta ni se descuenta otra vez.
    @Test fun bor16_confirmarDosVecesLaMismaOperacionGuardaUnaSolaVenta() = runBlocking {
        val base = BaseFalsa()
        base.repositorio().registrarCompra(null, Fecha(28, 11, 2026), listOf(CafeValidado("Seco", Calidad.BUENA, 100.0, 10_000.0)))
        val sublote = base.sublotes.listar().single().id
        val ventas = base.repositorioVentas()
        val primera = ventas.registrarVenta(null, Fecha(28, 11, 2026), listOf(ItemVenta(sublote, 30.0, 20_000)), "op-123")
        val segunda = ventas.registrarVenta(null, Fecha(28, 11, 2026), listOf(ItemVenta(sublote, 30.0, 20_000)), "op-123")
        assertEquals(primera, segunda)
        assertEquals(1, base.ventas.listar().size)
        assertEquals(70.0, base.sublotes.listar().single().pesoDisponibleKg, 0.0)
        assertTrue(ventas.operacionRegistrada("op-123"))
    }

    @Test fun bor16_compraConfirmadaDosVecesConLaMismaOperacionSeGuardaUnaVez() = runBlocking {
        val base = BaseFalsa()
        val compras = base.repositorio()
        val cafes = listOf(CafeValidado("Verde", Calidad.BUENA, 40.0, 10_000.0), CafeValidado("Seco", Calidad.MALA, 10.0, 9_000.0))
        val a = compras.registrarCompra(null, Fecha(28, 11, 2026), cafes, "op-c")
        val b = compras.registrarCompra(null, Fecha(28, 11, 2026), cafes, "op-c")
        assertEquals(a, b)
        assertEquals(1, base.compras.listar().size)
        assertEquals(2, base.sublotes.listar().size)        // BOR-14: las dos entradas, una sola vez
    }
}
