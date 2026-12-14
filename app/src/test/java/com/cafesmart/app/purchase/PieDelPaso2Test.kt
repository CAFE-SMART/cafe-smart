package com.cafesmart.app.purchase

import com.cafesmart.app.viewmodel.purchase.cabeElPie
import com.cafesmart.app.viewmodel.purchase.cabeElPieCompleto
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Las medidas son el alto que le queda a la pantalla del paso 2 (sin las barras de Android).
class PieDelPaso2Test {

    @Test fun telefonoEnVerticalConLetraNormalDejaTodoFijo() {
        assertTrue(cabeElPieCompleto(altoDp = 876f, escalaLetra = 1f))
        assertTrue(cabeElPieCompleto(altoDp = 564f, escalaLetra = 1f))
    }

    @Test fun letraGrandeEnPantallaPequenaMueveLosTotalesAlContenido() {
        assertFalse(cabeElPieCompleto(altoDp = 564f, escalaLetra = 2f))
        assertFalse(cabeElPieCompleto(altoDp = 564f, escalaLetra = 1.3f))
    }

    @Test fun telefonoGiradoMueveLosTotalesAlContenido() {
        assertFalse(cabeElPieCompleto(altoDp = 350f, escalaLetra = 1f))
    }

    @Test fun conTecladoEnVerticalContinuarSigueVisible() {
        assertTrue(cabeElPie(altoLibreDp = 289f, escalaLetra = 1f))
        assertTrue(cabeElPie(altoLibreDp = 540f, escalaLetra = 2f))
    }

    @Test fun conTecladoYTelefonoGiradoSeOcultaElPie() {
        assertFalse(cabeElPie(altoLibreDp = 97f, escalaLetra = 1f))
    }
}
