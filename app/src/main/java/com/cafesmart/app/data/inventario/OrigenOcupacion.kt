package com.cafesmart.app.data.inventario

// De dónde salen los kilos que hay hoy en la bodega (la ocupación). Lo usan Capacidad de bodega (para no dejar
// una capacidad menor al café guardado) y los avisos de Compras. La versión real es OrigenOcupacionRoom (suma del
// peso disponible de los sublotes en Room).

fun interface OrigenOcupacion {
    /** Kilos de café disponibles en este momento, sumando todos los sublotes. */
    suspend fun kgOcupados(): Double
}
