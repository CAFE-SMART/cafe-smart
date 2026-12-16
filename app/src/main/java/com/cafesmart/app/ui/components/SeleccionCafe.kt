package com.cafesmart.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.BorderDefault
import com.cafesmart.app.ui.theme.BorderField
import com.cafesmart.app.ui.theme.DividerOnBlue
import com.cafesmart.app.ui.theme.ErrorBg
import com.cafesmart.app.ui.theme.ErrorDot
import com.cafesmart.app.ui.theme.ErrorText
import com.cafesmart.app.ui.theme.OnPrimary
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.ui.theme.SuccessBg
import com.cafesmart.app.ui.theme.SuccessDot
import com.cafesmart.app.ui.theme.SuccessText
import com.cafesmart.app.ui.theme.SurfaceCard
import com.cafesmart.app.ui.theme.SurfaceSelected
import com.cafesmart.app.ui.theme.WarningBg
import com.cafesmart.app.ui.theme.WarningDot
import com.cafesmart.app.ui.theme.WarningText

// Piezas que Ventas, Secado, Compras e Inventario repetían con el mismo diseño. Solo apariencia: lo que muestran
// (textos, si está marcada, la fecha) llega listo del ViewModel de cada módulo.

/**
 * Pastilla de una calidad con su punto de color: buena (verde), regular (ámbar) y mala (rojo).
 * [rellenoHorizontal] es 12 dp en Ventas y Secado y 10 dp en Inventario (su Figma).
 */
@Composable
fun EtiquetaCalidad(calidad: Calidad, texto: String, rellenoHorizontal: Dp = Spacing.s12) {
    val (fondo, punto, letra) = when (calidad) {
        Calidad.BUENA -> Triple(SuccessBg, SuccessDot, SuccessText)
        Calidad.REGULAR -> Triple(WarningBg, WarningDot, WarningText)
        Calidad.MALA -> Triple(ErrorBg, ErrorDot, ErrorText)
    }
    Row(
        modifier = Modifier
            .background(fondo, CircleShape)
            .padding(horizontal = rellenoHorizontal, vertical = Spacing.s6),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s6)
    ) {
        Box(modifier = Modifier.size(8.dp).background(punto, CircleShape))
        Text(text = texto, style = AppTypography.pill.copy(color = letra))
    }
}

/**
 * Tarjeta de un sublote que se elige tocándola (Ventas y Secado). Ya elegida, bajo la línea muestra [contenidoElegido]
 * (la cantidad con su botón "Cambiar" o el campo para editarla).
 */
@Composable
fun TarjetaSubloteElegible(
    titulo: String,
    detalle: String,
    elegido: Boolean,
    onClick: () -> Unit,
    contenidoElegido: @Composable ColumnScope.() -> Unit
) {
    Surface(
        onClick = onClick,
        shape = AppShapes.medium,
        color = if (elegido) SurfaceSelected else SurfaceCard,
        border = BorderStroke(
            width = if (elegido) 2.dp else 1.dp,
            color = if (elegido) Primary else BorderDefault
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.s16), verticalArrangement = Arrangement.spacedBy(Spacing.s12)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = titulo, style = AppTypography.titleCard)
                    Text(text = detalle, style = AppTypography.bodyMd)
                }
                Casilla(marcada = elegido)
            }
            if (elegido) {
                HorizontalDivider(color = DividerOnBlue)
                contenidoElegido()
            }
        }
    }
}

/** Casilla cuadrada: vacía, con ✓ (marcada) o con "-" (algunos elegidos). */
@Composable
fun Casilla(marcada: Boolean, aMedias: Boolean = false) {
    if (marcada || aMedias) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(Primary, AppShapes.small),
            contentAlignment = Alignment.Center
        ) {
            if (marcada) {
                Icon(imageVector = AppIcons.Check, contentDescription = null, tint = OnPrimary, modifier = Modifier.size(16.dp))
            } else {
                // La raya del "-"
                Box(modifier = Modifier.size(width = 12.dp, height = 2.dp).background(OnPrimary, CircleShape))
            }
        }
    } else {
        Box(modifier = Modifier.size(24.dp).border(1.5.dp, BorderField, AppShapes.small))
    }
}

/** Tarjeta "Seleccionar todo" con "2 de 4 seleccionados" y su casilla (Ventas paso 2 y Secado paso 1). */
@Composable
fun TarjetaSeleccionarTodo(texto: String, marcada: Boolean, aMedias: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = AppShapes.medium,
        color = SurfaceCard,
        border = BorderStroke(1.dp, BorderDefault),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(Spacing.s16),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Seleccionar todo", style = AppTypography.titleCard)
                Text(text = texto, style = AppTypography.bodyMd)
            }
            Casilla(marcada = marcada, aMedias = aMedias)
        }
    }
}

/**
 * Tarjeta de una fecha con el icono de calendario, la etiqueta ("Fecha de compra", "Fecha de inicio"…), la fecha ya
 * escrita y "Cambiar", que abre CalendarioCafeSmart (Compras paso 2 y Secado pasos 2 y 5).
 */
@Composable
fun TarjetaFecha(
    etiqueta: String,
    fecha: String,
    onCambiar: () -> Unit,
    modifier: Modifier = Modifier,
    // Lo que lee TalkBack en lugar de [fecha] (p. ej. la fecha larga cuando se muestra abreviada). null: lee [fecha].
    descripcionFecha: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(SurfaceCard, AppShapes.medium)
            .border(1.dp, BorderDefault, AppShapes.medium)
            .padding(start = Spacing.s16, top = Spacing.s8, end = Spacing.s4, bottom = Spacing.s8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s12)
    ) {
        Icon(imageVector = AppIcons.Calendar, contentDescription = null, tint = Primary, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = etiqueta, style = AppTypography.caption)
            Text(
                text = fecha,
                style = AppTypography.valueStrong,
                modifier = if (descripcionFecha != null) Modifier.semantics { contentDescription = descripcionFecha } else Modifier
            )
        }
        TextButton(onClick = onCambiar) {
            Text(text = "Cambiar", style = AppTypography.buttonLink)
        }
    }
}

/** Etiqueta de una calidad con su resumen ("Calidad buena · 2 sublotes · 200 kg"); sus sublotes van debajo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EncabezadoCalidad(calidad: Calidad, etiqueta: String, resumen: String, modifier: Modifier = Modifier) {
    // FlowRow: con letra grande el resumen pasa a la línea de abajo.
    FlowRow(
        modifier = modifier,
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s8)
    ) {
        EtiquetaCalidad(calidad = calidad, texto = etiqueta)
        Text(text = resumen, style = AppTypography.bodyMd)
    }
}

/** Texto centrado que reemplaza la lista cuando no hay café para elegir. */
@Composable
fun MensajeSinCafe(texto: String) {
    Text(
        text = texto,
        style = AppTypography.bodyMd,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.s20, vertical = Spacing.s20)
    )
}
