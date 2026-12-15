package com.cafesmart.app.sale

import com.cafesmart.app.viewmodel.sale.ClavePrecio
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.borradores.AlmacenBorradoresMemoria
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.borradores.TipoOperacion
import com.cafesmart.app.data.borradores.claveBorrador
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.viewmodel.sale.AVISO_BORRADOR_RECUPERADO
import com.cafesmart.app.viewmodel.sale.AVISO_BORRADOR_SUBLOTES
import com.cafesmart.app.viewmodel.sale.CargaSubloteVenta
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.viewmodel.sale.decodificarBorradorVenta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Integración del PR #51 (venta desde el detalle de un sublote) con la recuperación de Ventas: la venta desde un
// sublote conserva su origen si se interrumpe, y una venta normal sin terminar no se pisa en silencio (ni al revés).
class VentaDesdeSubloteBorradorTest {
    @get:Rule val principal = PrincipalDeVentasRule()

    private val carlos = Cliente(id = 7, nombre = "Carlos Mejía", documento = "16780012")
    private val repositorio = RepositorioDeVentasFalso(listOf(carlos))
    private val inventario = InventarioDeVentasFalso()
    private val telefono = AlmacenBorradoresMemoria()
    private val clave = claveBorrador(TipoOperacion.VENTA, "cuentaA")
    private val sublote = 5L                                         // café seco, calidad buena

    private fun abrir(): SaleViewModel {
        if (repositorio.inventario == null) repositorio.inventario = inventario
        return SaleViewModel(repositorio, inventario, BorradorDeOperacion(telefono, clave, null)).also {
            it.cargarClientes(); it.observarInventario()
        }
    }

    // "Vender sublote" desde el detalle: el id llega en la ruta (PR #51), con el mismo borrador por cuenta.
    private fun abrirDesde(id: Long): SaleViewModel {
        if (repositorio.inventario == null) repositorio.inventario = inventario
        return SaleViewModel(repositorio, inventario, BorradorDeOperacion(telefono, clave, null), subloteInicialId = id).also {
            it.cargarClientes(); it.observarInventario()
        }
    }

    private fun guardado() = decodificarBorradorVenta(telefono.guardados[clave])

    // Venta desde el detalle: Carlos, todo el sublote 5 a $20.000, en el resumen (paso 2 de 2).
    private fun SaleViewModel.ventaDesdeSublote() = apply {
        preseleccionarSublote(sublote); estaEnPaso(1)
        elegirModo(ModoCliente.REGISTRADO); elegirCliente(carlos)
        estaEnPaso(2); cambiarPrecio(Calidad.BUENA, "20000")
    }

    @Test fun elBorradorGuardaElSubloteDeOrigenYVuelveAlResumen() {
        abrir().ventaDesdeSublote()
        assertEquals(sublote, guardado()?.subloteDeInventarioId)
        val e = abrir().uiState.value                               // la app se cerró y se volvió a abrir
        assertEquals(sublote, e.subloteDeInventarioId)
        assertEquals(2, e.irAPaso)                                   // vuelve al paso 2 de 2, no al flujo normal
        assertEquals(carlos, e.cliente)
        assertEquals("20000", e.precios[ClavePrecio(TipoCafe.SECO, Calidad.BUENA)])
        assertEquals(AVISO_BORRADOR_RECUPERADO, e.avisoRecuperacion)
        assertTrue(repositorio.ventas.isEmpty())                     // nunca se confirma sola
    }

    @Test fun pedirElMismoSubloteConSuVentaSinTerminarLaRecuperaSinPreguntar() {
        abrir().ventaDesdeSublote()
        val vm = abrir().also { it.preseleccionarSublote(sublote) }
        assertNull(vm.uiState.value.ventaDesdeSubloteEnEspera)
        assertEquals(carlos, vm.uiState.value.cliente)
    }

    @Test fun unaVentaNormalSinTerminarNoSePisaAlVenderUnSublote() {
        abrir().apply {
            elegirModo(ModoCliente.REGISTRADO); elegirCliente(carlos); estaEnPaso(2)
            elegir(sublote); escribirCantidad(sublote, "150"); cambiarPrecio(Calidad.BUENA, "20000")
        }
        val antes = telefono.guardados[clave]
        val vm = abrir().also { it.preseleccionarSublote(sublote) }
        assertEquals(sublote, vm.uiState.value.ventaDesdeSubloteEnEspera)   // se pregunta
        assertNull(vm.uiState.value.subloteDeInventarioId)
        assertEquals(150.0, vm.uiState.value.elegidos.single().cantidadKg, 0.0)
        assertEquals(antes, telefono.guardados[clave])               // el borrador anterior sigue igual

        vm.conservarVentaAnterior()                                  // "Seguir esa venta"
        assertNull(vm.uiState.value.ventaDesdeSubloteEnEspera)
        assertEquals(carlos, vm.uiState.value.cliente)
        assertEquals(antes, telefono.guardados[clave])
    }

    @Test fun venderEsteSubloteDescartaLaAnteriorYEmpiezaOtraOperacion() {
        abrir().apply {
            elegirModo(ModoCliente.REGISTRADO); elegirCliente(carlos); estaEnPaso(2)
            elegir(sublote); escribirCantidad(sublote, "150"); cambiarPrecio(Calidad.BUENA, "20000")
        }
        val operacionAnterior = guardado()?.operacionId
        val vm = abrir().also { it.preseleccionarSublote(sublote) }
        vm.venderSubloteEnEspera()
        val e = vm.uiState.value
        assertNull(e.ventaDesdeSubloteEnEspera)
        assertEquals(sublote, e.subloteDeInventarioId)
        assertNull(e.cliente)                                        // empieza en el paso 1, sin la venta anterior
        assertNull(e.avisoRecuperacion)
        assertEquals(sublote, guardado()?.subloteDeInventarioId)
        assertNotEquals(operacionAnterior, guardado()?.operacionId)  // otra operación: no choca con la anterior
    }

    @Test fun siElSubloteYaNoEstaLaVentaPasaAlFlujoNormalConAviso() {
        abrir().ventaDesdeSublote()
        inventario.lotes.value = inventario.lotes.value.map { g -> g.copy(sublotes = g.sublotes.filter { it.id != sublote }) }
        val e = abrir().uiState.value
        assertNull(e.subloteDeInventarioId)
        assertTrue(e.elegidos.isEmpty())
        assertEquals(AVISO_BORRADOR_SUBLOTES, e.avisoRecuperacion)
        assertEquals(2, e.irAPaso)                                   // al paso 2 normal para elegir otro café
    }

    @Test fun confirmarUnaVentaDesdeSubloteBorraElBorradorYNoSeRepite() {
        val vm = abrir().ventaDesdeSublote()
        vm.confirmarVenta(); vm.confirmarVenta()                     // doble toque
        assertEquals(1, repositorio.ventas.size)
        assertNull(telefono.guardados[clave])
        assertNull(abrir().uiState.value.avisoRecuperacion)
    }

    @Test fun unBorradorV1SeSigueLeyendoComoVentaNormal() {
        abrir().ventaDesdeSublote()
        val v3 = telefono.guardados[clave]!!
        // v2 = sin modo de venta y con el precio solo por calidad; v1 = v2 sin el sublote de origen.
        val v2 = "v2" + v3.removePrefix("v3").substringBeforeLast("|").replace("SECO:", "")
        val v1 = "v1" + v2.removePrefix("v2").substringBeforeLast("|")
        val b = decodificarBorradorVenta(v1)
        assertNull(b?.subloteDeInventarioId)
        assertEquals(carlos.id, b?.clienteId)
        assertEquals("20000", b?.precios?.get(ClavePrecio(TipoCafe.SECO, Calidad.BUENA)))
        assertEquals(sublote, decodificarBorradorVenta(v2)?.subloteDeInventarioId)
    }

    @Test fun desdeLaRutaSinBorradorEmpiezaConTodoElSubloteDisponible() {
        val e = abrirDesde(sublote).uiState.value
        assertEquals(sublote, e.subloteDeInventarioId)
        assertEquals(CargaSubloteVenta.DISPONIBLE, e.cargaSublote)
        assertEquals(sublote, e.elegidos.single().id)
        assertNull(e.ventaDesdeSubloteEnEspera)
    }

    @Test fun desdeLaRutaConSuMismaVentaSinTerminarVuelveAlResumen() {
        abrir().ventaDesdeSublote()
        val e = abrirDesde(sublote).uiState.value
        assertNull(e.ventaDesdeSubloteEnEspera)
        assertEquals(sublote, e.subloteDeInventarioId)
        assertEquals(CargaSubloteVenta.DISPONIBLE, e.cargaSublote)
        assertEquals(2, e.irAPaso)
        assertEquals(carlos, e.cliente)
        assertEquals("20000", e.precios[ClavePrecio(TipoCafe.SECO, Calidad.BUENA)])
    }

    @Test fun desdeLaRutaConUnaVentaNormalSinTerminarPreguntaSinPisarla() {
        abrir().apply {
            elegirModo(ModoCliente.REGISTRADO); elegirCliente(carlos); estaEnPaso(2)
            elegir(sublote); escribirCantidad(sublote, "150"); cambiarPrecio(Calidad.BUENA, "20000")
        }
        val antes = telefono.guardados[clave]
        val vm = abrirDesde(sublote)
        assertEquals(sublote, vm.uiState.value.ventaDesdeSubloteEnEspera)
        assertNull(vm.uiState.value.subloteDeInventarioId)
        assertEquals(150.0, vm.uiState.value.elegidos.single().cantidadKg, 0.0)
        assertEquals(antes, telefono.guardados[clave])

        vm.venderSubloteEnEspera()                                   // "Vender este sublote"
        val e = vm.uiState.value
        assertEquals(sublote, e.subloteDeInventarioId)
        assertEquals(CargaSubloteVenta.DISPONIBLE, e.cargaSublote)
        assertNull(e.cliente)
        assertNotEquals(antes, telefono.guardados[clave])
    }

    @Test fun unBorradorDeSubloteAgotadoNoDejaContinuar() {
        abrir().ventaDesdeSublote()
        inventario.lotes.value = inventario.lotes.value.map { g ->
            g.copy(sublotes = g.sublotes.map { if (it.id == sublote) it.copy(pesoDisponibleKg = 0.0) else it })
        }
        val e = abrirDesde(sublote).uiState.value
        assertEquals(sublote, e.subloteDeInventarioId)
        assertEquals(CargaSubloteVenta.AGOTADO, e.cargaSublote)
        assertEquals(false, e.continuarPaso1Habilitado)
        assertNull(e.irAPaso)                                        // se queda en el paso 1 con el aviso
        assertTrue(repositorio.ventas.isEmpty())
    }
}
