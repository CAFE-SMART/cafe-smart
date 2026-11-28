package com.cafesmart.app.ui.screens.purchase

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.purchase.CafeFormulario
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.purchase.MENSAJE_PRECIO
import com.cafesmart.app.viewmodel.purchase.PurchaseUiState
import com.cafesmart.app.viewmodel.purchase.limpiarPrecio
import org.junit.Rule
import org.junit.Test

// Compras, paso 2: "$ 500" ya bloqueaba Continuar, pero el campo Precio no se marcaba en rojo como el Peso
// (el mínimo solo se revisa con 4 dígitos para no marcar error a mitad de un número). Ahora se marca al salir.
class PrecioCompraErrorUiTest {
    @get:Rule val compose = createComposeRule()

    private fun errorEnElPrecio() = compose.onNode(hasText(MENSAJE_PRECIO) and hasAnyAncestor(hasTestTag("compra_precio_1")))

    @Test fun precioBajoSeMarcaAlSalirYSeQuitaAlCorregir() {
        var estado by mutableStateOf(PurchaseUiState(paso = 2, cafes = listOf(CafeFormulario("Verde", Calidad.BUENA, "100", ""))))
        compose.setContent {
            CafesmartTheme {
                PurchaseStep2Screen(
                    estado = estado,
                    onTipoCafeChange = { _, _ -> }, onCalidadChange = { _, _ -> },
                    onPesoChange = { _, _ -> },
                    onPrecioChange = { _, t -> estado = estado.copy(cafes = listOf(estado.cafes[0].copy(precio = limpiarPrecio(t)))) },
                    onQuitarCafe = {}, onAbrirCafe = {}, onAgregarCafe = {}, onFechaChange = {}, onContinuar = {}, onBack = {},
                )
            }
        }
        val precio = compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("compra_precio_1")))
        val peso = compose.onNode(hasSetTextAction() and hasText("100"))
        precio.performClick()
        precio.performTextInput("500")
        // Mientras se escribe no hay error en el campo.
        errorEnElPrecio().assertDoesNotExist()
        peso.performClick()
        errorEnElPrecio().assertExists()
        // Al volver y corregir, el error desaparece.
        precio.performClick()
        precio.performTextReplacement("14000")
        peso.performClick()
        errorEnElPrecio().assertDoesNotExist()
    }
}
