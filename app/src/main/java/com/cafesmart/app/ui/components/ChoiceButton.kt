package com.cafesmart.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.BorderField
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.PrimaryDark
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.ui.theme.SurfaceCard
import com.cafesmart.app.ui.theme.SurfaceSelected

// Chip de opcion para elegir una entre varias (Cedula / NIT, Verde / Seco...).
// Guia: alto 48, radio 12; seleccionado con borde 2 px primary y fondo surface/selected
// textoLargo: para etiquetas que pueden partirse en dos lineas (o con letra grande). El boton crece en vez de
// recortar el texto y lo centra en ambas lineas. Sin el, el boton se ve igual que siempre (alto fijo de 48).
// conMarca: dibuja un chulo en la esquina cuando esta seleccionado, para que la eleccion no dependa solo del color.
// Apagado por defecto: las pantallas que no lo piden se ven igual que antes.
@Composable
fun ChoiceButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textoLargo: Boolean = false,
    conMarca: Boolean = false
) {
    // Surface con clic: cambia de fondo y borde cuando esta seleccionado.
    Surface(
        onClick = onClick,
        selected = selected,
        shape = AppShapes.medium,
        color = if (selected) SurfaceSelected else SurfaceCard,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) Primary else BorderField
        ),
        modifier = if (textoLargo) modifier.heightIn(min = 48.dp) else modifier.height(48.dp)
    ) {
        if (conMarca) {
            // El texto queda centrado; el chulo va en la esquina y el texto le deja margen.
            Box(modifier = Modifier.fillMaxWidth()) {
                TextoDeOpcion(text, selected, textoLargo, dejarSitioALaMarca = true)
                if (selected) {
                    MarcaSeleccionado(modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.s6))
                }
            }
        } else {
            TextoDeOpcion(text, selected, textoLargo)
        }
    }
}

@Composable
private fun TextoDeOpcion(text: String, selected: Boolean, textoLargo: Boolean, dejarSitioALaMarca: Boolean = false) {
    // Centra el texto dentro del boton.
    Box(
        modifier = when {
            textoLargo -> Modifier.padding(horizontal = Spacing.s8, vertical = 6.dp)
            // Mismo margen a los dos lados para que el texto siga centrado y no quede bajo el chulo.
            dejarSitioALaMarca -> Modifier.fillMaxSize().padding(horizontal = 22.dp)
            else -> Modifier.fillMaxSize()
        },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = if (selected) AppTypography.titleCard.copy(color = PrimaryDark) else AppTypography.titleCard,
            textAlign = TextAlign.Center,
            // Con letra muy grande se achica un poco en vez de partirse.
            maxLines = if (dejarSitioALaMarca) 1 else Int.MAX_VALUE,
            autoSize = if (dejarSitioALaMarca) {
                TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = AppTypography.titleCard.fontSize)
            } else null
        )
    }
}

/**
 * Chulo blanco en un círculo azul que marca la opción elegida. Es decorativo para TalkBack (no tiene descripción):
 * el estado "seleccionado" lo anuncia el botón que lo contiene.
 */
@Composable
fun MarcaSeleccionado(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(18.dp)
            .background(Primary, CircleShape)
            .testTag("marca_seleccionado"),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = AppIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun ChoiceButtonPreview() {
    CafesmartTheme {
        Row(
            modifier = Modifier.padding(Spacing.s16),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s12)
        ) {
            ChoiceButton(text = "Cédula", selected = true, onClick = {}, modifier = Modifier.weight(1f))
            ChoiceButton(text = "NIT", selected = false, onClick = {}, modifier = Modifier.weight(1f))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ChoiceButtonConMarcaPreview() {
    CafesmartTheme {
        Row(
            modifier = Modifier.padding(Spacing.s16),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s12)
        ) {
            ChoiceButton(text = "Verde", selected = true, onClick = {}, modifier = Modifier.weight(1f), conMarca = true)
            ChoiceButton(text = "Seco", selected = false, onClick = {}, modifier = Modifier.weight(1f), conMarca = true)
        }
    }
}
