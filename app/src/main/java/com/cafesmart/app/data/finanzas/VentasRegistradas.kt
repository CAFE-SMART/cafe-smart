package com.cafesmart.app.data.finanzas

import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.GastoSubloteEntity
import com.cafesmart.app.data.local.VentaEntity
import com.cafesmart.app.data.local.VentaSubloteEntity
import com.cafesmart.app.data.model.AplicaGasto
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.viewmodel.purchase.formatoKg
import com.cafesmart.app.viewmodel.purchase.milisAFecha

/**
 * Las ventas como las ven el Resumen y el Historial financiero: una [VentaRegistrada] por cada sublote de cada venta,
 * de la más reciente a la más antigua. Es una función pura (recibe lo que leyó Room), así se prueba sin base de datos.
 *
 * - precioCompraKg: el costo por kg del sublote del que salió el café.
 * - cliente: el nombre del cliente; "Sin registrar" si la venta no tiene.
 * - detalle: el café y los kg de ese sublote, por ejemplo "Café seco · 200 kg".
 * - gastos (pesos): los gastos asociados a lo vendido, ver [gastosDeLoVendido].
 */
fun ventasRegistradas(
    ventas: List<VentaEntity>,
    detalle: List<VentaSubloteEntity>,
    lotes: List<LoteConSublotes>,
    nombresClientes: Map<Long, String>,
    gastos: List<GastoEntity>,
    repartos: List<GastoSubloteEntity>,
): List<VentaRegistrada> {
    // Los agotados también cuentan: un sublote vendido por completo sigue siendo el origen de su venta.
    val sublotes = lotes.flatMap { g -> g.sublotes.map { it.id to (g.lote to it) } }.toMap()
    // Un secado deja un sublote por calidad: con los kg con que entraron todos se reparte el gasto de ese secado.
    val kgInicialesPorSecado = sublotes.values
        .mapNotNull { (_, s) -> s.secadoId?.let { it to s.pesoInicialKg } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, kg) -> kg.sum() }
    val detallePorVenta = detalle.groupBy { it.ventaId }
    return ventas.distinctBy { it.id }.sortedByDescending { it.id }.flatMap { venta ->
        detallePorVenta[venta.id].orEmpty().map { fila ->
            val (lote, sublote) = requireNotNull(sublotes[fila.subloteId]) {
                "la venta ${venta.id} usa el sublote ${fila.subloteId}, que no existe"
            }
            VentaRegistrada(
                fecha = milisAFecha(venta.fecha),
                kgVendidos = fila.pesoKg,
                precioVentaKg = fila.precioKg.toDouble(),
                precioCompraKg = sublote.costoKg.toDouble(),
                gastos = gastosDeLoVendido(
                    gastosDelSublote = gastosDelSublote(
                        subloteId = sublote.id,
                        secadoId = sublote.secadoId,
                        pesoInicialKg = sublote.pesoInicialKg,
                        pesoInicialDelSecadoKg = sublote.secadoId?.let { kgInicialesPorSecado[it] } ?: 0.0,
                        gastos = gastos,
                        repartos = repartos,
                    ),
                    kgVendidos = fila.pesoKg,
                    pesoInicialKg = sublote.pesoInicialKg,
                ),
                cliente = venta.clienteId?.let { nombresClientes[it] ?: "Cliente no disponible" } ?: "Sin registrar",
                detalle = "Café ${lote.tipoCafe.etiqueta.lowercase()} · ${formatoKg(fila.pesoKg)}",
            )
        }
    }
}

/**
 * Lo que costaron en total los gastos de un sublote, en pesos:
 * - los repartidos a ese sublote (transporte, cargue, etc.): lo que se le asignó en gasto_sublote;
 * - los de su secado, si el sublote nació de un secado: la parte que le toca de los gastos de ese secado, ver
 *   [parteDelSecado]. Un secado deja un sublote por calidad, así que el gasto no cuenta completo en cada uno: entre
 *   todos los sublotes del secado suman el gasto una sola vez.
 * Un gasto de secado también cuenta una sola vez aunque además tenga reparto. Los gastos generales (sin sublote ni
 * secado) no se cargan a ninguna venta: todavía no hay una regla para repartirlos (ver docs/modelo-de-datos.md).
 * [pesoInicialDelSecadoKg] es la suma de los kg iniciales de todos los sublotes de ese secado (incluido este).
 */
internal fun gastosDelSublote(
    subloteId: Long,
    secadoId: Long?,
    pesoInicialKg: Double,
    pesoInicialDelSecadoKg: Double,
    gastos: List<GastoEntity>,
    repartos: List<GastoSubloteEntity>,
): Double {
    val esDeSecado = gastos.filter { it.aplicaA == AplicaGasto.SECADO.name }.map { it.id }.toSet()
    val repartidos = repartos.filter { it.subloteId == subloteId && it.gastoId !in esDeSecado }.sumOf { it.montoAsignado }
    val delSecado = secadoId?.let { id ->
        val total = gastos.filter { it.aplicaA == AplicaGasto.SECADO.name && it.secadoId == id }.sumOf { it.monto }
        total * parteDelSecado(pesoInicialKg, pesoInicialDelSecadoKg)
    } ?: 0.0
    return repartidos + delSecado
}

/**
 * Qué parte de los gastos de un secado le toca a uno de sus sublotes: sus kg iniciales sobre los de todos los sublotes
 * del secado (de 0 a 1). Con un solo sublote le toca todo. Es el reparto por kg que el equipo ya usa por defecto
 * para los gastos de sublotes (ver GastoSublote); sigue por confirmar con el equipo.
 */
internal fun parteDelSecado(pesoInicialKg: Double, pesoInicialDelSecadoKg: Double): Double {
    if (pesoInicialDelSecadoKg <= 0.0) return 1.0
    return (pesoInicialKg / pesoInicialDelSecadoKg).coerceIn(0.0, 1.0)
}

/**
 * La parte de los gastos del sublote que le toca a lo vendido: en proporción a los kg vendidos sobre los kg con que
 * entró el sublote (vender la mitad carga con la mitad de sus gastos). Nunca pasa del 100 %.
 * PROPUESTA pendiente de confirmar con el equipo (la tarjeta no dice cómo repartir en una venta parcial).
 */
internal fun gastosDeLoVendido(gastosDelSublote: Double, kgVendidos: Double, pesoInicialKg: Double): Double {
    if (pesoInicialKg <= 0.0) return 0.0
    return gastosDelSublote * (kgVendidos / pesoInicialKg).coerceIn(0.0, 1.0)
}
