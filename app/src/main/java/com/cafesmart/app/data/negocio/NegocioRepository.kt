package com.cafesmart.app.data.negocio

import android.content.Context
import com.cafesmart.app.data.local.AppDatabase
import com.cafesmart.app.data.local.NegocioDao
import com.cafesmart.app.data.local.NegocioEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

// Acceso al negocio guardado. Es una interfaz para probar con JUnit sin Room (versión falsa en las pruebas).
interface NegocioRepository {
    suspend fun guardar(negocio: NegocioEntity)
    fun observar(uid: String): Flow<NegocioEntity?>

    /** El negocio guardado ahora mismo, o null si la cuenta no tiene. */
    suspend fun leer(uid: String): NegocioEntity? = observar(uid).first()

    companion object {
        /** Versión real, sobre Room. */
        fun de(context: Context): NegocioRepository =
            RoomNegocioRepository(AppDatabase.obtener(context).negocioDao())
    }
}

class RoomNegocioRepository(private val dao: NegocioDao) : NegocioRepository {
    override suspend fun guardar(negocio: NegocioEntity) = dao.guardar(negocio)
    override fun observar(uid: String): Flow<NegocioEntity?> = dao.observar(uid)
}
