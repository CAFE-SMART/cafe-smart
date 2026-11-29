package com.cafesmart.app.viewmodel.contactos

import com.cafesmart.app.data.model.Productor
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.purchase.NuevoProductor

// Formulario de Contactos sin guardar (crear o modificar un productor o un cliente). Usa el mismo mecanismo que
// Compras y Ventas (BorradorDeOperacion: SavedStateHandle + preferencias, clave por cuenta y por variante). Solo hay
// un formulario abierto a la vez, así que basta un borrador por cuenta; dentro va si es productor o cliente, si es
// creación o edición y, en una edición, el id del contacto. Nunca se guarda solo: solo devuelve lo escrito.

/**
 * [id] null = contacto nuevo; si no, el contacto que se estaba modificando. [base] = cómo estaba ese contacto al
 * empezar a modificarlo: al recuperar se compara con el actual para no pisar en silencio un cambio posterior.
 */
data class BorradorContacto(val tipo: TipoContacto, val id: Long?, val datos: NuevoProductor, val base: NuevoProductor? = null) {

    fun codificar(): String = (listOf("v2", tipo.name, id?.toString().orEmpty()) + campos(datos) + campos(base)).joinToString("|")

    companion object {
        /** El borrador del formulario abierto, o null si no hay formulario o no se cambió nada. */
        fun de(estado: ContactosUiState): BorradorContacto? {
            if (estado.enEdicion == null && !estado.creando) return null
            val base = estado.enEdicion?.datosDeContacto()
            if (estado.datos == (base ?: NuevoProductor())) return null
            return BorradorContacto(estado.tipo, estado.enEdicion?.id, estado.datos, base)
        }
    }
}

/** null si el texto no es un borrador válido (versión desconocida o dañado): se ignora. */
fun decodificarBorradorContacto(texto: String?): BorradorContacto? = try {
    val p = texto?.split("|") ?: return null
    // v1 (sin base) es el formato anterior: se sigue leyendo para no perder un borrador ya guardado.
    val valido = (p.size == 7 && p[0] == "v1") || (p.size == 11 && p[0] == "v2")
    if (!valido) null
    else BorradorContacto(
        tipo = TipoContacto.valueOf(p[1]),
        id = p[2].takeIf { it.isNotEmpty() }?.toLong(),
        datos = leerCampos(p, 3) ?: return null,
        base = if (p.size == 11) leerCampos(p, 7) else null,
    )
} catch (e: IllegalArgumentException) {
    null
}

/** Aviso verde al recuperar el formulario, como en Compras y Ventas. */
fun avisoContactoRecuperado(tipo: TipoContacto): String =
    "Recuperamos tu ${if (tipo == TipoContacto.CLIENTES) "cliente" else "productor"} sin guardar."

/** Aviso rojo si el contacto que se estaba modificando ya no existe: los cambios no se aplican a otro. */
fun avisoContactoYaNoExiste(tipo: TipoContacto): String =
    "No recuperamos los cambios: ese ${if (tipo == TipoContacto.CLIENTES) "cliente" else "productor"} ya no está registrado."

/** Tipo de documento, documento, nombre y teléfono de un contacto: lo que se edita en el formulario. */
fun Productor.datosDeContacto() = NuevoProductor(tipoDocumento, documento, nombre, telefono)

/** Aviso rojo si el contacto recuperado cambió después de empezar a modificarlo: se muestra, no se pisa en silencio. */
fun avisoContactoCambioAntes(tipo: TipoContacto): String =
    "Ese ${if (tipo == TipoContacto.CLIENTES) "cliente" else "productor"} cambió después de tu edición. Revisa los datos antes de guardar."

/** Aviso rojo al guardar si el contacto cambió o se eliminó mientras se modificaba: no se guarda encima. */
fun avisoContactoCambioAlGuardar(tipo: TipoContacto, eliminado: Boolean): String {
    val quien = if (tipo == TipoContacto.CLIENTES) "cliente" else "productor"
    return if (eliminado) "No guardamos los cambios: ese $quien ya no está registrado."
    else "Ese $quien cambió mientras lo editabas. Revisa los datos y vuelve a guardar."
}

private fun campos(d: NuevoProductor?): List<String> =
    if (d == null) listOf("", "", "", "") else listOf(d.tipo.name, escapar(d.documento), escapar(d.nombre), escapar(d.telefono))

private fun leerCampos(p: List<String>, desde: Int): NuevoProductor? =
    if (p[desde].isEmpty()) null
    else NuevoProductor(TipoDocumento.valueOf(p[desde]), desescapar(p[desde + 1]), desescapar(p[desde + 2]), desescapar(p[desde + 3]))

private fun escapar(t: String) = t.replace("%", "%25").replace("|", "%7C")
private fun desescapar(t: String) = t.replace("%7C", "|").replace("%25", "%")
