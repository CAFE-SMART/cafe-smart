package com.cafesmart.app.data.model

import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.viewmodel.drying.calcularMermaPorcentaje

// SECADO: proceso que convierte café verde en café seco.
// Aunque no aparecía explicitamente en la tarea de Trello, decidí colocarla para explicar de dónde sale el café seco y
// aprovechar que la app ya tiene calcularMermaPorcentaje.
//
// Cómo funciona:
//  - Se envían kg de uno o varios sublotes verdes (SecadoSublote) y se les resta a su pesoDisponibleKg.
//  - Al finalizar se crean sublotes SECOS (uno por calidad: bueno, regular, malo) con secadoId = este secado.
//  - La merma NO se guarda: = kg enviados - kg secos obtenidos (ver SecadoConDetalle).
data class Secado(
    val id: Long = 0,
    val fechaInicio: Fecha,
    val fechaFin: Fecha? = null,             // null mientras está EN_CURSO
    val estado: EstadoSecado = EstadoSecado.EN_CURSO,
    val factorRendimiento: Int? = null       // entre 70 y 140 (Paso 5)
) {
    init {
        require(estado != EstadoSecado.EN_CURSO || fechaFin == null) {
            "un secado EN_CURSO no puede tener fechaFin"
        }
        factorRendimiento?.let {
            require(it in FACTOR_RENDIMIENTO_MIN..FACTOR_RENDIMIENTO_MAX) {
                "factor de rendimiento debe estar entre $FACTOR_RENDIMIENTO_MIN y $FACTOR_RENDIMIENTO_MAX"
            }
        }
    }
}

// Tabla intermedia Secado <-> Sublote: cuántos kg de cada sublote verde se enviaron a secar.
// Llave primaria: (secadoId, subloteId).
// kgCosto: kg de compra que representan los kg enviados (merma de ajustes repartida, ver CostoMerma.kt); null = los
// mismos kg enviados. kgGasto: lo mismo para los gastos; null = kgCosto.
data class SecadoSublote(
    val secadoId: Long,
    val subloteId: Long,
    val pesoEnviadoKg: Double,
    val kgCosto: Double? = null,
    val kgGasto: Double? = null
) {
    init {
        require(pesoEnviadoKg > 0) { "pesoEnviadoKg debe ser mayor a 0" }
    }

    // Kg de compra que se llevan su costo al café seco.
    val kgDeCompra: Double get() = kgCosto ?: pesoEnviadoKg
}

// Un sublote enviado a secar, junto con el sublote (para conocer su costo por kg).
data class EnvioSecado(
    val envio: SecadoSublote,
    val sublote: Sublote
)

// Secado con sus kg enviados y los sublotes secos que resultaron. Reproduce las cifras del Paso 5/6:
// 290 kg enviados, 270 kg secos -> merma 20 kg (6,9 %), valor de la merma $ 280.000.
data class SecadoConDetalle(
    val secado: Secado,
    val enviados: List<EnvioSecado>,
    val resultantes: List<Sublote>
) {
    val pesoEnviadoKg: Double get() = enviados.sumOf { it.envio.pesoEnviadoKg }
    val pesoSecoKg: Double get() = resultantes.sumOf { it.pesoInicialKg }
    val mermaKg: Double get() = pesoEnviadoKg - pesoSecoKg

    // Usa la misma fórmula que el resto de la app (calcularMermaPorcentaje). Sin kg enviados no hay
    // merma que calcular y devuelve 0.0 (calcularMermaPorcentaje exige kgInicial > 0).
    val mermaPorcentaje: Double
        get() = if (pesoEnviadoKg > 0) calcularMermaPorcentaje(pesoEnviadoKg, pesoSecoKg) else 0.0

    // Merma en pesos: kg perdidos x costo promedio por kg del café que se envió (promedio ponderado por kg).
    val valorMerma: Long
        get() {
            if (pesoEnviadoKg <= 0) return 0
            val costoPromedioKg = enviados.sumOf { it.envio.kgDeCompra * it.sublote.costoKg } / pesoEnviadoKg
            return (mermaKg * costoPromedioKg).aPesos()
        }
}
