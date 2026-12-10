package com.cafesmart.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.data.finanzas.TipoMovimiento
import com.cafesmart.app.ui.components.EncabezadoPantalla
import com.cafesmart.app.viewmodel.home.HomeUiState

/** "Ver más" y "Ver todos" de hoy: los totales y, por separado, compras, ventas y gastos del día. */
@Composable
internal fun HoyScreen(estado: HomeUiState, onBack: () -> Unit, onReintentar: () -> Unit) {
    DetalleInicio("Hoy", estado, onBack, onReintentar) {
        val porTipo = estado.movimientos.groupBy { it.tipo }
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("hoy_lista"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
        ) {
            item { ResumenDeHoy(estado) }
            listOf(
                Triple(TipoMovimiento.COMPRA, "Compras", "Sin compras hoy"),
                Triple(TipoMovimiento.VENTA, "Ventas", "Sin ventas hoy"),
                Triple(TipoMovimiento.GASTO, "Gastos", "Sin gastos hoy"),
            ).forEach { (tipo, titulo, vacio) ->
                item {
                    Text(
                        titulo, Modifier.padding(top = 24.dp, bottom = 6.dp),
                        color = InicioTexto, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                    )
                }
                val movimientos = porTipo[tipo].orEmpty()
                if (movimientos.isEmpty()) {
                    item { MensajeVacioInicio(vacio) }
                } else {
                    items(movimientos) { movimiento ->
                        Box(Modifier.padding(bottom = 6.dp)) { FilaMovimientoHoy(movimiento) }
                    }
                }
            }
        }
    }
}

/** Todos los sublotes con café disponible, del más antiguo al más reciente. */
@Composable
internal fun CafeAntiguoScreen(
    estado: HomeUiState,
    onBack: () -> Unit,
    onReintentar: () -> Unit,
    onAbrirSublote: (Long) -> Unit,
) {
    DetalleInicio("Café más antiguo", estado, onBack, onReintentar) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("cafe_antiguo_lista"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Text("Del más antiguo al más reciente", color = InicioGris, fontSize = 13.sp) }
            if (estado.sublotesAntiguos.isEmpty()) item { MensajeVacioInicio(SIN_CAFE_INVENTARIO) }
            items(estado.sublotesAntiguos, key = { it.id }) { sublote ->
                FilaSublote(sublote) { onAbrirSublote(sublote.id) }
            }
        }
    }
}

/** Marco común de las dos pantallas: encabezado con "atrás" y, debajo, la carga, el error o el contenido. */
@Composable
private fun DetalleInicio(
    titulo: String,
    estado: HomeUiState,
    onBack: () -> Unit,
    onReintentar: () -> Unit,
    contenido: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(InicioFondo)) {
        EncabezadoPantalla(titulo, onBack)
        if (estado.cargando || estado.error != null) EstadoCargaInicio(estado, onReintentar) else contenido()
    }
}
