package com.cafesmart.app.data.session

import android.content.Context
import kotlin.coroutines.cancellation.CancellationException

// "Recordar mi cuenta" (RF-G-04). Firebase guarda la sesión en el celular por sí solo; lo que hay que
// recordar es si la persona quiso conservarla. Esa preferencia se guarda aparte y el Splash decide con ella.

enum class DestinoInicial { INICIO, LOGIN }

/**
 * Lo que hace el Splash al abrir la app.
 * [cerrarSesion] es true cuando hay una sesión de Firebase pero la persona no pidió recordarla.
 */
data class DecisionInicial(val destino: DestinoInicial, val cerrarSesion: Boolean)

/**
 * Regla del Splash:
 * - Hay sesión y se pidió recordarla -> Inicio.
 * - Hay sesión y NO se pidió recordarla -> se cierra y va al login.
 * - No hay sesión -> login.
 */
fun decidirInicio(hayUsuario: Boolean, recordar: Boolean): DecisionInicial = when {
    hayUsuario && recordar -> DecisionInicial(DestinoInicial.INICIO, cerrarSesion = false)
    hayUsuario -> DecisionInicial(DestinoInicial.LOGIN, cerrarSesion = true)
    else -> DecisionInicial(DestinoInicial.LOGIN, cerrarSesion = false)
}

/** Aplica la decisión de arranque. Si falla la comprobación, permite volver a iniciar sesión. */
internal fun resolverInicio(
    hayUsuario: () -> Boolean,
    preferencia: PreferenciaSesion,
    cerrarSesion: () -> Unit,
    informarError: (Exception) -> Unit,
): DestinoInicial = try {
    val decision = decidirInicio(hayUsuario(), preferencia.recordar())
    // La preferencia (casilla desmarcada) se conserva: el login la vuelve a mostrar desmarcada.
    if (decision.cerrarSesion) cerrarSesion()
    decision.destino
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    informarError(e)
    DestinoInicial.LOGIN
}

/** Dónde se guarda si se pidió recordar la cuenta. Es una interfaz para probar la lógica sin Android. */
interface PreferenciaSesion {
    /** true si la persona pidió recordar la cuenta. Sin dato guardado vale true, igual que la casilla del login. */
    fun recordar(): Boolean

    fun guardarRecordar(valor: Boolean)

    /** Correo de la última cuenta que entró con «Recordar mi cuenta» marcada; vacío si no hay. Nunca la contraseña. */
    fun correoRecordado(): String = ""

    /** Guarda el correo recordado; null lo borra. */
    fun guardarCorreo(correo: String?) = Unit
}

/**
 * Qué hacer con lo recordado después de entrar bien (nunca con una contraseña errada): con la casilla marcada se
 * guarda el correo (si llegó uno; con Google puede venir vacío y se deja el anterior); desmarcada, se borra.
 */
fun recordarTrasIngresar(preferencia: PreferenciaSesion, recordar: Boolean, correo: String) {
    preferencia.guardarRecordar(recordar)
    when {
        !recordar -> preferencia.guardarCorreo(null)
        correo.isNotBlank() -> preferencia.guardarCorreo(correo.trim())
    }
}

/** Versión real, sobre SharedPreferences. */
class PreferenciaSesionLocal(context: Context) : PreferenciaSesion {

    private val prefs = context.applicationContext.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    override fun recordar(): Boolean = prefs.getBoolean(CLAVE_RECORDAR, true)

    override fun guardarRecordar(valor: Boolean) {
        prefs.edit().putBoolean(CLAVE_RECORDAR, valor).apply()
    }

    override fun correoRecordado(): String = prefs.getString(CLAVE_CORREO, null).orEmpty()

    override fun guardarCorreo(correo: String?) {
        prefs.edit().apply { if (correo.isNullOrBlank()) remove(CLAVE_CORREO) else putString(CLAVE_CORREO, correo) }.apply()
    }

    private companion object {
        const val ARCHIVO = "sesion"
        const val CLAVE_RECORDAR = "recordar_cuenta"
        const val CLAVE_CORREO = "correo_recordado"
    }
}
