package com.cafesmart.app.navigation

import android.content.Context
import androidx.compose.runtime.remember
import com.cafesmart.app.data.finanzas.AlmacenClaveFinancieraLocal
import com.cafesmart.app.data.finanzas.FinanzasLocal
import com.cafesmart.app.data.finanzas.OrigenFinancieroRoom
import com.cafesmart.app.ui.finance.GraficasFinancieras
import com.cafesmart.app.viewmodel.finance.GraficasFinancierasViewModel
import com.cafesmart.app.data.finanzas.FirebaseConfirmacionCuenta
import com.cafesmart.app.data.finanzas.fechaDeHoy
import com.cafesmart.app.ui.finance.AccesoFinancieroScreen
import com.cafesmart.app.data.historial.HistorialOperacionesRepository
import com.cafesmart.app.ui.historial.HistorialOperacionesScreen
import com.cafesmart.app.viewmodel.historial.HistorialOperacionesViewModel
import com.cafesmart.app.viewmodel.historial.TipoOperacionHistorial
import com.cafesmart.app.ui.finance.HistorialFinancieroScreen
import com.cafesmart.app.ui.finance.ResumenFinancieroScreen
import com.cafesmart.app.viewmodel.finance.AccesoFinancieroViewModel
import com.cafesmart.app.viewmodel.finance.HistorialFinancieroViewModel
import com.cafesmart.app.viewmodel.finance.ResumenFinancieroViewModel
import com.cafesmart.app.data.session.FirebaseSessionGateway
import androidx.lifecycle.createSavedStateHandle
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.NavGraphBuilder

/** Resumen e historial financiero. */
internal fun NavGraphBuilder.grafoFinanzas(
    navController: NavHostController,
    context: Context
) {
        composable(Routes.FINANCE_SUMMARY) {
            val uid = FirebaseSessionGateway.usuarioActual()?.uid ?: "demo"
            val accesoViewModel: AccesoFinancieroViewModel = viewModel {
                AccesoFinancieroViewModel(uid, AlmacenClaveFinancieraLocal(context), FirebaseConfirmacionCuenta)
            }
            val acceso by accesoViewModel.estado.collectAsState()
            if (acceso.autorizado) {
                // Datos reales de Room: gastos y compras. Ventas (#43) y merma (#44-#46) aún no: "No disponible".
                val origen = remember { OrigenFinancieroRoom.de(context) }
                val resumenViewModel: ResumenFinancieroViewModel = viewModel {
                    ResumenFinancieroViewModel(FinanzasLocal(origen, ::fechaDeHoy))
                }
                // Las gráficas se crean SOLO después de ingresar la clave financiera (mismo acceso que el Resumen).
                val graficasViewModel: GraficasFinancierasViewModel = viewModel {
                    GraficasFinancierasViewModel(origen, ::fechaDeHoy)
                }
                val resumen by resumenViewModel.estado.collectAsState()
                val graficas by graficasViewModel.estado.collectAsState()
                ResumenFinancieroScreen(
                    estado = resumen,
                    onBack = { navController.popBackStack() },
                    // El periodo mueve el Resumen y las gráficas a la vez (la regla Hoy / 7 días es la del Resumen).
                    onPeriodo = { resumenViewModel.cambiarPeriodo(it); graficasViewModel.cambiarPeriodo(it) },
                    onRecargar = { resumenViewModel.recargar(); graficasViewModel.cargar() },
                    onAvisoOculto = resumenViewModel::ocultarAviso,
                    onHistorial = { navController.navigateTo(Routes.FINANCE_HISTORY) },
                    graficas = { GraficasFinancieras(graficas) },
                )
            } else {
                AccesoFinancieroScreen(
                    estado = acceso,
                    onBack = { navController.popBackStack() },
                    onClave = accesoViewModel::cambiarClave,
                    onConfirmacion = accesoViewModel::cambiarConfirmacion,
                    onContrasenaCuenta = accesoViewModel::cambiarContrasenaCuenta,
                    onGuardarClave = accesoViewModel::guardarClave,
                    onIngresar = accesoViewModel::ingresar,
                    onOlvide = accesoViewModel::olvideMiClave,
                    onCancelarOlvido = accesoViewModel::cancelarOlvido,
                    onConfirmarContrasena = accesoViewModel::confirmarConContrasena,
                    onConfirmarGoogle = accesoViewModel::confirmarConGoogle
                )
            }
        }

        // Finanzas · Historial financiero: compras, ventas y gastos juntos. Solo se llega desde el Resumen, que ya
        // pidió la clave propia; no hay otra entrada.
        composable(Routes.FINANCE_HISTORY) {
            val historialViewModel: HistorialFinancieroViewModel = viewModel {
                HistorialFinancieroViewModel(
                    repositorio = FinanzasLocal(OrigenFinancieroRoom.de(context), ::fechaDeHoy),
                    guardado = createSavedStateHandle(),
                    hoy = ::fechaDeHoy
                )
            }
            val historial by historialViewModel.estado.collectAsState()
            HistorialFinancieroScreen(
                estado = historial,
                onBack = { navController.popBackStack() },
                onFiltro = historialViewModel::cambiarFiltro,
                onVerMas = historialViewModel::verMas,
                onReintentar = historialViewModel::reintentar,
                onBuscar = historialViewModel::buscar
            )
        }

        // Historiales de compras y de ventas: lo guardado en Room. Cada vez que se entra se crea un ViewModel nuevo, que lee en su init.
        listOf(
            Routes.PURCHASE_HISTORY to TipoOperacionHistorial.COMPRA,
            Routes.SALES_HISTORY to TipoOperacionHistorial.VENTA,
        ).forEach { (ruta, tipo) ->
            composable(ruta) {
                val historialViewModel: HistorialOperacionesViewModel = viewModel {
                    HistorialOperacionesViewModel(tipo, HistorialOperacionesRepository.de(context), createSavedStateHandle())
                }
                val operaciones by historialViewModel.estado.collectAsState()
                HistorialOperacionesScreen(
                    estado = operaciones,
                    onBack = { navController.popBackStack() },
                    onPeriodo = historialViewModel::cambiarPeriodo,
                    onAbrir = historialViewModel::abrir,
                    onCerrarDetalle = historialViewModel::cerrarDetalle,
                    onReintentar = historialViewModel::cargar,
                )
            }
        }

        // Ajustes · Capacidad de bodega: kilos que caben y peso del bulto (Negocio). Se abre desde Ajustes, Inicio e Inventario;
        // al guardar vuelve a donde estaba. Los kilos ocupados hoy salen de los sublotes guardados en Room.
}
