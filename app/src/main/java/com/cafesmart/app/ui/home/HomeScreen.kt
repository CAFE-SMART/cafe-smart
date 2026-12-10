package com.cafesmart.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.R
import com.cafesmart.app.ui.components.AppBottomBar
import com.cafesmart.app.ui.components.ContinueButton
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.home.HomeUiState
import com.cafesmart.app.viewmodel.home.MOVIMIENTOS_EN_INICIO
import com.cafesmart.app.viewmodel.home.SUBLOTES_EN_INICIO
import com.cafesmart.app.viewmodel.inventory.resumirInventario

// Colores de Inicio. internal permite usarlos en los demás archivos de ui/home (Home*.kt)
// y el prefijo "Inicio" evita confundirlos con los del tema.
internal val InicioFondo = Color(0xFFF5F6FB)
internal val InicioTexto = Color(0xFF182338)
internal val InicioGris = Color(0xFF62738D)
internal val InicioAzul = Color(0xFF1D4ED8)
internal val InicioVerde = Color(0xFF15803D)
internal val InicioAmbar = Color(0xFFB45309)
internal val InicioRojo = Color(0xFFDC2626)
internal val InicioBorde = Color(0xFFDBE3F0)

/**
 * HomeScreen representa la pantalla de inicio.
 *
 * No lee datos por su cuenta: recibe HomeUiState (viewmodel/home/HomeViewModel.kt), armado con los datos
 * Room de la cuenta activa y con las mismas reglas que Inventario.
 *
 * Los parámetros on... son callbacks: la pantalla solo avisa qué se pulsó y la navegación decide a dónde ir.
 *
 * Muestra, según el estado: cargando o error, el inicio vacío (sin ninguna compra) o las tres secciones.
 */
@Composable
fun HomeScreen(
    estado: HomeUiState = HomeUiState(resumirInventario(emptyList(), 0.0), cargando = false),
    onSalir: () -> Unit = {},
    onRegistrarCompra: () -> Unit = {},
    onVerHoy: () -> Unit = {},
    onVerSublotes: () -> Unit = {},
    onAbrirSublote: (Long) -> Unit = {},
    onReintentar: () -> Unit = {},
    onNavegar: (String) -> Unit = {},
) {
    Scaffold(
        containerColor = InicioFondo,
        bottomBar = { AppBottomBar(selectedRoute = "inicio", onNavigate = onNavegar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            EncabezadoInicio(onSalir)
            when {
                estado.error != null || estado.cargando -> EstadoCargaInicio(estado, onReintentar)
                !estado.tieneCompras -> InicioSinCompras(onRegistrarCompra)
                // LazyColumn desplaza el contenido cuando no cabe (por ejemplo, con la letra grande).
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("inicio_lista"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 30.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TituloSeccion("Resumen de hoy", "Ver más", onVerHoy)
                            ResumenDeHoy(estado, mostrarBodega = true)
                        }
                    }
                    item {
                        Column(
                            modifier = Modifier.testTag("inicio_movimientos"),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TituloSeccion("Movimientos de hoy", "Ver todos", onVerHoy)
                            if (estado.movimientos.isEmpty()) {
                                MensajeVacioInicio("Sin movimientos hoy")
                            } else {
                                estado.movimientos.take(MOVIMIENTOS_EN_INICIO).forEach { FilaMovimientoHoy(it, resumida = true) }
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TituloSeccion("Café más antiguo", "Ver todos", onVerSublotes)
                            if (estado.sublotesAntiguos.isEmpty()) {
                                MensajeVacioInicio(SIN_CAFE_INVENTARIO)
                            } else {
                                estado.sublotesAntiguos.take(SUBLOTES_EN_INICIO).forEach { sublote ->
                                    FilaSublote(sublote) { onAbrirSublote(sublote.id) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Mientras Room responde se ve un indicador; si falla, el mensaje con "Reintentar". */
@Composable
internal fun EstadoCargaInicio(estado: HomeUiState, onReintentar: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        if (estado.error != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(estado.error, color = InicioTexto, textAlign = TextAlign.Center)
                TextButton(onClick = onReintentar, modifier = Modifier.testTag("inicio_reintentar")) {
                    Text("Reintentar")
                }
            }
        } else {
            CircularProgressIndicator(Modifier.size(28.dp).testTag("inicio_cargando"), color = InicioAzul)
        }
    }
}

/**
 * Inicio de una cuenta sin compras: ilustración, explicación y botón para registrar la primera.
 * heightIn + verticalScroll lo dejan centrado y desplazable si no cabe.
 */
@Composable
private fun InicioSinCompras(onRegistrarCompra: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            IlustracionPrimeraCompra()
            Spacer(Modifier.height(16.dp))
            Text(
                "Registra tu primera compra", color = InicioTexto, fontSize = 24.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Para ver tu inventario y empezar a vender.", color = InicioGris, fontSize = 16.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            ContinueButton(text = "Registrar compra", onClick = onRegistrarCompra, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Anillo punteado dibujado con Canvas (como el vacío de Inventario) y, encima, la taza. */
@Composable
private fun IlustracionPrimeraCompra() {
    Box(Modifier.size(230.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val grosor = 2.dp.toPx()
            drawCircle(
                color = Color(0xFFBFDBFE),
                radius = (size.minDimension - grosor) / 2,
                style = Stroke(grosor, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 7.dp.toPx()))),
            )
        }
        Image(painterResource(R.drawable.inicio_taza), contentDescription = null, Modifier.fillMaxSize())
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun HomeScreenPreview() {
    CafesmartTheme { HomeScreen() }
}
