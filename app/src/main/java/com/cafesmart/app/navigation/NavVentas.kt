package com.cafesmart.app.navigation

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.cafesmart.app.data.borradores.AlmacenBorradoresPreferencias
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.borradores.TipoOperacion
import com.cafesmart.app.data.borradores.claveBorrador
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.local.CuentaLocal
import com.cafesmart.app.data.local.PorCuenta
import com.cafesmart.app.data.sale.VentaRepository
import com.cafesmart.app.data.session.FirebaseSessionGateway
import com.cafesmart.app.ui.components.AccionDialogo
import com.cafesmart.app.ui.components.AvisoUi
import com.cafesmart.app.ui.components.DialogoCafeSmart
import com.cafesmart.app.ui.components.EstiloAccion
import com.cafesmart.app.ui.screens.sale.SaleBatchStep2Flow
import com.cafesmart.app.ui.screens.sale.SaleStep1Flow
import com.cafesmart.app.ui.screens.sale.SaleStep2Flow
import com.cafesmart.app.ui.screens.sale.SaleStep3Flow
import com.cafesmart.app.ui.screens.sale.SaleSuccessFlow
import com.cafesmart.app.viewmodel.sale.SaleViewModel

/** Pantallas de Ventas, también la venta que empieza desde un sublote. */
internal fun NavGraphBuilder.grafoVentas(
    navController: NavHostController,
    context: Context,
    ventasPorCuenta: PorCuenta<VentaRepository>,
    inventarioPorCuenta: PorCuenta<InventoryRepository>
) {
    val ventas: VentaRepository by ventasPorCuenta
    val inventario: InventoryRepository by inventarioPorCuenta

    // ── Venta desde un sublote ──────────────────────────
    // Paso 2 de 2 (Resumen de venta). El paso 1 es SALE_STEP1 y el ViewModel es el mismo de la venta normal.
    composable(Routes.SALE_BATCH_STEP2) { entrada ->
        val ventaDesdeSublote = rememberSaleViewModel(navController, entrada)
        LaunchedEffect(Unit) { ventaDesdeSublote.estaEnPaso(2) }
        val estadoDesdeSublote by ventaDesdeSublote.uiState.collectAsState()
        // Venta desde un sublote recuperada: el mismo aviso que en el paso 2 de la venta normal.
        Box(Modifier.fillMaxSize()) {
            SaleBatchStep2Flow(
                viewModel = ventaDesdeSublote,
                // "Cambiar" cliente vuelve al paso 1, que sigue en la pila.
                onCambiarCliente = { navController.popBackStack(Routes.SALE_STEP1_ENTRY, inclusive = false) },
                // Esta pantalla se quita de la pila: "atrás" desde la pantalla final no puede volver a confirmar.
                onConfirmada = {
                    // La venta ya está en Room. Una nueva venta desde el éxito vuelve al flujo general.
                    navController.getBackStackEntry(Routes.SALE_STEP1_ENTRY).savedStateHandle
                        .set(Routes.ARG_SALE_BATCH_ID, Routes.SIN_SUBLOTE_DE_VENTA)
                    navController.navigate(Routes.SALE_DONE) { popUpTo(Routes.SALE_BATCH_STEP2) { inclusive = true } }
                },
                // "Sí, cancelar" sale del registro de venta y vuelve al detalle del sublote.
                onCancelada = { navController.popBackStack(Routes.SALE_STEP1_ENTRY, inclusive = true) },
                onVolver = { navController.popBackStack() }
            )
            AvisoRecuperacionVenta(estadoDesdeSublote.avisoRecuperacion, ventaDesdeSublote::ocultarAvisoRecuperacion)
        }
    }

    // ── Ventas ──────────────────────────────────────────
    composable(
        route = Routes.SALE_STEP1_ENTRY,
        arguments = listOf(navArgument(Routes.ARG_SALE_BATCH_ID) {
            type = NavType.LongType
            defaultValue = Routes.SIN_SUBLOTE_DE_VENTA
        }),
    ) { entrada ->
        // viewModel() ligado a esta entrada: los pasos 2 y 3 y la pantalla final usan este mismo ViewModel.
        // El borrador recupera la venta a medio hacer (girar, proceso cerrado por Android o app cerrada).
        // Clave por cuenta (y aparte en la demostración): otra cuenta no ve este borrador.
        // Desde "Vender sublote" el id llega en la ruta y la venta es de 2 pasos.
        val saleViewModel: SaleViewModel = viewModel(entrada) {
            SaleViewModel(
                ventas, inventario,
                BorradorDeOperacion(
                    AlmacenBorradoresPreferencias(context),
                    claveBorrador(TipoOperacion.VENTA, FirebaseSessionGateway.usuarioActual()?.uid, CuentaLocal.demo),
                    createSavedStateHandle(),
                ),
                entrada.subloteDeVenta(),
            )
        }
        // Una sola vez al entrar al flujo: los clientes de Room y el inventario (que se mantiene al dia solo).
        LaunchedEffect(saleViewModel) {
            saleViewModel.cargarClientes()
            saleViewModel.observarInventario()
        }
        val estadoVenta by saleViewModel.uiState.collectAsState()
        LaunchedEffect(Unit) { saleViewModel.estaEnPaso(1) }
        // Borrador recuperado y revisado contra Room: se vuelve al paso en que quedó (nunca se confirma solo).
        // Una venta desde un sublote vuelve a su paso 2 (resumen). Mientras se pregunta qué venta seguir, espera.
        LaunchedEffect(estadoVenta.irAPaso, estadoVenta.ventaDesdeSubloteEnEspera) {
            if (estadoVenta.ventaDesdeSubloteEnEspera != null) return@LaunchedEffect
            val desdeSublote = estadoVenta.subloteDeInventarioId != null
            when (estadoVenta.irAPaso) {
                2 -> navController.navigateTo(if (desdeSublote) Routes.SALE_BATCH_STEP2 else Routes.SALE_STEP2)
                3 -> { navController.navigateTo(Routes.SALE_STEP2); navController.navigateTo(Routes.SALE_STEP3) }
            }
            if (estadoVenta.irAPaso != null) saleViewModel.pasoRecuperadoAbierto()
        }
        Box(Modifier.fillMaxSize()) {
            SaleStep1Flow(
                viewModel = saleViewModel,
                // Desde un sublote el paso 2 es el resumen de venta; si no, la selección de café de siempre.
                onContinuar = {
                    val estado = saleViewModel.uiState.value
                    if (!estado.continuarPaso1Habilitado) return@SaleStep1Flow
                    val desdeSublote = estado.subloteDeInventarioId != null
                    navController.navigateTo(if (desdeSublote) Routes.SALE_BATCH_STEP2 else Routes.SALE_STEP2)
                },
                onSalir = { navController.popBackStack() },
                onHistorial = { navController.navigateTo(Routes.SALES_HISTORY) }
            )
            AvisoRecuperacionVenta(estadoVenta.avisoRecuperacion, saleViewModel::ocultarAvisoRecuperacion)
        }
        // "Vender sublote" con otra venta sin terminar: no se descarta ninguna sin preguntar.
        if (estadoVenta.ventaDesdeSubloteEnEspera != null) {
            // Seguir la venta anterior: la ruta deja de pedir el sublote (si Android recrea la pantalla no se
            // vuelve a preguntar).
            val seguirAnterior = {
                entrada.savedStateHandle[Routes.ARG_SALE_BATCH_ID] = Routes.SIN_SUBLOTE_DE_VENTA
                saleViewModel.conservarVentaAnterior()
            }
            DialogoCafeSmart(
                titulo = TITULO_VENTA_SIN_TERMINAR,
                mensaje = MENSAJE_VENTA_SIN_TERMINAR,
                onDismiss = seguirAnterior,
                confirmar = AccionDialogo(BOTON_SEGUIR_VENTA_ANTERIOR, EstiloAccion.PRINCIPAL, seguirAnterior, tag = "venta_seguir_anterior"),
                descartar = AccionDialogo(BOTON_VENDER_ESTE_SUBLOTE, EstiloAccion.DESTRUCTIVA_TEXTO, saleViewModel::venderSubloteEnEspera, tag = "venta_vender_sublote"),
            )
        }
    }
    composable(Routes.SALE_STEP2) { entrada ->
        val vmPaso2 = rememberSaleViewModel(navController, entrada)
        val estadoPaso2 by vmPaso2.uiState.collectAsState()
        LaunchedEffect(Unit) { vmPaso2.estaEnPaso(2) }
        Box(Modifier.fillMaxSize()) {
            SaleStep2Flow(
                viewModel = vmPaso2,
                onContinuar = { navController.navigateTo(Routes.SALE_STEP3) },
                onVolver = { navController.popBackStack() }
            )
            AvisoRecuperacionVenta(estadoPaso2.avisoRecuperacion, vmPaso2::ocultarAvisoRecuperacion)
        }
    }
    composable(Routes.SALE_STEP3) { entrada ->
        val vmPaso3 = rememberSaleViewModel(navController, entrada)
        LaunchedEffect(Unit) { vmPaso3.estaEnPaso(3) }
        SaleStep3Flow(
            viewModel = vmPaso3,
            onCambiarCliente = { navController.popBackStack(Routes.SALE_STEP1_ENTRY, inclusive = false) },
            onEditarCafe = { navController.popBackStack(Routes.SALE_STEP2, inclusive = false) },
            // El paso 3 se quita de la pila: "atras" desde la pantalla final no puede volver a confirmar.
            onConfirmada = {
                navController.navigate(Routes.SALE_DONE) { popUpTo(Routes.SALE_STEP3) { inclusive = true } }
            },
            // "Sí, cancelar" sale de todo el registro de venta y borra su borrador.
            onCancelada = {
                vmPaso3.cancelarVenta()
                navController.popBackStack(Routes.SALE_STEP1_ENTRY, inclusive = true)
            },
            onVolver = { navController.popBackStack() }
        )
    }
    composable(Routes.SALE_DONE) { entrada ->
        // "Atrás" del sistema lleva al inicio, no al paso 3 del formulario.
        BackHandler { navController.popBackStack(Routes.HOME, inclusive = false) }
        SaleSuccessFlow(
            viewModel = rememberSaleViewModel(navController, entrada),
            // Vuelve al paso 1 (que sigue en la pila) con la venta ya reiniciada.
            onRegistrarNueva = { navController.popBackStack(Routes.SALE_STEP1_ENTRY, inclusive = false) },
            onIrAInventario = {
                navController.navigate(Routes.INVENTORY) {
                    popUpTo(Routes.HOME)
                }
            }
        )
    }
}

// Diálogo de "Vender sublote" con otra venta sin terminar (textos propuestos, pendientes de confirmar con el equipo).
private const val TITULO_VENTA_SIN_TERMINAR = "Tienes una venta sin terminar"
private const val MENSAJE_VENTA_SIN_TERMINAR = "Si vendes este sublote, se descarta la venta que dejaste a medias."
private const val BOTON_SEGUIR_VENTA_ANTERIOR = "Seguir esa venta"
private const val BOTON_VENDER_ESTE_SUBLOTE = "Vender este sublote"

private fun NavBackStackEntry.subloteDeVenta(): Long? =
    savedStateHandle.get<Long>(Routes.ARG_SALE_BATCH_ID)?.takeIf { it > 0L }

/**
 * ViewModel de la venta para los pasos 2 y 3 y la pantalla final: es el mismo que creo el paso 1
 * (ligado a su entrada de la pila), asi el cliente y el cafe elegidos no se pierden entre pasos.
 */
@Composable
private fun rememberSaleViewModel(navController: NavHostController, entrada: NavBackStackEntry): SaleViewModel {
    val entradaPaso1 = remember(entrada) { navController.getBackStackEntry(Routes.SALE_STEP1_ENTRY) }
    val contexto = LocalContext.current
    // El ViewModel ya existe (lo creo el paso 1); la fabrica solo se usa si Android cerro el proceso y la pila se
    // restaura directamente en el paso 2 o 3. Lleva el MISMO borrador por cuenta que el paso 1: sin él, la venta
    // quedaba vacía y el borrador viejo seguía guardado con otro identificador de operación.
    val viewModel: SaleViewModel = viewModel(entradaPaso1) {
        SaleViewModel(
            VentaRepository.de(contexto), InventoryRepository.de(contexto),
            BorradorDeOperacion(
                AlmacenBorradoresPreferencias(contexto),
                claveBorrador(TipoOperacion.VENTA, FirebaseSessionGateway.usuarioActual()?.uid, CuentaLocal.demo),
                createSavedStateHandle(),
            ),
            entradaPaso1.subloteDeVenta(),
        )
    }
    // Si el ViewModel se creo al restaurar el paso 2 o 3 (sin pasar por el paso 1) no tendria clientes ni inventario.
    // Las dos llamadas son seguras si ya estaban hechas: observarInventario no lee dos veces y cargarClientes solo recarga.
    LaunchedEffect(viewModel) {
        viewModel.cargarClientes()
        viewModel.observarInventario()
    }
    // La pila restaurada ya está en el paso recuperado: el paso 1 no debe volver a abrirlo al regresar a él.
    val irAPaso = viewModel.uiState.collectAsState().value.irAPaso
    LaunchedEffect(irAPaso) { if (irAPaso != null) viewModel.pasoRecuperadoAbierto() }
    return viewModel
}

/** Aviso al recuperar una venta interrumpida: verde si todo sigue igual, rojo si hay algo que corregir. */
@Composable
private fun AvisoRecuperacionVenta(mensaje: String?, onOculto: () -> Unit) {
    com.cafesmart.app.ui.components.AvisoSuperior(
        aviso = mensaje?.let {
            AvisoUi(it, if (it == com.cafesmart.app.viewmodel.sale.AVISO_BORRADOR_RECUPERADO) com.cafesmart.app.ui.components.TipoAviso.EXITO else com.cafesmart.app.ui.components.TipoAviso.ERROR)
        },
        onOculto = onOculto,
    )
}
