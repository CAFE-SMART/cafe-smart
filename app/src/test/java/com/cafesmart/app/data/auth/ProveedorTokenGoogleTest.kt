package com.cafesmart.app.data.auth

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import org.junit.Assert.assertEquals
import org.junit.Test

class ProveedorTokenGoogleTest {

    @Test
    fun cerrarElSelectorEsCanceladoYNoUnError() {
        assertEquals(ResultadoTokenGoogle.Cancelado, resultadoDesdeErrorDeGoogle(GetCredentialCancellationException()))
    }

    @Test
    fun sinCuentasDeGoogleEnElCelularEsGoogleError() {
        assertEquals(
            ResultadoTokenGoogle.Falla(AuthError.GOOGLE_ERROR),
            resultadoDesdeErrorDeGoogle(NoCredentialException())
        )
    }

    @Test
    fun cualquierOtroFalloDeGoogleEsGoogleError() {
        assertEquals(
            ResultadoTokenGoogle.Falla(AuthError.GOOGLE_ERROR),
            resultadoDesdeErrorDeGoogle(GetCredentialUnknownException())
        )
    }
}
