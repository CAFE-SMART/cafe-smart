package com.cafesmart.app.viewmodel.sale

import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.viewmodel.purchase.cabeElPie
import com.cafesmart.app.viewmodel.purchase.cabeElPieCompleto

// Reglas puras del paso 2 de Ventas que usa la pantalla: buscador de sublotes, claves estables de la lista
// y cuanto pie fijo cabe. Sin Android, para probarlas sin emulador.

// Aviso sobre "Continuar" del paso 2 cuando hay un campo en rojo: puede faltar un dato o estar mal escrito.
// (El de "Cliente nuevo" sigue siendo MENSAJE_REVISA_CAMPOS: alli solo faltan datos.)
const val MENSAJE_REVISA_CAMPOS_PASO2 = "Revisa los campos en rojo: faltan datos o hay valores no válidos."

const val MENSAJE_SIN_SUBLOTES_BUSQUEDA = "No encontramos sublotes con ese número. Prueba con otro o borra la búsqueda."

const val PLACEHOLDER_BUSCAR_SUBLOTE = "Buscar por número de sublote"

// Lo escrito en el buscador sirve si, sin la palabra "sublote", espacios ni "#", son solo digitos contenidos en el
// numero del sublote ("5", "Sublote 5", "#12"). Vacio = todos. Con letras no coincide ninguno.
fun coincideBusquedaSublote(subloteId: Long, busqueda: String): Boolean {
    val limpio = busqueda.lowercase().replace("sublote", "").filterNot { it.isWhitespace() || it == '#' }
    if (limpio.isEmpty()) return true
    return limpio.all { it.isDigit() } && subloteId.toString().contains(limpio)
}

// Claves estables de la lista del paso 2: no dependen de la posicion, asi el salto al error sirve aunque el
// buscador oculte filas o cambie el orden.
fun claveGrupo(calidad: Calidad): String = "calidad-${calidad.name}"
fun clavePrecio(calidad: Calidad): String = "precio-${calidad.name}"
fun claveCantidad(subloteId: Long): String = "cantidad-$subloteId"

// "1 sublote elegido" / "3 sublotes elegidos"
fun textoSublotesElegidos(cantidad: Int): String = when (cantidad) {
    0 -> "Ningún sublote elegido"
    1 -> "1 sublote elegido"
    else -> "$cantidad sublotes elegidos"
}

// "3 sublotes · 450 kg"
fun resumenSublotesKg(cantidad: Int, kgTexto: String): String =
    "$cantidad ${if (cantidad == 1) "sublote" else "sublotes"} · $kgTexto"

// Cuanto del pie fijo se muestra.
enum class ModoPiePaso2 {
    // Contador, totales grandes, aviso y "Continuar".
    COMPLETO,
    // Pantalla baja (telefono girado o letra grande): contador y total en una linea, al lado del boton si cabe.
    COMPACTO,
    // Teclado abierto: solo el aviso y "Continuar", para dejar ver el campo que se escribe.
    SOLO_BOTON,
    // Teclado abierto y casi sin alto: el pie se oculta hasta cerrar el teclado (como en Compras).
    OCULTO
}

// altoDp: alto libre de la pantalla (ya sin el teclado). Reutiliza los umbrales de Compras (PieDelPaso2.kt).
fun modoPiePaso2(altoDp: Float, escalaLetra: Float, tecladoAbierto: Boolean): ModoPiePaso2 = when {
    tecladoAbierto && !cabeElPie(altoDp, escalaLetra) -> ModoPiePaso2.OCULTO
    tecladoAbierto -> ModoPiePaso2.SOLO_BOTON
    cabeElPieCompleto(altoDp, escalaLetra) -> ModoPiePaso2.COMPLETO
    else -> ModoPiePaso2.COMPACTO
}
