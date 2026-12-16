package com.cafesmart.app.ui.screens.sale

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.cafesmart.app.viewmodel.sale.SaleViewModel

// Conectan el SaleViewModel con cada pantalla de Ventas (MVVM), igual que PurchaseFlow en Compras:
// - el estado llega del ViewModel (uiState) y se le pasa a la pantalla;
// - cada accion de la pantalla llama a una funcion del ViewModel.
// En Compras todos los pasos son una sola ruta; en Ventas cada paso tiene la suya (Routes.SALE_STEP1...),
// por eso hay una funcion por paso. Las rutas comparten el mismo SaleViewModel (ver AppNavHost).

@Composable
fun SaleStep1Flow(
    viewModel: SaleViewModel,
    // Se avisa despues de que el ViewModel acepto el paso 1: la navegacion pasa al paso 2.
    onContinuar: () -> Unit,
    onSalir: () -> Unit,
    modifier: Modifier = Modifier,
    onHistorial: (() -> Unit)? = null
) {
    // collectAsState observa el StateFlow: cada cambio del estado redibuja la pantalla.
    val estado by viewModel.uiState.collectAsState()

    SaleStep1Screen(
        estado = estado,
        onModoChange = { viewModel.elegirModo(it) },
        onBusquedaChange = { viewModel.cambiarBusqueda(it) },
        onClienteClick = { viewModel.elegirCliente(it) },
        onBusquedaListaChange = { viewModel.cambiarBusquedaLista(it) },
        onCerrarLista = { viewModel.cerrarLista() },
        onEditarCliente = { viewModel.editarCliente(it) },
        onTipoEdicionChange = { viewModel.cambiarTipoEdicion(it) },
        onDocumentoEdicionChange = { viewModel.cambiarDocumentoEdicion(it) },
        onNombreEdicionChange = { viewModel.cambiarNombreEdicion(it) },
        onTelefonoEdicionChange = { viewModel.cambiarTelefonoEdicion(it) },
        onGuardarEdicion = { viewModel.guardarEdicion() },
        onCancelarEdicion = { viewModel.cancelarEdicion() },
        onTipoDocumentoChange = { viewModel.cambiarTipoDocumento(it) },
        onDocumentoChange = { viewModel.cambiarDocumento(it) },
        onNombreChange = { viewModel.cambiarNombre(it) },
        onTelefonoChange = { viewModel.cambiarTelefono(it) },
        onSalirDeCampo = { viewModel.salirDeCampoCliente(it) },
        // Con "Cliente nuevo", continuarPaso1 lo guarda en Room y solo entonces se navega al paso 2.
        onContinuar = { viewModel.solicitarContinuarPaso1(onContinuar) },
        onAceptarNuevo = viewModel::aceptarNuevoCliente,
        onCancelarNuevo = viewModel::cancelarNuevoCliente,
        onCerrarNuevo = viewModel::cerrarHojaNuevoCliente,
        // La flecha del paso 1 sale del registro de venta.
        onBack = onSalir,
        onReintentarSublote = viewModel::reintentarSublote,
        onHistorial = onHistorial,
        modifier = modifier
    )
}

@Composable
fun SaleStep2Flow(
    viewModel: SaleViewModel,
    onContinuar: () -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val estado by viewModel.uiState.collectAsState()

    SaleStep2Screen(
        estado = estado,
        onTipoCafeChange = { viewModel.elegirTipoCafe(it) },
        onAlternarTodos = { viewModel.alternarTodos() },
        onAlternarSublote = { viewModel.alternarSublote(it) },
        onCantidadChange = { subloteId, texto -> viewModel.escribirCantidad(subloteId, texto) },
        onPrecioChange = { calidad, texto -> viewModel.cambiarPrecio(calidad, texto) },
        onSalirDePrecio = { viewModel.salirDePrecio(it) },
        onBusquedaSubloteChange = { viewModel.cambiarBusquedaSublote(it) },
        onContinuar = { if (viewModel.intentarContinuarPaso2()) onContinuar() },
        onBack = onVolver,
        modifier = modifier
    )
}

@Composable
fun SaleStep3Flow(
    viewModel: SaleViewModel,
    // "Cambiar" cliente: vuelve al paso 1 sin perder los datos.
    onCambiarCliente: () -> Unit,
    // "Editar" cafe: vuelve al paso 2 con lo elegido.
    onEditarCafe: () -> Unit,
    onConfirmada: () -> Unit,
    // "Sí, cancelar": sale del registro de venta.
    onCancelada: () -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val estado by viewModel.uiState.collectAsState()

    // La venta se guarda en segundo plano: se pasa a la pantalla final solo cuando Room la guardo.
    // Si falla, la persona se queda aqui con el aviso de error.
    LaunchedEffect(estado.ventaRegistrada) {
        if (estado.ventaRegistrada) onConfirmada()
    }

    SaleStep3Screen(
        estado = estado,
        onCambiarCliente = onCambiarCliente,
        onFechaChange = { viewModel.cambiarFecha(it) },
        onEditarCafe = onEditarCafe,
        // Un segundo toque mientras se guarda no hace nada (lo ignora el ViewModel).
        onConfirmar = { viewModel.confirmarVenta() },
        onDescartarError = { viewModel.descartarErrorAlGuardar() },
        onCancelarVenta = {
            viewModel.reiniciarVenta()
            onCancelada()
        },
        onBack = onVolver,
        modifier = modifier
    )
}

@Composable
fun SaleSuccessFlow(
    viewModel: SaleViewModel,
    onRegistrarNueva: () -> Unit,
    onIrAInventario: () -> Unit,
    modifier: Modifier = Modifier
) {
    val estado by viewModel.uiState.collectAsState()

    SaleSuccessScreen(
        estado = estado,
        onRegistrarNueva = {
            // Primero limpia la venta y luego navega al paso 1.
            viewModel.reiniciarVenta()
            onRegistrarNueva()
        },
        onIrAInventario = onIrAInventario,
        modifier = modifier
    )
}
