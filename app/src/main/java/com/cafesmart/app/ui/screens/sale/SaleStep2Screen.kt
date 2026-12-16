package com.cafesmart.app.ui.screens.sale

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.platform.testTag
import com.cafesmart.app.ui.components.BarraBusqueda
import com.cafesmart.app.ui.components.ContinueButton
import com.cafesmart.app.viewmodel.sale.ModoPiePaso2
import com.cafesmart.app.viewmodel.sale.PLACEHOLDER_BUSCAR_SUBLOTE
import com.cafesmart.app.viewmodel.sale.claveCantidad
import com.cafesmart.app.viewmodel.sale.claveGrupo
import com.cafesmart.app.viewmodel.sale.clavePrecio
import com.cafesmart.app.viewmodel.sale.modoPiePaso2
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.SubloteConLote
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.sale.SubloteElegido
import com.cafesmart.app.data.sale.sublotesParaVenderEjemplo
import com.cafesmart.app.ui.components.AppTextField
import com.cafesmart.app.ui.components.BloqueDeTotales
import com.cafesmart.app.ui.components.Casilla
import com.cafesmart.app.ui.components.EncabezadoCalidad
import com.cafesmart.app.ui.components.MensajeSinCafe
import com.cafesmart.app.ui.components.TarjetaSeleccionarTodo
import com.cafesmart.app.ui.components.alSalirDelCampo
import com.cafesmart.app.ui.components.barraDeDesplazamiento
import com.cafesmart.app.ui.screens.purchase.PurchaseHeader
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.BorderDefault
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.ui.theme.ErrorText
import com.cafesmart.app.ui.theme.OnPrimary
import com.cafesmart.app.ui.theme.PrimaryDark
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.ui.theme.SurfaceCard
import com.cafesmart.app.ui.theme.SurfaceScreen
import com.cafesmart.app.ui.theme.SurfaceSelected
import com.cafesmart.app.ui.theme.SurfaceSoft
import com.cafesmart.app.ui.theme.TextMuted
import com.cafesmart.app.ui.theme.TextPrimary
import com.cafesmart.app.ui.theme.TextStrong
import com.cafesmart.app.viewmodel.sale.GrupoCalidad
import com.cafesmart.app.viewmodel.sale.SaleUiState
import com.cafesmart.app.viewmodel.sale.SubloteEnPantalla

// Paso 2 de Ventas: ¿Qué café vendes?
// Vista (MVVM): no tiene logica. Todo llega calculado en el estado (textos, errores, true/false)
// y cada accion sale por una lambda.
// Cada calidad es una tarjeta: primero su precio (uno para todos sus sublotes) y debajo los sublotes.
// Los totales y "Continuar" quedan fijos abajo; cuanto pie cabe lo decide modoPiePaso2 (Paso2VentasUx.kt).
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaleStep2Screen(
    estado: SaleUiState,
    onTipoCafeChange: (TipoCafe) -> Unit,
    onAlternarTodos: () -> Unit,
    onAlternarSublote: (SubloteConLote) -> Unit,
    onCantidadChange: (Long, String) -> Unit,
    onPrecioChange: (Calidad, String) -> Unit,
    onContinuar: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSalirDePrecio: (Calidad) -> Unit = {},
    onBusquedaSubloteChange: (String) -> Unit = {}
) {
    // LazyColumn: cantidades y precios viven en el ViewModel, así que nada se pierde al desplazar.
    val lista = rememberLazyListState()
    val elementos = elementosPaso2(estado)

    // Salto al primer campo por corregir al pulsar "Continuar". Se busca por clave (no por posición), así
    // sirve aunque el buscador oculte filas. Si el campo estaba oculto, el ViewModel borra la búsqueda y aquí
    // se espera a que la calidad vuelva a la lista.
    var pedidosIrAlError by remember { mutableIntStateOf(0) }
    var objetivo by remember { mutableStateOf<ObjetivoCampo?>(null) }
    val estadoActual by rememberUpdatedState(estado)
    val elementosActuales by rememberUpdatedState(elementos)
    LaunchedEffect(pedidosIrAlError) {
        if (pedidosIrAlError == 0) return@LaunchedEffect
        val destino = withTimeoutOrNull(1_000) {
            snapshotFlow {
                val calidad = estadoActual.calidadPorCorregirPaso2
                val campo = estadoActual.campoPorCorregirPaso2
                val indice = if (calidad == null) -1 else elementosActuales.indexOfFirst { it.clave == claveGrupo(calidad) }
                if (campo != null && indice >= 0) indice to campo else null
            }.filterNotNull().first()
        } ?: return@LaunchedEffect
        lista.animateScrollToItem(destino.first)
        objetivo = ObjetivoCampo(destino.second, pedidosIrAlError)
    }

    // imePadding(): cuando sale el teclado, la pantalla se encoge; maxHeight ya es el alto libre sin teclado.
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(SurfaceScreen)
            .imePadding()
    ) {
        val escalaLetra = LocalDensity.current.fontScale
        val modoPie = modoPiePaso2(maxHeight.value, escalaLetra, WindowInsets.isImeVisible)
        // Pantalla ancha (teléfono girado): en el pie compacto el botón va al lado del total.
        val pieEnFila = maxWidth / escalaLetra >= 560.dp
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = lista,
                modifier = Modifier
                    .weight(1f)
                    .testTag("venta_paso2_lista")
                    // Barrita a la derecha: avisa que la lista sigue hacia abajo.
                    .barraDeDesplazamiento(lista),
                contentPadding = PaddingValues(bottom = Spacing.s16),
                verticalArrangement = Arrangement.spacedBy(Spacing.s12)
            ) {
                items(elementos, key = { it.clave }) { elemento ->
                    when (elemento) {
                        ElementoPaso2.Encabezado ->
                            PurchaseHeader(paso = 2, pregunta = "¿Qué café vendes?", onBack = onBack, titulo = "Registro de venta")
                        ElementoPaso2.Tipos -> Box(Modifier.padding(start = Spacing.s20, end = Spacing.s20, top = Spacing.s4)) {
                            SelectorTipoCafe(tipos = estado.tipos, elegido = estado.tipoCafe, onTipoCafeChange = onTipoCafeChange)
                        }
                        ElementoPaso2.Buscador -> Box(Modifier.padding(horizontal = Spacing.s20)) {
                            BarraBusqueda(
                                valor = estado.busquedaSublote,
                                onValueChange = onBusquedaSubloteChange,
                                placeholder = PLACEHOLDER_BUSCAR_SUBLOTE,
                                onLimpiar = { onBusquedaSubloteChange("") },
                                modifier = Modifier.testTag("venta_paso2_buscador")
                            )
                        }
                        is ElementoPaso2.Mensaje -> MensajeSinCafe(elemento.texto)
                        ElementoPaso2.SeleccionarTodo -> Box(Modifier.padding(horizontal = Spacing.s20)) {
                            TarjetaSeleccionarTodo(
                                texto = estado.textoSeleccionarTodo,
                                marcada = estado.todosElegidos,
                                aMedias = estado.algunosElegidos,
                                onClick = onAlternarTodos
                            )
                        }
                        is ElementoPaso2.Grupo -> GrupoDeCalidad(
                            grupo = elemento.grupo,
                            objetivo = objetivo,
                            onAlternarSublote = onAlternarSublote,
                            onCantidadChange = onCantidadChange,
                            onPrecioChange = { onPrecioChange(elemento.grupo.calidad, it) },
                            onSalirDePrecio = { onSalirDePrecio(elemento.grupo.calidad) }
                        )
                    }
                }
            }

            if (modoPie != ModoPiePaso2.OCULTO) {
                Box(Modifier.padding(horizontal = Spacing.s20, vertical = Spacing.s8).testTag("venta_paso2_pie")) {
                    PieVentaPaso2(
                        estado = estado,
                        modo = modoPie,
                        enFila = pieEnFila,
                        enRenglones = escalaLetra > 1.1f,
                        onContinuar = {
                            onContinuar()
                            pedidosIrAlError++
                        }
                    )
                }
            }
        }
    }
}

// Pedido de mostrar un campo (por su clave). vez cambia en cada "Continuar", para repetir el salto.
private data class ObjetivoCampo(val clave: String, val vez: Int)

// Lo que muestra la lista, cada cosa con una clave estable.
private sealed class ElementoPaso2(val clave: String) {
    data object Encabezado : ElementoPaso2("encabezado")
    data object Tipos : ElementoPaso2("tipos")
    data object Buscador : ElementoPaso2("buscador")
    data object SeleccionarTodo : ElementoPaso2("seleccionar_todo")
    class Mensaje(clave: String, val texto: String) : ElementoPaso2(clave)
    class Grupo(val grupo: GrupoCalidad) : ElementoPaso2(claveGrupo(grupo.calidad))
}

private fun elementosPaso2(estado: SaleUiState): List<ElementoPaso2> = buildList {
    add(ElementoPaso2.Encabezado)
    add(ElementoPaso2.Tipos)
    val sinCafe = estado.mensajeSinCafe
    if (sinCafe != null) {
        add(ElementoPaso2.Mensaje("sin_cafe", sinCafe))
        return@buildList
    }
    if (estado.mostrarBuscadorSublotes) add(ElementoPaso2.Buscador)
    if (estado.mostrarSeleccionarTodo) add(ElementoPaso2.SeleccionarTodo)
    estado.mensajeSinResultadosSublotes?.let { add(ElementoPaso2.Mensaje("sin_resultados", it)) }
    estado.grupos.forEach { add(ElementoPaso2.Grupo(it)) }
}

// Pie fijo: contador de sublotes, totales, aviso y "Continuar", según el espacio (ver ModoPiePaso2).
@Composable
private fun PieVentaPaso2(
    estado: SaleUiState,
    modo: ModoPiePaso2,
    enFila: Boolean,
    enRenglones: Boolean,
    onContinuar: () -> Unit
) {
    val color = if (estado.totalesPaso2Validos) PrimaryDark else TextMuted
    // Aviso cuando lo elegido suma menos del minimo de una venta (5 kg).
    val errorDeTotal: @Composable () -> Unit = {
        estado.errorDeTotal?.let { Text(text = it, style = AppTypography.helper.copy(color = ErrorText)) }
    }
    if (modo != ModoPiePaso2.COMPACTO) {
        val completo = modo == ModoPiePaso2.COMPLETO
        BloqueDeTotales(
            etiquetaIzquierda = "Total a vender", valorIzquierdo = estado.totalKgPaso2Texto,
            etiquetaDerecha = "Total a recibir", valorDerecho = estado.totalARecibirPaso2Texto,
            color = color,
            habilitado = estado.botonContinuarPaso2Activo,
            mensajePendiente = estado.mensajePendientePaso2,
            // Con el teclado abierto solo quedan el aviso y el botón: el campo que se escribe tiene más espacio.
            mostrarTotales = completo,
            enRenglones = enRenglones,
            onContinuar = onContinuar
        ) {
            if (completo) Text(text = estado.sublotesElegidosTexto, style = AppTypography.caption)
            errorDeTotal()
        }
        return
    }
    // Compacto: "3 sublotes · 450 kg" y el total en una línea; con pantalla ancha, el botón al lado.
    val resumen: @Composable (Modifier) -> Unit = { modificador ->
        Column(modifier = modificador, verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
            Text(text = estado.resumenPiePaso2Texto, style = AppTypography.caption)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Total a recibir", style = AppTypography.caption)
                Text(text = estado.totalARecibirPaso2Texto, style = AppTypography.valueStrongBold.copy(color = color))
            }
            errorDeTotal()
            estado.mensajePendientePaso2?.let { Text(text = it, style = AppTypography.helper) }
        }
    }
    Surface(
        shape = AppShapes.medium,
        color = SurfaceCard,
        border = BorderStroke(1.dp, BorderDefault),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (enFila) {
            Row(
                modifier = Modifier.padding(horizontal = Spacing.s16, vertical = Spacing.s8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s16)
            ) {
                resumen(Modifier.weight(1f))
                ContinueButton(enabled = estado.botonContinuarPaso2Activo, onClick = onContinuar, modifier = Modifier.width(240.dp))
            }
        } else {
            Column(
                modifier = Modifier.padding(Spacing.s12),
                verticalArrangement = Arrangement.spacedBy(Spacing.s8)
            ) {
                resumen(Modifier.fillMaxWidth())
                ContinueButton(enabled = estado.botonContinuarPaso2Activo, onClick = onContinuar)
            }
        }
    }
}

/**
 * Mantiene a la vista un campo de la lista (precio de una calidad o fila de un sublote):
 * - mientras tiene el foco y el teclado se abre o cambia de alto (el pie ya no lo tapa: captura 06);
 * - cuando "Continuar" lo señala como el primero por corregir ([objetivo] con su [clave]);
 * - cuando [pedidos] cambia (el sublote recién elegido no se va de la vista al aparecer el precio: captura 05).
 * Es el mismo comportamiento de VisibleAlEscribir en Compras.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CampoVisible(
    clave: String,
    objetivo: ObjetivoCampo?,
    aviso: String?,
    pedidos: Int = 0,
    contenido: @Composable (Modifier) -> Unit
) {
    val solicitud = remember { BringIntoViewRequester() }
    var enfocado by remember { mutableStateOf(false) }
    val tecladoAbajo = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(enfocado, tecladoAbajo, aviso) {
        if (enfocado && tecladoAbajo > 0) solicitud.bringIntoView()
    }
    LaunchedEffect(objetivo) {
        if (objetivo?.clave == clave) solicitud.bringIntoView()
    }
    LaunchedEffect(pedidos) {
        // Un cuadro después: el campo de precio que aparece encima ya está medido.
        if (pedidos > 0) {
            withFrameNanos { }
            solicitud.bringIntoView()
        }
    }
    contenido(Modifier.bringIntoViewRequester(solicitud).onFocusEvent { enfocado = it.hasFocus }.testTag(clave))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrupoDeCalidad(
    grupo: GrupoCalidad,
    objetivo: ObjetivoCampo?,
    onAlternarSublote: (SubloteConLote) -> Unit,
    onCantidadChange: (Long, String) -> Unit,
    onPrecioChange: (String) -> Unit,
    onSalirDePrecio: () -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.s20),
        verticalArrangement = Arrangement.spacedBy(Spacing.s8)
    ) {
        // Si el subtotal no cabe al lado del encabezado, baja a la línea siguiente.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            EncabezadoCalidad(grupo.calidad, grupo.etiqueta, grupo.resumen)
            grupo.subtotalTexto?.let { Text(text = it, style = AppTypography.valueStrongBold.copy(color = PrimaryDark)) }
        }
        Surface(
            shape = AppShapes.medium,
            color = SurfaceCard,
            border = BorderStroke(1.dp, BorderDefault),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                grupo.precio?.let { precio ->
                    CampoVisible(clave = clavePrecio(grupo.calidad), objetivo = objetivo, aviso = precio.error) { visible ->
                        AppTextField(
                            label = "Precio por kg",
                            // El ViewModel entrega el precio ya con punto de miles.
                            value = precio.texto,
                            onValueChange = onPrecioChange,
                            placeholder = "20.000",
                            keyboardType = KeyboardType.Number,
                            leadingText = "$",
                            suffixText = "/kg",
                            // Espacio que no parte la línea entre "$" y la cifra.
                            helper = precio.costoTexto.replace("$ ", "$ "),
                            error = precio.error,
                            modifier = visible.padding(Spacing.s16).alSalirDelCampo(onSalirDePrecio)
                        )
                    }
                    HorizontalDivider(color = BorderDefault)
                }
                grupo.sublotes.forEachIndexed { indice, fila ->
                    if (indice > 0) HorizontalDivider(color = BorderDefault)
                    // key: el campo de un sublote no debe heredar el texto ni el cursor de otro.
                    key(fila.sublote.sublote.id) {
                        FilaSublote(
                            fila = fila,
                            objetivo = objetivo,
                            onAlternar = { onAlternarSublote(fila.sublote) },
                            onCantidadChange = { onCantidadChange(fila.sublote.sublote.id, it) }
                        )
                    }
                }
            }
        }
    }
}

// Un sublote: al tocarlo se elige (y se vende todo lo disponible). Ya elegido muestra el campo de cantidad.
@Composable
private fun FilaSublote(
    fila: SubloteEnPantalla,
    objetivo: ObjetivoCampo?,
    onAlternar: () -> Unit,
    onCantidadChange: (String) -> Unit
) {
    // Solo al elegirlo con un toque (no al volver del paso 3 ni con "Seleccionar todo") se pide mantenerlo a la vista.
    var tocado by remember { mutableStateOf(false) }
    var pedidos by remember { mutableIntStateOf(0) }
    LaunchedEffect(fila.elegido) {
        if (tocado && fila.elegido) pedidos++
        tocado = false
    }
    val datos: @Composable (Modifier) -> Unit = { modificador ->
        Row(
            modifier = modificador
                .heightIn(min = 48.dp)
                .toggleable(value = fila.elegido, role = Role.Checkbox, onValueChange = { tocado = true; onAlternar() }),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s12)
        ) {
            Casilla(marcada = fila.elegido)
            Column {
                Text(text = fila.titulo, style = AppTypography.titleCard)
                Text(text = fila.detalle, style = AppTypography.bodyMd)
            }
        }
    }
    val cantidad: @Composable (Modifier) -> Unit = { modificador ->
        Column(modifier = modificador) {
            AppTextField(
                label = "Cantidad a vender",
                value = fila.cantidadCampo,
                onValueChange = onCantidadChange,
                placeholder = "Ej. 150",
                keyboardType = KeyboardType.Decimal,
                suffixText = "kg",
                error = fila.errorCantidad,
                compact = true,
                seleccionarAlEnfocar = true
            )
            fila.quedanTexto?.let { Text(text = it, style = AppTypography.helper) }
        }
    }

    CampoVisible(
        clave = claveCantidad(fila.sublote.sublote.id),
        objetivo = objetivo,
        aviso = fila.errorCantidad,
        pedidos = pedidos
    ) { visible ->
        BoxWithConstraints(
            modifier = visible
                .fillMaxWidth()
                .background(if (fila.elegido) SurfaceSelected else SurfaceCard)
                .padding(horizontal = Spacing.s16, vertical = Spacing.s8)
        ) {
            // En pantallas angostas el campo va debajo del nombre.
            val angosta = maxWidth < 300.dp
            when {
                !fila.elegido -> datos(Modifier.fillMaxWidth())
                angosta -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                    datos(Modifier.fillMaxWidth())
                    cantidad(Modifier.fillMaxWidth())
                }
                else -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s8)
                ) {
                    datos(Modifier.weight(1f))
                    cantidad(Modifier.width(140.dp))
                }
            }
        }
    }
}

// Pestanas Verde / Seco / Trillado / Pasilla: la activa va en oscuro.
@Composable
private fun SelectorTipoCafe(tipos: List<TipoCafe>, elegido: TipoCafe, onTipoCafeChange: (TipoCafe) -> Unit) {
    val escalaLetra = LocalDensity.current.fontScale
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceSoft, AppShapes.medium)
            .padding(Spacing.s4)
    ) {
        // Con letra grande o pantalla angosta van en dos filas, para que no se corten.
        val porFila = if (maxWidth / escalaLetra < 260.dp) 2 else 4
        Column {
            tipos.chunked(porFila).forEach { fila ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    fila.forEach { tipo ->
                        val activo = tipo == elegido
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .background(if (activo) TextPrimary else Color.Transparent, AppShapes.medium)
                                // selectable: ademas del clic, avisa a TalkBack cual pestana esta activa.
                                .selectable(selected = activo, role = Role.Tab, onClick = { onTipoCafeChange(tipo) })
                                .padding(vertical = Spacing.s4),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tipo.etiqueta,
                                style = AppTypography.labelField.copy(color = if (activo) OnPrimary else TextStrong)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Previews (con estados de ejemplo) ----------------

@Composable
private fun Paso2Preview(estado: SaleUiState) {
    CafesmartTheme {
        SaleStep2Screen(
            estado = estado,
            onTipoCafeChange = {},
            onAlternarTodos = {},
            onAlternarSublote = {},
            onCantidadChange = { _, _ -> },
            onPrecioChange = { _, _ -> },
            onContinuar = {},
            onBack = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Paso2SinElegirPreview() {
    Paso2Preview(SaleUiState())
}

@Preview(showBackground = true, widthDp = 390, heightDp = 1200)
@Composable
private fun Paso2UnaPartePreview() {
    val estado = SaleUiState(inventario = sublotesParaVenderEjemplo())
    val sublote5 = estado.inventario.first { it.sublote.id == 5L }
    Paso2Preview(
        estado.copy(
            elegidos = listOf(SubloteElegido(sublote5, 150.0)),
            precios = mapOf(Calidad.BUENA to "20000")
        )
    )
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Paso2SinCafePreview() {
    Paso2Preview(SaleUiState(tipoCafe = TipoCafe.PASILLA))
}
