package com.cafesmart.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.ButtonDisabled
import com.cafesmart.app.ui.theme.TextMuted
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.ErrorIcon
import com.cafesmart.app.ui.theme.ErrorText
import com.cafesmart.app.ui.theme.OnPrimary
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.PrimaryDark
import com.cafesmart.app.ui.theme.SurfaceCard
import com.cafesmart.app.ui.theme.TextPrimary
import com.cafesmart.app.ui.theme.TextSecondary

// Diálogo con los colores de Café Smart. Dos causas del contraste malo en los diálogos de Contactos:
// - AlertDialog de Material 3 toma el fondo surfaceContainerHigh, que el tema no define y queda en lila.
// - Typography.labelLarge (estilo de los botones) es AppTypography.buttonPrimary, con el texto BLANCO fijo:
//   un TextButton sin color propio se dibujaba blanco sobre ese fondo claro.
// Aquí el fondo es blanco y cada acción lleva su color: azul para seguir o aceptar, rojo para borrar o descartar.

/** Cómo se ve una acción del diálogo. */
enum class EstiloAccion { PRINCIPAL, DESTRUCTIVA, SECUNDARIA, DESTRUCTIVA_TEXTO }

data class AccionDialogo(
    val texto: String,
    val estilo: EstiloAccion,
    val onClick: () -> Unit,
    val habilitada: Boolean = true,
    val tag: String? = null,
)

/**
 * [confirmar] va a la derecha y [descartar] a la izquierda. Si no caben en una fila, AlertDialog los
 * apila, así que con letra grande no se recortan.
 */
@Composable
fun DialogoCafeSmart(
    titulo: String,
    mensaje: String,
    confirmar: AccionDialogo,
    onDismiss: () -> Unit,
    descartar: AccionDialogo? = null,
    detalle: String? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // Ancho casi completo (24 dp de margen): con el ancho estándar "Descartar" y "Seguir editando" no cabían en
        // una fila en un teléfono de 375 dp y quedaban una encima de la otra.
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        containerColor = SurfaceCard,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text(titulo, style = AppTypography.titleModal, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (detalle != null) Text(detalle, style = AppTypography.labelField, color = TextPrimary)
                Text(mensaje, style = AppTypography.bodyMd, color = TextSecondary)
            }
        },
        confirmButton = { BotonDialogo(confirmar) },
        dismissButton = descartar?.let { { BotonDialogo(it) } },
    )
}

@Composable
private fun BotonDialogo(accion: AccionDialogo) {
    val modifier = Modifier.heightIn(min = 48.dp).let { if (accion.tag != null) it.testTag(accion.tag) else it }
    when (accion.estilo) {
        EstiloAccion.PRINCIPAL, EstiloAccion.DESTRUCTIVA -> {
            val fondo = if (accion.estilo == EstiloAccion.PRINCIPAL) Primary else ErrorIcon
            Button(
                onClick = accion.onClick,
                enabled = accion.habilitada,
                shape = AppShapes.medium,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = fondo, contentColor = OnPrimary,
                    disabledContainerColor = ButtonDisabled, disabledContentColor = TextSecondary,
                ),
                modifier = modifier,
            ) { Text(accion.texto, style = AppTypography.buttonLink.copy(color = Color.Unspecified)) }
        }
        EstiloAccion.SECUNDARIA, EstiloAccion.DESTRUCTIVA_TEXTO -> {
            val color: Color = when {
                !accion.habilitada -> TextMuted
                accion.estilo == EstiloAccion.SECUNDARIA -> PrimaryDark
                else -> ErrorText
            }
            TextButton(
                onClick = accion.onClick, enabled = accion.habilitada, modifier = modifier,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(accion.texto, style = AppTypography.buttonLink.copy(color = color))
            }
        }
    }
}
