package com.cafesmart.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.cafesmart.app.ui.theme.SurfaceScreen

/**
 * Esqueleto de un paso de Compras o Ventas: el [contenido] ocupa todo el alto que sobra y se desplaza, y el [pie]
 * (la barra de abajo) queda pegado al final en cualquier celular. Con [conTeclado], al salir el teclado la pantalla se
 * encoge para que no tape los campos ni el botón Continuar.
 */
@Composable
fun MarcoPasoConPie(
    modifier: Modifier = Modifier,
    conTeclado: Boolean = true,
    contenido: @Composable ColumnScope.() -> Unit,
    pie: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SurfaceScreen)
            .then(if (conTeclado) Modifier.imePadding() else Modifier)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            content = contenido
        )
        pie()
    }
}
