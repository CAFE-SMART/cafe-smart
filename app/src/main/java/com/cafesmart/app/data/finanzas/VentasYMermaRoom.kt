package com.cafesmart.app.data.finanzas

import com.cafesmart.app.data.local.ClienteEntity
import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.GastoSubloteEntity
import com.cafesmart.app.data.local.LoteEntity
import com.cafesmart.app.data.local.SecadoConEnviosFila
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.local.VentaEntity
import com.cafesmart.app.data.local.VentaSubloteEntity
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.viewmodel.inventory.redondearKg
import com.cafesmart.app.viewmodel.purchase.milisAFecha

// Ventas, gastos y merma guardados en Room, convertidos a lo que usa el Resumen financiero (funciones puras, se
// prueban con JUnit). Une Ventas en Room (#43), Secado en Room (#46) y el Resumen (#48).
//
// Regla (RN-G-28 y RF-G-53): los gastos de un sublote son parte de su costo y se reconocen cuando se vende su café,
// en proporción a los kg sobre su peso inicial. Si el sublote se secó, la parte de lo enviado pasa a los sublotes
// secos (por kg). Cada peso de gasto queda en un solo lugar: nunca se cuenta dos veces.

/**
 * Gastos de cada sublote, separados por gasto: sublote → (gasto_id → pesos sobre su peso inicial completo).
 * - Directos: su parte de cada gasto repartido (gasto_sublote).
 * - Si el sublote salió de un secado: la parte de los gastos de cada sublote enviado (sus gastos × kg enviados ÷ su
 *   peso inicial) más los gastos del secado sin reparto (gasto.secado_id), todo dividido entre los sublotes secos
 *   según sus kg.
 */
fun contribucionesDeGastos(
    sublotes: List<SubloteEntity>,
    repartos: List<GastoSubloteEntity>,
    secados: List<SecadoConEnviosFila>,
    gastos: List<GastoEntity>,
): Map<Long, Map<Long, Double>> {
    val subPorId = sublotes.associateBy { it.id }
    val directos = repartos.groupBy { it.subloteId }
        .mapValues { (_, r) -> r.groupBy { it.gastoId }.mapValues { (_, f) -> f.sumOf { it.montoAsignado }.toDouble() } }
    val conReparto = repartos.map { it.gastoId }.toSet()
    val delSecado = gastos.filter { it.secadoId != null && it.id !in conReparto }
        .groupBy { it.secadoId!! }.mapValues { (_, g) -> g.associate { it.id to it.monto.toDouble() } }
    val enviosPorSecado = secados.associate { it.secado.id to it.envios }
    val secosPorSecado = sublotes.filter { it.secadoId != null }.groupBy { it.secadoId!! }
    val memo = HashMap<Long, Map<Long, Double>>()

    fun total(id: Long, visitados: Set<Long>): Map<Long, Double> = memo[id] ?: run {
        val sub = subPorId[id]
        val acumulado = HashMap<Long, Double>(directos[id].orEmpty())
        val secado = sub?.secadoId
        if (sub != null && secado != null && id !in visitados) {
            val kgSecos = secosPorSecado[secado].orEmpty().sumOf { it.pesoInicialKg }
            if (kgSecos > 0) {
                val parte = sub.pesoInicialKg / kgSecos
                enviosPorSecado[secado].orEmpty().forEach { e ->
                    val origen = subPorId[e.subloteId]
                    if (origen != null && origen.pesoInicialKg > 0) {
                        // Kg de gasto enviados (con la merma de ajustes repartida, ver CostoMerma.kt).
                        val fraccion = ((e.kgGasto ?: e.kgCosto ?: e.pesoEnviadoKg) / origen.pesoInicialKg).coerceAtMost(1.0)
                        total(origen.id, visitados + id).forEach { (gasto, pesos) ->
                            acumulado.merge(gasto, pesos * fraccion * parte, Double::plus)
                        }
                    }
                }
                delSecado[secado].orEmpty().forEach { (gasto, pesos) -> acumulado.merge(gasto, pesos * parte, Double::plus) }
            }
        }
        acumulado.also { memo[id] = it }
    }
    return subPorId.keys.associateWith { total(it, emptySet()) }
}

/** Gastos de cada sublote en pesos (sobre su peso inicial completo), sumando todos sus gastos. */
fun gastosAcumulados(
    sublotes: List<SubloteEntity>,
    repartos: List<GastoSubloteEntity>,
    secados: List<SecadoConEnviosFila>,
    gastos: List<GastoEntity>,
): Map<Long, Double> = contribucionesDeGastos(sublotes, repartos, secados, gastos).mapValues { it.value.values.sum() }

/**
 * Lo que se guarda en venta_sublote al vender (costo histórico, RN-G-29). [kgCosto] y [kgGasto]: kg de compra y de
 * gasto que representan los kg vendidos (iguales a los kg si el sublote no tiene ajustes; ver data/model/CostoMerma.kt).
 */
data class RegistroHistorico(
    val costoKg: Long,
    val gastosPesos: Long,
    val ultimoGastoId: Long,
    val kgCosto: Double? = null,
    val kgGasto: Double? = null,
)

/**
 * Costo histórico de vender [kg] del sublote [sublote] ahora: su costo por kg y los gastos que ya existen (hasta el
 * gasto de id más alto, [ultimoGastoId]) en proporción a los kg de gasto vendidos ([kgGasto]; con ajustes es mayor
 * que [kg], ver data/model/CostoMerma.kt). [kgCosto] son los kg de compra: iguales a [kgGasto] salvo que haya una
 * corrección con pago, que baja el costo pero no los gastos.
 * Redondeo a pesos sin perder ni sumar pesos: se redondea lo acumulado ([kgVendidosAntes] + [kgGasto]) y se resta lo
 * acumulado antes. Así tres ventas de un tercio de $50.000 dan 16.667 + 16.666 + 16.667 = 50.000.
 * [kgVendidosAntes] va en kg de gasto (kg_gasto de las ventas anteriores; si no tienen, kg_costo o sus kg).
 */
fun registroHistorico(
    sublote: SubloteEntity,
    kg: Double,
    contribuciones: Map<Long, Map<Long, Double>>,
    ultimoGastoId: Long,
    kgVendidosAntes: Double = 0.0,
    kgCosto: Double = kg,
    kgGasto: Double = kgCosto,
): RegistroHistorico {
    val p = sublote.pesoInicialKg
    val total = contribuciones[sublote.id].orEmpty().filterKeys { it <= ultimoGastoId }.values.sum()
    val gastos = if (p > 0) Math.round(total * (kgVendidosAntes + kgGasto) / p) - Math.round(total * kgVendidosAntes / p) else 0L
    return RegistroHistorico(sublote.costoKg, gastos, ultimoGastoId, kgCosto, kgGasto)
}

/**
 * Una [VentaRegistrada] por cada sublote vendido (una venta de dos sublotes da dos filas con la misma fecha).
 * - Ventas con costo histórico (versión 6): usan el costo y los gastos guardados al vender. No cambian después.
 * - Ventas anteriores (sin registro): costo actual del sublote y sus gastos en proporción, como se calculaba antes.
 * La venta más nueva (id mayor) va primero: Room guarda solo el día de la venta.
 */
fun ventasRegistradas(
    ventas: List<VentaEntity>,
    detalles: List<VentaSubloteEntity>,
    sublotes: List<SubloteEntity>,
    lotes: List<LoteEntity>,
    clientes: List<ClienteEntity>,
    repartos: List<GastoSubloteEntity>,
    secados: List<SecadoConEnviosFila> = emptyList(),
    gastos: List<GastoEntity> = emptyList(),
): List<VentaRegistrada> {
    val ventaPorId = ventas.associateBy { it.id }
    val subPorId = sublotes.associateBy { it.id }
    val lotePorId = lotes.associateBy { it.id }
    val nombreCliente = clientes.associate { it.id to it.nombre }
    val gastoPorSublote = gastosAcumulados(sublotes, repartos, secados, gastos)
    val costoConMerma = costosConMerma(detalles)
    return detalles.sortedByDescending { it.ventaId }.mapNotNull { d ->
        val venta = ventaPorId[d.ventaId] ?: return@mapNotNull null
        val sub = subPorId[d.subloteId]
        val proporcion = if (sub != null && sub.pesoInicialKg > 0) d.pesoKg / sub.pesoInicialKg else 0.0
        // Costo por kg de esta venta: el costo guardado al vender. Si la venta lleva merma de ajustes (kg_costo mayor
        // que sus kg), sale de su costo en pesos con el redondeo repartido ([costosConMerma]).
        val costoKgVenta = costoConMerma[d.ventaId to d.subloteId]?.let { it / d.pesoKg }
            ?: (d.costoKgRegistrado ?: sub?.costoKg ?: 0L).toDouble()
        val tipo = sub?.let { lotePorId[it.loteId] }?.let { TipoCafe.entries.firstOrNull { t -> t.name == it.tipoCafe } }
        VentaRegistrada(
            fecha = milisAFecha(venta.fecha),
            kgVendidos = d.pesoKg,
            precioVentaKg = d.precioKg.toDouble(),
            precioCompraKg = costoKgVenta,
            gastos = d.gastosRegistrados?.toDouble() ?: ((gastoPorSublote[d.subloteId] ?: 0.0) * proporcion),
            cliente = venta.clienteId?.let { nombreCliente[it] ?: "Cliente no disponible" } ?: "Sin registrar",
            detalle = listOfNotNull(tipo?.let { "Café ${it.etiqueta.lowercase()}" }, kgTexto(d.pesoKg)).joinToString(" · "),
            instante = venta.fecha,
            costoHistorico = d.costoKgRegistrado != null,
            ventaId = venta.id,
        )
    }
}

/**
 * Costo en pesos enteros de cada venta con merma de ajustes ((venta, sublote) → pesos): costo guardado × kg de compra.
 * Igual que los gastos ([registroHistorico]), se redondea lo acumulado del sublote (en orden de venta) y se resta lo
 * acumulado antes, para no perder ni sumar pesos: 3 ventas de 30 kg de un sublote de $1.000.000 que bajó a 90 kg dan
 * 333.333 + 333.334 + 333.333 = 1.000.000. Las ventas sin merma no entran: su costo no cambia.
 */
internal fun costosConMerma(detalles: List<VentaSubloteEntity>): Map<Pair<Long, Long>, Double> {
    val resultado = HashMap<Pair<Long, Long>, Double>()
    detalles.filter { d -> d.costoKgRegistrado != null && d.pesoKg > 0 && d.kgCosto != null && d.kgCosto > d.pesoKg + 1e-9 }
        .groupBy { it.subloteId }
        .forEach { (_, filas) ->
            var acumulado = 0.0
            filas.sortedBy { it.ventaId }.forEach { d ->
                val antes = Math.round(acumulado)
                acumulado += d.costoKgRegistrado!! * d.kgCosto!!
                resultado[d.ventaId to d.subloteId] = (Math.round(acumulado) - antes).toDouble()
            }
        }
    return resultado
}

/**
 * Ajustes (RN-G-30): por cada venta con costo histórico, los gastos de su sublote registrados DESPUÉS de venderla
 * (id mayor que ultimoGastoId) en proporción a los kg vendidos. Se reconocen en la fecha de cada gasto: la venta no
 * cambia y el gasto no se pierde ni se cuenta dos veces.
 */
fun ajustesDeGastos(
    detalles: List<VentaSubloteEntity>,
    sublotes: List<SubloteEntity>,
    repartos: List<GastoSubloteEntity>,
    secados: List<SecadoConEnviosFila>,
    gastos: List<GastoEntity>,
): List<AjusteGasto> {
    val subPorId = sublotes.associateBy { it.id }
    val gastoPorId = gastos.associateBy { it.id }
    val contribuciones = contribucionesDeGastos(sublotes, repartos, secados, gastos)
    return detalles.flatMap { d ->
        val ultimo = d.ultimoGastoId ?: return@flatMap emptyList()
        val sub = subPorId[d.subloteId] ?: return@flatMap emptyList()
        if (sub.pesoInicialKg <= 0) return@flatMap emptyList()
        val proporcion = (d.kgGasto ?: d.kgCosto ?: d.pesoKg) / sub.pesoInicialKg
        contribuciones[sub.id].orEmpty().filterKeys { it > ultimo }.mapNotNull { (gastoId, pesos) ->
            val gasto = gastoPorId[gastoId] ?: return@mapNotNull null
            AjusteGasto(milisAFecha(gasto.fecha), pesos * proporcion)
        }
    }
}

/**
 * Merma de cada secado FINALIZADO, el día que terminó: kg enviados a secar − kg secos que resultaron (los sublotes
 * con ese secado_id). Nunca negativa. Los secados en curso o cancelados no tienen merma.
 * - porcentaje = merma ÷ enviados × 100 (RN-G-25).
 * - pesos = merma × costo por kg del café enviado (RN-G-26; con varios sublotes, su costo promedio por kg enviado).
 *   Es un dato informativo: ese costo ya está en el costo del café seco y no se descuenta otra vez.
 */
fun mermasRegistradas(finalizados: List<SecadoConEnviosFila>, sublotes: List<SubloteEntity>): List<MermaRegistrada> {
    val subPorId = sublotes.associateBy { it.id }
    val secosPorSecado = sublotes.filter { it.secadoId != null }.groupBy { it.secadoId }
    return finalizados.mapNotNull { fila ->
        val fin = fila.secado.fechaFin ?: return@mapNotNull null
        val enviados = fila.envios.sumOf { it.pesoEnviadoKg }
        val secos = secosPorSecado[fila.secado.id].orEmpty().sumOf { it.pesoInicialKg }
        val merma = redondearKg((enviados - secos).coerceAtLeast(0.0))
        val costoEnviado = fila.envios.sumOf { (it.kgCosto ?: it.pesoEnviadoKg) * (subPorId[it.subloteId]?.costoKg ?: 0L) }
        val costoKg = if (enviados > 0) costoEnviado / enviados else 0.0
        MermaRegistrada(
            fecha = milisAFecha(fin),
            kg = merma,
            pesos = merma * costoKg,
            porcentaje = if (enviados > 0) merma / enviados * 100 else 0.0,
        )
    }
}

private fun kgTexto(kg: Double): String {
    val r = redondearKg(kg)
    return (if (r % 1.0 == 0.0) r.toLong().toString() else r.toString().replace('.', ',')) + " kg"
}
