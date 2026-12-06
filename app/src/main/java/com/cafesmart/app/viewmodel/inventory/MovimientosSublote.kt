package com.cafesmart.app.viewmodel.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cafesmart.app.data.inventario.MovimientosSubloteRepository
import com.cafesmart.app.data.inventario.TrazabilidadSublote
import com.cafesmart.app.data.inventario.agruparPorDia
import com.cafesmart.app.data.inventario.resumenMovimientos
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.MovimientoSublote
import com.cafesmart.app.data.model.TipoAjuste
import com.cafesmart.app.data.model.TipoMovimientoSublote
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import com.cafesmart.app.viewmodel.purchase.fechaDeHoy
import com.cafesmart.app.viewmodel.purchase.formatoDinero
import com.cafesmart.app.viewmodel.purchase.formatoFecha
import com.cafesmart.app.viewmodel.purchase.formatoKg
import com.cafesmart.app.viewmodel.purchase.milisAFecha
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Estado de "Inventario · Detalle · Movimientos del sublote" (RF-G-26). Los textos ya vienen formateados:
 * la pantalla solo los dibuja.
 * - [cargando]: true hasta que Room entrega la primera lectura.
 * - [noEncontrado]: el id de la ruta no es un número o no hay un sublote con ese id.
 * - [sinMovimientos]: el sublote solo tiene su entrada (sin ventas, secados, ajustes ni gastos): se muestra un mensaje.
 *   Con un gasto ya hay filas, así que el mensaje no sale.
 */
data class MovimientosSubloteUiState(
    val cargando: Boolean = true,
    val noEncontrado: Boolean = false,
    val codigo: String = "",
    val calidad: String = "",
    val calidadTipo: Calidad = Calidad.REGULAR,
    val tipoYFecha: String = "",       // "Café verde · Comprado el 1 de junio de 2026"
    val resumen: ResumenMovimientosUi? = null,
    val grupos: List<GrupoMovimientosUi> = emptyList(),
    val sinMovimientos: Boolean = false,
)

data class ResumenMovimientosUi(
    val entro: String,     // "120 kg"
    val salio: String,     // "45 kg"
    val queda: String,     // "75 kg"
    val cuadra: Boolean,   // RF-G-26: lo que salió = peso inicial − disponible
    val notaEntrada: String, // "al comprarlo", o "al secarlo" en el café que salió de un secado
)

data class GrupoMovimientosUi(val etiqueta: String, val filas: List<FilaMovimientoUi>)

data class FilaMovimientoUi(
    val tipo: TipoMovimientoSublote,
    val titulo: String,     // "Venta · Exportadora del Sur S.A."
    val subtitulo: String,  // "Salieron 40 kg"
    val valor: String,      // "− 40 kg"
    val entra: Boolean,
)

// "Hoy · 3 de junio de 2026", "Ayer · 2 de junio de 2026" o solo la fecha.
fun etiquetaDia(fecha: Fecha, hoy: Fecha): String {
    val ayer = milisAFecha(fechaAMilis(hoy) - 86_400_000L)
    return when (fecha) {
        hoy -> "Hoy · ${formatoFecha(fecha)}"
        ayer -> "Ayer · ${formatoFecha(fecha)}"
        else -> formatoFecha(fecha)
    }
}

internal fun filaMovimiento(m: MovimientoSublote): FilaMovimientoUi {
    val sinRegistrar = "Sin registrar"
    val kg = formatoKg(m.kg)
    val (titulo, subtitulo, valor) = when {
        m.tipo == TipoMovimientoSublote.COMPRA ->
            Triple(
                "Compra · ${m.tercero ?: sinRegistrar}",
                "Entraron $kg" + (m.precioKg?.let { " a ${formatoDinero(it.toDouble())} por kg" } ?: ""),
                "+ $kg",
            )
        m.tipo == TipoMovimientoSublote.SECADO && m.esOrigen ->
            Triple("Secado · Café seco", "Nació de un secado: entraron $kg", "+ $kg")
        m.tipo == TipoMovimientoSublote.VENTA ->
            Triple(
                "Venta · ${m.tercero ?: sinRegistrar}",
                "Salieron $kg" + (m.precioKg?.let { " a ${formatoDinero(it.toDouble())} por kg" } ?: ""),
                "− $kg",
            )
        m.tipo == TipoMovimientoSublote.SECADO ->
            Triple("Secado", "Se enviaron $kg a secar" + if (m.enCurso) " · en curso" else "", "− $kg")
        m.tipo == TipoMovimientoSublote.AJUSTE_PESO -> {
            // El tipo del ajuste (#87): una corrección de registro no es merma.
            val tipo = m.tipoAjuste ?: TipoAjuste.MERMA
            val verbo = if (tipo == TipoAjuste.MERMA) "Se perdieron" else "Se corrigieron"
            Triple("Ajuste de peso · ${tipo.etiqueta}", "$verbo $kg" + (m.nota?.let { " · $it" } ?: ""), "− $kg")
        }
        else ->
            Triple(
                "Gasto" + (m.nota?.let { " · $it" } ?: ""),
                "Se suma al costo del sublote",
                formatoDinero((m.montoPesos ?: 0L).toDouble()),
            )
    }
    return FilaMovimientoUi(m.tipo, titulo, subtitulo, valor, m.entra)
}

/** De la trazabilidad al texto de la pantalla. Función pura para probarla sin Room. */
fun armarUiMovimientos(t: TrazabilidadSublote, hoy: Fecha = fechaDeHoy()): MovimientosSubloteUiState {
    val s = t.sublote.sublote
    val resumen = resumenMovimientos(t.sublote, t.movimientos)
    val verbo = if (s.compraId != null) "Comprado" else "Ingresado"
    return MovimientosSubloteUiState(
        cargando = false,
        codigo = "Sublote #${s.id}",
        calidad = t.sublote.calidad.etiqueta,
        calidadTipo = t.sublote.calidad,
        tipoYFecha = "Café ${t.sublote.tipoCafe.etiqueta.lowercase()} · $verbo el ${formatoFecha(s.fechaIngreso)}",
        resumen = ResumenMovimientosUi(
            entro = formatoKg(resumen.entroKg),
            salio = formatoKg(resumen.salioKg),
            queda = formatoKg(resumen.quedaKg),
            cuadra = resumen.cuadra,
            notaEntrada = if (s.secadoId != null) "al secarlo" else "al comprarlo",
        ),
        grupos = agruparPorDia(t.movimientos).map { g ->
            GrupoMovimientosUi(etiquetaDia(g.fecha, hoy), g.movimientos.map(::filaMovimiento))
        },
        sinMovimientos = t.movimientos.none { !it.esOrigen },
    )
}

// Lee los movimientos de un sublote a través del repositorio y se actualiza solo (venta, secado, ajuste o gasto
// nuevos). [batchId] es el texto que llega en la ruta.
class MovimientosSubloteViewModel(
    movimientos: MovimientosSubloteRepository,
    batchId: String,
    hoy: () -> Fecha = ::fechaDeHoy,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MovimientosSubloteUiState())
    val uiState: StateFlow<MovimientosSubloteUiState> = _uiState

    init {
        val id = batchId.toLongOrNull()
        if (id == null) {
            _uiState.value = MovimientosSubloteUiState(cargando = false, noEncontrado = true)
        } else {
            viewModelScope.launch {
                movimientos.observar(id).collect { t ->
                    _uiState.value =
                        if (t == null) MovimientosSubloteUiState(cargando = false, noEncontrado = true)
                        else armarUiMovimientos(t, hoy())
                }
            }
        }
    }
}
