package com.cafesmart.app.data.purchase

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.CompraDao
import com.cafesmart.app.data.local.CompraEntity
import com.cafesmart.app.data.local.LoteDao
import com.cafesmart.app.data.local.LoteEntity
import com.cafesmart.app.data.local.ProductorDao
import com.cafesmart.app.data.local.ProductorEntity
import com.cafesmart.app.data.local.SubloteDao
import com.cafesmart.app.data.local.SubloteEntity
import com.cafesmart.app.data.local.Transaccion
import com.cafesmart.app.data.local.TransaccionRoom
import com.cafesmart.app.data.model.Fecha
import com.cafesmart.app.data.model.Productor
import com.cafesmart.app.data.model.TipoCafe
import com.cafesmart.app.data.model.TipoDocumento
import com.cafesmart.app.data.model.aPesos
import com.cafesmart.app.viewmodel.purchase.fechaAMilis
import com.cafesmart.app.viewmodel.purchase.fechaDeOperacionAMilis
import com.cafesmart.app.viewmodel.purchase.totalDe

// Acceso a los productores y a las compras guardadas. Es una interfaz para probar con JUnit sin Room
// (versión falsa en las pruebas), igual que NegocioRepository.

/** Resultado de guardar o modificar un productor. */
sealed interface ResultadoProductor {
    /** Quedó guardado; [productor] ya trae el id que asignó Room. */
    data class Guardado(val productor: Productor) : ResultadoProductor

    /** Otro productor ya tiene ese documento: no se guardó nada. */
    data object DocumentoRepetido : ResultadoProductor
}

/**
 * Resultado de eliminar un contacto (productor o cliente).
 * ConOperaciones: tiene compras o ventas registradas; no se borra para conservar su historial. La regla final
 * (borrar, desactivar o impedir) es decisión del equipo; mientras tanto se impide.
 */
sealed interface ResultadoEliminacion {
    data object Eliminado : ResultadoEliminacion
    data class ConOperaciones(val cantidad: Int) : ResultadoEliminacion
}

interface PurchaseRepository {
    /** Todos los productores, del más antiguo al más nuevo (la pantalla muestra los recientes primero). */
    suspend fun listarProductores(): List<Productor>

    /** Guarda un productor nuevo. Si el documento ya existe devuelve [ResultadoProductor.DocumentoRepetido]. */
    suspend fun guardarProductor(productor: Productor): ResultadoProductor

    /** Modifica al productor con ese id. Su propio documento no cuenta como repetido; el de otro sí. */
    suspend fun actualizarProductor(productor: Productor): ResultadoProductor

    /** Elimina al productor si no tiene compras; si tiene, no borra nada (ver [ResultadoEliminacion]). */
    suspend fun eliminarProductor(id: Long): ResultadoEliminacion =
        throw UnsupportedOperationException("eliminarProductor no está disponible en este repositorio")

    /**
     * Registra la compra completa en una sola transacción: la Compra, el Lote de cada café (se crea si no
     * existe) y un Sublote por cada café. [productorId] null = compra "Sin registrar".
     * Devuelve el id de la compra. Si algo falla lanza una excepción y no queda nada guardado.
     */
    suspend fun registrarCompra(productorId: Long?, fecha: Fecha, cafes: List<CafeValidado>): Long

    /**
     * Igual que [registrarCompra], con el identificador de la operación (RN-G-35): si ya hay una compra guardada con
     * [operacionId] (se confirmó y la app se interrumpió antes de borrar el borrador), devuelve su id sin guardar otra.
     */
    suspend fun registrarCompra(productorId: Long?, fecha: Fecha, cafes: List<CafeValidado>, operacionId: String?): Long =
        registrarCompra(productorId, fecha, cafes)

    /** true si ya existe una compra guardada con [operacionId]. */
    suspend fun operacionRegistrada(operacionId: String): Boolean = false

    companion object {
        /** Versión real, sobre Room. */
        fun de(context: Context): PurchaseRepository {
            val base = AppDatabase.obtener(context)
            return RoomPurchaseRepository(
                productorDao = base.productorDao(),
                compraDao = base.compraDao(),
                loteDao = base.loteDao(),
                subloteDao = base.subloteDao(),
                transaccion = TransaccionRoom(base),
            )
        }
    }
}

class RoomPurchaseRepository(
    private val productorDao: ProductorDao,
    private val compraDao: CompraDao,
    private val loteDao: LoteDao,
    private val subloteDao: SubloteDao,
    private val transaccion: Transaccion,
) : PurchaseRepository {

    override suspend fun listarProductores(): List<Productor> =
        productorDao.listar().map { it.aModelo() }

    override suspend fun guardarProductor(productor: Productor): ResultadoProductor {
        // El índice único también lo rechazaría, pero con una falla de la base; así la pantalla puede avisar.
        if (productorDao.buscarPorDocumento(productor.documento) != null) return ResultadoProductor.DocumentoRepetido
        return try {
            val id = productorDao.insertar(productor.aEntidad())
            ResultadoProductor.Guardado(productor.copy(id = id))
        } catch (e: SQLiteConstraintException) {
            // Otro guardado del mismo documento se coló entre la consulta y el insert: lo frenó el índice único.
            ResultadoProductor.DocumentoRepetido
        }
    }

    override suspend fun eliminarProductor(id: Long): ResultadoEliminacion {
        val compras = compraDao.contarDelProductor(id)
        if (compras > 0) return ResultadoEliminacion.ConOperaciones(compras)
        return try {
            productorDao.eliminar(id)
            ResultadoEliminacion.Eliminado
        } catch (e: SQLiteConstraintException) {
            // Se registró una compra suya entre la consulta y el borrado: la llave foránea lo frenó.
            ResultadoEliminacion.ConOperaciones(compraDao.contarDelProductor(id))
        }
    }

    override suspend fun actualizarProductor(productor: Productor): ResultadoProductor {
        val conEseDocumento = productorDao.buscarPorDocumento(productor.documento)
        if (conEseDocumento != null && conEseDocumento.id != productor.id) return ResultadoProductor.DocumentoRepetido
        return try {
            productorDao.actualizar(productor.aEntidad())
            ResultadoProductor.Guardado(productor)
        } catch (e: SQLiteConstraintException) {
            // Mismo caso que al guardar: otro productor tomó ese documento después de la consulta.
            ResultadoProductor.DocumentoRepetido
        }
    }

    override suspend fun registrarCompra(productorId: Long?, fecha: Fecha, cafes: List<CafeValidado>): Long =
        registrarCompra(productorId, fecha, cafes, null)

    override suspend fun operacionRegistrada(operacionId: String): Boolean = compraDao.idPorOperacion(operacionId) != null

    override suspend fun registrarCompra(productorId: Long?, fecha: Fecha, cafes: List<CafeValidado>, operacionId: String?): Long {
        require(cafes.isNotEmpty()) { "una compra necesita al menos un café" }
        return transaccion.ejecutar {
            // Ya confirmada antes (misma operación): no se guarda otra vez.
            val yaGuardada = operacionId?.let { compraDao.idPorOperacion(it) }
            if (yaGuardada != null) return@ejecutar yaGuardada
            val fechaMilis = fechaAMilis(fecha)
            // totalPagado: la misma cuenta del paso 3 (peso x precio de cada café), en pesos enteros.
            val compraId = compraDao.insertar(
                CompraEntity(
                    productorId = productorId,
                    fecha = fechaDeOperacionAMilis(fecha),
                    totalPagado = cafes.sumOf { totalDe(it) }.aPesos(),
                    operacionId = operacionId,
                ),
            )
            for (cafe in cafes) {
                subloteDao.insertar(
                    SubloteEntity(
                        loteId = buscarOCrearLote(cafe),
                        compraId = compraId,
                        pesoInicialKg = cafe.pesoKg,
                        pesoDisponibleKg = cafe.pesoKg,
                        costoKg = cafe.precioKg.aPesos(),
                        fechaIngreso = fechaMilis,
                    ),
                )
            }
            compraId
        }
    }

    // Busca el lote de ese tipo y calidad y, si no existe, lo crea. Dos cafés iguales en la misma compra
    // comparten lote: el segundo ya lo encuentra porque todo ocurre dentro de la misma transacción.
    private suspend fun buscarOCrearLote(cafe: CafeValidado): Long {
        val tipo = requireNotNull(TipoCafe.desdeEtiqueta(cafe.tipoCafe)) { "tipo de café desconocido: ${cafe.tipoCafe}" }
        return loteDao.buscarPorTipoYCalidad(tipo.name, cafe.calidad.name)?.id
            ?: loteDao.insertar(LoteEntity(tipoCafe = tipo.name, calidad = cafe.calidad.name))
    }
}

private fun ProductorEntity.aModelo() = Productor(
    id = id,
    nombre = nombre,
    documento = documento,
    tipoDocumento = TipoDocumento.valueOf(tipoDocumento),
    telefono = telefono,
)

private fun Productor.aEntidad() = ProductorEntity(
    id = id,
    nombre = nombre,
    documento = documento,
    tipoDocumento = tipoDocumento.name,
    telefono = telefono,
)
