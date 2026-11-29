package com.cafesmart.app.viewmodel.gastos

import com.cafesmart.app.data.model.Gasto
import com.cafesmart.app.data.model.SecadoConDetalle
import com.cafesmart.app.viewmodel.purchase.formatoFecha
import com.cafesmart.app.viewmodel.purchase.formatoKg

// Lo que el formulario de gastos necesita saber del secado cuando se abre desde "Finalizar secado".
// Funciones puras (sin Compose ni Android) para probarlas con JUnit.

/**
 * La tarjeta "Este gasto aplica a": [titulo] "Secado del 3 de junio" y [detalle] "4 sublotes · 290 kg".
 * [kgTexto] ("290 kg") también arma el ejemplo de la descripción.
 */
data class ResumenSecadoGasto(
    val secadoId: Long,
    val titulo: String,
    val detalle: String,
    val kgTexto: String,
)

/** La tarjeta del secado: su fecha de inicio (sin el año, como en Figma), cuántos sublotes se enviaron y los kg enviados. */
fun SecadoConDetalle.paraGasto(): ResumenSecadoGasto {
    val inicio = secado.fechaInicio
    val sublotes = enviados.size
    val kg = formatoKg(pesoEnviadoKg)
    return ResumenSecadoGasto(
        secadoId = secado.id,
        titulo = "Secado del ${formatoFecha(inicio).removeSuffix(" de ${inicio.anio}")}",
        detalle = "${if (sublotes == 1) "1 sublote" else "$sublotes sublotes"} · $kg",
        kgTexto = kg,
    )
}

/** Suma de los gastos guardados de ese secado, o null si no tiene ninguno (la pantalla no muestra la línea). */
fun totalGastosDelSecado(gastos: List<Gasto>, secadoId: Long?): Long? {
    if (secadoId == null) return null
    return gastos.filter { it.secadoId == secadoId }.sumOf { it.monto }.takeIf { it > 0 }
}
