package com.cafesmart.app.data.model

// AJUSTE DE SUBLOTE: un registro de "Ajustar sublote". Guarda el peso antes y después, y la humedad y el factor
// si se midieron en ese momento. Movimientos del sublote muestra estos registros.
// Si solo se midió humedad, pesoNuevoKg == pesoAnteriorKg y la merma es 0.
// tipo: pérdida física (merma) o corrección de registro (con o sin corrección del pago); ver CostoMerma.kt.
// kgCosto: kg de compra que salieron con el ajuste (solo en CORRECCION_CON_PAGO; si no, 0).
data class AjusteSublote(
    val id: Long = 0,
    val subloteId: Long,
    val pesoAnteriorKg: Double,
    val pesoNuevoKg: Double,
    val humedadPorcentaje: Double? = null,
    val factorRendimiento: Int? = null,
    val motivo: String? = null,
    val fechaMillis: Long,
    val tipo: TipoAjuste = TipoAjuste.MERMA,
    val kgCosto: Double = 0.0,
) {
    // Lo que bajó el peso en este ajuste (kg), redondeado a 3 decimales; nunca negativo.
    val mermaKg: Double get() = (Math.round((pesoAnteriorKg - pesoNuevoKg) * 1000.0) / 1000.0).coerceAtLeast(0.0)

    // true si es una pérdida física de café (merma). Una corrección de registro no es merma.
    val esMermaFisica: Boolean get() = tipo == TipoAjuste.MERMA && mermaKg > 0.0
}
