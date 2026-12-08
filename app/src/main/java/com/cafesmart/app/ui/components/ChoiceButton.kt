package com.cafesmart.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
@Composable
fun ChoiceButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textoLargo: Boolean = false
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
        // Centra el texto dentro del boton.
        Box(
            modifier = if (textoLargo) Modifier.padding(horizontal = Spacing.s8, vertical = 6.dp) else Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = if (selected) AppTypography.titleCard.copy(color = PrimaryDark) else AppTypography.titleCard,
                textAlign = TextAlign.Center
            )
        }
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
