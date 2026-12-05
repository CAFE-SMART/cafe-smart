package com.cafesmart.app.ui.components

import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import com.cafesmart.app.viewmodel.purchase.milisAFecha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

// El calendario compartido: días permitidos por módulo y sin corrimiento de día por la zona horaria.
class CalendarioCafeSmartTest {

    private val hoy = Fecha(30, 11, 2026)

    @Test fun sinLimitesTodoSePuedeElegir() {
        val dias = diasPermitidos(null, null)
        assertTrue(dias.isSelectableDate(fechaAMilis(Fecha(1, 1, 1990))))
        assertTrue(dias.isSelectableDate(fechaAMilis(Fecha(1, 1, 2090))))
        assertTrue(dias.isSelectableYear(2090))
    }

    @Test fun sinFechasFuturas_hoySiMananaNo() {
        val dias = diasPermitidos(null, fechaAMilis(hoy))
        assertTrue(dias.isSelectableDate(fechaAMilis(hoy)))
        assertFalse(dias.isSelectableDate(fechaAMilis(Fecha(1, 12, 2026))))
        assertFalse(dias.isSelectableYear(2027))
    }

    @Test fun ventas_desde2026HastaHoy() {
        val dias = diasPermitidos(fechaAMilis(Fecha(1, 1, 2026)), fechaAMilis(hoy))
        assertFalse(dias.isSelectableDate(fechaAMilis(Fecha(31, 12, 2025))))
        assertTrue(dias.isSelectableDate(fechaAMilis(Fecha(1, 1, 2026))))
        assertFalse(dias.isSelectableYear(2025))
        assertTrue(dias.isSelectableYear(2026))
    }

    @Test fun elDiaElegidoEsElMismoEnColombia() {
        val antes = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Bogota"))
            listOf(Fecha(1, 1, 2026), Fecha(30, 11, 2026), Fecha(31, 12, 2026), Fecha(29, 2, 2028)).forEach {
                assertEquals(it, milisAFecha(fechaAMilis(it)))
            }
        } finally {
            TimeZone.setDefault(antes)
        }
    }
}
