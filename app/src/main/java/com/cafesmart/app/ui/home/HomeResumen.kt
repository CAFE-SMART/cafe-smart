package com.cafesmart.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.cafesmart.app.data.finanzas.TipoMovimiento
import com.cafesmart.app.ui.components.AppIcons
import com.cafesmart.app.viewmodel.home.HomeUiState
import com.cafesmart.app.viewmodel.home.MovimientoHoy
import com.cafesmart.app.viewmodel.purchase.formatoKg
import com.cafesmart.app.viewmodel.purchase.formatoMiles

/**
 * TituloSeccion muestra el título de una sección y su botón a la derecha.
 *
 * titulo: nombre de la sección.
 * accion: texto del botón ("Ver más", "Ver todos").
 * onAccion: función que se ejecuta al pulsarlo.
 */
@Composable
internal fun TituloSeccion(titulo: String, accion: String, onAccion: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(titulo, Modifier.weight(1f), color = InicioTexto, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Row(
            Modifier
                .heightIn(min = 32.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFEEF1F5))
                .clickable(role = Role.Button, onClick = onAccion)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val gris = Color(0xFF475569)
            Text(accion, color = gris, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Icon(AppIcons.ChevronRight, null, Modifier.size(14.dp), tint = gris)
        }
    }
}

/**
 * Tarjeta con lo comprado, vendido y gastado hoy.
 *
 * mostrarBodega: Inicio añade debajo la capacidad de bodega; la pantalla "Hoy" no.
 */
@Composable
internal fun ResumenDeHoy(estado: HomeUiState, mostrarBodega: Boolean = false) {
    Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DatoDeHoy("Compré", pesoIndicador(estado.delDia.kgComprados), InicioAzul, Modifier.weight(1f))
                DatoDeHoy("Vendí", pesoIndicador(estado.kgVendidos), InicioVerde, Modifier.weight(1f))
                DatoDeHoy("Gasté", AnnotatedString(dinero(estado.gastosDeHoy)), InicioAmbar, Modifier.weight(1f))
            }
            if (mostrarBodega) CapacidadBodega(estado.inventario)
        }
    }
}

// "kg" va más pequeño que el número. buildAnnotatedString permite dos tamaños en un mismo texto.
private fun pesoIndicador(kg: Double) = buildAnnotatedString {
    append(formatoKg(kg).removeSuffix(" kg"))
    withStyle(SpanStyle(fontSize = 0.65.em)) { append(" kg") }
}

private fun dinero(monto: Long) = "$ " + formatoMiles(monto)

/** Un indicador del día. autoSize encoge los números largos para que no bajen de línea. */
@Composable
private fun DatoDeHoy(titulo: String, valor: AnnotatedString, color: Color, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFEAF0F6)),
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(
                titulo, maxLines = 1, softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 13.sp),
                style = TextStyle(color = Color(0xFF475569)),
            )
            BasicText(
                valor, maxLines = 1, softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 4.sp, maxFontSize = 20.sp),
                style = TextStyle(color = color, fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

/**
 * Una compra, venta o gasto del día.
 *
 * resumida: en Inicio el título es el tipo ("Compra"); en la pantalla "Hoy", que ya separa por tipo,
 * es el productor, el cliente o la categoría del gasto.
 */
@Composable
internal fun FilaMovimientoHoy(movimiento: MovimientoHoy, resumida: Boolean = false) {
    val (tipo, icono, color, fondo) = when (movimiento.tipo) {
        TipoMovimiento.COMPRA -> AparienciaMovimiento("Compra", AppIcons.ShoppingCart, InicioAzul, Color(0xFFDBEAFE))
        TipoMovimiento.VENTA -> AparienciaMovimiento("Venta", AppIcons.Banknote, InicioVerde, Color(0xFFDCFCE7))
        TipoMovimiento.GASTO -> AparienciaMovimiento("Gasto", AppIcons.ClipboardList, InicioAmbar, Color(0xFFFEF3C7))
    }
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("movimiento_inicio"),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, InicioBorde),
    ) {
        Row(
            Modifier.heightIn(min = 53.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(34.dp).background(fondo, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icono, null, Modifier.size(22.dp), tint = color)
            }
            Column(Modifier.weight(1.8f)) {
                Text(if (resumida) tipo else movimiento.titulo, color = InicioTexto, fontSize = 14.sp, lineHeight = 17.sp)
                Text(movimiento.detalle, color = InicioGris, fontSize = 12.sp, lineHeight = 15.sp)
            }
            BasicText(
                dinero(movimiento.montoPesos), Modifier.weight(1f), maxLines = 1, softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = 14.sp),
                style = TextStyle(color = color, fontWeight = FontWeight.Medium, textAlign = TextAlign.End),
            )
        }
    }
}

private data class AparienciaMovimiento(val tipo: String, val icono: ImageVector, val color: Color, val fondo: Color)

/** Recuadro punteado para una sección sin datos. Nunca se rellena con datos de ejemplo. */
@Composable
internal fun MensajeVacioInicio(texto: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .drawBehind {
                drawRoundRect(
                    InicioBorde, cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
                )
            }
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, color = InicioGris, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}
