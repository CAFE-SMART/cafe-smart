package com.cafesmart.app.ui.auth

import com.cafesmart.app.data.auth.AuthError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthErrorDialogDataTest {

    @Test
    fun sinConexionUsaElIconoDeRedYPermiteReintentarEnLoginYRegistro() {
        AuthOrigin.entries.forEach { origen ->
            val d = authErrorDialogData(AuthError.SIN_CONEXION, origen)
            assertEquals("Sin conexión", d.title)
            assertTrue(d.sinConexion)
            assertEquals("Reintentar", d.primaryText)
            assertEquals(AuthErrorAction.REINTENTAR, d.primaryAction)
            assertEquals("Regresar", d.secondaryText)
            assertEquals(AuthErrorAction.CERRAR, d.secondaryAction)
            assertEquals(origen, d.origin)
        }
    }

    @Test
    fun correoYaRegistradoOfreceIniciarSesionOCambiarElCorreo() {
        val d = authErrorDialogData(AuthError.CORREO_YA_REGISTRADO, AuthOrigin.REGISTRO)
        assertEquals("No pudimos crear tu cuenta", d.title)
        assertFalse(d.sinConexion)
        assertEquals("Iniciar sesión", d.primaryText)
        assertEquals(AuthErrorAction.IR_A_LOGIN, d.primaryAction)
        assertEquals("Cambiar correo", d.secondaryText)
        assertEquals(AuthErrorAction.CERRAR, d.secondaryAction)
    }

    @Test
    fun credencialesIncorrectasTienenTituloPropioYNoDicenCualDatoFallo() {
        val d = authErrorDialogData(AuthError.CREDENCIALES_INCORRECTAS, AuthOrigin.LOGIN)
        assertEquals("No pudimos iniciar sesión", d.title)
        assertEquals("El correo electrónico o la contraseña no son correctos.", d.message)
        assertEquals(AuthErrorAction.CERRAR, d.primaryAction)
        assertEquals("Crear cuenta", d.secondaryText)
        assertEquals(AuthErrorAction.IR_A_REGISTRO, d.secondaryAction)
    }

    @Test
    fun errorDesconocidoSePuedeReintentar() {
        val d = authErrorDialogData(AuthError.DESCONOCIDO, AuthOrigin.LOGIN)
        assertEquals(AuthErrorAction.REINTENTAR, d.primaryAction)
        assertEquals("Regresar", d.secondaryText)
    }

    @Test
    fun demasiadosIntentosTieneUnSoloBotonQueSoloCierra() {
        val d = authErrorDialogData(AuthError.DEMASIADOS_INTENTOS, AuthOrigin.LOGIN)
        assertEquals("Regresar", d.primaryText)
        assertEquals(AuthErrorAction.CERRAR, d.primaryAction)
        assertNull(d.secondaryText)
    }

    @Test
    fun contrasenaDebilEnRegistroVuelveAlFormulario() {
        val d = authErrorDialogData(AuthError.CONTRASENA_DEBIL, AuthOrigin.REGISTRO)
        assertEquals("Volver al formulario", d.primaryText)
        assertNull(d.secondaryText)
    }

    @Test
    fun errorDeGoogleEnLoginTieneUnSoloBotonRegresar() {
        listOf(AuthError.GOOGLE_ERROR, AuthError.CUENTA_EXISTE_CON_OTRO_METODO).forEach { error ->
            val d = authErrorDialogData(error, AuthOrigin.LOGIN)
            assertEquals("No pudimos iniciar sesión", d.title)
            assertEquals("Regresar", d.primaryText)
            assertNull(d.secondaryText)
        }
    }

    @Test
    fun todaCombinacionTieneTituloMensajeYBotonPrincipal() {
        AuthError.entries.forEach { error ->
            AuthOrigin.entries.forEach { origen ->
                val d = authErrorDialogData(error, origen)
                assertTrue("$error/$origen sin título", d.title.isNotBlank())
                // Única excepción: el fallo inesperado al iniciar sesión usa el texto acordado para el login.
                val esperado = if (error == AuthError.DESCONOCIDO && origen == AuthOrigin.LOGIN) MENSAJE_LOGIN_FALLIDO else error.mensaje
                assertEquals("$error/$origen", esperado, d.message)
                assertTrue("$error/$origen sin botón", d.primaryText.isNotBlank())
                // Si hay segundo botón, debe tener texto.
                assertTrue(d.secondaryText?.isNotBlank() != false)
            }
        }
    }
}
