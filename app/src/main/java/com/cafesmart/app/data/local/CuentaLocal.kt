package com.cafesmart.app.data.local

import com.cafesmart.app.BuildConfig

// Aislamiento de los datos por cuenta (RF-G-62, una cuenta = un negocio: hay un solo rol, Administrador).
// Cada uid de Firebase tiene su propio archivo de base Room en el teléfono:
//   cafesmart-<uid>.db        datos reales de esa cuenta
//   cafesmart-demo-<uid>.db   datos ficticios del modo demostración (solo debug con -PcafeSmartDemo=true)
// Así una cuenta no puede leer compras, ventas, gastos, inventario, contactos ni secados de otra: no es un
// filtro de pantalla, la otra base ni siquiera se abre. Cerrar sesión no borra nada; al volver, la cuenta
// encuentra su archivo.
//
// La base anterior a este cambio (cafesmart.db, compartida) NO se asigna a ninguna cuenta: no hay forma de
// saber de quién son sus registros. Queda intacta en el teléfono hasta que el equipo decida qué hacer.

object CuentaLocal {
    /** uid de la sesión activa; null = sin sesión. MainActivity lo conecta a Firebase; las pruebas lo cambian. */
    @Volatile
    var uidActual: () -> String? = { null }

    /** true en la variante compilada con -PcafeSmartDemo=true (solo debug). */
    val demo: Boolean get() = BuildConfig.DATOS_DEMO

    /** Archivo de la base de [uid]. Sin sesión se usa una base propia y vacía, nunca la de una cuenta. */
    fun nombreDeBase(uid: String?, demo: Boolean = this.demo): String {
        val dueno = uid?.takeIf { it.isNotBlank() }?.replace(Regex("[^A-Za-z0-9_-]"), "_") ?: "sin-sesion"
        return if (demo) "cafesmart-demo-$dueno.db" else "cafesmart-$dueno.db"
    }

    /** Archivo compartido de las versiones anteriores (sin dueño). Solo se nombra para documentarlo; no se abre. */
    const val BASE_ANTERIOR_SIN_DUENO = "cafesmart.db"
}

/**
 * Valor que depende de la cuenta activa (por ejemplo, un repositorio sobre su base). El objeto es siempre el mismo
 * (no rehace la navegación al iniciar sesión), pero cada lectura entrega el valor de la cuenta actual:
 *   val compras by remember { PorCuenta { PurchaseRepository.de(context) } }
 * Se crea uno por uid y se reutiliza.
 */
class PorCuenta<T>(private val crear: () -> T) {
    private val porUid = HashMap<String?, T>()

    fun actual(): T = synchronized(porUid) { porUid.getOrPut(CuentaLocal.uidActual()) { crear() } }

    operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): T = actual()
}
