package com.cafesmart.app.ui.screens.purchase

import com.cafesmart.app.ui.components.MarcoPasoConPie
import com.cafesmart.app.ui.components.TarjetaFecha
import com.cafesmart.app.ui.components.CalendarioCafeSmart
import com.cafesmart.app.viewmodel.limites.ayudaPrecioKg
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.purchase.CafeFormulario
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.purchase.tiposCafe
import com.cafesmart.app.ui.components.AppIcons
import com.cafesmart.app.ui.components.AppTextField
import com.cafesmart.app.ui.components.ChoiceButton
import com.cafesmart.app.ui.components.ContinueButton
import com.cafesmart.app.ui.components.MarcaSeleccionado
import com.cafesmart.app.ui.components.TotalConEtiqueta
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
import com.cafesmart.app.ui.theme.SurfaceSelected
import com.cafesmart.app.ui.theme.TextMuted
import com.cafesmart.app.ui.theme.TextSecondary
import com.cafesmart.app.ui.theme.WarningBg
import com.cafesmart.app.ui.theme.WarningText
import com.cafesmart.app.viewmodel.purchase.AYUDA_CALIDAD
import com.cafesmart.app.viewmodel.purchase.AYUDA_TIPO_CAFE
import com.cafesmart.app.viewmodel.purchase.CafeEnPantalla
import com.cafesmart.app.viewmodel.purchase.AYUDA_PESO
import com.cafesmart.app.viewmodel.purchase.LEYENDA_OBLIGATORIO
import com.cafesmart.app.viewmodel.purchase.PurchaseUiState
import com.cafesmart.app.viewmodel.purchase.cabeElPie
import com.cafesmart.app.viewmodel.purchase.cabeElPieCompleto

// Paso 2: ¿Que cafe compras?
// Vista (MVVM): no tiene logica. Recibe el estado del ViewModel ya listo
// (true/false y textos) y avisa cada accion con una lambda.
// Solo recuerda si el calendario esta abierto, que es algo visual.
// Diseño: Figma "Compras / Paso 2 / Mejora UX - Amelia" (frame 4499:1900).
@OptIn(ExperimentalLayoutApi::class)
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
    // Con el teclado abierto se ocultan los totales del pie fijo: queda mas espacio para el campo que se esta escribiendo.
    // Al cerrarlo vuelven. Es solo visual: los valores y los calculos siguen en el ViewModel.
    val tecladoAbierto = WindowInsets.isImeVisible

    // BoxWithConstraints da el alto de la pantalla, para decidir cuanto pie fijo cabe (ver PieDelPaso2.kt).
    BoxWithConstraints(modifier.fillMaxSize()) {
        val densidad = LocalDensity.current
        // imeAnimationTarget: el alto que tendra el teclado al terminar de abrirse, asi el pie no salta a media animacion.
        val altoTeclado = with(densidad) {
            WindowInsets.imeAnimationTarget.exclude(WindowInsets.navigationBars).getBottom(this).toDp()
        }
        // Aviso de bodega y totales fijos abajo solo si la pantalla es alta para el tamano de letra.
        val pieCompleto = cabeElPieCompleto(maxHeight.value, densidad.fontScale)
        // Con el teclado abierto y muy poco alto (telefono girado) el pie se oculta hasta cerrarlo, como en Secado.
        val hayPie = !tecladoAbierto || cabeElPie((maxHeight - altoTeclado).value, densidad.fontScale)

        // MarcoPasoConPie: el contenido se desplaza y el pie queda fijo abajo, como en los pasos 1 y 3.
        // Con imePadding la pantalla se encoge al salir el teclado y el campo con foco sube a la vista.
        MarcoPasoConPie(
            contenido = {
                PurchaseHeader(paso = 2, pregunta = "¿Qué café compras?", onBack = onBack, modifier = Modifier.testTag("compra_paso2_encabezado"))

                Column(
                    // Las testTag de esta pantalla solo sirven a las pruebas (no cambian nada de lo que se ve).
                    modifier = Modifier.padding(horizontal = Spacing.s20, vertical = Spacing.s12).testTag("compra_paso2_contenido"),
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

                    TarjetaFecha(
                        // "Hoy, 12 dic. 2026" cabe en una línea junto a "Cambiar"; TalkBack lee la fecha completa.
                        etiqueta = "Fecha de compra", fecha = estado.fechaTextoCorto, onCambiar = { mostrarCalendario = true },
                        modifier = Modifier.testTag("compra_fecha"), descripcionFecha = estado.fechaTexto
                    )

                    // Si no caben en el pie fijo, el aviso de bodega y los totales van al final del contenido.
                    if (!pieCompleto) TotalesPaso2(estado)
                }
            },
            pie = {
                // Relleno compacto (12 arriba y abajo): el formulario de este paso es largo y el pie le roba menos alto.
                // Los márgenes de la barra de navegación de Android se suman aparte.
                if (hayPie) {
                    PurchaseBottomBar(compacto = true, modifier = Modifier.testTag("compra_paso2_pie")) {
                        if (pieCompleto) {
                            AnimatedVisibility(visible = !tecladoAbierto) { TotalesPaso2(estado) }
                        }
                        PendingMessage(mensaje = estado.mensajePendientePaso2)
                        ContinueButton(text = "Continuar", enabled = estado.cafesListos, onClick = onContinuar)
                    }
                }
            }
        )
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

// Aviso de bodega y totales del paso 2. Van en el pie fijo si cabe; si no, al final del contenido.
@Composable
private fun TotalesPaso2(estado: PurchaseUiState) {
    Column(
        modifier = Modifier.testTag("compra_paso2_totales"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s8)
    ) {
        // Avisa antes del paso 3 si la compra deja la bodega casi llena o la supera (no bloquea).
        estado.avisoCapacidad?.let {
            AvisoCapacidadCard(
                titulo = it.titulo, mensaje = it.mensajePaso2, estilo = EstiloAviso.ALERTA,
                porcentaje = it.porcentajeDespues, compacto = true
            )
        }
        // Gris mientras no hay totales; azul cuando ya hay valores.
        val color = if (estado.hayTotales) PrimaryDark else TextMuted
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s12)
        ) {
            TotalConEtiqueta(
                etiqueta = "Total kg", valor = estado.totalKgTexto, color = color,
                modifier = Modifier.weight(1f)
            )
            TotalConEtiqueta(
                etiqueta = "Total estimado", valor = estado.totalEstimadoTexto, color = color,
                modifier = Modifier.weight(1f), alineadoALaDerecha = true
            )
        }
    }
}

// Tira pequena con el resumen de un cafe que no se esta editando: ahorra espacio.
// Arriba el titulo con Editar y Quitar; debajo, a todo el ancho, el detalle y el subtotal. Asi el precio no se parte
// entre dos lineas ("$" en una y "15.000" en otra).
@Composable
private fun TiraCafe(cafe: CafeEnPantalla, onEditar: () -> Unit, onQuitar: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("compra_tira_${cafe.numero}")
            .background(SurfaceCard, AppShapes.medium)
            .border(1.dp, BorderDefault, AppShapes.medium)
            .padding(start = Spacing.s16, top = Spacing.s4, bottom = Spacing.s12, end = Spacing.s4)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // weight(1f): el titulo ocupa el espacio libre y deja los botones a la derecha
            Text(text = cafe.tituloTira, style = AppTypography.titleCard, modifier = Modifier.weight(1f))
            // Relleno lateral menor que el de TextButton; el alto tactil sigue siendo de 48 dp.
            TextButton(onClick = onEditar, contentPadding = PaddingValues(horizontal = Spacing.s8)) {
                Text(text = "Editar", style = AppTypography.buttonLink)
            }
            TextButton(onClick = onQuitar, contentPadding = PaddingValues(horizontal = Spacing.s8)) {
                Text(text = "Quitar", style = AppTypography.buttonLink.copy(color = ErrorText))
            }
        }
        Column(modifier = Modifier.padding(end = Spacing.s12)) {
            Text(text = sinCortarCifras(cafe.detalleTira), style = AppTypography.bodyMd)
            // El subtotal solo aparece cuando el cafe esta completo
            if (cafe.totalTira.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Subtotal: ", style = AppTypography.bodyMd)
                    Text(text = sinCortarCifras(cafe.totalTira), style = AppTypography.valueStrongBold)
                }
            }
        }
    }
}

// Cambia el espacio de "$ 15.000" y de "12,5 kg" por uno que no se parte: si la linea no alcanza, baja la cifra
// completa con su simbolo. Solo cambia como se dibuja; el texto del ViewModel es el mismo.
private fun sinCortarCifras(texto: String): String =
    texto.replace("$ ", "$\u00A0").replace(" kg", "\u00A0kg")

// Titulo de un campo obligatorio: se ve "Tipo de café *" y TalkBack dice "Tipo de café, obligatorio".
@Composable
private fun TituloObligatorio(texto: String) {
    Text(
        text = "$texto *",
        style = AppTypography.labelField,
        modifier = Modifier.clearAndSetSemantics { contentDescription = "$texto, obligatorio" }
    )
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
            .testTag("compra_tarjeta_${cafe.numero}")
            .background(SurfaceCard, AppShapes.medium)
            .border(1.dp, BorderDefault, AppShapes.medium)
            .padding(start = Spacing.s16, top = Spacing.s12, end = Spacing.s16, bottom = Spacing.s16),
        verticalArrangement = Arrangement.spacedBy(Spacing.s12)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Café ${cafe.numero}",
                style = AppTypography.titleScreen.copy(color = PrimaryDark),
                modifier = Modifier.semantics { heading() }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Explica el asterisco una sola vez por tarjeta, sin sumar una linea de alto.
                Text(
                    text = LEYENDA_OBLIGATORIO,
                    style = AppTypography.helper,
                    modifier = Modifier.semantics { contentDescription = "Los campos con asterisco son obligatorios" }
                )
                // "Quitar" solo aparece cuando hay mas de un cafe.
                if (cafe.puedeQuitar) {
                    TextButton(onClick = onQuitar, contentPadding = PaddingValues(horizontal = Spacing.s8)) {
                        Text(text = "Quitar", style = AppTypography.buttonLink.copy(color = ErrorText))
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                TituloObligatorio("Tipo de café")
                Text(text = AYUDA_TIPO_CAFE, style = AppTypography.helper)
            }
            // selectableGroup: TalkBack lee las cuatro opciones como un grupo de los que se elige uno.
            Column(
                modifier = Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(Spacing.s8)
            ) {
                // chunked(2) parte la lista en filas de 2: [Verde, Seco], [Pasilla, Trillado]
                tiposCafe.chunked(2).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s12)) {
                        fila.forEach { tipo ->
                            ChoiceButton(
                                text = tipo,
                                // Queda seleccionado el tipo que coincide con el de esta tarjeta.
                                selected = cafe.tipoCafe == tipo,
                                onClick = { onTipoCafeChange(tipo) },
                                conMarca = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics { role = Role.RadioButton }
                                    .testTag("compra_tipo_$tipo")
                            )
                        }
                    }
                }
            }
            // Solo Verde y Seco tienen descripcion; Pasilla y Trillado quedan sin texto (decision pendiente).
            cafe.descripcionTipo?.let {
                Text(
                    text = it,
                    style = AppTypography.helper.copy(color = TextSecondary),
                    modifier = Modifier.testTag("compra_descripcion_tipo")
                )
            }
        }

        SelectorCalidad(calidad = cafe.calidad, onCalidadChange = onCalidadChange)

        // Peso y precio uno debajo del otro: cada ayuda cabe en una linea y los campos son mas anchos.
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s12)) {
            VisibleAlEscribir(aviso = cafe.errorPeso) { visible ->
                AppTextField(
                    label = "Peso (kg)",
                    obligatorio = true,
                    // Alto minimo de 48 dp en lugar de 56; crece si la letra del sistema es grande.
                    compact = true,
                    value = cafe.peso,
                    onValueChange = onPesoChange,
                    placeholder = "Ej. 1.500",
                    keyboardType = KeyboardType.Decimal,
                    // Siempre visible: el punto es de miles y la coma de decimales (evita registrar 1,5 en vez de 1.500).
                    helper = AYUDA_PESO,
                    error = cafe.errorPeso,
                    modifier = visible
                        .fillMaxWidth()
                        .testTag("compra_peso_${cafe.numero}")
                )
            }
            VisibleAlEscribir(aviso = cafe.errorPrecio) { visible ->
                AppTextField(
                    label = "Precio por kg",
                    obligatorio = true,
                    compact = true,
                    // El ViewModel entrega el precio ya con punto de miles.
                    value = cafe.precio,
                    onValueChange = onPrecioChange,
                    placeholder = "14.000",
                    keyboardType = KeyboardType.Number,
                    leadingText = "$",
                    // Sale de los límites unificados: hoy "Entre $ 1.000 y $ 100.000.".
                    helper = ayudaPrecioKg(),
                    error = cafe.errorPrecio ?: if (precioTerminado) cafe.errorPrecioAlSalir else null,
                    modifier = visible
                        .fillMaxWidth()
                        .onFocusChanged { foco -> precioTerminado = !foco.hasFocus && cafe.precio.isNotEmpty() }
                        .testTag("compra_precio_${cafe.numero}")
                )
            }
        }
    }
}

/**
 * Mientras el campo tiene el foco y el teclado se abre (o cambia de alto), desplaza la pantalla para que se vea el
 * bloque completo: titulo, campo y su ayuda o error. Sin esto Compose solo sube la caja de texto y el error de abajo
 * quedaba tapado por el pie.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VisibleAlEscribir(aviso: String?, contenido: @Composable (Modifier) -> Unit) {
    val solicitud = remember { BringIntoViewRequester() }
    var enfocado by remember { mutableStateOf(false) }
    val tecladoAbajo = WindowInsets.ime.getBottom(LocalDensity.current)
    // aviso: si aparece o cambia el error mientras se escribe, tambien se vuelve a mostrar el bloque.
    LaunchedEffect(enfocado, tecladoAbajo, aviso) {
        if (enfocado && tecladoAbajo > 0) solicitud.bringIntoView()
    }
    contenido(Modifier.bringIntoViewRequester(solicitud).onFocusEvent { enfocado = it.hasFocus })
}

// Tres botones de calidad, cada uno con su icono en un circulo de color
@Composable
private fun SelectorCalidad(calidad: Calidad?, onCalidadChange: (Calidad) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
            TituloObligatorio("Calidad")
            Text(text = AYUDA_CALIDAD, style = AppTypography.helper)
        }
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s12)
        ) {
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
                        // Minimo 72 dp (antes 88 fijos): si la letra del sistema es grande, crece en vez de cortar.
                        .heightIn(min = 72.dp)
                        .semantics { role = Role.RadioButton }
                        .testTag("compra_calidad_${opcion.etiqueta}")
                ) {
                    // Con alto minimo (no fijo) fillMaxSize ya no centra: la caja mide 72 dp o mas y centra el contenido.
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = Spacing.s8),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Spacing.s4)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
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
                        // Chulo: la eleccion no depende solo del color.
                        if (activa) {
                            MarcaSeleccionado(modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.s6))
                        }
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
            .testTag("compra_agregar")
            .height(48.dp)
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

@Preview(showBackground = true, widthDp = 320, heightDp = 568, fontScale = 1.3f)
@Composable
// Preview en pantalla pequena con letra grande y la tarjeta vacia.
private fun Paso2PequenaPreview() {
    CafesmartTheme {
        PurchaseStep2Screen(
            estado = PurchaseUiState(paso = 2, cafes = listOf(CafeFormulario())),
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
