package com.cafesmart.app.ui.historial

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.ui.components.AppIcons
import com.cafesmart.app.ui.components.EncabezadoPantalla
import com.cafesmart.app.ui.finance.IconoDinero
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.BorderDefault
import com.cafesmart.app.ui.theme.BorderField
import com.cafesmart.app.ui.theme.BorderSelectedSoft
import com.cafesmart.app.ui.theme.DividerOnBlue
import com.cafesmart.app.ui.theme.ErrorText
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.PrimaryDark
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.ui.theme.SuccessText
import com.cafesmart.app.ui.theme.SurfaceCard
import com.cafesmart.app.ui.theme.SurfaceScreen
import com.cafesmart.app.ui.theme.SurfaceSelected
import com.cafesmart.app.ui.theme.SurfaceSoft
import com.cafesmart.app.ui.theme.TextMuted
import com.cafesmart.app.ui.theme.TextPrimary
import com.cafesmart.app.viewmodel.historial.HistorialOperacionesUiState
import com.cafesmart.app.viewmodel.historial.OperacionHistorial
import com.cafesmart.app.viewmodel.historial.PeriodoHistorial
import com.cafesmart.app.viewmodel.historial.RenglonHistorial
import com.cafesmart.app.viewmodel.historial.ResumenPeriodo
import com.cafesmart.app.viewmodel.historial.TipoOperacionHistorial
import com.cafesmart.app.viewmodel.historial.agruparPorDia
import com.cafesmart.app.viewmodel.historial.resumirPeriodo

// Figma "Compras · Historial de compras" (4355:1143) y "Ventas · Historial de ventas" (4355:1217): filtro por periodo,
// totales y operaciones por día. El detalle y los estados vacíos no están en el Figma. Sin estado propio.

@Composable
fun HistorialOperacionesScreen(
    estado: HistorialOperacionesUiState,
    onBack: () -> Unit,
    onPeriodo: (PeriodoHistorial) -> Unit,
    onAbrir: (Long) -> Unit,
    onCerrarDetalle: () -> Unit,
    onReintentar: () -> Unit,
) {
    val detalle = estado.detalle
    // Con un detalle abierto, "atrás" vuelve a la lista.
    BackHandler(enabled = detalle != null, onBack = onCerrarDetalle)
    val esCompra = estado.tipo == TipoOperacionHistorial.COMPRA

    Column(Modifier.fillMaxSize().background(SurfaceScreen)) {
        if (detalle != null) {
            DetalleOperacion(detalle, onCerrarDetalle)
            return@Column
        }
        EncabezadoPantalla(titulo = if (esCompra) "Historial de compras" else "Historial de ventas", onBack = onBack)
        val delPeriodo = estado.delPeriodo
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.s20, end = Spacing.s20, top = Spacing.s16, bottom = Spacing.s28),
            verticalArrangement = Arrangement.spacedBy(Spacing.s12),
        ) {
            item(key = "filtro") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                    PeriodoHistorial.entries.forEach { periodo ->
                        Chip(periodo.etiqueta, periodo == estado.periodo, Modifier.weight(1f)) { onPeriodo(periodo) }
                    }
                }
            }
            when {
                estado.cargando -> item(key = "cargando") {
                    Box(Modifier.fillMaxWidth().padding(Spacing.s28), Alignment.Center) {
                        CircularProgressIndicator(color = Primary)
                    }
                }
                estado.error != null -> item(key = "error") {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(estado.error, style = AppTypography.bodyMd.copy(color = ErrorText), textAlign = TextAlign.Center)
                        TextButton(onClick = onReintentar) {
                            Text("Reintentar", style = AppTypography.buttonLink.copy(color = Primary))
                        }
                    }
                }
                delPeriodo.isEmpty() -> item(key = "vacio") {
                    val nombre = if (esCompra) "compras" else "ventas"
                    Text(
                        if (estado.operaciones.isEmpty()) "Aún no tienes $nombre registradas."
                        else "No hay $nombre en este periodo.",
                        style = AppTypography.bodyMd.copy(color = TextMuted),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(Spacing.s28).testTag("historial_vacio"),
                    )
                }
                else -> {
                    item(key = "resumen") { Resumen(esCompra, resumirPeriodo(delPeriodo)) }
                    agruparPorDia(delPeriodo, estado.hoy).forEach { grupo ->
                        item(key = "dia-${grupo.etiqueta}") {
                            Text(
                                grupo.etiqueta,
                                style = AppTypography.labelSection.copy(color = TextMuted),
                                modifier = Modifier.padding(top = Spacing.s12),
                            )
                        }
                        items(grupo.operaciones, key = { "op-${it.id}" }) { Fila(it) { onAbrir(it.id) } }
                    }
                }
            }
        }
    }
}

// Alto mínimo (no fijo) para que con letra grande no se corte el texto.
@Composable
private fun Chip(texto: String, activo: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 48.dp)
            .background(if (activo) SurfaceSelected else SurfaceCard, AppShapes.medium)
            .border(BorderStroke(if (activo) 2.dp else 1.dp, if (activo) Primary else BorderField), AppShapes.medium)
            .selectable(selected = activo, role = Role.Tab, onClick = onClick)
            .padding(horizontal = Spacing.s4, vertical = Spacing.s8),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            texto,
            style = AppTypography.labelField.copy(color = if (activo) Primary else TextPrimary),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Resumen(esCompra: Boolean, resumen: ResumenPeriodo) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(SurfaceSelected, AppShapes.large)
            .border(BorderStroke(1.dp, BorderSelectedSoft), AppShapes.large)
            .padding(horizontal = Spacing.s8, vertical = Spacing.s16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Metrica(
            if (esCompra) "Comprado" else "Vendido",
            resumen.kg,
            resumen.total + if (esCompra) " pagados" else " cobrados",
            Modifier.weight(1f),
        )
        Box(Modifier.width(1.dp).height(44.dp).background(DividerOnBlue))
        Metrica(if (esCompra) "Compras" else "Ventas", resumen.cantidad.toString(), "registradas", Modifier.weight(1f))
    }
}

@Composable
private fun Metrica(etiqueta: String, valor: String, nota: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(etiqueta, style = AppTypography.caption.copy(color = TextMuted), textAlign = TextAlign.Center)
        Text(valor, style = AppTypography.valueStrongBold.copy(color = PrimaryDark), textAlign = TextAlign.Center)
        Text(nota, style = AppTypography.helper.copy(color = TextMuted), textAlign = TextAlign.Center)
    }
}

@Composable
private fun Fila(operacion: OperacionHistorial, onClick: () -> Unit) {
    val esCompra = operacion.tipo == TipoOperacionHistorial.COMPRA
    Row(
        Modifier
            .fillMaxWidth()
            .background(SurfaceCard, AppShapes.medium)
            .border(BorderStroke(1.dp, BorderDefault), AppShapes.medium)
            .clickable(onClick = onClick)
            .padding(Spacing.s16)
            .testTag("historial_item_${operacion.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
    ) {
        Box(Modifier.size(40.dp).background(SurfaceSoft, AppShapes.medium), contentAlignment = Alignment.Center) {
            Icon(
                if (esCompra) AppIcons.Package else IconoDinero,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(20.dp),
            )
        }
        val monto: @Composable () -> Unit = {
            Text(
                (if (esCompra) "− " else "+ ") + operacion.total,
                style = AppTypography.valueStrong.copy(color = if (esCompra) TextPrimary else SuccessText),
            )
        }
        // Con letra grande el monto va debajo, igual que en el Historial financiero.
        val montoDebajo = LocalDensity.current.fontScale > 1.3f
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text((if (esCompra) "Compra · " else "Venta · ") + operacion.contacto, style = AppTypography.labelField)
            Text(operacion.cafe, style = AppTypography.helper.copy(color = TextMuted))
            if (montoDebajo) monto()
        }
        if (!montoDebajo) monto()
    }
}

// Detalle: mismo lenguaje visual que el resumen de la lista (tarjeta azul suave, íconos en cajas, tarjetas blancas con borde).
@Composable
private fun DetalleOperacion(operacion: OperacionHistorial, onBack: () -> Unit) {
    val esCompra = operacion.tipo == TipoOperacionHistorial.COMPRA
    EncabezadoPantalla(titulo = if (esCompra) "Detalle de compra" else "Detalle de venta", onBack = onBack)
    LazyColumn(
        Modifier.fillMaxSize().testTag("historial_detalle"),
        contentPadding = PaddingValues(start = Spacing.s20, end = Spacing.s20, top = Spacing.s16, bottom = Spacing.s28),
        verticalArrangement = Arrangement.spacedBy(Spacing.s12),
    ) {
        item { CabeceraDetalle(operacion, esCompra) }
        item {
            Text(
                if (esCompra) "Cafés de la compra" else "Se descontó de estos sublotes",
                style = AppTypography.labelSection.copy(color = TextMuted),
                modifier = Modifier.padding(top = Spacing.s8),
            )
        }
        items(operacion.renglones) { RenglonDetalle(it) }
    }
}

@Composable
private fun CabeceraDetalle(operacion: OperacionHistorial, esCompra: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(SurfaceSelected, AppShapes.large)
            .border(BorderStroke(1.dp, BorderSelectedSoft), AppShapes.large)
            .padding(Spacing.s16),
        verticalArrangement = Arrangement.spacedBy(Spacing.s12),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s12)) {
            CajaIcono(AppIcons.User, fondo = SurfaceCard, tamano = 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (esCompra) "Productor" else "Cliente", style = AppTypography.caption.copy(color = TextMuted))
                Text(operacion.contacto, style = AppTypography.titleCard)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(DividerOnBlue))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            Icon(AppIcons.Calendar, contentDescription = null, tint = Primary, modifier = Modifier.size(18.dp))
            Text(operacion.fecha, style = AppTypography.bodyMd)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            Icon(AppIcons.Package, contentDescription = null, tint = Primary, modifier = Modifier.size(18.dp))
            Text("Total: ${operacion.kg}", style = AppTypography.bodyMd)
        }
        Text(operacion.total, style = AppTypography.valueStrongBold.copy(fontSize = 28.sp, color = PrimaryDark))
    }
}

@Composable
private fun RenglonDetalle(renglon: RenglonHistorial) {
    // Con letra grande el subtotal va debajo, igual que el monto en la lista.
    val subtotalDebajo = LocalDensity.current.fontScale > 1.3f
    val subtotal: @Composable () -> Unit = { Text(renglon.subtotal, style = AppTypography.valueStrong) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(SurfaceCard, AppShapes.medium)
            .border(BorderStroke(1.dp, BorderDefault), AppShapes.medium)
            .padding(Spacing.s16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s12),
    ) {
        CajaIcono(AppIcons.Package, fondo = SurfaceSoft, tamano = 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(renglon.titulo, style = AppTypography.labelField)
            Text(renglon.cantidad, style = AppTypography.helper.copy(color = TextMuted))
            if (subtotalDebajo) subtotal()
        }
        if (!subtotalDebajo) subtotal()
    }
}

@Composable
private fun CajaIcono(icono: ImageVector, fondo: Color, tamano: Dp) {
    Box(Modifier.size(tamano).background(fondo, AppShapes.medium), contentAlignment = Alignment.Center) {
        Icon(icono, contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
    }
}
