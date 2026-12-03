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
import androidx.lifecycle.lifecycleScope
import com.cafesmart.app.data.seed.cargarSemillaSiEsPrimeraVez
import com.cafesmart.app.navigation.AppNavHost
import com.cafesmart.app.ui.theme.CafesmartTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Solo en un arranque nuevo: al girar la pantalla no se vuelve a abrir el sublote.
        if (savedInstanceState == null) leerSubloteDelAviso(intent)
        // Límites de entrada que el usuario guardó en Ajustes (o los predeterminados). Lectura corta de SharedPreferences.
        ConfiguracionLimites(AlmacenLimitesPreferencias(applicationContext)).cargar()
        // Datos de ejemplo para demos: solo en debug y solo la primera vez. En release la función no hace nada.
        lifecycleScope.launch { cargarSemillaSiEsPrimeraVez(applicationContext) }
        setContent {
            CafesmartTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    // padding aplica el espacio de las barras del sistema y consumeWindowInsets avisa a las
                    // pantallas que ya está aplicado. Sin consumirlo, cada Scaffold o safeDrawing interno
                    // lo sumaba otra vez y quedaba un hueco grande arriba y abajo.
                    AppNavHost(
                        modifier = Modifier
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    )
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
