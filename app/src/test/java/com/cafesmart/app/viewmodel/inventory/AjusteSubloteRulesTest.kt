package com.cafesmart.app.viewmodel.inventory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

// Reglas de "Ajustar sublote": peso (mayor que 0 y sin superar el disponible) y humedad (8 a 15 %).
class AjusteSubloteRulesTest {

    // ---------- Peso ----------
    @Test fun pesoMayorQueElDisponible_dejaError() {
        assertEquals("El peso no puede ser mayor a 120 kg.", errorPesoAjuste("120.5", 120.0))
        assertEquals("El peso no puede ser mayor a 120 kg.", errorPesoAjuste("121", 120.0))
    }
    @Test fun pesoMenorOIgualAlDisponible_esValido() {
        assertNull(errorPesoAjuste("115", 120.0))
        assertNull(errorPesoAjuste("120", 120.0))
        assertNull(errorPesoAjuste("0.001", 120.0))
    }
    @Test fun pesoCeroONegativo_dejaError() {
        assertNotNull(errorPesoAjuste("0", 120.0))
        assertNotNull(errorPesoAjuste("-5", 120.0))
    }
    @Test fun pesoVacio_soloEsErrorAlIntentarGuardar() {
        assertNull(errorPesoAjuste("", 120.0))
        assertEquals("Escribe el peso actual.", errorPesoAjuste("", 120.0, exigir = true))
    }
    @Test fun pesoConRuidoDeDecimales_noSePasaDelDisponible() {
        // 0.1 + 0.2 = 0.30000000000000004: la tolerancia de 0.0005 kg evita un falso error.
        assertNull(errorPesoAjuste("0.3", 0.1 + 0.2))
    }
    @Test fun ayudaDelPeso_usaElDisponible() {
        assertEquals("No puede ser mayor a 120 kg.", ayudaPesoAjuste(120.0))
        assertEquals("No puede ser mayor a 120,5 kg.", ayudaPesoAjuste(120.5))
    }

    // ---------- Humedad ----------
    @Test fun humedadFueraDeRango_dejaError() {
        val mensaje = "La humedad debe estar entre 8 y 15 %."
        assertEquals(mensaje, errorHumedadAjuste("7,9"))
        assertEquals(mensaje, errorHumedadAjuste("7"))
        assertEquals(mensaje, errorHumedadAjuste("15,1"))
        assertEquals(mensaje, errorHumedadAjuste("16"))
        assertEquals(mensaje, errorHumedadAjuste("99"))
    }
    @Test fun humedadEnRango_esValida_conLosLimitesIncluidos() {
        assertNull(errorHumedadAjuste("8"))
        assertNull(errorHumedadAjuste("12,5"))
        assertNull(errorHumedadAjuste("15"))
    }
    @Test fun humedadVacia_esValida_porqueEsOpcional() {
        assertNull(errorHumedadAjuste(""))
        assertNull(errorHumedadAjuste("   "))
    }
    @Test fun humedadSinNumero_dejaError() {
        assertEquals("Escribe una humedad válida.", errorHumedadAjuste(","))
    }
    @Test fun limpiarHumedad_aceptaComaOPuntoYLimitaLosDigitos() {
        assertEquals("12,5", limpiarHumedad("12.5"))
        assertEquals("12,5", limpiarHumedad("12,5"))
        assertEquals("12,55", limpiarHumedad("12,555"))
        assertEquals("12", limpiarHumedad("123"))
        assertEquals("12,5", limpiarHumedad("1a2,5x"))
        assertEquals(12.5, humedadANumero("12,5")!!, 1e-9)
    }

    // ---------- Factor de rendimiento ----------
    @Test fun factorFueraDeRango_dejaError() {
        assertEquals("El factor debe estar entre 70 y 140.", errorFactorAjuste("69"))
        assertEquals("El factor debe estar entre 70 y 140.", errorFactorAjuste("141"))
    }
    @Test fun factorEnRangoOVacio_esValido() {
        assertNull(errorFactorAjuste("70"))
        assertNull(errorFactorAjuste("95"))
        assertNull(errorFactorAjuste("140"))
        assertNull(errorFactorAjuste(""))
    }

    // ---------- Motivo y merma ----------
    @Test fun motivo_sePasaDeCuarentaCaracteres_seRecorta() {
        assertEquals(40, limpiarMotivo("x".repeat(60)).length)
    }
    @Test fun mermaDelFigma_5kgDeLos120() {
        assertEquals(5.0, mermaDelAjusteKg(120.0, 115.0), 1e-9)
        assertEquals(4.1666, mermaDelAjustePorcentaje(120.0, 115.0), 1e-3)
    }
    @Test fun mermaSinCambioDePeso_esCero() {
        assertEquals(0.0, mermaDelAjusteKg(120.0, 120.0), 1e-9)
        assertEquals(0.0, mermaDelAjustePorcentaje(0.0, 0.0), 1e-9)
    }
}
