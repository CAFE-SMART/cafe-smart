package com.cafesmart.app.data.sale

import com.cafesmart.app.data.finanzas.RegistroHistorico
import com.cafesmart.app.data.local.LoteEntity
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.purchase.BaseFalsa
import com.cafesmart.app.data.purchase.ResultadoEliminacion
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

// Casos del repositorio de ventas que faltaban: borrar clientes con y sin ventas, la operación repetida (RN-G-35),
// el costo histórico que se guarda con cada detalle (RN-G-29) y los valores por defecto de la interfaz.
class VentaRepositoryCasosTest {

    private val fecha = Fecha(dia = 3, mes = 12, anio = 2026)
    private val base = BaseFalsa()
    private val repositorio = base.repositorioVentas()

    private suspend fun subloteCon(kg: Double): Long {
        val loteId = base.lotes.insertar(LoteEntity(tipoCafe = "SECO${base.lotes.filas.size}", calidad = "BUENA"))
        return base.sublotes.insertar(
            SubloteEntity(loteId = loteId, pesoInicialKg = kg, pesoDisponibleKg = kg, costoKg = 9_000, fechaIngreso = fechaAMilis(fecha)),
        )
    }

    private suspend fun clienteGuardado(nombre: String, documento: String): Cliente =
        (repositorio.guardarCliente(Cliente(nombre = nombre, documento = documento, tipoDocumento = TipoDocumento.NIT, telefono = "3001234567"))
            as ResultadoCliente.Guardado).cliente

    // ── Eliminar clientes ─────────────────────────────────

    @Test fun eliminarUnClienteSinVentasLoBorra() = runBlocking {
        val ana = clienteGuardado("Cliente Demo A", "900111")
        assertEquals(ResultadoEliminacion.Eliminado, repositorio.eliminarCliente(ana.id))
        assertTrue(repositorio.listarClientes().isEmpty())
    }

    @Test fun eliminarUnClienteConVentasNoBorraNadaYDiceCuantas() = runBlocking {
        val ana = clienteGuardado("Cliente Demo A", "900111")
        val sublote = subloteCon(100.0)
        repositorio.registrarVenta(ana.id, fecha, listOf(ItemVenta(sublote, 10.0, 12_000)))
        repositorio.registrarVenta(ana.id, fecha, listOf(ItemVenta(sublote, 5.0, 12_000)))

        assertEquals(ResultadoEliminacion.ConOperaciones(2), repositorio.eliminarCliente(ana.id))
        assertEquals(listOf("Cliente Demo A"), repositorio.listarClientes().map { it.nombre })
    }

    @Test fun lasVentasSinRegistrarNoImpidenBorrarAUnCliente() = runBlocking {
        val ana = clienteGuardado("Cliente Demo A", "900111")
        repositorio.registrarVenta(null, fecha, listOf(ItemVenta(subloteCon(50.0), 10.0, 12_000)))
        assertEquals(ResultadoEliminacion.Eliminado, repositorio.eliminarCliente(ana.id))
    }

    // ── Actualizar clientes ───────────────────────────────

    @Test fun actualizarConUnDocumentoNuevoLibreGuardaTodosLosCampos() = runBlocking {
        val ana = clienteGuardado("Cliente Demo A", "900111")
        val cambiado = ana.copy(documento = "900222", tipoDocumento = TipoDocumento.CC, telefono = "3109876543")
        assertEquals(ResultadoCliente.Guardado(cambiado), repositorio.actualizarCliente(cambiado))
        assertEquals(cambiado, repositorio.listarClientes().single())
    }

    // ── Operación repetida (RN-G-35) ──────────────────────

    @Test fun unaOperacionSoloSeGuardaUnaVezYNoDescuentaDosVeces() = runBlocking {
        val sublote = subloteCon(100.0)
        assertFalse(repositorio.operacionRegistrada("op-demo-1"))

        val primera = repositorio.registrarVenta(null, fecha, listOf(ItemVenta(sublote, 30.0, 10_000)), "op-demo-1")
        val segunda = repositorio.registrarVenta(null, fecha, listOf(ItemVenta(sublote, 30.0, 10_000)), "op-demo-1")

        assertEquals(primera, segunda)
        assertTrue(repositorio.operacionRegistrada("op-demo-1"))
        assertFalse(repositorio.operacionRegistrada("op-demo-2"))
        assertEquals(1, base.ventas.filas.size)
        assertEquals(70.0, base.sublotes.filas.single().pesoDisponibleKg, 1e-9)
    }

    @Test fun sinOperacionCadaConfirmacionEsUnaVentaNueva() = runBlocking {
        val sublote = subloteCon(100.0)
        val a = repositorio.registrarVenta(null, fecha, listOf(ItemVenta(sublote, 10.0, 10_000)), null)
        val b = repositorio.registrarVenta(null, fecha, listOf(ItemVenta(sublote, 10.0, 10_000)), null)
        assertTrue(a != b)
        assertEquals(80.0, base.sublotes.filas.single().pesoDisponibleKg, 1e-9)
    }

    // ── Validaciones de entrada ───────────────────────────

    @Test fun unaVentaSinItemsOConPesoOPrecioNoPositivoSeRechazaSinGuardar() = runBlocking {
        val sublote = subloteCon(100.0)
        val invalidas = listOf(
            emptyList(),
            listOf(ItemVenta(sublote, 0.0, 10_000)),
            listOf(ItemVenta(sublote, -1.0, 10_000)),
            listOf(ItemVenta(sublote, 1.0, 0)),
        )
        for (items in invalidas) {
            try {
                repositorio.registrarVenta(null, fecha, items, "op-invalida")
                fail("debía rechazar $items")
            } catch (e: IllegalArgumentException) { /* esperado */ }
        }
        assertTrue(base.ventas.filas.isEmpty())
        assertEquals(100.0, base.sublotes.filas.single().pesoDisponibleKg, 0.0)
    }

    // ── Costo histórico (RN-G-29) ─────────────────────────

    @Test fun elCostoHistoricoSeGuardaEnCadaDetalle() = runBlocking {
        val conHistorico = RoomVentaRepository(base.clientes, base.ventas, base.sublotes, base.transaccion) { id, kg ->
            RegistroHistorico(costoKg = 9_000, gastosPesos = (kg * 100).toLong(), ultimoGastoId = id * 10, kgCosto = kg, kgGasto = kg / 2)
        }
        val sublote = subloteCon(100.0)
        conHistorico.registrarVenta(null, fecha, listOf(ItemVenta(sublote, 40.0, 15_000)))

        val detalle = base.ventas.detalles.single()
        assertEquals(9_000L, detalle.costoKgRegistrado)
        assertEquals(4_000L, detalle.gastosRegistrados)
        assertEquals(sublote * 10, detalle.ultimoGastoId)
        assertEquals(40.0, detalle.kgCosto!!, 0.0)
        assertEquals(20.0, detalle.kgGasto!!, 0.0)
    }

    @Test fun sinCostoHistoricoLosCamposQuedanVacios() = runBlocking {
        repositorio.registrarVenta(null, fecha, listOf(ItemVenta(subloteCon(10.0), 1.0, 15_000)))
        val detalle = base.ventas.detalles.single()
        assertNull(detalle.costoKgRegistrado)
        assertNull(detalle.gastosRegistrados)
        assertNull(detalle.ultimoGastoId)
        assertNull(detalle.kgCosto)
        assertNull(detalle.kgGasto)
    }

    // ── Valores por defecto de la interfaz ────────────────

    private class RepositorioMinimo : VentaRepository {
        var registradas = 0
        override suspend fun listarClientes() = emptyList<Cliente>()
        override suspend fun guardarCliente(cliente: Cliente) = ResultadoCliente.Guardado(cliente)
        override suspend fun actualizarCliente(cliente: Cliente) = ResultadoCliente.Guardado(cliente)
        override suspend fun registrarVenta(clienteId: Long?, fecha: Fecha, items: List<ItemVenta>): Long = (++registradas).toLong()
    }

    @Test fun laInterfazSinSoporteDeOperacionUsaLaVersionSimple() = runBlocking {
        val minimo = RepositorioMinimo()
        assertEquals(1L, minimo.registrarVenta(null, fecha, listOf(ItemVenta(1, 1.0, 1)), "op"))
        assertFalse(minimo.operacionRegistrada("op"))
        try {
            minimo.eliminarCliente(1)
            fail("sin soporte debía avisar")
        } catch (e: UnsupportedOperationException) {
            assertTrue(e.message!!.contains("eliminarCliente"))
        }
    }
}
