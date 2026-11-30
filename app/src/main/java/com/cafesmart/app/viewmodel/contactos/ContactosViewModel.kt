package com.cafesmart.app.viewmodel.contactos

import com.cafesmart.app.viewmodel.limitarBusqueda
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cafesmart.app.data.borradores.BorradorDeOperacion
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.Productor
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.purchase.NuevoProductor
import com.cafesmart.app.data.purchase.PurchaseRepository
import com.cafesmart.app.data.purchase.ResultadoEliminacion
import com.cafesmart.app.data.purchase.ResultadoProductor
import com.cafesmart.app.data.sale.ResultadoCliente
import com.cafesmart.app.data.sale.VentaRepository
import com.cafesmart.app.ui.components.AvisoUi
import com.cafesmart.app.ui.components.TipoAviso
import com.cafesmart.app.viewmodel.purchase.conDocumento
import com.cafesmart.app.viewmodel.purchase.conNombre
import com.cafesmart.app.viewmodel.purchase.conTelefono
import com.cafesmart.app.viewmodel.purchase.conTipo
import com.cafesmart.app.viewmodel.purchase.crearProductor
import com.cafesmart.app.viewmodel.purchase.normalizarEspacios
import com.cafesmart.app.viewmodel.purchase.validarDocumento
import com.cafesmart.app.viewmodel.purchase.validarNombre
import com.cafesmart.app.viewmodel.purchase.validarTelefono
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Normalizer

// Contactos registrados (ciclo 3, Amelia, orden 16): ver, buscar, agregar y editar productores y clientes.
// La pantalla espera el diseño aprobado por Andrés (Figma nodo 4355-1081).
// CLIENTES: se leen y guardan con el VentaRepository de Ventas en Room (PR #43, Katherine): son los mismos que
// elige y registra el paso 1 de Ventas. Sin ese repositorio quedan marcados como no disponibles.
// Los productores usan el repositorio de Compras que ya existe (Room): no hay otra base ni otra entidad, y editar
// conserva el id, así que las compras ya registradas siguen apuntando al mismo productor.
// Reutiliza las reglas de Compras (limpiar, validar y "documento repetido"): mismos mensajes en las dos pantallas.

enum class TipoContacto(val etiqueta: String) { PRODUCTORES("Productores"), CLIENTES("Clientes") }

const val ERROR_CARGAR_CONTACTOS = "No se pudieron cargar los contactos. Inténtalo de nuevo."

/** Qué se hizo con un contacto: decide el texto del aviso verde o rojo. */
enum class OperacionContacto { CREAR, ACTUALIZAR, ELIMINAR }

/**
 * Aviso de Contactos: «Cliente creado correctamente», «No se pudo actualizar el productor. Inténtalo nuevamente»...
 * El de éxito solo se arma cuando Room ya confirmó la operación.
 */
fun avisoContacto(operacion: OperacionContacto, esCliente: Boolean, exito: Boolean): AvisoUi {
    val quien = if (esCliente) "cliente" else "productor"
    val Quien = quien.replaceFirstChar { it.uppercase() }
    return if (exito) {
        val hecho = when (operacion) {
            OperacionContacto.CREAR -> "creado"
            OperacionContacto.ACTUALIZAR -> "actualizado"
            OperacionContacto.ELIMINAR -> "eliminado"
        }
        AvisoUi("$Quien $hecho correctamente", TipoAviso.EXITO)
    } else {
        AvisoUi(
            when (operacion) {
                OperacionContacto.CREAR -> "No se pudo crear el $quien. Inténtalo nuevamente"
                OperacionContacto.ACTUALIZAR -> "No se pudo actualizar el $quien. Inténtalo nuevamente"
                OperacionContacto.ELIMINAR -> "No se pudo eliminar el $quien"
            },
            TipoAviso.ERROR,
        )
    }
}
const val MENSAJE_DOCUMENTO_REPETIDO = "Este documento ya está registrado. Verifica en tu lista."

/**
 * Por qué no se elimina un contacto con historial, con la cantidad real y en singular o plural. Las compras y ventas
 * lo siguen mostrando; la regla final (desactivar, ocultar o impedir) es decisión del equipo.
 */
fun mensajeNoSeElimina(cantidad: Int, esCliente: Boolean): String {
    val operacion = if (esCliente) (if (cantidad == 1) "venta registrada" else "ventas registradas")
    else (if (cantidad == 1) "compra registrada" else "compras registradas")
    return "Este ${if (esCliente) "cliente" else "productor"} tiene $cantidad $operacion. Su historial está protegido."
}

/** Sin tildes, en minúsculas y con un solo espacio: "  José   PÉREZ" → "jose perez". */
fun normalizarBusqueda(texto: String): String =
    Normalizer.normalize(normalizarEspacios(texto).lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

/**
 * Busca por nombre (sin importar mayúsculas ni tildes) o por documento (solo dígitos, sin puntos: "900.123" encuentra
 * "900123456"). Texto vacío = todos, en el mismo orden.
 */
fun buscarContactos(productores: List<Productor>, texto: String): List<Productor> {
    val consulta = normalizarBusqueda(texto)
    if (consulta.isEmpty()) return productores
    val digitos = texto.filter { it.isDigit() }
    return productores.filter { p ->
        normalizarBusqueda(p.nombre).contains(consulta) ||
            (digitos.isNotEmpty() && digitos.length == texto.count { !it.isWhitespace() && it != '.' && it != '-' } &&
                p.documento.contains(digitos))
    }
}

/** Errores por campo del formulario de edición. Todos null = se puede guardar. */
data class ErroresContacto(val nombre: String? = null, val documento: String? = null, val telefono: String? = null) {
    val hayErrores: Boolean get() = nombre != null || documento != null || telefono != null
}

/**
 * Valida la edición de [id]: su propio documento actual NO cuenta como repetido; el de otro contacto sí.
 * Las reglas son las de Compras; aquí solo cambian los textos, porque se registran los datos de otra persona
 * ("Ingresa el nombre del productor") y no los propios ("Escribe tu nombre y apellido").
 */
fun validarContacto(id: Long, datos: NuevoProductor, todos: List<Productor>, esCliente: Boolean = false): ErroresContacto {
    val quien = if (esCliente) "cliente" else "productor"
    val persona = datos.tipo != TipoDocumento.NIT
    return ErroresContacto(
        nombre = validarNombre(datos.nombre, datos.tipo)?.let {
            when {
                !persona -> "Ingresa el nombre de la empresa."
                normalizarEspacios(datos.nombre).isEmpty() -> "Ingresa el nombre del $quien."
                else -> "Ingresa el nombre y el apellido del $quien."
            }
        },
        documento = validarDocumento(datos.documento, datos.tipo, todos.filter { it.id != id }.map { it.documento })?.let {
            if (datos.documento.isEmpty()) "Ingresa el documento del $quien, solo números." else it
        },
        telefono = validarTelefono(datos.telefono)?.let { "El celular debe tener 10 números y empezar por 3." },
    )
}

data class ContactosUiState(
    val tipo: TipoContacto = TipoContacto.PRODUCTORES,
    val busqueda: String = "",
    val productores: List<Productor> = emptyList(),
    // Clientes con la misma forma que un productor (nombre, documento, tipo y teléfono) para reutilizar la lista y
    // el formulario; se guardan como Cliente en su propia tabla.
    val clientes: List<Productor> = emptyList(),
    val clientesDisponibles: Boolean = false,
    val cargando: Boolean = true,
    val error: String? = null,
    val enEdicion: Productor? = null,
    val creando: Boolean = false,
    val datos: NuevoProductor = NuevoProductor(),
    val errores: ErroresContacto = ErroresContacto(),
    val guardando: Boolean = false,
    // Contacto que espera confirmación para eliminarse (diálogo Cancelar / Eliminar). null = sin diálogo.
    val porEliminar: Productor? = null,
    val eliminando: Boolean = false,
    // Diálogo cuando no se puede eliminar porque tiene compras o ventas. null = sin diálogo.
    val avisoEliminar: String? = null,
    // Aviso verde o rojo arriba (creado, actualizado, eliminado o el error). Se borra al terminar de mostrarse,
    // así no se repite al girar el teléfono ni al volver a la pantalla. null = sin aviso.
    val aviso: AvisoUi? = null,
    // Pestaña pedida con el formulario abierto y cambios sin guardar: espera «¿Descartar cambios?». null = nada pendiente.
    val cambioDeTipoPendiente: TipoContacto? = null,
) {
    /** Formulario abierto con datos distintos de los originales (los que se perderían al cerrarlo). */
    val hayCambiosSinGuardar: Boolean get() = BorradorContacto.de(this) != null

    /** Contactos de la pestaña elegida (productores o clientes). */
    val delTipo: List<Productor> get() = if (tipo == TipoContacto.PRODUCTORES) productores else clientes

    val visibles: List<Productor>
        get() = if (tipo == TipoContacto.CLIENTES && !clientesDisponibles) emptyList() else buscarContactos(delTipo, busqueda)
}

private fun Cliente.comoContacto() = Productor(id, nombre, documento, tipoDocumento, telefono)
private fun Productor.comoCliente() = Cliente(id, nombre, documento, tipoDocumento, telefono)

class ContactosViewModel(
    private val repositorio: PurchaseRepository,
    // Ventas en Room: clientes. null = todavía no conectado (la pestaña Clientes lo dice).
    private val clientesRepo: VentaRepository? = null,
    // Formulario sin guardar (mismo mecanismo que Compras y Ventas). null = sin borrador (pruebas y vistas previas).
    private val borrador: BorradorDeOperacion? = null,
) : ViewModel() {
    private val _estado = MutableStateFlow(ContactosUiState(clientesDisponibles = clientesRepo != null))
    val estado: StateFlow<ContactosUiState> = _estado

    // true hasta revisar el borrador guardado: mientras tanto no se guarda nada, para no borrarlo antes de usarlo.
    private var revisarBorrador = borrador != null

    init {
        cargar()
        if (borrador != null) {
            // Cada cambio del formulario se recuerda; cerrarlo (guardado, descartado o sin cambios) borra el borrador.
            viewModelScope.launch {
                _estado.collect { e -> if (!revisarBorrador) borrador.guardar(BorradorContacto.de(e)?.codificar()) }
            }
        }
    }

    /**
     * Abre el formulario que quedó sin guardar, ya con las listas cargadas para validarlo: si era una edición y ese
     * contacto ya no existe, no se aplica a otro y se avisa. No guarda nada: solo devuelve lo escrito.
     */
    private fun recuperarBorrador() {
        if (!revisarBorrador) return
        val b = decodificarBorradorContacto(borrador?.leer())
        // Un borrador de cliente sin clientes disponibles se deja como está (no se borra en silencio).
        if (b != null && b.tipo == TipoContacto.CLIENTES && !_estado.value.clientesDisponibles) return
        revisarBorrador = false
        if (b == null) return
        _estado.update { s ->
            val lista = if (b.tipo == TipoContacto.CLIENTES) s.clientes else s.productores
            val original = b.id?.let { id -> lista.firstOrNull { it.id == id } }
            if (b.id != null && original == null) {
                s.copy(aviso = AvisoUi(avisoContactoYaNoExiste(b.tipo), TipoAviso.ERROR))
            } else {
                // Si el contacto cambió después de empezar a modificarlo, se recupera lo escrito pero se avisa en rojo.
                val cambioAntes = original != null && b.base != null && original.datosDeContacto() != b.base
                s.copy(
                    tipo = b.tipo, enEdicion = original, creando = original == null, datos = b.datos,
                    errores = ErroresContacto(), error = null, cambioDeTipoPendiente = null,
                    aviso = if (cambioAntes) AvisoUi(avisoContactoCambioAntes(b.tipo), TipoAviso.ERROR)
                    else AvisoUi(avisoContactoRecuperado(b.tipo), TipoAviso.EXITO),
                )
            }
        }
    }

    fun cargar() {
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            try {
                val lista = repositorio.listarProductores()
                // Los más recientes primero, igual que el paso 1 de Ventas.
                val clientes = clientesRepo?.listarClientes().orEmpty().reversed().map { it.comoContacto() }
                _estado.update { it.copy(productores = lista, clientes = clientes, cargando = false) }
                recuperarBorrador()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _estado.update { it.copy(cargando = false, error = ERROR_CARGAR_CONTACTOS) }
            }
        }
    }

    // Al cambiar de pestaña se cierra la edición y se recargan las listas (un cliente pudo registrarse en Ventas).
    // Con cambios sin guardar no se cierra nada: se pide «¿Descartar cambios?» y la pestaña espera la respuesta.
    fun elegirTipo(tipo: TipoContacto) {
        val e = _estado.value
        if (e.tipo == tipo || e.guardando || e.eliminando) return
        if (e.hayCambiosSinGuardar) {
            _estado.update { it.copy(cambioDeTipoPendiente = tipo) }
            return
        }
        _estado.update { it.copy(tipo = tipo, enEdicion = null, creando = false, errores = ErroresContacto(), cambioDeTipoPendiente = null) }
        cargar()
    }

    /** «Seguir editando» tras pedir otra pestaña: todo queda igual (pestaña, formulario y borrador). */
    fun seguirEditando() = _estado.update { it.copy(cambioDeTipoPendiente = null) }

    /** «Descartar» tras pedir otra pestaña: cierra el formulario (borra su borrador) y cambia a la pestaña pedida. */
    fun descartarYCambiarDeTipo() {
        val destino = _estado.value.cambioDeTipoPendiente ?: return
        cancelarEdicion()
        elegirTipo(destino)
    }
    fun buscar(texto: String) {
        val limitado = limitarBusqueda(texto)
        if (limitado != _estado.value.busqueda) _estado.update { it.copy(busqueda = limitado) }
    }

    fun editar(productor: Productor) = _estado.update {
        it.copy(
            enEdicion = productor,
            creando = false,
            error = null,
            datos = NuevoProductor(productor.tipoDocumento, productor.documento, productor.nombre, productor.telefono),
            errores = ErroresContacto(),
        )
    }

    fun agregarProductor() = _estado.update {
        it.copy(enEdicion = null, creando = true, datos = NuevoProductor(), errores = ErroresContacto(), error = null)
    }

    fun cambiarTipoDocumento(tipo: TipoDocumento) = _estado.update { it.copy(datos = it.datos.conTipo(tipo)) }
    fun cambiarDocumento(texto: String) = _estado.update { it.copy(datos = it.datos.conDocumento(texto)) }
    fun cambiarNombre(texto: String) = _estado.update { it.copy(datos = it.datos.conNombre(texto)) }
    fun cambiarTelefono(texto: String) = _estado.update { it.copy(datos = it.datos.conTelefono(texto)) }
    fun cancelarEdicion() = _estado.update {
        it.copy(enEdicion = null, creando = false, errores = ErroresContacto(), cambioDeTipoPendiente = null)
    }

    /** Pide confirmar la eliminación del contacto que se está modificando. No borra nada todavía. */
    fun pedirEliminar() = _estado.update { if (it.enEdicion == null || it.guardando) it else it.copy(porEliminar = it.enEdicion) }
    fun cancelarEliminar() = _estado.update { if (it.eliminando) it else it.copy(porEliminar = null) }
    fun ocultarAvisoEliminar() = _estado.update { it.copy(avisoEliminar = null) }

    /** El aviso ya se mostró: se borra para que no vuelva a salir. */
    fun ocultarAviso() = _estado.update { it.copy(aviso = null) }

    /** Elimina el contacto confirmado. Si tiene compras o ventas no se borra y se explica por qué. */
    fun confirmarEliminar() {
        val estado = _estado.value
        val contacto = estado.porEliminar ?: return
        if (estado.eliminando) return
        val esCliente = estado.tipo == TipoContacto.CLIENTES
        _estado.update { it.copy(eliminando = true) }
        viewModelScope.launch {
            try {
                val r = if (esCliente) requireNotNull(clientesRepo).eliminarCliente(contacto.id)
                else repositorio.eliminarProductor(contacto.id)
                _estado.update { s ->
                    when (r) {
                        ResultadoEliminacion.Eliminado -> s.copy(
                            productores = if (esCliente) s.productores else s.productores.filter { it.id != contacto.id },
                            clientes = if (esCliente) s.clientes.filter { it.id != contacto.id } else s.clientes,
                            porEliminar = null, eliminando = false, enEdicion = null, creando = false,
                            aviso = avisoContacto(OperacionContacto.ELIMINAR, esCliente, exito = true),
                        )
                        is ResultadoEliminacion.ConOperaciones -> s.copy(
                            porEliminar = null, eliminando = false,
                            avisoEliminar = mensajeNoSeElimina(r.cantidad, esCliente),
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _estado.update {
                    it.copy(porEliminar = null, eliminando = false, aviso = avisoContacto(OperacionContacto.ELIMINAR, esCliente, exito = false))
                }
            }
        }
    }

    /** Valida y guarda en Room. Con errores no guarda nada y los muestra por campo. */
    fun guardar() {
        val estado = _estado.value
        val original = estado.enEdicion
        if (original == null && !estado.creando) return
        if (estado.guardando) return
        val esCliente = estado.tipo == TipoContacto.CLIENTES
        if (esCliente && clientesRepo == null) return
        val errores = validarContacto(original?.id ?: -1L, estado.datos, estado.delTipo, esCliente)
        if (errores.hayErrores) { _estado.update { it.copy(errores = errores) }; return }
        val editado = original?.copy(
            nombre = normalizarEspacios(estado.datos.nombre),
            documento = estado.datos.documento,
            tipoDocumento = estado.datos.tipo,
            telefono = estado.datos.telefono,
        ) ?: crearProductor(estado.datos)
        val operacion = if (original == null) OperacionContacto.CREAR else OperacionContacto.ACTUALIZAR
        _estado.update { it.copy(guardando = true, error = null, aviso = null) }
        viewModelScope.launch {
            try {
                // Una modificación se guarda solo si el contacto sigue como estaba al abrirlo: si cambió o se eliminó
                // mientras tanto, no se pisa; se muestra el actual con lo escrito para revisarlo (el borrador sigue).
                if (original != null) {
                    val actual = (if (esCliente) requireNotNull(clientesRepo).listarClientes().map { it.comoContacto() }
                    else repositorio.listarProductores()).firstOrNull { it.id == original.id }
                    if (actual == null || actual.datosDeContacto() != original.datosDeContacto()) {
                        _estado.update {
                            it.copy(
                                guardando = false, enEdicion = actual ?: original,
                                aviso = AvisoUi(avisoContactoCambioAlGuardar(it.tipo, eliminado = actual == null), TipoAviso.ERROR),
                            )
                        }
                        return@launch
                    }
                }
                val guardado: Productor? = if (esCliente) {
                    val repo = requireNotNull(clientesRepo)
                    val c = editado.comoCliente()
                    when (val r = if (original == null) repo.guardarCliente(c) else repo.actualizarCliente(c)) {
                        is ResultadoCliente.Guardado -> r.cliente.comoContacto()
                        ResultadoCliente.DocumentoRepetido -> null
                    }
                } else {
                    when (val r = if (original == null) repositorio.guardarProductor(editado) else repositorio.actualizarProductor(editado)) {
                        is ResultadoProductor.Guardado -> r.productor
                        ResultadoProductor.DocumentoRepetido -> null
                    }
                }
                if (guardado == null) {
                    _estado.update { it.copy(guardando = false, errores = ErroresContacto(documento = MENSAJE_DOCUMENTO_REPETIDO)) }
                } else _estado.update { s ->
                    fun List<Productor>.conGuardado() =
                        if (original == null) listOf(guardado) + this else map { if (it.id == guardado.id) guardado else it }
                    s.copy(
                        productores = if (esCliente) s.productores else if (original == null) s.productores + guardado else s.productores.conGuardado(),
                        clientes = if (esCliente) s.clientes.conGuardado() else s.clientes,
                        enEdicion = null, creando = false, guardando = false, errores = ErroresContacto(),
                        aviso = avisoContacto(operacion, esCliente, exito = true),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Los datos escritos se conservan y el formulario sigue abierto para reintentar.
                _estado.update { it.copy(guardando = false, aviso = avisoContacto(operacion, esCliente, exito = false)) }
            }
        }
    }
}
