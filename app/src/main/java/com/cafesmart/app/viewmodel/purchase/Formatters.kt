package com.cafesmart.app.viewmodel.purchase

import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.aPesos
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// Formatos: convierten los datos en el texto que muestra la vista (con String.format como en la Guia 1).
// Estan en el ViewModel para que la vista no tenga logica: solo recibe el texto listo.
// Se usa Locale.US para que el resultado sea igual en cualquier celular,
// y luego se cambian los separadores al estilo colombiano.

// 25.0 -> "25 kg"   25.5 -> "25,5 kg"   25.125 -> "25,125 kg" (hasta 3 decimales, sin ceros de sobra)
fun formatoKg(kg: Double): String {
    // Al sumar varios pesos con decimales puede quedar 3.0000000000000004 y se escribiria "3, kg".
    // Se redondea a 3 decimales (1 g) antes de decidir si el numero es entero.
    val redondeado = Math.round(kg * 1000.0) / 1000.0
    // % 1.0 da la parte decimal: si es 0 el numero es entero y no lleva decimales.
    return if (redondeado % 1.0 == 0.0) {
        "${formatoMiles(redondeado.toLong())} kg"
    } else {
        // %.3f deja 3 decimales; trimEnd quita los ceros de sobra; replace pone la coma.
        String.format(Locale.US, "%.3f", redondeado).trimEnd('0').replace('.', ',') + " kg"
    }
}

// 14000 -> "14.000" (separador de miles con punto, como en Colombia)
// %,d agrega separador de miles (coma en Locale.US) y luego se cambia por punto.
fun formatoMiles(valor: Long): String = String.format(Locale.US, "%,d", valor).replace(',', '.')

// Lo que se ve en el campo de precio: "14000" -> "14.000" (el estado guarda solo los digitos)
fun precioEnPantalla(digitos: String): String =
    if (digitos.isEmpty()) "" else formatoMiles(digitos.toLong())

// 350000.0 -> "$ 350.000"
// Redondea al peso más cercano con aPesos() (los .5 suben), la misma regla con la que Room guarda totalPagado.
// Truncar con toLong() mostraba 1 peso menos que lo guardado (10,5 kg x $13.001: $136.510 en vez de $136.511).
fun formatoDinero(valor: Double): String = "$ " + formatoMiles(valor.aPesos())

// ---------------- Fechas (con Calendar, que existe en todas las versiones de Android) ----------------
// La fecha de hoy (fechaDeHoy) esta en PurchaseRules.kt

// private: solo se usa en este archivo.
private val meses = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
)

// "2 de junio de 2026"
// meses[fecha.mes - 1]: las listas empiezan en 0 y enero es el mes 1.
fun formatoFecha(fecha: Fecha): String = "${fecha.dia} de ${meses[fecha.mes - 1]} de ${fecha.anio}"

// "Hoy, 2 de junio de 2026" si es hoy, si no "2 de junio de 2026"
fun formatoFechaLarga(fecha: Fecha, hoy: Fecha): String =
    if (fecha == hoy) "Hoy, ${formatoFecha(fecha)}" else formatoFecha(fecha)

// Abreviaturas de los meses en español de Colombia (con punto, como las escribe CLDR es-CO).
private val mesesCortos = listOf(
    "ene.", "feb.", "mar.", "abr.", "may.", "jun.",
    "jul.", "ago.", "sept.", "oct.", "nov.", "dic."
)

// "Hoy, 12 dic. 2026" si es hoy, si no "12 dic. 2026". Cabe en una línea de la tarjeta de fecha del paso 2 de
// Compras; TalkBack sigue leyendo la fecha larga (formatoFechaLarga).
fun formatoFechaCorta(fecha: Fecha, hoy: Fecha): String {
    val corta = "${fecha.dia} ${mesesCortos[fecha.mes - 1]} ${fecha.anio}"
    return if (fecha == hoy) "Hoy, $corta" else corta
}

// El calendario (DatePicker) de Material trabaja en milisegundos en hora UTC

fun fechaAMilis(fecha: Fecha): Long {
    // Calendario en hora UTC, la misma que usa el DatePicker.
    val calendario = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    // clear() borra la hora para que quede en la medianoche del dia.
    calendario.clear()
    // Calendar cuenta los meses desde 0, por eso se resta 1.
    calendario.set(fecha.anio, fecha.mes - 1, fecha.dia)
    // timeInMillis: la fecha en milisegundos.
    return calendario.timeInMillis
}

/** Conserva el día elegido y agrega la hora local de registro para ordenar operaciones de ese día. */
internal fun fechaDeOperacionAMilis(fecha: Fecha, reloj: Calendar = Calendar.getInstance()): Long =
    fechaAMilis(fecha) +
        reloj.get(Calendar.HOUR_OF_DAY) * 3_600_000L +
        reloj.get(Calendar.MINUTE) * 60_000L +
        reloj.get(Calendar.SECOND) * 1_000L +
        reloj.get(Calendar.MILLISECOND)

fun milisAFecha(millis: Long): Fecha {
    val calendario = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    // Se carga la fecha que entrega el calendario para leer dia, mes y anio.
    calendario.timeInMillis = millis
    return Fecha(
        dia = calendario.get(Calendar.DAY_OF_MONTH),
        mes = calendario.get(Calendar.MONTH) + 1,
        anio = calendario.get(Calendar.YEAR)
    )
}
