package com.cafesmart.app.data.auth

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlin.coroutines.cancellation.CancellationException

// Obtiene el idToken de Google con Credential Manager. Va detrás de una interfaz pequeña para probar
// AuthRepository y AuthViewModel con un falso, sin Google real.

sealed interface ResultadoTokenGoogle {
    data class Token(val idToken: String) : ResultadoTokenGoogle

    /** La persona cerró el selector de cuentas: no es un error. */
    data object Cancelado : ResultadoTokenGoogle

    data class Falla(val error: AuthError) : ResultadoTokenGoogle
}

interface ProveedorTokenGoogle {
    suspend fun obtenerIdToken(): ResultadoTokenGoogle
}

/** Versión real. Necesita la Activity para abrir el selector de cuentas; no se guarda en el ViewModel. */
class ProveedorTokenGoogleCredentialManager(
    private val actividad: Activity,
    private val webClientId: String
) : ProveedorTokenGoogle {

    override suspend fun obtenerIdToken(): ResultadoTokenGoogle =
        try {
            val peticion = GetCredentialRequest.Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
                .build()
            val respuesta = CredentialManager.create(actividad).getCredential(actividad, peticion)
            val credencial = respuesta.credential
            if (credencial is CustomCredential && credencial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                ResultadoTokenGoogle.Token(GoogleIdTokenCredential.createFrom(credencial.data).idToken)
            } else {
                ResultadoTokenGoogle.Falla(AuthError.GOOGLE_ERROR)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialException) {
            resultadoDesdeErrorDeGoogle(e)
        } catch (e: GoogleIdTokenParsingException) {
            ResultadoTokenGoogle.Falla(AuthError.GOOGLE_ERROR)
        } catch (e: Exception) {
            ResultadoTokenGoogle.Falla(AuthError.GOOGLE_ERROR)
        }
}

/** Cancelar es silencioso; todo lo demás (incluso "no hay cuentas de Google en el celular") es GOOGLE_ERROR. */
internal fun resultadoDesdeErrorDeGoogle(error: GetCredentialException): ResultadoTokenGoogle =
    if (error is GetCredentialCancellationException) ResultadoTokenGoogle.Cancelado
    else ResultadoTokenGoogle.Falla(AuthError.GOOGLE_ERROR)
