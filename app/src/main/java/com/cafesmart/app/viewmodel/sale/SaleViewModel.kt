package com.cafesmart.app.viewmodel.sale

import com.cafesmart.app.viewmodel.limitarBusqueda
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.SubloteConLote
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.sale.ItemVenta
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.data.sale.ResultadoCliente
import com.cafesmart.app.data.sale.VentaRepository
import com.cafesmart.app.data.sale.NuevoCliente
import com.cafesmart.app.data.sale.SubloteElegido
import com.cafesmart.app.viewmodel.purchase.conDocumento
import com.cafesmart.app.viewmodel.purchase.conNombre
import com.cafesmart.app.viewmodel.purchase.conTelefono
import com.cafesmart.app.viewmodel.purchase.conTipo
import com.cafesmart.app.viewmodel.purchase.formatoKg
import com.cafesmart.app.viewmodel.purchase.limpiarPeso
import com.cafesmart.app.viewmodel.purchase.limpiarPrecio
import com.cafesmart.app.viewmodel.purchase.milisAFecha
import com.cafesmart.app.viewmodel.purchase.precioKg
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Ayudas de los campos de la venta desde un sublote (textos del Figma "Ventas · Desde inventario · Paso 2")
const val AYUDA_CANTIDAD_DESDE_SUBLOTE = "Puedes vender una parte o todo el sublote"
const val AYUDA_PRECIO_DESDE_SUBLOTE = "Define el precio al que se venderá este sublote"

// Cuando Room no logra guardar, modificar o leer clientes (textos propuestos; falta confirmarlos con el equipo)
const val MENSAJE_ERROR_CARGAR_CLIENTES = "No pudimos cargar tus clientes. Inténtalo de nuevo."
const val MENSAJE_ERROR_GUARDAR_CLIENTE = "No pudimos guardar el cliente. Inténtalo de nuevo."
// Cuando Room no logra registrar la venta, o ya no hay cafe suficiente (texto del Figma)
const val MENSAJE_ERROR_GUARDAR_VENTA = "Hubo un problema al guardar tu venta. Inténtalo de nuevo."

// ViewModel (MVVM): aqui esta la logica del registro de venta.
// Guarda el estado en un StateFlow y recibe las acciones de la vista.
// El repositorio de ventas y el inventario (Room) llegan por el constructor: asi las pruebas usan versiones falsas.
class SaleViewModel(
    private val repositorio: VentaRepository,
    private val inventario: InventoryRepository,
    // Recuperar una venta interrumpida (ver BorradorVenta). null = sin borrador (pruebas y vistas previas).
    private val borrador: com.cafesmart.app.data.borradores.BorradorDeOperacion? = null,
    // Sublote de "Vender sublote" (argumento de la ruta). null = venta normal.
    subloteInicialId: Long? = null,
) : ViewModel() {

    // _uiState es privado: solo el ViewModel puede cambiar el estado.
    private val _uiState = MutableStateFlow(
        SaleUiState(
            subloteDeInventarioId = subloteInicialId,
            cargaSublote = if (subloteInicialId != null) CargaSubloteVenta.CARGANDO else CargaSubloteVenta.GENERAL,
        )
    )
    // uiState es de solo lectura: la vista lo observa y se redibuja cuando cambia.
    val uiState: StateFlow<SaleUiState> = _uiState

    // Identificador de esta venta (RN-G-35): viaja en el borrador; si la app se interrumpe justo después de confirmar,
    // al confirmar otra vez el repositorio reconoce la venta ya guardada y no la duplica ni descuenta otra vez.
    private var operacionId: String = java.util.UUID.randomUUID().toString()

    // Borrador recuperado que espera los clientes y el inventario de Room para revisarse (BorradorVenta.aplicar).
    private var borradorPendiente: BorradorVenta? = null
    private var clientesListos = false
    private var inventarioListo = false

    init {
        if (borrador != null) {
            decodificarBorradorVenta(borrador.leer())?.let { recuperado ->
                recuperado.operacionId?.let { operacionId = it }
                borradorPendiente = recuperado
                // "Vender sublote" con otra venta sin terminar (normal o de otro sublote): no se pisa en silencio.
                // Se recupera esa venta y el sublote espera a que la persona elija (ventaDesdeSubloteEnEspera).
                if (subloteInicialId != null && recuperado.subloteDeInventarioId != subloteInicialId) {
                    _uiState.value = SaleUiState(ventaDesdeSubloteEnEspera = subloteInicialId)
                }
                // Si esa venta ya se había guardado (se confirmó y la app se cerró antes de borrar el borrador),
                // el borrador se descarta: no hay nada que recuperar.
                recuperado.operacionId?.let { id ->
                    viewModelScope.launch {
                        val yaGuardada = try { repositorio.operacionRegistrada(id) } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
                        if (yaGuardada) {
                            borradorPendiente = null
                            val enEspera = _uiState.value.ventaDesdeSubloteEnEspera
                            val subloteActual = _uiState.value.subloteDeInventarioId
                            reiniciarVenta()
                            // Ya no hay venta anterior que conservar: el sublote pedido empieza de cero.
                            (enEspera ?: subloteActual)?.let(::aplicarSublote)
                        }
                    }
                }
            }
            // Cada cambio se recuerda; un formulario vacío o una venta registrada borran el borrador. Mientras se
            // espera Room para revisar el recuperado no se guarda, para no perderlo.
            viewModelScope.launch {
                _uiState.collect { estado ->
                    if (borradorPendiente == null) borrador.guardar(BorradorVenta.de(estado, operacionId)?.codificar())
                }
            }
        }
    }

    // Aplica el borrador recuperado cuando ya llegaron los clientes y el inventario (para revisarlo contra Room).
    private fun intentarRecuperar() {
        val pendiente = borradorPendiente ?: return
        if (!clientesListos || !inventarioListo) return
        borradorPendiente = null
        _uiState.update { actual ->
            val r = pendiente.aplicar(actual)
            r.estado.copy(avisoRecuperacion = r.aviso, irAPaso = r.paso.takeIf { it > 1 })
        }
    }

    /** La vista avisa en qué paso está (se guarda en el borrador). */
    fun estaEnPaso(paso: Int) {
        if (_uiState.value.paso != paso) _uiState.update { it.copy(paso = paso) }
    }

    /** La vista ya navegó al paso recuperado. */
    fun pasoRecuperadoAbierto() = _uiState.update { it.copy(irAPaso = null) }

    fun ocultarAvisoRecuperacion() = _uiState.update { it.copy(avisoRecuperacion = null) }

    /** "Sí, cancelar": la venta se descarta y su borrador también. */
    fun cancelarVenta() {
        reiniciarVenta()
        borrador?.guardar(null)
    }

    // Lee los clientes guardados en Room. La vista lo pide al entrar al flujo de venta.
    fun cargarClientes() {
        viewModelScope.launch {
            try {
                recargarClientes()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Se queda la lista que ya habia; la venta "Sin registrar" sigue funcionando.
                _uiState.update { it.copy(errorCliente = MENSAJE_ERROR_CARGAR_CLIENTES) }
                // Sin la lista, un cliente recuperado no se puede comprobar: el borrador vuelve al paso 1.
                clientesListos = true
                intentarRecuperar()
            }
        }
    }

    private suspend fun recargarClientes() {
        val clientes = repositorio.listarClientes()
        // Un cliente editado en Contactos (mismo id) se ve con sus datos nuevos también si ya estaba elegido.
        _uiState.update { actual ->
            actual.copy(
                clientes = clientes,
                errorCliente = null,
                cliente = actual.cliente?.let { elegido -> clientes.firstOrNull { it.id == elegido.id && it.id != 0L } ?: elegido },
            )
        }
        clientesListos = true
        intentarRecuperar()
    }

    // Trabajo que lee el inventario; se guarda para no leerlo dos veces si la vista lo pide otra vez.
    private var lecturaInventario: Job? = null
    private var inventarioLeido: List<SubloteConLote>? = null

    fun observarInventario() {
        if (lecturaInventario?.isActive == true) return
        lecturaInventario = viewModelScope.launch {
            try {
                inventario.observarLotes().collect { lotes ->
                    val sublotes = lotes.flatMap { grupo -> grupo.sublotes.map { SubloteConLote(it, grupo.lote) } }
                    inventarioLeido = sublotes
                    _uiState.update { estado -> estado.conInventarioVigente(sublotes) }
                    inventarioListo = true
                    intentarRecuperar()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                inventarioLeido = null
                _uiState.update { estado ->
                    if (estado.subloteDeInventarioId == null) estado
                    else estado.copy(cargaSublote = CargaSubloteVenta.ERROR)
                }
            }
        }
    }

    private fun SaleUiState.conInventarioVigente(sublotes: List<SubloteConLote>): SaleUiState {
        val estado = copy(inventario = sublotes)
        val id = subloteDeInventarioId ?: return estado
        val actual = sublotes.firstOrNull { it.sublote.id == id }
            ?: return estado.copy(cargaSublote = CargaSubloteVenta.INEXISTENTE)
        val anterior = elegidos.firstOrNull { it.id == id }
        val disponible = actual.sublote.pesoDisponibleKg
        val aviso = if (anterior != null && anterior.disponibleKg != disponible && !guardando && !ventaRegistrada) {
            "La disponibilidad cambió a ${formatoKg(disponible)}. Revisa la cantidad a vender."
        } else avisoCambioSaldo
        val cantidadEscrita = textosCantidad[id]?.let(::cantidadDesdeTexto)
        val cantidad = cantidadEscrita?.takeIf { cantidadValida(it, disponible) } ?: anterior?.cantidadKg
        val carga = if (actual.sublote.estaAgotado) CargaSubloteVenta.AGOTADO else CargaSubloteVenta.DISPONIBLE
        return estado.copy(
            tipoCafe = actual.tipoCafe,
            cargaSublote = carga,
            avisoCambioSaldo = aviso,
            elegidos = when {
                cantidad != null -> listOf(SubloteElegido(actual, cantidad))
                carga == CargaSubloteVenta.DISPONIBLE -> listOf(SubloteElegido(actual, disponible))
                else -> emptyList()
            },
        )
    }

    // ---------------- Paso 1: cliente ----------------

    fun elegirModo(modo: ModoCliente) {
        val actual = _uiState.value
        if (actual.guardando || actual.guardandoCliente) return
        val reabrir = actual.nuevoSeleccionado && actual.hojaNuevoCliente == null
        if (modo == actual.modo && !reabrir) return
        // Al editar un cliente ya aceptado, Cancelar recupera el resumen anterior.
        val hoja = if (modo == ModoCliente.NUEVO) {
            when {
                !actual.nuevoSeleccionado -> HojaNuevoCliente(actual.modo, NuevoCliente())
                actual.resumenNuevoCliente != null -> HojaNuevoCliente(modo, actual.nuevoCliente)
                else -> HojaNuevoCliente(null, NuevoCliente())
            }
        } else null
        _uiState.value = actual.copy(
            modo = modo,
            hojaNuevoCliente = hoja,
            camposVisitados = camposConTexto(actual.nuevoCliente)
        )
    }

    fun aceptarNuevoCliente() {
        val actual = _uiState.value
        if (actual.hojaNuevoCliente == null) return
        _uiState.value = actual.copy(
            camposVisitados = CampoCliente.entries.toSet(),
            hojaNuevoCliente = if (clienteValido(actual.nuevoCliente, actual.clientes)) null else actual.hojaNuevoCliente
        )
    }

    fun cancelarNuevoCliente() {
        val actual = _uiState.value
        val hoja = actual.hojaNuevoCliente ?: return
        _uiState.value = actual.copy(
            modo = hoja.modoAnterior,
            nuevoCliente = hoja.datosAnteriores,
            camposVisitados = emptySet(),
            hojaNuevoCliente = null
        )
    }

    // Como en Compras, deslizar conserva lo escrito para poder retomarlo.
    fun cerrarHojaNuevoCliente() {
        _uiState.update { it.copy(hojaNuevoCliente = null) }
    }

    fun solicitarContinuarPaso1(alTerminar: () -> Unit) {
        val actual = _uiState.value
        if (actual.hojaNuevoCliente != null) return
        if (actual.nuevoSeleccionado && actual.resumenNuevoCliente == null) {
            elegirModo(ModoCliente.NUEVO)
        }
        continuarPaso1(alTerminar)
    }

    // La vista avisa cuando la persona sale de un campo de "Cliente nuevo": desde ahi su error se puede ver.
    fun salirDeCampoCliente(campo: CampoCliente) {
        val actual = _uiState.value
        // Al cambiar de opcion la tarjeta se cierra y el campo pierde el foco: eso no cuenta como visita.
        if (actual.modo != ModoCliente.NUEVO || campo in actual.camposVisitados) return
        _uiState.value = actual.copy(camposVisitados = actual.camposVisitados + campo)
    }

    fun cambiarBusqueda(texto: String) {
        val limitado = limitarBusqueda(texto)
        if (limitado == _uiState.value.busqueda) return
        _uiState.value = _uiState.value.copy(busqueda = limitado)
    }

    fun elegirCliente(cliente: Cliente) {
        if (_uiState.value.guardando) return
        _uiState.value = _uiState.value.copy(cliente = cliente)
    }

    // El formulario "Cliente nuevo" limpia cada campo al escribirlo, igual que el de "Productor nuevo".
    private fun cambiarNuevoCliente(cambio: (NuevoCliente) -> NuevoCliente) {
        _uiState.value = _uiState.value.let { it.copy(nuevoCliente = cambio(it.nuevoCliente)) }
    }

    fun cambiarTipoDocumento(tipo: TipoDocumento) = cambiarNuevoCliente { it.conTipo(tipo) }

    // Solo numeros, sin puntos, comas ni espacios
    fun cambiarDocumento(texto: String) = cambiarNuevoCliente { it.conDocumento(texto) }

    // Solo letras y espacios (una empresa tambien numeros, punto y "&")
    fun cambiarNombre(texto: String) = cambiarNuevoCliente { it.conNombre(texto) }

    fun cambiarTelefono(texto: String) = cambiarNuevoCliente { it.conTelefono(texto) }

    // Hoja "Clientes" (Ver más clientes)
    fun cambiarBusquedaLista(texto: String) {
        val limitado = limitarBusqueda(texto)
        if (limitado == _uiState.value.busquedaLista) return
        _uiState.value = _uiState.value.copy(busquedaLista = limitado)
    }

    // Al cerrar la hoja se limpia su buscador y se descarta la modificacion que quedo a medias,
    // para que la proxima vez abra desde cero
    fun cerrarLista() {
        _uiState.value = _uiState.value.copy(busquedaLista = "", clienteEnEdicion = null)
    }

    // "Editar": carga los datos del cliente en el formulario de la hoja
    fun editarCliente(cliente: Cliente) {
        _uiState.value = _uiState.value.copy(
            clienteEnEdicion = cliente,
            datosEdicion = NuevoCliente(
                tipo = cliente.tipoDocumento,
                documento = cliente.documento,
                nombre = cliente.nombre,
                telefono = cliente.telefono
            )
        )
    }

    private fun cambiarEdicion(cambio: (NuevoCliente) -> NuevoCliente) {
        _uiState.value = _uiState.value.let { it.copy(datosEdicion = cambio(it.datosEdicion)) }
    }

    fun cambiarTipoEdicion(tipo: TipoDocumento) = cambiarEdicion { it.conTipo(tipo) }

    fun cambiarDocumentoEdicion(texto: String) = cambiarEdicion { it.conDocumento(texto) }

    fun cambiarNombreEdicion(texto: String) = cambiarEdicion { it.conNombre(texto) }

    fun cambiarTelefonoEdicion(texto: String) = cambiarEdicion { it.conTelefono(texto) }

    // "Guardar cambios": lo modifica en Room y reemplaza al cliente en la lista (conservando su id) y, si estaba elegido, tambien ahi
    fun guardarEdicion() {
        val estado = _uiState.value
        val original = estado.clienteEnEdicion
        if (original == null || !estado.guardarEdicionHabilitado || estado.guardandoCliente) return
        val editado = crearCliente(estado.datosEdicion).copy(id = original.id)
        _uiState.update { it.copy(errorCliente = null, guardandoCliente = true) }
        viewModelScope.launch {
            try {
                when (repositorio.actualizarCliente(editado)) {
                    is ResultadoCliente.Guardado -> _uiState.update {
                        it.copy(
                            clientes = it.clientes.map { c -> if (c == original) editado else c },
                            cliente = if (it.cliente == original) editado else it.cliente,
                            clienteEnEdicion = null
                        )
                    }
                    // La copia estaba desactualizada: al recargarla, edicionDocumentoError muestra el aviso de siempre.
                    ResultadoCliente.DocumentoRepetido -> recargarClientes()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // No se pudo guardar: la hoja sigue abierta con lo escrito y se avisa.
                _uiState.update { it.copy(errorCliente = MENSAJE_ERROR_GUARDAR_CLIENTE) }
            } finally {
                // Termine bien, con documento repetido, con error o cancelado, se puede volver a tocar.
                _uiState.update { it.copy(guardandoCliente = false) }
            }
        }
    }

    // "Cancelar" en la modificacion: vuelve a la lista sin guardar
    fun cancelarEdicion() {
        _uiState.value = _uiState.value.copy(clienteEnEdicion = null)
    }

    // "Continuar" del paso 1. Con "Cliente nuevo" lo guarda en Room, lo agrega a la lista y lo deja elegido
    // (con el id real). Con las otras opciones no cambia nada: el cliente ya esta elegido.
    // Si falta algo no hace nada. [alTerminar] se llama solo cuando el paso 1 quedo listo (la vista navega al
    // paso 2); si el documento ya existia o no se pudo guardar, no se llama y la persona se queda en el paso 1.
    fun continuarPaso1(alTerminar: () -> Unit = {}) {
        val estado = _uiState.value
        if (!estado.continuarPaso1Habilitado) {
            // Con el formulario incompleto, pulsar "Continuar" marca en rojo todo lo que falta o esta mal.
            if (estado.botonContinuarPaso1Activo) {
                _uiState.update { it.copy(camposVisitados = CampoCliente.entries.toSet()) }
            }
            return
        }
        if (estado.modo != ModoCliente.NUEVO) {
            alTerminar()
            return
        }
        // Un segundo toque mientras se guarda el primero no hace nada: no se guarda dos veces ni se navega dos veces.
        if (estado.guardandoCliente) return
        val nuevo = crearCliente(estado.nuevoCliente)
        // Intento de envio: todos los campos cuentan como visitados. Si Room avisa que el documento ya existia,
        // el rojo se ve aunque la persona no haya salido del campo.
        _uiState.update { it.copy(errorCliente = null, guardandoCliente = true, camposVisitados = CampoCliente.entries.toSet()) }
        viewModelScope.launch {
            try {
                when (val resultado = repositorio.guardarCliente(nuevo)) {
                    // El cliente guardado ya trae su id: es el que se usa al registrar la venta.
                    is ResultadoCliente.Guardado -> {
                        _uiState.update {
                            it.copy(
                                clientes = it.clientes + resultado.cliente,
                                cliente = resultado.cliente,
                                modo = ModoCliente.REGISTRADO,
                                nuevoCliente = NuevoCliente(),
                                camposVisitados = emptySet(),
                                busqueda = ""
                            )
                        }
                        alTerminar()
                    }
                    // La copia estaba desactualizada: al recargarla, documentoError muestra el aviso de siempre.
                    ResultadoCliente.DocumentoRepetido -> recargarClientes()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // No se pudo guardar: lo escrito se conserva y se avisa para intentarlo de nuevo.
                _uiState.update { it.copy(errorCliente = MENSAJE_ERROR_GUARDAR_CLIENTE) }
            } finally {
                // Termine bien, con documento repetido, con error o cancelado, se puede volver a tocar.
                _uiState.update { it.copy(guardandoCliente = false) }
            }
        }
    }

    // ---------------- Venta desde el detalle de un sublote ----------------

    // El sublote viene fijo desde Inventario: se elige con todo su peso disponible y el flujo pasa a ser de 2 pasos.
    // Su disponibilidad se revisa con cada emisión del inventario (conInventarioVigente).
    // Si hay otra venta sin terminar (recuperada o en curso) no se pisa en silencio: queda en espera y la vista pregunta
    // (ventaDesdeSubloteEnEspera). Si la venta sin terminar es de este mismo sublote, simplemente se recupera.
    fun preseleccionarSublote(id: Long) {
        val actual = _uiState.value
        if (actual.guardando || actual.subloteDeInventarioId == id) return
        val pendiente = borradorPendiente
        if (pendiente != null && pendiente.subloteDeInventarioId == id) return
        // Sin borrador (pruebas y vistas previas) no hay venta guardada que proteger.
        if (borrador != null && (pendiente != null || BorradorVenta.de(actual, operacionId) != null)) {
            _uiState.update { it.copy(ventaDesdeSubloteEnEspera = id) }
            return
        }
        aplicarSublote(id)
    }

    /** "Seguir esa venta": se conserva la venta sin terminar y no se empieza la del sublote. */
    fun conservarVentaAnterior() = _uiState.update { it.copy(ventaDesdeSubloteEnEspera = null) }

    /** "Vender este sublote": se descarta la venta sin terminar (y su borrador) y empieza la del sublote. */
    fun venderSubloteEnEspera() {
        val id = _uiState.value.ventaDesdeSubloteEnEspera ?: return
        if (_uiState.value.guardando) return
        borradorPendiente = null
        reiniciarVenta()
        borrador?.guardar(null)
        aplicarSublote(id)
    }

    private fun aplicarSublote(id: Long) {
        _uiState.update { estado ->
            val seleccion = estado.copy(
                subloteDeInventarioId = id,
                cargaSublote = CargaSubloteVenta.CARGANDO,
                avisoCambioSaldo = null,
                ventaDesdeSubloteEnEspera = null,
                elegidos = emptyList(),
                precios = emptyMap(),
                textosCantidad = emptyMap(),
                preciosVisitados = emptySet(),
                intentoContinuarPaso2 = false,
            )
            inventarioLeido?.let { seleccion.conInventarioVigente(it) } ?: seleccion
        }
        observarInventario()
    }

    fun reintentarSublote() {
        if (_uiState.value.cargaSublote != CargaSubloteVenta.ERROR || _uiState.value.guardando) return
        _uiState.update { it.copy(cargaSublote = CargaSubloteVenta.CARGANDO) }
        observarInventario()
    }

    // ---------------- Paso 2: cafe ----------------

    // Cambia la pestana de tipo de cafe. La venta es de un solo tipo: lo elegido antes se borra.
    // Con la misma pestana no cambia nada.
    fun elegirTipoCafe(tipo: TipoCafe) {
        val estado = _uiState.value
        if (tipo == estado.tipoCafe) return
        _uiState.value = estado.copy(
            tipoCafe = tipo, elegidos = emptyList(), precios = emptyMap(), textosCantidad = emptyMap(), busquedaSublote = ""
        ).sinPreciosSueltos()
    }

    // Buscador del paso 2: solo filtra lo que se ve (lo elegido, cantidades y precios no cambian).
    fun cambiarBusquedaSublote(texto: String) {
        val limitado = limitarBusqueda(texto)
        if (limitado == _uiState.value.busquedaSublote) return
        _uiState.update { it.copy(busquedaSublote = limitado) }
    }

    // "Seleccionar todo": si ya estan todos elegidos los quita; si no, elige todos (a los ya elegidos
    // les respeta la cantidad que tenian).
    fun alternarTodos() {
        val estado = _uiState.value
        val delTipo = sublotesDelTipo(estado.inventario, estado.tipoCafe)
        _uiState.value = if (estado.todosElegidos) {
            estado.copy(elegidos = emptyList(), textosCantidad = emptyMap()).sinPreciosSueltos()
        } else {
            estado.copy(elegidos = delTipo.map { item ->
                estado.elegidos.firstOrNull { it.id == item.sublote.id } ?: SubloteElegido(item, item.sublote.pesoDisponibleKg)
            })
        }
    }

    // Marca o desmarca un sublote. Al marcarlo se vende todo lo que tiene disponible.
    fun alternarSublote(sublote: SubloteConLote) {
        val elegidos = _uiState.value.elegidos
        val id = sublote.sublote.id
        val nuevos = if (elegidos.any { it.id == id }) {
            // filterNot deja todos los sublotes menos el desmarcado.
            elegidos.filterNot { it.id == id }
        } else {
            elegidos + SubloteElegido(sublote, sublote.sublote.pesoDisponibleKg)
        }
        // Al marcar o desmarcar, el campo vuelve a mostrar la cantidad elegida (se borra lo escrito antes).
        _uiState.value = _uiState.value.copy(elegidos = nuevos, textosCantidad = _uiState.value.textosCantidad - id).sinPreciosSueltos()
    }

    // El precio es por calidad: si ya no queda un sublote elegido de esa calidad, su precio se borra.
    private fun SaleUiState.sinPreciosSueltos(): SaleUiState =
        copy(
            precios = precios.filterKeys { it in calidadesElegidas },
            preciosVisitados = preciosVisitados.filter { it in calidadesElegidas }.toSet(),
            intentoContinuarPaso2 = intentoContinuarPaso2 && elegidos.isNotEmpty(),
        )

    // Lo que la persona escribe en "Cantidad a vender". Se guarda el texto tal cual (limpiado como el peso de
    // Compras) para mostrarlo con su error; la cantidad elegida solo cambia cuando el valor es valido.
    fun escribirCantidad(subloteId: Long, texto: String) {
        if (_uiState.value.guardando) return
        val limpio = limpiarPeso(texto)
        val cantidad = cantidadDesdeTexto(limpio)
        val nuevos = _uiState.value.elegidos.map {
            if (it.id == subloteId && cantidadValida(cantidad, it.disponibleKg)) it.copy(cantidadKg = cantidad!!) else it
        }
        _uiState.value = _uiState.value.copy(
            elegidos = nuevos,
            textosCantidad = _uiState.value.textosCantidad + (subloteId to limpio)
        )
    }

    // Cambia cuantos kg se venden de un sublote. Si la cantidad no es valida no cambia nada.
    fun cambiarCantidad(subloteId: Long, cantidadKg: Double) {
        if (_uiState.value.guardando) return
        val nuevos = _uiState.value.elegidos.map {
            if (it.id == subloteId && cantidadValida(cantidadKg, it.disponibleKg)) it.copy(cantidadKg = cantidadKg) else it
        }
        // Un cambio por codigo (no por el campo) deja la cantidad elegida como texto del campo.
        _uiState.value = _uiState.value.copy(elegidos = nuevos, textosCantidad = _uiState.value.textosCantidad - subloteId)
    }

    // Empieza una venta desde cero (al cancelarla o despues de registrarla): sin cliente, sublotes ni precios.
    // Conserva los clientes registrados.
    // Conserva tambien el inventario, que ya tiene descontado lo vendido.
    fun reiniciarVenta() {
        if (_uiState.value.guardando) return
        // Una venta nueva es otra operación.
        operacionId = java.util.UUID.randomUUID().toString()
        _uiState.value = SaleUiState(clientes = _uiState.value.clientes, inventario = _uiState.value.inventario)
    }

    // Se guarda solo con digitos ("20000"); la vista recibe "20.000"
    fun cambiarPrecio(calidad: Calidad, texto: String) {
        if (_uiState.value.guardando) return
        val precios = _uiState.value.precios + (calidad to limpiarPrecio(texto))
        _uiState.value = _uiState.value.copy(precios = precios)
    }

    // Se salio del campo de precio de una calidad: desde ahora, si quedo sin llenar, se marca.
    fun salirDePrecio(calidad: Calidad) {
        val estado = _uiState.value
        if (calidad !in estado.calidadesElegidas) return
        _uiState.value = estado.copy(preciosVisitados = estado.preciosVisitados + calidad)
    }

    // "Continuar" del paso 2. true si se puede avanzar; si no, marca los precios que faltan y muestra el aviso.
    fun intentarContinuarPaso2(): Boolean {
        val estado = _uiState.value
        if (estado.guardando || estado.elegidos.isEmpty()) return false
        if (estado.puedeContinuar) return true
        _uiState.value = estado.copy(
            preciosVisitados = estado.preciosVisitados + estado.calidadesElegidas,
            intentoContinuarPaso2 = true,
            // Si el buscador oculta el campo que hay que corregir, se borra para que la lista pueda ir hasta el.
            busquedaSublote = if (estado.campoPorCorregirVisible) estado.busquedaSublote else "",
        )
        return false
    }

    // "Confirmar venta" desde un sublote: si falta algo lo marca; si no, guarda la venta.
    fun confirmarDesdeSublote() {
        if (intentarContinuarPaso2()) confirmarVenta()
    }

    // ---------------- Paso 3: confirmar ----------------

    // El calendario entrega milisegundos; aqui se convierten a Fecha
    fun cambiarFecha(millis: Long) {
        if (_uiState.value.guardando) return
        _uiState.value = _uiState.value.copy(fecha = milisAFecha(millis))
    }

    // "Regresar" en el aviso de error: lo quita sin registrar nada. La venta sigue lista para reintentar.
    fun descartarErrorAlGuardar() {
        _uiState.update { it.copy(errorAlGuardar = null) }
    }

    // "Confirmar venta": guarda la venta en Room (la Venta, su detalle y el descuento de kg, en una sola
    // transaccion). El inventario no se toca aqui: baja solo cuando Room emite la lista nueva (observarInventario).
    // Si falta algo, ya se esta guardando o ya se registro, no hace nada (asi no se guarda dos veces).
    // Si falla (tambien SinCafeSuficienteException) no queda nada guardado y sale el error para reintentar.
    fun confirmarVenta() {
        val estado = _uiState.value
        if (!estado.puedeConfirmar || estado.guardando || estado.ventaRegistrada) return
        // Cada sublote se vende al precio de su calidad, en pesos enteros.
        val items = estado.elegidos.map {
            ItemVenta(it.id, it.cantidadKg, (precioKg(estado.precios[it.calidad].orEmpty()) ?: 0.0).toLong())
        }
        _uiState.value = estado.copy(guardando = true, errorAlGuardar = null)
        viewModelScope.launch {
            try {
                repositorio.registrarVenta(estado.clienteDeLaVenta?.id, estado.fecha, items, operacionId)
                _uiState.update { it.copy(ventaRegistrada = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorAlGuardar = MENSAJE_ERROR_GUARDAR_VENTA) }
            } finally {
                // Termine bien, con error o cancelado, el boton vuelve a poder tocarse.
                _uiState.update { it.copy(guardando = false) }
            }
        }
    }
}

// Cantidad como se escribe en el campo: sin ".0" si es entera ("150") y con punto decimal si no ("25.5").
internal fun formatoKgCampo(kg: Double): String =
    if (kg % 1.0 == 0.0) kg.toLong().toString() else kg.toString()
