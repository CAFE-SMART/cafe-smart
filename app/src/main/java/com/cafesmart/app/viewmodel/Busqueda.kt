package com.cafesmart.app.viewmodel

// Límite común de todas las barras de búsqueda (Historial financiero, Contactos, productores y clientes de Compras y
// Ventas y sus hojas). Solo aplica a búsquedas: los campos de formularios tienen sus propias validaciones.
const val MAX_CARACTERES_BUSQUEDA = 100

/**
 * Lo que queda de [texto] dentro del límite. Lo usan la barra (al escribir o pegar) y los ViewModels (para que el
 * estado guardado tampoco lo pase).
 */
fun limitarBusqueda(texto: String, maximo: Int = MAX_CARACTERES_BUSQUEDA): String =
    if (texto.length <= maximo) texto else texto.take(maximo)
