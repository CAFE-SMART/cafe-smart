package com.cafesmart.app.viewmodel.inventory

import com.cafesmart.app.data.inventario.AjusteSubloteRepository
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.inventario.SolicitudAjuste
import com.cafesmart.app.data.model.AjusteSublote
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Lote
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.data.model.Sublote
import com.cafesmart.app.data.model.TipoAjuste
import com.cafesmart.app.data.model.TipoCafe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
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

// "Ajustar sublote" (tarjeta #87): merma en kg, % y pesos; tipo de ajuste y lo que se guarda.
// Sublote: 100 kg a $ 10.000 sin merma previa. Valores esperados calculados a mano.
@OptIn(ExperimentalCoroutinesApi::class)
class AjusteSubloteViewModelTest {
    @Before fun antes() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun despues() { Dispatchers.resetMain() }

    private val sublote = Sublote(id = 1, loteId = 1, compraId = 1, pesoInicialKg = 100.0, pesoDisponibleKg = 100.0, costoKg = 10_000, fechaIngreso = Fecha(1, 12, 2026))
    private val lotes = MutableStateFlow(listOf(LoteConSublotes(Lote(1, TipoCafe.VERDE, Calidad.BUENA), listOf(sublote))))
    private val inventario = object : InventoryRepository { override fun observarLotes() = lotes }
    private val guardadas = mutableListOf<SolicitudAjuste>()
    private val ajustes = object : AjusteSubloteRepository {
        override suspend fun registrar(solicitud: SolicitudAjuste) { guardadas += solicitud }
        override fun observarAjustes(subloteId: Long): Flow<List<AjusteSublote>> = emptyFlow()
    }

    @Test fun perdidaFisica_muestraKgPorcentajeYValor_yGuardaMerma() {
        val vm = AjusteSubloteViewModel(inventario, ajustes, "1")
        vm.cambiarPeso("90")
        val e = vm.uiState.value
        assertEquals("Merma de este ajuste", e.mermaTitulo)
        assertEquals("10 kg", e.mermaKg)
        assertEquals("10,0 %", e.mermaPorcentaje)
        assertEquals("$ 100.000", e.mermaValor)
        assertEquals("Su costo se reparte entre los 90 kg que quedan.", e.mermaNota)
        vm.guardar()
        assertEquals(TipoAjuste.MERMA, guardadas.single().tipo)
    }

    @Test fun correccion_preguntaPorElPago_yGuardaElTipoElegido() {
        val vm = AjusteSubloteViewModel(inventario, ajustes, "1")
        vm.cambiarPeso("90")
        vm.elegirCorreccion(true)
        assertTrue(vm.uiState.value.esCorreccion)
        assertEquals("Kg corregidos", vm.uiState.value.mermaTitulo)
        vm.elegirPagoCorregido(true)
        assertEquals("No es merma. Como no se pagaron, su costo sale del inventario.", vm.uiState.value.mermaNota)
        vm.guardar()
        assertEquals(TipoAjuste.CORRECCION_CON_PAGO, guardadas.single().tipo)
    }

    @Test fun volverAPerdida_quitaElPagoCorregido() {
        val vm = AjusteSubloteViewModel(inventario, ajustes, "1")
        vm.elegirCorreccion(true)
        vm.elegirPagoCorregido(true)
        vm.elegirCorreccion(false)
        assertFalse(vm.uiState.value.pagoCorregido)
        // El pago solo se marca en una corrección.
        vm.elegirPagoCorregido(true)
        assertFalse(vm.uiState.value.pagoCorregido)
    }

    @Test fun conMermaPrevia_elValorUsaElCostoEfectivo() {
        // 100 kg de compra ya están en 90 kg; bajar a 81 pierde 9 kg × (1.000.000 / 90) = $ 100.000.
        lotes.value = listOf(LoteConSublotes(Lote(1, TipoCafe.VERDE, Calidad.BUENA), listOf(sublote.copy(pesoDisponibleKg = 90.0, kgCostoPendiente = 100.0))))
        val vm = AjusteSubloteViewModel(inventario, ajustes, "1")
        vm.cambiarPeso("81")
        assertEquals("$ 100.000", vm.uiState.value.mermaValor)
    }

    @Test fun conMermaPrevia_elPagoCorregidoValeLoQueNoSePago() {
        // Los 9 kg corregidos nunca se pagaron: salen 9 kg × $ 10.000, no el costo con la merma repartida.
        lotes.value = listOf(LoteConSublotes(Lote(1, TipoCafe.VERDE, Calidad.BUENA), listOf(sublote.copy(pesoDisponibleKg = 90.0, kgCostoPendiente = 100.0))))
        val vm = AjusteSubloteViewModel(inventario, ajustes, "1")
        vm.cambiarPeso("81")
        vm.elegirCorreccion(true)
        assertEquals("$ 100.000", vm.uiState.value.mermaValor)
        vm.elegirPagoCorregido(true)
        assertEquals("$ 90.000", vm.uiState.value.mermaValor)
    }

    @Test fun sinPesoValido_noHayValorNiNota() {
        val vm = AjusteSubloteViewModel(inventario, ajustes, "1")
        vm.cambiarPeso("120")
        assertNull(vm.uiState.value.mermaValor)
        assertNull(vm.uiState.value.mermaNota)
    }
}
