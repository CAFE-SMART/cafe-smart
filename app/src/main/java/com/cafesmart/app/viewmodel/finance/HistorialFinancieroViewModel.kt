package com.cafesmart.app.viewmodel.finance

import com.cafesmart.app.viewmodel.limitarBusqueda
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cafesmart.app.data.finanzas.FiltroMovimiento
import com.cafesmart.app.data.finanzas.FinanzasRepository
import com.cafesmart.app.data.finanzas.GrupoDia
import com.cafesmart.app.data.finanzas.MovimientoFinanciero
import com.cafesmart.app.data.finanzas.agruparPorDia
import com.cafesmart.app.data.finanzas.buscarMovimientos
import com.cafesmart.app.data.finanzas.filtrarMovimientos
import com.cafesmart.app.data.finanzas.textoBuscable
import com.cafesmart.app.data.model.Fecha
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

// Pantalla "Finanzas · Historial financiero": compras, ventas y gastos juntos, con filtro por tipo y búsqueda.
// Se muestran de a 20; "Ver más movimientos" agrega otros 20. La búsqueda solo cambia lo que se ve: no toca Room
// ni los cálculos del Resumen.

const val ERROR_HISTORIAL = "No se pudo cargar el historial. Inténtalo de nuevo."
const val MOVIMIENTOS_POR_PAGINA = 20

/**
 * @property movimientos todos los movimientos, del más reciente al más antiguo.
 * @property limite cuántos se muestran hoy; crece de a [MOVIMIENTOS_POR_PAGINA] con "Ver más movimientos".
 * @property hoy día actual, para titular los grupos con "Hoy" y "Ayer".
 * @property busqueda lo escrito en «Buscar movimiento».
 * @property textos texto buscable de cada movimiento (mismo orden), calculado una vez al cargar y no con cada letra.
 */
data class HistorialUiState(
    val hoy: Fecha,
    val filtro: FiltroMovimiento = FiltroMovimiento.TODOS,
    val movimientos: List<MovimientoFinanciero> = emptyList(),
    val limite: Int = MOVIMIENTOS_POR_PAGINA,
    val cargando: Boolean = true,
    val error: String? = null,
    val busqueda: String = "",
    val textos: List<String> = emptyList(),
) {
    /** Los del tipo elegido, sin búsqueda: si está vacío, no hay movimientos de ese tipo. */
    val delFiltro: List<MovimientoFinanciero> by lazy { filtrarMovimientos(movimientos, filtro) }

    /** Los del tipo elegido que coinciden con la búsqueda, en el mismo orden (más reciente primero). */
    val filtrados: List<MovimientoFinanciero> by lazy {
        filtrarMovimientos(buscarMovimientos(movimientos, textos, busqueda), filtro)
    }

    /** Hay movimientos del tipo elegido, pero ninguno coincide con lo buscado. */
    val sinCoincidencias: Boolean get() = filtrados.isEmpty() && delFiltro.isNotEmpty()

    /** Los días que se ven ahora, con sus filas. */
    val grupos: List<GrupoDia> by lazy { agruparPorDia(filtrados.take(limite), hoy) }

    /** true si quedan movimientos por mostrar. */
    val hayMas: Boolean get() = filtrados.size > limite
}

/**
 * [guardado] conserva la búsqueda y el filtro si Android recrea la pantalla (al girar ya los conserva el ViewModel).
 * Es del destino de navegación: al cerrar sesión se descarta con él y la otra cuenta empieza en blanco.
 */
class HistorialFinancieroViewModel(
    private val repositorio: FinanzasRepository,
    private val guardado: SavedStateHandle? = null,
    hoy: () -> Fecha,
) : ViewModel() {

    private val _estado = MutableStateFlow(
        HistorialUiState(
            hoy = hoy(),
            filtro = guardado?.get<String>(CLAVE_FILTRO)
                ?.let { nombre -> FiltroMovimiento.entries.firstOrNull { it.name == nombre } } ?: FiltroMovimiento.TODOS,
            busqueda = limitarBusqueda(guardado?.get<String>(CLAVE_BUSQUEDA).orEmpty()),
        )
    )
    val estado: StateFlow<HistorialUiState> = _estado

    init {
        cargar()
    }

    /** Cambiar el filtro vuelve a mostrar solo la primera página. */
    fun cambiarFiltro(filtro: FiltroMovimiento) {
        if (filtro == _estado.value.filtro) return
        _estado.update { it.copy(filtro = filtro, limite = MOVIMIENTOS_POR_PAGINA) }
        guardado?.set(CLAVE_FILTRO, filtro.name)
    }

    /** Cada letra filtra en memoria lo ya cargado (sin consultar Room) y vuelve a la primera página. */
    fun buscar(texto: String) {
        val limitado = limitarBusqueda(texto)
        if (limitado == _estado.value.busqueda) return
        _estado.update { it.copy(busqueda = limitado, limite = MOVIMIENTOS_POR_PAGINA) }
        guardado?.set(CLAVE_BUSQUEDA, limitado)
    }

    fun verMas() = _estado.update { it.copy(limite = it.limite + MOVIMIENTOS_POR_PAGINA) }

    /** "Reintentar" tras un error. */
    fun reintentar() = cargar()

    private fun cargar() {
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            try {
                val movimientos = repositorio.movimientos()
                val textos = movimientos.map(::textoBuscable)
                _estado.update { it.copy(movimientos = movimientos, textos = textos, cargando = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _estado.update { it.copy(cargando = false, error = ERROR_HISTORIAL) }
            }
        }
    }
}

private const val CLAVE_FILTRO = "historial_filtro"
private const val CLAVE_BUSQUEDA = "historial_busqueda"
