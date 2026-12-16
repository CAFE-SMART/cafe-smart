package com.cafesmart.app.sale

import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.TipoDocumento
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

    // ---------- Documento ----------

    private fun documento(numero: String, tipo: TipoDocumento = TipoDocumento.CC) =
        errorDocumentoNuevo(NuevoCliente(tipo = tipo, documento = numero), registrados, visitado = true)

    @Test fun laCedulaVaDe6A10Numeros() {
        assertEquals("La cédula debe tener entre 6 y 10 números.", documento("12345"))
        assertNull(documento("123456"))
        assertNull(documento("1234567890"))
    }

    @Test fun elNitPideAlMenos9Numeros() {
        assertEquals("El NIT debe tener 9 o 10 números.", documento("12345678", TipoDocumento.NIT))
        assertNull(documento("123456789", TipoDocumento.NIT))
        assertNull(documento("1234567890", TipoDocumento.NIT))
    }

    // "52123456" esta registrado, pero como NIT es corto: primero se avisa la longitud.
    @Test fun unNitCortoYRepetidoAvisaPrimeroLaLongitud() {
        assertEquals("El NIT debe tener 9 o 10 números.", documento("52123456", TipoDocumento.NIT))
    }

    // ---------- Nombre ----------

    private fun nombre(texto: String, tipo: TipoDocumento = TipoDocumento.CC) =
        errorNombreNuevo(NuevoCliente(tipo = tipo, nombre = texto), visitado = true)

    @Test fun cadaPalabraDelNombreNecesitaDosLetras() {
        assertNull(nombre("Al Bo"))
        assertEquals("Escribe tu nombre y apellido.", nombre("Al B"))
        assertEquals("Escribe tu nombre y apellido.", nombre("A Bo"))
    }

    @Test fun losEspaciosNoCuentanComoNombre() {
        assertEquals("Escribe tu nombre y apellido.", nombre("     "))
        assertEquals("Escribe tu nombre y apellido.", nombre("  Juan  "))
        assertNull(nombre("  Juan    Pérez  "))
    }

    @Test fun unaEmpresaPuedeTenerUnaSolaPalabraPeroNoQuedarVacia() {
        assertNull(nombre("Cafetal", TipoDocumento.NIT))
        assertEquals("Escribe el nombre de la empresa.", nombre("", TipoDocumento.NIT))
        assertEquals("Escribe el nombre de la empresa.", nombre("   ", TipoDocumento.NIT))
    }

    // ---------- Celular ----------

    private fun telefono(numero: String) =
        errorTelefonoNuevo(NuevoCliente(telefono = numero), visitado = true)

    private val errorCelular = "Recuerda, tu celular debe tener 10 números y empezar por el 3."

    @Test fun elCelularTieneExactamente10Numeros() {
        assertEquals(errorCelular, telefono("300123456"))
        assertNull(telefono("3001234567"))
        assertEquals(errorCelular, telefono("30012345678"))
    }

    @Test fun elCelularEmpiezaPor3() {
        assertEquals(errorCelular, telefono("2001234567"))
        assertEquals(errorCelular, telefono("0001234567"))
        assertNull(telefono("3999999999"))
    }

    @Test fun unCelularAMedioEscribirOConEspaciosQuedaEnRojo() {
        assertEquals(errorCelular, telefono("3"))
        assertEquals(errorCelular, telefono("300 123 4567"))
        assertEquals(errorCelular, telefono("   "))
    }
}
