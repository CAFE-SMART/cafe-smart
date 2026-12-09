package com.cafesmart.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.ButtonSoft
import com.cafesmart.app.ui.theme.PrimaryDark
import com.cafesmart.app.ui.theme.ButtonDisabled
import com.cafesmart.app.ui.theme.ButtonShadow
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.ui.theme.OnPrimary
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.TextMuted

/** Botón principal compartido; [leadingIcon] añade un icono opcional sin cambiar sus usos previos. */
@Composable
fun ContinueButton(
    text: String = "Continuar",
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    // Contenido opcional antes del texto; conserva todas las llamadas de otros módulos.
    leadingIcon: (@Composable () -> Unit)? = null,
    // true mientras se procesa algo: muestra una ruedita en el botón (y conviene pasar enabled = false).
    cargando: Boolean = false
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = AppShapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = Primary,
            contentColor = OnPrimary,
            disabledContainerColor = ButtonDisabled,
            disabledContentColor = TextMuted
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .let {
                if (enabled) {
                    it.shadow(
                        elevation = 16.dp,
                        shape = AppShapes.medium,
                        ambientColor = ButtonShadow,
                        spotColor = ButtonShadow
                    )
                } else {
                    it
                }
            }
    ) {
        if (cargando) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = if (enabled) OnPrimary else TextMuted)
            Spacer(Modifier.width(8.dp))
        } else if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = AppTypography.buttonPrimary,
            color = if (enabled) OnPrimary else TextMuted
        )
    }
}

// Boton secundario con fondo azul suave ("Ir a inventario")
@Composable
fun BotonSuave(texto: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = AppShapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = ButtonSoft, contentColor = PrimaryDark),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        Text(text = texto, style = AppTypography.buttonPrimary.copy(color = PrimaryDark))
    }
}

@Preview(showBackground = true)
@Composable
private fun ContinueButtonPreview() {
    CafesmartTheme {
        ContinueButton(onClick = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun ContinueButtonDisabledPreview() {
    CafesmartTheme {
        ContinueButton(onClick = {}, enabled = false)
    }
}
