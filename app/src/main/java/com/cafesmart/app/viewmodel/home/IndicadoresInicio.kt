package com.cafesmart.app.viewmodel.home

import com.cafesmart.app.data.finanzas.CompraRegistrada
import com.cafesmart.app.data.finanzas.MovimientoFinanciero
import com.cafesmart.app.data.finanzas.TipoMovimiento
import com.cafesmart.app.data.finanzas.VentaRegistrada
import com.cafesmart.app.data.finanzas.armarMovimientos
import com.cafesmart.app.data.local.CompraEntity
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.viewmodel.finance.calcularUtilidad
import com.cafesmart.app.viewmodel.inventory.redondearKg
import com.cafesmart.app.viewmodel.purchase.milisAFecha

// Inicio: indicadores del día y movimientos recientes (ciclo 3, Amelia, orden 11). Funciones puras para JUnit.
// Reutilizan resumirDia (compras del día) y armarMovimientos (el mismo armado del Historial financiero): no hay
// otra lógica financiera. Las ventas se leen solo si su fuente está conectada (PR #43): sin ella los indicadores de
// ventas quedan en null y la pantalla debe mostrar "—", nunca un 0 que parezca real.

/** Cuántos movimientos muestra "Movimientos recientes". */
const val MOVIMIENTOS_EN_INICIO = 3

/** Ventas de hoy. null en [IndicadoresDelDia.ventas] = la fuente de ventas todavía no está conectada. */
data class VentasDelDia(val ventas: Int, val kgVendidos: Double, val ingresosPesos: Long)

data class IndicadoresDelDia(
    val compras: ComprasDelDia,
    /** Lo que se pagó hoy por las compras, en pesos. */
    val pagadoComprasPesos: Long,
    val ventas: VentasDelDia?,
)

/**
 * Indicadores de [hoy]. El día es el día del calendario con que se guardó cada operación (la misma conversión
 * que Compras): una compra de hoy a las 23:59 cuenta hoy y una de ayer no.
 * [ventas] null = fuente no conectada; lista vacía = conectada y sin ventas hoy (entonces sí es 0).
 */
fun indicadoresDelDia(
    lotes: List<LoteConSublotes>,
    compras: List<CompraEntity>,
    ventas: List<VentaRegistrada>?,
    hoy: Fecha,
): IndicadoresDelDia {
    val deHoy = compras.distinctBy { it.id }.filter { milisAFecha(it.fecha) == hoy }
    return IndicadoresDelDia(
        compras = resumirDia(lotes, deHoy, hoy),
        pagadoComprasPesos = deHoy.sumOf { it.totalPagado },
        ventas = ventas?.filter { it.fecha == hoy }?.let { v ->
            VentasDelDia(
                // Una venta de varios sublotes cuenta una vez (las filas comparten ventaId).
                ventas = v.map<VentaRegistrada, Any> { if (it.ventaId != 0L) it.ventaId else it }.toSet().size,
                kgVendidos = redondearKg(v.sumOf { it.kgVendidos }),
                ingresosPesos = v.sumOf { calcularUtilidad(it.kgVendidos, it.precioVentaKg, it.precioCompraKg, it.gastos).ingresosPesos },
            )
        },
    )
}

/**
 * Las compras como las ve el Historial: fecha, total pagado, productor ("Sin registrar" si no tiene) y el detalle
 * del café ("Café verde · 120 kg"; varios cafés: "2 cafés · 200 kg").
 */
fun comprasRegistradas(
    compras: List<CompraEntity>,
    lotes: List<LoteConSublotes>,
    nombresProductores: Map<Long, String>,
): List<CompraRegistrada> {
    val porCompra = lotes.flatMap { g -> g.sublotes.map { g.lote to it } }.groupBy { it.second.compraId }
    return compras.distinctBy { it.id }.sortedByDescending { it.id }.map { compra ->
        val cafes = porCompra[compra.id].orEmpty()
        val kg = redondearKg(cafes.sumOf { it.second.pesoInicialKg })
        val kgTexto = (if (kg % 1.0 == 0.0) kg.toLong().toString() else kg.toString().replace('.', ',')) + " kg"
        val detalle = when (cafes.size) {
            0 -> kgTexto
            1 -> "Café ${cafes[0].first.tipoCafe.etiqueta.lowercase()} · $kgTexto"
            else -> "${cafes.size} cafés · $kgTexto"
        }
        CompraRegistrada(
            fecha = milisAFecha(compra.fecha),
            totalPesos = compra.totalPagado,
            productor = compra.productorId?.let { nombresProductores[it] ?: "Productor no disponible" } ?: "Sin registrar",
            detalle = detalle,
            instante = compra.fecha,
        )
    }
}

/**
 * "Movimientos recientes": compras y ventas, la más reciente primero, sin repetir. Sale de armarMovimientos (mismo
 * orden y textos que el Historial); con la misma fecha queda primero la compra más nueva. Sin ventas conectadas,
 * solo compras. Los gastos no entran (Inicio ya tiene "Ver gastos").
 */
fun movimientosRecientes(
    compras: List<CompraRegistrada>,
    ventas: List<VentaRegistrada>?,
    cuantos: Int = MOVIMIENTOS_EN_INICIO,
): List<MovimientoFinanciero> =
    armarMovimientos(ventas.orEmpty(), compras, emptyList())
        .filter { it.tipo == TipoMovimiento.COMPRA || it.tipo == TipoMovimiento.VENTA }
        .take(cuantos)

// ---------------- Estado de "Movimientos recientes" ----------------

const val TITULO_SIN_MOVIMIENTOS = "No hay movimientos recientes"
const val TEXTO_SIN_MOVIMIENTOS = "Aquí aparecerán tus compras y ventas cuando las registres."
const val AVISO_SIN_MOVIMIENTOS_HOY = "No hay movimientos registrados hoy"

/** Lo que muestra la sección "Movimientos recientes" de Inicio. Nunca se rellena con datos de ejemplo. */
sealed interface EstadoMovimientosInicio {
    data object Cargando : EstadoMovimientosInicio
    data class Error(val mensaje: String) : EstadoMovimientosInicio
    /** No hay ninguna compra ni venta registrada. */
    data object Vacio : EstadoMovimientosInicio
    /**
     * Hasta [MOVIMIENTOS_EN_INICIO] movimientos, el más reciente primero. [ningunoHoy] = ninguno es de hoy: se avisa
     * "No hay movimientos registrados hoy" sin ocultar los anteriores.
     */
    data class Lista(val movimientos: List<MovimientoFinanciero>, val ningunoHoy: Boolean) : EstadoMovimientosInicio
}

/**
 * Estado de la sección a partir del estado de Inicio. El error y la carga van primero: mientras carga o si falló no
 * se dice "no hay movimientos" (sería falso). [movimientos] ya viene ordenado (movimientosRecientes).
 */
fun estadoMovimientosInicio(
    cargando: Boolean,
    error: String?,
    movimientos: List<MovimientoFinanciero>,
    hoy: Fecha?,
): EstadoMovimientosInicio = when {
    error != null -> EstadoMovimientosInicio.Error(error)
    cargando -> EstadoMovimientosInicio.Cargando
    movimientos.isEmpty() -> EstadoMovimientosInicio.Vacio
    else -> EstadoMovimientosInicio.Lista(
        movimientos.take(MOVIMIENTOS_EN_INICIO),
        ningunoHoy = hoy != null && movimientos.none { it.fecha == hoy },
    )
}
