package com.cafesmart.app.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cafesmart.app.R
import com.cafesmart.app.data.auth.AuthError
import com.cafesmart.app.data.auth.ProveedorTokenGoogleCredentialManager
import com.cafesmart.app.data.borradores.AlmacenBorradoresPreferencias
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.borradores.TipoOperacion
import com.cafesmart.app.data.borradores.claveBorrador
import com.cafesmart.app.data.finanzas.OrigenFinancieroRoom
import com.cafesmart.app.data.inventario.AjusteSubloteRepository
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.inventario.MovimientosSubloteRepository
import com.cafesmart.app.data.inventario.OrigenOcupacionRoom
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.CuentaLocal
import com.cafesmart.app.data.local.PorCuenta
import com.cafesmart.app.data.negocio.AlmacenNegocioPendiente
import com.cafesmart.app.data.negocio.NegocioPendiente
import com.cafesmart.app.data.negocio.NegocioRepository
import com.cafesmart.app.data.negocio.asegurarNegocio
import com.cafesmart.app.data.negocio.registrarNegocio
import com.cafesmart.app.data.purchase.PurchaseRepository
import com.cafesmart.app.data.recordatorios.gestorRecordatorios
import com.cafesmart.app.data.recordatorios.subloteDelAviso
import com.cafesmart.app.data.sale.VentaRepository
import com.cafesmart.app.data.secado.SecadoRepository
import com.cafesmart.app.data.session.DestinoInicial
import com.cafesmart.app.data.session.FirebaseSessionGateway
import com.cafesmart.app.data.session.PreferenciaSesionLocal
import com.cafesmart.app.data.session.recordarTrasIngresar
import com.cafesmart.app.data.session.resolverInicio
import com.cafesmart.app.ui.auth.AuthAuxDialog
import com.cafesmart.app.ui.auth.AuthDialogs
import com.cafesmart.app.ui.auth.AuthDialogsState
import com.cafesmart.app.ui.auth.AuthErrorAction
import com.cafesmart.app.ui.auth.AuthHelpContext
import com.cafesmart.app.ui.auth.AuthOrigin
import com.cafesmart.app.ui.auth.ConfirmDestructiveDialog
import com.cafesmart.app.ui.auth.LoginScreen
import com.cafesmart.app.ui.auth.MODO_DEMOSTRACION
import com.cafesmart.app.ui.auth.RecuperarContrasenaScreen
import com.cafesmart.app.ui.auth.RegisterStep1Screen
import com.cafesmart.app.ui.auth.RegisterStep2Screen
import com.cafesmart.app.ui.auth.RegistrationFailure
import com.cafesmart.app.ui.auth.RegistrationSuccessScreen
import com.cafesmart.app.ui.auth.SIMULAR_ERROR_REGISTRO
import com.cafesmart.app.ui.auth.authErrorDialogData
import com.cafesmart.app.ui.auth.avisandoCancelacion
import com.cafesmart.app.ui.components.AppErrorDialog
import com.cafesmart.app.ui.components.AvisoUi
import com.cafesmart.app.ui.gastos.GastosRoute
import com.cafesmart.app.ui.gastos.GastosSubloteRoute
import com.cafesmart.app.ui.home.HomeScreen
import com.cafesmart.app.ui.inventory.AjusteSubloteRoute
import com.cafesmart.app.ui.inventory.CalidadesTipoScreen
import com.cafesmart.app.ui.inventory.DetalleSubloteRoute
import com.cafesmart.app.ui.inventory.InventoryScreen
import com.cafesmart.app.ui.inventory.MovimientosSubloteRoute
import com.cafesmart.app.ui.inventory.SublotesGrupoScreen
import com.cafesmart.app.ui.screens.LoadingScreen
import com.cafesmart.app.ui.screens.SplashRoute
import com.cafesmart.app.ui.screens.purchase.PurchaseFlow
import com.cafesmart.app.viewmodel.auth.AuthEvent
import com.cafesmart.app.viewmodel.auth.AuthPage
import com.cafesmart.app.viewmodel.auth.AuthViewModel
import com.cafesmart.app.viewmodel.auth.RecuperarContrasenaViewModel
import com.cafesmart.app.viewmodel.auth.RegistrationData
import com.cafesmart.app.viewmodel.home.HomeViewModel
import com.cafesmart.app.viewmodel.inventory.InventoryViewModel
import com.cafesmart.app.viewmodel.inventory.tipoCafeDesdeRuta
import com.cafesmart.app.viewmodel.purchase.PurchaseViewModel
import com.cafesmart.app.viewmodel.recordatorios.claveCuenta
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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
    val negociosPorCuenta = remember<PorCuenta<NegocioRepository>> { PorCuenta<NegocioRepository> { NegocioRepository.de(context) } }
    val negocios: NegocioRepository by negociosPorCuenta
    // Compras y bodega en Room: el repositorio guarda productores y compras; la ocupación suma los sublotes con existencia.
    val comprasPorCuenta = remember<PorCuenta<PurchaseRepository>> { PorCuenta<PurchaseRepository> { PurchaseRepository.de(context) } }
    val compras: PurchaseRepository by comprasPorCuenta
    val ocupacionPorCuenta = remember<PorCuenta<OrigenOcupacionRoom>> { PorCuenta<OrigenOcupacionRoom> { OrigenOcupacionRoom(AppDatabase.obtener(context).subloteDao()) } }
    val ocupacion: OrigenOcupacionRoom by ocupacionPorCuenta
    // Ventas en Room: el repositorio guarda clientes y ventas; el inventario es el mismo que lee la pantalla Inventario.
    val ventasPorCuenta = remember<PorCuenta<VentaRepository>> { PorCuenta<VentaRepository> { VentaRepository.de(context) } }
    val ventas: VentaRepository by ventasPorCuenta
    val inventarioPorCuenta = remember<PorCuenta<InventoryRepository>> { PorCuenta<InventoryRepository> { InventoryRepository.de(context) } }
    val inventario: InventoryRepository by inventarioPorCuenta
    val ajustesSublote: AjusteSubloteRepository by remember<PorCuenta<AjusteSubloteRepository>> { PorCuenta<AjusteSubloteRepository> { AjusteSubloteRepository.de(context) } }
    val movimientosSublote: MovimientosSubloteRepository by remember<PorCuenta<MovimientosSubloteRepository>> { PorCuenta<MovimientosSubloteRepository> { MovimientosSubloteRepository.de(context) } }
    // Secado en Room (el grafo de Secado vive en NavSecado.kt).
    val secadoPorCuenta = remember<PorCuenta<SecadoRepository>> { PorCuenta<SecadoRepository> { SecadoRepository.de(context) } }
    val secadoRepositorio: SecadoRepository by secadoPorCuenta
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

        grafoVentas(navController, context, ventasPorCuenta, inventarioPorCuenta)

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

        grafoSecado(navController, context, secadoPorCuenta)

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

        grafoAjustes(navController, context, cerrarSesion, negociosPorCuenta, comprasPorCuenta, ocupacionPorCuenta, ventasPorCuenta)

        grafoFinanzas(navController, context)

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

private const val AVISO_NEGOCIO_SIN_GUARDAR = "No se pudo guardar la información del negocio. Inténtalo nuevamente."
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
internal fun NavHostController.navigateTo(route: String) =
    navigate(route) { launchSingleTop = true }

/** Cierra sesión: vuelve al login y borra la pila ("atrás" no regresa a pantallas de la cuenta). */
private fun NavHostController.logout() =
    navigate(Routes.LOGIN) {
        popUpTo(Routes.HOME) { inclusive = true }
    }
