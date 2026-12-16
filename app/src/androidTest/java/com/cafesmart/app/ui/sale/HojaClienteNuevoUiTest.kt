package com.cafesmart.app.ui.sale

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.platform.app.InstrumentationRegistry
import com.cafesmart.app.data.borradores.AlmacenBorradoresMemoria
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.inventario.RoomInventoryRepository
import com.cafesmart.app.data.local.*
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.purchase.RoomPurchaseRepository
import com.cafesmart.app.data.sale.RoomVentaRepository
import com.cafesmart.app.data.sale.costoHistoricoRoom
import com.cafesmart.app.ui.screens.purchase.PurchaseFlow
import com.cafesmart.app.ui.screens.sale.SaleStep1Flow
import com.cafesmart.app.ui.screens.sale.SaleStep2Flow
import com.cafesmart.app.ui.screens.sale.SaleStep3Flow
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.purchase.PurchaseViewModel
import com.cafesmart.app.viewmodel.sale.SaleViewModel
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class HojaClienteNuevoUiTest {
    @get:Rule val compose = createComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val db = Room.inMemoryDatabaseBuilder(inst.targetContext, AppDatabase::class.java).build()
    private val ventas = RoomVentaRepository(
        db.clienteDao(), db.ventaDao(), db.subloteDao(), TransaccionRoom(db), costoHistoricoRoom(db)
    )
    private val inventario = RoomInventoryRepository(db.loteDao(), db.subloteDao())
    private val paso = mutableIntStateOf(1)
    private lateinit var vm: SaleViewModel

    @After fun cerrar() {
        if (::vm.isInitialized) vm.viewModelScope.cancel()
        db.close()
    }

    private fun abrir(tipo: String = "COMPRAVENTA", pequena: Boolean = false) {
        val uid = "qa-$tipo"
        runBlocking {
            db.negocioDao().guardar(NegocioEntity(uid, "Negocio QA", tipo, "", creadoEn = 1L))
            assertEquals(tipo, db.negocioDao().observar(uid).first()?.tipo)
            val lote = db.loteDao().insertar(LoteEntity(tipoCafe = TipoCafe.SECO.name, calidad = Calidad.BUENA.name))
            val compra = db.compraDao().insertar(CompraEntity(fecha = 1L, totalPagado = 140000))
            db.subloteDao().insertar(
                SubloteEntity(loteId = lote, compraId = compra, pesoInicialKg = 10.0,
                    pesoDisponibleKg = 10.0, costoKg = 14000, fechaIngreso = 1L)
            )
        }
        vm = SaleViewModel(ventas, inventario, BorradorDeOperacion(AlmacenBorradoresMemoria(), uid))
        vm.cargarClientes()
        vm.observarInventario()
        compose.waitUntil(15000) { vm.uiState.value.inventario.isNotEmpty() }
        compose.setContent {
            val real = LocalDensity.current
            val densidad = if (pequena && real.fontScale < 1.3f) {
                Density(inst.targetContext.resources.displayMetrics.widthPixels / 320f, 1.3f)
            } else real
            CompositionLocalProvider(LocalDensity provides densidad) {
                CafesmartTheme {
                    Box(Modifier.systemBarsPadding()) {
                        when (paso.intValue) {
                            1 -> SaleStep1Flow(vm, { paso.intValue = 2 }, {})
                            2 -> SaleStep2Flow(vm, { paso.intValue = 3 }, { paso.intValue = 1 })
                            3 -> SaleStep3Flow(vm, {}, {}, { paso.intValue = 4 }, {}, {})
                        }
                    }
                }
            }
        }
    }

    private fun tocar(texto: String) = compose.onNodeWithText(texto).performClick()
    private fun boton(texto: String) = compose.onNodeWithText(texto).performScrollTo()
        .assertIsDisplayed().assertHasClickAction().performClick()

    private fun escribir(indice: Int, valor: String) {
        val campo = compose.onAllNodes(hasSetTextAction())[indice]
        campo.performScrollTo().performClick().performTextReplacement(valor)
        campo.assertIsFocused().assertIsDisplayed()
    }

    // Solo con opción explícita en el paquete QA. Las imágenes quedan en su almacenamiento privado.
    private fun evidencia(nombre: String) {
        if (InstrumentationRegistry.getArguments().getString("capturas") != "si") return
        check(inst.targetContext.packageName == "com.cafesmart.app.qa.ventasux4517")
        compose.waitForIdle()
        Thread.sleep(750)
        inst.targetContext.openFileOutput("$nombre.png", 0).use {
            check(inst.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test fun erroresCelularYCancelar() {
        abrir()
        tocar("Cliente nuevo")
        compose.onNodeWithText("Aceptar datos").assertHasClickAction()
        compose.onNodeWithText("Cancelar").assertHasClickAction()
        compose.onNodeWithText("Cédula").assertHasClickAction()
        compose.onNodeWithText("NIT").assertHasClickAction()
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(3)
        evidencia("01-inicial")
        tocar("NIT")
        compose.onNodeWithText("Nombre de la empresa").assertExists()
        escribir(0, "12345678")
        boton("Aceptar datos")
        compose.onNodeWithText("El NIT debe tener 9 o 10 números.").assertExists()
        tocar("Cédula")
        escribir(0, "12345")
        escribir(2, "31")
        boton("Aceptar datos")
        compose.onNodeWithText("La cédula debe tener entre 6 y 10 números.").assertExists()
        compose.onNodeWithText("Escribe el nombre del cliente.").assertExists()
        compose.onNodeWithText("Recuerda, tu celular debe tener 10 números y empezar por el 3.").assertExists()
        closeSoftKeyboard()
        compose.onAllNodes(hasSetTextAction())[0].performScrollTo()
        evidencia("02-errores")
        boton("Cancelar")
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        assertNull(vm.uiState.value.modo)
        runBlocking {
            assertTrue(db.clienteDao().listar().isEmpty())
            assertTrue(db.ventaDao().listar().isEmpty())
        }
    }

    @Test fun continuarReabreLaHojaIncompleta() {
        abrir()
        tocar("Cliente nuevo")
        escribir(0, "123")
        compose.runOnIdle { vm.cerrarHojaNuevoCliente() }
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        tocar("Continuar")
        compose.onNodeWithText("La cédula debe tener entre 6 y 10 números.").assertExists()
        compose.onNodeWithText("Escribe el nombre del cliente.").assertExists()
        assertTrue(runBlocking { db.clienteDao().listar().isEmpty() })
    }

    @Test fun registradoDuplicadoYVentaRapida() {
        runBlocking {
            db.clienteDao().insertar(ClienteEntity(nombre = "Cliente QA", documento = "1234567", tipoDocumento = "CC"))
        }
        abrir()
        compose.waitUntil(15000) { vm.uiState.value.clientes.isNotEmpty() }
        tocar("Cliente registrado")
        tocar("Cliente QA")
        tocar("Cliente nuevo")
        escribir(0, "1234567")
        escribir(1, "Cliente Repetido")
        boton("Aceptar datos")
        compose.onNodeWithText("ya está registrado", substring = true).assertExists()
        boton("Cancelar")
        assertEquals("Cliente QA", vm.uiState.value.clienteDeLaVenta?.nombre)
        assertEquals(1, runBlocking { db.clienteDao().listar().size })
        tocar("Sin registrar")
        tocar("Continuar")
        compose.onNodeWithText("¿Qué café vendes?").assertExists()
        assertNull(vm.uiState.value.clienteDeLaVenta)
    }

    @Test fun letraGrandeEn320() {
        abrir(pequena = true)
        tocar("Cliente nuevo")
        escribir(0, "1234567")
        escribir(1, "Cliente Prueba QA")
        closeSoftKeyboard()
        compose.onNodeWithText("Cancelar").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Aceptar datos").performScrollTo().assertHeightIsAtLeast(48.dp)
        evidencia("03-pequena")
        boton("Aceptar datos")
        compose.onNodeWithText("Editar datos").assertExists()
    }

    @Test fun ventaCooperativa() = ventaCompleta("COOPERATIVA")
    @Test fun ventaCompraventa() = ventaCompleta("COMPRAVENTA")

    private fun ventaCompleta(tipo: String) {
        abrir(tipo)
        tocar("Cliente nuevo")
        escribir(0, "1234567")
        escribir(1, "Cliente Prueba QA")
        evidencia("04-teclado-$tipo")
        escribir(2, "3001234567")
        closeSoftKeyboard()
        evidencia("05-completo-$tipo")
        boton("Aceptar datos")
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        compose.onNodeWithText("Cliente Prueba QA · Cédula 1234567").assertExists()
        compose.onNodeWithText("Editar datos").assertIsDisplayed().assertHasClickAction()
        evidencia("06-seleccion-$tipo")
        runBlocking {
            assertTrue(db.clienteDao().listar().isEmpty())
            assertTrue(db.ventaDao().listar().isEmpty())
        }
        tocar("Continuar")
        compose.waitUntil(15000) { paso.intValue == 2 }
        compose.onNodeWithText("¿Qué café vendes?").assertExists()
        evidencia("07-paso2-$tipo")
        val cliente = runBlocking { db.clienteDao().listar().single() }
        assertEquals(cliente.id, vm.uiState.value.clienteDeLaVenta?.id)
        assertTrue(runBlocking { db.ventaDao().listar().isEmpty() })
        tocar("Seleccionar todo")
        val lista = compose.onNode(hasScrollToIndexAction())
        // Desde #71 el paso 2 tiene dos campos editables: el precio por kg y la cantidad de cada sublote.
        // El precio es el único con el sufijo "/kg" (la cantidad solo dice "kg").
        val campoPrecio = hasSetTextAction() and hasText("/kg", substring = true)
        lista.performScrollToNode(campoPrecio)
        compose.onNode(campoPrecio).performTextReplacement("17000")
        compose.waitUntil(10000) { vm.uiState.value.puedeContinuar }
        // Desde #71 "Continuar" está en el pie fijo, fuera de la lista: se ve sin desplazarla.
        compose.onNodeWithText("Continuar").assertIsDisplayed().assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10000) { paso.intValue == 3 }
        compose.onNodeWithText("Confirma tu venta").assertExists()
        evidencia("08-confirmacion-$tipo")
        compose.onNodeWithText("Confirmar venta").assertIsDisplayed().assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(15000) { paso.intValue == 4 }
        runBlocking {
            val venta = db.ventaDao().listar().single()
            assertEquals(cliente.id, venta.clienteId)
            assertEquals(170000L, venta.totalRecibido)
            val detalle = db.ventaDao().listarDetalles().single()
            assertEquals(10.0, detalle.pesoKg, 0.001)
            assertEquals(0.0, db.subloteDao().buscarPorId(detalle.subloteId)!!.pesoDisponibleKg, 0.001)
        }
    }

    @Test fun productorConservaSuGuardado() {
        val repo = RoomPurchaseRepository(db.productorDao(), db.compraDao(), db.loteDao(), db.subloteDao(), TransaccionRoom(db))
        val compras = PurchaseViewModel(repo, { 0.0 })
        compose.setContent {
            CafesmartTheme {
                Box(Modifier.systemBarsPadding()) { PurchaseFlow(compras, {}, {}) }
            }
        }
        tocar("Productor nuevo")
        compose.onNodeWithText("Guardar productor").assertHasClickAction()
        evidencia("09-productor")
        escribir(0, "1234567")
        escribir(1, "Productor Prueba QA")
        boton("Guardar productor")
        compose.waitUntil(15000) { compras.uiState.value.productorElegido != null }
        assertEquals("1234567", runBlocking { db.productorDao().listar().single().documento })
        compras.viewModelScope.cancel()
    }
}
