package com.cafesmart.app.data.auth

// Errores de autenticación con el mensaje que ve el usuario.
// Se separan de Firebase para poder probarlos con JUnit sin el SDK.
enum class AuthError(val mensaje: String) {
    CORREO_INVALIDO("El correo no es válido. Revísalo e inténtalo de nuevo."),
    CREDENCIALES_INCORRECTAS("El correo electrónico o la contraseña no son correctos."),
    CORREO_YA_REGISTRADO("Ya existe una cuenta con este correo. Inicia sesión o usa otro correo."),
    CONTRASENA_DEBIL("La contraseña es muy débil. Usa mínimo 8 caracteres con mayúscula, minúscula y número."),
    CUENTA_DESHABILITADA("Esta cuenta está deshabilitada. Comunícate con soporte."),
    DEMASIADOS_INTENTOS("Hiciste demasiados intentos. Espera unos minutos e inténtalo de nuevo."),
    SIN_CONEXION("No pudimos conectarnos. Comprueba tu conexión e inténtalo nuevamente."),
    // El teléfono tiene red, pero no logra comunicarse con el servicio de autenticación (servidor caído, o en QA el
    // Auth Emulator apagado o sin el reenvío de adb). Antes salía como "Algo salió mal".
    SERVICIO_NO_DISPONIBLE("El servicio de autenticación no está disponible en este momento."),
    CORREO_NO_REGISTRADO("No encontramos una cuenta con ese correo. Revísalo o crea una cuenta nueva."),
    GOOGLE_NO_DISPONIBLE("Confirmar con Google estará disponible pronto. Por ahora usa una cuenta de correo."),
    GOOGLE_ERROR("No pudimos conectar con tu cuenta de Google. Inténtalo de nuevo."),
    CUENTA_EXISTE_CON_OTRO_METODO("Ya existe una cuenta con este correo. Inicia sesión con tu contraseña."),
    METODO_NO_HABILITADO("El ingreso con correo y contraseña no está habilitado en Firebase. Avisa al equipo."),
    DESCONOCIDO("Algo salió mal. Inténtalo de nuevo.")
}

/** Traduce el errorCode de FirebaseAuthException (por ejemplo "ERROR_WRONG_PASSWORD") a un AuthError. */
fun authErrorDesdeCodigo(codigo: String?): AuthError = when (codigo) {
    "ERROR_INVALID_EMAIL", "ERROR_MISSING_EMAIL" -> AuthError.CORREO_INVALIDO
    // Por seguridad, correo inexistente y contraseña errada muestran el mismo mensaje.
    "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_CREDENTIAL" -> AuthError.CREDENCIALES_INCORRECTAS
    "ERROR_EMAIL_ALREADY_IN_USE" -> AuthError.CORREO_YA_REGISTRADO
    "ERROR_WEAK_PASSWORD" -> AuthError.CONTRASENA_DEBIL
    "ERROR_USER_DISABLED" -> AuthError.CUENTA_DESHABILITADA
    "ERROR_TOO_MANY_REQUESTS" -> AuthError.DEMASIADOS_INTENTOS
    "ERROR_NETWORK_REQUEST_FAILED" -> AuthError.SIN_CONEXION
    "ERROR_OPERATION_NOT_ALLOWED" -> AuthError.METODO_NO_HABILITADO
    "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> AuthError.CUENTA_EXISTE_CON_OTRO_METODO
    else -> AuthError.DESCONOCIDO
}

/**
 * Clasifica un fallo que NO es FirebaseAuthException ni FirebaseNetworkException, con su mensaje y si su causa es de
 * red (IOException). Firebase entrega "An internal error has occurred. [ Failed to connect to /127.0.0.1:9099 ]" como
 * FirebaseException genérica cuando no alcanza el servicio: eso es "servicio no disponible", no un error desconocido.
 * Sin dependencias de Firebase, para probarlo con JUnit.
 */
fun authErrorDesdeFallo(mensaje: String?, causaDeRed: Boolean): AuthError {
    val texto = mensaje.orEmpty().lowercase()
    val sinServicio = causaDeRed || listOf(
        "failed to connect", "connection refused", "econnrefused", "unable to resolve host", "timeout", "timed out",
        "unreachable", "connection reset", "end of stream", "connection closed",
    ).any { it in texto }
    return if (sinServicio) AuthError.SERVICIO_NO_DISPONIBLE else AuthError.DESCONOCIDO
}

/**
 * Igual que [authErrorDesdeCodigo], pero para pedir el enlace de recuperación: aquí un correo
 * inexistente sí se dice claro (no se está adivinando una contraseña). Si Firebase tiene activada
 * la protección contra enumeración de correos, no devuelve este código y se verá la confirmación.
 */
fun authErrorRecuperacionDesdeCodigo(codigo: String?): AuthError = when (codigo) {
    "ERROR_USER_NOT_FOUND" -> AuthError.CORREO_NO_REGISTRADO
    else -> authErrorDesdeCodigo(codigo)
}
