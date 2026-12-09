package com.cafesmart.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.ui.theme.SurfaceCard

/**
 * Botón blanco con borde y texto azul, de 48 dp como mínimo ("Agregar" del detalle del sublote y los botones del
 * recordatorio de humedad). [colorBorde] y [relleno] (horizontal) son lo único que cambia entre ellos.
 */
@Composable
fun BotonContorno(
    texto: String,
    onClick: () -> Unit,
    colorBorde: Color,
    modifier: Modifier = Modifier,
    relleno: Dp = Spacing.s8
) {
    OutlinedButton(
        onClick = onClick,
        shape = AppShapes.medium,
        border = BorderStroke(1.dp, colorBorde),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceCard, contentColor = Primary),
        contentPadding = PaddingValues(horizontal = relleno),
        modifier = modifier.heightIn(min = 48.dp),
    ) { Text(texto, style = AppTypography.buttonLink) }
}
