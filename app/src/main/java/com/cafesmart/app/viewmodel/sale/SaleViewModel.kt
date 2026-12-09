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
import com.cafesmart.app.viewmodel.purchase.CafeEnResumen
import com.cafesmart.app.viewmodel.purchase.SIN_RESULTADOS
import com.cafesmart.app.viewmodel.purchase.conDocumento
import com.cafesmart.app.viewmodel.purchase.conNombre
import com.cafesmart.app.viewmodel.purchase.conTelefono
import com.cafesmart.app.viewmodel.purchase.conTipo
import com.cafesmart.app.viewmodel.purchase.errorPrecio
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import com.cafesmart.app.viewmodel.purchase.fechaDeHoy
import com.cafesmart.app.viewmodel.inventory.redondearKg
import com.cafesmart.app.viewmodel.purchase.formatoDinero
import com.cafesmart.app.viewmodel.purchase.formatoFecha
import com.cafesmart.app.viewmodel.purchase.formatoKg
import com.cafesmart.app.viewmodel.purchase.limpiarPeso
import com.cafesmart.app.viewmodel.purchase.limpiarPrecio
import com.cafesmart.app.viewmodel.purchase.milisAFecha
import com.cafesmart.app.viewmodel.purchase.pesoEnPantalla
import com.cafesmart.app.viewmodel.purchase.precioEnPantalla
import com.cafesmart.app.viewmodel.purchase.precioKg
import com.cafesmart.app.viewmodel.purchase.precioValido
import com.cafesmart.app.viewmodel.purchase.validarDocumento
import com.cafesmart.app.viewmodel.purchase.validarNombre
import com.cafesmart.app.viewmodel.purchase.validarTelefono
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Un cliente tal como lo muestra la vista en la lista (textos ya listos)
data class ClienteEnPantalla(
    val cliente: Cliente,
    val nombre: String,
    // Por ejemplo "Cédula 16780012" o "NIT 9003421215"
    val documento: String,
    val elegido: Boolean
)

// Un sublote tal como lo muestra la vista en el paso 2 (textos ya listos)
data class SubloteEnPantalla(
    val sublote: SubloteConLote,
    // "Sublote 5"
    val titulo: String,
    // "200 kg disponibles · Comprado hace 6 días"
    val detalle: String,
    val elegido: Boolean,
    // Cantidad que se vende, como se ve en la tarjeta elegida: "150 kg"
    val cantidadTexto: String,
    // Lo que muestra el campo "Cantidad a vender" cuando se pulsa "Cambiar": "150" o lo que se escribio
    val cantidadCampo: String,
    // "Debe ser menor o igual a 200 kg." (ayuda siempre visible; si la cantidad pasa, sale como error)
    val ayudaCantidad: String,
    val errorCantidad: String?,
    // true si lo escrito en el campo sirve (mayor a 0 y sin pasar de lo disponible)
    val cantidadValida: Boolean
)

// Venta desde el detalle de un sublote (Figma "Ventas · Desde inventario · Paso 2"): lo que muestra la pantalla, ya listo.
enum class CargaSubloteVenta(val aviso: String?) {
    GENERAL(null),
    CARGANDO("Cargando el sublote…"),
    DISPONIBLE(null),
    INEXISTENTE("El sublote ya no existe. Vuelve al inventario para elegir otro."),
    AGOTADO("El sublote no tiene café disponible."),
    ERROR("No se pudo consultar el sublote. Intenta nuevamente."),
}

data class VentaDesdeSubloteEnPantalla(
    // "Sublote 1"
    val titulo: String,
    // "Verde · Regular"
    val detalle: String,
    // "120 kg"
    val disponibleTexto: String,
    // Lo que se ve en el campo "Cantidad a vender" y su error (el de la cantidad o el del mínimo de la venta)
    val cantidadCampo: String,
    val errorCantidad: String?,
    // Lo que se ve en el campo "Precio de venta por kg" ("15.000") y su error (null mientras no se escribe nada malo)
    val precioCampo: String,
    val errorPrecio: String?
)

// Campo "Precio por kg · calidad buena" que aparece cuando hay un sublote elegido de esa calidad
data class PrecioEnPantalla(
    val titulo: String,
    // Con punto de miles: "20.000"
    val texto: String,
    val error: String?,
    val ayuda: String
)

// Un grupo del paso 2: la etiqueta de una calidad, sus sublotes y (si hay alguno elegido) su precio
data class GrupoCalidad(
    val calidad: Calidad,
    // "Calidad buena"
    val etiqueta: String,
    // "2 sublotes · 280 kg"
    val resumen: String,
    val sublotes: List<SubloteEnPantalla>,
    val precio: PrecioEnPantalla?
)

// Estado del registro de venta.
// Los datos se guardan arriba; los valores con get() son lo que la vista muestra,
// ya calculados aqui, para que la vista no tenga logica.
data class SaleUiState(
    // Clientes registrados en Room, del mas antiguo al mas reciente (se leen con cargarClientes).
    val clientes: List<Cliente> = emptyList(),
    // Opcion elegida en el paso 1; null mientras no se elige ninguna
    val modo: ModoCliente? = null,
    // Lo que se escribio en el buscador de la tarjeta "Cliente registrado" y en el de la hoja "Clientes"
    val busqueda: String = "",
    val busquedaLista: String = "",
    // Lo que se va escribiendo en la tarjeta "Cliente nuevo"
    val nuevoCliente: NuevoCliente = NuevoCliente(),
    // Campos de "Cliente nuevo" de los que la persona ya salio: solo esos pueden marcarse en rojo.
    val camposVisitados: Set<CampoCliente> = emptySet(),
    // Cliente que se modifica en la hoja "Clientes" (null mientras se ve la lista) y lo que se va escribiendo
    val clienteEnEdicion: Cliente? = null,
    val datosEdicion: NuevoCliente = NuevoCliente(),
    // Cliente elegido de la lista; null mientras no se elige ninguno
    val cliente: Cliente? = null,
    val elegidos: List<SubloteElegido> = emptyList(),
    // Precio por kg de cada calidad, solo con digitos ("20000"); la vista lo muestra como "20.000"
    val precios: Map<Calidad, String> = emptyMap(),
    // Lo que se escribio en el campo "Cantidad a vender" de cada sublote (por id). Se guarda aunque sea invalido,
    // para que la vista muestre lo escrito y su error; sin texto, el campo muestra la cantidad elegida.
    val textosCantidad: Map<Long, String> = emptyMap(),
    // Sublotes del inventario de Room, tambien los agotados (sublotesDelTipo ya los quita). Se leen con observarInventario.
    val inventario: List<SubloteConLote> = emptyList(),
    // Pestana del paso 2 ("Verde", "Seco"...)
    val tipoCafe: TipoCafe = TipoCafe.SECO,
    // Hoy y la fecha de la venta (por defecto hoy); "Cambiar" en el paso 3 la modifica
    val hoy: Fecha = fechaDeHoy(),
    val fecha: Fecha = hoy,
    // true cuando se confirma la venta: evita registrarla dos veces
    val ventaRegistrada: Boolean = false,
    // true mientras se guarda la venta en Room: un segundo toque en "Confirmar venta" se ignora.
    val guardando: Boolean = false,
    // Mensaje cuando no se pudo guardar la venta; null si no hay error.
    val errorAlGuardar: String? = null,
    // Aviso cuando no se pudo leer o guardar un cliente (null si todo va bien).
    val errorCliente: String? = null,
    // true mientras se guarda o modifica un cliente en Room: un segundo toque se ignora
    val guardandoCliente: Boolean = false,
    // Sublote desde cuyo detalle se empezó la venta; null en la venta normal. Con él, el flujo es de 2 pasos.
    val subloteDeInventarioId: Long? = null,
    val cargaSublote: CargaSubloteVenta = CargaSubloteVenta.GENERAL,
    val avisoCambioSaldo: String? = null,
    // Paso en pantalla (1 cliente, 2 café, 3 confirmar): lo informa la vista y se guarda en el borrador.
    val paso: Int = 1,
    // Al recuperar un borrador: qué se recuperó o qué hay que corregir. null = sin aviso.
    val avisoRecuperacion: String? = null,
    // Paso al que la vista debe ir después de recuperar un borrador (una sola vez). null = ninguno.
    val irAPaso: Int? = null,
    // "Vender sublote" con otra venta sin terminar: el sublote espera hasta que la persona elija cuál seguir.
    val ventaDesdeSubloteEnEspera: Long? = null
) {
    // ---------- Paso 1: cliente ----------

    val registradoSeleccionado: Boolean
        get() = modo == ModoCliente.REGISTRADO

    val sinRegistrarSeleccionado: Boolean
        get() = modo == ModoCliente.SIN_REGISTRAR

    val nuevoSeleccionado: Boolean
        get() = modo == ModoCliente.NUEVO

    // Los clientes de la tarjeta "Cliente registrado": los recientes o los que coinciden con la busqueda.
    val clientesEnPantalla: List<ClienteEnPantalla>
        get() = clientesVisibles(clientes, busqueda).map { aPantalla(it) }

    val tituloLista: String
        get() = if (busqueda.isBlank()) "Recientes" else "Resultados"

    // Mensaje cuando no hay clientes para mostrar (null si si hay)
    val mensajeListaVacia: String?
        get() = when {
            clientesEnPantalla.isNotEmpty() -> null
            busqueda.isBlank() -> "Aún no tienes clientes registrados. Usa \"Cliente nuevo\" para crear uno."
            else -> SIN_RESULTADOS
        }

    val hayMasClientes: Boolean
        get() = hayMasClientes(clientes, busqueda)

    // La hoja "Clientes" (Ver más clientes): todos, segun su propio buscador.
    val clientesEnLista: List<ClienteEnPantalla>
        get() = clientesDeLaLista(clientes, busquedaLista).map { aPantalla(it) }

    val mensajeSinResultadosLista: String?
        get() = if (clientesEnLista.isEmpty()) SIN_RESULTADOS else null

    val esEmpresa: Boolean
        get() = nuevoCliente.tipo == TipoDocumento.NIT

    // Cada campo se marca en rojo solo despues de visitarlo (entrar y salir) con un valor que no sirve.
    val documentoError: String?
        get() = errorDocumentoNuevo(nuevoCliente, clientes, nuevoSeleccionado && CampoCliente.DOCUMENTO in camposVisitados)

    val nombreError: String?
        get() = errorNombreNuevo(nuevoCliente, nuevoSeleccionado && CampoCliente.NOMBRE in camposVisitados)

    val telefonoError: String?
        get() = errorTelefonoNuevo(nuevoCliente, nuevoSeleccionado && CampoCliente.TELEFONO in camposVisitados)

    // Modificar cliente: el documento del propio cliente no cuenta como repetido.
    private val clientesSinElEditado: List<Cliente>
        get() = clientes.filter { it != clienteEnEdicion }

    val edicionEsEmpresa: Boolean
        get() = datosEdicion.tipo == TipoDocumento.NIT

    val edicionDocumentoError: String?
        get() = validarDocumento(datosEdicion.documento, datosEdicion.tipo, documentosDe(clientesSinElEditado))

    val edicionNombreError: String?
        get() = validarNombre(datosEdicion.nombre, datosEdicion.tipo)

    val edicionTelefonoError: String?
        get() = validarTelefono(datosEdicion.telefono)

    val guardarEdicionHabilitado: Boolean
        get() = clienteValido(datosEdicion, clientesSinElEditado)

    val continuarPaso1Habilitado: Boolean
        get() = !guardando && (subloteDeInventarioId == null || cargaSublote == CargaSubloteVenta.DISPONIBLE) &&
            puedeContinuarPaso1(modo, cliente, nuevoCliente, clientes)

    // Texto sobre "Continuar" que dice que falta (null cuando ya se puede continuar).
    val mensajePendientePaso1: String?
        get() = cargaSublote.aviso ?: mensajePendientePaso1(modo, cliente, nuevoCliente, clientes, camposVisitados)

    // A quien se le vende: el cliente elegido, o null cuando es "Sin registrar" (Venta.clienteId = null).
    val clienteDeLaVenta: Cliente?
        get() = if (modo == ModoCliente.REGISTRADO) cliente else null

    // Convierte un cliente en la fila que muestra la vista
    private fun aPantalla(cliente: Cliente) = ClienteEnPantalla(
        cliente = cliente,
        nombre = cliente.nombre,
        documento = documentoTexto(cliente),
        elegido = cliente == this.cliente
    )

    // ---------- Paso 2: cafe ----------

    private val sublotesDelTipo: List<SubloteConLote>
        get() = sublotesDelTipo(inventario, tipoCafe)

    private fun estaElegido(sublote: SubloteConLote): Boolean = elegidos.any { it.id == sublote.sublote.id }

    // Pestanas de tipo de cafe y la que esta activa
    val tipos: List<TipoCafe>
        get() = tiposParaVender

    // Mensaje cuando no hay cafe de este tipo para vender (null si si hay)
    val mensajeSinCafe: String?
        get() = if (sublotesDelTipo.isEmpty()) "No tienes café ${tipoCafe.etiqueta.lowercase()} disponible para vender." else null

    // "Seleccionar todo": cuantos hay elegidos de los que se pueden vender
    val textoSeleccionarTodo: String
        get() = textoSeleccionados(sublotesDelTipo.count { estaElegido(it) }, sublotesDelTipo.size)

    val todosElegidos: Boolean
        get() = sublotesDelTipo.isNotEmpty() && sublotesDelTipo.all { estaElegido(it) }

    // Algunos pero no todos: la casilla muestra un "-"
    val algunosElegidos: Boolean
        get() = !todosElegidos && sublotesDelTipo.any { estaElegido(it) }

    val grupos: List<GrupoCalidad>
        get() = sublotesDelTipo.groupBy { it.calidad }.map { (calidad, sublotes) ->
            val elegidosDeCalidad = elegidos.filter { it.calidad == calidad }
            GrupoCalidad(
                calidad = calidad,
                etiqueta = "Calidad ${calidad.etiqueta.lowercase()}",
                resumen = resumenGrupo(sublotes.size, sublotes.sumOf { it.sublote.pesoDisponibleKg }),
                sublotes = sublotes.map { aPantalla(it) },
                precio = if (elegidosDeCalidad.isEmpty()) null else PrecioEnPantalla(
                    titulo = "Precio por kg · calidad ${calidad.etiqueta.lowercase()}",
                    texto = precioEnPantalla(textoPrecio(calidad)),
                    // Con el precio sin escribir se marca el campo con lo que falta; escrito mal, con su propio error.
                    error = errorDePrecio(calidad) ?: mensajePrecioPendiente(calidad, textoPrecio(calidad)).takeIf { textoPrecio(calidad).isEmpty() },
                    ayuda = ayudaPrecio(costoPromedio(elegidosDeCalidad))
                )
            )
        }

    private fun aPantalla(item: SubloteConLote): SubloteEnPantalla {
        val id = item.sublote.id
        val disponible = item.sublote.pesoDisponibleKg
        return SubloteEnPantalla(
            sublote = item,
            titulo = "Sublote $id",
            detalle = "${formatoKg(disponible)} disponibles · ${textoIngreso(diasDesde(item.sublote.fechaIngreso, hoy), item.sublote.secadoId != null)}",
            elegido = estaElegido(item),
            cantidadTexto = formatoKg(elegidos.firstOrNull { it.id == id }?.cantidadKg ?: 0.0),
            cantidadCampo = campoCantidad(id),
            ayudaCantidad = mensajeCantidad(disponible),
            errorCantidad = errorDeCantidad(id),
            cantidadValida = cantidadValida(cantidadDesdeTexto(textoCantidad(id)), disponible)
        )
    }

    // Cada calidad que hay entre los sublotes elegidos pide su propio precio por kg.
    val calidadesElegidas: List<Calidad>
        get() = Calidad.entries.filter { calidad -> elegidos.any { it.calidad == calidad } }

    // orEmpty(): si todavia no se escribio el precio de esa calidad devuelve texto vacio.
    private fun textoPrecio(calidad: Calidad): String = precios[calidad].orEmpty()

    fun errorDePrecio(calidad: Calidad): String? = errorPrecio(textoPrecio(calidad))

    // Texto del campo "Cantidad a vender" de un sublote: lo escrito, o la cantidad elegida si no se ha tocado.
    fun textoCantidad(subloteId: Long): String =
        textosCantidad[subloteId] ?: elegidos.firstOrNull { it.id == subloteId }?.cantidadKg?.let(::formatoKgCampo).orEmpty()

    // Lo que se ve en el campo: coma para decimales y punto para miles, como en Compras.
    fun campoCantidad(subloteId: Long): String = pesoEnPantalla(textoCantidad(subloteId))

    // Error de la cantidad escrita: solo aparece cuando pasa de lo disponible (con el campo vacio o en 0 no hay error).
    fun errorDeCantidad(subloteId: Long): String? {
        val elegido = elegidos.firstOrNull { it.id == subloteId } ?: return null
        val escrito = textosCantidad[subloteId]
            ?: if (subloteDeInventarioId == subloteId) formatoKgCampo(elegido.cantidadKg) else return null
        return errorCantidad(cantidadDesdeTexto(escrito), elegido.disponibleKg)
    }

    // Cada cantidad escrita debe ser valida (mayor a 0 y sin pasar de lo disponible); lo no escrito ya es valido.
    private val cantidadesValidas: Boolean
        get() = elegidos.all { elegido ->
            textosCantidad[elegido.id]?.let { cantidadValida(cantidadDesdeTexto(it), elegido.disponibleKg) }
                ?: (subloteDeInventarioId != elegido.id || cantidadValida(elegido.cantidadKg, elegido.disponibleKg))
        }

    // Redondeado a gramos: sumar decimales puede dar 4.999999 cuando son 5 kg y rechazaria una venta valida.
    val totalKg: Double
        get() = redondearKg(elegidos.sumOf { it.cantidadKg })

    // Cada sublote vale su cantidad por el precio de su calidad (0 mientras no se escribe el precio).
    val totalARecibir: Long
        get() = elegidos.sumOf { subtotal(it.cantidadKg, precioKg(textoPrecio(it.calidad)) ?: 0.0) }

    val totalKgTexto: String
        get() = formatoKg(totalKg)

    val totalARecibirTexto: String
        get() = formatoDinero(totalARecibir.toDouble())

    // "Continuar" del paso 2: hay al menos un sublote, cada cantidad escrita es valida, el total llega al minimo
    // de una venta y cada calidad elegida tiene un precio valido.
    // Mensaje cuando lo que se vende suma menos del minimo de una venta (null si no hay problema).
    val errorDeTotal: String?
        get() = errorTotalKg(totalKg, elegidos.isNotEmpty())

    val puedeContinuar: Boolean
        get() = elegidos.isNotEmpty() && cantidadesValidas && errorDeTotal == null &&
            calidadesElegidas.all { precioValido(textoPrecio(it)) }

    // Un precio de 1 a 3 digitos no sale en rojo mientras se escribe: el aviso dice de que calidad es.
    private fun avisoPrecioSinMarcar(): String? =
        calidadesElegidas.firstOrNull { errorDePrecio(it) == null && textoPrecio(it).isNotEmpty() && !precioValido(textoPrecio(it)) }
            ?.let { "Revisa el precio por kg de la calidad ${it.etiqueta.lowercase()}." }

    // Texto sobre "Continuar" del paso 2. Si hay un campo en rojo (precio o cantidad) solo avisa que se revise;
    // el error exacto esta en el campo. El minimo de kg no se repite: ya se ve en rojo arriba.
    val mensajePendientePaso2: String?
        get() = when {
            elegidos.isEmpty() -> "Elige al menos un sublote para continuar."
            !cantidadesValidas -> if (elegidos.any { errorDeCantidad(it.id) != null }) {
                MENSAJE_REVISA_CAMPOS
            } else {
                "Escribe la cantidad a vender de cada sublote elegido."
            }
            errorDeTotal != null -> null
            calidadesElegidas.any { mensajePrecioPendiente(it, textoPrecio(it)) != null } -> avisoPrecioSinMarcar() ?: MENSAJE_REVISA_CAMPOS
            else -> null
        }

    // ---------- Venta desde un sublote (Paso 2 de 2) ----------

    // El sublote fijo de la venta, con sus textos. null si la venta no viene de un sublote o todavía no se eligió.
    val ventaDesdeSublote: VentaDesdeSubloteEnPantalla?
        get() {
            val elegido = elegidos.firstOrNull() ?: return null
            if (subloteDeInventarioId != elegido.id) return null
            if (cargaSublote != CargaSubloteVenta.DISPONIBLE && !guardando && !ventaRegistrada) return null
            val id = elegido.id
            val textoDelPrecio = textoPrecio(elegido.calidad)
            return VentaDesdeSubloteEnPantalla(
                titulo = "Sublote $id",
                detalle = "${elegido.sublote.tipoCafe.etiqueta} · ${elegido.calidad.etiqueta}",
                disponibleTexto = formatoKg(elegido.disponibleKg),
                cantidadCampo = campoCantidad(id),
                errorCantidad = errorDeCantidad(id) ?: errorDeTotal,
                precioCampo = precioEnPantalla(textoDelPrecio),
                errorPrecio = errorDePrecio(elegido.calidad)
            )
        }

    // ---------- Paso 3: confirmar ----------

    // Cliente de la venta como se ve en el resumen; "Sin registrar" cuando no se eligio ninguno.
    val clienteTexto: String
        get() = clienteDeLaVenta?.nombre ?: "Sin registrar"

    // "Cédula 16780012" / "NIT 9003421215"; null cuando la venta es sin registrar.
    val clienteDocumentoTexto: String?
        get() = clienteDeLaVenta?.let(::documentoTexto)

    val fechaResumenTexto: String
        get() = formatoFecha(fecha)

    val fechaMilis: Long
        get() = fechaAMilis(fecha)

    val errorDeFecha: String?
        get() = errorFecha(fecha, hoy, elegidos)

    // Un cafe del resumen por cada sublote vendido: "Seco · Sublote 5", "150 kg × $ 20.000" y su total.
    val cafesEnResumen: List<CafeEnResumen>
        get() = elegidos.map {
            val precio = precioKg(textoPrecio(it.calidad)) ?: 0.0
            CafeEnResumen(
                tipoCafe = it.sublote.tipoCafe.etiqueta,
                titulo = "${it.sublote.tipoCafe.etiqueta} · Sublote ${it.id}",
                calidad = "Calidad ${it.calidad.etiqueta.lowercase()}",
                detalle = "${formatoKg(it.cantidadKg)} × ${formatoDinero(precio)}",
                total = formatoDinero(subtotal(it.cantidadKg, precio).toDouble())
            )
        }

    // Linea "Café" de la pantalla final: el sublote, o cuantos sublotes si fueron varios.
    val cafeResumenTexto: String
        get() = if (elegidos.size == 1) cafesEnResumen.first().titulo else "${tipoCafe.etiqueta} · ${elegidos.size} sublotes"

    // "Confirmar venta": todo lo anterior esta bien y la venta no se ha registrado ya.
    val puedeConfirmar: Boolean
        get() = !ventaRegistrada && continuarPaso1Habilitado && puedeContinuar && errorDeFecha == null
}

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
        if (_uiState.value.guardando) return
        val actual = _uiState.value
        if (actual.modo == modo) return
        // Al cambiar de opcion se reinicia lo visitado: "Cliente nuevo" abre neutro y solo marca lo que ya tenia texto.
        _uiState.value = actual.copy(modo = modo, camposVisitados = camposConTexto(actual.nuevoCliente))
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
        if (!estado.continuarPaso1Habilitado) return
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
        _uiState.value = estado.copy(tipoCafe = tipo, elegidos = emptyList(), precios = emptyMap(), textosCantidad = emptyMap())
    }

    // "Seleccionar todo": si ya estan todos elegidos los quita; si no, elige todos (a los ya elegidos
    // les respeta la cantidad que tenian).
    fun alternarTodos() {
        val estado = _uiState.value
        val delTipo = sublotesDelTipo(estado.inventario, estado.tipoCafe)
        _uiState.value = if (estado.todosElegidos) {
            estado.copy(elegidos = emptyList(), textosCantidad = emptyMap(), precios = emptyMap())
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
        copy(precios = precios.filterKeys { it in calidadesElegidas })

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
private fun formatoKgCampo(kg: Double): String =
    if (kg % 1.0 == 0.0) kg.toLong().toString() else kg.toString()
