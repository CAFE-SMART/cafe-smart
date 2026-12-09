package com.cafesmart.app.data.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import com.google.android.gms.tasks.Task

sealed interface AuthResult {
    data object Success : AuthResult
    data class Failure(val error: AuthError) : AuthResult
}

/** Lo que el ViewModel necesita de la autenticación. Con una interfaz se puede probar sin Firebase. */
interface AuthRepository {
    suspend fun signIn(email: String, password: String): AuthResult
    suspend fun register(email: String, password: String, displayName: String): AuthResult
    /** Entra a Firebase con el idToken que entregó Google. Si la cuenta no existe, Firebase la crea. */
    suspend fun signInWithGoogle(idToken: String): AuthResult
    /** Pide a Firebase que envíe al correo el enlace para crear una contraseña nueva. */
    suspend fun sendPasswordReset(email: String): AuthResult
    fun signOut()
}

/** Implementación real con Firebase Authentication (correo y contraseña). */
class FirebaseAuthRepository : AuthRepository {

    // lazy: no toca Firebase hasta usarlo (así los tests que crean el ViewModel no fallan).
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    override suspend fun signIn(email: String, password: String): AuthResult =
        intentar { auth.signInWithEmailAndPassword(email, password).await() }

    override suspend fun register(email: String, password: String, displayName: String): AuthResult =
        intentar {
            val usuario = auth.createUserWithEmailAndPassword(email, password).await().user
            // El nombre es un detalle: si falla, la cuenta ya existe y el registro cuenta como exitoso.
            try {
                val perfil = UserProfileChangeRequest.Builder().setDisplayName(displayName).build()
                usuario?.updateProfile(perfil)?.await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }

    override suspend fun signInWithGoogle(idToken: String): AuthResult =
        // El token no se escribe en logs ni en errores: intentar() solo conserva el código del error.
        intentar { auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await() }

    override suspend fun sendPasswordReset(email: String): AuthResult =
        intentar(::authErrorRecuperacionDesdeCodigo) {
            // El correo de Firebase sale en español (por defecto sale en inglés).
            auth.setLanguageCode("es")
            auth.sendPasswordResetEmail(email).await()
        }

    override fun signOut() = auth.signOut()

    private suspend fun intentar(
        traducir: (String?) -> AuthError = ::authErrorDesdeCodigo,
        bloque: suspend () -> Unit
    ): AuthResult =
        try {
            bloque()
            AuthResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthResult.Failure(authErrorDeFallo(e, traducir))
        }
}

/**
 * Error para el usuario de un fallo de Firebase: el código de FirebaseAuthException, sin conexión, o el que se deduce
 * del mensaje. Quien llama debe dejar pasar antes la CancellationException.
 */
internal fun authErrorDeFallo(e: Exception, traducir: (String?) -> AuthError = ::authErrorDesdeCodigo): AuthError =
    when (e) {
        is FirebaseAuthException -> traducir(e.errorCode)
        is FirebaseNetworkException -> {
            registrarFallo(e)
            AuthError.SIN_CONEXION
        }
        else -> {
            registrarFallo(e)
            authErrorDeExcepcion(e)
        }
    }

/** Error para el usuario de una excepción que no es FirebaseAuthException ni FirebaseNetworkException. */
internal fun authErrorDeExcepcion(e: Exception): AuthError =
    authErrorDesdeFallo(e.message, generateSequence(e.cause) { it.cause }.any { it is java.io.IOException })

/**
 * Deja en Logcat (etiqueta CafeSmartAuth) la clase y el mensaje del fallo para diagnosticar en QA. Nunca el correo,
 * la contraseña ni tokens: los mensajes de Firebase no los incluyen.
 */
internal fun registrarFallo(e: Exception) {
    runCatching { android.util.Log.w("CafeSmartAuth", "Fallo de autenticación: ${e.javaClass.name}: ${e.message}") }
}

// Convierte un Task de Google en una función suspend, sin necesitar otra librería.
internal suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
