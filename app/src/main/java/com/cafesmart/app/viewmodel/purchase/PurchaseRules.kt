package com.cafesmart.app.viewmodel.purchase

import com.cafesmart.app.viewmodel.limites.MENSAJE_PRECIO_RANGO
import com.cafesmart.app.viewmodel.limites.MENSAJE_PESO_RANGO
import com.cafesmart.app.viewmodel.limites.DIGITOS_PRECIO_KG
import com.cafesmart.app.viewmodel.limites.DIGITOS_PESO
import com.cafesmart.app.viewmodel.limites.AYUDA_PESO_RANGO
import com.cafesmart.app.viewmodel.limites.LimitesVigentes
import com.cafesmart.app.viewmodel.limites.PESO_MINIMO_KG
import com.cafesmart.app.viewmodel.limites.PESO_MAXIMO_KG
import com.cafesmart.app.data.purchase.CafeFormulario
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.purchase.ModoProductor
import com.cafesmart.app.data.purchase.NuevoProductor
import com.cafesmart.app.data.model.Productor
import com.cafesmart.app.data.purchase.CafeValidado
import com.cafesmart.app.data.model.TipoDocumento
import java.util.Calendar

// Reglas del registro de compra (validaciones y calculos): son parte de la logica del ViewModel.
// Estan en un archivo aparte como funciones puras (no dependen de Compose ni de Android)
// para poder probarlas con JUnit.

// Limites de peso y precio por kg: salen de viewmodel/limites/LimitesDeEntrada.kt (unica fuente de la app).
// Se conservan estos nombres como alias para no cambiar quien ya los usa.
@Deprecated("Usa LimitesVigentes.actuales.pesoMinimoKg (el usuario puede cambiarlo en Ajustes)")
const val PESO_MIN_KG = PESO_MINIMO_KG
@Deprecated("Usa LimitesVigentes.actuales.pesoMaximoKg (el usuario puede cambiarlo en Ajustes)")
const val PESO_MAX_KG = PESO_MAXIMO_KG

// ---------------- Paso 1: productor ----------------

// El Figma muestra 2 recientes y el boton "Ver más productores"
// const val: valor fijo que se conoce al compilar.
const val CANTIDAD_RECIENTES = 2

// true cuando el nombre o el documento (cedula o NIT) contienen lo que se busco.
// Productores y clientes se buscan igual, por eso la regla esta aparte.
// trim() quita los espacios de las puntas; ignoreCase ignora mayusculas.
fun coincideBusqueda(nombre: String, documento: String, busqueda: String): Boolean =
    nombre.contains(busqueda.trim(), ignoreCase = true) || documento.contains(busqueda.trim())

// Devuelve los productores cuyo nombre o documento contienen lo que se busco.
fun filtrarProductores(productores: List<Productor>, busqueda: String): List<Productor> =
    // isBlank: esta vacio o solo tiene espacios. Sin busqueda se devuelven todos.
    if (busqueda.isBlank()) {
        productores
    } else {
        // filter crea una lista nueva solo con los que cumplen la condicion.
        productores.filter { coincideBusqueda(it.nombre, it.documento, busqueda) }
    }

// Sin busqueda muestra solo los ultimos registrados ("Recientes"), salvo que se pida ver todos
// Decide que productores se ven: resultados, todos o solo los recientes.
fun productoresVisibles(productores: List<Productor>, busqueda: String): List<Productor> {
    // reversed() invierte la lista: los ultimos registrados quedan de primeros.
    val recientesPrimero = productores.reversed()
    return if (busqueda.isNotBlank()) {
        filtrarProductores(recientesPrimero, busqueda)
    } else {
        // take(n) toma solo los primeros n.
        recientesPrimero.take(CANTIDAD_RECIENTES)
    }
}

// true cuando hay que mostrar el boton "Ver más productores".
fun hayMasProductores(productores: List<Productor>, busqueda: String): Boolean =
    busqueda.isBlank() && productores.size > CANTIDAD_RECIENTES

// Lista de la hoja "Productores": todos, del mas reciente al mas antiguo, segun la busqueda.
fun productoresDeLaLista(productores: List<Productor>, busqueda: String): List<Productor> =
    filtrarProductores(productores.reversed(), busqueda)

// Validaciones y mensajes segun los requerimientos de Compras del equipo (RF-COM-01 a RF-COM-13).
// El diseno (etiquetas, ejemplos y ayudas de los campos) sigue el Figma.

const val NOMBRE_MAX = 30

// Quita espacios de mas: "  Juan   Perez " -> "Juan Perez"
fun normalizarEspacios(texto: String): String =
    // split parte el texto por espacios, filter quita los pedazos vacios y joinToString los une.
    texto.trim().split(" ").filter { it.isNotEmpty() }.joinToString(" ")

// RF-COM-05: una persona (cédula) se escribe solo con letras y espacios. Una empresa (NIT) también puede llevar
// números, punto y "&" ("Café 2000 S.A.S.", "Hermanos López & Cía"). Siempre hasta NOMBRE_MAX caracteres.
fun limpiarNombre(texto: String, tipo: TipoDocumento = TipoDocumento.CC): String =
    texto.filter {
        it.isLetter() || it == ' ' || (tipo == TipoDocumento.NIT && (it.isDigit() || it == '.' || it == '&'))
    }.take(NOMBRE_MAX)

// Ayuda visible del nombre, con el máximo y lo que se lleva escrito ("Solo letras. 12/30").
fun ayudaNombre(nombre: String, tipo: TipoDocumento): String =
    (if (tipo == TipoDocumento.NIT) "Letras, números, punto y &." else "Solo letras.") + " ${nombre.length}/$NOMBRE_MAX"

// RF-COM-04: solo digitos, sin puntos ni espacios; cedula y NIT hasta 10 digitos
// Deja solo digitos, maximo 10.
fun limpiarDocumento(texto: String): String = texto.filter { it.isDigit() }.take(10)

// Deja solo digitos, maximo 10.
fun limpiarTelefono(texto: String): String = texto.filter { it.isDigit() }.take(10)

// Lo que se escribe en el formulario de una persona (productor o cliente): cada campo se limpia al escribirlo.
// Son funciones de extension: se leen como "formulario.conDocumento(texto)" y devuelven un formulario nuevo.
// Al cambiar de tipo, el nombre se limpia otra vez (una persona no lleva numeros ni puntos; una empresa si).
fun NuevoProductor.conTipo(tipo: TipoDocumento): NuevoProductor =
    copy(tipo = tipo, nombre = normalizarEspacios(limpiarNombre(nombre, tipo)))

fun NuevoProductor.conDocumento(texto: String): NuevoProductor = copy(documento = limpiarDocumento(texto))

fun NuevoProductor.conNombre(texto: String): NuevoProductor = copy(nombre = limpiarNombre(texto, tipo))

fun NuevoProductor.conTelefono(texto: String): NuevoProductor = copy(telefono = limpiarTelefono(texto))

// Cada validacion devuelve el mensaje de error, o null si el valor es valido

// RF-COM-05: persona = nombre y apellido; empresa = su nombre
fun validarNombre(nombre: String, tipo: TipoDocumento): String? {
    // Separa el nombre en palabras para contar nombre y apellido.
    val palabras = normalizarEspacios(nombre).split(" ").filter { it.isNotEmpty() }
    // when revisa las condiciones en orden y devuelve la primera que se cumpla.
    return when {
        tipo == TipoDocumento.NIT && palabras.isEmpty() -> "Escribe el nombre de la empresa."
        tipo == TipoDocumento.NIT -> null
        palabras.size < 2 -> "Escribe tu nombre y apellido."
        // any: true si alguna palabra tiene menos de 2 letras (por ejemplo "Juan P").
        palabras.any { it.length < 2 } -> "Escribe tu nombre y apellido."
        else -> null
    }
}

// RF-COM-04: cedula de 6 a 10 digitos, NIT de 9 a 10, y que no este repetido
// Recibe los documentos ya registrados (de productores o de clientes) para detectar repetidos.
fun validarDocumento(documento: String, tipo: TipoDocumento, documentosRegistrados: List<String>): String? =
    when {
        documento.isEmpty() -> "Escribe solo números, sin puntos, comas ni espacios."
        tipo == TipoDocumento.CC && documento.length < 6 -> "La cédula debe tener entre 6 y 10 números."
        tipo == TipoDocumento.NIT && documento.length < 9 -> "El NIT debe tener 9 o 10 números."
        // contains: true si este documento ya esta en la lista.
        documento in documentosRegistrados -> "Este documento ya está registrado. Verifica en tu lista."
        else -> null
    }

// RF-COM-06: opcional; si se escribe, 10 digitos y empieza por 3
fun validarTelefono(telefono: String): String? =
    if (telefono.isEmpty() || (telefono.length == 10 && telefono.startsWith("3"))) {
        null
    } else {
        "Recuerda, tu celular debe tener 10 números y empezar por el 3."
    }

// El formulario es valido cuando ninguna validacion devuelve mensaje de error.
fun productorValido(datos: NuevoProductor, documentosRegistrados: List<String>): Boolean =
    validarNombre(datos.nombre, datos.tipo) == null &&
        validarDocumento(datos.documento, datos.tipo, documentosRegistrados) == null &&
        validarTelefono(datos.telefono) == null

// Convierte lo escrito en el formulario en un Productor.
fun crearProductor(datos: NuevoProductor): Productor =
    Productor(
        nombre = normalizarEspacios(datos.nombre),
        documento = datos.documento,
        tipoDocumento = datos.tipo,
        telefono = datos.telefono
    )

// Continuar del paso 1 se activa segun la opcion elegida.
fun puedeContinuarPaso1(modo: ModoProductor?, elegido: Productor?): Boolean =
    when (modo) {
        ModoProductor.REGISTRADO -> elegido != null
        ModoProductor.SIN_REGISTRAR -> true
        null -> false
    }

// Mensaje sobre "Continuar" que dice que falta (RF-COM-01 y RF-COM-02).
fun mensajePendientePaso1(modo: ModoProductor?, elegido: Productor?): String? =
    when {
        modo == null -> "Por favor, selecciona una opción para continuar el proceso."
        modo == ModoProductor.REGISTRADO && elegido == null -> "Elige un productor de la lista."
        else -> null
    }

// Cuando Room no logra guardar la compra (texto propuesto; falta confirmarlo con el equipo)
const val MENSAJE_ERROR_GUARDAR_COMPRA = "No pudimos registrar la compra. Inténtalo de nuevo."
// Cuando Room no logra guardar, modificar o leer productores (textos propuestos; falta confirmarlos con el equipo)
const val MENSAJE_ERROR_GUARDAR_PRODUCTOR = "No pudimos guardar el productor. Inténtalo de nuevo."
const val MENSAJE_ERROR_CARGAR_PRODUCTORES = "No pudimos cargar tus productores. Inténtalo de nuevo."
// Tras varios fallos seguidos al confirmar, ya no se deja reintentar (texto propuesto; falta confirmarlo con el equipo)
const val MAX_INTENTOS_GUARDAR_COMPRA = 3
const val MENSAJE_ERROR_GUARDAR_COMPRA_AGOTADO = "No pudimos registrar la compra. Cancela e inténtalo más tarde."

// RF-COM-02: cuando la busqueda no encuentra a nadie
const val SIN_RESULTADOS = "Lo siento, no pudimos encontrarlo. Prueba con otro nombre o cédula."

// ---------------- Paso 2: cafe ----------------

// Armados con los límites unificados (mismo texto de antes): cambiar un límite cambia el mensaje.
val MENSAJE_PESO: String get() = MENSAJE_PESO_RANGO
val MENSAJE_PRECIO: String get() = MENSAJE_PRECIO_RANGO

// RF-COM-09 (ajustado el 11 nov con Andrés): se escribe como en Colombia, con el punto para los miles y la coma
// para los decimales. "12.500" y "12500" son lo mismo (doce mil quinientos kg); "12,5" tiene decimales.
// Antes el punto también era decimal y "1.500" se registraba como 1,5 kg: un error grave para una compra.
// Hasta 5 enteros (99.999 kg) y 3 decimales. Devuelve el peso con punto decimal ("12500.5") para poder
// convertirlo con toDoubleOrNull; la vista lo muestra con pesoEnPantalla.
fun limpiarPeso(texto: String): String {
    // Los puntos son de miles: se quitan.
    val sinMiles = texto.replace(".", "")
    // indexOf devuelve la posicion de la primera coma, o -1 si no hay.
    val coma = sinMiles.indexOf(',')
    val entero = (if (coma == -1) sinMiles else sinMiles.substring(0, coma)).filter { it.isDigit() }.take(DIGITOS_PESO)
    if (coma == -1) return entero
    // Parte decimal: solo digitos (se ignoran otras comas) y maximo 3.
    val decimales = sinMiles.substring(coma + 1).filter { it.isDigit() }.take(3)
    return "$entero.$decimales"
}

// El peso guardado ("12500.5") como se ve en el campo: "12.500,5". Igual que el precio, con punto de miles.
fun pesoEnPantalla(peso: String): String {
    if (peso.isEmpty()) return ""
    val punto = peso.indexOf('.')
    val entero = if (punto == -1) peso else peso.substring(0, punto)
    val enteroTexto = if (entero.isEmpty()) "" else formatoMiles(entero.toLong())
    return if (punto == -1) enteroTexto else "$enteroTexto,${peso.substring(punto + 1)}"
}

// Ayuda del campo Peso: el limite y como se escriben los decimales, siempre visible.
val AYUDA_PESO: String get() = AYUDA_PESO_RANGO

// RF-COM-10: precio por kg en pesos enteros, solo digitos
fun limpiarPrecio(texto: String): String = texto.filter { it.isDigit() }.take(DIGITOS_PRECIO_KG)

// toDoubleOrNull convierte el texto en numero; devuelve null si no se puede.
fun pesoKg(cafe: CafeFormulario): Double? = cafe.peso.toDoubleOrNull()

// Convierte el texto del precio a numero despues de dejar solo digitos.
// Recibe el texto (no la tarjeta) para que Compras y Ventas usen las mismas reglas del precio.
fun precioKg(texto: String): Double? = limpiarPrecio(texto).toDoubleOrNull()

// Entre el peso minimo (1 kg) y el maximo vigentes.
fun pesoValido(cafe: CafeFormulario): Boolean {
    val peso = pesoKg(cafe)
    return peso != null && LimitesVigentes.actuales.pesoEnRango(peso)
}

// Entre el precio minimo y el maximo vigentes.
fun precioValido(texto: String): Boolean {
    val precio = precioKg(texto)
    return precio != null && LimitesVigentes.actuales.precioEnRango(precio)
}

// El error del campo aparece cuando ya se escribio algo y esta fuera de rango
fun errorPeso(cafe: CafeFormulario): String? {
    // ?: return null: si el campo esta vacio no hay error que mostrar.
    val peso = pesoKg(cafe) ?: return null
    return if (LimitesVigentes.actuales.pesoEnRango(peso)) null else MENSAJE_PESO
}

// El minimo ($1.000) se revisa cuando ya hay 4 digitos, para no marcar error mientras se escribe
fun errorPrecio(texto: String): String? {
    // ?: return null: si el campo esta vacio no hay error que mostrar.
    val precio = precioKg(texto) ?: return null
    val limites = LimitesVigentes.actuales
    val muyBajo = texto.length >= 4 && precio < limites.precioKgMinimoCop
    return if (muyBajo || precio > limites.precioKgMaximoCop) MENSAJE_PRECIO else null
}

// Al salir del campo ya no se esta escribiendo: cualquier precio fuera de rango se marca, aunque tenga
// menos de 4 digitos ("500"). Vacio no es error: lo avisa el mensaje sobre Continuar.
fun errorPrecioAlSalir(texto: String): String? {
    val precio = precioKg(texto) ?: return null
    return if (LimitesVigentes.actuales.precioEnRango(precio)) null else MENSAJE_PRECIO
}

// Convierte la tarjeta en un sublote, o null si falta algun dato o esta fuera de rango
fun crearSublote(cafe: CafeFormulario): CafeValidado? {
    val tipo = cafe.tipoCafe
    val calidad = cafe.calidad
    val peso = pesoKg(cafe)
    val precio = precioKg(cafe.precio)
    // Solo crea el sublote si todos los datos estan completos y en rango.
    return if (tipo != null && calidad != null && peso != null && precio != null &&
        pesoValido(cafe) && precioValido(cafe.precio)
    ) {
        CafeValidado(tipoCafe = tipo, calidad = calidad, pesoKg = peso, precioKg = precio)
    } else {
        null
    }
}

// Todas las tarjetas tienen sus datos completos y validos
// all: true si todas las tarjetas cumplen la condicion.
fun cafesCompletos(cafes: List<CafeFormulario>): Boolean = cafes.all { crearSublote(it) != null }

// Que le falta a una tarjeta "Café N" (RF-COM-07 a RF-COM-10)
// Solo cambian los textos (TextosPaso2.kt); las condiciones para avanzar son las mismas de antes.
fun loQueFaltaEnCafe(cafe: CafeFormulario): String? =
    when {
        tarjetaVacia(cafe) -> AVISO_TARJETA_VACIA
        cafe.tipoCafe == null -> AVISO_FALTA_TIPO
        cafe.calidad == null -> AVISO_FALTA_CALIDAD
        cafe.peso.isBlank() -> AVISO_FALTA_PESO
        !pesoValido(cafe) -> MENSAJE_PESO
        !precioValido(cafe.precio) -> MENSAJE_PRECIO
        else -> null
    }

// La tarjeta no tiene ningun dato todavia.
fun tarjetaVacia(cafe: CafeFormulario): Boolean =
    cafe.tipoCafe == null && cafe.calidad == null && cafe.peso.isBlank() && cafe.precio.isBlank()

// Mensaje sobre "Continuar" del paso 2: lo que falta en la primera tarjeta incompleta
fun mensajePendientePaso2(cafes: List<CafeFormulario>): String? {
    // indexOfFirst: posicion de la primera tarjeta incompleta, o -1 si todas estan bien.
    val indice = cafes.indexOfFirst { loQueFaltaEnCafe(it) != null }
    // Si todas estan completas no hay nada que avisar.
    if (indice == -1) return null
    val falta = loQueFaltaEnCafe(cafes[indice])
    // Con varias tarjetas se aclara en cual falta el dato.
    return if (cafes.size > 1) "Café ${indice + 1}: $falta" else falta
}

// RF-COM-11: solo se agrega otro cafe si los anteriores estan completos
// El boton sigue bloqueado igual; con la tarjeta vacia no se repite el aviso (el pie ya pide los datos).
fun mensajeAgregarCafe(cafes: List<CafeFormulario>): String? {
    val indice = cafes.indexOfFirst { crearSublote(it) == null }
    return if (indice == -1 || tarjetaVacia(cafes[indice])) null else "Recuerda terminar de diligenciar los datos de Café ${indice + 1} antes de agregar otro."
}

// Valor de un sublote: peso x precio por kg
fun totalDe(sublote: CafeValidado): Double = sublote.pesoKg * sublote.precioKg

// RF-COM-13: los totales suman lo que ya se ha escrito en todas las tarjetas
// sumOf suma el valor de cada tarjeta; ?: 0.0 usa cero si el peso aun no se ha escrito.
fun totalKg(cafes: List<CafeFormulario>): Double = cafes.sumOf { pesoKg(it) ?: 0.0 }

// Suma de peso x precio de cada tarjeta.
fun totalEstimado(cafes: List<CafeFormulario>): Double =
    cafes.sumOf { (pesoKg(it) ?: 0.0) * (precioKg(it.precio) ?: 0.0) }

// ---------------- Fecha ----------------

// Fecha de hoy con Calendar (existe en todas las versiones de Android).
// Calendar cuenta los meses desde 0 (enero = 0), por eso se suma 1
// Calendar.getInstance() trae la fecha actual del celular.
fun fechaDeHoy(): Fecha {
    val calendario = Calendar.getInstance()
    return Fecha(
        dia = calendario.get(Calendar.DAY_OF_MONTH),
        mes = calendario.get(Calendar.MONTH) + 1,
        anio = calendario.get(Calendar.YEAR)
    )
}
