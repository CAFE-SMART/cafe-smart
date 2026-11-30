package com.cafesmart.app.ui.screens.sale

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.data.sale.SubloteElegido
import com.cafesmart.app.ui.components.AppErrorDialog
import com.cafesmart.app.ui.components.AppIcons
import com.cafesmart.app.ui.components.AppTextField
import com.cafesmart.app.ui.components.BackArrow
import com.cafesmart.app.ui.components.CancelarSheet
import com.cafesmart.app.ui.components.ContinueButton
import com.cafesmart.app.ui.components.SegmentedProgressBar
import com.cafesmart.app.ui.screens.purchase.PurchaseBottomBar
import com.cafesmart.app.ui.components.CalendarioCafeSmart
import com.cafesmart.app.viewmodel.sale.FECHA_MINIMA_VENTA
import com.cafesmart.app.ui.screens.purchase.ResumenPago
import com.cafesmart.app.ui.screens.purchase.TarjetaPersonaYFecha
import com.cafesmart.app.ui.theme.AppShapes
import com.cafesmart.app.ui.theme.AppTypography
import com.cafesmart.app.ui.theme.BorderDefault
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.ui.theme.Spacing
import com.cafesmart.app.ui.theme.SurfaceCard
import com.cafesmart.app.ui.theme.SurfaceScreen
import com.cafesmart.app.ui.theme.SurfaceSoft
import com.cafesmart.app.ui.theme.TextSecondary
import com.cafesmart.app.viewmodel.sale.AYUDA_CANTIDAD_DESDE_SUBLOTE
import com.cafesmart.app.viewmodel.sale.AYUDA_PRECIO_DESDE_SUBLOTE
import com.cafesmart.app.viewmodel.sale.CargaSubloteVenta
import com.cafesmart.app.viewmodel.sale.SaleUiState
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.viewmodel.sale.VentaDesdeSubloteEnPantalla

// Paso 2 de 2 de la venta desde el detalle de un sublote (Figma "Ventas · Desde inventario · Paso 2 · Confirmar").
// El sublote viene fijo y no se edita: solo la cantidad y el precio. Usa el mismo SaleViewModel y las mismas reglas
// que la venta normal (cantidad máxima = kg disponibles, venta mínima, precio por kg).

@Composable
fun SaleBatchStep2Flow(
    viewModel: SaleViewModel,
    // "Cambiar" cliente: vuelve al paso 1 sin perder los datos.
    onCambiarCliente: () -> Unit,
    onConfirmada: () -> Unit,
    // "Sí, cancelar": sale del registro de venta.
    onCancelada: () -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val estado by viewModel.uiState.collectAsState()
    val venta = estado.ventaDesdeSublote

    // La venta se guarda en segundo plano: se pasa a la pantalla final solo cuando Room la guardó.
    LaunchedEffect(estado.ventaRegistrada) {
        if (estado.ventaRegistrada) onConfirmada()
    }
    val volverSiDisponible = { if (!viewModel.uiState.value.guardando) onVolver() }
    if (venta == null) {
        BackHandler(enabled = estado.guardando) {}
        Column(
            modifier = modifier.fillMaxSize().background(SurfaceScreen),
            verticalArrangement = Arrangement.spacedBy(Spacing.s16),
        ) {
            EncabezadoResumenDeVenta(onBack = volverSiDisponible)
            Column(
                modifier = Modifier.padding(horizontal = Spacing.s20),
                verticalArrangement = Arrangement.spacedBy(Spacing.s12),
            ) {
                if (estado.cargaSublote == CargaSubloteVenta.CARGANDO) CircularProgressIndicator()
                Text(
                    estado.cargaSublote.aviso ?: "No hay un sublote disponible para esta venta.",
                    style = AppTypography.bodyMd,
                )
                if (estado.cargaSublote == CargaSubloteVenta.ERROR) {
                    TextButton(onClick = viewModel::reintentarSublote) { Text("Reintentar consulta") }
                }
            }
        }
        return
    }

    SaleStep2DesdeSubloteScreen(
        estado = estado,
        venta = venta,
        onCambiarCliente = { if (!viewModel.uiState.value.guardando) onCambiarCliente() },
        onFechaChange = { viewModel.cambiarFecha(it) },
        onCantidadChange = { texto -> estado.elegidos.firstOrNull()?.let { viewModel.escribirCantidad(it.id, texto) } },
        onPrecioChange = { texto -> estado.elegidos.firstOrNull()?.let { viewModel.cambiarPrecio(it.calidad, texto) } },
        // Un segundo toque mientras se guarda no hace nada (lo ignora el ViewModel).
        onConfirmar = { viewModel.confirmarVenta() },
        onDescartarError = { viewModel.descartarErrorAlGuardar() },
        onCancelarVenta = {
            if (!viewModel.uiState.value.guardando) {
                viewModel.reiniciarVenta()
                onCancelada()
            }
        },
        onBack = volverSiDisponible,
        modifier = modifier
    )
}

// Vista (MVVM): sin lógica. Solo recuerda algo visual: si el calendario o la hoja de cancelar están abiertos.
@Composable
fun SaleStep2DesdeSubloteScreen(
    estado: SaleUiState,
    venta: VentaDesdeSubloteEnPantalla,
    onCambiarCliente: () -> Unit,
    onFechaChange: (Long) -> Unit,
    onCantidadChange: (String) -> Unit,
    onPrecioChange: (String) -> Unit,
    onConfirmar: () -> Unit,
    onDescartarError: () -> Unit,
    onCancelarVenta: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mostrarCalendario by rememberSaveable { mutableStateOf(false) }
    var mostrarCancelar by rememberSaveable { mutableStateOf(false) }

    // Mientras se guarda la venta, el "atrás" del sistema no sale de la pantalla.
    BackHandler(enabled = estado.guardando) {}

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
            EncabezadoResumenDeVenta(onBack = { if (!estado.guardando) onBack() })

            Column(
                modifier = Modifier.padding(horizontal = Spacing.s20, vertical = Spacing.s16),
                verticalArrangement = Arrangement.spacedBy(Spacing.s12)
            ) {
                TarjetaPersonaYFecha(
                    etiquetaPersona = "Cliente",
                    persona = estado.clienteTexto,
                    detallePersona = estado.clienteDocumentoTexto,
                    fecha = estado.fechaResumenTexto,
                    errorFecha = estado.errorDeFecha,
                    onCambiarPersona = onCambiarCliente,
                    onCambiarFecha = { mostrarCalendario = true },
                    etiquetaFecha = "Fecha de venta",
                    cambiosHabilitados = !estado.guardando,
                )

                Text(
                    text = "Detalle de la venta",
                    style = AppTypography.labelSection,
                    modifier = Modifier.padding(top = Spacing.s4)
                )
                TarjetaDetalleSublote(venta)
                estado.avisoCambioSaldo?.let { aviso ->
                    Text(aviso, style = AppTypography.helper, color = TextSecondary)
                }

                AppTextField(
                    label = "Cantidad a vender",
                    value = venta.cantidadCampo,
                    onValueChange = onCantidadChange,
                    placeholder = "Ej. 150",
                    keyboardType = KeyboardType.Decimal,
                    suffixText = "kg",
                    helper = AYUDA_CANTIDAD_DESDE_SUBLOTE,
                    error = venta.errorCantidad,
                    enabled = !estado.guardando
                )
                AppTextField(
                    label = "Precio de venta por kg",
                    value = venta.precioCampo,
                    onValueChange = onPrecioChange,
                    placeholder = "20.000",
                    keyboardType = KeyboardType.Number,
                    suffixText = "$/kg",
                    helper = AYUDA_PRECIO_DESDE_SUBLOTE,
                    error = venta.errorPrecio,
                    enabled = !estado.guardando
                )

                ResumenPago(
                    totalKg = estado.totalKgTexto,
                    totalPagar = estado.totalARecibirTexto,
                    etiquetaTotal = "Total a recibir"
                )
            }
        }

        PurchaseBottomBar {
            // Solo se activa cuando el ViewModel dice que la venta está completa (cliente, cantidad, mínimo, precio y fecha).
            ContinueButton(
                text = "Confirmar venta",
                enabled = estado.puedeConfirmar && !estado.guardando,
                cargando = estado.guardando,
                onClick = onConfirmar
            )
            TextButton(
                // "Cancelar" no borra nada todavía: primero pregunta con la hoja.
                onClick = { mostrarCancelar = true },
                enabled = !estado.guardando,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(text = "Cancelar", style = AppTypography.labelSection)
            }
        }
    }

    if (mostrarCalendario && !estado.guardando) {
        CalendarioCafeSmart(
            fechaMilis = estado.fechaMilis,
            onFechaChange = onFechaChange,
            onCerrar = { mostrarCalendario = false },
            fechaMinima = FECHA_MINIMA_VENTA,
            fechaMaxima = estado.hoy
        )
    }

    // Si no se pudo guardar: "Reintentar" vuelve a confirmar y "Regresar" (o la x) cierra el aviso.
    estado.errorAlGuardar?.let {
        AppErrorDialog(
            title = "No se pudo registrar",
            message = it,
            onRetry = onConfirmar,
            onBack = onDescartarError
        )
    }

    if (mostrarCancelar && !estado.guardando) {
        CancelarSheet(
            titulo = "¿Cancelar venta?",
            onCancelar = onCancelarVenta,
            onSeguir = { mostrarCancelar = false }
        )
    }
}

// Flecha, "Resumen de venta" centrado, "Paso 2: Confirmar venta" con "2 de 2" y la barra de 2 segmentos.
@Composable
private fun EncabezadoResumenDeVenta(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.s20)
            .padding(top = Spacing.s8)
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            BackArrow(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart))
            Text(text = "Resumen de venta", style = AppTypography.titleScreen)
        }
        Spacer(modifier = Modifier.height(Spacing.s16))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = "Paso 2: Confirmar venta", style = AppTypography.labelField)
            Text(text = "2 de 2", style = AppTypography.labelField)
        }
        Spacer(modifier = Modifier.height(Spacing.s8))
        SegmentedProgressBar(total = 2, current = 2)
    }
}

// "Sublote 1 · Verde · Regular" a la izquierda y "120 kg · Disponible" a la derecha. No se edita.
@Composable
private fun TarjetaDetalleSublote(venta: VentaDesdeSubloteEnPantalla) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceCard, AppShapes.medium)
            .border(1.dp, BorderDefault, AppShapes.medium)
            .padding(Spacing.s16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s12)
    ) {
        Box(
            modifier = Modifier.size(48.dp).background(SurfaceSoft, AppShapes.medium),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AppIcons.Package,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(24.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = venta.titulo, style = AppTypography.caption)
            Text(text = venta.detalle, style = AppTypography.titleCard)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(text = venta.disponibleTexto, style = AppTypography.titleCard)
            Text(text = "Disponible", style = AppTypography.caption)
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
// Preview con la venta del Figma: 100 kg del sublote 5 a $ 15.000.
private fun SaleStep2DesdeSublotePreview() {
    val base = SaleUiState()
    val sublote5 = base.inventario.first { it.sublote.id == 5L }
    val estado = base.copy(
        modo = ModoCliente.REGISTRADO,
        cliente = Cliente(nombre = "Exportadora del Sur S.A.", documento = "9003421215"),
        subloteDeInventarioId = 5L,
        cargaSublote = CargaSubloteVenta.DISPONIBLE,
        tipoCafe = sublote5.tipoCafe,
        elegidos = listOf(SubloteElegido(sublote5, 100.0)),
        precios = mapOf(sublote5.calidad to "15000")
    )
    CafesmartTheme {
        SaleStep2DesdeSubloteScreen(
            estado = estado,
            venta = estado.ventaDesdeSublote!!,
            onCambiarCliente = {},
            onFechaChange = {},
            onCantidadChange = {},
            onPrecioChange = {},
            onConfirmar = {},
            onDescartarError = {},
            onCancelarVenta = {},
            onBack = {}
        )
    }
}
