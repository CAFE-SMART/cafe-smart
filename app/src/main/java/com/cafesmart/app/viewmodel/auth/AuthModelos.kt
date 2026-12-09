package com.cafesmart.app.viewmodel.auth

import com.cafesmart.app.data.auth.AuthError

// ============================================================
// 1. PANTALLAS DISPONIBLES EN LA AUTENTICACIÓN
// ============================================================

/**
 * Define las tres pantallas del flujo de autenticación.
 *
 * LOGIN: iniciar sesión.
 * REGISTER_STEP_1: información del negocio.
 * REGISTER_STEP_2: datos del administrador.
 */
enum class AuthPage {

    LOGIN,

    REGISTER_STEP_1,

    REGISTER_STEP_2
}


// ============================================================
// 2. TIPOS DE NEGOCIO
// ============================================================

/**
 * Define los modelos de negocio disponibles
 * durante el registro de Café Smart.
 *
 * Cada opción contiene:
 *
 * label: nombre que se muestra al usuario.
 * subtitle: explicación del tipo de negocio.
 */
enum class BusinessType(
    val label: String,
    val subtitle: String
) {

    // Negocio que compra y revende café
    COMPRAVENTA(
        "Compraventa",
        "Si compras café y lo revendes."
    ),

    // Organización que comercializa café
    // proveniente de productores asociados
    COOPERATIVA(
        "Cooperativa",
        "Si vendes el café de tus asociados."
    ),

    // Negocio con un modelo diferente
    PERSONALIZADO(
        "Personalizado",
        "Si tu negocio es de otro tipo."
    )
}


// ============================================================
// 3. DATOS PARA INICIAR SESIÓN
// ============================================================

/**
 * Almacena las credenciales que se entregan
 * al procesar el inicio de sesión.
 *
 * email: correo electrónico.
 * password: contraseña.
 * rememberMe: preferencia de recordar la sesión.
 */
data class LoginCredentials(

    val email: String,

    val password: String,

    val rememberMe: Boolean
)


// ============================================================
// 4. DATOS PARA CREAR UNA CUENTA
// ============================================================

/**
 * Agrupa la información del negocio
 * y del administrador.
 *
 * Se utiliza para entregar los datos completos
 * cuando el formulario supera las validaciones.
 */
data class RegistrationData(

    // Nombre del negocio cafetero
    val businessName: String,

    // Tipo de negocio seleccionado
    val businessType: BusinessType,

    // Datos personales del administrador
    val firstName: String,
    val lastName: String,

    // Número de celular
    val phone: String,

    // Correo de la cuenta
    val email: String,

    // Contraseña definida durante el registro
    val password: String
)


// ============================================================
// 5. ESTADO DE LA INTERFAZ DE AUTENTICACIÓN
// ============================================================

/**
 * AuthUiState contiene toda la información
 * que necesita el flujo de autenticación.
 *
 * Sus valores iniciales permiten mostrar
 * los formularios vacíos al comenzar.
 *
 * La pantalla inicial es LOGIN.
 */
data class AuthUiState(

    // --------------------------------------------------------
    // PANTALLA ACTUAL
    // --------------------------------------------------------

    val page: AuthPage = AuthPage.LOGIN,


    // --------------------------------------------------------
    // DATOS DEL INICIO DE SESIÓN
    // --------------------------------------------------------

    // Correo ingresado para iniciar sesión
    val loginEmail: String = "",

    // Contraseña del inicio de sesión
    val loginPassword: String = "",

    // Preferencia inicial de recordar la sesión
    val rememberMe: Boolean = true,


    // --------------------------------------------------------
    // PASO 1: INFORMACIÓN DEL NEGOCIO
    // --------------------------------------------------------

    // Nombre del negocio
    val businessName: String = "",

    // Tipo de negocio; inicialmente no seleccionado
    val businessType: BusinessType? = null,


    // --------------------------------------------------------
    // PASO 2: DATOS DEL ADMINISTRADOR
    // --------------------------------------------------------

    // Nombre de la persona administradora
    val firstName: String = "",

    // Apellidos
    val lastName: String = "",

    // Teléfono celular
    val phone: String = "",

    // Correo electrónico del administrador
    val email: String = "",

    // Contraseña del registro
    val password: String = "",

    // Confirmación de la contraseña
    val passwordConfirmation: String = "",


    // --------------------------------------------------------
    // MENSAJES DE ERROR
    // --------------------------------------------------------

    /**
     * Guarda los errores de los campos.
     *
     * Cada error se identifica mediante una clave,
     * por ejemplo "email" o "businessName".
     */
    val errors: Map<String, String> = emptyMap(),

    // Almacena errores generales de una solicitud
    val requestError: String? = null,
    // true mientras se espera la respuesta de Firebase (deshabilita los botones)
    val isSubmitting: Boolean = false
)

/** Resultados de una solicitud a Firebase que la pantalla debe atender una sola vez (navegar o avisar). */
sealed interface AuthEvent {
    data object LoggedIn : AuthEvent
    data class Registered(val data: RegistrationData) : AuthEvent
    // Llevan el AuthError para que la pantalla elija título, ícono y botones según la causa.
    data class LoginFailed(val error: AuthError) : AuthEvent {
        val message: String get() = error.mensaje
    }

    data class RegistrationFailed(val error: AuthError) : AuthEvent {
        val message: String get() = error.mensaje
    }
}
