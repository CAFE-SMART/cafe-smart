package com.cafesmart.app.data.finanzas

import android.content.Context
import com.cafesmart.app.data.gastos.RoomGastosRepository
import com.cafesmart.app.data.inventario.InventoryRepository
import com.cafesmart.app.data.inventario.RoomInventoryRepository
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.ClienteDao
import com.cafesmart.app.data.local.CompraDao
import com.cafesmart.app.data.local.GastoDao
import com.cafesmart.app.data.local.ProductorDao
import com.cafesmart.app.data.local.VentaDao
import com.cafesmart.app.viewmodel.home.comprasRegistradas
import kotlinx.coroutines.flow.first

/**
 * Datos reales del Resumen, el Historial y las Gráficas financieras, leídos de Room:
 * - GASTOS (Amelia): todos (generales, de sublotes y de secado), cada uno una sola vez con su monto completo y su
 *   categoría, para no contarlos dos veces.
 * - COMPRAS (Compras en Room, ya en main): lo pagado en cada compra, con su productor y su café. Solo alimentan
 *   "Compras de café" y el Historial; no entran en la ganancia (la ganancia sale de lo VENDIDO).
 *
 * - VENTAS (Ventas en Room, PR #43): una por cada sublote vendido, con el costo por kg de su sublote, sus gastos asociados,
 *   el cliente y el café (ver [ventasRegistradas]). Con las ventas conectadas, el Resumen ya muestra ingresos y ganancia.
 *   Si no se le da el [ventasDao], [ventasConectadas] es false y el Resumen muestra "No disponible", no 0.
 *
 * La merma de secado (Katherine, Secado en Room) sigue sin conectar: [mermas] queda vacía y el Resumen la muestra en 0.
 */
class OrigenFinancieroRoom(
    private val gastosRoom: RoomGastosRepository,
    private val comprasDao: CompraDao? = null,
    private val productoresDao: ProductorDao? = null,
    private val inventario: InventoryRepository? = null,
    private val ventasDao: VentaDao? = null,
    private val clientesDao: ClienteDao? = null,
    private val gastosDao: GastoDao? = null,
) : OrigenFinanciero {
    override val ventasConectadas: Boolean get() = ventasDao != null

    override suspend fun ventas(): List<VentaRegistrada> {
        val dao = ventasDao ?: return emptyList()
        val ventas = dao.listar()
        if (ventas.isEmpty()) return emptyList()
        val lotes = inventario?.observarLotes()?.first().orEmpty()
        val nombres = clientesDao?.listar().orEmpty().associate { it.id to it.nombre }
        return ventasRegistradas(
            ventas = ventas,
            detalle = dao.listarDetalle(),
            lotes = lotes,
            nombresClientes = nombres,
            gastos = gastosDao?.listarGastos().orEmpty(),
            repartos = gastosDao?.todosLosRepartos().orEmpty(),
        )
    }

    override suspend fun gastos(): List<GastoRegistrado> = gastosRoom.gastosRegistrados()

    override suspend fun compras(): List<CompraRegistrada> {
        val dao = comprasDao ?: return emptyList()
        val nombres = productoresDao?.listar().orEmpty().associate { it.id to it.nombre }
        val lotes = inventario?.observarLotes()?.first().orEmpty()
        return comprasRegistradas(dao.listar(), lotes, nombres)
    }

    companion object {
        fun de(context: Context): OrigenFinancieroRoom {
            val base = AppDatabase.obtener(context)
            return OrigenFinancieroRoom(
                RoomGastosRepository.obtener(context),
                base.compraDao(),
                base.productorDao(),
                RoomInventoryRepository(base.loteDao(), base.subloteDao()),
                base.ventaDao(),
                base.clienteDao(),
                base.gastoDao(),
            )
        }
    }
}
