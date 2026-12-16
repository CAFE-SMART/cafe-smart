package com.cafesmart.app.data.inventario

import com.cafesmart.app.data.gastos.GastoDelSublote
import com.cafesmart.app.data.gastos.GastosRepository
import com.cafesmart.app.data.local.MovimientosSubloteDao
import com.cafesmart.app.data.local.SecadoEnvioFila
import com.cafesmart.app.data.local.VentaMovimientoFila
import com.cafesmart.app.data.model.AjusteSublote
import com.cafesmart.app.data.model.AplicaGasto
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.EstadoPago
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Gasto
import com.cafesmart.app.data.model.GastoSublote
import com.cafesmart.app.data.model.Lote
import com.cafesmart.app.data.model.LoteConSublotes
import com.cafesmart.app.data.model.Sublote
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.TipoGasto
import com.cafesmart.app.data.model.TipoMovimientoSublote
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// RoomMovimientosSubloteRepository con fuentes falsas: une inventario, ventas, secados, ajustes, productor y gastos
// del sublote en una sola trazabilidad, y vuelve a emitir cuando cambia cualquiera de ellas.
class RoomMovimientosSubloteRepositoryTest {

    private val compra = Fecha(1, 12, 2026)
    private fun dia(d: Int) = fechaAMilis(Fecha(d, 12, 2026))

    private val sublote = Sublote(id = 5, loteId = 1, compraId = 3, pesoInicialKg = 100.0, pesoDisponibleKg = 60.0, costoKg = 12_000, fechaIngreso = compra)
    private val inventario = InventarioFalso(listOf(LoteConSublotes(Lote(1, TipoCafe.VERDE, Calidad.BUENA), listOf(sublote))))

    private class DaoFalso : MovimientosSubloteDao {
        val ventas = MutableStateFlow<List<VentaMovimientoFila>>(emptyList())
        val secados = MutableStateFlow<List<SecadoEnvioFila>>(emptyList())
        val productor = MutableStateFlow<String?>("Productor Demo")
        override fun observarVentas(subloteId: Long) = ventas.map { l -> if (subloteId == 5L) l else emptyList() }
        override fun observarSecados(subloteId: Long) = secados.map { l -> if (subloteId == 5L) l else emptyList() }
        override fun observarProductor(subloteId: Long): Flow<String?> = productor
    }

    private class AjustesFalsos : AjusteSubloteRepository {
        val ajustes = MutableStateFlow<List<AjusteSublote>>(emptyList())
        override suspend fun registrar(solicitud: SolicitudAjuste) = error("no se usa")
        override fun observarAjustes(subloteId: Long): Flow<List<AjusteSublote>> = ajustes
    }

    private class GastosFalsos : GastosRepository {
        val delSublote = MutableStateFlow<List<GastoDelSublote>>(emptyList())
        override val gastos: StateFlow<List<Gasto>> = MutableStateFlow(emptyList())
        override suspend fun guardar(gasto: Gasto, reparto: List<GastoSublote>) = error("no se usa")
        override fun observarGastosSublote(subloteId: Long): Flow<List<GastoDelSublote>> = delSublote
    }

    private val dao = DaoFalso()
    private val ajustes = AjustesFalsos()
    private val gastos = GastosFalsos()
    private val repositorio = RoomMovimientosSubloteRepository(inventario, dao, ajustes, gastos)

    @Test fun unSubloteQueNoExisteDaNull() = runBlocking {
        assertNull(repositorio.observar(99).first())
    }

    @Test fun soloConLaCompraHayUnMovimientoDeOrigenConElProductor() = runBlocking {
        val t = repositorio.observar(5).first()!!
        assertEquals(sublote, t.sublote.sublote)
        val origen = t.movimientos.single()
        assertEquals(TipoMovimientoSublote.COMPRA, origen.tipo)
        assertEquals("Productor Demo", origen.tercero)
        assertEquals(100.0, origen.kg, 0.0)
    }

    @Test fun uneVentasSecadosAjustesYGastosDelMasRecienteAlMasAntiguo() = runBlocking {
        dao.ventas.value = listOf(VentaMovimientoFila(dia(4), 20.0, 15_000, "Cliente Demo"))
        dao.secados.value = listOf(SecadoEnvioFila(dia(6), 15.0, "EN_CURSO"), SecadoEnvioFila(dia(7), 9.0, "CANCELADO"))
        ajustes.ajustes.value = listOf(AjusteSublote(subloteId = 5, pesoAnteriorKg = 65.0, pesoNuevoKg = 60.0, humedadPorcentaje = null, fechaMillis = dia(8) + 3_600_000))
        gastos.delSublote.value = listOf(
            GastoDelSublote(Gasto(1, "Flete demo", "", TipoGasto.TRANSPORTE, 30_000, Fecha(3, 12, 2026), EstadoPago.PAGADO, AplicaGasto.SUBLOTES), 5, 30_000),
        )

        val tipos = repositorio.observar(5).first()!!.movimientos.map { it.tipo }
        assertEquals(TipoMovimientoSublote.COMPRA, tipos.last())
        assertEquals(1, tipos.count { it == TipoMovimientoSublote.VENTA })
        // El secado cancelado devolvió el café: no es movimiento.
        assertEquals(1, tipos.count { it == TipoMovimientoSublote.SECADO })
        assertEquals(1, tipos.count { it == TipoMovimientoSublote.AJUSTE_PESO })
        assertEquals(1, tipos.count { it == TipoMovimientoSublote.GASTO })
        assertEquals(TipoMovimientoSublote.AJUSTE_PESO, tipos.first())
    }

    @Test fun vuelveAEmitirCuandoLlegaUnaVentaNueva() = runBlocking {
        assertEquals(1, repositorio.observar(5).first()!!.movimientos.size)
        dao.ventas.value = listOf(VentaMovimientoFila(dia(4), 20.0, 15_000, null))
        val movimientos = repositorio.observar(5).first()!!.movimientos
        assertEquals(2, movimientos.size)
        assertNull(movimientos.first { it.tipo == TipoMovimientoSublote.VENTA }.tercero)
    }

    @Test fun sinProductorLaCompraQuedaSinTercero() = runBlocking {
        dao.productor.value = null
        assertNull(repositorio.observar(5).first()!!.movimientos.single().tercero)
    }
}
