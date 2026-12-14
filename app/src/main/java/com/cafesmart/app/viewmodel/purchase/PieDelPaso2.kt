package com.cafesmart.app.viewmodel.purchase

// Cuanto pie fijo cabe en el paso 2 de Compras. El alto se divide entre la escala de letra:
// con la letra al doble, lo mismo ocupa casi el doble de alto.

// Alto minimo (dp) para dejar fijos el aviso de bodega y los totales sin tapar el formulario.
private const val ALTO_PIE_COMPLETO = 480f

// Alto libre minimo (dp), ya sin el teclado, para dejar "Continuar" sin tapar el campo que se escribe.
private const val ALTO_PIE_CON_TECLADO = 260f

fun cabeElPieCompleto(altoDp: Float, escalaLetra: Float): Boolean = altoDp / escalaLetra >= ALTO_PIE_COMPLETO

fun cabeElPie(altoLibreDp: Float, escalaLetra: Float): Boolean = altoLibreDp / escalaLetra >= ALTO_PIE_CON_TECLADO
