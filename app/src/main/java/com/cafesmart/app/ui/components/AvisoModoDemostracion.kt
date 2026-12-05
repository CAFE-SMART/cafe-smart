package com.cafesmart.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.WarningBg
import com.cafesmart.app.ui.theme.WarningText

/** Franja fija arriba de todas las pantallas, solo en la variante de demostración (-PcafeSmartDemo=true). */
@Composable
fun AvisoModoDemostracion(modifier: Modifier = Modifier) {
    Text(
        text = "Modo demostración: los datos son ficticios",
        style = AppTypography.helper.copy(color = WarningText),
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .background(WarningBg)
            .padding(vertical = 6.dp, horizontal = 16.dp)
            .semantics { heading() }
            .testTag("aviso_modo_demostracion"),
    )
}
