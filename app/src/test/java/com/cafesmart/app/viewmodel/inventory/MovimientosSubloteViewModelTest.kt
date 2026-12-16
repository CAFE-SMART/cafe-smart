package com.cafesmart.app.viewmodel.inventory

import com.cafesmart.app.data.inventario.MovimientosSubloteRepository
import com.cafesmart.app.data.inventario.TrazabilidadSublote
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Lote
import com.cafesmart.app.data.model.MovimientoSublote
import com.cafesmart.app.data.model.Sublote
import com.cafesmart.app.data.model.SubloteConLote
import com.cafesmart.app.data.model.TipoAjuste
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.TipoMovimientoSublote
import com.cafesmart.app.drying.MainDispatcherRule
import com.cafesmart.app.viewmodel.purchase.formatoDinero
import com.cafesmart.app.viewmodel.purchase.formatoKg
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// MovimientosSubloteViewModel con un repositorio falso (id inválido, sublote inexistente, actualización en vivo) y
// los textos de cada tipo de fila que no cubría MovimientosSubloteUiTest: secado de origen, envío a secado en curso,
// venta y compra sin tercero ni precio, ajustes por corrección y gastos sin nota.
class MovimientosSubloteViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val hoy = Fecha(10, 12, 2026)
    private fun mov(tipo: TipoMovimientoSublote, kg: Double = 12.5, dia: Int = 10, esOrigen: Boolean = false, enCurso: Boolean = false,
                    tercero: String? = null, precioKg: Long? = null, montoPesos: Long? = null, nota: String? = null, tipoAjuste: TipoAjuste? = null) =
        MovimientoSublote(tipo, Fecha(dia, 12, 2026), fechaAMilis(Fecha(dia, 12, 2026)), kg, tercero, precioKg, montoPesos, nota, esOrigen, enCurso, tipoAjuste)

    private fun trazabilidad(movimientos: List<MovimientoSublote>, disponible: Double = 80.0) = TrazabilidadSublote(
        SubloteConLote(
            Sublote(id = 9, loteId = 2, compraId = 4, pesoInicialKg = 100.0, pesoDisponibleKg = disponible, costoKg = 11_000, fechaIngreso = Fecha(1, 12, 2026)),
            Lote(2, TipoCafe.VERDE, Calidad.BUENA),
        ),
        movimientos,
    )

    private class RepositorioFalso : MovimientosSubloteRepository {
        val datos = MutableStateFlow<TrazabilidadSublote?>(null)
        val pedidos = mutableListOf<Long>()
        override fun observar(subloteId: Long): Flow<TrazabilidadSublote?> { pedidos += subloteId; return datos }
    }

    // ── ViewModel ─────────────────────────────────────────

    @Test fun unIdQueNoEsNumeroMarcaNoEncontradoSinConsultar() {
        val repo = RepositorioFalso()
        val vm = MovimientosSubloteViewModel(repo, "abc") { hoy }
        assertTrue(vm.uiState.value.noEncontrado)
        assertFalse(vm.uiState.value.cargando)
        assertTrue(repo.pedidos.isEmpty())
    }

    @Test fun unSubloteQueNoExisteMarcaNoEncontrado() {
        val repo = RepositorioFalso()
        val vm = MovimientosSubloteViewModel(repo, "9") { hoy }
        assertEquals(listOf(9L), repo.pedidos)
        assertTrue(vm.uiState.value.noEncontrado)
    }

    @Test fun seActualizaSoloCuandoLlegaUnMovimientoNuevo() {
        val repo = RepositorioFalso()
        val origen = mov(TipoMovimientoSublote.COMPRA, kg = 100.0, dia = 1, esOrigen = true, tercero = "Productor Demo", precioKg = 11_000)
        repo.datos.value = trazabilidad(listOf(origen), disponible = 100.0)
        val vm = MovimientosSubloteViewModel(repo, "9") { hoy }

        assertEquals("Sublote #9", vm.uiState.value.codigo)
        assertTrue(vm.uiState.value.sinMovimientos)
        assertFalse(vm.uiState.value.cargando)

        repo.datos.value = trazabilidad(listOf(mov(TipoMovimientoSublote.VENTA, kg = 20.0, tercero = "Cliente Demo", precioKg = 15_000), origen))
        val ui = vm.uiState.value
        assertFalse(ui.sinMovimientos)
        assertEquals("Hoy · 10 de diciembre de 2026", ui.grupos.first().etiqueta)
        assertEquals("Venta · Cliente Demo", ui.grupos.first().filas.single().titulo)
        assertEquals("20 kg", ui.resumen!!.salio)
        assertTrue(ui.resumen!!.cuadra)
    }

    // ── Textos de cada fila ───────────────────────────────

    @Test fun elCafeQueNacioDeUnSecadoEntraComoSecado() {
        val f = filaMovimiento(mov(TipoMovimientoSublote.SECADO, kg = 40.0, esOrigen = true))
        assertEquals("Secado · Café seco", f.titulo)
        assertEquals("Nació de un secado: entraron ${formatoKg(40.0)}", f.subtitulo)
        assertEquals("+ ${formatoKg(40.0)}", f.valor)
        assertTrue(f.entra)
    }

    @Test fun unEnvioASecadoDiceSiSigueEnCurso() {
        val enCurso = filaMovimiento(mov(TipoMovimientoSublote.SECADO, kg = 30.0, enCurso = true))
        val terminado = filaMovimiento(mov(TipoMovimientoSublote.SECADO, kg = 30.0))
        assertEquals("Secado", enCurso.titulo)
        assertEquals("Se enviaron ${formatoKg(30.0)} a secar · en curso", enCurso.subtitulo)
        assertEquals("Se enviaron ${formatoKg(30.0)} a secar", terminado.subtitulo)
        assertEquals("− ${formatoKg(30.0)}", terminado.valor)
        assertFalse(terminado.entra)
    }

    @Test fun compraYVentaSinTerceroNiPrecioDicenSinRegistrar() {
        val compra = filaMovimiento(mov(TipoMovimientoSublote.COMPRA, kg = 50.0, esOrigen = true))
        val venta = filaMovimiento(mov(TipoMovimientoSublote.VENTA, kg = 5.0))
        assertEquals("Compra · Sin registrar", compra.titulo)
        assertEquals("Entraron ${formatoKg(50.0)}", compra.subtitulo)
        assertEquals("Venta · Sin registrar", venta.titulo)
        assertEquals("Salieron ${formatoKg(5.0)}", venta.subtitulo)
    }

    @Test fun losAjustesDistinguenMermaDeCorreccion() {
        val sinTipo = filaMovimiento(mov(TipoMovimientoSublote.AJUSTE_PESO, kg = 2.0))
        val correccion = filaMovimiento(mov(TipoMovimientoSublote.AJUSTE_PESO, kg = 2.0, tipoAjuste = TipoAjuste.CORRECCION, nota = "mal pesado"))
        val conPago = filaMovimiento(mov(TipoMovimientoSublote.AJUSTE_PESO, kg = 1.0, tipoAjuste = TipoAjuste.CORRECCION_CON_PAGO))
        assertEquals("Ajuste de peso · ${TipoAjuste.MERMA.etiqueta}", sinTipo.titulo)
        assertEquals("Se perdieron ${formatoKg(2.0)}", sinTipo.subtitulo)
        assertEquals("Ajuste de peso · ${TipoAjuste.CORRECCION.etiqueta}", correccion.titulo)
        assertEquals("Se corrigieron ${formatoKg(2.0)} · mal pesado", correccion.subtitulo)
        assertEquals("Ajuste de peso · ${TipoAjuste.CORRECCION_CON_PAGO.etiqueta}", conPago.titulo)
    }

    @Test fun unGastoMuestraSuMontoYSinMontoQuedaEnCero() {
        val conNota = filaMovimiento(mov(TipoMovimientoSublote.GASTO, montoPesos = 45_000, nota = "Flete"))
        val sinNada = filaMovimiento(mov(TipoMovimientoSublote.GASTO))
        assertEquals("Gasto · Flete", conNota.titulo)
        assertEquals("Se suma al costo del sublote", conNota.subtitulo)
        assertEquals(formatoDinero(45_000.0), conNota.valor)
        assertEquals("Gasto", sinNada.titulo)
        assertEquals(formatoDinero(0.0), sinNada.valor)
    }

    @Test fun unSubloteIngresadoSinCompraDiceIngresado() {
        val t = trazabilidad(listOf(mov(TipoMovimientoSublote.SECADO, kg = 100.0, dia = 1, esOrigen = true)), disponible = 100.0)
        val seco = t.copy(sublote = t.sublote.copy(sublote = t.sublote.sublote.copy(compraId = null, secadoId = 3)))
        assertEquals("Café verde · Ingresado el 1 de diciembre de 2026", armarUiMovimientos(seco, hoy).tipoYFecha)
    }
}
