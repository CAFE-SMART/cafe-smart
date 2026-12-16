package com.cafesmart.app.purchase

import com.cafesmart.app.data.purchase.ModoProductor
import com.cafesmart.app.data.purchase.productoresDeEjemplo
import com.cafesmart.app.viewmodel.purchase.mensajePendientePaso1
import com.cafesmart.app.viewmodel.purchase.puedeContinuarPaso1
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Paso 1 de Compras: el boton "Continuar" y el mensaje de encima dicen lo mismo.
class Paso1ComprasReglasTest {

    // Normal: con productor elegido (o sin registrar) se puede continuar y no hay mensaje.
    @Test fun conProductorElegidoOSinRegistrarContinuaSinMensaje() {
        val elegido = productoresDeEjemplo.first()

        assertTrue(puedeContinuarPaso1(ModoProductor.REGISTRADO, elegido))
        assertNull(mensajePendientePaso1(ModoProductor.REGISTRADO, elegido))
        assertTrue(puedeContinuarPaso1(ModoProductor.SIN_REGISTRAR, null))
        assertNull(mensajePendientePaso1(ModoProductor.SIN_REGISTRAR, null))
    }

    // Limite: todavia no se eligio ninguna opcion.
    @Test fun sinOpcionPideElegirUna() {
        assertFalse(puedeContinuarPaso1(null, null))
        assertEquals("Por favor, selecciona una opción para continuar el proceso.", mensajePendientePaso1(null, null))
    }

    // Error: "Registrado" sin elegir a nadie.
    @Test fun registradoSinElegirPideElegirUnProductor() {
        assertFalse(puedeContinuarPaso1(ModoProductor.REGISTRADO, null))
        assertEquals("Elige un productor de la lista.", mensajePendientePaso1(ModoProductor.REGISTRADO, null))
    }
}
