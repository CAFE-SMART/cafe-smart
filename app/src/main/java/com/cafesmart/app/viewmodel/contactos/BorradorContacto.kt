package com.cafesmart.app.viewmodel.contactos

import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.purchase.NuevoProductor

// Formulario de Contactos sin guardar (crear o modificar un productor o un cliente). Usa el mismo mecanismo que
// Compras y Ventas (BorradorDeOperacion: SavedStateHandle + preferencias, clave por cuenta y por variante). Solo hay
// un formulario abierto a la vez, así que basta un borrador por cuenta; dentro va si es productor o cliente, si es
// creación o edición y, en una edición, el id del contacto. Nunca se guarda solo: solo devuelve lo escrito.

/** [id] null = contacto nuevo; si no, el contacto que se estaba modificando. */
data class BorradorContacto(val tipo: TipoContacto, val id: Long?, val datos: NuevoProductor) {

    fun codificar(): String = listOf(
        "v1", tipo.name, id?.toString().orEmpty(), datos.tipo.name,
        escapar(datos.documento), escapar(datos.nombre), escapar(datos.telefono),
    ).joinToString("|")

    companion object {
        /** El borrador del formulario abierto, o null si no hay formulario o no se cambió nada. */
        fun de(estado: ContactosUiState): BorradorContacto? {
            if (estado.enEdicion == null && !estado.creando) return null
            val original = estado.enEdicion?.let { NuevoProductor(it.tipoDocumento, it.documento, it.nombre, it.telefono) }
                ?: NuevoProductor()
            if (estado.datos == original) return null
            return BorradorContacto(estado.tipo, estado.enEdicion?.id, estado.datos)
        }
    }
}

/** null si el texto no es un borrador válido (versión desconocida o dañado): se ignora. */
fun decodificarBorradorContacto(texto: String?): BorradorContacto? = try {
    val p = texto?.split("|") ?: return null
    if (p.size != 7 || p[0] != "v1") null
    else BorradorContacto(
        tipo = TipoContacto.valueOf(p[1]),
        id = p[2].takeIf { it.isNotEmpty() }?.toLong(),
        datos = NuevoProductor(TipoDocumento.valueOf(p[3]), desescapar(p[4]), desescapar(p[5]), desescapar(p[6])),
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

private fun escapar(t: String) = t.replace("%", "%25").replace("|", "%7C")
private fun desescapar(t: String) = t.replace("%7C", "|").replace("%25", "%")
