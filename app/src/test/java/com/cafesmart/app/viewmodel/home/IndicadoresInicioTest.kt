package com.cafesmart.app.viewmodel.home

import com.cafesmart.app.data.finanzas.TipoMovimiento
import com.cafesmart.app.data.inventario.RoomInventoryRepository
import com.cafesmart.app.data.local.CompraEntity
import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.VentaInicioFila
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Productor
import com.cafesmart.app.data.purchase.BaseFalsa
import com.cafesmart.app.data.purchase.CafeValidado
import com.cafesmart.app.data.purchase.ResultadoProductor
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import com.cafesmart.app.viewmodel.purchase.fechaDeOperacionAMilis
import com.cafesmart.app.viewmodel.purchase.milisAFecha
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class IndicadoresInicioTest {
    @Before fun antes() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun despues() { Dispatchers.resetMain() }

    private val hoy = Fecha(27, 11, 2026)
    private val ayer = Fecha(26, 11, 2026)
    private val base = BaseFalsa()
    private val repo = base.repositorio()
    private val inventario = RoomInventoryRepository(base.lotes, base.sublotes)

    @Test fun soloCuentaLasComprasDeHoyYNoRepiteUnaCompra() = runBlocking {
        val ana = (repo.guardarProductor(Productor(nombre = "Ana Ruiz", documento = "1234567")) as
            ResultadoProductor.Guardado).productor
        repo.registrarCompra(ana.id, ayer, listOf(CafeValidado("Verde", Calidad.BUENA, 500.0, 10_000.0)))
        repo.registrarCompra(ana.id, hoy, listOf(
            CafeValidado("Verde", Calidad.BUENA, 100.0, 10_000.0),
            CafeValidado("Seco", Calidad.BUENA, 20.5, 10_000.0),
        ))
        repo.registrarCompra(null, hoy, listOf(CafeValidado("Verde", Calidad.BUENA, 10.0, 12_000.0)))
        val compras = base.compras.listar()
        val lotes = inventario.observarLotes().first()

        assertEquals(ComprasDelDia(2, 130.5, 1), resumirDia(lotes, compras + compras.last(), hoy))
        assertEquals(ComprasDelDia(1, 500.0, 1), resumirDia(lotes, compras, ayer))
        val registradas = comprasRegistradas(compras + compras.last(), lotes, mapOf(ana.id to ana.nombre))
        assertEquals(listOf("Sin registrar", "Ana Ruiz", "Ana Ruiz"), registradas.map { it.productor })
        assertEquals(listOf("Café verde · 10 kg", "2 cafés · 120,5 kg", "Café verde · 500 kg"), registradas.map { it.detalle })
    }

    @Test fun mezclaSoloOperacionesDeHoyPorHoraYActualizaGastosAlEmitirRoom() {
        val fecha = fechaAMilis(hoy)
        val fechaAnterior = fechaAMilis(ayer)
        val compras = MutableStateFlow(listOf(CompraEntity(1, null, fecha + 300L, 8_000L)))
        val ventas = MutableStateFlow(listOf(
            VentaInicioFila(1, fecha + 200L, "María", 7_500L, 3.5, "SECO"),
            VentaInicioFila(1, fecha + 200L, "María", 7_500L, 2.0, "VERDE"),
            VentaInicioFila(2, fechaAnterior + 900L, null, 9_000L, 8.0, "SECO"),
        ))
        fun gasto(id: Long, momento: Long, monto: Long, concepto: String = "") = GastoEntity(
            id = id, concepto = concepto, tipo = "TRANSPORTE", monto = monto, fecha = momento,
            estadoPago = "PAGADO", aplicaA = "GENERAL",
        )
        val gastos = MutableStateFlow(listOf(gasto(1, fechaAnterior, 89_000L), gasto(2, fecha + 100, 2_000L)))
        val vm = HomeViewModel(inventario, compras, null, null, hoy = { hoy }, ventas = ventas, gastos = gastos)

        assertEquals(5.5, vm.uiState.value.kgVendidos, 0.0)
        assertEquals(2_000L, vm.uiState.value.gastosDeHoy)
        assertEquals(listOf(TipoMovimiento.COMPRA, TipoMovimiento.VENTA, TipoMovimiento.GASTO),
            vm.uiState.value.movimientos.map { it.tipo })
        assertEquals("2 sublotes · 5,5 kg", vm.uiState.value.movimientos[1].detalle)
        assertEquals(7_500L, vm.uiState.value.movimientos[1].montoPesos)
        assertEquals("Gasto general", vm.uiState.value.movimientos.last().detalle)

        gastos.value += gasto(3, fecha + 400, 25_000L, "Flete de bodega")
        assertEquals(27_000L, vm.uiState.value.gastosDeHoy)
        val movimientos = vm.uiState.value.movimientos
        assertEquals(4, movimientos.size)
        assertEquals(listOf("Flete de bodega", "0 kg"), movimientos.take(MOVIMIENTOS_EN_INICIO).map { it.detalle })
        assertEquals("Transporte", movimientos.first().titulo)
    }

    @Test fun cambioDeDiaConservaLaCompraHistoricaPeroVaciaLosMovimientos() {
        var dia = hoy
        val compras = MutableStateFlow(listOf(CompraEntity(1, null, fechaAMilis(hoy), 12_000L)))
        val vm = HomeViewModel(inventario, compras, null, null, hoy = { dia })

        assertEquals(1, vm.uiState.value.movimientos.size)
        dia = Fecha(28, 11, 2026)
        vm.revisarDia()

        assertTrue(vm.uiState.value.movimientos.isEmpty())
        assertTrue(vm.uiState.value.tieneCompras)
    }

    @Test fun editarElProductorOSuCompraActualizaInicioSinBotonManual() = runBlocking {
        val ana = (repo.guardarProductor(Productor(nombre = "Ana Ruiz", documento = "1234567")) as
            ResultadoProductor.Guardado).productor
        val vm = HomeViewModel(
            inventario, base.compras.observarTodas(), null, null, hoy = { hoy },
            nombresProductores = base.productores.observarTodos().map { lista -> lista.associate { it.id to it.nombre } },
        )
        repo.registrarCompra(ana.id, hoy, listOf(CafeValidado("Seco", Calidad.BUENA, 60.0, 12_000.0)))
        assertEquals("Ana Ruiz", vm.uiState.value.movimientos.single().titulo)
        repo.actualizarProductor(ana.copy(nombre = "Ana María"))
        assertEquals("Ana María", vm.uiState.value.movimientos.single().titulo)
        assertEquals(60.0, vm.uiState.value.delDia.kgComprados, 0.0)
    }

    @Test fun laHoraDeRegistroNoMueveLaFechaSeleccionadaAunqueEnUtcYaSeaElDiaSiguiente() {
        val reloj = Calendar.getInstance(TimeZone.getTimeZone("America/Bogota")).apply {
            clear()
            set(2026, Calendar.NOVEMBER, 27, 23, 59, 59)
        }
        val registrado = fechaDeOperacionAMilis(ayer, reloj)
        assertEquals(ayer, milisAFecha(registrado))
        assertEquals(fechaAMilis(ayer) + 86_399_000, registrado)
    }
}
