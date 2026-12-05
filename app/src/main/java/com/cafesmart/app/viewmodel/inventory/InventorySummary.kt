package com.cafesmart.app.viewmodel.inventory

import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.viewmodel.purchase.formatoKg
import java.util.Locale
import kotlin.math.roundToInt

// Lógica de la pantalla Inventario (resumen). Son funciones puras: reciben los lotes con sus sublotes
// (el modelo de data/model) y devuelven lo que la vista muestra, ya calculado y con el texto listo.
// Hoy los lotes vienen de datos de ejemplo; cuando exista Room solo cambia de dónde salen.

// Kilos que pesa un bulto. Valor inicial definido en el ERS (RF-G-29 y parámetros generales): 40,7 kg.
// Con él salen las cifras del Figma (834 kg = 20,5 bultos, 290 kg = 7,1 bultos, 521 kg = 12,8 bultos...).
// Es solo el valor inicial: cada negocio lo cambia en Ajustes → Capacidad de bodega y las funciones de abajo
// reciben el peso configurado como parámetro.
const val KG_POR_BULTO = 40.7

// Orden de los tipos en pantalla (Figma: Verde, Seco, Trillado, Pasilla). No es el orden del enum TipoCafe.
val TIPOS_EN_INVENTARIO: List<TipoCafe> =
    listOf(TipoCafe.VERDE, TipoCafe.SECO, TipoCafe.TRILLADO, TipoCafe.PASILLA)

// Convierte el nombre que llega en la ruta (por ejemplo "VERDE") en un tipo de café de la pantalla.
// Devuelve null si el nombre no existe, para que quien navega no muestre un tipo equivocado.
fun tipoCafeDesdeRuta(nombre: String?): TipoCafe? = TIPOS_EN_INVENTARIO.firstOrNull { it.name == nombre }

// Opciones del botón "Más reciente" de la lista.
enum class OrdenInventario(val etiqueta: String) {
    MAS_RECIENTE("Más reciente"),
    MAS_ANTIGUO("Más antiguo")
}

// Una fila de la lista: un tipo de café con lo que hay en bodega.
// ultimoIngreso es la fecha del sublote más reciente (null si el tipo no tiene sublotes con café).
data class ResumenTipo(
    val tipo: TipoCafe,
    val pesoKg: Double,
    val cantidadSublotes: Int,
    val ultimoIngreso: Fecha?
)

// Todo lo que muestra la pantalla: el total, la capacidad de la bodega y la lista por tipo.
data class ResumenInventario(
    val totalKg: Double,
    val capacidadKg: Double,
    val ocupacion: OcupacionBodega,
    val tipos: List<ResumenTipo>,
    // Kilos de un bulto (Ajustes → Capacidad de bodega); sin configurar vale el inicial, 40,7.
    val pesoBultoKg: Double = KG_POR_BULTO,
) {
    // Vacío = ningún tipo tiene sublotes con café (los agotados no cuentan).
    val estaVacio: Boolean get() = tipos.all { it.cantidadSublotes == 0 }
}

// Agrupa los lotes por tipo de café. Solo cuentan los sublotes con existencia (LoteConSublotes ya lo filtra).
fun resumirInventario(
    lotes: List<LoteConSublotes>,
    capacidadKg: Double,
    orden: OrdenInventario = OrdenInventario.MAS_RECIENTE,
    pesoBultoKg: Double = KG_POR_BULTO,
): ResumenInventario {
    val tipos = TIPOS_EN_INVENTARIO.map { tipo ->
        val sublotes = lotes
            .filter { it.lote.tipoCafe == tipo }
            .flatMap { it.sublotesConExistencia }
        ResumenTipo(
            tipo = tipo,
            pesoKg = redondearKg(sublotes.sumOf { it.pesoDisponibleKg }),
            cantidadSublotes = sublotes.size,
            ultimoIngreso = sublotes.map { it.fechaIngreso }.maxByOrNull { it.clave() }
        )
    }
    val totalKg = redondearKg(tipos.sumOf { it.pesoKg })
    return ResumenInventario(
        totalKg = totalKg,
        capacidadKg = capacidadKg,
        ocupacion = calcularOcupacionBodega(totalKg, capacidadKg),
        tipos = ordenarTipos(tipos, orden),
        pesoBultoKg = pesoBultoKg,
    )
}

// Ordena por la fecha del último ingreso. Los tipos sin café van siempre al final.
// El orden es estable: si dos tipos empatan, "Más reciente" usa TIPOS_EN_INVENTARIO y "Más antiguo" el inverso.
fun ordenarTipos(tipos: List<ResumenTipo>, orden: OrdenInventario): List<ResumenTipo> {
    val (conCafe, sinCafe) = tipos.partition { it.ultimoIngreso != null }
    val ordenados = when (orden) {
        OrdenInventario.MAS_RECIENTE -> conCafe.sortedByDescending { it.ultimoIngreso?.clave() ?: 0 }
        // La lista de "Más reciente" al revés, para que los empates de fecha también cambien de orden.
        OrdenInventario.MAS_ANTIGUO -> conCafe.sortedByDescending { it.ultimoIngreso?.clave() ?: 0 }.reversed()
    }
    return ordenados + sinCafe
}

// Los pesos tienen hasta 3 decimales, pero al sumar varios Double puede quedar 289.99999999.
// Se redondea a 3 decimales (1 g) para que el total y su texto salgan limpios.
fun redondearKg(kg: Double): Double = Math.round(kg * 1000.0) / 1000.0

// Fecha como número para compararla: 2026-11-03 -> 20261103. (internal: también la usa InventoryLists.kt)
internal fun Fecha.clave(): Int = anio * 10_000 + mes * 100 + dia

// ---------------- Textos que muestra la pantalla ----------------

fun kgABultos(kg: Double, pesoBultoKg: Double = KG_POR_BULTO): Double = kg / pesoBultoKg

// 290.0 -> "7,1 bultos"
fun formatoBultos(kg: Double, pesoBultoKg: Double = KG_POR_BULTO): String =
    String.format(Locale.US, "%.1f", kgABultos(kg, pesoBultoKg)).replace('.', ',') + " bultos"

// 290.0 -> "290 kg · 7,1 bultos"
fun detallePeso(kg: Double, pesoBultoKg: Double = KG_POR_BULTO): String =
    "${formatoKg(kg)} · ${formatoBultos(kg, pesoBultoKg)}"

// 0 -> "Sin sublotes", 1 -> "1 sublote", 4 -> "4 sublotes"
fun formatoSublotes(cantidad: Int): String = when (cantidad) {
    0 -> "Sin sublotes"
    1 -> "1 sublote"
    else -> "$cantidad sublotes"
}

// 27.8 -> "28%" (puede pasar de 100 si la bodega está sobrepasada)
fun formatoPorcentaje(porcentaje: Double): String = "${porcentaje.roundToInt()}%"

// Lo que dibuja el anillo de Inventario: el porcentaje real topado en 100. El estado (rojo, "Capacidad crítica")
// sigue saliendo del porcentaje real de OcupacionBodega, que no se toca.
fun porcentajeVisible(porcentaje: Double): Double = if (porcentaje.isNaN()) 0.0 else porcentaje.coerceIn(0.0, 100.0)

// Kg por encima de la capacidad; 0 si no se supera o si la capacidad no está configurada (sin dividir por cero).
fun kgExcedidos(totalKg: Double, capacidadKg: Double): Double =
    if (capacidadKg <= 0.0) 0.0 else (totalKg - capacidadKg).coerceAtLeast(0.0)

// 460 kg en 300 -> "Capacidad excedida en 160 kg"; null si no hay exceso real. Texto propuesto.
fun mensajeExcesoCapacidad(totalKg: Double, capacidadKg: Double): String? {
    val exceso = kgExcedidos(totalKg, capacidadKg)
    // Menos de 1 g es ruido de la suma de decimales, no un exceso.
    return if (exceso < 0.001) null else "Capacidad excedida en ${formatoKg(exceso)}"
}

// Texto junto al punto de color. Figma solo trae "Capacidad normal"; los otros dos son propuesta.
fun etiquetaEstadoBodega(estado: EstadoBodega): String = when (estado) {
    EstadoBodega.NORMAL -> "Capacidad normal"
    EstadoBodega.ADVERTENCIA -> "Capacidad alta"
    EstadoBodega.CRITICA -> "Capacidad crítica"
    EstadoBodega.SIN_CAPACIDAD -> MENSAJE_CAPACIDAD_NO_CONFIGURADA
}
