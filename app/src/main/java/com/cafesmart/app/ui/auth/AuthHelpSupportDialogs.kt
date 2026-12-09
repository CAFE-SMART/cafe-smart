
package com.cafesmart.app.ui.auth

// Permite definir el borde de los botones

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cafesmart.app.ui.theme.*

/**
 * Expresión regular que comprueba
 * el formato básico de un correo electrónico.
 *
 * Verifica que el correo:
 *
 * - Tenga texto antes del símbolo @.
 * - Contenga un dominio.
 * - Tenga un punto en el dominio.
 * - No contenga espacios en blanco.
 *
 * No comprueba si la dirección existe.
 *
 * Las tres comillas permiten escribir
 * la expresión regular sin duplicar
 * las barras invertidas.
 */
private val supportEmailRegex =
    Regex("""^[^\s@]+@[^\s@]+\.[^\s@]+$""")

/**
 * LoginHelpDialog muestra instrucciones
 * para ingresar a una cuenta de Café Smart.
 *
 * Incluye:
 *
 * - Pasos para iniciar sesión.
 * - Opción de recuperar contraseña.
 * - Opción de contactar soporte.
 * - Botón para cerrar la ventana.
 *
 * Parámetros:
 *
 * onDismiss:
 * Cierra la ventana de ayuda.
 *
 * onRecovery:
 * Ejecuta la acción de recuperar contraseña.
 *
 * onSupport:
 * Ejecuta la acción para contactar soporte.
 */
@Composable
fun LoginHelpDialog(
    onDismiss: () -> Unit,
    onRecovery: () -> Unit,
    onSupport: () -> Unit
) {

    /**
     * AlertDialog muestra una ventana emergente
     * sobre la pantalla de inicio de sesión.
     */
    AlertDialog(

        onDismissRequest = onDismiss,

        containerColor = SurfaceCard,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,

        // Esquinas redondeadas del diálogo
        shape = RoundedCornerShape(20.dp),

        title = {

            Text(
                text = "Ayuda para ingresar",
                color = TextPrimary,
                style = AppTypography.titleModal
            )
        },

        text = {

            /**
             * LazyColumn organiza verticalmente
             * las instrucciones y los botones.
             *
             * Reemplaza:
             *
             * Column + verticalScroll().
             *
             * heightIn establece una altura máxima
             * para el contenido desplazable.
             *
             * Los botones de ayuda se encuentran
             * dentro de la lista porque forman
             * parte de las instrucciones.
             */
            LazyColumn(

                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),

                verticalArrangement =
                    Arrangement.spacedBy(12.dp)

            ) {

                item(key = "login_help_title") {

                    Text(
                        text = "¿Cómo iniciar sesión?",
                        color = TextPrimary,
                        style = AppTypography.labelField
                    )
                }

                item(key = "login_help_steps") {

                    /**
                     * Presenta los pasos que debe seguir
                     * el usuario para ingresar a su cuenta.
                     */
                    Text(

                        text =
                            "1. Ingresa tu correo registrado.\n" +
                                    "2. Escribe tu contraseña.\n" +
                                    "3. Presiona el botón Entrar.",

                        color = TextSecondary,
                        style = AppTypography.bodyMd
                    )
                }

                item(key = "login_help_divider_1") {

                    HorizontalDivider(
                        color = BorderDefault
                    )
                }

                item(key = "login_help_recovery_title") {

                    Text(
                        text = "¿Olvidaste tu contraseña?",
                        color = TextPrimary,
                        style = AppTypography.labelField
                    )
                }

                item(key = "login_help_recovery_button") {

                    /**
                     * Permite acceder al formulario
                     * para recuperar la contraseña.
                     *
                     * La acción real depende
                     * de onRecovery.
                     */
                    BotonAyuda(texto = "Recuperar contraseña", onClick = onRecovery)
                }

                item(key = "login_help_divider_2") {

                    HorizontalDivider(
                        color = BorderDefault
                    )
                }

                item(key = "login_help_support_title") {

                    Text(
                        text = "¿Sigues teniendo problemas?",
                        color = TextPrimary,
                        style = AppTypography.labelField
                    )
                }

                item(key = "login_help_support_button") {

                    /**
                     * Permite acceder al formulario
                     * para contactar soporte.
                     *
                     * Ejecuta la acción onSupport.
                     */
                    BotonAyuda(texto = "Contactar soporte", onClick = onSupport)
                }
            }
        },

        /**
         * El botón Cerrar permanece fuera
         * de LazyColumn.
         *
         * Esto evita que se desplace junto
         * con las instrucciones de ayuda.
         */
        confirmButton = {

            TextButton(

                onClick = onDismiss,

                colors =
                    ButtonDefaults.textButtonColors(
                        contentColor = Primary
                    )
            ) {

                Text(
                    text = "Cerrar",
                    color = Primary
                )
            }
        }
    )
}

/**
 * ContactSupportDialog muestra un formulario
 * para solicitar ayuda relacionada con Café Smart.
 *
 * Permite:
 *
 * - Ingresar el correo del usuario.
 * - Describir el problema.
 * - Validar que los campos estén completos.
 * - Preparar un correo de soporte.
 * - Cancelar la operación.
 *
 * Parámetros:
 *
 * onDismiss:
 * Cierra el formulario.
 *
 * onPrepareEmail:
 * Recibe el correo y la descripción del problema.
 *
 * IMPORTANTE:
 * Este componente no envía correos directamente.
 * La acción real depende de onPrepareEmail.
 */
@Composable
fun ContactSupportDialog(
    onDismiss: () -> Unit,
    onPrepareEmail: (String, String) -> Unit
) {

    /**
     * Guarda el correo escrito por el usuario.
     *
     * rememberSaveable conserva el valor
     * durante recomposiciones y recreaciones
     * compatibles de la pantalla.
     */
    var email by rememberSaveable {
        mutableStateOf("")
    }

    /**
     * Almacena el problema que describe
     * el usuario en el formulario.
     */
    var description by rememberSaveable {
        mutableStateOf("")
    }

    /**
     * Almacena los errores de validación.
     *
     * Si es null, no se muestra ningún mensaje.
     */
    var error by remember {
        mutableStateOf<String?>(null)
    }

    AlertDialog(

        onDismissRequest = onDismiss,

        containerColor = SurfaceCard,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,

        // Esquinas redondeadas
        shape = RoundedCornerShape(20.dp),

        title = {

            Text(
                text = "Contactar soporte",
                color = TextPrimary,
                style = AppTypography.titleModal
            )
        },

        text = {

            /**
             * LazyColumn organiza los campos
             * del formulario verticalmente.
             *
             * Permite desplazarse cuando
             * aparece el teclado o cuando
             * el contenido no cabe en pantalla.
             *
             * El límite de altura evita
             * que el contenido ocupe
             * demasiado espacio.
             */
            LazyColumn(

                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp),

                verticalArrangement =
                    Arrangement.spacedBy(14.dp)

            ) {

                item(key = "support_description") {

                    Text(

                        text =
                            "Cuéntanos qué problema tienes " +
                                    "con Café Smart.",

                        color = TextSecondary,
                        style = AppTypography.bodyMd
                    )
                }

                item(key = "support_email_field") {

                    /**
                     * Permite ingresar el correo
                     * del usuario que solicita soporte.
                     *
                     * El teclado se configura
                     * para direcciones de correo.
                     */
                    OutlinedTextField(

                        // Correo actual
                        value = email,

                        // Actualiza el valor del campo
                        onValueChange = { value ->

                            email = value.take(MAX_CORREO)

                            // Limpia errores anteriores
                            error = null
                        },

                        // Etiqueta del campo
                        label = {
                            Text("Tu correo electrónico")
                        },

                        // Ejemplo de correo
                        placeholder = {

                            Text(
                                text = "ejemplo@correo.com",
                                color = TextMuted
                            )
                        },

                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email
                        ),

                        singleLine = true,

                        modifier = Modifier.fillMaxWidth(),

                        colors = OutlinedTextFieldDefaults.colors(

                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,

                            focusedContainerColor = SurfaceScreen,
                            unfocusedContainerColor = SurfaceScreen,

                            focusedLabelColor = Primary,
                            unfocusedLabelColor = TextSecondary,

                            focusedBorderColor = Primary,
                            unfocusedBorderColor = BorderDefault,

                            cursorColor = Primary
                        )
                    )
                }

                item(key = "support_problem_field") {

                    /**
                     * Permite describir el problema
                     * presentado en Café Smart.
                     *
                     * El campo puede mostrar
                     * entre 3 y 5 líneas de texto.
                     */
                    OutlinedTextField(

                        // Descripción actual
                        value = description,

                        // Actualiza la descripción
                        onValueChange = { value ->

                            description = value.take(MAX_DESCRIPCION_SOPORTE)

                            // Limpia el error anterior
                            error = null
                        },

                        // Nombre del campo
                        label = {
                            Text("Describe tu problema")
                        },

                        placeholder = {

                            Text(
                                text = "No puedo ingresar a mi cuenta...",
                                color = TextMuted
                            )
                        },

                        // Contador visible del máximo
                        supportingText = { Text("${description.length}/$MAX_DESCRIPCION_SOPORTE", color = TextMuted) },
                        // Altura mínima en líneas
                        minLines = 3,

                        // Altura máxima en líneas
                        maxLines = 5,

                        modifier = Modifier.fillMaxWidth(),

                        colors = OutlinedTextFieldDefaults.colors(

                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,

                            focusedContainerColor = SurfaceScreen,
                            unfocusedContainerColor = SurfaceScreen,

                            focusedLabelColor = Primary,
                            unfocusedLabelColor = TextSecondary,

                            focusedBorderColor = Primary,
                            unfocusedBorderColor = BorderDefault,

                            cursorColor = Primary
                        )
                    )
                }

                /**
                 * Si el usuario ingresa datos incorrectos,
                 * muestra el mensaje correspondiente.
                 *
                 * Cuando error es null,
                 * no agrega este elemento a LazyColumn.
                 */
                error?.let { message ->

                    item(key = "support_error") {

                        Text(
                            text = message,
                            color = ErrorText,
                            style = AppTypography.helper
                        )
                    }
                }

                item(key = "support_information") {

                    /**
                     * Explica que el correo será preparado
                     * para que el usuario pueda revisarlo
                     * antes de enviarlo.
                     */
                    Text(

                        text =
                            "Se preparará un correo " +
                                    "para que puedas revisarlo " +
                                    "antes de enviarlo.",

                        color = TextMuted,
                        style = AppTypography.helper
                    )
                }
            }
        },

        /**
         * Permite cerrar el formulario
         * sin preparar ningún correo.
         *
         * Se encuentra fuera de LazyColumn
         * para permanecer visible.
         */
        dismissButton = {

            TextButton(

                onClick = onDismiss,

                colors =
                    ButtonDefaults.textButtonColors(
                        contentColor = Primary
                    )
            ) {

                Text(
                    text = "Cancelar",
                    color = Primary
                )
            }
        },

        confirmButton = {

            /**
             * Verifica los campos y entrega
             * los datos cuando son válidos.
             */
            Button(

                onClick = {

                    /**
                     * trim() elimina espacios
                     * al principio y al final.
                     */
                    val correo = email.trim()

                    val problema = description.trim()

                    /**
                     * when comprueba:
                     *
                     * 1. Que el correo tenga formato válido.
                     * 2. Que la descripción no esté vacía.
                     *
                     * Si todo es correcto,
                     * ejecuta onPrepareEmail.
                     */
                    when {

                        // ------------------------------------
                        // VALIDACIÓN DEL CORREO
                        // ------------------------------------

                        !supportEmailRegex.matches(correo) -> {

                            error = "Ingresa un correo válido."
                        }

                        // ------------------------------------
                        // VALIDACIÓN DE LA DESCRIPCIÓN
                        // ------------------------------------

                        problema.isBlank() -> {

                            error = "Describe el problema."
                        }

                        // ------------------------------------
                        // DATOS VÁLIDOS
                        // ------------------------------------

                        else -> {

                            /**
                             * Entrega el correo y el problema
                             * a la función encargada
                             * de preparar el mensaje.
                             *
                             * No envía automáticamente
                             * ningún correo electrónico.
                             */
                            onPrepareEmail(
                                correo,
                                problema
                            )
                        }
                    }
                },

                colors = ButtonDefaults.buttonColors(
                    containerColor = Primary,
                    contentColor = OnPrimary
                )
            ) {

                Text(
                    text = "Preparar correo",
                    color = OnPrimary
                )
            }
        }
    )
}

// Máximo de la descripción del problema en Soporte (con contador visible).
private const val MAX_DESCRIPCION_SOPORTE = 500
