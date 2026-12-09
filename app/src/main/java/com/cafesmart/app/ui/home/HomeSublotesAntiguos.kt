package com.cafesmart.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.cafesmart.app.ui.components.CafeIcon
import androidx.compose.ui.platform.testTag
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.viewmodel.home.HomeUiState
import com.cafesmart.app.viewmodel.home.SubloteInicio
import com.cafesmart.app.viewmodel.inventory.detallePeso

// ============================================================
// 41. SECCIÓN DE SUBLOTES MÁS ANTIGUOS
// ============================================================

/**
 * SublotesAntiguos muestra los sublotes
 * que aparecen en la pantalla Home.
 *
 * Incluye:
 *
 * - Título de la sección.
 * - Opción para ver todos los sublotes.
 * - Lista de los sublotes de ejemplo.
 *
 * Cada sublote permite ejecutar
 * una acción al ser seleccionado.
 */
@Composable
internal fun SublotesAntiguos(

    estado: HomeUiState,

    onReintentar: () -> Unit,

    onVerSublotes: () -> Unit,

    onAbrirSublote: (Long) -> Unit
) {

    Column(

        modifier = Modifier.padding(

            start = 16.dp,

            end = 16.dp,

            top = 26.dp
        )
    ) {


        // ====================================================
        // 42. TÍTULO DE LA SECCIÓN
        // ====================================================

        TituloSeccion(

            titulo = "Sublotes más antiguos",

            accion = "Ver todos ›",

            onAccion = onVerSublotes
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )


        // ====================================================
        // 43. TARJETA CONTENEDORA DE SUBLOTES
        // ====================================================

        Card(

            modifier = Modifier.fillMaxWidth(),

            shape = RoundedCornerShape(14.dp),

            colors = CardDefaults.cardColors(

                containerColor = Color.White
            )
        ) {

            Column(

                modifier = Modifier.padding(

                    horizontal = 16.dp,

                    vertical = 4.dp
                )
            ) {


                // ============================================
                // 44. RECORRER LA LISTA DE SUBLOTES
                // ============================================

                /**
                 * forEachIndexed recorre los elementos
                 * de una lista.
                 *
                 * Proporciona:
                 *
                 * index: posición del elemento.
                 * sublote: información del sublote.
                 *
                 * Las posiciones comienzan en cero.
                 *
                 * lastIndex es el índice
                 * del último elemento.
                 *
                 * Aquí se utiliza Column porque
                 * solamente existen tres sublotes
                 * dentro de una tarjeta.
                 *
                 * La pantalla principal ya utiliza
                 * LazyColumn para el desplazamiento.
                 */
                // Estados en el mismo orden que Inventario: error, cargando, vacío y lista.
                when {
                    estado.error != null -> {
                        Text(estado.error, color = Texto, fontSize = 14.sp, modifier = Modifier.padding(vertical = 12.dp))
                        TextButton(onClick = onReintentar) { Text("Reintentar", color = AzulOscuro) }
                    }
                    estado.cargando -> CircularProgressIndicator(
                        Modifier.padding(vertical = 16.dp).size(28.dp).testTag("inicio_cargando"), color = Azul
                    )
                    // Mismo texto que el estado vacío de Inventario.
                    estado.sublotesAntiguos.isEmpty() -> Text(
                        "Aún no tienes café en inventario",
                        color = Gris,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 16.dp).testTag("inicio_sin_sublotes"),
                    )
                    else -> estado.sublotesAntiguos.forEachIndexed { index, sublote ->
                        FilaSublote(
                            sublote = sublote,
                            pesoBultoKg = estado.inventario.pesoBultoKg,
                            onClick = { onAbrirSublote(sublote.id) }
                        )
                        if (index != estado.sublotesAntiguos.lastIndex) HorizontalDivider(color = Borde)
                    }
                }
            }
        }
    }
}


// ============================================================
// 47. FILA INDIVIDUAL DE UN SUBLOTE
// ============================================================

/**
 * FilaSublote muestra la información
 * de un sublote dentro de la lista.
 *
 * Contiene:
 *
 * - Ícono del tipo de café.
 * - Tipo de café.
 * - Antigüedad en días.
 * - Peso del sublote.
 * - Estado de calidad.
 * - Flecha para consultar detalles.
 *
 * El color del ícono y el estado
 * dependen de los datos del sublote.
 */
@Composable
private fun FilaSublote(

    sublote: SubloteInicio,

    pesoBultoKg: Double,

    onClick: () -> Unit
) {


    // ========================================================
    // 48. IDENTIFICAR TIPO DE CAFÉ
    // ========================================================

    /**
     * == compara si dos valores son iguales.
     *
     * Si el tipo es "Verde",
     * esVerde tendrá el valor true.
     */
    val esVerde = sublote.tipo == TipoCafe.VERDE


    // ========================================================
    // 49. IDENTIFICAR ESTADO DE CALIDAD
    // ========================================================

    /**
     * Comprueba si el sublote
     * tiene el estado "Regular".
     */
    val regular = sublote.calidad != Calidad.BUENA


    // ========================================================
    // 50. CONTENEDOR DEL SUBLOTE
    // ========================================================

    Row(

        modifier = Modifier

            // Ocupa todo el ancho
            .fillMaxWidth()

            // Permite seleccionar el sublote
            .testTag("inicio_sublote_${sublote.id}")
            .clickable(
                onClick = onClick
            )

            // Espacio vertical
            .padding(
                vertical = 12.dp
            ),

        verticalAlignment = Alignment.CenterVertically
    ) {


        // ====================================================
        // 51. ÍCONO DEL TIPO DE CAFÉ
        // ====================================================

        Box(

            modifier = Modifier

                .size(40.dp)

                .clip(CircleShape)

                // Color según el tipo de café
                .background(

                    if (esVerde) {

                        Color(0xFFE7FAF1)

                    } else {

                        Color(0xFFFFF8E4)
                    }
                ),

            contentAlignment = Alignment.Center
        ) {

            CafeIcon(

                // Ícono según el tipo de café
                name =
                    if (esVerde) {

                        "hoja"

                    } else {

                        "sol"
                    },

                color =
                    if (esVerde) {

                        Verde

                    } else {

                        Color(0xFFD99A00)
                    },

                modifier = Modifier.size(23.dp)
            )
        }


        Spacer(
            modifier = Modifier.width(12.dp)
        )


        // ====================================================
        // 52. TIPO Y ANTIGÜEDAD DEL SUBLOTE
        // ====================================================

        Column(

            modifier = Modifier.weight(1f)
        ) {


            // ================================================
            // TIPO DE CAFÉ
            // ================================================

            Text(

                text = "${sublote.tipo.etiqueta} · Sublote #${sublote.id}",

                fontWeight = FontWeight.SemiBold,

                color = Texto,

                fontSize = 14.sp
            )

            Spacer(
                modifier = Modifier.height(4.dp)
            )


            // ================================================
            // ANTIGÜEDAD EN DÍAS
            // ================================================

            Row(

                verticalAlignment = Alignment.CenterVertically
            ) {

                CafeIcon(

                    name = "calendario",

                    color = Gris,

                    modifier = Modifier.size(13.dp)
                )

                Spacer(
                    modifier = Modifier.width(4.dp)
                )

                /**
                 * ${...} inserta un valor
                 * dentro de una cadena de texto.
                 *
                 * Por ejemplo:
                 *
                 * Si dias es 26,
                 * se mostrará "26 días".
                 */
                Text(

                    text = when (sublote.diasEnBodega) { 0 -> "Hoy"; 1 -> "1 día"; else -> "${sublote.diasEnBodega} días" },

                    color = Gris,

                    fontSize = 12.sp
                )
            }
        }


        // ====================================================
        // 53. PESO Y ESTADO DEL SUBLOTE
        // ====================================================

        Column(

            horizontalAlignment = Alignment.End
        ) {


            // ================================================
            // PESO DEL SUBLOTE
            // ================================================

            Text(

                text = detallePeso(sublote.pesoKg, pesoBultoKg),

                color = AzulOscuro,

                fontSize = 14.sp,

                fontWeight = FontWeight.Bold
            )

            Spacer(
                modifier = Modifier.height(4.dp)
            )


            // ================================================
            // 54. ETIQUETA DE CALIDAD
            // ================================================

            /**
             * Muestra una etiqueta con el estado.
             *
             * Si el estado es Regular,
             * utiliza un fondo amarillo.
             *
             * En caso contrario,
             * utiliza un fondo verde.
             */
            Box(

                modifier = Modifier

                    .clip(
                        RoundedCornerShape(4.dp)
                    )

                    .background(

                        if (regular) {

                            Color(0xFFFFF0BC)

                        } else {

                            Color(0xFFCDF8E0)
                        }
                    )

                    .padding(

                        horizontal = 8.dp,

                        vertical = 3.dp
                    )
            ) {

                Text(

                    text = sublote.calidad.etiqueta,

                    color =
                        if (regular) {

                            Color(0xFF946000)

                        } else {

                            Color(0xFF006747)
                        },

                    fontSize = 11.sp,

                    fontWeight = FontWeight.Medium
                )
            }
        }


        Spacer(
            modifier = Modifier.width(10.dp)
        )


        // ====================================================
        // 55. FLECHA PARA CONSULTAR DETALLES
        // ====================================================

        /**
         * Representa visualmente que el usuario
         * puede abrir el detalle del sublote.
         */
        Text(

            text = "›",

            color = Gris,

            fontSize = 25.sp
        )
    }
}
