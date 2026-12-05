package com.cafesmart.app.viewmodel.historial

import com.cafesmart.app.data.finanzas.diasEntre
import com.cafesmart.app.data.finanzas.etiquetaDeDia
import com.cafesmart.app.data.historial.DatosHistorial
import com.cafesmart.app.data.local.CompraEntity
import com.cafesmart.app.data.local.VentaEntity
import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.aPesos
import com.cafesmart.app.viewmodel.purchase.formatoFecha
import com.cafesmart.app.viewmodel.purchase.formatoKg
import com.cafesmart.app.viewmodel.purchase.formatoMiles
import com.cafesmart.app.viewmodel.purchase.milisAFecha

// Armado de las listas del historial. Funciones puras: se prueban sin Room y la pantalla solo dibuja los textos.

enum class TipoOperacionHistorial { COMPRA, VENTA }

enum class PeriodoHistorial(val etiqueta: String) { HOY("Hoy"), SEMANA("Esta semana"), MES("Este mes") }

/** Un café de una compra, o un sublote del que se descontó una venta. */
data class RenglonHistorial(
    val titulo: String,   // "Sublote #12 · Verde · Regular"
    val cantidad: String, // "40 kg × $ 14.000"
    val subtotal: String, // "$ 560.000"
)

data class OperacionHistorial(
    val id: Long,
    val tipo: TipoOperacionHistorial,
    val contacto: String, // productor (compra) o cliente (venta)
    val dia: Fecha,       // para filtrar y agrupar
    val fecha: String,    // "3 de junio de 2026"
    val cafe: String,     // "Café verde · 25 kg"
    val kg: String,       // "120,5 kg"
    val kgValor: Double,
    val total: String,    // "$ 1.687.000"
    val totalPesos: Long,
    val renglones: List<RenglonHistorial>,
)

const val SIN_REGISTRAR = "Sin registrar"
const val CONTACTO_NO_DISPONIBLE = "Contacto no disponible"

private fun pesos(valor: Long) = "$ " + formatoMiles(valor)

// null = operación "Sin registrar"; un id sin fila no debería pasar (llave foránea), pero no se oculta la operación.
private fun nombreContacto(id: Long?, nombres: Map<Long, String>) =
    if (id == null) SIN_REGISTRAR else nombres[id] ?: CONTACTO_NO_DISPONIBLE

// "Sublote #12 · Verde · Regular", igual que en Inventario y en Gastos del sublote.
private fun nombresDeSublotes(datos: DatosHistorial): Map<Long, String> {
    val lotes = datos.lotes.associateBy { it.id }
    return datos.sublotes.associate { s ->
        val lote = lotes[s.loteId]
        s.id to if (lote == null) {
            "Sublote #${s.id}"
        } else {
            "Sublote #${s.id} · ${TipoCafe.valueOf(lote.tipoCafe).etiqueta} · ${Calidad.valueOf(lote.calidad).etiqueta}"
        }
    }
}

// "Café verde · 25 kg"; con varios tipos: "Café verde y seco · 50,5 kg".
private fun resumenCafe(datos: DatosHistorial, subloteIds: List<Long>, kg: Double): String {
    val sublotes = datos.sublotes.associateBy { it.id }
    val lotes = datos.lotes.associateBy { it.id }
    val tipos = subloteIds
        .mapNotNull { id -> sublotes[id]?.let { lotes[it.loteId] } }
        .map { TipoCafe.valueOf(it.tipoCafe).etiqueta.lowercase() }
        .distinct()
    val cafe = when (tipos.size) {
        0 -> "Café"
        1 -> "Café ${tipos[0]}"
        else -> "Café " + tipos.dropLast(1).joinToString(", ") + " y " + tipos.last()
    }
    return "$cafe · ${formatoKg(kg)}"
}

private fun renglon(titulo: String, kg: Double, precioKg: Long) = RenglonHistorial(
    titulo = titulo,
    cantidad = "${formatoKg(kg)} × ${pesos(precioKg)}",
    subtotal = pesos((kg * precioKg).aPesos()),
)

/** Compras de la más reciente a la más antigua. El total es lo que se pagó al confirmar. */
fun armarCompras(datos: DatosHistorial): List<OperacionHistorial> {
    val nombres = nombresDeSublotes(datos)
    val porCompra = datos.sublotes.filter { it.compraId != null }.groupBy { it.compraId }
    return datos.compras
        .sortedWith(compareByDescending<CompraEntity> { it.fecha }.thenByDescending { it.id })
        .map { compra ->
            val cafes = porCompra[compra.id].orEmpty().sortedBy { it.id }
            val kg = cafes.sumOf { it.pesoInicialKg }
            val dia = milisAFecha(compra.fecha)
            OperacionHistorial(
                id = compra.id,
                tipo = TipoOperacionHistorial.COMPRA,
                contacto = nombreContacto(compra.productorId, datos.productores),
                dia = dia,
                fecha = formatoFecha(dia),
                // Peso con el que entró el café: no cambia aunque después se venda o se seque.
                cafe = resumenCafe(datos, cafes.map { it.id }, kg),
                kg = formatoKg(kg),
                kgValor = kg,
                total = pesos(compra.totalPagado),
                totalPesos = compra.totalPagado,
                renglones = cafes.map { renglon(nombres.getValue(it.id), it.pesoInicialKg, it.costoKg) },
            )
        }
}

/** Ventas de la más reciente a la más antigua, con los sublotes de los que se descontó cada una. */
fun armarVentas(datos: DatosHistorial): List<OperacionHistorial> {
    val nombres = nombresDeSublotes(datos)
    val porVenta = datos.detallesVenta.groupBy { it.ventaId }
    return datos.ventas
        .sortedWith(compareByDescending<VentaEntity> { it.fecha }.thenByDescending { it.id })
        .map { venta ->
            val items = porVenta[venta.id].orEmpty().sortedBy { it.subloteId }
            val kg = items.sumOf { it.pesoKg }
            val dia = milisAFecha(venta.fecha)
            OperacionHistorial(
                id = venta.id,
                tipo = TipoOperacionHistorial.VENTA,
                contacto = nombreContacto(venta.clienteId, datos.clientes),
                dia = dia,
                fecha = formatoFecha(dia),
                cafe = resumenCafe(datos, items.map { it.subloteId }, kg),
                kg = formatoKg(kg),
                kgValor = kg,
                total = pesos(venta.totalRecibido),
                totalPesos = venta.totalRecibido,
                renglones = items.map {
                    renglon(nombres[it.subloteId] ?: "Sublote #${it.subloteId}", it.pesoKg, it.precioKg)
                },
            )
        }
}

/** Hoy = ese día; Esta semana = hoy y 6 días antes (como en el Resumen financiero); Este mes = mes en curso. */
fun enPeriodo(dia: Fecha, periodo: PeriodoHistorial, hoy: Fecha): Boolean = when (periodo) {
    PeriodoHistorial.HOY -> dia == hoy
    PeriodoHistorial.SEMANA -> diasEntre(dia, hoy) in 0..6
    PeriodoHistorial.MES -> dia.mes == hoy.mes && dia.anio == hoy.anio
}

data class ResumenPeriodo(val kg: String, val total: String, val cantidad: Int)

fun resumirPeriodo(lista: List<OperacionHistorial>) = ResumenPeriodo(
    kg = formatoKg(lista.sumOf { it.kgValor }),
    total = pesos(lista.sumOf { it.totalPesos }),
    cantidad = lista.size,
)

data class GrupoHistorial(val etiqueta: String, val operaciones: List<OperacionHistorial>)

/** "Hoy · 3 de junio de 2026", "Ayer · …" o solo la fecha. Conserva el orden de [lista]. */
fun agruparPorDia(lista: List<OperacionHistorial>, hoy: Fecha): List<GrupoHistorial> =
    lista.groupBy { it.dia }.map { (dia, delDia) -> GrupoHistorial(etiquetaDeDia(dia, hoy), delDia) }
