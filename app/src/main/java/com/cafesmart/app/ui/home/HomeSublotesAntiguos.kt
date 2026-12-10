package com.cafesmart.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.viewmodel.home.SubloteInicio
import com.cafesmart.app.viewmodel.purchase.formatoKg

internal const val SIN_CAFE_INVENTARIO = "Aún no tienes café en inventario"

/**
 * FilaSublote muestra un sublote: su número, los kg disponibles, hace cuánto entró, el tipo de café
 * y la calidad (con su color). Al pulsarla se abre el detalle del sublote.
 */
@Composable
internal fun FilaSublote(sublote: SubloteInicio, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag("inicio_sublote_${sublote.id}"),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, InicioBorde),
    ) {
        Row(
            Modifier.height(IntrinsicSize.Min).heightIn(min = 54.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(0.95f).padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EtiquetaSublote("Sublote", TextAlign.Center)
                BasicText(
                    "#${sublote.id}", Modifier.fillMaxWidth(), maxLines = 1, softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = 5.sp, maxFontSize = 22.sp),
                    style = TextStyle(color = InicioTexto, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                )
            }
            VerticalDivider(Modifier.fillMaxHeight(), color = InicioBorde)
            Row(
                Modifier.weight(2.95f).padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    EtiquetaSublote("Cantidad")
                    ValorSublote(formatoKg(sublote.pesoKg))
                }
                Column(Modifier.weight(1f)) {
                    EtiquetaSublote("Comprado")
                    val antiguedad = when (sublote.diasEnBodega) {
                        0 -> "Hoy"
                        1 -> "Hace 1 día"
                        else -> "Hace ${sublote.diasEnBodega} días"
                    }
                    ValorSublote(antiguedad)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    val color = when (sublote.calidad) {
                        Calidad.BUENA -> InicioVerde
                        Calidad.REGULAR -> InicioAmbar
                        Calidad.MALA -> InicioRojo
                    }
                    ValorSublote(sublote.tipo.etiqueta, align = TextAlign.End)
                    ValorSublote(sublote.calidad.etiqueta, color, TextAlign.End)
                }
            }
        }
    }
}

/** Dato de una columna: una sola línea que se encoge si la letra del teléfono es grande. */
@Composable
private fun ValorSublote(texto: String, color: Color = InicioTexto, align: TextAlign = TextAlign.Start) {
    BasicText(
        texto, Modifier.fillMaxWidth(), maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 4.sp, maxFontSize = 14.sp),
        style = TextStyle(color = color, textAlign = align),
    )
}

/** Rótulo pequeño encima de cada dato. */
@Composable
private fun EtiquetaSublote(texto: String, align: TextAlign = TextAlign.Start) {
    BasicText(
        texto, Modifier.fillMaxWidth(), maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 12.sp),
        style = TextStyle(color = InicioGris, textAlign = align),
    )
}
