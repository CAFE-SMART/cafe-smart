package com.cafesmart.app.viewmodel.auth

import com.cafesmart.app.data.auth.AuthRepository
import com.cafesmart.app.data.auth.AuthResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import com.cafesmart.app.drying.MainDispatcherRule

// Navegación entre Login, Registro paso 1 y Registro paso 2 del AuthViewModel, y la validación del paso 1.
// No llama a Firebase: el repositorio falso no se usa en estos flujos.
class AuthNavegacionTest {

    private class RepositorioQuieto : AuthRepository {
        override suspend fun signIn(email: String, password: String): AuthResult = error("no se usa")
        override suspend fun register(email: String, password: String, displayName: String): AuthResult = error("no se usa")
        override suspend fun signInWithGoogle(idToken: String): AuthResult = error("no se usa")
        override suspend fun sendPasswordReset(email: String): AuthResult = error("no se usa")
        override fun signOut() = Unit
    }

    @get:Rule val main = MainDispatcherRule()

    private val vm = AuthViewModel(RepositorioQuieto())

    @Test fun enLoginVolverNoCambiaNada() {
        vm.update { it.copy(loginEmail = "demo@cafesmart.test") }
        val antes = vm.uiState
        vm.back()
        assertEquals(antes, vm.uiState)
        assertEquals(AuthPage.LOGIN, vm.uiState.page)
    }

    @Test fun elPaso1SinNombreNiTipoMuestraAmbosErroresYNoAvanza() {
        vm.goToRegister()
        vm.nextStep()
        assertEquals(AuthPage.REGISTER_STEP_1, vm.uiState.page)
        assertEquals("Escribe el nombre del negocio.", vm.uiState.errors["businessName"])
        assertEquals("Selecciona el tipo de negocio.", vm.uiState.errors["businessType"])
    }

    @Test fun unNombreDeMasDe30CaracteresNoAvanza() {
        vm.goToRegister()
        vm.update { it.copy(businessName = "N".repeat(31), businessType = BusinessType.COOPERATIVA) }
        vm.nextStep()
        assertEquals(AuthPage.REGISTER_STEP_1, vm.uiState.page)
        assertEquals("Máximo 30 caracteres.", vm.uiState.errors["businessName"])
        assertNull(vm.uiState.errors["businessType"])
    }

    @Test fun conElPaso1ValidoAvanzaYVolverRegresaPasoAPaso() {
        vm.goToRegister()
        vm.update { it.copy(businessName = "Negocio Demo", businessType = BusinessType.COMPRAVENTA) }
        vm.nextStep()
        assertEquals(AuthPage.REGISTER_STEP_2, vm.uiState.page)
        assertTrue(vm.uiState.errors.isEmpty())

        vm.back()
        assertEquals(AuthPage.REGISTER_STEP_1, vm.uiState.page)
        // Lo escrito se conserva al volver.
        assertEquals("Negocio Demo", vm.uiState.businessName)

        vm.back()
        assertEquals(AuthPage.LOGIN, vm.uiState.page)
        assertNull(vm.uiState.requestError)
        assertEquals(BusinessType.COMPRAVENTA, vm.uiState.businessType)
    }

    @Test fun irALoginLimpiaLosErroresDelRegistro() {
        vm.goToRegister()
        vm.nextStep()
        assertTrue(vm.uiState.errors.isNotEmpty())
        vm.goToLogin()
        assertEquals(AuthPage.LOGIN, vm.uiState.page)
        assertTrue(vm.uiState.errors.isEmpty())
    }
}
