package com.cafesmart.app.viewmodel.historial

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cafesmart.app.data.historial.HistorialOperacionesRepository
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.viewmodel.purchase.fechaDeHoy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistorialOperacionesUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val tipo: TipoOperacionHistorial,
    val hoy: Fecha,
    val periodo: PeriodoHistorial = PeriodoHistorial.MES,
    val operaciones: List<OperacionHistorial> = emptyList(), // todas las de este tipo
    val seleccionId: Long? = null, // operación abierta
) {
    val delPeriodo get() = operaciones.filter { enPeriodo(it.dia, periodo, hoy) }
    val detalle get() = operaciones.firstOrNull { it.id == seleccionId }
}

const val ERROR_HISTORIAL = "No pudimos cargar el historial."

private const val CLAVE_PERIODO = "periodo"
private const val CLAVE_SELECCION = "seleccion"

class HistorialOperacionesViewModel(
    private val tipo: TipoOperacionHistorial,
    private val repositorio: HistorialOperacionesRepository,
    // El filtro y el detalle abierto sobreviven si Android cierra la app en segundo plano.
    private val guardado: SavedStateHandle = SavedStateHandle(),
    private val hoy: () -> Fecha = ::fechaDeHoy,
) : ViewModel() {

    private val _estado = MutableStateFlow(
        HistorialOperacionesUiState(
            tipo = tipo,
            hoy = hoy(),
            periodo = guardado.get<String>(CLAVE_PERIODO)?.let { PeriodoHistorial.valueOf(it) } ?: PeriodoHistorial.MES,
            seleccionId = guardado.get<Long>(CLAVE_SELECCION),
        ),
    )
    val estado: StateFlow<HistorialOperacionesUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(error = null, hoy = hoy()) }
        viewModelScope.launch {
            try {
                val datos = repositorio.leer()
                val operaciones =
                    if (tipo == TipoOperacionHistorial.COMPRA) armarCompras(datos) else armarVentas(datos)
                _estado.update { it.copy(cargando = false, operaciones = operaciones) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _estado.update { it.copy(cargando = false, error = ERROR_HISTORIAL) }
            }
        }
    }

    fun cambiarPeriodo(periodo: PeriodoHistorial) {
        guardado[CLAVE_PERIODO] = periodo.name
        _estado.update { it.copy(periodo = periodo) }
    }

    fun abrir(id: Long) = seleccionar(id)

    fun cerrarDetalle() = seleccionar(null)

    private fun seleccionar(id: Long?) {
        guardado[CLAVE_SELECCION] = id
        _estado.update { it.copy(seleccionId = id) }
    }
}
