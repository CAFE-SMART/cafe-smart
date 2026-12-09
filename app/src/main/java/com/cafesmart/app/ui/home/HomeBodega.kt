package com.cafesmart.app.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import com.cafesmart.app.viewmodel.inventory.EstadoBodega
import com.cafesmart.app.viewmodel.inventory.ResumenInventario
import com.cafesmart.app.viewmodel.inventory.formatoPorcentaje
import com.cafesmart.app.viewmodel.inventory.porcentajeVisible
import com.cafesmart.app.viewmodel.inventory.resumirInventario
import com.cafesmart.app.viewmodel.purchase.formatoKg

// ============================================================
// 31. SECCIÓN DE CAPACIDAD DE BODEGA
// ============================================================

/**
 * CapacidadBodega muestra la información
 * relacionada con el espacio ocupado.
 *
 * Incluye:
 *
 * - Porcentaje de ocupación.
 * - Barra de progreso.
 * - Kilogramos utilizados.
 * - Capacidad total.
 * - Opción para ajustar bodega.
 *
 * Actualmente utiliza valores de ejemplo.
 */
@Composable
internal fun CapacidadBodega(

    inventario: ResumenInventario,

    onAjustarBodega: () -> Unit
) {

    // Mismo cálculo y mismo redondeo que Inventario (resumirInventario y formatoPorcentaje): kg disponibles de los
    // sublotes con café ÷ capacidad del Negocio de la cuenta. Antes eran 559 kg y 3.000 kg fijos (por eso salía 19 %).
    val sinCapacidad = inventario.ocupacion.estado == EstadoBodega.SIN_CAPACIDAD
    // Solo lo que se ve se queda en 100 %; el porcentaje real sigue en inventario.ocupacion para el color y las reglas.
    val porcentajeMostrado = porcentajeVisible(inventario.ocupacion.porcentaje)
    val ocupacion = (porcentajeMostrado / 100).toFloat()
    val colorEstado = when (inventario.ocupacion.estado) {
        EstadoBodega.ADVERTENCIA -> Color(0xFFD99A00)
        EstadoBodega.CRITICA -> Color(0xFFDC2626)
        else -> Verde
    }

    Column(

        modifier = Modifier.padding(

            start = 16.dp,

            end = 16.dp,

            top = 26.dp
        )
    ) {


        // ====================================================
        // 36. TÍTULO Y ACCIÓN DE BODEGA
        // ====================================================

        TituloSeccion(

            titulo = "Capacidad en bodega",

            accion = "Ajustar bodega ›",

            onAccion = onAjustarBodega
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )


        // ====================================================
        // 37. TARJETA DE CAPACIDAD
        // ====================================================

        Card(

            modifier = Modifier.fillMaxWidth(),

            shape = RoundedCornerShape(14.dp),

            colors = CardDefaults.cardColors(

                containerColor = Color.White
            )
        ) {

            Column(

                modifier = Modifier.padding(20.dp)
            ) {


                // ============================================
                // 38. PORCENTAJE ACTUAL
                // ============================================

                Row(

                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.SpaceBetween,

                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Text(

                        text = "Ocupación actual",

                        color = Texto,

                        fontSize = 15.sp,

                        fontWeight = FontWeight.SemiBold
                    )

                    Text(

                        // Muestra el porcentaje calculado
                        text = if (sinCapacidad) "—" else formatoPorcentaje(porcentajeMostrado),

                        color = colorEstado,

                        modifier = Modifier.testTag("inicio_ocupacion"),

                        fontSize = 22.sp,

                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(
                    modifier = Modifier.height(8.dp)
                )


                // ============================================
                // 39. BARRA DE PROGRESO
                // ============================================

                /**
                 * LinearProgressIndicator representa
                 * visualmente el espacio ocupado.
                 *
                 * progress recibe un valor
                 * entre 0 y 1.
                 *
                 * Utiliza la misma variable ocupacion
                 * que se empleó para calcular
                 * el porcentaje.
                 *
                 * drawStopIndicator = {} evita mostrar
                 * el indicador decorativo del extremo.
                 */
                LinearProgressIndicator(

                    progress = {
                        ocupacion
                    },

                    modifier = Modifier

                        .fillMaxWidth()

                        .height(10.dp)

                        .clip(CircleShape),

                    color = colorEstado,

                    trackColor = Color(0xFFEAF0F7),

                    gapSize = 0.dp,

                    drawStopIndicator = {}
                )

                Spacer(
                    modifier = Modifier.height(12.dp)
                )


                // ============================================
                // 40. INFORMACIÓN DE KILOGRAMOS
                // ============================================

                Row(

                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.SpaceBetween
                ) {


                    // ========================================
                    // KILOGRAMOS UTILIZADOS
                    // ========================================

                    Column {

                        Text(

                            text = "Usados",

                            fontSize = 12.sp,

                            color = Gris
                        )

                        Text(

                            text = formatoKg(inventario.totalKg),

                            modifier = Modifier.testTag("inicio_kg_usados"),

                            fontSize = 13.sp,

                            fontWeight = FontWeight.SemiBold
                        )
                    }


                    // ========================================
                    // CAPACIDAD TOTAL
                    // ========================================

                    Column(

                        horizontalAlignment = Alignment.End
                    ) {

                        Text(

                            text = "Total",

                            fontSize = 12.sp,

                            color = Gris
                        )

                        Text(

                            // Capacidad de ejemplo
                            text = if (sinCapacidad) "—" else formatoKg(inventario.capacidadKg),

                            modifier = Modifier.testTag("inicio_capacidad"),

                            fontSize = 13.sp,

                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
