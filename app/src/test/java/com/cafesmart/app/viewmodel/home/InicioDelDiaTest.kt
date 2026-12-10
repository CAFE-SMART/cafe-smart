package com.cafesmart.app.viewmodel.home

import com.cafesmart.app.data.finanzas.TipoMovimiento
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.VentaInicioFila
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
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

class InicioDelDiaTest {
    @Before fun antes() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun despues() { Dispatchers.resetMain() }

    private val hoy = Fecha(28, 11, 2026)
    private val ayer = Fecha(27, 11, 2026)
    private val inventario = object : InventoryRepository {
        override fun observarLotes() = flowOf(emptyList<LoteConSublotes>())
    }

    @Test fun unaVentaDeVariosSublotesCuentaUnaVezYLasVentasSeActualizanSolas() {
        fun venta(id: Long, fecha: Fecha, kg: Double) =
            VentaInicioFila(id, fechaAMilis(fecha), "Cliente", 40_000L, kg, "VERDE")
        val ventas = MutableStateFlow(listOf(venta(7, hoy, 30.0), venta(7, hoy, 12.5), venta(5, ayer, 999.0)))
        val vm = HomeViewModel(inventario, flowOf(emptyList()), null, null, hoy = { hoy }, ventas = ventas)
        assertEquals(42.5, vm.uiState.value.kgVendidos, 0.0)
        assertEquals(1, vm.uiState.value.movimientos.size)

        ventas.value += venta(8, hoy, 50.0)
        assertEquals(92.5, vm.uiState.value.kgVendidos, 0.0)
        assertEquals(2, vm.uiState.value.movimientos.count { it.tipo == TipoMovimiento.VENTA })
    }

    @Test fun esperaLaPrimeraLecturaDeGastosAntesDeMostrarQueNoHayCompras() {
        val gastos = MutableStateFlow<List<GastoEntity>?>(null)
        val vm = HomeViewModel(
            inventario, flowOf(emptyList()), null, null, hoy = { hoy },
            gastos = flow { gastos.collect { if (it != null) emit(it) } },
        )
        assertTrue(vm.uiState.value.cargando)
        gastos.value = emptyList()
        assertFalse(vm.uiState.value.cargando)
        assertFalse(vm.uiState.value.tieneCompras)
    }

    @Test fun unFalloAlLeerGastosSePuedeReintentar() {
        var falla = true
        val vm = HomeViewModel(
            inventario, flowOf(emptyList()), null, null, hoy = { hoy },
            gastos = flow {
                if (falla) error("Room")
                emit(emptyList())
            },
        )
        assertEquals(ERROR_INICIO, vm.uiState.value.error)
        assertFalse(vm.uiState.value.cargando)
        falla = false
        vm.reintentar()
        assertNull(vm.uiState.value.error)
    }
}
