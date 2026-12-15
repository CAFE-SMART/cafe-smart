package com.cafesmart.app.sale

import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.viewmodel.sale.BorradorVenta
import com.cafesmart.app.viewmodel.sale.ClavePrecio
import com.cafesmart.app.viewmodel.sale.ModoVenta
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.viewmodel.sale.decodificarBorradorVenta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Una venta puede llevar sublotes de varios tipos de café («Venta parcial») o todo el café de la bodega («Venta total»).
// Sublotes de ejemplo: verde 1 (buena, 60 kg), 2 y 3 (regular, 120 y 80 kg), 4 (mala, 30 kg);
// seco 5 y 6 (buena, 200 y 100 kg), 8 (regular, 150 kg), 9 (mala, 71 kg); trillado 10 (buena, 23 kg).
class VariosTiposVentasTest {

    @get:Rule val principal = PrincipalDeVentasRule()

    private val secoBueno = ClavePrecio(TipoCafe.SECO, Calidad.BUENA)
    private val verdeBueno = ClavePrecio(TipoCafe.VERDE, Calidad.BUENA)

    // Un seco bueno (sublote 5) y un verde bueno (sublote 1), elegidos desde su pestaña.
    private fun SaleViewModel.secoYVerde() = apply {
        elegir(5)
        elegirTipoCafe(TipoCafe.VERDE)
        elegir(1)
    }

    // ---------- Venta parcial con varios tipos ----------

    @Test fun sePuedenElegirSublotesDeDosTiposEnLaMismaVenta() {
        val estado = viewModelDeVentasDePrueba().secoYVerde().uiState.value
        assertEquals(listOf(5L, 1L), estado.elegidos.map { it.id })
        assertEquals(listOf(TipoCafe.VERDE, TipoCafe.SECO), estado.tiposElegidos)
        assertEquals(260.0, estado.totalKg, 0.0)
    }

    @Test fun lasPestanasContaniLoElegidoEnCadaTipo() {
        val estado = viewModelDeVentasDePrueba().secoYVerde().apply { elegir(2) }.uiState.value
        assertEquals(2, estado.elegidosDelTipo(TipoCafe.VERDE))
        assertEquals(1, estado.elegidosDelTipo(TipoCafe.SECO))
        assertEquals(0, estado.elegidosDelTipo(TipoCafe.TRILLADO))
    }

    @Test fun laMismaCalidadDeDosTiposPideDosPreciosDistintos() {
        val vm = viewModelDeVentasDePrueba().secoYVerde()
        assertEquals(listOf(verdeBueno, secoBueno), vm.uiState.value.clavesElegidas)
        vm.cambiarPrecio(Calidad.BUENA, "16000")             // la pestaña activa es Verde
        assertEquals("16000", vm.uiState.value.precios[verdeBueno])
        assertNull(vm.uiState.value.precios[secoBueno])
        assertFalse(vm.uiState.value.puedeContinuar)         // falta el precio del seco
        vm.elegirTipoCafe(TipoCafe.SECO)
        vm.cambiarPrecio(Calidad.BUENA, "21000")
        assertTrue(vm.uiState.value.puedeContinuar)
        assertEquals("16000", vm.uiState.value.precios[verdeBueno])
    }

    @Test fun totalARecibirUsaElPrecioDeCadaTipo() {
        val vm = viewModelDeVentasDePrueba().secoYVerde()
        vm.cambiarPrecio(verdeBueno, "16000")
        vm.cambiarPrecio(secoBueno, "21000")
        vm.cambiarCantidad(5, 100.0)
        // verde: 60 kg x 16.000 = 960.000; seco: 100 kg x 21.000 = 2.100.000
        assertEquals(3_060_000L, vm.uiState.value.totalARecibir)
    }

    @Test fun alQuitarElUltimoSubloteDeUnTipoSeBorraSuPrecio() {
        val vm = viewModelDeVentasDePrueba().secoYVerde()
        vm.cambiarPrecio(verdeBueno, "16000")
        vm.cambiarPrecio(secoBueno, "21000")
        vm.alternarSublote(vm.sublote(1))
        assertNull(vm.uiState.value.precios[verdeBueno])
        assertEquals("21000", vm.uiState.value.precios[secoBueno])
    }

    @Test fun continuarSinPrecioDeOtraPestanaAbreEsaPestana() {
        val vm = viewModelDeVentasDePrueba().secoYVerde()
        vm.cambiarPrecio(verdeBueno, "16000")                // falta el del seco; la pestaña activa es Verde
        assertFalse(vm.intentarContinuarPaso2())
        assertEquals(TipoCafe.SECO, vm.uiState.value.tipoCafe)
        assertNotNull(vm.uiState.value.grupos.first().precio?.error)
    }

    @Test fun seleccionarTodoSoloAfectaALaPestanaActiva() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5) }
        vm.elegirTipoCafe(TipoCafe.VERDE)
        vm.alternarTodos()
        assertEquals(listOf(5L, 1L, 2L, 3L, 4L), vm.uiState.value.elegidos.map { it.id })
        vm.alternarTodos()
        assertEquals(listOf(5L), vm.uiState.value.elegidos.map { it.id })
    }

    @Test fun confirmarRegistraTodosLosSublotesConElPrecioDeSuTipo() {
        val repositorio = RepositorioDeVentasFalso()
        val vm = viewModelDeVentasDePrueba(repositorio).secoYVerde()
        vm.elegirModo(ModoCliente.SIN_REGISTRAR)
        vm.cambiarPrecio(verdeBueno, "16000")
        vm.cambiarPrecio(secoBueno, "21000")
        assertTrue(vm.uiState.value.puedeConfirmar)
        vm.confirmarVenta()
        val items = repositorio.ventas.single().items.associateBy { it.subloteId }
        assertEquals(16_000L, items.getValue(1L).precioKg)
        assertEquals(21_000L, items.getValue(5L).precioKg)
        assertEquals(2, items.size)
    }

    @Test fun elResumenDiceCuantosTiposLlevaLaVenta() {
        val vm = viewModelDeVentasDePrueba().secoYVerde()
        assertEquals("2 tipos de café · 2 sublotes", vm.uiState.value.cafeResumenTexto)
        vm.alternarSublote(vm.sublote(1))
        vm.elegir(6)
        assertEquals("Seco · 2 sublotes", vm.uiState.value.cafeResumenTexto)
    }

    // ---------- Venta total ----------

    @Test fun ventaTotalEligeTodoElCafeDeTodosLosTiposConSuCantidadCompleta() {
        val vm = viewModelDeVentasDePrueba()
        vm.elegirModoVenta(ModoVenta.TOTAL)
        val estado = vm.uiState.value
        assertEquals(9, estado.elegidos.size)
        assertTrue(estado.elegidos.all { it.cantidadKg == it.disponibleKg })
        assertEquals(834.0, estado.totalKg, 0.0)
        assertTrue(estado.modoTotal)
    }

    @Test fun ventaTotalPideUnPrecioPorTipoYCalidad() {
        val vm = viewModelDeVentasDePrueba()
        vm.elegirModoVenta(ModoVenta.TOTAL)
        // verde: buena, regular, mala · seco: buena, regular, mala · trillado: buena
        assertEquals(7, vm.uiState.value.resumenTotal.size)
        assertEquals("Café verde · calidad buena", vm.uiState.value.resumenTotal.first().titulo)
        assertFalse(vm.uiState.value.puedeContinuar)
        vm.uiState.value.clavesElegidas.forEach { vm.cambiarPrecio(it, "10000") }
        assertTrue(vm.uiState.value.puedeContinuar)
        assertEquals(8_340_000L, vm.uiState.value.totalARecibir)
    }

    @Test fun ventaTotalConservaLosPreciosYaEscritos() {
        val vm = viewModelDeVentasDePrueba().secoYVerde()
        vm.cambiarPrecio(verdeBueno, "16000")
        vm.cambiarPrecio(secoBueno, "21000")
        vm.elegirModoVenta(ModoVenta.TOTAL)
        assertEquals("16000", vm.uiState.value.precios[verdeBueno])
        assertEquals("21000", vm.uiState.value.precios[secoBueno])
    }

    @Test fun ventaTotalDejaCantidadCompletaAunqueAntesSeHayaBajado() {
        val vm = viewModelDeVentasDePrueba().apply { elegir(5); escribirCantidad(5, "50") }
        vm.elegirModoVenta(ModoVenta.TOTAL)
        assertEquals(200.0, vm.uiState.value.elegidos.first { it.id == 5L }.cantidadKg, 0.0)
        assertTrue(vm.uiState.value.textosCantidad.isEmpty())
    }

    @Test fun volverAParcialDesdeElEnlaceConservaLoElegidoParaQuitarSublotes() {
        val vm = viewModelDeVentasDePrueba()
        vm.elegirModoVenta(ModoVenta.TOTAL)
        vm.elegirModoVenta(ModoVenta.PARCIAL, conservarSeleccion = true)
        assertEquals(9, vm.uiState.value.elegidos.size)
        vm.alternarSublote(vm.sublote(10))
        assertEquals(8, vm.uiState.value.elegidos.size)
        assertFalse(vm.uiState.value.modoTotal)
    }

    @Test fun volverAParcialDesdeElBotonDejaLaSeleccionYLosPreciosVacios() {
        val vm = viewModelDeVentasDePrueba()
        vm.elegirModoVenta(ModoVenta.TOTAL)
        vm.uiState.value.clavesElegidas.forEach { vm.cambiarPrecio(it, "10000") }
        vm.elegirModoVenta(ModoVenta.PARCIAL)
        assertTrue(vm.uiState.value.elegidos.isEmpty())
        assertTrue(vm.uiState.value.precios.isEmpty())
        assertFalse(vm.uiState.value.modoTotal)
    }

    @Test fun ventaTotalSinCafeMuestraMensaje() {
        val vm = viewModelDeVentasDePrueba(inventario = InventarioDeVentasFalso().also { it.lotes.value = emptyList() })
        vm.elegirModoVenta(ModoVenta.TOTAL)
        assertEquals("No tienes café disponible para vender.", vm.uiState.value.mensajeSinCafeTotal)
        assertTrue(vm.uiState.value.elegidos.isEmpty())
    }

    @Test fun ventaTotalSeRegistraConUnItemPorSublote() {
        val repositorio = RepositorioDeVentasFalso()
        val vm = viewModelDeVentasDePrueba(repositorio)
        vm.elegirModo(ModoCliente.SIN_REGISTRAR)
        vm.elegirModoVenta(ModoVenta.TOTAL)
        vm.uiState.value.clavesElegidas.forEach { vm.cambiarPrecio(it, "10000") }
        vm.confirmarVenta()
        assertEquals(9, repositorio.ventas.single().items.size)
    }

    // ---------- Borrador ----------

    @Test fun elBorradorGuardaPreciosPorTipoYElModoDeVenta() {
        val vm = viewModelDeVentasDePrueba().secoYVerde()
        vm.cambiarPrecio(verdeBueno, "16000")
        vm.cambiarPrecio(secoBueno, "21000")
        vm.elegirModoVenta(ModoVenta.TOTAL)
        val texto = BorradorVenta.de(vm.uiState.value, "op-1")!!.codificar()
        assertTrue(texto.startsWith("v3|"))
        val leido = decodificarBorradorVenta(texto)!!
        assertEquals("16000", leido.precios[verdeBueno])
        assertEquals("21000", leido.precios[secoBueno])
        assertEquals(ModoVenta.TOTAL, leido.modoVenta)
    }

    @Test fun unBorradorV2SeLeeConElPrecioEnElTipoDeSuPestana() {
        // v2 con un precio "BUENA,20000" y pestaña Verde: la clave queda como Verde · buena.
        val texto = listOf(
            "v2", "2", "", "", "CC", "", "", "", "VERDE", "1,60.0", "", "BUENA,20000", "1-12-2026", "op", ""
        ).joinToString("|")
        val leido = decodificarBorradorVenta(texto)!!
        assertEquals("20000", leido.precios[verdeBueno])
        assertEquals(ModoVenta.PARCIAL, leido.modoVenta)
    }

    @Test fun alRecuperarUnBorradorConDosTiposNoSeQuitaNingunSublote() {
        val vm = viewModelDeVentasDePrueba().secoYVerde()
        val borrador = BorradorVenta.de(vm.uiState.value, "op-1")!!
        val recuperado = borrador.aplicar(vm.uiState.value.copy(elegidos = emptyList(), precios = emptyMap()))
        assertEquals(listOf(5L, 1L), recuperado.estado.elegidos.map { it.id })
    }
}
