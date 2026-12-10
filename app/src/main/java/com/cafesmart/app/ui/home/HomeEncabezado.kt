package com.cafesmart.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.ui.components.AppIcons

/**
 * Encabezado azul de Inicio: saludo, nombre de la app y botón "Salir".
 *
 * onSalir: callback que se ejecuta al pulsar "Salir" (la navegación pide la confirmación).
 *
 * El fondo es un degradado diagonal y solo las esquinas de abajo son redondeadas.
 */
@Composable
internal fun EncabezadoInicio(onSalir: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
            .background(Brush.linearGradient(
                listOf(Color(0xFF1E3A8A), Color(0xFF3B82F6)),
                start = Offset(0f, Float.POSITIVE_INFINITY),
                end = Offset(Float.POSITIVE_INFINITY, 0f),
            ))
            .heightIn(min = 96.dp)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Bienvenido a", color = Color(0xFFC7D2FE), fontSize = 14.sp)
            Text("Café Smart", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .clickable(role = Role.Button, onClick = onSalir)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Logout, null, Modifier.size(20.dp), tint = InicioRojo)
            Text("Salir", color = InicioRojo, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}
