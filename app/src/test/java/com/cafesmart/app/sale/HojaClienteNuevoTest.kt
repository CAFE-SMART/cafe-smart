package com.cafesmart.app.sale

import com.cafesmart.app.data.borradores.AlmacenBorradoresMemoria
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.data.sale.NuevoCliente
import com.cafesmart.app.data.sale.clientesDeEjemplo
import com.cafesmart.app.viewmodel.sale.CampoCliente
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HojaClienteNuevoTest {
    @get:Rule val principal = PrincipalDeVentasRule()
    private val repo = RepositorioDeVentasFalso(clientesDeEjemplo)
    private val vm by lazy { viewModelDeVentasDePrueba(repo) }
    private val estado get() = vm.uiState.value

    @Test fun recuperarBorradorMuestraResumenSinAbrirHojaNiGuardar() {
        val almacen = AlmacenBorradoresMemoria()
        val inventario = InventarioDeVentasFalso()
        fun abrir() = SaleViewModel(repo, inventario, BorradorDeOperacion(almacen, "venta-qa")).apply {
            cargarClientes()
            observarInventario()
        }
        val inicial = abrir()
        inicial.escribirClienteValido()
        inicial.aceptarNuevoCliente()
        val recuperado = abrir().uiState.value
        assertNull(recuperado.hojaNuevoCliente)
        assertEquals("Juan Pérez · Cédula 1114059684", recuperado.resumenNuevoCliente)
        assertEquals(0, repo.intentosDeGuardarCliente)
    }

    @Test fun vacioMarcaTodosLosCamposSinCerrar() {
        vm.elegirModo(ModoCliente.NUEVO)
        assertNotNull(estado.hojaNuevoCliente)
        assertNull(estado.documentoError)
        vm.aceptarNuevoCliente()
        assertEquals(CampoCliente.entries.toSet(), estado.camposVisitados)
        assertNotNull(estado.hojaNuevoCliente)
        assertNotNull(estado.documentoError)
        assertNotNull(estado.nombreError)
        assertNull(estado.telefonoError)
        assertEquals(0, repo.intentosDeGuardarCliente)
    }

    @Test fun aceptarNoPersisteYContinuarGuardaUnaVez() {
        vm.escribirClienteValido()
        vm.cambiarTelefono("")
        vm.aceptarNuevoCliente()
        assertNull(estado.hojaNuevoCliente)
        assertEquals("Juan Pérez · Cédula 1114059684", estado.resumenNuevoCliente)
        assertEquals(0, repo.intentosDeGuardarCliente)
        var pasos = 0
        vm.solicitarContinuarPaso1 { pasos++ }
        assertEquals(1, pasos)
        assertEquals(1, repo.intentosDeGuardarCliente)
        assertTrue(estado.registradoSeleccionado)
        assertEquals("1114059684", estado.cliente?.documento)
        assertFalse(estado.ventaRegistrada)
    }

    @Test fun cancelarDescartaLosDatosYRecuperaElModoAnterior() {
        val anterior = clientesDeEjemplo.first()
        vm.elegirModo(ModoCliente.REGISTRADO)
        vm.elegirCliente(anterior)
        vm.escribirClienteValido()
        vm.cancelarNuevoCliente()
        assertTrue(estado.registradoSeleccionado)
        assertEquals(anterior, estado.clienteDeLaVenta)
        assertEquals(NuevoCliente(), estado.nuevoCliente)
        vm.elegirModo(ModoCliente.SIN_REGISTRAR)
        vm.escribirClienteValido()
        vm.cancelarNuevoCliente()
        assertTrue(estado.sinRegistrarSeleccionado)
        assertEquals(0, repo.intentosDeGuardarCliente)
    }

    @Test fun cancelarSinSeleccionDejaLaPantallaInicial() {
        vm.escribirClienteValido()
        vm.cancelarNuevoCliente()
        assertNull(estado.modo)
        assertNull(estado.hojaNuevoCliente)
        assertEquals(NuevoCliente(), estado.nuevoCliente)
        assertFalse(estado.botonContinuarPaso1Activo)
    }

    @Test fun cancelarEdicionConservaElResumenAceptado() {
        vm.escribirClienteValido()
        vm.aceptarNuevoCliente()
        val datos = estado.nuevoCliente
        vm.elegirModo(ModoCliente.NUEVO)
        vm.cambiarNombre("Otro Cliente")
        vm.cancelarNuevoCliente()
        assertEquals(datos, estado.nuevoCliente)
        assertTrue(estado.nuevoSeleccionado)
        assertNull(estado.hojaNuevoCliente)
    }

    @Test fun cerrarYContinuarIncompletoReabreConErrores() {
        vm.elegirModo(ModoCliente.NUEVO)
        vm.cambiarDocumento("123")
        vm.cerrarHojaNuevoCliente()
        assertNull(estado.hojaNuevoCliente)
        vm.solicitarContinuarPaso1 { error("No debe avanzar") }
        assertEquals("123", estado.nuevoCliente.documento)
        assertNotNull(estado.hojaNuevoCliente)
        assertNotNull(estado.documentoError)
        assertNotNull(estado.nombreError)
        assertEquals(0, repo.intentosDeGuardarCliente)
    }

    @Test fun repetidoNoCierraNiPersiste() {
        val cliente = clientesDeEjemplo.last()
        vm.elegirModo(ModoCliente.NUEVO)
        vm.cambiarTipoDocumento(cliente.tipoDocumento)
        vm.cambiarDocumento(cliente.documento)
        vm.cambiarNombre(cliente.nombre)
        vm.aceptarNuevoCliente()
        assertNotNull(estado.documentoError)
        assertNotNull(estado.hojaNuevoCliente)
        assertEquals(0, repo.intentosDeGuardarCliente)
    }

    @Test fun nitYTelefonoSeValidanAntesDeAceptar() {
        vm.elegirModo(ModoCliente.NUEVO)
        vm.cambiarTipoDocumento(TipoDocumento.NIT)
        vm.cambiarNombre("Café QA")
        vm.cambiarDocumento("12345678")
        vm.cambiarTelefono("345")
        vm.aceptarNuevoCliente()
        assertNotNull(estado.documentoError)
        assertNotNull(estado.telefonoError)
        vm.cambiarDocumento("901234567")
        vm.cambiarTelefono("")
        vm.aceptarNuevoCliente()
        assertNull(estado.hojaNuevoCliente)
        assertEquals("Café QA · NIT 901234567", estado.resumenNuevoCliente)
    }
}
