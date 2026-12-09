package com.cafesmart.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.ui.components.CafeIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.cafesmart.app.viewmodel.home.ComprasDelDia
import com.cafesmart.app.viewmodel.purchase.formatoKg

// ============================================================
// 19. TÍTULO REUTILIZABLE PARA LAS SECCIONES
// ============================================================

/**
 * TituloSeccion muestra el título
 * de una sección y una acción opcional.
 *
 * Se utiliza en:
 *
 * - Resumen del día.
 * - Capacidad en bodega.
 * - Sublotes más antiguos.
 *
 * Parámetros:
 *
 * titulo: nombre de la sección.
 * accion: texto que aparece a la derecha.
 * onAccion: función que se ejecuta al pulsar.
 *
 * Si onAccion es null, el elemento
 * funciona solamente como etiqueta.
 */
@Composable
internal fun TituloSeccion(

    titulo: String,

    accion: String,

    onAccion: (() -> Unit)? = null
) {

    Row(

        modifier = Modifier.fillMaxWidth(),

        verticalAlignment = Alignment.CenterVertically
    ) {


        // ====================================================
        // 20. NOMBRE DE LA SECCIÓN
        // ====================================================

        Text(

            text = titulo,

            // Ocupa el espacio disponible
            modifier = Modifier.weight(1f),

            color = Texto,

            fontWeight = FontWeight.Bold,

            fontSize = 17.sp
        )

        Spacer(
            modifier = Modifier.width(8.dp)
        )


        // ====================================================
        // 21. ETIQUETA O BOTÓN DE ACCIÓN
        // ====================================================

        /**
         * Cuando onAccion tiene una función,
         * el elemento puede pulsarse.
         *
         * Cuando es null, solamente muestra
         * una etiqueta informativa.
         *
         * Esto evita crear botones que
         * aparentemente funcionan,
         * pero no ejecutan ninguna acción.
         */
        Box(

            modifier = Modifier

                .clip(
                    RoundedCornerShape(12.dp)
                )

                .background(
                    Color(0xFFDCEAFF)
                )

                .then(

                    onAccion?.let { accionReal ->

                        Modifier.clickable(
                            onClick = accionReal
                        )

                    } ?: Modifier
                )

                .padding(

                    horizontal = 12.dp,

                    vertical = 8.dp
                )
        ) {

            Text(

                text = accion,

                color = Azul,

                fontSize = 12.sp,

                fontWeight = FontWeight.SemiBold
            )
        }
    }
}


// ============================================================
// 22. RESUMEN DEL DÍA
// ============================================================

/**
 * ResumenDelDia muestra los indicadores
 * principales del negocio.
 *
 * Incluye:
 *
 * - Compras.
 * - Ventas.
 * - Kilogramos comprados.
 * - Productores.
 *
 * También incluye un botón
 * para registrar gastos.
 *
 * Actualmente utiliza datos de ejemplo.
 */
@Composable
internal fun MovimientosRecientesInicio(
    estado: com.cafesmart.app.viewmodel.home.EstadoMovimientosInicio,
    ventasConectadas: Boolean,
    onReintentar: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp).testTag("inicio_movimientos")) {
        Text("Movimientos recientes", fontWeight = FontWeight.SemiBold, color = Texto, fontSize = 18.sp)
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Cuatro estados distintos: cargando, error, vacío y lista. Nunca se rellena con datos de ejemplo.
                when (estado) {
                    com.cafesmart.app.viewmodel.home.EstadoMovimientosInicio.Cargando -> CircularProgressIndicator(
                        Modifier.size(28.dp).testTag("movimientos_cargando"), color = Azul
                    )
                    is com.cafesmart.app.viewmodel.home.EstadoMovimientosInicio.Error -> {
                        Text(estado.mensaje, color = Texto)
                        TextButton(onClick = onReintentar, modifier = Modifier.testTag("movimientos_reintentar")) {
                            Text("Reintentar", color = Azul)
                        }
                    }
                    com.cafesmart.app.viewmodel.home.EstadoMovimientosInicio.Vacio -> {
                        Text(
                            com.cafesmart.app.viewmodel.home.TITULO_SIN_MOVIMIENTOS,
                            color = Texto, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("movimientos_vacio"),
                        )
                        Text(com.cafesmart.app.viewmodel.home.TEXTO_SIN_MOVIMIENTOS, color = Gris)
                    }
                    is com.cafesmart.app.viewmodel.home.EstadoMovimientosInicio.Lista -> {
                        // Sin movimientos de hoy se avisa, pero se siguen mostrando los anteriores.
                        if (estado.ningunoHoy) Text(
                            com.cafesmart.app.viewmodel.home.AVISO_SIN_MOVIMIENTOS_HOY,
                            color = Gris, fontSize = 13.sp, modifier = Modifier.testTag("movimientos_ninguno_hoy"),
                        )
                        estado.movimientos.forEach { movimiento ->
                            Column(Modifier.testTag("movimiento_inicio")) {
                                Text(movimiento.titulo, color = Texto, fontWeight = FontWeight.SemiBold)
                                Text("${movimiento.detalle} · ${movimiento.fecha.dia}/${movimiento.fecha.mes}/${movimiento.fecha.anio}", color = Gris)
                            }
                        }
                    }
                }
                if (!ventasConectadas && estado !is com.cafesmart.app.viewmodel.home.EstadoMovimientosInicio.Cargando) {
                    Text("Las ventas aparecerán cuando estén conectadas.", color = Gris, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
internal fun ResumenDelDia(

    delDia: ComprasDelDia,
    ventasHoy: Int?,
    // null = las ventas no están conectadas: se muestra "—", nunca un 0 inventado.
    kgVendidosHoy: Double?,

    onRegistrarGasto: () -> Unit,
    onVerGastos: () -> Unit
) {

    Column(

        modifier = Modifier.padding(

            start = 16.dp,

            end = 16.dp,

            top = 24.dp
        )
    ) {


        // ====================================================
        // 23. TÍTULO DEL RESUMEN
        // ====================================================

        TituloSeccion(

            titulo = "Resumen del día",

            // Es una etiqueta informativa
            accion = "Hoy"
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )


        // ====================================================
        // 24. TARJETA CONTENEDORA DEL RESUMEN
        // ====================================================

        Card(

            modifier = Modifier.fillMaxWidth(),

            shape = RoundedCornerShape(14.dp),

            colors = CardDefaults.cardColors(

                containerColor = Color.White
            )
        ) {

            Column(

                modifier = Modifier.padding(20.dp),

                verticalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {


                // ============================================
                // 25. PRIMERA FILA DE INDICADORES
                // ============================================

                /**
                 * Muestra las compras y ventas
                 * en dos tarjetas del mismo ancho.
                 */
                Row(

                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {


                    // ========================================
                    // COMPRAS
                    // ========================================

                    Box(
                        modifier = Modifier.weight(1f)
                    ) {

                        TarjetaResumen(

                            titulo = "Compras",

                            valor = delDia.compras.toString(),

                            icono = "compras",

                            fondoIcono = Color(0xFFDCEAFF),

                            colorIcono = Color(0xFF2563EB)
                        )
                    }


                    // ========================================
                    // VENTAS
                    // ========================================

                    Box(
                        modifier = Modifier.weight(1f)
                    ) {

                        TarjetaResumen(

                            titulo = "Ventas",

                            // Las ventas todavía no se guardan en Room: no hay un dato real que mostrar.
                            valor = ventasHoy?.toString() ?: "—",

                            icono = "ventas",

                            fondoIcono = Color(0xFFDCF9E8),

                            colorIcono = Color(0xFF16A34A)
                        )
                    }
                }


                // ============================================
                // 26. SEGUNDA FILA DE INDICADORES
                // ============================================

                /**
                 * Muestra kilogramos comprados
                 * y cantidad de productores.
                 */
                Row(

                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {


                    // ========================================
                    // KILOGRAMOS COMPRADOS
                    // ========================================

                    Box(
                        modifier = Modifier.weight(1f)
                    ) {

                        TarjetaResumen(

                            titulo = "Kg comprados",

                            valor = formatoKg(delDia.kgComprados),

                            icono = "balanza",

                            fondoIcono = Color(0xFFFFF0C8),

                            colorIcono = Color(0xFFE99000)
                        )
                    }


                    // ========================================
                    // KILOGRAMOS VENDIDOS (decisión de Amelia: reemplaza "Productores" de RF-G-55)
                    // ========================================

                    Box(
                        modifier = Modifier.weight(1f)
                    ) {

                        TarjetaResumen(

                            titulo = "Kg vendidos",

                            valor = kgVendidosHoy?.let { formatoKg(it) } ?: "—",

                            icono = "balanza",

                            fondoIcono = Color(0xFFEEE7FF),

                            colorIcono = Color(0xFF7C3AED)
                        )
                    }
                }


                // ============================================
                // 27. BOTÓN REGISTRAR GASTO
                // ============================================

                /**
                 * Ejecuta onRegistrarGasto.
                 *
                 * Su función real depende
                 * de la navegación de la aplicación.
                 */
                OutlinedButton(

                    onClick = onRegistrarGasto,

                    modifier = Modifier

                        .fillMaxWidth()

                        .height(48.dp),

                    shape = RoundedCornerShape(12.dp),

                    border = BorderStroke(

                        1.dp,

                        Color(0xFFB7D1FF)
                    )
                ) {

                    CafeIcon(

                        name = "recibo",

                        color = AzulOscuro,

                        modifier = Modifier.size(19.dp)
                    )

                    Spacer(
                        modifier = Modifier.width(8.dp)
                    )

                    Text(

                        text = "Registrar gasto",

                        color = AzulOscuro,

                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(onClick = onVerGastos, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Ver gastos", color = AzulOscuro, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}


// ============================================================
// 28. TARJETA INDIVIDUAL DE RESUMEN
// ============================================================

/**
 * TarjetaResumen es un componente reutilizable.
 *
 * Se utiliza para mostrar los cuatro
 * indicadores del resumen del día.
 *
 * Recibe:
 *
 * titulo: nombre del indicador.
 * valor: cantidad que debe mostrar.
 * icono: nombre del ícono.
 * fondoIcono: fondo del ícono.
 * colorIcono: color del ícono.
 */
@Composable
private fun TarjetaResumen(
    titulo: String,
    valor: String,
    icono: String,
    fondoIcono: Color,
    colorIcono: Color
) {
    val marco = Modifier
        .fillMaxWidth()
        // Altura mínima
        .heightIn(min = 68.dp)
        // Borde de la tarjeta
        .border(
            width = 1.dp,
            color = Borde,
            shape = RoundedCornerShape(12.dp)
        )
        // Espacio interno
        .padding(10.dp)

    // ====================================================
    // 29. ÍCONO DEL INDICADOR
    // ====================================================
    val iconoIndicador: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(fondoIcono),
            contentAlignment = Alignment.Center
        ) {
            CafeIcon(
                name = icono,
                color = colorIcono,
                modifier = Modifier.size(23.dp)
            )
        }
    }

    // ====================================================
    // 30. INFORMACIÓN DEL INDICADOR
    // ====================================================
    val informacion: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier = modifier) {
            // Nombre del indicador: máximo dos líneas; si aun así no cabe, puntos suspensivos.
            Text(
                text = titulo,
                color = Gris,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            // Valor del indicador
            Text(
                text = valor,
                color = Texto,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }

    // Si la etiqueta más larga de la grilla no cabe en una línea junto al ícono (pantalla pequeña o letra aumentada
    // en Ajustes del teléfono), el ícono va encima del texto. Las cuatro tarjetas miden la misma etiqueta, así que
    // cambian juntas y quedan alineadas: antes, con la letra a 1,1 y 375 dp, "Kg comprados" bajaba a dos líneas y
    // su tarjeta quedaba más alta que "Kg vendidos". En un celular común con la letra normal se ve igual que antes.
    val medidor = rememberTextMeasurer()
    val estiloEtiqueta = LocalTextStyle.current.merge(TextStyle(fontSize = 11.sp, lineHeight = 13.sp))
    val densidad = LocalDensity.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val anchoEtiqueta = with(densidad) {
            medidor.measure(ETIQUETA_INDICADOR_MAS_LARGA, estiloEtiqueta).size.width.toDp()
        }
        // Lo que queda junto al ícono: tarjeta − relleno (2 × 10) − ícono (36) − separación (8).
        val angosta = anchoEtiqueta > maxWidth - 64.dp
        if (angosta) {
            Column(
                modifier = marco,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                iconoIndicador()
                informacion(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = marco,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                iconoIndicador()
                informacion(Modifier.weight(1f))
            }
        }
    }
}

// La etiqueta más larga del resumen del día: decide si las cuatro tarjetas llevan el ícono al lado o encima.
internal const val ETIQUETA_INDICADOR_MAS_LARGA = "Kg comprados"
