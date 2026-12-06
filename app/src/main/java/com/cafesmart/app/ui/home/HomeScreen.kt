
package com.cafesmart.app.ui.home

// ============================================================
// IMPORTACIONES NECESARIAS
// ============================================================

// Componentes para fondos, bordes y acciones de clic
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable

// Componentes para organizar los elementos
import androidx.compose.foundation.layout.*

// Permite crear contenido vertical desplazable
import androidx.compose.foundation.lazy.LazyColumn

// Formas utilizadas en los componentes
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape

// Componentes de Material Design 3
import androidx.compose.material3.*

// Herramientas para manejar estados de Compose
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

// Permite alinear elementos
import androidx.compose.ui.Alignment

// Permite modificar la apariencia
import androidx.compose.ui.Modifier

// Permite recortar elementos con diferentes formas
import androidx.compose.ui.draw.clip

// Herramientas para manejar colores y degradados
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Herramientas para accesibilidad
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

// Configuración de textos
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow

// Permite visualizar la pantalla en Android Studio
import androidx.compose.ui.tooling.preview.Preview

// Unidades de medida
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Componentes reutilizables de Café Smart
import com.cafesmart.app.ui.components.AppBottomBar
import com.cafesmart.app.ui.components.CafeIcon

// Tema de la aplicación
import com.cafesmart.app.ui.theme.CafesmartTheme
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.viewmodel.home.ComprasDelDia
import com.cafesmart.app.viewmodel.home.HomeUiState
import com.cafesmart.app.viewmodel.home.SubloteInicio
import com.cafesmart.app.viewmodel.inventory.EstadoBodega
import com.cafesmart.app.viewmodel.inventory.ResumenInventario
import com.cafesmart.app.viewmodel.inventory.detallePeso
import com.cafesmart.app.viewmodel.inventory.formatoPorcentaje
import com.cafesmart.app.viewmodel.inventory.porcentajeVisible
import com.cafesmart.app.viewmodel.inventory.resumirInventario
import com.cafesmart.app.viewmodel.purchase.formatoKg

// Permite redondear números decimales
import kotlin.math.roundToInt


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
private val Azul = Color(0xFF2458D3)

// Azul utilizado para textos y botones destacados
private val AzulOscuro = Color(0xFF203D91)

// Azul claro para el degradado del encabezado
private val AzulClaro = Color(0xFF3889F8)

// Fondo general de la pantalla
private val Fondo = Color(0xFFF3F5FB)

// Color principal de los textos
private val Texto = Color(0xFF1D293F)

// Color secundario de los textos
private val Gris = Color(0xFF62738D)

// Color utilizado para estados positivos
private val Verde = Color(0xFF008767)

// Color de los bordes
private val Borde = Color(0xFFE5EBF3)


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
// 13. ENCABEZADO DE LA PANTALLA
// ============================================================

/**
 * EncabezadoInicio muestra:
 *
 * - Mensaje de bienvenida.
 * - Nombre de Café Smart.
 * - Botón de actualizar.
 * - Botón de salir.
 * - Indicador visual de conexión.
 *
 * Utiliza un fondo con degradado azul.
 */
@Composable
private fun EncabezadoInicio(

    onSalir: () -> Unit,

    onActualizar: () -> Unit,

    // true mientras se vuelve a leer Room: se ve un indicador y el botón no repite la lectura.
    actualizando: Boolean = false
) {

    // Organiza verticalmente el encabezado
    Column(

        modifier = Modifier

            // Ocupa todo el ancho
            .fillMaxWidth()

            // Redondea las esquinas inferiores
            .clip(

                RoundedCornerShape(

                    bottomStart = 22.dp,

                    bottomEnd = 22.dp
                )
            )

            // Aplica el degradado de colores
            .background(

                Brush.linearGradient(

                    listOf(
                        AzulOscuro,
                        AzulClaro,
                        Azul
                    )
                )
            )

            // Espacios internos del encabezado
            .padding(

                start = 16.dp,

                end = 16.dp,

                top = 30.dp,

                bottom = 22.dp
            )

    ) {


        // ====================================================
        // 14. FILA DE BIENVENIDA Y BOTONES
        // ====================================================

        Row(

            modifier = Modifier.fillMaxWidth(),

            verticalAlignment = Alignment.CenterVertically
        ) {


            // =================================================
            // 15. TEXTO DE BIENVENIDA
            // =================================================

            Column(

                /**
                 * weight(1f) permite ocupar
                 * el espacio disponible y dejar
                 * lugar para los botones.
                 */
                modifier = Modifier.weight(1f)
            ) {

                Text(

                    text = "Bienvenido a",

                    color = Color.White.copy(
                        alpha = 0.8f
                    ),

                    fontSize = 13.sp
                )

                Text(

                    text = "Café Smart",

                    color = Color.White,

                    fontSize = 23.sp,

                    fontWeight = FontWeight.Bold
                )
            }


            // =================================================
            // 16. BOTÓN ACTUALIZAR
            // =================================================

            /**
             * Permite solicitar la actualización
             * de la información del panel.
             *
             * La carga real de datos depende
             * de la función onActualizar.
             */
            Box(

                modifier = Modifier

                    // Tamaño del botón
                    .size(42.dp)

                    // Forma circular
                    .clip(CircleShape)

                    // Fondo semitransparente
                    .background(

                        Color.White.copy(
                            alpha = 0.17f
                        )
                    )

                    // Descripción para accesibilidad
                    .semantics {
                        contentDescription = if (actualizando) "Actualizando panel" else "Actualizar panel"
                    }

                    // Ejecuta la acción al pulsar (no mientras ya está actualizando)
                    .clickable(
                        enabled = !actualizando,
                        onClick = onActualizar
                    )
                    .testTag("inicio_actualizar"),

                contentAlignment = Alignment.Center
            ) {

                if (actualizando) {
                    CircularProgressIndicator(
                        color = Color.White, strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp).testTag("inicio_actualizando")
                    )
                } else {
                    // Ícono reutilizable del proyecto
                    CafeIcon(

                        name = "actualizar",

                        color = Color.White,

                        modifier = Modifier.size(23.dp)
                    )
                }
            }


            // Separación entre botones
            Spacer(
                modifier = Modifier.width(8.dp)
            )


            // =================================================
            // 17. BOTÓN SALIR
            // =================================================

            /**
             * Permite ejecutar la acción de salida.
             *
             * La navegación real se controla
             * mediante onSalir.
             */
            Button(

                onClick = onSalir,

                shape = RoundedCornerShape(12.dp),

                colors = ButtonDefaults.buttonColors(

                    containerColor = Color(0xFFFFE5E8)
                ),

                contentPadding = PaddingValues(

                    horizontal = 12.dp,

                    vertical = 8.dp
                )
            ) {

                CafeIcon(

                    name = "salir",

                    color = Color(0xFFDC2626),

                    modifier = Modifier.size(20.dp)
                )

                Spacer(
                    modifier = Modifier.width(6.dp)
                )

                Text(

                    text = "Salir",

                    color = Color(0xFFDC2626),

                    fontWeight = FontWeight.Bold
                )
            }
        }


        Spacer(
            modifier = Modifier.height(14.dp)
        )


        // ====================================================
        // 18. INDICADOR VISUAL DE CONEXIÓN
        // ====================================================

        /**
         * Muestra una etiqueta con el estado
         * de conexión a internet.
         *
         * IMPORTANTE:
         *
         * Actualmente es información de ejemplo.
         * No comprueba la conexión real del dispositivo.
         */
        Row(

            modifier = Modifier

                // Forma redondeada
                .clip(
                    RoundedCornerShape(30.dp)
                )

                // Fondo transparente
                .background(

                    Color.White.copy(
                        alpha = 0.15f
                    )
                )

                // Espacio interno
                .padding(

                    horizontal = 12.dp,

                    vertical = 7.dp
                ),

            verticalAlignment = Alignment.CenterVertically,

            horizontalArrangement =
                Arrangement.spacedBy(8.dp)
        ) {


            // ================================================
            // PUNTO VERDE
            // ================================================

            Box(

                modifier = Modifier

                    .size(8.dp)

                    .background(

                        Color(0xFF4ADE80),

                        CircleShape
                    )
            )


            // ================================================
            // TEXTO DE CONEXIÓN
            // ================================================

            Text(

                text = "Conectado a internet",

                color = Color.White,

                fontSize = 12.sp
            )
        }
    }
}


// ============================================================
// 19. TÍTULO REUTILIZABLE PARA LAS SECCIONES
// ============================================================

/**
 * TituloSeccion muestra el título
 * de una sección y una acción opcional.
 *
 * Se utiliza en:
 *
 * - Resumen del día.
 * - Capacidad en bodega.
 * - Sublotes más antiguos.
 *
 * Parámetros:
 *
 * titulo: nombre de la sección.
 * accion: texto que aparece a la derecha.
 * onAccion: función que se ejecuta al pulsar.
 *
 * Si onAccion es null, el elemento
 * funciona solamente como etiqueta.
 */
@Composable
private fun TituloSeccion(

    titulo: String,

    accion: String,

    onAccion: (() -> Unit)? = null
) {

    Row(

        modifier = Modifier.fillMaxWidth(),

        verticalAlignment = Alignment.CenterVertically
    ) {


        // ====================================================
        // 20. NOMBRE DE LA SECCIÓN
        // ====================================================

        Text(

            text = titulo,

            // Ocupa el espacio disponible
            modifier = Modifier.weight(1f),

            color = Texto,

            fontWeight = FontWeight.Bold,

            fontSize = 17.sp
        )

        Spacer(
            modifier = Modifier.width(8.dp)
        )


        // ====================================================
        // 21. ETIQUETA O BOTÓN DE ACCIÓN
        // ====================================================

        /**
         * Cuando onAccion tiene una función,
         * el elemento puede pulsarse.
         *
         * Cuando es null, solamente muestra
         * una etiqueta informativa.
         *
         * Esto evita crear botones que
         * aparentemente funcionan,
         * pero no ejecutan ninguna acción.
         */
        Box(

            modifier = Modifier

                .clip(
                    RoundedCornerShape(12.dp)
                )

                .background(
                    Color(0xFFDCEAFF)
                )

                .then(

                    onAccion?.let { accionReal ->

                        Modifier.clickable(
                            onClick = accionReal
                        )

                    } ?: Modifier
                )

                .padding(

                    horizontal = 12.dp,

                    vertical = 8.dp
                )
        ) {

            Text(

                text = accion,

                color = Azul,

                fontSize = 12.sp,

                fontWeight = FontWeight.SemiBold
            )
        }
    }
}


// ============================================================
// 22. RESUMEN DEL DÍA
// ============================================================

/**
 * ResumenDelDia muestra los indicadores
 * principales del negocio.
 *
 * Incluye:
 *
 * - Compras.
 * - Ventas.
 * - Kilogramos comprados.
 * - Productores.
 *
 * También incluye un botón
 * para registrar gastos.
 *
 * Actualmente utiliza datos de ejemplo.
 */
@Composable
private fun MovimientosRecientesInicio(
    estado: com.cafesmart.app.viewmodel.home.EstadoMovimientosInicio,
    ventasConectadas: Boolean,
    onReintentar: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp).testTag("inicio_movimientos")) {
        Text("Movimientos recientes", fontWeight = FontWeight.SemiBold, color = Texto, fontSize = 18.sp)
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Cuatro estados distintos: cargando, error, vacío y lista. Nunca se rellena con datos de ejemplo.
                when (estado) {
                    com.cafesmart.app.viewmodel.home.EstadoMovimientosInicio.Cargando -> CircularProgressIndicator(
                        Modifier.size(28.dp).testTag("movimientos_cargando"), color = Azul
                    )
                    is com.cafesmart.app.viewmodel.home.EstadoMovimientosInicio.Error -> {
                        Text(estado.mensaje, color = Texto)
                        TextButton(onClick = onReintentar, modifier = Modifier.testTag("movimientos_reintentar")) {
                            Text("Reintentar", color = Azul)
                        }
                    }
                    com.cafesmart.app.viewmodel.home.EstadoMovimientosInicio.Vacio -> {
                        Text(
                            com.cafesmart.app.viewmodel.home.TITULO_SIN_MOVIMIENTOS,
                            color = Texto, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("movimientos_vacio"),
                        )
                        Text(com.cafesmart.app.viewmodel.home.TEXTO_SIN_MOVIMIENTOS, color = Gris)
                    }
                    is com.cafesmart.app.viewmodel.home.EstadoMovimientosInicio.Lista -> {
                        // Sin movimientos de hoy se avisa, pero se siguen mostrando los anteriores.
                        if (estado.ningunoHoy) Text(
                            com.cafesmart.app.viewmodel.home.AVISO_SIN_MOVIMIENTOS_HOY,
                            color = Gris, fontSize = 13.sp, modifier = Modifier.testTag("movimientos_ninguno_hoy"),
                        )
                        estado.movimientos.forEach { movimiento ->
                            Column(Modifier.testTag("movimiento_inicio")) {
                                Text(movimiento.titulo, color = Texto, fontWeight = FontWeight.SemiBold)
                                Text("${movimiento.detalle} · ${movimiento.fecha.dia}/${movimiento.fecha.mes}/${movimiento.fecha.anio}", color = Gris)
                            }
                        }
                    }
                }
                if (!ventasConectadas && estado !is com.cafesmart.app.viewmodel.home.EstadoMovimientosInicio.Cargando) {
                    Text("Las ventas aparecerán cuando estén conectadas.", color = Gris, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun ResumenDelDia(

    delDia: ComprasDelDia,
    ventasHoy: Int?,
    // null = las ventas no están conectadas: se muestra "—", nunca un 0 inventado.
    kgVendidosHoy: Double?,

    onRegistrarGasto: () -> Unit,
    onVerGastos: () -> Unit
) {

    Column(

        modifier = Modifier.padding(

            start = 16.dp,

            end = 16.dp,

            top = 24.dp
        )
    ) {


        // ====================================================
        // 23. TÍTULO DEL RESUMEN
        // ====================================================

        TituloSeccion(

            titulo = "Resumen del día",

            // Es una etiqueta informativa
            accion = "Hoy"
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )


        // ====================================================
        // 24. TARJETA CONTENEDORA DEL RESUMEN
        // ====================================================

        Card(

            modifier = Modifier.fillMaxWidth(),

            shape = RoundedCornerShape(14.dp),

            colors = CardDefaults.cardColors(

                containerColor = Color.White
            )
        ) {

            Column(

                modifier = Modifier.padding(20.dp),

                verticalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {


                // ============================================
                // 25. PRIMERA FILA DE INDICADORES
                // ============================================

                /**
                 * Muestra las compras y ventas
                 * en dos tarjetas del mismo ancho.
                 */
                Row(

                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {


                    // ========================================
                    // COMPRAS
                    // ========================================

                    Box(
                        modifier = Modifier.weight(1f)
                    ) {

                        TarjetaResumen(

                            titulo = "Compras",

                            valor = delDia.compras.toString(),

                            icono = "compras",

                            fondoIcono = Color(0xFFDCEAFF),

                            colorIcono = Color(0xFF2563EB)
                        )
                    }


                    // ========================================
                    // VENTAS
                    // ========================================

                    Box(
                        modifier = Modifier.weight(1f)
                    ) {

                        TarjetaResumen(

                            titulo = "Ventas",

                            // Las ventas todavía no se guardan en Room: no hay un dato real que mostrar.
                            valor = ventasHoy?.toString() ?: "—",

                            icono = "ventas",

                            fondoIcono = Color(0xFFDCF9E8),

                            colorIcono = Color(0xFF16A34A)
                        )
                    }
                }


                // ============================================
                // 26. SEGUNDA FILA DE INDICADORES
                // ============================================

                /**
                 * Muestra kilogramos comprados
                 * y cantidad de productores.
                 */
                Row(

                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {


                    // ========================================
                    // KILOGRAMOS COMPRADOS
                    // ========================================

                    Box(
                        modifier = Modifier.weight(1f)
                    ) {

                        TarjetaResumen(

                            titulo = "Kg comprados",

                            valor = formatoKg(delDia.kgComprados),

                            icono = "balanza",

                            fondoIcono = Color(0xFFFFF0C8),

                            colorIcono = Color(0xFFE99000)
                        )
                    }


                    // ========================================
                    // KILOGRAMOS VENDIDOS (decisión de Amelia: reemplaza "Productores" de RF-G-55)
                    // ========================================

                    Box(
                        modifier = Modifier.weight(1f)
                    ) {

                        TarjetaResumen(

                            titulo = "Kg vendidos",

                            valor = kgVendidosHoy?.let { formatoKg(it) } ?: "—",

                            icono = "balanza",

                            fondoIcono = Color(0xFFEEE7FF),

                            colorIcono = Color(0xFF7C3AED)
                        )
                    }
                }


                // ============================================
                // 27. BOTÓN REGISTRAR GASTO
                // ============================================

                /**
                 * Ejecuta onRegistrarGasto.
                 *
                 * Su función real depende
                 * de la navegación de la aplicación.
                 */
                OutlinedButton(

                    onClick = onRegistrarGasto,

                    modifier = Modifier

                        .fillMaxWidth()

                        .height(48.dp),

                    shape = RoundedCornerShape(12.dp),

                    border = BorderStroke(

                        1.dp,

                        Color(0xFFB7D1FF)
                    )
                ) {

                    CafeIcon(

                        name = "recibo",

                        color = AzulOscuro,

                        modifier = Modifier.size(19.dp)
                    )

                    Spacer(
                        modifier = Modifier.width(8.dp)
                    )

                    Text(

                        text = "Registrar gasto",

                        color = AzulOscuro,

                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(onClick = onVerGastos, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Ver gastos", color = AzulOscuro, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}


// ============================================================
// 28. TARJETA INDIVIDUAL DE RESUMEN
// ============================================================

/**
 * TarjetaResumen es un componente reutilizable.
 *
 * Se utiliza para mostrar los cuatro
 * indicadores del resumen del día.
 *
 * Recibe:
 *
 * titulo: nombre del indicador.
 * valor: cantidad que debe mostrar.
 * icono: nombre del ícono.
 * fondoIcono: fondo del ícono.
 * colorIcono: color del ícono.
 */
@Composable
private fun TarjetaResumen(
    titulo: String,
    valor: String,
    icono: String,
    fondoIcono: Color,
    colorIcono: Color
) {
    val marco = Modifier
        .fillMaxWidth()
        // Altura mínima
        .heightIn(min = 68.dp)
        // Borde de la tarjeta
        .border(
            width = 1.dp,
            color = Borde,
            shape = RoundedCornerShape(12.dp)
        )
        // Espacio interno
        .padding(10.dp)

    // ====================================================
    // 29. ÍCONO DEL INDICADOR
    // ====================================================
    val iconoIndicador: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(fondoIcono),
            contentAlignment = Alignment.Center
        ) {
            CafeIcon(
                name = icono,
                color = colorIcono,
                modifier = Modifier.size(23.dp)
            )
        }
    }

    // ====================================================
    // 30. INFORMACIÓN DEL INDICADOR
    // ====================================================
    val informacion: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier = modifier) {
            // Nombre del indicador: máximo dos líneas; si aun así no cabe, puntos suspensivos.
            Text(
                text = titulo,
                color = Gris,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            // Valor del indicador
            Text(
                text = valor,
                color = Texto,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }

    // Si la etiqueta más larga de la grilla no cabe en una línea junto al ícono (pantalla pequeña o letra aumentada
    // en Ajustes del teléfono), el ícono va encima del texto. Las cuatro tarjetas miden la misma etiqueta, así que
    // cambian juntas y quedan alineadas: antes, con la letra a 1,1 y 375 dp, "Kg comprados" bajaba a dos líneas y
    // su tarjeta quedaba más alta que "Kg vendidos". En un celular común con la letra normal se ve igual que antes.
    val medidor = rememberTextMeasurer()
    val estiloEtiqueta = LocalTextStyle.current.merge(TextStyle(fontSize = 11.sp, lineHeight = 13.sp))
    val densidad = LocalDensity.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val anchoEtiqueta = with(densidad) {
            medidor.measure(ETIQUETA_INDICADOR_MAS_LARGA, estiloEtiqueta).size.width.toDp()
        }
        // Lo que queda junto al ícono: tarjeta − relleno (2 × 10) − ícono (36) − separación (8).
        val angosta = anchoEtiqueta > maxWidth - 64.dp
        if (angosta) {
            Column(
                modifier = marco,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                iconoIndicador()
                informacion(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = marco,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                iconoIndicador()
                informacion(Modifier.weight(1f))
            }
        }
    }
}

// La etiqueta más larga del resumen del día: decide si las cuatro tarjetas llevan el ícono al lado o encima.
internal const val ETIQUETA_INDICADOR_MAS_LARGA = "Kg comprados"


// ============================================================
// 31. SECCIÓN DE CAPACIDAD DE BODEGA
// ============================================================

/**
 * CapacidadBodega muestra la información
 * relacionada con el espacio ocupado.
 *
 * Incluye:
 *
 * - Porcentaje de ocupación.
 * - Barra de progreso.
 * - Kilogramos utilizados.
 * - Capacidad total.
 * - Opción para ajustar bodega.
 *
 * Actualmente utiliza valores de ejemplo.
 */
@Composable
private fun CapacidadBodega(

    inventario: ResumenInventario,

    onAjustarBodega: () -> Unit
) {

    // Mismo cálculo y mismo redondeo que Inventario (resumirInventario y formatoPorcentaje): kg disponibles de los
    // sublotes con café ÷ capacidad del Negocio de la cuenta. Antes eran 559 kg y 3.000 kg fijos (por eso salía 19 %).
    val sinCapacidad = inventario.ocupacion.estado == EstadoBodega.SIN_CAPACIDAD
    // Solo lo que se ve se queda en 100 %; el porcentaje real sigue en inventario.ocupacion para el color y las reglas.
    val porcentajeMostrado = porcentajeVisible(inventario.ocupacion.porcentaje)
    val ocupacion = (porcentajeMostrado / 100).toFloat()
    val colorEstado = when (inventario.ocupacion.estado) {
        EstadoBodega.ADVERTENCIA -> Color(0xFFD99A00)
        EstadoBodega.CRITICA -> Color(0xFFDC2626)
        else -> Verde
    }

    Column(

        modifier = Modifier.padding(

            start = 16.dp,

            end = 16.dp,

            top = 26.dp
        )
    ) {


        // ====================================================
        // 36. TÍTULO Y ACCIÓN DE BODEGA
        // ====================================================

        TituloSeccion(

            titulo = "Capacidad en bodega",

            accion = "Ajustar bodega ›",

            onAccion = onAjustarBodega
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )


        // ====================================================
        // 37. TARJETA DE CAPACIDAD
        // ====================================================

        Card(

            modifier = Modifier.fillMaxWidth(),

            shape = RoundedCornerShape(14.dp),

            colors = CardDefaults.cardColors(

                containerColor = Color.White
            )
        ) {

            Column(

                modifier = Modifier.padding(20.dp)
            ) {


                // ============================================
                // 38. PORCENTAJE ACTUAL
                // ============================================

                Row(

                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.SpaceBetween,

                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Text(

                        text = "Ocupación actual",

                        color = Texto,

                        fontSize = 15.sp,

                        fontWeight = FontWeight.SemiBold
                    )

                    Text(

                        // Muestra el porcentaje calculado
                        text = if (sinCapacidad) "—" else formatoPorcentaje(porcentajeMostrado),

                        color = colorEstado,

                        modifier = Modifier.testTag("inicio_ocupacion"),

                        fontSize = 22.sp,

                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(
                    modifier = Modifier.height(8.dp)
                )


                // ============================================
                // 39. BARRA DE PROGRESO
                // ============================================

                /**
                 * LinearProgressIndicator representa
                 * visualmente el espacio ocupado.
                 *
                 * progress recibe un valor
                 * entre 0 y 1.
                 *
                 * Utiliza la misma variable ocupacion
                 * que se empleó para calcular
                 * el porcentaje.
                 *
                 * drawStopIndicator = {} evita mostrar
                 * el indicador decorativo del extremo.
                 */
                LinearProgressIndicator(

                    progress = {
                        ocupacion
                    },

                    modifier = Modifier

                        .fillMaxWidth()

                        .height(10.dp)

                        .clip(CircleShape),

                    color = colorEstado,

                    trackColor = Color(0xFFEAF0F7),

                    gapSize = 0.dp,

                    drawStopIndicator = {}
                )

                Spacer(
                    modifier = Modifier.height(12.dp)
                )


                // ============================================
                // 40. INFORMACIÓN DE KILOGRAMOS
                // ============================================

                Row(

                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.SpaceBetween
                ) {


                    // ========================================
                    // KILOGRAMOS UTILIZADOS
                    // ========================================

                    Column {

                        Text(

                            text = "Usados",

                            fontSize = 12.sp,

                            color = Gris
                        )

                        Text(

                            text = formatoKg(inventario.totalKg),

                            modifier = Modifier.testTag("inicio_kg_usados"),

                            fontSize = 13.sp,

                            fontWeight = FontWeight.SemiBold
                        )
                    }


                    // ========================================
                    // CAPACIDAD TOTAL
                    // ========================================

                    Column(

                        horizontalAlignment = Alignment.End
                    ) {

                        Text(

                            text = "Total",

                            fontSize = 12.sp,

                            color = Gris
                        )

                        Text(

                            // Capacidad de ejemplo
                            text = if (sinCapacidad) "—" else formatoKg(inventario.capacidadKg),

                            modifier = Modifier.testTag("inicio_capacidad"),

                            fontSize = 13.sp,

                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}


// ============================================================
// 41. SECCIÓN DE SUBLOTES MÁS ANTIGUOS
// ============================================================

/**
 * SublotesAntiguos muestra los sublotes
 * que aparecen en la pantalla Home.
 *
 * Incluye:
 *
 * - Título de la sección.
 * - Opción para ver todos los sublotes.
 * - Lista de los sublotes de ejemplo.
 *
 * Cada sublote permite ejecutar
 * una acción al ser seleccionado.
 */
@Composable
private fun SublotesAntiguos(

    estado: HomeUiState,

    onReintentar: () -> Unit,

    onVerSublotes: () -> Unit,

    onAbrirSublote: (Long) -> Unit
) {

    Column(

        modifier = Modifier.padding(

            start = 16.dp,

            end = 16.dp,

            top = 26.dp
        )
    ) {


        // ====================================================
        // 42. TÍTULO DE LA SECCIÓN
        // ====================================================

        TituloSeccion(

            titulo = "Sublotes más antiguos",

            accion = "Ver todos ›",

            onAccion = onVerSublotes
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )


        // ====================================================
        // 43. TARJETA CONTENEDORA DE SUBLOTES
        // ====================================================

        Card(

            modifier = Modifier.fillMaxWidth(),

            shape = RoundedCornerShape(14.dp),

            colors = CardDefaults.cardColors(

                containerColor = Color.White
            )
        ) {

            Column(

                modifier = Modifier.padding(

                    horizontal = 16.dp,

                    vertical = 4.dp
                )
            ) {


                // ============================================
                // 44. RECORRER LA LISTA DE SUBLOTES
                // ============================================

                /**
                 * forEachIndexed recorre los elementos
                 * de una lista.
                 *
                 * Proporciona:
                 *
                 * index: posición del elemento.
                 * sublote: información del sublote.
                 *
                 * Las posiciones comienzan en cero.
                 *
                 * lastIndex es el índice
                 * del último elemento.
                 *
                 * Aquí se utiliza Column porque
                 * solamente existen tres sublotes
                 * dentro de una tarjeta.
                 *
                 * La pantalla principal ya utiliza
                 * LazyColumn para el desplazamiento.
                 */
                // Estados en el mismo orden que Inventario: error, cargando, vacío y lista.
                when {
                    estado.error != null -> {
                        Text(estado.error, color = Texto, fontSize = 14.sp, modifier = Modifier.padding(vertical = 12.dp))
                        TextButton(onClick = onReintentar) { Text("Reintentar", color = AzulOscuro) }
                    }
                    estado.cargando -> CircularProgressIndicator(
                        Modifier.padding(vertical = 16.dp).size(28.dp).testTag("inicio_cargando"), color = Azul
                    )
                    // Mismo texto que el estado vacío de Inventario.
                    estado.sublotesAntiguos.isEmpty() -> Text(
                        "Aún no tienes café en inventario",
                        color = Gris,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 16.dp).testTag("inicio_sin_sublotes"),
                    )
                    else -> estado.sublotesAntiguos.forEachIndexed { index, sublote ->
                        FilaSublote(
                            sublote = sublote,
                            pesoBultoKg = estado.inventario.pesoBultoKg,
                            onClick = { onAbrirSublote(sublote.id) }
                        )
                        if (index != estado.sublotesAntiguos.lastIndex) HorizontalDivider(color = Borde)
                    }
                }
            }
        }
    }
}


// ============================================================
// 47. FILA INDIVIDUAL DE UN SUBLOTE
// ============================================================

/**
 * FilaSublote muestra la información
 * de un sublote dentro de la lista.
 *
 * Contiene:
 *
 * - Ícono del tipo de café.
 * - Tipo de café.
 * - Antigüedad en días.
 * - Peso del sublote.
 * - Estado de calidad.
 * - Flecha para consultar detalles.
 *
 * El color del ícono y el estado
 * dependen de los datos del sublote.
 */
@Composable
private fun FilaSublote(

    sublote: SubloteInicio,

    pesoBultoKg: Double,

    onClick: () -> Unit
) {


    // ========================================================
    // 48. IDENTIFICAR TIPO DE CAFÉ
    // ========================================================

    /**
     * == compara si dos valores son iguales.
     *
     * Si el tipo es "Verde",
     * esVerde tendrá el valor true.
     */
    val esVerde = sublote.tipo == TipoCafe.VERDE


    // ========================================================
    // 49. IDENTIFICAR ESTADO DE CALIDAD
    // ========================================================

    /**
     * Comprueba si el sublote
     * tiene el estado "Regular".
     */
    val regular = sublote.calidad != Calidad.BUENA


    // ========================================================
    // 50. CONTENEDOR DEL SUBLOTE
    // ========================================================

    Row(

        modifier = Modifier

            // Ocupa todo el ancho
            .fillMaxWidth()

            // Permite seleccionar el sublote
            .testTag("inicio_sublote_${sublote.id}")
            .clickable(
                onClick = onClick
            )

            // Espacio vertical
            .padding(
                vertical = 12.dp
            ),

        verticalAlignment = Alignment.CenterVertically
    ) {


        // ====================================================
        // 51. ÍCONO DEL TIPO DE CAFÉ
        // ====================================================

        Box(

            modifier = Modifier

                .size(40.dp)

                .clip(CircleShape)

                // Color según el tipo de café
                .background(

                    if (esVerde) {

                        Color(0xFFE7FAF1)

                    } else {

                        Color(0xFFFFF8E4)
                    }
                ),

            contentAlignment = Alignment.Center
        ) {

            CafeIcon(

                // Ícono según el tipo de café
                name =
                    if (esVerde) {

                        "hoja"

                    } else {

                        "sol"
                    },

                color =
                    if (esVerde) {

                        Verde

                    } else {

                        Color(0xFFD99A00)
                    },

                modifier = Modifier.size(23.dp)
            )
        }


        Spacer(
            modifier = Modifier.width(12.dp)
        )


        // ====================================================
        // 52. TIPO Y ANTIGÜEDAD DEL SUBLOTE
        // ====================================================

        Column(

            modifier = Modifier.weight(1f)
        ) {


            // ================================================
            // TIPO DE CAFÉ
            // ================================================

            Text(

                text = "${sublote.tipo.etiqueta} · Sublote #${sublote.id}",

                fontWeight = FontWeight.SemiBold,

                color = Texto,

                fontSize = 14.sp
            )

            Spacer(
                modifier = Modifier.height(4.dp)
            )


            // ================================================
            // ANTIGÜEDAD EN DÍAS
            // ================================================

            Row(

                verticalAlignment = Alignment.CenterVertically
            ) {

                CafeIcon(

                    name = "calendario",

                    color = Gris,

                    modifier = Modifier.size(13.dp)
                )

                Spacer(
                    modifier = Modifier.width(4.dp)
                )

                /**
                 * ${...} inserta un valor
                 * dentro de una cadena de texto.
                 *
                 * Por ejemplo:
                 *
                 * Si dias es 26,
                 * se mostrará "26 días".
                 */
                Text(

                    text = when (sublote.diasEnBodega) { 0 -> "Hoy"; 1 -> "1 día"; else -> "${sublote.diasEnBodega} días" },

                    color = Gris,

                    fontSize = 12.sp
                )
            }
        }


        // ====================================================
        // 53. PESO Y ESTADO DEL SUBLOTE
        // ====================================================

        Column(

            horizontalAlignment = Alignment.End
        ) {


            // ================================================
            // PESO DEL SUBLOTE
            // ================================================

            Text(

                text = detallePeso(sublote.pesoKg, pesoBultoKg),

                color = AzulOscuro,

                fontSize = 14.sp,

                fontWeight = FontWeight.Bold
            )

            Spacer(
                modifier = Modifier.height(4.dp)
            )


            // ================================================
            // 54. ETIQUETA DE CALIDAD
            // ================================================

            /**
             * Muestra una etiqueta con el estado.
             *
             * Si el estado es Regular,
             * utiliza un fondo amarillo.
             *
             * En caso contrario,
             * utiliza un fondo verde.
             */
            Box(

                modifier = Modifier

                    .clip(
                        RoundedCornerShape(4.dp)
                    )

                    .background(

                        if (regular) {

                            Color(0xFFFFF0BC)

                        } else {

                            Color(0xFFCDF8E0)
                        }
                    )

                    .padding(

                        horizontal = 8.dp,

                        vertical = 3.dp
                    )
            ) {

                Text(

                    text = sublote.calidad.etiqueta,

                    color =
                        if (regular) {

                            Color(0xFF946000)

                        } else {

                            Color(0xFF006747)
                        },

                    fontSize = 11.sp,

                    fontWeight = FontWeight.Medium
                )
            }
        }


        Spacer(
            modifier = Modifier.width(10.dp)
        )


        // ====================================================
        // 55. FLECHA PARA CONSULTAR DETALLES
        // ====================================================

        /**
         * Representa visualmente que el usuario
         * puede abrir el detalle del sublote.
         */
        Text(

            text = "›",

            color = Gris,

            fontSize = 25.sp
        )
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
