
package com.cafesmart.app.ui.auth

import com.cafesmart.app.viewmodel.auth.AuthUiState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafesmart.app.R
import com.cafesmart.app.ui.components.ContinueButton
import com.cafesmart.app.ui.theme.*

/**
 * LoginScreen representa la pantalla
 * de inicio de sesión de Café Smart.
 *
 * Permite:
 *
 * - Ingresar correo electrónico.
 * - Ingresar contraseña.
 * - Mostrar u ocultar la contraseña.
 * - Recordar la cuenta.
 * - Recuperar contraseña.
 * - Iniciar sesión.
 * - Continuar con Google.
 * - Crear una cuenta.
 * - Consultar ayuda y contactar soporte.
 * - Salir de la pantalla.
 *
 * Utiliza LazyColumn para permitir
 * el desplazamiento vertical del contenido.
 *
 * Los datos del formulario se reciben
 * mediante AuthUiState.
 */
@Composable
fun LoginScreen(

    // Estado actual del formulario
    state: AuthUiState,

    // Actualiza la información ingresada
    onChange: ((AuthUiState) -> AuthUiState) -> Unit,

    // Acción para iniciar sesión
    onSubmit: () -> Unit,

    // Acción para ir al registro
    onRegister: () -> Unit,

    // Acción para continuar con Google
    onGoogle: () -> Unit,

    // Acción para recuperar contraseña
    onForgotPassword: () -> Unit,

    // Acción para mostrar ayuda
    onHelp: () -> Unit,

    // Acción para contactar soporte
    onSupport: () -> Unit,

    // Acción para salir
    onExit: () -> Unit,

    // Indica si se está procesando el inicio de sesión
    isSubmitting: Boolean = false
) {

    /**
     * Controla si la contraseña se muestra
     * como texto normal o como caracteres ocultos.
     *
     * rememberSaveable conserva este valor durante
     * recomposiciones y recreaciones compatibles.
     *
     * Inicialmente la contraseña está oculta.
     */
    var showPassword by rememberSaveable {
        mutableStateOf(false)
    }

    /**
     * LazyColumn organiza el contenido
     * de forma vertical y desplazable.
     *
     * Reemplaza el uso anterior de:
     * Column + verticalScroll().
     *
     * Se mantienen dos secciones principales:
     *
     * 1. Encabezado de Café Smart.
     * 2. Tarjeta del formulario.
     *
     * Esto conserva el diseño original.
     */
    LazyColumn(

        modifier = Modifier

            .fillMaxSize()

            // Aplica el fondo de la aplicación
            .background(SurfaceScreen)

            // Respeta las barras del sistema Android
            .windowInsetsPadding(WindowInsets.safeDrawing)

            // Agrega espacio cuando aparece el teclado
            .imePadding(),

        // Márgenes del contenido
        contentPadding = PaddingValues(20.dp),

        verticalArrangement =
            Arrangement.spacedBy(26.dp)

    ) {

        item(key = "login_header") {

            /**
             * Muestra la identidad de Café Smart:
             *
             * - Logo.
             * - Nombre de la aplicación.
             * - Botón para salir.
             */
            Row(

                modifier = Modifier

                    .fillMaxWidth()

                    // Aplica una sombra suave
                    .shadow(
                        elevation = 5.dp,
                        shape = RoundedCornerShape(16.dp)
                    )

                    .background(
                        SurfaceCard,
                        RoundedCornerShape(16.dp)
                    )

                    .padding(12.dp),

                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Image(

                    // Imagen almacenada en drawable
                    painter = painterResource(
                        R.drawable.splash_cafe
                    ),

                    contentDescription = "Logo Café Smart",

                    modifier = Modifier.size(32.dp)
                )

                Spacer(
                    modifier = Modifier.width(10.dp)
                )

                Text(

                    text = "Café Smart",

                    style = AppTypography.titleScreen.copy(
                        fontSize = 20.sp
                    ),

                    // Utiliza el espacio restante
                    modifier = Modifier.weight(1f)
                )

                /**
                 * Ejecuta la función onExit.
                 *
                 * La navegación o salida real
                 * depende de la pantalla que lo utiliza.
                 */
                TextButton(

                    onClick = onExit,

                    colors =
                        ButtonDefaults.textButtonColors(
                            containerColor = ErrorBg
                        )
                ) {

                    Text(

                        text = "Salir",

                        color = ErrorText,

                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        item(key = "login_form") {

            /**
             * Esta tarjeta agrupa todos los controles
             * del formulario de inicio de sesión.
             *
             * Se conserva como un único elemento
             * para mantener el fondo, las esquinas
             * y la sombra del diseño original.
             */
            Column(

                modifier = Modifier

                    .fillMaxWidth()

                    // Sombra de la tarjeta
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(14.dp)
                    )

                    .background(
                        SurfaceCard,
                        RoundedCornerShape(14.dp)
                    )

                    // Márgenes internos
                    .padding(
                        horizontal = 22.dp,
                        vertical = 30.dp
                    ),

                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {

                /**
                 * Muestra el logo principal
                 * de Café Smart dentro del formulario.
                 */
                Image(

                    painter = painterResource(
                        R.drawable.splash_cafe
                    ),

                    contentDescription = "Logo de Café Smart",

                    modifier = Modifier.size(138.dp)
                )

                Text(

                    text = "Iniciar Sesión",

                    style = AppTypography.titleExito,

                    textAlign = TextAlign.Center
                )

                Spacer(
                    modifier = Modifier.height(8.dp)
                )

                Text(

                    text = "Bienvenido a Café Smart",

                    style = AppTypography.bodyMd,

                    textAlign = TextAlign.Center
                )

                Spacer(
                    modifier = Modifier.height(30.dp)
                )

                /**
                 * Permite ingresar el correo
                 * con el cual se registró el usuario.
                 *
                 * La validación se realiza
                 * mediante AuthViewModel.
                 */
                AuthField(

                    title = "Correo electrónico",

                    // Correo actual
                    value = state.loginEmail,

                    // Actualiza el correo
                    onValueChange = { value ->

                        onChange { currentState ->

                            currentState.copy(
                                loginEmail = value
                            )
                        }
                    },

                    hint = "ejemplo@correo.com",

                    // Ayuda del campo
                    help = "El correo con el que te registraste.",

                    maxChars = MAX_CORREO,

                    // Error de validación
                    error = state.errors["loginEmail"],

                    // Teclado adecuado para correos
                    keyboardType = KeyboardType.Email
                )

                Spacer(
                    modifier = Modifier.height(22.dp)
                )

                /**
                 * Permite ingresar la contraseña.
                 *
                 * Por defecto, los caracteres
                 * permanecen ocultos.
                 *
                 * PasswordEye permite mostrar
                 * u ocultar la contraseña.
                 */
                AuthField(

                    title = "Contraseña",

                    // Contraseña actual
                    value = state.loginPassword,

                    // Actualiza la contraseña
                    onValueChange = { value ->

                        onChange { currentState ->

                            currentState.copy(
                                loginPassword = value
                            )
                        }
                    },

                    hint = "********",

                    help = "La que creaste al registrarte.",

                    maxChars = MAX_CONTRASENA,

                    error = state.errors["loginPassword"],

                    keyboardType = KeyboardType.Password,

                    visualTransformation =

                        if (showPassword) {

                            VisualTransformation.None

                        } else {

                            // Oculta los caracteres
                            PasswordVisualTransformation()
                        },

                    trailing = {

                        PasswordEye(

                            visible = showPassword,

                            onClick = {

                                // Invierte la visibilidad
                                showPassword = !showPassword
                            }
                        )
                    },

                    // En la fila de la etiqueta «Contraseña», a la derecha; si no cabe, baja a su propia línea.
                    // Área táctil de 48 dp.
                    accionTitulo = {

                        AuthLink(

                            text = "¿Olvidaste tu contraseña?",

                            onClick = onForgotPassword,

                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                )

                Spacer(
                    modifier = Modifier.height(14.dp)
                )

                /**
                 * Permite activar o desactivar
                 * la preferencia de recordar la cuenta.
                 *
                 * La fila completa se puede pulsar.
                 *
                 * La persistencia de esta preferencia
                 * depende de la implementación externa.
                 */
                Row(

                    modifier = Modifier

                        .fillMaxWidth()

                        .toggleable(

                            value = state.rememberMe,

                            role = Role.Checkbox,

                            onValueChange = { checked ->

                                onChange { currentState ->

                                    currentState.copy(
                                        rememberMe = checked
                                    )
                                }
                            }
                        ),

                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Checkbox(

                        checked = state.rememberMe,

                        // La fila controla el clic
                        // para evitar acciones duplicadas
                        onCheckedChange = null,

                        colors = CheckboxDefaults.colors(
                            checkedColor = Primary
                        )
                    )

                    Text(

                        text = "Recordar mi cuenta",

                        style = AppTypography.bodyMd
                    )
                }

                Spacer(
                    modifier = Modifier.height(18.dp)
                )

                /**
                 * Ejecuta onSubmit cuando
                 * el usuario intenta iniciar sesión.
                 *
                 * Si isSubmitting es true:
                 *
                 * - Cambia el texto del botón.
                 * - Deshabilita nuevos intentos.
                 */
                ContinueButton(

                    text =

                        if (isSubmitting) {

                            "Ingresando..."

                        } else {

                            "Entrar"
                        },

                    enabled = !isSubmitting,

                    // Ruedita dentro del botón: se ve aunque el indicador de abajo quede fuera de la pantalla.
                    cargando = isSubmitting,

                    onClick = onSubmit
                )

                /**
                 * Muestra un indicador mientras
                 * se procesa el inicio de sesión.
                 */
                if (isSubmitting) {

                    Spacer(
                        modifier = Modifier.height(12.dp)
                    )

                    CircularProgressIndicator(
                        color = Primary
                    )
                }

                Spacer(
                    modifier = Modifier.height(38.dp)
                )

                /**
                 * Divide visualmente el formulario
                 * tradicional de la opción Google.
                 */
                GoogleDivider()

                Spacer(
                    modifier = Modifier.height(22.dp)
                )

                /**
                 * Ejecuta la acción de Google
                 * cuando el usuario pulsa el botón.
                 *
                 * La conexión real depende
                 * de la implementación de onGoogle.
                 */
                GoogleButton(

                    onClick = onGoogle
                )

                Spacer(
                    modifier = Modifier.height(28.dp)
                )

                /**
                 * Permite navegar desde el inicio
                 * de sesión hacia el registro.
                 *
                 * Se utiliza Column para evitar
                 * que el texto y el enlace se corten
                 * en pantallas de poco ancho.
                 */
                Column(

                    modifier = Modifier.fillMaxWidth(),

                    horizontalAlignment =
                        Alignment.CenterHorizontally
                ) {

                    Text(

                        text = "¿No tienes una cuenta?",

                        style = AppTypography.bodyMd,

                        textAlign = TextAlign.Center
                    )

                    Spacer(
                        modifier = Modifier.height(4.dp)
                    )

                    AuthLink(

                        text = "Regístrate gratis",

                        onClick = onRegister
                    )
                }

                Spacer(
                    modifier = Modifier.height(25.dp)
                )

                Text(

                    text = "¿Problemas para entrar?",

                    style = AppTypography.caption.copy(
                        color = TextPrimary
                    )
                )

                Spacer(
                    modifier = Modifier.height(14.dp)
                )

                /**
                 * Presenta las opciones para:
                 *
                 * - Consultar instrucciones.
                 * - Contactar soporte.
                 */
                Row(

                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.spacedBy(
                            space = 16.dp,
                            alignment = Alignment.CenterHorizontally
                        ),

                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    AuthLink(

                        text = "Ver ayuda",

                        onClick = onHelp
                    )

                    AuthLink(

                        text = "Contactar soporte",

                        onClick = onSupport
                    )
                }
            }
        }
    }
}

/**
 * Permite visualizar la pantalla
 * de inicio de sesión en Android Studio.
 *
 * Configuración:
 *
 * - Nombre: Login Café Smart.
 * - Ancho: 390 dp.
 * - Alto: 844 dp.
 * - Fondo visible.
 *
 * Utiliza un estado inicial con los campos vacíos.
 */
@Preview(
    name = "Login Café Smart",
    showBackground = true,
    widthDp = 390,
    heightDp = 844
)
@Composable
private fun LoginCafeSmartPreview() {

    // Aplica el tema visual de Café Smart
    CafesmartTheme {

        LoginScreen(

            // Estado inicial
            state = AuthUiState(),

            // Acciones vacías para la vista previa
            onChange = { _ -> },

            onSubmit = {},

            onRegister = {},

            onGoogle = {},

            onForgotPassword = {},

            onHelp = {},

            onSupport = {},

            onExit = {}
        )
    }
}
