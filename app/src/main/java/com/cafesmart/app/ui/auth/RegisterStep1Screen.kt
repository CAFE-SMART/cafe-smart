
package com.cafesmart.app.ui.auth

import com.cafesmart.app.viewmodel.auth.AuthPage
import com.cafesmart.app.viewmodel.auth.AuthUiState
import com.cafesmart.app.viewmodel.auth.BusinessType
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.ui.components.ContinueButton
import com.cafesmart.app.ui.theme.*

/**
 * RegisterStep1Screen muestra el primer paso
 * del formulario de creación de cuenta.
 *
 * Permite:
 *
 * - Ingresar el nombre del negocio.
 * - Seleccionar el tipo de negocio.
 * - Consultar información de ayuda.
 * - Contactar soporte.
 * - Continuar al segundo paso.
 * - Regresar a la pantalla anterior.
 *
 * Utiliza LazyColumn para organizar el contenido
 * desplazable del formulario.
 *
 * El estado y las validaciones son administrados
 * desde AuthViewModel.
 */
@Composable
fun RegisterStep1Screen(

    // Estado que contiene los datos del formulario
    state: AuthUiState,

    // Función para actualizar los datos del usuario
    onChange: ((AuthUiState) -> AuthUiState) -> Unit,

    // Acción para regresar a la pantalla anterior
    onBack: () -> Unit,

    // Acción para continuar al segundo paso
    onContinue: () -> Unit,

    // Acción para mostrar las instrucciones de ayuda
    onHelp: () -> Unit,

    // Acción para contactar soporte
    onSupport: () -> Unit
) {

    /**
     * Scaffold organiza las áreas principales
     * de la interfaz.
     *
     * Contiene:
     *
     * topBar: encabezado superior.
     * content: formulario de registro, con el botón Continuar
     * y los enlaces de ayuda al final del desplazamiento.
     */
    Scaffold(

        containerColor = SurfaceCard,

        topBar = {

            /**
             * Muestra el encabezado "Crear cuenta"
             * y la flecha para regresar.
             */
            RegisterHeader(
                onBack = onBack
            )
        },

    ) { paddingValues ->

        /**
         * LazyColumn organiza verticalmente
         * las secciones del formulario.
         *
         * Ventajas:
         *
         * - Permite desplazar el contenido.
         * - Compone los elementos según se necesitan.
         * - Facilita agregar nuevas secciones.
         * - Evita utilizar verticalScroll().
         *
         * Cada item representa una sección.
         *
         * paddingValues evita que el contenido
         * quede debajo del encabezado o de
         * la barra inferior del Scaffold.
         */
        LazyColumn(

            modifier = Modifier

                .fillMaxSize()

                // Respeta los espacios del Scaffold
                .padding(paddingValues),

            // Márgenes internos del formulario
            contentPadding = PaddingValues(
                horizontal = 20.dp,
                vertical = 16.dp
            )

        ) {

            item(key = "registration_progress") {

                /**
                 * Muestra el indicador del primer paso.
                 *
                 * Se utiliza el componente compartido
                 * RegistrationProgress.
                 */
                RegistrationProgress(
                    step = 1
                )

                Spacer(
                    modifier = Modifier.height(30.dp)
                )

                Text(

                    text = "Comencemos configurando tu negocio",

                    style = AppTypography.titleCard
                )

                Spacer(
                    modifier = Modifier.height(24.dp)
                )
            }

            item(key = "business_name") {

                /**
                 * Permite ingresar el nombre del negocio.
                 *
                 * El campo tiene un límite de 30 caracteres
                 * y muestra la cantidad escrita.
                 */
                AuthField(

                    title = "Nombre del negocio",

                    // Obtiene el valor actual
                    value = state.businessName,

                    onValueChange = { value ->

                        /**
                         * Actualiza solamente businessName.
                         *
                         * copy() conserva los demás valores
                         * del estado actual.
                         */
                        onChange { currentState ->

                            currentState.copy(
                                businessName = value
                            )
                        }
                    },

                    // Ejemplo para orientar al usuario
                    hint = "Ej: Café Los Alpes",

                    help =
                        "Aparecerá en tus reportes. " +
                                "${state.businessName.length}/30",

                    error = state.errors["businessName"],

                    // Límite máximo de caracteres
                    maxChars = 30
                )

                Spacer(
                    modifier = Modifier.height(23.dp)
                )
            }

            item(key = "business_type_title") {

                /**
                 * Indica al usuario que debe seleccionar
                 * el modelo de negocio correspondiente.
                 */
                Text(

                    text = "Tipo de negocio",

                    style = AppTypography.labelField
                )

                Spacer(
                    modifier = Modifier.height(12.dp)
                )
            }

            /**
             * items() recorre los valores del enum
             * BusinessType.
             *
             * Las opciones disponibles son:
             *
             * - COMPRAVENTA
             * - COOPERATIVA
             * - PERSONALIZADO
             *
             * Cada opción se representa mediante
             * el componente BusinessChoice.
             *
             * La clave estable permite identificar
             * cada elemento de la lista.
             */
            items(

                items = BusinessType.entries,

                key = { type ->
                    type.name
                }

            ) { type ->

                BusinessChoice(

                    // Tipo de negocio correspondiente
                    type = type,

                    // Comprueba si esta opción está seleccionada
                    selected = state.businessType == type,

                    // Actualiza el negocio seleccionado
                    onClick = {

                        onChange { currentState ->

                            currentState.copy(
                                businessType = type
                            )
                        }
                    }
                )

                Spacer(
                    modifier = Modifier.height(9.dp)
                )
            }

            /**
             * Si no se seleccionó un tipo de negocio
             * y existe un error, se muestra debajo
             * de las opciones.
             */
            state.errors["businessType"]?.let { error ->

                item(key = "business_type_error") {

                    Text(

                        text = error,

                        color = ErrorText,

                        fontSize = 12.sp
                    )
                }
            }

            // =================================================
            // 15. AYUDA Y SOPORTE (al final del contenido)
            // =================================================

            // El botón y los enlaces van al final del contenido, no fijos.
            // Ayuda y soporte siempre son lo último de la pantalla, debajo del botón.
            item(key = "continue_button") {

                Spacer(
                    modifier = Modifier.height(24.dp)
                )

                ContinueButton(
                    text = "Continuar",
                    onClick = onContinue
                )
            }

            item(key = "support_links") {

                Spacer(
                    modifier = Modifier.height(14.dp)
                )

                SupportLinks(
                    onHelp = onHelp,
                    onSupport = onSupport
                )

                // Deja libre la zona de la barra de navegación del sistema
                Spacer(
                    modifier = Modifier.windowInsetsBottomHeight(
                        WindowInsets.navigationBars
                    )
                )
            }
        }
    }
}

/**
 * BusinessChoice representa una tarjeta seleccionable
 * para cada modelo de negocio.
 *
 * Contiene:
 *
 * - Un símbolo representativo.
 * - Nombre del modelo de negocio.
 * - Descripción breve.
 * - Botón de selección.
 *
 * Parámetros:
 *
 * type: tipo de negocio que representa.
 * selected: indica si está seleccionado.
 * onClick: acción que selecciona la opción.
 */
@Composable
internal fun BusinessChoice(

    type: BusinessType,

    selected: Boolean,

    onClick: () -> Unit
) {

    /**
     * Cada modelo de negocio utiliza
     * un color visual diferente.
     *
     * Estos colores ayudan a distinguir
     * las opciones de la interfaz.
     */
    val accent = when (type) {

        // Naranja para compraventa
        BusinessType.COMPRAVENTA ->
            Color(0xFFEA580C)

        // Azul para cooperativa
        BusinessType.COOPERATIVA ->
            Color(0xFF2563EB)

        // Rosa para personalizado
        BusinessType.PERSONALIZADO ->
            Color(0xFFDB2777)
    }

    /**
     * Row organiza horizontalmente:
     *
     * - Símbolo.
     * - Información.
     * - RadioButton.
     *
     * Toda la tarjeta se puede seleccionar.
     */
    Row(

        modifier = Modifier

            .fillMaxWidth()

            .border(

                // Borde más grueso cuando está seleccionado
                width =
                    if (selected) 2.dp else 1.dp,

                color =
                    if (selected) {
                        Primary
                    } else {
                        BorderDefault
                    },

                // Esquinas redondeadas
                shape = RoundedCornerShape(12.dp)
            )

            /**
             * selectable permite seleccionar
             * la opción pulsando cualquier parte
             * de la tarjeta.
             *
             * Role.RadioButton informa a las tecnologías
             * de accesibilidad que se trata de una
             * opción de selección única.
             */
            .selectable(

                selected = selected,

                onClick = onClick,

                role = Role.RadioButton
            )

            .padding(12.dp),

        verticalAlignment = Alignment.CenterVertically
    ) {

        /**
         * Muestra un símbolo diferente
         * para cada modelo de negocio.
         */
        Box(

            modifier = Modifier

                .size(36.dp)

                .background(

                    accent.copy(alpha = 0.10f),

                    RoundedCornerShape(8.dp)
                ),

            contentAlignment = Alignment.Center
        ) {

            Text(

                // Selecciona el símbolo según el negocio
                text = when (type) {

                    BusinessType.COMPRAVENTA -> "▤"

                    BusinessType.COOPERATIVA -> "♧"

                    BusinessType.PERSONALIZADO -> "☷"
                },

                color = accent,

                fontSize = 23.sp
            )
        }

        Spacer(
            modifier = Modifier.width(12.dp)
        )

        /**
         * Muestra el nombre y la descripción
         * del modelo de negocio seleccionado.
         */
        Column(

            modifier = Modifier.weight(1f)
        ) {

            Text(

                text = type.label,

                style = AppTypography.labelField.copy(

                    fontWeight = FontWeight.Bold,

                    color = TextPrimary
                )
            )

            Text(

                text = type.subtitle,

                style = AppTypography.helper
            )
        }

        /**
         * RadioButton indica visualmente
         * cuál de las opciones está seleccionada.
         *
         * onClick es null porque la selección
         * la administra la tarjeta completa
         * mediante Modifier.selectable.
         */
        RadioButton(

            selected = selected,

            onClick = null,

            colors = RadioButtonDefaults.colors(

                selectedColor = Primary,

                unselectedColor = BorderField
            )
        )
    }
}

/**
 * Permite visualizar el formulario
 * con Compraventa seleccionada.
 *
 * Utiliza las dimensiones:
 * 390 x 844 dp.
 */
@Preview(
    name = "Registro Compraventa",
    showBackground = true,
    widthDp = 390,
    heightDp = 844
)
@Composable
private fun CompraventaPreview() {

    // Aplica el tema de Café Smart
    CafesmartTheme {

        RegisterStep1Screen(

            // Estado de ejemplo
            state = AuthUiState(

                page = AuthPage.REGISTER_STEP_1,

                businessType = BusinessType.COMPRAVENTA
            ),

            // Acciones vacías para la vista previa
            onChange = { _ -> },

            onBack = {},

            onContinue = {},

            onHelp = {},

            onSupport = {}
        )
    }
}

/**
 * Permite visualizar el formulario
 * con Cooperativa seleccionada.
 *
 * Sirve para comprobar el aspecto visual
 * de ambas variantes de registro.
 */
@Preview(
    name = "Registro Cooperativa",
    showBackground = true,
    widthDp = 390,
    heightDp = 844
)
@Composable
private fun CooperativaPreview() {

    // Aplica el tema de Café Smart
    CafesmartTheme {

        RegisterStep1Screen(

            // Estado de ejemplo
            state = AuthUiState(

                page = AuthPage.REGISTER_STEP_1,

                businessType = BusinessType.COOPERATIVA
            ),

            // Acciones vacías para la vista previa
            onChange = { _ -> },

            onBack = {},

            onContinue = {},

            onHelp = {},

            onSupport = {}
        )
    }
}
