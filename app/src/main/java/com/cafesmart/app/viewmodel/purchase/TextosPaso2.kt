package com.cafesmart.app.viewmodel.purchase

import com.cafesmart.app.data.model.TipoCafe

// Textos del paso 2 de Compras ("¿Qué café compras?"). Vienen de la propuesta de Figma (frame 4499:1900) y de
// docs/validacion/compras-paso2/01-diagnostico-y-propuesta.md §6. Están juntos para cambiarlos en un solo lugar.

const val AYUDA_TIPO_CAFE = "Selecciona el tipo de café que estás comprando."
const val AYUDA_CALIDAD = "Elige la calidad del café según la clasificación de tu negocio."

// Leyenda junto a "Café N": explica el asterisco de los campos obligatorios.
const val LEYENDA_OBLIGATORIO = "* Obligatorio"

// Avisos sobre "Continuar": dicen lo que falta, sin repetir la ayuda de cada campo.
const val AVISO_TARJETA_VACIA = "Completa los campos obligatorios para continuar."
const val AVISO_FALTA_TIPO = "Selecciona el tipo de café."
const val AVISO_FALTA_CALIDAD = "Elige la calidad del café."
const val AVISO_FALTA_PESO = "Ingresa el peso del café en kg."

// Solo Verde y Seco tienen descripción. Pasilla y Trillado quedan sin texto hasta que el equipo confirme
// qué significan en el negocio: no se inventan definiciones.
val DESCRIPCION_TIPO: Map<TipoCafe, String> = mapOf(
    TipoCafe.VERDE to "Verde: café que aún requiere secado.",
    TipoCafe.SECO to "Seco: café que ya pasó por el proceso de secado."
)

// Descripción del tipo elegido en la tarjeta ("Verde", "Seco"...), o null si no tiene.
fun descripcionTipo(etiqueta: String?): String? =
    etiqueta?.let { TipoCafe.desdeEtiqueta(it) }?.let { DESCRIPCION_TIPO[it] }
