package com.cafesmart.app.ui.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cafesmart.app.data.inventario.AjusteSubloteRepository
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.ui.components.AppTextField
import com.cafesmart.app.ui.components.EncabezadoPantalla
import com.cafesmart.app.ui.components.EtiquetaCalidad
import com.cafesmart.app.ui.components.PieDeAccion
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.BorderDefault
import com.cafesmart.app.ui.theme.ErrorText
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.ui.theme.SurfaceCard
import com.cafesmart.app.ui.theme.SurfaceScreen
import com.cafesmart.app.ui.theme.WarningBg
import com.cafesmart.app.ui.theme.WarningText
import com.cafesmart.app.viewmodel.inventory.AjusteSubloteUiState
import com.cafesmart.app.viewmodel.inventory.AjusteSubloteViewModel
import com.cafesmart.app.viewmodel.inventory.MOTIVO_MAX_CARACTERES
import com.cafesmart.app.viewmodel.purchase.limpiarPeso
import com.cafesmart.app.viewmodel.purchase.pesoEnPantalla

// Inventario · Ajustar peso y humedad, siguiendo el Figma "Inventario · Ajustar peso y humedad".
// Se abre desde "Ajustar peso" del detalle. Al guardar vuelve al detalle, que se actualiza solo (Room con Flow).

/** Conecta la pantalla con su ViewModel; [batchId] es el argumento de la ruta INVENTORY_ADJUST. */
@Composable
fun AjusteSubloteRoute(
    inventario: InventoryRepository,
    ajustes: AjusteSubloteRepository,
    batchId: String,
    onBack: () -> Unit,
) {
    val modelo: AjusteSubloteViewModel = viewModel(key = "ajuste_sublote_$batchId") {
        AjusteSubloteViewModel(inventario, ajustes, batchId)
    }
    val estado by modelo.uiState.collectAsState()
    LaunchedEffect(estado.guardado) { if (estado.guardado) onBack() }
    AjusteSubloteScreen(
        estado = estado,
        onBack = onBack,
        onPeso = { modelo.cambiarPeso(limpiarPeso(it)) },
        onHumedad = modelo::cambiarHumedad,
        onFactor = modelo::cambiarFactor,
        onMotivo = modelo::cambiarMotivo,
        onGuardar = modelo::guardar,
    )
}

@Composable
fun AjusteSubloteScreen(
    estado: AjusteSubloteUiState,
    onBack: () -> Unit,
    onPeso: (String) -> Unit,
    onHumedad: (String) -> Unit,
    onFactor: (String) -> Unit,
    onMotivo: (String) -> Unit,
    onGuardar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(SurfaceScreen).safeDrawingPadding()) {
        EncabezadoPantalla(titulo = "Ajustar sublote", onBack = onBack)
        when {
            estado.cargando -> Column(Modifier.weight(1f).padding(Spacing.s20)) {
                CircularProgressIndicator(Modifier.testTag("ajuste_sublote_cargando"))
            }
            estado.noEncontrado -> Column(Modifier.weight(1f).padding(Spacing.s20)) {
                Text(
                    "No encontramos este sublote. Vuelve al inventario y elige otro.",
                    style = AppTypography.bodyLg,
                    modifier = Modifier.testTag("ajuste_sublote_no_encontrado"),
                )
            }
            else -> {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Spacing.s20, vertical = Spacing.s8),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s16),
                ) {
                    Text(
                        "Escribe cuánto pesa hoy el café. La humedad y el factor son opcionales: " +
                            "complétalos cuando los midas. La app calcula cuánto se perdió (merma).",
                        style = AppTypography.bodyMd,
                    )
                    Surface(shape = AppShapes.large, color = SurfaceCard, border = BorderStroke(1.dp, BorderDefault)) {
                        Column(Modifier.fillMaxWidth().padding(Spacing.s16), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(estado.codigo, style = AppTypography.titleCard, modifier = Modifier.testTag("ajuste_sublote_codigo"))
                                EtiquetaCalidad(estado.calidadTipo, "Calidad ${estado.calidad.lowercase()}")
                            }
                            Text(estado.descripcion, style = AppTypography.helper)
                        }
                    }
                    AppTextField(
                        label = "Peso actual (kg)",
                        value = pesoEnPantalla(estado.peso),
                        onValueChange = onPeso,
                        keyboardType = KeyboardType.Decimal,
                        helper = estado.ayudaPeso,
                        error = estado.errorPeso,
                        modifier = Modifier.testTag("ajuste_sublote_peso"),
                    )
                    AppTextField(
                        label = "Humedad (%) · opcional",
                        value = estado.humedad,
                        onValueChange = onHumedad,
                        keyboardType = KeyboardType.Decimal,
                        helper = "Entre 8 y 15 %.",
                        error = estado.errorHumedad,
                        modifier = Modifier.testTag("ajuste_sublote_humedad"),
                    )
                    AppTextField(
                        label = "Factor de rendimiento · opcional",
                        value = estado.factor,
                        onValueChange = onFactor,
                        keyboardType = KeyboardType.Number,
                        helper = "Entre 70 y 140.",
                        error = estado.errorFactor,
                        modifier = Modifier.testTag("ajuste_sublote_factor"),
                    )
                    AppTextField(
                        label = "Motivo (opcional)",
                        value = estado.motivo,
                        onValueChange = onMotivo,
                        placeholder = "Ej: secado, evaporación, ajuste manual",
                        singleLine = false,
                        minLines = 3,
                        helper = "${estado.motivo.length}/$MOTIVO_MAX_CARACTERES",
                        modifier = Modifier.testTag("ajuste_sublote_motivo"),
                    )
                    if (estado.mermaKg != null) {
                        Surface(shape = AppShapes.large, color = WarningBg) {
                            Row(
                                Modifier.fillMaxWidth().padding(Spacing.s16),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Merma de este ajuste", style = AppTypography.titleCard)
                                    Text(estado.mermaDescripcion, style = AppTypography.helper)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(estado.mermaKg, style = AppTypography.titleCard.copy(color = WarningText), modifier = Modifier.testTag("ajuste_sublote_merma_kg"))
                                    Text(estado.mermaPorcentaje.orEmpty(), style = AppTypography.helper.copy(color = WarningText), textAlign = TextAlign.End)
                                }
                            }
                        }
                    }
                    if (estado.errorGeneral != null) {
                        Text(estado.errorGeneral, style = AppTypography.helper.copy(color = ErrorText), modifier = Modifier.testTag("ajuste_sublote_error"))
                    }
                }
                PieDeAccion(
                    textoBoton = "Guardar ajuste",
                    botonActivo = estado.puedeGuardar,
                    onBoton = onGuardar,
                    textoEnlace = "Cancelar",
                    onEnlace = onBack,
                    cargando = estado.guardando,
                )
            }
        }
    }
}
