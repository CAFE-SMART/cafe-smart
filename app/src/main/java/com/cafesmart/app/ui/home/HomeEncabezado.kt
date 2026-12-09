package com.cafesmart.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.ui.components.CafeIcon
import androidx.compose.ui.platform.testTag

/**
 * EncabezadoInicio muestra:
 *
 * - Mensaje de bienvenida.
 * - Nombre de Café Smart.
 * - Botón de actualizar.
 * - Botón de salir.
 * - Indicador visual de conexión.
 *
 * Utiliza un fondo con degradado azul.
 */
@Composable
internal fun EncabezadoInicio(

    onSalir: () -> Unit,

    onActualizar: () -> Unit,

    // true mientras se vuelve a leer Room: se ve un indicador y el botón no repite la lectura.
    actualizando: Boolean = false
) {

    Column(

        modifier = Modifier

            .fillMaxWidth()

            // Redondea las esquinas inferiores
            .clip(

                RoundedCornerShape(

                    bottomStart = 22.dp,

                    bottomEnd = 22.dp
                )
            )

            // Aplica el degradado de colores
            .background(

                Brush.linearGradient(

                    listOf(
                        InicioAzulOscuro,
                        InicioAzulClaro,
                        InicioAzul
                    )
                )
            )

            // Espacios internos del encabezado
            .padding(

                start = 16.dp,

                end = 16.dp,

                top = 12.dp,

                bottom = 16.dp
            )

    ) {

        Row(

            modifier = Modifier.fillMaxWidth(),

            verticalAlignment = Alignment.CenterVertically
        ) {

            Column(

                /**
                 * weight(1f) permite ocupar
                 * el espacio disponible y dejar
                 * lugar para los botones.
                 */
                modifier = Modifier.weight(1f)
            ) {

                Text(

                    text = "Bienvenido a",

                    color = Color.White.copy(
                        alpha = 0.8f
                    ),

                    fontSize = 13.sp
                )

                Text(

                    text = "Café Smart",

                    color = Color.White,

                    fontSize = 23.sp,

                    fontWeight = FontWeight.Bold
                )
            }

            /**
             * Permite solicitar la actualización
             * de la información del panel.
             *
             * La carga real de datos depende
             * de la función onActualizar.
             */
            Box(

                modifier = Modifier

                    .size(42.dp)

                    .clip(CircleShape)

                    .background(

                        Color.White.copy(
                            alpha = 0.17f
                        )
                    )

                    // Descripción para accesibilidad
                    .semantics {
                        contentDescription = if (actualizando) "Actualizando panel" else "Actualizar panel"
                    }

                    // Ejecuta la acción al pulsar (no mientras ya está actualizando)
                    .clickable(
                        enabled = !actualizando,
                        onClick = onActualizar
                    )
                    .testTag("inicio_actualizar"),

                contentAlignment = Alignment.Center
            ) {

                if (actualizando) {
                    CircularProgressIndicator(
                        color = Color.White, strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp).testTag("inicio_actualizando")
                    )
                } else {
                    CafeIcon(

                        name = "actualizar",

                        color = Color.White,

                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            Spacer(
                modifier = Modifier.width(8.dp)
            )

            /**
             * Permite ejecutar la acción de salida.
             *
             * La navegación real se controla
             * mediante onSalir.
             */
            Button(

                onClick = onSalir,

                shape = RoundedCornerShape(12.dp),

                colors = ButtonDefaults.buttonColors(

                    containerColor = Color.White.copy(alpha = 0.17f)
                ),

                contentPadding = PaddingValues(

                    horizontal = 12.dp,

                    vertical = 8.dp
                )
            ) {

                CafeIcon(

                    name = "salir",

                    color = Color.White,

                    modifier = Modifier.size(20.dp)
                )

                Spacer(
                    modifier = Modifier.width(6.dp)
                )

                Text(

                    text = "Salir",

                    color = Color.White,

                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
