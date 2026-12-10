package com.cafesmart.app.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.viewmodel.inventory.EstadoBodega
import com.cafesmart.app.viewmodel.inventory.ResumenInventario
import com.cafesmart.app.viewmodel.inventory.porcentajeVisible
import com.cafesmart.app.viewmodel.purchase.formatoKg

/**
 * CapacidadBodega muestra el espacio ocupado dentro del "Resumen de hoy":
 * la barra de progreso con los kg guardados a la izquierda y la capacidad a la derecha.
 *
 * Usa el mismo cálculo y el mismo redondeo que Inventario (resumirInventario). Solo lo que se ve
 * se queda en 100 %; el porcentaje real sigue en inventario.ocupacion para el color y las reglas.
 */
@Composable
internal fun CapacidadBodega(inventario: ResumenInventario) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Capacidad 0 = "sin configurar": no hay máximo que mostrar ni barra que llenar.
        if (inventario.ocupacion.estado == EstadoBodega.SIN_CAPACIDAD) {
            Text("En bodega", color = InicioGris, fontSize = 12.sp)
            Text(formatoKg(inventario.totalKg), color = InicioTexto, fontSize = 14.sp)
            Text(
                "Falta configurar la capacidad de tu bodega", color = InicioGris, fontSize = 13.sp,
                modifier = Modifier.testTag("inicio_sin_capacidad"),
            )
        } else {
            // Verde: menos de 80 %. Amarillo: de 80 a menos de 90 %. Rojo: 90 % o más.
            val color = when (inventario.ocupacion.estado) {
                EstadoBodega.ADVERTENCIA -> Color(0xFFD99A00)
                EstadoBodega.CRITICA -> InicioRojo
                else -> Color(0xFF008767)
            }
            TextosBodega("En bodega", "Máx. capacidad", InicioGris, 12)
            LinearProgressIndicator(
                // progress recibe un valor entre 0 y 1. drawStopIndicator = {} quita el punto del extremo.
                progress = { (porcentajeVisible(inventario.ocupacion.porcentaje) / 100).toFloat() },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                color = color,
                trackColor = Color(0xFFEAF0F6),
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            TextosBodega(formatoKg(inventario.totalKg), formatoKg(inventario.capacidadKg), InicioTexto, 14)
        }
    }
}

/** Dos textos en los extremos de la misma fila, cada uno con la mitad del ancho. */
@Composable
private fun TextosBodega(izquierda: String, derecha: String, color: Color, size: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(izquierda, Modifier.weight(1f), fontSize = size.sp, color = color)
        Text(derecha, Modifier.weight(1f), fontSize = size.sp, color = color, textAlign = TextAlign.End)
    }
}
