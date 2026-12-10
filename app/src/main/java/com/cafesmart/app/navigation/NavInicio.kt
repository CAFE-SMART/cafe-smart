package com.cafesmart.app.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.PorCuenta
import com.cafesmart.app.data.negocio.NegocioRepository
import com.cafesmart.app.data.session.FirebaseSessionGateway
import com.cafesmart.app.ui.auth.ConfirmDestructiveDialog
import com.cafesmart.app.ui.home.CafeAntiguoScreen
import com.cafesmart.app.ui.home.HomeScreen
import com.cafesmart.app.ui.home.HoyScreen
import com.cafesmart.app.viewmodel.home.HomeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map

/** Pantallas de Inicio: el panel, "Hoy" y "Café más antiguo". Las tres comparten el mismo [HomeViewModel]. */
internal fun NavGraphBuilder.grafoInicio(
    navController: NavHostController,
    context: Context,
    cerrarSesion: () -> Unit,
    inventarioPorCuenta: PorCuenta<InventoryRepository>,
    negociosPorCuenta: PorCuenta<NegocioRepository>,
) {
    val inventario: InventoryRepository by inventarioPorCuenta
    val negocios: NegocioRepository by negociosPorCuenta

    // Datos reales de Room de la cuenta activa. Se actualiza solo cuando Compras, Ventas o Gastos guardan algo.
    val fabrica = viewModelFactory {
        initializer {
            val db = AppDatabase.obtener(context)
            HomeViewModel(
                inventario = inventario,
                compras = db.compraDao().observarTodas(),
                negocios = negocios,
                uid = FirebaseSessionGateway.usuarioActual()?.uid,
                nombresProductores = db.productorDao().observarTodos().map { filas ->
                    filas.associate { it.id to it.nombre }
                },
                ventas = db.ventaDao().observarParaInicio(),
                gastos = db.gastoDao().observarGastos(),
            )
        }
    }

    composable(Routes.HOME) {
        var showLogoutConfirmation by remember { mutableStateOf(false) }

        val homeViewModel: HomeViewModel = viewModel(factory = fabrica)
        val homeState by homeViewModel.uiState.collectAsState()
        RevisarDiaInicio(homeViewModel)

        HomeScreen(
            estado = homeState,
            onReintentar = homeViewModel::reintentar,
            onSalir = { showLogoutConfirmation = true },
            onRegistrarCompra = { navController.navigateTo(Routes.PURCHASE_STEP1) },
            onVerHoy = { navController.navigateTo(Routes.HOME_TODAY) },
            onVerSublotes = { navController.navigateTo(Routes.HOME_OLDEST_COFFEE) },
            // La barra inferior manda el nombre de la pestaña.
            onNavegar = { destino ->
                when (destino) {
                    "compras" -> navController.navigateTo(Routes.PURCHASE_STEP1)
                    "inventario" -> navController.navigateTo(Routes.INVENTORY)
                    "ventas" -> navController.navigateTo(Routes.SALE_STEP1)
                    "ajustes" -> navController.navigateTo(Routes.SETTINGS)
                }
            },
            // Abre el detalle del sublote real que se tocó (su id de Room).
            onAbrirSublote = { id -> navController.navigateTo(Routes.inventoryDetail(id.toString())) }
        )

        if (showLogoutConfirmation) {
            ConfirmDestructiveDialog(
                title = "Cerrar sesión",
                message = "¿Deseas salir de tu cuenta y volver al inicio de sesión?",
                onConfirm = {
                    showLogoutConfirmation = false
                    cerrarSesion()
                },
                onDismiss = { showLogoutConfirmation = false }
            )
        }
    }

    composable(Routes.HOME_TODAY) { entrada ->
        val home = viewModelDeInicio(navController, entrada, fabrica)
        val estado by home.uiState.collectAsState()
        HoyScreen(estado, onBack = { navController.popBackStack() }, onReintentar = home::reintentar)
    }

    composable(Routes.HOME_OLDEST_COFFEE) { entrada ->
        val home = viewModelDeInicio(navController, entrada, fabrica)
        val estado by home.uiState.collectAsState()
        CafeAntiguoScreen(
            estado, onBack = { navController.popBackStack() }, onReintentar = home::reintentar,
            onAbrirSublote = { id -> navController.navigateTo(Routes.inventoryDetail(id.toString())) },
        )
    }
}

/** El ViewModel de la entrada de Inicio: las pantallas de detalle muestran el mismo estado. */
@Composable
private fun viewModelDeInicio(
    navController: NavHostController,
    entrada: NavBackStackEntry,
    fabrica: ViewModelProvider.Factory,
): HomeViewModel {
    val inicio = remember(entrada) { navController.getBackStackEntry(Routes.HOME) }
    val home: HomeViewModel = viewModel(viewModelStoreOwner = inicio, factory = fabrica)
    RevisarDiaInicio(home)
    return home
}

/** Con la pantalla visible, revisa cada minuto si cambió el día para recalcular lo de "hoy". */
@Composable
private fun RevisarDiaInicio(home: HomeViewModel) {
    val ciclo = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(ciclo, home) {
        ciclo.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                home.revisarDia()
                delay(60_000L - System.currentTimeMillis() % 60_000L)
            }
        }
    }
}
