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
import com.cafesmart.app.data.recordatorios.escucharRecordatorios
import com.cafesmart.app.data.recordatorios.gestorRecordatorios
import com.cafesmart.app.data.recordatorios.puedeAlarmaExacta
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.cafesmart.app.viewmodel.recordatorios.diaCercano
import com.cafesmart.app.viewmodel.recordatorios.momentoAtajo
import com.cafesmart.app.viewmodel.recordatorios.momentoSugerido
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import com.cafesmart.app.ui.components.ContinueButton
import com.cafesmart.app.ui.finance.icono
import com.cafesmart.app.ui.theme.SuccessBg
import com.cafesmart.app.ui.theme.SuccessText
import com.cafesmart.app.data.local.CuentaLocal
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Date

// Tarjeta desplegable del detalle del sublote: elegir cuándo, guardar y después editar o eliminar.
@Composable
fun RecordatorioHumedadCard(
    subloteId: Long,
    // Las pruebas lo cambian: el permiso real no se puede quitar sin que Android cierre la app.
    consultarHoraExacta: (Context) -> Boolean = ::puedeAlarmaExacta,
) {
    val context = LocalContext.current
    // Se vuelve a consultar al regresar a la app, por ejemplo desde los ajustes del teléfono.
    var horaExacta by remember { mutableStateOf(consultarHoraExacta(context)) }
    val ciclo = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(ciclo) {
        val oyente = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) horaExacta = consultarHoraExacta(context)
        }
        ciclo.addObserver(oyente)
        onDispose { ciclo.removeObserver(oyente) }
    }
    // De la cuenta con sesión: sus recordatorios y su interruptor de Ajustes.
    val uid = CuentaLocal.uidActual()
    val gestor = remember(uid) { gestorRecordatorios(context, uid) }
    val activas = remember(uid) { PreferenciaNotificacionesLocal(context, uid).activas() }
    var guardado by remember(subloteId) { mutableStateOf(gestor.pendiente(subloteId)?.momento) }
    // Si la alarma suena (o cambia el recordatorio) con esta pantalla abierta, la tarjeta se actualiza sola.
    DisposableEffect(uid, subloteId) {
        val dejarDeEscuchar = escucharRecordatorios(context) { guardado = gestor.pendiente(subloteId)?.momento }
        onDispose { dejarDeEscuchar() }
    }
    // Lo que la persona va eligiendo; no se programa hasta tocar "Guardar".
    var elegido by rememberSaveable(subloteId) { mutableStateOf<Long?>(null) }
    var abierta by rememberSaveable(subloteId) { mutableStateOf(false) }
    var editando by rememberSaveable(subloteId) { mutableStateOf(false) }
    var cambiando by rememberSaveable(subloteId) { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var exito by remember { mutableStateOf<String?>(null) }
    // true cuando el teléfono bloquea los avisos de la app: Android deja de preguntar y hay que ir a sus ajustes.
    var bloqueadas by remember { mutableStateOf(false) }
    val pedirPermiso = rememberPedirPermisoNotificaciones()

    // El mensaje de éxito se ve unos segundos.
    LaunchedEffect(exito) {
        if (exito != null) {
            delay(3000)
            exito = null
        }
    }

    val programado = guardado?.takeIf { activas && it > System.currentTimeMillis() }

    // dias = null abre calendario y reloj; con un atajo solo falta la hora.
    val elegir = { dias: Int? ->
        pedirPermiso { permitido ->
            bloqueadas = !permitido
            if (permitido) {
                val alElegir = { momento: Long ->
                    exito = null
                    if (momento > System.currentTimeMillis()) {
                        elegido = momento
                        error = null
                    } else {
                        elegido = null
                        error = ERROR_MOMENTO_PASADO
                    }
                }
                if (dias == null) {
                    elegirFechaYHora(context, alElegir)
                } else {
                    elegirHora(context) { hora, minuto ->
                        alElegir(momentoAtajo(System.currentTimeMillis(), dias, hora, minuto))
                    }
                }
            }
        }
    }

    val cerrarEdicion = {
        elegido = null
        error = null
        editando = false
        cambiando = false
    }

    Tarjeta {
        // El encabezado abre y cierra el contenido. Cerrado, resume el estado.
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (abierta) "Ocultar" else "Mostrar", role = Role.Button) { abierta = !abierta }
                .testTag("recordatorio_humedad_encabezado"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                EncabezadoSeccion(
                    IconoDetReloj, BorderSelectedSoft, Primary, "Recordatorio de humedad",
                    when {
                        abierta -> "Solo te avisa. Tú decides qué hacer."
                        !activas -> "Notificaciones apagadas"
                        programado != null -> textoMomento(context, programado)
                        else -> "Sin recordatorio"
                    },
                )
            }
            Icon(
                if (abierta) IconoPlegar else IconoDesplegar,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.padding(end = Spacing.s16).size(20.dp),
            )
        }
        if (!abierta) return@Tarjeta
        HorizontalDivider(color = BorderDefault)
        Column(Modifier.fillMaxWidth().padding(Spacing.s16), verticalArrangement = Arrangement.spacedBy(Spacing.s12)) {
            exito?.let {
                Surface(shape = AppShapes.medium, color = SuccessBg, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        it,
                        style = AppTypography.labelField.copy(color = SuccessText),
                        modifier = Modifier.padding(Spacing.s12).testTag("recordatorio_humedad_exito"),
                    )
                }
            }
            // Estado: lo elegido sin guardar, lo guardado o nada.
            val mostrado = elegido ?: programado
            Surface(
                shape = AppShapes.medium,
                color = if (mostrado == null) SurfaceSoft else SurfaceSelected,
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
                        tint = if (mostrado == null) TextSecondary else Primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (activas && mostrado != null) {
                            Text(
                                if (elegido != null) "Sin guardar" else "Recordatorio programado",
                                style = AppTypography.helper,
                            )
                        }
                        Text(
                            when {
                                !activas -> "Notificaciones apagadas"
                                mostrado == null -> "Sin recordatorio"
                                else -> textoMomento(context, mostrado)
                            },
                            style = AppTypography.valueStrong,
                            modifier = Modifier.testTag("recordatorio_humedad_estado"),
                        )
                        if (!activas) Text("Actívalas en Ajustes.", style = AppTypography.helper)
                    }
                }
            }
            if (!activas) return@Column

            // Sin el permiso de alarma exacta el aviso llega igual, pero Android puede retrasarlo (hasta una hora).
            if (!horaExacta && mostrado != null) {
                Text(
                    "Sin el permiso «Alarmas y recordatorios», el aviso puede llegar tarde.",
                    style = AppTypography.helper,
                    modifier = Modifier.testTag("recordatorio_humedad_aviso_hora"),
                )
                BotonRecordatorio("Permitir hora exacta", "recordatorio_humedad_hora_exacta", Modifier.fillMaxWidth()) {
                    abrirPermisoHoraExacta(context)
                }
            }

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

            when {
                // Elegir cuándo (nuevo o cambiando uno guardado) y guardar.
                programado == null || cambiando -> {
                    Text("¿Cuándo te avisamos?", style = AppTypography.labelSection)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                        DIAS_ATAJO.forEach { dias ->
                            BotonRecordatorio(
                                if (dias == 1) "Mañana" else "En $dias días",
                                "recordatorio_humedad_atajo_$dias",
                                Modifier.weight(1f),
                            ) { elegir(dias) }
                        }
                    }
                    BotonRecordatorio("Otra fecha y hora", "recordatorio_humedad_programar", Modifier.fillMaxWidth()) {
                        elegir(null)
                    }
                    ContinueButton(
                        text = "Guardar recordatorio",
                        enabled = elegido != null,
                        modifier = Modifier.fillMaxWidth().testTag("recordatorio_humedad_guardar"),
                        onClick = {
                            val momento = elegido
                            if (momento != null && gestor.programar(subloteId, momento)) {
                                guardado = momento
                                cerrarEdicion()
                                exito = "Recordatorio guardado"
                            } else {
                                elegido = null
                                error = ERROR_MOMENTO_PASADO
                            }
                        },
                    )
                    if (programado != null) BotonTexto("Cancelar", "recordatorio_humedad_cancelar", Primary, cerrarEdicion)
                }
                editando -> {
                    BotonRecordatorio("Cambiar fecha y hora", "recordatorio_humedad_cambiar", Modifier.fillMaxWidth()) {
                        exito = null
                        cambiando = true
                    }
                    BotonTexto("Eliminar recordatorio", "recordatorio_humedad_quitar", ErrorText) {
                        gestor.quitar(subloteId)
                        guardado = null
                        cerrarEdicion()
                        exito = "Recordatorio eliminado"
                    }
                    BotonTexto("Cancelar", "recordatorio_humedad_cancelar", Primary, cerrarEdicion)
                }
                else -> BotonRecordatorio("Editar recordatorio", "recordatorio_humedad_editar", Modifier.fillMaxWidth()) {
                    exito = null
                    editando = true
                }
            }
        }
    }
}

@Composable
private fun BotonTexto(texto: String, tag: String, color: Color, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)) {
        Text(texto, style = AppTypography.buttonLink.copy(color = color))
    }
}

private val IconoDesplegar by lazy { icono("Desplegar", "m6 9 6 6 6-6") }
private val IconoPlegar by lazy { icono("Plegar", "m18 15-6-6-6 6") }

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

// Ajuste "Alarmas y recordatorios" de la app (existe desde Android 12). Al concederlo, el sistema avisa a
// ReprogramarRecordatoriosReceiver y lo ya guardado pasa a hora exacta. Si el teléfono no tiene esa pantalla,
// se abre la ficha de la app.
private fun abrirPermisoHoraExacta(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val paquete = Uri.fromParts("package", context.packageName, null)
    runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, paquete)) }
        .onFailure { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, paquete)) }
}

// "Mañana, 8:00 a. m." o "10 dic 2026, 8:00 a. m."
private fun textoMomento(context: Context, momento: Long): String {
    val dia = diaCercano(System.currentTimeMillis(), momento)
        ?: DateFormat.getMediumDateFormat(context).format(Date(momento))
    return dia + ", " + DateFormat.getTimeFormat(context).format(Date(momento))
}

// Reloj nativo; se abre una hora adelante. Cancelar no elige nada.
private fun elegirHora(context: Context, alElegir: (Int, Int) -> Unit) {
    val sugerido = Calendar.getInstance().apply { timeInMillis = momentoSugerido(System.currentTimeMillis()) }
    TimePickerDialog(context, R.style.Theme_Cafesmart_Selector, { _, hora, minuto ->
        alElegir(hora, minuto)
    }, sugerido.get(Calendar.HOUR_OF_DAY), sugerido.get(Calendar.MINUTE), DateFormat.is24HourFormat(context)).show()
}

// Primero la fecha y luego la hora.
private fun elegirFechaYHora(context: Context, alElegir: (Long) -> Unit) {
    val sugerido = Calendar.getInstance().apply { timeInMillis = momentoSugerido(System.currentTimeMillis()) }
    DatePickerDialog(context, R.style.Theme_Cafesmart_Selector, { _, anio, mes, dia ->
        elegirHora(context) { hora, minuto ->
            val momento = Calendar.getInstance().apply {
                clear()
                set(anio, mes, dia, hora, minuto)
            }
            alElegir(momento.timeInMillis)
        }
    }, sugerido.get(Calendar.YEAR), sugerido.get(Calendar.MONTH), sugerido.get(Calendar.DAY_OF_MONTH)).apply {
        datePicker.minDate = System.currentTimeMillis() - 1000
    }.show()
}
