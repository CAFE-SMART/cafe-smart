package com.cafesmart.app.sale

import com.cafesmart.app.data.inventario.OrigenOcupacionRoom
import com.cafesmart.app.data.inventario.RoomInventoryRepository
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.purchase.BaseFalsa
import com.cafesmart.app.data.purchase.ModoProductor
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.viewmodel.inventory.EstadoBodega
import com.cafesmart.app.viewmodel.inventory.calcularOcupacionBodega
import com.cafesmart.app.viewmodel.purchase.NivelAvisoCapacidad
import com.cafesmart.app.viewmodel.purchase.PurchaseViewModel
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Compra -> aviso de bodega -> venta libera el aviso, con los dos ViewModels sobre la misma BaseFalsa.
// Capacidad de 1.000 kg: 800 es el 80 % y 900 el 90 %.
class AvisoBodegaCompraVentaTest {

    @get:Rule val principal = PrincipalDeVentasRule()

    private val capacidad = 1_000.0
    private val base = BaseFalsa()
    private val ocupacion = OrigenOcupacionRoom(base.sublotes)
    private val compras = PurchaseViewModel(base.repositorio(), ocupacion)

    private fun kgOcupados() = runBlocking { ocupacion.kgOcupados() }
    private fun estadoBodega() = calcularOcupacionBodega(kgOcupados(), capacidad).estado

    // Compra nueva de cafe verde y devuelve el nivel del aviso que dejo (null = sin aviso).
    private fun comprar(kg: Int): NivelAvisoCapacidad? {
        compras.reiniciarCompra()
        compras.actualizarBodega(capacidad, kgOcupados())
        compras.elegirModo(ModoProductor.SIN_REGISTRAR)
        compras.continuarPaso1()
        compras.cambiarTipoCafe(0, "Verde")
        compras.cambiarCalidad(0, Calidad.BUENA)
        compras.cambiarPeso(0, "$kg")
        compras.cambiarPrecio(0, "14000")
        compras.continuarPaso2()
        compras.confirmarCompra()
        assertTrue(compras.uiState.value.compraRegistrada)
        return compras.uiState.value.avisoAlRegistrar?.nivel
    }

    // Vende del primer sublote comprado.
    private fun vender(kg: Int) {
        val ventas = SaleViewModel(base.repositorioVentas(), RoomInventoryRepository(base.lotes, base.sublotes))
        ventas.observarInventario()
        ventas.elegirModo(ModoCliente.SIN_REGISTRAR)
        ventas.elegirTipoCafe(TipoCafe.VERDE)
        val id = base.sublotes.filas.first().id
        ventas.elegir(id)
        ventas.escribirCantidad(id, "$kg")
        ventas.cambiarPrecio(Calidad.BUENA, "15000")
        ventas.confirmarVenta()
        assertTrue(ventas.uiState.value.ventaRegistrada)
    }

    // Normal: por debajo del 80 % no hay aviso.
    @Test fun unaCompraPorDebajoDel80PorCientoNoAvisa() {
        assertNull(comprar(700))
        assertEquals(EstadoBodega.NORMAL, estadoBodega())
    }

    // Limite: justo 80 % es amarillo sin mensaje; justo 90 % avisa; la venta lo libera.
    @Test fun en80EsSoloAmarilloYEn90AvisaHastaQueSeVende() {
        assertNull(comprar(800))
        assertEquals(EstadoBodega.ADVERTENCIA, estadoBodega())

        assertEquals(NivelAvisoCapacidad.CASI_LLENA, comprar(100))
        assertEquals(EstadoBodega.CRITICA, estadoBodega())

        vender(300)
        assertEquals(EstadoBodega.NORMAL, estadoBodega())
        assertNull(comprar(100))
    }

    // Error: pasar del 100 % avisa, pero la compra se guarda igual.
    @Test fun unaCompraQueSuperaLaCapacidadAvisaYNoBloquea() {
        assertEquals(NivelAvisoCapacidad.SUPERADA, comprar(1_100))
        assertEquals(1_100.0, kgOcupados(), 0.0)

        vender(500)
        assertEquals(600.0, kgOcupados(), 0.0)
        assertNull(comprar(100))
    }
}
