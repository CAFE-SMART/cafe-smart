package com.cafesmart.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Devuelve una función que pide el permiso de notificaciones (Android 13+) si hace falta y responde con
 * true si la app puede mostrar avisos.
 */
@Composable
fun rememberPedirPermisoNotificaciones(): ((Boolean) -> Unit) -> Unit {
    val context = LocalContext.current
    var pendiente by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val respuesta by rememberUpdatedState(pendiente)
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        respuesta?.invoke(concedido && NotificationManagerCompat.from(context).areNotificationsEnabled())
        pendiente = null
    }
    return { alResponder ->
        val faltaPermiso = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (faltaPermiso) {
            pendiente = alResponder
            lanzador.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            alResponder(NotificationManagerCompat.from(context).areNotificationsEnabled())
        }
    }
}
