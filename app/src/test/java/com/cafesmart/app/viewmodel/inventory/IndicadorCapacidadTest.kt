package com.cafesmart.app.viewmodel.inventory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// El anillo de Inventario nunca pasa de 100 %; el estado y el porcentaje real no cambian.
class IndicadorCapacidadTest {

    @Test fun porDebajoIgualYPorEncimaDeLaCapacidad() {
        assertEquals("50%", formatoPorcentaje(porcentajeVisible(calcularOcupacionBodega(150.0, 300.0).porcentaje)))
        assertEquals("100%", formatoPorcentaje(porcentajeVisible(calcularOcupacionBodega(300.0, 300.0).porcentaje)))
        assertEquals("100%", formatoPorcentaje(porcentajeVisible(calcularOcupacionBodega(460.0, 300.0).porcentaje)))
    }

    @Test fun elPorcentajeRealYElEstadoSiguenIguales() {
        val ocupacion = calcularOcupacionBodega(460.0, 300.0)
        assertEquals(153.33, ocupacion.porcentaje, 0.01)
        assertEquals(EstadoBodega.CRITICA, ocupacion.estado)
        assertEquals("Capacidad crítica", etiquetaEstadoBodega(ocupacion.estado))
    }

    @Test fun elMensajeDeExcesoSoloSaleConExcesoReal() {
        assertEquals("Capacidad excedida en 160 kg", mensajeExcesoCapacidad(460.0, 300.0))
        assertEquals("Capacidad excedida en 0,5 kg", mensajeExcesoCapacidad(300.5, 300.0))
        assertNull(mensajeExcesoCapacidad(300.0, 300.0))
        assertNull(mensajeExcesoCapacidad(120.0, 300.0))
        // Ruido de la suma de decimales: no es exceso.
        assertNull(mensajeExcesoCapacidad(300.0000001, 300.0))
    }

    @Test fun sinCapacidadNoHayExcesoNiDivisionPorCero() {
        assertEquals(0.0, kgExcedidos(460.0, 0.0), 0.0)
        assertNull(mensajeExcesoCapacidad(460.0, 0.0))
        assertNull(mensajeExcesoCapacidad(0.0, 0.0))
        assertEquals(0.0, porcentajeVisible(Double.NaN), 0.0)
        assertEquals(0.0, porcentajeVisible(-5.0), 0.0)
    }

    @Test fun bodegaVaciaSigueEnCero() {
        assertEquals("0%", formatoPorcentaje(porcentajeVisible(calcularOcupacionBodega(0.0, 3000.0).porcentaje)))
        assertNull(mensajeExcesoCapacidad(0.0, 3000.0))
    }
}
