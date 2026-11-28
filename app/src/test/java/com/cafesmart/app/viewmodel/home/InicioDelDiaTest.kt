package com.cafesmart.app.viewmodel.home

import com.cafesmart.app.data.finanzas.VentaRegistrada
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.inventario.RoomInventoryRepository
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.data.purchase.BaseFalsa
import com.cafesmart.app.data.purchase.CafeValidado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

// Inicio (tarea de Amelia, orden 11): los cuatro indicadores del día (compras, ventas, kg comprados y kg vendidos),
// el botón Actualizar, el cambio de día y el error, con la base falsa en memoria. Casos HOME-0x del plan de pruebas.
class InicioDelDiaTest {
    @Before fun antes() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun despues() { Dispatchers.resetMain() }

    private val hoy = Fecha(28, 11, 2026)
    private val ayer = Fecha(27, 11, 2026)
    private val base = BaseFalsa()
    private val repo = base.repositorio()
    private val inventario = RoomInventoryRepository(base.lotes, base.sublotes)

    private fun comprar(fecha: Fecha, vararg kg: Double) =
        runBlocking { repo.registrarCompra(null, fecha, kg.map { CafeValidado("Verde", Calidad.BUENA, it, 10_000.0) }) }

    private fun venta(id: Long, fecha: Fecha, kg: Double) = VentaRegistrada(fecha, kg, 20_000.0, 10_000.0, 0.0, ventaId = id)

    @Test fun home03_04_unaCompraConVariasEntradasCuentaUnaVezYSumaSusKg() {
        comprar(hoy, 100.0, 20.5, 9.5)
        comprar(ayer, 500.0)                         // HOME-02: la de ayer no cuenta hoy
        val i = indicadoresDelDia(runBlocking { inventario.observarLotes().first() },
            runBlocking { base.compras.listar() }, emptyList(), hoy)
        assertEquals(1, i.compras.compras)
        assertEquals(130.0, i.compras.kgComprados, 0.0005)
    }

    @Test fun home05_06_07_unaVentaDeVariosSublotesCuentaUnaVezYSumaLosKgVendidos() {
        val ventas = listOf(
            venta(7, hoy, 30.0), venta(7, hoy, 12.5),   // la misma venta, dos sublotes (venta parcial de cada uno)
            venta(8, hoy, 50.0),                        // HOME-08: otra venta (total de su sublote)
            venta(5, ayer, 999.0),                      // HOME-06: de ayer, no cuenta
        )
        val v = indicadoresDelDia(emptyList(), emptyList(), ventas, hoy).ventas!!
        assertEquals(2, v.ventas)
        assertEquals(92.5, v.kgVendidos, 0.0005)
    }

    private fun inicio(hoy: () -> Fecha, ventas: suspend () -> List<VentaRegistrada>, inv: InventoryRepository = inventario) =
        HomeViewModel(inv, base.compras.observarTodas(), null, null, hoy = hoy, ventas = ventas)

    @Test fun home10_actualizarVuelveALeerLasVentasYTerminaSinQuedarseActualizando() {
        var lecturas = 0
        var ventas = listOf(venta(1, hoy, 10.0))
        val vm = inicio({ hoy }, { lecturas++; ventas })
        val antes = lecturas
        ventas = ventas + venta(2, hoy, 5.0)
        vm.actualizar()
        assertEquals(true, lecturas > antes)
        assertEquals(2, vm.uiState.value.indicadores.ventas!!.ventas)
        assertEquals(15.0, vm.uiState.value.indicadores.ventas!!.kgVendidos, 0.0005)
        assertFalse(vm.uiState.value.actualizando)
    }

    @Test fun home17_alCambiarDeDiaLosIndicadoresSonDelNuevoDia() {
        var fecha = hoy
        comprar(hoy, 40.0)
        val vm = inicio({ fecha }, { listOf(venta(1, hoy, 10.0)) })
        assertEquals(1, vm.uiState.value.indicadores.compras.compras)
        fecha = Fecha(29, 11, 2026)                // pasó la medianoche
        vm.revisarDia()
        assertEquals(0, vm.uiState.value.indicadores.compras.compras)
        assertEquals(0, vm.uiState.value.indicadores.ventas!!.ventas)
        assertEquals(Fecha(29, 11, 2026), vm.uiState.value.hoy)
    }

    @Test fun home19_unErrorDeConsultaMuestraErrorYReintentarVuelveALeer() {
        var falla = true
        val inv = object : InventoryRepository {
            override fun observarLotes(): Flow<List<LoteConSublotes>> = flow {
                if (falla) throw IllegalStateException("base no disponible")
                emit(emptyList())
            }
        }
        val vm = inicio({ hoy }, { emptyList() }, inv)
        assertNotNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.actualizando)
        falla = false
        vm.reintentar()
        assertNull(vm.uiState.value.error)
    }
}
