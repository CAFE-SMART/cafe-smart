package com.cafesmart.app.ui.components

import com.cafesmart.app.data.finanzas.FinanzasRepository
import com.cafesmart.app.data.finanzas.MovimientoFinanciero
import com.cafesmart.app.data.finanzas.PeriodoFinanciero
import com.cafesmart.app.data.finanzas.ResumenFinanciero
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.viewmodel.MAX_CARACTERES_BUSQUEDA
import com.cafesmart.app.viewmodel.finance.HistorialFinancieroViewModel
import com.cafesmart.app.viewmodel.limitarBusqueda
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test

/** Límite común de 100 caracteres de las barras de búsqueda. */
@OptIn(ExperimentalCoroutinesApi::class)
class LimiteBusquedaTest {

    @Before fun antes() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun despues() { Dispatchers.resetMain() }

    private val max = MAX_CARACTERES_BUSQUEDA

    @Test fun elLimiteEsCien() = assertEquals(100, MAX_CARACTERES_BUSQUEDA)

    @Test fun vacioUnoNoventaYNueveYCienPasanIgual() {
        listOf("", "a", "a".repeat(99), "a".repeat(100)).forEach { assertEquals(it, limitarBusqueda(it)) }
    }

    @Test fun cientoUnoYMilQuedanEnCien() {
        assertEquals(100, limitarBusqueda("a".repeat(101)).length)
        assertEquals("b".repeat(100), limitarBusqueda("b".repeat(1_000)))
    }

    @Test fun enElLimiteNoEntraOtraLetraNiCorreLasDemas() {
        val lleno = "x".repeat(max)
        // Una letra más al final o en medio: queda como estaba.
        assertSame(lleno, textoDentroDelLimite(lleno, lleno + "y", max))
        assertSame(lleno, textoDentroDelLimite(lleno, "y$lleno", max))
    }

    @Test fun pegarTextoLargoDejaSuComienzo() {
        val pegado = "José María " + "a".repeat(1_000)
        assertEquals(pegado.take(max), textoDentroDelLimite("", pegado, max))
    }

    @Test fun borrarYReemplazarSeleccionFuncionanEnElLimite() {
        val lleno = "x".repeat(max)
        assertEquals(lleno.dropLast(1), textoDentroDelLimite(lleno, lleno.dropLast(1), max))
        // Seleccionar 5 letras y escribir una encima: el texto queda más corto y entra.
        val reemplazado = lleno.take(95) + "z"
        assertEquals(reemplazado, textoDentroDelLimite(lleno, reemplazado, max))
    }

    @Test fun elHistorialGuardaLaBusquedaLimitadaYNoRepiteElMismoTexto() {
        val repo = object : FinanzasRepository {
            override suspend fun resumen(periodo: PeriodoFinanciero) = ResumenFinanciero(0, 0, 0, 0, 0.0)
            override suspend fun movimientos(): List<MovimientoFinanciero> = emptyList()
        }
        val vm = HistorialFinancieroViewModel(repo) { Fecha(30, 11, 2026) }
        vm.buscar("a".repeat(1_000))
        val primero = vm.estado.value
        assertEquals(100, primero.busqueda.length)
        // Mantener la tecla: el texto ya llegó al límite y el estado no cambia.
        vm.buscar("a".repeat(1_001))
        assertSame(primero, vm.estado.value)
    }
}
