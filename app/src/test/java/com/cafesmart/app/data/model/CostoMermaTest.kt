package com.cafesmart.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Merma de ajustes (tarjeta #87, PR #58): el costo de lo perdido se reparte entre los kg que quedan.
// Valores esperados calculados a mano: compra de 100 kg a $ 10.000 ($ 1.000.000).
class CostoMermaTest {

    @Test fun sinAjustesLosKgDeCompraSonLosMismosKg() {
        assertEquals(30.0, kgDeCompra(30.0, null, 100.0), 0.0)
        assertEquals(10_000.0, costoEfectivoKg(10_000, null, 100.0), 0.0)
    }

    @Test fun conMermaCadaKgLlevaSuParteDeLoPerdido() {
        // 100 kg bajan a 90: quedan 100 kg de compra en 90 kg. 45 kg = 50 kg de compra = $ 500.000.
        assertEquals(50.0, kgDeCompra(45.0, 100.0, 90.0), 1e-9)
        assertEquals(10_000.0 * 100 / 90, costoEfectivoKg(10_000, 100.0, 90.0), 1e-6)
    }

    @Test fun venderTodoLoDisponibleLlevaTodoLoPendienteSinRuido() {
        assertEquals(100.0, kgDeCompra(90.0, 100.0, 90.0), 0.0)
        assertEquals(100.0, kgDeCompra(90.0004, 100.0, 90.0), 0.0)   // dentro de la tolerancia de 0,0005 kg
    }

    @Test fun nuncaAbarataElCafe() {
        // Un pendiente menor al disponible (ruido) no baja el costo.
        assertEquals(30.0, kgDeCompra(30.0, 89.0, 90.0), 0.0)
        assertEquals(10_000.0, costoEfectivoKg(10_000, 89.0, 90.0), 0.0)
    }

    @Test fun sinCafeDisponibleNoDivideEntreCero() {
        assertEquals(5.0, kgDeCompra(5.0, 10.0, 0.0), 0.0)
        assertEquals(10_000.0, costoEfectivoKg(10_000, 10.0, 0.0), 0.0)
    }

    @Test fun ajustesConsecutivosAcumulanLaMerma() {
        // 100 → 90 → 81: los 81 kg llevan los 100 kg de compra. Precio efectivo 1.000.000 / 81.
        assertEquals(100.0, kgDeCompra(81.0, 100.0, 81.0), 0.0)
        assertEquals(1_000_000.0 / 81, costoEfectivoKg(10_000, 100.0, 81.0), 1e-6)
    }

    @Test fun soloLaCorreccionConPagoSacaCosto() {
        assertTrue(TipoAjuste.MERMA.repartirCosto)
        assertTrue(TipoAjuste.CORRECCION.repartirCosto)
        assertFalse(TipoAjuste.CORRECCION_CON_PAGO.repartirCosto)
        assertEquals(0.0, kgDeCompraQueSalen(TipoAjuste.MERMA, 100.0, 90.0, null), 0.0)
        assertEquals(0.0, kgDeCompraQueSalen(TipoAjuste.CORRECCION, 100.0, 90.0, null), 0.0)
        assertEquals(10.0, kgDeCompraQueSalen(TipoAjuste.CORRECCION_CON_PAGO, 100.0, 90.0, null), 0.0)
        // Si ya había merma (100 kg de compra en 90 kg), corregir 9 kg pagados saca 10 kg de compra.
        assertEquals(10.0, kgDeCompraQueSalen(TipoAjuste.CORRECCION_CON_PAGO, 90.0, 81.0, 100.0), 1e-9)
        // Solo humedad (sin baja de peso): no sale nada.
        assertEquals(0.0, kgDeCompraQueSalen(TipoAjuste.CORRECCION_CON_PAGO, 90.0, 90.0, null), 0.0)
    }

    @Test fun elTipoGuardadoSeLeeYUnoDesconocidoEsMerma() {
        assertEquals(TipoAjuste.CORRECCION_CON_PAGO, TipoAjuste.deTexto("CORRECCION_CON_PAGO"))
        assertEquals(TipoAjuste.MERMA, TipoAjuste.deTexto("OTRO"))
        assertEquals(TipoAjuste.MERMA, TipoAjuste.deTexto(null))
    }

    @Test fun elSubloteMuestraElValorConLaMermaRepartida() {
        val s = Sublote(loteId = 1, compraId = 1, pesoInicialKg = 100.0, pesoDisponibleKg = 90.0, costoKg = 10_000,
            fechaIngreso = Fecha(1, 12, 2026), kgCostoPendiente = 100.0)
        assertEquals(1_000_000L, s.valorEnBodega)
        val sinAjustes = s.copy(kgCostoPendiente = null)
        assertEquals(900_000L, sinAjustes.valorEnBodega)
    }

    @Test fun casiTodoPerdido_elRestoLlevaTodoElCosto() {
        // 100 kg bajan a 0,5 kg: siguen los 100 kg de compra ($ 1.000.000) en bodega; nada se pierde ni se abarata.
        assertEquals(100.0, kgDeCompra(0.5, 100.0, 0.5), 0.0)
        val s = Sublote(loteId = 1, compraId = 1, pesoInicialKg = 100.0, pesoDisponibleKg = 0.5, costoKg = 10_000,
            fechaIngreso = Fecha(1, 12, 2026), kgCostoPendiente = 100.0)
        assertEquals(1_000_000L, s.valorEnBodega)
    }

    @Test fun elAjusteDistingueMermaDeCorreccion() {
        val base = AjusteSublote(subloteId = 1, pesoAnteriorKg = 100.0, pesoNuevoKg = 90.0, fechaMillis = 0)
        assertTrue(base.esMermaFisica)
        assertFalse(base.copy(tipo = TipoAjuste.CORRECCION).esMermaFisica)
        assertFalse(base.copy(pesoNuevoKg = 100.0).esMermaFisica)
    }
}
