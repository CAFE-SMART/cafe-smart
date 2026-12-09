package com.cafesmart.app.ui.screens.drying

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.cafesmart.app.data.sale.SubloteElegido
import com.cafesmart.app.data.secado.SecadoRepositoryEjemplo
import com.cafesmart.app.ui.components.BotonSuave
import com.cafesmart.app.ui.components.MarcoPantallaExito
import com.cafesmart.app.ui.components.ContinueButton
import com.cafesmart.app.ui.theme.CafesmartTheme
import com.cafesmart.app.viewmodel.drying.SecadoUiState
import kotlinx.coroutines.runBlocking

// Paso 3 de Secado: Secado iniciado. Circulo verde con chulito, resumen y los botones
// "Ver secados en curso" / "Ir a inventario".
// Vista (MVVM): no tiene logica ni estado propio. Es como la pantalla final de Compras y Ventas,
// pero con la fila de calidades del Figma, por eso no usa PantallaRegistroExitoso.
@Composable
fun SecadoStep3Screen(
    estado: SecadoUiState,
    onVerEnCurso: () -> Unit,
    onIrAInventario: () -> Unit,
    modifier: Modifier = Modifier
) {
    MarcoPantallaExito(
        modifier = modifier,
        contenido = {
            EncabezadoExitoSecado(titulo = "Secado iniciado", mensaje = "Cuando termine, registra el resultado.")
            ResumenDeSecado(
                calidades = estado.calidadesElegidas,
                sublotes = estado.sublotesElegidosTexto,
                fechaInicio = estado.fechaResumenTexto,
                etiquetaKg = "En secado",
                kg = estado.totalKgTexto
            )
        },
        botones = {
            ContinueButton(text = "Ver secados en curso", onClick = onVerEnCurso)
            BotonSuave(texto = "Ir a inventario", onClick = onIrAInventario)
        }
    )
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun Paso3Preview() {
    val inventario = runBlocking { SecadoRepositoryEjemplo().inventario() }
    val verdes = inventario.filter { it.tipoCafe.name == "VERDE" }
    CafesmartTheme {
        SecadoStep3Screen(
            estado = SecadoUiState(
                inventario = inventario,
                elegidos = verdes.map { SubloteElegido(it, it.sublote.pesoDisponibleKg) },
                secadoIniciado = true
            ),
            onVerEnCurso = {},
            onIrAInventario = {}
        )
    }
}
