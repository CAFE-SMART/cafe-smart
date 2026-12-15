package com.cafesmart.app.ui.screens.sale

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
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
import com.cafesmart.app.viewmodel.sale.ClavePrecio
import com.cafesmart.app.viewmodel.sale.GrupoCalidad
import com.cafesmart.app.viewmodel.sale.ModoVenta
import com.cafesmart.app.viewmodel.sale.ResumenTipoCalidad
import com.cafesmart.app.viewmodel.sale.SaleUiState
import com.cafesmart.app.viewmodel.sale.SubloteEnPantalla
import kotlinx.coroutines.launch

// Paso 2 de Ventas: ¿Qué café vendes?
// Vista (MVVM): no tiene logica. Todo llega calculado en el estado (textos, errores, true/false)
// y cada accion sale por una lambda.
// Cada calidad es una tarjeta: primero su precio (uno para todos sus sublotes) y debajo los sublotes.
// Los totales y "Continuar" quedan fijos abajo.
@Composable
fun SaleStep2Screen(
    estado: SaleUiState,
    onTipoCafeChange: (TipoCafe) -> Unit,
    onAlternarTodos: () -> Unit,
    onAlternarSublote: (SubloteConLote) -> Unit,
    onCantidadChange: (Long, String) -> Unit,
    onPrecioChange: (ClavePrecio, String) -> Unit,
    onContinuar: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSalirDePrecio: (ClavePrecio) -> Unit = {},
    onModoVentaChange: (ModoVenta, Boolean) -> Unit = { _, _ -> }
) {
    // LazyColumn: cantidades y precios viven en el ViewModel, así que nada se pierde al desplazar.
    val lista = rememberLazyListState()
    val alcance = rememberCoroutineScope()

    // imePadding(): cuando sale el teclado, la pantalla se encoge para que no tape el campo ni el boton.
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(SurfaceScreen)
            .imePadding()
    ) {
        // Con muy poco alto (teclado abierto en un celular pequeño) se ocultan las cifras del pie.
        val mostrarTotales = maxHeight >= 420.dp
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = lista,
                modifier = Modifier
                    .weight(1f)
                    // Barrita a la derecha: avisa que la lista sigue hacia abajo.
                    .barraDeDesplazamiento(lista),
                contentPadding = PaddingValues(bottom = Spacing.s16),
                verticalArrangement = Arrangement.spacedBy(Spacing.s12)
            ) {
                item(key = "encabezado") {
                    PurchaseHeader(paso = 2, pregunta = "¿Qué café vendes?", onBack = onBack, titulo = "Registro de venta")
                }
                item(key = "modo") {
                    Box(Modifier.padding(start = Spacing.s20, end = Spacing.s20, top = Spacing.s4)) {
                        SelectorModoVenta(modo = estado.modoVenta, onModoVentaChange = { onModoVentaChange(it, false) })
                    }
                }
                if (estado.modoTotal) {
                    val sinCafeTotal = estado.mensajeSinCafeTotal
                    if (sinCafeTotal != null) {
                        item(key = "sin_cafe_total") { MensajeSinCafe(sinCafeTotal) }
                    } else {
                        item(key = "nota_total") {
                            Column(
                                modifier = Modifier.padding(horizontal = Spacing.s20),
                                verticalArrangement = Arrangement.spacedBy(Spacing.s4)
                            ) {
                                Text(
                                    text = "Se venderá todo el café disponible en inventario, de todos los tipos y calidades. Solo falta el precio de cada uno.",
                                    style = AppTypography.bodyMd
                                )
                                Text(
                                    text = "Quitar o cambiar sublotes",
                                    style = AppTypography.labelField.copy(color = PrimaryDark),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable(role = Role.Button) { onModoVentaChange(ModoVenta.PARCIAL, true) }
                                        .padding(vertical = Spacing.s12)
                                )
                            }
                        }
                        items(estado.resumenTotal, key = { "total-${it.clave.tipo.name}-${it.clave.calidad.name}" }) { resumen ->
                            ResumenDeTipoCalidad(
                                resumen = resumen,
                                onPrecioChange = { onPrecioChange(resumen.clave, it) },
                                onSalirDePrecio = { onSalirDePrecio(resumen.clave) }
                            )
                        }
                    }
                } else {
                    item(key = "tipos") {
                        Box(Modifier.padding(start = Spacing.s20, end = Spacing.s20, top = Spacing.s4)) {
                            SelectorTipoCafe(
                                tipos = estado.tipos,
                                elegido = estado.tipoCafe,
                                elegidosPorTipo = estado.tipos.associateWith { estado.elegidosDelTipo(it) },
                                onTipoCafeChange = onTipoCafeChange
                            )
                        }
                    }

                    val mensajeSinCafe = estado.mensajeSinCafe
                    if (mensajeSinCafe != null) {
                        item(key = "sin_cafe") {
                            MensajeSinCafe(mensajeSinCafe)
                        }
                    } else {
                        item(key = "seleccionar_todo") {
                            Box(Modifier.padding(horizontal = Spacing.s20)) {
                                TarjetaSeleccionarTodo(
                                    texto = estado.textoSeleccionarTodo,
                                    marcada = estado.todosElegidos,
                                    aMedias = estado.algunosElegidos,
                                    onClick = onAlternarTodos
                                )
                            }
                        }
                        items(estado.grupos, key = { "calidad-${it.calidad.name}" }) { grupo ->
                            GrupoDeCalidad(
                                grupo = grupo,
                                onAlternarSublote = onAlternarSublote,
                                onCantidadChange = onCantidadChange,
                                onPrecioChange = { onPrecioChange(ClavePrecio(estado.tipoCafe, grupo.calidad), it) },
                                onSalirDePrecio = { onSalirDePrecio(ClavePrecio(estado.tipoCafe, grupo.calidad)) }
                            )
                        }
                    }
                }
            }

            Box(Modifier.padding(horizontal = Spacing.s20, vertical = Spacing.s8)) {
                BloqueDeTotales(
                    etiquetaIzquierda = "Total a vender", valorIzquierdo = estado.totalKgPaso2Texto,
                    etiquetaDerecha = "Total a recibir", valorDerecho = estado.totalARecibirPaso2Texto,
                    color = if (!estado.hayCantidadPorCorregir && estado.totalARecibir > 0) PrimaryDark else TextMuted,
                    habilitado = estado.botonContinuarPaso2Activo,
                    mensajePendiente = estado.mensajePendientePaso2,
                    mostrarTotales = mostrarTotales,
                    enRenglones = LocalDensity.current.fontScale > 1.1f,
                    onContinuar = {
                        // Si algo falta, la lista baja a ese precio o calidad. Antes van el encabezado, el selector de venta
                        // y: en total, la nota (3); en parcial, los tipos y "Seleccionar todo" (4).
                        // Si lo que falta esta en otra pestana, el ViewModel la abre (la lista queda al inicio).
                        val indice = if (estado.modoTotal) estado.indiceResumenPorCorregir else estado.indiceGrupoPorCorregir
                        val antes = if (estado.modoTotal) 3 else 4
                        if (indice >= 0) alcance.launch { lista.animateScrollToItem(antes + indice) }
                        onContinuar()
                    }
                ) {
                    // Aviso cuando lo elegido suma menos del minimo de una venta (5 kg).
                    estado.errorDeTotal?.let { Text(text = it, style = AppTypography.helper.copy(color = ErrorText)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrupoDeCalidad(
    grupo: GrupoCalidad,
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
                        helper = precio.costoTexto.replace("$ ", "$\u00A0"),
                        error = precio.error,
                        modifier = Modifier.padding(Spacing.s16).alSalirDelCampo(onSalirDePrecio)
                    )
                    HorizontalDivider(color = BorderDefault)
                }
                grupo.sublotes.forEachIndexed { indice, fila ->
                    if (indice > 0) HorizontalDivider(color = BorderDefault)
                    // key: el campo de un sublote no debe heredar el texto ni el cursor de otro.
                    key(fila.sublote.sublote.id) {
                        FilaSublote(
                            fila = fila,
                            onAlternar = { onAlternarSublote(fila.sublote) },
                            onCantidadChange = { onCantidadChange(fila.sublote.sublote.id, it) }
                        )
                    }
                }
            }
        }
    }
}

// "Venta total": un tipo y calidad con lo que suma y su precio por kg.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResumenDeTipoCalidad(resumen: ResumenTipoCalidad, onPrecioChange: (String) -> Unit, onSalirDePrecio: () -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.s20),
        verticalArrangement = Arrangement.spacedBy(Spacing.s8)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            EncabezadoCalidad(resumen.clave.calidad, resumen.titulo, resumen.resumen)
            resumen.subtotalTexto?.let { Text(text = it, style = AppTypography.valueStrongBold.copy(color = PrimaryDark)) }
        }
        Surface(
            shape = AppShapes.medium,
            color = SurfaceCard,
            border = BorderStroke(1.dp, BorderDefault),
            modifier = Modifier.fillMaxWidth()
        ) {
            AppTextField(
                label = "Precio por kg",
                value = resumen.precio.texto,
                onValueChange = onPrecioChange,
                placeholder = "20.000",
                keyboardType = KeyboardType.Number,
                leadingText = "$",
                suffixText = "/kg",
                helper = resumen.precio.costoTexto.replace("$ ", "$\u00A0"),
                error = resumen.precio.error,
                modifier = Modifier.padding(Spacing.s16).alSalirDelCampo(onSalirDePrecio)
            )
        }
    }
}

// Un sublote: al tocarlo se elige (y se vende todo lo disponible). Ya elegido muestra el campo de cantidad.
@Composable
private fun FilaSublote(fila: SubloteEnPantalla, onAlternar: () -> Unit, onCantidadChange: (String) -> Unit) {
    val datos: @Composable (Modifier) -> Unit = { modificador ->
        Row(
            modifier = modificador
                .heightIn(min = 48.dp)
                .toggleable(value = fila.elegido, role = Role.Checkbox, onValueChange = { onAlternar() }),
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

    BoxWithConstraints(
        modifier = Modifier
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

// "Venta parcial" / "Venta total" (como en el Figma de respaldo): la activa va en oscuro.
@Composable
private fun SelectorModoVenta(modo: ModoVenta, onModoVentaChange: (ModoVenta) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceSoft, AppShapes.medium)
            .padding(Spacing.s4)
    ) {
        listOf(ModoVenta.PARCIAL to "Venta parcial", ModoVenta.TOTAL to "Venta total").forEach { (opcion, texto) ->
            val activo = opcion == modo
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .background(if (activo) TextPrimary else Color.Transparent, AppShapes.medium)
                    .selectable(selected = activo, role = Role.RadioButton, onClick = { onModoVentaChange(opcion) })
                    .padding(vertical = Spacing.s4),
                contentAlignment = Alignment.Center
            ) {
                Text(text = texto, style = AppTypography.labelField.copy(color = if (activo) OnPrimary else TextStrong))
            }
        }
    }
}

// Pestanas Verde / Seco / Trillado / Pasilla: la activa va en oscuro.
@Composable
private fun SelectorTipoCafe(
    tipos: List<TipoCafe>,
    elegido: TipoCafe,
    elegidosPorTipo: Map<TipoCafe, Int>,
    onTipoCafeChange: (TipoCafe) -> Unit
) {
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
                                // "Seco (2)": la pestana solo filtra; lo elegido en otras pestanas se conserva y se cuenta aqui.
                                text = elegidosPorTipo[tipo]?.takeIf { it > 0 }?.let { "${tipo.etiqueta} ($it)" } ?: tipo.etiqueta,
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
            precios = mapOf(ClavePrecio(TipoCafe.SECO, Calidad.BUENA) to "20000")
        )
    )
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Paso2SinCafePreview() {
    Paso2Preview(SaleUiState(tipoCafe = TipoCafe.PASILLA))
}
