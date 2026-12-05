package com.cafesmart.app.viewmodel.inventory

import com.cafesmart.app.data.model.EPSILON_KG
import com.cafesmart.app.data.model.FACTOR_RENDIMIENTO_MAX
import com.cafesmart.app.data.model.FACTOR_RENDIMIENTO_MIN
import com.cafesmart.app.data.model.HUMEDAD_MAX_PORCENTAJE
import com.cafesmart.app.data.model.HUMEDAD_MIN_PORCENTAJE
import com.cafesmart.app.data.model.TipoAjuste
import com.cafesmart.app.viewmodel.purchase.formatoDinero
import com.cafesmart.app.viewmodel.purchase.formatoKg

// Reglas de "Ajustar sublote" (Inventario). Son funciones puras para probarlas con JUnit sin Room ni pantalla.
// Los rangos de humedad y factor son los del modelo (HUMEDAD_MIN/MAX_PORCENTAJE, FACTOR_RENDIMIENTO_MIN/MAX):
// Andrés confirmó el 19 nov que los del código son los vigentes (el Figma aún dice 8-14 % y 80-120).

const val MOTIVO_MAX_CARACTERES = 40
private const val ENTEROS_HUMEDAD = 2
private const val DECIMALES_HUMEDAD = 2
private const val DIGITOS_FACTOR = 3

// ---------------- Limpieza de lo que se escribe ----------------

/** Humedad: solo dígitos y una coma decimal (como el peso en Colombia), hasta 2 enteros y 2 decimales. "12,55". */
fun limpiarHumedad(texto: String): String {
    val unificado = texto.replace('.', ',')
    val coma = unificado.indexOf(',')
    val entero = (if (coma == -1) unificado else unificado.substring(0, coma)).filter { it.isDigit() }.take(ENTEROS_HUMEDAD)
    if (coma == -1) return entero
    val decimales = unificado.substring(coma + 1).filter { it.isDigit() }.take(DECIMALES_HUMEDAD)
    return "$entero,$decimales"
}

/** Factor de rendimiento: número entero, hasta 3 dígitos. */
fun limpiarFactor(texto: String): String = texto.filter { it.isDigit() }.take(DIGITOS_FACTOR)

fun limpiarMotivo(texto: String): String = texto.take(MOTIVO_MAX_CARACTERES)

/** "12,5" -> 12.5; null si no es un número ("" o ","). */
fun humedadANumero(texto: String): Double? = texto.replace(',', '.').toDoubleOrNull()

// ---------------- Errores por campo (null = sin error) ----------------

/** Mismo texto que la ayuda de Figma: "No puede ser mayor a 120 kg." */
fun ayudaPesoAjuste(disponibleKg: Double): String = "No puede ser mayor a ${formatoKg(disponibleKg)}."

/**
 * Peso actual (kg, con punto decimal: lo que deja limpiarPeso). Obligatorio: mayor a 0 y sin superar el peso disponible
 * (con la tolerancia de 0.0005 kg del modelo). Con el campo vacío solo hay error si [exigir] es true
 * (al intentar guardar), para no marcar error antes de que la persona escriba.
 */
fun errorPesoAjuste(texto: String, disponibleKg: Double, exigir: Boolean = false): String? {
    if (texto.isBlank()) return if (exigir) "Escribe el peso actual." else null
    val peso = texto.toDoubleOrNull() ?: return "Escribe un peso válido."
    if (peso <= 0.0) return "El peso debe ser mayor a 0 kg."
    if (peso > disponibleKg + EPSILON_KG) return "El peso no puede ser mayor a ${formatoKg(disponibleKg)}."
    return null
}

/** Humedad opcional (con coma decimal): vacía es válida; si se escribe, entre el mínimo y el máximo del modelo. */
fun errorHumedadAjuste(texto: String): String? {
    if (texto.isBlank()) return null
    val humedad = humedadANumero(texto) ?: return "Escribe una humedad válida."
    return if (humedad in HUMEDAD_MIN_PORCENTAJE..HUMEDAD_MAX_PORCENTAJE) null else mensajeRangoHumedad()
}

fun mensajeRangoHumedad(): String = "La humedad debe estar entre ${HUMEDAD_MIN_PORCENTAJE.toInt()} y ${HUMEDAD_MAX_PORCENTAJE.toInt()} %."

/** Factor de rendimiento opcional: vacío es válido; si se escribe, entero entre el mínimo y el máximo del modelo. */
fun errorFactorAjuste(texto: String): String? {
    if (texto.isBlank()) return null
    val factor = texto.toIntOrNull() ?: return "Escribe un factor válido."
    return if (factor in FACTOR_RENDIMIENTO_MIN..FACTOR_RENDIMIENTO_MAX) null
    else "El factor debe estar entre $FACTOR_RENDIMIENTO_MIN y $FACTOR_RENDIMIENTO_MAX."
}

// ---------------- Merma del ajuste ----------------

/** Kg que bajó el peso frente al disponible (3 decimales, nunca negativo). */
fun mermaDelAjusteKg(disponibleKg: Double, nuevoKg: Double): Double =
    (Math.round((disponibleKg - nuevoKg) * 1000.0) / 1000.0).coerceAtLeast(0.0)

/** Kg con 3 decimales (para los textos). */
fun redondearKgAjuste(kg: Double): Double = (Math.round(kg * 1000.0) / 1000.0).coerceAtLeast(0.0)

// ---------------- Tipo de ajuste y costo (ver data/model/CostoMerma.kt) ----------------

/** Pérdida física o corrección de registro, y si en la corrección también se corrigió lo pagado. */
fun tipoAjuste(esCorreccion: Boolean, pagoCorregido: Boolean): TipoAjuste = when {
    !esCorreccion -> TipoAjuste.MERMA
    pagoCorregido -> TipoAjuste.CORRECCION_CON_PAGO
    else -> TipoAjuste.CORRECCION
}

/** Textos de la tarjeta de lo que bajó: título, valor y qué pasa con su costo. */
data class TextoCostoAjuste(val titulo: String, val valor: String, val nota: String)

/**
 * Pérdida física y corrección sin pago valen [bajaKg] × [costoEfectivoKg] (costo por kg antes del ajuste, con la merma
 * anterior ya repartida). Con pago corregido valen [bajaKg] × [precioCompraKg]: es lo que no se pagó.
 * - Pérdida física: es merma; su costo se reparte entre los [quedanKg].
 * - Corrección sin cambio de pago: no es merma, pero lo pagado sigue: su costo también se reparte.
 * - Corrección con pago corregido: esos kg no se pagaron; su costo sale del inventario.
 */
fun textoCostoAjuste(
    tipo: TipoAjuste,
    bajaKg: Double,
    precioCompraKg: Long,
    costoEfectivoKg: Double,
    quedanKg: Double,
): TextoCostoAjuste {
    val valor = formatoDinero(bajaKg * if (tipo.repartirCosto) costoEfectivoKg else precioCompraKg.toDouble())
    val reparto = "Su costo se reparte entre los ${formatoKg(quedanKg)} que quedan."
    return when (tipo) {
        TipoAjuste.MERMA -> TextoCostoAjuste("Merma de este ajuste", valor, reparto)
        TipoAjuste.CORRECCION -> TextoCostoAjuste("Kg corregidos", valor, "No es merma. Lo pagado no cambia: $reparto".replace(": Su", ": su"))
        TipoAjuste.CORRECCION_CON_PAGO -> TextoCostoAjuste("Kg corregidos", valor, "No es merma. Como no se pagaron, su costo sale del inventario.")
    }
}

/** Porcentaje de merma frente al disponible (0 si no había café). */
fun mermaDelAjustePorcentaje(disponibleKg: Double, nuevoKg: Double): Double =
    if (disponibleKg <= 0.0) 0.0 else mermaDelAjusteKg(disponibleKg, nuevoKg) / disponibleKg * 100.0
