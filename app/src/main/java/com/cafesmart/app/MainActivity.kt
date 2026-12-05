package com.cafesmart.app

import android.content.Intent
import android.os.Bundle
import com.cafesmart.app.data.recordatorios.leerSubloteDelAviso
import com.cafesmart.app.data.limites.AlmacenLimitesPreferencias
import com.cafesmart.app.data.limites.ConfiguracionLimites
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.cafesmart.app.data.local.CuentaLocal
import com.cafesmart.app.data.session.FirebaseSessionGateway
import com.cafesmart.app.navigation.AppNavHost
import com.cafesmart.app.ui.components.AvisoModoDemostracion
import com.cafesmart.app.ui.theme.CafesmartTheme
import androidx.compose.foundation.layout.Column

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // El manifiesto abre con Theme.Cafesmart.Arranque (ventana azul oscuro, sin blanco antes del Splash);
        // antes de dibujar se vuelve al tema de siempre.
        setTheme(R.style.Theme_Cafesmart)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Cada cuenta (uid de Firebase) tiene su propia base Room y sus propios límites: ver CuentaLocal.
        CuentaLocal.uidActual = { FirebaseSessionGateway.usuarioActual()?.uid }
        // Límites de entrada de la cuenta con sesión (o los predeterminados). Al cambiar de cuenta los recarga AppNavHost.
        ConfiguracionLimites(AlmacenLimitesPreferencias(applicationContext, CuentaLocal.uidActual())).cargar()
        // Los datos de ejemplo ya no se cargan al abrir: solo con el modo demostración (-PcafeSmartDemo=true),
        // después de iniciar sesión y en una base aparte (AppNavHost llama a cargarDemoSiCorresponde).
        // Solo en un arranque nuevo: al girar la pantalla no se vuelve a abrir el sublote.
        if (savedInstanceState == null) leerSubloteDelAviso(intent)
        setContent {
            CafesmartTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    // padding aplica el espacio de las barras del sistema y consumeWindowInsets avisa a las
                    // pantallas que ya está aplicado. Sin consumirlo, cada Scaffold o safeDrawing interno
                    // lo sumaba otra vez y quedaba un hueco grande arriba y abajo.
                    Column(
                        Modifier
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        // Solo en la variante de demostración: deja claro que los datos son ficticios.
                        if (CuentaLocal.demo) AvisoModoDemostracion()
                        AppNavHost(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    // Se tocó el aviso con la app ya abierta.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        leerSubloteDelAviso(intent)
    }
}
