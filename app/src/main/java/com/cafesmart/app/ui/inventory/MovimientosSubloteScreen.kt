package com.cafesmart.app.ui.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cafesmart.app.data.inventario.MovimientosSubloteRepository
import com.cafesmart.app.data.model.TipoMovimientoSublote
import com.cafesmart.app.ui.components.AppIcons
import com.cafesmart.app.ui.components.EncabezadoPantalla
import com.cafesmart.app.ui.components.EtiquetaCalidad
import com.cafesmart.app.ui.finance.IconoDinero
import com.cafesmart.app.ui.finance.IconoRecibo
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.BorderSelectedSoft
import com.cafesmart.app.ui.theme.DividerOnBlue
import com.cafesmart.app.ui.theme.ErrorText
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.PrimaryDark
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.ui.theme.SuccessText
import com.cafesmart.app.ui.theme.SurfaceScreen
import com.cafesmart.app.ui.theme.SurfaceSelected
import com.cafesmart.app.viewmodel.inventory.FilaMovimientoUi
import com.cafesmart.app.viewmodel.inventory.MovimientosSubloteUiState
import com.cafesmart.app.viewmodel.inventory.MovimientosSubloteViewModel
import com.cafesmart.app.viewmodel.inventory.ResumenMovimientosUi

// Inventario · Detalle · Movimientos del sublote (RF-G-26), siguiendo el Figma "Inventario · Detalle · Movimientos
// del sublote". Solo lectura: se actualiza sola cuando cambia una venta, un secado, un ajuste o un gasto.

/** Conecta la pantalla con su ViewModel; [batchId] es el argumento de la ruta INVENTORY_MOVEMENTS. */
@Composable
fun MovimientosSubloteRoute(
    movimientos: MovimientosSubloteRepository,
    batchId: String,
    onBack: () -> Unit,
) {
    val modelo: MovimientosSubloteViewModel = viewModel(key = "movimientos_sublote_$batchId") {
        MovimientosSubloteViewModel(movimientos, batchId)
    }
    val estado by modelo.uiState.collectAsState()
    MovimientosSubloteScreen(estado, onBack)
}

@Composable
fun MovimientosSubloteScreen(
    estado: MovimientosSubloteUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(SurfaceScreen).safeDrawingPadding()) {
        EncabezadoPantalla(titulo = "Movimientos del sublote", onBack = onBack)
        when {
            estado.cargando -> Column(Modifier.weight(1f).padding(Spacing.s20)) {
                CircularProgressIndicator(Modifier.testTag("movimientos_cargando"))
            }
            estado.noEncontrado -> Column(Modifier.weight(1f).padding(Spacing.s20)) {
                Text(
                    "No encontramos este sublote. Vuelve al inventario y elige otro.",
                    style = AppTypography.bodyLg,
                    modifier = Modifier.testTag("movimientos_no_encontrado"),
                )
            }
            else -> Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.s20, vertical = Spacing.s8),
                verticalArrangement = Arrangement.spacedBy(Spacing.s16),
            ) {
                Encabezado(estado)
                estado.resumen?.let { Resumen(it) }
                if (estado.sinMovimientos) {
                    Text(
                        "Este sublote aún no tiene ventas, secados ni ajustes. Cuando los haya, aparecerán aquí.",
                        style = AppTypography.bodyMd,
                        modifier = Modifier.testTag("movimientos_vacio"),
                    )
                }
                estado.grupos.forEach { grupo ->
                    Text(grupo.etiqueta, style = AppTypography.titleCard)
                    grupo.filas.forEach { Fila(it) }
                }
            }
        }
    }
}

// Tarjeta del sublote: nombre, etiqueta de calidad y "Café verde · Comprado el ...".
@Composable
private fun Encabezado(e: MovimientosSubloteUiState) {
    Tarjeta {
        Column(Modifier.fillMaxWidth().padding(Spacing.s16), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(e.codigo, style = AppTypography.titleCard, modifier = Modifier.testTag("movimientos_codigo"))
                EtiquetaCalidad(e.calidadTipo, "Calidad ${e.calidad.lowercase()}")
            }
            Text(e.tipoYFecha, style = AppTypography.helper)
        }
    }
}

// Tarjeta azul: Entró / Salió / Queda. Si los movimientos no suman el peso del sublote, lo avisa.
@Composable
private fun Resumen(r: ResumenMovimientosUi) {
    Surface(shape = AppShapes.large, color = SurfaceSelected, border = BorderStroke(1.dp, BorderSelectedSoft)) {
        Column(Modifier.fillMaxWidth().padding(Spacing.s16), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            // Arriba (no centradas): si la nota de "Salió" ocupa dos líneas, los títulos y números siguen alineados.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.Top) {
                MetricaCentrada("Entró", r.entro, r.notaEntrada, Modifier.weight(1f))
                DivisorVertical()
                MetricaCentrada("Salió", r.salio, "venta, secado y merma", Modifier.weight(1f))
                DivisorVertical()
                MetricaCentrada("Queda", r.queda, "en bodega", Modifier.weight(1f))
            }
            if (!r.cuadra) {
                HorizontalDivider(color = DividerOnBlue)
                Text(
                    "Los movimientos no suman el peso del sublote. Revisa los registros.",
                    style = AppTypography.helper.copy(color = ErrorText),
                    modifier = Modifier.testTag("movimientos_no_cuadra"),
                )
            }
        }
    }
}

// Como el Figma: título, valor y nota centrados en su tercio. Todas arriba para que, si una nota ocupa dos
// líneas, los números sigan alineados entre sí y el divisor ocupe todo el alto.
@Composable
private fun MetricaCentrada(titulo: String, valor: String, nota: String, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(horizontal = Spacing.s4),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(titulo, style = AppTypography.caption, textAlign = TextAlign.Center)
        Text(valor, style = AppTypography.valueStrongBold, color = PrimaryDark, textAlign = TextAlign.Center)
        Text(nota, style = AppTypography.helper, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Fila(f: FilaMovimientoUi) {
    Tarjeta {
        Row(
            Modifier.fillMaxWidth().padding(Spacing.s16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
        ) {
            IconoFila(icono(f.tipo))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(f.titulo, style = AppTypography.titleCard)
                Text(f.subtitulo, style = AppTypography.helper)
            }
            Text(
                f.valor,
                style = AppTypography.valueStrongBold.let { if (f.tipo == TipoMovimientoSublote.VENTA) it.copy(color = SuccessText) else it },
                textAlign = TextAlign.End,
            )
        }
    }
}

// Cuadro redondeado azul claro con el ícono en azul, como el Figma (igual que EncabezadoSeccion).
@Composable
private fun IconoFila(icono: ImageVector) {
    Box(Modifier.size(36.dp).background(SurfaceSelected, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
        Icon(icono, contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
    }
}

// Íconos que ya usa el resto de la app (compra y venta, igual que el Historial financiero; gasto, el recibo;
// ajuste, la balanza de "Ajustar peso"). El Figma no define el de secado: se usa el sol de AppIcons.
// Si el equipo decide otro, solo se cambia esta función.
private fun icono(tipo: TipoMovimientoSublote): ImageVector = when (tipo) {
    TipoMovimientoSublote.COMPRA -> AppIcons.Package
    TipoMovimientoSublote.VENTA -> IconoDinero
    TipoMovimientoSublote.SECADO -> AppIcons.Sun
    TipoMovimientoSublote.AJUSTE_PESO -> IconoDetPeso // la balanza del Figma
    TipoMovimientoSublote.GASTO -> IconoRecibo         // el mismo del Resumen y el Historial financiero
}
