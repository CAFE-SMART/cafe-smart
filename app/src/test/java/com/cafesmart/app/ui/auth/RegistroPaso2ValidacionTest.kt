package com.cafesmart.app.ui.auth

import com.cafesmart.app.data.auth.AuthRepository
import com.cafesmart.app.data.auth.AuthResult
import com.cafesmart.app.viewmodel.auth.AuthViewModel
import com.cafesmart.app.viewmodel.auth.BusinessType
import com.cafesmart.app.viewmodel.auth.RegistrationData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Paso 2 del registro: al pulsar "Registrarme" solo se entregan los datos si son validos.
class RegistroPaso2ValidacionTest {

    // submitRegistration no llama a Firebase: ningun metodo se usa.
    private val sinUso = object : AuthRepository {
        override suspend fun signIn(email: String, password: String): AuthResult = error("no se usa")
        override suspend fun register(email: String, password: String, displayName: String): AuthResult = error("no se usa")
        override suspend fun signInWithGoogle(idToken: String): AuthResult = error("no se usa")
        override suspend fun sendPasswordReset(email: String): AuthResult = error("no se usa")
        override fun signOut() = Unit
    }

    private val vm = AuthViewModel(sinUso)
    private var entregado: RegistrationData? = null

    private fun registrarme(
        correo: String = "ana@correo.com",
        clave: String = "Cafe2026segura",
        confirmacion: String = clave,
    ) {
        vm.update {
            it.copy(
                businessName = "La Esperanza",
                businessType = BusinessType.entries.first(),
                firstName = "Ana",
                lastName = "Gómez",
                phone = "3001234567",
                email = correo,
                password = clave,
                passwordConfirmation = confirmacion,
            )
        }
        vm.submitRegistration { entregado = it }
    }

    // Normal
    @Test fun conDatosValidosEntregaElRegistro() {
        registrarme()

        assertTrue(vm.uiState.errors.isEmpty())
        assertEquals("ana@correo.com", entregado?.email)
    }

    // Limite: la contraseña justo en el minimo (8) pasa; con 7 no.
    @Test fun laContrasenaJustoEnElMinimoEsValida() {
        registrarme(clave = "Cafe202")
        assertNotNull(vm.uiState.errors["password"])
        assertNull(entregado)

        registrarme(clave = "Cafe2026")
        assertTrue(vm.uiState.errors.isEmpty())
        assertNotNull(entregado)
    }

    // Error
    @Test fun conCorreoMalEscritoOContrasenasDistintasNoEntregaNada() {
        registrarme(correo = "ana@correo", confirmacion = "Otra2026clave")

        assertEquals("Ingresa un correo válido.", vm.uiState.errors["email"])
        assertEquals("Las contraseñas deben coincidir.", vm.uiState.errors["passwordConfirmation"])
        assertNull(entregado)
    }
}
