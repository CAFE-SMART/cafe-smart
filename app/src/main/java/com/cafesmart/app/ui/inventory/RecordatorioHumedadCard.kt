package com.cafesmart.app.ui.inventory

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.dp
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.BorderField
import com.cafesmart.app.ui.theme.PrimaryDark
import com.cafesmart.app.ui.theme.SurfaceCard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.cafesmart.app.R
import com.cafesmart.app.data.recordatorios.gestorRecordatorios
import com.cafesmart.app.data.session.PreferenciaNotificacionesLocal
import com.cafesmart.app.ui.components.rememberPedirPermisoNotificaciones
import com.cafesmart.app.ui.theme.BorderDefault
import com.cafesmart.app.ui.theme.BorderSelectedSoft
import com.cafesmart.app.ui.theme.ErrorText
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.viewmodel.recordatorios.ERROR_MOMENTO_PASADO
import java.util.Calendar
import java.util.Date

// Tarjeta del detalle del sublote: programar, cambiar o quitar el recordatorio de revisar la humedad.
@Composable
fun RecordatorioHumedadCard(subloteId: Long) {
    val context = LocalContext.current
    val gestor = remember { gestorRecordatorios(context) }
    val activas = remember { PreferenciaNotificacionesLocal(context).activas() }
    var momento by remember(subloteId) { mutableStateOf(gestor.pendiente(subloteId)?.momento) }
    var error by remember { mutableStateOf<String?>(null) }
    val pedirPermiso = rememberPedirPermisoNotificaciones()

    val elegir = {
        pedirPermiso { permitido ->
            if (!permitido) {
                error = "Permite las notificaciones de Café Smart en los ajustes del teléfono."
            } else {
                elegirMomento(context) { elegido ->
                    if (gestor.programar(subloteId, elegido)) {
                        momento = elegido
                        error = null
                    } else {
                        error = ERROR_MOMENTO_PASADO
                    }
                }
            }
        }
    }

    Tarjeta {
        EncabezadoSeccion(
            IconoDetReloj, BorderSelectedSoft, Primary, "Recordatorio de humedad",
            "Solo te avisa. Tú decides qué hacer.",
        )
        HorizontalDivider(color = BorderDefault)
        Column(Modifier.fillMaxWidth().padding(Spacing.s16), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            val programado = momento?.takeIf { it > System.currentTimeMillis() }
            Text(
                when {
                    !activas -> "Las notificaciones están apagadas. Actívalas en Ajustes."
                    programado == null -> "Sin recordatorio programado."
                    else -> "Te avisaremos el " + textoMomento(context, programado)
                },
                style = AppTypography.bodyMd,
                modifier = Modifier.testTag("recordatorio_humedad_estado"),
            )
            error?.let { Text(it, style = AppTypography.helper, color = ErrorText) }
            if (activas) {
                BotonRecordatorio(
                    if (programado == null) "Programar recordatorio" else "Cambiar fecha y hora",
                    "recordatorio_humedad_programar", elegir,
                )
                if (programado != null) {
                    BotonRecordatorio("Quitar recordatorio", "recordatorio_humedad_quitar", {
                        gestor.quitar(subloteId)
                        momento = null
                    })
                }
            }
        }
    }
}

// Con color explícito: en este tema el texto de botón por defecto es blanco y no se vería sobre la tarjeta.
@Composable
private fun BotonRecordatorio(texto: String, tag: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = AppShapes.medium,
        border = BorderStroke(1.5.dp, BorderField),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceCard, contentColor = PrimaryDark),
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag(tag),
    ) { Text(texto, style = AppTypography.buttonLink.copy(color = PrimaryDark)) }
}

private fun textoMomento(context: Context, momento: Long): String =
    DateFormat.getMediumDateFormat(context).format(Date(momento)) + ", " +
        DateFormat.getTimeFormat(context).format(Date(momento))

// Primero la fecha y luego la hora, con los diálogos nativos. Cancelar cualquiera no programa nada.
private fun elegirMomento(context: Context, alElegir: (Long) -> Unit) {
    val hoy = Calendar.getInstance()
    DatePickerDialog(context, R.style.Theme_Cafesmart_Selector, { _, anio, mes, dia ->
        TimePickerDialog(context, R.style.Theme_Cafesmart_Selector, { _, hora, minuto ->
            val elegido = Calendar.getInstance().apply {
                clear()
                set(anio, mes, dia, hora, minuto)
            }
            alElegir(elegido.timeInMillis)
        }, hoy.get(Calendar.HOUR_OF_DAY), hoy.get(Calendar.MINUTE), DateFormat.is24HourFormat(context)).show()
    }, hoy.get(Calendar.YEAR), hoy.get(Calendar.MONTH), hoy.get(Calendar.DAY_OF_MONTH)).apply {
        datePicker.minDate = System.currentTimeMillis() - 1000
    }.show()
}
