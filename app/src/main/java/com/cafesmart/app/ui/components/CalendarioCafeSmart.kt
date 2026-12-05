package com.cafesmart.app.ui.components

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import com.cafesmart.app.viewmodel.purchase.milisAFecha

// El único calendario de la app (Compras, Ventas, Ventas desde Detalles, Secado y Gastos). Es el de Material que ya
// usaban Compras y Ventas: mismo diseño, tipografía del tema y botones "Cancelar" / "Aceptar".
//
// Fechas sin zona horaria: el calendario de Material trabaja en milisegundos UTC y fechaAMilis/milisAFecha convierten
// en UTC, así el día elegido es el mismo que se guarda (no se corre un día en Colombia, UTC-5).
// Las reglas de cada módulo siguen en su ViewModel; aquí solo se apagan los días fuera de [fechaMinima]..[fechaMaxima]
// cuando el módulo los pasa (por ejemplo, sin fechas futuras). Cancelar o tocar fuera no cambia nada.

/** Calendario con [Fecha] (día, mes y año). [onAceptar] solo se llama al pulsar "Aceptar" con un día elegido. */
@Composable
fun CalendarioCafeSmart(
    fecha: Fecha,
    onAceptar: (Fecha) -> Unit,
    onCerrar: () -> Unit,
    fechaMinima: Fecha? = null,
    fechaMaxima: Fecha? = null,
) {
    CalendarioCafeSmart(
        fechaMilis = fechaAMilis(fecha),
        onFechaChange = { onAceptar(milisAFecha(it)) },
        onCerrar = onCerrar,
        fechaMinima = fechaMinima,
        fechaMaxima = fechaMaxima,
    )
}

/** La misma, para las pantallas cuyo ViewModel recibe milisegundos (Compras, Ventas y Secado). */
@Composable
fun CalendarioCafeSmart(
    fechaMilis: Long,
    onFechaChange: (Long) -> Unit,
    onCerrar: () -> Unit,
    fechaMinima: Fecha? = null,
    fechaMaxima: Fecha? = null,
) {
    // El tema del proyecto fija colores en estos estilos (labelLarge es blanco, para botones azules).
    // El calendario los usa sobre fondo claro, así que aquí se quitan esos colores
    // para que Material use el color correcto de cada elemento y todo se vea.
    val tipografia = MaterialTheme.typography
    val tipografiaSinColor = tipografia.copy(
        labelLarge = tipografia.labelLarge.copy(color = Color.Unspecified),
        bodyLarge = tipografia.bodyLarge.copy(color = Color.Unspecified),
        bodyMedium = tipografia.bodyMedium.copy(color = Color.Unspecified),
        titleLarge = tipografia.titleLarge.copy(color = Color.Unspecified),
        titleMedium = tipografia.titleMedium.copy(color = Color.Unspecified)
    )
    val minimo = fechaMinima?.let(::fechaAMilis)
    val maximo = fechaMaxima?.let(::fechaAMilis)
    val permitidas = remember(minimo, maximo) { diasPermitidos(minimo, maximo) }

    MaterialTheme(typography = tipografiaSinColor) {
        // Abre el calendario en la fecha que ya tiene el formulario (también la de un borrador recuperado).
        val estadoCalendario = rememberDatePickerState(initialSelectedDateMillis = fechaMilis, selectableDates = permitidas)
        DatePickerDialog(
            // Se cierra al tocar por fuera del calendario.
            onDismissRequest = onCerrar,
            confirmButton = {
                TextButton(
                    onClick = {
                        // selectedDateMillis es null si no hay un día elegido.
                        estadoCalendario.selectedDateMillis?.let(onFechaChange)
                        onCerrar()
                    },
                    modifier = Modifier.testTag("calendario_aceptar")
                ) { Text(text = "Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = onCerrar, modifier = Modifier.testTag("calendario_cancelar")) { Text(text = "Cancelar") }
            }
        ) {
            DatePicker(state = estadoCalendario)
        }
    }
}

/** Días que se pueden tocar: entre [minimo] y [maximo] (milisegundos UTC a medianoche), ambos incluidos. */
internal fun diasPermitidos(minimo: Long?, maximo: Long?): SelectableDates = object : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
        (minimo == null || utcTimeMillis >= minimo) && (maximo == null || utcTimeMillis <= maximo)

    override fun isSelectableYear(year: Int): Boolean {
        val desde = minimo?.let { milisAFecha(it).anio } ?: Int.MIN_VALUE
        val hasta = maximo?.let { milisAFecha(it).anio } ?: Int.MAX_VALUE
        return year in desde..hasta
    }
}
