package com.cafesmart.app.data.negocio

import android.content.Context
import com.cafesmart.app.data.local.NegocioEntity

// Datos del negocio escritos al crear la cuenta que todavía no se han guardado en Room.
// Si Firebase crea la cuenta pero falla el guardado local, quedan aquí (por uid) para reintentar o completarse al
// volver a iniciar sesión. Solo nombre, tipo y celular: nunca la contraseña ni el correo.

data class NegocioPendiente(val nombre: String, val tipo: String, val telefono: String)

interface AlmacenNegocioPendiente {
    fun guardar(uid: String, pendiente: NegocioPendiente)
    fun leer(uid: String): NegocioPendiente?
    fun borrar(uid: String)

    companion object {
        fun de(context: Context): AlmacenNegocioPendiente = AlmacenNegocioPendientePreferencias(context)
    }
}

class AlmacenNegocioPendientePreferencias(context: Context) : AlmacenNegocioPendiente {
    private val prefs = context.applicationContext.getSharedPreferences("negocio_pendiente", Context.MODE_PRIVATE)

    override fun guardar(uid: String, pendiente: NegocioPendiente) {
        prefs.edit()
            .putString("$uid.nombre", pendiente.nombre)
            .putString("$uid.tipo", pendiente.tipo)
            .putString("$uid.telefono", pendiente.telefono)
            .commit()
    }

    override fun leer(uid: String): NegocioPendiente? {
        val nombre = prefs.getString("$uid.nombre", null) ?: return null
        val tipo = prefs.getString("$uid.tipo", null) ?: return null
        return NegocioPendiente(nombre, tipo, prefs.getString("$uid.telefono", "").orEmpty())
    }

    override fun borrar(uid: String) {
        prefs.edit().remove("$uid.nombre").remove("$uid.tipo").remove("$uid.telefono").commit()
    }
}

/**
 * Guarda en Room el negocio del registro, con la bodega en [CAPACIDAD_BODEGA_PREDETERMINADA_KG]. Primero deja los
 * datos como pendientes; si Room falla, la excepción sube y los pendientes se conservan para reintentar.
 * Es idempotente: el negocio tiene el uid como clave, así que reintentar no lo duplica.
 */
suspend fun registrarNegocio(
    uid: String,
    pendiente: NegocioPendiente,
    negocios: NegocioRepository,
    pendientes: AlmacenNegocioPendiente,
    ahora: Long,
) {
    pendientes.guardar(uid, pendiente)
    val actual = negocios.leer(uid)
    // Si ya existe (por ejemplo, un reintento que sí alcanzó a guardar), no se pisa lo que haya.
    if (actual == null) {
        negocios.guardar(negocioDesdeRegistro(uid, pendiente.nombre, pendiente.tipo, pendiente.telefono, ahora))
    }
    pendientes.borrar(uid)
}

/**
 * Al iniciar sesión: completa un registro pendiente y pone la bodega en 3.000 kg si nunca se configuró (capacidad 0).
 * No cambia una capacidad ya configurada ni los datos editados en Ajustes; no inventa un negocio sin datos.
 * Se puede llamar muchas veces: después de la primera no hace nada.
 * @return el negocio que quedó guardado, o null si la cuenta todavía no tiene negocio en este teléfono.
 */
suspend fun asegurarNegocio(
    uid: String,
    negocios: NegocioRepository,
    pendientes: AlmacenNegocioPendiente,
    ahora: Long,
): NegocioEntity? {
    val actual = negocios.leer(uid)
    if (actual == null) {
        val pendiente = pendientes.leer(uid) ?: return null
        val nuevo = negocioDesdeRegistro(uid, pendiente.nombre, pendiente.tipo, pendiente.telefono, ahora)
        negocios.guardar(nuevo)
        pendientes.borrar(uid)
        return nuevo
    }
    pendientes.borrar(uid)
    val conBodega = conCapacidadInicial(actual) ?: return actual
    negocios.guardar(conBodega)
    return conBodega
}
