package com.cafesmart.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Colores de la barra.
// private evita que estas variables se utilicen fuera del archivo.
private val Azul = Color(0xFF1D4ED8)
private val Gris = Color(0xFF64748B)

// Las cinco secciones: la ruta que se avisa al pulsar, el nombre que se ve y su ícono.
// Triple agrupa tres valores relacionados en uno solo.
private val secciones = listOf(
    Triple("inicio", "Inicio", AppIcons.Home),
    Triple("compras", "Compras", AppIcons.ShoppingCart),
    Triple("inventario", "Inventario", AppIcons.Archive),
    Triple("ventas", "Ventas", AppIcons.Banknote),
    Triple("ajustes", "Ajustes", AppIcons.Settings),
)

/**
 * BARRA DE NAVEGACIÓN INFERIOR
 *
 * @Composable indica que la función construye una interfaz.
 *
 * selectedRoute: identifica la sección seleccionada.
 *
 * onNavigate: callback que recibe el nombre de la ruta.
 * Por ejemplo, si se pulsa Compras, recibe "compras".
 *
 * (String) -> Unit significa:
 * recibe un String y no devuelve un valor.
 *
 * modifier permite personalizar el componente desde
 * cualquier pantalla que lo reutilice.
 */
@Composable
fun AppBottomBar(
    selectedRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val forma = RoundedCornerShape(36.dp)
    // Barra blanca flotante: separada de los bordes, con sombra y esquinas redondeadas.
    // selectableGroup avisa al lector de pantalla que las cinco opciones forman un solo grupo.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .shadow(8.dp, forma)
            .background(Color.White, forma)
            .border(1.dp, Color(0xFFE2E8F0), forma)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // forEach recorre la lista y dibuja una opción por sección. Todas tienen el mismo ancho (weight)
        // y quedan al mismo nivel; solo la activa se pinta de azul sobre una píldora azul claro.
        secciones.forEach { (ruta, nombre, icono) ->
            val seleccionada = ruta == selectedRoute
            val color = if (seleccionada) Azul else Gris
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (seleccionada) Color(0xFFDBEAFE) else Color.Transparent)
                    .selectable(selected = seleccionada, role = Role.Tab, onClick = { onNavigate(ruta) })
                    .padding(horizontal = 2.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
            ) {
                Icon(icono, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                // Con la letra del teléfono grande el nombre se encoge en vez de cortarse.
                BasicText(
                    nombre, Modifier.fillMaxWidth(), maxLines = 1, softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = 5.sp, maxFontSize = 12.sp),
                    style = TextStyle(
                        color = color,
                        fontWeight = if (seleccionada) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun AppBottomBarPreview() {
    AppBottomBar(selectedRoute = "inicio", onNavigate = {})
}
