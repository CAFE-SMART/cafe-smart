package com.cafesmart.app.ui.finance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.finanzas.FiltroMovimiento
import com.cafesmart.app.data.finanzas.HISTORIAL_SIN_COINCIDENCIAS
import com.cafesmart.app.data.finanzas.HISTORIAL_SIN_COINCIDENCIAS_AYUDA
import com.cafesmart.app.data.finanzas.MovimientoFinanciero
import com.cafesmart.app.data.finanzas.TipoMovimiento
import com.cafesmart.app.data.finanzas.mensajeHistorialVacio
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.ui.components.AppIcons
import com.cafesmart.app.ui.components.BarraBusqueda
import com.cafesmart.app.ui.components.EncabezadoPantalla
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.BorderDefault
import com.cafesmart.app.ui.theme.BorderSelectedSoft
import com.cafesmart.app.ui.theme.ButtonSoft
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.ui.theme.ErrorText
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.ui.theme.SuccessText
import com.cafesmart.app.ui.theme.SurfaceCard
import com.cafesmart.app.ui.theme.SurfaceScreen
import com.cafesmart.app.ui.theme.SurfaceSelected
import com.cafesmart.app.ui.theme.TextMuted
import com.cafesmart.app.ui.theme.TextPrimary
import com.cafesmart.app.viewmodel.finance.HistorialUiState
import com.cafesmart.app.viewmodel.purchase.formatoMiles

// Pantalla "Finanzas · Historial financiero" (Figma, sección NUEVAS de Flujos): «Buscar movimiento» y el filtro por tipo
// arriba, los movimientos agrupados por día y "Ver más movimientos" al final. Sin estado propio: recibe el estado y
// avisa con callbacks.

@Composable
fun HistorialFinancieroScreen(
    estado: HistorialUiState,
    onBack: () -> Unit,
    onFiltro: (FiltroMovimiento) -> Unit,
    onVerMas: () -> Unit,
    onReintentar: () -> Unit,
    onBuscar: (String) -> Unit = {},
) {
    Column(Modifier.fillMaxSize().background(SurfaceScreen)) {
        EncabezadoPantalla(titulo = "Historial financiero", onBack = onBack)
        // Fija bajo el encabezado (fuera de la lista): mientras se escribe, el campo no sale de la pantalla ni pierde
        // el foco. Es la barra común de la app (lupa, X para limpiar y límite de caracteres).
        BarraBusqueda(
            valor = estado.busqueda,
            onValueChange = onBuscar,
            placeholder = "Buscar movimiento",
            onLimpiar = { onBuscar("") },
            modifier = Modifier
                .padding(start = Spacing.s20, end = Spacing.s20, top = Spacing.s16)
                .testTag("historial_buscar")
        )
        // LazyColumn: el historial crece con cada compra, venta y gasto (y con "Ver más"); solo se componen las filas
        // que se ven y las que están por entrar. Los grupos se calculan una vez por estado, no en cada recomposición.
        val grupos = remember(estado) { estado.grupos }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.s20, end = Spacing.s20, top = Spacing.s12, bottom = Spacing.s28),
            verticalArrangement = Arrangement.spacedBy(Spacing.s12)
        ) {
            item(key = "filtro", contentType = "filtro") {
                FiltroDeMovimientos(estado.filtro, onFiltro, Modifier.padding(bottom = Spacing.s4))
            }
            when {
                estado.cargando -> item(key = "cargando") {
                    Box(Modifier.fillMaxWidth().padding(Spacing.s28), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Primary)
                    }
                }
                estado.error != null -> item(key = "error") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(estado.error, style = AppTypography.bodyMd.copy(color = ErrorText))
                        TextButton(onClick = onReintentar) {
                            Text("Reintentar", style = AppTypography.buttonLink.copy(color = Primary))
                        }
                    }
                }
                // Hay movimientos, pero ninguno coincide con lo buscado: no es lo mismo que un historial vacío.
                estado.sinCoincidencias -> item(key = "sin_coincidencias") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.s4),
                        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.s28)
                    ) {
                        Text(HISTORIAL_SIN_COINCIDENCIAS, style = AppTypography.labelField, textAlign = TextAlign.Center)
                        Text(
                            HISTORIAL_SIN_COINCIDENCIAS_AYUDA,
                            style = AppTypography.bodyMd.copy(color = TextMuted),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                estado.filtrados.isEmpty() -> item(key = "vacio") {
                    Text(
                        text = mensajeHistorialVacio(estado.filtro),
                        style = AppTypography.bodyMd,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceSelected, AppShapes.medium)
                            .border(BorderStroke(1.dp, BorderSelectedSoft), AppShapes.medium)
                            .padding(Spacing.s16)
                    )
                }
                else -> {
                    grupos.forEach { grupo ->
                        item(key = "dia-${grupo.etiqueta}", contentType = "dia") {
                            Text(
                                grupo.etiqueta,
                                style = AppTypography.labelSection.copy(color = TextMuted),
                                modifier = Modifier.padding(top = Spacing.s4)
                            )
                        }
                        // La clave junta el día y la posición: un movimiento no tiene id propio en el historial.
                        itemsIndexed(grupo.movimientos, key = { i, _ -> "mov-${grupo.etiqueta}-$i" }, contentType = { _, _ -> "movimiento" }) { _, movimiento ->
                            FilaMovimiento(movimiento)
                        }
                    }
                    if (estado.hayMas) {
                        item(key = "ver_mas") {
                            TextButton(onClick = onVerMas) {
                                Text("Ver más movimientos", style = AppTypography.buttonLink.copy(color = Primary))
                            }
                        }
                    }
                }
            }
        }
    }
}

// Cuatro opciones del mismo ancho; la activa va con borde y fondo azules (como el Figma).
// Responsivo: se mide la etiqueta más larga con la letra actual. Si las cuatro caben, van en una fila; si no (letra
// grande o pantalla angosta), en filas de dos, y si ni así, una por fila. Nunca se corta un nombre ni se achica la
// letra; la altura crece con el texto (mínimo 44 dp para el toque).
@Composable
private fun FiltroDeMovimientos(actual: FiltroMovimiento, onFiltro: (FiltroMovimiento) -> Unit, modifier: Modifier = Modifier) {
    val estilo = AppTypography.labelField
    val medidor = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val densidad = LocalDensity.current
        val anchoEtiqueta = remember(densidad, estilo) {
            with(densidad) { FiltroMovimiento.entries.maxOf { medidor.measure(it.etiqueta, estilo, maxLines = 1).size.width }.toDp() }
        }
        val porFila = filtrosPorFila(maxWidth, anchoEtiqueta + RELLENO_FILTRO * 2, Spacing.s8)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            FiltroMovimiento.entries.chunked(porFila).forEach { fila ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                    fila.forEach { filtro ->
                        val activo = filtro == actual
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .background(if (activo) SurfaceSelected else SurfaceCard, AppShapes.medium)
                                .border(BorderStroke(if (activo) 2.dp else 1.dp, if (activo) Primary else BorderDefault), AppShapes.medium)
                                .selectable(selected = activo, role = Role.Tab, onClick = { onFiltro(filtro) })
                                .padding(horizontal = RELLENO_FILTRO, vertical = Spacing.s8),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = filtro.etiqueta,
                                style = estilo.copy(color = if (activo) Primary else TextPrimary),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

// Margen mínimo a cada lado del texto: con letra 1,0 y 1,1 las cuatro siguen en una fila, como antes.
private val RELLENO_FILTRO = 2.dp

/** Cuántos filtros caben en una fila (4, 2 o 1) si cada uno necesita [anchoFiltro] y van separados por [separacion]. */
internal fun filtrosPorFila(anchoDisponible: Dp, anchoFiltro: Dp, separacion: Dp): Int =
    listOf(4, 2).firstOrNull { n -> anchoFiltro * n + separacion * (n - 1) <= anchoDisponible } ?: 1

@Composable
private fun FilaMovimiento(movimiento: MovimientoFinanciero) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceCard, AppShapes.medium)
            .border(BorderStroke(1.dp, BorderDefault), AppShapes.medium)
            .padding(Spacing.s16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s12)
    ) {
        Box(Modifier.size(40.dp).background(ButtonSoft, AppShapes.medium), contentAlignment = Alignment.Center) {
            Icon(iconoDe(movimiento.tipo), contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
        }
        val suma = movimiento.montoPesos > 0
        val monto: @Composable () -> Unit = {
            Text(
                text = (if (suma) "+ " else "− ") + "$ " + formatoMiles(kotlin.math.abs(movimiento.montoPesos)),
                style = AppTypography.valueStrong.copy(color = if (suma) SuccessText else TextPrimary)
            )
        }
        // Con letra grande (más de 1,3, mismo criterio que el Resumen financiero) el monto va debajo del texto: al lado
        // dejaba tan poco ancho que las palabras se partían («regist-rar»).
        val montoDebajo = LocalDensity.current.fontScale > 1.3f
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(movimiento.titulo, style = AppTypography.labelField)
            if (movimiento.detalle.isNotEmpty()) {
                Text(movimiento.detalle, style = AppTypography.helper.copy(color = TextMuted))
            }
            if (montoDebajo) monto()
        }
        if (!montoDebajo) monto()
    }
}

private fun iconoDe(tipo: TipoMovimiento): ImageVector = when (tipo) {
    TipoMovimiento.VENTA -> IconoDinero
    TipoMovimiento.COMPRA -> AppIcons.Package
    TipoMovimiento.GASTO -> IconoRecibo
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun HistorialConDatosPreview() {
    CafesmartTheme {
        val hoy = Fecha(2, 6, 2026)
        HistorialFinancieroScreen(
            HistorialUiState(
                hoy = hoy,
                cargando = false,
                movimientos = listOf(
                    MovimientoFinanciero(TipoMovimiento.VENTA, hoy, "Venta · Exportadora del Sur S.A.", "Café seco · 200 kg", 2_400_000),
                    MovimientoFinanciero(TipoMovimiento.COMPRA, hoy, "Compra · Carlos Mejía", "Café verde · 25 kg", -350_000),
                    MovimientoFinanciero(TipoMovimiento.GASTO, hoy, "Gasto · Transporte", "Gasto general", -45_000),
                    MovimientoFinanciero(TipoMovimiento.COMPRA, Fecha(1, 6, 2026), "Compra · Sin registrar", "Café verde · 40 kg", -560_000),
                )
            ),
            {}, {}, {}, {}
        )
    }
}

@Preview(showBackground = true, heightDp = 500)
@Composable
private fun HistorialVacioPreview() {
    CafesmartTheme {
        HistorialFinancieroScreen(HistorialUiState(hoy = Fecha(2, 6, 2026), cargando = false), {}, {}, {}, {})
    }
}
