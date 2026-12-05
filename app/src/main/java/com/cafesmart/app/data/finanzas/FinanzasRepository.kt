package com.cafesmart.app.data.finanzas

import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.TipoGasto
import com.cafesmart.app.viewmodel.finance.calcularUtilidad
import java.util.Calendar
import java.util.GregorianCalendar

// Datos de las métricas financieras (Resumen, y luego Historial y Gráficas, que reutilizan este repositorio).
// Hoy la implementación es de ejemplo; cuando existan las compras, ventas y gastos en Room solo cambia de dónde salen.

/** Periodo que se está viendo: solo hoy, o los últimos 7 días (hoy incluido). */
enum class PeriodoFinanciero(val etiqueta: String) {
    HOY("Hoy"),
    SEMANA("Esta semana"),
}

/**
 * Resumen de un periodo, en pesos enteros. RN-G-28: utilidad = ingresos − costo de compra del café vendido − gastos
 * operativos. Cada gasto resta UNA sola vez, en uno de estos tres grupos:
 * - [gastos]: los de los sublotes vendidos (RF-G-53: entran en el costo del sublote), los que les tocaron al vender.
 *   Incluyen los del café verde que pasó por secado y los del propio secado.
 * - [gastosGenerales]: los de la operación general del negocio (RF-G-53), en el periodo de su fecha. No se reparten
 *   entre sublotes: los requerimientos no definen un método de reparto.
 * - [ajustesGastos]: gastos de un sublote registrados DESPUÉS de vender parte de él: la parte de lo ya vendido se
 *   reconoce en la fecha del gasto, sin cambiar la venta (RN-G-29 y RN-G-30).
 * Los gastos de sublotes que todavía no se venden quedan en el costo del inventario hasta que se vendan.
 * comprasPesos y gastosPeriodo son informativos (todo lo comprado y gastado en el periodo) y no restan otra vez.
 * [mermaPesos] (RN-G-26) también es informativo: ese costo ya está dentro del costo del café seco vendido.
 */
data class ResumenFinanciero(
    val ingresos: Long,
    val costoCafe: Long,
    val gastos: Long,
    val utilidad: Long,
    val mermaKg: Double,
    // Gastos generales del periodo y ajustes de gastos posteriores a una venta (ver arriba).
    val gastosGenerales: Long = 0,
    val ajustesGastos: Long = 0,
    // Valor de la merma al costo de compra del café que se secó (RN-G-26). Informativo: no resta en la utilidad.
    val mermaPesos: Long = 0,
    // Ventas del periodo sin costo histórico guardado (anteriores a la versión 6): se avisa en el Resumen.
    val ventasSinCostoHistorico: Int = 0,
    // Cuántas ventas hay en el periodo.
    val ventas: Int = 0,
    // Total pagado por las compras del periodo y cuántas fueron.
    val comprasPesos: Long = 0,
    val compras: Int = 0,
    // Todos los gastos registrados en el periodo.
    val gastosPeriodo: Long = 0,
    // false = las ventas todavía no están conectadas (PR #43): ingresos, costo de lo vendido y ganancia son
    // desconocidos y se muestran "No disponible", nunca 0.
    val ventasDisponibles: Boolean = true,
) {
    /** Costo de venta: el costo de comprar el café vendido más todos los gastos que restan en la utilidad. */
    val costoVenta: Long get() = costoCafe + gastos + gastosGenerales + ajustesGastos

    /** false cuando no hay ninguna venta, compra, gasto ni merma: todo vale 0 y se muestra el aviso vacío. */
    val hayDatos: Boolean get() = ventas > 0 || compras > 0 || gastosPeriodo > 0 || mermaKg > 0.0
}

interface FinanzasRepository {
    suspend fun resumen(periodo: PeriodoFinanciero): ResumenFinanciero

    /** Todas las compras, ventas y gastos registrados, de la más reciente a la más antigua (Historial financiero). */
    suspend fun movimientos(): List<MovimientoFinanciero>
}

/**
 * Una venta ya registrada, con lo necesario para calcular su utilidad.
 * [precioCompraKg] es lo que costó comprar cada kg vendido (el costo del sublote del que salió).
 * [gastos] son los gastos asociados a esa venta, en pesos: los del sublote (transporte, cargue), los de su secado
 * y la parte que le toque de los generales.
 */
data class VentaRegistrada(
    val fecha: Fecha,
    val kgVendidos: Double,
    val precioVentaKg: Double,
    val precioCompraKg: Double,
    val gastos: Double,
    // Solo para el Historial: a quién se vendió y qué café fue (por ejemplo "Café seco · 200 kg").
    val cliente: String = "Sin registrar",
    val detalle: String = "",
    // Hora de la venta (milisegundos), para ordenar movimientos del mismo día. 0 = desconocida.
    val instante: Long = 0L,
    // false = venta guardada antes de la versión 6: su costo y gastos se calculan con los datos actuales del
    // sublote (no se guardaron al vender). No es un costo histórico garantizado.
    val costoHistorico: Boolean = true,
    // Venta a la que pertenece (una venta de varios sublotes da varias filas con el mismo id). 0 = desconocido.
    val ventaId: Long = 0L,
)

/**
 * Una compra confirmada: cuánto se pagó en total (en pesos) el día [fecha].
 * [productor] y [detalle] (por ejemplo "Café verde · 25 kg") solo se usan para mostrarla en el Historial.
 */
data class CompraRegistrada(
    val fecha: Fecha,
    val totalPesos: Long,
    val productor: String = "Sin registrar",
    val detalle: String = "",
    // Hora de la compra (milisegundos), para ordenar movimientos del mismo día. 0 = desconocida.
    val instante: Long = 0L,
)

/**
 * Un gasto registrado (de cualquier tipo: general, de sublotes o de secado) por [montoPesos] el día [fecha].
 * [concepto] y [detalle] (por ejemplo "Gasto general") solo se usan para mostrarlo en el Historial.
 */
data class GastoRegistrado(
    val fecha: Fecha,
    val montoPesos: Long,
    val concepto: String = "Gasto",
    val detalle: String = "",
    // Categoría del gasto (Transporte, Cargue...): la usa la gráfica de distribución de gastos.
    val tipo: TipoGasto = TipoGasto.OTROS,
    // true = gasto de la operación general del negocio (no de un sublote ni de un secado): resta en su periodo.
    val general: Boolean = false,
)

/**
 * Gasto de un sublote registrado después de vender parte de él: la parte que les toca a los kg ya vendidos
 * ([montoPesos]) se reconoce el día del gasto ([fecha]), sin modificar la venta.
 */
data class AjusteGasto(val fecha: Fecha, val montoPesos: Double)

/**
 * Café perdido al secar: [kg] de merma de un secado terminado el día [fecha], [porcentaje] sobre lo enviado y su
 * valor al costo de compra del café enviado ([pesos], RN-G-26).
 */
data class MermaRegistrada(val fecha: Fecha, val kg: Double, val pesos: Double = 0.0, val porcentaje: Double = 0.0)

/**
 * Cuántas ventas hay: las filas con el mismo ventaId (una venta de varios sublotes) cuentan una vez; las que no traen
 * id (0, por ejemplo de pruebas o versiones anteriores) cuentan cada una.
 */
fun contarVentas(ventas: List<VentaRegistrada>): Int =
    ventas.filter { it.ventaId != 0L }.map { it.ventaId }.toSet().size + ventas.count { it.ventaId == 0L }

/** Resumen de las ventas dadas en el periodo. Cada venta se calcula con calcularUtilidad y se suman. */
fun resumirVentas(ventas: List<VentaRegistrada>, periodo: PeriodoFinanciero, hoy: Fecha): ResumenFinanciero {
    val enPeriodo = ventas.filter { enElPeriodo(it.fecha, periodo, hoy) }
    val calculos = enPeriodo.map {
        calcularUtilidad(it.kgVendidos, it.precioVentaKg, it.precioCompraKg, it.gastos)
    }
    return ResumenFinanciero(
        ingresos = calculos.sumOf { it.ingresosPesos },
        costoCafe = calculos.sumOf { it.costoCompraPesos },
        gastos = calculos.sumOf { it.gastosPesos },
        utilidad = calculos.sumOf { it.utilidadPesos },
        mermaKg = 0.0,
        // Una venta de varios sublotes cuenta una vez (sus filas comparten ventaId).
        ventas = contarVentas(enPeriodo),
        ventasSinCostoHistorico = enPeriodo.count { !it.costoHistorico },
    )
}

/** Resumen completo del periodo: las ventas (utilidad), las compras, todos los gastos y la merma de secado. */
fun resumirPeriodo(
    periodo: PeriodoFinanciero,
    hoy: Fecha,
    ventas: List<VentaRegistrada> = emptyList(),
    compras: List<CompraRegistrada> = emptyList(),
    gastos: List<GastoRegistrado> = emptyList(),
    mermas: List<MermaRegistrada> = emptyList(),
    ajustes: List<AjusteGasto> = emptyList(),
): ResumenFinanciero {
    val comprasEnPeriodo = compras.filter { enElPeriodo(it.fecha, periodo, hoy) }
    val mermasEnPeriodo = mermas.filter { enElPeriodo(it.fecha, periodo, hoy) }
    val generales = gastos.filter { it.general && enElPeriodo(it.fecha, periodo, hoy) }.sumOf { it.montoPesos }
    val ajustesEnPeriodo = Math.round(ajustes.filter { enElPeriodo(it.fecha, periodo, hoy) }.sumOf { it.montoPesos })
    val deVentas = resumirVentas(ventas, periodo, hoy)
    return deVentas.copy(
        utilidad = deVentas.utilidad - generales - ajustesEnPeriodo,
        gastosGenerales = generales,
        ajustesGastos = ajustesEnPeriodo,
        mermaKg = mermasEnPeriodo.sumOf { it.kg },
        mermaPesos = Math.round(mermasEnPeriodo.sumOf { it.pesos }),
        comprasPesos = comprasEnPeriodo.sumOf { it.totalPesos },
        compras = comprasEnPeriodo.size,
        gastosPeriodo = gastos.filter { enElPeriodo(it.fecha, periodo, hoy) }.sumOf { it.montoPesos },
    )
}

/** true si la fecha cae en el periodo: HOY = ese día; SEMANA = de hace 6 días hasta hoy. */
fun enElPeriodo(fecha: Fecha, periodo: PeriodoFinanciero, hoy: Fecha): Boolean {
    val dias = diasEntre(fecha, hoy)
    return when (periodo) {
        PeriodoFinanciero.HOY -> dias == 0
        PeriodoFinanciero.SEMANA -> dias in 0..6
    }
}

/** Días desde [desde] hasta [hasta] (positivo si [hasta] es posterior). */
fun diasEntre(desde: Fecha, hasta: Fecha): Int {
    fun milis(f: Fecha) = GregorianCalendar(f.anio, f.mes - 1, f.dia).timeInMillis
    // Se redondea para que un cambio de hora no deje un día de menos o de más.
    return Math.round((milis(hasta) - milis(desde)) / 86_400_000.0).toInt()
}

/** La fecha de [dias] días antes de [fecha]. */
fun restarDias(fecha: Fecha, dias: Int): Fecha {
    val c = GregorianCalendar(fecha.anio, fecha.mes - 1, fecha.dia).apply { add(Calendar.DAY_OF_MONTH, -dias) }
    return Fecha(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR))
}

/**
 * De dónde salen los datos del Resumen financiero (y luego del Historial y las Gráficas). Cada función es de quien
 * tiene esa parte en Room; las que aún no existen devuelven lista vacía y el Resumen las muestra en 0:
 * - [ventas]: ventas guardadas, con el costo por kg de su sublote y sus gastos asociados (Carlos, Ventas a Room).
 * - [compras]: compras confirmadas (Carlos, Compras a Room).
 * - [gastos]: todos los gastos registrados (Amelia, Gastos en Room).
 * - [mermas]: merma de cada secado terminado (Katherine, Secado en Room).
 * Para conectarlo basta escribir otra implementación y cambiarla en AppNavHost: ni el repositorio ni las pantallas cambian.
 */
interface OrigenFinanciero {
    /** false mientras las ventas no estén en Room: el Resumen muestra "No disponible" en vez de ventas en 0. */
    val ventasConectadas: Boolean get() = true
    suspend fun ventas(): List<VentaRegistrada> = emptyList()
    suspend fun compras(): List<CompraRegistrada> = emptyList()
    suspend fun gastos(): List<GastoRegistrado> = emptyList()
    suspend fun mermas(): List<MermaRegistrada> = emptyList()
    suspend fun ajustes(): List<AjusteGasto> = emptyList()
}

/** Todavía no hay nada guardado: no se inventa ningún dato. */
object SinDatosFinancieros : OrigenFinanciero

/** Calcula el resumen sobre lo que entregue el [origen]. [hoy] se inyecta para poder probarlo. */
class FinanzasLocal(
    private val origen: OrigenFinanciero,
    private val hoy: () -> Fecha,
) : FinanzasRepository {
    override suspend fun resumen(periodo: PeriodoFinanciero): ResumenFinanciero =
        resumirPeriodo(periodo, hoy(), origen.ventas(), origen.compras(), origen.gastos(), origen.mermas(), origen.ajustes())
            .copy(ventasDisponibles = origen.ventasConectadas)

    override suspend fun movimientos(): List<MovimientoFinanciero> =
        armarMovimientos(origen.ventas(), origen.compras(), origen.gastos())
}

/** La fecha de hoy según el reloj del celular. */
fun fechaDeHoy(): Fecha {
    val c = GregorianCalendar()
    return Fecha(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR))
}
