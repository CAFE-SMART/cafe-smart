package com.cafesmart.app.sale

import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.sale.NuevoCliente
import com.cafesmart.app.viewmodel.sale.errorDocumentoNuevo
import com.cafesmart.app.viewmodel.sale.errorNombreNuevo
import com.cafesmart.app.viewmodel.sale.errorTelefonoNuevo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Reglas puras de los errores del formulario "Cliente nuevo": solo se ven al salir del campo (visitado).
class ClienteNuevoReglasTest {

    private val registrados = listOf(Cliente(nombre = "Ana Gómez", documento = "52123456"))

    // Normal
    @Test fun conDatosValidosNoHayErrores() {
        val nuevo = NuevoCliente(documento = "1114059684", nombre = "Juan Pérez", telefono = "3001234567")

        assertNull(errorDocumentoNuevo(nuevo, registrados, visitado = true))
        assertNull(errorNombreNuevo(nuevo, visitado = true))
        assertNull(errorTelefonoNuevo(nuevo, visitado = true))
    }

    // Limite: sin salir del campo no hay rojo aunque este mal; el celular vacio es valido (es opcional).
    @Test fun sinVisitarNoHayErrorYElCelularVacioEsValido() {
        val malo = NuevoCliente(documento = "1", nombre = "Juan", telefono = "12")

        assertNull(errorDocumentoNuevo(malo, registrados, visitado = false))
        assertNull(errorNombreNuevo(malo, visitado = false))
        assertNull(errorTelefonoNuevo(malo, visitado = false))
        assertNull(errorTelefonoNuevo(NuevoCliente(), visitado = true))
    }

    // Error: documento repetido, nombre de una sola palabra y celular mal escrito.
    @Test fun conDatosMalosSaleElErrorDeCadaCampo() {
        val malo = NuevoCliente(documento = "52123456", nombre = "Juan", telefono = "2001234567")

        assertEquals(
            "Este documento ya está registrado. Verifica en tu lista.",
            errorDocumentoNuevo(malo, registrados, visitado = true),
        )
        assertEquals("Escribe tu nombre y apellido.", errorNombreNuevo(malo, visitado = true))
        assertEquals(
            "Recuerda, tu celular debe tener 10 números y empezar por el 3.",
            errorTelefonoNuevo(malo, visitado = true),
        )
        assertEquals("Escribe el documento del cliente.", errorDocumentoNuevo(NuevoCliente(), registrados, visitado = true))
        assertEquals("Escribe el nombre del cliente.", errorNombreNuevo(NuevoCliente(), visitado = true))
    }
}
