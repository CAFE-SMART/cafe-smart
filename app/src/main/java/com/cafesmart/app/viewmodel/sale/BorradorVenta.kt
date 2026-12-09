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

// Recuperar una venta interrumpida (ciclo 3, Amelia, orden 21): lo mismo que BorradorCompra, para Ventas. Funciones
// puras, sin Android, para probarlas con JUnit. No guarda la venta ni toca el inventario: eso solo lo hace
// "Confirmar venta" (VentaRepository.registrarVenta).

/** Lo que se recuerda de una venta a medio hacer. Cliente y sublotes se recuerdan por su id de Room. */
data class BorradorVenta(
    val paso: Int,
    val modo: ModoCliente?,
    val clienteId: Long?,
    val nuevoCliente: NuevoCliente,
    val tipoCafe: TipoCafe,
    // id del sublote → kg a vender
    val elegidos: List<Pair<Long, Double>>,
    val textosCantidad: Map<Long, String>,
    val precios: Map<Calidad, String>,
    val fecha: Fecha,
    // Identificador de la operación (RN-G-35): si la venta ya se guardó con él, no se guarda otra vez.
    val operacionId: String?,
    // Venta empezada con "Vender sublote" desde el detalle (flujo de 2 pasos): el sublote de origen. null = normal.
    val subloteDeInventarioId: Long? = null,
) {
    companion object {
        /** null si no hay nada que recordar: formulario sin tocar o venta ya registrada (así se borra el guardado). */
        fun de(estado: SaleUiState, operacionId: String?): BorradorVenta? {
            if (estado.ventaRegistrada) return null
            val sinTocar = estado.modo == null && estado.cliente == null && estado.nuevoCliente == NuevoCliente() &&
                estado.elegidos.isEmpty() && estado.precios.isEmpty()
            if (sinTocar) return null
            return BorradorVenta(
                paso = estado.paso.coerceIn(1, 3),
                modo = estado.modo,
                clienteId = estado.cliente?.id?.takeIf { it != 0L },
                nuevoCliente = estado.nuevoCliente,
                tipoCafe = estado.tipoCafe,
                elegidos = estado.elegidos.map { it.id to it.cantidadKg },
                textosCantidad = estado.textosCantidad,
                precios = estado.precios,
                fecha = estado.fecha,
                operacionId = operacionId,
                subloteDeInventarioId = estado.subloteDeInventarioId,
            )
        }
    }

    /** Resultado de recuperar: el estado, el paso al que se puede volver y, si algo cambió, qué corregir. */
    data class Recuperado(val estado: SaleUiState, val paso: Int, val aviso: String?)

    /**
     * Pone el borrador sobre [base] revisándolo contra lo que hay HOY en Room ([clientes] e [inventario]):
     * - si el cliente registrado ya no existe, se vuelve al paso 1 para elegir otro;
     * - los sublotes que ya no existen o no son del tipo de café se quitan, y se vuelve al paso 2;
     * - si un sublote ya no tiene los kg pedidos, la cantidad se conserva y el paso 2 la marca en rojo para corregirla;
     * - los sublotes agotados se quitan sin aviso (no hay nada que corregir) y, si no queda ninguno, devuelve null:
     *   el borrador se descarta completo.
     * Nunca se confirma sola: solo se vuelve al paso 3 si todo sigue siendo válido.
     */
    fun aplicar(base: SaleUiState, clientes: List<Cliente> = base.clientes, inventario: List<SubloteConLote> = base.inventario): Recuperado? {
        val cliente = if (modo == ModoCliente.REGISTRADO) clienteId?.let { id -> clientes.firstOrNull { it.id == id } } else null
        val porId = inventario.associateBy { it.sublote.id }
        val vigentes = elegidos.filterNot { (id, _) -> porId[id]?.sublote?.estaAgotado == true }
        val hayAgotados = vigentes.size < elegidos.size
        val validos = vigentes.mapNotNull { (id, kg) ->
            porId[id]?.takeIf { it.tipoCafe == tipoCafe }?.let { SubloteElegido(it, kg) }
        }
        if (hayAgotados && validos.isEmpty()) return null
        val quitados = vigentes.size - validos.size
        val sinCafeSuficiente = validos.any { it.cantidadKg > it.sublote.sublote.pesoDisponibleKg + 1e-9 }
        val idsValidos = validos.map { it.id }.toSet()
        // Venta desde un sublote: sigue siéndolo solo si ese sublote sigue en Room; si no, pasa al flujo normal.
        val desdeSublote = subloteDeInventarioId?.takeIf { it in idsValidos }
        val cargaSublote = if (desdeSublote == null) CargaSubloteVenta.GENERAL else CargaSubloteVenta.DISPONIBLE
        val estado = base.copy(
            modo = modo,
            cliente = cliente,
            nuevoCliente = nuevoCliente,
            // Lo recuperado con texto cuenta como visitado: si quedo mal, se ve en rojo para corregirlo.
            camposVisitados = camposConTexto(nuevoCliente),
            tipoCafe = tipoCafe,
            elegidos = validos,
            textosCantidad = textosCantidad.filterKeys { it in idsValidos },
            // El precio de una calidad que solo tenía sublotes agotados tampoco se conserva.
            precios = if (hayAgotados) precios.filterKeys { calidad -> validos.any { it.calidad == calidad } } else precios,
            fecha = fecha,
            subloteDeInventarioId = desdeSublote,
            cargaSublote = cargaSublote,
        )
        var pasoSeguro = paso.coerceIn(1, if (desdeSublote != null) 2 else 3)
        if (pasoSeguro > 1 && !estado.continuarPaso1Habilitado) pasoSeguro = 1
        if (pasoSeguro > 2 && (!estado.puedeContinuar || quitados > 0 || hayAgotados)) pasoSeguro = 2
        if (subloteDeInventarioId != null && desdeSublote == null && pasoSeguro > 1) pasoSeguro = 2
        val avisos = listOfNotNull(
            if (modo == ModoCliente.REGISTRADO && clienteId != null && cliente == null) AVISO_BORRADOR_CLIENTE else null,
            if (quitados > 0) AVISO_BORRADOR_SUBLOTES else null,
            if (sinCafeSuficiente) AVISO_BORRADOR_CANTIDAD else null,
        )
        return Recuperado(estado.copy(paso = pasoSeguro), pasoSeguro, if (avisos.isEmpty()) AVISO_BORRADOR_RECUPERADO else avisos.joinToString(" "))
    }

    // ---------------- Texto para guardarlo (versión 2 = versión 1 + sublote de origen) ----------------

    fun codificar(): String = listOf(
        "v2", paso.toString(), modo?.name.orEmpty(), clienteId?.toString().orEmpty(),
        escapar(nuevoCliente.tipo.name), escapar(nuevoCliente.documento), escapar(nuevoCliente.nombre), escapar(nuevoCliente.telefono),
        tipoCafe.name,
        elegidos.joinToString(";") { (id, kg) -> "$id,$kg" },
        textosCantidad.entries.joinToString(";") { (id, t) -> "$id,${escapar(t)}" },
        precios.entries.joinToString(";") { (c, t) -> "${c.name},${escapar(t)}" },
        "${fecha.dia}-${fecha.mes}-${fecha.anio}",
        escapar(operacionId.orEmpty()),
        subloteDeInventarioId?.toString().orEmpty(),
    ).joinToString("|")
}

const val AVISO_BORRADOR_RECUPERADO = "Recuperamos tu venta sin terminar."
const val AVISO_BORRADOR_CLIENTE = "El cliente de tu venta ya no está registrado: elige otro."
const val AVISO_BORRADOR_SUBLOTES = "Algunos sublotes ya no están disponibles: revisa el café."
const val AVISO_BORRADOR_CANTIDAD = "Algunos sublotes ya no tienen café suficiente: corrige las cantidades."

/** Lee un borrador guardado. Si el texto está dañado o es de otra versión devuelve null (no tumba la app). */
fun decodificarBorradorVenta(texto: String?): BorradorVenta? = runCatching {
    val p = texto!!.split("|")
    // v1 (antes de la venta desde un sublote) se sigue leyendo: no se pierde un borrador ya guardado.
    require((p.size == 14 && p[0] == "v1") || (p.size == 15 && p[0] == "v2"))
    fun pares(t: String) = if (t.isEmpty()) emptyList() else t.split(";").map { it.split(",", limit = 2).also { c -> require(c.size == 2) } }
    val (dia, mes, anio) = p[12].split("-").map { it.toInt() }
    BorradorVenta(
        paso = p[1].toInt(),
        modo = p[2].ifEmpty { null }?.let { ModoCliente.valueOf(it) },
        clienteId = p[3].ifEmpty { null }?.toLong(),
        nuevoCliente = NuevoCliente(TipoDocumento.valueOf(desescapar(p[4])), desescapar(p[5]), desescapar(p[6]), desescapar(p[7])),
        tipoCafe = TipoCafe.valueOf(p[8]),
        elegidos = pares(p[9]).map { (id, kg) -> id.toLong() to kg.toDouble() },
        textosCantidad = pares(p[10]).associate { (id, t) -> id.toLong() to desescapar(t) },
        precios = pares(p[11]).associate { (c, t) -> Calidad.valueOf(c) to desescapar(t) },
        fecha = Fecha(dia, mes, anio),
        operacionId = desescapar(p[13]).ifEmpty { null },
        subloteDeInventarioId = p.getOrNull(14)?.ifEmpty { null }?.toLong(),
    )
}.getOrNull()

// Los separadores del formato (| ; ,) y el % se escriben como %7C %3B %2C %25 dentro de cada campo.
private fun escapar(t: String) = t.replace("%", "%25").replace("|", "%7C").replace(";", "%3B").replace(",", "%2C")
private fun desescapar(t: String) = t.replace("%7C", "|").replace("%3B", ";").replace("%2C", ",").replace("%25", "%")
