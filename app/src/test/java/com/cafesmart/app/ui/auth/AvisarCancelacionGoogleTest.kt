package com.cafesmart.app.ui.auth

import com.cafesmart.app.data.auth.AuthError
import com.cafesmart.app.data.auth.ProveedorTokenGoogle
import com.cafesmart.app.data.auth.ResultadoTokenGoogle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AvisarCancelacionGoogleTest {

    private fun proveedor(resultado: ResultadoTokenGoogle) = object : ProveedorTokenGoogle {
        override suspend fun obtenerIdToken() = resultado
    }

    @Test
    fun cerrarElSelectorAvisaUnaVezYDevuelveCancelado() = runTest {
        var avisos = 0
        val resultado = proveedor(ResultadoTokenGoogle.Cancelado).avisandoCancelacion { avisos++ }.obtenerIdToken()
        assertEquals(ResultadoTokenGoogle.Cancelado, resultado)
        assertEquals(1, avisos)
    }

    @Test
    fun conTokenOFallaNoAvisaYDevuelveLoMismo() = runTest {
        var avisos = 0
        val token = ResultadoTokenGoogle.Token("t")
        val falla = ResultadoTokenGoogle.Falla(AuthError.GOOGLE_ERROR)
        assertEquals(token, proveedor(token).avisandoCancelacion { avisos++ }.obtenerIdToken())
        assertEquals(falla, proveedor(falla).avisandoCancelacion { avisos++ }.obtenerIdToken())
        assertEquals(0, avisos)
    }
}
