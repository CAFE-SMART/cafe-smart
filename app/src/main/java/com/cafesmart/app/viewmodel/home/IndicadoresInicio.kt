package com.cafesmart.app.viewmodel.home

import com.cafesmart.app.data.finanzas.CompraRegistrada
import com.cafesmart.app.data.finanzas.TipoMovimiento
import com.cafesmart.app.data.local.CompraEntity
import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.VentaInicioFila
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.TipoGasto
import com.cafesmart.app.viewmodel.inventory.redondearKg
import com.cafesmart.app.viewmodel.purchase.formatoKg
import com.cafesmart.app.viewmodel.purchase.milisAFecha

// Inicio: las operaciones del día (compras, ventas y gastos). Funciones puras para probarlas con JUnit.

/** Cuántos movimientos muestra "Movimientos de hoy" en Inicio (la pantalla "Hoy" los muestra todos). */
const val MOVIMIENTOS_EN_INICIO = 2

/** Una operación del día lista para pintar. [instante] solo sirve para ordenar. */
data class MovimientoHoy(
    val tipo: TipoMovimiento,
    val titulo: String,
    val detalle: String,
    val montoPesos: Long,
    val instante: Long,
)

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

/** Ordena las operaciones de un mismo día. Las fuentes traen el id más nuevo primero si no hay hora. */
internal fun movimientosDelDia(
    compras: List<CompraRegistrada>,
    ventas: List<VentaInicioFila>,
    gastos: List<GastoEntity>,
): List<MovimientoHoy> {
    val deCompras = compras.map {
        MovimientoHoy(TipoMovimiento.COMPRA, it.productor, it.detalle, it.totalPesos, it.instante)
    }
    val deVentas = ventas.groupBy { it.ventaId }.values.map { filas ->
        val venta = filas.first()
        val kg = formatoKg(filas.sumOf { it.pesoKg })
        val detalle = if (filas.size == 1) {
            "Café ${TipoCafe.valueOf(venta.tipoCafe).etiqueta.lowercase()} · $kg"
        } else {
            "${filas.size} sublotes · $kg"
        }
        MovimientoHoy(TipoMovimiento.VENTA, venta.cliente ?: "Sin registrar", detalle, venta.total, venta.fecha)
    }
    val deGastos = gastos.map {
        MovimientoHoy(
            TipoMovimiento.GASTO, TipoGasto.valueOf(it.tipo).etiqueta,
            it.concepto.ifBlank { "Gasto general" }, it.monto, it.fecha,
        )
    }
    return (deVentas + deCompras + deGastos).sortedByDescending { it.instante }
}
