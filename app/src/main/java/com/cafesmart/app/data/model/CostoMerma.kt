package com.cafesmart.app.data.model

// COSTO CON MERMA DE AJUSTES (ampliación de reglas de negocio, 5 dic 2026, tarjeta #87 / PR #58).
//
// Igual que en el secado (RN-G-26), el costo del café que se pierde en bodega no desaparece: se reparte entre los kg
// que quedan y se reconoce cuando ese café se vende (o se envía a secar). Así una compra de 100 kg a $ 10.000 que
// baja a 90 kg y se vende completa cuesta $ 1.000.000, no $ 900.000.
//
// Se lleva en "kg de compra": cuántos kg de los que se compraron (al costo original costoKg) representa lo que queda.
// - kgCostoPendiente = peso inicial − kg de compra de las ventas − kg de compra enviados a secar (sin cancelar)
//   − kg de compra que salieron por una corrección en la que también se corrigió el pago.
// - Sin ajustes, kgCostoPendiente es igual al peso disponible: nada cambia para los sublotes sin ajustes.
// - Cada venta y cada envío a secado guarda sus kg de compra al hacerse (costo histórico): un ajuste posterior no
//   cambia una venta ya confirmada.
// El costo por kg original (costoKg) nunca se modifica: queda como precio de compra para la trazabilidad.

/** Tipo de ajuste de peso. Solo cambia cómo se trata el costo de los kg que bajan. */
enum class TipoAjuste(val etiqueta: String) {
    /** Pérdida física (almacenamiento, manipulación, evaporación): su costo se reparte en lo que queda. */
    MERMA("Pérdida física"),

    /** El peso estaba mal anotado, pero lo pagado no cambió: no es merma; su costo se reparte en lo que queda. */
    CORRECCION("Corrección de registro"),

    /** El peso estaba mal anotado y lo pagado también se corrigió: esos kg nunca se pagaron; su costo sale. */
    CORRECCION_CON_PAGO("Corrección de registro y de pago");

    /** true si el costo de los kg que bajan se queda en el sublote (se reparte entre los kg que quedan). */
    val repartirCosto: Boolean get() = this != CORRECCION_CON_PAGO

    companion object {
        /** Lo guardado en Room ("MERMA"); un texto desconocido se trata como merma, que nunca borra costo. */
        fun deTexto(texto: String?): TipoAjuste = entries.firstOrNull { it.name == texto } ?: MERMA
    }
}

/**
 * Kg de compra que representan [kg] del sublote ahora.
 * - Sin dato de kg pendientes ([kgCostoPendiente] null, el sublote no tiene ajustes que bajen el peso), sin café
 *   disponible o sin costo por repartir: los mismos [kg].
 * - Si se lleva todo lo disponible: todo lo pendiente (sin ruido de decimales).
 * - Si no: [kg] × pendiente ÷ disponible. Nunca menos que [kg]: un ajuste no puede abaratar el café.
 *
 * Caso especial "se perdió todo": un ajuste exige un peso mayor a 0 (regla del #58), así que el disponible nunca
 * llega a 0 por un ajuste; si llegara, no hay kg entre los cuales repartir y se devuelven los mismos [kg].
 */
fun kgDeCompra(kg: Double, kgCostoPendiente: Double?, disponibleKg: Double): Double {
    if (kgCostoPendiente == null || disponibleKg <= EPSILON_KG || kgCostoPendiente <= disponibleKg) return kg
    if (kotlin.math.abs(kg - disponibleKg) <= EPSILON_KG) return kgCostoPendiente
    return kg * kgCostoPendiente / disponibleKg
}

/** Costo efectivo por kg (pesos, con decimales): el costo original por los kg de compra que representa cada kg. */
fun costoEfectivoKg(costoKg: Long, kgCostoPendiente: Double?, disponibleKg: Double): Double =
    if (kgCostoPendiente == null || disponibleKg <= EPSILON_KG || kgCostoPendiente <= disponibleKg) costoKg.toDouble()
    else costoKg * kgCostoPendiente / disponibleKg

/**
 * Kg de compra que salen con un ajuste de [anteriorKg] a [nuevoKg]: 0 si el costo se reparte (merma o corrección
 * sin cambio de pago); si el pago también se corrigió, los kg de compra de lo que bajó (salen al costo vigente).
 */
fun kgDeCompraQueSalen(tipo: TipoAjuste, anteriorKg: Double, nuevoKg: Double, kgCostoPendiente: Double?): Double {
    val baja = (anteriorKg - nuevoKg).coerceAtLeast(0.0)
    if (tipo.repartirCosto || baja <= 0.0) return 0.0
    return kgDeCompra(baja, kgCostoPendiente, anteriorKg)
}
