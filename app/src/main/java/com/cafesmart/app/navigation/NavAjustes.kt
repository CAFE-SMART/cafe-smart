package com.cafesmart.app.navigation

import android.content.Context
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.cafesmart.app.data.inventario.OrigenOcupacionRoom
import com.cafesmart.app.data.sale.VentaRepository
import com.cafesmart.app.data.local.CuentaLocal
import com.cafesmart.app.data.local.PorCuenta
import com.cafesmart.app.data.purchase.PurchaseRepository
import com.cafesmart.app.ui.settings.CapacidadBodegaScreen
import com.cafesmart.app.viewmodel.settings.CapacidadBodegaViewModel
import com.cafesmart.app.data.negocio.NegocioRepository
import com.cafesmart.app.data.session.FirebaseSessionGateway
import com.cafesmart.app.data.borradores.AlmacenBorradoresPreferencias
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.borradores.TipoOperacion
import com.cafesmart.app.data.borradores.claveBorrador
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import com.cafesmart.app.data.session.PreferenciaNotificacionesLocal
import com.cafesmart.app.data.recordatorios.gestorRecordatorios
import com.cafesmart.app.ui.components.rememberPedirPermisoNotificaciones
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.cafesmart.app.ui.components.AvisoUi
import com.cafesmart.app.ui.settings.NegocioInfoScreen
import com.cafesmart.app.ui.settings.SettingsScreen
import com.cafesmart.app.viewmodel.settings.NegocioInfoViewModel
import com.cafesmart.app.viewmodel.settings.SettingsViewModel
import androidx.navigation.NavGraphBuilder

/** Pantallas de Ajustes. Recibe [PorCuenta] para leer en cada uso el repositorio de la cuenta con sesión. */
internal fun NavGraphBuilder.grafoAjustes(
    navController: NavHostController,
    context: Context,
    cerrarSesion: () -> Unit,
    negociosPorCuenta: PorCuenta<NegocioRepository>,
    comprasPorCuenta: PorCuenta<PurchaseRepository>,
    ocupacionPorCuenta: PorCuenta<OrigenOcupacionRoom>,
    ventasPorCuenta: PorCuenta<VentaRepository>
) {
    val negocios: NegocioRepository by negociosPorCuenta
    val compras: PurchaseRepository by comprasPorCuenta
    val ocupacion: OrigenOcupacionRoom by ocupacionPorCuenta
    val ventas: VentaRepository by ventasPorCuenta

        // ── Ajustes ─────────────────────────────────────────
        composable(Routes.SETTINGS) { entrada ->
            val pedirPermisoNotificaciones = rememberPedirPermisoNotificaciones()
            val settingsViewModel: SettingsViewModel = viewModel {
                SettingsViewModel(
                    FirebaseSessionGateway,
                    negocios,
                    PreferenciaNotificacionesLocal(context, FirebaseSessionGateway.usuarioActual()?.uid),
                    gestorRecordatorios(context, FirebaseSessionGateway.usuarioActual()?.uid)::alCambiarInterruptor,
                )
            }
            val settingsState by settingsViewModel.uiState.collectAsState()
            // Avisos que dejan otras pantallas al volver a Ajustes (por ejemplo "Información de empresa"):
            // se pasan al ViewModel y se borran del handle enseguida para que no reaparezcan.
            val avisoDeOtraPantalla by entrada.savedStateHandle
                .getStateFlow<String?>(CLAVE_AVISO_AJUSTES, null).collectAsState()
            LaunchedEffect(avisoDeOtraPantalla) {
                avisoDeOtraPantalla?.let {
                    settingsViewModel.mostrarAviso(AvisoUi(it))
                    entrada.savedStateHandle[CLAVE_AVISO_AJUSTES] = null
                }
            }

            SettingsScreen(
                perfil = settingsState.perfil,
                mostrarConfirmacion = settingsState.mostrarConfirmacion,
                onBack = { navController.popBackStack() },
                onRegistrarGasto = { navController.navigateTo(Routes.EXPENSE_NEW) },
                onVerGastos = { navController.navigateTo(Routes.EXPENSES) },
                onInformacionEmpresa = { navController.navigateTo(Routes.SETTINGS_BUSINESS) },
                onResumenFinanciero = { navController.navigateTo(Routes.FINANCE_SUMMARY) },
                onLimitesEntrada = { navController.navigateTo(Routes.SETTINGS_LIMITS) },
                onContactos = { navController.navigateTo(Routes.SETTINGS_CONTACTS) },
                onCapacidadBodega = { navController.navigateTo(Routes.SETTINGS_WAREHOUSE) },
                onIniciarSecado = { navController.navigateTo(Routes.DRYING_STEP1) },
                onVerSecados = { navController.navigateTo(Routes.DRYING_STEP4) },
                aviso = settingsState.aviso,
                onAvisoOculto = settingsViewModel::ocultarAviso,
                pestana = settingsState.pestana,
                onPestana = settingsViewModel::seleccionarPestana,
                notificaciones = settingsState.notificaciones,
                onNotificaciones = { activas ->
                    settingsViewModel.cambiarNotificaciones(activas)
                    // Al encender se pide el permiso; si se niega, el detalle del sublote explica cómo darlo.
                    if (activas) pedirPermisoNotificaciones {}
                },
                edicion = settingsState.edicion,
                onEditarPerfil = settingsViewModel::abrirEditarPerfil,
                onNombreChange = settingsViewModel::cambiarNombre,
                onGuardarNombre = settingsViewModel::guardarNombre,
                onCancelarEdicion = settingsViewModel::cancelarEdicion,
                onPedirCerrarSesion = settingsViewModel::pedirCerrarSesion,
                onCancelarCierre = settingsViewModel::cancelarCierre,
                onConfirmarCierre = {
                    // Oculta la hoja; cerrarSesion() hace el signOut y vuelve al login borrando la pila.
                    settingsViewModel.confirmarCierre()
                    cerrarSesion()
                }
            )
        }

        composable(Routes.SETTINGS_CONTACTS) {
            val vm: com.cafesmart.app.viewmodel.contactos.ContactosViewModel = viewModel {
                com.cafesmart.app.viewmodel.contactos.ContactosViewModel(
                    compras, ventas,
                    // Formulario sin guardar: por cuenta y aparte en la demostración, como Compras y Ventas.
                    BorradorDeOperacion(
                        AlmacenBorradoresPreferencias(context),
                        claveBorrador(TipoOperacion.CONTACTO, FirebaseSessionGateway.usuarioActual()?.uid, CuentaLocal.demo),
                        createSavedStateHandle(),
                    ),
                )
            }
            val estado by vm.estado.collectAsState()
            com.cafesmart.app.ui.settings.ContactosScreen(estado, vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS_LIMITS) {
            val configuracion = remember {
                com.cafesmart.app.data.limites.ConfiguracionLimites(
                    com.cafesmart.app.data.limites.AlmacenLimitesPreferencias(context, FirebaseSessionGateway.usuarioActual()?.uid)
                )
            }
            com.cafesmart.app.ui.settings.LimitesEntradaScreen(configuracion, onBack = { navController.popBackStack() })
        }

        // Finanzas · Resumen financiero: pide la clave propia (o la crea en el primer acceso) y solo con ella
        // muestra el resumen. El estado del acceso vive en esta entrada: al salir se pierde y se vuelve a pedir la clave.
        composable(Routes.SETTINGS_WAREHOUSE) {
            val capacidadViewModel: CapacidadBodegaViewModel = viewModel {
                CapacidadBodegaViewModel(FirebaseSessionGateway, negocios, ocupacion)
            }
            val capacidadState by capacidadViewModel.uiState.collectAsState()
            LaunchedEffect(capacidadState.guardado) {
                if (capacidadState.guardado) {
                    navController.previousBackStackEntry?.savedStateHandle?.set(CLAVE_AVISO_AJUSTES, AVISO_CAPACIDAD_GUARDADA)
                    navController.popBackStack()
                }
            }
            LaunchedEffect(capacidadState.irAEmpresa) {
                if (capacidadState.irAEmpresa) {
                    capacidadViewModel.empresaAbierta()
                    navController.navigateTo(Routes.SETTINGS_BUSINESS)
                }
            }
            CapacidadBodegaScreen(
                estado = capacidadState,
                onBack = { navController.popBackStack() },
                onEditar = capacidadViewModel::editar,
                onGuardar = capacidadViewModel::guardar,
                onAvisoOculto = capacidadViewModel::ocultarAviso
            )
        }

        // Ajustes · Información de empresa: completa o edita el Negocio (Room). Al guardar vuelve a Ajustes,
        // que se actualiza solo porque observa el Negocio.
        composable(Routes.SETTINGS_BUSINESS) {
            val negocioViewModel: NegocioInfoViewModel = viewModel {
                NegocioInfoViewModel(FirebaseSessionGateway, negocios)
            }
            val negocioState by negocioViewModel.uiState.collectAsState()
            LaunchedEffect(negocioState.guardado) {
                if (negocioState.guardado) {
                    // Deja el aviso para Ajustes, que lo muestra al aparecer.
                    navController.previousBackStackEntry?.savedStateHandle?.set(CLAVE_AVISO_AJUSTES, AVISO_NEGOCIO_GUARDADO)
                    navController.popBackStack()
                }
            }
            NegocioInfoScreen(
                estado = negocioState,
                onBack = { navController.popBackStack() },
                onEditar = negocioViewModel::editar,
                onGuardar = negocioViewModel::guardar,
                onAvisoOculto = negocioViewModel::ocultarAviso
            )
        }
}

// Aviso de éxito que otra pantalla deja a Ajustes (se lee en su SavedStateHandle).
private const val CLAVE_AVISO_AJUSTES = "aviso_ajustes"
private const val AVISO_NEGOCIO_GUARDADO = "Datos del negocio guardados"
private const val AVISO_CAPACIDAD_GUARDADA = "Capacidad de bodega actualizada correctamente"
