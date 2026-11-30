package com.cafesmart.app.ui.screens.purchase

import com.cafesmart.app.ui.components.CalendarioCafeSmart
import com.cafesmart.app.viewmodel.limites.ayudaPrecioKg
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.purchase.CafeFormulario
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.purchase.tiposCafe
import com.cafesmart.app.ui.components.AppIcons
import com.cafesmart.app.ui.components.AppTextField
import com.cafesmart.app.ui.components.ChoiceButton
import com.cafesmart.app.ui.components.BloqueDeTotales
import com.cafesmart.app.ui.components.AvisoCapacidadCard
import com.cafesmart.app.ui.components.EstiloAviso
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.BorderDashed
import com.cafesmart.app.ui.theme.BorderDefault
import com.cafesmart.app.ui.theme.BorderField
import com.cafesmart.app.ui.theme.BorderSelectedSoft
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.ui.theme.ErrorBg
import com.cafesmart.app.ui.theme.ErrorIcon
import com.cafesmart.app.ui.theme.ErrorText
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.PrimaryDark
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.ui.theme.SurfaceCard
import com.cafesmart.app.ui.theme.SurfaceScreen
import com.cafesmart.app.ui.theme.SurfaceSelected
import com.cafesmart.app.ui.theme.TextMuted
import com.cafesmart.app.ui.theme.WarningBg
import com.cafesmart.app.ui.theme.WarningText
import com.cafesmart.app.viewmodel.purchase.CafeEnPantalla
import com.cafesmart.app.viewmodel.purchase.AYUDA_PESO
import com.cafesmart.app.viewmodel.purchase.PurchaseUiState

// Paso 2: ¿Que cafe compras?
// Vista (MVVM): no tiene logica. Recibe el estado del ViewModel ya listo
// (true/false y textos) y avisa cada accion con una lambda.
// Solo recuerda si el calendario esta abierto, que es algo visual.
@Composable
fun PurchaseStep2Screen(
    estado: PurchaseUiState,
    onTipoCafeChange: (Int, String) -> Unit,
    onCalidadChange: (Int, Calidad) -> Unit,
    onPesoChange: (Int, String) -> Unit,
    onPrecioChange: (Int, String) -> Unit,
    onQuitarCafe: (Int) -> Unit,
    onAbrirCafe: (Int) -> Unit,
    onAgregarCafe: () -> Unit,
    onFechaChange: (Long) -> Unit,
    onContinuar: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    // remember guarda el valor mientras la pantalla este visible.
    // by permite usarlo como una variable normal.
    var mostrarCalendario by remember { mutableStateOf(false) }

    // imePadding(): cuando sale el teclado, la pantalla se encoge para que no tape los campos
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SurfaceScreen)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            PurchaseHeader(paso = 2, pregunta = "¿Qué café compras?", onBack = onBack)

            Column(
                modifier = Modifier.padding(horizontal = Spacing.s20, vertical = Spacing.s16),
                verticalArrangement = Arrangement.spacedBy(Spacing.s12)
            ) {
                // Dibuja una tarjeta por cafe; indice dice a cual tarjeta pertenece cada cambio.
                estado.cafesEnPantalla.forEachIndexed { indice, cafe ->
                    // Solo el cafe abierto muestra el formulario; los demas son tiras pequenas
                    if (cafe.abierto) {
                        TarjetaCafe(
                            cafe = cafe,
                            onTipoCafeChange = { onTipoCafeChange(indice, it) },
                            onCalidadChange = { onCalidadChange(indice, it) },
                            onPesoChange = { onPesoChange(indice, it) },
                            onPrecioChange = { onPrecioChange(indice, it) },
                            onQuitar = { onQuitarCafe(indice) }
                        )
                    } else {
                        TiraCafe(
                            cafe = cafe,
                            onEditar = { onAbrirCafe(indice) },
                            onQuitar = { onQuitarCafe(indice) }
                        )
                    }
                }

                // Solo se puede agregar otro cafe si los anteriores estan completos.
                BotonAgregarCafe(enabled = estado.cafesListos, onClick = onAgregarCafe)
                // Explica por que no se puede agregar otro cafe todavia
                // Se guarda en un val para que Kotlin sepa que no es null dentro del if.
                val mensajeAgregar = estado.mensajeAgregarCafe
                if (mensajeAgregar != null) {
                    Text(text = mensajeAgregar, style = AppTypography.helper)
                }

                TarjetaFecha(fechaTexto = estado.fechaTexto, onCambiar = { mostrarCalendario = true })

                // Gris mientras no hay totales; azul cuando ya hay valores.
                BloqueDeTotales(
                    etiquetaIzquierda = "Total kg", valorIzquierdo = estado.totalKgTexto,
                    etiquetaDerecha = "Total estimado", valorDerecho = estado.totalEstimadoTexto,
                    color = if (estado.hayTotales) PrimaryDark else TextMuted,
                    habilitado = estado.cafesListos,
                    onContinuar = onContinuar,
                    mensajePendiente = estado.mensajePendientePaso2
                ) {
                    // Avisa antes del paso 3 si la compra deja la bodega casi llena o la supera (no bloquea).
                    estado.avisoCapacidad?.let {
                        AvisoCapacidadCard(
                            titulo = it.titulo, mensaje = it.mensajePaso2, estilo = EstiloAviso.ALERTA,
                            porcentaje = it.porcentajeDespues, compacto = true
                        )
                    }
                }
            }
        }
    }

    // El calendario solo existe en pantalla mientras esta abierto.
    if (mostrarCalendario) {
        CalendarioCafeSmart(
            fechaMilis = estado.fechaMilis,
            onFechaChange = onFechaChange,
            onCerrar = { mostrarCalendario = false }
        )
    }
}

// Tira pequena con el resumen de un cafe que no se esta editando: ahorra espacio
@Composable
private fun TiraCafe(cafe: CafeEnPantalla, onEditar: () -> Unit, onQuitar: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceCard, AppShapes.medium)
            .border(1.dp, BorderDefault, AppShapes.medium)
            .padding(start = Spacing.s16, top = Spacing.s12, bottom = Spacing.s12, end = Spacing.s4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // weight(1f): el texto ocupa el espacio libre y deja los botones a la derecha
        Column(modifier = Modifier.weight(1f)) {
            Text(text = cafe.tituloTira, style = AppTypography.titleCard)
            Text(text = cafe.detalleTira, style = AppTypography.bodyMd)
            // El total solo aparece cuando el cafe esta completo
            if (cafe.totalTira.isNotEmpty()) {
                Text(text = cafe.totalTira, style = AppTypography.valueStrongBold)
            }
        }
        TextButton(onClick = onEditar) {
            Text(text = "Editar", style = AppTypography.buttonLink)
        }
        TextButton(onClick = onQuitar) {
            Text(text = "Quitar", style = AppTypography.buttonLink.copy(color = ErrorText))
        }
    }
}

// Tarjeta "Café N": tipo, calidad, peso y precio de un cafe
@Composable
private fun TarjetaCafe(
    cafe: CafeEnPantalla,
    onTipoCafeChange: (String) -> Unit,
    onCalidadChange: (Calidad) -> Unit,
    onPesoChange: (String) -> Unit,
    onPrecioChange: (String) -> Unit,
    onQuitar: () -> Unit
) {
    // true cuando el precio perdió el foco: desde ahí "500" ya se marca en rojo como el peso. Al volver a
    // escribir en el campo se apaga, para no marcar error a mitad de un número.
    var precioTerminado by rememberSaveable(cafe.numero) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceCard, AppShapes.medium)
            .border(1.dp, BorderDefault, AppShapes.medium)
            .padding(Spacing.s16),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Café ${cafe.numero}", style = AppTypography.titleScreen.copy(color = PrimaryDark))
            // "Quitar" solo aparece cuando hay mas de un cafe.
            if (cafe.puedeQuitar) {
                TextButton(onClick = onQuitar) {
                    Text(text = "Quitar", style = AppTypography.buttonLink.copy(color = ErrorText))
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            Text(text = "Tipo de café", style = AppTypography.labelField)
            // chunked(2) parte la lista en filas de 2: [Verde, Seco], [Pasilla, Trillado]
            tiposCafe.chunked(2).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s12)) {
                    fila.forEach { tipo ->
                        ChoiceButton(
                            text = tipo,
                            // Queda seleccionado el tipo que coincide con el de esta tarjeta.
                            selected = cafe.tipoCafe == tipo,
                            onClick = { onTipoCafeChange(tipo) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        SelectorCalidad(calidad = cafe.calidad, onCalidadChange = onCalidadChange)

        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s12)) {
            AppTextField(
                label = "Peso (kg)",
                value = cafe.peso,
                onValueChange = onPesoChange,
                placeholder = "Ej. 1.500",
                keyboardType = KeyboardType.Decimal,
                // Siempre visible: el punto es de miles y la coma de decimales (evita registrar 1,5 en vez de 1.500).
                helper = AYUDA_PESO,
                error = cafe.errorPeso,
                modifier = Modifier.weight(1f)
            )
            AppTextField(
                label = "Precio por kg",
                // El ViewModel entrega el precio ya con punto de miles.
                value = cafe.precio,
                onValueChange = onPrecioChange,
                placeholder = "14.000",
                keyboardType = KeyboardType.Number,
                leadingText = "$",
                // Sale de los límites unificados: hoy "Entre $ 1.000 y $ 100.000.".
                helper = ayudaPrecioKg(),
                error = cafe.errorPrecio ?: if (precioTerminado) cafe.errorPrecioAlSalir else null,
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { foco -> precioTerminado = !foco.hasFocus && cafe.precio.isNotEmpty() }
                    .testTag("compra_precio_${cafe.numero}")
            )
        }
    }
}

// Tres botones de calidad, cada uno con su icono en un circulo de color
@Composable
private fun SelectorCalidad(calidad: Calidad?, onCalidadChange: (Calidad) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        Text(text = "Calidad", style = AppTypography.labelField)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s12)) {
            // entries es la lista de todos los valores del enum Calidad.
            Calidad.entries.forEach { opcion ->
                // true si esta opcion es la elegida.
                val activa = opcion == calidad
                // Icono y colores de cada calidad (solo apariencia)
                val icono = when (opcion) {
                    Calidad.BUENA -> AppIcons.ThumbsUp
                    Calidad.REGULAR -> AppIcons.ArrowRight
                    Calidad.MALA -> AppIcons.ThumbsDown
                }
                val fondoIcono = when (opcion) {
                    Calidad.BUENA -> BorderSelectedSoft
                    Calidad.REGULAR -> WarningBg
                    Calidad.MALA -> ErrorBg
                }
                val colorIcono = when (opcion) {
                    Calidad.BUENA -> Primary
                    Calidad.REGULAR -> WarningText
                    Calidad.MALA -> ErrorIcon
                }
                // Surface es un fondo con forma, borde y clic.
                Surface(
                    onClick = { onCalidadChange(opcion) },
                    selected = activa,
                    shape = AppShapes.medium,
                    color = if (activa) SurfaceSelected else SurfaceCard,
                    border = BorderStroke(
                        width = if (activa) 2.dp else 1.dp,
                        color = if (activa) Primary else BorderField
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(88.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.s8, Alignment.CenterVertically)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(fondoIcono, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icono,
                                contentDescription = null,
                                tint = colorIcono,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = opcion.etiqueta,
                            style = if (activa) AppTypography.labelField.copy(color = PrimaryDark) else AppTypography.labelField
                        )
                    }
                }
            }
        }
    }
}

// Boton con borde punteado: drawBehind dibuja un rectangulo redondeado con linea punteada
@Composable
private fun BotonAgregarCafe(enabled: Boolean, onClick: () -> Unit) {
    // Gris cuando el boton esta desactivado.
    val color = if (enabled) Primary else TextMuted
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .drawBehind {
                drawRoundRect(
                    color = BorderDashed,
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))
                    ),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )
            }
            // clickable hace que la fila responda al toque.
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = AppIcons.Plus, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(Spacing.s8))
        Text(text = "Agregar otro café", style = AppTypography.buttonLink.copy(color = color))
    }
}

// Tarjeta de la fecha: icono, "Fecha de compra", la fecha y el enlace "Cambiar"
@Composable
private fun TarjetaFecha(fechaTexto: String, onCambiar: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceCard, AppShapes.medium)
            .border(1.dp, BorderDefault, AppShapes.medium)
            .padding(start = Spacing.s16, top = Spacing.s8, bottom = Spacing.s8, end = Spacing.s4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = AppIcons.Calendar, contentDescription = null, tint = Primary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(Spacing.s12))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "Fecha de compra", style = AppTypography.caption)
            // El ViewModel entrega el texto listo, por ejemplo "Hoy, 2 de junio de 2026".
            Text(text = fechaTexto, style = AppTypography.valueStrong)
        }
        TextButton(onClick = onCambiar) {
            Text(text = "Cambiar", style = AppTypography.buttonLink)
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
// Preview con un cafe de ejemplo.
private fun Paso2Preview() {
    CafesmartTheme {
        PurchaseStep2Screen(
            estado = PurchaseUiState(
                paso = 2,
                cafes = listOf(CafeFormulario(tipoCafe = "Verde", calidad = Calidad.BUENA, peso = "25", precio = "14000"))
            ),
            onTipoCafeChange = { _, _ -> },
            onCalidadChange = { _, _ -> },
            onPesoChange = { _, _ -> },
            onPrecioChange = { _, _ -> },
            onQuitarCafe = {},
            onAbrirCafe = {},
            onAgregarCafe = {},
            onFechaChange = {},
            onContinuar = {},
            onBack = {}
        )
    }
}
