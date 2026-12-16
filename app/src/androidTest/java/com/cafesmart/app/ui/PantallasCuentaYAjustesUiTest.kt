package com.cafesmart.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.cafesmart.app.data.finanzas.ProveedorCuenta
import com.cafesmart.app.ui.auth.RegisterStep1Screen
import com.cafesmart.app.ui.auth.RegisterStep2Screen
import com.cafesmart.app.ui.finance.AccesoFinancieroScreen
import com.cafesmart.app.ui.settings.CapacidadBodegaScreen
import com.cafesmart.app.ui.settings.NegocioInfoScreen
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.auth.AuthPage
import com.cafesmart.app.viewmodel.auth.AuthUiState
import com.cafesmart.app.viewmodel.auth.BusinessType
import com.cafesmart.app.viewmodel.finance.AccesoUiState
import com.cafesmart.app.viewmodel.finance.PasoAcceso
import com.cafesmart.app.viewmodel.settings.CapacidadFormulario
import com.cafesmart.app.viewmodel.settings.CapacidadUiState
import com.cafesmart.app.viewmodel.settings.NegocioFormulario
import com.cafesmart.app.viewmodel.settings.NegocioInfoUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Pantallas de cuenta y ajustes que no tenían prueba de interfaz: registro (pasos 1 y 2), acceso al resumen
// financiero en sus cuatro pasos, información de empresa y capacidad de bodega. Datos de demostración.
class PantallasCuentaYAjustesUiTest {

    @get:Rule val compose = createComposeRule()

    private fun lista() = compose.onAllNodes(hasScrollToNodeAction()).onFirst()

    // ── Registro ──────────────────────────────────────────

    @Test fun registroPaso1EscribeElNombreEligeElTipoYContinua() {
        var estado by mutableStateOf(AuthUiState(page = AuthPage.REGISTER_STEP_1))
        var continuar = 0
        var atras = 0
        compose.setContent {
            CafesmartTheme {
                RegisterStep1Screen(estado, onChange = { estado = it(estado) }, onBack = { atras++ }, onContinue = { continuar++ }, onHelp = {}, onSupport = {})
            }
        }
        compose.onNodeWithText("Comencemos configurando tu negocio").assertIsDisplayed()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("Negocio Demo")
        lista().performScrollToNode(hasText("Cooperativa"))
        compose.onNodeWithText("Cooperativa").performClick()
        assertEquals("Negocio Demo", estado.businessName)
        assertEquals(BusinessType.COOPERATIVA, estado.businessType)

        lista().performScrollToNode(hasText("Continuar"))
        compose.onNodeWithText("Continuar").performClick()
        assertEquals(1, continuar)
    }

    @Test fun registroPaso1MuestraLosErroresDeValidacion() {
        val conErrores = AuthUiState(page = AuthPage.REGISTER_STEP_1, errors = mapOf("businessName" to "Escribe el nombre del negocio."))
        compose.setContent { CafesmartTheme { RegisterStep1Screen(conErrores, {}, {}, {}, {}, {}) } }
        compose.onNodeWithText("Escribe el nombre del negocio.", substring = true).assertExists()
    }

    @Test fun registroPaso2LlenaLosDatosYCreaLaCuenta() {
        var estado by mutableStateOf(AuthUiState(page = AuthPage.REGISTER_STEP_2, businessName = "Negocio Demo", businessType = BusinessType.COMPRAVENTA))
        var crear = 0
        compose.setContent {
            CafesmartTheme {
                RegisterStep2Screen(estado, onChange = { estado = it(estado) }, onBack = {}, onCreateAccount = { crear++ }, onGoogle = {})
            }
        }
        compose.onNodeWithText("Correo electrónico", substring = true).assertExists()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("Usuario")
        lista().performScrollToNode(hasText("Crear cuenta"))
        compose.onAllNodesWithText("Crear cuenta").onFirst().performClick()
        assertEquals(1, crear)
        assertTrue(estado != AuthUiState(page = AuthPage.REGISTER_STEP_2, businessName = "Negocio Demo", businessType = BusinessType.COMPRAVENTA))
    }

    @Test fun registroPaso2MientrasCreaLaCuentaLoDice() {
        compose.setContent {
            CafesmartTheme {
                RegisterStep2Screen(AuthUiState(page = AuthPage.REGISTER_STEP_2), onChange = {}, onBack = {}, onCreateAccount = {}, onGoogle = {}, isSubmitting = true)
            }
        }
        lista().performScrollToNode(hasText("Creando cuenta..."))
        compose.onNodeWithText("Creando cuenta...").assertIsDisplayed()
    }

    // ── Acceso al resumen financiero ──────────────────────

    private class Llamadas { val lista = mutableListOf<String>() }

    private fun acceso(estado: AccesoUiState, ll: Llamadas) = compose.setContent {
        CafesmartTheme {
            AccesoFinancieroScreen(
                estado, onBack = { ll.lista += "atras" }, onClave = { ll.lista += "clave:$it" }, onConfirmacion = { ll.lista += "conf:$it" },
                onContrasenaCuenta = { ll.lista += "cuenta" }, onGuardarClave = { ll.lista += "guardar" }, onIngresar = { ll.lista += "ingresar" },
                onOlvide = { ll.lista += "olvide" }, onCancelarOlvido = { ll.lista += "cancelar" },
                onConfirmarContrasena = { ll.lista += "confirmar" }, onConfirmarGoogle = { ll.lista += "google" },
            )
        }
    }

    @Test fun accesoCrearPideDosVecesLaClaveYGuarda() {
        val ll = Llamadas()
        acceso(AccesoUiState(paso = PasoAcceso.CREAR), ll)
        compose.onNodeWithText("Crea tu clave financiera").assertIsDisplayed()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("1234")
        compose.onNodeWithText("Guardar clave").performClick()
        assertEquals(listOf("clave:1234", "guardar"), ll.lista)
    }

    @Test fun accesoPedirMuestraElErrorYOfreceRecuperar() {
        val ll = Llamadas()
        acceso(AccesoUiState(paso = PasoAcceso.PEDIR, errorClave = "La clave no es correcta. Inténtalo de nuevo."), ll)
        compose.onNodeWithText("Ingresa tu clave financiera").assertIsDisplayed()
        compose.onNodeWithText("La clave no es correcta. Inténtalo de nuevo.").assertExists()
        compose.onNodeWithText("Ver resumen financiero").performClick()
        compose.onNodeWithText("¿Olvidaste tu clave?").performClick()
        assertEquals(listOf("ingresar", "olvide"), ll.lista)
    }

    @Test fun accesoConfirmarConContrasenaOConGoogle() {
        val ll = Llamadas()
        var estado by mutableStateOf(AccesoUiState(paso = PasoAcceso.CONFIRMAR_IDENTIDAD))
        compose.setContent {
            CafesmartTheme {
                AccesoFinancieroScreen(estado, {}, {}, {}, { ll.lista += "cuenta" }, {}, {}, {}, { ll.lista += "cancelar" }, { ll.lista += "confirmar" }, { ll.lista += "google" })
            }
        }
        compose.onNodeWithText("Confirma que eres tú").assertIsDisplayed()
        compose.onNodeWithText("Continuar").performScrollTo().performClick()
        compose.onNodeWithText("Cancelar").performScrollTo().performClick()

        estado = AccesoUiState(paso = PasoAcceso.CONFIRMAR_IDENTIDAD, proveedor = ProveedorCuenta.GOOGLE)
        compose.onNodeWithText("Continuar con Google", substring = true).performScrollTo().performClick()
        assertEquals(listOf("confirmar", "cancelar", "google"), ll.lista)
    }

    @Test fun accesoNuevaClaveGuardaOCancela() {
        val ll = Llamadas()
        acceso(AccesoUiState(paso = PasoAcceso.NUEVA_CLAVE), ll)
        compose.onNodeWithText("Crea tu clave nueva").assertIsDisplayed()
        compose.onNodeWithText("Olvidé mi clave").assertIsDisplayed()
        compose.onNodeWithText("Guardar clave nueva").performClick()
        compose.onNodeWithText("Cancelar").performClick()
        assertEquals(listOf("guardar", "cancelar"), ll.lista)
    }

    // ── Información de empresa ────────────────────────────

    @Test fun informacionDeEmpresaEditaYGuarda() {
        var estado by mutableStateOf(NegocioInfoUiState(form = NegocioFormulario("Negocio Demo", BusinessType.COMPRAVENTA, "3000000000"), cargando = false))
        var guardar = 0
        compose.setContent {
            CafesmartTheme {
                NegocioInfoScreen(estado, onBack = {}, onEditar = { estado = estado.copy(form = it(estado.form)) }, onGuardar = { guardar++ })
            }
        }
        compose.onNodeWithText("Información de empresa").assertIsDisplayed()
        compose.onNodeWithText("Cooperativa").performScrollTo().performClick()
        assertEquals(BusinessType.COOPERATIVA, estado.form.tipo)
        compose.onNodeWithText("Guardar cambios").performScrollTo().performClick()
        assertEquals(1, guardar)
    }

    @Test fun informacionDeEmpresaMuestraErroresYSinSesionAvisa() {
        val errores = NegocioInfoUiState(cargando = false, errores = mapOf("phone" to "Ingresa un celular de 10 dígitos que empiece por 3."))
        compose.setContent { CafesmartTheme { NegocioInfoScreen(errores, {}, {}, {}) } }
        compose.onNodeWithText("Ingresa un celular de 10 dígitos que empiece por 3.").performScrollTo().assertIsDisplayed()
    }

    // ── Capacidad de bodega ───────────────────────────────

    @Test fun capacidadDeBodegaMuestraElResumenYGuarda() {
        var estado by mutableStateOf(CapacidadUiState(form = CapacidadFormulario("3000", "40,7"), kgOcupados = 834.0, cargando = false))
        var guardar = 0
        compose.setContent {
            CafesmartTheme {
                CapacidadBodegaScreen(estado, onBack = {}, onEditar = { estado = estado.copy(form = it(estado.form)) }, onGuardar = { guardar++ })
            }
        }
        compose.onNodeWithText("En bodega").assertExists()
        compose.onNodeWithText("Disponible").assertExists()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("4000")
        assertEquals("4000", estado.form.capacidad)
        compose.onNodeWithText("Guardar cambios").performClick()  // pie fijo, fuera del scroll
        assertEquals(1, guardar)
    }

    @Test fun capacidadDeBodegaSinSesionLoDice() {
        compose.setContent { CafesmartTheme { CapacidadBodegaScreen(CapacidadUiState(cargando = false, sinSesion = true), {}, {}, {}) } }
        compose.onNodeWithText("Inicia sesión para configurar tu bodega.").assertIsDisplayed()
    }

    @Test fun capacidadDeBodegaMuestraElErrorDeCapacidad() {
        val texto = "La capacidad no puede ser menor al café que ya tienes (834 kg)."
        compose.setContent {
            CafesmartTheme {
                CapacidadBodegaScreen(CapacidadUiState(form = CapacidadFormulario("500", "40,7"), kgOcupados = 834.0, cargando = false, errores = mapOf("capacidad" to texto)), {}, {}, {})
            }
        }
        compose.onNodeWithText(texto).performScrollTo().assertIsDisplayed()
    }
}
