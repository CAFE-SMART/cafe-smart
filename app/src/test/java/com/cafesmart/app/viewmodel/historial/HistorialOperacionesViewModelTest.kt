package com.cafesmart.app.viewmodel.historial

import com.cafesmart.app.data.historial.DatosHistorial
import com.cafesmart.app.data.historial.HistorialOperacionesRepository
import com.cafesmart.app.data.local.VentaEntity
import com.cafesmart.app.data.model.Fecha
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistorialOperacionesViewModelTest {

    @Before fun preparar() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun limpiar() = Dispatchers.resetMain()

    private val conUnaVenta = DatosHistorial(ventas = listOf(VentaEntity(id = 5, fecha = 0, totalRecibido = 1000)))

    @Test
    fun abreYCierraElDetalleDeUnaVenta() {
        val vm = HistorialOperacionesViewModel(TipoOperacionHistorial.VENTA, { conUnaVenta })
        vm.abrir(5)
        assertEquals(5L, vm.estado.value.detalle?.id)
        vm.cerrarDetalle()
        assertNull(vm.estado.value.detalle)
    }

    @Test
    fun elFiltroCambiaLoQueSeMuestra() {
        // La venta es del 1 de enero de 1970.
        val vm = HistorialOperacionesViewModel(
            TipoOperacionHistorial.VENTA, { conUnaVenta }, hoy = { Fecha(5, 1, 1970) },
        )
        assertEquals(1, vm.estado.value.delPeriodo.size)
        vm.cambiarPeriodo(PeriodoHistorial.HOY)
        assertEquals(0, vm.estado.value.delPeriodo.size)
    }

    @Test
    fun errorAlLeerYReintento() {
        var falla = true
        val vm = HistorialOperacionesViewModel(
            TipoOperacionHistorial.VENTA,
            HistorialOperacionesRepository { if (falla) error("sin base") else conUnaVenta },
        )
        assertEquals(ERROR_HISTORIAL, vm.estado.value.error)
        falla = false
        vm.cargar()
        assertNull(vm.estado.value.error)
        assertEquals(1, vm.estado.value.operaciones.size)
    }
}
