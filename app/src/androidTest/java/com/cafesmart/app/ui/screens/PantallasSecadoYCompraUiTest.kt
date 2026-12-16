package com.cafesmart.app.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.purchase.CafeFormulario
import com.cafesmart.app.data.purchase.productorSinRegistrar
import com.cafesmart.app.data.sale.SubloteElegido
import com.cafesmart.app.data.secado.EnvioASecar
import com.cafesmart.app.data.secado.SecadoRepositoryEjemplo
import com.cafesmart.app.ui.screens.drying.SecadoStep2Screen
import com.cafesmart.app.ui.screens.drying.SecadoStep5Screen
import com.cafesmart.app.ui.screens.drying.SecadoStep6Screen
import com.cafesmart.app.ui.screens.purchase.PurchaseSuccessScreen
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.drying.CalidadSecada
import com.cafesmart.app.viewmodel.drying.FinalizarSecadoUiState
import com.cafesmart.app.viewmodel.drying.SecadoUiState
import com.cafesmart.app.viewmodel.drying.SecadosEnCursoUiState
import com.cafesmart.app.viewmodel.purchase.PurchaseUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

// Pantallas de Secado (pasos 2, 5 y 6) y la de compra registrada, que no tenían prueba de interfaz.
// Los datos salen del repositorio de ejemplo de la app (SecadoRepositoryEjemplo), no de la base del teléfono.
class PantallasSecadoYCompraUiTest {

    @get:Rule val compose = createComposeRule()

    private val hoy = Fecha(6, 6, 2026)

    // Un secado en curso de 1 kg de café verde, iniciado el 3 de junio.
    private fun secadoEnCurso(): Pair<SecadoRepositoryEjemplo, Long> {
        val repo = SecadoRepositoryEjemplo()
        val verde = runBlocking { repo.inventario() }.first { it.tipoCafe == TipoCafe.VERDE }
        val id = runBlocking { repo.iniciarSecado(Fecha(3, 6, 2026), listOf(EnvioASecar(verde.sublote.id, 1.0))) }.id
        return repo to id
    }

    @Test fun paso2MuestraElCafeElegidoYIniciaOCancela() {
        val inventario = runBlocking { SecadoRepositoryEjemplo().inventario() }
        val verdes = inventario.filter { it.tipoCafe == TipoCafe.VERDE }
        val acciones = mutableListOf<String>()
        compose.setContent {
            CafesmartTheme {
                SecadoStep2Screen(
                    estado = SecadoUiState(inventario = inventario, elegidos = verdes.map { SubloteElegido(it, it.sublote.pesoDisponibleKg) }),
                    onFechaChange = {}, onIniciar = { acciones += "iniciar" }, onCancelar = { acciones += "cancelar" }, onBack = {},
                )
            }
        }
        compose.onNodeWithText("Café a secar").assertIsDisplayed()
        // "Iniciar secado" es también el título del paso: se toca el botón, que es el que tiene acción de clic.
        compose.onAllNodes(hasText("Iniciar secado") and hasClickAction()).onFirst().performClick()
        compose.onNodeWithText("Cancelar").performClick()
        assertEquals(listOf("iniciar", "cancelar"), acciones)
    }

    @Test fun paso5PideLosKilosSecosYConfirma() {
        val (repo, id) = secadoEnCurso()
        val secados = runBlocking { repo.secadosEnCurso() }
        val tarjeta = SecadosEnCursoUiState(secados = secados, inventario = runBlocking { repo.inventario() }, hoy = hoy, elegidoId = id).tarjetaElegida
        val kilos = mutableListOf<Pair<Calidad, String>>()
        var gastos: Boolean? = null
        var confirmar = 0
        compose.setContent {
            CafesmartTheme {
                SecadoStep5Screen(
                    estado = FinalizarSecadoUiState(secado = secados.first { it.secado.id == id }, kilosBuena = "0.5", factorTexto = "92", hoy = hoy),
                    tarjeta = tarjeta,
                    onKilosChange = { c, t -> kilos += c to t }, onFactorChange = {}, onFechaChange = {},
                    onGastosChange = { gastos = it }, onConfirmar = { confirmar++ }, onBack = {},
                )
            }
        }
        compose.onNodeWithText("Finalizar secado").assertIsDisplayed()
        compose.onNodeWithText("Kilos secos por calidad").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Sí").performScrollTo().performClick()
        assertEquals(true, gastos)
        compose.onNodeWithText("Confirmar resultado").performClick()  // pie fijo, fuera del scroll
        assertEquals(1, confirmar)
    }

    @Test fun paso5SinSecadoEnCursoLoDiceYVuelve() {
        var atras = 0
        compose.setContent {
            CafesmartTheme {
                SecadoStep5Screen(FinalizarSecadoUiState(hoy = hoy), tarjeta = null, { _, _ -> }, {}, {}, {}, {}, onBack = { atras++ })
            }
        }
        compose.onNodeWithText("Este secado ya no está en curso.").assertIsDisplayed()
        compose.onNodeWithText("Volver").performClick()
        assertEquals(1, atras)
    }

    @Test fun paso6MuestraElResultadoYLosGastos() {
        val (repo, id) = secadoEnCurso()
        val resultado = runBlocking { repo.finalizarSecado(id, hoy, mapOf(Calidad.BUENA to 0.6, Calidad.MALA to 0.2), 92) }
        val acciones = mutableListOf<String>()
        compose.setContent {
            CafesmartTheme {
                SecadoStep6Screen(
                    estado = FinalizarSecadoUiState(resultado = resultado, calidadesSecadas = listOf(CalidadSecada(Calidad.BUENA, 0.6), CalidadSecada(Calidad.MALA, 0.2))),
                    onRegistrarNuevo = { acciones += "nuevo" }, onIrAInventario = { acciones += "inventario" },
                    gastosTexto = "$ 15.000",
                )
            }
        }
        compose.onNodeWithText("Secado registrado").assertIsDisplayed()
        compose.onNodeWithText("Verde a seco").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("$ 15.000").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Registrar nuevo secado").performClick()  // botones fijos abajo
        compose.onNodeWithText("Ir a inventario").performClick()
        assertEquals(listOf("nuevo", "inventario"), acciones)
    }

    @Test fun compraRegistradaMuestraElResumenYNavega() {
        val acciones = mutableListOf<String>()
        compose.setContent {
            CafesmartTheme {
                PurchaseSuccessScreen(
                    estado = PurchaseUiState(
                        compraRegistrada = true, productorDeLaCompra = productorSinRegistrar,
                        cafes = listOf(CafeFormulario(tipoCafe = "Verde", calidad = Calidad.BUENA, peso = "25", precio = "14000")),
                    ),
                    onRegistrarNueva = { acciones += "nueva" }, onIrAInventario = { acciones += "inventario" },
                )
            }
        }
        compose.onNodeWithText("Compra registrada").assertIsDisplayed()
        compose.onNodeWithText("La compra se guardó correctamente.").assertIsDisplayed()
        compose.onNodeWithText("Ir a inventario").performClick()  // botones fijos abajo
        compose.onNodeWithText("Registrar nueva compra").performClick()
        assertEquals(listOf("inventario", "nueva"), acciones)
    }
}
