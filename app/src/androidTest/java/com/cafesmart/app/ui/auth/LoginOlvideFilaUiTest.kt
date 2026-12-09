package com.cafesmart.app.ui.auth

import com.cafesmart.app.viewmodel.auth.AuthViewModel
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.cafesmart.app.data.auth.AuthRepository
import com.cafesmart.app.data.auth.AuthResult
import com.cafesmart.app.ui.theme.CafesmartTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** «¿Olvidaste tu contraseña?» en la fila de la etiqueta «Contraseña», con área táctil de 48 dp. */
class LoginOlvideFilaUiTest {
    @get:Rule val compose = createComposeRule()

    private class AuthQuieta : AuthRepository {
        override suspend fun signIn(email: String, password: String) = AuthResult.Success
        override suspend fun register(email: String, password: String, displayName: String) = AuthResult.Success
        override suspend fun signInWithGoogle(idToken: String) = AuthResult.Success
        override suspend fun sendPasswordReset(email: String) = AuthResult.Success
        override fun signOut() = Unit
    }

    @Test fun O01_enlaceEnLaFilaDeContrasenaYConAreaTactil() {
        var olvido = 0
        val vm = AuthViewModel(AuthQuieta())
        compose.setContent {
            val estado by vm.state.collectAsState()
            CafesmartTheme {
                LoginScreen(estado, vm::update, {}, {}, {}, { olvido++ }, {}, {}, {})
            }
        }
        val enlace = compose.onNodeWithText("¿Olvidaste tu contraseña?").performScrollTo()
        val etiqueta = compose.onNodeWithText("Contraseña").fetchSemanticsNode().boundsInRoot
        val nodo = enlace.fetchSemanticsNode()
        // Con la letra del teléfono en que corre (1,1 en el Xiaomi), los dos caben: misma fila, enlace a la derecha.
        if (compose.density.fontScale <= 1.3f) {
            assertTrue("Mismo renglón", nodo.boundsInRoot.top < etiqueta.bottom && nodo.boundsInRoot.bottom > etiqueta.top)
            assertTrue("A la derecha", nodo.boundsInRoot.left > etiqueta.right)
        }
        val alto = with(compose.density) { nodo.touchBoundsInRoot.height.toDp() }
        assertTrue("Área táctil: $alto", alto >= 47.5.dp)
        enlace.performClick()
        compose.runOnIdle { assertEquals(1, olvido) }
    }
}
