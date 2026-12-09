
package com.cafesmart.app.viewmodel.auth

// ============================================================
// IMPORTACIONES NECESARIAS
// ============================================================

// Permite leer valores de estado usando "by"

// Crea estados observables por Jetpack Compose

// Permite modificar valores de estado usando "by"

// Clase base para implementar el patrón MVVM
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cafesmart.app.data.auth.AuthRepository
import com.cafesmart.app.data.auth.AuthResult
import com.cafesmart.app.data.auth.FirebaseAuthRepository
import com.cafesmart.app.data.auth.ProveedorTokenGoogle
import com.cafesmart.app.data.auth.ResultadoTokenGoogle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch


// ============================================================
// 6. VIEWMODEL DE AUTENTICACIÓN
// ============================================================

/**
 * Administra el estado y las acciones de autenticación.
 *
 * Responsabilidades:
 *
 * - Actualizar los datos de los formularios.
 * - Controlar las pantallas del registro.
 * - Validar la información ingresada.
 * - Preparar los datos para iniciar sesión.
 * - Preparar los datos para registrar una cuenta.
 * - Administrar los mensajes de error.
 * - Restablecer los datos al salir.
 *
 * Sigue el patrón MVVM utilizado por Café Smart.
 */
class AuthViewModel(
    private val repository: AuthRepository = FirebaseAuthRepository()
) : ViewModel() {

    // Estado como StateFlow: la interfaz lo observa con collectAsState().
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    /** Estado actual, para leerlo dentro de callbacks y pruebas. */
    val uiState: AuthUiState get() = _state.value

    // Eventos de una sola vez (navegar, mostrar error). Channel: no se pierden si la UI aún no escucha.
    private val _events = Channel<AuthEvent>(Channel.BUFFERED)
    val events: Flow<AuthEvent> = _events.receiveAsFlow()

    // ========================================================
    // 8. ACTUALIZAR DATOS DEL FORMULARIO
    // ========================================================

    /**
     * Permite modificar los campos de AuthUiState.
     *
     * transform recibe el estado actual y devuelve
     * una nueva versión con los cambios.
     *
     * También limpia los errores anteriores.
     */
    fun update(
        transform: (AuthUiState) -> AuthUiState
    ) {

        _state.value = transform(uiState).copy(

            // Limpia los errores de validación
            errors = emptyMap(),

            // Limpia el error general anterior
            requestError = null
        )
    }


    // ========================================================
    // 9. IR AL PRIMER PASO DEL REGISTRO
    // ========================================================

    /**
     * Cambia la pantalla actual desde Login
     * hacia el primer paso del registro.
     */
    fun goToRegister() {

        _state.value = uiState.copy(

            // Establece la pantalla de registro
            page = AuthPage.REGISTER_STEP_1,

            // Reinicia los mensajes de error
            errors = emptyMap(),
            requestError = null
        )
    }


    // ========================================================
    // 10. REGRESAR AL INICIO DE SESIÓN
    // ========================================================

    /**
     * Cambia la pantalla actual a Login.
     *
     * No elimina los datos ingresados;
     * solamente actualiza la navegación
     * y limpia los errores.
     */
    fun goToLogin() {

        _state.value = uiState.copy(

            page = AuthPage.LOGIN,

            errors = emptyMap(),

            requestError = null
        )
    }

    /**
     * Vuelve al inicio de sesión con el correo ya escrito.
     *
     * Se usa cuando el registro falla porque el correo ya tiene cuenta:
     * la persona solo debe escribir su contraseña.
     */
    fun goToLoginWith(email: String) {

        _state.value = uiState.copy(

            page = AuthPage.LOGIN,

            loginEmail = email,

            loginPassword = "",

            errors = emptyMap(),

            requestError = null
        )
    }


    // ========================================================
    // 11. NAVEGACIÓN HACIA ATRÁS
    // ========================================================

    /**
     * Permite regresar a la pantalla anterior
     * dependiendo del paso actual.
     */
    fun back() {

        when (uiState.page) {

            // Si ya está en Login, no hace ningún cambio
            AuthPage.LOGIN -> Unit

            // Desde el paso 1 regresa al inicio de sesión
            AuthPage.REGISTER_STEP_1 -> {

                goToLogin()
            }

            // Desde el paso 2 regresa al paso 1
            AuthPage.REGISTER_STEP_2 -> {

                _state.value = uiState.copy(

                    page = AuthPage.REGISTER_STEP_1,

                    // Limpia los errores de los campos
                    errors = emptyMap()
                )
            }
        }
    }


    // ========================================================
    // 12. AVANZAR AL SEGUNDO PASO DEL REGISTRO
    // ========================================================

    /**
     * Comprueba que el nombre y el tipo
     * de negocio sean válidos.
     *
     * Si encuentra errores, los muestra.
     *
     * Si no encuentra errores, permite
     * avanzar al segundo paso.
     */
    fun nextStep() {

        // Ejecuta las validaciones del primer paso
        val errors = AuthValidation.stepOne(
            uiState.businessName,
            uiState.businessType
        )

        // Si existen errores, no permite continuar
        if (errors.isNotEmpty()) {

            _state.value = uiState.copy(
                errors = errors
            )

        } else {

            // Los campos son válidos y avanza al paso 2
            _state.value = uiState.copy(

                page = AuthPage.REGISTER_STEP_2,

                errors = emptyMap()
            )
        }
    }


    // ========================================================
    // 13. PROCESAR EL INICIO DE SESIÓN
    // ========================================================

    /**
     * Valida los campos del inicio de sesión.
     *
     * onValid se ejecuta únicamente cuando
     * los datos superan las validaciones locales.
     *
     * IMPORTANTE:
     * Validar el formulario no significa que
     * las credenciales sean correctas en el servidor.
     */
    fun submitLogin(
        onValid: (LoginCredentials) -> Unit
    ) {

        // Valida correo y contraseña
        val errors = AuthValidation.login(
            uiState.loginEmail,
            uiState.loginPassword
        )

        // Comprueba si existen errores
        if (errors.isNotEmpty()) {

            // Guarda los errores para mostrarlos
            _state.value = uiState.copy(
                errors = errors
            )

            // Detiene el proceso
            return
        }

        // Si no hay errores, entrega las credenciales
        onValid(

            LoginCredentials(

                // Elimina espacios alrededor del correo
                email = uiState.loginEmail.trim(),

                // Conserva la contraseña escrita
                password = uiState.loginPassword,

                // Incluye la preferencia de recordar sesión
                rememberMe = uiState.rememberMe
            )
        )
    }


    // ========================================================
    // 14. PROCESAR EL REGISTRO DE UNA CUENTA
    // ========================================================

    /**
     * Valida los datos del segundo paso.
     *
     * Si son válidos, construye un objeto
     * RegistrationData y lo entrega a onValid.
     *
     * Este método no crea directamente
     * la cuenta en el servidor.
     */
    fun submitRegistration(
        onValid: (RegistrationData) -> Unit
    ) {

        // Ejecuta las validaciones del segundo paso
        val errors = AuthValidation.stepTwo(
            uiState
        )

        // Si existen errores, detiene el registro
        if (errors.isNotEmpty()) {

            _state.value = uiState.copy(
                errors = errors
            )

            return
        }

        /**
         * Obtiene el tipo de negocio seleccionado.
         *
         * requireNotNull exige que el valor no sea null.
         *
         * Si fuera null, generaría una excepción.
         */
        val type = requireNotNull(
            uiState.businessType
        )

        // Entrega todos los datos del registro
        onValid(

            RegistrationData(

                // Información del negocio
                businessName = uiState.businessName.trim(),
                businessType = type,

                // Información personal
                firstName = uiState.firstName.trim(),
                lastName = uiState.lastName.trim(),

                // Información de contacto
                phone = uiState.phone.trim(),
                email = uiState.email.trim(),

                // Contraseña de la cuenta
                password = uiState.password
            )
        )
    }


    // ========================================================
    // 16. LIMPIAR LOS DATOS DE AUTENTICACIÓN
    // ========================================================
    // INICIO DE SESIÓN, REGISTRO Y CIERRE DE SESIÓN (Firebase)
    // ========================================================

    /** Inicia sesión con Firebase. Las credenciales ya vienen validadas por submitLogin. */
    fun login(credentials: LoginCredentials) {
        if (_state.value.isSubmitting) return
        _state.value = _state.value.copy(isSubmitting = true, requestError = null)
        viewModelScope.launch {
            val resultado = repository.signIn(credentials.email, credentials.password)
            _state.value = _state.value.copy(isSubmitting = false)
            _events.send(
                when (resultado) {
                    AuthResult.Success -> AuthEvent.LoggedIn
                    is AuthResult.Failure -> AuthEvent.LoginFailed(resultado.error)
                }
            )
        }
    }

    /**
     * Entra con Google: pide el token al [proveedor] (no se guarda, porque necesita la Activity) y con él inicia
     * sesión en Firebase. Si la persona cierra el selector no pasa nada (sin error). Una cuenta nueva entra igual.
     */
    fun loginConGoogle(proveedor: ProveedorTokenGoogle) {
        if (_state.value.isSubmitting) return
        _state.value = _state.value.copy(isSubmitting = true, requestError = null)
        viewModelScope.launch {
            val evento: AuthEvent? = when (val token = proveedor.obtenerIdToken()) {
                is ResultadoTokenGoogle.Token -> when (val resultado = repository.signInWithGoogle(token.idToken)) {
                    AuthResult.Success -> AuthEvent.LoggedIn
                    is AuthResult.Failure -> AuthEvent.LoginFailed(resultado.error)
                }
                ResultadoTokenGoogle.Cancelado -> null
                is ResultadoTokenGoogle.Falla -> AuthEvent.LoginFailed(token.error)
            }
            _state.value = _state.value.copy(isSubmitting = false)
            evento?.let { _events.send(it) }
        }
    }

    /** Crea la cuenta en Firebase. Los datos ya vienen validados por submitRegistration. */
    fun register(data: RegistrationData) {
        if (_state.value.isSubmitting) return
        _state.value = _state.value.copy(isSubmitting = true, requestError = null)
        viewModelScope.launch {
            val resultado = repository.register(
                email = data.email,
                password = data.password,
                displayName = "${data.firstName} ${data.lastName}".trim()
            )
            _state.value = _state.value.copy(isSubmitting = false)
            _events.send(
                when (resultado) {
                    AuthResult.Success -> AuthEvent.Registered(data)
                    is AuthResult.Failure -> AuthEvent.RegistrationFailed(resultado.error)
                }
            )
        }
    }

    /** Cierra la sesión de Firebase y limpia los formularios. */
    fun signOut() {
        repository.signOut()
        reset()
    }

    private var cuentaRecordadaCargada = false

    /**
     * «Recordar mi cuenta»: deja en el login el correo recordado y la casilla como quedó. La contraseña siempre vacía.
     * [soloLaPrimeraVez] = true al abrir la app: se aplica una vez por ViewModel y solo con el formulario sin tocar
     * (girar el teléfono no pisa lo que se está escribiendo). Al cerrar sesión se llama con false.
     */
    fun aplicarCuentaRecordada(correo: String, recordar: Boolean, soloLaPrimeraVez: Boolean = false) {
        if (soloLaPrimeraVez) {
            val actual = _state.value
            if (cuentaRecordadaCargada || actual.loginEmail.isNotEmpty() || actual.loginPassword.isNotEmpty()) return
        }
        cuentaRecordadaCargada = true
        _state.value = _state.value.copy(
            loginEmail = if (recordar) correo else "",
            loginPassword = "",
            rememberMe = recordar
        )
    }

    // ========================================================

    /**
     * Restablece todos los datos a sus valores iniciales.
     *
     * Limpia:
     * - Correo y contraseña de Login.
     * - Información del negocio.
     * - Datos del administrador.
     * - Errores de validación.
     *
     * También regresa a LOGIN.
     */
    fun reset() {

        _state.value = AuthUiState()
    }
}
