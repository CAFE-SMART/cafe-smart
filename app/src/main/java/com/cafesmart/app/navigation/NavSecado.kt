package com.cafesmart.app.navigation

import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.cafesmart.app.data.local.CuentaLocal
import com.cafesmart.app.data.local.PorCuenta
import com.cafesmart.app.data.session.FirebaseSessionGateway
import com.cafesmart.app.data.borradores.AlmacenBorradoresPreferencias
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.borradores.TipoOperacion
import com.cafesmart.app.data.borradores.claveBorrador
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import com.cafesmart.app.data.secado.SecadoRepository
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.cafesmart.app.ui.components.AccionDialogo
import com.cafesmart.app.ui.components.AvisoUi
import com.cafesmart.app.ui.components.DialogoCafeSmart
import com.cafesmart.app.ui.components.EstiloAccion
import com.cafesmart.app.ui.gastos.GastosRoute
import com.cafesmart.app.ui.gastos.rememberGastosViewModelFactory
import com.cafesmart.app.viewmodel.gastos.GastosViewModel
import com.cafesmart.app.viewmodel.gastos.paraGasto
import com.cafesmart.app.viewmodel.gastos.totalGastosDelSecado
import com.cafesmart.app.ui.screens.drying.SecadoStep1Flow
import com.cafesmart.app.ui.screens.drying.SecadoStep2Flow
import com.cafesmart.app.ui.screens.drying.SecadoStep3Flow
import com.cafesmart.app.ui.screens.drying.SecadoStep4Flow
import com.cafesmart.app.ui.screens.drying.SecadoStep5Flow
import com.cafesmart.app.ui.screens.drying.SecadoStep6Flow
import com.cafesmart.app.viewmodel.drying.AVISO_SECADO_CAMBIO_INVENTARIO
import com.cafesmart.app.viewmodel.drying.BorradorFinSecado
import com.cafesmart.app.viewmodel.drying.FaseFinSecado
import com.cafesmart.app.viewmodel.drying.GastoSecadoBorrador
import com.cafesmart.app.viewmodel.drying.decodificarBorradorFinSecado
import com.cafesmart.app.viewmodel.drying.FinalizarSecadoViewModel
import com.cafesmart.app.viewmodel.drying.SecadoViewModel
import com.cafesmart.app.viewmodel.drying.SecadosEnCursoViewModel
import androidx.navigation.NavGraphBuilder

/** Pantallas de Secado del grafo. Recibe [PorCuenta] para leer en cada uso el repositorio de la cuenta con sesión. */
internal fun NavGraphBuilder.grafoSecado(
    navController: NavHostController,
    context: Context,
    porCuenta: PorCuenta<SecadoRepository>
) {
    val secadoRepositorio: SecadoRepository by porCuenta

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

/**
 * Sale de todo el flujo de secado y vuelve a la pantalla desde la que se empezó (Inventario, Ajustes...).
 * Si el paso 1 ya no está en la pila, va a Inicio en vez de dejar la pantalla vacía.
 */
private fun NavHostController.salirDelSecado() {
    if (!popBackStack(Routes.DRYING_STEP1, inclusive = true)) {
        popBackStack(Routes.HOME, inclusive = false)
    }
}
