
package com.cafesmart.app.ui.home

// ============================================================
// IMPORTACIONES NECESARIAS
// ============================================================

// Componentes para fondos, bordes y acciones de clic

// Componentes para organizar los elementos
import androidx.compose.foundation.layout.*

// Permite crear contenido vertical desplazable
import androidx.compose.foundation.lazy.LazyColumn

// Formas utilizadas en los componentes

// Componentes de Material Design 3
import androidx.compose.material3.*

// Herramientas para manejar estados de Compose
import androidx.compose.runtime.*

// Permite alinear elementos

// Permite modificar la apariencia
import androidx.compose.ui.Modifier

// Permite recortar elementos con diferentes formas

// Herramientas para manejar colores y degradados
import androidx.compose.ui.graphics.Color

// Herramientas para accesibilidad

// Configuración de textos

// Permite visualizar la pantalla en Android Studio
import androidx.compose.ui.tooling.preview.Preview

// Unidades de medida
import androidx.compose.ui.unit.dp

// Componentes reutilizables de Café Smart
import com.cafesmart.app.ui.components.AppBottomBar

// Tema de la aplicación
import com.cafesmart.app.ui.theme.CafesmartTheme
import androidx.compose.ui.platform.testTag
import com.cafesmart.app.viewmodel.home.HomeUiState
import com.cafesmart.app.viewmodel.inventory.resumirInventario

// Permite redondear números decimales


// ============================================================
// 1. COLORES UTILIZADOS EN LA PANTALLA
// ============================================================

/**
 * Estos colores definen la apariencia de Home.
 *
 * private significa que solamente pueden
 * utilizarse dentro de este archivo.
 */

// Azul principal de la aplicación
internal val Azul = Color(0xFF2458D3)

// Azul utilizado para textos y botones destacados
internal val AzulOscuro = Color(0xFF203D91)

// Azul claro para el degradado del encabezado
internal val AzulClaro = Color(0xFF3889F8)

// Fondo general de la pantalla
private val Fondo = Color(0xFFF3F5FB)

// Color principal de los textos
internal val Texto = Color(0xFF1D293F)

// Color secundario de los textos
internal val Gris = Color(0xFF62738D)

// Color utilizado para estados positivos
internal val Verde = Color(0xFF008767)

// Color de los bordes
internal val Borde = Color(0xFFE5EBF3)


// ============================================================
// 2. DATOS
// ============================================================

// Ya no hay sublotes inventados: Inicio recibe HomeUiState (viewmodel/home/HomeViewModel.kt), armado con los
// datos Room de la cuenta activa y con las mismas reglas que Inventario (resumirInventario).


// ============================================================
// 4. PANTALLA PRINCIPAL HOME
// ============================================================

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


    // ========================================================
    // 5. ESTADO DE LA NAVEGACIÓN INFERIOR
    // ========================================================

    // Home es siempre la pestaña "inicio": las demás pestañas abren otras rutas
    // del NavHost, así que la barra no guarda una selección propia.
    val seccionSeleccionada = "inicio"


    // ========================================================
    // 6. ESTRUCTURA GENERAL DE LA PANTALLA
    // ========================================================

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

        // Color de fondo
        containerColor = Fondo,


        // ====================================================
        // 7. BARRA DE NAVEGACIÓN INFERIOR
        // ====================================================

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


        // ====================================================
        // 8. CONTENIDO PRINCIPAL CON LAZYCOLUMN
        // ====================================================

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

                // Ocupa toda la pantalla
                .fillMaxSize()
                .testTag("inicio_lista")

                // Respeta el espacio del Scaffold
                .padding(innerPadding),

            // Agrega espacio al final del contenido
            contentPadding = PaddingValues(
                bottom = 24.dp
            )

        ) {


            // =================================================
            // 9. ENCABEZADO DE BIENVENIDA
            // =================================================

            item(key = "encabezado") {

                EncabezadoInicio(

                    onSalir = onSalir,

                    onActualizar = onActualizar,

                    actualizando = estado.actualizando
                )
            }


            // =================================================
            // 10. RESUMEN DEL DÍA
            // =================================================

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


            // =================================================
            // 11. CAPACIDAD DE LA BODEGA
            // =================================================

            item(key = "bodega") {

                CapacidadBodega(

                    inventario = estado.inventario,

                    onAjustarBodega = onAjustarBodega
                )
            }


            // =================================================
            // 12. SUBLOTES MÁS ANTIGUOS
            // =================================================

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


// ============================================================
// 56. VISTA PREVIA PARA ANDROID STUDIO
// ============================================================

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
