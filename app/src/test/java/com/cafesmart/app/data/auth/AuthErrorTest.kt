package com.cafesmart.app.data.auth

import org.junit.Assert.assertEquals
import org.junit.Test

class AuthErrorTest {

    @Test
    fun contrasenaErradaYUsuarioInexistenteMuestranElMismoMensaje() {
        assertEquals(AuthError.CREDENCIALES_INCORRECTAS, authErrorDesdeCodigo("ERROR_WRONG_PASSWORD"))
        assertEquals(AuthError.CREDENCIALES_INCORRECTAS, authErrorDesdeCodigo("ERROR_USER_NOT_FOUND"))
        assertEquals(AuthError.CREDENCIALES_INCORRECTAS, authErrorDesdeCodigo("ERROR_INVALID_CREDENTIAL"))
    }

    @Test
    fun correoYaRegistrado() {
        assertEquals(AuthError.CORREO_YA_REGISTRADO, authErrorDesdeCodigo("ERROR_EMAIL_ALREADY_IN_USE"))
    }

    @Test
    fun contrasenaDebil() {
        assertEquals(AuthError.CONTRASENA_DEBIL, authErrorDesdeCodigo("ERROR_WEAK_PASSWORD"))
    }

    @Test
    fun sinConexionYDemasiadosIntentos() {
        assertEquals(AuthError.SIN_CONEXION, authErrorDesdeCodigo("ERROR_NETWORK_REQUEST_FAILED"))
        assertEquals(AuthError.DEMASIADOS_INTENTOS, authErrorDesdeCodigo("ERROR_TOO_MANY_REQUESTS"))
    }

    @Test
    fun cuentaExistenteConOtroMetodoTieneMensajePropio() {
        val error = authErrorDesdeCodigo("ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL")
        assertEquals(AuthError.CUENTA_EXISTE_CON_OTRO_METODO, error)
        assertEquals("Ya existe una cuenta con este correo. Inicia sesión con tu contraseña.", error.mensaje)
    }

    @Test
    fun codigoDesconocidoONuloDaMensajeGenerico() {
        assertEquals(AuthError.DESCONOCIDO, authErrorDesdeCodigo("ERROR_RARO"))
        assertEquals(AuthError.DESCONOCIDO, authErrorDesdeCodigo(null))
    }

    @Test
    fun todosLosErroresTienenMensajeEnEspanolNoVacio() {
        AuthError.entries.forEach { assert(it.mensaje.isNotBlank()) }
    }

    @Test
    fun alRecuperarContrasenaUnCorreoInexistenteSeDiceClaro() {
        assertEquals(AuthError.CORREO_NO_REGISTRADO, authErrorRecuperacionDesdeCodigo("ERROR_USER_NOT_FOUND"))
        assertEquals(AuthError.CORREO_INVALIDO, authErrorRecuperacionDesdeCodigo("ERROR_INVALID_EMAIL"))
        assertEquals(AuthError.SIN_CONEXION, authErrorRecuperacionDesdeCodigo("ERROR_NETWORK_REQUEST_FAILED"))
        assertEquals(AuthError.DESCONOCIDO, authErrorRecuperacionDesdeCodigo(null))
    }

    @Test
    fun alIniciarSesionUnCorreoInexistenteSigueSinDelatarse() {
        assertEquals(AuthError.CREDENCIALES_INCORRECTAS, authErrorDesdeCodigo("ERROR_USER_NOT_FOUND"))
    }

    // Causa real del "Algo salió mal" recurrente en QA (capturada en el Xiaomi): sin adb reverse o con el Auth
    // Emulator apagado, Firebase lanza esta FirebaseException genérica. Ahora es "servicio no disponible" y se puede
    // reintentar (AUTH-03, AUTH-04, AUTH-11).
    @Test
    fun noAlcanzarElServicioEsServicioNoDisponibleYNoUnErrorDesconocido() {
        val real = "An internal error has occurred. [ Failed to connect to /127.0.0.1:9099 ]"
        assertEquals(AuthError.SERVICIO_NO_DISPONIBLE, authErrorDesdeFallo(real, causaDeRed = false))
        assertEquals(AuthError.SERVICIO_NO_DISPONIBLE, authErrorDesdeFallo("Unable to resolve host \"identitytoolkit.googleapis.com\"", false))
        assertEquals(AuthError.SERVICIO_NO_DISPONIBLE, authErrorDesdeFallo(null, causaDeRed = true))
        // Emulador detenido con adb reverse activo: el reenvío acepta la conexión y la cierra (capturado en el Xiaomi).
        assertEquals(AuthError.SERVICIO_NO_DISPONIBLE, authErrorDesdeFallo(
            "An internal error has occurred. [ unexpected end of stream on com.android.okhttp.Address@c9dff718 ]", false))
        // Lo que de verdad no se reconoce sigue siendo un error inesperado (AUTH-14).
        assertEquals(AuthError.DESCONOCIDO, authErrorDesdeFallo("An internal error has occurred. [ algo raro ]", false))
        assertEquals(AuthError.DESCONOCIDO, authErrorDesdeFallo(null, false))
    }

    @Test
    fun elDialogoDeServicioNoDisponiblePermiteReintentarElInicioDeSesion() {
        val d = com.cafesmart.app.ui.auth.authErrorDialogData(AuthError.SERVICIO_NO_DISPONIBLE, com.cafesmart.app.ui.auth.AuthOrigin.LOGIN)
        assertEquals("No pudimos iniciar sesión", d.title)
        assertEquals(AuthError.SERVICIO_NO_DISPONIBLE.mensaje, d.message)
        assertEquals(com.cafesmart.app.ui.auth.AuthErrorAction.REINTENTAR, d.primaryAction)
        // El mensaje no muestra detalles técnicos ni la excepción.
        assertEquals(false, d.message.contains("127.0.0.1") || d.message.contains("Exception"))
    }

    // Textos acordados para el inicio de sesión (AUTH-02, AUTH-05, AUTH-14).
    @Test
    fun losMensajesDeInicioDeSesionSonLosAcordados() {
        val login = com.cafesmart.app.ui.auth.AuthOrigin.LOGIN
        fun msg(e: AuthError) = com.cafesmart.app.ui.auth.authErrorDialogData(e, login).message
        assertEquals("El correo electrónico o la contraseña no son correctos.", msg(AuthError.CREDENCIALES_INCORRECTAS))
        assertEquals("No pudimos conectarnos. Comprueba tu conexión e inténtalo nuevamente.", msg(AuthError.SIN_CONEXION))
        assertEquals("El servicio de autenticación no está disponible en este momento.", msg(AuthError.SERVICIO_NO_DISPONIBLE))
        assertEquals("No pudimos iniciar sesión. Inténtalo nuevamente.", msg(AuthError.DESCONOCIDO))
        // En el registro el fallo inesperado no dice "iniciar sesión".
        assertEquals(AuthError.DESCONOCIDO.mensaje,
            com.cafesmart.app.ui.auth.authErrorDialogData(AuthError.DESCONOCIDO, com.cafesmart.app.ui.auth.AuthOrigin.REGISTRO).message)
    }
}
