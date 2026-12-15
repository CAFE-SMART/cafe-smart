package com.cafesmart.app.viewmodel.sale

import com.cafesmart.app.data.model.Calidad
import com.cafesmart.app.data.model.Cliente
import com.cafesmart.app.data.model.SubloteConLote
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.sale.SubloteElegido

// El precio por kg es de un tipo de cafe y una calidad ("Seco · buena"): una venta puede llevar varios tipos.
data class ClavePrecio(val tipo: TipoCafe, val calidad: Calidad)

val SubloteElegido.clave: ClavePrecio
    get() = ClavePrecio(sublote.tipoCafe, calidad)

// "Venta parcial": se eligen los sublotes y las cantidades. "Venta total": se vende todo el cafe de la bodega
// (solo falta el precio de cada tipo y calidad); se puede volver a "parcial" para quitar sublotes o bajar cantidades.
enum class ModoVenta { PARCIAL, TOTAL }

// Resumen por tipo y calidad de la "Venta total": cuantos sublotes y kg, su precio y lo que suma.
data class ResumenTipoCalidad(
    val clave: ClavePrecio,
    // "Café seco · calidad buena"
    val titulo: String,
    // "2 sublotes · 280 kg"
    val resumen: String,
    val precio: PrecioEnPantalla,
    val subtotalTexto: String?
)

// Modelos que la vista de Ventas muestra, ya con los textos listos (se sacaron de SaleViewModel.kt para no pasar
// del limite de lineas por archivo).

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
    val cantidadValida: Boolean,
    // "Quedan 50 kg" cuando se vende solo una parte; null en los demás casos
    val quedanTexto: String? = null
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
    val ayuda: String,
    // "Te costó en promedio $ 18.000 por kg." (el rango solo se muestra cuando el precio está mal)
    val costoTexto: String = ""
)

// Un grupo del paso 2: la etiqueta de una calidad, sus sublotes y (si hay alguno elegido) su precio
data class GrupoCalidad(
    val calidad: Calidad,
    // "Calidad buena"
    val etiqueta: String,
    // "2 sublotes · 280 kg"
    val resumen: String,
    val sublotes: List<SubloteEnPantalla>,
    val precio: PrecioEnPantalla?,
    // "$ 3.000.000"; null mientras falte el precio o haya una cantidad por corregir
    val subtotalTexto: String? = null
)
