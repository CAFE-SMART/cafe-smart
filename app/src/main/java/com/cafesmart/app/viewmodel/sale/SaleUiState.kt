package com.cafesmart.app.viewmodel.sale

import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.SubloteConLote
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.sale.ModoCliente
import com.cafesmart.app.data.sale.NuevoCliente
import com.cafesmart.app.data.sale.SubloteElegido
import com.cafesmart.app.viewmodel.purchase.CafeEnResumen
import com.cafesmart.app.viewmodel.purchase.SIN_RESULTADOS
import com.cafesmart.app.viewmodel.purchase.errorPrecio
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import com.cafesmart.app.viewmodel.purchase.fechaDeHoy
import com.cafesmart.app.viewmodel.inventory.redondearKg
import com.cafesmart.app.viewmodel.purchase.formatoDinero
import com.cafesmart.app.viewmodel.purchase.formatoFecha
import com.cafesmart.app.viewmodel.purchase.formatoKg
import com.cafesmart.app.viewmodel.purchase.pesoEnPantalla
import com.cafesmart.app.viewmodel.purchase.precioEnPantalla
import com.cafesmart.app.viewmodel.purchase.precioKg
import com.cafesmart.app.viewmodel.purchase.precioValido
import com.cafesmart.app.viewmodel.purchase.validarDocumento
import com.cafesmart.app.viewmodel.purchase.validarNombre
import com.cafesmart.app.viewmodel.purchase.validarTelefono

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
    val precios: Map<ClavePrecio, String> = emptyMap(),
    // Calidades cuyo campo de precio ya puede marcarse como pendiente: se salio de el o se pulso "Continuar".
    val preciosVisitados: Set<ClavePrecio> = emptySet(),
    // true desde que se pulsa "Continuar" del paso 2 faltando algo: solo entonces se avisa sobre el boton.
    val intentoContinuarPaso2: Boolean = false,
    // Lo que se escribio en el campo "Cantidad a vender" de cada sublote (por id). Se guarda aunque sea invalido,
    // para que la vista muestre lo escrito y su error; sin texto, el campo muestra la cantidad elegida.
    val textosCantidad: Map<Long, String> = emptyMap(),
    // Sublotes del inventario de Room, tambien los agotados (sublotesDelTipo ya los quita). Se leen con observarInventario.
    val inventario: List<SubloteConLote> = emptyList(),
    // Pestana del paso 2 ("Verde", "Seco"...)
    val tipoCafe: TipoCafe = TipoCafe.SECO,
    // Venta parcial (se eligen sublotes) o venta total (todo el cafe de la bodega)
    val modoVenta: ModoVenta = ModoVenta.PARCIAL,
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

    // El boton "Continuar" se ve activo siempre en "Cliente nuevo": si falta algo, al pulsarlo se marcan los campos.
    // En las demas opciones sigue apagado hasta elegir (el mensaje de encima dice que falta).
    val botonContinuarPaso1Activo: Boolean
        get() = !guardando && (subloteDeInventarioId == null || cargaSublote == CargaSubloteVenta.DISPONIBLE) &&
            (modo == ModoCliente.NUEVO || puedeContinuarPaso1(modo, cliente, nuevoCliente, clientes))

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
            val clave = ClavePrecio(tipoCafe, calidad)
            val elegidosDeCalidad = elegidos.filter { it.clave == clave }
            GrupoCalidad(
                calidad = calidad,
                etiqueta = "Calidad ${calidad.etiqueta.lowercase()}",
                resumen = resumenGrupo(sublotes.size, sublotes.sumOf { it.sublote.pesoDisponibleKg }),
                sublotes = sublotes.map { aPantalla(it) },
                precio = if (elegidosDeCalidad.isEmpty()) null else PrecioEnPantalla(
                    titulo = "Precio por kg · calidad ${calidad.etiqueta.lowercase()}",
                    texto = precioEnPantalla(textoPrecio(clave)),
                    error = errorEnCampoPrecio(clave),
                    ayuda = ayudaPrecio(costoPromedio(elegidosDeCalidad)),
                    costoTexto = "Te costó en promedio ${formatoDinero(costoPromedio(elegidosDeCalidad).toDouble())} por kg."
                ),
                subtotalTexto = if (elegidosDeCalidad.isNotEmpty() && cantidadesValidas && precioValido(textoPrecio(clave))) {
                    val precio = precioKg(textoPrecio(clave)) ?: 0.0
                    formatoDinero(elegidosDeCalidad.sumOf { subtotal(it.cantidadKg, precio) }.toDouble())
                } else {
                    null
                }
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
            cantidadValida = cantidadValida(cantidadDesdeTexto(textoCantidad(id)), disponible),
            quedanTexto = quedanTexto(id, disponible)
        )
    }

    private fun quedanTexto(id: Long, disponibleKg: Double): String? {
        val elegido = elegidos.firstOrNull { it.id == id } ?: return null
        if (!cantidadValida(cantidadDesdeTexto(textoCantidad(id)), disponibleKg)) return null
        val quedan = redondearKg(disponibleKg - elegido.cantidadKg)
        return if (quedan > 0) "Quedan ${formatoKg(quedan)}" else null
    }

    // Cada tipo y calidad que hay entre los sublotes elegidos pide su propio precio por kg.
    val clavesElegidas: List<ClavePrecio>
        get() = elegidos.map { it.clave }.distinct()
            .sortedWith(compareBy({ it.tipo.ordinal }, { it.calidad.ordinal }))

    // Las calidades de lo elegido (sin repetir), para los textos que no distinguen el tipo.
    val calidadesElegidas: List<Calidad>
        get() = Calidad.entries.filter { calidad -> elegidos.any { it.calidad == calidad } }

    // Cuantos sublotes hay elegidos en cada pestana (la pestana "Seco (2)").
    fun elegidosDelTipo(tipo: TipoCafe): Int = elegidos.count { it.sublote.tipoCafe == tipo }

    // Tipos de cafe que hay en la venta
    val tiposElegidos: List<TipoCafe>
        get() = elegidos.map { it.sublote.tipoCafe }.distinct().sortedBy { it.ordinal }

    // orEmpty(): si todavia no se escribio el precio de ese tipo y calidad devuelve texto vacio.
    private fun textoPrecio(clave: ClavePrecio): String = precios[clave].orEmpty()

    fun errorDePrecio(clave: ClavePrecio): String? = errorPrecio(textoPrecio(clave))

    // La calidad de la pestana activa (la forma corta que usan la pantalla y las pruebas de un solo tipo).
    fun errorDePrecio(calidad: Calidad): String? = errorDePrecio(ClavePrecio(tipoCafe, calidad))

    // Error del campo de precio: lo escrito mal se marca enseguida; lo que falta (o quedo corto), solo despues
    // de salir del campo o de pulsar "Continuar".
    private fun errorEnCampoPrecio(clave: ClavePrecio): String? =
        errorDePrecio(clave)
            ?: if (clave in preciosVisitados) mensajePrecioPendiente(clave.calidad, textoPrecio(clave)) else null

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
        get() = elegidos.all { cantidadValidaDe(it) }

    private fun cantidadValidaDe(elegido: SubloteElegido): Boolean =
        textosCantidad[elegido.id]?.let { cantidadValida(cantidadDesdeTexto(it), elegido.disponibleKg) }
            ?: (subloteDeInventarioId != elegido.id || cantidadValida(elegido.cantidadKg, elegido.disponibleKg))

    // El primer tipo de cafe (empezando por la pestana activa) con un precio o una cantidad por corregir; null si no hay.
    // "Continuar" pasa a esa pestana para que la persona vea lo que falta.
    val tipoConPendiente: TipoCafe?
        get() = (listOf(tipoCafe) + tiposElegidos.filter { it != tipoCafe }).firstOrNull { tipo ->
            clavesElegidas.any { it.tipo == tipo && !precioValido(textoPrecio(it)) } ||
                elegidos.any { it.sublote.tipoCafe == tipo && !cantidadValidaDe(it) }
        }

    // Redondeado a gramos: sumar decimales puede dar 4.999999 cuando son 5 kg y rechazaria una venta valida.
    val totalKg: Double
        get() = redondearKg(elegidos.sumOf { it.cantidadKg })

    // Cada sublote vale su cantidad por el precio de su calidad (0 mientras no se escribe el precio).
    val totalARecibir: Long
        get() = elegidos.sumOf { subtotal(it.cantidadKg, precioKg(textoPrecio(it.clave)) ?: 0.0) }

    val totalKgTexto: String
        get() = formatoKg(totalKg)

    val totalARecibirTexto: String
        get() = formatoDinero(totalARecibir.toDouble())

    // Con una cantidad vacía, en cero o mayor a la disponible, el total sería el de la última cantidad válida.
    // Para no mostrar una cifra que no coincide con los campos, el paso 2 muestra "—".
    val hayCantidadPorCorregir: Boolean
        get() = !cantidadesValidas

    val totalKgPaso2Texto: String
        get() = if (hayCantidadPorCorregir) "—" else totalKgTexto

    val totalARecibirPaso2Texto: String
        get() = if (hayCantidadPorCorregir) "—" else totalARecibirTexto

    // Posición (en "grupos") de la primera calidad con un precio o una cantidad por corregir; -1 si no hay.
    val indiceGrupoPorCorregir: Int
        get() = grupos.indexOfFirst { grupo ->
            grupo.precio != null &&
                (!precioValido(textoPrecio(ClavePrecio(tipoCafe, grupo.calidad))) || grupo.sublotes.any { it.elegido && !it.cantidadValida })
        }

    // "Continuar" del paso 2: hay al menos un sublote, cada cantidad escrita es valida, el total llega al minimo
    // de una venta y cada calidad elegida tiene un precio valido.
    // Mensaje cuando lo que se vende suma menos del minimo de una venta (null si no hay problema).
    val errorDeTotal: String?
        get() = errorTotalKg(totalKg, elegidos.isNotEmpty())

    val puedeContinuar: Boolean
        get() = elegidos.isNotEmpty() && cantidadesValidas && errorDeTotal == null &&
            clavesElegidas.all { precioValido(textoPrecio(it)) }

    // "Continuar" del paso 2 se puede pulsar apenas hay un sublote; si falta algo, al pulsarlo se marca.
    val botonContinuarPaso2Activo: Boolean
        get() = !guardando && elegidos.isNotEmpty()

    // Texto sobre "Continuar" del paso 2. Si hay un campo en rojo (precio o cantidad) solo avisa que se revise;
    // el error exacto esta en el campo. El minimo de kg no se repite: ya se ve en rojo arriba.
    // De los precios solo avisa despues de pulsar "Continuar".
    val mensajePendientePaso2: String?
        get() = when {
            elegidos.isEmpty() -> "Elige al menos un sublote para continuar."
            !cantidadesValidas -> if (elegidos.any { errorDeCantidad(it.id) != null }) {
                MENSAJE_REVISA_CAMPOS
            } else {
                "Escribe la cantidad a vender de cada sublote elegido."
            }
            errorDeTotal != null -> null
            intentoContinuarPaso2 && clavesElegidas.any { errorEnCampoPrecio(it) != null } -> MENSAJE_REVISA_CAMPOS
            else -> null
        }

    // ---------- Venta total ----------

    val modoTotal: Boolean
        get() = modoVenta == ModoVenta.TOTAL

    // Mensaje cuando no hay nada de cafe para una venta total (null si si hay)
    val mensajeSinCafeTotal: String?
        get() = if (sublotesVendibles.isEmpty()) "No tienes café disponible para vender." else null

    // Posicion (en "resumenTotal") del primer precio por escribir o corregir; -1 si no hay.
    val indiceResumenPorCorregir: Int
        get() = clavesElegidas.indexOfFirst { !precioValido(textoPrecio(it)) }

    // Todo el cafe que se puede vender (de todos los tipos y calidades); sin agotados.
    val sublotesVendibles: List<SubloteConLote>
        get() = tiposParaVender.flatMap { sublotesDelTipo(inventario, it) }

    // En "Venta total": un resumen por tipo y calidad, con su precio. Sale de lo elegido (que es todo el cafe).
    val resumenTotal: List<ResumenTipoCalidad>
        get() = clavesElegidas.map { clave ->
            val delGrupo = elegidos.filter { it.clave == clave }
            val texto = textoPrecio(clave)
            val costo = costoPromedio(delGrupo)
            ResumenTipoCalidad(
                clave = clave,
                titulo = "Café ${clave.tipo.etiqueta.lowercase()} · calidad ${clave.calidad.etiqueta.lowercase()}",
                resumen = resumenGrupo(delGrupo.size, delGrupo.sumOf { it.cantidadKg }),
                precio = PrecioEnPantalla(
                    titulo = "Precio por kg · ${clave.tipo.etiqueta.lowercase()} · calidad ${clave.calidad.etiqueta.lowercase()}",
                    texto = precioEnPantalla(texto),
                    error = errorEnCampoPrecio(clave),
                    ayuda = ayudaPrecio(costo),
                    costoTexto = "Te costó en promedio ${formatoDinero(costo.toDouble())} por kg."
                ),
                subtotalTexto = if (precioValido(texto)) {
                    val precio = precioKg(texto) ?: 0.0
                    formatoDinero(delGrupo.sumOf { subtotal(it.cantidadKg, precio) }.toDouble())
                } else {
                    null
                }
            )
        }

    // ---------- Venta desde un sublote (Paso 2 de 2) ----------

    // El sublote fijo de la venta, con sus textos. null si la venta no viene de un sublote o todavía no se eligió.
    val ventaDesdeSublote: VentaDesdeSubloteEnPantalla?
        get() {
            val elegido = elegidos.firstOrNull() ?: return null
            if (subloteDeInventarioId != elegido.id) return null
            if (cargaSublote != CargaSubloteVenta.DISPONIBLE && !guardando && !ventaRegistrada) return null
            val id = elegido.id
            val textoDelPrecio = textoPrecio(elegido.clave)
            return VentaDesdeSubloteEnPantalla(
                titulo = "Sublote $id",
                detalle = "${elegido.sublote.tipoCafe.etiqueta} · ${elegido.calidad.etiqueta}",
                disponibleTexto = formatoKg(elegido.disponibleKg),
                cantidadCampo = campoCantidad(id),
                errorCantidad = errorDeCantidad(id) ?: errorDeTotal,
                precioCampo = precioEnPantalla(textoDelPrecio),
                errorPrecio = errorEnCampoPrecio(elegido.clave)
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
            val precio = precioKg(textoPrecio(it.clave)) ?: 0.0
            CafeEnResumen(
                tipoCafe = it.sublote.tipoCafe.etiqueta,
                titulo = "${it.sublote.tipoCafe.etiqueta} · Sublote ${it.id}",
                calidad = "Calidad ${it.calidad.etiqueta.lowercase()}",
                detalle = "${formatoKg(it.cantidadKg)} × ${formatoDinero(precio)}",
                total = formatoDinero(subtotal(it.cantidadKg, precio).toDouble())
            )
        }

    // Linea "Café" de la pantalla final: el sublote, o cuantos sublotes si fueron varios (y de cuantos tipos).
    val cafeResumenTexto: String
        get() = when {
            elegidos.size == 1 -> cafesEnResumen.first().titulo
            tiposElegidos.size == 1 -> "${tiposElegidos.first().etiqueta} · ${elegidos.size} sublotes"
            else -> "${tiposElegidos.size} tipos de café · ${elegidos.size} sublotes"
        }

    // "Confirmar venta" desde un sublote: igual que "Continuar", se puede pulsar aunque falte el precio o la cantidad.
    // La fecha mala o el sublote no disponible si lo apagan.
    val botonConfirmarDesdeSubloteActivo: Boolean
        get() = !ventaRegistrada && continuarPaso1Habilitado && elegidos.isNotEmpty() && errorDeFecha == null

    // El aviso sobre ese boton aparece solo despues de pulsarlo.
    val mensajePendienteDesdeSublote: String?
        get() = if (intentoContinuarPaso2) mensajePendientePaso2 else null

    // "Confirmar venta": todo lo anterior esta bien y la venta no se ha registrado ya.
    val puedeConfirmar: Boolean
        get() = !ventaRegistrada && continuarPaso1Habilitado && puedeContinuar && errorDeFecha == null
}
