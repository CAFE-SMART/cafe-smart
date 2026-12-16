package com.cafesmart.app.ui.sale

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertCountEquals
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.data.sale.NuevoCliente
import com.cafesmart.app.ui.screens.sale.SaleStep1Screen
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.purchase.conDocumento
import com.cafesmart.app.viewmodel.purchase.conNombre
import com.cafesmart.app.viewmodel.purchase.conTelefono
import com.cafesmart.app.viewmodel.sale.HojaNuevoCliente
import com.cafesmart.app.viewmodel.sale.CampoCliente
import com.cafesmart.app.viewmodel.sale.MENSAJE_REVISA_CAMPOS
import com.cafesmart.app.viewmodel.sale.SaleUiState
import org.junit.Before
import org.junit.Rule
import org.junit.Test

// "Cliente nuevo" de Ventas abre neutro (solo ayudas) y marca un campo en rojo solo al salir de el con un valor
// que no sirve, como "Productor nuevo" en Compras. Al corregirlo, el rojo se quita mientras se escribe.
class ClienteNuevoValidacionUiTest {
    @get:Rule val compose = createComposeRule()

    private val estado = mutableStateOf(
        SaleUiState(modo = ModoCliente.NUEVO, hojaNuevoCliente = HojaNuevoCliente(null, NuevoCliente()))
    )

    private fun campo(indice: Int) = compose.onAllNodes(hasSetTextAction())[indice]

    @Before fun abrir() {
        compose.setContent {
            CafesmartTheme {
                SaleStep1Screen(
                    estado = estado.value,
                    onModoChange = { modo -> estado.value = estado.value.copy(modo = modo, camposVisitados = emptySet()) },
                    onBusquedaChange = {},
                    onClienteClick = {},
                    onBusquedaListaChange = {},
                    onCerrarLista = {},
                    onEditarCliente = {},
                    onTipoEdicionChange = {},
                    onDocumentoEdicionChange = {},
                    onNombreEdicionChange = {},
                    onTelefonoEdicionChange = {},
                    onGuardarEdicion = {},
                    onCancelarEdicion = {},
                    onTipoDocumentoChange = {},
                    onDocumentoChange = { estado.value = estado.value.copy(nuevoCliente = estado.value.nuevoCliente.conDocumento(it)) },
                    onNombreChange = { estado.value = estado.value.copy(nuevoCliente = estado.value.nuevoCliente.conNombre(it)) },
                    onTelefonoChange = { estado.value = estado.value.copy(nuevoCliente = estado.value.nuevoCliente.conTelefono(it)) },
                    onContinuar = {},
                    onCancelarNuevo = {},
                    onCerrarNuevo = {},
                    onAceptarNuevo = { estado.value = estado.value.copy(camposVisitados = CampoCliente.entries.toSet()) },
                    onBack = {},
                    onSalirDeCampo = { estado.value = estado.value.copy(camposVisitados = estado.value.camposVisitados + it) },
                )
            }
        }
    }

    @Test fun alAbrir_todoNeutroConAyudasYContinuarActivo() {
        compose.onNodeWithText("Solo números: de 6 a 10.").assertExists()
        compose.onNodeWithText("10 números, empieza por 3.").assertExists()
        compose.onAllNodesWithText("Escribe el documento del cliente.").assertCountEquals(0)
        compose.onAllNodesWithText(MENSAJE_REVISA_CAMPOS).assertCountEquals(0)
        compose.onNodeWithText("Continuar").assertIsEnabled()
    }

    @Test fun mientrasSeEscribe_noHayError_yAlSalirSeMarca() {
        campo(0).performScrollTo().performClick()
        campo(0).performTextInput("123")
        compose.onAllNodesWithText("La cédula debe tener entre 6 y 10 números.").assertCountEquals(0)

        // Pasar al nombre saca el foco del documento.
        campo(1).performScrollTo().performClick()
        compose.onNodeWithText("La cédula debe tener entre 6 y 10 números.").assertExists()
        compose.onNodeWithText(MENSAJE_REVISA_CAMPOS).assertExists()
        // El nombre tiene el foco pero aun no se ha salido de el: sigue neutro.
        compose.onAllNodesWithText("Escribe el nombre del cliente.").assertCountEquals(0)
    }

    @Test fun alSalirDelDocumentoVacio_pideEscribirlo() {
        campo(0).performScrollTo().performClick()
        campo(1).performScrollTo().performClick()
        compose.onNodeWithText("Escribe el documento del cliente.").assertExists()
    }

    @Test fun alCorregir_elErrorSeQuitaYContinuarSeHabilita() {
        campo(0).performScrollTo().performClick()
        campo(0).performTextInput("123")
        campo(1).performScrollTo().performClick()
        compose.onNodeWithText("La cédula debe tener entre 6 y 10 números.").assertExists()

        campo(0).performScrollTo().performClick()
        campo(0).performTextInput("456")
        compose.onAllNodesWithText("La cédula debe tener entre 6 y 10 números.").assertCountEquals(0)

        campo(1).performScrollTo().performClick()
        campo(1).performTextInput("Juan Pérez")
        compose.onAllNodesWithText(MENSAJE_REVISA_CAMPOS).assertCountEquals(0)
        compose.onNodeWithText("Continuar").assertIsEnabled()
    }

    @Test fun alPulsarAceptarSinDatos_seMarcaLoQueFalta() {
        compose.onNodeWithText("Aceptar datos").performScrollTo().performClick()
        compose.onNodeWithText("Escribe el documento del cliente.").assertExists()
        compose.onNodeWithText("Escribe el nombre del cliente.").assertExists()
        compose.onNodeWithText(MENSAJE_REVISA_CAMPOS).assertExists()
    }
}
