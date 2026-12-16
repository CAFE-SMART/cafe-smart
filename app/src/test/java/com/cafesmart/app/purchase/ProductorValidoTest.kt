package com.cafesmart.app.purchase

import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.purchase.NuevoProductor
import com.cafesmart.app.viewmodel.purchase.NOMBRE_MAX
import com.cafesmart.app.viewmodel.purchase.conDocumento
import com.cafesmart.app.viewmodel.purchase.conNombre
import com.cafesmart.app.viewmodel.purchase.conTelefono
import com.cafesmart.app.viewmodel.purchase.productorValido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// productorValido: un productor nuevo solo se guarda con datos correctos.
class ProductorValidoTest {

    private val registrados = listOf("52123456")

    private fun persona(documento: String = "1114059684", nombre: String = "Juan Pérez") =
        NuevoProductor(documento = documento, nombre = nombre)

    // Normal
    @Test fun personaConDocumentoYNombreCompletosEsValida() {
        assertTrue(productorValido(persona(), registrados))
    }

    // Limite: cedula de 6 a 10 numeros; NIT desde 9.
    @Test fun elDocumentoJustoEnElMinimoYEnElMaximoEsValido() {
        assertFalse(productorValido(persona(documento = "12345"), registrados))
        assertTrue(productorValido(persona(documento = "123456"), registrados))
        assertTrue(productorValido(persona(documento = "1234567890"), registrados))

        val empresa = NuevoProductor(tipo = TipoDocumento.NIT, documento = "12345678", nombre = "Cafetal")
        assertFalse(productorValido(empresa, registrados))
        assertTrue(productorValido(empresa.copy(documento = "123456789"), registrados))
    }

    // Error
    @Test fun conDocumentoRegistradoONombreVacioNoEsValido() {
        assertFalse(productorValido(persona(documento = "52123456"), registrados))
        assertFalse(productorValido(persona(nombre = ""), registrados))
    }

    @Test fun elFormularioVacioOSinDocumentoNoEsValido() {
        assertFalse(productorValido(NuevoProductor(), registrados))
        assertFalse(productorValido(persona(documento = ""), registrados))
    }

    @Test fun unNombreDeSoloEspaciosNoEsValidoPeroLosEspaciosDeMasSiSePermiten() {
        assertFalse(productorValido(persona(nombre = "     "), registrados))
        assertTrue(productorValido(persona(nombre = "  Juan    Pérez  "), registrados))
    }

    // Minimo: nombre y apellido de 2 letras cada uno.
    @Test fun elNombreMinimoSonDosPalabrasDeDosLetras() {
        assertTrue(productorValido(persona(nombre = "Al Bo"), registrados))
        assertFalse(productorValido(persona(nombre = "Al B"), registrados))
        assertFalse(productorValido(persona(nombre = "Alberto"), registrados))
    }

    // Maximo: el formulario no deja escribir mas de 30 letras ni mas de 10 numeros.
    @Test fun loQuePasaDelMaximoSeRecortaYSigueSiendoValido() {
        val datos = NuevoProductor()
            .conNombre("Juan " + "a".repeat(40))
            .conDocumento("123456789012")

        assertEquals(NOMBRE_MAX, datos.nombre.length)
        assertEquals("1234567890", datos.documento)
        assertTrue(productorValido(datos, registrados))
    }

    // Los caracteres no permitidos se quitan al escribir (conNombre, conDocumento, conTelefono).
    @Test fun losCaracteresNoPermitidosNoEntranAlFormulario() {
        val datos = NuevoProductor()
            .conNombre("Juan3 Pérez_!")
            .conDocumento("1.114-059 684a")
            .conTelefono("300 123-4567")

        assertEquals("Juan Pérez", datos.nombre)
        assertEquals("1114059684", datos.documento)
        assertEquals("3001234567", datos.telefono)
        assertTrue(productorValido(datos, registrados))
        assertFalse(productorValido(NuevoProductor().conNombre("123 456").conDocumento("abcdef"), registrados))
    }

    @Test fun elCelularEsOpcionalPeroSiSeEscribeDebeEstarCompleto() {
        assertTrue(productorValido(persona().copy(telefono = ""), registrados))
        assertTrue(productorValido(persona().copy(telefono = "3001234567"), registrados))
        assertFalse(productorValido(persona().copy(telefono = "300123456"), registrados))
        assertFalse(productorValido(persona().copy(telefono = "6001234567"), registrados))
    }
}
