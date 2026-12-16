package com.cafesmart.app.sale

import com.cafesmart.app.data.inventario.OrigenOcupacionRoom
import com.cafesmart.app.data.inventario.RoomInventoryRepository
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.purchase.BaseFalsa
import com.cafesmart.app.data.purchase.ModoProductor
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.viewmodel.purchase.PurchaseViewModel
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Comprar -> inventario -> vender -> inventario con los dos ViewModels sobre la MISMA BaseFalsa:
// lo que confirma Compras es lo que Ventas ofrece y descuenta.
class FlujoCompraVentaViewModelTest {

    @get:Rule val principal = PrincipalDeVentasRule()

    private val base = BaseFalsa()
    private val compras = PurchaseViewModel(base.repositorio(), OrigenOcupacionRoom(base.sublotes))
    private val ventas by lazy {
        SaleViewModel(base.repositorioVentas(), RoomInventoryRepository(base.lotes, base.sublotes))
            .also { it.cargarClientes(); it.observarInventario() }
    }

    // Compra cafe verde de calidad buena, sin productor registrado, por las pantallas 1 a 3.
    private fun comprar(kg: String) {
        compras.elegirModo(ModoProductor.SIN_REGISTRAR)
        compras.continuarPaso1()
        compras.cambiarTipoCafe(0, "Verde")
        compras.cambiarCalidad(0, Calidad.BUENA)
        compras.cambiarPeso(0, kg)
        compras.cambiarPrecio(0, "14000")
        compras.continuarPaso2()
        compras.confirmarCompra()
        assertTrue(compras.uiState.value.compraRegistrada)
    }

    // Deja la venta sin cliente con el sublote comprado y la cantidad escrita, lista para confirmar.
    private fun prepararVenta(kg: String): Long {
        ventas.elegirModo(ModoCliente.SIN_REGISTRAR)
        ventas.elegirTipoCafe(TipoCafe.VERDE)
        val id = base.sublotes.filas.single().id
        ventas.elegir(id)
        ventas.escribirCantidad(id, kg)
        ventas.cambiarPrecio(Calidad.BUENA, "15000")
        return id
    }

    private fun enInventario() = ventas.uiState.value.inventario.single().sublote.pesoDisponibleKg

    // Normal
    @Test fun comprar100YVender40Deja60() {
        comprar("100")
        assertEquals(100.0, enInventario(), 0.0)

        prepararVenta("40")
        ventas.confirmarVenta()

        assertTrue(ventas.uiState.value.ventaRegistrada)
        assertEquals(60.0, enInventario(), 0.0)
        assertEquals(60.0, base.sublotes.filas.single().pesoDisponibleKg, 0.0)
        assertEquals(600_000L, base.ventas.filas.single().totalRecibido)
    }

    // Limite: se vende exactamente todo.
    @Test fun venderTodoDejaCeroYElSubloteYaNoSeOfrece() {
        comprar("100")
        prepararVenta("100")
        ventas.confirmarVenta()

        assertTrue(ventas.uiState.value.ventaRegistrada)
        assertEquals(0.0, enInventario(), 0.0)

        ventas.reiniciarVenta()
        ventas.elegirTipoCafe(TipoCafe.VERDE)
        assertTrue(ventas.uiState.value.grupos.isEmpty())
        // Sigue en el inventario, solo que agotado.
        assertNotNull(base.sublotes.filas.singleOrNull())
    }

    // Error: se pide mas de lo disponible.
    @Test fun venderMasDeLoDisponibleNoConfirmaYElInventarioQuedaIgual() {
        comprar("100")
        val id = prepararVenta("100,5")

        assertNotNull(ventas.uiState.value.errorDeCantidad(id))
        assertFalse(ventas.uiState.value.puedeConfirmar)
        ventas.confirmarVenta()

        assertFalse(ventas.uiState.value.ventaRegistrada)
        assertEquals(100.0, enInventario(), 0.0)
        assertTrue(base.ventas.filas.isEmpty())
    }
}
