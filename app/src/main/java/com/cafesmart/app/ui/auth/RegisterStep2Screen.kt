
package com.cafesmart.app.ui.auth

import com.cafesmart.app.viewmodel.auth.AuthPage
import com.cafesmart.app.viewmodel.auth.AuthUiState
import com.cafesmart.app.viewmodel.purchase.NOMBRE_MAX
import com.cafesmart.app.viewmodel.purchase.limpiarNombre
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.ui.components.ContinueButton
import com.cafesmart.app.ui.theme.*

/**
 * RegisterStep2Screen muestra el formulario
 * para registrar los datos del administrador.
 *
 * Incluye:
 *
 * - Nombre y apellidos.
 * - Teléfono celular.
 * - Correo electrónico.
 * - Contraseña.
 * - Confirmación de contraseña.
 * - Opciones de ayuda y soporte.
 * - Botón para crear cuenta.
 * - Opción para continuar con Google.
 *
 * Utiliza LazyColumn para organizar
 * y desplazar el formulario verticalmente.
 *
 * Los datos se administran mediante AuthUiState.
 */
@Composable
fun RegisterStep2Screen(

    // Estado actual del formulario
    state: AuthUiState,

    // Función utilizada para actualizar los campos
    onChange: ((AuthUiState) -> AuthUiState) -> Unit,

    // Acción para regresar al paso anterior
    onBack: () -> Unit,

    // Acción para procesar la creación de la cuenta
    onCreateAccount: () -> Unit,

    // Acción para continuar con Google
    onGoogle: () -> Unit,

    // Acción para mostrar la ayuda
    onHelp: () -> Unit = {},

    // Acción para contactar soporte
    onSupport: () -> Unit = {},

    // Indica si se está procesando el registro
    isSubmitting: Boolean = false
) {

    /**
     * Controla si la contraseña principal
     * se muestra u oculta.
     *
     * Inicialmente permanece oculta.
     */
    var showPassword by remember {
        mutableStateOf(false)
    }

    /**
     * Controla si la confirmación
     * de contraseña se muestra u oculta.
     *
     * Se administra independientemente
     * de la contraseña principal.
     */
    var showConfirmation by remember {
        mutableStateOf(false)
    }

    /**
     * Scaffold organiza la pantalla y permite
     * separar el encabezado del contenido.
     *
     * topBar contiene el encabezado del registro.
     */
    Scaffold(

        containerColor = SurfaceCard,

        // Encabezado superior
        topBar = {

            RegisterHeader(
                onBack = onBack
            )
        }

    ) { paddingValues ->

        /**
         * LazyColumn organiza el formulario
         * en elementos verticales desplazables.
         *
         * A diferencia de Column con verticalScroll,
         * LazyColumn compone los elementos que se
         * necesitan para mostrar el contenido.
         *
         * Cada item representa una sección
         * del formulario.
         *
         * Esto permite mantener el encabezado
         * separado del contenido desplazable.
         */
        LazyColumn(

            modifier = Modifier

                .fillMaxSize()

                // Respeta el espacio del Scaffold
                .padding(paddingValues),

            // Márgenes internos del formulario
            contentPadding = PaddingValues(
                horizontal = 20.dp,
                vertical = 16.dp
            )
        ) {

            item {

                /**
                 * Indica que el usuario está
                 * en el segundo paso del registro.
                 */
                RegistrationProgress(step = 2)

                // Separación vertical
                // (la ayuda y el soporte van fijos en la barra inferior)
                Spacer(Modifier.height(20.dp))
            }

            item {

                /**
                 * Presenta información sobre el papel
                 * de la persona administradora.
                 *
                 * Se utiliza un fondo destacado
                 * para diferenciarlo del formulario.
                 */
                Row(

                    modifier = Modifier
                        .fillMaxWidth()

                        .background(
                            SurfaceSelected,
                            RoundedCornerShape(10.dp)
                        )

                        .padding(14.dp),

                    verticalAlignment = Alignment.Top
                ) {

                    // Indicador visual del mensaje
                    Text(
                        text = "●",
                        color = Primary,
                        fontSize = 18.sp
                    )

                    Spacer(Modifier.width(10.dp))

                    // Explicación para el usuario
                    Text(

                        text =
                            "Este usuario administrará el negocio, " +
                                    "el inventario y los reportes. " +
                                    "Usa datos reales para recuperar el acceso " +
                                    "si lo necesitas. Todos los campos " +
                                    "son obligatorios.",

                        style = AppTypography.bodyMd.copy(
                            fontSize = 12.sp,
                            color = PrimaryDark
                        )
                    )
                }

                Spacer(Modifier.height(20.dp))
            }

            item {

                /**
                 * Se utiliza Row para mostrar
                 * nombre y apellidos horizontalmente.
                 *
                 * Cada campo utiliza weight(1f)
                 * para compartir el espacio disponible.
                 */
                Row(

                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {

                    AuthField(

                        title = "Nombre",

                        // Obtiene el nombre del estado
                        value = state.firstName,

                        // Actualiza el nombre ingresado
                        onValueChange = { value ->

                            onChange {

                                it.copy(
                                    // Solo letras y espacios, hasta 30 (como el nombre en Compras).
                            firstName = limpiarNombre(value)
                                )
                            }
                        },

                        // Instrucciones del campo
                        hint = "Ingresa tu nombre",
                        help = "Solo letras. ${state.firstName.length}/$NOMBRE_MAX",

                        // Muestra el error si existe
                        error = state.errors["firstName"],

                        modifier = Modifier.weight(1f)
                    )

                    AuthField(

                        title = "Apellidos",

                        value = state.lastName,

                        // Actualiza los apellidos
                        onValueChange = { value ->

                            onChange {

                                it.copy(
                                    lastName = limpiarNombre(value)
                                )
                            }
                        },

                        hint = "Ingresa tus apellidos",
                        help = "Tus dos apellidos, solo letras. ${state.lastName.length}/$NOMBRE_MAX",

                        error = state.errors["lastName"],

                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(17.dp))
            }

            item {

                /**
                 * Permite ingresar un número celular.
                 *
                 * Filtra los caracteres para conservar
                 * únicamente los dígitos.
                 *
                 * El formato se valida posteriormente
                 * mediante AuthValidation.
                 */
                AuthField(

                    title = "Teléfono",

                    value = state.phone,

                    // Actualiza el teléfono
                    onValueChange = { value ->

                        onChange {

                            it.copy(

                                // Conserva solamente números
                                phone = value.filter(
                                    Char::isDigit
                                )
                            )
                        }
                    },

                    hint = "3001234567",

                    help = "Celular colombiano de 10 dígitos.",

                    // Error de validación del teléfono
                    error = state.errors["phone"],

                    keyboardType = KeyboardType.Phone,

                    // Limita el campo a 10 caracteres
                    maxChars = 10
                )

                Spacer(Modifier.height(17.dp))
            }

            item {

                /**
                 * Permite registrar el correo
                 * que utilizará el administrador
                 * para iniciar sesión.
                 */
                AuthField(

                    title = "Correo electrónico",

                    value = state.email,

                    // Actualiza el correo electrónico
                    onValueChange = { value ->

                        onChange {

                            it.copy(
                                email = value
                            )
                        }
                    },

                    hint = "admin@empresa.com",

                    maxChars = MAX_CORREO,

                    help =
                        "Con este correo entrarás a la aplicación.",

                    error = state.errors["email"],

                    // Utiliza teclado para correo electrónico
                    keyboardType = KeyboardType.Email
                )

                Spacer(Modifier.height(17.dp))
            }

            item {

                /**
                 * Permite crear una contraseña.
                 *
                 * El usuario puede mostrarla
                 * u ocultarla mediante PasswordEye.
                 *
                 * Las reglas de seguridad se verifican
                 * posteriormente en AuthValidation.
                 */
                AuthField(

                    title = "Contraseña",

                    value = state.password,

                    // Actualiza la contraseña
                    onValueChange = { value ->

                        onChange {

                            it.copy(
                                password = value
                            )
                        }
                    },

                    hint = "********",

                    // Requisitos de la contraseña: texto fijo si no hay nada escrito; luego, la lista en vivo.
                    help =
                        if (state.password.isEmpty()) {
                            "Mínimo 8 caracteres, con mayúscula, " +
                                    "minúscula y número. Máximo $MAX_CONTRASENA."
                        } else {
                            ""
                        },

                    error = state.errors["password"],

                    // Teclado adecuado para contraseñas
                    keyboardType = KeyboardType.Password,

                    maxChars = MAX_CONTRASENA,

                    /**
                     * Si showPassword es true,
                     * muestra el texto normalmente.
                     *
                     * Si es false, oculta los caracteres.
                     */
                    visualTransformation =
                        if (showPassword) {

                            VisualTransformation.None

                        } else {

                            PasswordVisualTransformation()
                        },

                    trailing = {

                        PasswordEye(

                            visible = showPassword,

                            // Cambia el estado de visibilidad
                            onClick = {

                                showPassword = !showPassword
                            }
                        )
                    }
                )

                // Aviso en vivo de si la contraseña está buena o no (barra y requisitos que se marcan).
                if (state.password.isNotEmpty()) {
                    RequisitosContrasena(
                        password = state.password,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                Spacer(Modifier.height(17.dp))
            }

            item {

                /**
                 * Permite repetir la contraseña.
                 *
                 * La confirmación se valida
                 * comparándola con la contraseña
                 * ingresada anteriormente.
                 */
                AuthField(

                    title = "Confirmar contraseña",

                    value = state.passwordConfirmation,

                    // Actualiza la confirmación
                    onValueChange = { value ->

                        onChange {

                            it.copy(
                                passwordConfirmation = value
                            )
                        }
                    },

                    hint = "Repite tu contraseña",

                    // Con algo escrito, el aviso de coincidencia de abajo reemplaza esta ayuda.
                    help = if (state.passwordConfirmation.isEmpty()) "Debe coincidir con la anterior." else "",

                    error =
                        state.errors["passwordConfirmation"],

                    keyboardType = KeyboardType.Password,

                    maxChars = MAX_CONTRASENA,

                    visualTransformation =
                        if (showConfirmation) {

                            VisualTransformation.None

                        } else {

                            PasswordVisualTransformation()
                        },

                    trailing = {

                        PasswordEye(

                            visible = showConfirmation,

                            onClick = {

                                showConfirmation = !showConfirmation
                            }
                        )
                    }
                )

                // "Las contraseñas coinciden." (verde) o "no coinciden." (rojo), mientras se escribe.
                if (state.errors["passwordConfirmation"] == null) {
                    MensajeCoincidencia(state.password, state.passwordConfirmation)
                }

                Spacer(Modifier.height(22.dp))
            }

            /**
             * Solamente se agrega este contenido
             * cuando existe un error de solicitud.
             *
             * Este error puede provenir de un proceso
             * externo al formulario.
             */
            state.requestError?.let { error ->

                item {

                    Text(

                        text = error,

                        color = ErrorText,

                        style = AppTypography.bodyMd,

                        modifier = Modifier.padding(
                            bottom = 12.dp
                        )
                    )
                }
            }

            item {

                /**
                 * Permite procesar el registro.
                 *
                 * Cuando isSubmitting es true:
                 *
                 * - Cambia el texto del botón.
                 * - Deshabilita el botón.
                 * - Muestra un indicador de carga.
                 */
                ContinueButton(

                    text =
                        if (isSubmitting) {

                            "Creando cuenta..."

                        } else {

                            "Crear cuenta"
                        },

                    // Evita nuevos envíos durante el proceso
                    enabled = !isSubmitting,

                    cargando = isSubmitting,

                    onClick = onCreateAccount
                )

                /**
                 * Muestra un indicador circular
                 * mientras se procesa la solicitud.
                 */
                if (isSubmitting) {

                    Spacer(Modifier.height(12.dp))

                    // Box permite centrar el indicador
                    Box(

                        modifier = Modifier.fillMaxWidth(),

                        contentAlignment = Alignment.Center
                    ) {

                        CircularProgressIndicator()
                    }
                }

                Spacer(Modifier.height(20.dp))
            }

            item {

                /**
                 * Muestra una separación visual
                 * entre el formulario tradicional
                 * y la autenticación con Google.
                 */
                GoogleDivider()

                Spacer(Modifier.height(16.dp))
            }

            item {

                /**
                 * Permite ejecutar la acción
                 * para continuar con Google.
                 *
                 * La autenticación real depende
                 * de la implementación de onGoogle.
                 */
                GoogleButton(
                    onClick = onGoogle
                )

                Spacer(Modifier.height(24.dp))
            }

            // Ayuda y soporte al final del contenido: no van fijos,
            // aparecen al desplazar hasta abajo.
            item {

                SupportLinks(
                    onHelp = onHelp,
                    onSupport = onSupport
                )

                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/**
 * Permite visualizar el segundo paso del registro
 * directamente en Android Studio.
 *
 * Configuración:
 *
 * - Nombre: Crear cuenta - Paso 2.
 * - Fondo visible.
 * - Ancho: 390 dp.
 * - Alto: 844 dp.
 *
 * Los campos se muestran inicialmente vacíos
 * utilizando AuthUiState.
 */
@Preview(
    name = "Crear cuenta - Paso 2",
    showBackground = true,
    widthDp = 390,
    heightDp = 844
)
@Composable
private fun RegisterStep2HelpPreview() {

    // Aplica el tema visual de Café Smart
    CafesmartTheme {

        RegisterStep2Screen(

            // Estado inicial del segundo paso
            state = AuthUiState(
                page = AuthPage.REGISTER_STEP_2
            ),

            // Funciones vacías utilizadas
            // exclusivamente para la vista previa
            onChange = { _ -> },

            onBack = {},

            onCreateAccount = {},

            onGoogle = {},

            onHelp = {},

            onSupport = {}
        )
    }
}
