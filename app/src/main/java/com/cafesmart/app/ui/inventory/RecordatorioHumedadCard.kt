package com.cafesmart.app.ui.inventory

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.cafesmart.app.R
import com.cafesmart.app.data.recordatorios.gestorRecordatorios
import com.cafesmart.app.data.session.PreferenciaNotificacionesLocal
import com.cafesmart.app.ui.components.AppIcons
import com.cafesmart.app.ui.components.rememberPedirPermisoNotificaciones
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.BorderDefault
import com.cafesmart.app.ui.theme.BorderSelectedSoft
import com.cafesmart.app.ui.theme.ErrorText
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.PrimaryDark
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.ui.theme.SurfaceSelected
import com.cafesmart.app.viewmodel.recordatorios.ERROR_MOMENTO_PASADO
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import com.cafesmart.app.ui.theme.SurfaceCard
import com.cafesmart.app.ui.theme.SurfaceSoft
import com.cafesmart.app.ui.theme.TextSecondary
import com.cafesmart.app.viewmodel.recordatorios.DIAS_ATAJO
import com.cafesmart.app.viewmodel.recordatorios.HORA_ATAJO
import com.cafesmart.app.viewmodel.recordatorios.diaCercano
import com.cafesmart.app.viewmodel.recordatorios.momentoAtajo
import com.cafesmart.app.viewmodel.recordatorios.momentoSugerido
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
    // true cuando el teléfono bloquea los avisos de la app: Android deja de preguntar y hay que ir a sus ajustes.
    var bloqueadas by remember { mutableStateOf(false) }
    val pedirPermiso = rememberPedirPermisoNotificaciones()

    val elegir = {
        pedirPermiso { permitido ->
            bloqueadas = !permitido
            if (permitido) {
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

    val programado = momento?.takeIf { activas && it > System.currentTimeMillis() }
    // Con un aviso ya puesto, las opciones se muestran al tocar "Cambiar".
    var cambiando by remember(subloteId) { mutableStateOf(false) }

    // Programa con un atajo: pide el permiso igual que al elegir la fecha.
    val usarAtajo = { dias: Int ->
        pedirPermiso { permitido ->
            bloqueadas = !permitido
            val elegido = momentoAtajo(System.currentTimeMillis(), dias)
            if (permitido && gestor.programar(subloteId, elegido)) {
                momento = elegido
                error = null
                cambiando = false
            }
        }
    }

    Tarjeta {
        EncabezadoSeccion(
            IconoDetReloj, BorderSelectedSoft, Primary, "Recordatorio de humedad",
            "Solo te avisa. Tú decides qué hacer.",
        )
        HorizontalDivider(color = BorderDefault)
        Column(Modifier.fillMaxWidth().padding(Spacing.s16), verticalArrangement = Arrangement.spacedBy(Spacing.s12)) {
            // Estado actual: resaltado en azul suave cuando hay un aviso puesto.
            Surface(
                shape = AppShapes.medium,
                color = if (programado == null) SurfaceSoft else SurfaceSelected,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(Spacing.s12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
                ) {
                    Icon(
                        AppIcons.Calendar,
                        contentDescription = null,
                        tint = if (programado == null) TextSecondary else Primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (programado != null) Text("Recordatorio programado", style = AppTypography.helper)
                        Text(
                            when {
                                !activas -> "Notificaciones apagadas"
                                programado == null -> "Sin recordatorio"
                                else -> textoMomento(context, programado)
                            },
                            style = AppTypography.valueStrong,
                            modifier = Modifier.testTag("recordatorio_humedad_estado"),
                        )
                        if (!activas) Text("Actívalas en Ajustes.", style = AppTypography.helper)
                    }
                }
            }
            if (activas) {
                error?.let { Text(it, style = AppTypography.helper, color = ErrorText) }
                if (bloqueadas) {
                    Text(
                        "El teléfono tiene bloqueadas las notificaciones de Café Smart.",
                        style = AppTypography.helper,
                        color = ErrorText,
                    )
                    BotonRecordatorio("Abrir ajustes del teléfono", "recordatorio_humedad_ajustes", Modifier.fillMaxWidth()) {
                        abrirAjustesDeAvisos(context)
                    }
                }
                if (programado == null || cambiando) {
                    Text("Avisarme (a las $HORA_ATAJO:00 a. m.)", style = AppTypography.labelSection)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                        DIAS_ATAJO.forEach { dias ->
                            BotonRecordatorio(
                                if (dias == 1) "Mañana" else "En $dias días",
                                "recordatorio_humedad_atajo_$dias",
                                Modifier.weight(1f),
                            ) { usarAtajo(dias) }
                        }
                    }
                    BotonRecordatorio("Otra fecha y hora", "recordatorio_humedad_programar", Modifier.fillMaxWidth()) {
                        elegir()
                        cambiando = false
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                        BotonRecordatorio("Cambiar", "recordatorio_humedad_cambiar", Modifier.weight(1f)) {
                            cambiando = true
                        }
                        TextButton(
                            onClick = {
                                gestor.quitar(subloteId)
                                momento = null
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("recordatorio_humedad_quitar"),
                        ) { Text("Quitar", style = AppTypography.buttonLink.copy(color = ErrorText)) }
                    }
                }
            }
        }
    }
}

// Botón suave azul. El color va explícito porque en este tema el texto de botón por defecto es blanco.
@Composable
private fun BotonRecordatorio(texto: String, tag: String, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = AppShapes.medium,
        border = BorderStroke(1.dp, BorderSelectedSoft),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceCard, contentColor = Primary),
        contentPadding = PaddingValues(horizontal = Spacing.s8),
        modifier = modifier.heightIn(min = 48.dp).testTag(tag),
    ) { Text(texto, style = AppTypography.buttonLink) }
}

// Pantalla de notificaciones de la app en el teléfono (antes de Android 8, la ficha de la app).
private fun abrirAjustesDeAvisos(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    }
    context.startActivity(intent)
}

// "Mañana, 8:00 a. m." o "10 dic 2026, 8:00 a. m."
private fun textoMomento(context: Context, momento: Long): String {
    val dia = diaCercano(System.currentTimeMillis(), momento)
        ?: DateFormat.getMediumDateFormat(context).format(Date(momento))
    return dia + ", " + DateFormat.getTimeFormat(context).format(Date(momento))
}

// Primero la fecha y luego la hora, con los diálogos nativos. Cancelar cualquiera no programa nada.
private fun elegirMomento(context: Context, alElegir: (Long) -> Unit) {
    val hoy = Calendar.getInstance().apply { timeInMillis = momentoSugerido(System.currentTimeMillis()) }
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
