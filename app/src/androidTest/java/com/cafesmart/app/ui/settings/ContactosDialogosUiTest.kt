package com.cafesmart.app.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso.closeSoftKeyboard
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Productor
import com.cafesmart.app.data.purchase.CafeValidado
import com.cafesmart.app.data.purchase.PurchaseRepository
import com.cafesmart.app.data.purchase.ResultadoEliminacion
import com.cafesmart.app.data.purchase.ResultadoProductor
import com.cafesmart.app.data.sale.ItemVenta
import com.cafesmart.app.data.sale.ResultadoCliente
import com.cafesmart.app.data.sale.VentaRepository
import com.cafesmart.app.ui.components.TipoAviso
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.contactos.ContactosViewModel
import com.cafesmart.app.viewmodel.contactos.TipoContacto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Diálogos de Contactos (eliminar, eliminación bloqueada y descartar): textos breves, colores de Café Smart y
// acciones legibles. Además de buscar los nodos se mide el contraste en los píxeles del botón: que exista el
// nodo no prueba que se lea (antes el fondo era el lila de Material y había botones claros sobre fondo claro).

private class Productores(private val compras: Map<Long, Int>) : PurchaseRepository {
    var fallarAlGuardar = false
    // Cuántas veces se intentó actualizar: distingue "el toque se perdió" de "el aviso no se vio".
    var intentosDeActualizar = 0
    var datos = listOf(
        Productor(id = 1, nombre = "Ana Pérez", documento = "1234567"),
        Productor(id = 2, nombre = "Luis Rojas", documento = "9876543"),
        Productor(id = 3, nombre = "Marta Gil", documento = "5554443"),
    )
    override suspend fun listarProductores() = datos
    override suspend fun guardarProductor(productor: Productor): ResultadoProductor = ResultadoProductor.Guardado(productor)
    override suspend fun actualizarProductor(productor: Productor): ResultadoProductor {
        intentosDeActualizar++
        if (fallarAlGuardar) throw IllegalStateException("fallo simulado")
        datos = datos.map { if (it.id == productor.id) productor else it }
        return ResultadoProductor.Guardado(productor)
    }
    override suspend fun registrarCompra(productorId: Long?, fecha: Fecha, cafes: List<CafeValidado>): Long = error("No se usa")
    override suspend fun eliminarProductor(id: Long): ResultadoEliminacion {
        val n = compras[id] ?: 0
        if (n > 0) return ResultadoEliminacion.ConOperaciones(n)
        datos = datos.filter { it.id != id }
        return ResultadoEliminacion.Eliminado
    }
}

private class Clientes(private val ventas: Map<Long, Int>) : VentaRepository {
    var datos = listOf(Cliente(id = 1, nombre = "Lucía Rojas", documento = "7654321"), Cliente(id = 2, nombre = "Trilladora Sur", documento = "8765432"))
    override suspend fun listarClientes() = datos
    override suspend fun guardarCliente(cliente: Cliente): ResultadoCliente = ResultadoCliente.Guardado(cliente)
    override suspend fun actualizarCliente(cliente: Cliente): ResultadoCliente = ResultadoCliente.Guardado(cliente)
    override suspend fun registrarVenta(clienteId: Long?, fecha: Fecha, items: List<ItemVenta>): Long = error("No se usa")
    override suspend fun eliminarCliente(id: Long): ResultadoEliminacion {
        val n = ventas[id] ?: 0
        if (n > 0) return ResultadoEliminacion.ConOperaciones(n)
        datos = datos.filter { it.id != id }
        return ResultadoEliminacion.Eliminado
    }
}

@OptIn(ExperimentalTestApi::class)
class ContactosDialogosUiTest {
    @get:Rule val compose = createComposeRule()

    // En un teléfono real el teclado y las hojas se animan: un toque inyectado mientras el botón aún se mueve cae
    // en su posición vieja y se pierde. Se espera a que su posición deje de cambiar y luego se toca de verdad.
    // [antesDeTocar] corre justo antes del toque, con el botón ya quieto (por ejemplo, para detener el reloj).
    private fun tocarQuieto(nodo: SemanticsNodeInteraction, antesDeTocar: () -> Unit = {}) {
        nodo.performScrollTo()
        var antes = nodo.fetchSemanticsNode().boundsInRoot
        var quietas = 0
        val limite = System.currentTimeMillis() + 3_000
        while (quietas < 3 && System.currentTimeMillis() < limite) {
            Thread.sleep(100)
            compose.waitForIdle()
            val ahora = nodo.fetchSemanticsNode().boundsInRoot
            if (ahora == antes) quietas++ else { quietas = 0; antes = ahora }
        }
        antesDeTocar()
        nodo.performClick()
    }

    private fun abrir(vm: ContactosViewModel, escala: Float = 1f, ancho: Int? = null) {
        compose.setContent {
            val estado by vm.estado.collectAsState()
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, escala)) {
                CafesmartTheme {
                    Box(if (ancho != null) Modifier.width(ancho.dp) else Modifier) { ContactosScreen(estado, vm, {}) }
                }
            }
        }
        compose.waitUntil(5_000) { !vm.estado.value.cargando }
    }

    private fun editar(nombre: String) {
        compose.waitUntil(5_000) { compose.onAllNodesWithText(nombre).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(nombre).performScrollTo().performClick()
    }

    // Cambia el texto de un campo de la hoja y cierra el teclado. Al escribir, el teclado se pide pero aparece
    // tarde (en el Xiaomi, unos cientos de ms después): si sube mientras se toca un botón, la hoja se mueve entre
    // el "bajar" y el "subir" del dedo y el toque se pierde. Cerrarlo deja la hoja en una posición conocida.
    private fun cambiarTexto(actual: String, nuevo: String) {
        compose.onNode(hasSetTextAction() and hasText(actual)).performTextReplacement(nuevo)
        closeSoftKeyboard()
        compose.waitForIdle()
    }

    private fun pedirEliminar(singular: String) =
        compose.onNodeWithText("Eliminar $singular").performScrollTo().performClick()

    /** Relación de contraste WCAG entre el color más frecuente del botón (su fondo) y el más distinto (su texto). */
    private fun contraste(tag: String): Double {
        val mapa = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
        val cuenta = HashMap<Color, Int>()
        for (x in 0 until mapa.width) for (y in 0 until mapa.height) cuenta.merge(mapa[x, y], 1, Int::plus)
        val fondo = cuenta.maxByOrNull { it.value }!!.key
        return cuenta.keys.maxOf { relacion(fondo, it) }
    }

    private fun relacion(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return (maxOf(la, lb) / minOf(la, lb)).toDouble()
    }

    /** El fondo del diálogo con [titulo] es blanco, no el lila por defecto de Material 3. */
    private fun fondoDelDialogoBlanco(titulo: String) {
        val mapa = compose.onNode(isDialog() and hasAnyDescendant(hasText(titulo))).captureToImage().toPixelMap()
        val cuenta = HashMap<Color, Int>()
        for (x in 0 until mapa.width) for (y in 0 until mapa.height) cuenta.merge(mapa[x, y], 1, Int::plus)
        val fondo = cuenta.maxByOrNull { it.value }!!.key
        assertTrue("El fondo del diálogo es $fondo y no blanco", fondo.red > 0.98f && fondo.green > 0.98f && fondo.blue > 0.98f)
    }

    private fun accionesLegibles(vararg tags: String) = tags.forEach { tag ->
        compose.onNodeWithTag(tag).assertIsDisplayed().assertHasClickAction()
        val c = contraste(tag)
        assertTrue("«$tag» tiene contraste $c (mínimo 4,5)", c >= 4.5)
        assertTrue("«$tag» mide menos de 48 dp de alto", compose.onNodeWithTag(tag).fetchSemanticsNode().size.height >=
            with(compose.density) { 48.dp.roundToPx() } - 1)
    }

    // CON-V01 y CON-V03
    @Test fun eliminarProductorMuestraMensajeBreveYCancelarLoConserva() {
        val repo = Productores(emptyMap())
        val vm = ContactosViewModel(repo)
        abrir(vm)
        editar("Luis Rojas")
        pedirEliminar("productor")
        compose.onNodeWithText("¿Eliminar productor?").assertIsDisplayed()
        compose.onNodeWithText("Se eliminará de tus contactos. Esta acción no se puede deshacer.").assertIsDisplayed()
        // El nombre aparece en el diálogo como dato secundario.
        compose.onNode(hasText("Luis Rojas") and hasAnyAncestor(isDialog() and hasAnyDescendant(hasText("¿Eliminar productor?"))),
            useUnmergedTree = true).assertExists()
        fondoDelDialogoBlanco("¿Eliminar productor?")
        accionesLegibles("contacto_eliminar_cancelar", "contacto_eliminar_confirmar")
        compose.onNodeWithTag("contacto_eliminar_cancelar").performClick()
        compose.onNodeWithText("¿Eliminar productor?").assertDoesNotExist()
        assertEquals(3, repo.datos.size)
        // Sigue abierta la edición del mismo contacto.
        compose.onNodeWithText("Eliminar productor").assertExists()
    }

    // CON-V02 y eliminación real sin historial
    @Test fun eliminarClienteSinVentasLoQuita() {
        val clientes = Clientes(emptyMap())
        val vm = ContactosViewModel(Productores(emptyMap()), clientes)
        abrir(vm)
        compose.onNodeWithText("Clientes").performClick()
        compose.waitUntil(5_000) { vm.estado.value.tipo == TipoContacto.CLIENTES && !vm.estado.value.cargando }
        editar("Trilladora Sur")
        pedirEliminar("cliente")
        compose.onNodeWithText("¿Eliminar cliente?").assertIsDisplayed()
        compose.onNodeWithText("Se eliminará de tus contactos. Esta acción no se puede deshacer.").assertIsDisplayed()
        accionesLegibles("contacto_eliminar_cancelar", "contacto_eliminar_confirmar")
        compose.onNodeWithTag("contacto_eliminar_confirmar").performClick()
        compose.waitUntil(5_000) { clientes.datos.size == 1 }
        compose.onNodeWithText("Trilladora Sur").assertDoesNotExist()
    }

    // CON-V04, CON-V06 y CON-V10 (plural)
    @Test fun productorConHistorialNoSeEliminaYEntendidoCierra() {
        val repo = Productores(mapOf(1L to 2))
        val vm = ContactosViewModel(repo)
        abrir(vm)
        editar("Ana Pérez")
        pedirEliminar("productor")
        compose.onNodeWithTag("contacto_eliminar_confirmar").performClick()
        compose.waitUntil(5_000) { vm.estado.value.avisoEliminar != null }
        compose.onNodeWithText("No se puede eliminar").assertIsDisplayed()
        compose.onNodeWithText("Este productor tiene 2 compras registradas. Su historial está protegido.").assertIsDisplayed()
        fondoDelDialogoBlanco("No se puede eliminar")
        accionesLegibles("contacto_entendido")
        compose.onNodeWithTag("contacto_entendido").performClick()
        compose.onNodeWithText("No se puede eliminar").assertDoesNotExist()
        assertEquals(3, repo.datos.size)
    }

    // CON-V05 y CON-V09 (singular)
    @Test fun clienteConUnaVentaNoSeEliminaYDiceSingular() {
        val clientes = Clientes(mapOf(1L to 1))
        val vm = ContactosViewModel(Productores(emptyMap()), clientes)
        abrir(vm)
        compose.onNodeWithText("Clientes").performClick()
        compose.waitUntil(5_000) { vm.estado.value.tipo == TipoContacto.CLIENTES && !vm.estado.value.cargando }
        editar("Lucía Rojas")
        pedirEliminar("cliente")
        compose.onNodeWithTag("contacto_eliminar_confirmar").performClick()
        compose.waitUntil(5_000) { vm.estado.value.avisoEliminar != null }
        compose.onNodeWithText("Este cliente tiene 1 venta registrada. Su historial está protegido.").assertIsDisplayed()
        compose.onNodeWithTag("contacto_entendido").performClick()
        assertEquals(2, clientes.datos.size)
    }

    // CON-V07, CON-V08 y CON-V15
    @Test fun descartarConLaXSeguirEditandoConservaYDescartarNoGuarda() {
        val repo = Productores(emptyMap())
        val vm = ContactosViewModel(repo)
        abrir(vm)
        editar("Ana Pérez")
        cambiarTexto("Ana Pérez", "Ana Cambiada")
        tocarQuieto(compose.onNodeWithContentDescription("Cerrar"))
        compose.onNodeWithText("¿Descartar cambios?").assertIsDisplayed()
        compose.onNodeWithText("Perderás los cambios que no hayas guardado.").assertIsDisplayed()
        fondoDelDialogoBlanco("¿Descartar cambios?")
        accionesLegibles("contacto_seguir_editando", "contacto_descartar")
        compose.onNodeWithTag("contacto_seguir_editando").performClick()
        compose.onNode(hasSetTextAction() and hasText("Ana Cambiada")).assertExists()
        // El diálogo se cierra con animación: el segundo toque a Cerrar debe llegar a la hoja, no al diálogo saliente.
        compose.waitUntilDoesNotExist(hasText("¿Descartar cambios?"), 3_000)
        tocarQuieto(compose.onNodeWithContentDescription("Cerrar"))
        compose.waitUntilExactlyOneExists(hasTestTag("contacto_descartar"), 3_000)
        compose.onNodeWithTag("contacto_descartar").performClick()
        compose.onNodeWithContentDescription("Cerrar").assertDoesNotExist()
        assertEquals("Ana Pérez", repo.datos.first().nombre)
    }

    // CON-V11: letra 2,0 — las dos acciones siguen completas y legibles (se apilan si no caben).
    @Test fun letraGrandeMantieneLasAccionesLegibles() {
        val vm = ContactosViewModel(Productores(emptyMap()))
        abrir(vm, escala = 2f)
        editar("Luis Rojas")
        pedirEliminar("productor")
        accionesLegibles("contacto_eliminar_cancelar", "contacto_eliminar_confirmar")
        compose.onNodeWithText("Cancelar").assertIsDisplayed()
        compose.onNodeWithText("Eliminar").assertIsDisplayed()
    }

    // CON-V12: pantalla de 320 dp con la letra del teléfono (1,1).
    @Test fun pantallaPequenaMuestraElDialogoCompleto() {
        val vm = ContactosViewModel(Productores(emptyMap()))
        abrir(vm, escala = 1.1f, ancho = 320)
        editar("Luis Rojas")
        cambiarTexto("Luis Rojas", "Luis Cambiado")
        tocarQuieto(compose.onNodeWithContentDescription("Cerrar"))
        accionesLegibles("contacto_seguir_editando", "contacto_descartar")
        compose.onNodeWithText("Seguir editando").assertIsDisplayed()
        compose.onNodeWithText("Descartar").assertIsDisplayed()
    }

    // CON-V13 y CON-V14: mensajes por campo que hablan del contacto.
    @Test fun nombreInvalidoMuestraMensajeDelContacto() {
        val vm = ContactosViewModel(Productores(emptyMap()), Clientes(emptyMap()))
        abrir(vm)
        compose.onNodeWithText("Agregar productor").performClick()
        compose.onNodeWithText("Guardar productor").performScrollTo().performClick()
        compose.onNodeWithText("Ingresa el nombre del productor.").assertExists()
        compose.onNodeWithText("Escribe tu nombre y apellido.").assertDoesNotExist()
        compose.onNodeWithContentDescription("Cerrar").performScrollTo().performClick()
        compose.onNodeWithText("Clientes").performClick()
        compose.waitUntil(5_000) { vm.estado.value.tipo == TipoContacto.CLIENTES && !vm.estado.value.cargando }
        compose.onNodeWithText("Agregar cliente").performClick()
        compose.onNodeWithText("Guardar cliente").performScrollTo().performClick()
        compose.onNodeWithText("Ingresa el nombre del cliente.").assertExists()
    }

    // CON-M15: el aviso verde se ve en la lista después de cerrar la hoja, con el contacto ya actualizado.
    @Test fun actualizarMuestraElAvisoEnLaListaTrasCerrarLaHoja() {
        val repo = Productores(emptyMap())
        val vm = ContactosViewModel(repo)
        abrir(vm)
        editar("Luis Rojas")
        cambiarTexto("Luis Rojas", "Luis Rojas Gil")
        // Igual que en el caso de error: el aviso verde dura 2,5 s en el reloj de Compose, que avanza rápido mientras
        // la hoja se cierra. Se detiene el reloj al tocar y se revisa el aviso en un momento conocido.
        tocarQuieto(compose.onNodeWithText("Guardar productor")) { compose.mainClock.autoAdvance = false }
        compose.waitUntil(5_000) { repo.intentosDeActualizar > 0 }
        compose.waitUntil(5_000) { vm.estado.value.aviso != null }
        assertEquals(TipoAviso.EXITO, vm.estado.value.aviso?.tipo)
        compose.mainClock.advanceTimeBy(1_000) // la hoja termina de cerrarse y entra el aviso; falta 1,5 s
        compose.onNodeWithContentDescription("Cerrar").assertDoesNotExist()
        compose.onNodeWithText("Productor actualizado correctamente").assertIsDisplayed()
        compose.onNodeWithText("Luis Rojas Gil").assertIsDisplayed()
        assertEquals("Luis Rojas Gil", repo.datos.first { it.id == 2L }.nombre)
        assertEquals(1, repo.intentosDeActualizar)
        // Pasados los 2,5 s el aviso se va solo y la lista sigue con el nombre nuevo.
        compose.mainClock.advanceTimeBy(2_500)
        compose.waitUntil(5_000) { vm.estado.value.aviso == null }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithText("Luis Rojas Gil").assertIsDisplayed()
    }

    // CON-M08 y CON-M14: el error sale dentro de la hoja (sin cerrarla) y se lee con letra 1,5.
    @Test fun errorAlActualizarSeVeEnLaHojaYConservaLosDatos() {
        val repo = Productores(emptyMap()).apply { fallarAlGuardar = true }
        val vm = ContactosViewModel(repo)
        abrir(vm, escala = 1.5f)
        editar("Luis Rojas")
        cambiarTexto("Luis Rojas", "Luis Rojas Gil")
        // El aviso rojo dura 4 s en el reloj de Compose. Ese reloj avanza solo y rápido mientras hay animaciones
        // (la hoja, el teclado), así que el aviso podía aparecer y ocultarse antes de que la prueba lo mirara.
        // Se detiene el reloj justo antes de tocar y se avanza a mano: el aviso se revisa en un momento conocido.
        tocarQuieto(compose.onNodeWithText("Guardar productor")) { compose.mainClock.autoAdvance = false }
        compose.waitUntil(5_000) { repo.intentosDeActualizar > 0 }
        compose.waitUntil(5_000) { vm.estado.value.aviso != null }
        assertEquals(TipoAviso.ERROR, vm.estado.value.aviso?.tipo)
        compose.mainClock.advanceTimeBy(1_000) // entra el aviso; faltan 3 s para que se oculte
        compose.onNodeWithText("No se pudo actualizar el productor. Inténtalo nuevamente").assertIsDisplayed()
        compose.onNodeWithContentDescription("Cerrar").assertExists()
        compose.onNode(hasSetTextAction() and hasText("Luis Rojas Gil")).assertExists()
        assertEquals("Luis Rojas", repo.datos.first { it.id == 2L }.nombre)
        assertEquals(1, repo.intentosDeActualizar)
        // Pasados los 4 s el aviso se va solo, pero la hoja sigue abierta con lo escrito para reintentar.
        compose.mainClock.advanceTimeBy(4_000)
        compose.waitUntil(5_000) { vm.estado.value.aviso == null }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Cerrar").assertExists()
        compose.onNode(hasSetTextAction() and hasText("Luis Rojas Gil")).assertExists()
    }

    // Descartar a la izquierda y Seguir editando a la derecha, en una sola fila, con la letra del Xiaomi (1,1, 375 dp).
    @Test fun descartarYSeguirEditandoEnUnaFila() {
        val vm = ContactosViewModel(Productores(emptyMap()))
        abrir(vm, escala = 1.1f, ancho = 375)
        editar("Luis Rojas")
        cambiarTexto("Luis Rojas", "Luis Cambiado")
        tocarQuieto(compose.onNodeWithContentDescription("Cerrar"))
        val d = compose.onNodeWithTag("contacto_descartar").fetchSemanticsNode().boundsInRoot
        val s = compose.onNodeWithTag("contacto_seguir_editando").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertEquals("Deben ir en la misma fila", d.center.y, s.center.y, 2f)
        org.junit.Assert.assertTrue("Descartar debe ir a la izquierda", d.right <= s.left)
        accionesLegibles("contacto_seguir_editando", "contacto_descartar")
    }

    // Pedir la otra pestaña con cambios sin guardar muestra «¿Descartar cambios?»: Seguir editando conserva todo y
    // Descartar cierra la hoja y cambia de pestaña. (Con la hoja abierta las pestañas quedan detrás del velo; la
    // petición se hace al ViewModel, que es quien decide.)
    @Test fun pedirOtraPestanaConCambiosPreguntaAntesDeDescartar() {
        val vm = ContactosViewModel(Productores(emptyMap()), Clientes(emptyMap()))
        abrir(vm, escala = 1.1f, ancho = 375)
        editar("Luis Rojas")
        cambiarTexto("Luis Rojas", "Luis Cambiado")
        compose.runOnIdle { vm.elegirTipo(TipoContacto.CLIENTES) }
        compose.onNodeWithText("¿Descartar cambios?").assertIsDisplayed()
        compose.onNodeWithTag("contacto_seguir_editando").performClick()
        compose.onNode(hasSetTextAction() and hasText("Luis Cambiado")).assertExists()
        compose.runOnIdle { assertEquals(TipoContacto.PRODUCTORES, vm.estado.value.tipo) }

        compose.runOnIdle { vm.elegirTipo(TipoContacto.CLIENTES) }
        compose.onNodeWithTag("contacto_descartar").performClick()
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(TipoContacto.CLIENTES, vm.estado.value.tipo)
            assertTrue(vm.estado.value.enEdicion == null && !vm.estado.value.creando)
        }
        compose.onNodeWithText("¿Descartar cambios?").assertDoesNotExist()
    }
}
