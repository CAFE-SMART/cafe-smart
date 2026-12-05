package com.cafesmart.app.viewmodel.historial

import com.cafesmart.app.data.historial.DatosHistorial
import com.cafesmart.app.data.local.CompraEntity
import com.cafesmart.app.data.local.LoteEntity
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.local.VentaEntity
import com.cafesmart.app.data.local.VentaSubloteEntity
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistorialOperacionesTest {

    private val junio1 = fechaAMilis(Fecha(1, 6, 2026))
    private val junio3 = fechaAMilis(Fecha(3, 6, 2026))

    private fun sublote(id: Long, loteId: Long, compraId: Long?, kg: Double, costo: Long, disponible: Double = kg) =
        SubloteEntity(
            id = id, loteId = loteId, compraId = compraId, pesoInicialKg = kg,
            pesoDisponibleKg = disponible, costoKg = costo, fechaIngreso = junio1,
        )

    private val datos = DatosHistorial(
        compras = listOf(
            CompraEntity(id = 1, productorId = 7, fecha = junio1, totalPagado = 700_000),
            CompraEntity(id = 2, productorId = null, fecha = junio3, totalPagado = 100_000),
        ),
        ventas = listOf(VentaEntity(id = 1, clienteId = 4, fecha = junio3, totalRecibido = 435_000)),
        detallesVenta = listOf(
            VentaSubloteEntity(ventaId = 1, subloteId = 2, pesoKg = 10.5, precioKg = 18_000),
            VentaSubloteEntity(ventaId = 1, subloteId = 1, pesoKg = 12.3, precioKg = 20_000),
        ),
        sublotes = listOf(
            sublote(1, 10, 1, 40.0, 14_000, disponible = 27.7),
            sublote(2, 11, 1, 10.5, 13_333, disponible = 0.0),
            sublote(3, 10, 2, 10.0, 10_000),
        ),
        lotes = listOf(LoteEntity(10, "VERDE", "REGULAR"), LoteEntity(11, "SECO", "BUENA")),
        productores = mapOf(7L to "Ana Ruiz"),
        clientes = mapOf(4L to "Trilladora Sur"),
    )

    @Test
    fun comprasVanDeLaMasRecienteALaMasAntigua() {
        assertEquals(listOf(2L, 1L), armarCompras(datos).map { it.id })
    }

    @Test
    fun conLaMismaFechaVaPrimeroLaUltimaGuardada() {
        val mismas = datos.copy(compras = datos.compras.map { it.copy(fecha = junio1) })
        assertEquals(listOf(2L, 1L), armarCompras(mismas).map { it.id })
    }

    @Test
    fun compraMuestraFechaProductorKgDeEntradaYTotalPagado() {
        val compra = armarCompras(datos).first { it.id == 1L }
        assertEquals("Ana Ruiz", compra.contacto)
        assertEquals("1 de junio de 2026", compra.fecha)
        assertEquals("50,5 kg", compra.kg) // peso inicial, aunque ya se haya vendido
        assertEquals("$ 700.000", compra.total)
        assertEquals(
            listOf("Sublote #1 · Verde · Regular", "Sublote #2 · Seco · Buena"),
            compra.renglones.map { it.titulo },
        )
    }

    @Test
    fun ventaIndicaDeQueSublotesSeDesconto() {
        val venta = armarVentas(datos).single()
        assertEquals("Trilladora Sur", venta.contacto)
        assertEquals("22,8 kg", venta.kg)
        assertEquals("$ 435.000", venta.total)
        assertEquals(
            RenglonHistorial("Sublote #1 · Verde · Regular", "12,3 kg × $ 20.000", "$ 246.000"),
            venta.renglones.first(),
        )
        assertEquals("Sublote #2 · Seco · Buena", venta.renglones.last().titulo)
    }

    @Test
    fun sinContactoDiceSinRegistrar() {
        assertEquals(SIN_REGISTRAR, armarCompras(datos).first { it.id == 2L }.contacto)
        val venta = datos.copy(ventas = datos.ventas.map { it.copy(clienteId = null) })
        assertEquals(SIN_REGISTRAR, armarVentas(venta).single().contacto)
    }

    @Test
    fun contactoQueNoAparece() {
        assertEquals(CONTACTO_NO_DISPONIBLE, armarVentas(datos.copy(clientes = emptyMap())).single().contacto)
    }

    @Test
    fun sinRegistrosLasListasQuedanVacias() {
        assertTrue(armarCompras(DatosHistorial()).isEmpty())
        assertTrue(armarVentas(DatosHistorial()).isEmpty())
    }

    @Test
    fun filaResumeElTipoDeCafeYLosKg() {
        assertEquals("Café verde y seco · 50,5 kg", armarCompras(datos).first { it.id == 1L }.cafe)
        assertEquals("Café verde · 10 kg", armarCompras(datos).first { it.id == 2L }.cafe)
    }

    @Test
    fun periodos() {
        val hoy = Fecha(3, 6, 2026)
        assertTrue(enPeriodo(hoy, PeriodoHistorial.HOY, hoy))
        assertTrue(enPeriodo(Fecha(28, 5, 2026), PeriodoHistorial.SEMANA, hoy))
        assertFalse(enPeriodo(Fecha(27, 5, 2026), PeriodoHistorial.SEMANA, hoy))
        assertTrue(enPeriodo(Fecha(1, 6, 2026), PeriodoHistorial.MES, hoy))
        assertFalse(enPeriodo(Fecha(31, 5, 2026), PeriodoHistorial.MES, hoy))
        assertFalse(enPeriodo(Fecha(3, 6, 2025), PeriodoHistorial.MES, hoy))
    }

    @Test
    fun totalesDelPeriodo() {
        assertEquals(ResumenPeriodo("60,5 kg", "$ 800.000", 2), resumirPeriodo(armarCompras(datos)))
    }

    @Test
    fun agrupaPorDiaConHoyEnElTitulo() {
        val grupos = agruparPorDia(armarCompras(datos), Fecha(3, 6, 2026))
        assertEquals(listOf("Hoy · 3 de junio de 2026", "1 de junio de 2026"), grupos.map { it.etiqueta })
        assertEquals(listOf(2L), grupos.first().operaciones.map { it.id })
    }
}
