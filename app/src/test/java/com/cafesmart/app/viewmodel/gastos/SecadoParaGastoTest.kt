package com.cafesmart.app.viewmodel.gastos

import com.cafesmart.app.data.model.AplicaGasto
import com.cafesmart.app.data.model.EnvioSecado
import com.cafesmart.app.data.model.EstadoPago
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Gasto
import com.cafesmart.app.data.model.Secado
import com.cafesmart.app.data.model.SecadoConDetalle
import com.cafesmart.app.data.model.SecadoSublote
import com.cafesmart.app.data.model.Sublote
import com.cafesmart.app.data.model.TipoGasto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// La tarjeta "Este gasto aplica a" y la línea "Gastos del secado" de "Secado registrado".
class SecadoParaGastoTest {

    private val inicio = Fecha(3, 6, 2026)

    private fun secado(vararg kg: Double, id: Long = 3) = SecadoConDetalle(
        secado = Secado(id = id, fechaInicio = inicio),
        enviados = kg.mapIndexed { i, peso ->
            EnvioSecado(
                SecadoSublote(secadoId = id, subloteId = i + 1L, pesoEnviadoKg = peso),
                Sublote(i + 1L, 1, pesoInicialKg = peso, pesoDisponibleKg = 0.0, costoKg = 14_000, fechaIngreso = inicio),
            )
        },
        resultantes = emptyList(),
    )

    @Test fun laTarjetaDiceLaFechaDeInicioLosSublotesYLosKgEnviados() {
        val tarjeta = secado(120.0, 80.0, 60.0, 30.0).paraGasto()
        assertEquals(3L, tarjeta.secadoId)
        assertEquals("Secado del 3 de junio", tarjeta.titulo)
        assertEquals("4 sublotes · 290 kg", tarjeta.detalle)
        assertEquals("290 kg", tarjeta.kgTexto)
    }

    @Test fun conUnSoloSubloteSeEscribeEnSingular() {
        assertEquals("1 sublote · 50 kg", secado(50.0).paraGasto().detalle)
    }

    private fun gasto(monto: Long, secadoId: Long?) = Gasto(
        concepto = "Gas", tipo = TipoGasto.SECADO, monto = monto, fecha = inicio, estadoPago = EstadoPago.PAGADO,
        aplicaA = if (secadoId != null) AplicaGasto.SECADO else AplicaGasto.GENERAL, secadoId = secadoId,
    )

    @Test fun elTotalSumaSoloLosGastosDeEseSecado() {
        val gastos = listOf(gasto(12_500, 3), gasto(7_500, 3), gasto(99_000, 4), gasto(5_000, null))
        assertEquals(20_000L, totalGastosDelSecado(gastos, 3))
    }

    @Test fun sinGastosDeEseSecadoNoHayTotal() {
        assertNull(totalGastosDelSecado(listOf(gasto(99_000, 4), gasto(5_000, null)), 3))
        assertNull(totalGastosDelSecado(emptyList(), 3))
        assertNull(totalGastosDelSecado(listOf(gasto(12_500, 3)), null))
    }
}
