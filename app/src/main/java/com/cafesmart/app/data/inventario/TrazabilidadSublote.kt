package com.cafesmart.app.data.inventario

import com.cafesmart.app.data.gastos.GastoDelSublote
import com.cafesmart.app.data.local.SecadoEnvioFila
import com.cafesmart.app.data.local.VentaMovimientoFila
import com.cafesmart.app.data.model.AjusteSublote
import com.cafesmart.app.data.model.EPSILON_KG
import com.cafesmart.app.data.model.EstadoSecado
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.MovimientoSublote
import com.cafesmart.app.data.model.SubloteConLote
import com.cafesmart.app.data.model.TipoMovimientoSublote
import com.cafesmart.app.viewmodel.inventory.redondearKg
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import com.cafesmart.app.viewmodel.purchase.fechaDeOperacionAMilis
import com.cafesmart.app.viewmodel.purchase.milisAFecha
import java.util.Calendar
import java.util.TimeZone

// Armado de "Movimientos del sublote" (RF-G-26). Todo es lógica pura (sin Room ni Android) para probarla con JUnit.

/** El sublote con sus movimientos ya ordenados (del más reciente al más antiguo, como el Figma). */
data class TrazabilidadSublote(
    val sublote: SubloteConLote,
    val movimientos: List<MovimientoSublote>,
)

data class GrupoDia(val fecha: Fecha, val movimientos: List<MovimientoSublote>)

/** Entró / Salió / Queda de la tarjeta azul. [cuadra]: lo que salió coincide con peso inicial − disponible. */
data class ResumenMovimientos(val entroKg: Double, val salioKg: Double, val quedaKg: Double, val cuadra: Boolean)

// Cada operación redondea a 3 decimales (EPSILON_KG = 0.0005); se deja margen para unas cuantas operaciones.
private const val TOLERANCIA_KG = EPSILON_KG * 4

/** Un instante UTC (como el de un ajuste) al día en la zona del celular. */
fun milisLocalAFecha(millis: Long, zona: TimeZone = TimeZone.getDefault()): Fecha {
    val c = Calendar.getInstance(zona)
    c.timeInMillis = millis
    return Fecha(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR))
}

/**
 * Une el origen (compra o secado del que nace el sublote), las ventas, los secados, los ajustes de peso y los
 * gastos. Reglas:
 * - Orden: del más reciente al más antiguo; con el mismo día, el origen queda al final.
 * - Un secado CANCELADO no aparece (se devolvió el café). Uno EN_CURSO sí (ya salió del sublote).
 * - Un ajuste en el que solo se midió humedad (merma 0) no es un movimiento de peso: no aparece.
 * - Se descartan movimientos de peso con kg <= 0 para que un dato dañado no rompa la pantalla.
 */
fun armarMovimientos(
    item: SubloteConLote,
    productor: String?,
    ventas: List<VentaMovimientoFila>,
    secados: List<SecadoEnvioFila>,
    ajustes: List<AjusteSublote>,
    gastos: List<GastoDelSublote>,
    zona: TimeZone = TimeZone.getDefault(),
): List<MovimientoSublote> {
    val s = item.sublote
    val origen = MovimientoSublote(
        tipo = if (s.secadoId != null) TipoMovimientoSublote.SECADO else TipoMovimientoSublote.COMPRA,
        fecha = s.fechaIngreso,
        instanteMillis = fechaAMilis(s.fechaIngreso),
        kg = s.pesoInicialKg,
        tercero = if (s.secadoId != null) null else productor,
        precioKg = s.costoKg,
        esOrigen = true,
    )
    val deVentas = ventas.map {
        MovimientoSublote(
            tipo = TipoMovimientoSublote.VENTA, fecha = milisAFecha(it.fecha), instanteMillis = it.fecha,
            kg = it.pesoKg, tercero = it.cliente, precioKg = it.precioKg,
        )
    }
    val deSecados = secados
        .filter { it.estado != EstadoSecado.CANCELADO.name }
        .map {
            MovimientoSublote(
                tipo = TipoMovimientoSublote.SECADO, fecha = milisAFecha(it.fecha), instanteMillis = it.fecha,
                kg = it.pesoEnviadoKg, enCurso = it.estado == EstadoSecado.EN_CURSO.name,
            )
        }
    val deAjustes = ajustes
        .filter { it.mermaKg > 0.0 }
        .map {
            val fecha = milisLocalAFecha(it.fechaMillis, zona)
            // El ajuste guarda el instante real; se pasa a "día + hora local", como compras, ventas y gastos.
            val reloj = Calendar.getInstance(zona).apply { timeInMillis = it.fechaMillis }
            MovimientoSublote(
                tipo = TipoMovimientoSublote.AJUSTE_PESO, fecha = fecha,
                instanteMillis = fechaDeOperacionAMilis(fecha, reloj), kg = it.mermaKg, tipoAjuste = it.tipo,
                // Un motivo sin letras ni números (".", "-") no dice nada: no se muestra.
                nota = it.motivo?.trim()?.takeIf { motivo -> motivo.any(Char::isLetterOrDigit) },
            )
        }
    val deGastos = gastos.map {
        MovimientoSublote(
            tipo = TipoMovimientoSublote.GASTO, fecha = it.gasto.fecha, instanteMillis = it.instanteMillis ?: fechaAMilis(it.gasto.fecha),
            montoPesos = it.montoAsignado, nota = it.gasto.tipo.etiqueta,
        )
    }
    return (listOf(origen) + deVentas + deSecados + deAjustes + deGastos)
        .filter { !it.muevePeso || it.kg > 0.0 }
        .sortedWith(
            compareByDescending<MovimientoSublote> { fechaAMilis(it.fecha) }
                .thenBy { it.esOrigen }
                .thenByDescending { it.instanteMillis }
                .thenByDescending { it.tipo.ordinal },
        )
}

/** Agrupa por día conservando el orden (la lista ya viene del más reciente al más antiguo). */
fun agruparPorDia(movimientos: List<MovimientoSublote>): List<GrupoDia> =
    movimientos.groupBy { it.fecha }.map { (fecha, lista) -> GrupoDia(fecha, lista) }

fun resumenMovimientos(item: SubloteConLote, movimientos: List<MovimientoSublote>): ResumenMovimientos {
    val s = item.sublote
    val entro = movimientos.filter { it.esOrigen }.sumOf { it.kg }
    val salio = movimientos.filter { it.muevePeso && !it.esOrigen }.sumOf { it.kg }
    val cuadra = kotlin.math.abs(salio - (s.pesoInicialKg - s.pesoDisponibleKg)) <= TOLERANCIA_KG
    return ResumenMovimientos(redondearKg(entro), redondearKg(salio), redondearKg(s.pesoDisponibleKg), cuadra)
}
