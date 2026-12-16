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
// Solo vive durante la edición. El borrador conserva los datos, nunca una ventana abierta.
data class HojaNuevoCliente(
    val modoAnterior: ModoCliente?,
    val datosAnteriores: NuevoCliente
)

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
    val hojaNuevoCliente: HojaNuevoCliente? = null,
    // Lo que se va escribiendo en la hoja "Cliente nuevo"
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
    // Calidades cuyo campo de precio ya puede marcarse como pendiente: se salio de el o se pulso "Continuar".
    val preciosVisitados: Set<Calidad> = emptySet(),
    // true desde que se pulsa "Continuar" del paso 2 faltando algo: solo entonces se avisa sobre el boton.
    val intentoContinuarPaso2: Boolean = false,
    // Lo que se escribio en el campo "Cantidad a vender" de cada sublote (por id). Se guarda aunque sea invalido,
    // para que la vista muestre lo escrito y su error; sin texto, el campo muestra la cantidad elegida.
    val textosCantidad: Map<Long, String> = emptyMap(),
    // Sublotes del inventario de Room, tambien los agotados (sublotesDelTipo ya los quita). Se leen con observarInventario.
    val inventario: List<SubloteConLote> = emptyList(),
    // Pestana del paso 2 ("Verde", "Seco"...)
    val tipoCafe: TipoCafe = TipoCafe.SECO,
    // Buscador del paso 2 (numero de sublote). Solo oculta filas: no cambia lo elegido, las cantidades ni los totales.
    val busquedaSublote: String = "",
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

    val resumenNuevoCliente: String?
        get() {
            if (!nuevoSeleccionado || !clienteValido(nuevoCliente, clientes)) return null
            val datos = crearCliente(nuevoCliente)
            return "${datos.nombre} · ${documentoTexto(datos)}"
        }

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

    // Grupos que se ven: los sublotes que coinciden con el buscador (una calidad sin coincidencias no se ve).
    val grupos: List<GrupoCalidad>
        get() = todosLosGrupos.mapNotNull { grupo ->
            val visibles = grupo.sublotes.filter { coincideBusquedaSublote(it.sublote.sublote.id, busquedaSublote) }
            if (visibles.isEmpty()) null else grupo.copy(sublotes = visibles)
        }

    // El buscador se ve siempre que hay cafe del tipo; "Seleccionar todo" se oculta mientras se busca, para no
    // elegir de golpe sublotes que no se estan viendo.
    val mostrarBuscadorSublotes: Boolean
        get() = mensajeSinCafe == null

    val mostrarSeleccionarTodo: Boolean
        get() = mensajeSinCafe == null && busquedaSublote.isBlank()

    val mensajeSinResultadosSublotes: String?
        get() = if (mensajeSinCafe == null && busquedaSublote.isNotBlank() && grupos.isEmpty()) MENSAJE_SIN_SUBLOTES_BUSQUEDA else null

    private val todosLosGrupos: List<GrupoCalidad>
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
                    error = errorEnCampoPrecio(calidad),
                    ayuda = ayudaPrecio(costoPromedio(elegidosDeCalidad)),
                    costoTexto = "Te costó en promedio ${formatoDinero(costoPromedio(elegidosDeCalidad).toDouble())} por kg."
                ),
                subtotalTexto = if (elegidosDeCalidad.isNotEmpty() && cantidadesValidas && precioValido(textoPrecio(calidad))) {
                    val precio = precioKg(textoPrecio(calidad)) ?: 0.0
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

    // Cada calidad que hay entre los sublotes elegidos pide su propio precio por kg.
    val calidadesElegidas: List<Calidad>
        get() = Calidad.entries.filter { calidad -> elegidos.any { it.calidad == calidad } }

    // orEmpty(): si todavia no se escribio el precio de esa calidad devuelve texto vacio.
    private fun textoPrecio(calidad: Calidad): String = precios[calidad].orEmpty()

    fun errorDePrecio(calidad: Calidad): String? = errorPrecio(textoPrecio(calidad))

    // Error del campo de precio: lo escrito mal se marca enseguida; lo que falta (o quedo corto), solo despues
    // de salir del campo o de pulsar "Continuar".
    private fun errorEnCampoPrecio(calidad: Calidad): String? =
        errorDePrecio(calidad)
            ?: if (calidad in preciosVisitados) mensajePrecioPendiente(calidad, textoPrecio(calidad)) else null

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

    // Con una cantidad vacía, en cero o mayor a la disponible, el total sería el de la última cantidad válida.
    // Para no mostrar una cifra que no coincide con los campos, el paso 2 muestra "—".
    val hayCantidadPorCorregir: Boolean
        get() = !cantidadesValidas

    val totalKgPaso2Texto: String
        get() = if (hayCantidadPorCorregir) "—" else totalKgTexto

    // Un precio escrito pero fuera de rango ("50") no entra en un total que se muestra como valido: sale "—".
    // Un precio aun vacio sigue contando 0 (criterio de subtotales parciales de #71, sin cambios).
    val hayPrecioPorCorregir: Boolean
        get() = calidadesElegidas.any { textoPrecio(it).isNotEmpty() && !precioValido(textoPrecio(it)) }

    val totalARecibirPaso2Texto: String
        get() = if (hayCantidadPorCorregir || hayPrecioPorCorregir) "—" else totalARecibirTexto

    // Las cifras del pie van en color fuerte solo cuando son validas y hay algo que cobrar.
    val totalesPaso2Validos: Boolean
        get() = !hayCantidadPorCorregir && !hayPrecioPorCorregir && totalARecibir > 0

    // Contador del pie: "3 sublotes elegidos" y, en el pie compacto, "3 sublotes · 450 kg".
    val sublotesElegidosTexto: String
        get() = textoSublotesElegidos(elegidos.size)

    val resumenPiePaso2Texto: String
        get() = resumenSublotesKg(elegidos.size, totalKgPaso2Texto)

    // Primer campo por corregir (en el orden de la pantalla: precio de la calidad y luego sus sublotes), con su
    // clave estable (clavePrecio / claveCantidad). null si no hay ninguno. No depende del buscador.
    val campoPorCorregirPaso2: String?
        get() = todosLosGrupos.firstNotNullOfOrNull { grupo ->
            when {
                grupo.precio == null -> null
                !precioValido(textoPrecio(grupo.calidad)) -> clavePrecio(grupo.calidad)
                else -> grupo.sublotes.firstOrNull { it.elegido && !it.cantidadValida }?.let { claveCantidad(it.sublote.sublote.id) }
            }
        }

    // Calidad (grupo de la lista) donde esta ese campo.
    val calidadPorCorregirPaso2: Calidad?
        get() {
            val campo = campoPorCorregirPaso2 ?: return null
            return todosLosGrupos.firstOrNull { grupo ->
                campo == clavePrecio(grupo.calidad) || grupo.sublotes.any { campo == claveCantidad(it.sublote.sublote.id) }
            }?.calidad
        }

    // true si ese campo se ve con la busqueda actual (si no, "Continuar" borra la busqueda para mostrarlo).
    val campoPorCorregirVisible: Boolean
        get() {
            val campo = campoPorCorregirPaso2 ?: return true
            return grupos.any { grupo ->
                campo == clavePrecio(grupo.calidad) || grupo.sublotes.any { campo == claveCantidad(it.sublote.sublote.id) }
            }
        }

    // Posición (en "grupos") de la primera calidad con un precio o una cantidad por corregir; -1 si no hay.
    val indiceGrupoPorCorregir: Int
        get() = grupos.indexOfFirst { grupo ->
            grupo.precio != null &&
                (!precioValido(textoPrecio(grupo.calidad)) || grupo.sublotes.any { it.elegido && !it.cantidadValida })
        }

    // "Continuar" del paso 2: hay al menos un sublote, cada cantidad escrita es valida, el total llega al minimo
    // de una venta y cada calidad elegida tiene un precio valido.
    // Mensaje cuando lo que se vende suma menos del minimo de una venta (null si no hay problema).
    val errorDeTotal: String?
        get() = errorTotalKg(totalKg, elegidos.isNotEmpty())

    val puedeContinuar: Boolean
        get() = elegidos.isNotEmpty() && cantidadesValidas && errorDeTotal == null &&
            calidadesElegidas.all { precioValido(textoPrecio(it)) }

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
                MENSAJE_REVISA_CAMPOS_PASO2
            } else {
                "Escribe la cantidad a vender de cada sublote elegido."
            }
            errorDeTotal != null -> null
            intentoContinuarPaso2 && calidadesElegidas.any { errorEnCampoPrecio(it) != null } -> MENSAJE_REVISA_CAMPOS_PASO2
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
                errorPrecio = errorEnCampoPrecio(elegido.calidad)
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
