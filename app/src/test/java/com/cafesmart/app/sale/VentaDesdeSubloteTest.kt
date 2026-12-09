package com.cafesmart.app.sale

import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.data.sale.clientesDeEjemplo
import com.cafesmart.app.viewmodel.purchase.formatoKg
import com.cafesmart.app.viewmodel.sale.AYUDA_CANTIDAD_DESDE_SUBLOTE
import com.cafesmart.app.viewmodel.sale.AYUDA_PRECIO_DESDE_SUBLOTE
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.viewmodel.sale.CargaSubloteVenta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Venta desde el detalle de un sublote (Figma "Ventas · Desde inventario"): el sublote viene fijo, el flujo es de 2 pasos
// y usa las mismas reglas de venta (máximo = kg disponibles, venta mínima, precio por kg).
class VentaDesdeSubloteTest {

    @get:Rule val principal = PrincipalDeVentasRule()

    private val exportadora = Cliente(nombre = "Exportadora del Sur S.A.", documento = "9003421215", tipoDocumento = TipoDocumento.NIT)

    // El sublote 5 del inventario de ejemplo: café seco de calidad buena.
    private val subloteId = 5L

    private fun SaleViewModel.disponible(): Double = sublote(subloteId).sublote.pesoDisponibleKg

    private fun ventaDesdeSublote(
        repositorio: RepositorioDeVentasFalso = RepositorioDeVentasFalso(clientesDeEjemplo),
        inventario: InventarioDeVentasFalso = InventarioDeVentasFalso(),
    ): SaleViewModel =
        viewModelDeVentasDePrueba(repositorio, inventario).also { it.preseleccionarSublote(subloteId) }

    // Con el cliente elegido: lo único que falta es la cantidad y el precio.
    private fun SaleViewModel.conCliente() {
        elegirModo(ModoCliente.REGISTRADO)
        elegirCliente(exportadora)
    }

    // ---------- Preselección ----------

    @Test
    fun preseleccionar_eligeElSubloteConTodoSuDisponibleYSuTipo() {
        val viewModel = ventaDesdeSublote()
        val estado = viewModel.uiState.value
        assertEquals(subloteId, estado.subloteDeInventarioId)
        assertEquals(TipoCafe.SECO, estado.tipoCafe)
        assertEquals(1, estado.elegidos.size)
        assertEquals(subloteId, estado.elegidos.first().id)
        // La cantidad parte con todo el disponible.
        assertEquals(viewModel.disponible(), estado.elegidos.first().cantidadKg, 0.0)
    }

    @Test
    fun preseleccionarDosVeces_noDuplicaElSublote() {
        val viewModel = ventaDesdeSublote()
        viewModel.preseleccionarSublote(subloteId)
        assertEquals(1, viewModel.uiState.value.elegidos.size)
    }

    @Test
    fun subloteAgotado_mantieneElIdYNoAvanza() {
        // El sublote 5 sin café: ya no se puede vender.
        val agotado = lotesParaVenderEjemplo().map { lote ->
            lote.copy(sublotes = lote.sublotes.map { if (it.id == subloteId) it.copy(pesoDisponibleKg = 0.0) else it })
        }
        val viewModel = ventaDesdeSublote(inventario = InventarioDeVentasFalso(agotado))
        val estado = viewModel.uiState.value
        assertEquals(subloteId, estado.subloteDeInventarioId)
        assertEquals(CargaSubloteVenta.AGOTADO, estado.cargaSublote)
        assertFalse(estado.continuarPaso1Habilitado)
        assertTrue(estado.elegidos.isEmpty())
        assertNull(estado.ventaDesdeSublote)
    }

    @Test
    fun subloteQueNoExiste_mantieneElIdYNoAvanza() {
        val viewModel = viewModelDeVentasDePrueba()
        viewModel.preseleccionarSublote(9999L)
        assertEquals(9999L, viewModel.uiState.value.subloteDeInventarioId)
        assertEquals(CargaSubloteVenta.INEXISTENTE, viewModel.uiState.value.cargaSublote)
        assertFalse(viewModel.uiState.value.continuarPaso1Habilitado)
        assertTrue(viewModel.uiState.value.elegidos.isEmpty())
    }

    @Test
    fun reiniciarVenta_limpiaElSubloteDeInventario() {
        val viewModel = ventaDesdeSublote()
        assertNotNull(viewModel.uiState.value.subloteDeInventarioId)
        viewModel.reiniciarVenta()
        // Después de "Registrar nueva venta" el paso 1 vuelve a ser el normal (de 3).
        assertNull(viewModel.uiState.value.subloteDeInventarioId)
        assertTrue(viewModel.uiState.value.elegidos.isEmpty())
        assertNull(viewModel.uiState.value.ventaDesdeSublote)
    }

    // ---------- La venta normal no cambia ----------

    @Test
    fun ventaNormal_noEsDesdeSublote() {
        val viewModel = viewModelDeVentasDePrueba()
        viewModel.elegir(subloteId)
        val estado = viewModel.uiState.value
        assertNull(estado.subloteDeInventarioId)
        // Aunque haya un sublote elegido en el paso 2 normal, la pantalla de 2 pasos no aplica.
        assertNull(estado.ventaDesdeSublote)
    }

    // ---------- Textos del Paso 2 (Figma) ----------

    @Test
    fun losTextosDelPaso2_sonLosDelFigma() {
        val viewModel = ventaDesdeSublote()
        viewModel.cambiarPrecio(Calidad.BUENA, "15000")
        val venta = viewModel.uiState.value.ventaDesdeSublote!!
        assertEquals("Sublote 5", venta.titulo)
        assertEquals("Seco · Buena", venta.detalle)
        assertEquals(formatoKg(viewModel.disponible()), venta.disponibleTexto)
        assertEquals("15.000", venta.precioCampo)
        assertEquals("Puedes vender una parte o todo el sublote", AYUDA_CANTIDAD_DESDE_SUBLOTE)
        assertEquals("Define el precio al que se venderá este sublote", AYUDA_PRECIO_DESDE_SUBLOTE)
    }

    // ---------- Reglas de venta (las mismas de siempre) ----------

    @Test
    fun cantidadMayorAlDisponible_noCambiaLaVentaYMuestraSuError() {
        val viewModel = ventaDesdeSublote()
        viewModel.conCliente()
        viewModel.cambiarPrecio(Calidad.BUENA, "20000")
        viewModel.escribirCantidad(subloteId, "99999")
        val estado = viewModel.uiState.value
        assertEquals("Debe ser menor o igual a ${formatoKg(viewModel.disponible())}.", estado.ventaDesdeSublote!!.errorCantidad)
        // La cantidad elegida sigue siendo la última válida y la venta no se puede confirmar.
        assertEquals(viewModel.disponible(), estado.elegidos.first().cantidadKg, 0.0)
        assertFalse(estado.puedeConfirmar)
    }

    @Test
    fun cantidadCero_noSePuedeConfirmar() {
        val viewModel = ventaDesdeSublote()
        viewModel.conCliente()
        viewModel.cambiarPrecio(Calidad.BUENA, "20000")
        viewModel.escribirCantidad(subloteId, "0")
        assertFalse(viewModel.uiState.value.puedeConfirmar)
    }

    @Test
    fun ventaMenorAlMinimo_muestraElErrorExistenteYDesactivaConfirmar() {
        val viewModel = ventaDesdeSublote()
        viewModel.conCliente()
        viewModel.cambiarPrecio(Calidad.BUENA, "20000")
        viewModel.escribirCantidad(subloteId, "3")
        val estado = viewModel.uiState.value
        assertEquals("La cantidad total a vender debe ser mínimo 5 kg.", estado.ventaDesdeSublote!!.errorCantidad)
        assertFalse(estado.puedeConfirmar)
    }

    @Test
    fun sinPrecio_noSePuedeConfirmar_yConPrecioSi() {
        val viewModel = ventaDesdeSublote()
        viewModel.conCliente()
        assertFalse(viewModel.uiState.value.puedeConfirmar)
        viewModel.cambiarPrecio(Calidad.BUENA, "20000")
        assertTrue(viewModel.uiState.value.puedeConfirmar)
    }

    @Test
    fun confirmarVenta_registraElSubloteConLaCantidadEditada() {
        val repositorio = RepositorioDeVentasFalso(clientesDeEjemplo)
        val viewModel = ventaDesdeSublote(repositorio)
        viewModel.conCliente()
        viewModel.cambiarPrecio(Calidad.BUENA, "15000")
        viewModel.escribirCantidad(subloteId, "100")
        viewModel.confirmarVenta()
        assertTrue(viewModel.uiState.value.ventaRegistrada)
        assertEquals(1, repositorio.ventas.size)
        val item = repositorio.ventas.first().items.single()
        assertEquals(subloteId, item.subloteId)
        assertEquals(100.0, item.pesoKg, 0.0)
    }

    @Test
    fun confirmarVenta_sinEditarLaCantidadVendeTodoElDisponible() {
        val repositorio = RepositorioDeVentasFalso(clientesDeEjemplo)
        val viewModel = ventaDesdeSublote(repositorio)
        val disponible = viewModel.disponible()
        viewModel.conCliente()
        viewModel.cambiarPrecio(Calidad.BUENA, "15000")
        viewModel.confirmarVenta()
        assertEquals(disponible, repositorio.ventas.single().items.single().pesoKg, 0.0)
    }

    // ---------- "Confirmar venta" siempre activo: si falta algo, marca; si no, guarda ----------

    @Test
    fun confirmarConElPrecioVacio_noGuardaYMarcaElCampoYElAviso() {
        val viewModel = ventaDesdeSublote().apply { conCliente() }
        assertTrue(viewModel.uiState.value.botonConfirmarDesdeSubloteActivo)
        assertNull(viewModel.uiState.value.mensajePendienteDesdeSublote)
        viewModel.confirmarDesdeSublote()
        val estado = viewModel.uiState.value
        assertFalse(estado.ventaRegistrada)
        assertNotNull(estado.ventaDesdeSublote?.errorPrecio)
        assertNotNull(estado.mensajePendienteDesdeSublote)
    }

    @Test
    fun confirmarConTodoBien_guardaLaVenta() {
        val viewModel = ventaDesdeSublote().apply {
            conCliente()
            cambiarPrecio(sublote(subloteId).calidad, "5000")
        }
        viewModel.confirmarDesdeSublote()
        assertTrue(viewModel.uiState.value.ventaRegistrada)
    }
}
