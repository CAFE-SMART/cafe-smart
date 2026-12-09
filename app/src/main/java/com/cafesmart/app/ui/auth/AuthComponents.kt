
package com.cafesmart.app.ui.auth

// Importaciones para los elementos visuales y la distribución
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import com.cafesmart.app.ui.theme.Primary
import com.cafesmart.app.ui.theme.SurfaceCard
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions

// Componentes de Material Design 3
import androidx.compose.material3.*
import androidx.compose.runtime.Composable

// Herramientas para alineación, colores y modificadores
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Componentes reutilizables de Café Smart
import com.cafesmart.app.ui.components.BackArrow
import com.cafesmart.app.ui.components.SegmentedProgressBar

// Colores y tipografías definidos para la aplicación
import com.cafesmart.app.ui.theme.*


// ============================================================
// 1. CAMPO DE TEXTO PARA AUTENTICACIÓN Y REGISTRO
// ============================================================

/**
 * Componente reutilizable para los campos de los formularios.
 *
 * Permite ingresar información como nombres, correo,
 * teléfono y contraseña.
 *
 * También muestra mensajes de ayuda o errores de validación.
 */
@Composable
internal fun AuthField(
    title: String,                  // Nombre del campo
    value: String,                  // Texto ingresado
    onValueChange: (String) -> Unit, // Actualiza el texto
    hint: String,                   // Ejemplo dentro del campo
    help: String,                   // Mensaje de ayuda
    error: String?,                 // Mensaje de error
    modifier: Modifier = Modifier,

    // Define qué tipo de teclado se muestra
    keyboardType: KeyboardType = KeyboardType.Text,

    // Permite ocultar caracteres, como en contraseñas
    visualTransformation: VisualTransformation =
        VisualTransformation.None,

    // Elemento opcional al final del campo
    trailing: (@Composable () -> Unit)? = null,

    // Cantidad máxima de caracteres permitidos
    maxChars: Int? = null,

    // Acción opcional a la derecha de la etiqueta (por ejemplo «¿Olvidaste tu contraseña?»). Sin ella, el campo
    // queda como siempre.
    accionTitulo: (@Composable () -> Unit)? = null
) {

    // Organiza la etiqueta, el campo y el mensaje verticalmente
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {

        // Nombre del campo que debe completar el usuario
        if (accionTitulo == null) {
            Text(
                text = title,
                style = AppTypography.labelField
            )
        } else {
            TituloConAccion(title = title, accion = accionTitulo)
        }

        // Campo donde el usuario escribe su información
        OutlinedTextField(
            value = value,

            // Controla los cambios y la longitud del texto
            onValueChange = { newValue ->

                // Si no hay límite o no lo supera,
                // se permite actualizar el contenido
                if (
                    maxChars == null ||
                    newValue.length <= maxChars
                ) {
                    onValueChange(newValue)
                }
            },

            // Texto de ejemplo cuando el campo está vacío
            placeholder = {
                Text(
                    text = hint,
                    color = TextMuted,
                    fontSize = 12.sp
                )
            },

            // Evita que el campo tenga varias líneas
            singleLine = true,

            // Activa el estado de error si existe un mensaje
            isError = error != null,

            // Define si el texto se muestra u oculta
            visualTransformation = visualTransformation,

            // Configura el teclado según el dato solicitado
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType
            ),

            // Permite agregar un botón o ícono al final
            trailingIcon = trailing,

            // Bordes redondeados de 12 dp
            shape = RoundedCornerShape(12.dp),

            // Colores del campo según su estado
            colors = OutlinedTextFieldDefaults.colors(

                // Color del borde cuando está seleccionado
                focusedBorderColor = Primary,

                // Color del borde cuando no está seleccionado
                unfocusedBorderColor = BorderDefault,

                // Color del borde cuando existe un error
                errorBorderColor = ErrorText,

                // Fondo del campo en sus diferentes estados
                focusedContainerColor = SurfaceScreen,
                unfocusedContainerColor = SurfaceScreen,
                errorContainerColor = SurfaceScreen
            ),

            // Ocupa todo el ancho disponible
            modifier = Modifier.fillMaxWidth()
        )

        // Muestra un error o una indicación de ayuda
        Text(
            text = error ?: help,
            style = AppTypography.helper,

            // Los errores se muestran en rojo;
            // los mensajes normales usan un color secundario
            color = if (error != null) {
                ErrorText
            } else {
                TextMuted
            }
        )
    }
}


// ============================================================
// 2. ENCABEZADO DE LA PANTALLA CREAR CUENTA
// ============================================================

/**
 * Muestra el encabezado de registro.
 *
 * Contiene:
 * - Flecha para regresar.
 * - Título "Crear cuenta".
 * - Línea divisoria inferior.
 *
 * Respeta la zona de la barra de estado del dispositivo.
 */
@Composable
internal fun RegisterHeader(
    onBack: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxWidth()

            // Aplica el color de fondo del encabezado
            .background(SurfaceCard)

            // Evita que el contenido quede debajo
            // de la barra de estado del celular
            .windowInsetsPadding(
                WindowInsets.statusBars
            )
    ) {

        // Contenedor principal del encabezado
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {

            // Ubica la flecha de regreso a la izquierda
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
            ) {

                // Ejecuta la acción de volver
                BackArrow(onClick = onBack)
            }

            // Título centrado en el encabezado
            Text(
                text = "Crear cuenta",
                style = AppTypography.titleScreen,
                modifier = Modifier.align(
                    Alignment.Center
                )
            )
        }

        // Línea que separa el encabezado del formulario
        HorizontalDivider(
            color = BorderDefault,
            thickness = 1.dp
        )
    }
}


// ============================================================
// 3. INDICADOR DE PROGRESO DEL REGISTRO
// ============================================================

/**
 * Muestra en qué paso del registro se encuentra el usuario.
 *
 * Paso 1: Información del negocio.
 * Paso 2: Datos del administrador.
 *
 * Incluye una barra de progreso de dos segmentos.
 */
@Composable
internal fun RegistrationProgress(
    step: Int
) {

    // Fila que contiene el nombre y número del paso
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {

        // Cambia el título dependiendo del paso actual
        Text(
            text = if (step == 1) {
                "Paso 1: Información del negocio"
            } else {
                "Paso 2: Datos del administrador"
            },

            style = AppTypography.caption
        )

        // Muestra el progreso numérico del registro
        Text(
            text = "$step de 2",
            style = AppTypography.caption
        )
    }

    // Espacio entre el texto y la barra de progreso
    Spacer(
        modifier = Modifier.height(8.dp)
    )

    // Barra visual que indica los pasos completados
    SegmentedProgressBar(
        total = 2,
        current = step,
        modifier = Modifier.fillMaxWidth()
    )
}


// ============================================================
// 4. ENLACE REUTILIZABLE
// ============================================================

/**
 * Crea un texto que funciona como enlace.
 *
 * Puede utilizarse para abrir ayuda,
 * contactar soporte o navegar a otra pantalla.
 */
@Composable
internal fun AuthLink(
    text: String,
    onClick: () -> Unit,
    // Opcional: por ejemplo minimumInteractiveComponentSize() para un área táctil de 48 dp.
    modifier: Modifier = Modifier
) {

    Text(
        text = text,

        // Aplica el estilo definido para los enlaces
        style = AppTypography.buttonLink,

        // Permite ejecutar una acción al pulsar el texto
        modifier = modifier.clickable(
            onClick = onClick
        )
    )
}

/**
 * Etiqueta a la izquierda y acción a la derecha, en la misma fila si caben con al menos 8 dp entre ambas. Si no caben (pantalla
 * angosta o letra grande), la acción baja a su propia línea, alineada a la derecha: no se corta ni se achica nada.
 */
@Composable
private fun TituloConAccion(title: String, accion: @Composable () -> Unit) {
    Layout(
        content = {
            Text(text = title, style = AppTypography.labelField)
            Box { accion() }
        }
    ) { medibles, limites ->
        val libres = limites.copy(minWidth = 0, minHeight = 0)
        val ancho = limites.maxWidth
        val titulo = medibles[0].measure(libres)
        val enlace = medibles[1].measure(libres)
        val separacion = 8.dp.roundToPx()
        if (titulo.width + separacion + enlace.width <= ancho) {
            val alto = maxOf(titulo.height, enlace.height)
            layout(ancho, alto) {
                titulo.place(0, (alto - titulo.height) / 2)
                enlace.place(ancho - enlace.width, (alto - enlace.height) / 2)
            }
        } else {
            layout(ancho, titulo.height + enlace.height) {
                titulo.place(0, 0)
                enlace.place(ancho - enlace.width, titulo.height)
            }
        }
    }
}


// ============================================================
// 5. ENLACES DE AYUDA Y SOPORTE
// ============================================================

/**
 * Muestra las opciones de ayuda durante el registro.
 *
 * Incluye:
 * - Ver ayuda.
 * - Contactar soporte.
 *
 * Las acciones se reciben desde la pantalla que lo utiliza.
 */
@Composable
internal fun SupportLinks(
    onHelp: () -> Unit,
    onSupport: () -> Unit
) {

    // Organiza los elementos verticalmente y centrados
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // Pregunta que orienta al usuario
        Text(
            text = "¿Dudas con los datos del registro?",
            style = AppTypography.helper
        )

        // Espacio entre la pregunta y los enlaces
        Spacer(
            modifier = Modifier.height(8.dp)
        )

        // Organiza los dos enlaces horizontalmente
        Row(
            horizontalArrangement = Arrangement.spacedBy(
                16.dp
            )
        ) {

            // Abre la sección de ayuda
            AuthLink(
                text = "Ver ayuda",
                onClick = onHelp
            )

            // Abre la opción de contactar soporte
            AuthLink(
                text = "Contactar soporte",
                onClick = onSupport
            )
        }
    }
}


// ============================================================
// 6. BOTÓN PARA CONTINUAR CON GOOGLE
// ============================================================

/**
 * Botón visual para iniciar sesión con Google.
 *
 * Recibe la acción onClick desde la pantalla principal.
 *
 * Nota: este componente solo construye la interfaz.
 * La autenticación real debe implementarse por separado.
 */
@Composable
internal fun GoogleButton(
    onClick: () -> Unit
) {

    OutlinedButton(

        // Acción que se ejecuta al pulsar el botón
        onClick = onClick,

        // Configuración del tamaño del botón
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),

        // Bordes redondeados
        shape = RoundedCornerShape(12.dp),

        // Color de fondo del botón
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SurfaceCard
        )
    ) {

        // Letra G utilizada como representación
        // temporal del identificador de Google
        Text(
            text = "G",
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = Color(0xFF4285F4)
        )

        // Separación entre la letra y el texto
        Spacer(
            modifier = Modifier.width(12.dp)
        )

        // Texto que describe la acción del botón
        Text(
            text = "Continuar con Google",
            color = TextStrong
        )
    }
}


// ============================================================
// 7. DIVISOR ENTRE MÉTODOS DE AUTENTICACIÓN
// ============================================================

/**
 * Muestra un separador horizontal con el texto
 * "O continúa con".
 *
 * Se utiliza para distinguir el inicio de sesión
 * con Google de los demás métodos.
 */
@Composable
internal fun GoogleDivider() {

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {

        // Línea horizontal izquierda
        HorizontalDivider(
            modifier = Modifier.weight(1f)
        )

        // Texto central del separador
        Text(
            text = "O continúa con",

            modifier = Modifier.padding(
                horizontal = 12.dp
            ),

            style = AppTypography.caption
        )

        // Línea horizontal derecha
        HorizontalDivider(
            modifier = Modifier.weight(1f)
        )
    }
}


// ============================================================
// 8. CONTROL PARA MOSTRAR U OCULTAR CONTRASEÑA
// ============================================================

/**
 * Ojo para mostrar u ocultar una contraseña (igual que "Campo de clave" del Figma).
 *
 * Si visible es true muestra el ojo tachado ("Ocultar"); si es false, el ojo ("Ver").
 * La zona táctil es de 44 dp. El estado de visibilidad lo administra la pantalla que lo usa.
 */
@Composable
internal fun PasswordEye(
    visible: Boolean,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp)
    ) {
        Icon(
            imageVector = if (visible) IconoOjoTachado else IconoOjo,
            contentDescription = if (visible) "Ocultar contraseña" else "Mostrar contraseña",
            tint = TextMuted,
            modifier = Modifier.size(22.dp)
        )
    }
}

// Ojo y ojo tachado (Lucide "eye" y "eye-off"), privados para no editar AppIcons.kt, que comparte todo el equipo.
private fun iconoOjo(nombre: String, vararg trazos: String): ImageVector =
    ImageVector.Builder(
        name = nombre,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        trazos.forEach {
            addPath(
                pathData = addPathNodes(it),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }.build()

private val IconoOjo: ImageVector by lazy {
    iconoOjo(
        "Ojo",
        "M2.06 12.35a1 1 0 0 1 0-.7C3.42 7.51 7.36 4.5 12 4.5s8.58 3.01 9.94 7.15a1 1 0 0 1 0 .7C20.58 16.49 16.64 19.5 12 19.5s-8.58-3.01-9.94-7.15Z",
        "M12 9a3 3 0 1 1 0 6a3 3 0 1 1 0-6Z"
    )
}

private val IconoOjoTachado: ImageVector by lazy {
    iconoOjo(
        "OjoTachado",
        "M10.73 5.08A10.43 10.43 0 0 1 12 5c4.64 0 8.58 3.01 9.94 7.15a1 1 0 0 1 0 .7 10.75 10.75 0 0 1-1.44 2.62",
        "M14.08 14.16a3 3 0 0 1-4.24-4.24",
        "M17.48 17.5A10.75 10.75 0 0 1 12 19c-4.64 0-8.58-3.01-9.94-7.15a1 1 0 0 1 0-.7 10.75 10.75 0 0 1 4.45-5.14",
        "M2 2l20 20"
    )
}


/** Botón azul con borde de las ventanas de ayuda ("Recuperar contraseña", "Contactar soporte"). */
@Composable
internal fun BotonAyuda(texto: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(width = 1.dp, color = Primary),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SurfaceCard,
            contentColor = Primary
        )
    ) {
        Text(text = texto, color = Primary)
    }
}
