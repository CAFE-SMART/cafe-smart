package com.cafesmart.app.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Productor
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.purchase.CafeValidado
import com.cafesmart.app.data.purchase.PurchaseRepository
import com.cafesmart.app.data.purchase.ResultadoProductor
import com.cafesmart.app.data.sale.VentaRepository
import com.cafesmart.app.data.sale.ResultadoCliente
import com.cafesmart.app.data.sale.ItemVenta
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.contactos.ContactosViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

private class ProductoresFalsos : PurchaseRepository {
    var datos = listOf(Productor(id = 1, nombre = "Ana Pérez", documento = "1234567"),
        Productor(id = 2, nombre = "Luis Rojas", documento = "9876543"))
    override suspend fun listarProductores() = datos
    override suspend fun guardarProductor(productor: Productor): ResultadoProductor = error("No se usa")
    override suspend fun actualizarProductor(productor: Productor): ResultadoProductor {
        datos = datos.map { if (it.id == productor.id) productor else it }
        return ResultadoProductor.Guardado(productor)
    }
    override suspend fun registrarCompra(productorId: Long?, fecha: Fecha, cafes: List<CafeValidado>): Long = error("No se usa")
}

private class ClientesFalsos : VentaRepository {
    val cliente = Cliente(id = 1, nombre = "Lucía Rojas", documento = "7654321")
    override suspend fun listarClientes() = listOf(cliente)
    override suspend fun guardarCliente(cliente: Cliente): ResultadoCliente = error("No se usa")
    override suspend fun actualizarCliente(cliente: Cliente): ResultadoCliente = error("No se usa")
    override suspend fun registrarVenta(clienteId: Long?, fecha: Fecha, items: List<ItemVenta>): Long = error("No se usa")
}

class ContactosScreenUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun clienteUsaElMismoCierreConConfirmacion() {
        val vm = ContactosViewModel(ProductoresFalsos(), ClientesFalsos())
        compose.setContent {
            val estado by vm.estado.collectAsState()
            CafesmartTheme { ContactosScreen(estado, vm, {}) }
        }
        compose.waitUntil(5_000) { !vm.estado.value.cargando }
        compose.onNodeWithText("Clientes").performClick()
        compose.waitUntil(5_000) { !vm.estado.value.cargando && vm.estado.value.clientes.isNotEmpty() }
        compose.onNodeWithText("Lucía Rojas").performClick()
        compose.onNodeWithText("Eliminar cliente").assertExists()
        compose.onNode(hasSetTextAction() and hasText("Lucía Rojas")).performTextReplacement("Lucía Cambiada")
        compose.onNodeWithContentDescription("Cerrar").performScrollTo().performClick()
        compose.onNodeWithText("¿Descartar cambios?").assertIsDisplayed()
        compose.onNodeWithText("Descartar").performClick()
        compose.onNodeWithText("Lucía Rojas").assertIsDisplayed()
    }

    @Test fun cerrarEdicionConfirmaCambiosYConservaContacto() {
        val repo = ProductoresFalsos()
        val vm = ContactosViewModel(repo)
        compose.setContent {
            val estado by vm.estado.collectAsState()
            CafesmartTheme { ContactosScreen(estado, vm, {}) }
        }
        compose.waitUntil(5_000) { !vm.estado.value.cargando }
        compose.onNodeWithText("Ana Pérez").performClick()
        compose.onNodeWithContentDescription("Cerrar").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").assertDoesNotExist()
        compose.onNode(hasSetTextAction() and hasText("Ana Pérez")).performTextReplacement("Ana Cambiada")
        compose.onNodeWithContentDescription("Cerrar").performScrollTo().performClick()
        compose.onNodeWithText("¿Descartar cambios?").assertIsDisplayed()
        compose.onNodeWithText("Seguir editando").performClick()
        compose.onNode(hasSetTextAction() and hasText("Ana Cambiada")).assertExists()
        compose.onNodeWithContentDescription("Cerrar").performScrollTo().performClick()
        compose.onNodeWithText("Descartar").performClick()
        compose.onNodeWithText("Ana Pérez").assertIsDisplayed()
        assertEquals("Ana Pérez", repo.datos.first().nombre)
    }

    @Test fun crearSinCambiosCierraSinConfirmarYNoPermiteEliminar() {
        val vm = ContactosViewModel(ProductoresFalsos())
        compose.setContent {
            val estado by vm.estado.collectAsState()
            CafesmartTheme { ContactosScreen(estado, vm, {}) }
        }
        compose.waitUntil(5_000) { !vm.estado.value.cargando }
        compose.onNodeWithText("Agregar productor").performClick()
        compose.onNodeWithText("Eliminar productor").assertDoesNotExist()
        compose.onNodeWithContentDescription("Cerrar").performClick()
        compose.onNodeWithText("¿Descartar cambios?").assertDoesNotExist()
        compose.onNodeWithContentDescription("Cerrar").assertDoesNotExist()
    }

    @Test fun buscaEditaYExplicaClientesNoDisponibles() {
        val repo = ProductoresFalsos()
        val vm = ContactosViewModel(repo)
        compose.setContent {
            val estado by vm.estado.collectAsState()
            CafesmartTheme { ContactosScreen(estado, vm, {}) }
        }
        // El ViewModel carga la lista en una corrutina (Dispatchers.Main) que Compose no espera por sí solo:
        // antes de mirar la pantalla se espera a que termine de cargar (condición observable, no un tiempo fijo).
        compose.waitUntil(5_000) { !vm.estado.value.cargando }
        compose.waitForIdle()
        compose.onNodeWithText("Ana Pérez").assertIsDisplayed()
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("1234567")
        // Al escribir se abre el teclado y ocupa la parte de abajo: el resultado se lleva a la vista, como haría
        // la persona, y se comprueba que se ve (la lista ya no queda tapada por el teclado: imePadding).
        compose.onNodeWithText("Ana Pérez").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Luis Rojas").assertDoesNotExist()
        compose.onNodeWithText("Ana Pérez").performClick()
        compose.onNode(hasSetTextAction() and hasText("Ana Pérez")).performTextReplacement("Ana María Pérez")
        compose.onNodeWithText("Guardar productor").performScrollTo().performClick()
        compose.waitUntil(5000) { repo.datos.first().nombre == "Ana María Pérez" }
        assertEquals("Ana María Pérez", repo.datos.first().nombre)
        compose.onNodeWithText("Clientes").performClick()
        compose.onNodeWithText("Los clientes aún no están disponibles.").assertIsDisplayed()
    }
}
