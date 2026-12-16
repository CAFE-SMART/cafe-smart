package com.cafesmart.app.purchase

import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.purchase.NuevoProductor
import com.cafesmart.app.viewmodel.purchase.productorValido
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
}
