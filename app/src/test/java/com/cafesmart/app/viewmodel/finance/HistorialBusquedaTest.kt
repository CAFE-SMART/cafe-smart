package com.cafesmart.app.viewmodel.finance

import androidx.lifecycle.SavedStateHandle
import com.cafesmart.app.data.finanzas.CompraRegistrada
import com.cafesmart.app.data.finanzas.FiltroMovimiento
import com.cafesmart.app.data.finanzas.FinanzasRepository
import com.cafesmart.app.data.finanzas.GastoRegistrado
import com.cafesmart.app.data.finanzas.MovimientoFinanciero
import com.cafesmart.app.data.finanzas.PeriodoFinanciero
import com.cafesmart.app.data.finanzas.ResumenFinanciero
import com.cafesmart.app.data.finanzas.VentaRegistrada
import com.cafesmart.app.data.finanzas.armarMovimientos
import com.cafesmart.app.data.finanzas.buscarMovimientos
import com.cafesmart.app.data.finanzas.restarDias
import com.cafesmart.app.data.finanzas.textoBuscable
import com.cafesmart.app.data.model.Fecha
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** «Buscar movimiento» del Historial financiero: solo cambia lo que se ve, nunca los movimientos cargados. */
@OptIn(ExperimentalCoroutinesApi::class)
class HistorialBusquedaTest {

    private val hoy = Fecha(30, 11, 2026)
    private val ayer = restarDias(hoy, 1)

    @Before fun antes() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun despues() { Dispatchers.resetMain() }

    private val movimientos = armarMovimientos(
        ventas = listOf(
            VentaRegistrada(hoy, 30.0, 20_000.0, 10_000.0, 0.0, cliente = "Trilladora Andina", detalle = "Café seco · 30 kg", instante = 3),
        ),
        compras = listOf(
            CompraRegistrada(hoy, 280_000, productor = "José Martínez", detalle = "Café verde · 20 kg", instante = 2),
            CompraRegistrada(ayer, 1_400_000, productor = "Sin registrar", detalle = "Café pasilla · 100 kg", instante = 1),
        ),
        gastos = listOf(
            GastoRegistrado(hoy, 15_000, concepto = "Gas del secado", detalle = "Secado"),
            GastoRegistrado(ayer, 50_000, concepto = "Flete a la trilladora", detalle = "Gasto general"),
        ),
    )
    private val textos = movimientos.map(::textoBuscable)

    private fun titulos(busqueda: String) = buscarMovimientos(movimientos, textos, busqueda).map { it.titulo }

    @Test fun porProductorClienteYConcepto() {
        assertEquals(listOf("Compra · José Martínez"), titulos("José Martínez"))
        assertEquals(listOf("Venta · Trilladora Andina"), titulos("Andina"))
        assertEquals(listOf("Gasto · Gas del secado"), titulos("gas del"))
    }

    @Test fun parcialSinMayusculasNiTildes() {
        assertEquals(listOf("Compra · José Martínez"), titulos("jose martinez"))
        assertEquals(listOf("Compra · José Martínez"), titulos("MARTÍN"))
        // "trilladora" está en una venta y en un gasto: salen los dos, en el orden del historial.
        assertEquals(listOf("Venta · Trilladora Andina", "Gasto · Flete a la trilladora"), titulos("trillador"))
    }

    @Test fun porTipoDeMovimientoYTipoDeCafe() {
        assertEquals(listOf("Gasto · Gas del secado", "Gasto · Flete a la trilladora"), titulos("gasto"))
        assertEquals(listOf("Compra · Sin registrar"), titulos("pasilla"))
        assertEquals(listOf("Venta · Trilladora Andina"), titulos("cafe seco"))
    }

    @Test fun porFechaYMonto() {
        assertEquals(listOf("Compra · Sin registrar", "Gasto · Flete a la trilladora"), titulos("29/11/2026"))
        assertEquals(listOf("Compra · Sin registrar", "Gasto · Flete a la trilladora"), titulos("29 de noviembre"))
        assertEquals(listOf("Compra · José Martínez"), titulos("280.000"))
        assertEquals(listOf("Compra · José Martínez"), titulos("$ 280.000"))
        assertEquals(listOf("Compra · José Martínez"), titulos("280000"))
        assertEquals(listOf("Compra · Sin registrar"), titulos("$1.400.000"))
    }

    @Test fun vaciaOConEspaciosDevuelveTodoSinRepetir() {
        assertEquals(movimientos, buscarMovimientos(movimientos, textos, ""))
        assertEquals(movimientos, buscarMovimientos(movimientos, textos, "   "))
        val conCafe = buscarMovimientos(movimientos, textos, "café")
        assertEquals(3, conCafe.size)
        assertEquals(conCafe.size, conCafe.toSet().size)
    }

    @Test fun sinIndiceCalculaElTextoAlVuelo() {
        assertEquals(listOf("Compra · José Martínez"), buscarMovimientos(movimientos, emptyList(), "jose").map { it.titulo })
    }

    // ── ViewModel ─────────────────────────────────────

    private class RepoFalso(private val lista: List<MovimientoFinanciero>) : FinanzasRepository {
        var consultas = 0
        override suspend fun resumen(periodo: PeriodoFinanciero) = ResumenFinanciero(0, 0, 0, 0, 0.0)
        override suspend fun movimientos(): List<MovimientoFinanciero> { consultas++; return lista }
    }

    @Test fun seCombinaConElFiltroYAlLimpiarVuelveElFiltro() {
        val repo = RepoFalso(movimientos)
        val vm = HistorialFinancieroViewModel(repo) { hoy }
        vm.cambiarFiltro(FiltroMovimiento.COMPRAS)
        vm.buscar("jose")
        assertEquals(listOf("Compra · José Martínez"), vm.estado.value.filtrados.map { it.titulo })
        vm.cambiarFiltro(FiltroMovimiento.VENTAS)
        assertTrue(vm.estado.value.sinCoincidencias)
        vm.cambiarFiltro(FiltroMovimiento.GASTOS)
        vm.buscar("flete")
        assertEquals(listOf("Gasto · Flete a la trilladora"), vm.estado.value.filtrados.map { it.titulo })
        vm.buscar("")
        assertEquals(2, vm.estado.value.filtrados.size)
        assertFalse(vm.estado.value.sinCoincidencias)
        // Escribir no vuelve a consultar Room ni cambia los movimientos cargados.
        assertEquals(1, repo.consultas)
        assertEquals(movimientos, vm.estado.value.movimientos)
    }

    @Test fun sinCoincidenciasNoEsHistorialVacio() {
        val conDatos = HistorialFinancieroViewModel(RepoFalso(movimientos)) { hoy }
        conDatos.buscar("xyz")
        assertTrue(conDatos.estado.value.sinCoincidencias)

        val vacio = HistorialFinancieroViewModel(RepoFalso(emptyList())) { hoy }
        vacio.buscar("xyz")
        assertFalse(vacio.estado.value.sinCoincidencias)
        assertTrue(vacio.estado.value.filtrados.isEmpty())
    }

    @Test fun conservaGruposPorDiaYOrden() {
        val vm = HistorialFinancieroViewModel(RepoFalso(movimientos)) { hoy }
        vm.buscar("trilladora")
        val grupos = vm.estado.value.grupos
        assertEquals(listOf("Hoy · 30 de noviembre de 2026", "Ayer · 29 de noviembre de 2026"), grupos.map { it.etiqueta })
    }

    @Test fun buscarVuelveALaPrimeraPagina() {
        val vm = HistorialFinancieroViewModel(RepoFalso(movimientos)) { hoy }
        vm.verMas()
        vm.buscar("a")
        assertEquals(MOVIMIENTOS_POR_PAGINA, vm.estado.value.limite)
    }

    @Test fun recuperaBusquedaYFiltroAlRecrearse() {
        val guardado = SavedStateHandle()
        val primero = HistorialFinancieroViewModel(RepoFalso(movimientos), guardado) { hoy }
        primero.cambiarFiltro(FiltroMovimiento.GASTOS)
        primero.buscar("gas del")
        val segundo = HistorialFinancieroViewModel(RepoFalso(movimientos), guardado) { hoy }
        assertEquals(FiltroMovimiento.GASTOS, segundo.estado.value.filtro)
        assertEquals("gas del", segundo.estado.value.busqueda)
        assertEquals(listOf("Gasto · Gas del secado"), segundo.estado.value.filtrados.map { it.titulo })
    }

    @Test fun otraCuentaEmpiezaSinBusqueda() {
        // Cada destino (y cada cuenta) crea su propio ViewModel con su propio estado guardado.
        val nuevo = HistorialFinancieroViewModel(RepoFalso(movimientos), SavedStateHandle()) { hoy }
        assertEquals("", nuevo.estado.value.busqueda)
        assertEquals(FiltroMovimiento.TODOS, nuevo.estado.value.filtro)
    }
}
