package com.cafesmart.app.viewmodel.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cafesmart.app.data.finanzas.diasEntre
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.local.CompraEntity
import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.VentaInicioFila
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.negocio.NegocioRepository
import com.cafesmart.app.viewmodel.inventory.KG_POR_BULTO
import com.cafesmart.app.viewmodel.inventory.OrdenInventario
import com.cafesmart.app.viewmodel.inventory.ResumenInventario
import com.cafesmart.app.viewmodel.inventory.clave
import com.cafesmart.app.viewmodel.inventory.redondearKg
import com.cafesmart.app.viewmodel.inventory.resumirInventario
import com.cafesmart.app.viewmodel.purchase.fechaDeHoy
import com.cafesmart.app.viewmodel.purchase.milisAFecha
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Mismo estilo que ERROR_INVENTARIO. Texto pendiente de confirmar con el equipo.
const val ERROR_INICIO = "No se pudo cargar el resumen. Inténtalo de nuevo."
/** Cuántos sublotes muestra "Café más antiguo" en Inicio (su pantalla los muestra todos). */
const val SUBLOTES_EN_INICIO = 2

/** Compras guardadas con fecha de hoy. */
data class ComprasDelDia(val compras: Int, val kgComprados: Double, val productores: Int)

/** Una fila de "Café más antiguo": un sublote real (con café) de la cuenta. */
data class SubloteInicio(
    val id: Long,
    val tipo: TipoCafe,
    val calidad: Calidad,
    val diasEnBodega: Int,
    val pesoKg: Double,
)

/**
 * Estado de Inicio. [inventario] sale de la MISMA función que usa Inventario (resumirInventario) con la misma
 * capacidad y peso del bulto del Negocio de la cuenta: el total y la ocupación de las dos pantallas no pueden diferir.
 */
data class HomeUiState(
    val inventario: ResumenInventario,
    val tieneCompras: Boolean = false,
    val delDia: ComprasDelDia = ComprasDelDia(0, 0.0, 0),
    val kgVendidos: Double = 0.0,
    val gastosDeHoy: Long = 0,
    val movimientos: List<MovimientoHoy> = emptyList(),
    val sublotesAntiguos: List<SubloteInicio> = emptyList(),
    val cargando: Boolean = true,
    val error: String? = null,
) {
    val cantidadSublotes: Int get() = inventario.tipos.sumOf { it.cantidadSublotes }
}

/** Compras de [hoy]: cuántas, cuántos kg entraron (peso inicial de sus sublotes) y cuántos productores distintos. */
fun resumirDia(lotes: List<LoteConSublotes>, compras: List<CompraEntity>, hoy: Fecha): ComprasDelDia {
    val deHoy = compras.distinctBy { it.id }.filter { milisAFecha(it.fecha) == hoy }
    val ids = deHoy.map { it.id }.toSet()
    val kg = lotes.flatMap { it.sublotes }.filter { it.compraId in ids }.sumOf { it.pesoInicialKg }
    return ComprasDelDia(deHoy.size, redondearKg(kg), deHoy.mapNotNull { it.productorId }.toSet().size)
}

/** Los sublotes con café, del que lleva más tiempo en bodega al más reciente (a igual fecha, el de menor id). */
fun sublotesMasAntiguos(lotes: List<LoteConSublotes>, hoy: Fecha): List<SubloteInicio> =
    lotes.flatMap { grupo -> grupo.sublotesConExistencia.map { grupo.lote to it } }
        .sortedWith(compareBy({ it.second.fechaIngreso.clave() }, { it.second.id }))
        .map { (lote, sublote) ->
            SubloteInicio(
                sublote.id, lote.tipoCafe, lote.calidad,
                maxOf(0, diasEntre(sublote.fechaIngreso, hoy)), sublote.pesoDisponibleKg,
            )
        }

/**
 * Inicio con los datos de la cuenta activa: inventario, compras, ventas y gastos de su base Room, y capacidad y
 * peso del bulto de su Negocio. Todo se actualiza solo (Flow). Sin Negocio, la capacidad queda en 0
 * ("sin configurar"), igual que en Inventario: nunca se usa una capacidad inventada.
 */
class HomeViewModel(
    private val inventario: InventoryRepository,
    private val compras: Flow<List<CompraEntity>>,
    private val negocios: NegocioRepository?,
    private val uid: String?,
    private val hoy: () -> Fecha = ::fechaDeHoy,
    private val nombresProductores: Flow<Map<Long, String>> = flowOf(emptyMap()),
    private val ventas: Flow<List<VentaInicioFila>> = flowOf(emptyList()),
    private val gastos: Flow<List<GastoEntity>> = flowOf(emptyList()),
) : ViewModel() {
    private val dia = MutableStateFlow(hoy())
    private var lectura: Job? = null
    private val _uiState = MutableStateFlow(HomeUiState(resumirInventario(emptyList(), 0.0)))
    val uiState = _uiState.asStateFlow()

    init {
        observar()
    }

    /** "Reintentar" del estado de error: vuelve a leer Room desde cero. */
    fun reintentar() {
        if (_uiState.value.error == null) return
        _uiState.update { it.copy(error = null, cargando = true) }
        observar()
    }

    /** Al volver a Inicio: si cambió el día (pasó la medianoche), se recalcula lo de hoy. */
    fun revisarDia() {
        dia.value = hoy()
    }

    // combine junta los Flow de Room: cada vez que cambia uno (o el día) se arma otra vez el estado completo.
    private fun observar() {
        lectura?.cancel()
        revisarDia()
        val negocio = if (negocios != null && uid != null) negocios.observar(uid) else flowOf(null)
        val comprasConNombres = combine(compras, nombresProductores) { lista, nombres -> lista to nombres }
        val operaciones = combine(comprasConNombres, ventas, gastos) { compras, ventas, gastos ->
            OperacionesInicio(compras.first, compras.second, ventas, gastos)
        }
        lectura = viewModelScope.launch {
            combine(inventario.observarLotes(), negocio, operaciones, dia) { lotes, empresa, datos, fecha ->
                val ventasHoy = datos.ventas.filter { milisAFecha(it.fecha) == fecha }
                val gastosHoy = datos.gastos.filter { milisAFecha(it.fecha) == fecha }
                HomeUiState(
                    inventario = resumirInventario(
                        lotes, empresa?.capacidadBodegaKg ?: 0.0,
                        OrdenInventario.MAS_RECIENTE, empresa?.pesoBultoKg ?: KG_POR_BULTO,
                    ),
                    tieneCompras = datos.compras.isNotEmpty(),
                    delDia = resumirDia(lotes, datos.compras, fecha),
                    kgVendidos = redondearKg(ventasHoy.sumOf { it.pesoKg }),
                    gastosDeHoy = gastosHoy.sumOf { it.monto },
                    movimientos = movimientosDelDia(
                        comprasRegistradas(datos.compras.filter { milisAFecha(it.fecha) == fecha }, lotes, datos.nombres),
                        ventasHoy,
                        gastosHoy,
                    ),
                    sublotesAntiguos = sublotesMasAntiguos(lotes, fecha),
                    cargando = false,
                )
            }.catch {
                _uiState.update { it.copy(cargando = false, error = ERROR_INICIO) }
            }.collect { _uiState.value = it }
        }
    }

    private data class OperacionesInicio(
        val compras: List<CompraEntity>,
        val nombres: Map<Long, String>,
        val ventas: List<VentaInicioFila>,
        val gastos: List<GastoEntity>,
    )
}
