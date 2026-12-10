package com.cafesmart.app.data.model

// MOVIMIENTO DEL SUBLOTE (RF-G-26): un renglón de la trazabilidad en "Movimientos del sublote".
// Se arma al leer (no es tabla): compra o secado de origen, ventas, secados enviados, ajustes de peso
// y, según el Figma, los gastos asociados.
//
// - kg: siempre positivo (0 en un gasto). El signo lo dan esOrigen (suma) y el tipo (resta).
// - instanteMillis: sirve para ordenar dentro del mismo día: el día en UTC más la hora local de registro
//   (compra, venta, gasto y ajuste). Los registros antiguos y los secados valen la medianoche UTC.
// - tercero: productor (compra) o cliente (venta); null = "Sin registrar".
// - nota: motivo del ajuste o tipo del gasto (Transporte, Cargue...).
enum class TipoMovimientoSublote { COMPRA, VENTA, SECADO, AJUSTE_PESO, GASTO }

data class MovimientoSublote(
    val tipo: TipoMovimientoSublote,
    val fecha: Fecha,
    val instanteMillis: Long,
    val kg: Double = 0.0,
    val tercero: String? = null,
    val precioKg: Long? = null,
    val montoPesos: Long? = null,
    val nota: String? = null,
    val esOrigen: Boolean = false,
    val enCurso: Boolean = false,
    // Solo en AJUSTE_PESO: pérdida física o corrección de registro (ver CostoMerma.kt).
    val tipoAjuste: TipoAjuste? = null,
) {
    /** true = el café entró al sublote (su origen). */
    val entra: Boolean get() = esOrigen
    /** Los gastos no mueven kg: no cuentan en el resumen ni en la regla de RF-G-26. */
    val muevePeso: Boolean get() = tipo != TipoMovimientoSublote.GASTO
}
