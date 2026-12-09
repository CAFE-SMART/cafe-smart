package com.cafesmart.app.ui.auth

import com.cafesmart.app.viewmodel.auth.AuthEvent
import com.cafesmart.app.viewmodel.auth.AuthPage
import com.cafesmart.app.viewmodel.auth.AuthViewModel
import com.cafesmart.app.viewmodel.auth.BusinessType
import com.cafesmart.app.viewmodel.auth.LoginCredentials
import com.cafesmart.app.viewmodel.auth.RegistrationData
import com.cafesmart.app.data.auth.AuthError
import com.cafesmart.app.data.auth.AuthRepository
import com.cafesmart.app.data.auth.AuthResult
import com.cafesmart.app.data.auth.ProveedorTokenGoogle
import com.cafesmart.app.data.auth.ResultadoTokenGoogle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Repositorio falso: responde lo que le digamos, sin Firebase. */
private class RepositorioFalso(var resultado: AuthResult = AuthResult.Success) : AuthRepository {
    var llamadasSignIn = 0
    var llamadasRegister = 0
    var cerrada = false
    var ultimoNombre: String? = null
    var llamadasGoogle = 0
    var ultimoTokenGoogle: String? = null

    override suspend fun signIn(email: String, password: String): AuthResult {
        llamadasSignIn++
        return resultado
    }

    override suspend fun register(email: String, password: String, displayName: String): AuthResult {
        llamadasRegister++
        ultimoNombre = displayName
        return resultado
    }

    override suspend fun signInWithGoogle(idToken: String): AuthResult {
        llamadasGoogle++
        ultimoTokenGoogle = idToken
        return resultado
    }

    override suspend fun sendPasswordReset(email: String): AuthResult = resultado

    override fun signOut() {
        cerrada = true
    }
}

/** Proveedor de Google falso: responde lo que le digamos y cuenta las veces que se le pide el token. */
private class ProveedorGoogleFalso(var resultado: ResultadoTokenGoogle) : ProveedorTokenGoogle {
    var llamadas = 0
    override suspend fun obtenerIdToken(): ResultadoTokenGoogle {
        llamadas++
        return resultado
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelFirebaseTest {

    private val credenciales = LoginCredentials("ana@cafe.com", "Secreto123", rememberMe = true)
    private val registro = RegistrationData(
        businessName = "Café del Cauca", businessType = BusinessType.COMPRAVENTA,
        firstName = "Ana", lastName = "Pérez", phone = "3001234567",
        email = "ana@cafe.com", password = "Secreto123"
    )

    @Before
    fun antes() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun despues() {
        Dispatchers.resetMain()
    }

    @Test
    fun loginExitosoEmiteLoggedInYQuitaElCargando() = runTest {
        val repo = RepositorioFalso()
        val vm = AuthViewModel(repo)
        vm.login(credenciales)
        assertEquals(AuthEvent.LoggedIn, vm.events.first())
        assertFalse(vm.state.value.isSubmitting)
        assertEquals(1, repo.llamadasSignIn)
    }

    @Test
    fun loginFallidoEmiteElMensajeClaro() = runTest {
        val repo = RepositorioFalso(AuthResult.Failure(AuthError.CREDENCIALES_INCORRECTAS))
        val vm = AuthViewModel(repo)
        vm.login(credenciales)
        val evento = vm.events.first()
        assertEquals(AuthEvent.LoginFailed(AuthError.CREDENCIALES_INCORRECTAS), evento)
        assertEquals(AuthError.CREDENCIALES_INCORRECTAS.mensaje, (evento as AuthEvent.LoginFailed).message)
        assertFalse(vm.state.value.isSubmitting)
    }

    @Test
    fun registroExitosoEmiteRegisteredConLosDatosYElNombreCompleto() = runTest {
        val repo = RepositorioFalso()
        val vm = AuthViewModel(repo)
        vm.register(registro)
        assertEquals(AuthEvent.Registered(registro), vm.events.first())
        assertEquals("Ana Pérez", repo.ultimoNombre)
    }

    @Test
    fun registroConCorreoYaUsadoEmiteError() = runTest {
        val repo = RepositorioFalso(AuthResult.Failure(AuthError.CORREO_YA_REGISTRADO))
        val vm = AuthViewModel(repo)
        vm.register(registro)
        val evento = vm.events.first()
        assertTrue(evento is AuthEvent.RegistrationFailed)
        assertEquals(AuthError.CORREO_YA_REGISTRADO.mensaje, (evento as AuthEvent.RegistrationFailed).message)
    }

    @Test
    fun noEnviaDosVecesMientrasEstaCargando() {
        val repo = RepositorioFalso()
        val vm = AuthViewModel(repo)
        vm.update { it.copy(isSubmitting = true) }
        vm.login(credenciales)
        vm.register(registro)
        assertEquals(0, repo.llamadasSignIn)
        assertEquals(0, repo.llamadasRegister)
    }

    @Test
    fun goToLoginWithVuelveAlLoginConElCorreoYSinContrasena() {
        val vm = AuthViewModel(RepositorioFalso())
        vm.goToRegister()
        vm.goToLoginWith("ana@cafe.com")
        assertEquals(AuthPage.LOGIN, vm.uiState.page)
        assertEquals("ana@cafe.com", vm.uiState.loginEmail)
        assertEquals("", vm.uiState.loginPassword)
    }

    @Test
    fun signOutCierraSesionYLimpiaElFormulario() {
        val repo = RepositorioFalso()
        val vm = AuthViewModel(repo)
        vm.update { it.copy(loginEmail = "ana@cafe.com", loginPassword = "Secreto123") }
        vm.signOut()
        assertTrue(repo.cerrada)
        assertEquals("", vm.uiState.loginEmail)
        assertEquals("", vm.uiState.loginPassword)
    }

    // ---------------- Continuar con Google ----------------

    @Test
    fun googleConTokenEntraYEmiteLoggedIn() = runTest {
        val repo = RepositorioFalso()
        val vm = AuthViewModel(repo)
        vm.loginConGoogle(ProveedorGoogleFalso(ResultadoTokenGoogle.Token("token-de-prueba")))
        assertEquals(AuthEvent.LoggedIn, vm.events.first())
        assertEquals("token-de-prueba", repo.ultimoTokenGoogle)
        assertEquals(1, repo.llamadasGoogle)
        assertFalse(vm.state.value.isSubmitting)
    }

    @Test
    fun googleSiFirebaseRechazaEmiteLoginFailedConSuError() = runTest {
        val repo = RepositorioFalso(AuthResult.Failure(AuthError.CUENTA_EXISTE_CON_OTRO_METODO))
        val vm = AuthViewModel(repo)
        vm.loginConGoogle(ProveedorGoogleFalso(ResultadoTokenGoogle.Token("t")))
        assertEquals(AuthEvent.LoginFailed(AuthError.CUENTA_EXISTE_CON_OTRO_METODO), vm.events.first())
        assertFalse(vm.state.value.isSubmitting)
    }

    @Test
    fun googleSinConexionEnFirebaseDiceSinConexion() = runTest {
        val repo = RepositorioFalso(AuthResult.Failure(AuthError.SIN_CONEXION))
        val vm = AuthViewModel(repo)
        vm.loginConGoogle(ProveedorGoogleFalso(ResultadoTokenGoogle.Token("t")))
        assertEquals(AuthEvent.LoginFailed(AuthError.SIN_CONEXION), vm.events.first())
    }

    @Test
    fun googleFallaDeGoogleEmiteGoogleErrorSinLlamarAFirebase() = runTest {
        val repo = RepositorioFalso()
        val vm = AuthViewModel(repo)
        vm.loginConGoogle(ProveedorGoogleFalso(ResultadoTokenGoogle.Falla(AuthError.GOOGLE_ERROR)))
        assertEquals(AuthEvent.LoginFailed(AuthError.GOOGLE_ERROR), vm.events.first())
        assertEquals(0, repo.llamadasGoogle)
        assertFalse(vm.state.value.isSubmitting)
    }

    @Test
    fun googleCanceladoNoEmiteNadaNiLlamaAFirebaseYQuitaElCargando() = runTest {
        val repo = RepositorioFalso()
        val vm = AuthViewModel(repo)
        vm.loginConGoogle(ProveedorGoogleFalso(ResultadoTokenGoogle.Cancelado))
        assertEquals(0, repo.llamadasGoogle)
        assertFalse(vm.state.value.isSubmitting)
        // Sin eventos: un intento posterior con éxito es el primer (y único) evento que llega.
        vm.loginConGoogle(ProveedorGoogleFalso(ResultadoTokenGoogle.Token("t")))
        assertEquals(AuthEvent.LoggedIn, vm.events.first())
    }

    @Test
    fun googleConUnEnvioEnCursoNoPideOtroToken() = runTest {
        // Este dispatcher no ejecuta solo: el primer intento queda en curso y el segundo se ignora.
        Dispatchers.setMain(kotlinx.coroutines.test.StandardTestDispatcher(testScheduler))
        val proveedor = ProveedorGoogleFalso(ResultadoTokenGoogle.Token("t"))
        val vm = AuthViewModel(RepositorioFalso())
        vm.loginConGoogle(proveedor)
        vm.loginConGoogle(proveedor)
        testScheduler.advanceUntilIdle()
        assertEquals(1, proveedor.llamadas)
    }
}
