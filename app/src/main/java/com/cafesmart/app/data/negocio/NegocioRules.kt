package com.cafesmart.app.data.negocio

import com.cafesmart.app.data.local.NegocioEntity

// Reglas puras para pasar los datos del registro a la entidad Negocio. Probadas con JUnit.

/** Capacidad de bodega con la que empieza un negocio; se cambia en Ajustes · Capacidad de bodega. */
const val CAPACIDAD_BODEGA_PREDETERMINADA_KG = 3_000.0

/**
 * Arma el Negocio que se guarda al terminar el registro.
 * Quita los espacios de los extremos. El tipo se guarda con el nombre del enum (ver NegocioEntity).
 * La bodega empieza en [CAPACIDAD_BODEGA_PREDETERMINADA_KG] (el registro no pregunta la capacidad).
 */
fun negocioDesdeRegistro(
    uid: String,
    nombre: String,
    tipo: String,
    telefono: String,
    creadoEn: Long,
): NegocioEntity = NegocioEntity(
    uid = uid,
    nombre = nombre.trim(),
    tipo = tipo,
    telefono = telefono.trim(),
    capacidadBodegaKg = CAPACIDAD_BODEGA_PREDETERMINADA_KG,
    creadoEn = creadoEn,
)

/**
 * Negocio con la bodega en 3.000 kg si nunca se configuró (capacidad 0, como quedaban las cuentas creadas antes).
 * null si ya tiene una capacidad: esa se conserva (5.000, 8.000, 2.500...).
 */
fun conCapacidadInicial(negocio: NegocioEntity): NegocioEntity? =
    if (negocio.capacidadBodegaKg > 0) null else negocio.copy(capacidadBodegaKg = CAPACIDAD_BODEGA_PREDETERMINADA_KG)
