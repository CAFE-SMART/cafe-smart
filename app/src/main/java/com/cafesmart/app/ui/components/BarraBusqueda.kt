package com.cafesmart.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.BorderField
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.SurfaceCard
import com.cafesmart.app.ui.theme.TextMuted
import com.cafesmart.app.viewmodel.MAX_CARACTERES_BUSQUEDA

/**
 * Barra de búsqueda de toda la app: lupa a la izquierda, texto de ayuda y, con [onLimpiar], una X para borrar (solo
 * si hay algo escrito). Antes era ProducerSearchField de Compras; Contactos tenía un campo aparte.
 *
 * Límite silencioso de [maxCaracteres]: al escribir de más no entra nada y al pegar un texto largo queda su comienzo.
 * Si el resultado es el mismo texto, no se avisa (sin estado nuevo ni filtrado repetido). Sin contador ni mensajes.
 */
@Composable
fun BarraBusqueda(
    valor: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    icono: ImageVector = AppIcons.Search,
    onLimpiar: (() -> Unit)? = null,
    maxCaracteres: Int = MAX_CARACTERES_BUSQUEDA,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = { nuevo ->
            val dentro = textoDentroDelLimite(valor, nuevo, maxCaracteres)
            if (dentro != valor) onValueChange(dentro)
        },
        enabled = enabled,
        // Campo de una sola línea.
        singleLine = true,
        textStyle = AppTypography.bodyLg,
        placeholder = { Text(text = placeholder, style = AppTypography.bodyLg.copy(color = TextMuted)) },
        leadingIcon = {
            Icon(imageVector = icono, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
        },
        // X para limpiar: IconButton da el área táctil de 48 dp.
        trailingIcon = if (onLimpiar != null && valor.isNotEmpty()) {
            {
                IconButton(onClick = onLimpiar, enabled = enabled) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = "Limpiar búsqueda",
                        tint = TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else null,
        shape = AppShapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Primary,
            unfocusedBorderColor = BorderField,
            focusedContainerColor = SurfaceCard,
            unfocusedContainerColor = SurfaceCard
        ),
        modifier = modifier.fillMaxWidth()
    )
}

/**
 * Lo que debe quedar en la barra. Si ya estaba en el límite y se intenta agregar, se queda como estaba (una letra en
 * medio no corre las demás). Si no, se corta al límite: así entra el comienzo de un texto pegado.
 */
internal fun textoDentroDelLimite(anterior: String, nuevo: String, maximo: Int): String = when {
    nuevo.length <= maximo -> nuevo
    anterior.length >= maximo -> anterior
    else -> nuevo.take(maximo)
}
