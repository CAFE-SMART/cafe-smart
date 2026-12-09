
package com.cafesmart.app.ui.home

// Componentes para fondos, bordes y acciones de clic

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cafesmart.app.ui.components.AppBottomBar
import com.cafesmart.app.ui.theme.CafesmartTheme
import androidx.compose.ui.platform.testTag
import com.cafesmart.app.viewmodel.home.HomeUiState
import com.cafesmart.app.viewmodel.inventory.resumirInventario

// Permite redondear números decimales

/**
 * Estos colores definen la apariencia de Home.
 *
 * private significa que solamente pueden
 * utilizarse dentro de este archivo.
 */

// Azul principal de la aplicación
internal val InicioAzul = Color(0xFF2458D3)

// Azul utilizado para textos y botones destacados
internal val InicioAzulOscuro = Color(0xFF203D91)

// Azul claro para el degradado del encabezado
internal val InicioAzulClaro = Color(0xFF3889F8)

private val Fondo = Color(0xFFF3F5FB)

internal val InicioTexto = Color(0xFF1D293F)

internal val InicioGris = Color(0xFF62738D)

internal val InicioVerde = Color(0xFF008767)

internal val InicioBorde = Color(0xFFE5EBF3)

// Ya no hay sublotes inventados: Inicio recibe HomeUiState (viewmodel/home/HomeViewModel.kt), armado con los
// datos Room de la cuenta activa y con las mismas reglas que Inventario (resumirInventario).

/**
 * HomeScreen representa la pantalla de inicio
 * de la aplicación Café Smart.
 *
 * Incluye las siguientes secciones:
 *
 * - Encabezado de bienvenida.
 * - Resumen del día.
 * - Capacidad de la bodega.
 * - Sublotes más antiguos.
 * - Barra de navegación inferior.
 *
 * También permite ejecutar acciones
 * relacionadas con cada sección.
 *
 * IMPORTANTE:
 *
 * Los parámetros onSalir, onActualizar,
 * onRegistrarGasto y los demás son callbacks.
 *
 * Un callback es una función que se ejecuta
 * cuando el usuario realiza una acción.
 *
 * () -> Unit representa una función
 * que no recibe parámetros.
 *
 * (Int) -> Unit recibe un número entero.
 *
 * (String) -> Unit recibe un texto.
 *
 * = {} significa que, por defecto,
 * la función no realiza ninguna acción.
 */
@Composable
fun HomeScreen(

    // Datos de la cuenta (Room). Por defecto, una cuenta vacía y sin bodega configurada.
    estado: HomeUiState = HomeUiState(resumirInventario(emptyList(), 0.0), cargando = false),

    // Acción para salir
    onSalir: () -> Unit = {},

    // Acción para actualizar la información
    onActualizar: () -> Unit = {},

    // Acción para registrar un gasto
    onRegistrarGasto: () -> Unit = {},
    onVerGastos: () -> Unit = {},

    // Acción para ajustar la capacidad de bodega
    onAjustarBodega: () -> Unit = {},

    // Acción para consultar todos los sublotes
    onVerSublotes: () -> Unit = {},

    // Acción para abrir un sublote determinado
    onAbrirSublote: (Long) -> Unit = {},

    // "Reintentar" del estado de error
    onReintentar: () -> Unit = {},

    // Acción para navegar a otras pantallas
    onNavegar: (String) -> Unit = {}
) {

    // Home es siempre la pestaña "inicio": las demás pestañas abren otras rutas
    // del NavHost, así que la barra no guarda una selección propia.
    val seccionSeleccionada = "inicio"

    /**
     * Scaffold organiza los componentes
     * principales de la interfaz.
     *
     * Permite definir:
     *
     * - Color de fondo.
     * - Barra inferior.
     * - Contenido principal.
     */
    Scaffold(

        containerColor = Fondo,

        bottomBar = {

            /**
             * AppBottomBar es un componente
             * reutilizable del proyecto.
             *
             * Muestra las opciones de navegación
             * de la aplicación Café Smart.
             */
            AppBottomBar(

                // Ruta que está seleccionada
                selectedRoute = seccionSeleccionada,

                // Acción cuando se pulsa una opción
                onNavigate = { ruta ->

                    // Informa a la aplicación
                    // sobre la ruta seleccionada
                    onNavegar(ruta)
                }
            )
        }

    ) { innerPadding ->

        /**
         * LazyColumn organiza las diferentes
         * secciones verticalmente.
         *
         * A diferencia de Column con verticalScroll,
         * LazyColumn compone los elementos
         * cuando son necesarios.
         *
         * Esto facilita el desplazamiento
         * y permite ampliar la pantalla.
         *
         * innerPadding evita que el contenido
         * quede detrás de la barra inferior.
         *
         * item() agrega una sección a la lista.
         *
         * key identifica cada sección
         * mediante una clave estable.
         */
        LazyColumn(

            modifier = Modifier

                .fillMaxSize()
                .testTag("inicio_lista")

                // Respeta el espacio del Scaffold
                .padding(innerPadding),

            contentPadding = PaddingValues(
                bottom = 24.dp
            )

        ) {

            item(key = "encabezado") {

                EncabezadoInicio(

                    onSalir = onSalir,

                    onActualizar = onActualizar,

                    actualizando = estado.actualizando
                )
            }

            item(key = "resumen") {

                ResumenDelDia(

                    delDia = estado.delDia,
                    ventasHoy = estado.indicadores.ventas?.ventas,
                    kgVendidosHoy = estado.indicadores.ventas?.kgVendidos,

                    onRegistrarGasto = onRegistrarGasto,
                    onVerGastos = onVerGastos
                )
            }

            item(key = "movimientos_recientes") {
                MovimientosRecientesInicio(
                    estado = com.cafesmart.app.viewmodel.home.estadoMovimientosInicio(
                        estado.cargando, estado.error, estado.movimientos, estado.hoy,
                    ),
                    ventasConectadas = estado.indicadores.ventas != null,
                    onReintentar = onReintentar,
                )
            }

            item(key = "bodega") {

                CapacidadBodega(

                    inventario = estado.inventario,

                    onAjustarBodega = onAjustarBodega
                )
            }

            item(key = "sublotes") {

                SublotesAntiguos(

                    estado = estado,

                    onReintentar = onReintentar,

                    onVerSublotes = onVerSublotes,

                    onAbrirSublote = onAbrirSublote
                )
            }
        }
    }
}

/**
 * HomeScreenPreview permite visualizar
 * la pantalla principal directamente
 * en Android Studio.
 *
 * No necesita ejecutar MainActivity.
 *
 * Configuración:
 *
 * - Nombre: Inicio - Panel principal.
 * - Fondo visible.
 * - Ancho: 390 dp.
 * - Alto: 844 dp.
 *
 * CafesmartTheme aplica el tema
 * visual compartido del proyecto.
 */
@Preview(

    name = "Inicio - Panel principal",

    showBackground = true,

    widthDp = 390,

    heightDp = 844
)
@Composable
private fun HomeScreenPreview() {

    CafesmartTheme {

        HomeScreen()
    }
}
