package com.cafesmart.app.data.model

// AJUSTE DE SUBLOTE: un registro de "Ajustar sublote". Guarda el peso antes y después, y la humedad y el factor
// si se midieron en ese momento. Movimientos del sublote muestra estos registros.
// Si solo se midió humedad, pesoNuevoKg == pesoAnteriorKg y la merma es 0.
data class AjusteSublote(
    val id: Long = 0,
    val subloteId: Long,
    val pesoAnteriorKg: Double,
    val pesoNuevoKg: Double,
    val humedadPorcentaje: Double? = null,
    val factorRendimiento: Int? = null,
    val motivo: String? = null,
    val fechaMillis: Long,
) {
    // Lo que bajó el peso en este ajuste (kg), redondeado a 3 decimales; nunca negativo.
    val mermaKg: Double get() = (Math.round((pesoAnteriorKg - pesoNuevoKg) * 1000.0) / 1000.0).coerceAtLeast(0.0)
}
