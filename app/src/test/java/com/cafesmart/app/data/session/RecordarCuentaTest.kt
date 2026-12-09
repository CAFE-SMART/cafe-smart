package com.cafesmart.app.data.session

import com.cafesmart.app.data.auth.AuthRepository
import com.cafesmart.app.data.auth.AuthResult
import com.cafesmart.app.viewmodel.auth.AuthViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** «Recordar mi cuenta»: qué se guarda al entrar y qué muestra el login después. */
class RecordarCuentaTest {

    private class PreferenciaEnMemoria : PreferenciaSesion {
        var recordar = true
        var correo = ""
        override fun recordar() = recordar
        override fun guardarRecordar(valor: Boolean) { recordar = valor }
        override fun correoRecordado() = correo
        override fun guardarCorreo(correo: String?) { this.correo = correo.orEmpty() }
    }

    private class AuthQuieta : AuthRepository {
        override suspend fun signIn(email: String, password: String) = AuthResult.Success
        override suspend fun register(email: String, password: String, displayName: String) = AuthResult.Success
        override suspend fun signInWithGoogle(idToken: String) = AuthResult.Success
        override suspend fun sendPasswordReset(email: String) = AuthResult.Success
        override fun signOut() = Unit
    }

    @Test fun marcadaGuardaElCorreoYLaCasilla() {
        val p = PreferenciaEnMemoria()
        recordarTrasIngresar(p, recordar = true, correo = "  ana@example.invalid ")
        assertTrue(p.recordar)
        assertEquals("ana@example.invalid", p.correo)
    }

    @Test fun desmarcadaBorraElCorreoRecordado() {
        val p = PreferenciaEnMemoria().apply { correo = "ana@example.invalid" }
        recordarTrasIngresar(p, recordar = false, correo = "ana@example.invalid")
        assertFalse(p.recordar)
        assertEquals("", p.correo)
    }

    @Test fun otraCuentaReemplazaElCorreo() {
        val p = PreferenciaEnMemoria().apply { correo = "ana@example.invalid" }
        recordarTrasIngresar(p, recordar = true, correo = "luis@example.invalid")
        assertEquals("luis@example.invalid", p.correo)
    }

    @Test fun googleSinCorreoNoBorraElRecordado() {
        val p = PreferenciaEnMemoria().apply { correo = "ana@example.invalid" }
        recordarTrasIngresar(p, recordar = true, correo = "")
        assertEquals("ana@example.invalid", p.correo)
    }

    @Test fun alCerrarSesionElLoginTraeElCorreoYLaCasillaSinContrasena() {
        val vm = AuthViewModel(AuthQuieta())
        vm.update { it.copy(loginEmail = "ana@example.invalid", loginPassword = "Secreta1") }
        vm.signOut()
        vm.aplicarCuentaRecordada("ana@example.invalid", recordar = true)
        assertEquals("ana@example.invalid", vm.uiState.loginEmail)
        assertEquals("", vm.uiState.loginPassword)
        assertTrue(vm.uiState.rememberMe)
    }

    @Test fun desmarcadaElLoginQuedaVacioYDesmarcado() {
        val vm = AuthViewModel(AuthQuieta())
        vm.aplicarCuentaRecordada("", recordar = false)
        assertEquals("", vm.uiState.loginEmail)
        assertFalse(vm.uiState.rememberMe)
    }

    @Test fun alAbrirNoPisaLoQueYaSeEscribio() {
        val vm = AuthViewModel(AuthQuieta())
        vm.update { it.copy(loginEmail = "otra@example.invalid") }
        vm.aplicarCuentaRecordada("ana@example.invalid", recordar = true, soloLaPrimeraVez = true)
        assertEquals("otra@example.invalid", vm.uiState.loginEmail)
    }

    @Test fun alAbrirSeAplicaUnaSolaVez() {
        val vm = AuthViewModel(AuthQuieta())
        vm.aplicarCuentaRecordada("ana@example.invalid", recordar = true, soloLaPrimeraVez = true)
        vm.update { it.copy(loginEmail = "") }
        vm.aplicarCuentaRecordada("ana@example.invalid", recordar = true, soloLaPrimeraVez = true)
        assertEquals("", vm.uiState.loginEmail)
    }

    @Test fun laSesionSinRecordarSeCierraPeroLaCasillaSigueDesmarcada() {
        val p = PreferenciaEnMemoria().apply { recordar = false }
        var cerrada = false
        val destino = resolverInicio({ true }, p, { cerrada = true }, { throw it })
        assertEquals(DestinoInicial.LOGIN, destino)
        assertTrue(cerrada)
        assertFalse(p.recordar())
    }
}
