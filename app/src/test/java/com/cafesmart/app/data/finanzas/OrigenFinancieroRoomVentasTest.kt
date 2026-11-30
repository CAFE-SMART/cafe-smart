package com.cafesmart.app.data.finanzas

import com.cafesmart.app.data.gastos.RoomGastosRepository
import com.cafesmart.app.data.inventario.RoomInventoryRepository
import com.cafesmart.app.data.local.ClienteEntity
import com.cafesmart.app.data.local.GastoDao
import com.cafesmart.app.data.local.GastoDelSubloteFila
import com.cafesmart.app.data.local.GastoEntity
import com.cafesmart.app.data.local.GastoSubloteEntity
import com.cafesmart.app.data.local.LoteEntity
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.local.VentaEntity
import com.cafesmart.app.data.local.VentaSubloteEntity
import com.cafesmart.app.data.model.AplicaGasto
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.purchase.BaseFalsa
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Imita lo que OrigenFinancieroRoom lee de GastoDao: los gastos y sus repartos (el resto no se usa aquí).
private class GastoDaoFalso : GastoDao() {
    var gastos = listOf<GastoEntity>()
    var repartos = listOf<GastoSubloteEntity>()

    override suspend fun insertar(gasto: GastoEntity): Long {
        val id = gastos.size + 1L
        gastos = gastos + gasto.copy(id = id)
        return id
    }
    override suspend fun insertarReparto(filas: List<GastoSubloteEntity>) { repartos = repartos + filas }
    override fun observarGastos(): Flow<List<GastoEntity>> = flowOf(gastos)
    override suspend fun listarGastos() = gastos
    override suspend fun todosLosRepartos() = repartos
    override suspend fun repartoDe(gastoId: Long) = repartos.filter { it.gastoId == gastoId }.sortedBy { it.subloteId }
    override fun observarDelSublote(subloteId: Long): Flow<List<GastoDelSubloteFila>> = flowOf(emptyList())
    override fun observarSublotesConExistencia(minimoKg: Double): Flow<List<SubloteEntity>> = flowOf(emptyList())
    override suspend fun buscarSublote(id: Long): SubloteEntity? = null
}

// OrigenFinancieroRoom.ventas() con los DAOs falsos: lo que junta (ventas, clientes, lotes, gastos) y lo que entrega
// al Resumen. La lógica de los gastos se prueba aparte, en VentasRegistradasTest.
class OrigenFinancieroRoomVentasTest {

    private val base = BaseFalsa()
    private val gastosDao = GastoDaoFalso()
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val dia = Fecha(10, 11, 2026)

    private fun origen(conVentas: Boolean) = OrigenFinancieroRoom(
        gastosRoom = RoomGastosRepository(gastosDao, alcance),
        inventario = RoomInventoryRepository(base.lotes, base.sublotes),
        ventasDao = if (conVentas) base.ventas else null,
        clientesDao = base.clientes,
        gastosDao = gastosDao,
    )

    @Test fun sinElDaoDeVentasLasVentasNoEstanConectadas() = runBlocking {
        val sinVentas = origen(conVentas = false)

        assertFalse(sinVentas.ventasConectadas)
        assertTrue(sinVentas.ventas().isEmpty())
    }

    @Test fun sinVentasGuardadasNoHayNadaQueMostrar() = runBlocking {
        val conVentas = origen(conVentas = true)

        assertTrue(conVentas.ventasConectadas)
        assertTrue(conVentas.ventas().isEmpty())
    }

    @Test fun unSecadoVendidoPorCompletoLlegaAlResumenConSuGastoUnaSolaVez() = runBlocking {
        // El secado 20 gastó $ 40.000 y dejó 100 kg de calidad buena y 50 kg de regular ($ 15.000/kg de costo).
        val buena = base.lotes.insertar(LoteEntity(tipoCafe = TipoCafe.SECO.name, calidad = Calidad.BUENA.name))
        val regular = base.lotes.insertar(LoteEntity(tipoCafe = TipoCafe.SECO.name, calidad = Calidad.REGULAR.name))
        fun sublote(loteId: Long, kg: Double) = SubloteEntity(
            loteId = loteId, secadoId = 20, pesoInicialKg = kg, pesoDisponibleKg = 0.0, costoKg = 15_000, fechaIngreso = fechaAMilis(dia),
        )
        val sublote100 = base.sublotes.insertar(sublote(buena, 100.0))
        val sublote50 = base.sublotes.insertar(sublote(regular, 50.0))
        gastosDao.insertar(
            GastoEntity(
                concepto = "Secado en patio", tipo = "SECADO", monto = 40_000, fecha = fechaAMilis(dia),
                estadoPago = "PAGADO", aplicaA = AplicaGasto.SECADO.name, secadoId = 20,
            ),
        )
        val cliente = base.clientes.insertar(ClienteEntity(nombre = "Exportadora del Sur", documento = "900111222", tipoDocumento = TipoDocumento.NIT.name))
        val venta = base.ventas.insertar(VentaEntity(clienteId = cliente, fecha = fechaAMilis(dia), totalRecibido = 3_000_000))
        base.ventas.insertarDetalle(VentaSubloteEntity(venta, sublote100, 100.0, 20_000))
        base.ventas.insertarDetalle(VentaSubloteEntity(venta, sublote50, 50.0, 20_000))
        val origen = origen(conVentas = true)

        val ventas = origen.ventas()

        assertEquals(listOf("Exportadora del Sur", "Exportadora del Sur"), ventas.map { it.cliente })
        assertEquals(listOf("Café seco · 100 kg", "Café seco · 50 kg"), ventas.map { it.detalle })
        assertEquals(listOf(15_000.0, 15_000.0), ventas.map { it.precioCompraKg })
        assertEquals(40_000.0, ventas.sumOf { it.gastos }, 0.001)

        // Y el Resumen: 150 kg x $ 20.000 de ingresos, menos 150 kg x $ 15.000 de café, menos los $ 40.000 del secado.
        val resumen = FinanzasLocal(origen) { dia }.resumen(PeriodoFinanciero.HOY)
        assertTrue(resumen.ventasDisponibles)
        assertEquals(3_000_000L, resumen.ingresos)
        assertEquals(2_250_000L, resumen.costoCafe)
        assertEquals(40_000L, resumen.gastos)
        assertEquals(710_000L, resumen.utilidad)
    }
}
