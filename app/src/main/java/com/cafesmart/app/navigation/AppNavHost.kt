package com.cafesmart.app.navigation

import androidx.compose.runtime.saveable.rememberSaveable
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.cafesmart.app.R
import com.cafesmart.app.data.auth.AuthError
import com.cafesmart.app.data.auth.ProveedorTokenGoogleCredentialManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.cafesmart.app.data.finanzas.AlmacenClaveFinancieraLocal
import com.cafesmart.app.data.finanzas.FinanzasLocal
import com.cafesmart.app.data.finanzas.OrigenFinancieroRoom
import com.cafesmart.app.ui.finance.GraficasFinancieras
import com.cafesmart.app.viewmodel.finance.GraficasFinancierasViewModel
import com.cafesmart.app.data.finanzas.FirebaseConfirmacionCuenta
import com.cafesmart.app.data.finanzas.fechaDeHoy
import com.cafesmart.app.ui.finance.AccesoFinancieroScreen
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.historial.HistorialOperacionesRepository
import com.cafesmart.app.ui.historial.HistorialOperacionesScreen
import com.cafesmart.app.viewmodel.historial.HistorialOperacionesViewModel
import com.cafesmart.app.viewmodel.historial.TipoOperacionHistorial
import com.cafesmart.app.data.inventario.OrigenOcupacionRoom
import com.cafesmart.app.data.sale.VentaRepository
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.CuentaLocal
import com.cafesmart.app.data.local.PorCuenta
import com.cafesmart.app.data.purchase.PurchaseRepository
import com.cafesmart.app.ui.finance.HistorialFinancieroScreen
import com.cafesmart.app.ui.settings.CapacidadBodegaScreen
import com.cafesmart.app.viewmodel.settings.CapacidadBodegaViewModel
import com.cafesmart.app.ui.finance.ResumenFinancieroScreen
import com.cafesmart.app.viewmodel.finance.AccesoFinancieroViewModel
import com.cafesmart.app.viewmodel.finance.HistorialFinancieroViewModel
import com.cafesmart.app.viewmodel.finance.ResumenFinancieroViewModel
import com.cafesmart.app.data.negocio.NegocioRepository
import com.cafesmart.app.data.negocio.AlmacenNegocioPendiente
import com.cafesmart.app.data.negocio.NegocioPendiente
import com.cafesmart.app.data.negocio.asegurarNegocio
import com.cafesmart.app.data.negocio.registrarNegocio
import com.cafesmart.app.ui.components.AppErrorDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import com.cafesmart.app.data.session.FirebaseSessionGateway
import com.cafesmart.app.data.borradores.AlmacenBorradoresPreferencias
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.borradores.TipoOperacion
import com.cafesmart.app.data.borradores.claveBorrador
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import com.cafesmart.app.data.session.DestinoInicial
import com.cafesmart.app.data.session.PreferenciaNotificacionesLocal
import com.cafesmart.app.data.recordatorios.gestorRecordatorios
import com.cafesmart.app.data.recordatorios.subloteDelAviso
import com.cafesmart.app.viewmodel.recordatorios.claveCuenta
import androidx.navigation.compose.currentBackStackEntryAsState
import com.cafesmart.app.ui.components.rememberPedirPermisoNotificaciones
import com.cafesmart.app.data.session.PreferenciaSesionLocal
import com.cafesmart.app.data.session.recordarTrasIngresar
import com.cafesmart.app.data.secado.SecadoRepository
import com.cafesmart.app.data.session.resolverInicio
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cafesmart.app.ui.auth.AuthAuxDialog
import com.cafesmart.app.ui.auth.AuthDialogs
import com.cafesmart.app.ui.auth.AuthErrorAction
import com.cafesmart.app.ui.auth.AuthEvent
import com.cafesmart.app.ui.auth.AuthOrigin
import com.cafesmart.app.ui.auth.AuthDialogsState
import com.cafesmart.app.ui.auth.AuthHelpContext
import com.cafesmart.app.ui.auth.AuthPage
import com.cafesmart.app.ui.auth.AuthViewModel
import com.cafesmart.app.ui.components.AccionDialogo
import com.cafesmart.app.ui.components.AvisoUi
import com.cafesmart.app.ui.components.DialogoCafeSmart
import com.cafesmart.app.ui.components.EstiloAccion
import com.cafesmart.app.ui.auth.ConfirmDestructiveDialog
import com.cafesmart.app.ui.auth.LoginScreen
import com.cafesmart.app.ui.auth.MODO_DEMOSTRACION
import com.cafesmart.app.ui.auth.RecuperarContrasenaScreen
import com.cafesmart.app.ui.auth.RecuperarContrasenaViewModel
import com.cafesmart.app.ui.auth.RegisterStep1Screen
import com.cafesmart.app.ui.auth.RegisterStep2Screen
import com.cafesmart.app.ui.auth.RegistrationData
import com.cafesmart.app.ui.auth.RegistrationFailure
import com.cafesmart.app.ui.auth.RegistrationSuccessScreen
import com.cafesmart.app.ui.auth.authErrorDialogData
import com.cafesmart.app.ui.auth.avisandoCancelacion
import com.cafesmart.app.ui.auth.SIMULAR_ERROR_REGISTRO
import com.cafesmart.app.ui.home.HomeScreen
import com.cafesmart.app.ui.gastos.GastosRoute
import com.cafesmart.app.ui.gastos.rememberGastosViewModelFactory
import com.cafesmart.app.viewmodel.gastos.GastosViewModel
import com.cafesmart.app.viewmodel.gastos.paraGasto
import com.cafesmart.app.viewmodel.gastos.totalGastosDelSecado
import com.cafesmart.app.ui.gastos.GastosSubloteRoute
import com.cafesmart.app.ui.screens.PlaceholderAction
import com.cafesmart.app.ui.screens.PlaceholderScreen
import com.cafesmart.app.ui.screens.SplashRoute
import com.cafesmart.app.ui.screens.LoadingScreen
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.cafesmart.app.ui.screens.purchase.PurchaseFlow
import com.cafesmart.app.ui.screens.drying.SecadoStep1Flow
import com.cafesmart.app.ui.screens.drying.SecadoStep2Flow
import com.cafesmart.app.ui.screens.drying.SecadoStep3Flow
import com.cafesmart.app.ui.screens.drying.SecadoStep4Flow
import com.cafesmart.app.ui.screens.drying.SecadoStep5Flow
import com.cafesmart.app.ui.screens.drying.SecadoStep6Flow
import com.cafesmart.app.ui.screens.sale.SaleBatchStep2Flow
import com.cafesmart.app.ui.screens.sale.SaleStep1Flow
import com.cafesmart.app.ui.screens.sale.SaleStep2Flow
import com.cafesmart.app.ui.screens.sale.SaleStep3Flow
import com.cafesmart.app.ui.screens.sale.SaleSuccessFlow
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.inventario.AjusteSubloteRepository
import com.cafesmart.app.data.inventario.MovimientosSubloteRepository
import com.cafesmart.app.ui.inventory.AjusteSubloteRoute
import com.cafesmart.app.ui.inventory.CalidadesTipoScreen
import com.cafesmart.app.ui.inventory.DetalleSubloteRoute
import com.cafesmart.app.ui.inventory.InventoryScreen
import com.cafesmart.app.ui.inventory.MovimientosSubloteRoute
import com.cafesmart.app.ui.inventory.SublotesGrupoScreen
import com.cafesmart.app.ui.settings.NegocioInfoScreen
import com.cafesmart.app.ui.settings.SettingsScreen
import com.cafesmart.app.viewmodel.inventory.InventoryViewModel
import com.cafesmart.app.viewmodel.home.HomeViewModel
import com.cafesmart.app.viewmodel.inventory.tipoCafeDesdeRuta
import com.cafesmart.app.viewmodel.purchase.PurchaseViewModel
import com.cafesmart.app.viewmodel.drying.AVISO_SECADO_CAMBIO_INVENTARIO
import com.cafesmart.app.viewmodel.drying.BorradorFinSecado
import com.cafesmart.app.viewmodel.drying.FaseFinSecado
import com.cafesmart.app.viewmodel.drying.GastoSecadoBorrador
import com.cafesmart.app.viewmodel.drying.decodificarBorradorFinSecado
import com.cafesmart.app.viewmodel.drying.FinalizarSecadoViewModel
import com.cafesmart.app.viewmodel.drying.SecadoViewModel
import com.cafesmart.app.viewmodel.drying.SecadosEnCursoViewModel
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.viewmodel.settings.NegocioInfoViewModel
import com.cafesmart.app.viewmodel.settings.SettingsViewModel

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current

    // Un solo AuthViewModel compartido por login y registro (paso 1 y 2).
    val authViewModel: AuthViewModel = viewModel()
    val authState by authViewModel.state.collectAsState()
    val dialogs = remember { AuthDialogsState() }
    // "Recordar mi cuenta": se guarda al iniciar sesión y el Splash la consulta al abrir la app.
    val preferenciaSesion = remember { PreferenciaSesionLocal(context) }
    // Al abrir la app, el login trae el correo recordado y la casilla como quedó (una vez por ViewModel).
    LaunchedEffect(authViewModel) {
        authViewModel.aplicarCuentaRecordada(
            preferenciaSesion.correoRecordado(), preferenciaSesion.recordar(), soloLaPrimeraVez = true
        )
    }

    var registrationSuccess by remember { mutableStateOf<RegistrationData?>(null) }
    var pendingRegistration by remember { mutableStateOf<RegistrationData?>(null) }
    // LoadingScreen mientras Firebase inicia sesión o crea la cuenta, y mientras se guarda el negocio del registro.
    // Se apaga al llegar a Inicio o a "Registro exitoso", o con cualquier error (que se muestra encima).
    var cargandoCuenta by remember { mutableStateOf(false) }
    LaunchedEffect(authState.isSubmitting) { if (authState.isSubmitting) cargandoCuenta = true }
    // Destino al que se navegó con la carga encima: se quita cuando es la única pantalla visible. Si se quitara al
    // navegar, durante el fundido se veía un instante el login ya vacío.
    var destinoCarga by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(destinoCarga) {
        val destino = destinoCarga ?: return@LaunchedEffect
        navController.visibleEntries.first { visibles -> visibles.isNotEmpty() && visibles.all { it.destination.route == destino } }
        cargandoCuenta = false
        destinoCarga = null
    }
    // Cuenta creada en Firebase cuyo negocio no se pudo guardar en Room: se muestra el error con "Reintentar".
    var negocioSinGuardar by remember { mutableStateOf<RegistrationData?>(null) }
    val negociosPendientes = remember { AlmacenNegocioPendiente.de(context) }
    var simulateErrorNext by remember { mutableStateOf(SIMULAR_ERROR_REGISTRO) }

    // "Continuar con Google" (login y registro): abre el selector de cuentas y entra con Firebase. El resultado llega
    // por authViewModel.events, igual que el login con correo.
    // Se lee al componer (no dentro de la acción): así lo pide Lint para los recursos en Compose.
    val idClienteWebGoogle = stringResource(R.string.default_web_client_id)
    val iniciarConGoogle: () -> Unit = {
        val actividad = context.actividad()
        if (actividad == null) {
            dialogs.authError = authErrorDialogData(AuthError.GOOGLE_ERROR, AuthOrigin.LOGIN)
        } else {
            // Si la persona cierra el selector no llega ningún evento: se apaga aquí la pantalla de carga.
            authViewModel.loginConGoogle(
                ProveedorTokenGoogleCredentialManager(actividad, idClienteWebGoogle)
                    .avisandoCancelacion { cargandoCuenta = false }
            )
        }
    }

    // Procesa el registro en modo demostración (sin backend).
    lateinit var processRegistration: (RegistrationData) -> Unit
    processRegistration = { data ->
        pendingRegistration = data
        when {
            // Registro real: el resultado llega por authViewModel.events (ver LaunchedEffect de abajo).
            !MODO_DEMOSTRACION -> authViewModel.register(data)

            simulateErrorNext -> {
                simulateErrorNext = false
                dialogs.registrationError = RegistrationFailure(
                    title = "¡Ups! Hubo un problema de conexión",
                    message = "No pudimos completar el registro de prueba. Inténtalo nuevamente."
                )
            }

            else -> {
                dialogs.registrationError = null
                registrationSuccess = data
                navController.navigate(Routes.REGISTER_SUCCESS) { launchSingleTop = true }
            }
        }
    }

    // Cierra sesión: limpia el estado de auth y deja solo LOGIN en la pila.
    val cerrarSesion: () -> Unit = {
        authViewModel.signOut()
        // Cerrar sesión no borra lo recordado: el login vuelve con el correo (si se pidió recordarlo).
        authViewModel.aplicarCuentaRecordada(preferenciaSesion.correoRecordado(), preferenciaSesion.recordar())
        registrationSuccess = null
        pendingRegistration = null
        dialogs.clear()
        navController.logout()
    }

    // Lo que pide cada botón del diálogo de error de autenticación.
    val onAuthErrorAction: (AuthErrorAction, AuthOrigin) -> Unit = { accion, origen ->
        when (accion) {
            AuthErrorAction.CERRAR -> Unit

            // Repite la solicitud con los mismos datos (siguen en el ViewModel).
            AuthErrorAction.REINTENTAR -> when (origen) {
                AuthOrigin.LOGIN -> authViewModel.submitLogin { authViewModel.login(it) }
                AuthOrigin.REGISTRO -> pendingRegistration?.let(processRegistration)
            }

            // Vuelve al login (que quedó debajo en la pila) con el correo ya escrito.
            AuthErrorAction.IR_A_LOGIN -> {
                val correo = pendingRegistration?.email ?: authViewModel.uiState.email.trim()
                authViewModel.goToLoginWith(correo)
                navController.popBackStack(Routes.LOGIN, inclusive = false)
            }

            AuthErrorAction.IR_A_REGISTRO -> {
                authViewModel.goToRegister()
                navController.navigate(Routes.REGISTER_STEP1) { launchSingleTop = true }
            }
        }
    }

    // Cada cuenta tiene su propia base Room (CuentaLocal). PorCuenta entrega en cada lectura el repositorio de la
    // cuenta con sesión, sin cambiar de objeto: la navegación no se rehace al iniciar o cerrar sesión.
    // Negocio de la cuenta (nombre, tipo, teléfono, bodega y bulto).
    val negocios: NegocioRepository by remember<PorCuenta<NegocioRepository>> { PorCuenta<NegocioRepository> { NegocioRepository.de(context) } }
    // Compras y bodega en Room: el repositorio guarda productores y compras; la ocupación suma los sublotes con existencia.
    val compras: PurchaseRepository by remember<PorCuenta<PurchaseRepository>> { PorCuenta<PurchaseRepository> { PurchaseRepository.de(context) } }
    val ocupacion: OrigenOcupacionRoom by remember<PorCuenta<OrigenOcupacionRoom>> { PorCuenta<OrigenOcupacionRoom> { OrigenOcupacionRoom(AppDatabase.obtener(context).subloteDao()) } }
    // Ventas en Room: el repositorio guarda clientes y ventas; el inventario es el mismo que lee la pantalla Inventario.
    val ventas: VentaRepository by remember<PorCuenta<VentaRepository>> { PorCuenta<VentaRepository> { VentaRepository.de(context) } }
    val inventario: InventoryRepository by remember<PorCuenta<InventoryRepository>> { PorCuenta<InventoryRepository> { InventoryRepository.de(context) } }
    val ajustesSublote: AjusteSubloteRepository by remember<PorCuenta<AjusteSubloteRepository>> { PorCuenta<AjusteSubloteRepository> { AjusteSubloteRepository.de(context) } }
    val movimientosSublote: MovimientosSubloteRepository by remember<PorCuenta<MovimientosSubloteRepository>> { PorCuenta<MovimientosSubloteRepository> { MovimientosSubloteRepository.de(context) } }
    // Secado en Room.
    val secadoRepositorio: SecadoRepository by remember<PorCuenta<SecadoRepository>> { PorCuenta<SecadoRepository> { SecadoRepository.de(context) } }
    val scope = rememberCoroutineScope()

    // Cuenta con sesión: al cambiar, se cargan sus límites y, solo en la variante de demostración, sus datos
    // de ejemplo (en su base demo, nunca en la real).
    val sesionInicial = remember { runCatching { FirebaseSessionGateway.usuarioActual() } }
    var uidSesion by remember { mutableStateOf(sesionInicial.getOrNull()?.uid) }
    DisposableEffect(Unit) {
        if (sesionInicial.isSuccess) {
            val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
            val oyente = com.google.firebase.auth.FirebaseAuth.AuthStateListener { uidSesion = it.currentUser?.uid }
            auth.addAuthStateListener(oyente)
            onDispose { auth.removeAuthStateListener(oyente) }
        } else {
            onDispose { }
        }
    }
    LaunchedEffect(uidSesion) {
        com.cafesmart.app.data.limites.ConfiguracionLimites(
            com.cafesmart.app.data.limites.AlmacenLimitesPreferencias(context, uidSesion)
        ).cargar()
        uidSesion?.let { com.cafesmart.app.data.seed.cargarDemoSiCorresponde(context, it) }
        // Recordatorios de humedad de esta cuenta: los que vencieron con otra cuenta en el teléfono salen ahora.
        uidSesion?.let { gestorRecordatorios(context, it).reprogramar() }
        uidSesion?.let { uid ->
            // Si falla, se intenta otra vez en el próximo inicio de sesión; los datos pendientes no se pierden.
            runCatching { asegurarNegocio(uid, NegocioRepository.de(context), negociosPendientes, System.currentTimeMillis()) }
        }
    }

    // Guarda en Room el negocio del registro (en la base de la cuenta recién creada) y solo entonces muestra
    // "Registro exitoso". Antes se lanzaba sin esperar ni revisar errores y se navegaba de inmediato.
    val guardarNegocio: (RegistrationData) -> Unit = { data ->
        val uidNuevo = FirebaseSessionGateway.usuarioActual()?.uid
        if (uidNuevo == null) cargandoCuenta = false
        uidNuevo?.let { uid ->
            cargandoCuenta = true
            scope.launch {
                try {
                    registrarNegocio(
                        uid = uid,
                        pendiente = NegocioPendiente(data.businessName.trim(), data.businessType.name, data.phone.trim()),
                        negocios = NegocioRepository.de(context),
                        pendientes = negociosPendientes,
                        ahora = System.currentTimeMillis(),
                    )
                    negocioSinGuardar = null
                    registrationSuccess = data
                    navController.navigate(Routes.REGISTER_SUCCESS) { launchSingleTop = true }
                    destinoCarga = Routes.REGISTER_SUCCESS
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // La cuenta sigue creada y con su uid; los datos quedan pendientes para reintentar.
                    cargandoCuenta = false
                    negocioSinGuardar = data
                }
            }
        }
    }

    // Atiende los resultados de Firebase (una sola vez cada uno): navegar o mostrar el error.
    LaunchedEffect(Unit) {
        authViewModel.events.collect { evento ->
            when (evento) {
                AuthEvent.LoggedIn -> {
                    // Guarda la casilla y el correo antes de que reset() limpie el formulario.
                    recordarTrasIngresar(preferenciaSesion, authViewModel.uiState.rememberMe, authViewModel.uiState.loginEmail)
                    authViewModel.reset()
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                    destinoCarga = Routes.HOME
                }

                is AuthEvent.Registered -> {
                    // Firebase ya dejó la sesión abierta al crear la cuenta; se conserva como en el login.
                    preferenciaSesion.guardarRecordar(true)
                    // La cuenta ya existe en Firebase; los datos del negocio se guardan en Room con el uid y,
                    // cuando quedan guardados, se muestra "Registro exitoso".
                    dialogs.registrationError = null
                    dialogs.authError = null
                    guardarNegocio(evento.data)
                }

                is AuthEvent.LoginFailed -> {
                    cargandoCuenta = false
                    dialogs.authError = authErrorDialogData(evento.error, AuthOrigin.LOGIN)
                }

                is AuthEvent.RegistrationFailed -> {
                    cargandoCuenta = false
                    dialogs.authError = authErrorDialogData(evento.error, AuthOrigin.REGISTRO)
                }
            }
        }
    }

    // Aviso de humedad tocado: abre ese sublote desde Inicio o Inventario. En otra pantalla espera, para no
    // sacar a la persona de un registro a medias ni saltarse el inicio de sesión.
    // Solo se abre en la cuenta dueña del aviso; con otra cuenta se descarta (sería otro sublote con el mismo número).
    val subloteAvisado by subloteDelAviso.collectAsState()
    val entradaActual by navController.currentBackStackEntryAsState()
    androidx.compose.runtime.LaunchedEffect(subloteAvisado, entradaActual) {
        val aviso = subloteAvisado ?: return@LaunchedEffect
        val ruta = entradaActual?.destination?.route ?: return@LaunchedEffect
        if (ruta == Routes.HOME || ruta.startsWith("inventory")) {
            subloteDelAviso.value = null
            if (aviso.cuenta == claveCuenta(FirebaseSessionGateway.usuarioActual()?.uid)) {
                navController.navigate(Routes.inventoryDetail(aviso.subloteId.toString()))
            }
        }
    }

    Box(modifier) {
    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
        modifier = Modifier.fillMaxSize()
    ) {
        // ── Cuenta ──────────────────────────────────────────
        composable(Routes.SPLASH) { entrada ->
            SplashRoute(
                resolverDestino = {
                    resolverInicio(
                        hayUsuario = { sesionInicial.getOrThrow() != null },
                        preferencia = preferenciaSesion,
                        cerrarSesion = FirebaseSessionGateway::cerrarSesion,
                        informarError = {
                            android.util.Log.w("CafeSmartStartup", "No se pudo comprobar la sesión al iniciar")
                        },
                    )
                },
                onDestino = { destino ->
                    if (navController.currentBackStackEntry == entrada) {
                        val ruta = if (destino == DestinoInicial.INICIO) Routes.HOME else Routes.LOGIN
                        navController.navigate(ruta) {
                            popUpTo(Routes.SPLASH) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
            )
        }
        composable(Routes.LOGIN) {
            var showExitConfirmation by remember { mutableStateOf(false) }

            LoginScreen(
                state = authState,
                isSubmitting = authState.isSubmitting,
                onChange = authViewModel::update,
                onSubmit = {
                    authViewModel.submitLogin { credenciales ->
                        if (MODO_DEMOSTRACION) {
                            // Limpia la contraseña temporal; al entrar, el login sale de la pila.
                            authViewModel.reset()
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.LOGIN) { inclusive = true }
                            }
                        } else {
                            authViewModel.login(credenciales)
                        }
                    }
                },
                onRegister = {
                    authViewModel.goToRegister()
                    navController.navigate(Routes.REGISTER_STEP1) { launchSingleTop = true }
                },
                onGoogle = iniciarConGoogle,
                onForgotPassword = { navController.navigateTo(Routes.FORGOT_PASSWORD) },
                onHelp = { dialogs.help = AuthHelpContext.LOGIN },
                onSupport = { dialogs.active = AuthAuxDialog.SUPPORT },
                onExit = { showExitConfirmation = true }
            )

            if (showExitConfirmation) {
                ConfirmDestructiveDialog(
                    title = "Salir de Café Smart",
                    message = "¿Deseas cerrar la aplicación?",
                    onConfirm = {
                        showExitConfirmation = false
                        (context as? Activity)?.finish()
                    },
                    onDismiss = { showExitConfirmation = false }
                )
            }
        }
        composable(Routes.FORGOT_PASSWORD) {
            val recuperarViewModel: RecuperarContrasenaViewModel = viewModel()
            val recuperarState by recuperarViewModel.state.collectAsState()
            RecuperarContrasenaScreen(
                estado = recuperarState,
                onBack = { navController.popBackStack() },
                onCorreoChange = recuperarViewModel::cambiarCorreo,
                onEnviar = recuperarViewModel::enviar,
                onReenviar = recuperarViewModel::reenviar,
                onVolverAlLogin = { navController.popBackStack(Routes.LOGIN, inclusive = false) }
            )
        }
        composable(Routes.REGISTER_STEP1) {
            // "Atrás" del sistema también retrocede el estado del ViewModel.
            BackHandler {
                authViewModel.back()
                navController.popBackStack()
            }
            RegisterStep1Screen(
                state = authState,
                onChange = authViewModel::update,
                onBack = {
                    authViewModel.back()
                    navController.popBackStack()
                },
                onContinue = {
                    // nextStep valida; solo avanza si el formulario es correcto.
                    authViewModel.nextStep()
                    if (authViewModel.uiState.page == AuthPage.REGISTER_STEP_2) {
                        navController.navigate(Routes.REGISTER_STEP2) { launchSingleTop = true }
                    }
                },
                onHelp = { dialogs.help = AuthHelpContext.REGISTER_STEP_1 },
                onSupport = { dialogs.active = AuthAuxDialog.SUPPORT }
            )
        }
        composable(Routes.REGISTER_STEP2) {
            BackHandler {
                authViewModel.back()
                navController.popBackStack()
            }
            RegisterStep2Screen(
                state = authState,
                isSubmitting = authState.isSubmitting,
                onChange = authViewModel::update,
                onBack = {
                    authViewModel.back()
                    navController.popBackStack()
                },
                onCreateAccount = { authViewModel.submitRegistration(processRegistration) },
                onGoogle = iniciarConGoogle,
                onHelp = { dialogs.help = AuthHelpContext.REGISTER_STEP_2 },
                onSupport = { dialogs.active = AuthAuxDialog.SUPPORT }
            )
        }
        composable(Routes.REGISTER_SUCCESS) {
            registrationSuccess?.let { data ->
                RegistrationSuccessScreen(
                    registration = data,
                    isDemo = MODO_DEMOSTRACION,
                    onGoHome = {
                        registrationSuccess = null
                        pendingRegistration = null
                        authViewModel.reset()
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    },
                    // Vuelve al paso 2 conservando los campos.
                    onBackToRegister = {
                        registrationSuccess = null
                        navController.popBackStack()
                    }
                )
            }
        }

        // ── Inicio ──────────────────────────────────────────
        composable(Routes.HOME) {
            var showLogoutConfirmation by remember { mutableStateOf(false) }

            // Datos reales de Room: los mismos sublotes, capacidad y peso del bulto que Inventario, y las compras
            // guardadas para el "Resumen del día". Se actualiza solo cuando Compras (o Gastos) guarda algo.
            val homeViewModel: HomeViewModel = viewModel {
                HomeViewModel(
                    inventario = inventario,
                    compras = AppDatabase.obtener(context).compraDao().observarTodas(),
                    negocios = negocios,
                    uid = FirebaseSessionGateway.usuarioActual()?.uid,
                    nombresProductores = { AppDatabase.obtener(context).productorDao().listar().associate { it.id to it.nombre } },
                    // Ventas en Room (PR #43), con el costo y los gastos de cada sublote vendido (mismo cálculo del Resumen).
                    ventas = { OrigenFinancieroRoom.de(context).ventas() },
                )
            }
            val homeState by homeViewModel.uiState.collectAsState()
            // Al volver a Inicio (desde otra app o pantalla), si ya es otro día se recalculan los indicadores de hoy.
            val ciclo = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
            DisposableEffect(ciclo) {
                val oyente = androidx.lifecycle.LifecycleEventObserver { _, evento ->
                    if (evento == androidx.lifecycle.Lifecycle.Event.ON_RESUME) homeViewModel.revisarDia()
                }
                ciclo.addObserver(oyente)
                onDispose { ciclo.removeObserver(oyente) }
            }

            HomeScreen(
                estado = homeState,
                onReintentar = homeViewModel::reintentar,
                onSalir = { showLogoutConfirmation = true },
                onRegistrarGasto = { navController.navigateTo(Routes.EXPENSE_NEW) },
                onVerGastos = { navController.navigateTo(Routes.EXPENSES) },
                // "Ver todos" no tiene un grupo concreto: abre el Resumen de inventario.
                onVerSublotes = { navController.navigateTo(Routes.INVENTORY) },
                // La barra inferior manda el nombre de la pestaña.
                onNavegar = { destino ->
                    when (destino) {
                        "compras" -> navController.navigateTo(Routes.PURCHASE_STEP1)
                        "inventario" -> navController.navigateTo(Routes.INVENTORY)
                        "ventas" -> navController.navigateTo(Routes.SALE_STEP1)
                        "ajustes" -> navController.navigateTo(Routes.SETTINGS)
                    }
                },
                // Vuelve a leer Room (inventario, compras y nombres de productores).
                onActualizar = homeViewModel::actualizar,
                onAjustarBodega = { navController.navigateTo(Routes.SETTINGS_WAREHOUSE) },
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

        // ── Inventario ──────────────────────────────────────
        composable(Routes.INVENTORY) {
            // viewModel() ligado a esta entrada del NavHost. Lee los sublotes de Room (InventoryRepository) y
            // se actualiza solo cuando Compras guarda una compra nueva.
            val inventoryViewModel: InventoryViewModel = viewModel {
                InventoryViewModel(
                    inventario = inventario,
                    negocios = negocios,
                    uid = FirebaseSessionGateway.usuarioActual()?.uid
                )
            }
            val inventoryState by inventoryViewModel.uiState.collectAsState()
            // Si no queda café disponible pero hay secados en curso, la fila "Café secando" sigue en el estado vacío.
            // Se vuelve a leer cuando cambia el inventario (iniciar, cancelar o finalizar un secado lo cambian).
            val haySecadosEnCurso by produceState(false, inventoryState.resumen) {
                value = try { secadoRepositorio.secadosEnCurso().isNotEmpty() } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            }

            InventoryScreen(
                estado = inventoryState,
                haySecadosEnCurso = haySecadosEnCurso,
                // Figma: cada tipo abre su lista por calidad.
                onTipoClick = { tipo -> navController.navigateTo(Routes.inventoryType(tipo.name)) },
                onOrdenChange = inventoryViewModel::cambiarOrden,
                onAjustarBodega = { navController.navigateTo(Routes.SETTINGS_WAREHOUSE) },
                onRegistrarCompra = { navController.navigateTo(Routes.PURCHASE_STEP1) },
                onSecadoClick = { navController.navigateTo(Routes.DRYING_STEP4) },
                // La barra inferior manda el nombre de la pestaña.
                onNavegar = { destino ->
                    when (destino) {
                        "inicio" -> navController.popBackStack(Routes.HOME, inclusive = false)
                        "compras" -> navController.navigateTo(Routes.PURCHASE_STEP1)
                        "ventas" -> navController.navigateTo(Routes.SALE_STEP1)
                        "ajustes" -> navController.navigateTo(Routes.SETTINGS)
                    }
                }
            )
        }
        composable(
            route = Routes.INVENTORY_TYPE,
            arguments = listOf(navArgument(Routes.ARG_TIPO) { type = NavType.StringType })
        ) { entry ->
            val tipo = tipoCafeDesdeRuta(entry.arguments?.getString(Routes.ARG_TIPO))
            if (tipo == null) {
                // Tipo desconocido en la ruta: se vuelve a la pantalla anterior en vez de mostrar otro tipo.
                androidx.compose.runtime.LaunchedEffect(Unit) { navController.popBackStack() }
                return@composable
            }
            val modelo: InventoryViewModel = viewModel {
                InventoryViewModel(inventario, negocios = negocios, uid = FirebaseSessionGateway.usuarioActual()?.uid)
            }
            val estado by modelo.uiState.collectAsState()
            // Las pestañas cambian el tipo en la misma pantalla: no recarga, conserva el orden y, al volver
            // de los sublotes, sigue marcado el último tipo elegido.
            var tipoElegido by rememberSaveable { mutableStateOf(tipo) }
            CalidadesTipoScreen(
                estado = estado,
                tipo = tipoElegido,
                onTodosClick = { navController.popBackStack(Routes.INVENTORY, inclusive = false) },
                onTipoClick = { tipoElegido = it },
                onCalidadClick = { loteId -> navController.navigateTo(Routes.inventoryList(loteId)) },
                onIniciarSecado = { navController.navigateTo(Routes.DRYING_STEP1) },
                onSecadoClick = { navController.navigateTo(Routes.DRYING_STEP4) },
                onOrdenChange = modelo::cambiarOrden,
                onAjustarBodega = { navController.navigateTo(Routes.SETTINGS_WAREHOUSE) },
                onNavegar = { destino ->
                    when (destino) {
                        "inicio" -> navController.popBackStack(Routes.HOME, inclusive = false)
                        "inventario" -> navController.popBackStack(Routes.INVENTORY, inclusive = false)
                        "compras" -> navController.navigateTo(Routes.PURCHASE_STEP1)
                        "ventas" -> navController.navigateTo(Routes.SALE_STEP1)
                        "ajustes" -> navController.navigateTo(Routes.SETTINGS)
                    }
                }
            )
        }
        composable(
            route = Routes.INVENTORY_LIST,
            arguments = listOf(navArgument(Routes.ARG_LOTE_ID) { type = NavType.LongType })
        ) { entry ->
            val loteId = entry.arguments?.getLong(Routes.ARG_LOTE_ID) ?: 0L
            val modelo: InventoryViewModel = viewModel {
                InventoryViewModel(inventario, negocios = negocios, uid = FirebaseSessionGateway.usuarioActual()?.uid)
            }
            val estado by modelo.uiState.collectAsState()
            SublotesGrupoScreen(
                estado = estado,
                loteId = loteId,
                onBack = { navController.popBackStack() },
                onOrdenChange = modelo::cambiarOrden,
                onSubloteClick = { id -> navController.navigateTo(Routes.inventoryDetail(id.toString())) },
            )
        }
        composable(
            route = Routes.INVENTORY_DETAIL,
            arguments = listOf(navArgument(Routes.ARG_BATCH_ID) { type = NavType.StringType })
        ) { entry ->
            val batchId = entry.arguments?.getString(Routes.ARG_BATCH_ID).orEmpty()
            DetalleSubloteRoute(
                inventario = inventario,
                negocios = negocios,
                uid = FirebaseSessionGateway.usuarioActual()?.uid,
                batchId = batchId,
                onBack = { navController.popBackStack() },
                onVerGastos = { navController.navigateTo(Routes.inventoryBatchExpenses(batchId)) },
                onAjustar = { navController.navigateTo(Routes.inventoryAdjust(batchId)) },
                onVerMovimientos = { navController.navigateTo(Routes.inventoryMovements(batchId)) },
                onVender = {
                    batchId.toLongOrNull()?.let { navController.navigateTo(Routes.saleStep1DesdeSublote(it)) }
                },
            )
        }
        composable(
            route = Routes.INVENTORY_ADJUST,
            arguments = listOf(navArgument(Routes.ARG_BATCH_ID) { type = NavType.StringType })
        ) { entry ->
            AjusteSubloteRoute(
                inventario = inventario,
                ajustes = ajustesSublote,
                batchId = entry.arguments?.getString(Routes.ARG_BATCH_ID).orEmpty(),
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.INVENTORY_MOVEMENTS,
            arguments = listOf(navArgument(Routes.ARG_BATCH_ID) { type = NavType.StringType })
        ) { entry ->
            MovimientosSubloteRoute(
                movimientos = movimientosSublote,
                batchId = entry.arguments?.getString(Routes.ARG_BATCH_ID).orEmpty(),
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.INVENTORY_BATCH_EXPENSES,
            arguments = listOf(navArgument(Routes.ARG_BATCH_ID) { type = NavType.StringType })
        ) { entry ->
            GastosSubloteRoute(navController, entry)
        }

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

        // ── Compras ─────────────────────────────────────────
        // Los pasos 1-3 y la pantalla final los resuelve PurchaseFlow con el estado del ViewModel.
        composable(Routes.PURCHASE_STEP1) {
            // viewModel { } ligado a esta entrada del NavHost: se limpia al salir de la ruta.
            // El borrador recupera la compra a medio hacer (girar, proceso cerrado por Android o app cerrada).
            // Clave por cuenta: otra cuenta no ve este borrador.
            val purchaseViewModel: PurchaseViewModel = viewModel {
                PurchaseViewModel(
                    compras, ocupacion,
                    BorradorDeOperacion(
                        AlmacenBorradoresPreferencias(context),
                        claveBorrador(TipoOperacion.COMPRA, FirebaseSessionGateway.usuarioActual()?.uid, CuentaLocal.demo),
                        createSavedStateHandle(),
                    ),
                )
            }
            val estado by purchaseViewModel.uiState.collectAsState()

            // Los productores guardados en Room se leen al abrir Compras.
            LaunchedEffect(Unit) { purchaseViewModel.cargarProductores() }

            // La capacidad y la ocupacion de la bodega alimentan los avisos de capacidad; se actualizan solas.
            val uidActual = FirebaseSessionGateway.usuarioActual()?.uid
            LaunchedEffect(uidActual) {
                if (uidActual == null) {
                    purchaseViewModel.actualizarBodega(0.0, ocupacion.kgOcupados())
                } else {
                    // Los kilos se leen en cada emision, para no usar un valor viejo si cambia la capacidad.
                    // Si la lectura falla, la bodega queda "sin cargar": no se afirma que falta configurarla.
                    try {
                        negocios.observar(uidActual).collect {
                            purchaseViewModel.actualizarBodega(it?.capacidadBodegaKg ?: 0.0, ocupacion.kgOcupados())
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.w("CafeSmartCompras", "No se pudo leer la capacidad de la bodega")
                    }
                }
            }

            // "Atrás" del sistema en la pantalla final lleva al inicio, no al paso 3.
            BackHandler(enabled = estado.compraRegistrada) {
                purchaseViewModel.reiniciarCompra()
                navController.popBackStack(Routes.HOME, inclusive = false)
            }

            Box(Modifier.fillMaxSize()) {
                PurchaseFlow(
                    viewModel = purchaseViewModel,
                    onConfigurarCapacidad = { navController.navigateTo(Routes.SETTINGS_WAREHOUSE) },
                    onHistorial = { navController.navigateTo(Routes.PURCHASE_HISTORY) },
                    onSalir = { navController.popBackStack() },
                    onIrAInventario = {
                        navController.navigate(Routes.INVENTORY) {
                            popUpTo(Routes.HOME)
                        }
                    }
                )
                // Mismo aviso verde y en el mismo lugar que al recuperar una venta.
                com.cafesmart.app.ui.components.AvisoSuperior(
                    aviso = estado.avisoRecuperacion?.let { AvisoUi(it, com.cafesmart.app.ui.components.TipoAviso.EXITO) },
                    onOculto = purchaseViewModel::ocultarAvisoRecuperacion,
                )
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

        // ── Secado ──────────────────────────────────────────
        // Orden del Figma: 1 → 2 → 3 → 4 → 5 → 6 (sin gastos) o 5 → 7 (gastos) → 6.
        composable(Routes.DRYING_STEP1) {
            // viewModel() ligado a esta entrada: los pasos 2 y 3 usan este mismo ViewModel. Lleva el borrador de inicio
            // por cuenta: lo elegido se recupera al volver, aunque la app se haya cerrado.
            val vm: SecadoViewModel = viewModel {
                SecadoViewModel(secadoRepositorio, borradorSecado(context, TipoOperacion.SECADO_INICIO, createSavedStateHandle()))
            }
            val estado by vm.uiState.collectAsState()
            LaunchedEffect(Unit) { vm.estaEnPaso(1) }
            // Borrador recuperado en el paso 2: se abre ese paso una sola vez.
            LaunchedEffect(estado.irAPaso) {
                val paso = estado.irAPaso ?: return@LaunchedEffect
                vm.pasoRecuperadoAbierto()
                if (paso == 2) navController.navigateTo(Routes.DRYING_STEP2)
            }
            Box(Modifier.fillMaxSize()) {
                SecadoStep1Flow(
                    viewModel = vm,
                    onContinuar = { navController.navigateTo(Routes.DRYING_STEP2) },
                    onSalir = { navController.popBackStack() }
                )
                AvisoSecado(estado.avisoRecuperacion, vm::ocultarAvisoRecuperacion)
            }
        }
        composable(Routes.DRYING_STEP2) { entrada ->
            val vm = rememberSecadoViewModel(navController, entrada, secadoRepositorio, context)
            val estado by vm.uiState.collectAsState()
            LaunchedEffect(Unit) {
                vm.estaEnPaso(2)
                // Android recreó la pila directamente en el paso 2: ya se está aquí.
                if (vm.uiState.value.irAPaso == 2) vm.pasoRecuperadoAbierto()
            }
            Box(Modifier.fillMaxSize()) {
                SecadoStep2Flow(
                    viewModel = vm,
                    // El paso 2 se quita de la pila: "atras" desde el paso 3 no puede volver a iniciar el secado.
                    onIniciado = {
                        navController.navigate(Routes.DRYING_STEP3) { popUpTo(Routes.DRYING_STEP2) { inclusive = true } }
                    },
                    // "Cancelar" sale de todo el registro de secado (y descarta su borrador).
                    onCancelado = { navController.salirDelSecado() },
                    onVolver = { navController.popBackStack() }
                )
                AvisoSecado(estado.avisoRecuperacion, vm::ocultarAvisoRecuperacion)
            }
        }
        composable(Routes.DRYING_STEP3) { entrada ->
            // "Atras" del sistema lleva al inicio, no al formulario.
            BackHandler { navController.popBackStack(Routes.HOME, inclusive = false) }
            val vm = rememberSecadoViewModel(navController, entrada, secadoRepositorio, context)
            val estado by vm.uiState.collectAsState()
            Box(Modifier.fillMaxSize()) {
                SecadoStep3Flow(
                    viewModel = vm,
                    onVerEnCurso = { navController.navigateTo(Routes.DRYING_STEP4) },
                    onIrAInventario = {
                        navController.navigate(Routes.INVENTORY) {
                            popUpTo(Routes.HOME)
                        }
                    }
                )
                // Solo después de que Room guardó el secado (iniciarSecado lo pone al terminar).
                AvisoSecado(estado.avisoExito, vm::ocultarAvisoExito)
            }
        }
        composable(Routes.DRYING_STEP4) { entrada ->
            // viewModel() ligado a esta entrada: el paso 5 lee de aqui cual secado se eligio.
            val vm: SecadosEnCursoViewModel = viewModel { SecadosEnCursoViewModel(secadoRepositorio) }
            val estado4 by vm.uiState.collectAsState()
            // Solo se lee (sin SavedStateHandle): el que escribe es el ViewModel del paso 5.
            val borradorFin = remember { borradorSecado(context, TipoOperacion.SECADO_FIN, null) }
            var finalizacionRevisada by rememberSaveable { mutableStateOf(false) }
            var dialogoFinalizacion by rememberSaveable { mutableStateOf(false) }
            // Abre la finalización que quedó a medias: el formulario (si el secado sigue en curso) o su gasto pendiente.
            val seguirFinalizacion = { pendiente: BorradorFinSecado ->
                if (pendiente.fase == FaseFinSecado.GASTO) {
                    entrada.savedStateHandle[CLAVE_SECADO_RECUPERADO] = pendiente.secadoId
                } else {
                    vm.elegirSecado(pendiente.secadoId)
                }
                navController.navigateTo(Routes.DRYING_STEP5)
            }
            // Una finalización a medias de un secado que sigue en curso, o con su gasto pendiente.
            fun pendienteVigente(): BorradorFinSecado? = decodificarBorradorFinSecado(borradorFin.leer())?.takeIf { b ->
                b.fase == FaseFinSecado.GASTO || vm.uiState.value.secados.any { it.secado.id == b.secadoId }
            }
            // Al entrar (una vez por entrada) se retoma lo que quedó a medias. Si ese secado ya no está en curso
            // (se canceló o se finalizó por otra vía), su borrador ya no sirve y se borra.
            LaunchedEffect(estado4.cargando) {
                if (estado4.cargando || finalizacionRevisada) return@LaunchedEffect
                finalizacionRevisada = true
                val guardada = decodificarBorradorFinSecado(borradorFin.leer()) ?: return@LaunchedEffect
                val vigente = pendienteVigente()
                if (vigente != null) seguirFinalizacion(vigente) else if (guardada.fase == FaseFinSecado.FORMULARIO) borradorFin.guardar(null)
            }
            SecadoStep4Flow(
                viewModel = vm,
                // Con otra finalización a medias se pregunta antes: no se pisa en silencio.
                onFinalizar = {
                    val pendiente = pendienteVigente()
                    if (pendiente != null && pendiente.secadoId != vm.uiState.value.elegido?.secado?.id) {
                        dialogoFinalizacion = true
                    } else {
                        navController.navigateTo(Routes.DRYING_STEP5)
                    }
                },
                onSinSecados = { navController.salirDelSecado() },
                onVolver = { navController.popBackStack() },
                // Estado vacío: el paso 4 sale de la pila para que "atrás" desde el paso 1 no vuelva a una lista vacía.
                onIniciarSecado = {
                    navController.navigate(Routes.DRYING_STEP1) { popUpTo(Routes.DRYING_STEP4) { inclusive = true } }
                }
            )
            if (dialogoFinalizacion) {
                val cerrarYSeguir = {
                    dialogoFinalizacion = false
                    pendienteVigente()?.let(seguirFinalizacion)
                    Unit
                }
                DialogoCafeSmart(
                    titulo = TITULO_FINALIZACION_SIN_TERMINAR,
                    mensaje = MENSAJE_FINALIZACION_SIN_TERMINAR,
                    onDismiss = { dialogoFinalizacion = false },
                    confirmar = AccionDialogo(BOTON_SEGUIR_FINALIZACION, EstiloAccion.PRINCIPAL, cerrarYSeguir, tag = "secado_seguir_finalizacion"),
                    descartar = AccionDialogo(BOTON_FINALIZAR_ESTE_SECADO, EstiloAccion.DESTRUCTIVA_TEXTO, {
                        dialogoFinalizacion = false
                        // Solo se borra el borrador de finalización; el de inicio y los demás no se tocan.
                        borradorFin.guardar(null)
                        navController.navigateTo(Routes.DRYING_STEP5)
                    }, tag = "secado_finalizar_este"),
                )
            }
        }
        composable(Routes.DRYING_STEP5) { entrada ->
            val enCurso = rememberSecadosEnCursoViewModel(navController, entrada, secadoRepositorio)
            val entradaPaso4 = remember(entrada) { navController.getBackStackEntry(Routes.DRYING_STEP4) }
            // ViewModel ligado a la entrada del paso 5, con el id del secado elegido en el paso 4 en este momento (o el de
            // un gasto pendiente que se retoma). Cada vez que se entra al paso 5 desde el 4 es una entrada nueva, asi que
            // no arrastra un secado anterior. Lleva el borrador de finalización por cuenta.
            val vm: FinalizarSecadoViewModel = viewModel {
                val recuperado = entradaPaso4.savedStateHandle.remove<Long>(CLAVE_SECADO_RECUPERADO)
                FinalizarSecadoViewModel(
                    secadoRepositorio,
                    recuperado ?: enCurso.uiState.value.elegido?.secado?.id ?: SIN_SECADO,
                    borrador = borradorSecado(context, TipoOperacion.SECADO_FIN, createSavedStateHandle()),
                )
            }
            val estado5 by vm.uiState.collectAsState()
            // Secado ya finalizado con el gasto pendiente: se vuelve directo al paso 7 (una sola vez).
            LaunchedEffect(estado5.irAGasto) {
                if (estado5.irAGasto) {
                    vm.gastoAbierto()
                    navController.navigateTo(Routes.DRYING_STEP7)
                }
            }
            Box(Modifier.fillMaxSize()) {
                SecadoStep5Flow(
                    viewModel = vm,
                    enCurso = enCurso,
                    // El paso 5 NO sale de la pila: el paso 6 usa su ViewModel. Con gastos va al paso 7 (gastos del secado).
                    onConfirmado = { huboGastos ->
                        navController.navigateTo(if (huboGastos) Routes.DRYING_STEP7 else Routes.DRYING_STEP6)
                    },
                    onVolver = { navController.popBackStack() }
                )
                if (!estado5.irAGasto) AvisoSecado(estado5.avisoRecuperacion, vm::ocultarAvisoRecuperacion)
            }
        }
        composable(Routes.DRYING_STEP6) { entrada ->
            // "Atrás" del sistema lleva al inicio, no a los pasos anteriores del secado.
            BackHandler { navController.popBackStack(Routes.HOME, inclusive = false) }
            val finalizar = rememberFinalizarSecadoViewModel(navController, entrada, secadoRepositorio)
            // Los gastos que se guardaron para este secado (el ViewModel de Gastos es el de HOME, como en sus rutas).
            val gastosVm: GastosViewModel = viewModel(
                viewModelStoreOwner = remember(entrada) { navController.getBackStackEntry(Routes.HOME) },
                factory = rememberGastosViewModelFactory()
            )
            val gastos by gastosVm.uiState.collectAsState()
            val estadoFinalizar by finalizar.uiState.collectAsState()
            val gastosDelSecado = totalGastosDelSecado(gastos.gastos, estadoFinalizar.resultado?.secado?.id)
            // Llegar aquí cierra el proceso: el borrador de finalización ya no hace falta.
            LaunchedEffect(estadoFinalizar.resultado) { finalizar.resumenAbierto(conGastoRegistrado = gastosDelSecado != null) }
            Box(Modifier.fillMaxSize()) {
                SecadoStep6Flow(
                    viewModel = finalizar,
                    gastosDelSecado = gastosDelSecado,
                    onRegistrarNuevo = {
                        navController.navigate(Routes.DRYING_STEP1) {
                            popUpTo(Routes.HOME)
                        }
                    },
                    onIrAInventario = {
                        navController.navigate(Routes.INVENTORY) {
                            popUpTo(Routes.HOME)
                        }
                    },
                    onSinResultado = { navController.popBackStack(Routes.HOME, inclusive = false) }
                )
                AvisoSecado(estadoFinalizar.avisoExito, finalizar::ocultarAvisoExito)
            }
        }
        composable(Routes.DRYING_STEP7) { entrada ->
            // El secado ya se finalizo en el paso 5 (su ViewModel sigue en la pila): de el salen la tarjeta y el id.
            val finalizar = rememberFinalizarSecadoViewModel(navController, entrada, secadoRepositorio)
            val estadoFinalizar by finalizar.uiState.collectAsState()
            val resumen = estadoFinalizar.resultado?.paraGasto()
            if (resumen != null) {
                // El formulario de gasto es el de Gastos (ViewModel de HOME). Aquí solo se recuerda lo escrito en el
                // borrador del secado y, al recuperar, se vuelve a poner. Guardar el gasto lo sigue haciendo Gastos.
                val gastosVm: GastosViewModel = viewModel(
                    viewModelStoreOwner = remember(entrada) { navController.getBackStackEntry(Routes.HOME) },
                    factory = rememberGastosViewModelFactory()
                )
                val formulario = gastosVm.uiState.collectAsState().value.formulario
                Box(Modifier.fillMaxSize()) {
                    GastosRoute(navController, entrada, registro = true, secado = resumen)
                    if (estadoFinalizar.avisoRecuperacion != null) {
                        AvisoSecado(estadoFinalizar.avisoRecuperacion, finalizar::ocultarAvisoRecuperacion)
                    } else {
                        AvisoSecado(estadoFinalizar.avisoExito, finalizar::ocultarAvisoExito)
                    }
                }
                val restaurar = estadoFinalizar.gastoParaRestaurar
                LaunchedEffect(formulario.secadoId, restaurar) {
                    if (restaurar != null && formulario.secadoId == resumen.secadoId) {
                        gastosVm.editar {
                            it.copy(
                                concepto = restaurar.concepto, descripcion = restaurar.descripcion, monto = restaurar.monto,
                                fecha = restaurar.fecha ?: it.fecha, tipo = restaurar.tipo ?: it.tipo, estado = restaurar.estado ?: it.estado,
                            )
                        }
                        finalizar.gastoRestaurado()
                    }
                }
                LaunchedEffect(formulario, restaurar) {
                    if (restaurar == null && formulario.secadoId == resumen.secadoId) {
                        finalizar.recordarGasto(
                            GastoSecadoBorrador(formulario.concepto, formulario.descripcion, formulario.monto, formulario.fecha, formulario.tipo, formulario.estado)
                        )
                    }
                }
            } else {
                // Sin resultado (por ejemplo, la app se recreo) no hay secado al que asociar el gasto: al inicio.
                LaunchedEffect(Unit) { navController.popBackStack(Routes.HOME, inclusive = false) }
            }
        }

        // ── Gastos ──────────────────────────────────────────
        composable(Routes.EXPENSES) { backStackEntry ->
            GastosRoute(navController, backStackEntry, registro = false)
        }
        composable(Routes.EXPENSE_NEW) { backStackEntry ->
            GastosRoute(navController, backStackEntry, registro = true)
        }
        // Selector de sublotes que comparte el borrador con el formulario de registro.
        composable(Routes.EXPENSE_LINK_BATCHES) { backStackEntry ->
            GastosRoute(navController, backStackEntry, registro = true, asociar = true)
        }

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
                onGastosOperativos = { navController.navigateTo(Routes.EXPENSES) },
                onInformacionEmpresa = { navController.navigateTo(Routes.SETTINGS_BUSINESS) },
                onResumenFinanciero = { navController.navigateTo(Routes.FINANCE_SUMMARY) },
                onLimitesEntrada = { navController.navigateTo(Routes.SETTINGS_LIMITS) },
                onContactos = { navController.navigateTo(Routes.SETTINGS_CONTACTS) },
                onCapacidadBodega = { navController.navigateTo(Routes.SETTINGS_WAREHOUSE) },
                onProcesoSecado = { navController.navigateTo(Routes.DRYING_STEP1) },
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

    if (cargandoCuenta) {
        // Bloquea toques y "Atrás" mientras se inicia sesión o se crea la cuenta: no se envía dos veces ni se sale
        // a mitad. Sin esperas artificiales: dura lo que tarden Firebase y Room.
        BackHandler {}
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }
                .testTag("carga_cuenta")
        ) { LoadingScreen() }
    }
    }

    negocioSinGuardar?.let { data ->
        AppErrorDialog(
            title = "Registro incompleto",
            message = AVISO_NEGOCIO_SIN_GUARDAR,
            primaryButtonText = "Reintentar",
            secondaryButtonText = null,
            onRetry = { guardarNegocio(data) },
            onBack = {},
            // Sin cerrar con la "x": el negocio debe quedar guardado (también se completa al volver a iniciar sesión).
            onDismiss = {},
        )
    }

    // Diálogos de ayuda, recuperación, soporte, avisos y error de registro.
    AuthDialogs(
        state = dialogs,
        onRetryRegistration = { pendingRegistration?.let(processRegistration) },
        onAuthErrorAction = onAuthErrorAction,
        onRecovery = { navController.navigateTo(Routes.FORGOT_PASSWORD) }
    )
}

// Aviso de éxito que otra pantalla deja a Ajustes (se lee en su SavedStateHandle).
private const val CLAVE_AVISO_AJUSTES = "aviso_ajustes"
private const val AVISO_NEGOCIO_GUARDADO = "Datos del negocio guardados"
// Diálogo de "Vender sublote" con otra venta sin terminar (textos propuestos, pendientes de confirmar con el equipo).
private const val TITULO_VENTA_SIN_TERMINAR = "Tienes una venta sin terminar"
private const val MENSAJE_VENTA_SIN_TERMINAR = "Si vendes este sublote, se descarta la venta que dejaste a medias."
private const val BOTON_SEGUIR_VENTA_ANTERIOR = "Seguir esa venta"
private const val BOTON_VENDER_ESTE_SUBLOTE = "Vender este sublote"
private const val AVISO_NEGOCIO_SIN_GUARDAR = "No se pudo guardar la información del negocio. Inténtalo nuevamente."
private const val AVISO_CAPACIDAD_GUARDADA = "Capacidad de bodega actualizada correctamente"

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

/**
 * ViewModel del secado para los pasos 2 y 3: es el mismo que creo el paso 1 (ligado a su entrada de la pila),
 * asi el cafe elegido no se pierde entre pasos.
 */
@Composable
private fun rememberSecadoViewModel(
    navController: NavHostController,
    entrada: NavBackStackEntry,
    repositorio: SecadoRepository,
    contexto: Context
): SecadoViewModel {
    val entradaPaso1 = remember(entrada) { navController.getBackStackEntry(Routes.DRYING_STEP1) }
    // La fabrica solo se usa si Android cerro el proceso y la pila se restaura en el paso 2 o 3: lleva el MISMO
    // borrador que el paso 1 para que lo elegido no se pierda.
    return viewModel(entradaPaso1) {
        SecadoViewModel(repositorio, borradorSecado(contexto, TipoOperacion.SECADO_INICIO, createSavedStateHandle()))
    }
}

/** Borrador de Secado de la cuenta activa (separado en la variante de demostración). */
private fun borradorSecado(contexto: Context, tipo: TipoOperacion, estado: SavedStateHandle?) = BorradorDeOperacion(
    AlmacenBorradoresPreferencias(contexto),
    claveBorrador(tipo, FirebaseSessionGateway.usuarioActual()?.uid, CuentaLocal.demo),
    estado,
)

/** Aviso de arriba de Secado: verde al recuperar o guardar; rojo si el borrador cambió y hay que revisarlo. */
@Composable
private fun AvisoSecado(mensaje: String?, onOculto: () -> Unit) {
    com.cafesmart.app.ui.components.AvisoSuperior(
        aviso = mensaje?.let {
            AvisoUi(it, if (it == AVISO_SECADO_CAMBIO_INVENTARIO) com.cafesmart.app.ui.components.TipoAviso.ERROR else com.cafesmart.app.ui.components.TipoAviso.EXITO)
        },
        onOculto = onOculto,
    )
}

// El paso 4 deja aquí el secado cuyo gasto pendiente se retoma; el paso 5 lo lee una vez.
private const val CLAVE_SECADO_RECUPERADO = "secado_recuperado"

// Textos propuestos (por confirmar con el equipo), en la misma línea que el diálogo de Ventas.
private const val TITULO_FINALIZACION_SIN_TERMINAR = "Tienes una finalización sin terminar"
private const val MENSAJE_FINALIZACION_SIN_TERMINAR = "Si finalizas este secado, se descarta lo que dejaste a medias en el otro."
private const val BOTON_SEGUIR_FINALIZACION = "Seguir esa finalización"
private const val BOTON_FINALIZAR_ESTE_SECADO = "Finalizar este secado"

/** Id para un FinalizarSecadoViewModel sin secado: ningun secado lo tiene, asi que la pantalla dice que ya no esta en curso. */
private const val SIN_SECADO = -1L

/** ViewModel de "Secados en curso": el mismo que creo el paso 4 (ligado a su entrada de la pila). */
@Composable
private fun rememberSecadosEnCursoViewModel(
    navController: NavHostController,
    entrada: NavBackStackEntry,
    repositorio: SecadoRepository
): SecadosEnCursoViewModel {
    val entradaPaso4 = remember(entrada) { navController.getBackStackEntry(Routes.DRYING_STEP4) }
    return viewModel(entradaPaso4) { SecadosEnCursoViewModel(repositorio) }
}

/**
 * ViewModel de finalizar secado para el paso 6: el mismo que creo el paso 5 (ligado a su entrada, que sigue en la pila).
 * Si no existe (la app se recreo), se crea uno sin secado y el paso 6 vuelve al inicio.
 */
@Composable
private fun rememberFinalizarSecadoViewModel(
    navController: NavHostController,
    entrada: NavBackStackEntry,
    repositorio: SecadoRepository
): FinalizarSecadoViewModel {
    val entradaPaso5 = remember(entrada) { navController.getBackStackEntry(Routes.DRYING_STEP5) }
    val contexto = LocalContext.current
    // Sin secado elegido el ViewModel toma el del borrador: así el paso 6 o 7 restaurado no pierde el secado.
    return viewModel(entradaPaso5) {
        FinalizarSecadoViewModel(repositorio, SIN_SECADO, borrador = borradorSecado(contexto, TipoOperacion.SECADO_FIN, createSavedStateHandle()))
    }
}

/** La Activity que contiene este contexto (Credential Manager la necesita para abrir el selector de Google). */
private fun Context.actividad(): Activity? {
    var actual: Context? = this
    while (actual is ContextWrapper) {
        if (actual is Activity) return actual
        actual = actual.baseContext
    }
    return null
}

/** Navega a una ruta sin duplicarla en la cima de la pila. */
private fun NavHostController.navigateTo(route: String) =
    navigate(route) { launchSingleTop = true }

/**
 * Sale de todo el flujo de secado y vuelve a la pantalla desde la que se empezó (Inventario, Ajustes...).
 * Si el paso 1 ya no está en la pila, va a Inicio en vez de dejar la pantalla vacía.
 */
private fun NavHostController.salirDelSecado() {
    if (!popBackStack(Routes.DRYING_STEP1, inclusive = true)) {
        popBackStack(Routes.HOME, inclusive = false)
    }
}

/** Cierra sesión: vuelve al login y borra la pila ("atrás" no regresa a pantallas de la cuenta). */
private fun NavHostController.logout() =
    navigate(Routes.LOGIN) {
        popUpTo(Routes.HOME) { inclusive = true }
    }

/** Placeholder con botón "atrás" opcional y botones que navegan a otras rutas. */
@Composable
private fun NavPlaceholder(
    navController: NavHostController,
    title: String,
    route: String,
    canGoBack: Boolean = true,
    vararg links: Pair<String, String>
) {
    PlaceholderScreen(
        title = title,
        route = route,
        onBack = if (canGoBack) ({ navController.popBackStack() }) else null,
        actions = links.map { (label, target) ->
            PlaceholderAction(label) {
                navController.navigate(target) { launchSingleTop = true }
            }
        }
    )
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
