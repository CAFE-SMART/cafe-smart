package com.cafesmart.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.isSpecified
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.BorderDefault
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.ui.theme.SurfaceCard

/**
 * Baja el tamano de la letra cuando el monto tiene muchas cifras ("$ 99.999.000.000"), para que quepa
 * en su lugar sin partirse a mitad del numero. Hasta 11 caracteres ("$ 9.999.999") queda igual.
 */
fun TextStyle.ajustadoAlLargo(texto: String): TextStyle {
    val factor = when {
        texto.length <= 11 -> 1f
        texto.length <= 14 -> 0.8f
        texto.length <= 17 -> 0.65f
        else -> 0.5f
    }
    if (factor == 1f) return this
    return copy(
        fontSize = fontSize * factor,
        lineHeight = if (lineHeight.isSpecified) lineHeight * factor else lineHeight
    )
}

/**
 * Etiqueta pequena y valor grande del pie de los pasos 2 ("Total kg" / "0 kg").
 * Se usa en Compras y en Ventas; el valor se achica si es muy largo.
 */
@Composable
fun TotalConEtiqueta(
    etiqueta: String,
    valor: String,
    color: Color,
    modifier: Modifier = Modifier,
    alineadoALaDerecha: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alineadoALaDerecha) Alignment.End else Alignment.Start
    ) {
        Text(text = etiqueta, style = AppTypography.caption)
        // Con letra grande el monto se achica hasta caber: nunca se parte a mitad del numero.
        val estilo = AppTypography.titleModal.ajustadoAlLargo(valor).copy(color = color)
        Text(
            text = valor,
            style = estilo,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 4.sp, maxFontSize = estilo.fontSize),
            textAlign = if (alineadoALaDerecha) TextAlign.End else TextAlign.Start
        )
    }
}

/** Total en un renglón: etiqueta a la izquierda y valor a la derecha (baja de línea si no cabe). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TotalEnRenglon(etiqueta: String, valor: String, color: Color) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = etiqueta, style = AppTypography.caption)
        Text(text = valor, style = AppTypography.valueStrongBold.copy(color = color))
    }
}

/**
 * Bloque de pago del Paso 2 de Ventas: totales y boton Continuar en una tarjeta, fijo abajo.
 * (Compras arma su propio pie en PurchaseStep2Screen.)
 * [mostrarTotales] permite ocultar las cifras cuando queda muy poco alto (teclado abierto).
 * [arriba] es para avisos propios del flujo (minimo de kg en Ventas).
 */
@Composable
fun BloqueDeTotales(
    etiquetaIzquierda: String,
    valorIzquierdo: String,
    etiquetaDerecha: String,
    valorDerecho: String,
    color: Color,
    habilitado: Boolean,
    onContinuar: () -> Unit,
    modifier: Modifier = Modifier,
    mensajePendiente: String? = null,
    mostrarTotales: Boolean = true,
    // Con letra grande: un total por renglón, para que las cifras no se partan.
    enRenglones: Boolean = false,
    arriba: @Composable ColumnScope.() -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SurfaceCard, AppShapes.medium)
            .border(1.dp, BorderDefault, AppShapes.medium)
            .padding(Spacing.s16),
        verticalArrangement = Arrangement.spacedBy(Spacing.s12)
    ) {
        arriba()
        if (mostrarTotales && enRenglones) {
            Column {
                TotalEnRenglon(etiquetaIzquierda, valorIzquierdo, color)
                TotalEnRenglon(etiquetaDerecha, valorDerecho, color)
            }
        } else if (mostrarTotales) {
            // weight(1f): cada total tiene la mitad del ancho y el monto se achica si es muy largo.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s12)
            ) {
                TotalConEtiqueta(
                    etiqueta = etiquetaIzquierda, valor = valorIzquierdo, color = color,
                    modifier = Modifier.weight(1f)
                )
                TotalConEtiqueta(
                    etiqueta = etiquetaDerecha, valor = valorDerecho, color = color,
                    modifier = Modifier.weight(1f), alineadoALaDerecha = true
                )
            }
        }
        // Texto pequeno que dice que falta para poder seguir (no se dibuja si es null).
        if (mensajePendiente != null) {
            Text(
                text = mensajePendiente,
                style = AppTypography.helper,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        ContinueButton(text = "Continuar", enabled = habilitado, onClick = onContinuar)
    }
}
