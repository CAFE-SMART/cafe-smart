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

// Ventas y merma guardadas en Room, convertidas a lo que usa el Resumen financiero (funciones puras, se prueban
// con JUnit). Integración QA: une Ventas en Room (PR #43) y Secado en Room (PR #46) con el Resumen (PR #48).

/**
 * Una [VentaRegistrada] por cada sublote vendido (una venta de dos sublotes da dos filas con la misma fecha).
 * - precioCompraKg: costo_kg del sublote vendido (para café seco ya trae el costo del verde que se secó).
 * - gastos: los gastos repartidos a ese sublote (gasto_sublote), en proporción a los kg vendidos sobre su peso
 *   inicial. Así, vender todo el sublote suma el gasto completo una sola vez y vender la mitad, la mitad.
 *   Si el sublote vendido salió de un secado, arrastra también (gastosAcumulados) los gastos de los sublotes verdes que
 *   se enviaron a ese secado, en proporción a los kg enviados, y los gastos registrados para el secado (gasto.secado_id
 *   sin reparto). Así el transporte del café verde resta en la utilidad del café seco, una sola vez (RN-G-28).
 *   Los gastos generales no se reparten a las ventas (falta la regla del equipo): siguen en "Gastos del período".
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
    // Room guarda solo el día de la venta (medianoche): con el mismo día, la venta más nueva (id mayor) va primero.
    return detalles.sortedByDescending { it.ventaId }.mapNotNull { d ->
        val venta = ventaPorId[d.ventaId] ?: return@mapNotNull null
        val sub = subPorId[d.subloteId]
        val proporcion = if (sub != null && sub.pesoInicialKg > 0) d.pesoKg / sub.pesoInicialKg else 0.0
        val tipo = sub?.let { lotePorId[it.loteId] }?.let { TipoCafe.entries.firstOrNull { t -> t.name == it.tipoCafe } }
        VentaRegistrada(
            fecha = milisAFecha(venta.fecha),
            kgVendidos = d.pesoKg,
            precioVentaKg = d.precioKg.toDouble(),
            precioCompraKg = (sub?.costoKg ?: 0L).toDouble(),
            gastos = (gastoPorSublote[d.subloteId] ?: 0.0) * proporcion,
            cliente = venta.clienteId?.let { nombreCliente[it] ?: "Cliente no disponible" } ?: "Sin registrar",
            detalle = listOfNotNull(tipo?.let { "Café ${it.etiqueta.lowercase()}" }, kgTexto(d.pesoKg)).joinToString(" · "),
            instante = venta.fecha,
        )
    }
}

/**
 * Gastos de cada sublote en pesos (sobre su peso inicial completo):
 * - directos: su parte de cada gasto repartido (gasto_sublote);
 * - si salió de un secado: la parte de los gastos de cada sublote enviado (sus gastos × kg enviados ÷ su peso inicial),
 *   más los gastos del secado sin reparto, todo dividido entre los sublotes secos según sus kg.
 * Cada peso de gasto queda en un solo lugar: lo que se envió a secar pasa al seco y lo que quedó, al verde.
 */
fun gastosAcumulados(
    sublotes: List<SubloteEntity>,
    repartos: List<GastoSubloteEntity>,
    secados: List<SecadoConEnviosFila>,
    gastos: List<GastoEntity>,
): Map<Long, Double> {
    val subPorId = sublotes.associateBy { it.id }
    val directos = repartos.groupBy { it.subloteId }.mapValues { (_, r) -> r.sumOf { it.montoAsignado }.toDouble() }
    val conReparto = repartos.map { it.gastoId }.toSet()
    val delSecado = gastos.filter { it.secadoId != null && it.id !in conReparto }
        .groupBy { it.secadoId!! }.mapValues { (_, g) -> g.sumOf { it.monto }.toDouble() }
    val enviosPorSecado = secados.associate { it.secado.id to it.envios }
    val secosPorSecado = sublotes.filter { it.secadoId != null }.groupBy { it.secadoId!! }
    val memo = HashMap<Long, Double>()
    fun total(id: Long, visitados: Set<Long>): Double = memo[id] ?: run {
        val sub = subPorId[id]
        var t = directos[id] ?: 0.0
        val secado = sub?.secadoId
        if (sub != null && secado != null && id !in visitados) {
            val kgSecos = secosPorSecado[secado].orEmpty().sumOf { it.pesoInicialKg }
            if (kgSecos > 0) {
                val heredado = enviosPorSecado[secado].orEmpty().sumOf { e ->
                    val origen = subPorId[e.subloteId]
                    if (origen == null || origen.pesoInicialKg <= 0) 0.0
                    else total(origen.id, visitados + id) * (e.pesoEnviadoKg / origen.pesoInicialKg).coerceAtMost(1.0)
                } + (delSecado[secado] ?: 0.0)
                t += heredado * sub.pesoInicialKg / kgSecos
            }
        }
        t.also { memo[id] = it }
    }
    return subPorId.keys.associateWith { total(it, emptySet()) }
}

/**
 * Merma de cada secado FINALIZADO, el día que terminó: kg enviados a secar − kg secos que resultaron
 * (los sublotes con ese secado_id). Nunca negativa. Los secados en curso o cancelados no tienen merma.
 */
fun mermasRegistradas(finalizados: List<SecadoConEnviosFila>, sublotes: List<SubloteEntity>): List<MermaRegistrada> {
    val secosPorSecado = sublotes.filter { it.secadoId != null }.groupBy { it.secadoId }
    return finalizados.mapNotNull { fila ->
        val fin = fila.secado.fechaFin ?: return@mapNotNull null
        val enviados = fila.envios.sumOf { it.pesoEnviadoKg }
        val secos = secosPorSecado[fila.secado.id].orEmpty().sumOf { it.pesoInicialKg }
        MermaRegistrada(milisAFecha(fin), redondearKg((enviados - secos).coerceAtLeast(0.0)))
    }
}

private fun kgTexto(kg: Double): String {
    val r = redondearKg(kg)
    return (if (r % 1.0 == 0.0) r.toLong().toString() else r.toString().replace('.', ',')) + " kg"
}
