package com.cafesmart.app.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged

// Llama a [onSalir] cuando el foco sale de este campo despues de haber estado en el.
// Sirve para validar al salir: un campo que nunca se toco no avisa nada.
// Se pone en el modifier de AppTextField (su Column recibe el foco del campo de adentro).
fun Modifier.alSalirDelCampo(onSalir: () -> Unit): Modifier = composed {
    var tuvoFoco by remember { mutableStateOf(false) }
    onFocusChanged { foco ->
        if (foco.hasFocus) {
            tuvoFoco = true
        } else if (tuvoFoco) {
            tuvoFoco = false
            onSalir()
        }
    }
}
