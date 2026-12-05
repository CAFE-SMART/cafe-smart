package com.cafesmart.app.ui.auth

import com.cafesmart.app.data.auth.ProveedorTokenGoogle
import com.cafesmart.app.data.auth.ResultadoTokenGoogle

/**
 * Envuelve el proveedor de Google para avisar cuando la persona cierra el selector de cuentas. Cancelar no emite
 * ningún evento de AuthViewModel, y la pantalla de carga de la cuenta (que se enciende con isSubmitting) se quedaría
 * encima del login: con este aviso se apaga.
 */
fun ProveedorTokenGoogle.avisandoCancelacion(alCancelar: () -> Unit): ProveedorTokenGoogle {
    val original = this
    return object : ProveedorTokenGoogle {
        override suspend fun obtenerIdToken(): ResultadoTokenGoogle =
            original.obtenerIdToken().also { if (it == ResultadoTokenGoogle.Cancelado) alCancelar() }
    }
}
